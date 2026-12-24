package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.dsp.MaterialFoundryEngine
import com.example.domain.model.MaterialFoundryCodec
import com.example.domain.model.MaterialLibraryState
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.MaterialRecipeCategory
import com.example.domain.model.MaterialSourceKind
import com.example.domain.model.MaterialStarterStudies
import com.example.domain.model.SharedLightRig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Atomic offline repository for M4 Material Foundry libraries, raw swatch originals,
 * wear mask exports, and portable material package ZIP import/export.
 * Keeps Room schema v4 untouched (zero destructive migrations).
 */
class MaterialFoundryRepository(private val context: Context) {

  private val rootDir: File get() = File(context.filesDir, "materials").apply { mkdirs() }
  private val originalsDir: File get() = File(rootDir, "originals").apply { mkdirs() }
  private val libraryFile: File get() = File(rootDir, "foundry_library.json")

  suspend fun loadOrCreateLibrary(): MaterialLibraryState = withContext(Dispatchers.IO) {
    if (libraryFile.exists()) {
      val parsed = runCatching { MaterialFoundryCodec.decodeLibrary(libraryFile.readText()).getOrNull() }.getOrNull()
      if (parsed != null && parsed.recipes.isNotEmpty()) return@withContext parsed
    }
    val studies = MaterialStarterStudies.createAll()
    val initial = MaterialLibraryState(
      version = 1,
      activeRecipeId = studies.first().id,
      sharedLight = SharedLightRig(),
      recipes = studies,
    )
    saveLibraryAtomic(initial)
    initial
  }

  suspend fun saveLibraryAtomic(state: MaterialLibraryState) = withContext(Dispatchers.IO) {
    val tmp = File(rootDir, "foundry_library.json.tmp")
    val json = MaterialFoundryCodec.encodeLibrary(state)
    tmp.writeText(json, Charsets.UTF_8)
    if (!tmp.renameTo(libraryFile)) {
      libraryFile.writeText(json, Charsets.UTF_8)
      tmp.delete()
    }
  }

