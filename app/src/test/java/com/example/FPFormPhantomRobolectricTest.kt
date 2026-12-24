package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.FormVaultRepository
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.formphantom.GeometryFoundryEngine
import com.example.domain.formphantom.PhantomShadowEngine
import com.example.domain.model.ColorSampleMode
import com.example.domain.model.ContourBooleanOp
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.FormCategory
import com.example.domain.model.FormGeometrySpec
import com.example.domain.model.FormPhantomCodec
import com.example.domain.model.FormVaultItem
import com.example.domain.model.FormWarpMode
import com.example.domain.model.MaterialFillBinding
import com.example.domain.model.PhantomShadowSpec
import com.example.domain.model.PhantomShadowType
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.SharedLightRig
import com.example.ui.components.sampleBitmapColor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FPFormPhantomRobolectricTest {

  @Test
  fun fp01_geometryFoundryHas104PresetsConversionBooleansSvgAndVaultPersistence(): Unit = runBlocking {
    val presets = GeometryFoundryEngine.PRESETS
    assertTrue("Expected >= 100 distinct presets, got ${presets.size}", presets.size >= 100)
    assertEquals("Expected exact 104 distinct presets (13 x 8)", 104, presets.size)
    assertEquals("All preset IDs must be unique", presets.size, presets.map { it.id }.toSet().size)
    FormCategory.entries.forEach { cat ->
      val count = presets.count { it.category == cat }
      assertTrue("Category ${cat.name} must have presets (got $count)", count >= 13)
    }

    // Every single preset resolves to valid non-empty vector contours
    presets.forEach { p ->
      val contours = GeometryFoundryEngine.resolveContours(
        FormGeometrySpec(presetId = p.id, polygonSides = p.defaultSides, starInnerRatio = p.defaultInnerRatio)
      )
      assertTrue("Preset ${p.id} must resolve non-empty contours", contours.isNotEmpty())
      assertTrue("Preset ${p.id} contour must have >= 3 points", contours.first().points.size >= 3)
    }

    // Parametric -> Editable Vector conversion retains undoable original preset
    val parametric = FormGeometrySpec(
      presetId = "arm_1",
      originalPresetId = "arm_1",
      warpMode = FormWarpMode.ARC,
      warpStrength = 0.35f,
      skewXDeg = 12f,
      perspectiveX = 0.12f,
      contourOffsetPx = 6f,
      strokeDashPx = 14f,
      strokeGapPx = 8f,
      strokeCapRound = true,
      strokeJoinRound = true,
    )
    val converted = GeometryFoundryEngine.convertToEditableVector(parametric)
    assertTrue(converted.isConvertedToVector)
    assertEquals("arm_1", converted.originalPresetId)
    assertTrue(converted.vectorContours.isNotEmpty())

    val reverted = GeometryFoundryEngine.revertToParametric(converted)
    assertFalse(reverted.isConvertedToVector)
    assertEquals("arm_1", reverted.presetId)

    // Boolean operations (UNION, SUBTRACT, INTERSECT)
    val a = GeometryFoundryEngine.resolveContours(FormGeometrySpec(presetId = "geo_1"))
    val b = GeometryFoundryEngine.resolveContours(FormGeometrySpec(presetId = "geo_3"))
    ContourBooleanOp.entries.forEach { op ->
      val out = GeometryFoundryEngine.booleanOp(a, b, op)
      assertTrue("Boolean $op must yield non-empty contours", out.isNotEmpty())
    }

    // Safe SVG import accepts valid path and rejects executable script tags
    val safeRes = GeometryFoundryEngine.importSafeSvg(
      """<svg viewBox="0 0 100 100"><path d="M 10 10 L 90 10 L 50 90 Z"/></svg>"""
    )
    assertTrue("Valid SVG should import cleanly", safeRes.isSuccess)
    assertTrue(safeRes.getOrThrow().isNotEmpty())

    val unsafeRes = GeometryFoundryEngine.importSafeSvg(
      """<svg><script>alert(1)</script><path d="M 0 0 L 10 0 L 10 10 Z"/></svg>"""
    )
    assertTrue("Unsafe SVG with <script> must be rejected", unsafeRes.isFailure)

    // Save/reopen round-trip inside ShapeLayer extraFieldsJson alongside M4 Material binding
    val shape = ShapeLayer(name = "Armed Sigil", kind = ShapeKind.RECTANGLE, fillArgb = 0xFF6B3156.toInt(), centerX = 200f, centerY = 200f, width = 180f, height = 180f)
    val withGeo = FormPhantomCodec.writeGeometry(shape, converted)
    val withMaterial = ExpansionCodec.withLayerMeta(withGeo) { meta ->
      meta.copy(
        materialFill = meta.materialFill.copy(enabled = true, assetSha256 = "velvet_sha_abc"),
        materialBinding = MaterialFillBinding(recipeId = "mat_velvet", recipeName = "Black Velvet"),
      )
    }
    val reloadedGeo = FormPhantomCodec.readGeometry(withMaterial)
    val reloadedMeta = ExpansionCodec.readLayerMeta(withMaterial)
    assertEquals(converted.isConvertedToVector, reloadedGeo.isConvertedToVector)
    assertEquals("arm_1", reloadedGeo.originalPresetId)
    assertEquals(FormWarpMode.ARC, reloadedGeo.warpMode)
    assertEquals(14f, reloadedGeo.strokeDashPx, 0.01f)
    assertEquals("velvet_sha_abc", reloadedMeta.materialFill.assetSha256)
    assertEquals("mat_velvet", reloadedMeta.materialBinding.recipeId)

    // Personal Form Vault persists & reloads across fresh repository instances
    val app = ApplicationProvider.getApplicationContext<Application>()
    val repo1 = FormVaultRepository(app)
    repo1.loadAll()
    val saved = FormVaultItem(
      id = "fp01_test_item",
      name = "Dagger Crest Test",
      category = FormCategory.ARMED_ELEGANCE,
      tags = listOf("test", "dagger"),
      geometry = converted,
      fillArgb = 0xFFC00065.toInt(),
    )
    repo1.saveToVault(saved)

    val repo2 = FormVaultRepository(app)
    repo2.loadAll()
    val hit = repo2.vaultItems.value.firstOrNull { it.id == "fp01_test_item" }
    assertNotNull("Form Vault item must persist across reload", hit)
    assertEquals("Dagger Crest Test", hit!!.name)
    assertTrue(hit.geometry.isConvertedToVector)
    repo2.deleteFromVault("fp01_test_item")
  }

  @Test
  fun fp02_felineTransparentPngDirectionalCastAndContactShadowsHaveZeroRectangularFrame() {
    // Construct a 160x160 transparent feline silhouette PNG with:
    //  - Head + two pointed ears
    //  - Body ellipse
    //  - Interior hollow hole (curled tail loop at center (80, 96), radius 13)
    //  - Partially transparent fur/whisker halo edges (alpha 40..180)
    val size = 160
    val feline = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    for (y in 0 until size) {
      for (x in 0 until size) {
        val dxBody = (x - 80f) / 28f
        val dyBody = (y - 96f) / 34f
        val dBody = hypot(dxBody, dyBody)
        val dxHead = (x - 80f) / 20f
        val dyHead = (y - 52f) / 18f
        val dHead = hypot(dxHead, dyHead)
        val inLeftEar = y in 26..48 && x in 56..74 && (y - 26) >= abs(x - 63) * 1.4f
        val inRightEar = y in 26..48 && x in 86..104 && (y - 26) >= abs(x - 97) * 1.4f
        val dHole = hypot(x - 80f, y - 96f)

        val alpha = when {
          dHole < 12f -> 0 // interior hollow hole!
          dHole < 15f -> ((dHole - 12f) / 3f * 255f).toInt().coerceIn(0, 255) // fractional hole rim
          inLeftEar || inRightEar -> 255
          dBody < 0.88f || dHead < 0.88f -> 255
          dBody < 1.08f -> (((1.08f - dBody) / 0.2f) * 180f).toInt().coerceIn(0, 180) // fur fringe
          dHead < 1.08f -> (((1.08f - dHead) / 0.2f) * 180f).toInt().coerceIn(0, 180) // whisker halo
          else -> 0
        }
        if (alpha > 0) {
          feline.setPixel(x, y, Color.argb(alpha, 32, 24, 38))
        }
      }
    }

    // Verify source really has transparent corners & interior hole & fractional alpha pixels
    assertEquals(0, Color.alpha(feline.getPixel(0, 0)))
    assertEquals(0, Color.alpha(feline.getPixel(80, 96)))
    var fractionalCount = 0
    for (y in 0 until size) {
      for (x in 0 until size) {
        val a = Color.alpha(feline.getPixel(x, y))
        if (a in 1..254) fractionalCount++
      }
    }
    assertTrue("Feline silhouette must contain fractional alpha edges", fractionalCount > 50)

    // (a) Elongated DIRECTIONAL_CAST shadow (35°, projectionLength 60px, plum-noir)
    val castSpec = PhantomShadowSpec(
      id = "sh_cast",
      name = "Feline Long Cast",
      type = PhantomShadowType.DIRECTIONAL_CAST,
      directionDeg = 35f,
      offsetX = 12f,
      offsetY = 14f,
      projectionLength = 60f,
      blurRadiusPx = 6f,
      colorArgb = 0xFF1A0E22.toInt(),
      opacity = 0.82f,
    )
    // (b) Separate CONTACT shadow grounded below paws
    val contactSpec = PhantomShadowSpec(
      id = "sh_contact",
      name = "Feline Paw Contact",
      type = PhantomShadowType.CONTACT,
      directionDeg = 90f,
      offsetX = 0f,
      offsetY = 8f,
      projectionLength = 0f,
      blurRadiusPx = 6f,
      colorArgb = 0xFF000000.toInt(),
      opacity = 0.65f,
    )

    val castOut = PhantomShadowEngine.renderShadow(feline, castSpec)
    val contactOut = PhantomShadowEngine.renderShadow(feline, contactSpec)
    assertNotNull(castOut)
    assertNotNull(contactOut)
    castOut!!
    contactOut!!

    // Outer bounds expand freely without clipping
    assertTrue(
      "Directional cast shadow must extend beyond source bounds",
      castOut.bitmap.width > size || castOut.bitmap.height > size || castOut.offsetLeftPx < 0 || castOut.offsetTopPx < 0
    )

    // CRITICAL: Zero rectangular PNG-frame shadow! Empty corners remain completely transparent.
    assertEquals("Top-left outer corner must stay transparent (no box shadow)", 0, Color.alpha(castOut.bitmap.getPixel(0, 0)))
    assertEquals("Top-right outer corner must stay transparent (no box shadow)", 0, Color.alpha(castOut.bitmap.getPixel(castOut.bitmap.width - 1, 0)))
    assertEquals("Bottom-left outer corner must stay transparent (no box shadow)", 0, Color.alpha(castOut.bitmap.getPixel(0, castOut.bitmap.height - 1)))
    assertEquals("Contact corner must stay transparent (no box shadow)", 0, Color.alpha(contactOut.bitmap.getPixel(0, 0)))

    // Drop shadow with zero blur strictly preserves the interior circular hole (lower alpha than body)
    val crispDrop = PhantomShadowEngine.renderShadow(
      feline,
      PhantomShadowSpec(
        type = PhantomShadowType.DROP,
        offsetX = 0f,
        offsetY = 0f,
        blurRadiusPx = 0f,
        colorArgb = 0xFF000000.toInt(),
        opacity = 1.0f,
      ),
    )!!
    val holeLocalX = 80 - crispDrop.offsetLeftPx
    val holeLocalY = 96 - crispDrop.offsetTopPx
    val bodyLocalX = 80 - crispDrop.offsetLeftPx
    val bodyLocalY = 52 - crispDrop.offsetTopPx
    assertEquals("Interior hole in crisp DROP shadow must stay transparent", 0, Color.alpha(crispDrop.bitmap.getPixel(holeLocalX, holeLocalY)))
    assertTrue("Solid head pixel in crisp DROP shadow must be opaque", Color.alpha(crispDrop.bitmap.getPixel(bodyLocalX, bodyLocalY)) > 200)

    // Independent modification: flipping cast direction moves shadow mass to opposite side
    val flippedCast = PhantomShadowEngine.renderShadow(feline, castSpec.copy(directionDeg = 215f))!!
    val bOrig = PhantomShadowEngine.computeAlphaBounds(castOut.bitmap)!!
    val bFlip = PhantomShadowEngine.computeAlphaBounds(flippedCast.bitmap)!!
    val origCenterX = castOut.offsetLeftPx + (bOrig[0] + bOrig[2]) * 0.5f
    val flipCenterX = flippedCast.offsetLeftPx + (bFlip[0] + bFlip[2]) * 0.5f
    assertTrue("Rotating cast direction 180° must shift shadow center", abs(origCenterX - flipCenterX) > 20f)

    // SharedLightRig linkage drives effective cast direction
    val lightRig = SharedLightRig(azimuthDeg = 0f)
    val linked = PhantomShadowEngine.renderShadow(feline, castSpec.copy(linkToSharedLight = true, directionDeg = 35f), lightRig)!!
    val bLinked = PhantomShadowEngine.computeAlphaBounds(linked.bitmap)!!
    val linkedCenterX = linked.offsetLeftPx + (bLinked[0] + bLinked[2]) * 0.5f
    assertTrue("SharedLightRig link must change cast direction from unlinked default", abs(linkedCenterX - origCenterX) > 10f)

    // Codec round-trips multiple independent shadows losslessly inside extraFieldsJson
    val holder = ShapeLayer(name = "Feline Holder", kind = ShapeKind.RECTANGLE, fillArgb = 0xFFFFFFFF.toInt(), centerX = 200f, centerY = 200f, width = 160f, height = 160f)
    val encoded = FormPhantomCodec.writeShadows(holder, listOf(castSpec, contactSpec))
    val decoded = FormPhantomCodec.readShadows(encoded)
    assertEquals(2, decoded.size)
    assertEquals(PhantomShadowType.DIRECTIONAL_CAST, decoded[0].type)
    assertEquals(35f, decoded[0].directionDeg, 0.01f)
    assertEquals(60f, decoded[0].projectionLength, 0.01f)
    assertEquals(PhantomShadowType.CONTACT, decoded[1].type)
    assertEquals(0xFF000000.toInt(), decoded[1].colorArgb)

    castOut.recycle()
    contactOut.recycle()
    crispDrop.recycle()
    flippedCast.recycle()
    linked.recycle()
    feline.recycle()
  }

  @Test
  fun fp03_universalColorLabSamplingNeverMutatesSourceAndPersistsHistory(): Unit = runBlocking {
    val w = 32
    val h = 32
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    for (y in 0 until h) {
      for (x in 0 until w) {
        val c = if (x == 16 && y == 16) {
          Color.argb(255, 250, 20, 40) // bright crimson center pixel
        } else {
          Color.argb(255, 20, 40, 200) // deep cobalt surround
        }
        bmp.setPixel(x, y, c)
      }
    }
    val before = IntArray(w * h)
    bmp.getPixels(before, 0, w, 0, 0, w, h)

    // 1x1 single-pixel exact match
    val exact = sampleBitmapColor(bmp, 16f / 31f, 16f / 31f, ColorSampleMode.SINGLE_PIXEL)
    assertEquals(250, Color.red(exact))
    assertEquals(20, Color.green(exact))
    assertEquals(40, Color.blue(exact))

    // 3x3 averaged region (1 crimson + 8 cobalt)
    val avg3 = sampleBitmapColor(bmp, 16f / 31f, 16f / 31f, ColorSampleMode.REGION_3X3)
    assertEquals((250 + 8 * 20) / 9, Color.red(avg3))
    assertEquals((40 + 8 * 200) / 9, Color.blue(avg3))

    // 5x5 & 9x9 averaged regions trend closer to cobalt surround
    val avg5 = sampleBitmapColor(bmp, 16f / 31f, 16f / 31f, ColorSampleMode.REGION_5X5)
    val avg9 = sampleBitmapColor(bmp, 16f / 31f, 16f / 31f, ColorSampleMode.REGION_9X9)
    assertTrue("5x5 average must be cooler than 3x3", Color.red(avg5) < Color.red(avg3))
    assertTrue("9x9 average must be cooler than 5x5", Color.red(avg9) < Color.red(avg5))

    // Verify ZERO mutation of source bitmap pixels
    val after = IntArray(w * h)
    bmp.getPixels(after, 0, w, 0, 0, w, h)
    assertTrue("Source bitmap must remain byte-for-byte identical", before.contentEquals(after))

    // HEX <-> ARGB <-> HSL round-trip
    val sampleHex = ColorLabEngine.formatHex(exact)
    assertEquals("#FA1428", sampleHex)
    assertEquals(exact, ColorLabEngine.parseHexColor(sampleHex))
    val hsl = ColorLabEngine.rgbToHsl(exact)
    val roundArgb = ColorLabEngine.hslToArgb(hsl[0], hsl[1], hsl[2])
    assertTrue(abs(Color.red(roundArgb) - Color.red(exact)) <= 2)
    assertTrue(abs(Color.green(roundArgb) - Color.green(exact)) <= 2)
    assertTrue(abs(Color.blue(roundArgb) - Color.blue(exact)) <= 2)

    // Recent color persistence & deduplication across fresh FormVaultRepository
    val app = ApplicationProvider.getApplicationContext<Application>()
    val r1 = FormVaultRepository(app)
    r1.loadAll()
    r1.recordRecentColor(0xFF123456.toInt())
    r1.recordRecentColor(0xFFABCDEF.toInt())
    r1.recordRecentColor(0xFF123456.toInt())

    val r2 = FormVaultRepository(app)
    r2.loadAll()
    val recents = r2.colorState.value.recentColorsArgb
    assertEquals(0xFF123456.toInt(), recents.first())
    assertEquals("Recent colors must be deduplicated", 1, recents.count { it == 0xFF123456.toInt() })

    bmp.recycle()
  }
}
