package com.example.domain.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import com.example.domain.dsp.Blend16Engine
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.dsp.DarkroomEngine
import com.example.domain.dsp.DissectionEngine
import com.example.domain.dsp.MaterialImbuementEngine
import com.example.domain.dsp.WorkflowRefinementsEngine
import com.example.domain.math.UnboundedCanvasEngine
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.GradientDirection
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.LayerClipShape
import com.example.domain.model.LayerItem
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import com.example.domain.formphantom.GeometryFoundryEngine
import com.example.domain.formphantom.PhantomShadowEngine
import com.example.domain.model.FormPhantomCodec
import com.example.domain.model.PhantomShadowType
import com.example.domain.typography.TypographicSorceryEngine
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tan

object CompositionRenderer {

  private val processedLayerCache =
    object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

  fun clearProcessedCache() {
    processedLayerCache.evictAll()
  }

  /**
   * Executes the exact Edition 018 pixel chain on an image layer:
   * Original -> Chromatic Rules + Edge Cut -> Material Alchemy + Mask Ops -> Chromatic Authority HSL + Basic -> Optical Darkroom
   */
  fun processImageBitmap(
    layer: ImageLayer,
    source: Bitmap,
    useCache: Boolean = true,
  ): Bitmap {
    val hasPipeline =
      layer.chromaticRules.isNotEmpty() ||
        layer.edgeCutTolerance != null ||
        layer.maskOps.isNotEmpty() ||
        !layer.materialTreatment.isIdentity ||
        !layer.chromaticAuthority.isIdentity ||
        !layer.adjustments.isIdentity ||
        !layer.opticalGrade.isIdentity

    if (!hasPipeline) return source

    val key =
      if (useCache) {
        "${layer.assetSha256}:${source.width}x${source.height}:${layer.chromaticRules.hashCode()}:${layer.edgeCutTolerance}:${layer.maskOps.hashCode()}:${layer.materialTreatment.hashCode()}:${layer.chromaticAuthority.hashCode()}:${layer.adjustments.hashCode()}:${layer.opticalGrade.hashCode()}"
      } else null

    if (key != null) {
      processedLayerCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
    }

    var current = source
    fun swap(next: Bitmap) {
      if (current !== source && current !== next && !current.isRecycled) {
        current.recycle()
      }
      current = next
    }

    if (layer.chromaticRules.isNotEmpty() || layer.edgeCutTolerance != null) {
      swap(ColorLabEngine.applyChromaticAndEdgeCut(current, layer.chromaticRules, layer.edgeCutTolerance))
    }
    if (layer.maskOps.isNotEmpty() || !layer.materialTreatment.isIdentity) {
      swap(DissectionEngine.applyDissectionAndMaterial(current, layer.maskOps, layer.materialTreatment))
    }
    if (!layer.chromaticAuthority.isIdentity || !layer.adjustments.isIdentity) {
      swap(ColorLabEngine.applyChromaticAuthorityAndBasic(current, layer.chromaticAuthority, layer.adjustments))
    }
    if (!layer.opticalGrade.isIdentity) {
      val dotScale = (maxOf(source.width, source.height).toFloat() / maxOf(layer.sourceWidth, layer.sourceHeight).coerceAtLeast(1).toFloat()).coerceIn(0.25f, 2f)
      swap(DarkroomEngine.applyOpticalGrade(current, layer.opticalGrade, dotScale = dotScale))
    }

    if (key != null && current !== source) {
      processedLayerCache.put(key, current)
    }
    return current
  }

