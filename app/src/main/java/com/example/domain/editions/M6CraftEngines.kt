package com.example.domain.editions

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import com.example.domain.formphantom.GeometryFoundryEngine
import com.example.domain.model.AlignmentException
import com.example.domain.model.CommissionAssignment
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CompositionalGuide
import com.example.domain.model.CorrespondenceAnchor
import com.example.domain.model.DocumentCodec
import com.example.domain.model.EditionRecord
import com.example.domain.model.EvidenceRecord
import com.example.domain.model.EvidenceStage
import com.example.domain.model.FittingBranchRecord
import com.example.domain.model.FittingOption
import com.example.domain.model.FormVaultItem
import com.example.domain.model.GuideShapeKind
import com.example.domain.model.ImageLayer
import com.example.domain.model.M6StudioState
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.NormalizedRect
import com.example.domain.model.PlacementRule
import com.example.domain.model.PrivacyCurtainConfig
import com.example.domain.model.ResumeShelfItem
import com.example.domain.model.SemanticLayerRole
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import kotlin.math.hypot

/**
 * Cohesive engines for M6.4–M6.7:
 * - M6.4 Compositional Inheritance (reusable placement & negative-space guides separate from exports)
 * - M6.5 The Reversible Fitting (temporary preview + exact restore + named branch acceptance)
 * - M6.6 Photograph to Commission (assignment cards, transparent framing guide export, anchor alignment)
 * - M6.7 Archive of Evidence & Privacy Curtain (strict non-conflation + privacy-filtered presentation)
 */

// ─── M6.4: Compositional Inheritance ─────────────────────────────────────────

object CompositionalGuideEngine {

  fun createInvertedTriangleGuide(name: String = "FLEUROGRAPHIA Triangle"): CompositionalGuide =
    CompositionalGuide(
      name = name,
      kind = GuideShapeKind.INVERTED_TRIANGLE,
      polygonNormPoints = listOf(
        NormalizedPoint(0.10f, 0.14f),
        NormalizedPoint(0.90f, 0.14f),
        NormalizedPoint(0.50f, 0.44f),
      ),
      negativeSpaceRect = NormalizedRect(0.16f, 0.12f, 0.68f, 0.22f),
      rules = listOf(
        PlacementRule(SemanticLayerRole.TITLE, 0.50f, 0.20f, 0.78f, "Hung inside inverted triangle"),
        PlacementRule(SemanticLayerRole.PORTRAIT, 0.50f, 0.56f, 0.72f, "Centered below vertex"),
        PlacementRule(SemanticLayerRole.SIGNATURE, 0.50f, 0.90f, 0.60f, "Anchored to base margin"),
      ),
      includeInExport = false,
    )

