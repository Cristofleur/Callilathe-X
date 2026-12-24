package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.MaterialFoundryRepository
import com.example.domain.dsp.MaterialFoundryEngine
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.MaterialFillBinding
import com.example.domain.model.MaterialFillSpec
import com.example.domain.model.MaterialFoundryCodec
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.MaterialRepeatMode
import com.example.domain.model.MaterialSourceKind
import com.example.domain.model.MaterialSpaceMode
import com.example.domain.model.MaterialStarterStudies
import com.example.domain.model.MaterialWearStroke
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.SeamlessRepeatSpec
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.SharedLightRig
import com.example.domain.model.SwatchCaptureSpec
import com.example.domain.model.TextLayer
import com.example.domain.model.WearBrushMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class M4MaterialFoundryRobolectricTest {

  private lateinit var app: Application
  private lateinit var repo: MaterialFoundryRepository

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    File(app.filesDir, "materials").deleteRecursively()
    repo = MaterialFoundryRepository(app)
  }

  private fun makeUnevenLitSwatch(size: Int = 128): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val px = IntArray(size * size)
    for (y in 0 until size) {
      val row = y * size
      for (x in 0 until size) {
        val grad = 0.28f + 0.72f * (x.toFloat() / size.toFloat())
        val grain = if ((x + y) % 8 < 4) 1.0f else 0.88f
        val r = (180 * grad * grain).roundToInt().coerceIn(0, 255)
        val g = (145 * grad * grain).roundToInt().coerceIn(0, 255)
        val b = (110 * grad * grain).roundToInt().coerceIn(0, 255)
        px[row + x] = Color.argb(255, r, g, b)
      }
    }
    bmp.setPixels(px, 0, size, 0, 0, size, size)
    return bmp
  }

  private fun avgLuma(bmp: Bitmap, x0: Int, x1: Int): Float {
    var sum = 0.0
    var cnt = 0
    for (y in 0 until bmp.height) {
      for (x in x0 until x1) {
        val c = bmp.getPixel(x, y)
        sum += 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
        cnt++
      }
    }
    return (sum / cnt.coerceAtLeast(1)).toFloat()
  }

  private fun meanPixelDelta(a: Bitmap, b: Bitmap): Float {
    val w = a.width
    val h = a.height
    var sum = 0.0
    for (y in 0 until h) {
      for (x in 0 until w) {
        val p1 = a.getPixel(x, y)
        val p2 = b.getPixel(x, y)
        sum += abs(Color.red(p1) - Color.red(p2)) +
          abs(Color.green(p1) - Color.green(p2)) +
          abs(Color.blue(p1) - Color.blue(p2))
      }
    }
    return (sum / (w * h * 3.0)).toFloat()
  }

  @Test
  fun m41_swatchCapturePerspectiveRectificationAndLightingFlattening() = runBlocking {
    val raw = makeUnevenLitSwatch(128)
    val baos = ByteArrayOutputStream()
    raw.compress(Bitmap.CompressFormat.PNG, 100, baos)
    val rawBytes = baos.toByteArray()

    val (sha, name) = repo.ingestSwatchBytes(rawBytes, "lamp_swatch.png")
    assertEquals("lamp_swatch.png", name)
    val storedBytes = repo.readRawSwatchBytes(sha)
    assertNotNull(storedBytes)
    assertTrue("Original bytes must remain immutable", rawBytes.contentEquals(storedBytes!!))

    val unflattened = MaterialFoundryEngine.rectifyAndFlattenSwatch(
      raw,
      SwatchCaptureSpec(sourceSha256 = sha, flattenLightingStrength = 0f),
      128,
    )
    val flattened = MaterialFoundryEngine.rectifyAndFlattenSwatch(
      raw,
      SwatchCaptureSpec(
        sourceSha256 = sha,
        quadTlX = 0.04f, quadTrX = 0.96f, quadBlX = 0.02f, quadBrX = 0.98f,
        flattenLightingStrength = 0.92f,
        flattenRadiusFraction = 0.22f,
      ),
      128,
    )

    val rawDiff = abs(avgLuma(unflattened, 0, 32) - avgLuma(unflattened, 96, 128))
    val flatDiff = abs(avgLuma(flattened, 0, 32) - avgLuma(flattened, 96, 128))
    assertTrue("Uneven lighting flattening should cut left-right gradient by >50% (raw=$rawDiff flat=$flatDiff)", flatDiff < rawDiff * 0.5f)
  }

  @Test
  fun m42_seamlessRepeatEliminatesJoinAndRendersAll3ProofSurfaces() {
    val size = 128
    val rawPx = IntArray(size * size)
    for (y in 0 until size) {
      for (x in 0 until size) {
        val left = x < size / 2
        val top = y < size / 2
        rawPx[y * size + x] = when {
          left && top -> Color.rgb(185, 30, 60)
          !left && top -> Color.rgb(30, 65, 190)
          left && !top -> Color.rgb(210, 175, 80)
          else -> Color.rgb(22, 18, 28)
        }
      }
    }
    val rawEnergy = MaterialFoundryEngine.computeSeamEnergy(rawPx, size)
    val healedPx = MaterialFoundryEngine.makeSeamless(
      rawPx,
      size,
      SeamlessRepeatSpec(mode = MaterialRepeatMode.OFFSET_WRAP, offsetX = 0.5f, offsetY = 0.5f, healStrength = 0.9f, seamWidthFraction = 0.22f),
    )
    val healedEnergy = MaterialFoundryEngine.computeSeamEnergy(healedPx, size)
    assertTrue("Join healing must reduce seam energy >65% (raw=$rawEnergy healed=$healedEnergy)", healedEnergy < rawEnergy * 0.35f)

    val mirroredPx = MaterialFoundryEngine.makeSeamless(rawPx, size, SeamlessRepeatSpec(mode = MaterialRepeatMode.MIRROR_XY))
    val mirrorEnergy = MaterialFoundryEngine.computeSeamEnergy(mirroredPx, size)
    assertTrue("Mirror 2x2 wrap seam must be minimal (energy=$mirrorEnergy)", mirrorEnergy < 25f)

    val tile = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
      setPixels(healedPx, 0, size, 0, 0, size, size)
    }
    val rig = SharedLightRig()
    val flat3x3 = MaterialFoundryEngine.render3x3RepeatProof(tile, 192, 1f)
    val sphere = MaterialFoundryEngine.renderCurvedSphereProof(tile, rig, 160)
    val glyph = MaterialFoundryEngine.renderGlyphProof(tile, "CALLILATHE", rig, continuousAcrossWord = true, outWidth = 320, outHeight = 128)
    assertEquals(192, flat3x3.width)
    assertEquals(160, sphere.width)
    assertEquals(320, glyph.width)
  }

  @Test
  fun m43_threeMagnumOpusStudiesExhibitSignaturePhysicalResponses() {
    val rig = SharedLightRig(azimuthDeg = 20f, elevationDeg = 38f, intensity = 0.95f)

    // 1. Noir Plum Silk Velvet: rotating nap angle shifts character without swapping colors
    val velvetA = MaterialStarterStudies.noirPlumVelvet().let { it.copy(finish = it.finish.copy(napAngleDeg = 0f)) }
    val velvetB = velvetA.copy(finish = velvetA.finish.copy(napAngleDeg = 90f))
    val vbA = MaterialFoundryEngine.renderBundle(velvetA, rig, sizePx = 96)
    val vbB = MaterialFoundryEngine.renderBundle(velvetB, rig, sizePx = 96)
    val napDelta = meanPixelDelta(vbA.litTile, vbB.litTile)
    assertTrue("Velvet nap rotation must visibly shift appearance (Δ=$napDelta)", napDelta > 4.0f)
    assertEquals("Velvet base albedo must remain identical when turning nap", 0f, meanPixelDelta(vbA.albedo, vbB.albedo), 0.01f)

    // 2. Rotting Gold: adding polish stroke changes surface pixels clearly
    val goldBase = MaterialStarterStudies.rottingGold().copy(wearStrokes = emptyList())
    val goldPolished = goldBase.copy(
      wearStrokes = listOf(
        MaterialWearStroke(
          mode = WearBrushMode.POLISH,
          points = listOf(NormalizedPoint(0.25f, 0.5f), NormalizedPoint(0.75f, 0.5f)),
          radiusFraction = 0.22f,
          strength = 1f,
        ),
      ),
    )
    val gbA = MaterialFoundryEngine.renderBundle(goldBase, rig, sizePx = 96)
    val gbB = MaterialFoundryEngine.renderBundle(goldPolished, rig, sizePx = 96)
    assertTrue("Polish stroke must brighten/alter Rotting Gold", meanPixelDelta(gbA.litTile, gbB.litTile) > 2.5f)

    // 3. Necrotic Pearl: sweeping light angle shifts rim highlight
    val pearl = MaterialStarterStudies.necroticPearl()
    val pbA = MaterialFoundryEngine.renderBundle(pearl, rig.copy(azimuthDeg = 10f), sizePx = 96)
    val pbB = MaterialFoundryEngine.renderBundle(pearl, rig.copy(azimuthDeg = 190f), sizePx = 96)
    assertTrue("Sweeping light must shift Necrotic Pearl contour highlight", meanPixelDelta(pbA.litTile, pbB.litTile) > 2.0f)
  }

  @Test
  fun m44_wearPolishChipMasksAreNonDestructiveAndExportablePng() = runBlocking {
    val base = MaterialStarterStudies.rottingGold().copy(wearStrokes = emptyList())
    val withWear = base.copy(
      wearStrokes = listOf(
        MaterialWearStroke(mode = WearBrushMode.POLISH, points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.8f, 0.2f)), radiusFraction = 0.14f, strength = 1f),
        MaterialWearStroke(mode = WearBrushMode.CHIP, points = listOf(NormalizedPoint(0.2f, 0.8f), NormalizedPoint(0.8f, 0.8f)), radiusFraction = 0.14f, strength = 1f),
      ),
    )
    val withErase = withWear.copy(
      wearStrokes = withWear.wearStrokes + listOf(
        MaterialWearStroke(mode = WearBrushMode.ERASE, points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.8f, 0.2f)), radiusFraction = 0.2f, strength = 1f),
        MaterialWearStroke(mode = WearBrushMode.ERASE, points = listOf(NormalizedPoint(0.2f, 0.8f), NormalizedPoint(0.8f, 0.8f)), radiusFraction = 0.2f, strength = 1f),
      ),
    )

    val rig = SharedLightRig()
    val bClean = MaterialFoundryEngine.renderBundle(base, rig, sizePx = 96)
    val bWorn = MaterialFoundryEngine.renderBundle(withWear, rig, sizePx = 96)
    val bErased = MaterialFoundryEngine.renderBundle(withErase, rig, sizePx = 96)

    assertTrue("Wear strokes must alter wear mask", meanPixelDelta(bClean.wearMask, bWorn.wearMask) > 5f)
    assertTrue("Erase strokes must restore surface close to original", meanPixelDelta(bClean.litTile, bErased.litTile) < 1.0f)

    val out = ByteArrayOutputStream()
    val res = repo.exportWearMaskPng(withWear, rig, out, sizePx = 128)
    assertTrue(res.isSuccess)
    val decoded = BitmapFactory.decodeByteArray(out.toByteArray(), 0, out.size())
    assertNotNull(decoded)
    assertEquals(128, decoded!!.width)
  }

  @Test
  fun m45_sharedLightRigLinksChannelsAndPersistsInDocument() {
    val recipe = MaterialStarterStudies.rottingGold()
    val rigOn = SharedLightRig(enabled = true, azimuthDeg = 45f, linkFoil = true, linkEmboss = true, linkFibers = true, intensity = 1.1f)
    val rigOff = rigOn.copy(linkFoil = false, linkEmboss = false)
    val bOn = MaterialFoundryEngine.renderBundle(recipe, rigOn, sizePx = 96)
    val bOff = MaterialFoundryEngine.renderBundle(recipe, rigOff, sizePx = 96)
    assertTrue("Unlinking foil/emboss must change lit pixels", meanPixelDelta(bOn.litTile, bOff.litTile) > 3.0f)

    val doc = CompositionDocument(title = "Light Study", widthPx = 1080, heightPx = 1080)
    val withRig = ExpansionCodec.withDocMeta(doc) { it.copy(sharedLight = rigOn.copy(lockedForExport = true)) }
    val decoded = ExpansionCodec.readDocMeta(withRig).sharedLight
    assertNotNull(decoded)
    assertEquals(45f, decoded!!.azimuthDeg, 0.01f)
    assertTrue(decoded.lockedForExport)
  }

  @Test
  fun m46_liveTypographicFillsReflowAndKeepBindingOnTextAndShapes() {
    val textLayer = TextLayer(name = "Title", text = "CALLILATHE", boxWidth = 800f, fontSizePx = 120f, centerX = 540f, centerY = 540f)
    val filledText = ExpansionCodec.withLayerMeta(textLayer) { meta ->
      meta.copy(
        materialFill = MaterialFillSpec(enabled = true, assetSha256 = "abc123", scale = 1.4f, blendMode = LayerBlendMode.NORMAL),
        materialBinding = MaterialFillBinding(
          recipeId = MaterialStarterStudies.STUDY_ID_VELVET,
          recipeName = "Noir Plum Silk Velvet",
          continuousAcrossWord = false,
          spaceMode = MaterialSpaceMode.WORLD_LOCKED,
          embossEdgeStrength = 0.4f,
          glyphSeed = 104,
        ),
      )
    } as TextLayer

    // Reflow text: binding survives edit intact
    val reflowed = filledText.copy(text = "LILAC")
    val meta = ExpansionCodec.readLayerMeta(reflowed)
    assertTrue(meta.materialFill.enabled)
    assertEquals("abc123", meta.materialFill.assetSha256)
    assertEquals(false, meta.materialBinding.continuousAcrossWord)
    assertEquals(MaterialSpaceMode.WORLD_LOCKED, meta.materialBinding.spaceMode)

    val shape = ShapeLayer(name = "Diamond", kind = ShapeKind.DIAMOND, width = 320f, height = 320f, centerX = 540f, centerY = 540f)
    val filledShape = ExpansionCodec.withLayerMeta(shape) {
      it.copy(
        materialFill = MaterialFillSpec(enabled = true, assetSha256 = "xyz789"),
        materialBinding = MaterialFillBinding(recipeId = MaterialStarterStudies.STUDY_ID_PEARL, spaceMode = MaterialSpaceMode.FOLLOW_OBJECT),
      )
    }
    assertEquals(MaterialStarterStudies.STUDY_ID_PEARL, ExpansionCodec.readLayerMeta(filledShape).materialBinding.recipeId)
  }

  @Test
  fun m47_genealogyPortableZipRoundTripAndDeterministicReopen() = runBlocking {
    val lib = repo.loadOrCreateLibrary()
    assertEquals("Must seed 3 Magnum Opus starter studies", 3, lib.recipes.size)

    val raw = makeUnevenLitSwatch(64)
    val rawOut = ByteArrayOutputStream()
    raw.compress(Bitmap.CompressFormat.PNG, 100, rawOut)
    val (sha, fname) = repo.ingestSwatchBytes(rawOut.toByteArray(), "velvet_capture.png")

    val parent = MaterialStarterStudies.rottingGold()
    val forked: MaterialRecipe = MaterialFoundryRepository.forkRecipe(parent, "Rotting Gold Captured")
      .copy(
        texture = parent.texture.copy(
          sourceKind = MaterialSourceKind.CAPTURED_PHOTO,
          capture = SwatchCaptureSpec(sourceSha256 = sha, originalFileName = fname, rulerMmPerTile = 85f, flattenLightingStrength = 0.5f),
        ),
      )
    assertEquals(parent.id, forked.provenance.parentRecipeId)
    assertEquals(parent.name, forked.provenance.parentRecipeName)

    val rig = SharedLightRig(azimuthDeg = 122f, elevationDeg = 44f, lockedForExport = true)
    val zipOut = ByteArrayOutputStream()
    val count = repo.exportRecipePackageZip(forked, rig, zipOut, tileSizePx = 128).getOrThrow()
    assertEquals("ZIP must include recipe + tile + preview + relief + roughness + wear + provenance + raw_swatch", 8, count)

    val entryNames = mutableSetOf<String>()
    ZipInputStream(ByteArrayInputStream(zipOut.toByteArray())).use { zis ->
      var e = zis.nextEntry
      while (e != null) {
        entryNames.add(e.name)
        zis.closeEntry()
        e = zis.nextEntry
      }
    }
    assertTrue(entryNames.containsAll(setOf("recipe.json", "repeat_tile.png", "preview.png", "relief_map.png", "roughness_map.png", "wear_mask.png", "provenance.txt", "raw_swatch.orig")))

    // Re-import & assert deterministic identical pixels on reopen
    val imported = repo.importRecipeStream(ByteArrayInputStream(zipOut.toByteArray()), isZip = true).getOrThrow()
    assertEquals(forked.name, imported.name)
    assertEquals(parent.id, imported.provenance.parentRecipeId)
    assertEquals(85f, imported.texture.capture.rulerMmPerTile ?: 0f, 0.01f)

    val origBundle = MaterialFoundryEngine.renderBundle(forked, rig, repo.loadRawSwatchBitmap(sha), sizePx = 128)
    val reopenedBundle = MaterialFoundryEngine.renderBundle(imported, rig, repo.loadRawSwatchBitmap(imported.texture.capture.sourceSha256), sizePx = 128)
    assertEquals("Reopening imported recipe must reproduce identical finish pixels", 0f, meanPixelDelta(origBundle.litTile, reopenedBundle.litTile), 0.01f)

    // Verify full library JSON round-trip codec
    val encodedLib = MaterialFoundryCodec.encodeLibrary(lib.copy(recipes = lib.recipes + imported, sharedLight = rig))
    val decodedLib = MaterialFoundryCodec.decodeLibrary(encodedLib).getOrThrow()
    assertEquals(4, decodedLib.recipes.size)
    assertEquals(122f, decodedLib.sharedLight.azimuthDeg, 0.01f)
  }
}
