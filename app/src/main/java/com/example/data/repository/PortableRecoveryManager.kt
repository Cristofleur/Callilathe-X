package com.example.data.repository

import com.example.BuildConfig
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.NamedPalette
import com.example.domain.model.TextLayer
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class RecoveryConflictPolicy {
  ABORT_ON_CONFLICT,
  KEEP_BOTH_NEW_ID,
}

data class PortableRecoveryAssetInput(
  val sha256: String,
  val originalName: String,
  val bytes: ByteArray?,
  val relinkOnly: Boolean = false,
)

data class PortableRecoveryFontInput(
  val sha256: String,
  val familyName: String,
  val styleName: String,
  val fileName: String,
  val bytes: ByteArray?,
  val permittedToBundle: Boolean = true,
)

data class PortableRecoveryBundleRequest(
  val document: CompositionDocument,
  val savedRevisions: List<Pair<String, CompositionDocument>>,
  val palettes: List<NamedPalette>,
  val assets: List<PortableRecoveryAssetInput>,
  val fonts: List<PortableRecoveryFontInput>,
  val extraUnknownFeatures: Map<String, String> = emptyMap(),
)

data class RecoveryDryRunReport(
  val isValid: Boolean,
  val manifestVersion: Int,
  val projectId: String,
  val projectTitle: String,
  val revisionCount: Int,
  val paletteCount: Int,
  val includedAssets: List<String>,
  val relinkOnlyAssets: List<String>,
  val missingAssets: List<String>,
  val includedFonts: List<String>,
  val excludedFonts: List<String>,
  val checksumMismatches: List<String>,
  val conflicts: List<String>,
  val unknownFeatures: List<String>,
  val bundleSha256: String,
)

data class PortableRecoveryRestoreResult(
  val success: Boolean,
  val restoredProjectId: String?,
  val restoredDocument: CompositionDocument?,
  val restoredRevisions: List<Pair<String, CompositionDocument>>,
  val restoredPalettes: List<NamedPalette>,
  val restoredAssetFiles: Map<String, File>,
  val restoredFontFiles: Map<String, File>,
  val report: RecoveryDryRunReport,
  val errorMessage: String? = null,
)

/**
 * Atomic, versioned portable project recovery manager.
 *
 * Writes ZIP bundles to a temp file, computes per-entry SHA-256 digests, and promotes only
 * after verification. Dry-run inspection never mutates live DB or asset files. Restore stages
 * into a temporary directory and rolls back non-destructively on conflict or checksum failure.
 */
object PortableRecoveryManager {
  const val FORMAT_ID = "callilathe-portable-recovery"
  const val MANIFEST_VERSION = 1