  fun deriveFromFormVault(item: FormVaultItem): CompositionalGuide {
    val contours = GeometryFoundryEngine.resolveContours(item.geometry)
    val pts = contours.firstOrNull()?.points?.map { p ->
      NormalizedPoint((p.x + 0.5f).coerceIn(0f, 1f), (p.y + 0.5f).coerceIn(0f, 1f))
    }.orEmpty().ifEmpty {
      listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.8f, 0.2f), NormalizedPoint(0.5f, 0.8f))
    }
    return CompositionalGuide(
      name = "${item.name} Guide",
      kind = GuideShapeKind.FORM_VAULT_DERIVED,
      sourceFormVaultId = item.id,
      polygonNormPoints = pts,
      includeInExport = false,
    )
  }

  fun deriveFromComposition(doc: CompositionDocument, name: String): CompositionalGuide {
    val w = doc.widthPx.coerceAtLeast(1).toFloat()
    val h = doc.heightPx.coerceAtLeast(1).toFloat()
    val rules = doc.layers.map { l ->
      PlacementRule(
        role = ReincarnationDiffEngine.inferRole(l),
        normX = (l.centerX / w).coerceIn(0f, 1f),
        normY = (l.centerY / h).coerceIn(0f, 1f),
        anchorLabel = l.name,
      )
    }
    return CompositionalGuide(
      name = name,
      kind = GuideShapeKind.GOLDEN_AXIS,
      sourceCompositionId = doc.id,
      rules = rules,
      includeInExport = false,
    )
  }

  /** Applies relative placement rules to matching semantic roles inside a cloned document. */
  fun applyGuideToDocument(doc: CompositionDocument, guide: CompositionalGuide): CompositionDocument {
    val w = doc.widthPx.toFloat()
    val h = doc.heightPx.toFloat()
    val byRole = guide.rules.associateBy { it.role }
    return doc.copy(
      layers = doc.layers.map { l ->
        val role = ReincarnationDiffEngine.inferRole(l)
        val rule = byRole[role] ?: return@map l
        when (l) {
          is ImageLayer -> l.copy(centerX = rule.normX * w, centerY = rule.normY * h)
          is TextLayer -> l.copy(centerX = rule.normX * w, centerY = rule.normY * h, boxWidth = rule.maxWidthFraction * w)
          is ShapeLayer -> l.copy(centerX = rule.normX * w, centerY = rule.normY * h)
        }
      },
    )
  }

  /** Renders transparent guide lines strictly separate from artwork exports. */
  fun renderGuideOverlayBitmap(guide: CompositionalGuide, widthPx: Int, heightPx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(32), heightPx.coerceAtLeast(32), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 3f
      color = Color.argb(210, 231, 215, 181)
      pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }
    if (guide.polygonNormPoints.size >= 2) {
      val path = Path().apply {
        val first = guide.polygonNormPoints.first()
        moveTo(first.x * widthPx, first.y * heightPx)
        guide.polygonNormPoints.drop(1).forEach { p -> lineTo(p.x * widthPx, p.y * heightPx) }
        close()
      }
      c.drawPath(path, paint)
    }
    val ns = guide.negativeSpaceRect
    val rectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 2f
      color = Color.argb(180, 243, 77, 173)
    }
    c.drawRect(
      ns.left * widthPx,
      ns.top * heightPx,
      ns.right * widthPx,
      ns.bottom * heightPx,
      rectPaint,
    )
    return bmp
  }
}

// ─── M6.5: The Reversible Fitting ────────────────────────────────────────────

object ReversibleFittingEngine {

  data class ActiveFittingSession(
    val originalDocumentJson: String,
    val currentOptionId: String? = null,
  )

  fun startSession(originalDoc: CompositionDocument): ActiveFittingSession =
    ActiveFittingSession(originalDocumentJson = DocumentCodec.encode(originalDoc))

  /** Temporarily previews [option] without mutating the baseline snapshot. */
  fun previewOption(option: FittingOption): CompositionDocument? =
    DocumentCodec.decode(option.previewDocumentJson)

  /** Restores the exact byte-for-byte original composition when rejecting or releasing hold. */
  fun restoreOriginal(session: ActiveFittingSession): CompositionDocument? =
    DocumentCodec.decode(session.originalDocumentJson)

  /** Accepts an alternative into an independent named branch record with optional art-direction notes. */
  fun acceptToNamedBranch(
    option: FittingOption,
    branchName: String,
    artDirectionNote: String,
  ): FittingBranchRecord =
    FittingBranchRecord(
      name = branchName.trim().ifBlank { "${option.targetKind.label}: ${option.label}" },
      targetKind = option.targetKind,
      optionLabel = option.label,
      artDirectionNote = artDirectionNote.trim(),
      documentJson = option.previewDocumentJson,
    )
}

// ─── M6.6: Photograph to Commission ──────────────────────────────────────────

object PhotographCommissionEngine {

  fun createAssignmentFromCover(
    doc: CompositionDocument,
    subject: String,
    lightingDirection: String,
    framingInstruction: String,
    forbiddenCliche: String = "",
  ): CommissionAssignment =
    CommissionAssignment(
      title = doc.title,
      subject = subject,
      lightingDirection = lightingDirection,
      framingInstruction = framingInstruction,
      forbiddenCliche = forbiddenCliche,
    )

