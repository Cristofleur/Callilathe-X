package com.example.domain.editions

import android.graphics.Bitmap
import android.graphics.Typeface
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.FormPhantomCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.OrnamentKind
import com.example.domain.model.OrnamentSpec
import com.example.domain.model.PhantomShadowSpec
import com.example.domain.model.PhantomShadowType
import com.example.domain.model.ProofAxisConfig
import com.example.domain.model.ProofAxisKind
import com.example.domain.model.ProofManifestEntry
import com.example.domain.model.ProofSheet
import com.example.domain.model.ProofVariant
import com.example.domain.model.ShapeLayer
import com.example.domain.model.SurfaceFinishKind
import com.example.domain.model.TextLayer
import com.example.domain.render.CompositionRenderer
import java.util.UUID
import kotlin.math.roundToInt

/**
 * M6.1 — The Seventeenth Proof.
 * Deterministically generates 16 controlled variations (4x4 grid) plus the untouched original
 * (cell 0), honoring protected layers/properties, per-cell change manifests, cross-variant
 * axis cherry-picking, and lazy bounded preview rendering.
 */
object SeventeenthProofEngine {

  fun defaultAxis(kind: ProofAxisKind): ProofAxisConfig {
    val values = when (kind) {
      ProofAxisKind.PLACEMENT -> listOf("Throat (High)", "Upper Mid", "Core Center", "Hem (Low)")
      ProofAxisKind.TYPOGRAPHY -> listOf("Compact 0.85×", "Standard 1.0×", "Monument 1.18×", "Wide Track +8")
      ProofAxisKind.CHROMATICA -> listOf("Obsidian Gold", "Arterial Plum", "Necrotic Pearl", "Poison Velvet")
      ProofAxisKind.MATERIAL -> listOf("Matte Clean", "Subtle Tarnish", "Gilded Foil", "Heavy Patina")
      ProofAxisKind.LIGHTING -> listOf("Noon Key 90°", "Noir Side 35°", "Back Rim 210°", "Warm Spot 135°")
      ProofAxisKind.SHADOWS -> listOf("Bare (None)", "Soft Drop", "Long Cast 40°", "Grounded Contact")
      ProofAxisKind.TEXTURE_SCALE -> listOf("Fine 0.6×", "Standard 1.0×", "Coarse 1.6×", "Macro 2.4×")
      ProofAxisKind.CROPPING -> listOf("Full Frame", "Inset 4%", "Inset 8%", "Tight 12%")
      ProofAxisKind.ORNAMENTATION -> listOf("Unframed", "Fine Border", "Corner Bloom", "Full Regalia")
    }
    return ProofAxisConfig(kind = kind, label = kind.label, values = values)
  }

  /**
   * Builds a complete 17-entry ProofSheet: cell 0 is the exact untouched source document;
   * cells 1..16 span every `(row, col)` pair of [axisY] x [axisX].
   */
  fun generateSheet(
    source: CompositionDocument,
    axisX: ProofAxisConfig,
    axisY: ProofAxisConfig,
    protectedLayerIds: Set<String> = emptySet(),
    protectedProperties: Set<String> = setOf("primary_image", "signature"),
    seed: Long = 17006L,
  ): ProofSheet {
    require(axisX.values.size == 4) { "Axis X must define exactly 4 values." }
    require(axisY.values.size == 4) { "Axis Y must define exactly 4 values." }

    val sourceJson = DocumentCodec.encode(source)
    val variants = mutableListOf<ProofVariant>()

    // Cell 0: untouched original
    variants.add(
      ProofVariant(
        cellIndex = 0,
        row = -1,
        col = -1,
        isOriginal = true,
        xValueLabel = "Original",
        yValueLabel = "Original",
        seed = seed,
        manifest = emptyList(),
        documentJson = sourceJson,
      )
    )

    var idx = 1
    for (row in 0..3) {
      for (col in 0..3) {
        val cellSeed = seed + row * 101L + col * 17L
        val manifest = mutableListOf<ProofManifestEntry>()
        val baseClone = DocumentCodec.decode(sourceJson) ?: source
        val afterX = applyAxisValue(
          doc = baseClone,
          axis = "X",
          kind = axisX.kind,
          valueIndex = col,
          valueLabel = axisX.values[col],
          protectedLayerIds = protectedLayerIds,
          protectedProperties = protectedProperties,
          manifest = manifest,
        )
        val afterBoth = applyAxisValue(
          doc = afterX,
          axis = "Y",
          kind = axisY.kind,
          valueIndex = row,
          valueLabel = axisY.values[row],
          protectedLayerIds = protectedLayerIds,
          protectedProperties = protectedProperties,
          manifest = manifest,
        )
        variants.add(
          ProofVariant(
            cellIndex = idx++,
            row = row,
            col = col,
            isOriginal = false,
            xValueLabel = axisX.values[col],
            yValueLabel = axisY.values[row],
            seed = cellSeed,
            manifest = manifest,
            documentJson = DocumentCodec.encode(afterBoth),
          )
        )
      }
    }

    return ProofSheet(
      sourceDocumentId = source.id,
      sourceTitle = source.title,
      seed = seed,
      axisX = axisX,
      axisY = axisY,
      protectedLayerIds = protectedLayerIds,
      protectedProperties = protectedProperties,
      variants = variants,
    )
  }

