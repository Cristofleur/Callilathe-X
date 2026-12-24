package com.example.domain.proscenium

import android.graphics.Color
import android.graphics.RectF
import com.example.domain.model.CropFitMode
import com.example.domain.model.NormalizedRect
import com.example.domain.model.ProsceniumBoard
import com.example.domain.model.ProsceniumCellContent
import com.example.domain.model.ProsceniumCropRatio
import com.example.domain.model.ProsceniumFrameSimulation
import com.example.domain.model.ProsceniumPost
import com.example.domain.model.ProsceniumPriorTile
import com.example.domain.model.ProsceniumProjection
import com.example.domain.model.ProsceniumSlide
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

data class ProsceniumCropPlacement(
  val dstRect: RectF,
  val srcRect: RectF,
  val focalWarning: Boolean,
  val isLetterboxed: Boolean,
)

/**
 * Pure, deterministic projection, crop, revision-staleness, and JSON codec engine for M1 Proscenium.
 * Never mutates source master documents or stretches images.
 */
object ProsceniumEngine {
  const val COLUMNS = 3
  const val SCHEMA_VERSION = 1

  fun createDefaultProofBoard(
    linkedDocId: String? = null,
    linkedDocUpdatedAt: Long? = null,
  ): ProsceniumBoard {
    val priors =
      listOf(
        ProsceniumPriorTile(id = "prior_1", label = "Prior 01 · Study", placeholderColorArgb = 0xFF281B36.toInt(), placeholderGlyph = "I"),
        ProsceniumPriorTile(id = "prior_2", label = "Prior 02 · Velvet", placeholderColorArgb = 0xFF1F222A.toInt(), placeholderGlyph = "II"),
        ProsceniumPriorTile(id = "prior_3", label = "Prior 03 · Brass", placeholderColorArgb = 0xFF33291E.toInt(), placeholderGlyph = "III"),
        ProsceniumPriorTile(id = "prior_4", label = "Prior 04 · Pearl", placeholderColorArgb = 0xFF2A282D.toInt(), placeholderGlyph = "IV"),
        ProsceniumPriorTile(id = "prior_5", label = "Prior 05 · Lace", placeholderColorArgb = 0xFF321A2B.toInt(), placeholderGlyph = "V"),
        ProsceniumPriorTile(id = "prior_6", label = "Prior 06 · Ink", placeholderColorArgb = 0xFF18151C.toInt(), placeholderGlyph = "VI"),
      )

    val envelope =
      ProsceniumPost(
        id = "draft_envelope",
        title = "Sealed Envelope",
        roleKey = "envelope",
        caption = "The invitation is sealed. Wait before turning the page.",
        altText = "Sample stand-in card representing a sealed envelope.",
        credits = "Study draft — not published",
        activeRatio = ProsceniumCropRatio.PORTRAIT_3_4,
        slides = listOf(
          ProsceniumSlide(id = "env_s1", title = "Envelope Front", placeholderColorArgb = 0xFF3A1E3D.toInt(), placeholderGlyph = "✉", altText = "Front seal study"),
          ProsceniumSlide(id = "env_s2", title = "Wax Detail", placeholderColorArgb = 0xFF4F1435.toInt(), placeholderGlyph = "✦", altText = "Wax detail close-up"),
        ),
        sourceDocumentId = linkedDocId,
        pinnedRevisionUpdatedAt = linkedDocUpdatedAt,
      )

    val claw =
      ProsceniumPost(
        id = "draft_claw",
        title = "Claw Holding Cash",
        roleKey = "claw",
        caption = "Second disclosure: the claw holding banknotes.",
        altText = "Sample stand-in card representing a gloved claw holding banknotes.",
        credits = "Study draft — not published",
        activeRatio = ProsceniumCropRatio.PORTRAIT_3_4,
        slides = listOf(
          ProsceniumSlide(id = "claw_s1", title = "Claw Study", placeholderColorArgb = 0xFF4A1332.toInt(), placeholderGlyph = "⚜", altText = "Claw holding folded notes"),
        ),
      )

    val register =
      ProsceniumPost(
        id = "draft_register",
        title = "Ornate Cash Register",
        roleKey = "register",
        caption = "Third disclosure: the ornate register reveals the whole mechanism.",
        altText = "Sample stand-in card representing an ornate vintage cash register.",
        credits = "Study draft — not published",
        activeRatio = ProsceniumCropRatio.PORTRAIT_3_4,
        slides = listOf(
          ProsceniumSlide(id = "reg_s1", title = "Register Key", placeholderColorArgb = 0xFF3D311E.toInt(), placeholderGlyph = "◈", altText = "Ornate brass register facade"),
        ),
      )

    return ProsceniumBoard(
      schemaVersion = SCHEMA_VERSION,
      id = "board_black_lace_payroll",
      name = "BLACK LACE PAYROLL",
      visibleRowCount = 2,
      priorTiles = priors,
      drafts = listOf(envelope, claw, register),
      activeStep = 0,
      isEmptyBoard = false,
      updatedAt = System.currentTimeMillis(),
    )
  }

