package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import com.example.data.local.AssetDao
import com.example.data.local.AssetEntity
import com.example.data.local.FontDao
import com.example.data.local.FontEntity
import com.example.domain.font.SfntParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class FontBatchImportResult(
  val importedCount: Int,
  val duplicateCount: Int,
  val failedCount: Int,
  val lastImported: FontEntity? = null,
)

data class StorageBreakdown(
  val assetsBytes: Long,
  val fontsBytes: Long,
  val cacheBytes: Long,
  val assetsCount: Int,
  val fontsCount: Int,
) {
  val totalBytes: Long get() = assetsBytes + fontsBytes + cacheBytes
}

class AssetStorageRepository(
  private val context: Context,
  private val assetDao: AssetDao,
  private val fontDao: FontDao,
) {
  private val assetsDir = File(context.filesDir, "assets").apply { mkdirs() }
  private val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
  private val thumbnailsDir = File(context.filesDir, "thumbnails").apply { mkdirs() }

  private val previewBitmapCache =
    object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

  private val typefaceCache = LruCache<String, Typeface>(96)

  val allFonts: Flow<List<FontEntity>> = fontDao.observeAllFonts()

  suspend fun importImageUri(uri: Uri): Result<AssetEntity> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.contentResolver
        val originalName = queryDisplayName(uri) ?: "Imported Image"
        val exifOrientation =
          resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
              ExifInterface.TAG_ORIENTATION,
              ExifInterface.ORIENTATION_NORMAL,
            )
          } ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, bounds)
        }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
          "Selected file could not be decoded as an image."
        }

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_STORED_IMAGE_EDGE)
        val decodeOpts =
          BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = false
          }
        val decoded =
          resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
          } ?: error("Failed to read image bytes.")

        val normalized = applyExifOrientation(decoded, exifOrientation)
        if (normalized !== decoded) {
          decoded.recycle()
        }

        try {
          saveBitmapBytesInternal(originalName = originalName, bitmap = normalized)
        } finally {
          if (!normalized.isRecycled) normalized.recycle()
        }
      }
    }

  suspend fun saveGeneratedBitmapAsAsset(
    name: String,
    bitmap: Bitmap,
  ): AssetEntity =
    withContext(Dispatchers.IO) {
      saveBitmapBytesInternal(originalName = name, bitmap = bitmap)
    }

  suspend fun importRawImageBytes(
    originalName: String,
    bytes: ByteArray,
  ): Result<AssetEntity> =
    withContext(Dispatchers.IO) {
      runCatching {
        val decoded =
          BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 },
          ) ?: error("Could not decode image bytes for $originalName")
        try {
          saveBitmapBytesInternal(originalName = originalName, bitmap = decoded)
        } finally {
          if (!decoded.isRecycled) decoded.recycle()
        }
      }
    }

  private suspend fun saveBitmapBytesInternal(
    originalName: String,
    bitmap: Bitmap,
  ): AssetEntity {
    val pngBytes =
      ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
      }
    val width = bitmap.width
    val height = bitmap.height
    val sha256 = sha256Hex(pngBytes)
    val existing = assetDao.getBySha256(sha256)
    val targetFile = File(assetsDir, "$sha256.png")
    if (existing != null && targetFile.exists()) {
      return existing
    }

    atomicWriteBytes(targetFile, pngBytes)
    val entity =
      AssetEntity(
        sha256 = sha256,
        originalName = originalName,
        mimeType = "image/png",
        widthPx = width,
        heightPx = height,
        filePath = targetFile.absolutePath,
        importedAt = System.currentTimeMillis(),
      )
    assetDao.insertIgnore(entity)
    return entity
  }

  suspend fun importFontUris(
    uris: List<Uri>,
    onProgress: ((done: Int, total: Int) -> Unit)? = null,
  ): FontBatchImportResult =
    withContext(Dispatchers.IO) {
      var imported = 0
      var duplicate = 0
      var failed = 0
      var lastFont: FontEntity? = null
      val batchBuffer = mutableListOf<FontEntity>()
      val resolver = context.contentResolver

      uris.forEachIndexed { idx, uri ->
        try {
          val fileName = queryDisplayName(uri) ?: "custom_font.ttf"
          val bytes =
            resolver.openInputStream(uri)?.use { input ->
              readBytesBounded(input, MAX_FONT_BYTES)
            }
          if (bytes == null || bytes.isEmpty()) {
            failed++
          } else {
            val res = importRawFontBytesInternal(fileName, bytes, batchBuffer)
            when (res.status) {
              RawFontStatus.IMPORTED -> {
                imported++
                lastFont = res.entity
              }
              RawFontStatus.DUPLICATE -> {
                duplicate++
                lastFont = res.entity
              }
              RawFontStatus.INVALID -> failed++
            }
          }
        } catch (_: Throwable) {
          failed++
        }
        if (batchBuffer.size >= 40) {
          fontDao.insertIgnoreAll(batchBuffer.toList())
          batchBuffer.clear()
        }
        onProgress?.invoke(idx + 1, uris.size)
      }
      if (batchBuffer.isNotEmpty()) {
        fontDao.insertIgnoreAll(batchBuffer.toList())
        batchBuffer.clear()
      }

      FontBatchImportResult(
        importedCount = imported,
        duplicateCount = duplicate,
        failedCount = failed,
        lastImported = lastFont,
      )
    }

  suspend fun importRawFontBytes(
    fileName: String,
    bytes: ByteArray,
    collections: List<String> = emptyList(),
  ): Result<FontEntity> =
    withContext(Dispatchers.IO) {
      runCatching {
        val metadata = SfntParser.parse(bytes, fileName)
          ?: error("Invalid SFNT font file: $fileName")
        val sha256 = sha256Hex(bytes)
        val existing = fontDao.getBySha256(sha256)
        val targetFile = File(fontsDir, "$sha256.ttf")
        if (existing != null && targetFile.exists()) {
          return@runCatching existing
        }
        atomicWriteBytes(targetFile, bytes)
        val entity =
          FontEntity(
            sha256 = sha256,
            familyName = metadata.familyName,
            styleName = metadata.styleName,
            fileName = fileName,
            filePath = targetFile.absolutePath,
            isFavorite = false,
            lastUsedAt = 0L,
            importedAt = System.currentTimeMillis(),
            collectionsJson = JSONArray(collections).toString(),
          )
        fontDao.insertIgnore(entity)
        entity
      }
    }

  private enum class RawFontStatus { IMPORTED, DUPLICATE, INVALID }
  private data class RawFontImportStep(val status: RawFontStatus, val entity: FontEntity? = null)

  private suspend fun importRawFontBytesInternal(
    fileName: String,
    bytes: ByteArray,
    batchBuffer: MutableList<FontEntity>,
  ): RawFontImportStep {
    val metadata = SfntParser.parse(bytes, fileName) ?: return RawFontImportStep(RawFontStatus.INVALID)
    val sha256 = sha256Hex(bytes)
    val existing = fontDao.getBySha256(sha256)
    val targetFile = File(fontsDir, "$sha256.ttf")
    if (existing != null && targetFile.exists()) {
      return RawFontImportStep(RawFontStatus.DUPLICATE, existing)
    }
    if (!targetFile.exists()) {
      atomicWriteBytes(targetFile, bytes)
    }
    val entity =
      FontEntity(
        sha256 = sha256,
        familyName = metadata.familyName,
        styleName = metadata.styleName,
        fileName = fileName,
        filePath = targetFile.absolutePath,
        isFavorite = false,
        lastUsedAt = 0L,
        importedAt = System.currentTimeMillis(),
      )
    batchBuffer += entity
    return RawFontImportStep(RawFontStatus.IMPORTED, entity)
  }

  suspend fun toggleFontFavorite(sha256: String, favorite: Boolean) {
    fontDao.setFavorite(sha256, favorite)
  }

  suspend fun markFontUsed(sha256: String) {
    fontDao.markUsed(sha256, System.currentTimeMillis())
  }

  suspend fun setFontCollections(sha256: String, tags: List<String>) {
    val cleaned = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    fontDao.setCollections(sha256, JSONArray(cleaned).toString())
  }

  suspend fun toggleFontCollection(sha256: String, tag: String) {
    val font = fontDao.getBySha256(sha256) ?: return
    val current = parseCollections(font.collectionsJson).toMutableList()
    if (current.contains(tag)) current.remove(tag) else current.add(tag)
    fontDao.setCollections(sha256, JSONArray(current).toString())
  }

  suspend fun exportFontsBackupJson(includeBinary: Boolean = true): String =
    withContext(Dispatchers.IO) {
      val fonts = fontDao.getAllFontsOnce()
      val arr = JSONArray()
      for (f in fonts) {
        val obj =
          JSONObject()
            .put("sha256", f.sha256)
            .put("familyName", f.familyName)
            .put("styleName", f.styleName)
            .put("fileName", f.fileName)
            .put("isFavorite", f.isFavorite)
            .put("collections", JSONArray(parseCollections(f.collectionsJson)))
        if (includeBinary) {
          val file = File(f.filePath).takeIf { it.exists() } ?: File(fontsDir, "${f.sha256}.ttf")
          if (file.exists()) {
            obj.put("base64", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
          }
        }
        arr.put(obj)
      }
      JSONObject()
        .put("format", "callilathe-font-backup")
        .put("version", 1)
        .put("count", fonts.size)
        .put("fonts", arr)
        .toString()
    }

  suspend fun getAssetFile(sha256: String): File? =
    withContext(Dispatchers.IO) {
      val dbFile = assetDao.getBySha256(sha256)?.filePath?.let(::File)
      when {
        dbFile != null && dbFile.exists() -> dbFile
        else -> File(assetsDir, "$sha256.png").takeIf { it.exists() }
      }
    }

  suspend fun loadPreviewBitmap(sha256: String, maxEdge: Int = 1536): Bitmap? =
    withContext(Dispatchers.IO) {
      val cacheKey = "$sha256:$maxEdge"
      previewBitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }
      val file = getAssetFile(sha256) ?: return@withContext null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
      val opts =
        BitmapFactory.Options().apply {
          inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@withContext null
      previewBitmapCache.put(cacheKey, bmp)
      bmp
    }

  fun getPreviewBitmapCached(sha256: String, maxEdge: Int = 1536): Bitmap? =
    previewBitmapCache.get("$sha256:$maxEdge")?.takeIf { !it.isRecycled }

  suspend fun loadFullResBitmap(sha256: String): Bitmap? =
    withContext(Dispatchers.IO) {
      val file = getAssetFile(sha256) ?: return@withContext null
      BitmapFactory.decodeFile(
        file.absolutePath,
        BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 },
      )
    }

  fun getTypeface(fontSha256: String?): Typeface? {
    if (fontSha256.isNullOrBlank()) return null
    typefaceCache.get(fontSha256)?.let { return it }
    val file = File(fontsDir, "$fontSha256.ttf")
    if (!file.exists()) return null
    return runCatching {
      Typeface.createFromFile(file).also { typefaceCache.put(fontSha256, it) }
    }.getOrNull()
  }

  suspend fun loadTypefaceAsync(fontSha256: String?): Typeface? =
    withContext(Dispatchers.IO) {
      getTypeface(fontSha256)
    }

  suspend fun writeProjectThumbnail(projectId: String, bitmap: Bitmap): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val outFile = File(thumbnailsDir, "$projectId.png")
        val bytes =
          ByteArrayOutputStream().use { baos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, baos)
            baos.toByteArray()
          }
        atomicWriteBytes(outFile, bytes)
        outFile.absolutePath
      }.getOrNull()
    }

  suspend fun computeStorageBreakdown(): StorageBreakdown =
    withContext(Dispatchers.IO) {
      val assetsFiles = assetsDir.listFiles()?.toList().orEmpty()
      val fontFiles = fontsDir.listFiles()?.toList().orEmpty()
      val thumbFiles = thumbnailsDir.listFiles()?.toList().orEmpty()
      val tempFiles = context.cacheDir.walkTopDown().filter { it.isFile }.toList()
      StorageBreakdown(
        assetsBytes = assetsFiles.sumOf { it.length() },
        fontsBytes = fontFiles.sumOf { it.length() },
        cacheBytes = thumbFiles.sumOf { it.length() } + tempFiles.sumOf { it.length() },
        assetsCount = assetsFiles.size,
        fontsCount = fontFiles.size,
      )
    }

  suspend fun clearCachesOnly() =
    withContext(Dispatchers.IO) {
      previewBitmapCache.evictAll()
      com.example.domain.render.CompositionRenderer.clearProcessedCache()
      context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }

  private fun queryDisplayName(uri: Uri): String? =
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
      }
    }.getOrNull()

  private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    var sample = 1
    while (width / sample > maxEdge || height / sample > maxEdge) {
      sample *= 2
    }
    return sample
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
        matrix.setRotate(180f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.setRotate(90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.setRotate(-90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
      else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }

  private fun readBytesBounded(input: java.io.InputStream, maxBytes: Int): ByteArray? {
    val baos = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (true) {
      val read = input.read(buffer)
      if (read < 0) break
      total += read
      if (total > maxBytes) return null
      baos.write(buffer, 0, read)
    }
    return baos.toByteArray()
  }

  private fun atomicWriteBytes(target: File, bytes: ByteArray) {
    target.parentFile?.mkdirs()
    val tmp = File(target.parentFile, "${target.name}.tmp.${System.nanoTime()}")
    FileOutputStream(tmp).use { fos ->
      fos.write(bytes)
      fos.fd.sync()
    }
    if (!tmp.renameTo(target)) {
      tmp.copyTo(target, overwrite = true)
      tmp.delete()
    }
  }

  private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

  companion object {
    private const val MAX_STORED_IMAGE_EDGE = 4096
    private const val MAX_FONT_BYTES = 32 * 1024 * 1024

    fun parseCollections(json: String): List<String> =
      runCatching {
        val arr = JSONArray(json)
        List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
      }.getOrDefault(emptyList())
  }
}
