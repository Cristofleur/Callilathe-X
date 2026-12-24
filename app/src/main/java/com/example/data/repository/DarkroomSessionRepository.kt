package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.example.domain.dsp.ContactSheetRenderer
import com.example.domain.dsp.DarkroomSupremeEngine
import com.example.domain.model.BatchExportItemConfig
import com.example.domain.model.DarkroomSession
import com.example.domain.model.DarkroomSupremeCodec
import com.example.domain.model.ExportFormatKind
import com.example.domain.model.NegativeAsset
import com.example.domain.model.NegativeMetadata
import com.example.domain.model.PhotoFinishPreset
import com.example.domain.model.PhotoRawDecodeStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Atomic offline repository for M3 Darkroom Supreme sessions, immutable originals,
 * EXIF metadata, RAW-vs-preview detection, finishes, `.cube` LUTs, and batch export.
 * Keeps Room schema v4 untouched (zero destructive migrations).
 */
class DarkroomSessionRepository(private val context: Context) {

  private val rootDir: File get() = File(context.filesDir, "darkroom").apply { mkdirs() }
  private val originalsDir: File get() = File(rootDir, "originals").apply { mkdirs() }
  private val sessionFile: File get() = File(rootDir, "active_session.json")

  private val rawExtensions = setOf("dng", "raw", "cr2", "cr3", "nef", "nrw", "arw", "raf", "orf", "rw2", "pef")

  suspend fun loadOrCreateSession(): DarkroomSession = withContext(Dispatchers.IO) {
    if (sessionFile.exists()) {
      val parsed = runCatching { DarkroomSupremeCodec.decodeSession(sessionFile.readText()).getOrNull() }.getOrNull()
      if (parsed != null) return@withContext parsed
    }
    val initial = DarkroomSession(
      id = UUID.randomUUID().toString(),
      title = "Darkroom Session",
      finishes = defaultFinishes(),
    )
    saveSessionAtomic(initial)
    initial
  }

  suspend fun saveSessionAtomic(session: DarkroomSession) = withContext(Dispatchers.IO) {
    val tmp = File(rootDir, "active_session.json.tmp")
    val json = DarkroomSupremeCodec.encodeSession(session)
    tmp.writeText(json, Charsets.UTF_8)
    if (!tmp.renameTo(sessionFile)) {
      sessionFile.writeText(json, Charsets.UTF_8)
      tmp.delete()
    }
  }

