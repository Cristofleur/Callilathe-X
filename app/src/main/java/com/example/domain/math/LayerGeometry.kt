package com.example.domain.math

import com.example.domain.typography.TextSizePolicy
import com.example.domain.model.CropInsets
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerItem
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

enum class CropEdge {
  LEFT,
  TOP,
  RIGHT,
  BOTTOM,
}

enum class AlignMode {
  LEFT,
  CENTER_X,
  RIGHT,
  TOP,
  CENTER_Y,
  BOTTOM,
  DISTRIBUTE_X,
  DISTRIBUTE_Y,
}

data class CanvasPoint(val x: Float, val y: Float)

data class LayerBounds(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
) {
  val width: Float get() = right - left
  val height: Float get() = bottom - top
  val centerX: Float get() = (left + right) / 2f
  val centerY: Float get() = (top + bottom) / 2f
}

object LayerGeometry {
  fun canvasToLocal(
    canvasX: Float,
    canvasY: Float,
    centerX: Float,
    centerY: Float,
    rotationDeg: Float,
  ): CanvasPoint {
    val dx = canvasX - centerX
    val dy = canvasY - centerY
    val rad = -rotationDeg * (PI.toFloat() / 180f)
    val c = cos(rad)
    val s = sin(rad)
    return CanvasPoint(
      x = dx * c - dy * s,
      y = dx * s + dy * c,
    )
  }

  fun localToCanvas(
    localX: Float,
    localY: Float,
    centerX: Float,
    centerY: Float,
    rotationDeg: Float,
  ): CanvasPoint {
    val rad = rotationDeg * (PI.toFloat() / 180f)
    val c = cos(rad)
    val s = sin(rad)
    return CanvasPoint(
      x = centerX + localX * c - localY * s,
      y = centerY + localX * s + localY * c,
    )
  }

  fun deltaToLocal(dx: Float, dy: Float, rotationDeg: Float): CanvasPoint {
    val rad = -rotationDeg * (PI.toFloat() / 180f)
    val c = cos(rad)
    val s = sin(rad)
    return CanvasPoint(
      x = dx * c - dy * s,
      y = dx * s + dy * c,
    )
  }

  fun visibleCornersCanvas(layer: LayerItem): List<CanvasPoint> {
    val (l, t, r, b) =
      when (layer) {
        is ImageLayer -> listOf(layer.localLeft, layer.localTop, layer.localRight, layer.localBottom)
        is TextLayer -> {
          val hw = layer.boxWidth / 2f
          val hh = layer.estimatedHeight / 2f
          listOf(-hw, -hh, hw, hh)
        }
        is ShapeLayer -> {
          val hw = layer.width / 2f
          val hh = layer.height / 2f
          listOf(-hw, -hh, hw, hh)
        }
      }
    val skewTan = tan(layer.effects.skewXDeg * (PI.toFloat() / 180f))
    return listOf(
      localToCanvas(l + t * skewTan, t, layer.centerX, layer.centerY, layer.rotationDeg),
      localToCanvas(r + t * skewTan, t, layer.centerX, layer.centerY, layer.rotationDeg),
      localToCanvas(r + b * skewTan, b, layer.centerX, layer.centerY, layer.rotationDeg),
      localToCanvas(l + b * skewTan, b, layer.centerX, layer.centerY, layer.rotationDeg),
    )
  }

  fun boundingBox(layer: LayerItem): LayerBounds {
    val pts = visibleCornersCanvas(layer)
    return LayerBounds(
      left = pts.minOf { it.x },
      top = pts.minOf { it.y },
      right = pts.maxOf { it.x },
      bottom = pts.maxOf { it.y },
    )
  }