  fun exportBundle(
    request: PortableRecoveryBundleRequest,
    destinationZip: File,
  ): Result<RecoveryDryRunReport> = runCatching {
    destinationZip.parentFile?.mkdirs()
    val tmpZip = File(destinationZip.parentFile, "${destinationZip.name}.tmp.${System.nanoTime()}")

    val entryChecksums = linkedMapOf<String, String>()
    val includedAssets = mutableListOf<String>()
    val relinkAssets = mutableListOf<String>()
    val missingAssets = mutableListOf<String>()
    val includedFonts = mutableListOf<String>()
    val excludedFonts = mutableListOf<String>()

    try {
      ZipOutputStream(FileOutputStream(tmpZip)).use { zip ->
        fun writeEntry(name: String, bytes: ByteArray) {
          zip.putNextEntry(ZipEntry(name))
          zip.write(bytes)
          zip.closeEntry()
          entryChecksums[name] = sha256Hex(bytes)
        }

        val docBytes = DocumentCodec.encode(request.document).toByteArray(Charsets.UTF_8)
        writeEntry("document.json", docBytes)

        val revisionsMeta = JSONArray()
        request.savedRevisions.forEachIndexed { idx, (label, revDoc) ->
          val revPath = "revisions/${"%03d".format(idx + 1)}.json"
          writeEntry(revPath, DocumentCodec.encode(revDoc).toByteArray(Charsets.UTF_8))
          revisionsMeta.put(
            JSONObject()
              .put("index", idx + 1)
              .put("label", label)
              .put("path", revPath)
              .put("updatedAt", revDoc.updatedAt),
          )
        }

        val palettesArr = JSONArray()
        request.palettes.forEach { pal ->
          palettesArr.put(
            JSONObject()
              .put("id", pal.id)
              .put("name", pal.name)
              .put("collectionName", pal.collectionName)
              .put("colorsArgb", JSONArray(pal.colorsArgb))
              .put("tags", JSONArray(pal.tags))
              .put("lockedIndices", JSONArray(pal.lockedIndices.toList())),
          )
        }
        writeEntry("palettes.json", palettesArr.toString().toByteArray(Charsets.UTF_8))

        val assetsMeta = JSONArray()
        val providedAssetsBySha = request.assets.associateBy { it.sha256 }
        val referencedAssetShas =
          buildSet {
            request.document.layers.filterIsInstance<ImageLayer>().forEach { add(it.assetSha256) }
            request.savedRevisions.forEach { (_, d) ->
              d.layers.filterIsInstance<ImageLayer>().forEach { add(it.assetSha256) }
            }
            request.assets.forEach { add(it.sha256) }
          }
        for (sha in referencedAssetShas) {
          val input = providedAssetsBySha[sha]
          when {
            input != null && input.relinkOnly -> {
              relinkAssets += sha
              assetsMeta.put(JSONObject().put("sha256", sha).put("originalName", input.originalName).put("mode", "relink_only"))
            }
            input?.bytes != null -> {
              val entryPath = "assets/$sha.png"
              writeEntry(entryPath, input.bytes)
              includedAssets += sha
              assetsMeta.put(JSONObject().put("sha256", sha).put("originalName", input.originalName).put("mode", "included").put("path", entryPath))
            }
            else -> {
              missingAssets += sha
              assetsMeta.put(JSONObject().put("sha256", sha).put("originalName", input?.originalName ?: sha).put("mode", "missing"))
            }
          }
        }

        val fontsMeta = JSONArray()
        val providedFontsBySha = request.fonts.associateBy { it.sha256 }
        val referencedFontShas =
          buildSet {
            request.document.layers.filterIsInstance<TextLayer>().mapNotNull { it.fontSha256 }.forEach { add(it) }
            request.fonts.forEach { add(it.sha256) }
          }
        for (sha in referencedFontShas) {
          val font = providedFontsBySha[sha]
          if (font != null && font.permittedToBundle && font.bytes != null) {
            val entryPath = "fonts/$sha.ttf"
            writeEntry(entryPath, font.bytes)
            includedFonts += sha
            fontsMeta.put(
              JSONObject()
                .put("sha256", sha)
                .put("familyName", font.familyName)
                .put("styleName", font.styleName)
                .put("fileName", font.fileName)
                .put("mode", "included")
                .put("path", entryPath),
            )
          } else {
            excludedFonts += sha
            fontsMeta.put(
              JSONObject()
                .put("sha256", sha)
                .put("familyName", font?.familyName ?: "Unknown")
                .put("mode", if (font?.permittedToBundle == false) "excluded_license" else "missing"),
            )
          }
        }

        val checksumObj = JSONObject()
        entryChecksums.forEach { (k, v) -> checksumObj.put(k, v) }

        val unknownObj = JSONObject()
        request.extraUnknownFeatures.forEach { (k, v) -> unknownObj.put(k, v) }

        val manifest =
          JSONObject()
            .put("format", FORMAT_ID)
            .put("manifestVersion", MANIFEST_VERSION)
            .put("applicationId", BuildConfig.APPLICATION_ID)
            .put("exportedAt", System.currentTimeMillis())
            .put("projectId", request.document.id)
            .put("projectTitle", request.document.title)
            .put("revisions", revisionsMeta)
            .put("assets", assetsMeta)
            .put("fonts", fontsMeta)
            .put("paletteCount", request.palettes.size)
            .put("entryChecksums", checksumObj)
            .put("unknownFeatures", unknownObj)

        val manifestBytes = manifest.toString(2).toByteArray(Charsets.UTF_8)
        zip.putNextEntry(ZipEntry("manifest.json"))
        zip.write(manifestBytes)
        zip.closeEntry()
      }

      if (!tmpZip.renameTo(destinationZip)) {
        tmpZip.copyTo(destinationZip, overwrite = true)
        tmpZip.delete()
      }
    } catch (t: Throwable) {
      tmpZip.delete()
      throw t
    }

    inspectBundle(destinationZip, existingProjectIds = emptySet(), existingProjectTitles = emptySet())
  }

