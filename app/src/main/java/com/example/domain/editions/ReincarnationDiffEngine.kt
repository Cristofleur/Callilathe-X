package com.example.domain.editions

import com.example.domain.model.AdjustmentTransferMode
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerItem
import com.example.domain.model.ReincarnationDeltaReport
import com.example.domain.model.ReincarnationTransferResult
import com.example.domain.model.RevisionDiffProperty
import com.example.domain.model.RoleMappingEntry
import com.example.domain.model.RoleMappingStatus
import com.example.domain.model.SemanticLayerRole
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import java.util.UUID
import kotlin.math.abs

/**
 * M6.2 — Reincarnation: Inherit Only the Difference.
 * Diffs two saved document revisions, binds operations to semantic layer roles
 * (Title, Garment, Portrait, Ground, Signature, Emblem, Accent), supports ABSOLUTE vs RELATIVE
 * adjustments, visibly skips missing roles, and strictly blocks accidental transfer of personal
 * masks, retouching coordinates, or private source assets.
 */
object ReincarnationDiffEngine {

  fun inferRole(layer: LayerItem): SemanticLayerRole {
    val n = layer.name.lowercase()
    return when {
      "signature" in n || "watermark" in n || "mark" in n -> SemanticLayerRole.SIGNATURE
      "title" in n || "headline" in n || "wordmark" in n || layer is TextLayer -> SemanticLayerRole.TITLE
      "garment" in n || "coat" in n || "glove" in n || "dress" in n || "lace" in n -> SemanticLayerRole.GARMENT
      "portrait" in n || "face" in n || "subject" in n || "figure" in n || "model" in n -> SemanticLayerRole.PORTRAIT
      "ground" in n || "background" in n || "bg" in n || "backdrop" in n -> SemanticLayerRole.GROUND
      "emblem" in n || "crest" in n || "sigil" in n || "logo" in n -> SemanticLayerRole.EMBLEM
      layer is ShapeLayer -> SemanticLayerRole.ACCENT
      else -> SemanticLayerRole.UNASSIGNED
    }
  }