  fun drawComposition(
    canvas: Canvas,
    doc: CompositionDocument,
    bitmapResolver: (String) -> Bitmap?,
    typefaceResolver: (String?) -> Typeface?,
    fallbackTextTypeface: Typeface?,
    clearTransparent: Boolean = true,
    useProcessedCache: Boolean = true,
  ) {
    if (doc.isTransparent) {
      if (clearTransparent) {
        canvas.drawColor(0, PorterDuff.Mode.CLEAR)
      }
    } else {
      canvas.drawColor(doc.backgroundColorArgb)
    }

    val docMeta = ExpansionCodec.readDocMeta(doc)
    val needsOffscreenForAdj = doc.layers.any { it.visible && ExpansionCodec.readLayerMeta(it).adjustment != null }
    val targetCanvas: Canvas
    val offscreenBmp: Bitmap?
    if (needsOffscreenForAdj && doc.widthPx * doc.heightPx <= 2048 * 2048) {
      offscreenBmp = Bitmap.createBitmap(doc.widthPx.coerceAtLeast(1), doc.heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
      targetCanvas = Canvas(offscreenBmp)
      if (!doc.isTransparent) targetCanvas.drawColor(doc.backgroundColorArgb)
    } else {
      offscreenBmp = null
      targetCanvas = canvas
    }

    for (layer in doc.layers) {
      if (!layer.visible || layer.opacity <= 0.001f) continue
      val meta = ExpansionCodec.readLayerMeta(layer)
      val adj = meta.adjustment
      if (adj != null && offscreenBmp != null) {
        val adjusted = WorkflowRefinementsEngine.applyAdjustmentLayer(offscreenBmp, adj)
        targetCanvas.drawColor(0, PorterDuff.Mode.CLEAR)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        }
        targetCanvas.drawBitmap(offscreenBmp, 0f, 0f, null)
        targetCanvas.drawBitmap(adjusted, 0f, 0f, p)
        adjusted.recycle()
        continue
      }
      drawLayerWithBlend(
        canvas = targetCanvas,
        doc = doc,
        layer = layer,
        bitmapResolver = bitmapResolver,
        typefaceResolver = typefaceResolver,
        fallbackTextTypeface = fallbackTextTypeface,
        useProcessedCache = useProcessedCache,
      )
    }

    if (offscreenBmp != null) {
      canvas.drawBitmap(offscreenBmp, 0f, 0f, null)
      offscreenBmp.recycle()
    }

    // E07 Experimental Artistic Faculties (non-destructive doc overlays, rendered in exports too)
    if (docMeta.lightArchitect.enabled) {
      ExperimentalInstrumentsEngine.drawLightArchitect(canvas, doc.widthPx.toFloat(), doc.heightPx.toFloat(), docMeta.lightArchitect)
    }
    if (docMeta.ornament.enabled) {
      ExperimentalInstrumentsEngine.drawOrnament(canvas, doc.widthPx.toFloat(), doc.heightPx.toFloat(), docMeta.ornament)
    }
    if (docMeta.surface.enabled) {
      ExperimentalInstrumentsEngine.drawSurfaceFinish(canvas, doc.widthPx.toFloat(), doc.heightPx.toFloat(), docMeta.surface)
    }
  }

  private fun drawLayerWithBlend(
    canvas: Canvas,
    doc: CompositionDocument,
    layer: LayerItem,
    bitmapResolver: (String) -> Bitmap?,
    typefaceResolver: (String?) -> Typeface?,
    fallbackTextTypeface: Typeface?,
    useProcessedCache: Boolean,
  ) {
    val needsAlphaSave = layer.blendMode != LayerBlendMode.NORMAL || layer.opacity < 0.999f
    val layerPaint =
      Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        Blend16Engine.applyToPaint(this, layer.blendMode)
      }

    val saveId =
      if (needsAlphaSave) {
        canvas.saveLayer(0f, 0f, doc.widthPx.toFloat(), doc.heightPx.toFloat(), layerPaint)
      } else {
        canvas.save()
      }