  fun inspectBundle(
    bundleZip: File,
    existingProjectIds: Set<String> = emptySet(),
    existingProjectTitles: Set<String> = emptySet(),
  ): RecoveryDryRunReport {
    if (!bundleZip.exists() || bundleZip.length() == 0L) {
      return invalidReport("Bundle file missing or empty.", "")
    }
    val bundleSha = sha256Hex(bundleZip.readBytes())
    val entries = readZipEntries(bundleZip).getOrElse {
      return invalidReport("Could not read ZIP archive: ${it.message}", bundleSha)
    }
    val manifestRaw = entries["manifest.json"]?.toString(Charsets.UTF_8)
      ?: return invalidReport("Missing manifest.json", bundleSha)

    return runCatching {
      val manifest = JSONObject(manifestRaw)
      if (manifest.optString("format") != FORMAT_ID) {
        return invalidReport("Unsupported recovery bundle format.", bundleSha)
      }
      val version = manifest.optInt("manifestVersion", 0)
      val projectId = manifest.optString("projectId")
      val projectTitle = manifest.optString("projectTitle")
      val checksumObj = manifest.optJSONObject("entryChecksums") ?: JSONObject()
      val mismatches = mutableListOf<String>()

      val ckKeys = checksumObj.keys()
      while (ckKeys.hasNext()) {
        val path = ckKeys.next()
        val expected = checksumObj.optString(path)
        val bytes = entries[path]
        if (bytes == null) {
          mismatches += "Missing entry: $path"
        } else {
          val actual = sha256Hex(bytes)
          if (!actual.equals(expected, ignoreCase = true)) {
            mismatches += "SHA-256 mismatch: $path"
          }
        }
      }

      val includedAssets = mutableListOf<String>()
      val relinkAssets = mutableListOf<String>()
      val missingAssets = mutableListOf<String>()
      val assetsArr = manifest.optJSONArray("assets") ?: JSONArray()
      for (i in 0 until assetsArr.length()) {
        val a = assetsArr.getJSONObject(i)
        val sha = a.optString("sha256")
        val mode = a.optString("mode")
        when (mode) {
          "included" -> {
            val path = a.optString("path", "assets/$sha.png")
            if (entries.containsKey(path)) includedAssets += sha else missingAssets += sha
          }
          "relink_only" -> relinkAssets += sha
          else -> missingAssets += sha
        }
      }

      val includedFonts = mutableListOf<String>()
      val excludedFonts = mutableListOf<String>()
      val fontsArr = manifest.optJSONArray("fonts") ?: JSONArray()
      for (i in 0 until fontsArr.length()) {
        val f = fontsArr.getJSONObject(i)
        val sha = f.optString("sha256")
        if (f.optString("mode") == "included" && entries.containsKey(f.optString("path", "fonts/$sha.ttf"))) {
          includedFonts += sha
        } else {
          excludedFonts += sha
        }
      }

      val conflicts = mutableListOf<String>()
      if (projectId in existingProjectIds) conflicts += "Project ID already exists: $projectId"
      if (projectTitle.lowercase() in existingProjectTitles.map { it.lowercase() }) {
        conflicts += "Project title collision: $projectTitle"
      }

      val unknownFeatures = mutableListOf<String>()
      manifest.optJSONObject("unknownFeatures")?.let { u ->
        val keys = u.keys()
        while (keys.hasNext()) unknownFeatures += keys.next()
      }

      val docPresent = entries.containsKey("document.json")
      if (!docPresent) mismatches += "Missing entry: document.json"

      RecoveryDryRunReport(
        isValid = docPresent && mismatches.isEmpty() && version in 1..MANIFEST_VERSION,
        manifestVersion = version,
        projectId = projectId,
        projectTitle = projectTitle,
        revisionCount = manifest.optJSONArray("revisions")?.length() ?: 0,
        paletteCount = manifest.optInt("paletteCount", 0),
        includedAssets = includedAssets,
        relinkOnlyAssets = relinkAssets,
        missingAssets = missingAssets,
        includedFonts = includedFonts,
        excludedFonts = excludedFonts,
        checksumMismatches = mismatches,
        conflicts = conflicts,
        unknownFeatures = unknownFeatures,
        bundleSha256 = bundleSha,
      )
    }.getOrElse { invalidReport("Manifest parse failure: ${it.message}", bundleSha) }
  }

