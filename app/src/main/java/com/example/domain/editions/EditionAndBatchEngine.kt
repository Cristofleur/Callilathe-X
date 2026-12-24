package com.example.domain.editions

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.domain.automation.ProductionAutomationEngine
import com.example.domain.model.AdvisoryTreatment
import com.example.domain.model.BatchRowStatus
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.EditionArtifact
import com.example.domain.model.EditionBatchReport
import com.example.domain.model.EditionBatchRow
import com.example.domain.model.EditionFormatKind
import com.example.domain.model.EditionRecord
import com.example.domain.model.EvidenceStage
import com.example.domain.model.FormatTargetSpec
import com.example.domain.model.ProsceniumBoard
import com.example.domain.model.ProsceniumCropRatio
import com.example.domain.model.ProsceniumPost
import com.example.domain.model.ProsceniumSlide
import com.example.domain.model.TextLayer
import java.util.UUID

/**
 * M6.3 — Edition Engine.
 * Manages immutable historical release records, sibling provisional/couture sleeves,
 * multi-format artifact generation, Proscenium pinning with privacy propagation,
 * and fault-isolated batch production (overflow detection, missing assets, cancellation,
 * row-level retry, and contact sheets).
 */
object EditionAndBatchEngine {

  /** Creates a new EditionRecord pinning the exact current document revision. */
  fun createEdition(
    doc: CompositionDocument,
    title: String,
    artist: String,
    album: String? = null,
    oneSentenceNote: String = "",
    chromaticaHexes: List<String> = emptyList(),
    productionMarks: List<String> = listOf("ARMED ELEGANCE"),
    advisory: AdvisoryTreatment = AdvisoryTreatment.NONE,
    credits: String = "",
    signatureText: String = artist,
    beginningKind: String = "photograph",
    isPrivateRestricted: Boolean = false,
    versionLabel: String = "v1 · Provisional",
    parentEdition: EditionRecord? = null,
  ): EditionRecord {
    val revId = "rev_${doc.id.take(8)}_${doc.updatedAt}"
    val frozenJson = DocumentCodec.encode(doc)
    val typeSummary = doc.layers.filterIsInstance<TextLayer>()
      .joinToString(", ") { "${it.fontDisplayName} ${it.fontSizePx.toInt()}px" }
      .ifBlank { "No text layers" }
    val id = UUID.randomUUID().toString()
    return EditionRecord(
      id = id,
      editionFamilyId = parentEdition?.editionFamilyId ?: id,
      versionLabel = versionLabel,
      isHistoricalImmutable = true,
      title = title.ifBlank { doc.title },
      artist = artist.ifBlank { "Cristofleur" },
      album = album?.takeIf { it.isNotBlank() },
      oneSentenceNote = oneSentenceNote,
      chromaticaHexes = chromaticaHexes,
      typographySummary = typeSummary,
      productionMarks = productionMarks,
      advisory = advisory,
      credits = credits,
      signatureText = signatureText,
      status = EvidenceStage.MADE,
      beginningKind = beginningKind,
      pinnedRevisionId = revId,
      pinnedDocumentJson = frozenJson,
      isPrivateRestricted = isPrivateRestricted || (parentEdition?.isPrivateRestricted == true),
      parentEditionId = parentEdition?.id,
    )
  }

  /**
   * Produces a sibling edition (e.g., Couture Sleeve succeeding a Provisional Sleeve)
   * while keeping the original historical edition completely intact & immutable.
   */
  fun forkSiblingEdition(
    historical: EditionRecord,
    newDoc: CompositionDocument,
    newVersionLabel: String,
  ): EditionRecord =
    createEdition(
      doc = newDoc,
      title = historical.title,
      artist = historical.artist,
      album = historical.album,
      oneSentenceNote = historical.oneSentenceNote,
      chromaticaHexes = historical.chromaticaHexes,
      productionMarks = historical.productionMarks,
      advisory = historical.advisory,
      credits = historical.credits,
      signatureText = historical.signatureText,
      beginningKind = historical.beginningKind,
      isPrivateRestricted = historical.isPrivateRestricted,
      versionLabel = newVersionLabel,
      parentEdition = historical,
    )