  /**
   * Projects the 3-column wall at release step [step] (0 = Before, 1 = Post 1, 2 = Post 2, 3 = Post 3).
   *
   * Chronological draft releases `[Envelope, Claw, Register]` enter at the first unpinned slot,
   * shifting older unpinned posts rightward/downward so the newest release appears top-left.
   * After all 3 releases on an unpinned board, top row reads `[Register, Claw, Envelope]`.
   * Pinned prior tiles remain fixed in their original index.
   */
  fun projectGrid(board: ProsceniumBoard, step: Int = board.activeStep): ProsceniumProjection {
    val clampedStep = step.coerceIn(0, board.drafts.size)
    val visibleCount = (board.visibleRowCount.coerceAtLeast(1)) * COLUMNS
    val priors = if (board.isEmptyBoard) emptyList() else board.priorTiles

    // Released drafts newest-first (so step 3 yields [Register(3), Claw(2), Envelope(1)])
    val releasedNewestFirst =
      board.drafts
        .take(clampedStep)
        .mapIndexed { idx, post -> ProsceniumCellContent.DraftCell(releaseNumber = idx + 1, post = post) }
        .asReversed()

    val pinnedSlots = mutableMapOf<Int, ProsceniumCellContent.PriorCell>()
    val unpinnedPriors = mutableListOf<ProsceniumCellContent.PriorCell>()
    priors.forEachIndexed { idx, tile ->
      val cell = ProsceniumCellContent.PriorCell(idx, tile)
      if (tile.isPinned) {
        pinnedSlots[idx] = cell
      } else {
        unpinnedPriors += cell
      }
    }

    val unpinnedQueue = ArrayDeque<ProsceniumCellContent>()
    releasedNewestFirst.forEach { unpinnedQueue.addLast(it) }
    unpinnedPriors.forEach { unpinnedQueue.addLast(it) }

    val totalSlots = max(visibleCount, pinnedSlots.keys.maxOrNull()?.plus(1) ?: 0)
    val allVisible = mutableListOf<ProsceniumCellContent>()
    for (slot in 0 until totalSlots) {
      val pinned = pinnedSlots[slot]
      if (pinned != null) {
        allVisible += pinned
      } else if (unpinnedQueue.isNotEmpty()) {
        allVisible += unpinnedQueue.removeFirst()
      } else {
        allVisible += ProsceniumCellContent.EmptyCell
      }
    }

    val shown = allVisible.take(visibleCount)
    val leaving =
      buildList {
        // Any unpinned prior pushed past visibleCount
        allVisible.drop(visibleCount).forEach { cell ->
          if (cell is ProsceniumCellContent.PriorCell) add(cell.tile)
        }
        while (unpinnedQueue.isNotEmpty()) {
          val rem = unpinnedQueue.removeFirst()
          if (rem is ProsceniumCellContent.PriorCell) add(rem.tile)
        }
      }

    return ProsceniumProjection(
      step = clampedStep,
      columns = COLUMNS,
      visibleCells = shown,
      topRow = shown.take(COLUMNS),
      leavingVisibleRows = leaving,
    )
  }

  /** Reorders draft posts without altering any post's carousel slide order. */
  fun reorderDraftPost(board: ProsceniumBoard, fromIndex: Int, toIndex: Int): ProsceniumBoard {
    if (fromIndex !in board.drafts.indices || toIndex !in board.drafts.indices || fromIndex == toIndex) {
      return board
    }
    val mutable = board.drafts.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return board.copy(drafts = mutable, updatedAt = System.currentTimeMillis())
  }

  /** Reorders carousel slides within one post without changing the board's release order. */
  fun reorderSlideInPost(post: ProsceniumPost, fromIndex: Int, toIndex: Int): ProsceniumPost {
    if (fromIndex !in post.slides.indices || toIndex !in post.slides.indices || fromIndex == toIndex) {
      return post
    }
    val mutable = post.slides.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return post.copy(slides = mutable)
  }

