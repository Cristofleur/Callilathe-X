package com.example.domain.model

import java.util.UUID

/**
 * M6 — EDITIONS & REINCARNATION: The Multiplication of Possibility.
 * Covers M6.1 (The Seventeenth Proof), M6.2 (Reincarnation / Inherit Only the Difference),
 * M6.3 (Edition Engine & Batch Production), M6.4 (Compositional Inheritance),
 * M6.5 (The Reversible Fitting), M6.6 (Photograph to Commission),
 * and M6.7 (Archive of Evidence & Privacy Curtain).
 */

// ─── M6.1: The Seventeenth Proof ─────────────────────────────────────────────

enum class ProofAxisKind(val label: String) {
  PLACEMENT("Placement"),
  TYPOGRAPHY("Typography"),
  CHROMATICA("Chromatica"),
  MATERIAL("Material"),
  LIGHTING("Lighting"),
  SHADOWS("Shadows"),
  TEXTURE_SCALE("Texture Scale"),
  CROPPING("Cropping"),
  ORNAMENTATION("Ornamentation"),
}

data class ProofAxisConfig(
  val kind: ProofAxisKind,
  val label: String = kind.label,
  val values: List<String>, // Always 4 discrete settings for a 4x4 grid (16 + original = 17)
)

data class ProofManifestEntry(
  val property: String,
  val axis: String, // "X" | "Y"
  val beforeValue: String,
  val afterValue: String,
  val protectedSkipped: Boolean = false,
)

data class ProofVariant(
  val cellIndex: Int, // 0 = untouched original, 1..16 = controlled variations
  val row: Int, // -1 for original, 0..3 for variations
  val col: Int, // -1 for original, 0..3 for variations
  val isOriginal: Boolean = false,
  val xValueLabel: String = "Original",
  val yValueLabel: String = "Original",
  val seed: Long = 0L,
  val manifest: List<ProofManifestEntry> = emptyList(),
  val documentJson: String,
)

data class ProofSheet(
  val id: String = UUID.randomUUID().toString(),
  val sourceDocumentId: String,
  val sourceTitle: String,
  val seed: Long = 17006L,
  val axisX: ProofAxisConfig,
  val axisY: ProofAxisConfig,
  val protectedLayerIds: Set<String> = emptySet(),
  val protectedProperties: Set<String> = setOf("primary_image", "signature"),
  val variants: List<ProofVariant> = emptyList(), // Always 17 entries (0 = original, 1..16 = grid)
  val createdAtMs: Long = System.currentTimeMillis(),
)

// ─── M6.2: Reincarnation (Inherit Only the Difference) ───────────────────────

enum class SemanticLayerRole(val label: String) {
  TITLE("Title"),
  GARMENT("Garment"),
  PORTRAIT("Portrait"),
  GROUND("Ground"),
  SIGNATURE("Signature"),
  EMBLEM("Emblem"),
  ACCENT("Accent"),
  UNASSIGNED("Unassigned"),
}

enum class AdjustmentTransferMode(val label: String) {
  ABSOLUTE("Use Final Value"),
  RELATIVE("Apply Difference"),
}

data class RevisionDiffProperty(
  val id: String = UUID.randomUUID().toString(),
  val sourceLayerId: String? = null, // null for document-level properties
  val sourceLayerName: String = "Document",
  val role: SemanticLayerRole = SemanticLayerRole.UNASSIGNED,
  val propertyKey: String,
  val label: String,
  val beforeValue: String,
  val afterValue: String,
  val numericDelta: Float? = null,
  val supportsRelative: Boolean = false,
  val isPrivateOrPersonal: Boolean = false, // personal masks, retouching coords, private assets
  val selectedByDefault: Boolean = true,
)

enum class RoleMappingStatus(val label: String) {
  MAPPED("Mapped"),
  SKIPPED_MISSING("Skipped · Missing Role"),
  SKIPPED_PRIVATE("Blocked · Private Asset/Mask"),
  USER_EXCLUDED("Excluded"),
}

data class RoleMappingEntry(
  val propertyId: String,
  val sourceRole: SemanticLayerRole,
  val targetLayerId: String? = null,
  val targetLayerName: String? = null,
  val mode: AdjustmentTransferMode = AdjustmentTransferMode.ABSOLUTE,
  val status: RoleMappingStatus = RoleMappingStatus.MAPPED,
  val note: String = "",
)

data class ReincarnationDeltaReport(
  val id: String = UUID.randomUUID().toString(),
  val baseDocumentTitle: String,
  val modifiedDocumentTitle: String,
  val changes: List<RevisionDiffProperty> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
)

data class ReincarnationTransferResult(
  val outputDocument: CompositionDocument,
  val appliedCount: Int,
  val skippedMissingCount: Int,
  val blockedPrivateCount: Int,
  val mappingLog: List<RoleMappingEntry>,
)

// ─── M6.3: Edition Engine ────────────────────────────────────────────────────