  /** Promotes a single cell into a brand-new independently editable CompositionDocument (fresh UUIDs). */
  fun promoteVariant(
    sheet: ProofSheet,
    cellIndex: Int,
    newTitle: String? = null,
  ): CompositionDocument? {
    val variant = sheet.variants.firstOrNull { it.cellIndex == cellIndex } ?: return null
    val doc = DocumentCodec.decode(variant.documentJson) ?: return null
    val title = newTitle ?: "${sheet.sourceTitle} · Proof #${variant.cellIndex}"
    return cloneWithFreshIds(doc, title)
  }

  /**
   * Cherry-picks Axis X from [xVariantCellIndex] and Axis Y from [yVariantCellIndex],
   * rendering a fresh independent editable CompositionDocument without altering the original.
   */
  fun promoteMixedSelection(
    sheet: ProofSheet,
    xVariantCellIndex: Int,
    yVariantCellIndex: Int,
    newTitle: String? = null,
  ): CompositionDocument? {
    val orig = sheet.variants.firstOrNull { it.isOriginal } ?: return null
    val vx = sheet.variants.firstOrNull { it.cellIndex == xVariantCellIndex } ?: return null
    val vy = sheet.variants.firstOrNull { it.cellIndex == yVariantCellIndex } ?: return null
    val base = DocumentCodec.decode(orig.documentJson) ?: return null
    val manifest = mutableListOf<ProofManifestEntry>()
    val afterX = if (vx.col in 0..3) {
      applyAxisValue(base, "X", sheet.axisX.kind, vx.col, sheet.axisX.values[vx.col], sheet.protectedLayerIds, sheet.protectedProperties, manifest)
    } else base
    val combined = if (vy.row in 0..3) {
      applyAxisValue(afterX, "Y", sheet.axisY.kind, vy.row, sheet.axisY.values[vy.row], sheet.protectedLayerIds, sheet.protectedProperties, manifest)
    } else afterX
    val title = newTitle ?: "${sheet.sourceTitle} · Mix X${vx.col + 1}/Y${vy.row + 1}"
    return cloneWithFreshIds(combined, title)
  }

  /** Lazy bounded thumbnail renderer for contact sheet cells (never allocates full-res). */
  fun renderProofThumbnail(
    variant: ProofVariant,
    bitmapResolver: (String) -> Bitmap?,
    typefaceResolver: (String?) -> Typeface?,
    fallbackTypeface: Typeface?,
    maxEdgePx: Int = 180,
  ): Bitmap? {
    val doc = DocumentCodec.decode(variant.documentJson) ?: return null
    val scale = (maxEdgePx.coerceIn(64, 320).toFloat() / maxOf(doc.widthPx, doc.heightPx).coerceAtLeast(1).toFloat()).coerceIn(0.03f, 1f)
    return runCatching {
      CompositionRenderer.renderFullResBitmap(
        doc = doc,
        bitmapResolver = bitmapResolver,
        typefaceResolver = typefaceResolver,
        fallbackTextTypeface = fallbackTypeface,
        scale = scale,
        useProcessedCache = true,
      )
    }.getOrNull()
  }

  private fun isLayerProtected(
    layerId: String,
    layerName: String,
    isPrimaryImage: Boolean,
    protectedLayerIds: Set<String>,
    protectedProperties: Set<String>,
  ): Boolean {
    if (layerId in protectedLayerIds) return true
    val lower = layerName.lowercase()
    if (isPrimaryImage && "primary_image" in protectedProperties) return true
    if (("signature" in lower || "watermark" in lower) && "signature" in protectedProperties) return true
    return false
  }