  /** Updates only [ratio]'s independent crop settings, leaving all other ratios untouched. */
  fun updateCropForRatio(
    post: ProsceniumPost,
    ratio: ProsceniumCropRatio,
    simulation: ProsceniumFrameSimulation,
  ): ProsceniumPost {
    val updated = post.crops.toMutableMap()
    updated[ratio] = simulation.copy(
      offsetX = simulation.offsetX.coerceIn(-1f, 1f),
      offsetY = simulation.offsetY.coerceIn(-1f, 1f),
      zoom = simulation.zoom.coerceIn(1f, 3f),
    )
    return post.copy(crops = updated)
  }

  fun togglePriorPin(board: ProsceniumBoard, priorTileId: String): ProsceniumBoard =
    board.copy(
      priorTiles = board.priorTiles.map { if (it.id == priorTileId) it.copy(isPinned = !it.isPinned) else it },
      updatedAt = System.currentTimeMillis(),
    )

  /**
   * Computes non-stretching aspect-preserving source/destination rectangles for rendering a media
   * bitmap into a target frame of [ratio]. Sets [ProsceniumCropPlacement.focalWarning] if any part
   * of [ProsceniumFrameSimulation.focalRegion] is clipped out of view.
   */
  fun computeCropPlacement(
    srcWidth: Int,
    srcHeight: Int,
    dstWidth: Float,
    dstHeight: Float,
    sim: ProsceniumFrameSimulation,
  ): ProsceniumCropPlacement {
    val sw = max(1, srcWidth).toFloat()
    val sh = max(1, srcHeight).toFloat()
    val dw = max(1f, dstWidth)
    val dh = max(1f, dstHeight)
    val srcAspect = sw / sh
    val dstAspect = dw / dh

    if (sim.fitMode == CropFitMode.FIT) {
      val scale = min(dw / sw, dh / sh)
      val rw = sw * scale
      val rh = sh * scale
      val left = (dw - rw) / 2f
      val top = (dh - rh) / 2f
      return ProsceniumCropPlacement(
        dstRect = RectF(left, top, left + rw, top + rh),
        srcRect = RectF(0f, 0f, sw, sh),
        focalWarning = false,
        isLetterboxed = (rw < dw - 0.5f) || (rh < dh - 0.5f),
      )
    }

    // FILL mode: crop source window preserving exact aspect ratio (never stretches)
    val zoom = sim.zoom.coerceIn(1f, 3f)
    val baseCropW: Float
    val baseCropH: Float
    if (srcAspect > dstAspect) {
      baseCropH = sh
      baseCropW = sh * dstAspect
    } else {
      baseCropW = sw
      baseCropH = sw / dstAspect
    }
    val cropW = (baseCropW / zoom).coerceAtMost(sw)
    val cropH = (baseCropH / zoom).coerceAtMost(sh)
    val maxSlackX = max(0f, sw - cropW)
    val maxSlackY = max(0f, sh - cropH)
    val left = (maxSlackX * 0.5f) + (sim.offsetX.coerceIn(-1f, 1f) * maxSlackX * 0.5f)
    val top = (maxSlackY * 0.5f) + (sim.offsetY.coerceIn(-1f, 1f) * maxSlackY * 0.5f)
    val srcRect = RectF(left, top, left + cropW, top + cropH)

    val focal = sim.focalRegion?.clamped()
    val focalWarning =
      if (focal != null) {
        val fx0 = focal.left * sw
        val fy0 = focal.top * sh
        val fx1 = focal.right * sw
        val fy1 = focal.bottom * sh
        fx0 < srcRect.left - 0.5f || fy0 < srcRect.top - 0.5f || fx1 > srcRect.right + 0.5f || fy1 > srcRect.bottom + 0.5f
      } else {
        false
      }

    return ProsceniumCropPlacement(
      dstRect = RectF(0f, 0f, dw, dh),
      srcRect = srcRect,
      focalWarning = focalWarning,
      isLetterboxed = false,
    )
  }

  fun isPostRevisionStale(post: ProsceniumPost, latestDocUpdatedAt: Long?): Boolean {
    val pinned = post.pinnedRevisionUpdatedAt ?: return false
    val latest = latestDocUpdatedAt ?: return false
    return latest > pinned
  }

  fun refreshPostRevision(post: ProsceniumPost, docId: String, docUpdatedAt: Long): ProsceniumPost =
    post.copy(sourceDocumentId = docId, pinnedRevisionUpdatedAt = docUpdatedAt)

