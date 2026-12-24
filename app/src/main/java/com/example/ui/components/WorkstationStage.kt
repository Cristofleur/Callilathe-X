package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.domain.math.CanvasPoint
import com.example.domain.math.CropEdge
import com.example.domain.math.LayerGeometry
import com.example.domain.model.BasicAdjustments
import com.example.domain.model.ChromaticAuthorityState
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ImageLayer
import com.example.domain.model.MaskOp
import com.example.domain.model.MaterialTreatmentState
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.OpticalGradeState
import com.example.domain.render.CompositionRenderer
import com.example.ui.ViewportState
import com.example.ui.theme.ArmedElegancePalette
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.tan

enum class StageInteractionMode {
  STANDARD,
  EYEDROPPER,
  MASK_BRUSH,
  MASK_POLYGON,
}

data class MaskBrushSettings(
  val restore: Boolean = false,
  val diameterPercent: Float = 12f,
  val softnessPercent: Float = 35f,
  val opacityPercent: Float = 100f,
)

private enum class StageDragTarget {
  NONE,
  VIEWPORT_PAN,
  MOVE_LAYER,
  RESIZE_CORNER,
  CROP_LEFT,
  CROP_TOP,
  CROP_RIGHT,
  CROP_BOTTOM,
  MASK_STROKE,
}