  /**
   * Ingests a local photograph without mutating or overwriting the source file.
   * Preserves original bytes under `files/darkroom/originals/<sha256>.orig` and extracts EXIF.
   */
  suspend fun ingestOriginalUri(uri: Uri, groupLabel: String = "Sitting A"): Result<NegativeAsset> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.contentResolver
        val fileName = resolveDisplayName(uri) ?: "frame_${System.currentTimeMillis()}.jpg"
        val mime = resolver.getType(uri) ?: guessMime(fileName)
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
          ?: error("Could not read selected file.")
        ingestOriginalBytes(bytes, fileName, mime, groupLabel)
      }
    }

  suspend fun ingestOriginalBytes(
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
    groupLabel: String = "Sitting A",
  ): NegativeAsset = withContext(Dispatchers.IO) {
    val sha = sha256Hex(bytes)
    val destFile = File(originalsDir, "$sha.orig")
    if (!destFile.exists()) {
      val tmp = File(originalsDir, "$sha.tmp")
      tmp.writeBytes(bytes)
      if (!tmp.renameTo(destFile)) {
        destFile.writeBytes(bytes)
        tmp.delete()
      }
    }

    val ext = fileName.substringAfterLast('.', "").lowercase()
    val isRawContainer = ext in rawExtensions || mimeType.contains("raw", ignoreCase = true) || mimeType.contains("dng", ignoreCase = true)

    val exif = runCatching { ExifInterface(ByteArrayInputStream(bytes)) }.getOrNull()
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val decodeOk = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }.isSuccess
    val canDecodeDirectly = decodeOk && bounds.outWidth > 0 && bounds.outHeight > 0

    val decodeStatus = when {
      isRawContainer && canDecodeDirectly -> PhotoRawDecodeStatus.RAW_EMBEDDED_PREVIEW_ONLY
      isRawContainer && !canDecodeDirectly -> PhotoRawDecodeStatus.RAW_UNSUPPORTED_RESEARCH
      else -> PhotoRawDecodeStatus.STANDARD_RASTER
    }

    val meta = NegativeMetadata(
      mimeType = mimeType,
      originalFileName = fileName,
      byteSize = bytes.size.toLong(),
      widthPx = bounds.outWidth.coerceAtLeast(0),
      heightPx = bounds.outHeight.coerceAtLeast(0),
      exifOrientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ?: ExifInterface.ORIENTATION_NORMAL,
      cameraMake = exif?.getAttribute(ExifInterface.TAG_MAKE),
      cameraModel = exif?.getAttribute(ExifInterface.TAG_MODEL),
      lensModel = exif?.getAttribute(ExifInterface.TAG_LENS_MODEL),
      focalLengthMm = exif?.getAttribute(ExifInterface.TAG_FOCAL_LENGTH),
      aperture = exif?.getAttribute(ExifInterface.TAG_F_NUMBER),
      shutterSpeed = exif?.getAttribute(ExifInterface.TAG_EXPOSURE_TIME),
      isoSpeed = exif?.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY),
      dateTaken = exif?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
      colorSpaceLabel = exif?.getAttribute(ExifInterface.TAG_COLOR_SPACE) ?: "sRGB / Untagged SDR",
      decodeStatus = decodeStatus,
      decodeDetail = decodeStatus.note,
    )

    NegativeAsset(
      displayName = fileName.substringBeforeLast('.').ifEmpty { fileName },
      assetSha256 = sha,
      groupLabel = groupLabel,
      metadata = meta,
    )
  }

  fun originalFileFor(sha256: String): File = File(originalsDir, "$sha256.orig")

  fun decodeOriginalBitmap(sha256: String, maxLongEdgePx: Int = 2048, orientation: Int = ExifInterface.ORIENTATION_NORMAL): Bitmap? {
    val file = originalFileFor(sha256)
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxLongEdgePx * 2) {
      sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
      inSampleSize = sample
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
    return applyExifOrientation(bmp, orientation)
  }

  suspend fun exportBatchZip(
    session: DarkroomSession,
    configs: List<BatchExportItemConfig>,
    outputStream: OutputStream,
    includeContactSheet: Boolean = true,
  ): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      var exported = 0
      val contactItems = mutableListOf<Pair<NegativeAsset, Bitmap>>()
      ZipOutputStream(outputStream).use { zos ->
        configs.forEach { cfg ->
          val neg = session.negatives.firstOrNull { it.id == cfg.negativeId } ?: return@forEach
          val src = decodeOriginalBitmap(neg.assetSha256, maxLongEdgePx = cfg.maxLongEdgePx, orientation = neg.metadata.exifOrientation)
            ?: return@forEach
          val rendered = DarkroomSupremeEngine.renderForExport(src, neg.recipe, maxLongEdgePx = cfg.maxLongEdgePx)
          try {
            val stem = cfg.fileNameStem.ifBlank { neg.displayName }.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val entryName = "${stem}.${cfg.format.extension}"
            zos.putNextEntry(ZipEntry(entryName))
            val compressFmt = when (cfg.format) {
              ExportFormatKind.PNG -> Bitmap.CompressFormat.PNG
              ExportFormatKind.JPEG -> Bitmap.CompressFormat.JPEG
              ExportFormatKind.WEBP -> Bitmap.CompressFormat.WEBP
            }
            rendered.bitmap.compress(compressFmt, cfg.jpegQuality.coerceIn(50, 100), zos)
            zos.closeEntry()
            exported++
            if (includeContactSheet) {
              contactItems += neg to Bitmap.createScaledBitmap(rendered.bitmap, 280, maxOf(1, (rendered.bitmap.height * 280f / rendered.bitmap.width).toInt()), true)
            }
          } finally {
            if (!rendered.bitmap.isRecycled) rendered.bitmap.recycle()
            if (!src.isRecycled) src.recycle()
          }
        }
        if (includeContactSheet && contactItems.isNotEmpty()) {
          val sheet = ContactSheetRenderer.render(session.title, contactItems)
          zos.putNextEntry(ZipEntry("contact_sheet.png"))
          sheet.compress(Bitmap.CompressFormat.PNG, 100, zos)
          zos.closeEntry()
          sheet.recycle()
          contactItems.forEach { (_, b) -> if (!b.isRecycled) b.recycle() }
        }
      }
      exported
    }
  }

  private fun applyExifOrientation(bmp: Bitmap, orientation: Int): Bitmap {
    val m = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
      else -> return bmp
    }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also {
      if (it !== bmp && !bmp.isRecycled) bmp.recycle()
    }
  }

  private fun resolveDisplayName(uri: Uri): String? =
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    }.getOrNull()

  private fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "png" -> "image/png"
    "webp" -> "image/webp"
    "dng" -> "image/x-adobe-dng"
    "raw", "cr2", "cr3", "nef", "arw" -> "image/x-raw"
    else -> "image/jpeg"
  }

  private fun sha256Hex(bytes: ByteArray): String {
    val md = MessageDigest.getInstance("SHA-256")
    return md.digest(bytes).joinToString("") { "%02x".format(it) }
  }

  companion object {
    fun defaultFinishes(): List<PhotoFinishPreset> = listOf(
      PhotoFinishPreset(
        id = "finish_velvet_incision",
        name = "Velvet Incision",
        description = "Cool obsidian shadows, subtle halation, warm Incision of Light.",
        effects = listOf(
          com.example.domain.model.OpticalEffectNode(
            kind = com.example.domain.model.OpticalEffectKind.SPLIT_TONE,
            intensity = 42f,
            params = mapOf("shadowHue" to 255f, "highlightHue" to 38f, "balance" to -0.05f),
          ),
          com.example.domain.model.OpticalEffectNode(
            kind = com.example.domain.model.OpticalEffectKind.INCISION_OF_LIGHT,
            intensity = 35f,
            params = mapOf("angleDeg" to 28f, "position" to 0.48f, "width" to 0.14f),
          ),
          com.example.domain.model.OpticalEffectNode(
            kind = com.example.domain.model.OpticalEffectKind.GRAIN,
            intensity = 22f,
            params = mapOf("size" to 1f),
          ),
        ),
      ),
      PhotoFinishPreset(
        id = "finish_silver_plate",
        name = "Silver Plate",
        description = "Subtle vignette, diffusion bloom, and fine archival grain.",
        effects = listOf(
          com.example.domain.model.OpticalEffectNode(
            kind = com.example.domain.model.OpticalEffectKind.DIFFUSION,
            intensity = 28f,
          ),
          com.example.domain.model.OpticalEffectNode(
            kind = com.example.domain.model.OpticalEffectKind.VIGNETTE,
            intensity = 38f,
            params = mapOf("softness" to 0.7f),
          ),
          com.example.domain.model.OpticalEffectNode(
            kind = com.example.domain.model.OpticalEffectKind.GRAIN,
            intensity = 30f,
            params = mapOf("size" to 1f),
          ),
        ),
      ),
    )
  }
}