  fun hitTest(layer: LayerItem, canvasX: Float, canvasY: Float, paddingCanvas: Float = 24f): Boolean {
    if (!layer.visible) return false
    val unrotated = canvasToLocal(canvasX, canvasY, layer.centerX, layer.centerY, layer.rotationDeg)
    val skewTan = tan(layer.effects.skewXDeg * (PI.toFloat() / 180f))
    val lx = unrotated.x - unrotated.y * skewTan
    val ly = unrotated.y
    return when (layer) {
      is ImageLayer -> {
        lx in (layer.localLeft - paddingCanvas)..(layer.localRight + paddingCanvas) &&
          ly in (layer.localTop - paddingCanvas)..(layer.localBottom + paddingCanvas)
      }
      is TextLayer -> {
        val hw = layer.boxWidth / 2f + paddingCanvas
        val hh = layer.estimatedHeight / 2f + paddingCanvas
        lx in -hw..hw && ly in -hh..hh
      }
      is ShapeLayer -> {
        val hw = layer.width / 2f + paddingCanvas
        val hh = layer.height / 2f + paddingCanvas
        lx in -hw..hw && ly in -hh..hh
      }
    }
  }

  fun snapDeltaToCanvas(
    layer: LayerItem,
    proposedCenterX: Float,
    proposedCenterY: Float,
    canvasW: Int,
    canvasH: Int,
    thresholdPx: Float = 18f,
  ): CanvasPoint {
    val shifted = translateLayer(layer, proposedCenterX - layer.centerX, proposedCenterY - layer.centerY)
    val bounds = boundingBox(shifted)
    var dx = 0f
    var dy = 0f
    val cxCanvas = canvasW / 2f
    val cyCanvas = canvasH / 2f
    when {
      abs(bounds.left) <= thresholdPx -> dx = -bounds.left
      abs(bounds.right - canvasW) <= thresholdPx -> dx = canvasW - bounds.right
      abs(bounds.centerX - cxCanvas) <= thresholdPx -> dx = cxCanvas - bounds.centerX
    }
    when {
      abs(bounds.top) <= thresholdPx -> dy = -bounds.top
      abs(bounds.bottom - canvasH) <= thresholdPx -> dy = canvasH - bounds.bottom
      abs(bounds.centerY - cyCanvas) <= thresholdPx -> dy = cyCanvas - bounds.centerY
    }
    return CanvasPoint(proposedCenterX + dx, proposedCenterY + dy)
  }

  fun applyCropEdgeDelta(
    layer: ImageLayer,
    edge: CropEdge,
    canvasDx: Float,
    canvasDy: Float,
  ): ImageLayer {
    val localDelta = deltaToLocal(canvasDx, canvasDy, layer.rotationDeg)
    val effDx = if (layer.effects.flipX) -localDelta.x else localDelta.x
    val effDy = if (layer.effects.flipY) -localDelta.y else localDelta.y
    val nextCrop =
      when (edge) {
        CropEdge.LEFT -> {
          val deltaNorm = effDx / layer.baseWidth.coerceAtLeast(1f)
          layer.crop.copy(left = layer.crop.left + deltaNorm)
        }
        CropEdge.RIGHT -> {
          val deltaNorm = -effDx / layer.baseWidth.coerceAtLeast(1f)
          layer.crop.copy(right = layer.crop.right + deltaNorm)
        }
        CropEdge.TOP -> {
          val deltaNorm = effDy / layer.baseHeight.coerceAtLeast(1f)
          layer.crop.copy(top = layer.crop.top + deltaNorm)
        }
        CropEdge.BOTTOM -> {
          val deltaNorm = -effDy / layer.baseHeight.coerceAtLeast(1f)
          layer.crop.copy(bottom = layer.crop.bottom + deltaNorm)
        }
      }.clamped()
    return layer.copy(crop = nextCrop)
  }

  fun setCropInsets(layer: ImageLayer, crop: CropInsets): ImageLayer =
    layer.copy(crop = crop.clamped())

  fun resizeImageVisible(
    layer: ImageLayer,
    targetVisibleWidth: Float,
    targetVisibleHeight: Float,
  ): ImageLayer {
    val wf = layer.crop.visibleWidthFraction
    val hf = layer.crop.visibleHeightFraction
    val newBaseW = (targetVisibleWidth / wf).coerceAtLeast(20f)
    val newBaseH = (targetVisibleHeight / hf).coerceAtLeast(20f)
    return layer.copy(baseWidth = newBaseW, baseHeight = newBaseH)
  }