  fun buildCaptionsAndAltText(board: ProsceniumBoard): String = buildString {
    appendLine("CALLILATHE X / PROSCENIUM — LOCAL REHEARSAL NOTES")
    appendLine("Board: ${board.name}")
    appendLine("Status: MADE (Local export only — NOT published or synchronized)")
    appendLine("Chronological Release Order:")
    board.drafts.forEachIndexed { idx, post ->
      appendLine()
      appendLine("${"%02d".format(idx + 1)}. ${post.title} [${post.activeRatio.label}]")
      if (post.caption.isNotBlank()) appendLine("Caption: ${post.caption}")
      if (post.altText.isNotBlank()) appendLine("Alt Text: ${post.altText}")
      if (post.credits.isNotBlank()) appendLine("Credits: ${post.credits}")
      if (post.slides.isNotEmpty()) {
        appendLine("Carousel Slides (${post.slides.size}):")
        post.slides.forEachIndexed { sIdx, slide ->
          appendLine("  - Slide ${sIdx + 1}: ${slide.title} | Alt: ${slide.altText.ifBlank { "(none)" }}")
        }
      }
      if (post.sourceDocumentId != null) {
        appendLine("Source Revision: doc=${post.sourceDocumentId}, revTs=${post.pinnedRevisionUpdatedAt ?: "unpinned"}")
      }
    }
  }

  fun encodeBoard(board: ProsceniumBoard): String {
    val root = JSONObject()
      .put("schemaVersion", board.schemaVersion)
      .put("id", board.id)
      .put("name", board.name)
      .put("visibleRowCount", board.visibleRowCount)
      .put("activeStep", board.activeStep)
      .put("isEmptyBoard", board.isEmptyBoard)
      .put("updatedAt", board.updatedAt)

    val priorsArr = JSONArray()
    board.priorTiles.forEach { t ->
      priorsArr.put(
        JSONObject()
          .put("id", t.id)
          .put("label", t.label)
          .put("isPinned", t.isPinned)
          .put("assetSha256", t.assetSha256 ?: JSONObject.NULL)
          .put("placeholderColorArgb", t.placeholderColorArgb)
          .put("placeholderGlyph", t.placeholderGlyph)
          .put("isSampleStandIn", t.isSampleStandIn),
      )
    }
    root.put("priorTiles", priorsArr)

    val draftsArr = JSONArray()
    board.drafts.forEach { p ->
      val cropsObj = JSONObject()
      ProsceniumCropRatio.entries.forEach { ratio ->
        val sim = p.crops[ratio] ?: ProsceniumFrameSimulation()
        val f = sim.focalRegion
        cropsObj.put(
          ratio.name,
          JSONObject()
            .put("fitMode", sim.fitMode.name)
            .put("offsetX", sim.offsetX.toDouble())
            .put("offsetY", sim.offsetY.toDouble())
            .put("zoom", sim.zoom.toDouble())
            .put(
              "focalRegion",
              if (f != null) {
                JSONObject()
                  .put("left", f.left.toDouble())
                  .put("top", f.top.toDouble())
                  .put("right", f.right.toDouble())
                  .put("bottom", f.bottom.toDouble())
              } else {
                JSONObject.NULL
              },
            ),
        )
      }
      val slidesArr = JSONArray()
      p.slides.forEach { s ->
        slidesArr.put(
          JSONObject()
            .put("id", s.id)
            .put("title", s.title)
            .put("assetSha256", s.assetSha256 ?: JSONObject.NULL)
            .put("placeholderColorArgb", s.placeholderColorArgb)
            .put("placeholderGlyph", s.placeholderGlyph)
            .put("altText", s.altText),
        )
      }
      draftsArr.put(
        JSONObject()
          .put("id", p.id)
          .put("title", p.title)
          .put("roleKey", p.roleKey)
          .put("caption", p.caption)
          .put("altText", p.altText)
          .put("credits", p.credits)
          .put("activeRatio", p.activeRatio.name)
          .put("crops", cropsObj)
          .put("slides", slidesArr)
          .put("sourceDocumentId", p.sourceDocumentId ?: JSONObject.NULL)
          .put("pinnedRevisionUpdatedAt", p.pinnedRevisionUpdatedAt ?: JSONObject.NULL)
          .put("isPinned", p.isPinned)
          .put("exportRecord", p.exportRecord ?: JSONObject.NULL),
      )
    }
    root.put("drafts", draftsArr)
    return root.toString()
  }

