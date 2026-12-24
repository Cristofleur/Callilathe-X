package com.example.data.repository

import android.graphics.Color
import android.util.Base64
import androidx.room.withTransaction
import com.example.data.local.CallilatheDatabase
import com.example.data.local.PaletteEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RecipeEntity
import com.example.domain.model.BasicAdjustments
import com.example.domain.model.BookDocument
import com.example.domain.model.BookPage
import com.example.domain.model.BrandKit
import com.example.domain.model.ChromaticAuthorityState
import com.example.domain.model.ChromaticMethod
import com.example.domain.model.ChromaticRule
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CropInsets
import com.example.domain.model.CurvePoint
import com.example.domain.model.DocumentCodec
import com.example.domain.model.DocumentStatus
import com.example.domain.model.GradientDirection
import com.example.domain.model.GraphemeOverride
import com.example.domain.model.HslBandAdjustment
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.LayerClipShape
import com.example.domain.model.LayerEffects
import com.example.domain.model.LayerItem
import com.example.domain.model.LetterCaseMode
import com.example.domain.model.MaskOp
import com.example.domain.model.MaterialEffectType
import com.example.domain.model.MaterialTileSettings
import com.example.domain.model.MaterialTreatmentState
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.NormalizedRect
import com.example.domain.model.OpticalGradeState
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextDecorationMode
import com.example.domain.model.TextLayer
import com.example.domain.model.TextPathMode
import com.example.domain.model.TonalInk
import com.example.domain.model.TypographicSorceryState
import com.example.domain.model.VaultCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

data class MigrationDryRunReport(
  val formatLabel: String,
  val checksumSha256: String,
  val projectCount: Int,
  val bookPageCount: Int,
  val imageAssetCount: Int,
  val fontCount: Int,
  val paletteCount: Int,
  val vaultCount: Int,
  val brandKitCount: Int,
  val sorceryPresetCount: Int,
  val warnings: List<String>,
  val conflicts: List<String>,
  val isValid: Boolean,
)

data class MigrationCommitResult(
  val projectsImported: Int,
  val booksImported: Int,
  val assetsImported: Int,
  val fontsImported: Int,
  val palettesImported: Int,
  val vaultImported: Int,
  val firstImportedProjectId: String?,
)