    try {
      canvas.translate(layer.centerX, layer.centerY)
      if (layer.rotationDeg != 0f) canvas.rotate(layer.rotationDeg)
      val skewTan = tan(layer.effects.skewXDeg * (PI.toFloat() / 180f))
      if (skewTan != 0f) canvas.skew(skewTan, 0f)
      val fx = layer.effects
      if (fx.flipX || fx.flipY) {
        canvas.scale(if (fx.flipX) -1f else 1f, if (fx.flipY) -1f else 1f)
      }

      val layerMeta = ExpansionCodec.readLayerMeta(layer)
      // E02: Clipping mask parent support
      if (layerMeta.clippingParentId != null) {
        val parent = doc.layers.firstOrNull { it.id == layerMeta.clippingParentId }
        if (parent is ShapeLayer) {
          val pRect = RectF(parent.centerX - parent.width * 0.5f - layer.centerX, parent.centerY - parent.height * 0.5f - layer.centerY, parent.centerX + parent.width * 0.5f - layer.centerX, parent.centerY + parent.height * 0.5f - layer.centerY)
          canvas.clipPath(buildShapePath(parent.kind, pRect, parent.cornerRadiusRatio))
        }
      }

      when (layer) {
        is ImageLayer -> {
          val raw = bitmapResolver(layer.assetSha256) ?: return
          if (raw.isRecycled) return
          var bmp = processImageBitmap(layer, raw, useCache = useProcessedCache)
          val healBmp = if (layerMeta.healStrokes.isNotEmpty()) {
            WorkflowRefinementsEngine.applyHealCloneStrokes(bmp, layerMeta.healStrokes)
          } else null
          if (healBmp != null) bmp = healBmp
          val dstRect = RectF(layer.localLeft, layer.localTop, layer.localRight, layer.localBottom)
          applyClipShape(canvas, fx.clipShape, dstRect.left, dstRect.top, dstRect.width(), dstRect.height())
          if (!layerMeta.perspective.isIdentity) {
            canvas.concat(WorkflowRefinementsEngine.computePerspectiveMatrix(dstRect, layerMeta.perspective))
          }

          val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
          if (fx.shadowBlurPx > 0.1f || fx.shadowOffsetX != 0f || fx.shadowOffsetY != 0f) {
            drawPaint.setShadowLayer(
              fx.shadowBlurPx.coerceAtLeast(0.5f),
              fx.shadowOffsetX,
              fx.shadowOffsetY,
              fx.shadowColorArgb,
            )
          }

          if (layer.tileSettings.isSeamlessTile) {
            drawTiledBitmap(canvas, bmp, dstRect, layer, drawPaint)
          } else {
            val crop = layer.crop
            val srcLeft = (crop.left * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
            val srcTop = (crop.top * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
            val srcRight = ((1f - crop.right) * bmp.width).roundToInt().coerceIn(srcLeft + 1, bmp.width)
            val srcBottom = ((1f - crop.bottom) * bmp.height).roundToInt().coerceIn(srcTop + 1, bmp.height)
            val srcRect = Rect(srcLeft, srcTop, srcRight, srcBottom)
            val phantomShadows = FormPhantomCodec.readShadows(layer).filter { it.enabled }
            val docMetaRef = ExpansionCodec.readDocMeta(doc)
            if (phantomShadows.isNotEmpty()) {
              // Render cropped source into local alpha-accurate bitmap (preserves fractional alpha + interior holes)
              val localW = dstRect.width().roundToInt().coerceIn(8, 1024)
              val localH = dstRect.height().roundToInt().coerceIn(8, 1024)
              val srcMask = Bitmap.createBitmap(localW, localH, Bitmap.Config.ARGB_8888)
              val smc = Canvas(srcMask)
              smc.drawBitmap(bmp, srcRect, RectF(0f, 0f, localW.toFloat(), localH.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
              val scaleXToDst = dstRect.width() / localW.toFloat()
              val scaleYToDst = dstRect.height() / localH.toFloat()
              val downScale = (localW.toFloat() / dstRect.width().coerceAtLeast(1f)).coerceIn(0.25f, 1f)
              // Draw outer shadows freely outside original layer bounds (no unintended clipping!)
              phantomShadows.filter { it.type != PhantomShadowType.INNER }.forEach { spec ->
                PhantomShadowEngine.renderShadow(srcMask, spec, docMetaRef.sharedLight, downscaleFactor = downScale)?.let { out ->
                  val dLeft = dstRect.left + out.offsetLeftPx * scaleXToDst
                  val dTop = dstRect.top + out.offsetTopPx * scaleYToDst
                  val dRight = dLeft + out.bitmap.width * scaleXToDst
                  val dBottom = dTop + out.bitmap.height * scaleYToDst
                  canvas.drawBitmap(out.bitmap, null, RectF(dLeft, dTop, dRight, dBottom), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                  out.recycle()
                }
              }
              canvas.drawBitmap(bmp, srcRect, dstRect, drawPaint)
              // Draw inner shadows clipped strictly inside actual visible alpha
              phantomShadows.filter { it.type == PhantomShadowType.INNER }.forEach { spec ->
                PhantomShadowEngine.renderShadow(srcMask, spec, docMetaRef.sharedLight, downscaleFactor = downScale)?.let { out ->
                  canvas.drawBitmap(out.bitmap, null, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                  out.recycle()
                }
              }
              srcMask.recycle()
            } else {
              canvas.drawBitmap(bmp, srcRect, dstRect, drawPaint)
            }
          }
          if (healBmp != null && healBmp !== raw && !healBmp.isRecycled) {
            healBmp.recycle()
          }

          if (fx.strokeWidthPx > 0.1f) {
            val strokePaint =
              Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = fx.strokeWidthPx
                color = fx.strokeColorArgb
              }
            canvas.drawRect(dstRect, strokePaint)
          }
        }
        is TextLayer -> {
          val w = layer.boxWidth
          val h = layer.estimatedHeight
          val docMetaRef = ExpansionCodec.readDocMeta(doc)
          val matBmp = if (layerMeta.materialFill.enabled) layerMeta.materialFill.assetSha256?.let(bitmapResolver) else null
          val textShadows = FormPhantomCodec.readShadows(layer).filter { it.enabled }
          if (textShadows.isNotEmpty()) {
            val pad = 40
            val lw = (w.roundToInt() + pad * 2).coerceIn(16, 1024)
            val lh = (h.roundToInt() + pad * 2).coerceIn(16, 1024)
            val srcMask = Bitmap.createBitmap(lw, lh, Bitmap.Config.ARGB_8888)
            val smc = Canvas(srcMask)
            val sx = (w + pad * 2f) / lw.toFloat()
            val sy = (h + pad * 2f) / lh.toFloat()
            smc.translate(lw * 0.5f, lh * 0.5f)
            smc.scale(1f / sx, 1f / sy)
            TypographicSorceryEngine.drawTextLayer(
              canvas = smc,
              layer = layer,
              resolvedTypeface = typefaceResolver(layer.fontSha256),
              fallbackTypeface = fallbackTextTypeface,
              materialBitmap = matBmp,
              sharedLight = docMetaRef.sharedLight,
              docWidthPx = doc.widthPx.toFloat(),
              docHeightPx = doc.heightPx.toFloat(),
            )
            val downScale = (lw.toFloat() / (w + pad * 2f).coerceAtLeast(1f)).coerceIn(0.25f, 1f)
            val originX = -(w + pad * 2f) * 0.5f
            val originY = -(h + pad * 2f) * 0.5f
            // Outer shadows freely extend beyond layer bounds without clipping
            textShadows.filter { it.type != PhantomShadowType.INNER }.forEach { spec ->
              PhantomShadowEngine.renderShadow(srcMask, spec, docMetaRef.sharedLight, downScale)?.let { out ->
                val dLeft = originX + out.offsetLeftPx * sx
                val dTop = originY + out.offsetTopPx * sy
                canvas.drawBitmap(
                  out.bitmap,
                  null,
                  RectF(dLeft, dTop, dLeft + out.bitmap.width * sx, dTop + out.bitmap.height * sy),
                  Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                )
                out.recycle()
              }
            }
            applyClipShape(canvas, fx.clipShape, -w / 2f, -h / 2f, w, h)
            TypographicSorceryEngine.drawTextLayer(
              canvas = canvas,
              layer = layer,
              resolvedTypeface = typefaceResolver(layer.fontSha256),
              fallbackTypeface = fallbackTextTypeface,
              materialBitmap = matBmp,
              sharedLight = docMetaRef.sharedLight,
              docWidthPx = doc.widthPx.toFloat(),
              docHeightPx = doc.heightPx.toFloat(),
            )
            // Inner shadows clipped strictly inside actual visible glyph alpha
            val maskDst = RectF(originX, originY, originX + lw * sx, originY + lh * sy)
            textShadows.filter { it.type == PhantomShadowType.INNER }.forEach { spec ->
              PhantomShadowEngine.renderShadow(srcMask, spec, docMetaRef.sharedLight, downScale)?.let { out ->
                canvas.drawBitmap(out.bitmap, null, maskDst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                out.recycle()
              }
            }
            srcMask.recycle()
          } else {
            applyClipShape(canvas, fx.clipShape, -w / 2f, -h / 2f, w, h)
            TypographicSorceryEngine.drawTextLayer(
              canvas = canvas,
              layer = layer,
              resolvedTypeface = typefaceResolver(layer.fontSha256),
              fallbackTypeface = fallbackTextTypeface,
              materialBitmap = matBmp,
              sharedLight = docMetaRef.sharedLight,
              docWidthPx = doc.widthPx.toFloat(),
              docHeightPx = doc.heightPx.toFloat(),
            )
          }
        }
        is ShapeLayer -> {
          val hw = layer.width * 0.5f
          val hh = layer.height * 0.5f
          val rect = RectF(-hw, -hh, hw, hh)
          val geoSpec = FormPhantomCodec.readGeometry(layer)
          val shapePath = if (layerMeta.customPath.size >= 3) {
            MaterialImbuementEngine.buildCustomVectorPath(layerMeta.customPath, rect, close = true)
          } else if (!geoSpec.isDefault) {
            GeometryFoundryEngine.buildLayerPath(geoSpec, rect)
          } else {
            buildShapePath(layer.kind, rect, layer.cornerRadiusRatio)
          }
          applyClipShape(canvas, fx.clipShape, -hw, -hh, layer.width, layer.height)
          if (!layerMeta.perspective.isIdentity) {
            canvas.concat(WorkflowRefinementsEngine.computePerspectiveMatrix(rect, layerMeta.perspective))
          }

          val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            val matBmp = if (layerMeta.materialFill.enabled) layerMeta.materialFill.assetSha256?.let(bitmapResolver) else null
            if (matBmp != null && !matBmp.isRecycled) {
              val isWorld = layerMeta.materialBinding.spaceMode == com.example.domain.model.MaterialSpaceMode.WORLD_LOCKED
              val fillRect = if (isWorld) {
                RectF(-layer.centerX, -layer.centerY, doc.widthPx - layer.centerX, doc.heightPx - layer.centerY)
              } else rect
              MaterialImbuementEngine.applyToPaint(this, layerMeta.materialFill, matBmp, fillRect)
            } else if (layerMeta.gradientMesh.enabled) {
              val mesh = WorkflowRefinementsEngine.buildGradientMeshBitmap(layerMeta.gradientMesh, 128, 128)
              MaterialImbuementEngine.applyToPaint(
                this,
                com.example.domain.model.MaterialFillSpec(enabled = true, repeatX = false, repeatY = false),
                mesh,
                rect,
              )
            } else if (fx.gradient != GradientDirection.NONE) {
              val gx = if (fx.gradient == GradientDirection.VERTICAL) -hw else hw
              val gy = if (fx.gradient == GradientDirection.HORIZONTAL) -hh else hh
              shader =
                LinearGradient(
                  -hw,
                  -hh,
                  gx,
                  gy,
                  layer.fillArgb,
                  fx.secondaryColorArgb,
                  Shader.TileMode.CLAMP,
                )
            } else {
              color = layer.fillArgb
            }
            if (fx.shadowBlurPx > 0.1f || fx.shadowOffsetX != 0f || fx.shadowOffsetY != 0f) {
              setShadowLayer(
                fx.shadowBlurPx.coerceAtLeast(0.5f),
                fx.shadowOffsetX,
                fx.shadowOffsetY,
                fx.shadowColorArgb,
              )
            }
          }
          // FP02: Alpha-aware Phantom Shadows for shapes (preserving hollow interior holes!)
          val shapeShadows = FormPhantomCodec.readShadows(layer).filter { it.enabled }
          if (shapeShadows.isNotEmpty()) {
            val docMetaRef = ExpansionCodec.readDocMeta(doc)
            val sw = layer.width.roundToInt().coerceIn(8, 768)
            val sh = layer.height.roundToInt().coerceIn(8, 768)
            val srcMask = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
            val smc = Canvas(srcMask)
            smc.translate(sw * 0.5f, sh * 0.5f)
            smc.scale(sw / layer.width.coerceAtLeast(1f), sh / layer.height.coerceAtLeast(1f))
            smc.drawPath(shapePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = android.graphics.Color.WHITE })
            val sx = layer.width / sw.toFloat()
            val sy = layer.height / sh.toFloat()
            val downScale = (sw.toFloat() / layer.width.coerceAtLeast(1f)).coerceIn(0.25f, 1f)
            shapeShadows.filter { it.type != PhantomShadowType.INNER }.forEach { spec ->
              PhantomShadowEngine.renderShadow(srcMask, spec, docMetaRef.sharedLight, downScale)?.let { out ->
                val dLeft = -hw + out.offsetLeftPx * sx
                val dTop = -hh + out.offsetTopPx * sy
                canvas.drawBitmap(out.bitmap, null, RectF(dLeft, dTop, dLeft + out.bitmap.width * sx, dTop + out.bitmap.height * sy), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                out.recycle()
              }
            }
            canvas.drawPath(shapePath, fillPaint)
            shapeShadows.filter { it.type == PhantomShadowType.INNER }.forEach { spec ->
              PhantomShadowEngine.renderShadow(srcMask, spec, docMetaRef.sharedLight, downScale)?.let { out ->
                canvas.drawBitmap(out.bitmap, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                out.recycle()
              }
            }
            srcMask.recycle()
          } else {
            canvas.drawPath(shapePath, fillPaint)
          }

          if (layerMeta.surface.enabled) {
            canvas.save()
            canvas.clipPath(shapePath)
            canvas.translate(-hw, -hh)
            ExperimentalInstrumentsEngine.drawSurfaceFinish(canvas, layer.width, layer.height, layerMeta.surface)
            canvas.restore()
          }

          if (fx.strokeWidthPx > 0.1f) {
            val geoDash = FormPhantomCodec.readGeometry(layer)
            val strokePaint =
              Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = fx.strokeWidthPx
                color = fx.strokeColorArgb
                strokeCap = if (geoDash.strokeCapRound) Paint.Cap.ROUND else Paint.Cap.BUTT
                strokeJoin = if (geoDash.strokeJoinRound) Paint.Join.ROUND else Paint.Join.MITER
                if (geoDash.strokeDashPx > 0.5f) {
                  pathEffect = android.graphics.DashPathEffect(floatArrayOf(geoDash.strokeDashPx, geoDash.strokeGapPx.coerceAtLeast(2f)), 0f)
                }
              }
            canvas.drawPath(shapePath, strokePaint)
          }
        }
      }
    } finally {
      canvas.restoreToCount(saveId)
    }
  }

  private fun drawTiledBitmap(
    canvas: Canvas,
    bmp: Bitmap,
    dstRect: RectF,
    layer: ImageLayer,
    paint: Paint,
  ) {
    val tile = layer.tileSettings
    canvas.save()
    canvas.clipRect(dstRect)
    val stepW = (dstRect.width() / tile.scale.coerceIn(0.15f, 8f)).coerceAtLeast(24f)
    val stepH = (dstRect.height() / tile.scale.coerceIn(0.15f, 8f)).coerceAtLeast(24f)
    val cx = dstRect.centerX()
    val cy = dstRect.centerY()
    canvas.rotate(tile.rotationDeg, cx, cy)

    val padX = stepW * 2f
    val padY = stepH * 2f
    val ox = ((tile.offsetX % stepW) + stepW) % stepW
    val oy = ((tile.offsetY % stepH) + stepH) % stepH
    var y = dstRect.top - padY + oy
    while (y < dstRect.bottom + padY) {
      var x = dstRect.left - padX + ox
      while (x < dstRect.right + padX) {
        canvas.drawBitmap(bmp, null, RectF(x, y, x + stepW, y + stepH), paint)
        x += stepW
      }
      y += stepH
    }
    canvas.restore()
  }

  private fun applyClipShape(
    canvas: Canvas,
    clipShape: LayerClipShape,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
  ) {
    if (clipShape == LayerClipShape.NONE) return
    val rect = RectF(left, top, left + width, top + height)
    val path =
      when (clipShape) {
        LayerClipShape.ELLIPSE -> Path().apply { addOval(rect, Path.Direction.CW) }
        LayerClipShape.DIAMOND ->
          Path().apply {
            moveTo(rect.centerX(), rect.top)
            lineTo(rect.right, rect.centerY())
            lineTo(rect.centerX(), rect.bottom)
            lineTo(rect.left, rect.centerY())
            close()
          }
        LayerClipShape.ROUNDED -> {
          val r = min(width, height) * 0.12f
          Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        }
        LayerClipShape.NONE -> return
      }
    canvas.clipPath(path)
  }

  private fun buildShapePath(kind: ShapeKind, rect: RectF, cornerRatio: Float): Path =
    Path().apply {
      when (kind) {
        ShapeKind.RECTANGLE -> addRect(rect, Path.Direction.CW)
        ShapeKind.ELLIPSE -> addOval(rect, Path.Direction.CW)
        ShapeKind.DIAMOND -> {
          moveTo(rect.centerX(), rect.top)
          lineTo(rect.right, rect.centerY())
          lineTo(rect.centerX(), rect.bottom)
          lineTo(rect.left, rect.centerY())
          close()
        }
        ShapeKind.ROUNDED -> {
          val r = min(rect.width(), rect.height()) * cornerRatio.coerceIn(0f, 0.5f)
          addRoundRect(rect, r, r, Path.Direction.CW)
        }
      }
    }

  fun renderFullResBitmap(
    doc: CompositionDocument,
    bitmapResolver: (String) -> Bitmap?,
    typefaceResolver: (String?) -> Typeface?,
    fallbackTextTypeface: Typeface?,
    scale: Float = 1f,
    useProcessedCache: Boolean = false,
  ): Bitmap {
    val safeScale = UnboundedCanvasEngine.computeSafeRenderScale(doc.widthPx, doc.heightPx, scale)
    val outW = (doc.widthPx * safeScale).roundToInt().coerceAtLeast(1)
    val outH = (doc.heightPx * safeScale).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    if (safeScale != 1f) {
      canvas.scale(safeScale, safeScale)
    }
    drawComposition(
      canvas = canvas,
      doc = doc,
      bitmapResolver = bitmapResolver,
      typefaceResolver = typefaceResolver,
      fallbackTextTypeface = fallbackTextTypeface,
      clearTransparent = true,
      useProcessedCache = useProcessedCache,
    )
    return bitmap
  }
}