  /** Generates independently editable artifacts for each requested output format. */
  fun generateArtifacts(
    edition: EditionRecord,
    formats: List<EditionFormatKind>,
  ): EditionRecord {
    val srcDoc = DocumentCodec.decode(edition.pinnedDocumentJson) ?: return edition
    val newArtifacts = formats.map { fmt ->
      val spec = FormatTargetSpec(
        id = fmt.name.lowercase(),
        label = fmt.label,
        widthPx = fmt.widthPx,
        heightPx = fmt.heightPx,
      )
      val adapted = ProductionAutomationEngine.adaptDocumentToFormat(srcDoc, spec)
      val outDoc = adapted.copy(
        id = UUID.randomUUID().toString(),
        title = "${edition.title} · ${fmt.label}",
        updatedAt = System.currentTimeMillis(),
      )
      EditionArtifact(
        format = fmt,
        label = "${edition.title} · ${fmt.label}",
        pinnedRevisionId = edition.pinnedRevisionId,
        documentJson = DocumentCodec.encode(outDoc),
        widthPx = fmt.widthPx,
        heightPx = fmt.heightPx,
        isPrivateRestricted = edition.isPrivateRestricted,
      )
    }
    return edition.copy(artifacts = edition.artifacts + newArtifacts)
  }

  /**
   * Builds a 3-post Proscenium sequence pinned to the edition's exact source revision,
   * preserving privacy restrictions and credits.
   */
  fun buildProsceniumSequenceFromEdition(
    edition: EditionRecord,
    existingBoard: ProsceniumBoard,
    postCount: Int = 3,
  ): ProsceniumBoard {
    val roles = listOf("TEASE / REVEAL", "COUTURE DETAIL", "LYRIC ARTIFACT")
    val ratios = listOf(
      ProsceniumCropRatio.PORTRAIT_3_4,
      ProsceniumCropRatio.PORTRAIT_4_5,
      ProsceniumCropRatio.SQUARE_1_1,
    )
    val safeCredits = if (edition.isPrivateRestricted) "[Private proof credits withheld]" else edition.credits
    val posts = (0 until postCount.coerceIn(1, 3)).map { i ->
      val art = edition.artifacts.getOrNull(i)
      ProsceniumPost(
        id = UUID.randomUUID().toString(),
        title = "${edition.title} · Post ${i + 1}",
        roleKey = roles[i % roles.size],
        caption = if (edition.isPrivateRestricted) "[Restricted private edition]" else "${edition.artist} — ${edition.title}. ${edition.oneSentenceNote}",
        altText = "${edition.title} ${roles[i % roles.size].lowercase()} frame",
        credits = safeCredits,
        activeRatio = ratios[i % ratios.size],
        slides = listOf(
          ProsceniumSlide(
            title = art?.label ?: "${edition.title} Frame ${i + 1}",
            assetSha256 = edition.representativeAssetSha256,
            altText = "${edition.title} slide ${i + 1}",
          )
        ),
        sourceDocumentId = edition.id,
        pinnedRevisionUpdatedAt = edition.createdAtMs,
        isPinned = true,
      )
    }
    return existingBoard.copy(
      name = edition.title.uppercase(),
      drafts = posts,
      activeStep = posts.size,
      updatedAt = System.currentTimeMillis(),
    )
  }

  /**
   * Executes a fault-isolated structured batch run against [template].
   * Detects title overflow (> [maxTitleChars]), isolates missing assets without halting
   * healthy rows, honors cancellation via [cancelAtRowIndex], and supports individual row retries.
   */
  fun runBatch(
    template: CompositionDocument,
    inputRows: List<EditionBatchRow>,
    availableAssetRefs: Set<String>,
    maxTitleChars: Int = 34,
    cancelAtRowIndex: Int? = null,
  ): EditionBatchReport {
    val processed = mutableListOf<EditionBatchRow>()
    var wasCancelled = false

    for (row in inputRows) {
      if (cancelAtRowIndex != null && row.rowIndex >= cancelAtRowIndex) {
        wasCancelled = true
        processed.add(row.copy(status = BatchRowStatus.CANCELLED, message = "Cancelled before processing."))
        continue
      }
      processed.add(evaluateSingleRow(template, row, availableAssetRefs, maxTitleChars))
    }

    return EditionBatchReport(
      templateTitle = template.title,
      rows = processed,
      cancelled = wasCancelled,
    )
  }

  /** Retries a single failed/overflow/missing/cancelled row inside an existing batch report without touching successful rows. */
  fun retrySingleRow(
    report: EditionBatchReport,
    rowIndex: Int,
    template: CompositionDocument,
    availableAssetRefs: Set<String>,
    updatedRow: EditionBatchRow? = null,
    maxTitleChars: Int = 34,
  ): EditionBatchReport {
    val nextRows = report.rows.map { existing ->
      if (existing.rowIndex != rowIndex) {
        existing
      } else {
        val candidate = (updatedRow ?: existing).copy(retryCount = existing.retryCount + 1)
        evaluateSingleRow(template, candidate, availableAssetRefs, maxTitleChars)
      }
    }
    return report.copy(rows = nextRows, cancelled = nextRows.any { it.status == BatchRowStatus.CANCELLED })
  }