  fun fitLayerToCanvas(layer: LayerItem, canvasW: Int, canvasH: Int, fillMode: Boolean = false): LayerItem {
    val cw = canvasW.toFloat()
    val ch = canvasH.toFloat()
    val factor = if (fillMode) 1f else 0.9f
    return when (layer) {
      is ImageLayer -> {
        val visW = layer.visibleWidth.coerceAtLeast(1f)
        val visH = layer.visibleHeight.coerceAtLeast(1f)
        val scale =
          if (fillMode) maxOf(cw / visW, ch / visH)
          else minOf((cw * factor) / visW, (ch * factor) / visH)
        val scaled = resizeImageVisible(layer, visW * scale, visH * scale)
        val offsetLocal =
          localToCanvas(
            scaled.localVisibleCenterX,
            scaled.localVisibleCenterY,
            0f,
            0f,
            scaled.rotationDeg,
          )
        scaled.copy(
          centerX = cw / 2f - offsetLocal.x,
          centerY = ch / 2f - offsetLocal.y,
        )
      }
      is TextLayer -> {
        val scale = if (fillMode) maxOf(cw / layer.visibleWidth.coerceAtLeast(1f), ch / layer.visibleHeight.coerceAtLeast(1f))
          else minOf(cw * factor / layer.visibleWidth.coerceAtLeast(1f), ch * factor / layer.visibleHeight.coerceAtLeast(1f))
        TextSizePolicy.scale(layer, scale).copy(centerX = cw / 2f, centerY = ch / 2f)
      }
      is ShapeLayer -> {
        val scale =
          if (fillMode) maxOf(cw / layer.width.coerceAtLeast(1f), ch / layer.height.coerceAtLeast(1f))
          else minOf((cw * factor) / layer.width.coerceAtLeast(1f), (ch * factor) / layer.height.coerceAtLeast(1f))
        layer.copy(
          centerX = cw / 2f,
          centerY = ch / 2f,
          width = (layer.width * scale).coerceAtLeast(24f),
          height = (layer.height * scale).coerceAtLeast(24f),
        )
      }
    }
  }

  fun translateLayer(layer: LayerItem, dx: Float, dy: Float): LayerItem =
    when (layer) {
      is ImageLayer -> layer.copy(centerX = layer.centerX + dx, centerY = layer.centerY + dy)
      is TextLayer -> layer.copy(centerX = layer.centerX + dx, centerY = layer.centerY + dy)
      is ShapeLayer -> layer.copy(centerX = layer.centerX + dx, centerY = layer.centerY + dy)
    }

