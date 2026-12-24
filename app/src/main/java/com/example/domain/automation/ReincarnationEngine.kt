package com.example.domain.automation

import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.ReincarnationBlueprint
import com.example.domain.model.ReincarnationSelection
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import java.util.UUID

/**
 * E09: The Reincarnation Engine.
 * Captures an entire aesthetic blueprint from a composition and selectively applies it
 * into a strictly independent cloned CompositionDocument (fresh UUIDs, zero mutation to source).
 */
object ReincarnationEngine {

  fun captureBlueprint(
    doc: CompositionDocument,
    name: String,
    sourceProjectTitle: String,
    tags: List<String> = emptyList(),
    notes: String = "",
  ): ReincarnationBlueprint {
    return ReincarnationBlueprint(
      id = UUID.randomUUID().toString(),
      name = name.ifBlank { "Blueprint" },
      sourceProjectTitle = sourceProjectTitle,
      tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
      notes = notes.trim(),
      snapshotDocumentJson = DocumentCodec.encode(doc),
      createdAt = System.currentTimeMillis(),
    )
  }

  /**
   * Produces a brand-new cloned CompositionDocument by selectively inheriting aesthetics
   * from [blueprint] onto [targetDoc] according to [selection]. Never mutates either input.
   */
  fun applyBlueprint(
    targetDoc: CompositionDocument,
    blueprint: ReincarnationBlueprint,
    selection: ReincarnationSelection,
  ): CompositionDocument {
    val srcDoc = DocumentCodec.decode(blueprint.snapshotDocumentJson) ?: return targetDoc
    val targetClone = DocumentCodec.decode(DocumentCodec.encode(targetDoc)) ?: targetDoc
    val srcMeta = ExpansionCodec.readDocMeta(srcDoc)
    val dstMeta = ExpansionCodec.readDocMeta(targetClone)

    // Map source aesthetics onto cloned target layers with fresh UUIDs
    val srcImages = srcDoc.layers.filterIsInstance<ImageLayer>()
    val srcTexts = srcDoc.layers.filterIsInstance<TextLayer>()
    val srcShapes = srcDoc.layers.filterIsInstance<ShapeLayer>()

    val newLayers = targetClone.layers.mapIndexed { idx, layer ->
      val freshId = UUID.randomUUID().toString()
      when (layer) {
        is ImageLayer -> {
          val donor = srcImages.getOrNull(idx % srcImages.size.coerceAtLeast(1))
          val nextBase = layer.copy(
            id = freshId,
            centerX = if (selection.layout && donor != null) donor.centerX else layer.centerX,
            centerY = if (selection.layout && donor != null) donor.centerY else layer.centerY,
            rotationDeg = if (selection.layout && donor != null) donor.rotationDeg else layer.rotationDeg,
            baseWidth = if (selection.layout && donor != null) donor.baseWidth else layer.baseWidth,
            baseHeight = if (selection.layout && donor != null) donor.baseHeight else layer.baseHeight,
            opacity = if (selection.effects && donor != null) donor.opacity else layer.opacity,
            blendMode = if (selection.effects && donor != null) donor.blendMode else layer.blendMode,
            effects = if (selection.effects && donor != null) donor.effects else layer.effects,
            maskOps = if (selection.masks && donor != null) donor.maskOps else layer.maskOps,
            materialTreatment = if (selection.materials && donor != null) donor.materialTreatment else layer.materialTreatment,
            adjustments = if (selection.grading && donor != null) donor.adjustments else layer.adjustments,
            opticalGrade = if (selection.grading && donor != null) donor.opticalGrade else layer.opticalGrade,
            chromaticRules = if (selection.colorMappings && donor != null) donor.chromaticRules else layer.chromaticRules,
            chromaticAuthority = if (selection.colorMappings && donor != null) donor.chromaticAuthority else layer.chromaticAuthority,
            assetSha256 = if (selection.preserveReplaceableAssets || donor == null) layer.assetSha256 else donor.assetSha256,
          )
          if (donor != null) {
            val donorMeta = ExpansionCodec.readLayerMeta(donor)
            ExpansionCodec.withLayerMeta(nextBase) { m ->
              m.copy(
                materialFill = if (selection.materials) donorMeta.materialFill else m.materialFill,
                surface = if (selection.surface) donorMeta.surface else m.surface,
              )
            }
          } else nextBase
        }
        is TextLayer -> {
          val donor = srcTexts.getOrNull(idx % srcTexts.size.coerceAtLeast(1))
          val nextBase = layer.copy(
            id = freshId,
            fontSha256 = if (selection.typography && donor != null) donor.fontSha256 else layer.fontSha256,
            fontDisplayName = if (selection.typography && donor != null) donor.fontDisplayName else layer.fontDisplayName,
            fontSizePx = if (selection.typography && donor != null) donor.fontSizePx else layer.fontSizePx,
            letterSpacingPx = if (selection.typography && donor != null) donor.letterSpacingPx else layer.letterSpacingPx,
            lineHeightMultiplier = if (selection.typography && donor != null) donor.lineHeightMultiplier else layer.lineHeightMultiplier,
            letterCase = if (selection.typography && donor != null) donor.letterCase else layer.letterCase,
            sorcery = if (selection.typography && donor != null) donor.sorcery else layer.sorcery,
            colorArgb = if (selection.colorMappings && donor != null) donor.colorArgb else layer.colorArgb,
            centerX = if (selection.layout && donor != null) donor.centerX else layer.centerX,
            centerY = if (selection.layout && donor != null) donor.centerY else layer.centerY,
            rotationDeg = if (selection.layout && donor != null) donor.rotationDeg else layer.rotationDeg,
            effects = if (selection.effects && donor != null) donor.effects else layer.effects,
            blendMode = if (selection.effects && donor != null) donor.blendMode else layer.blendMode,
          )
          if (donor != null) {
            val donorMeta = ExpansionCodec.readLayerMeta(donor)
            ExpansionCodec.withLayerMeta(nextBase) { m ->
              m.copy(
                outlineOnly = if (selection.typography) donorMeta.outlineOnly else m.outlineOnly,
                variableAxes = if (selection.typography) donorMeta.variableAxes else m.variableAxes,
                materialFill = if (selection.materials) donorMeta.materialFill else m.materialFill,
                surface = if (selection.surface) donorMeta.surface else m.surface,
              )
            }
          } else nextBase
        }
        is ShapeLayer -> {
          val donor = srcShapes.getOrNull(idx % srcShapes.size.coerceAtLeast(1))
          val nextBase = layer.copy(
            id = freshId,
            kind = if (selection.layout && donor != null) donor.kind else layer.kind,
            fillArgb = if (selection.colorMappings && donor != null) donor.fillArgb else layer.fillArgb,
            centerX = if (selection.layout && donor != null) donor.centerX else layer.centerX,
            centerY = if (selection.layout && donor != null) donor.centerY else layer.centerY,
            width = if (selection.layout && donor != null) donor.width else layer.width,
            height = if (selection.layout && donor != null) donor.height else layer.height,
            effects = if (selection.effects && donor != null) donor.effects else layer.effects,
            blendMode = if (selection.effects && donor != null) donor.blendMode else layer.blendMode,
          )
          if (donor != null) {
            val donorMeta = ExpansionCodec.readLayerMeta(donor)
            ExpansionCodec.withLayerMeta(nextBase) { m ->
              m.copy(
                materialFill = if (selection.materials) donorMeta.materialFill else m.materialFill,
                surface = if (selection.surface) donorMeta.surface else m.surface,
                gradientMesh = if (selection.colorMappings) donorMeta.gradientMesh else m.gradientMesh,
              )
            }
          } else nextBase
        }
      }
    }

    val mergedDoc = targetClone.copy(
      backgroundColorArgb = if (selection.colorMappings) srcDoc.backgroundColorArgb else targetClone.backgroundColorArgb,
      layers = newLayers,
    )

    return ExpansionCodec.withDocMeta(mergedDoc) {
      dstMeta.copy(
        ornament = if (selection.ornaments) srcMeta.ornament else dstMeta.ornament,
        lightArchitect = if (selection.lighting) srcMeta.lightArchitect else dstMeta.lightArchitect,
        surface = if (selection.surface) srcMeta.surface else dstMeta.surface,
      )
    }
  }
}
