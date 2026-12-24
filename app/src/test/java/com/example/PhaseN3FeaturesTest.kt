package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.example.domain.dsp.AutomaticDissectionEngine
import com.example.domain.dsp.DarkroomEngine
import com.example.domain.dsp.DissectionBatchInput
import com.example.domain.dsp.DissectionEngine
import com.example.domain.dsp.MaterialGenerator
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ImageLayer
import com.example.domain.model.LocalGradientMask
import com.example.domain.model.MaskOp
import com.example.domain.model.MaterialTileSettings
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.OpticalGradeState
import com.example.domain.model.ProceduralMaterialKind
import com.example.domain.model.SegmentationMode
import com.example.domain.render.CompositionRenderer
import com.example.domain.typography.TypographicSorceryEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhaseN3FeaturesTest {

  private fun buildSubjectTestBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.rgb(20, 18, 28)) // Dark uniform backdrop
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235, 195, 140) }
    c.drawCircle(80f, 80f, 42f, p) // Bright centered subject
    return bmp
  }

  @Test
  fun `offline heuristic subject and color key generate mattes and remove background corners`() = runTest {
    val src = buildSubjectTestBitmap()
    try {
      val subjectMatte = AutomaticDissectionEngine.generateMatte(src, SegmentationMode.OFFLINE_SUBJECT, tolerance = 40f, feather = 1f)
      assertEquals(SegmentationMode.OFFLINE_SUBJECT, subjectMatte.mode)
      val isolatedSubject = AutomaticDissectionEngine.renderIsolatedBitmap(src, listOf(subjectMatte))
      try {
        assertTrue(Color.alpha(isolatedSubject.getPixel(80, 80)) > 180)
        assertTrue(Color.alpha(isolatedSubject.getPixel(4, 4)) < 90)
      } finally {
        if (isolatedSubject !== src) isolatedSubject.recycle()
      }

      val keyMatte = AutomaticDissectionEngine.generateMatte(src, SegmentationMode.COLOR_KEY, tolerance = 42f, feather = 0f)
      val isolatedKey = AutomaticDissectionEngine.renderIsolatedBitmap(src, listOf(keyMatte))
      try {
        assertTrue(Color.alpha(isolatedKey.getPixel(80, 80)) > 200)
        assertTrue(Color.alpha(isolatedKey.getPixel(4, 4)) < 50)
      } finally {
        if (isolatedKey !== src) isolatedKey.recycle()
      }
    } finally {
      src.recycle()
    }
  }

  @Test
  fun `batch dissection queue reports partial failures cleanly and supports cancellation`() = runTest {
    val b1 = buildSubjectTestBitmap()
    val b3 = buildSubjectTestBitmap()
    try {
      val queue =
        listOf(
          DissectionBatchInput("1", "plate_ok_1") { b1.copy(Bitmap.Config.ARGB_8888, false) },
          DissectionBatchInput("2", "plate_corrupt_2") { null },
          DissectionBatchInput("3", "plate_ok_3") { b3.copy(Bitmap.Config.ARGB_8888, false) },
        )
      val progressLog = mutableListOf<Int>()
      val results =
        AutomaticDissectionEngine.runBatchQueue(
          items = queue,
          mode = SegmentationMode.COLOR_KEY,
          onProgress = { done, _, _ -> progressLog += done },
        )
      assertEquals(3, results.size)
      assertTrue(results[0].isSuccess)
      assertFalse(results[1].isSuccess)
      assertNotNull(results[1].error)
      assertTrue(results[2].isSuccess)
      assertEquals(listOf(1, 2, 3), progressLog)

      // Test structured cancellation after first item
      lateinit var job: kotlinx.coroutines.Deferred<*>
      job =
        async {
          AutomaticDissectionEngine.runBatchQueue(
            items = queue,
            mode = SegmentationMode.OFFLINE_SUBJECT,
            onProgress = { done, _, _ -> if (done >= 2) job.cancel() },
          )
        }
      val cancelled = runCatching { job.await() }.exceptionOrNull()
      assertTrue(cancelled is CancellationException || job.isCancelled)
    } finally {
      b1.recycle()
      b3.recycle()
    }
  }

  @Test
  fun `deep zoom normalized mask ops preserve accuracy at source resolution`() {
    val ops =
      listOf(
        MaskOp.Polygon(
          keepInside = true,
          points =
            listOf(
              NormalizedPoint(0.2f, 0.2f),
              NormalizedPoint(0.8f, 0.2f),
              NormalizedPoint(0.8f, 0.8f),
              NormalizedPoint(0.2f, 0.8f),
            ),
          featherPercent = 0f,
        ),
        MaskOp.BrushStroke(
          restore = false,
          diameterPercent = 10f,
          softnessPercent = 0f,
          opacityPercent = 100f,
          points = listOf(NormalizedPoint(0.5f, 0.5f)),
        ),
      )
    val mask = DissectionEngine.buildMaskBitmap(200, 200, ops)
    try {
      // Corner outside polygon -> erased (alpha 0)
      assertEquals(0, Color.alpha(mask.getPixel(5, 5)))
      // Inside polygon away from center brush -> opaque (255)
      assertTrue(Color.alpha(mask.getPixel(60, 60)) > 240)
      // Center hit by erase brush -> erased (alpha 0)
      assertEquals(0, Color.alpha(mask.getPixel(100, 100)))
    } finally {
      mask.recycle()
    }
  }

  @Test
  fun `darkroom p1 computes histogram clipping parses cube lut and applies local gradient masks`() {
    val histBmp = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
    for (y in 0 until 10) {
      for (x in 0 until 10) {
        histBmp.setPixel(x, y, if (x < 2) Color.BLACK else if (x >= 8) Color.WHITE else Color.rgb(120, 80, 200))
      }
    }
    val hist = DarkroomEngine.computeHistogram(histBmp)
    histBmp.recycle()
    assertEquals(64, hist.rBins.size)
    assertTrue(hist.shadowClipFraction >= 0.19f)
    assertTrue(hist.highlightClipFraction >= 0.19f)

    // Simple 2x2x2 cube LUT that swaps Red and Blue
    val cube =
      """
      # Test LUT
      LUT_3D_SIZE 2
      0.0 0.0 0.0
      0.0 0.0 1.0
      0.0 1.0 0.0
      0.0 1.0 1.0
      1.0 0.0 0.0
      1.0 0.0 1.0
      1.0 1.0 0.0
      1.0 1.0 1.0
      """.trimIndent()
    val parsed = DarkroomEngine.parseCubeLut(cube)
    assertNotNull(parsed)
    assertEquals(2, parsed!!.first)
    assertEquals(24, parsed.second.size)

    val src = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(200, 40, 20)) }
    val graded =
      DarkroomEngine.applyOpticalGrade(
        src,
        OpticalGradeState(
          lutName = "SwapRB.cube",
          lutSize = parsed.first,
          lutDataFlatRgb = parsed.second,
          lutMix = 100f,
          clarity = 20f,
          dehaze = 15f,
          localMasks = listOf(LocalGradientMask(isRadial = true, exposure = 25f)),
        ),
      )
    try {
      val outPx = graded.getPixel(10, 10)
      // Red and Blue swapped -> Blue should now dominate Red
      assertTrue(Color.blue(outPx) > Color.red(outPx))
    } finally {
      src.recycle()
      if (graded !== src) graded.recycle()
    }
  }

  @Test
  fun `seamless material tiling and glyph coverage inspection work accurately`() {
    val tile =
      MaterialGenerator.generate(
        kind = ProceduralMaterialKind.WEAVE,
        groundArgb = Color.rgb(30, 20, 40),
        surfaceArgb = Color.rgb(190, 160, 120),
        sizePx = 64,
      )
    val doc =
      CompositionDocument(
        title = "Tile Study",
        widthPx = 256,
        heightPx = 256,
        isTransparent = false,
        layers =
          listOf(
            ImageLayer(
              id = "m1",
              name = "Weave",
              assetSha256 = "tile1",
              sourceWidth = 64,
              sourceHeight = 64,
              centerX = 128f,
              centerY = 128f,
              baseWidth = 256f,
              baseHeight = 256f,
              tileSettings = MaterialTileSettings(isSeamlessTile = true, scale = 0.5f),
            ),
          ),
      )
    val rendered =
      CompositionRenderer.renderFullResBitmap(
        doc = doc,
        bitmapResolver = { if (it == "tile1") tile else null },
        typefaceResolver = { null },
        fallbackTextTypeface = null,
      )
    try {
      assertEquals(256, rendered.width)
      assertEquals(255, Color.alpha(rendered.getPixel(12, 12)))
      assertEquals(256, rendered.height)
    } finally {
      tile.recycle()
      rendered.recycle()
    }

    val report =
      TypographicSorceryEngine.inspectCoverage(
        text = "ARMED",
        typeface = Typeface.DEFAULT,
        syntheticBold = true,
        syntheticItalic = true,
      )
    assertEquals(5, report.totalGraphemes)
    assertTrue(report.syntheticBoldActive)
    assertTrue(report.syntheticItalicActive)
  }
}