  fun alignAndDistribute(
    layers: List<LayerItem>,
    targetIds: Set<String>,
    mode: AlignMode,
  ): List<LayerItem> {
    val unlockedTargets = layers.filter { it.id in targetIds && !it.locked }
    if (unlockedTargets.size < 2 && mode != AlignMode.DISTRIBUTE_X && mode != AlignMode.DISTRIBUTE_Y) {
      if (unlockedTargets.isEmpty()) return layers
    }
    if ((mode == AlignMode.DISTRIBUTE_X || mode == AlignMode.DISTRIBUTE_Y) && unlockedTargets.size < 3) {
      return layers
    }

    val boundsMap = unlockedTargets.associate { it.id to boundingBox(it) }
    val unionLeft = boundsMap.values.minOf { it.left }
    val unionRight = boundsMap.values.maxOf { it.right }
    val unionTop = boundsMap.values.minOf { it.top }
    val unionBottom = boundsMap.values.maxOf { it.bottom }

    val deltas = mutableMapOf<String, CanvasPoint>()
    when (mode) {
      AlignMode.LEFT ->
        unlockedTargets.forEach { l -> deltas[l.id] = CanvasPoint(unionLeft - boundsMap[l.id]!!.left, 0f) }
      AlignMode.RIGHT ->
        unlockedTargets.forEach { l -> deltas[l.id] = CanvasPoint(unionRight - boundsMap[l.id]!!.right, 0f) }
      AlignMode.CENTER_X -> {
        val ucx = (unionLeft + unionRight) / 2f
        unlockedTargets.forEach { l -> deltas[l.id] = CanvasPoint(ucx - boundsMap[l.id]!!.centerX, 0f) }
      }
      AlignMode.TOP ->
        unlockedTargets.forEach { l -> deltas[l.id] = CanvasPoint(0f, unionTop - boundsMap[l.id]!!.top) }
      AlignMode.BOTTOM ->
        unlockedTargets.forEach { l -> deltas[l.id] = CanvasPoint(0f, unionBottom - boundsMap[l.id]!!.bottom) }
      AlignMode.CENTER_Y -> {
        val ucy = (unionTop + unionBottom) / 2f
        unlockedTargets.forEach { l -> deltas[l.id] = CanvasPoint(0f, ucy - boundsMap[l.id]!!.centerY) }
      }
      AlignMode.DISTRIBUTE_X -> {
        val sorted = unlockedTargets.sortedBy { boundsMap[it.id]!!.left }
        val totalSpan = unionRight - unionLeft
        val occupied = sorted.sumOf { boundsMap[it.id]!!.width.toDouble() }.toFloat()
        val gap = (totalSpan - occupied) / (sorted.size - 1)
        var cursor = unionLeft
        for (l in sorted) {
          val b = boundsMap[l.id]!!
          deltas[l.id] = CanvasPoint(cursor - b.left, 0f)
          cursor += b.width + gap
        }
      }
      AlignMode.DISTRIBUTE_Y -> {
        val sorted = unlockedTargets.sortedBy { boundsMap[it.id]!!.top }
        val totalSpan = unionBottom - unionTop
        val occupied = sorted.sumOf { boundsMap[it.id]!!.height.toDouble() }.toFloat()
        val gap = (totalSpan - occupied) / (sorted.size - 1)
        var cursor = unionTop
        for (l in sorted) {
          val b = boundsMap[l.id]!!
          deltas[l.id] = CanvasPoint(0f, cursor - b.top)
          cursor += b.height + gap
        }
      }
    }

    return layers.map { l ->
      val d = deltas[l.id] ?: return@map l
      translateLayer(l, d.x, d.y)
    }
  }

  fun transformCollective(
    layers: List<LayerItem>,
    targetIds: Set<String>,
    dx: Float = 0f,
    dy: Float = 0f,
    scaleMultiplier: Float = 1f,
    rotateDeltaDeg: Float = 0f,
  ): List<LayerItem> {
    val unlocked = layers.filter { it.id in targetIds && !it.locked }
    if (unlocked.isEmpty()) return layers
    val boxes = unlocked.map { boundingBox(it) }
    val pivotX = (boxes.minOf { it.left } + boxes.maxOf { it.right }) / 2f
    val pivotY = (boxes.minOf { it.top } + boxes.maxOf { it.bottom }) / 2f
    val rad = rotateDeltaDeg * (PI.toFloat() / 180f)
    val c = cos(rad)
    val s = sin(rad)

    return layers.map { l ->
      if (l.id !in targetIds || l.locked) return@map l
      val relX = (l.centerX - pivotX) * scaleMultiplier
      val relY = (l.centerY - pivotY) * scaleMultiplier
      val rotX = relX * c - relY * s
      val rotY = relX * s + relY * c
      val nextCx = pivotX + rotX + dx
      val nextCy = pivotY + rotY + dy
      val nextRot = l.rotationDeg + rotateDeltaDeg
      when (l) {
        is ImageLayer ->
          l.copy(
            centerX = nextCx,
            centerY = nextCy,
            baseWidth = (l.baseWidth * scaleMultiplier).coerceAtLeast(16f),
            baseHeight = (l.baseHeight * scaleMultiplier).coerceAtLeast(16f),
            rotationDeg = nextRot,
          )
        is TextLayer ->
          TextSizePolicy.scale(l, scaleMultiplier).copy(
            centerX = nextCx,
            centerY = nextCy,
            rotationDeg = nextRot,
          )
        is ShapeLayer ->
          l.copy(
            centerX = nextCx,
            centerY = nextCy,
            width = (l.width * scaleMultiplier).coerceAtLeast(16f),
            height = (l.height * scaleMultiplier).coerceAtLeast(16f),
            rotationDeg = nextRot,
          )
      }
    }
  }
}