  /**
   * Ingests a captured swatch photograph without mutating the source file.
   * Preserves raw bytes under `files/materials/originals/<sha256>.orig`.
   */
  suspend fun ingestSwatchUri(uri: Uri): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
    runCatching {
      val resolver = context.contentResolver
      val name = resolveDisplayName(uri) ?: "swatch_${System.currentTimeMillis()}.jpg"
      val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("Could not read selected swatch image.")
      ingestSwatchBytes(bytes, name)
    }
  }

  suspend fun ingestSwatchBytes(bytes: ByteArray, fileName: String): Pair<String, String> =
    withContext(Dispatchers.IO) {
      val sha = sha256Hex(bytes)
      val dest = File(originalsDir, "$sha.orig")
      if (!dest.exists()) {
        val tmp = File(originalsDir, "$sha.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(dest)) {
          dest.writeBytes(bytes)
          tmp.delete()
        }
      }
      sha to fileName
    }

  fun loadRawSwatchBitmap(sha256: String?, maxEdgePx: Int = 768): Bitmap? {
    if (sha256.isNullOrBlank()) return null
    val f = File(originalsDir, "$sha256.orig")
    if (!f.exists()) return null
    return runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(f.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
      var sample = 1
      val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
      while (maxDim / sample > maxEdgePx * 2) sample *= 2
      val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      BitmapFactory.decodeFile(f.absolutePath, opts)
    }.getOrNull()
  }

  fun readRawSwatchBytes(sha256: String?): ByteArray? {
    if (sha256.isNullOrBlank()) return null
    val f = File(originalsDir, "$sha256.orig")
    return if (f.exists()) runCatching { f.readBytes() }.getOrNull() else null
  }

  /**
   * M4.7: Exports a complete portable material package ZIP containing:
   *  - recipe.json (editable recipe + wear strokes + genealogy)
   *  - repeat_tile.png (lit seamless repeat tile)
   *  - preview.png (3x3 repeat proof)
   *  - relief_map.png (grayscale height/relief estimate)
   *  - roughness_map.png (grayscale roughness estimate)
   *  - wear_mask.png (standalone grayscale wear/polish/chipping mask)
   *  - provenance.txt (concise genealogy + honest 2D estimate note)
   */
  suspend fun exportRecipePackageZip(
    recipe: MaterialRecipe,
    light: SharedLightRig,
    output: OutputStream,
    tileSizePx: Int = 512,
  ): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val rawSource = loadRawSwatchBitmap(recipe.texture.capture.sourceSha256, maxEdgePx = 1024)
      val bundle = MaterialFoundryEngine.renderBundle(recipe, light, rawSource, sizePx = tileSizePx)
      val proof3x3 = MaterialFoundryEngine.render3x3RepeatProof(bundle.litTile, outSize = 512, scaleMultiplier = 1f)
      var entryCount = 0

      try {
        ZipOutputStream(output).use { zos ->
          fun addBytes(name: String, data: ByteArray) {
            zos.putNextEntry(ZipEntry(name))
            zos.write(data)
            zos.closeEntry()
            entryCount++
          }

          fun addPng(name: String, bmp: Bitmap) {
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            addBytes(name, baos.toByteArray())
          }

          addBytes("recipe.json", MaterialFoundryCodec.encodeRecipe(recipe).toByteArray(Charsets.UTF_8))
          addPng("repeat_tile.png", bundle.litTile)
          addPng("preview.png", proof3x3)
          addPng("relief_map.png", bundle.reliefMap)
          addPng("roughness_map.png", bundle.roughnessMap)
          addPng("wear_mask.png", bundle.wearMask)

          val provenanceText = buildString {
            appendLine("CALLILATHE X — M4 Material Foundry Provenance")
            appendLine("Recipe: ${recipe.name} (${recipe.id})")
            appendLine("Category: ${recipe.category.label}")
            appendLine("Source Kind: ${recipe.texture.sourceKind.label}")
            recipe.provenance.studyOrigin?.let { appendLine("Study Origin: $it") }
            recipe.provenance.parentRecipeId?.let { appendLine("Forked From: ${recipe.provenance.parentRecipeName ?: it} ($it)") }
            recipe.texture.capture.sourceSha256?.let { appendLine("Source Swatch SHA-256: $it") }
            recipe.texture.capture.rulerMmPerTile?.let { appendLine("Physical Scale: ${it} mm / tile") }
            appendLine("Seed: ${recipe.texture.seed}")
            appendLine("Seam Energy Raw -> Healed: ${"%.2f".format(bundle.metrics.rawSeamEnergy)} -> ${"%.2f".format(bundle.metrics.healedSeamEnergy)} (${"%.1f".format(bundle.metrics.reductionPercent)}% reduction)")
            appendLine("Wear Strokes: ${recipe.wearStrokes.size}")
            appendLine("Rights: ${recipe.provenance.rightsNote}")
            if (recipe.provenance.authorNote.isNotBlank()) appendLine("Notes: ${recipe.provenance.authorNote}")
            appendLine("Disclosure: ${MaterialFoundryEngine.HONEST_MAPS_DISCLOSURE}")
            appendLine("Lighting: ${SharedLightRig.HONEST_RELIEF_DISCLOSURE}")
          }
          addBytes("provenance.txt", provenanceText.toByteArray(Charsets.UTF_8))

          if (rawSource != null && !rawSource.isRecycled) {
            val rawBytes = readRawSwatchBytes(recipe.texture.capture.sourceSha256)
            if (rawBytes != null) {
              addBytes("raw_swatch.orig", rawBytes)
            }
          }
        }
      } finally {
        bundle.recycleAll()
        if (!proof3x3.isRecycled) proof3x3.recycle()
        rawSource?.takeIf { !it.isRecycled }?.recycle()
      }
      entryCount
    }
  }

  /**
   * Imports a portable MaterialRecipe from either a ZIP package (`recipe.json` + optional `raw_swatch.orig`)
   * or a standalone JSON string.
   */
  suspend fun importRecipeStream(input: InputStream, isZip: Boolean): Result<MaterialRecipe> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (!isZip) {
          val text = input.bufferedReader(Charsets.UTF_8).readText()
          return@runCatching MaterialFoundryCodec.decodeRecipe(text).getOrThrow()
        }
        var recipeJson: String? = null
        var rawBytes: ByteArray? = null
        ZipInputStream(input).use { zis ->
          var entry = zis.nextEntry
          while (entry != null) {
            when (entry.name) {
              "recipe.json" -> recipeJson = zis.readBytesBounded(2 * 1024 * 1024).toString(Charsets.UTF_8)
              "raw_swatch.orig" -> rawBytes = zis.readBytesBounded(24 * 1024 * 1024)
            }
            zis.closeEntry()
            entry = zis.nextEntry
          }
        }
        val json = recipeJson ?: error("ZIP archive does not contain recipe.json.")
        var recipe = MaterialFoundryCodec.decodeRecipe(json).getOrThrow()
        val rb = rawBytes
        if (rb != null && rb.isNotEmpty()) {
          val (sha, _) = ingestSwatchBytes(rb, recipe.texture.capture.originalFileName ?: "imported_swatch.orig")
          recipe = recipe.copy(
            texture = recipe.texture.copy(
              sourceKind = MaterialSourceKind.CAPTURED_PHOTO,
              capture = recipe.texture.capture.copy(sourceSha256 = sha),
            ),
          )
        }
        recipe
      }
    }

  /**
   * Exports standalone grayscale wear mask PNG for a recipe.
   */
  suspend fun exportWearMaskPng(
    recipe: MaterialRecipe,
    light: SharedLightRig,
    output: OutputStream,
    sizePx: Int = 512,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val rawSource = loadRawSwatchBitmap(recipe.texture.capture.sourceSha256, maxEdgePx = 768)
      val bundle = MaterialFoundryEngine.renderBundle(recipe, light, rawSource, sizePx = sizePx)
      try {
        bundle.wearMask.compress(Bitmap.CompressFormat.PNG, 100, output)
        Unit
      } finally {
        bundle.recycleAll()
        rawSource?.takeIf { !it.isRecycled }?.recycle()
      }
    }
  }

  private fun InputStream.readBytesBounded(maxBytes: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
      val r = read(buf)
      if (r <= 0) break
      total += r
      if (total > maxBytes) error("Archive entry exceeds safety limit ($maxBytes bytes).")
      out.write(buf, 0, r)
    }
    return out.toByteArray()
  }

  private fun resolveDisplayName(uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
      if (c.moveToFirst()) c.getString(0) else null
    }
  }.getOrNull()

  private fun sha256Hex(bytes: ByteArray): String {
    val md = MessageDigest.getInstance("SHA-256")
    return md.digest(bytes).joinToString("") { "%02x".format(it) }
  }

  companion object {
    fun forkRecipe(parent: MaterialRecipe, newName: String): MaterialRecipe =
      parent.copy(
        id = UUID.randomUUID().toString(),
        name = newName.ifBlank { "${parent.name} Variant" },
        provenance = parent.provenance.copy(
          parentRecipeId = parent.id,
          parentRecipeName = parent.name,
          forkedAt = System.currentTimeMillis(),
          createdAt = System.currentTimeMillis(),
          updatedAt = System.currentTimeMillis(),
        ),
        revisions = emptyList(),
      )

    fun createCustomProcedural(name: String, category: MaterialRecipeCategory = MaterialRecipeCategory.PAPER): MaterialRecipe =
      MaterialRecipe(
        id = UUID.randomUUID().toString(),
        name = name.ifBlank { "New Material" },
        category = category,
      )
  }
}
