package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.example.domain.model.BookPage
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ImageLayer
import com.example.domain.render.CompositionRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class NamedExportBitmap(
  val fileName: String,
  val bitmap: Bitmap?,
  val errorMessage: String? = null,
)

data class BatchExportReport(
  val succeededCount: Int,
  val failedCount: Int,
  val errors: List<String>,
)

class BatchExportManager(
  private val context: Context,
  private val assetRepo: AssetStorageRepository,
) {

  suspend fun exportSingleImage(
    doc: CompositionDocument,
    destinationUri: Uri,
    asJpg: Boolean,
    jpgQuality: Int,
    matteColorArgb: Int,
    transparentBackground: Boolean,
    fallbackTypeface: Typeface?,
  ): Result<String> =
    withContext(Dispatchers.Default) {
      runCatching {
        val exportDoc =
          if (asJpg || !transparentBackground) {
            doc.copy(
              isTransparent = false,
              backgroundColorArgb = if (doc.isTransparent && asJpg) matteColorArgb else doc.backgroundColorArgb,
            )
          } else {
            doc.copy(isTransparent = true)
          }

        val fullRes = loadFullResBitmapsForDocs(listOf(exportDoc))
        try {
          val rendered =
            CompositionRenderer.renderFullResBitmap(
              doc = exportDoc,
              bitmapResolver = { sha -> fullRes[sha] },
              typefaceResolver = { sha -> assetRepo.getTypeface(sha) },
              fallbackTextTypeface = fallbackTypeface,
              scale = 1f,
              useProcessedCache = false,
            )
          try {
            val out = context.contentResolver.openOutputStream(destinationUri)
              ?: error("Cannot open destination URI for writing.")
            out.use { stream ->
              val fmt = if (asJpg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
              val q = if (asJpg) jpgQuality.coerceIn(10, 100) else 100
              if (!rendered.compress(fmt, q, stream)) error("Bitmap encoding failed.")
            }
          } finally {
            if (!rendered.isRecycled) rendered.recycle()
          }
          val ext = if (asJpg) "JPG ($jpgQuality%)" else "PNG"
          "${exportDoc.widthPx}×${exportDoc.heightPx} $ext"
        } finally {
          fullRes.values.forEach { if (!it.isRecycled) it.recycle() }
        }
      }
    }

  suspend fun exportEditableProjectJson(
    doc: CompositionDocument,
    destinationUri: Uri,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val json = DocumentCodec.encode(doc)
        val out = context.contentResolver.openOutputStream(destinationUri)
          ?: error("Cannot open destination URI for project JSON.")
        out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        "${doc.title} Project JSON"
      }
    }

  suspend fun exportNamedDocumentsZip(
    items: List<Pair<String, CompositionDocument>>,
    destinationUri: Uri,
    fallbackTypeface: Typeface?,
    onProgress: (done: Int, total: Int, label: String) -> Unit = { _, _, _ -> },
  ): BatchExportReport =
    withContext(Dispatchers.Default) {
      val errors = mutableListOf<String>()
      var succeeded = 0
      val outStream = context.contentResolver.openOutputStream(destinationUri)
        ?: return@withContext BatchExportReport(0, items.size, listOf("Cannot open destination ZIP stream."))

      val loadedCache = mutableMapOf<String, Bitmap>()
      try {
        ZipOutputStream(outStream).use { zip ->
          items.forEachIndexed { idx, (rawName, doc) ->
            coroutineContext.ensureActive()
            onProgress(idx + 1, items.size, rawName)
            runCatching {
              for (l in doc.layers) {
                if (l is ImageLayer && l.visible && !loadedCache.containsKey(l.assetSha256)) {
                  assetRepo.loadFullResBitmap(l.assetSha256)?.let { loadedCache[l.assetSha256] = it }
                }
              }
              val rendered =
                CompositionRenderer.renderFullResBitmap(
                  doc = doc,
                  bitmapResolver = { sha -> loadedCache[sha] },
                  typefaceResolver = { sha -> assetRepo.getTypeface(sha) },
                  fallbackTextTypeface = fallbackTypeface,
                  scale = 1f,
                  useProcessedCache = false,
                )
              try {
                val entryName = DocumentCodec.sanitizeFileName("${"%02d".format(idx + 1)}_$rawName", "png")
                zip.putNextEntry(ZipEntry(entryName))
                val baos = ByteArrayOutputStream()
                rendered.compress(Bitmap.CompressFormat.PNG, 100, baos)
                zip.write(baos.toByteArray())
                zip.closeEntry()
                succeeded++
              } finally {
                if (!rendered.isRecycled) rendered.recycle()
              }
            }.onFailure { err ->
              errors += "$rawName: ${err.message ?: "render failure"}"
            }
          }
        }
      } finally {
        loadedCache.values.forEach { if (!it.isRecycled) it.recycle() }
      }

      BatchExportReport(
        succeededCount = succeeded,
        failedCount = errors.size,
        errors = errors,
      )
    }

  suspend fun exportBookContactSheetPng(
    pages: List<BookPage>,
    destinationUri: Uri,
    fallbackTypeface: Typeface?,
    columns: Int = 3,
    sheetCellSize: Int = 720,
    backgroundArgb: Int = 0xFF100D14.toInt(),
  ): Result<String> =
    withContext(Dispatchers.Default) {
      runCatching {
        require(pages.isNotEmpty()) { "Book has no pages." }
        val cols = columns.coerceIn(1, max(1, pages.size))
        val rows = ceil(pages.size / cols.toFloat()).toInt().coerceAtLeast(1)
        val pad = 36
        val labelH = 44
        val sheetW = cols * sheetCellSize + (cols + 1) * pad
        val sheetH = rows * (sheetCellSize + labelH) + (rows + 1) * pad
        val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val loaded = loadFullResBitmapsForDocs(pages.map { it.document })
        try {
          val canvas = Canvas(sheet)
          canvas.drawColor(backgroundArgb)
          val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0xFF514A52.toInt()
          }
          val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE7D7B5.toInt()
            textSize = 24f
            typeface = fallbackTypeface ?: Typeface.MONOSPACE
          }
          pages.forEachIndexed { i, page ->
            coroutineContext.ensureActive()
            val col = i % cols
            val row = i / cols
            val left = (pad + col * (sheetCellSize + pad)).toFloat()
            val top = (pad + row * (sheetCellSize + labelH + pad)).toFloat()
            val scale = (sheetCellSize.toFloat() / max(page.document.widthPx, page.document.heightPx).toFloat()).coerceIn(0.05f, 1f)
            val thumb =
              CompositionRenderer.renderFullResBitmap(
                doc = page.document,
                bitmapResolver = { sha -> loaded[sha] },
                typefaceResolver = { sha -> assetRepo.getTypeface(sha) },
                fallbackTextTypeface = fallbackTypeface,
                scale = scale,
                useProcessedCache = false,
              )
            try {
              val s = minOf(sheetCellSize / thumb.width.toFloat(), sheetCellSize / thumb.height.toFloat())
              val dw = thumb.width * s
              val dh = thumb.height * s
              val dx = left + (sheetCellSize - dw) / 2f
              val dy = top + (sheetCellSize - dh) / 2f
              canvas.drawBitmap(thumb, null, RectF(dx, dy, dx + dw, dy + dh), Paint(Paint.FILTER_BITMAP_FLAG))
              canvas.drawRect(left, top, left + sheetCellSize, top + sheetCellSize, borderPaint)
              canvas.drawText(page.name.take(28), left, top + sheetCellSize + 30f, textPaint)
            } finally {
              if (!thumb.isRecycled) thumb.recycle()
            }
          }
          val out = context.contentResolver.openOutputStream(destinationUri)
            ?: error("Could not open contact sheet URI.")
          out.use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
          "${sheetW}×${sheetH} Contact Sheet (${pages.size} pages)"
        } finally {
          if (!sheet.isRecycled) sheet.recycle()
          loaded.values.forEach { if (!it.isRecycled) it.recycle() }
        }
      }
    }

  suspend fun exportProcessedBitmapsZip(
    items: List<NamedExportBitmap>,
    destinationUri: Uri,
  ): BatchExportReport =
    withContext(Dispatchers.IO) {
      val errors = mutableListOf<String>()
      var ok = 0
      val out = context.contentResolver.openOutputStream(destinationUri)
        ?: return@withContext BatchExportReport(0, items.size, listOf("Cannot open ZIP destination."))
      ZipOutputStream(out).use { zip ->
        items.forEachIndexed { idx, item ->
          val bmp = item.bitmap
          if (bmp == null || bmp.isRecycled) {
            errors += "${item.fileName}: ${item.errorMessage ?: "empty result"}"
          } else {
            val name = DocumentCodec.sanitizeFileName("${"%02d".format(idx + 1)}_${item.fileName}", "png")
            zip.putNextEntry(ZipEntry(name))
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            zip.write(baos.toByteArray())
            zip.closeEntry()
            ok++
          }
        }
      }
      BatchExportReport(ok, errors.size, errors)
    }

  private suspend fun loadFullResBitmapsForDocs(docs: List<CompositionDocument>): Map<String, Bitmap> {
    val map = mutableMapOf<String, Bitmap>()
    for (doc in docs) {
      for (l in doc.layers) {
        if (l is ImageLayer && l.visible && !map.containsKey(l.assetSha256)) {
          assetRepo.loadFullResBitmap(l.assetSha256)?.let { map[l.assetSha256] = it }
        }
      }
    }
    return map
  }
}