class Edition018Migrator(
  private val db: CallilatheDatabase,
  private val assetRepo: AssetStorageRepository,
  private val libraryRepo: LibraryRepository,
) {

  suspend fun inspectArchive(rawJson: String): MigrationDryRunReport =
    withContext(Dispatchers.Default) {
      val checksum = sha256Hex(rawJson.toByteArray())
      runCatching {
        val root = JSONObject(rawJson)
        val formatLabel = detectFormat(root)
        val warnings = mutableListOf<String>()
        val conflicts = mutableListOf<String>()
        val existingTitles = db.projectDao().getAllProjectsOnce().map { it.title.lowercase() }.toSet()

        when (formatLabel) {
          FORMAT_NATIVE_ARCHIVE -> {
            val projs = root.optJSONArray("projects") ?: JSONArray()
            val books = root.optJSONArray("books") ?: JSONArray()
            var pageCount = 0
            for (i in 0 until books.length()) {
              pageCount += books.getJSONObject(i).optJSONArray("pages")?.length() ?: 0
            }
            for (i in 0 until projs.length()) {
              val t = projs.getJSONObject(i).optString("title").lowercase()
              if (t in existingTitles) conflicts += "Project title collision: $t (will import with new ID)"
            }
            MigrationDryRunReport(
              formatLabel = "Callilathe X Native Archive",
              checksumSha256 = checksum,
              projectCount = projs.length(),
              bookPageCount = pageCount,
              imageAssetCount = root.optJSONArray("embeddedAssets")?.length() ?: 0,
              fontCount = root.optJSONArray("fonts")?.length() ?: 0,
              paletteCount = root.optJSONArray("palettes")?.length() ?: 0,
              vaultCount = root.optJSONArray("vault")?.length() ?: 0,
              brandKitCount = root.optJSONArray("brandKits")?.length() ?: 0,
              sorceryPresetCount = root.optJSONArray("recipes")?.length() ?: 0,
              warnings = warnings,
              conflicts = conflicts,
              isValid = true,
            )
          }
          FORMAT_EDITION_018_DUMP -> {
            val data = root.optJSONObject("data") ?: root
            val book9 = data.optJSONObject("book9") ?: data.optJSONObject("compendium-book-1")
            val project = data.optJSONObject("project") ?: data.optJSONObject("compendium-project")
            val fonts = extractArrayOrMap(data.opt("fonts"))
            val palettes = extractArrayOrMap(data.opt("palettes"))
            val vault = extractArrayOrMap(data.opt("vault"))
            val workshop = data.optJSONObject("workshop10") ?: data.optJSONObject("compendium-workshop10")
            val brandKitsCount = workshop?.optJSONArray("brandKits")?.length() ?: 0
            val presets = extractArrayOrMap(data.opt("type8presets"))

            var pageCount = 0
            var assetCount = vault.length()
            if (book9 != null) {
              val pages = book9.optJSONArray("pages") ?: JSONArray()
              pageCount = pages.length()
              for (i in 0 until pages.length()) {
                val layers = pages.getJSONObject(i).optJSONArray("layers") ?: JSONArray()
                for (j in 0 until layers.length()) {
                  val l = layers.getJSONObject(j)
                  if (l.optString("src").startsWith("data:")) assetCount++
                }
              }
            }
            if (project != null) {
              val t = project.optString("title", "Edition 018 Project")
              if (t.lowercase() in existingTitles) conflicts += "Project title collision: $t (will import safely)"
              val layers = project.optJSONArray("layers") ?: JSONArray()
              for (j in 0 until layers.length()) {
                if (layers.getJSONObject(j).optString("src").startsWith("data:")) assetCount++
              }
            }
            if (fonts.length() == 0 && book9 == null && project == null && palettes.length() == 0 && vault.length() == 0) {
              warnings += "No recognizable Edition 018 structures detected."
            }
            MigrationDryRunReport(
              formatLabel = "Edition 018 / Integrity-12 Dump",
              checksumSha256 = checksum,
              projectCount = if (project != null || book9 != null) 1 else 0,
              bookPageCount = pageCount,
              imageAssetCount = assetCount,
              fontCount = fonts.length(),
              paletteCount = palettes.length(),
              vaultCount = vault.length(),
              brandKitCount = brandKitsCount,
              sorceryPresetCount = presets.length(),
              warnings = warnings,
              conflicts = conflicts,
              isValid = warnings.isEmpty() || pageCount > 0 || project != null || fonts.length() > 0 || palettes.length() > 0 || vault.length() > 0,
            )
          }
          FORMAT_SINGLE_LEGACY_PROJECT -> {
            val layers = root.optJSONArray("layers") ?: JSONArray()
            var embedded = 0
            for (i in 0 until layers.length()) {
              if (layers.getJSONObject(i).optString("src").startsWith("data:") ||
                layers.getJSONObject(i).optString("imageData").startsWith("data:")
              ) {
                embedded++
              }
            }
            val title = root.optString("title", root.optString("name", "Edition 018 Composition"))
            if (title.lowercase() in existingTitles) {
              conflicts += "Title \"$title\" already exists; importing as a non-destructive new copy."
            }
            MigrationDryRunReport(
              formatLabel = "Edition 018 Project JSON",
              checksumSha256 = checksum,
              projectCount = 1,
              bookPageCount = 0,
              imageAssetCount = embedded,
              fontCount = 0,
              paletteCount = 0,
              vaultCount = 0,
              brandKitCount = 0,
              sorceryPresetCount = 0,
              warnings = warnings,
              conflicts = conflicts,
              isValid = true,
            )
          }
          else -> {
            MigrationDryRunReport(
              formatLabel = "Unknown JSON",
              checksumSha256 = checksum,
              projectCount = 0,
              bookPageCount = 0,
              imageAssetCount = 0,
              fontCount = 0,
              paletteCount = 0,
              vaultCount = 0,
              brandKitCount = 0,
              sorceryPresetCount = 0,
              warnings = listOf("Unrecognized JSON schema."),
              conflicts = emptyList(),
              isValid = false,
            )
          }
        }
      }.getOrElse { err ->
        MigrationDryRunReport(
          formatLabel = "Invalid JSON",
          checksumSha256 = checksum,
          projectCount = 0,
          bookPageCount = 0,
          imageAssetCount = 0,
          fontCount = 0,
          paletteCount = 0,
          vaultCount = 0,
          brandKitCount = 0,
          sorceryPresetCount = 0,
          warnings = listOf(err.message ?: "Failed to parse JSON archive."),
          conflicts = emptyList(),
          isValid = false,
        )
      }
    }

  suspend fun commitImport(rawJson: String): Result<MigrationCommitResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val root = JSONObject(rawJson)
        val format = detectFormat(root)
        val importedFontShaByLegacyName = mutableMapOf<String, String>()
        var projectsImported = 0
        var booksImported = 0
        var assetsImported = 0
        var fontsImported = 0
        var palettesImported = 0
        var vaultImported = 0
        var firstProjId: String? = null

        // Phase 1 (outside Room transaction so file writes can proceed, deduplicated via SHA-256)
        if (format == FORMAT_NATIVE_ARCHIVE) {
          val embAssets = root.optJSONArray("embeddedAssets") ?: JSONArray()
          for (i in 0 until embAssets.length()) {
            val o = embAssets.getJSONObject(i)
            val b64 = o.optString("base64")
            if (b64.isNotBlank()) {
              val bytes = Base64.decode(b64, Base64.DEFAULT)
              if (assetRepo.importRawImageBytes(o.optString("originalName", "asset_$i.png"), bytes).isSuccess) {
                assetsImported++
              }
            }
          }
          val fontsArr = root.optJSONArray("fonts") ?: JSONArray()
          for (i in 0 until fontsArr.length()) {
            val o = fontsArr.getJSONObject(i)
            val b64 = o.optString("base64")
            if (b64.isNotBlank()) {
              val bytes = Base64.decode(b64, Base64.DEFAULT)
              val cols = o.optJSONArray("collections")?.let { a -> List(a.length()) { idx -> a.optString(idx) } }.orEmpty()
              val r = assetRepo.importRawFontBytes(o.optString("fileName", "font_$i.ttf"), bytes, cols)
              if (r.isSuccess) {
                fontsImported++
                r.getOrNull()?.let { f -> importedFontShaByLegacyName[f.familyName.lowercase()] = f.sha256 }
              }
            }
          }

          val preppedProjects = mutableListOf<ProjectEntity>()
          val projs = root.optJSONArray("projects") ?: JSONArray()
          for (i in 0 until projs.length()) {
            val pObj = projs.getJSONObject(i)
            val doc = DocumentCodec.decodeFromJsonObject(pObj).copy(id = UUID.randomUUID().toString())
            if (firstProjId == null) firstProjId = doc.id
            preppedProjects +=
              ProjectEntity(
                id = doc.id,
                title = doc.title,
                widthPx = doc.widthPx,
                heightPx = doc.heightPx,
                backgroundColorArgb = doc.backgroundColorArgb,
                isTransparent = doc.isTransparent,
                status = doc.status.name,
                documentJson = DocumentCodec.encode(doc),
                thumbnailPath = null,
                createdAt = doc.createdAt,
                updatedAt = System.currentTimeMillis(),
              )
          }

          db.withTransaction {
            preppedProjects.forEach { db.projectDao().upsertProject(it); projectsImported++ }
            val pals = root.optJSONArray("palettes") ?: JSONArray()
            for (i in 0 until pals.length()) {
              val po = pals.getJSONObject(i)
              val colorsArr = po.optJSONArray("colorsArgb") ?: JSONArray()
              val colors = List(colorsArr.length()) { idx -> colorsArr.getInt(idx) }
              if (colors.isNotEmpty()) {
                libraryRepo.savePalette(po.optString("name", "Imported Palette"), colors)
                palettesImported++
              }
            }
            val kits = root.optJSONArray("brandKits") ?: JSONArray()
            for (i in 0 until kits.length()) {
              val ko = kits.getJSONObject(i)
              val colorsArr = ko.optJSONArray("colorsArgb") ?: JSONArray()
              libraryRepo.saveBrandKit(
                name = ko.optString("name", "Kit"),
                fontSha256 = ko.optString("fontSha256").ifBlank { null },
                fontDisplayName = ko.optString("fontDisplayName", "Bodoni Moda Italic"),
                colorsArgb = List(colorsArr.length()) { idx -> colorsArr.getInt(idx) },
              )
            }
          }
        } else {
          // Edition 018 dump or standalone project JSON
          val data = if (format == FORMAT_EDITION_018_DUMP) (root.optJSONObject("data") ?: root) else JSONObject().put("project", root)

          // 1. Fonts
          val fontsArr = extractArrayOrMap(data.opt("fonts"))
          for (i in 0 until fontsArr.length()) {
            val fo = fontsArr.optJSONObject(i) ?: continue
            val dataUrl = fo.optString("data", fo.optString("url", fo.optString("base64")))
            val rawBytes = decodeDataUrlBytes(dataUrl) ?: continue
            val fileName = fo.optString("fileName", fo.optString("name", "legacy_font_$i.ttf"))
            val res = assetRepo.importRawFontBytes(fileName, rawBytes)
            res.getOrNull()?.let { f ->
              fontsImported++
              importedFontShaByLegacyName[f.familyName.lowercase()] = f.sha256
              fo.optString("name").ifBlank { null }?.let { legacyName ->
                importedFontShaByLegacyName[legacyName.lowercase()] = f.sha256
              }
            }
          }

          // 2. Vault items
          val vaultArr = extractArrayOrMap(data.opt("vault"))
          for (i in 0 until vaultArr.length()) {
            val vo = vaultArr.optJSONObject(i) ?: continue
            val src = vo.optString("src", vo.optString("dataUrl"))
            val bytes = decodeDataUrlBytes(src) ?: continue
            val name = vo.optString("name", "Vault_$i")
            val asset = assetRepo.importRawImageBytes("$name.png", bytes).getOrNull() ?: continue
            assetsImported++
            val cat = mapLegacyVaultCategory(vo.optString("category", "OTHER"))
            libraryRepo.saveVaultAsset(
              assetSha256 = asset.sha256,
              name = name,
              category = cat,
              collectionName = vo.optString("collection", "Edition 018"),
              tagsCsv = vo.optString("tags", ""),
              isProcedural = false,
            )
            vaultImported++
          }

          // 3. Book9 or standalone project
          val book9 = data.optJSONObject("book9") ?: data.optJSONObject("compendium-book-1")
          val project = data.optJSONObject("project") ?: data.optJSONObject("compendium-project")
          val palettesArr = extractArrayOrMap(data.opt("palettes"))
          val workshop = data.optJSONObject("workshop10") ?: data.optJSONObject("compendium-workshop10")
          val presetsArr = extractArrayOrMap(data.opt("type8presets"))

          val parsedDocs = mutableListOf<CompositionDocument>()
          var parsedBook: BookDocument? = null

          if (book9 != null) {
            val pagesArr = book9.optJSONArray("pages") ?: JSONArray()
            val bookPages = mutableListOf<BookPage>()
            for (i in 0 until pagesArr.length()) {
              val po = pagesArr.getJSONObject(i)
              val doc = convertLegacyDocument(po, importedFontShaByLegacyName) { n -> assetsImported += n }
              parsedDocs += doc
              bookPages += BookPage(name = po.optString("name", "Page ${i + 1}"), document = doc)
            }
            if (bookPages.isNotEmpty()) {
              val masterObj = book9.optJSONObject("master")
              val masterDoc = masterObj?.let { convertLegacyDocument(it, importedFontShaByLegacyName) { n -> assetsImported += n } }
              parsedBook =
                BookDocument(
                  id = UUID.randomUUID().toString(),
                  title = book9.optString("title", "Edition 018 Book"),
                  pages = bookPages,
                  activePageIndex = book9.optInt("activePage", 0).coerceIn(0, bookPages.lastIndex),
                  masterDocument = masterDoc,
                )
            }
          }
          if (project != null) {
            val doc = convertLegacyDocument(project, importedFontShaByLegacyName) { n -> assetsImported += n }
            parsedDocs += doc
          }

          // Transactional Room commit (all-or-nothing rollback on failure)
          db.withTransaction {
            parsedDocs.firstOrNull()?.let { doc ->
              if (firstProjId == null) firstProjId = doc.id
              db.projectDao().upsertProject(
                ProjectEntity(
                  id = doc.id,
                  title = doc.title,
                  widthPx = doc.widthPx,
                  heightPx = doc.heightPx,
                  backgroundColorArgb = doc.backgroundColorArgb,
                  isTransparent = doc.isTransparent,
                  status = doc.status.name,
                  documentJson = DocumentCodec.encode(doc),
                  thumbnailPath = null,
                  createdAt = doc.createdAt,
                  updatedAt = System.currentTimeMillis(),
                ),
              )
              projectsImported++
            }
            if (parsedBook != null) {
              libraryRepo.upsertBook(parsedBook)
              booksImported++
            }
            for (i in 0 until palettesArr.length()) {
              val po = palettesArr.optJSONObject(i) ?: continue
              val colorsArr = po.optJSONArray("colors") ?: po.optJSONArray("colorsArgb") ?: JSONArray()
              val colors =
                (0 until colorsArr.length()).mapNotNull { idx ->
                  parseCssColor(colorsArr.opt(idx))
                }
              if (colors.isNotEmpty()) {
                libraryRepo.savePalette(po.optString("name", "Legacy Palette ${i + 1}"), colors)
                palettesImported++
              }
            }
            val kits = workshop?.optJSONArray("brandKits")
            if (kits != null) {
              for (i in 0 until kits.length()) {
                val ko = kits.optJSONObject(i) ?: continue
                val cArr = ko.optJSONArray("colors") ?: JSONArray()
                val colors = (0 until cArr.length()).mapNotNull { idx -> parseCssColor(cArr.opt(idx)) }
                val fName = ko.optString("font", "Bodoni Moda Italic")
                libraryRepo.saveBrandKit(
                  name = ko.optString("name", "Legacy Kit"),
                  fontSha256 = importedFontShaByLegacyName[fName.lowercase()],
                  fontDisplayName = fName,
                  colorsArgb = colors,
                )
              }
            }
            for (i in 0 until presetsArr.length()) {
              val pr = presetsArr.optJSONObject(i) ?: continue
              val sorcery = convertLegacySorcery(pr)
              libraryRepo.saveSorceryPreset(pr.optString("name", "Legacy Sorcery ${i + 1}"), sorcery)
            }
          }
        }

        MigrationCommitResult(
          projectsImported = projectsImported,
          booksImported = booksImported,
          assetsImported = assetsImported,
          fontsImported = fontsImported,
          palettesImported = palettesImported,
          vaultImported = vaultImported,
          firstImportedProjectId = firstProjId,
        )
      }
    }

  suspend fun exportFullArchiveJson(includeFontsAndAssets: Boolean = true): String =
    withContext(Dispatchers.IO) {
      val root = JSONObject()
      root.put("format", "callilathe-x-archive")
      root.put("schemaVersion", 2)
      root.put("exportedAt", System.currentTimeMillis())

      val projsArr = JSONArray()
      val seenAssetShas = mutableSetOf<String>()
      db.projectDao().getAllProjectsOnce().forEach { p ->
        runCatching {
          val doc = DocumentCodec.decode(p.documentJson)
          doc.layers.filterIsInstance<ImageLayer>().forEach { seenAssetShas += it.assetSha256 }
          projsArr.put(DocumentCodec.encodeToJsonObject(doc))
        }
      }
      root.put("projects", projsArr)

      val palsArr = JSONArray()
      db.libraryDao().getAllPalettesOnce().filter { !it.isBuiltIn }.forEach { pal ->
        palsArr.put(
          JSONObject()
            .put("id", pal.id)
            .put("name", pal.name)
            .put("colorsArgb", JSONArray(pal.colorsJson)),
        )
      }
      root.put("palettes", palsArr)

      val kitsArr = JSONArray()
      db.libraryDao().getAllBrandKitsOnce().forEach { kit ->
        kitsArr.put(
          JSONObject()
            .put("id", kit.id)
            .put("name", kit.name)
            .put("fontSha256", kit.fontSha256 ?: JSONObject.NULL)
            .put("fontDisplayName", kit.fontDisplayName)
            .put("colorsArgb", JSONArray(kit.colorsJson)),
        )
      }
      root.put("brandKits", kitsArr)

      val booksArr = JSONArray()
      db.libraryDao().getAllBooksOnce().forEach { b ->
        booksArr.put(
          JSONObject()
            .put("id", b.id)
            .put("title", b.title)
            .put("activePageIndex", b.activePageIndex)
            .put("pages", JSONArray(b.pagesJson)),
        )
      }
      root.put("books", booksArr)

      if (includeFontsAndAssets) {
        val embAssets = JSONArray()
        seenAssetShas.forEach { sha ->
          assetRepo.getAssetFile(sha)?.let { file ->
            if (file.exists() && file.length() <= 16 * 1024 * 1024) {
              embAssets.put(
                JSONObject()
                  .put("sha256", sha)
                  .put("originalName", "$sha.png")
                  .put("base64", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)),
              )
            }
          }
        }
        root.put("embeddedAssets", embAssets)
      }

      val payloadNoHash = root.toString()
      root.put("checksumSha256", sha256Hex(payloadNoHash.toByteArray()))
      root.toString()
    }

  suspend fun validateArchiveIntegrity(): String =
    withContext(Dispatchers.IO) {
      val projects = db.projectDao().getAllProjectsOnce()
      val assets = db.assetDao().getAllOnce().associateBy { it.sha256 }
      val fonts = db.fontDao().getAllFontsOnce()
      var missingAssets = 0
      var corruptProjects = 0
      projects.forEach { p ->
        val doc = runCatching { DocumentCodec.decode(p.documentJson) }.getOrNull()
        if (doc == null) {
          corruptProjects++
        } else {
          doc.layers.filterIsInstance<ImageLayer>().forEach { l ->
            val file = assets[l.assetSha256]?.filePath?.let { java.io.File(it) }
            if (file == null || !file.exists()) missingAssets++
          }
        }
      }
      val missingFonts = fonts.count { !java.io.File(it.filePath).exists() }
      "Projects: ${projects.size} ($corruptProjects corrupt) · Fonts: ${fonts.size} ($missingFonts missing) · Image assets: ${assets.size} ($missingAssets missing refs)"
    }

  private suspend fun convertLegacyDocument(
    obj: JSONObject,
    fontMap: Map<String, String>,
    onAssetImported: (Int) -> Unit,
  ): CompositionDocument {
    val w = obj.optInt("width", obj.optInt("w", 3000)).coerceIn(64, 6000)
    val h = obj.optInt("height", obj.optInt("h", 3000)).coerceIn(64, 6000)
    val bgHex = obj.optString("bg", obj.optString("background", ""))
    val isTrans = obj.optBoolean("transparent", bgHex.isBlank() || bgHex.equals("transparent", true))
    val bgColor = parseCssColor(bgHex) ?: 0xFF100D14.toInt()
    val layersArr = obj.optJSONArray("layers") ?: JSONArray()
    val convertedLayers = mutableListOf<LayerItem>()

    val knownDocKeys = setOf("id", "title", "name", "width", "w", "height", "h", "bg", "background", "transparent", "layers", "bgSlots9", "bgSlot")
    val docExtras = JSONObject()
    val keys = obj.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      if (k !in knownDocKeys) docExtras.put(k, obj.get(k))
    }

    val knownLayerKeys = setOf(
      "type", "name", "x", "y", "rot", "rotation", "opacity", "visible", "locked", "blend",
      "group", "groupName", "slots9", "text", "fontFamily", "font", "t8", "size", "fontSize",
      "color", "w", "boxWidth", "h", "align", "letterSpacing", "lineHeight", "paragraphSpacing",
      "letterCase", "bold", "italic", "decoration", "shape", "src", "imageData", "crop", "adj",
      "chRules", "edgeCut14", "mix16", "mask6", "material6", "opt7", "isPattern", "tileScale",
      "clipShape", "skewX", "flipX", "flipY", "shadowColor", "shadowBlur", "shadowX", "shadowY",
      "strokeColor", "strokeWidth", "gradient",
    )

    for (i in 0 until layersArr.length()) {
      val lo = layersArr.optJSONObject(i) ?: continue
      val layerExtras = JSONObject()
      val lKeys = lo.keys()
      while (lKeys.hasNext()) {
        val lk = lKeys.next()
        if (lk !in knownLayerKeys) layerExtras.put(lk, lo.get(lk))
      }
      val layerExtrasJson = if (layerExtras.length() > 0) layerExtras.toString() else null

      val kind = lo.optString("type", "image").lowercase()
      val name = lo.optString("name", "Layer ${i + 1}")
      val cx = lo.optDouble("x", w / 2.0).toFloat()
      val cy = lo.optDouble("y", h / 2.0).toFloat()
      val rot = lo.optDouble("rot", lo.optDouble("rotation", 0.0)).toFloat()
      val op = lo.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f)
      val vis = lo.optBoolean("visible", true)
      val locked = lo.optBoolean("locked", false)
      val blend = LayerBlendMode.fromLegacy(lo.optString("blend", "source-over"))
      val groupName = lo.optString("group", lo.optString("groupName", "")).ifBlank { null }
      val effects = convertLegacyEffects(lo)
      val slots = convertLegacySlots(lo.optJSONObject("slots9"))

      when {
        kind == "text" || lo.has("text") -> {
          val fFamily = lo.optString("fontFamily", lo.optString("font", "Bodoni Moda Italic"))
          val fontSha = fontMap[fFamily.lowercase()]
          val sorcery = lo.optJSONObject("t8")?.let(::convertLegacySorcery) ?: TypographicSorceryState()
          convertedLayers +=
            TextLayer(
              name = name,
              text = lo.optString("text", "CALLILATHE"),
              fontSha256 = fontSha,
              fontDisplayName = fFamily,
              fontSizePx = lo.optDouble("size", lo.optDouble("fontSize", 140.0)).toFloat().coerceIn(12f, 800f),
              colorArgb = parseCssColor(lo.opt("color")) ?: 0xFFE7D7B5.toInt(),
              centerX = cx,
              centerY = cy,
              boxWidth = lo.optDouble("w", lo.optDouble("boxWidth", w * 0.8)).toFloat().coerceAtLeast(80f),
              estimatedHeight = lo.optDouble("h", 260.0).toFloat().coerceAtLeast(48f),
              rotationDeg = rot,
              opacity = op,
              visible = vis,
              locked = locked,
              blendMode = blend,
              groupName = groupName,
              effects = effects,
              colorSlots = slots,
              extraFieldsJson = layerExtrasJson,
              align = TextAlignMode.fromLegacy(lo.optString("align", "center")),
              letterSpacingPx = lo.optDouble("letterSpacing", 0.0).toFloat(),
              lineHeightMultiplier = lo.optDouble("lineHeight", 1.2).toFloat().coerceIn(0.5f, 4f),
              paragraphSpacingPx = lo.optDouble("paragraphSpacing", 0.0).toFloat().coerceAtLeast(0f),
              letterCase = LetterCaseMode.fromLegacy(lo.optString("letterCase", "normal")),
              syntheticBold = lo.optBoolean("bold", false),
              syntheticItalic = lo.optBoolean("italic", false),
              decoration = TextDecorationMode.fromLegacy(lo.optString("decoration", "none")),
              sorcery = sorcery,
            )
        }
        kind == "shape" -> {
          val shapeKind =
            when (lo.optString("shape", "rect").lowercase()) {
              "circle", "ellipse" -> ShapeKind.ELLIPSE
              "diamond" -> ShapeKind.DIAMOND
              "round", "rounded" -> ShapeKind.ROUNDED
              else -> ShapeKind.RECTANGLE
            }
          convertedLayers +=
            ShapeLayer(
              name = name,
              kind = shapeKind,
              fillArgb = parseCssColor(lo.opt("color")) ?: 0xFF39234F.toInt(),
              centerX = cx,
              centerY = cy,
              width = lo.optDouble("w", 500.0).toFloat().coerceAtLeast(16f),
              height = lo.optDouble("h", 500.0).toFloat().coerceAtLeast(16f),
              rotationDeg = rot,
              opacity = op,
              visible = vis,
              locked = locked,
              blendMode = blend,
              groupName = groupName,
              effects = effects,
              colorSlots = slots,
              extraFieldsJson = layerExtrasJson,
            )
        }
        else -> {
          val src = lo.optString("src", lo.optString("imageData"))
          val bytes = decodeDataUrlBytes(src)
          if (bytes != null) {
            val asset = assetRepo.importRawImageBytes("$name.png", bytes).getOrNull()
            if (asset != null) {
              onAssetImported(1)
              convertedLayers +=
                ImageLayer(
                  name = name,
                  assetSha256 = asset.sha256,
                  sourceWidth = asset.widthPx,
                  sourceHeight = asset.heightPx,
                  centerX = cx,
                  centerY = cy,
                  baseWidth = lo.optDouble("w", asset.widthPx.toDouble()).toFloat().coerceAtLeast(24f),
                  baseHeight = lo.optDouble("h", asset.heightPx.toDouble()).toFloat().coerceAtLeast(24f),
                  rotationDeg = rot,
                  opacity = op,
                  visible = vis,
                  locked = locked,
                  blendMode = blend,
                  groupName = groupName,
                  effects = effects,
                  colorSlots = slots,
                  extraFieldsJson = layerExtrasJson,
                  crop = convertLegacyCrop(lo.optJSONObject("crop")),
                  adjustments = convertLegacyBasic(lo.optJSONObject("adj")),
                  chromaticRules = convertLegacyChRules(lo.optJSONArray("chRules")),
                  edgeCutTolerance = if (lo.has("edgeCut14") && !lo.isNull("edgeCut14")) lo.optDouble("edgeCut14").toFloat() else null,
                  chromaticAuthority = convertLegacyMix16(lo.optJSONObject("mix16")),
                  maskOps = convertLegacyMask6(lo.optJSONObject("mask6")),
                  materialTreatment = convertLegacyMaterial6(lo.optJSONObject("material6")),
                  opticalGrade = convertLegacyOpt7(lo.optJSONObject("opt7")),
                  tileSettings =
                    MaterialTileSettings(
                      isSeamlessTile = lo.optBoolean("isPattern", false),
                      scale = lo.optDouble("tileScale", 1.0).toFloat().coerceIn(0.15f, 8f),
                    ),
                )
            }
          }
        }
      }
    }

    return CompositionDocument(
      id = UUID.randomUUID().toString(),
      title = obj.optString("title", obj.optString("name", "Imported Edition 018")),
      widthPx = w,
      heightPx = h,
      backgroundColorArgb = bgColor,
      isTransparent = isTrans,
      status = DocumentStatus.DRAFT,
      layers = convertedLayers,
      selectedLayerId = convertedLayers.lastOrNull()?.id,
      backgroundColorSlot = obj.optInt("bgSlot", obj.optInt("bgSlots9", 0)),
      extraFieldsJson = if (docExtras.length() > 0) docExtras.toString() else null,
    )
  }

  private fun convertLegacyEffects(lo: JSONObject): LayerEffects =
    LayerEffects(
      clipShape = LayerClipShape.fromLegacy(lo.optString("clipShape", "none")),
      skewXDeg = lo.optDouble("skewX", 0.0).toFloat().coerceIn(-70f, 70f),
      flipX = lo.optBoolean("flipX", false),
      flipY = lo.optBoolean("flipY", false),
      shadowColorArgb = parseCssColor(lo.opt("shadowColor")) ?: 0xFF000000.toInt(),
      shadowBlurPx = lo.optDouble("shadowBlur", 0.0).toFloat().coerceIn(0f, 120f),
      shadowOffsetX = lo.optDouble("shadowX", 0.0).toFloat(),
      shadowOffsetY = lo.optDouble("shadowY", 0.0).toFloat(),
      strokeColorArgb = parseCssColor(lo.opt("strokeColor")) ?: 0xFFFFFFFF.toInt(),
      strokeWidthPx = lo.optDouble("strokeWidth", 0.0).toFloat().coerceIn(0f, 60f),
      gradient = GradientDirection.fromLegacy(lo.optString("gradient", "none")),
      secondaryColorArgb = parseCssColor(lo.opt("color2")) ?: 0xFF7953A0.toInt(),
    )

  private fun convertLegacySlots(o: JSONObject?): Map<String, Int> {
    if (o == null) return emptyMap()
    return buildMap {
      val keys = o.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        put(k, o.optInt(k, 0))
      }
    }
  }

  private fun convertLegacyCrop(o: JSONObject?): CropInsets {
    if (o == null) return CropInsets()
    return CropInsets(
      left = o.optDouble("left", o.optDouble("l", 0.0)).toFloat(),
      top = o.optDouble("top", o.optDouble("t", 0.0)).toFloat(),
      right = o.optDouble("right", o.optDouble("r", 0.0)).toFloat(),
      bottom = o.optDouble("bottom", o.optDouble("b", 0.0)).toFloat(),
    ).clamped()
  }

  private fun convertLegacyBasic(o: JSONObject?): BasicAdjustments {
    if (o == null) return BasicAdjustments()
    return BasicAdjustments(
      brightness = o.optDouble("brightness", 100.0).toFloat(),
      contrast = o.optDouble("contrast", 100.0).toFloat(),
      saturation = o.optDouble("saturate", o.optDouble("saturation", 100.0)).toFloat(),
      hueDeg = o.optDouble("hue", 0.0).toFloat(),
      grayscale = o.optDouble("grayscale", 0.0).toFloat(),
      blurPx = o.optDouble("blur", 0.0).toFloat(),
    )
  }

  private fun convertLegacyChRules(arr: JSONArray?): List<ChromaticRule> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val r = arr.optJSONObject(i) ?: continue
        val reg = r.optJSONObject("region")
        add(
          ChromaticRule(
            sourceArgb = parseCssColor(r.opt("from")) ?: Color.BLACK,
            targetArgb = parseCssColor(r.opt("to")) ?: Color.WHITE,
            tolerance = r.optDouble("tolerance", 70.0).toFloat(),
            softness = r.optDouble("softness", 35.0).toFloat(),
            strength = r.optDouble("strength", 100.0).toFloat(),
            method = ChromaticMethod.fromLegacy(r.optString("mode", "tone")),
            region =
              reg?.let {
                NormalizedRect(
                  left = it.optDouble("x", 0.0).toFloat(),
                  top = it.optDouble("y", 0.0).toFloat(),
                  right = (it.optDouble("x", 0.0) + it.optDouble("w", 1.0)).toFloat(),
                  bottom = (it.optDouble("y", 0.0) + it.optDouble("h", 1.0)).toFloat(),
                ).clamped()
              },
          ),
        )
      }
    }
  }

  private fun convertLegacyMix16(o: JSONObject?): ChromaticAuthorityState {
    if (o == null) return ChromaticAuthorityState()
    val bands = ChromaticAuthorityState.defaultBands().toMutableList()
    val hsl = o.optJSONObject("hsl")
    if (hsl != null) {
      bands.forEachIndexed { idx, band ->
        val bo = hsl.optJSONObject(band.name.lowercase())
        if (bo != null) {
          bands[idx] =
            band.copy(
              hueShift = bo.optDouble("h", 0.0).toFloat(),
              satShift = bo.optDouble("s", 0.0).toFloat(),
              lumShift = bo.optDouble("l", 0.0).toFloat(),
            )
        }
      }
    }
    fun ink(key: String): TonalInk {
      val io = o.optJSONObject(key) ?: return TonalInk()
      return TonalInk(
        inkArgb = parseCssColor(io.opt("color")) ?: 0xFF808080.toInt(),
        amount = io.optDouble("amount", 0.0).toFloat(),
      )
    }
    return ChromaticAuthorityState(
      bands = bands,
      shadowInk = ink("shadows"),
      midtoneInk = ink("midtones"),
      highlightInk = ink("highlights"),
    )
  }

  private fun convertLegacyMask6(o: JSONObject?): List<MaskOp> {
    if (o == null) return emptyList()
    val strokes = o.optJSONArray("ops") ?: o.optJSONArray("strokes") ?: return emptyList()
    return buildList {
      for (i in 0 until strokes.length()) {
        val op = strokes.optJSONObject(i) ?: continue
        when (op.optString("type")) {
          "brush" -> {
            val pts = op.optJSONArray("pts") ?: JSONArray()
            add(
              MaskOp.BrushStroke(
                restore = op.optBoolean("restore", false),
                diameterPercent = op.optDouble("size", 12.0).toFloat(),
                softnessPercent = op.optDouble("softness", 35.0).toFloat(),
                opacityPercent = op.optDouble("opacity", 100.0).toFloat(),
                points =
                  List(pts.length()) { j ->
                    val p = pts.getJSONObject(j)
                    NormalizedPoint(p.optDouble("x").toFloat(), p.optDouble("y").toFloat())
                  },
              ),
            )
          }
          "poly" -> {
            val pts = op.optJSONArray("pts") ?: JSONArray()
            add(
              MaskOp.Polygon(
                keepInside = op.optBoolean("keep", true),
                points =
                  List(pts.length()) { j ->
                    val p = pts.getJSONObject(j)
                    NormalizedPoint(p.optDouble("x").toFloat(), p.optDouble("y").toFloat())
                  },
                featherPercent = op.optDouble("feather", 0.0).toFloat(),
              ),
            )
          }
          "invert" -> add(MaskOp.Invert)
        }
      }
    }
  }

  private fun convertLegacyMaterial6(o: JSONObject?): MaterialTreatmentState {
    if (o == null) return MaterialTreatmentState()
    return MaterialTreatmentState(
      effect = MaterialEffectType.fromLegacy(o.optString("effect", "none")),
      darkArgb = parseCssColor(o.opt("dark")) ?: 0xFF210E2C.toInt(),
      lightArgb = parseCssColor(o.opt("light")) ?: 0xFFE9C88B.toInt(),
      strength = o.optDouble("strength", 100.0).toFloat(),
      grain = o.optDouble("grain", 0.0).toFloat(),
      vignette = o.optDouble("vignette", 0.0).toFloat(),
      posterLevels = o.optInt("posterLevels", 5).coerceIn(2, 16),
    )
  }

  private fun convertLegacyOpt7(o: JSONObject?): OpticalGradeState {
    if (o == null) return OpticalGradeState()
    fun curve(arr: JSONArray?): List<CurvePoint> {
      if (arr == null || arr.length() < 2) return OpticalGradeState.defaultCurve()
      return List(arr.length()) { i ->
        val p = arr.getJSONArray(i)
        CurvePoint(p.getDouble(0).toFloat(), p.getDouble(1).toFloat())
      }
    }
    return OpticalGradeState(
      masterCurve = curve(o.optJSONArray("curveMaster")),
      redCurve = curve(o.optJSONArray("curveR")),
      greenCurve = curve(o.optJSONArray("curveG")),
      blueCurve = curve(o.optJSONArray("curveB")),
      exposure = o.optDouble("exposure", 0.0).toFloat(),
      contrast = o.optDouble("contrast", 0.0).toFloat(),
      shadows = o.optDouble("shadows", 0.0).toFloat(),
      highlights = o.optDouble("highlights", 0.0).toFloat(),
      blacks = o.optDouble("blacks", 0.0).toFloat(),
      whites = o.optDouble("whites", 0.0).toFloat(),
      temperature = o.optDouble("temp", 0.0).toFloat(),
      tint = o.optDouble("tint", 0.0).toFloat(),
      vibrance = o.optDouble("vibrance", 0.0).toFloat(),
      saturation = o.optDouble("sat", 0.0).toFloat(),
      sharpness = o.optDouble("sharp", 0.0).toFloat(),
      halftone = o.optDouble("halftone", 0.0).toFloat(),
      dotSize = o.optDouble("dotSize", 8.0).toFloat(),
      threshold = o.optDouble("threshold", 0.0).toFloat(),
      thresholdLevel = o.optDouble("threshLevel", 128.0).toFloat(),
      gradientMapMix = o.optDouble("gradMix", 0.0).toFloat(),
      darkArgb = parseCssColor(o.opt("dark")) ?: 0xFF180E29.toInt(),
      midArgb = parseCssColor(o.opt("mid")) ?: 0xFF9B425E.toInt(),
      lightArgb = parseCssColor(o.opt("light")) ?: 0xFFF3D8A0.toInt(),
      grainAmount = o.optDouble("grain", 0.0).toFloat(),
      vignetteAmount = o.optDouble("vignette", 0.0).toFloat(),
    )
  }

  private fun convertLegacySorcery(o: JSONObject): TypographicSorceryState {
    val letters = o.optJSONObject("letters")
    val map =
      buildMap {
        if (letters != null) {
          val keys = letters.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            val idx = k.toIntOrNull() ?: continue
            val lo = letters.optJSONObject(k) ?: continue
            put(
              idx,
              GraphemeOverride(
                offsetX = lo.optDouble("dx", 0.0).toFloat(),
                offsetY = lo.optDouble("dy", 0.0).toFloat(),
                angleDeg = lo.optDouble("rot", 0.0).toFloat(),
                scalePercent = lo.optDouble("scale", 100.0).toFloat(),
                opacityPercent = lo.optDouble("opacity", 100.0).toFloat(),
                colorArgb = parseCssColor(lo.opt("color")),
              ),
            )
          }
        }
      }
    return TypographicSorceryState(
      pathMode = TextPathMode.fromLegacy(o.optString("pathMode", "straight")),
      bendDeg = o.optDouble("bend", 100.0).toFloat(),
      radiusPx = o.optDouble("radius", 250.0).toFloat().coerceAtLeast(10f),
      waveCycles = o.optInt("waves", 1).coerceIn(1, 12),
      letterTiltDeg = o.optDouble("letterTilt", 0.0).toFloat(),
      stretchPercent = o.optDouble("stretch", 100.0).toFloat().coerceIn(20f, 300f),
      slantDeg = o.optDouble("slant", 0.0).toFloat().coerceIn(-60f, 60f),
      perGrapheme = map,
    )
  }

  private fun detectFormat(root: JSONObject): String =
    when {
      root.optString("format") == "callilathe-x-archive" -> FORMAT_NATIVE_ARCHIVE
      root.has("book9") || root.has("compendium-book-1") || root.has("data") ||
        root.optString("app").contains("Callilathe", ignoreCase = true) && root.has("data") -> FORMAT_EDITION_018_DUMP
      root.has("layers") && (root.has("width") || root.has("w") || root.has("bg") || root.has("title")) -> FORMAT_SINGLE_LEGACY_PROJECT
      else -> FORMAT_UNKNOWN
    }

  private fun extractArrayOrMap(value: Any?): JSONArray =
    when (value) {
      is JSONArray -> value
      is JSONObject -> {
        val arr = JSONArray()
        val keys = value.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val item = value.get(k)
          if (item is JSONObject && !item.has("name")) item.put("name", k)
          arr.put(item)
        }
        arr
      }
      else -> JSONArray()
    }

  private fun decodeDataUrlBytes(raw: String?): ByteArray? {
    if (raw.isNullOrBlank()) return null
    val comma = raw.indexOf(',')
    val b64 = if (raw.startsWith("data:") && comma > 0) raw.substring(comma + 1) else raw
    return runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()?.takeIf { it.isNotEmpty() }
  }

  private fun mapLegacyVaultCategory(raw: String): VaultCategory =
    when {
      raw.contains("png", true) -> VaultCategory.PNG
      raw.contains("tex", true) -> VaultCategory.TEXTURES
      raw.contains("photo", true) -> VaultCategory.PHOTOGRAPHS
      raw.contains("orn", true) -> VaultCategory.ORNAMENTS
      raw.contains("logo", true) -> VaultCategory.LOGOS
      else -> VaultCategory.OTHER
    }

  private fun parseCssColor(value: Any?): Int? {
    if (value is Int) return value
    if (value is Long) return value.toInt()
    val s = value?.toString()?.trim()?.ifBlank { null } ?: return null
    if (s.startsWith("#")) {
      return runCatching { Color.parseColor(s) }.getOrNull()
    }
    if (s.startsWith("rgb", ignoreCase = true)) {
      val nums = Regex("[-+]?[0-9]*\\.?[0-9]+").findAll(s).map { it.value.toFloat() }.toList()
      if (nums.size >= 3) {
        val r = nums[0].toInt().coerceIn(0, 255)
        val g = nums[1].toInt().coerceIn(0, 255)
        val b = nums[2].toInt().coerceIn(0, 255)
        val a = if (nums.size >= 4) (nums[3].let { if (it <= 1f) (it * 255f).toInt() else it.toInt() }).coerceIn(0, 255) else 255
        return Color.argb(a, r, g, b)
      }
    }
    return null
  }

  private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

  companion object {
    private const val FORMAT_NATIVE_ARCHIVE = "native_archive"
    private const val FORMAT_EDITION_018_DUMP = "edition_018_dump"
    private const val FORMAT_SINGLE_LEGACY_PROJECT = "single_legacy_project"
    private const val FORMAT_UNKNOWN = "unknown"
  }
}
