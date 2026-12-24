package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.TypeAtelierRepository
import com.example.domain.font.SfntParser
import com.example.domain.model.ContourBooleanOp
import com.example.domain.model.GlyphLicenseStatus
import com.example.domain.model.IntentionalOverlapNote
import com.example.domain.model.MaterialStarterStudies
import com.example.domain.model.MetamorphosisSpec
import com.example.domain.model.OpticalProofMode
import com.example.domain.model.SharedLightRig
import com.example.domain.model.TypeAtelierCodec
import com.example.domain.model.TypeProjectMode
import com.example.domain.model.TypeProjectVersion
import com.example.domain.typeatelier.SvgPathImporter
import com.example.domain.typeatelier.TrueTypeFontCompiler
import com.example.domain.typeatelier.TypeAtelierEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class M5TypeAtelierRobolectricTest {

  private lateinit var app: Application
  private lateinit var repo: TypeAtelierRepository

  @Before
  fun setUp() {
    app = ApplicationProvider.getApplicationContext()
    File(app.filesDir, "type_atelier").deleteRecursively()
    repo = TypeAtelierRepository(app)
  }

  @Test
  fun m51_genesisArmedEleganceStudyHasSevenCapitalsSpaceNotdefAndAlternate() {
    val study = TypeAtelierEngine.createArmedEleganceStudy()
    val names = study.glyphs.map { it.glyphName }.toSet()
    assertTrue(names.containsAll(listOf(".notdef", "space", "C", "A", "A.alt", "L", "I", "T", "H", "E")))
    assertEquals(TypeProjectMode.TITLE_CUT, study.mode)
    assertEquals("CALLILATHE", study.targetWord)
    assertTrue(study.metrics.capHeight > study.metrics.xHeight)
    assertTrue(study.metrics.descender < 0)

    val customTitle = TypeAtelierEngine.createNewProject("Nocturne", "Regular", TypeProjectMode.TITLE_CUT, "LILAC")
    val customNames = customTitle.glyphs.map { it.glyphName }.toSet()
    assertTrue(customNames.containsAll(listOf(".notdef", "space", "L", "I", "A", "C")))
    assertFalse(customNames.contains("Z"))

    val fullAlpha = TypeAtelierEngine.createNewProject("Complete", "Regular", TypeProjectMode.COMPLETE_ALPHABET, "")
    assertEquals(28, fullAlpha.glyphs.size) // .notdef + space + 26 capitals
  }

  @Test
  fun m52_scriptoriumSvgImportRejectsUnsafeOrOversizedAndTracesBitmap() {
    val good = SvgPathImporter.parseSvgPath("M 40 0 L 120 700 C 160 720 200 720 240 700 L 320 0 Z", capHeight = 720f)
    assertNull(good.error)
    assertEquals(1, good.contours.size)
    assertTrue(good.contours.first().closed)
    assertTrue(good.contours.first().points.any { it.hasCubicCurve })

    val unsafe = SvgPathImporter.parseSvgPath("<svg><script>alert(1)</script><path d=\"M 0 0 L 10 10 Z\"/></svg>")
    assertNotNull(unsafe.error)

    val malformed = SvgPathImporter.parseSvgPath("NOT_A_PATH 123")
    assertNotNull(malformed.error)

    // Offline bitmap-to-outline trace of a simple black vertical bar
    val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.WHITE)
    c.drawRect(22f, 8f, 42f, 56f, Paint().apply { color = Color.BLACK })
    val traced = SvgPathImporter.traceBitmapToContours(bmp, threshold = 128, invertDarkInk = true, targetCapHeight = 720f)
    bmp.recycle()
    assertNull(traced.error)
    assertTrue(traced.contours.isNotEmpty())
    assertTrue(traced.contours.first().points.size >= 3)

    // Boolean union test on overlapping contours
    val study = TypeAtelierEngine.createArmedEleganceStudy()
    val aGlyph = study.glyphs.first { it.glyphName == "A" }
    val unioned = TypeAtelierEngine.booleanOp(listOf(aGlyph.contours[0]), listOf(aGlyph.contours[1]), ContourBooleanOp.UNION)
    assertTrue(unioned.isNotEmpty())
  }

  @Test
  fun m53_linkedComponentUpdatePropagatesWhileDetachedExceptionStaysIntact() {
    val study = TypeAtelierEngine.createArmedEleganceStudy()
    val barId = "comp_bar_thorn"

    val glyphABefore = study.glyphs.first { it.glyphName == "A" }
    val glyphAAltBefore = study.glyphs.first { it.glyphName == "A.alt" }
    val hBefore = study.glyphs.first { it.glyphName == "H" }

    val widthABefore = TypeAtelierEngine.computeGlyphBounds(
      TypeAtelierEngine.resolveEffectiveContours(glyphABefore, study.components)
    ).width()
    val altBoundsBefore = TypeAtelierEngine.computeGlyphBounds(
      TypeAtelierEngine.resolveEffectiveContours(glyphAAltBefore, study.components)
    )
    val hWidthBefore = TypeAtelierEngine.computeGlyphBounds(
      TypeAtelierEngine.resolveEffectiveContours(hBefore, study.components)
    ).width()

    // Widen linked Thorn Crossbar component by +60 units
    val modifiedComponents =
      study.components.map { comp ->
        if (comp.id == barId) {
          comp.copy(contours = comp.contours.map { ct ->
            ct.copy(points = ct.points.mapIndexed { i, p -> if (i >= 2) p.copy(x = p.x + 60f) else p })
          })
        } else comp
      }

    // Linked H and A must grow/change, while detached A.alt bar stays completely frozen
    val hBoundsAfter = TypeAtelierEngine.computeGlyphBounds(
      TypeAtelierEngine.resolveEffectiveContours(hBefore, modifiedComponents)
    )
    val altBoundsAfter = TypeAtelierEngine.computeGlyphBounds(
      TypeAtelierEngine.resolveEffectiveContours(glyphAAltBefore, modifiedComponents)
    )
    assertTrue("Expected H geometry to reflect wider linked bar", hBoundsAfter.width() >= hWidthBefore)
    val aResolvedBefore = TypeAtelierEngine.resolveEffectiveContours(glyphABefore, study.components)
    val aResolvedAfter = TypeAtelierEngine.resolveEffectiveContours(glyphABefore, modifiedComponents)
    assertNotEquals(aResolvedBefore.toString(), aResolvedAfter.toString())
    assertEquals(altBoundsBefore.left, altBoundsAfter.left, 0.01f)
    assertEquals(altBoundsBefore.right, altBoundsAfter.right, 0.01f)
    assertTrue(widthABefore > 0f)
  }

  @Test
  fun m54_opticalChamberProofsAndIntentionalOverlapNotes() {
    val study = TypeAtelierEngine.createArmedEleganceStudy()
    listOf("CALLILATHE", "LILAC", "THE CALL").forEach { word ->
      val placed = TypeAtelierEngine.layoutWord(word, study)
      assertEquals(word.length, placed.size)
      OpticalProofMode.entries.forEach { mode ->
        val bmp = TypeAtelierEngine.renderProofBitmap(word, study, mode, widthPx = 640, heightPx = 220, previousVersion = study.versions.firstOrNull())
        assertEquals(640, bmp.width)
        assertEquals(220, bmp.height)
        bmp.recycle()
      }
    }

    // Force tight kerning to trigger collision warning, then document it intentional
    val tight = study.copy(kerningPairs = listOf(com.example.domain.model.KerningPair("U+004C", "U+0041", -240)))
    val warnings = TypeAtelierEngine.detectCollisionWarnings("LA", tight)
    assertTrue("Expected collision warning on LA with -240 kern", warnings.isNotEmpty())
    assertFalse(warnings.first().isIntentional)

    val noted = tight.copy(intentionalOverlaps = listOf(IntentionalOverlapNote(warnings.first().pairKey, "Optical tuck")))
    val warningsAfter = TypeAtelierEngine.detectCollisionWarnings("LA", noted)
    assertTrue(warningsAfter.first().isIntentional)
  }

  @Test
  fun m55_reversibleMetamorphosisPreservesMasterContoursAndDisclosesStaticNature() {
    val study = TypeAtelierEngine.createArmedEleganceStudy()
    val g = study.glyphs.first { it.glyphName == "H" }
    val neutralBounds = TypeAtelierEngine.computeGlyphBounds(TypeAtelierEngine.resolveEffectiveContours(g, study.components))
    val morph = MetamorphosisSpec(label = "Slanted Wide", widthScale = 1.25f, slantDeg = 12f, weightDelta = 10f)
    val morphedBounds = TypeAtelierEngine.computeGlyphBounds(TypeAtelierEngine.resolveEffectiveContours(g, study.components, morph))
    assertTrue(morphedBounds.width() > neutralBounds.width())
    assertTrue(MetamorphosisSpec.HONEST_STATIC_DISCLOSURE.contains("static", ignoreCase = true))
    assertTrue(MetamorphosisSpec.HONEST_STATIC_DISCLOSURE.contains("does not", ignoreCase = true) || MetamorphosisSpec.HONEST_STATIC_DISCLOSURE.contains("requires compatible", ignoreCase = true))

    // Revert back to neutral matches original exactly
    val reverted = TypeAtelierEngine.computeGlyphBounds(TypeAtelierEngine.resolveEffectiveContours(g, study.components, MetamorphosisSpec()))
    assertEquals(neutralBounds.width(), reverted.width(), 0.01f)
  }

  @Test
  fun m56_sfntParserDetectsVariableFvarAndRejectsMalformedFonts() {
    val study = TypeAtelierEngine.createArmedEleganceStudy()
    val compiled = TrueTypeFontCompiler.compileStaticTtf(study, versionTag = "v1")
    assertNotNull(compiled.bytes)
    val caps = SfntParser.inspectCapabilities(compiled.bytes!!)
    assertTrue(caps.isValid)
    assertFalse(caps.isVariable)
    assertTrue(caps.cmapCount >= 8) // space + C,A,L,I,T,H,E

    // Malformed garbage rejected safely
    assertFalse(SfntParser.inspectCapabilities(byteArrayOf(1, 2, 3, 4, 5, 6)).isValid)
    assertNull(SfntParser.parse(byteArrayOf(0x00, 0x00, 0x00, 0x00), "bad.ttf"))

    // Minimal valid SFNT header containing an `fvar` table tag must flag isVariable = true
    val buf = ByteBuffer.allocate(12 + 16).order(ByteOrder.BIG_ENDIAN)
    buf.putInt(0x00010000)
    buf.putShort(1); buf.putShort(16); buf.putShort(0); buf.putShort(0)
    buf.put("fvar".toByteArray(Charsets.US_ASCII))
    buf.putInt(0); buf.putInt(28); buf.putInt(0)
    val varCaps = SfntParser.inspectCapabilities(buf.array())
    assertTrue(varCaps.isValid)
    assertTrue(varCaps.isVariable)
  }

  @Test
  fun m57_illuminatedAlphabetRendersTransparentPngWithM4Materials() = runBlocking {
    val study = TypeAtelierEngine.createArmedEleganceStudy()
    val velvet = MaterialStarterStudies.createAll().first { it.id == MaterialStarterStudies.STUDY_ID_VELVET }
    val gold = MaterialStarterStudies.createAll().first { it.id == MaterialStarterStudies.STUDY_ID_GOLD }

    val bmpVelvet = TypeAtelierEngine.renderIlluminatedArtwork(
      word = "CALLILATHE",
      project = study,
      recipe = velvet,
      light = SharedLightRig(),
      continuousAcrossWord = true,
      worldLocked = false,
      widthPx = 640,
      heightPx = 240,
    )
    val bmpGold = TypeAtelierEngine.renderIlluminatedArtwork(
      word = "LILAC",
      project = study,
      recipe = gold,
      light = SharedLightRig(),
      continuousAcrossWord = false,
      worldLocked = true,
      widthPx = 640,
      heightPx = 240,
    )

    // Corners must remain transparent PNG alpha == 0
    assertEquals(0, Color.alpha(bmpVelvet.getPixel(0, 0)))
    assertEquals(0, Color.alpha(bmpGold.getPixel(0, 0)))

    val pxV = IntArray(640 * 240)
    bmpVelvet.getPixels(pxV, 0, 640, 0, 0, 640, 240)
    assertTrue("Expected opaque ink pixels in velvet lettering", pxV.count { Color.alpha(it) > 200 } > 500)

    val saved = repo.exportIlluminatedPng("CALLILATHE_NoirPlum", bmpVelvet)
    assertTrue(saved.exists() && saved.length() > 1000L)
    bmpVelvet.recycle()
    bmpGold.recycle()
  }

  @Test
  fun m58_fontForgeCompilesValidTtfBlocksReferenceOnlyAndPersistsVersions() = runBlocking {
    val study = TypeAtelierEngine.createArmedEleganceStudy()

    // 1. License gate blocks REFERENCE_ONLY glyph export
    val blocked = study.copy(
      glyphs = study.glyphs.map {
        if (it.glyphName == "C") it.copy(licenseStatus = GlyphLicenseStatus.REFERENCE_ONLY) else it
      }
    )
    val blockedRes = TrueTypeFontCompiler.compileStaticTtf(blocked, versionTag = "blocked")
    assertNull(blockedRes.bytes)
    assertFalse(blockedRes.validation.canExportTtf)
    assertTrue(blockedRes.validation.issues.any { it.code == "LICENSE_BLOCKED" })

    // 2. Compile v1 & v2 uniquely named static TTFs (never overwrite earlier versions)
    val v1 = TrueTypeFontCompiler.compileStaticTtf(study, versionTag = "v1", uniqueFamilySuffix = "v1")
    val v2 = TrueTypeFontCompiler.compileStaticTtf(study.copy(kerningPairs = emptyList()), versionTag = "v2", uniqueFamilySuffix = "v2")
    assertNotNull(v1.bytes)
    assertNotNull(v2.bytes)
    assertNotEquals(v1.sha256, v2.sha256)

    val parsed1 = SfntParser.parse(v1.bytes!!, "study_v1.ttf")
    val parsed2 = SfntParser.parse(v2.bytes!!, "study_v2.ttf")
    assertEquals("Armed Elegance Study v1", parsed1?.familyName)
    assertEquals("Armed Elegance Study v2", parsed2?.familyName)

    val verify = TrueTypeFontCompiler.verifyWithAndroidTypeface(v1.bytes, "Armed Elegance Study", "CALLILATHE", app.cacheDir)
    assertTrue(verify.sfntParsedOk)
    assertTrue(verify.familyMatches)
    assertTrue(verify.capabilitiesOk)

    // 3. Portable Python fontTools handoff script
    val handoff = repo.exportHandoffScript(study)
    val scriptText = handoff.readText()
    assertTrue(scriptText.contains("from fontTools.fontBuilder import FontBuilder"))
    assertTrue(scriptText.contains("Armed Elegance Study"))

    // 4. Persistence, reopen & version restoration
    val modified = study.copy(
      versionCounter = 2,
      familyName = "Armed Elegance Study Modified",
      versions = study.versions + TypeProjectVersion(
        versionNumber = 2,
        label = "v2 modified",
        metrics = study.metrics,
        glyphs = study.glyphs,
        components = study.components,
        kerningPairs = emptyList(),
        metamorphosis = MetamorphosisSpec(),
      ),
    )
    repo.upsertProject(modified)
    val roundTripCodec = TypeAtelierCodec.decodeLibrary(TypeAtelierCodec.encodeLibrary(repo.library.value)).getOrThrow()
    assertEquals(1, roundTripCodec.projects.size)

    val freshRepo = TypeAtelierRepository(app)
    val reopened = freshRepo.loadOrSeed()
    val loadedProj = reopened.projects.first()
    assertEquals("Armed Elegance Study Modified", loadedProj.familyName)
    assertEquals(2, loadedProj.versions.size)
    // Restore v1 kerning pairs cleanly
    val v1Snap = loadedProj.versions.first { it.versionNumber == 1 }
    assertTrue(v1Snap.kerningPairs.isNotEmpty())
  }
}
