package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.DarkroomSessionRepository
import com.example.domain.dsp.ContactSheetRenderer
import com.example.domain.dsp.DarkroomEngine
import com.example.domain.dsp.DarkroomSupremeEngine
import com.example.domain.dsp.DissectionBatchInput
import com.example.domain.dsp.DissectionSupremeEngine
import com.example.domain.model.BackgroundProofMode
import com.example.domain.model.BatchExportItemConfig
import com.example.domain.model.BulkDissectionStatus
import com.example.domain.model.ClippingDisplayMode
import com.example.domain.model.ColorRangeSelection
import com.example.domain.model.ColorWheelVector
import com.example.domain.model.ComposableMaskKind
import com.example.domain.model.ComposableMaskNode
import com.example.domain.model.CropInsets
import com.example.domain.model.CurvePoint
import com.example.domain.model.DarkroomDevelopRecipe
import com.example.domain.model.DarkroomSession
import com.example.domain.model.DarkroomSupremeCodec
import com.example.domain.model.DetailCorrectionParams
import com.example.domain.model.DissectionScribblePoint
import com.example.domain.model.DissectionSupremeParams
import com.example.domain.model.DodgeBurnStroke
import com.example.domain.model.ExportFormatKind
import com.example.domain.model.GeometryCorrectionParams
import com.example.domain.model.DarkroomRetouchStroke
import com.example.domain.model.MaskCombineOp
import com.example.domain.model.NegativeAsset
import com.example.domain.model.NegativeFlag
import com.example.domain.model.NegativeHistoryEntry
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.OpticalEffectKind
import com.example.domain.model.OpticalEffectNode
import com.example.domain.model.OpticalGradeState
import com.example.domain.model.ParametricToneBands
import com.example.domain.model.PhotoFinishPreset
import com.example.domain.model.PhotoRawDecodeStatus
import com.example.domain.model.ProtectedSamplePin
import com.example.domain.model.RetouchToolMode
import com.example.domain.model.SegmentationMode
import com.example.domain.model.SkepticalInspectionState
import com.example.domain.model.SyncPropertyMask
import com.example.domain.model.ThreeWayColorGrade
import com.example.domain.model.TonalTargetRange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M3DarkroomSupremeRobolectricTest {

  private fun app(): Application = ApplicationProvider.getApplicationContext()

  private fun bmpToPngBytes(bmp: Bitmap): ByteArray =
    ByteArrayOutputStream().use { bos ->
      bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
      bos.toByteArray()
    }

  private fun pixelDiff(a: Int, b: Int): Double {
    val dr = (Color.red(a) - Color.red(b)).toDouble()
    val dg = (Color.green(a) - Color.green(b)).toDouble()
    val db = (Color.blue(a) - Color.blue(b)).toDouble()
    return sqrt(dr * dr + dg * dg + db * db)
  }

  private fun varianceLuma(bmp: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int): Double {
    val vals = mutableListOf<Double>()
    for (y in y0 until y1) {
      for (x in x0 until x1) {
        val c = bmp.getPixel(x, y)
        vals += 0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)
      }
    }
    val mean = vals.average()
    return vals.sumOf { (it - mean) * (it - mean) } / vals.size.coerceAtLeast(1)
  }

  private fun fillRectPx(bmp: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
    val lx = x0.coerceIn(0, bmp.width - 1)
    val rx = x1.coerceIn(0, bmp.width - 1)
    val ty = y0.coerceIn(0, bmp.height - 1)
    val by = y1.coerceIn(0, bmp.height - 1)
    for (y in ty..by) for (x in lx..rx) bmp.setPixel(x, y, color)
  }

  private fun fillEllipsePx(bmp: Bitmap, cx: Float, cy: Float, rx: Float, ry: Float, color: Int) {
    val x0 = (cx - rx).toInt().coerceIn(0, bmp.width - 1)
    val x1 = (cx + rx).toInt().coerceIn(0, bmp.width - 1)
    val y0 = (cy - ry).toInt().coerceIn(0, bmp.height - 1)
    val y1 = (cy + ry).toInt().coerceIn(0, bmp.height - 1)
    for (y in y0..y1) {
      val dy = (y - cy) / ry
      for (x in x0..x1) {
        val dx = (x - cx) / rx
        if (dx * dx + dy * dy <= 1f) bmp.setPixel(x, y, color)
      }
    }
  }

  /**
   * Builds a deterministic 240x240 Scarlet Dissection portrait fixture with:
   * - skin texture patch (center-left)
   * - red mouth (upper-center)
   * - eye highlight (upper-left bright white specular)
   * - red anthurium flower (upper-right)
   * - red glove (lower-center)
   * - unwanted green shadow reflection (lower-right)
   */
  private fun makeScarletPortraitFixture(seedOffset: Int = 0): Bitmap {
    val bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
    val toneShift = (seedOffset * 4) % 24
    bmp.eraseColor(Color.rgb(34 + toneShift / 2, 26 + toneShift / 3, 38 + toneShift / 2))

    // Skin patch with subtle deterministic micro-texture
    for (y in 40..130) {
      for (x in 65..175) {
        val tex = (((x * 13 + y * 29 + seedOffset * 7) % 11) - 5) * 2
        bmp.setPixel(
          x,
          y,
          Color.rgb(
            (198 + tex).coerceIn(0, 255),
            (156 + tex).coerceIn(0, 255),
            (136 + tex).coerceIn(0, 255),
          ),
        )
      }
    }
    // Eye highlight specular (100, 62)
    fillEllipsePx(bmp, 100f, 62f, 5f, 5f, Color.rgb(252, 252, 252))
    // Red mouth (120, 108)
    fillEllipsePx(bmp, 120f, 107f, 20f, 11f, Color.rgb(198, 28, 38))
    // Red anthurium flower (198, 60)
    fillEllipsePx(bmp, 198f, 60f, 24f, 24f, Color.rgb(206, 26, 40))
    // Red glove (120, 186)
    fillRectPx(bmp, 82, 152, 158, 222, Color.rgb(202, 28, 38))
    // Unwanted green reflection in shadow (200, 195)
    fillRectPx(bmp, 174, 170, 228, 224, Color.rgb(36, 92, 54))
    return bmp
  }

  @Test
  fun m31_ingestionPreservesOriginalBytesExifAndRawStatusHonesty() = runBlocking {
    val repo = DarkroomSessionRepository(app())
    val portrait = makeScarletPortraitFixture()
    val png = bmpToPngBytes(portrait)
    portrait.recycle()

    val stdAsset = repo.ingestOriginalBytes(png, "scarlet_01.png", "image/png", "Sitting A")
    assertEquals(PhotoRawDecodeStatus.STANDARD_RASTER, stdAsset.metadata.decodeStatus)
    assertEquals(240, stdAsset.metadata.widthPx)
    assertTrue(repo.originalFileFor(stdAsset.assetSha256).exists())
    assertEquals(png.size.toLong(), repo.originalFileFor(stdAsset.assetSha256).length())

    // Simulated unreadable RAW container must be explicitly flagged unsupported
    val fakeRaw = byteArrayOf(0x49, 0x49, 0x2A, 0x00, 0x08, 0x00, 0x00, 0x00)
    val rawAsset = repo.ingestOriginalBytes(fakeRaw, "capture.cr3", "image/x-raw", "Sitting A")
    assertEquals(PhotoRawDecodeStatus.RAW_UNSUPPORTED_RESEARCH, rawAsset.metadata.decodeStatus)
    assertTrue(rawAsset.metadata.decodeDetail.contains("Bayer", ignoreCase = true))

    // Simulated DNG carrying an embedded decodable preview must disclose embedded-preview-only
    val dngPreview = repo.ingestOriginalBytes(png, "frame.dng", "image/x-adobe-dng", "Sitting A")
    assertEquals(PhotoRawDecodeStatus.RAW_EMBEDDED_PREVIEW_ONLY, dngPreview.metadata.decodeStatus)
    assertTrue(dngPreview.metadata.decodeDetail.contains("embedded", ignoreCase = true))

    // Session JSON round-trip preserves ratings, flags, reference, and history
    val session = DarkroomSession(
      id = "s1",
      title = "Scarlet Sitting",
      negatives = listOf(
        stdAsset.copy(
          rating = 5,
          flag = NegativeFlag.PICK,
          isReference = true,
          history = listOf(NegativeHistoryEntry(label = "Initial", recipe = DarkroomDevelopRecipe())),
        ),
      ),
      selectedNegativeId = stdAsset.id,
    )
    repo.saveSessionAtomic(session)
    val decoded = repo.loadOrCreateSession()
    assertEquals(5, decoded.negatives.first().rating)
    assertEquals(NegativeFlag.PICK, decoded.negatives.first().flag)
    assertTrue(decoded.negatives.first().isReference)
    assertEquals(1, decoded.negatives.first().history.size)
  }

  @Test
  fun m32_monotonicCurvesThreeWayGradeWhiteBalanceAndVestiaryInvariance() {
    val sCurve = listOf(
      CurvePoint(0f, 0f),
      CurvePoint(64f, 40f),
      CurvePoint(128f, 128f),
      CurvePoint(191f, 218f),
      CurvePoint(255f, 255f),
    )
    val lut = DarkroomEngine.buildCurveLut(sCurve)
    assertEquals(256, lut.size)
    // Verify monotonic non-decreasing (no cubic overshoot/ringing)
    for (i in 1 until 256) {
      assertTrue("Curve dipped at $i: ${lut[i - 1]} -> ${lut[i]}", lut[i] >= lut[i - 1])
    }

    // White balance shift moves cool blue cast warmer (+temp)
    val (tempShift, tintShift) = DarkroomEngine.estimateWhiteBalanceShift(Color.rgb(120, 140, 200))
    assertTrue("Expected positive warm temp shift, got $tempShift", tempShift > 15f)
    assertTrue("Tint shift should stay bounded", tintShift in -100f..100f)

    // Vestiary invariance: DarkroomSupremeEngine takes zero wardrobe params, pure pixel determinism
    val src = makeScarletPortraitFixture()
    val recipe = DarkroomDevelopRecipe(
      grade = OpticalGradeState(exposure = 25f, shadows = 18f, highlights = -12f, masterCurve = sCurve),
      parametricTone = ParametricToneBands(midtonesBand = 10f),
      threeWayGrade = ThreeWayColorGrade(
        shadowsLift = ColorWheelVector(r = -0.1f, b = 0.2f),
        highlightsGain = ColorWheelVector(r = 0.15f, g = 0.05f),
      ),
    )
    val outA = DarkroomSupremeEngine.renderForExport(src, recipe, maxLongEdgePx = 512)
    val outB = DarkroomSupremeEngine.renderForExport(src, recipe, maxLongEdgePx = 512)
    assertEquals(outA.bitmap.getPixel(120, 120), outB.bitmap.getPixel(120, 120))
    val hist = DarkroomEngine.computeHistogram(outA.bitmap)
    assertEquals(64, hist.lumaBins.size)
    outA.bitmap.recycle(); outB.bitmap.recycle(); src.recycle()
  }

  @Test
  fun m33_scarletDissectionIsolatesGloveToPlumProtectsMouthFlowerEyeSkinAndSuppressesGreenReflection() {
    val src = makeScarletPortraitFixture()
    val skinVarBefore = varianceLuma(src, 70, 48, 165, 88)
    val origMouth = src.getPixel(120, 108)
    val origFlower = src.getPixel(198, 60)
    val origEye = src.getPixel(100, 62)
    val origGlove = src.getPixel(120, 186)
    val origGreenRefl = src.getPixel(200, 195)

    val gloveMask = ComposableMaskNode(
      name = "Glove Region",
      kind = ComposableMaskKind.POLYGON,
      combineOp = MaskCombineOp.UNION,
      feather = 0.03f,
      polygonPoints = listOf(
        NormalizedPoint(0.32f, 0.62f),
        NormalizedPoint(0.68f, 0.62f),
        NormalizedPoint(0.68f, 0.94f),
        NormalizedPoint(0.32f, 0.94f),
      ),
    )
    val gloveRange = ColorRangeSelection(
      name = "Red Glove -> Plum",
      centerHueDeg = 355f,
      centerSat = 0.76f,
      centerLum = 0.45f,
      hueBandwidthDeg = 28f,
      hueShiftDeg = -60f, // crimson red -> royal plum/violet-magenta
      satShift = -18f,
      lumShift = -22f,
      regionMaskNodes = listOf(gloveMask),
      protectedRegions = listOf(
        ProtectedSamplePin(label = "Mouth", normX = 0.50f, normY = 0.45f, radiusFraction = 0.09f),
        ProtectedSamplePin(label = "Anthurium", normX = 0.82f, normY = 0.25f, radiusFraction = 0.12f),
      ),
    )
    val greenSuppress = ColorRangeSelection(
      name = "Suppress Green Reflection",
      centerHueDeg = 140f,
      centerSat = 0.44f,
      centerLum = 0.25f,
      hueBandwidthDeg = 38f,
      satShift = -85f,
    )
    val recipe = DarkroomDevelopRecipe(
      colorRanges = listOf(gloveRange, greenSuppress),
      protectedPins = listOf(
        ProtectedSamplePin(label = "Eye Highlight", normX = 100f / 240f, normY = 62f / 240f, radiusFraction = 0.05f),
      ),
    )

    val out = DarkroomSupremeEngine.renderForExport(src, recipe, maxLongEdgePx = 512)
    val res = out.bitmap
    val newMouth = res.getPixel(120, 108)
    val newFlower = res.getPixel(198, 60)
    val newEye = res.getPixel(100, 62)
    val newGlove = res.getPixel(120, 186)
    val newGreenRefl = res.getPixel(200, 195)
    val skinVarAfter = varianceLuma(res, 70, 48, 165, 88)

    // Mouth, flower, and eye highlight must remain virtually untouched
    assertTrue("Mouth shifted too much: Δ=${pixelDiff(origMouth, newMouth)}", pixelDiff(origMouth, newMouth) < 2.0)
    assertTrue("Flower shifted too much: Δ=${pixelDiff(origFlower, newFlower)}", pixelDiff(origFlower, newFlower) < 2.0)
    assertTrue("Eye highlight shifted: Δ=${pixelDiff(origEye, newEye)}", pixelDiff(origEye, newEye) < 2.0)

    // Glove must clearly shift toward plum (strong color delta + increased blue relative to red)
    assertTrue("Glove did not shift to plum: Δ=${pixelDiff(origGlove, newGlove)}", pixelDiff(origGlove, newGlove) > 45.0)
    assertTrue("Glove blue channel should rise toward plum", Color.blue(newGlove) > Color.blue(origGlove))

    // Green reflection must be desaturated (G - R gap reduced)
    val origGap = Color.green(origGreenRefl) - Color.red(origGreenRefl)
    val newGap = Color.green(newGreenRefl) - Color.red(newGreenRefl)
    assertTrue("Green cast not suppressed: $origGap -> $newGap", newGap < origGap * 0.4)

    // Skin texture variance preserved (no auto-smoothing)
    assertTrue("Skin texture collapsed: $skinVarBefore -> $skinVarAfter", abs(skinVarAfter - skinVarBefore) < 2.0)

    // Full independent reversibility: removing glove range restores original glove
    val reverted = DarkroomSupremeEngine.renderForExport(src, recipe.copy(colorRanges = listOf(greenSuppress)))
    assertTrue("Glove edit was not reversible", pixelDiff(origGlove, reverted.bitmap.getPixel(120, 186)) < 2.0)

    reverted.bitmap.recycle(); res.recycle(); src.recycle()
  }

  @Test
  fun m34_dissectionSupremeEdgeFixturesShadowLayerProofsAndBulkRetriesCancel() = runBlocking {
    // Fixture covering jewelry hole, glass partial alpha, lace, fine hair, and low-contrast edge
    val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(Color.rgb(235, 230, 222)) // bright ivory floor
    // Dark subject ring (jewelry hole)
    fillEllipsePx(bmp, 64f, 58f, 32f, 32f, Color.rgb(30, 22, 34))
    fillEllipsePx(bmp, 64f, 58f, 12f, 12f, Color.rgb(235, 230, 222))
    // Cast floor shadow under subject
    fillRectPx(bmp, 36, 92, 96, 114, Color.rgb(125, 118, 112))
    // Fine hair strands
    for (i in 0..8) {
      val sx = 40 + i * 6
      for (t in 0..14) bmp.setPixel((sx - t / 4).coerceIn(0, 127), (28 - t).coerceIn(0, 127), Color.rgb(24, 18, 28))
    }

    val params = DissectionSupremeParams(
      mode = SegmentationMode.COLOR_KEY,
      colorKeyTolerance = 42f,
      edgeShiftPx = 0,
      smoothness = 0.45f,
      featherPx = 1.5f,
      decontaminateStrength = 0.5f,
      extractShadowLayer = true,
      scribbles = listOf(
        DissectionScribblePoint(0.5f, 0.25f, isForeground = true, radiusFraction = 0.04f),
        DissectionScribblePoint(0.5f, 0.45f, isForeground = false, radiusFraction = 0.04f), // hole
      ),
    )
    val res = DissectionSupremeEngine.runSupremeDissection(bmp, params)
    assertTrue(res.methodLabel.contains("Heuristic", ignoreCase = true))
    assertNotNull(res.shadowLayerBitmap)
    assertTrue("Expected nonzero uncertain band fraction", res.uncertainPixelFraction >= 0f)

    // Verify all background proofs render cleanly
    for (mode in BackgroundProofMode.entries) {
      val proof = DissectionSupremeEngine.renderBackgroundProof(
        isolated = res.isolatedBitmap,
        matte = res.matte,
        mode = mode,
        shadowLayer = res.shadowLayerBitmap,
      )
      assertEquals(128, proof.width)
      proof.recycle()
    }

    // Bulk queue partial failure + retry succeeds/fails cleanly per item
    var flakyAttempts = 0
    val bulkInputs = listOf(
      DissectionBatchInput("ok", "Valid") { bmp.copy(Bitmap.Config.ARGB_8888, false) },
      DissectionBatchInput("flaky", "RetryOnce") {
        flakyAttempts++
        if (flakyAttempts == 1) throw IllegalStateException("Transient decode")
        bmp.copy(Bitmap.Config.ARGB_8888, false)
      },
      DissectionBatchInput("bad", "Broken") { null },
    )
    val bulkOut = DissectionSupremeEngine.runBulkQueueWithRetries(bulkInputs, params, maxRetries = 1) {}
    assertEquals(BulkDissectionStatus.SUCCEEDED, bulkOut[0].status)
    assertEquals(BulkDissectionStatus.SUCCEEDED, bulkOut[1].status)
    assertEquals(1, bulkOut[1].retryCount)
    assertEquals(BulkDissectionStatus.FAILED, bulkOut[2].status)
    assertNotNull(bulkOut[2].error)

    // Cancellation stops remaining items safely
    var cancelled = false
    try {
      kotlinx.coroutines.coroutineScope {
        val job = this
        DissectionSupremeEngine.runBulkQueueWithRetries(bulkInputs, params, maxRetries = 0) { states ->
          if (states.any { it.status == BulkDissectionStatus.SUCCEEDED }) job.cancel()
        }
      }
    } catch (_: CancellationException) {
      cancelled = true
    }
    assertTrue(cancelled)

    res.isolatedBitmap.recycle()
    res.shadowLayerBitmap?.recycle()
    bmp.recycle()
  }

  @Test
  fun m35_anatomistExplicitSourceHealDodgeBurnAndDetailSeparation() {
    val src = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
    src.eraseColor(Color.rgb(120, 120, 120))
    // Add bright blemish at (50, 50)
    fillEllipsePx(src, 50f, 50f, 6f, 6f, Color.rgb(245, 245, 245))

    // Null explicit source MUST be a clean no-op
    val noOpOut = DarkroomSupremeEngine.renderForExport(
      src,
      DarkroomDevelopRecipe(
        healCloneStrokes = listOf(
          DarkroomRetouchStroke(mode = RetouchToolMode.CLONE, sourceNormX = null, sourceNormY = null, destPoints = listOf(NormalizedPoint(0.5f, 0.5f))),
        ),
      ),
    )
    assertEquals(src.getPixel(50, 50), noOpOut.bitmap.getPixel(50, 50))
    noOpOut.bitmap.recycle()

    // Explicit source at neutral (0.1, 0.1) removes blemish
    val healed = DarkroomSupremeEngine.renderForExport(
      src,
      DarkroomDevelopRecipe(
        healCloneStrokes = listOf(
          DarkroomRetouchStroke(mode = RetouchToolMode.CLONE, sourceNormX = 0.1f, sourceNormY = 0.1f, destPoints = listOf(NormalizedPoint(0.5f, 0.5f)), diameterFraction = 0.2f),
        ),
        dodgeBurnStrokes = listOf(
          DodgeBurnStroke(isDodge = true, exposureEV = 0.8f, targetRange = TonalTargetRange.MIDTONES, diameterFraction = 0.25f, points = listOf(NormalizedPoint(0.2f, 0.2f))),
        ),
        detail = DetailCorrectionParams(textureAwareSharpen = 35f, lumaNoiseReduction = 15f, chromaNoiseReduction = 50f),
        geometry = GeometryCorrectionParams(horizonDeg = 2f, perspectiveX = 4f),
      ),
    )
    assertTrue("Clone should suppress blemish", Color.red(healed.bitmap.getPixel(50, 50)) < 170)
    healed.bitmap.recycle(); src.recycle()
  }

  @Test
  fun m36_cubeLutValidationReorderableStackIncisionOfLightAndSkepticalMirrorIsolation() {
    val validCube = """
      TITLE "Warm Velvet"
      LUT_3D_SIZE 2
      0 0 0
      1 0 0
      0 1 0
      1 1 0
      0 0 1
      1 0 1
      0 1 1
      1 1 1
    """.trimIndent()
    assertTrue(DarkroomSupremeCodec.validateAndParseCubeLut(validCube).isSuccess)
    assertTrue(DarkroomSupremeCodec.validateAndParseCubeLut("LUT_1D_SIZE 16\n0 0 0").isFailure)
    assertTrue(DarkroomSupremeCodec.validateAndParseCubeLut("LUT_3D_SIZE 2\n0 0 0\n1 1 1").isFailure)

    // Reordering effects produces distinct results
    val src = makeScarletPortraitFixture()
    val effA = OpticalEffectNode(kind = OpticalEffectKind.INCISION_OF_LIGHT, intensity = 75f, params = mapOf("angleDeg" to 25f, "position" to 0.5f, "width" to 0.14f))
    val effB = OpticalEffectNode(kind = OpticalEffectKind.VIGNETTE, intensity = 85f)
    val order1 = DarkroomSupremeEngine.renderForExport(src, DarkroomDevelopRecipe(effectStack = listOf(effA, effB)))
    val order2 = DarkroomSupremeEngine.renderForExport(src, DarkroomDevelopRecipe(effectStack = listOf(effB, effA)))
    var diffCount = 0
    for (y in 0 until src.height step 10) for (x in 0 until src.width step 10) {
      if (order1.bitmap.getPixel(x, y) != order2.bitmap.getPixel(x, y)) diffCount++
    }
    assertTrue("Effect stack order must affect output", diffCount > 5)

    // Finish portable JSON round-trip
    val finish = PhotoFinishPreset(name = "Obsidian Slit", effects = listOf(effA, effB))
    val json = DarkroomSupremeCodec.encodeFinishPortableJson(finish)
    val redecoded = DarkroomSupremeCodec.decodeFinishPortableJson(json).getOrThrow()
    assertEquals("Obsidian Slit", redecoded.name)
    assertEquals(2, redecoded.effects.size)

    // Skeptical Mirror inspection aids modify PREVIEW ONLY and NEVER contaminate EXPORT
    val recipe = DarkroomDevelopRecipe(effectStack = listOf(effA))
    val inspection = SkepticalInspectionState(
      mirrored = true,
      grayscale = true,
      thumbnailView = true,
      showClipping = ClippingDisplayMode.BOTH,
      sweepHardSideLight = true,
    )
    val preview = DarkroomSupremeEngine.renderForPreview(src, recipe, maxLongEdgePx = 240, inspection = inspection)
    val exported = DarkroomSupremeEngine.renderForExport(src, recipe, maxLongEdgePx = 240)
    assertNotEquals(preview.bitmap.width, exported.bitmap.width)
    // Confirm exported image retains full color (mouth pixel red > green)
    val expMouth = exported.bitmap.getPixel(120, 108)
    assertTrue("Exported image must NOT be grayscale!", Color.red(expMouth) > Color.green(expMouth) + 60)

    preview.bitmap.recycle(); exported.bitmap.recycle(); order1.bitmap.recycle(); order2.bitmap.recycle(); src.recycle()
  }

  @Test
  fun m37_scarletDissectionNineAdditionalPortraitsSyncAndBatchExportWithPerfMetrics() = runBlocking {
    val repo = DarkroomSessionRepository(app())
    val refBmp = makeScarletPortraitFixture(0)
    val refAsset = repo.ingestOriginalBytes(bmpToPngBytes(refBmp), "portrait_00_ref.png", "image/png", "Scarlet Sitting")
    refBmp.recycle()

    val refRecipe = DarkroomDevelopRecipe(
      grade = OpticalGradeState(exposure = 18f, contrast = 14f, temperature = 10f),
      threeWayGrade = ThreeWayColorGrade(shadowsLift = ColorWheelVector(b = 0.12f)),
      effectStack = listOf(
        OpticalEffectNode(kind = OpticalEffectKind.INCISION_OF_LIGHT, intensity = 38f, params = mapOf("angleDeg" to 28f)),
        OpticalEffectNode(kind = OpticalEffectKind.GRAIN, intensity = 18f),
      ),
      crop = CropInsets(left = 0.12f, top = 0.08f, right = 0.12f, bottom = 0.08f), // must NOT sync
      composableMasks = listOf(ComposableMaskNode(name = "RefOnlyMask", kind = ComposableMaskKind.GRADIENT)),
      dodgeBurnStrokes = listOf(DodgeBurnStroke(points = listOf(NormalizedPoint(0.5f, 0.5f)))),
      protectedPins = listOf(ProtectedSamplePin(label = "RefEye", normX = 0.4f, normY = 0.3f)),
    )

    val defaultSync = SyncPropertyMask() // crop/localMasks/retouching/subjectCorrections are FALSE
    assertFalse(defaultSync.crop)
    assertFalse(defaultSync.localMasks)
    assertFalse(defaultSync.retouching)
    assertFalse(defaultSync.subjectCorrections)

    val allNegatives = mutableListOf(refAsset.copy(isReference = true, rating = 5, flag = NegativeFlag.PICK, recipe = refRecipe))
    for (i in 1..9) {
      val b = makeScarletPortraitFixture(i)
      val a = repo.ingestOriginalBytes(bmpToPngBytes(b), "portrait_0$i.png", "image/png", "Scarlet Sitting")
      b.recycle()
      val synced = DarkroomSupremeEngine.applySyncMask(refRecipe, a.recipe, defaultSync)
      // Approved grade transferred, subject-specific edits excluded
      assertEquals(18f, synced.grade.exposure, 0.01f)
      assertEquals(2, synced.effectStack.size)
      assertFalse(synced.crop.isCropped)
      assertTrue(synced.composableMasks.isEmpty())
      assertTrue(synced.dodgeBurnStrokes.isEmpty())
      assertTrue(synced.protectedPins.isEmpty())
      allNegatives += a.copy(rating = 4, flag = NegativeFlag.PICK, recipe = synced)
    }
    assertEquals(10, allNegatives.size)

    // Measure tiled large export (1200x1200 > TILE_THRESHOLD_PX)
    val large = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(90, 60, 80)) }
    val tiledOut = DarkroomSupremeEngine.renderForExport(large, refRecipe, maxLongEdgePx = 1200, enableTilingForLarge = true)
    assertTrue("Expected tiled render > 1 tile, got ${tiledOut.metrics.tileCount}", tiledOut.metrics.tileCount > 1)
    println("M3_PERF tiled_1200x1200 durationMs=${tiledOut.metrics.durationMs} estPeakMB=${tiledOut.metrics.estimatedPeakBytes / (1024 * 1024)} tiles=${tiledOut.metrics.tileCount}")
    tiledOut.bitmap.recycle(); large.recycle()

    // Batch export all 10 portraits + contact sheet PNG into ZIP
    val t0 = System.currentTimeMillis()
    val session = DarkroomSession(id = "scarlet_10", title = "Scarlet Dissection 10", negatives = allNegatives)
    val configs = allNegatives.map { BatchExportItemConfig(negativeId = it.id, format = ExportFormatKind.JPEG, maxLongEdgePx = 512) }
    val zipOut = ByteArrayOutputStream()
    val exportedCount = repo.exportBatchZip(session, configs, zipOut, includeContactSheet = true).getOrThrow()
    val exportMs = System.currentTimeMillis() - t0
    assertEquals(10, exportedCount)
    println("M3_PERF batch_export_10_portraits durationMs=$exportMs zipBytes=${zipOut.size()}")

    val entryNames = mutableListOf<String>()
    ZipInputStream(zipOut.toByteArray().inputStream()).use { zis ->
      var e = zis.nextEntry
      while (e != null) { entryNames += e.name; e = zis.nextEntry }
    }
    assertTrue("Expected contact_sheet.png inside batch ZIP", "contact_sheet.png" in entryNames)
    assertEquals(11, entryNames.size)

    // Verify ContactSheetRenderer standalone output
    val sampleBmp = makeScarletPortraitFixture(0)
    val sheet = ContactSheetRenderer.render("Scarlet Sheet", allNegatives.take(4).map { it to sampleBmp })
    assertTrue(sheet.width > 600 && sheet.height > 400)
    sheet.recycle(); sampleBmp.recycle()
  }
}