enum class EditionFormatKind(val label: String, val widthPx: Int, val heightPx: Int) {
  PROVISIONAL_SLEEVE("Provisional Sleeve", 3000, 3000),
  COUTURE_SLEEVE("Couture Sleeve", 3000, 3000),
  PORTRAIT_POST("Portrait Post", 1080, 1350),
  STORY("Story", 1080, 1920),
  LYRIC_ARTIFACT("Lyric Artifact", 1080, 1440),
  SQUARE_SOCIAL("Square Social", 1080, 1080),
  WIDE_BANNER("Wide Banner", 1920, 1080),
}

enum class AdvisoryTreatment(val label: String) {
  NONE("None"),
  PARENTAL_ADVISORY("Parental Advisory"),
  EXPLICIT_TEXT("Explicit"),
  PRIVATE_PROOF("Private Proof"),
}

enum class EvidenceStage(val label: String) {
  CONCEIVED("Conceived"),
  MADE("Made"),
  FINISHED("Finished"),
  WITNESSED("Witnessed"),
}

data class EditionArtifact(
  val id: String = UUID.randomUUID().toString(),
  val format: EditionFormatKind,
  val label: String = format.label,
  val pinnedRevisionId: String,
  val documentJson: String,
  val widthPx: Int = format.widthPx,
  val heightPx: Int = format.heightPx,
  val isPrivateRestricted: Boolean = false,
  val createdAtMs: Long = System.currentTimeMillis(),
)

data class EditionRecord(
  val id: String = UUID.randomUUID().toString(),
  val editionFamilyId: String = id, // Links provisional & couture sibling editions without overwriting
  val versionLabel: String = "v1",
  val isHistoricalImmutable: Boolean = false,
  val title: String,
  val artist: String,
  val album: String? = null,
  val oneSentenceNote: String = "",
  val chromaticaHexes: List<String> = emptyList(),
  val representativeAssetSha256: String? = null,
  val typographySummary: String = "",
  val productionMarks: List<String> = emptyList(),
  val advisory: AdvisoryTreatment = AdvisoryTreatment.NONE,
  val credits: String = "",
  val signatureText: String = "",
  val status: EvidenceStage = EvidenceStage.CONCEIVED,
  val beginningKind: String = "photograph", // photograph | made_object | pure_lettering
  val pinnedRevisionId: String,
  val pinnedDocumentJson: String,
  val isPrivateRestricted: Boolean = false,
  val artifacts: List<EditionArtifact> = emptyList(),
  val parentEditionId: String? = null,
  val createdAtMs: Long = System.currentTimeMillis(),
)

enum class BatchRowStatus(val label: String) {
  PENDING("Pending"),
  SUCCESS("Success"),
  OVERFLOW("Title Overflow"),
  MISSING_ASSET("Missing Asset"),
  FAILED("Failed"),
  CANCELLED("Cancelled"),
}

data class EditionBatchRow(
  val rowIndex: Int,
  val title: String,
  val artist: String,
  val assetRef: String,
  val format: EditionFormatKind = EditionFormatKind.PORTRAIT_POST,
  val status: BatchRowStatus = BatchRowStatus.PENDING,
  val message: String = "",
  val outputDocumentJson: String? = null,
  val retryCount: Int = 0,
)

data class EditionBatchReport(
  val id: String = UUID.randomUUID().toString(),
  val templateTitle: String,
  val rows: List<EditionBatchRow>,
  val cancelled: Boolean = false,
  val createdAtMs: Long = System.currentTimeMillis(),
) {
  val successCount: Int get() = rows.count { it.status == BatchRowStatus.SUCCESS }
  val overflowCount: Int get() = rows.count { it.status == BatchRowStatus.OVERFLOW }
  val missingCount: Int get() = rows.count { it.status == BatchRowStatus.MISSING_ASSET }
  val failedCount: Int get() = rows.count { it.status == BatchRowStatus.FAILED }
  val cancelledCount: Int get() = rows.count { it.status == BatchRowStatus.CANCELLED }
}

// ─── M6.4: Compositional Inheritance ─────────────────────────────────────────

enum class GuideShapeKind(val label: String) {
  INVERTED_TRIANGLE("Shallow Inverted Triangle"),
  RULE_OF_THIRDS("Rule of Thirds"),
  GOLDEN_AXIS("Golden Proportion"),
  CENTER_SYMMETRY("Central Axis"),
  MARGIN_FRAME("Architectural Margin"),
  FORM_VAULT_DERIVED("Form Vault Geometry"),
}

data class PlacementRule(
  val role: SemanticLayerRole,
  val normX: Float, // 0..1 relative to canvas width
  val normY: Float, // 0..1 relative to canvas height
  val maxWidthFraction: Float = 0.8f,
  val anchorLabel: String = "",
)