  /**
   * Computes a structured difference report between [base] and [modified] revisions.
   * Personal masks, heal/retouch coordinates, and source asset SHAs are explicitly marked
   * [RevisionDiffProperty.isPrivateOrPersonal] = true and deselected by default.
   */
  fun diffRevisions(base: CompositionDocument, modified: CompositionDocument): ReincarnationDeltaReport {
    val changes = mutableListOf<RevisionDiffProperty>()

    if (base.backgroundColorArgb != modified.backgroundColorArgb) {
      changes.add(
        RevisionDiffProperty(
          propertyKey = "doc.backgroundColorArgb",
          label = "Canvas Ground Color",
          beforeValue = "#%08X".format(base.backgroundColorArgb),
          afterValue = "#%08X".format(modified.backgroundColorArgb),
        )
      )
    }

    val baseById = base.layers.associateBy { it.id }
    val baseByName = base.layers.associateBy { it.name }

    modified.layers.forEach { mod ->
      val prev = baseById[mod.id] ?: baseByName[mod.name] ?: return@forEach
      val role = inferRole(mod)

      if (abs(mod.opacity - prev.opacity) > 0.005f) {
        changes.add(
          RevisionDiffProperty(
            sourceLayerId = mod.id,
            sourceLayerName = mod.name,
            role = role,
            propertyKey = "layer.opacity",
            label = "${mod.name} · Opacity",
            beforeValue = "${(prev.opacity * 100).toInt()}%",
            afterValue = "${(mod.opacity * 100).toInt()}%",
            numericDelta = mod.opacity - prev.opacity,
            supportsRelative = true,
          )
        )
      }

      if (abs(mod.centerY - prev.centerY) > 1f) {
        changes.add(
          RevisionDiffProperty(
            sourceLayerId = mod.id,
            sourceLayerName = mod.name,
            role = role,
            propertyKey = "layer.centerY",
            label = "${mod.name} · Vertical Placement",
            beforeValue = "${prev.centerY.toInt()}px",
            afterValue = "${mod.centerY.toInt()}px",
            numericDelta = mod.centerY - prev.centerY,
            supportsRelative = true,
          )
        )
      }

      if (mod is ImageLayer && prev is ImageLayer) {
        if (abs(mod.adjustments.brightness - prev.adjustments.brightness) > 0.5f) {
          changes.add(
            RevisionDiffProperty(
              sourceLayerId = mod.id,
              sourceLayerName = mod.name,
              role = role,
              propertyKey = "image.brightness",
              label = "${mod.name} · Brightness",
              beforeValue = "%.0f".format(prev.adjustments.brightness),
              afterValue = "%.0f".format(mod.adjustments.brightness),
              numericDelta = mod.adjustments.brightness - prev.adjustments.brightness,
              supportsRelative = true,
            )
          )
        }
        if (abs(mod.adjustments.contrast - prev.adjustments.contrast) > 0.01f) {
          changes.add(
            RevisionDiffProperty(
              sourceLayerId = mod.id,
              sourceLayerName = mod.name,
              role = role,
              propertyKey = "image.contrast",
              label = "${mod.name} · Contrast",
              beforeValue = "%.2f".format(prev.adjustments.contrast),
              afterValue = "%.2f".format(mod.adjustments.contrast),
              numericDelta = mod.adjustments.contrast - prev.adjustments.contrast,
              supportsRelative = true,
            )
          )
        }
        // Explicitly guard private/personal data from automatic transfer
        if (mod.maskOps != prev.maskOps) {
          changes.add(
            RevisionDiffProperty(
              sourceLayerId = mod.id,
              sourceLayerName = mod.name,
              role = role,
              propertyKey = "private.maskOps",
              label = "${mod.name} · Personal Mask Strokes",
              beforeValue = "${prev.maskOps.size} ops",
              afterValue = "${mod.maskOps.size} ops",
              isPrivateOrPersonal = true,
              selectedByDefault = false,
            )
          )
        }
        val prevHeal = ExpansionCodec.readLayerMeta(prev).healStrokes
        val modHeal = ExpansionCodec.readLayerMeta(mod).healStrokes
        if (modHeal != prevHeal) {
          changes.add(
            RevisionDiffProperty(
              sourceLayerId = mod.id,
              sourceLayerName = mod.name,
              role = role,
              propertyKey = "private.healStrokes",
              label = "${mod.name} · Retouch Coordinates",
              beforeValue = "${prevHeal.size} strokes",
              afterValue = "${modHeal.size} strokes",
              isPrivateOrPersonal = true,
              selectedByDefault = false,
            )
          )
        }
        if (mod.assetSha256 != prev.assetSha256) {
          changes.add(
            RevisionDiffProperty(
              sourceLayerId = mod.id,
              sourceLayerName = mod.name,
              role = role,
              propertyKey = "private.assetSha256",
              label = "${mod.name} · Source Image Asset",
              beforeValue = prev.assetSha256.take(8),
              afterValue = mod.assetSha256.take(8),
              isPrivateOrPersonal = true,
              selectedByDefault = false,
            )
          )
        }
      }

      if (mod is TextLayer && prev is TextLayer) {
        if (abs(mod.fontSizePx - prev.fontSizePx) > 0.5f) {
          changes.add(
            RevisionDiffProperty(
              sourceLayerId = mod.id,
              sourceLayerName = mod.name,
              role = role,
              propertyKey = "text.fontSizePx",
              label = "${mod.name} · Type Size",
              beforeValue = "${prev.fontSizePx.toInt()}px",
              afterValue = "${mod.fontSizePx.toInt()}px",
              numericDelta = mod.fontSizePx - prev.fontSizePx,
              supportsRelative = true,
            )
          )
        }
        if (mod.colorArgb != prev.colorArgb) {
          changes.add(
            RevisionDiffProperty(
              sourceLayerId = mod.id,
              sourceLayerName = mod.name,
              role = role,
              propertyKey = "text.colorArgb",
              label = "${mod.name} · Ink Color",
              beforeValue = "#%08X".format(prev.colorArgb),
              afterValue = "#%08X".format(mod.colorArgb),
            )
          )
        }
        if (mod.fontSha256 != prev.fontSha256 || mod.fontDisplayName != prev.fontDisplayName) {
          changes.add(
            RevisionDiffProperty(
              sourceLayerId = mod.id,
              sourceLayerName = mod.name,
              role = role,
              propertyKey = "text.font",
              label = "${mod.name} · Typeface",
              beforeValue = prev.fontDisplayName,
              afterValue = mod.fontDisplayName,
            )
          )
        }
      }
    }

    return ReincarnationDeltaReport(
      baseDocumentTitle = base.title,
      modifiedDocumentTitle = modified.title,
      changes = changes,
    )
  }

