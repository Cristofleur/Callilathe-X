package com.example.domain.automation

import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.FormatTargetSpec
import com.example.domain.model.IdentityKit
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerItem
import com.example.domain.model.OrnamentSpec
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import kotlin.math.min

/**
 * E08: Identity & Production Automation engine.
 * Includes RFC-4180 CSV parser, variable-field data merge ({{key}}), proportional format
 * adaptation, permanent IdentityKit application, and linked-object propagation.
 */
object ProductionAutomationEngine {

  /**
   * Parses RFC-4180 CSV with quoted fields, escaped quotes (""), and CRLF/LF newlines
   * into a list of column-keyed maps using the first row as headers.
   */
  fun parseCsvRows(csvText: String): List<Map<String, String>> {
    val rows = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val field = StringBuilder()
    var inQuotes = false
    var i = 0
    val src = csvText.trimStart('\uFEFF')

    while (i < src.length) {
      val c = src[i]
      if (inQuotes) {
        if (c == '"') {
          if (i + 1 < src.length && src[i + 1] == '"') {
            field.append('"')
            i++
          } else {
            inQuotes = false
          }
        } else {
          field.append(c)
        }
      } else {
        when (c) {
          '"' -> inQuotes = true
          ',' -> {
            currentRow.add(field.toString().trim())
            field.clear()
          }
          '\n' -> {
            currentRow.add(field.toString().trim())
            field.clear()
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
            currentRow.clear()
          }
          '\r' -> Unit
          else -> field.append(c)
        }
      }
      i++
    }
    if (field.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow.add(field.toString().trim())
      if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
    }

    if (rows.size < 2) return emptyList()
    val headers = rows.first()
    return rows.drop(1).map { values ->
      val map = linkedMapOf<String, String>()
      headers.forEachIndexed { idx, h ->
        if (h.isNotBlank()) map[h] = values.getOrElse(idx) { "" }
      }
      map
    }
  }

  private val templateTokenRegex = Regex("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*\\}\\}")

  fun substituteVariables(input: String, row: Map<String, String>): String {
    return templateTokenRegex.replace(input) { match ->
      val key = match.groupValues[1]
      row[key] ?: row.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value ?: match.value
    }
  }

  fun mergeCsvIntoDocuments(
    template: CompositionDocument,
    rows: List<Map<String, String>>,
  ): List<CompositionDocument> {
    if (rows.isEmpty()) return emptyList()
    val templateJson = DocumentCodec.encode(template)
    return rows.map { row ->
      val clone = DocumentCodec.decode(templateJson) ?: template
      val nextLayers = clone.layers.map { layer ->
        if (layer is TextLayer) {
          val meta = ExpansionCodec.readLayerMeta(layer)
          val replaced = if (!meta.variableFieldKey.isNullOrBlank()) {
            row[meta.variableFieldKey] ?: substituteVariables(layer.text, row)
          } else {
            substituteVariables(layer.text, row)
          }
          layer.copy(text = replaced)
        } else {
          layer
        }
      }
      clone.copy(layers = nextLayers)
    }
  }

  /**
   * Adapts a CompositionDocument proportionally into any target format (Square, Story, Wide, A4, etc.)
   * without clipping or distorting layer aspect ratios.
   */
  fun adaptDocumentToFormat(doc: CompositionDocument, target: FormatTargetSpec): CompositionDocument {
    val oldW = doc.widthPx.coerceAtLeast(1).toFloat()
    val oldH = doc.heightPx.coerceAtLeast(1).toFloat()
    val newW = target.widthPx.coerceAtLeast(64).toFloat()
    val newH = target.heightPx.coerceAtLeast(64).toFloat()
    val sx = newW / oldW
    val sy = newH / oldH
    val uniform = min(sx, sy)

    val adaptedLayers = doc.layers.map { layer ->
      val nx = (layer.centerX / oldW) * newW
      val ny = (layer.centerY / oldH) * newH
      when (layer) {
        is ImageLayer -> layer.copy(
          centerX = nx,
          centerY = ny,
          baseWidth = (layer.baseWidth * uniform).coerceIn(16f, newW * 4f),
          baseHeight = (layer.baseHeight * uniform).coerceIn(16f, newH * 4f),
        )
        is TextLayer -> layer.copy(
          centerX = nx,
          centerY = ny,
          fontSizePx = (layer.fontSizePx * uniform).coerceIn(14f, 900f),
          boxWidth = (layer.boxWidth * sx).coerceIn(80f, newW * 1.4f),
          letterSpacingPx = layer.letterSpacingPx * uniform,
        )
        is ShapeLayer -> layer.copy(
          centerX = nx,
          centerY = ny,
          width = (layer.width * uniform).coerceIn(16f, newW * 2f),
          height = (layer.height * uniform).coerceIn(16f, newH * 2f),
        )
      }
    }

    return doc.copy(widthPx = target.widthPx, heightPx = target.heightPx, layers = adaptedLayers)
  }

