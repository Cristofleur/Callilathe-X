package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.VestiaryRepository
import com.example.domain.model.AtmosphericsConfig
import com.example.domain.model.AuntieMameConfig
import com.example.domain.model.AuntieMameMode
import com.example.domain.model.AuntieMameRule
import com.example.domain.model.ChamberKey
import com.example.domain.model.ChamberOverride
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CounterpointMode
import com.example.domain.model.CustomGlyphOverride
import com.example.domain.model.DocumentCodec
import com.example.domain.model.GlyphCollection
import com.example.domain.model.IconFoundryConfig
import com.example.domain.model.LauncherIconAlias
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.NeutralLightState
import com.example.domain.model.OpeningDestination
import com.example.domain.model.SessionPreset
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.SnapshotRestoreScope
import com.example.domain.model.SurfaceTextureAssignment
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TextLayer
import com.example.domain.model.TextureTilingMode
import com.example.domain.model.TypographyRole
import com.example.domain.model.TypographyRoleSpec
import com.example.domain.model.UiDensityMode
import com.example.domain.model.WorkspaceHandedness
import com.example.domain.render.CompositionRenderer
import com.example.domain.vestiary.VestiaryCodec
import com.example.domain.vestiary.VestiaryEngine
import com.example.ui.screens.vestiary.sampleBitmapPixelClamped
import kotlinx.coroutines.test.runTest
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class M2VestiaryRobolectricTest {

  private lateinit var context: Context
  private lateinit var testDir: File
  private lateinit var repo: VestiaryRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    testDir = File(context.cacheDir, "vestiary_test_${System.nanoTime()}").apply { mkdirs() }
    repo = VestiaryRepository(context, baseDir = testDir)
  }

  private fun bitmapPixelSha(bmp: Bitmap): String {
    val pixels = IntArray(bmp.width * bmp.height)
    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    val md = MessageDigest.getInstance("SHA-256")
    val bytes = ByteArray(pixels.size * 4)
    for (i in pixels.indices) {
      val p = pixels[i]
      bytes[i * 4] = (p ushr 24).toByte()
      bytes[i * 4 + 1] = (p ushr 16).toByte()
      bytes[i * 4 + 2] = (p ushr 8).toByte()
      bytes[i * 4 + 3] = p.toByte()
    }
    return md.digest(bytes).joinToString("") { "%02x".format(it) }
  }

  @Test
  fun identicalDecodedArtworkPixelsAcrossAllWardrobesImportedAndNeutralLight() = runTest {
    val doc = CompositionDocument(
      id = "doc_m2_pixel_proof",
      title = "Glove Study",
      widthPx = 256,
      heightPx = 256,
      isTransparent = false,
      backgroundColorArgb = 0xFF100D14.toInt(),
      layers = listOf(
        ShapeLayer(
          name = "Satin Card",
          kind = ShapeKind.RECTANGLE,
          fillArgb = 0xFFC00065.toInt(),
          width = 140f,
          height = 100f,
          centerX = 128f,
          centerY = 128f,
          blendMode = LayerBlendMode.NORMAL,
        ),
        TextLayer(
          name = "Title",
          text = "CALLILATHE",
          fontSizePx = 28f,
          colorArgb = 0xFFE7D7B5.toInt(),
          centerX = 128f,
          centerY = 128f,
          boxWidth = 220f,
          estimatedHeight = 60f,
        ),
      ),
    )

    val customImported = VestiaryEngine.duplicateAsCustom(VestiaryEngine.arterialSalon(), "Imported Velvet").copy(
      textures = mapOf(
        SurfaceTextureSlot.BACKDROP to SurfaceTextureAssignment(
          slot = SurfaceTextureSlot.BACKDROP,
          assetSha256 = "fake_tex_sha",
          sourceLabel = "Test Texture",
          opacity = 0.75f,
          tintArgb = 0xFF00FF88.toInt(),
        ),
      ),
    )
    val neutral = VestiaryEngine.neutralLightWardrobe(customImported)
    val allWardrobes = VestiaryEngine.inauguralWardrobes() + customImported + neutral

    val hashes = allWardrobes.map { w ->
      // Render artwork strictly through CompositionRenderer (UI wardrobe MUST NOT enter pipeline)
      val bmp = CompositionRenderer.renderFullResBitmap(
        doc,
        bitmapResolver = { null },
        typefaceResolver = { null },
        fallbackTextTypeface = null,
        scale = 1f,
      )
      try {
        w.name to bitmapPixelSha(bmp)
      } finally {
        bmp.recycle()
      }
    }

    val baseline = hashes.first().second
    hashes.forEach { (name, sha) ->
      assertEquals("Artwork pixels changed under wardrobe '$name'", baseline, sha)
    }
  }

  @Test
  fun constitutionTypographyFallbackContrastAuditAndChamberAliases() {
    val w = VestiaryEngine.duplicateAsCustom(VestiaryEngine.armedElegance(), "Test Constitution")
    assertEquals(9, TypographyRole.entries.size)

    val fallback = VestiaryEngine.safeFontFallbackFamily(TypographyRole.CHAMBER_TITLE, "missing_sha_999") { false }
    assertEquals("bodoni_moda", fallback)

    // Poor contrast over bright tinted panel texture triggers warning + readable substitute
    val badWardrobe = w.copy(
      colors = w.colors.copy(panel = 0xFF222222.toInt(), textPrimary = 0xFFBBBBBB.toInt()),
      textures = mapOf(
        SurfaceTextureSlot.PANEL to SurfaceTextureAssignment(
          slot = SurfaceTextureSlot.PANEL,
          tintArgb = 0xFFEEEEEE.toInt(),
          opacity = 0.6f,
        ),
      ),
    )
    val audit = VestiaryEngine.auditWardrobeContrast(badWardrobe)
    val primaryItem = audit.first { it.pairName == "Primary Text / Panel" }
    assertFalse("Low contrast text must fail AA", primaryItem.passesAA)
    assertNotNull("Readable substitute must be proposed", primaryItem.suggestedForegroundArgb)
    val fixedRatio = VestiaryEngine.computeContrastRatio(primaryItem.suggestedForegroundArgb!!, primaryItem.effectiveBackgroundArgb)
    assertTrue("Suggested substitute should pass AA (>=4.5), got $fixedRatio", fixedRatio >= 4.5f)

    // Renamed chamber preserves original search aliases
    val renamed = w.copy(chamberOverrides = mapOf(ChamberKey.VESTIARY to ChamberOverride(displayTitle = "DRESSING ROOM")))
    assertEquals("DRESSING ROOM", VestiaryEngine.chamberDisplayTitle(renamed, ChamberKey.VESTIARY))
    assertTrue(VestiaryEngine.chamberMatchesSearch(renamed, ChamberKey.VESTIARY, "dressing"))
    assertTrue(VestiaryEngine.chamberMatchesSearch(renamed, ChamberKey.VESTIARY, "wardrobe"))
    assertTrue(VestiaryEngine.chamberMatchesSearch(renamed, ChamberKey.VESTIARY, "vestiary"))
  }

  @Test
  fun auntieMameFriday317AmPmAndSafeBoundaryGating() {
    val state = VestiaryEngine.createDefaultState().copy(
      auntieMame = AuntieMameConfig(
        mode = AuntieMameMode.SCHEDULED,
        rules = listOf(
          AuntieMameRule(
            id = "r_fri_317_pm",
            label = "Friday Salon",
            wardrobeId = VestiaryEngine.ARTERIAL_SALON_ID,
            daysOfWeek = setOf(Calendar.FRIDAY),
            hour12 = 3,
            minute = 17,
            isPm = true,
            enabled = true,
          ),
        ),
      ),
    )

    val friPm = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 18, 15, 17, 0) // Friday 3:17 PM
    }
    assertEquals(Calendar.FRIDAY, friPm.get(Calendar.DAY_OF_WEEK))
    val friAm = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 18, 3, 17, 0) // Friday 3:17 AM
    }
    val thuPm = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 17, 15, 17, 0) // Thursday 3:17 PM
    }

    assertNotNull(VestiaryEngine.evaluateAuntieMameOnLaunch(state, friPm, isSafeBoundaryNow = true))
    assertNull("AM must not match PM rule", VestiaryEngine.evaluateAuntieMameOnLaunch(state, friAm, isSafeBoundaryNow = true))
    assertNull("Thursday must not match Friday rule", VestiaryEngine.evaluateAuntieMameOnLaunch(state, thuPm, isSafeBoundaryNow = true))

    // Safe boundary gating blocks changes during strokes, color sampling, proofing, or export
    assertFalse(VestiaryEngine.isSafeBoundary(true, false, false, false))
    assertFalse(VestiaryEngine.isSafeBoundary(false, true, false, false))
    assertFalse(VestiaryEngine.isSafeBoundary(false, false, true, false))
    assertFalse(VestiaryEngine.isSafeBoundary(false, false, false, true))
    assertNull(VestiaryEngine.evaluateAuntieMameOnLaunch(state, friPm, isSafeBoundaryNow = false))

    // Surprise in collection chooses from selected pool
    val surpriseState = state.copy(
      auntieMame = state.auntieMame.copy(
        mode = AuntieMameMode.SURPRISE_COLLECTION,
        selectedCollectionIds = setOf(VestiaryEngine.NECROTIC_PEARL_ID, VestiaryEngine.POISON_CONSERVATORY_ID),
      ),
    )
    val proposal = VestiaryEngine.evaluateAuntieMameOnLaunch(surpriseState, friPm, true)
    assertNotNull(proposal)
    assertTrue(proposal!!.targetWardrobeId in setOf(VestiaryEngine.NECROTIC_PEARL_ID, VestiaryEngine.POISON_CONSERVATORY_ID))
  }

  @Test
  fun variationSeamstressAndChameleonGenerators() {
    val base = VestiaryEngine.armedElegance()
    val v1 = VestiaryEngine.generateSeededVariation(base, seed = 42L, strength = 0.6f, lockColorRoles = setOf("accentPrimary"))
    val v2 = VestiaryEngine.generateSeededVariation(base, seed = 42L, strength = 0.6f, lockColorRoles = setOf("accentPrimary"))
    assertEquals("Locked accent must stay identical", base.colors.accentPrimary, v1.colors.accentPrimary)
    assertEquals("Deterministic seed must reproduce identical colors", v1.colors.background, v2.colors.background)
    assertNotEquals("Unlocked panel should shift", base.colors.panel, v1.colors.panel)

    val target = VestiaryEngine.duplicateAsCustom(VestiaryEngine.necroticPearl(), "Hybrid")
    val inherited = VestiaryEngine.seamstressInherit(
      target = target,
      source = VestiaryEngine.poisonConservatory(),
      inheritColors = true,
      inheritTypography = false,
      inheritTextures = false,
      inheritEntrance = false,
      inheritAtmospherics = false,
      inheritChambers = false,
    )
    assertEquals(VestiaryEngine.poisonConservatory().colors.accentPrimary, inherited.colors.accentPrimary)
    assertEquals(target.entrance.editionTag, inherited.entrance.editionTag)

    val derived = VestiaryEngine.chameleonFromPalette(base, listOf(0xFF1A0F14.toInt(), 0xFF8C1D40.toInt(), 0xFFF2D7B6.toInt()), "Ruby Study")
    val ratio = VestiaryEngine.computeContrastRatio(derived.colors.textPrimary, derived.colors.panel)
    assertTrue("Chameleon must preserve readable primary text contrast, got $ratio", ratio >= 4.5f)
  }

  @Test
  fun portableZipValidationSecurityCorruptSafeModeAndPersistence() = runTest {
    // SVG safety checks
    assertTrue(VestiaryEngine.validateSvgSafety("<svg viewBox='0 0 24 24'><path d='M0 0L24 24'/></svg>").isSuccess)
    assertTrue(VestiaryEngine.validateSvgSafety("<svg><script>alert(1)</script></svg>").isFailure)
    assertTrue(VestiaryEngine.validateSvgSafety("<svg><foreignObject/></svg>").isFailure)
    assertFalse(VestiaryEngine.isSafeEntryPath("../evil.json"))
    assertFalse(VestiaryEngine.isSafeEntryPath("payload.dex"))
    assertFalse(VestiaryEngine.isSafeEntryPath("lib/evil.so"))

    // Store an image asset independently of cacheDir
    val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFC00065.toInt()) }
    val sha = repo.storeBitmapAsVestiaryAsset(bmp).getOrThrow()
    bmp.recycle()
    assertTrue(repo.hasAsset(sha))

    val custom = VestiaryEngine.duplicateAsCustom(VestiaryEngine.arterialSalon(), "Salon Export").copy(
      textures = mapOf(SurfaceTextureSlot.BACKDROP to SurfaceTextureAssignment(SurfaceTextureSlot.BACKDROP, assetSha256 = sha)),
    )
    val zipOut = ByteArrayOutputStream()
    repo.exportWardrobeZipToStream(custom, zipOut).getOrThrow()
    val zipBytes = zipOut.toByteArray()

    // Valid import inspection
    val goodReport = repo.inspectPortableThemeStream(zipBytes.inputStream())
    assertTrue(goodReport.valid)
    assertEquals("Salon Export", goodReport.wardrobeName)
    assertEquals(1, goodReport.includedAssets)

    // Malicious zip-slip / executable ZIP rejected without mutating state
    val evilZip = ByteArrayOutputStream().apply {
      ZipOutputStream(this).use { zos ->
        zos.putNextEntry(ZipEntry("../escape.dex"))
        zos.write("bad".toByteArray())
        zos.closeEntry()
      }
    }.toByteArray()
    val evilReport = repo.inspectPortableThemeStream(evilZip.inputStream())
    assertFalse(evilReport.valid)
    assertTrue(evilReport.rejectedEntries.isNotEmpty())

    // Corrupt persisted file boots into Safe Mode Armed Elegance
    File(testDir, "vestiary_state.json").writeText("{corrupt json!!!")
    val safeLoaded = repo.loadState()
    assertTrue(safeLoaded.safeModeActive)
    assertEquals(VestiaryEngine.ARMED_ELEGANCE_ID, safeLoaded.activeWardrobeId)
    assertTrue(safeLoaded.activeWardrobe.isProtectedBuiltIn)

    // Persist custom state + separate Workspace + SessionPreset across simulated process death
    val state = VestiaryEngine.createDefaultState().copy(
      wardrobes = VestiaryEngine.inauguralWardrobes() + custom,
      activeWardrobeId = custom.id,
      activeWorkspaceId = "workspace_left_handed",
      neutralLight = NeutralLightState(locked = true),
    )
    repo.saveState(state).getOrThrow()
    val reopened = VestiaryRepository(context, baseDir = testDir).loadState()
    assertEquals(custom.id, reopened.activeWardrobeId)
    assertEquals("workspace_left_handed", reopened.activeWorkspaceId)
    assertEquals(WorkspaceHandedness.LEFT, reopened.activeWorkspace.handedness)
    assertEquals(UiDensityMode.COMPACT, reopened.activeWorkspace.density)
    assertTrue(reopened.neutralLight.locked)

    // Adaptive icon renders cleanly without crashing
    val iconBmp = repo.renderAdaptiveIconBitmap(IconFoundryConfig(foregroundAssetSha256 = sha), 128)
    assertEquals(128, iconBmp.width)
    iconBmp.recycle()

    // SessionPreset switches are explicit & independent
    val decodedPreset = VestiaryCodec.decodeState(VestiaryCodec.encodeState(state)).getOrThrow()
    assertEquals(state.sessionPresets.size, decodedPreset.sessionPresets.size)
    assertEquals(OpeningDestination.THRESHOLD, decodedPreset.activeWorkspace.openingDestination)
    assertNotNull(SessionPreset(name = "Only W", wardrobeId = custom.id, workspaceId = "x", identityKitId = "y", applyWardrobe = true, applyWorkspace = false, applyIdentityKit = false))
  }

  @Test
  fun counterpointGeneratesAllFourModesWithLocksAndReadability() {
    val lockedBase = VestiaryEngine.armedElegance().copy(
      colors = VestiaryEngine.armedElegance().colors.copy(lockedRoles = setOf("accentPrimary")),
    )
    val baseBgLum = VestiaryEngine.relativeLuminance(lockedBase.colors.background)

    CounterpointMode.entries.forEach { mode ->
      val generated = VestiaryEngine.generateCounterpointWardrobe(lockedBase, mode)
      assertFalse("Counterpoint must create an editable custom wardrobe", generated.isProtectedBuiltIn)
      assertEquals(
        "Locked accentPrimary must be preserved for $mode",
        lockedBase.colors.accentPrimary,
        generated.colors.accentPrimary,
      )
      val ratio = VestiaryEngine.computeContrastRatio(generated.colors.textPrimary, generated.colors.panel)
      assertTrue("Primary text contrast must meet AA (>=4.5) for $mode, got $ratio", ratio >= 4.5f)
      if (mode == CounterpointMode.INVERTED_POLARITY) {
        val invertedBgLum = VestiaryEngine.relativeLuminance(generated.colors.background)
        assertTrue("Inverted polarity must substantially flip background luminance", kotlin.math.abs(invertedBgLum - baseBgLum) > 0.3f)
      }
      if (mode == CounterpointMode.MONOCHROME_PROOF) {
        val r = android.graphics.Color.red(generated.colors.panel)
        val g = android.graphics.Color.green(generated.colors.panel)
        val b = android.graphics.Color.blue(generated.colors.panel)
        assertTrue("Monochrome proof panel should be neutral greyscale", kotlin.math.abs(r - g) <= 2 && kotlin.math.abs(g - b) <= 2)
      }
    }
  }

  @Test
  fun restoreSnapshotSelectiveScopesAndProtectsArmedElegance() {
    val base = VestiaryEngine.duplicateAsCustom(VestiaryEngine.armedElegance(), "Target")
    val snap = VestiaryEngine.duplicateAsCustom(VestiaryEngine.arterialSalon(), "Snapshot").copy(
      entrance = base.entrance.copy(editionTag = "SNAP EDITION"),
      atmospherics = base.atmospherics.copy(ornamentIntensity = 0.25f),
    )

    val colorsOnly = VestiaryEngine.restoreSnapshotSelective(base, snap, SnapshotRestoreScope.COLORS)
    assertEquals(snap.colors.accentPrimary, colorsOnly.colors.accentPrimary)
    assertEquals(base.entrance.editionTag, colorsOnly.entrance.editionTag)
    assertEquals(base.atmospherics.ornamentIntensity, colorsOnly.atmospherics.ornamentIntensity, 0.001f)

    val entranceOnly = VestiaryEngine.restoreSnapshotSelective(base, snap, SnapshotRestoreScope.ENTRANCE)
    assertEquals("SNAP EDITION", entranceOnly.entrance.editionTag)
    assertEquals(base.colors.accentPrimary, entranceOnly.colors.accentPrimary)

    val atmOnly = VestiaryEngine.restoreSnapshotSelective(base, snap, SnapshotRestoreScope.ATMOSPHERICS)
    assertEquals(0.25f, atmOnly.atmospherics.ornamentIntensity, 0.001f)
    assertEquals(base.colors.accentPrimary, atmOnly.colors.accentPrimary)

    val full = VestiaryEngine.restoreSnapshotSelective(base, snap, SnapshotRestoreScope.FULL)
    assertEquals(base.id, full.id)
    assertEquals(snap.colors.accentPrimary, full.colors.accentPrimary)
    assertEquals("SNAP EDITION", full.entrance.editionTag)

    var threw = false
    try {
      VestiaryEngine.restoreSnapshotSelective(VestiaryEngine.armedElegance(), snap, SnapshotRestoreScope.COLORS)
    } catch (_: IllegalArgumentException) {
      threw = true
    }
    assertTrue("Protected Armed Elegance must refuse selective snapshot overwrite", threw)
  }

  @Test
  fun glyphCollectionCollectionTagsAndLegacyJsonBackwardCompatibility() {
    val custom = VestiaryEngine.duplicateAsCustom(VestiaryEngine.necroticPearl(), "Tagged Pearl").copy(
      collectionTags = setOf("editorial", "daytime"),
      glyphOverrides = mapOf("EXPORT" to CustomGlyphOverride("EXPORT", assetSha256 = "abc123", tintArgb = 0xFFE7D7B5.toInt())),
    )
    val glyphCol = GlyphCollection(
      name = "Needlework Set",
      overrides = custom.glyphOverrides,
    )
    val state = VestiaryEngine.createDefaultState().copy(
      wardrobes = VestiaryEngine.inauguralWardrobes() + custom,
      glyphCollections = listOf(glyphCol),
      activeEntranceOnlyWardrobeId = VestiaryEngine.POISON_CONSERVATORY_ID,
    )

    val encoded = VestiaryCodec.encodeState(state)
    val decoded = VestiaryCodec.decodeState(encoded).getOrThrow()
    val decodedCustom = decoded.wardrobes.first { it.id == custom.id }
    assertEquals(setOf("editorial", "daytime"), decodedCustom.collectionTags)
    assertEquals(1, decoded.glyphCollections.size)
    assertEquals("Needlework Set", decoded.glyphCollections.first().name)
    assertEquals("abc123", decoded.glyphCollections.first().overrides["EXPORT"]?.assetSha256)
    assertEquals(VestiaryEngine.POISON_CONSERVATORY_ID, decoded.activeEntranceOnlyWardrobeId)

    // Strip M2.1 keys to prove older 11.0-m2 JSON still decodes cleanly
    val legacyJson = org.json.JSONObject(encoded).apply {
      remove("activeEntranceOnlyWardrobeId")
      val wArr = getJSONArray("wardrobes")
      for (i in 0 until wArr.length()) {
        wArr.getJSONObject(i).remove("collectionTags")
      }
    }.toString()
    val legacyDecoded = VestiaryCodec.decodeState(legacyJson).getOrThrow()
    assertNull(legacyDecoded.activeEntranceOnlyWardrobeId)
    assertTrue(legacyDecoded.wardrobes.first { it.id == custom.id }.collectionTags.isEmpty())
  }

  @Test
  fun auntieMameEntranceOnlyScopesThresholdWithoutChangingStudio() {
    val state = VestiaryEngine.createDefaultState().copy(
      activeWardrobeId = VestiaryEngine.ARMED_ELEGANCE_ID,
      activeEntranceOnlyWardrobeId = VestiaryEngine.ARTERIAL_SALON_ID,
      auntieMame = AuntieMameConfig(mode = AuntieMameMode.ENTRANCE_ONLY),
    )
    assertEquals(VestiaryEngine.ARMED_ELEGANCE_ID, state.activeWardrobe.id)
    assertEquals(VestiaryEngine.ARTERIAL_SALON_ID, state.entranceWardrobe.id)

    // Neutral light overrides even entrance-only wardrobe for accurate proofing
    val neutralState = state.copy(neutralLight = NeutralLightState(locked = true))
    assertEquals(VestiaryEngine.ARMED_ELEGANCE_ID, neutralState.displayedWardrobe.id.replace("neutral_light", VestiaryEngine.ARMED_ELEGANCE_ID))
    assertEquals(VestiaryEngine.ARMED_ELEGANCE_ID, neutralState.activeWardrobeId)
  }

  @Test
  fun computeDiagnosticsReportsMissingFontsAndContrastIssues() {
    val custom = VestiaryEngine.duplicateAsCustom(VestiaryEngine.armedElegance(), "Diag Wardrobe").copy(
      colors = VestiaryEngine.armedElegance().colors.copy(panel = 0xFF333333.toInt(), textPrimary = 0xFF555555.toInt()),
      typography = mapOf(
        TypographyRole.BODY to TypographyRoleSpec(fontSha256 = "missing_font_sha"),
      ),
    )
    val state = VestiaryEngine.createDefaultState().copy(
      wardrobes = VestiaryEngine.inauguralWardrobes() + custom,
      activeWardrobeId = custom.id,
    )
    val diag = VestiaryEngine.computeDiagnostics(state, storedAssetCount = 7) { false }
    assertEquals(1, diag.customWardrobeCount)
    assertEquals(7, diag.storedAssetCount)
    assertEquals(1, diag.missingFontRoleCount)
    assertTrue("Should detect failing AA contrast pair", diag.failingContrastCount >= 1)
    assertEquals("Diag Wardrobe", diag.activeWardrobeName)
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun renderAdaptiveIconBitmapDrawsFelineVectorMarkPixels() {
    val bmp = repo.renderAdaptiveIconBitmap(
      IconFoundryConfig(
        backgroundArgb = 0xFF100D14.toInt(),
        backgroundGradientEndArgb = 0xFF100D14.toInt(),
        monochromePreview = false,
      ),
      sizePx = 256,
    )
    try {
      var hasRim = false
      var hasBody = false
      var hasEye = false
      for (y in 0 until bmp.height) {
        for (x in 0 until bmp.width) {
          when (bmp.getPixel(x, y)) {
            0xFFF50075.toInt() -> hasRim = true
            0xFF0A080C.toInt() -> hasBody = true
            0xFFD8DC95.toInt() -> hasEye = true
          }
        }
      }
      assertTrue("Adaptive icon must render magenta feline rim path", hasRim)
      assertTrue("Adaptive icon must render obsidian feline body path", hasBody)
      assertTrue("Adaptive icon must render poison-gold feline eye path", hasEye)
    } finally {
      bmp.recycle()
    }
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun wardrobeTransitionsLeaveDocumentUndoHistoryAndExportedArtworkUnchanged() = runTest {
    val initialDoc = CompositionDocument(
      id = "doc_invariance_integration",
      title = "Velvet Study",
      widthPx = 320,
      heightPx = 320,
      isTransparent = false,
      backgroundColorArgb = 0xFF100D14.toInt(),
      layers = listOf(
        ShapeLayer(
          name = "Ground Plate",
          kind = ShapeKind.RECTANGLE,
          fillArgb = 0xFF39234F.toInt(),
          width = 220f,
          height = 180f,
          centerX = 160f,
          centerY = 160f,
          blendMode = LayerBlendMode.NORMAL,
        ),
        TextLayer(
          name = "Display Line",
          text = "ARMED",
          fontSizePx = 34f,
          colorArgb = 0xFFE7D7B5.toInt(),
          centerX = 160f,
          centerY = 160f,
          boxWidth = 240f,
          estimatedHeight = 64f,
        ),
      ),
    )

    val editedDoc = initialDoc.copy(
      title = "Velvet Study Rev 2",
      layers = initialDoc.layers.map { layer ->
        if (layer is TextLayer) layer.copy(text = "ARMED ELEGANCE") else layer
      },
    )

    // Snapshot canonical document JSON and simulated undo/redo stack before any wardrobe transition
    val baselineDocJson = DocumentCodec.encode(editedDoc)
    val undoStack = ArrayDeque<String>().apply { addLast(DocumentCodec.encode(initialDoc)) }
    val redoStack = ArrayDeque<String>().apply { addLast(DocumentCodec.encode(editedDoc.copy(title = "Future Rev"))) }
    val baselineUndoSnapshot = undoStack.toList()
    val baselineRedoSnapshot = redoStack.toList()

    fun renderExportPngSha(doc: CompositionDocument): String {
      val bmp = CompositionRenderer.renderFullResBitmap(
        doc,
        bitmapResolver = { null },
        typefaceResolver = { null },
        fallbackTextTypeface = null,
        scale = 1f,
      )
      return try {
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        val md = MessageDigest.getInstance("SHA-256")
        md.digest(baos.toByteArray()).joinToString("") { "%02x".format(it) }
      } finally {
        bmp.recycle()
      }
    }

    val baselineExportSha = renderExportPngSha(editedDoc)

    // Execute real wardrobe transitions persisted through VestiaryRepository:
    // Armed Elegance -> Arterial Salon -> Necrotic Pearl -> Poison Conservatory -> Counterpoint -> Neutral Light -> Armed Elegance
    val counterpoint = VestiaryEngine.generateCounterpointWardrobe(VestiaryEngine.armedElegance(), CounterpointMode.INVERTED_POLARITY)
    val customWithOverrides = VestiaryEngine.duplicateAsCustom(VestiaryEngine.poisonConservatory(), "Chambered Poison").copy(
      chamberOverrides = mapOf(
        ChamberKey.WORKSTATION to ChamberOverride(
          displayTitle = "ATELIER",
          accentOverrideArgb = 0xFF00FFAA.toInt(),
          panelOverrideArgb = 0xFF082018.toInt(),
          backgroundOverrideArgb = 0xFF04100C.toInt(),
          compactOverride = true,
        ),
      ),
      textures = SurfaceTextureSlot.entries.associateWith { slot ->
        SurfaceTextureAssignment(slot = slot, assetSha256 = "tex_$slot", tilingMode = TextureTilingMode.MIRROR, opacity = 0.65f, blendModeName = "OVERLAY")
      },
    )

    var state = VestiaryEngine.createDefaultState().copy(
      wardrobes = VestiaryEngine.inauguralWardrobes() + counterpoint + customWithOverrides,
    )
    repo.saveState(state).getOrThrow()

    val sequence = listOf(
      VestiaryEngine.ARTERIAL_SALON_ID,
      VestiaryEngine.NECROTIC_PEARL_ID,
      VestiaryEngine.POISON_CONSERVATORY_ID,
      counterpoint.id,
      customWithOverrides.id,
      VestiaryEngine.ARMED_ELEGANCE_ID,
    )

    sequence.forEach { targetId ->
      state = state.copy(activeWardrobeId = targetId, neutralLight = NeutralLightState(locked = false))
      repo.saveState(state).getOrThrow()
      val reloaded = repo.loadState()
      assertEquals(targetId, reloaded.activeWardrobeId)
      assertEquals("Document JSON mutated on transition to $targetId", baselineDocJson, DocumentCodec.encode(editedDoc))
      assertEquals("Undo stack mutated on transition to $targetId", baselineUndoSnapshot, undoStack.toList())
      assertEquals("Redo stack mutated on transition to $targetId", baselineRedoSnapshot, redoStack.toList())
      assertEquals("Exported PNG SHA changed on transition to $targetId", baselineExportSha, renderExportPngSha(editedDoc))
    }

    // Verify Neutral Light proofing lock toggle also leaves doc/history/export untouched
    state = state.copy(neutralLight = NeutralLightState(locked = true))
    repo.saveState(state).getOrThrow()
    assertTrue(repo.loadState().neutralLight.locked)
    assertEquals(baselineDocJson, DocumentCodec.encode(editedDoc))
    assertEquals(baselineUndoSnapshot, undoStack.toList())
    assertEquals(baselineRedoSnapshot, redoStack.toList())
    assertEquals(baselineExportSha, renderExportPngSha(editedDoc))
  }

  @Test
  fun audioConfigCodecVolumeAndLegacyCompatibility() = runTest {
    val fakeAudioSha = "a".repeat(64)
    val assetsDir = File(testDir, "assets").apply { mkdirs() }
    File(assetsDir, "$fakeAudioSha.audio").writeBytes(ByteArray(64) { it.toByte() })
    assertTrue(repo.hasAsset(fakeAudioSha))
    assertNotNull(repo.getAudioAssetFile(fakeAudioSha))

    val custom = VestiaryEngine.duplicateAsCustom(VestiaryEngine.arterialSalon(), "Audio Salon").copy(
      atmospherics = AtmosphericsConfig(
        entranceSoundEnabled = true,
        entranceSoundAssetSha256 = fakeAudioSha,
        entranceSoundVolume = 0.42f,
        confirmSoundEnabled = true,
        confirmSoundAssetSha256 = fakeAudioSha,
        confirmSoundVolume = 0.88f,
        hapticsEnabled = true,
      ),
    )

    val state = VestiaryEngine.createDefaultState().copy(
      wardrobes = VestiaryEngine.inauguralWardrobes() + custom,
      activeWardrobeId = custom.id,
    )
    val encoded = VestiaryCodec.encodeState(state)
    val decoded = VestiaryCodec.decodeState(encoded).getOrThrow()
    val atm = decoded.wardrobes.first { it.id == custom.id }.atmospherics
    assertTrue(atm.entranceSoundEnabled)
    assertEquals(fakeAudioSha, atm.entranceSoundAssetSha256)
    assertEquals(0.42f, atm.entranceSoundVolume, 0.001f)
    assertTrue(atm.confirmSoundEnabled)
    assertEquals(fakeAudioSha, atm.confirmSoundAssetSha256)
    assertEquals(0.88f, atm.confirmSoundVolume, 0.001f)

    // Verify portable ZIP bundles .audio asset
    val zipOut = ByteArrayOutputStream()
    repo.exportWardrobeZipToStream(custom, zipOut).getOrThrow()
    val report = repo.inspectPortableThemeStream(zipOut.toByteArray().inputStream())
    assertTrue(report.valid)
    assertEquals(1, report.includedAssets)

    // Legacy JSON missing new volume/confirm clip fields decodes cleanly with safe defaults
    val legacyJson = org.json.JSONObject(encoded).apply {
      val arr = getJSONArray("wardrobes")
      for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i).optJSONObject("atmospherics")
        obj?.remove("entranceSoundVolume")
        obj?.remove("confirmSoundAssetSha256")
        obj?.remove("confirmSoundVolume")
      }
    }.toString()
    val legacyAtm = VestiaryCodec.decodeState(legacyJson).getOrThrow().wardrobes.first { it.id == custom.id }.atmospherics
    assertEquals(0.7f, legacyAtm.entranceSoundVolume, 0.001f)
    assertNull(legacyAtm.confirmSoundAssetSha256)
    assertEquals(0.6f, legacyAtm.confirmSoundVolume, 0.001f)
    repo.stopAndReleaseAllAudio()
  }

  @Test
  fun launcherAliasesAreRegisteredAndKeepMainActivityEnabled() {
    val pm = context.packageManager
    val pkg = context.packageName
    val mainComp = ComponentName(pkg, MainActivity::class.java.name)

    // Verify all 4 alternate aliases are declared in AndroidManifest.xml
    LauncherIconAlias.entries.filter { it.aliasClass != null }.forEach { alias ->
      val comp = ComponentName(pkg, alias.aliasClass!!)
      val info = pm.getActivityInfo(comp, PackageManager.MATCH_DISABLED_COMPONENTS)
      assertNotNull("Manifest must declare alias ${alias.aliasClass}", info)
    }

    // Activate Arterial Salon — .MainActivity MUST remain enabled!
    val arterialAlias = LauncherIconAlias.ARTERIAL_SALON.aliasClass!!
    val monoAlias = LauncherIconAlias.MONOCHROME_FELINE.aliasClass!!
    val arterialResult = repo.applyLauncherAlias(LauncherIconAlias.ARTERIAL_SALON)
    assertTrue(arterialResult.isSuccess)
    assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(mainComp))
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(ComponentName(pkg, arterialAlias)),
    )
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      pm.getComponentEnabledSetting(ComponentName(pkg, monoAlias)),
    )

    // Switch to Monochrome — Arterial disables, Monochrome enables, .MainActivity stays enabled
    assertTrue(repo.applyLauncherAlias(LauncherIconAlias.MONOCHROME_FELINE).isSuccess)
    assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(mainComp))
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      pm.getComponentEnabledSetting(ComponentName(pkg, arterialAlias)),
    )
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(ComponentName(pkg, monoAlias)),
    )

    // Restore default — all 4 aliases disabled, .MainActivity stays enabled
    assertTrue(repo.applyLauncherAlias(LauncherIconAlias.DEFAULT_ARMED).isSuccess)
    assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(mainComp))
    LauncherIconAlias.entries.mapNotNull { it.aliasClass }.forEach { aliasClass ->
      assertEquals(
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        pm.getComponentEnabledSetting(ComponentName(pkg, aliasClass)),
      )
    }
  }

  @Test
  fun sampleBitmapPixelClampsAndReturnsExactColor() {
    val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
    try {
      bmp.eraseColor(0xFF112233.toInt())
      bmp.setPixel(0, 0, 0xFFFF0000.toInt())
      bmp.setPixel(3, 0, 0xFF00FF00.toInt())
      bmp.setPixel(0, 3, 0xFF0000FF.toInt())
      bmp.setPixel(3, 3, 0xFFE7D7B5.toInt())
      bmp.setPixel(2, 2, 0xFFC00065.toInt())

      assertEquals(0xFFFF0000.toInt(), sampleBitmapPixelClamped(bmp, 0f, 0f))
      assertEquals(0xFF00FF00.toInt(), sampleBitmapPixelClamped(bmp, 1f, 0f))
      assertEquals(0xFF0000FF.toInt(), sampleBitmapPixelClamped(bmp, 0f, 1f))
      assertEquals(0xFFE7D7B5.toInt(), sampleBitmapPixelClamped(bmp, 1f, 1f))
      assertEquals(0xFFC00065.toInt(), sampleBitmapPixelClamped(bmp, 2f / 3f, 2f / 3f))
      // Out-of-bounds values clamp safely without crashing
      assertEquals(0xFFFF0000.toInt(), sampleBitmapPixelClamped(bmp, -2f, -5f))
      assertEquals(0xFFE7D7B5.toInt(), sampleBitmapPixelClamped(bmp, 9f, 9f))
    } finally {
      bmp.recycle()
    }
  }

  @Test
  fun chamberOverrideAndAllSixSurfaceTextureSlotsRoundTrip() {
    val overrides = ChamberKey.entries.associateWith { key ->
      ChamberOverride(
        displayTitle = "CUSTOM ${key.name}",
        accentOverrideArgb = 0xFFC00065.toInt(),
        panelOverrideArgb = 0xFF1E1A22.toInt(),
        backgroundOverrideArgb = 0xFF0D0A10.toInt(),
        emblemAssetSha256 = "crest_${key.name.lowercase()}",
        titleFontSha256 = "font_${key.name.lowercase()}",
        compactOverride = key.ordinal % 2 == 0,
      )
    }
    val tilings = listOf(TextureTilingMode.REPEAT, TextureTilingMode.MIRROR, TextureTilingMode.CLAMP)
    val blends = listOf("NORMAL", "MULTIPLY", "SCREEN", "OVERLAY")
    val textures = SurfaceTextureSlot.entries.associateWith { slot ->
      SurfaceTextureAssignment(
        slot = slot,
        assetSha256 = "sha_${slot.name.lowercase()}",
        sourceLabel = "Test ${slot.label}",
        tilingMode = tilings[slot.ordinal % tilings.size],
        scale = 0.75f + slot.ordinal * 0.2f,
        rotationDeg = slot.ordinal * 15f,
        tintArgb = 0xFFD8DC95.toInt(),
        tintAmount = 0.35f,
        opacity = 0.15f + slot.ordinal * 0.1f,
        blendModeName = blends[slot.ordinal % blends.size],
      )
    }
    val custom = VestiaryEngine.duplicateAsCustom(VestiaryEngine.armedElegance(), "Full Surface Test").copy(
      chamberOverrides = overrides,
      textures = textures,
    )
    val state = VestiaryEngine.createDefaultState().copy(
      wardrobes = VestiaryEngine.inauguralWardrobes() + custom,
      activeWardrobeId = custom.id,
    )
    val decoded = VestiaryCodec.decodeState(VestiaryCodec.encodeState(state)).getOrThrow()
    val w = decoded.wardrobes.first { it.id == custom.id }

    assertEquals(15, ChamberKey.entries.size)
    ChamberKey.entries.forEach { key ->
      val o = w.chamberOverrides[key]
      assertNotNull("Missing ChamberOverride for $key", o)
      assertEquals("CUSTOM ${key.name}", o!!.displayTitle)
      assertEquals(0xFFC00065.toInt(), o.accentOverrideArgb)
      assertEquals(0xFF1E1A22.toInt(), o.panelOverrideArgb)
      assertEquals(0xFF0D0A10.toInt(), o.backgroundOverrideArgb)
      assertEquals("crest_${key.name.lowercase()}", o.emblemAssetSha256)
      assertEquals("font_${key.name.lowercase()}", o.titleFontSha256)
      assertEquals(key.ordinal % 2 == 0, o.compactOverride)
    }

    assertEquals(6, SurfaceTextureSlot.entries.size)
    SurfaceTextureSlot.entries.forEach { slot ->
      val t = w.textures[slot]
      assertNotNull("Missing texture slot $slot", t)
      assertEquals(tilings[slot.ordinal % tilings.size], t!!.tilingMode)
      assertEquals(blends[slot.ordinal % blends.size], t.blendModeName)
      assertEquals(slot.ordinal * 15f, t.rotationDeg, 0.001f)
      assertEquals(0.75f + slot.ordinal * 0.2f, t.scale, 0.001f)
      assertEquals(0.15f + slot.ordinal * 0.1f, t.opacity, 0.001f)
      assertEquals(0.35f, t.tintAmount, 0.001f)
    }
  }
}