  private fun applyAxisValue(
    doc: CompositionDocument,
    axis: String,
    kind: ProofAxisKind,
    valueIndex: Int,
    valueLabel: String,
    protectedLayerIds: Set<String>,
    protectedProperties: Set<String>,
    manifest: MutableList<ProofManifestEntry>,
  ): CompositionDocument {
    val h = doc.heightPx.toFloat().coerceAtLeast(1f)
    val firstImageId = doc.layers.firstOrNull { it is ImageLayer }?.id

    return when (kind) {
      ProofAxisKind.PLACEMENT -> {
        val yFracs = listOf(0.18f, 0.34f, 0.50f, 0.80f)
        val targetY = yFracs[valueIndex.coerceIn(0, 3)] * h
        doc.copy(layers = doc.layers.map { l ->
          if (l is TextLayer) {
            if (isLayerProtected(l.id, l.name, false, protectedLayerIds, protectedProperties)) {
              manifest.add(ProofManifestEntry("${l.name}.centerY", axis, "${l.centerY.roundToInt()}px", "protected", protectedSkipped = true))
              l
            } else {
              manifest.add(ProofManifestEntry("${l.name}.centerY", axis, "${l.centerY.roundToInt()}px", "${targetY.roundToInt()}px"))
              l.copy(centerY = targetY)
            }
          } else l
        })
      }
      ProofAxisKind.TYPOGRAPHY -> {
        val scales = listOf(0.85f, 1.0f, 1.18f, 1.0f)
        val tracking = listOf(0f, 0f, 2f, 8f)
        val sc = scales[valueIndex.coerceIn(0, 3)]
        val tr = tracking[valueIndex.coerceIn(0, 3)]
        doc.copy(layers = doc.layers.map { l ->
          if (l is TextLayer) {
            if (isLayerProtected(l.id, l.name, false, protectedLayerIds, protectedProperties)) {
              manifest.add(ProofManifestEntry("${l.name}.typography", axis, "${l.fontSizePx.roundToInt()}px", "protected", protectedSkipped = true))
              l
            } else {
              val nextSize = (l.fontSizePx * sc).coerceIn(14f, 640f)
              manifest.add(ProofManifestEntry("${l.name}.typography", axis, "${l.fontSizePx.roundToInt()}px / tr ${l.letterSpacingPx}", "${nextSize.roundToInt()}px / tr ${l.letterSpacingPx + tr}"))
              l.copy(fontSizePx = nextSize, letterSpacingPx = l.letterSpacingPx + tr)
            }
          } else l
        })
      }
      ProofAxisKind.CHROMATICA -> {
        val bgColors = listOf(0xFF100D14.toInt(), 0xFF2B0F21.toInt(), 0xFF262328.toInt(), 0xFF0E1D16.toInt())
        val inkColors = listOf(0xFFE7D7B5.toInt(), 0xFFF34DAD.toInt(), 0xFFF0EAE1.toInt(), 0xFFD8DC95.toInt())
        val bg = bgColors[valueIndex.coerceIn(0, 3)]
        val ink = inkColors[valueIndex.coerceIn(0, 3)]
        manifest.add(ProofManifestEntry("document.chromatica", axis, "#%06X".format(0xFFFFFF and doc.backgroundColorArgb), valueLabel))
        doc.copy(
          backgroundColorArgb = if (doc.isTransparent) doc.backgroundColorArgb else bg,
          layers = doc.layers.map { l ->
            when {
              l is TextLayer && !isLayerProtected(l.id, l.name, false, protectedLayerIds, protectedProperties) -> l.copy(colorArgb = ink)
              l is ShapeLayer && !isLayerProtected(l.id, l.name, false, protectedLayerIds, protectedProperties) -> l.copy(fillArgb = ink)
              else -> l
            }
          },
        )
      }
      ProofAxisKind.MATERIAL -> {
        val opacities = listOf(0.0f, 0.35f, 0.72f, 1.0f)
        val finishes = listOf(SurfaceFinishKind.NONE, SurfaceFinishKind.EMBOSS, SurfaceFinishKind.FOIL_GOLD, SurfaceFinishKind.BEVEL)
        val op = opacities[valueIndex.coerceIn(0, 3)]
        val fin = finishes[valueIndex.coerceIn(0, 3)]
        manifest.add(ProofManifestEntry("material.finish", axis, "Base", "${fin.label} (${(op * 100).roundToInt()}%)"))
        val withLayerMats = doc.copy(layers = doc.layers.map { l ->
          if (l is TextLayer && !isLayerProtected(l.id, l.name, false, protectedLayerIds, protectedProperties)) {
            ExpansionCodec.withLayerMeta(l) { meta ->
              meta.copy(
                materialFill = meta.materialFill.copy(enabled = op > 0f, opacity = op.coerceIn(0.1f, 1f)),
                surface = meta.surface.copy(enabled = fin != SurfaceFinishKind.NONE, finish = fin, depth = op),
              )
            }
          } else l
        })
        ExpansionCodec.withDocMeta(withLayerMats) { dm ->
          dm.copy(surface = dm.surface.copy(enabled = fin != SurfaceFinishKind.NONE, finish = fin, depth = op * 0.65f))
        }
      }
      ProofAxisKind.LIGHTING -> {
        val angles = listOf(90f, 35f, 210f, 135f)
        val warmth = listOf(0.0f, -0.25f, -0.1f, 0.35f)
        val ang = angles[valueIndex.coerceIn(0, 3)]
        manifest.add(ProofManifestEntry("document.lightAngle", axis, "Base", "$valueLabel (${ang.roundToInt()}°)"))
        ExpansionCodec.withDocMeta(doc) { dm ->
          dm.copy(
            lightArchitect = dm.lightArchitect.copy(enabled = true, angleDeg = ang, warmth = warmth[valueIndex.coerceIn(0, 3)]),
            sharedLight = dm.sharedLight?.copy(azimuthDeg = ang),
          )
        }
      }
      ProofAxisKind.SHADOWS -> {
        val presets = listOf<PhantomShadowSpec?>(
          null,
          PhantomShadowSpec(name = "Soft Drop", type = PhantomShadowType.DROP, offsetX = 12f, offsetY = 18f, blurRadiusPx = 16f, opacity = 0.55f),
          PhantomShadowSpec(name = "Long Cast", type = PhantomShadowType.DIRECTIONAL_CAST, directionDeg = 40f, projectionLength = 90f, blurRadiusPx = 10f, opacity = 0.65f),
          PhantomShadowSpec(name = "Contact", type = PhantomShadowType.CONTACT, offsetY = 8f, blurRadiusPx = 10f, opacity = 0.72f),
        )
        val spec = presets[valueIndex.coerceIn(0, 3)]
        manifest.add(ProofManifestEntry("layer.phantomShadow", axis, "Base", valueLabel))
        doc.copy(layers = doc.layers.map { l ->
          if (isLayerProtected(l.id, l.name, l.id == firstImageId, protectedLayerIds, protectedProperties)) {
            l
          } else {
            FormPhantomCodec.writeShadows(l, if (spec == null) emptyList() else listOf(spec))
          }
        })
      }
      ProofAxisKind.TEXTURE_SCALE -> {
        val scales = listOf(0.6f, 1.0f, 1.6f, 2.4f)
        val sc = scales[valueIndex.coerceIn(0, 3)]
        manifest.add(ProofManifestEntry("material.tileScale", axis, "1.0×", "${sc}×"))
        doc.copy(layers = doc.layers.map { l ->
          if (isLayerProtected(l.id, l.name, l.id == firstImageId, protectedLayerIds, protectedProperties)) l
          else ExpansionCodec.withLayerMeta(l) { meta ->
            meta.copy(materialFill = meta.materialFill.copy(scale = sc))
          }
        })
      }
      ProofAxisKind.CROPPING -> {
        val insets = listOf(0f, 0.04f, 0.08f, 0.12f)
        val ins = insets[valueIndex.coerceIn(0, 3)]
        manifest.add(ProofManifestEntry("image.cropInset", axis, "0%", "${(ins * 100).roundToInt()}%"))
        doc.copy(layers = doc.layers.map { l ->
          if (l is ImageLayer && !isLayerProtected(l.id, l.name, l.id == firstImageId, protectedLayerIds, protectedProperties)) {
            l.copy(crop = l.crop.copy(left = ins, top = ins, right = ins, bottom = ins))
          } else l
        })
      }
      ProofAxisKind.ORNAMENTATION -> {
        val kinds = listOf<OrnamentKind?>(null, OrnamentKind.FRAME, OrnamentKind.CORNER_BLOOM, OrnamentKind.FRAME)
        val opacities = listOf(0f, 0.45f, 0.72f, 0.95f)
        val k = kinds[valueIndex.coerceIn(0, 3)]
        val op = opacities[valueIndex.coerceIn(0, 3)]
        manifest.add(ProofManifestEntry("document.ornament", axis, "Base", valueLabel))
        ExpansionCodec.withDocMeta(doc) { dm ->
          dm.copy(
            ornament = OrnamentSpec(
              enabled = k != null,
              kind = k ?: OrnamentKind.FRAME,
              opacity = op,
              strokeWidthPx = if (valueIndex == 3) 6f else 3f,
            )
          )
        }
      }
    }
  }

  private fun cloneWithFreshIds(doc: CompositionDocument, newTitle: String): CompositionDocument {
    val clonedLayers = doc.layers.map { l ->
      val fid = UUID.randomUUID().toString()
      when (l) {
        is ImageLayer -> l.copy(id = fid)
        is TextLayer -> l.copy(id = fid)
        is ShapeLayer -> l.copy(id = fid)
      }
    }
    return doc.copy(
      id = UUID.randomUUID().toString(),
      title = newTitle,
      layers = clonedLayers,
      selectedLayerId = clonedLayers.firstOrNull()?.id,
      multiSelectedIds = emptySet(),
      updatedAt = System.currentTimeMillis(),
    )
  }
}