@Composable
fun WorkstationStage(
  doc: CompositionDocument,
  viewport: ViewportState,
  isCropMode: Boolean,
  interactionMode: StageInteractionMode = StageInteractionMode.STANDARD,
  maskBrush: MaskBrushSettings = MaskBrushSettings(),
  pendingPolygonPoints: List<NormalizedPoint> = emptyList(),
  beforeAfterRaw: Boolean = false,
  eyedropperSourceOnly: Boolean = false,
  bitmapGeneration: Int,
  resolvePreviewBitmap: (String) -> Bitmap?,
  resolveTypeface: (String?) -> Typeface?,
  defaultDisplayTypeface: Typeface?,
  onViewportChange: ((ViewportState) -> ViewportState) -> Unit,
  onSelectAtPoint: (Float, Float) -> Boolean,
  onBeginGesture: () -> Unit,
  onMoveLayerBy: (Float, Float) -> Unit,
  onResizeCornerBy: (Float, Float) -> Unit,
  onCropEdgeBy: (CropEdge, Float, Float) -> Unit,
  onCommitGesture: (String) -> Unit,
  onEyedropperColorSampled: (Int) -> Unit = {},
  onCommitMaskBrushStroke: (MaskOp.BrushStroke) -> Unit = {},
  onAddMaskPolygonVertex: (NormalizedPoint) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val padPx = with(density) { 28.dp.toPx() }
  val handleHitPx = with(density) { 30.dp.toPx() }

  val currentDoc by rememberUpdatedState(doc)
  val currentViewport by rememberUpdatedState(viewport)
  val currentCropMode by rememberUpdatedState(isCropMode)
  val currentMode by rememberUpdatedState(interactionMode)
  val currentSourceOnly by rememberUpdatedState(eyedropperSourceOnly)
  val currentMaskBrush by rememberUpdatedState(maskBrush)
  val liveStrokePoints = remember { mutableStateListOf<NormalizedPoint>() }

  BoxWithConstraints(
    modifier =
      modifier
        .background(ArmedElegancePalette.Stage)
        .clipToBounds(),
  ) {
    val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
    val availW = (stageW - padPx).coerceAtLeast(64f)
    val availH = (stageH - padPx).coerceAtLeast(64f)
    val fitScale = minOf(availW / doc.widthPx.toFloat(), availH / doc.heightPx.toFloat())
    val totalScale = fitScale * viewport.zoomMultiplier

    val canvasOriginX = stageW / 2f + viewport.panX - (doc.widthPx * totalScale) / 2f
    val canvasOriginY = stageH / 2f + viewport.panY - (doc.heightPx * totalScale) / 2f

    fun screenToCanvas(sx: Float, sy: Float): CanvasPoint {
      val curTotal = fitScale * currentViewport.zoomMultiplier
      val ox = stageW / 2f + currentViewport.panX - (currentDoc.widthPx * curTotal) / 2f
      val oy = stageH / 2f + currentViewport.panY - (currentDoc.heightPx * curTotal) / 2f
      return CanvasPoint((sx - ox) / curTotal, (sy - oy) / curTotal)
    }

    fun canvasToScreen(cx: Float, cy: Float): Offset {
      val curTotal = fitScale * currentViewport.zoomMultiplier
      val ox = stageW / 2f + currentViewport.panX - (currentDoc.widthPx * curTotal) / 2f
      val oy = stageH / 2f + currentViewport.panY - (currentDoc.heightPx * curTotal) / 2f
      return Offset(ox + cx * curTotal, oy + cy * curTotal)
    }

    fun canvasToLayerNormalized(layer: ImageLayer, cx: Float, cy: Float): NormalizedPoint {
      val unrot = LayerGeometry.canvasToLocal(cx, cy, layer.centerX, layer.centerY, layer.rotationDeg)
      val skewTan = tan(layer.effects.skewXDeg * (PI.toFloat() / 180f))
      var lx = unrot.x - unrot.y * skewTan
      var ly = unrot.y
      if (layer.effects.flipX) lx = -lx
      if (layer.effects.flipY) ly = -ly
      val nx = ((lx + layer.baseWidth / 2f) / layer.baseWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
      val ny = ((ly + layer.baseHeight / 2f) / layer.baseHeight.coerceAtLeast(1f)).coerceIn(0f, 1f)
      return NormalizedPoint(nx, ny)
    }

    fun layerNormalizedToScreen(layer: ImageLayer, np: NormalizedPoint): Offset {
      var lx = (np.x - 0.5f) * layer.baseWidth
      var ly = (np.y - 0.5f) * layer.baseHeight
      if (layer.effects.flipX) lx = -lx
      if (layer.effects.flipY) ly = -ly
      val skewTan = tan(layer.effects.skewXDeg * (PI.toFloat() / 180f))
      val cpt = LayerGeometry.localToCanvas(lx + ly * skewTan, ly, layer.centerX, layer.centerY, layer.rotationDeg)
      return canvasToScreen(cpt.x, cpt.y)
    }

    fun sampleRenderedPixelAt(canvasX: Float, canvasY: Float): Int {
      val d = currentDoc
      val sampleSize = 512f
      val sScale = (sampleSize / maxOf(d.widthPx, d.heightPx).coerceAtLeast(1)).coerceIn(0.05f, 1f)
      val bmp = Bitmap.createBitmap(
        (d.widthPx * sScale).roundToInt().coerceAtLeast(1),
        (d.heightPx * sScale).roundToInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
      )
      return try {
        val c = AndroidCanvas(bmp)
        c.scale(sScale, sScale)
        CompositionRenderer.drawComposition(
          canvas = c,
          doc = d,
          bitmapResolver = resolvePreviewBitmap,
          typefaceResolver = resolveTypeface,
          fallbackTextTypeface = defaultDisplayTypeface,
          clearTransparent = true,
        )
        val px = (canvasX * sScale).roundToInt().coerceIn(0, bmp.width - 1)
        val py = (canvasY * sScale).roundToInt().coerceIn(0, bmp.height - 1)
        bmp.getPixel(px, py)
      } finally {
        if (!bmp.isRecycled) bmp.recycle()
      }
    }

    val renderDoc =
      remember(doc, beforeAfterRaw) {
        if (!beforeAfterRaw) doc
        else {
          doc.copy(
            layers =
              doc.layers.map { l ->
                if (l is ImageLayer) {
                  l.copy(
                    chromaticRules = emptyList(),
                    edgeCutTolerance = null,
                    chromaticAuthority = ChromaticAuthorityState(),
                    materialTreatment = MaterialTreatmentState(),
                    opticalGrade = OpticalGradeState(),
                    adjustments = BasicAdjustments(),
                  )
                } else l
              },
          )
        }
      }

    Canvas(
      modifier =
        Modifier
          .fillMaxSize()
          .pointerInput(doc.id, fitScale) {
            awaitEachGesture {
              val firstDown = awaitFirstDown(requireUnconsumed = false)
              var dragTarget = StageDragTarget.NONE
              var activeGestureCommitted = false
              var prevPointer = firstDown.position
              var multiTouchActive = false
              liveStrokePoints.clear()

              val selected = currentDoc.selectedLayer
              val canvasPt = screenToCanvas(firstDown.position.x, firstDown.position.y)

              if (currentViewport.handMode) {
                dragTarget = StageDragTarget.VIEWPORT_PAN
              } else if (currentMode == StageInteractionMode.EYEDROPPER) {
                val sampled =
                  if (currentSourceOnly && selected is ImageLayer) {
                    val np = canvasToLayerNormalized(selected, canvasPt.x, canvasPt.y)
                    val rawBmp = resolvePreviewBitmap(selected.assetSha256)
                    if (rawBmp != null) {
                      com.example.domain.dsp.ColorLabEngine.sampleSourceBitmapColor(rawBmp, np.x, np.y)
                        ?: sampleRenderedPixelAt(canvasPt.x, canvasPt.y)
                    } else {
                      sampleRenderedPixelAt(canvasPt.x, canvasPt.y)
                    }
                  } else {
                    sampleRenderedPixelAt(canvasPt.x, canvasPt.y)
                  }
                onEyedropperColorSampled(sampled)
                firstDown.consume()
                // Wait for lift
                while (awaitPointerEvent().changes.any { it.pressed }) Unit
                return@awaitEachGesture
              } else if (currentMode == StageInteractionMode.MASK_POLYGON && selected is ImageLayer && !selected.locked) {
                val np = canvasToLayerNormalized(selected, canvasPt.x, canvasPt.y)
                onAddMaskPolygonVertex(np)
                firstDown.consume()
                while (awaitPointerEvent().changes.any { it.pressed }) Unit
                return@awaitEachGesture
              } else if (currentMode == StageInteractionMode.MASK_BRUSH && selected is ImageLayer && !selected.locked) {
                dragTarget = StageDragTarget.MASK_STROKE
                liveStrokePoints.add(canvasToLayerNormalized(selected, canvasPt.x, canvasPt.y))
              } else {
                if (currentCropMode && selected is ImageLayer && !selected.locked) {
                  val leftMid = LayerGeometry.localToCanvas(selected.localLeft, selected.localVisibleCenterY, selected.centerX, selected.centerY, selected.rotationDeg)
                  val rightMid = LayerGeometry.localToCanvas(selected.localRight, selected.localVisibleCenterY, selected.centerX, selected.centerY, selected.rotationDeg)
                  val topMid = LayerGeometry.localToCanvas(selected.localVisibleCenterX, selected.localTop, selected.centerX, selected.centerY, selected.rotationDeg)
                  val bottomMid = LayerGeometry.localToCanvas(selected.localVisibleCenterX, selected.localBottom, selected.centerX, selected.centerY, selected.rotationDeg)

                  val sLeft = canvasToScreen(leftMid.x, leftMid.y)
                  val sRight = canvasToScreen(rightMid.x, rightMid.y)
                  val sTop = canvasToScreen(topMid.x, topMid.y)
                  val sBottom = canvasToScreen(bottomMid.x, bottomMid.y)
                  val candidates =
                    listOf(
                      StageDragTarget.CROP_LEFT to hypot(firstDown.position.x - sLeft.x, firstDown.position.y - sLeft.y),
                      StageDragTarget.CROP_RIGHT to hypot(firstDown.position.x - sRight.x, firstDown.position.y - sRight.y),
                      StageDragTarget.CROP_TOP to hypot(firstDown.position.x - sTop.x, firstDown.position.y - sTop.y),
                      StageDragTarget.CROP_BOTTOM to hypot(firstDown.position.x - sBottom.x, firstDown.position.y - sBottom.y),
                    )
                  val closest = candidates.minByOrNull { it.second }
                  if (closest != null && closest.second <= handleHitPx * 1.35f) {
                    dragTarget = closest.first
                  } else if (LayerGeometry.hitTest(selected, canvasPt.x, canvasPt.y)) {
                    dragTarget = StageDragTarget.MOVE_LAYER
                  }
                } else if (selected != null && !selected.locked) {
                  val corners = LayerGeometry.visibleCornersCanvas(selected)
                  val br = canvasToScreen(corners[2].x, corners[2].y)
                  val distBr = hypot(firstDown.position.x - br.x, firstDown.position.y - br.y)
                  if (distBr <= handleHitPx * 1.35f) {
                    dragTarget = StageDragTarget.RESIZE_CORNER
                  } else if (LayerGeometry.hitTest(selected, canvasPt.x, canvasPt.y)) {
                    dragTarget = StageDragTarget.MOVE_LAYER
                  } else if (onSelectAtPoint(canvasPt.x, canvasPt.y)) {
                    dragTarget = StageDragTarget.MOVE_LAYER
                  }
                } else {
                  if (onSelectAtPoint(canvasPt.x, canvasPt.y)) {
                    dragTarget = StageDragTarget.MOVE_LAYER
                  }
                }
              }

              while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) break

                if (pressed.size >= 2 || currentViewport.handMode) {
                  if (pressed.size >= 2 && !multiTouchActive) {
                    multiTouchActive = true
                    liveStrokePoints.clear()
                    if (activeGestureCommitted) {
                      onCommitGesture("Layer edit")
                      activeGestureCommitted = false
                    }
                  }
                  val zoomChange = event.calculateZoom()
                  val panChange = event.calculatePan()
                  val centroid = event.calculateCentroid(useCurrent = false)
                  if (zoomChange != 1f || panChange != Offset.Zero) {
                    onViewportChange { vp ->
                      val oldZoom = vp.zoomMultiplier
                      val newZoom = (oldZoom * zoomChange).coerceIn(0.25f, 40f)
                      val ratio = newZoom / oldZoom
                      val relX = centroid.x - stageW / 2f
                      val relY = centroid.y - stageH / 2f
                      val newPanX = (vp.panX - relX) * ratio + relX + panChange.x
                      val newPanY = (vp.panY - relY) * ratio + relY + panChange.y
                      vp.copy(zoomMultiplier = newZoom, panX = newPanX, panY = newPanY)
                    }
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                  }
                  continue
                }

                if (multiTouchActive) continue
                val change = pressed.first()
                val delta = change.position - prevPointer
                prevPointer = change.position
                if (delta == Offset.Zero) continue

                val curTotal = fitScale * currentViewport.zoomMultiplier
                val cdx = delta.x / curTotal
                val cdy = delta.y / curTotal

                when (dragTarget) {
                  StageDragTarget.MASK_STROKE -> {
                    val img = currentDoc.selectedLayer as? ImageLayer
                    if (img != null) {
                      val cPt = screenToCanvas(change.position.x, change.position.y)
                      liveStrokePoints.add(canvasToLayerNormalized(img, cPt.x, cPt.y))
                      change.consume()
                    }
                  }
                  StageDragTarget.MOVE_LAYER -> {
                    if (!activeGestureCommitted) {
                      onBeginGesture()
                      activeGestureCommitted = true
                    }
                    onMoveLayerBy(cdx, cdy)
                    change.consume()
                  }
                  StageDragTarget.RESIZE_CORNER -> {
                    if (!activeGestureCommitted) {
                      onBeginGesture()
                      activeGestureCommitted = true
                    }
                    onResizeCornerBy(cdx, cdy)
                    change.consume()
                  }
                  StageDragTarget.CROP_LEFT -> {
                    if (!activeGestureCommitted) {
                      onBeginGesture()
                      activeGestureCommitted = true
                    }
                    onCropEdgeBy(CropEdge.LEFT, cdx, cdy)
                    change.consume()
                  }
                  StageDragTarget.CROP_RIGHT -> {
                    if (!activeGestureCommitted) {
                      onBeginGesture()
                      activeGestureCommitted = true
                    }
                    onCropEdgeBy(CropEdge.RIGHT, cdx, cdy)
                    change.consume()
                  }
                  StageDragTarget.CROP_TOP -> {
                    if (!activeGestureCommitted) {
                      onBeginGesture()
                      activeGestureCommitted = true
                    }
                    onCropEdgeBy(CropEdge.TOP, cdx, cdy)
                    change.consume()
                  }
                  StageDragTarget.CROP_BOTTOM -> {
                    if (!activeGestureCommitted) {
                      onBeginGesture()
                      activeGestureCommitted = true
                    }
                    onCropEdgeBy(CropEdge.BOTTOM, cdx, cdy)
                    change.consume()
                  }
                  StageDragTarget.VIEWPORT_PAN -> {
                    onViewportChange { vp ->
                      vp.copy(panX = vp.panX + delta.x, panY = vp.panY + delta.y)
                    }
                    change.consume()
                  }
                  StageDragTarget.NONE -> Unit
                }
              }

              if (dragTarget == StageDragTarget.MASK_STROKE && liveStrokePoints.isNotEmpty()) {
                val cfg = currentMaskBrush
                onCommitMaskBrushStroke(
                  MaskOp.BrushStroke(
                    restore = cfg.restore,
                    diameterPercent = cfg.diameterPercent,
                    softnessPercent = cfg.softnessPercent,
                    opacityPercent = cfg.opacityPercent,
                    points = liveStrokePoints.toList(),
                  ),
                )
                liveStrokePoints.clear()
              }

              if (activeGestureCommitted) {
                val label =
                  when (dragTarget) {
                    StageDragTarget.CROP_LEFT,
                    StageDragTarget.CROP_RIGHT,
                    StageDragTarget.CROP_TOP,
                    StageDragTarget.CROP_BOTTOM,
                    -> "Crop layer"
                    StageDragTarget.RESIZE_CORNER -> "Resize layer"
                    else -> "Move layer"
                  }
                onCommitGesture(label)
              }
            }
          },
    ) {
      @Suppress("UNUSED_VARIABLE")
      val trigger = bitmapGeneration

      val docDrawW = doc.widthPx * totalScale
      val docDrawH = doc.heightPx * totalScale

      // Preview-only document ground (never exported)
      if (doc.isTransparent) {
        val cellPx = 14.dp.toPx().coerceAtLeast(10f)
        val cols = (docDrawW / cellPx).toInt() + 1
        val rows = (docDrawH / cellPx).toInt() + 1
        withTransform({
          translate(canvasOriginX, canvasOriginY)
          clipRect(0f, 0f, docDrawW, docDrawH)
        }) {
          drawRect(color = ArmedElegancePalette.CheckerDark, size = Size(docDrawW, docDrawH))
          for (r in 0 until rows) {
            for (c in 0 until cols) {
              if ((r + c) % 2 == 0) {
                drawRect(
                  color = ArmedElegancePalette.CheckerLight,
                  topLeft = Offset(c * cellPx, r * cellPx),
                  size = Size(cellPx, cellPx),
                )
              }
            }
          }
        }
      } else {
        drawRect(
          color = Color(doc.backgroundColorArgb),
          topLeft = Offset(canvasOriginX, canvasOriginY),
          size = Size(docDrawW, docDrawH),
        )
      }

      // Render composition layers using the exact same CompositionRenderer used for PNG export
      withTransform({
        translate(canvasOriginX, canvasOriginY)
        clipRect(0f, 0f, docDrawW, docDrawH)
        scale(totalScale, totalScale, pivot = Offset.Zero)
      }) {
        drawIntoCanvas { canvas ->
          CompositionRenderer.drawComposition(
            canvas = canvas.nativeCanvas,
            doc = renderDoc,
            bitmapResolver = resolvePreviewBitmap,
            typefaceResolver = resolveTypeface,
            fallbackTextTypeface = defaultDisplayTypeface,
            clearTransparent = false,
          )
        }
      }

      // Canvas boundary hairline
      drawRect(
        color = ArmedElegancePalette.Line,
        topLeft = Offset(canvasOriginX, canvasOriginY),
        size = Size(docDrawW, docDrawH),
        style = Stroke(width = 1.dp.toPx()),
      )

      // Multi-select subtle bounds
      val multi = doc.multiSelectedIds
      if (multi.size > 1) {
        doc.layers.filter { it.id in multi && it.visible }.forEach { ml ->
          val cs = LayerGeometry.visibleCornersCanvas(ml).map { canvasToScreen(it.x, it.y) }
          val p = Path().apply {
            moveTo(cs[0].x, cs[0].y)
            lineTo(cs[1].x, cs[1].y)
            lineTo(cs[2].x, cs[2].y)
            lineTo(cs[3].x, cs[3].y)
            close()
          }
          drawPath(p, color = ArmedElegancePalette.Poison.copy(alpha = 0.6f), style = Stroke(width = 1.dp.toPx()))
        }
      }

      // Live mask brush trail or polygon vertices preview on stage
      val selected = doc.selectedLayer
      if (selected is ImageLayer) {
        if (liveStrokePoints.size > 1) {
          val strokeColor = if (maskBrush.restore) ArmedElegancePalette.Poison else ArmedElegancePalette.Active
          val p = Path()
          liveStrokePoints.forEachIndexed { idx, np ->
            val sp = layerNormalizedToScreen(selected, np)
            if (idx == 0) p.moveTo(sp.x, sp.y) else p.lineTo(sp.x, sp.y)
          }
          drawPath(p, color = strokeColor.copy(alpha = 0.75f), style = Stroke(width = 3.dp.toPx()))
        }
        if (pendingPolygonPoints.isNotEmpty()) {
          val pts = pendingPolygonPoints.map { layerNormalizedToScreen(selected, it) }
          val p = Path()
          pts.forEachIndexed { idx, off ->
            if (idx == 0) p.moveTo(off.x, off.y) else p.lineTo(off.x, off.y)
          }
          if (pts.size >= 3) p.close()
          drawPath(p, color = ArmedElegancePalette.Poison, style = Stroke(width = 2.dp.toPx()))
          pts.forEach { off ->
            drawCircle(ArmedElegancePalette.Poison, radius = 4.5.dp.toPx(), center = off)
          }
        }
      }

      // Active layer selection overlay (never exported)
      if (selected != null && selected.visible && interactionMode == StageInteractionMode.STANDARD) {
        val corners = LayerGeometry.visibleCornersCanvas(selected).map { canvasToScreen(it.x, it.y) }
        val outline =
          Path().apply {
            moveTo(corners[0].x, corners[0].y)
            lineTo(corners[1].x, corners[1].y)
            lineTo(corners[2].x, corners[2].y)
            lineTo(corners[3].x, corners[3].y)
            close()
          }
        val frameColor =
          when {
            selected.locked -> ArmedElegancePalette.Brass
            isCropMode && selected is ImageLayer -> ArmedElegancePalette.Poison
            else -> ArmedElegancePalette.Active
          }
        drawPath(outline, color = frameColor, style = Stroke(width = 1.5.dp.toPx()))

        if (!selected.locked) {
          if (isCropMode && selected is ImageLayer) {
            val edgePts =
              listOf(
                LayerGeometry.localToCanvas(selected.localLeft, selected.localVisibleCenterY, selected.centerX, selected.centerY, selected.rotationDeg),
                LayerGeometry.localToCanvas(selected.localRight, selected.localVisibleCenterY, selected.centerX, selected.centerY, selected.rotationDeg),
                LayerGeometry.localToCanvas(selected.localVisibleCenterX, selected.localTop, selected.centerX, selected.centerY, selected.rotationDeg),
                LayerGeometry.localToCanvas(selected.localVisibleCenterX, selected.localBottom, selected.centerX, selected.centerY, selected.rotationDeg),
              ).map { canvasToScreen(it.x, it.y) }
            edgePts.forEach { pt ->
              drawCircle(color = ArmedElegancePalette.Noir, radius = 7.dp.toPx(), center = pt)
              drawCircle(color = ArmedElegancePalette.Poison, radius = 5.dp.toPx(), center = pt)
            }
          } else {
            val handleSize = 11.dp.toPx()
            val br = corners[2]
            drawRect(
              color = ArmedElegancePalette.Noir,
              topLeft = Offset(br.x - handleSize / 2f, br.y - handleSize / 2f),
              size = Size(handleSize, handleSize),
            )
            drawRect(
              color = frameColor,
              topLeft = Offset(br.x - handleSize / 2f, br.y - handleSize / 2f),
              size = Size(handleSize, handleSize),
              style = Stroke(width = 1.8.dp.toPx()),
            )
          }
        }
      }
    }
  }
}