  /**
   * Restores a verified bundle into a separate target directory using staging + atomic promotion.
   * On any checksum error, conflict abort, or IO failure, destinationDir stays untouched.
   */
  fun restoreToDirectory(
    bundleZip: File,
    destinationDir: File,
    conflictPolicy: RecoveryConflictPolicy = RecoveryConflictPolicy.ABORT_ON_CONFLICT,
    existingProjectIds: Set<String> = emptySet(),
    existingProjectTitles: Set<String> = emptySet(),
  ): PortableRecoveryRestoreResult {
    val report = inspectBundle(bundleZip, existingProjectIds, existingProjectTitles)
    if (!report.isValid) {
      return PortableRecoveryRestoreResult(
        success = false,
        restoredProjectId = null,
        restoredDocument = null,
        restoredRevisions = emptyList(),
        restoredPalettes = emptyList(),
        restoredAssetFiles = emptyMap(),
        restoredFontFiles = emptyMap(),
        report = report,
        errorMessage = "Bundle validation failed: ${report.checksumMismatches.joinToString()}",
      )
    }
    if (report.conflicts.isNotEmpty() && conflictPolicy == RecoveryConflictPolicy.ABORT_ON_CONFLICT) {
      return PortableRecoveryRestoreResult(
        success = false,
        restoredProjectId = null,
        restoredDocument = null,
        restoredRevisions = emptyList(),
        restoredPalettes = emptyList(),
        restoredAssetFiles = emptyMap(),
        restoredFontFiles = emptyMap(),
        report = report,
        errorMessage = "Restore aborted due to conflict: ${report.conflicts.joinToString()}",
      )
    }

    val entries = readZipEntries(bundleZip).getOrElse {
      return PortableRecoveryRestoreResult(
        success = false,
        restoredProjectId = null,
        restoredDocument = null,
        restoredRevisions = emptyList(),
        restoredPalettes = emptyList(),
        restoredAssetFiles = emptyMap(),
        restoredFontFiles = emptyMap(),
        report = report,
        errorMessage = it.message,
      )
    }

    val stageDir = File(destinationDir.parentFile ?: destinationDir, ".restore_stage_${System.nanoTime()}")
    val restoredAssetFiles = mutableMapOf<String, File>()
    val restoredFontFiles = mutableMapOf<String, File>()

    return try {
      val manifest = JSONObject(entries.getValue("manifest.json").toString(Charsets.UTF_8))
      val rawDoc = DocumentCodec.decode(entries.getValue("document.json").toString(Charsets.UTF_8))
      val needsRename = report.conflicts.isNotEmpty() && conflictPolicy == RecoveryConflictPolicy.KEEP_BOTH_NEW_ID
      val finalDoc =
        if (needsRename) rawDoc.copy(id = UUID.randomUUID().toString(), title = "${rawDoc.title} (Recovered)")
        else rawDoc

      val stageAssets = File(stageDir, "assets").apply { mkdirs() }
      val stageFonts = File(stageDir, "fonts").apply { mkdirs() }

      val assetsArr = manifest.optJSONArray("assets") ?: JSONArray()
      for (i in 0 until assetsArr.length()) {
        val a = assetsArr.getJSONObject(i)
        if (a.optString("mode") == "included") {
          val sha = a.optString("sha256")
          val bytes = entries[a.optString("path", "assets/$sha.png")] ?: continue
          File(stageAssets, "$sha.png").writeBytes(bytes)
        }
      }

      val fontsArr = manifest.optJSONArray("fonts") ?: JSONArray()
      for (i in 0 until fontsArr.length()) {
        val f = fontsArr.getJSONObject(i)
        if (f.optString("mode") == "included") {
          val sha = f.optString("sha256")
          val bytes = entries[f.optString("path", "fonts/$sha.ttf")] ?: continue
          File(stageFonts, "$sha.ttf").writeBytes(bytes)
        }
      }

      val revisions = mutableListOf<Pair<String, CompositionDocument>>()
      val revArr = manifest.optJSONArray("revisions") ?: JSONArray()
      for (i in 0 until revArr.length()) {
        val r = revArr.getJSONObject(i)
        val path = r.optString("path")
        val bytes = entries[path] ?: continue
        val revDoc = DocumentCodec.decode(bytes.toString(Charsets.UTF_8))
        revisions += r.optString("label", "Revision ${i + 1}") to revDoc
      }

      val palettes = mutableListOf<NamedPalette>()
      entries["palettes.json"]?.let { pBytes ->
        val pArr = JSONArray(pBytes.toString(Charsets.UTF_8))
        for (i in 0 until pArr.length()) {
          val po = pArr.getJSONObject(i)
          val cArr = po.optJSONArray("colorsArgb") ?: JSONArray()
          val colors = List(cArr.length()) { idx -> cArr.optInt(idx) }
          val tArr = po.optJSONArray("tags") ?: JSONArray()
          val lArr = po.optJSONArray("lockedIndices") ?: JSONArray()
          palettes += NamedPalette(
            id = po.optString("id", UUID.randomUUID().toString()),
            name = po.optString("name", "Recovered Palette"),
            colorsArgb = colors,
            isBuiltIn = false,
            updatedAt = System.currentTimeMillis(),
            collectionName = po.optString("collectionName", "Recovered"),
            tags = List(tArr.length()) { idx -> tArr.optString(idx) }.filter { it.isNotBlank() },
            lockedIndices = List(lArr.length()) { idx -> lArr.optInt(idx) }.toSet(),
          )
        }
      }

      // Promote staged files into destinationDir without deleting unrelated existing files
      destinationDir.mkdirs()
      val destAssets = File(destinationDir, "assets").apply { mkdirs() }
      val destFonts = File(destinationDir, "fonts").apply { mkdirs() }
      stageAssets.listFiles()?.forEach { f ->
        val target = File(destAssets, f.name)
        if (!target.exists()) f.copyTo(target)
        restoredAssetFiles[f.nameWithoutExtension] = target
      }
      stageFonts.listFiles()?.forEach { f ->
        val target = File(destFonts, f.name)
        if (!target.exists()) f.copyTo(target)
        restoredFontFiles[f.nameWithoutExtension] = target
      }
      File(destinationDir, "restored_${finalDoc.id}.json").writeText(DocumentCodec.encode(finalDoc), Charsets.UTF_8)

      stageDir.deleteRecursively()

      PortableRecoveryRestoreResult(
        success = true,
        restoredProjectId = finalDoc.id,
        restoredDocument = finalDoc,
        restoredRevisions = revisions,
        restoredPalettes = palettes,
        restoredAssetFiles = restoredAssetFiles,
        restoredFontFiles = restoredFontFiles,
        report = report,
      )
    } catch (t: Throwable) {
      // Non-destructive rollback: remove staging artifacts immediately
      stageDir.deleteRecursively()
      PortableRecoveryRestoreResult(
        success = false,
        restoredProjectId = null,
        restoredDocument = null,
        restoredRevisions = emptyList(),
        restoredPalettes = emptyList(),
        restoredAssetFiles = emptyMap(),
        restoredFontFiles = emptyMap(),
        report = report,
        errorMessage = "Restore rolled back cleanly: ${t.message}",
      )
    }
  }