data class CompositionalGuide(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val kind: GuideShapeKind = GuideShapeKind.INVERTED_TRIANGLE,
  val sourceFormVaultId: String? = null,
  val sourceCompositionId: String? = null,
  val polygonNormPoints: List<NormalizedPoint> = listOf(
    NormalizedPoint(0.12f, 0.14f),
    NormalizedPoint(0.88f, 0.14f),
    NormalizedPoint(0.50f, 0.42f),
  ),
  val negativeSpaceRect: NormalizedRect = NormalizedRect(0.16f, 0.12f, 0.84f, 0.36f),
  val rules: List<PlacementRule> = emptyList(),
  val includeInExport: Boolean = false, // Always false unless deliberately toggled
  val createdAtMs: Long = System.currentTimeMillis(),
)

// ─── M6.5: The Reversible Fitting ────────────────────────────────────────────

enum class FittingTargetKind(val label: String) {
  FONT("Typeface"),
  MATERIAL("Material"),
  COLOR("Color"),
  CROP("Crop"),
  SHADOW("Shadow"),
  POSITION("Position"),
  DARKROOM_GRADE("Photo Grade"),
}

data class FittingOption(
  val id: String = UUID.randomUUID().toString(),
  val targetKind: FittingTargetKind,
  val label: String,
  val previewDocumentJson: String,
  val artDirectionNote: String = "",
  val rejectedForRevisit: Boolean = false,
)

data class FittingBranchRecord(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val targetKind: FittingTargetKind,
  val optionLabel: String,
  val artDirectionNote: String = "",
  val documentJson: String,
  val createdAtMs: Long = System.currentTimeMillis(),
)

// ─── M6.6: Photograph to Commission ──────────────────────────────────────────

data class CorrespondenceAnchor(
  val id: String = UUID.randomUUID().toString(),
  val label: String, // "Eyes", "Hands", "Garment", "Shadow", "Pointed Shoe"
  val normX: Float,
  val normY: Float,
  val protectedFeature: Boolean = false,
)

data class CommissionAssignment(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val subject: String,
  val lightingDirection: String,
  val framingInstruction: String,
  val titleSafeRect: NormalizedRect = NormalizedRect(0.12f, 0.08f, 0.88f, 0.28f),
  val forbiddenCliche: String = "",
  val referenceAssetShas: List<String> = emptyList(),
  val anchors: List<CorrespondenceAnchor> = listOf(
    CorrespondenceAnchor(id = "anc_eyes", label = "Eyes", normX = 0.50f, normY = 0.34f, protectedFeature = true),
    CorrespondenceAnchor(id = "anc_hands", label = "Hands", normX = 0.44f, normY = 0.62f, protectedFeature = true),
    CorrespondenceAnchor(id = "anc_hem", label = "Garment Hem", normX = 0.52f, normY = 0.84f, protectedFeature = false),
  ),
  val createdAtMs: Long = System.currentTimeMillis(),
)

data class AlignmentException(
  val anchorLabel: String,
  val deltaX: Float,
  val deltaY: Float,
  val severity: String, // "OK" | "WARN" | "PROTECTED_CLIP"
  val message: String,
)

// ─── M6.7: Archive of Evidence & Privacy Curtain ─────────────────────────────

data class EvidenceRecord(
  val id: String = UUID.randomUUID().toString(),
  val editionId: String,
  val title: String,
  val stage: EvidenceStage,
  val evidenceRef: String, // Brief ID, artifact SHA, approval note, or witnessed encounter ref
  val notes: String = "",
  val isDraftWitness: Boolean = false, // Witnessing a draft never relabels it Finished
  val recordedAtMs: Long = System.currentTimeMillis(),
)

data class ResumeShelfItem(
  val id: String = UUID.randomUUID().toString(),
  val projectId: String? = null,
  val title: String,
  val pendingDecision: String, // e.g., "Choose between these two golds"
  val isExperimentRediscovery: Boolean = false,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class PrivacyCurtainConfig(
  val enabled: Boolean = false,
  val openInNeutralLight: Boolean = true,
  val hideFilePaths: Boolean = true,
  val hideContactDetails: Boolean = true,
  val hideRejectedImages: Boolean = true,
  val hideUnrelatedRecents: Boolean = true,
  val propagateToExports: Boolean = true,
  val allowedProjectIds: Set<String> = emptySet(),
  val allowedEditionIds: Set<String> = emptySet(),
)

// ─── Aggregate M6 Persistent State ───────────────────────────────────────────

data class M6StudioState(
  val schemaVersion: Int = 1,
  val proofSheets: List<ProofSheet> = emptyList(),
  val editions: List<EditionRecord> = emptyList(),
  val batchReports: List<EditionBatchReport> = emptyList(),
  val guides: List<CompositionalGuide> = emptyList(),
  val fittingBranches: List<FittingBranchRecord> = emptyList(),
  val commissions: List<CommissionAssignment> = emptyList(),
  val evidenceRecords: List<EvidenceRecord> = emptyList(),
  val resumeShelf: List<ResumeShelfItem> = emptyList(),
  val rediscoveryEnabled: Boolean = true,
  val privacyCurtain: PrivacyCurtainConfig = PrivacyCurtainConfig(),
)