  fun decodeBoard(json: String): ProsceniumBoard {
    val root = JSONObject(json)
    val priors = mutableListOf<ProsceniumPriorTile>()
    val priorsArr = root.optJSONArray("priorTiles") ?: JSONArray()
    for (i in 0 until priorsArr.length()) {
      val o = priorsArr.getJSONObject(i)
      priors += ProsceniumPriorTile(
        id = o.getString("id"),
        label = o.optString("label", "Prior ${i + 1}"),
        isPinned = o.optBoolean("isPinned", false),
        assetSha256 = if (o.isNull("assetSha256")) null else o.optString("assetSha256").ifBlank { null },
        placeholderColorArgb = o.optInt("placeholderColorArgb", 0xFF29262B.toInt()),
        placeholderGlyph = o.optString("placeholderGlyph", "◇"),
        isSampleStandIn = o.optBoolean("isSampleStandIn", true),
      )
    }

    val drafts = mutableListOf<ProsceniumPost>()
    val draftsArr = root.optJSONArray("drafts") ?: JSONArray()
    for (i in 0 until draftsArr.length()) {
      val o = draftsArr.getJSONObject(i)
      val cropsObj = o.optJSONObject("crops") ?: JSONObject()
      val cropsMap = ProsceniumCropRatio.entries.associateWith { ratio ->
        val co = cropsObj.optJSONObject(ratio.name)
        if (co == null) {
          ProsceniumFrameSimulation()
        } else {
          val fo = co.optJSONObject("focalRegion")
          val focal = fo?.let {
            NormalizedRect(
              left = it.optDouble("left", 0.0).toFloat(),
              top = it.optDouble("top", 0.0).toFloat(),
              right = it.optDouble("right", 1.0).toFloat(),
              bottom = it.optDouble("bottom", 1.0).toFloat(),
            ).clamped()
          }
          ProsceniumFrameSimulation(
            fitMode = runCatching { CropFitMode.valueOf(co.optString("fitMode", "FILL")) }.getOrDefault(CropFitMode.FILL),
            offsetX = co.optDouble("offsetX", 0.0).toFloat().coerceIn(-1f, 1f),
            offsetY = co.optDouble("offsetY", 0.0).toFloat().coerceIn(-1f, 1f),
            zoom = co.optDouble("zoom", 1.0).toFloat().coerceIn(1f, 3f),
            focalRegion = focal,
          )
        }
      }
      val slides = mutableListOf<ProsceniumSlide>()
      val slidesArr = o.optJSONArray("slides") ?: JSONArray()
      for (j in 0 until slidesArr.length()) {
        val so = slidesArr.getJSONObject(j)
        slides += ProsceniumSlide(
          id = so.getString("id"),
          title = so.optString("title", "Slide ${j + 1}"),
          assetSha256 = if (so.isNull("assetSha256")) null else so.optString("assetSha256").ifBlank { null },
          placeholderColorArgb = so.optInt("placeholderColorArgb", Color.DKGRAY),
          placeholderGlyph = so.optString("placeholderGlyph", "◆"),
          altText = so.optString("altText", ""),
        )
      }
      drafts += ProsceniumPost(
        id = o.getString("id"),
        title = o.optString("title", "Draft ${i + 1}"),
        roleKey = o.optString("roleKey", ""),
        caption = o.optString("caption", ""),
        altText = o.optString("altText", ""),
        credits = o.optString("credits", ""),
        activeRatio = runCatching { ProsceniumCropRatio.valueOf(o.optString("activeRatio", "PORTRAIT_3_4")) }.getOrDefault(ProsceniumCropRatio.PORTRAIT_3_4),
        crops = cropsMap,
        slides = slides,
        sourceDocumentId = if (o.isNull("sourceDocumentId")) null else o.optString("sourceDocumentId").ifBlank { null },
        pinnedRevisionUpdatedAt = if (o.isNull("pinnedRevisionUpdatedAt")) null else o.optLong("pinnedRevisionUpdatedAt"),
        isPinned = o.optBoolean("isPinned", false),
        exportRecord = if (o.isNull("exportRecord")) null else o.optString("exportRecord").ifBlank { null },
      )
    }

    return ProsceniumBoard(
      schemaVersion = root.optInt("schemaVersion", SCHEMA_VERSION),
      id = root.optString("id", "board_black_lace_payroll"),
      name = root.optString("name", "BLACK LACE PAYROLL"),
      visibleRowCount = root.optInt("visibleRowCount", 2).coerceAtLeast(1),
      priorTiles = priors,
      drafts = drafts,
      activeStep = root.optInt("activeStep", 0).coerceIn(0, drafts.size),
      isEmptyBoard = root.optBoolean("isEmptyBoard", false),
      updatedAt = root.optLong("updatedAt", System.currentTimeMillis()),
    )
  }
}