  fun applyIdentityKit(doc: CompositionDocument, kit: IdentityKit): CompositionDocument {
    val primaryBg = kit.paletteColorsArgb.firstOrNull() ?: doc.backgroundColorArgb
    val accent = kit.paletteColorsArgb.getOrNull(1) ?: kit.paletteColorsArgb.firstOrNull() ?: 0xFFC00065.toInt()
    val ink = kit.paletteColorsArgb.lastOrNull() ?: 0xFFE7D7B5.toInt()

    val updatedLayers = doc.layers.mapIndexed { idx, layer ->
      when (layer) {
        is TextLayer -> {
          val usePrimary = idx == 0 || layer.fontSizePx >= 110f
          layer.copy(
            fontSha256 = if (usePrimary) kit.primaryFontSha256 else kit.secondaryFontSha256 ?: kit.primaryFontSha256,
            fontDisplayName = if (usePrimary) kit.primaryFontName else kit.secondaryFontName,
            colorArgb = ink,
          )
        }
        is ShapeLayer -> layer.copy(fillArgb = accent)
        is ImageLayer -> layer
      }
    }.toMutableList()

    if (kit.signatureText.isNotBlank() && updatedLayers.none { it is TextLayer && it.text == kit.signatureText }) {
      updatedLayers += TextLayer(
        name = "${kit.name} Signature",
        text = kit.signatureText,
        fontSha256 = kit.secondaryFontSha256 ?: kit.primaryFontSha256,
        fontDisplayName = kit.secondaryFontName,
        fontSizePx = (min(doc.widthPx, doc.heightPx) * 0.03f).coerceIn(28f, 110f),
        colorArgb = ink,
        centerX = doc.widthPx * 0.5f,
        centerY = doc.heightPx * 0.91f,
        boxWidth = doc.widthPx * 0.72f,
      )
    }

    val updatedDoc = doc.copy(
      backgroundColorArgb = if (doc.isTransparent) doc.backgroundColorArgb else primaryBg,
      layers = updatedLayers,
    )
    return ExpansionCodec.withDocMeta(updatedDoc) { meta ->
      meta.copy(
        ornament = OrnamentSpec(
          enabled = true,
          kind = kit.defaultOrnament,
          colorArgb = accent,
          strokeWidthPx = maxOf(3f, min(doc.widthPx, doc.heightPx) * 0.0025f),
          scale = 0.92f,
          opacity = 0.88f,
        ),
      )
    }
  }

  /**
   * Propagates editable visual properties from a source linked layer to all peer layers
   * sharing the same linkedObjectId within a composition.
   */
  fun propagateLinkedObjects(doc: CompositionDocument, sourceLayer: LayerItem): CompositionDocument {
    val linkId = ExpansionCodec.readLayerMeta(sourceLayer).linkedObjectId ?: return doc
    val next = doc.layers.map { candidate ->
      if (candidate.id == sourceLayer.id) {
        candidate
      } else if (ExpansionCodec.readLayerMeta(candidate).linkedObjectId == linkId) {
        when {
          candidate is TextLayer && sourceLayer is TextLayer ->
            candidate.copy(
              text = sourceLayer.text,
              fontSha256 = sourceLayer.fontSha256,
              fontDisplayName = sourceLayer.fontDisplayName,
              colorArgb = sourceLayer.colorArgb,
              effects = sourceLayer.effects,
              sorcery = sourceLayer.sorcery,
            )
          candidate is ShapeLayer && sourceLayer is ShapeLayer ->
            candidate.copy(
              kind = sourceLayer.kind,
              fillArgb = sourceLayer.fillArgb,
              cornerRadiusRatio = sourceLayer.cornerRadiusRatio,
              effects = sourceLayer.effects,
            )
          candidate is ImageLayer && sourceLayer is ImageLayer ->
            candidate.copy(
              assetSha256 = sourceLayer.assetSha256,
              adjustments = sourceLayer.adjustments,
              opticalGrade = sourceLayer.opticalGrade,
              effects = sourceLayer.effects,
            )
          else -> candidate
        }
      } else {
        candidate
      }
    }
    return doc.copy(layers = next)
  }
}