  /**
   * Transfers only [selectedPropertyIds] from [donorDoc] into a brand-new clone of [targetDoc],
   * honoring semantic role mapping ([explicitRoleToLayerId]) and [modesByPropertyId].
   * Personal masks, retouch coords, and private source assets are ALWAYS blocked.
   */
  fun applySelectiveDelta(
    targetDoc: CompositionDocument,
    donorDoc: CompositionDocument,
    deltaReport: ReincarnationDeltaReport,
    selectedPropertyIds: Set<String>,
    modesByPropertyId: Map<String, AdjustmentTransferMode> = emptyMap(),
    explicitRoleToLayerId: Map<SemanticLayerRole, String> = emptyMap(),
  ): ReincarnationTransferResult {
    val cloned = DocumentCodec.decode(DocumentCodec.encode(targetDoc)) ?: targetDoc
    val donorById = donorDoc.layers.associateBy { it.id }
    val targetById = cloned.layers.associateBy { it.id }
    val targetByRole = cloned.layers.groupBy(::inferRole)

    val mappingLog = mutableListOf<RoleMappingEntry>()
    var applied = 0
    var skippedMissing = 0
    var blockedPrivate = 0

    var nextDoc = cloned.copy(
      id = UUID.randomUUID().toString(),
      title = "${cloned.title} · Reincarnated",
      updatedAt = System.currentTimeMillis(),
    )

    for (prop in deltaReport.changes) {
      if (prop.id !in selectedPropertyIds) {
        mappingLog.add(
          RoleMappingEntry(
            propertyId = prop.id,
            sourceRole = prop.role,
            status = RoleMappingStatus.USER_EXCLUDED,
            note = "Excluded by owner",
          )
        )
        continue
      }

      if (prop.isPrivateOrPersonal) {
        blockedPrivate++
        mappingLog.add(
          RoleMappingEntry(
            propertyId = prop.id,
            sourceRole = prop.role,
            status = RoleMappingStatus.SKIPPED_PRIVATE,
            note = "Personal mask, retouch coords, or private asset never transfers automatically.",
          )
        )
        continue
      }

      val mode = modesByPropertyId[prop.id] ?: AdjustmentTransferMode.ABSOLUTE

      // Document-level property
      if (prop.sourceLayerId == null) {
        if (prop.propertyKey == "doc.backgroundColorArgb") {
          nextDoc = nextDoc.copy(backgroundColorArgb = donorDoc.backgroundColorArgb)
          applied++
          mappingLog.add(RoleMappingEntry(prop.id, prop.role, null, "Document", mode, RoleMappingStatus.MAPPED))
        }
        continue
      }

      val donorLayer = donorById[prop.sourceLayerId] ?: continue
      val explicitId = explicitRoleToLayerId[prop.role]
      val targetLayer = if (explicitId != null) targetById[explicitId] else targetByRole[prop.role]?.firstOrNull()

      if (targetLayer == null) {
        skippedMissing++
        mappingLog.add(
          RoleMappingEntry(
            propertyId = prop.id,
            sourceRole = prop.role,
            status = RoleMappingStatus.SKIPPED_MISSING,
            note = "Role '${prop.role.label}' absent in target composition — skipped visibly.",
          )
        )
        continue
      }

      nextDoc = nextDoc.copy(
        layers = nextDoc.layers.map { l ->
          if (l.id != targetLayer.id) l else applyPropertyToLayer(l, donorLayer, prop, mode)
        }
      )
      applied++
      mappingLog.add(
        RoleMappingEntry(
          propertyId = prop.id,
          sourceRole = prop.role,
          targetLayerId = targetLayer.id,
          targetLayerName = targetLayer.name,
          mode = mode,
          status = RoleMappingStatus.MAPPED,
        )
      )
    }

    return ReincarnationTransferResult(
      outputDocument = nextDoc,
      appliedCount = applied,
      skippedMissingCount = skippedMissing,
      blockedPrivateCount = blockedPrivate,
      mappingLog = mappingLog,
    )
  }

  private fun applyPropertyToLayer(
    target: LayerItem,
    donor: LayerItem,
    prop: RevisionDiffProperty,
    mode: AdjustmentTransferMode,
  ): LayerItem {
    val delta = prop.numericDelta ?: 0f
    return when (prop.propertyKey) {
      "layer.opacity" -> {
        val v = if (mode == AdjustmentTransferMode.RELATIVE) target.opacity + delta else donor.opacity
        val clamped = v.coerceIn(0f, 1f)
        when (target) {
          is ImageLayer -> target.copy(opacity = clamped)
          is TextLayer -> target.copy(opacity = clamped)
          is ShapeLayer -> target.copy(opacity = clamped)
        }
      }
      "layer.centerY" -> {
        val v = if (mode == AdjustmentTransferMode.RELATIVE) target.centerY + delta else donor.centerY
        when (target) {
          is ImageLayer -> target.copy(centerY = v)
          is TextLayer -> target.copy(centerY = v)
          is ShapeLayer -> target.copy(centerY = v)
        }
      }
      "image.brightness" -> {
        if (target is ImageLayer && donor is ImageLayer) {
          val br = if (mode == AdjustmentTransferMode.RELATIVE) target.adjustments.brightness + delta else donor.adjustments.brightness
          target.copy(adjustments = target.adjustments.copy(brightness = br.coerceIn(0f, 200f)))
        } else target
      }
      "image.contrast" -> {
        if (target is ImageLayer && donor is ImageLayer) {
          val ct = if (mode == AdjustmentTransferMode.RELATIVE) target.adjustments.contrast + delta else donor.adjustments.contrast
          target.copy(adjustments = target.adjustments.copy(contrast = ct.coerceIn(0f, 200f)))
        } else target
      }
      "text.fontSizePx" -> {
        if (target is TextLayer && donor is TextLayer) {
          val fs = if (mode == AdjustmentTransferMode.RELATIVE) target.fontSizePx + delta else donor.fontSizePx
          target.copy(fontSizePx = fs.coerceIn(12f, 900f))
        } else target
      }
      "text.colorArgb" -> {
        if (target is TextLayer && donor is TextLayer) target.copy(colorArgb = donor.colorArgb) else target
      }
      "text.font" -> {
        if (target is TextLayer && donor is TextLayer) {
          target.copy(fontSha256 = donor.fontSha256, fontDisplayName = donor.fontDisplayName)
        } else target
      }
      else -> target
    }
  }
}
