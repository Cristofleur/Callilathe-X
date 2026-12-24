package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ProsceniumBoard
import com.example.domain.model.ProsceniumCellContent
import com.example.domain.model.ProsceniumCropRatio
import com.example.domain.model.ProsceniumFrameSimulation
import com.example.domain.model.ProsceniumPost
import com.example.domain.model.ProsceniumPriorTile
import com.example.domain.model.ProsceniumSlide
import com.example.domain.proscenium.ProsceniumEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.roundToInt

data class ProsceniumExportResult(
  val entryCount: Int,
  val mediaCount: Int,
  val releaseOrderTitles: List<String>,
  val projectedTopRowLabels: List<String>,
  val manifestSha256: String,
  val missingSourceWarnings: List<String>,
)

/**
 * Offline persistence & local ZIP rehearsal exporter for M1 Proscenium.
 * Stores board JSON atomically inside `filesDir/proscenium/` with zero Room migration risk.
 */
class ProsceniumRepository(
  private val context: Context,
  private val assetRepo: AssetStorageRepository,
) {
  private val boardsDir = File(context.filesDir, "proscenium").apply { mkdirs() }
  private val defaultBoardFile = File(boardsDir, "active_board.json")

  suspend fun loadOrCreateBoard(
    linkedDocId: String? = null,
    linkedDocUpdatedAt: Long? = null,
  ): ProsceniumBoard = withContext(Dispatchers.IO) {
    if (defaultBoardFile.exists()) {
      runCatching { ProsceniumEngine.decodeBoard(defaultBoardFile.readText(Charsets.UTF_8)) }.getOrNull()?.let {
        return@withContext it
      }
    }
    ProsceniumEngine.createDefaultProofBoard(linkedDocId, linkedDocUpdatedAt)
  }

  suspend fun saveBoard(board: ProsceniumBoard) = withContext(Dispatchers.IO) {
    val stamped = board.copy(updatedAt = System.currentTimeMillis())
    val bytes = ProsceniumEngine.encodeBoard(stamped).toByteArray(Charsets.UTF_8)
    val tmp = File(boardsDir, "${defaultBoardFile.name}.tmp.${System.nanoTime()}")
    FileOutputStream(tmp).use { fos ->
      fos.write(bytes)
      fos.fd.sync()
    }
    if (!tmp.renameTo(defaultBoardFile)) {
      tmp.copyTo(defaultBoardFile, overwrite = true)
      tmp.delete()
    }
  }

  /**
   * Builds the complete local rehearsal ZIP (contact sheet, numbered media in chronological
   * release order, captions & alt text file, and versioned manifest) in a temp file first.
   * Existing destination files are untouched on error or coroutine cancellation.
   */
  suspend fun exportRehearsalZipToFile(
    board: ProsceniumBoard,
    destinationFile: File,
    maxMediaEdge: Int = 1080,
    bitmapProvider: (suspend (sha256: String) -> Bitmap?)? = null,
    fallbackTypeface: Typeface? = null,
  ): Result<ProsceniumExportResult> = withContext(Dispatchers.Default) {
    val tmpZip = File(destinationFile.parentFile ?: boardsDir, "${destinationFile.name}.tmp.${System.nanoTime()}")
    try {
      destinationFile.parentFile?.mkdirs()
      val loadBmp: suspend (String) -> Bitmap? = bitmapProvider ?: { sha ->
        assetRepo.loadPreviewBitmap(sha, maxEdge = maxMediaEdge)
      }
      val missingSources = mutableListOf<String>()
      val entryHashes = linkedMapOf<String, String>()
      var mediaCount = 0

      // Use chronological order strictly for exports (Envelope, Claw, Register)
      val projection = ProsceniumEngine.projectGrid(board, board.drafts.size)

      ZipOutputStream(FileOutputStream(tmpZip)).use { zip ->
        suspend fun putBytes(name: String, bytes: ByteArray) {
          coroutineContext.ensureActive()
          zip.putNextEntry(ZipEntry(name))
          zip.write(bytes)
          zip.closeEntry()
          entryHashes[name] = PortableRecoveryManager.sha256Hex(bytes)
        }

        // 1. Numbered media in chronological release order (no UI labels, guides, or wardrobe textures)
        val postsManifest = JSONArray()
        board.drafts.forEachIndexed { idx, post ->
          coroutineContext.ensureActive()
          val num = "%02d".format(idx + 1)
          val slug = DocumentCodec.sanitizeFileName(post.title, "png").removeSuffix(".png")
          val activeSim = post.crops[post.activeRatio] ?: ProsceniumFrameSimulation()
          val targetW = if (post.activeRatio.aspect >= 1f) maxMediaEdge else (maxMediaEdge * post.activeRatio.aspect).roundToInt().coerceAtLeast(160)
          val targetH = if (post.activeRatio.aspect <= 1f) maxMediaEdge else (maxMediaEdge / post.activeRatio.aspect).roundToInt().coerceAtLeast(160)

          val slideFiles = JSONArray()
          val slidesToExport = if (post.slides.isEmpty()) {
            listOf(ProsceniumSlide(title = post.title, placeholderColorArgb = 0xFF29262B.toInt(), placeholderGlyph = "◆", altText = post.altText))
          } else {
            post.slides
          }

          var anyFocalWarning = false
          slidesToExport.forEachIndexed { sIdx, slide ->
            coroutineContext.ensureActive()
            val rawBmp = slide.assetSha256?.let { sha ->
              val loaded = loadBmp(sha)
              if (loaded == null) missingSources += "${post.title} / ${slide.title} (missing asset ${sha.take(16)})"
              loaded
            }
            val rendered = renderCleanMediaFrame(
              sourceBitmap = rawBmp,
              targetW = targetW,
              targetH = targetH,
              sim = activeSim,
              placeholderColorArgb = slide.placeholderColorArgb,
              placeholderGlyph = slide.placeholderGlyph,
              fallbackTypeface = fallbackTypeface,
            )
            if (rendered.focalWarning) anyFocalWarning = true
            try {
              val entryName =
                if (slidesToExport.size == 1) "media/${num}_$slug.png"
                else "media/${num}_s${"%02d".format(sIdx + 1)}_$slug.png"
              val baos = ByteArrayOutputStream()
              rendered.bitmap.compress(Bitmap.CompressFormat.PNG, 95, baos)
              putBytes(entryName, baos.toByteArray())
              slideFiles.put(entryName)
              mediaCount++
            } finally {
              if (!rendered.bitmap.isRecycled) rendered.bitmap.recycle()
            }
          }

          postsManifest.put(
            JSONObject()
              .put("releaseNumber", idx + 1)
              .put("id", post.id)
              .put("title", post.title)
              .put("activeRatio", post.activeRatio.label)
              .put("fitMode", activeSim.fitMode.name)
              .put("sourceDocumentId", post.sourceDocumentId ?: JSONObject.NULL)
              .put("pinnedRevisionUpdatedAt", post.pinnedRevisionUpdatedAt ?: JSONObject.NULL)
              .put("focalWarning", anyFocalWarning)
              .put("files", slideFiles),
          )
        }

        // 2. Clean 3-column projected contact sheet (no selection chrome or wardrobe textures)
        val sheetBytes = renderCleanContactSheetPng(
          board = board,
          cells = projection.visibleCells,
          cellWidth = 360,
          cellHeight = 480,
          loadBmp = loadBmp,
          fallbackTypeface = fallbackTypeface,
        )
        putBytes("00_contact_sheet.png", sheetBytes)

        // 3. Captions & alt text
        val captionsBytes = ProsceniumEngine.buildCaptionsAndAltText(board).toByteArray(Charsets.UTF_8)
        putBytes("captions_and_alt_text.txt", captionsBytes)

        // 4. Versioned manifest
        val topRowLabels = projection.topRow.map(::cellLabel)
        val leavingLabels = projection.leavingVisibleRows.map { it.label }
        val hashesObj = JSONObject()
        entryHashes.forEach { (k, v) -> hashesObj.put(k, v) }
        val manifestObj =
          JSONObject()
            .put("format", "callilathe-proscenium-rehearsal")
            .put("schemaVersion", 1)
            .put("exportStatus", "MADE_LOCAL_EXPORT_NOT_PUBLISHED")
            .put("boardId", board.id)
            .put("boardName", board.name)
            .put("exportedAt", System.currentTimeMillis())
            .put("chronologicalReleaseOrder", JSONArray(board.drafts.map { it.title }))
            .put("projectedTopRow", JSONArray(topRowLabels))
            .put("leavingVisibleRows", JSONArray(leavingLabels))
            .put("pinnedPriorIds", JSONArray(board.priorTiles.filter { it.isPinned }.map { it.id }))
            .put("posts", postsManifest)
            .put("missingSourceWarnings", JSONArray(missingSources))
            .put("entrySha256", hashesObj)
        val manifestBytes = manifestObj.toString(2).toByteArray(Charsets.UTF_8)
        val manifestSha = PortableRecoveryManager.sha256Hex(manifestBytes)
        putBytes("manifest.json", manifestBytes)

        if (!tmpZip.renameTo(destinationFile)) {
          tmpZip.copyTo(destinationFile, overwrite = true)
          tmpZip.delete()
        }

        return@withContext Result.success(
          ProsceniumExportResult(
            entryCount = entryHashes.size,
            mediaCount = mediaCount,
            releaseOrderTitles = board.drafts.map { it.title },
            projectedTopRowLabels = topRowLabels,
            manifestSha256 = manifestSha,
            missingSourceWarnings = missingSources,
          ),
        )
      }
    } catch (t: Throwable) {
      tmpZip.delete()
      Result.failure(t)
    }
  }

  suspend fun exportRehearsalZipToUri(
    board: ProsceniumBoard,
    destinationUri: Uri,
    fallbackTypeface: Typeface? = null,
  ): Result<ProsceniumExportResult> = withContext(Dispatchers.IO) {
    val stagedZip = File(boardsDir, "export_stage_${System.nanoTime()}.zip")
    try {
      val result = exportRehearsalZipToFile(board, stagedZip, maxMediaEdge = 1080, fallbackTypeface = fallbackTypeface)
      val ok = result.getOrElse { return@withContext Result.failure(it) }
      val out = context.contentResolver.openOutputStream(destinationUri)
        ?: error("Cannot open destination URI for rehearsal ZIP.")
      out.use { stream ->
        stagedZip.inputStream().use { input -> input.copyTo(stream) }
      }
      Result.success(ok)
    } catch (t: Throwable) {
      Result.failure(t)
    } finally {
      stagedZip.delete()
    }
  }

  private data class RenderedFrame(val bitmap: Bitmap, val focalWarning: Boolean)

  private fun renderCleanMediaFrame(
    sourceBitmap: Bitmap?,
    targetW: Int,
    targetH: Int,
    sim: ProsceniumFrameSimulation,
    placeholderColorArgb: Int,
    placeholderGlyph: String,
    fallbackTypeface: Typeface?,
  ): RenderedFrame {
    val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    // Neutral matte backdrop for Fit/empty frames (excludes wardrobe textures & UI labels)
    canvas.drawColor(Color.BLACK)

    if (sourceBitmap != null && !sourceBitmap.isRecycled) {
      val placement = ProsceniumEngine.computeCropPlacement(
        srcWidth = sourceBitmap.width,
        srcHeight = sourceBitmap.height,
        dstWidth = targetW.toFloat(),
        dstHeight = targetH.toFloat(),
        sim = sim,
      )
      val src = Rect(
        placement.srcRect.left.roundToInt().coerceIn(0, sourceBitmap.width - 1),
        placement.srcRect.top.roundToInt().coerceIn(0, sourceBitmap.height - 1),
        placement.srcRect.right.roundToInt().coerceIn(1, sourceBitmap.width),
        placement.srcRect.bottom.roundToInt().coerceIn(1, sourceBitmap.height),
      )
      canvas.drawBitmap(sourceBitmap, src, placement.dstRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
      return RenderedFrame(out, placement.focalWarning)
    }

    // Minimal clean stand-in plate with no UI chrome
    canvas.drawColor(placeholderColorArgb)
    val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFE7D7B5.toInt()
      textAlign = Paint.Align.CENTER
      textSize = minOf(targetW, targetH) * 0.22f
      typeface = fallbackTypeface ?: Typeface.SERIF
    }
    val fm = glyphPaint.fontMetrics
    val baseline = targetH * 0.5f - (fm.ascent + fm.descent) * 0.5f
    canvas.drawText(placeholderGlyph, targetW * 0.5f, baseline, glyphPaint)
    return RenderedFrame(out, false)
  }

  private suspend fun renderCleanContactSheetPng(
    board: ProsceniumBoard,
    cells: List<ProsceniumCellContent>,
    cellWidth: Int,
    cellHeight: Int,
    loadBmp: suspend (String) -> Bitmap?,
    fallbackTypeface: Typeface?,
  ): ByteArray {
    val cols = ProsceniumEngine.COLUMNS
    val rows = ceil(cells.size / cols.toFloat()).toInt().coerceAtLeast(1)
    val pad = 16
    val sheetW = cols * cellWidth + (cols + 1) * pad
    val sheetH = rows * cellHeight + (rows + 1) * pad
    val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
    try {
      val canvas = Canvas(sheet)
      canvas.drawColor(Color.BLACK)
      val borderPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = 0xFF333333.toInt()
      }
      cells.forEachIndexed { idx, cell ->
        coroutineContext.ensureActive()
        val col = idx % cols
        val row = idx / cols
        val left = (pad + col * (cellWidth + pad)).toFloat()
        val top = (pad + row * (cellHeight + pad)).toFloat()
        when (cell) {
          is ProsceniumCellContent.DraftCell -> {
            val lead = cell.post.slides.firstOrNull()
            val bmp = lead?.assetSha256?.let { loadBmp(it) }
            val sim = cell.post.crops[cell.post.activeRatio] ?: ProsceniumFrameSimulation()
            val frame = renderCleanMediaFrame(
              sourceBitmap = bmp,
              targetW = cellWidth,
              targetH = cellHeight,
              sim = sim,
              placeholderColorArgb = lead?.placeholderColorArgb ?: 0xFF39234F.toInt(),
              placeholderGlyph = lead?.placeholderGlyph ?: "◆",
              fallbackTypeface = fallbackTypeface,
            )
            try {
              canvas.drawBitmap(frame.bitmap, left, top, null)
            } finally {
              if (!frame.bitmap.isRecycled) frame.bitmap.recycle()
            }
          }
          is ProsceniumCellContent.PriorCell -> {
            val bmp = cell.tile.assetSha256?.let { loadBmp(it) }
            val frame = renderCleanMediaFrame(
              sourceBitmap = bmp,
              targetW = cellWidth,
              targetH = cellHeight,
              sim = ProsceniumFrameSimulation(),
              placeholderColorArgb = cell.tile.placeholderColorArgb,
              placeholderGlyph = cell.tile.placeholderGlyph,
              fallbackTypeface = fallbackTypeface,
            )
            try {
              canvas.drawBitmap(frame.bitmap, left, top, null)
            } finally {
              if (!frame.bitmap.isRecycled) frame.bitmap.recycle()
            }
          }
          ProsceniumCellContent.EmptyCell -> {
            canvas.drawRect(left, top, left + cellWidth, top + cellHeight, borderPaint)
          }
        }
      }
      val baos = ByteArrayOutputStream()
      sheet.compress(Bitmap.CompressFormat.PNG, 95, baos)
      return baos.toByteArray()
    } finally {
      if (!sheet.isRecycled) sheet.recycle()
    }
  }

  private fun cellLabel(cell: ProsceniumCellContent): String =
    when (cell) {
      is ProsceniumCellContent.DraftCell -> cell.post.title
      is ProsceniumCellContent.PriorCell -> cell.tile.label
      ProsceniumCellContent.EmptyCell -> "(empty)"
    }
}