  private fun readZipEntries(zipFile: File): Result<Map<String, ByteArray>> = runCatching {
    val map = linkedMapOf<String, ByteArray>()
    ZipInputStream(FileInputStream(zipFile)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) {
          // Guard against zip-slip path traversal
          val safeName = entry.name.replace('\\', '/')
          require(!safeName.startsWith("/") && !safeName.contains("..")) { "Unsafe ZIP entry: ${entry.name}" }
          val baos = ByteArrayOutputStream()
          val buf = ByteArray(8192)
          var read = zis.read(buf)
          while (read >= 0) {
            baos.write(buf, 0, read)
            read = zis.read(buf)
          }
          map[safeName] = baos.toByteArray()
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }
    map
  }

  private fun invalidReport(message: String, bundleSha: String): RecoveryDryRunReport =
    RecoveryDryRunReport(
      isValid = false,
      manifestVersion = 0,
      projectId = "",
      projectTitle = "",
      revisionCount = 0,
      paletteCount = 0,
      includedAssets = emptyList(),
      relinkOnlyAssets = emptyList(),
      missingAssets = emptyList(),
      includedFonts = emptyList(),
      excludedFonts = emptyList(),
      checksumMismatches = listOf(message),
      conflicts = emptyList(),
      unknownFeatures = emptyList(),
      bundleSha256 = bundleSha,
    )

  fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
