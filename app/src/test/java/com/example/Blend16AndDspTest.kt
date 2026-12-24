package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.data.repository.LibraryRepository
import com.example.domain.dsp.Blend16Engine
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.dsp.DarkroomEngine
import com.example.domain.model.BasicAdjustments
import com.example.domain.model.ChromaticAuthorityState
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CurvePoint
import com.example.domain.model.HslBandAdjustment
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.OpticalGradeState
import com.example.domain.model.TextLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Blend16AndDspTest {

  @Test
  fun `all 16 blend modes produce bounded finite RGB values and composite cleanly`() {
    assertEquals(16, LayerBlendMode.entries.size)
    val backdrop = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF406080.toInt()) }
    val source = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFCC3366.toInt()) }
    try {
      for (mode in LayerBlendMode.entries) {
        val out = Blend16Engine.blendRgb(0.25f, 0.45f, 0.65f, 0.8f, 0.2f, 0.4f, mode)
        assertEquals(3, out.size)
        out.forEach { ch ->
          assertTrue("Channel finite for $mode", ch.isFinite())
          assertTrue("Channel bounded [0..1] for $mode: $ch", ch in 0f..1f)
        }
        val copy = backdrop.copy(Bitmap.Config.ARGB_8888, true)
        Blend16Engine.compositeSoftware(copy, source, mode, 0.85f)
        assertTrue(Color.alpha(copy.getPixel(2, 2)) > 200)
        copy.recycle()
      }
      // Verify MULTIPLY darkens relative to SCREEN
      val mul = Blend16Engine.blendRgb(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, LayerBlendMode.MULTIPLY)
      val scr = Blend16Engine.blendRgb(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, LayerBlendMode.SCREEN)
      assertTrue(mul[0] < scr[0])
    } finally {
      backdrop.recycle()
      source.recycle()
    }
  }

  @Test
  fun `color lab hsl roundtrip and 8-band authority neutral gray preservation`() {
    val sampleArgb = 0xFFC00065.toInt()
    val hsl = ColorLabEngine.rgbToHsl(sampleArgb)
    val roundtrip = ColorLabEngine.hslToArgb(hsl[0], hsl[1], hsl[2])
    assertTrue(abs(Color.red(sampleArgb) - Color.red(roundtrip)) <= 2)
    assertTrue(abs(Color.green(sampleArgb) - Color.green(roundtrip)) <= 2)
    assertTrue(abs(Color.blue(sampleArgb) - Color.blue(roundtrip)) <= 2)

    // 2x1 bitmap: left pure neutral mid-gray, right crimson-red
    val src = Bitmap.createBitmap(2, 1, Bitmap.Config.ARGB_8888)
    src.setPixel(0, 0, Color.argb(255, 128, 128, 128))
    src.setPixel(1, 0, Color.argb(255, 220, 30, 30))

    val authority =
      ChromaticAuthorityState(
        bands =
          listOf(
            HslBandAdjustment("Red", 0f, hueShift = 60f, satShift = 40f, lumShift = 0f),
            HslBandAdjustment("Orange", 30f),
            HslBandAdjustment("Yellow", 60f),
            HslBandAdjustment("Green", 120f),
            HslBandAdjustment("Cyan", 180f),
            HslBandAdjustment("Blue", 240f),
            HslBandAdjustment("Purple", 285f),
            HslBandAdjustment("Magenta", 330f),
          ),
      )
    val graded = ColorLabEngine.applyChromaticAuthorityAndBasic(src, authority, BasicAdjustments())
    try {
      val grayOut = graded.getPixel(0, 0)
      // Neutral gray must NOT pick up tint from Red band shift
      assertEquals(Color.red(grayOut), Color.green(grayOut))
      assertEquals(Color.green(grayOut), Color.blue(grayOut))

      val redOut = graded.getPixel(1, 0)
      assertNotEquals(Color.argb(255, 220, 30, 30), redOut)
    } finally {
      src.recycle()
      if (graded !== src) graded.recycle()
    }
  }

  @Test
  fun `darkroom curves and palette colorway ink slots work deterministically`() {
    val curve = listOf(CurvePoint(0f, 20f), CurvePoint(128f, 180f), CurvePoint(255f, 240f))
    val lut = DarkroomEngine.buildCurveLut(curve)
    assertEquals(256, lut.size)
    assertEquals(20, lut[0])
    assertEquals(180, lut[128])
    assertEquals(240, lut[255])

    val src = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF406090.toInt()) }
    val graded = DarkroomEngine.applyOpticalGrade(src, OpticalGradeState(exposure = 50f, contrast = 25f))
    try {
      assertTrue(Color.red(graded.getPixel(8, 8)) > Color.red(src.getPixel(8, 8)))
    } finally {
      src.recycle()
      if (graded !== src) graded.recycle()
    }

    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, CallilatheDatabase::class.java).build()
    try {
      val lib = LibraryRepository(context, db)
      val doc =
        CompositionDocument(
          title = "Colorway Test",
          widthPx = 1000,
          heightPx = 1000,
          backgroundColorSlot = 1,
          layers =
            listOf(
              TextLayer(id = "t1", name = "T", text = "INK", centerX = 500f, centerY = 500f, colorSlots = mapOf("fill" to 2)),
              ImageLayer(
                id = "i1",
                name = "I",
                assetSha256 = "x",
                sourceWidth = 100,
                sourceHeight = 100,
                centerX = 500f,
                centerY = 500f,
                baseWidth = 100f,
                baseHeight = 100f,
                colorSlots = mapOf("dark" to 1, "light" to 3),
              ),
            ),
        )
      val remapped = lib.applyPaletteColorways(doc, listOf(0xFF111111.toInt(), 0xFF222222.toInt(), 0xFF333333.toInt()))
      assertEquals(0xFF111111.toInt(), remapped.backgroundColorArgb)
      assertEquals(0xFF222222.toInt(), (remapped.layers[0] as TextLayer).colorArgb)
      assertEquals(0xFF333333.toInt(), (remapped.layers[1] as ImageLayer).materialTreatment.lightArgb)
    } finally {
      db.close()
    }
  }
}