  /** Exports a transparent camera-roll framing guide PNG with title-safe region and anchor crosshairs. */
  fun renderTransparentFramingGuide(
    assignment: CommissionAssignment,
    widthPx: Int = 720,
    heightPx: Int = 900,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(64), heightPx.coerceAtLeast(64), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val safePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 3f
      color = Color.argb(230, 231, 215, 181)
      pathEffect = DashPathEffect(floatArrayOf(14f, 8f), 0f)
    }
    val tr = assignment.titleSafeRect
    c.drawRect(
      tr.left * widthPx,
      tr.top * heightPx,
      tr.right * widthPx,
      tr.bottom * heightPx,
      safePaint,
    )
    val anchorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 2.5f
    }
    assignment.anchors.forEach { a ->
      val cx = a.normX * widthPx
      val cy = a.normY * heightPx
      anchorPaint.color = if (a.protectedFeature) Color.argb(240, 243, 77, 173) else Color.argb(210, 200, 164, 119)
      c.drawCircle(cx, cy, 18f, anchorPaint)
      c.drawLine(cx - 24f, cy, cx + 24f, cy, anchorPaint)
      c.drawLine(cx, cy - 24f, cx, cy + 24f, anchorPaint)
    }
    return bmp
  }

  /** Evaluates alignment exceptions between reference anchors and manually placed session anchors. */
  fun evaluateSessionAlignment(
    referenceAnchors: List<CorrespondenceAnchor>,
    candidateAnchors: List<CorrespondenceAnchor>,
  ): List<AlignmentException> {
    val byLabel = candidateAnchors.associateBy { it.label.lowercase() }
    return referenceAnchors.map { ref ->
      val match = byLabel[ref.label.lowercase()]
      if (match == null) {
        AlignmentException(ref.label, 0f, 0f, if (ref.protectedFeature) "PROTECTED_CLIP" else "WARN", "Anchor '${ref.label}' missing in session photograph.")
      } else {
        val dx = match.normX - ref.normX
        val dy = match.normY - ref.normY
        val dist = hypot(dx, dy)
        val outOfBounds = match.normX < 0.04f || match.normX > 0.96f || match.normY < 0.04f || match.normY > 0.96f
        val severity = when {
          ref.protectedFeature && (outOfBounds || dist > 0.14f) -> "PROTECTED_CLIP"
          dist > 0.08f -> "WARN"
          else -> "OK"
        }
        val msg = when (severity) {
          "PROTECTED_CLIP" -> "Protected '${ref.label}' risks clipping or severe shift (${(dist * 100).toInt()}%)."
          "WARN" -> "Moderate shift on '${ref.label}' (${(dist * 100).toInt()}%)."
          else -> "Aligned within tolerance."
        }
        AlignmentException(ref.label, dx, dy, severity, msg)
      }
    }
  }
}

// ─── M6.7: Archive of Evidence & Privacy Curtain ─────────────────────────────

object EvidenceAndPrivacyEngine {

  /**
   * Records an independent evidence entry for Conceived, Made, Finished, or Witnessed.
   * Rejects blank evidence references and prevents draft witnessing from silently marking Finished.
   */
  fun recordEvidence(
    edition: EditionRecord,
    stage: EvidenceStage,
    evidenceRef: String,
    notes: String = "",
    isDraftWitness: Boolean = false,
  ): Result<EvidenceRecord> {
    val trimmed = evidenceRef.trim()
    if (trimmed.isEmpty()) {
      return Result.failure(IllegalArgumentException("Evidence reference is required for ${stage.label}."))
    }
    return Result.success(
      EvidenceRecord(
        editionId = edition.id,
        title = edition.title,
        stage = stage,
        evidenceRef = trimmed,
        notes = notes.trim(),
        isDraftWitness = isDraftWitness && stage == EvidenceStage.WITNESSED,
      )
    )
  }

  /**
   * Applies the Privacy Curtain strictly: hides private/unselected editions, strips contact
   * details when configured, and preserves privacy flags through derived artifacts.
   */
  fun filterEditionsForPresentation(
    editions: List<EditionRecord>,
    curtain: PrivacyCurtainConfig,
  ): List<EditionRecord> {
    if (!curtain.enabled) return editions
    return editions
      .filter { e ->
        !e.isPrivateRestricted &&
          (curtain.allowedEditionIds.isEmpty() || e.id in curtain.allowedEditionIds)
      }
      .map { e ->
        if (curtain.hideContactDetails) e.copy(credits = "[Withheld by Privacy Curtain]") else e
      }
  }

  /** Builds the quiet Resume Shelf from unfinished decisions & optional archive rediscovery. */
  fun buildResumeShelf(state: M6StudioState): List<ResumeShelfItem> {
    val explicit = state.resumeShelf
    if (!state.rediscoveryEnabled) return explicit.filterNot { it.isExperimentRediscovery }
    return explicit
  }
}