  private fun evaluateSingleRow(
    template: CompositionDocument,
    row: EditionBatchRow,
    availableAssetRefs: Set<String>,
    maxTitleChars: Int,
  ): EditionBatchRow {
    if (row.assetRef.isNotBlank() && row.assetRef !in availableAssetRefs) {
      return row.copy(
        status = BatchRowStatus.MISSING_ASSET,
        message = "Missing asset reference '${row.assetRef}' — isolated without halting batch.",
        outputDocumentJson = null,
      )
    }
    if (row.title.length > maxTitleChars) {
      return row.copy(
        status = BatchRowStatus.OVERFLOW,
        message = "Title length ${row.title.length} exceeds ${maxTitleChars} chars — shorten or resize box.",
        outputDocumentJson = null,
      )
    }
    val merged = ProductionAutomationEngine.mergeCsvIntoDocuments(
      template = template,
      rows = listOf(mapOf("title" to row.title, "artist" to row.artist, "asset" to row.assetRef)),
    ).firstOrNull() ?: return row.copy(status = BatchRowStatus.FAILED, message = "Template merge failed.")
    val adapted = ProductionAutomationEngine.adaptDocumentToFormat(
      merged,
      FormatTargetSpec(row.format.name.lowercase(), row.format.label, row.format.widthPx, row.format.heightPx),
    )
    return row.copy(
      status = BatchRowStatus.SUCCESS,
      message = "Rendered ${row.format.label} (${row.format.widthPx}×${row.format.heightPx}).",
      outputDocumentJson = DocumentCodec.encode(adapted.copy(id = UUID.randomUUID().toString(), title = row.title)),
    )
  }

  /** Renders a clean labeled contact sheet grid bitmap summarizing a batch run. */
  fun renderBatchContactSheet(report: EditionBatchReport, cellW: Int = 180, cellH: Int = 140): Bitmap {
    val cols = 3
    val rowsCount = ((report.rows.size + cols - 1) / cols).coerceAtLeast(1)
    val pad = 12
    val bmpW = cols * cellW + (cols + 1) * pad
    val bmpH = rowsCount * cellH + (rowsCount + 1) * pad + 36
    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(0xFF100D14.toInt())

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFE7D7B5.toInt()
      textSize = 14f
    }
    c.drawText("BATCH: ${report.templateTitle} (${report.successCount}/${report.rows.size} OK)", pad.toFloat(), 24f, textPaint)

    report.rows.forEachIndexed { idx, row ->
      val col = idx % cols
      val r = idx / cols
      val left = (pad + col * (cellW + pad)).toFloat()
      val top = (36 + pad + r * (cellH + pad)).toFloat()
      val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = when (row.status) {
          BatchRowStatus.SUCCESS -> 0xFF1F2B24.toInt()
          BatchRowStatus.OVERFLOW -> 0xFF3E2B14.toInt()
          BatchRowStatus.MISSING_ASSET -> 0xFF421822.toInt()
          BatchRowStatus.CANCELLED -> 0xFF28252C.toInt()
          else -> 0xFF2B1C24.toInt()
        }
      }
      c.drawRect(left, top, left + cellW, top + cellH, bgPaint)
      val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = when (row.status) {
          BatchRowStatus.SUCCESS -> 0xFF7FD18B.toInt()
          BatchRowStatus.OVERFLOW -> 0xFFC8A477.toInt()
          BatchRowStatus.MISSING_ASSET -> 0xFFE05263.toInt()
          else -> 0xFF6B6572.toInt()
        }
      }
      c.drawRect(left, top, left + cellW, top + cellH, strokePaint)
      c.drawText("#${row.rowIndex + 1} ${row.status.label}", left + 8f, top + 24f, textPaint)
      c.drawText(row.title.take(18), left + 8f, top + 52f, textPaint)
      c.drawText(row.artist.take(18), left + 8f, top + 74f, textPaint)
      c.drawText(row.format.label.take(18), left + 8f, top + 100f, textPaint)
      if (row.retryCount > 0) {
        c.drawText("Retries: ${row.retryCount}", left + 8f, top + 124f, textPaint)
      }
    }
    return bmp
  }
}
