package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.data.repository.LibraryRepository
import com.example.domain.dsp.ChromaticCompositionTools
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.dsp.HarmonyType
import com.example.domain.model.ChromaticVariationKind
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.GradientDirection
import com.example.domain.model.GradientStop
import com.example.domain.model.ImageLayer
import com.example.domain.model.NamedPalette
import com.example.domain.model.PaletteGradientSpec
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhaseE01ChromaticCompositionTest {

  @Test
  fun `v2 to v3 migration preserves 3867 fonts projects and existing palettes with defaults`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = File(context.cacheDir, "migration_v2_v3_${System.nanoTime()}.db")
    if (dbFile.exists()) dbFile.delete()

    val doc = CompositionDocument(id = "e01_doc", title = "Nocturne Study", widthPx = 3000, heightPx = 3000)
    val docJson = DocumentCodec.encode(doc)

    val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    try {
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS projects (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, widthPx INTEGER NOT NULL, heightPx INTEGER NOT NULL, backgroundColorArgb INTEGER NOT NULL, isTransparent INTEGER NOT NULL, status TEXT NOT NULL, documentJson TEXT NOT NULL, thumbnailPath TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS assets (sha256 TEXT NOT NULL PRIMARY KEY, originalName TEXT NOT NULL, mimeType TEXT NOT NULL, widthPx INTEGER NOT NULL, heightPx INTEGER NOT NULL, filePath TEXT NOT NULL, importedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS fonts (sha256 TEXT NOT NULL PRIMARY KEY, familyName TEXT NOT NULL, styleName TEXT NOT NULL, fileName TEXT NOT NULL, filePath TEXT NOT NULL, isFavorite INTEGER NOT NULL, lastUsedAt INTEGER NOT NULL, importedAt INTEGER NOT NULL, collectionsJson TEXT NOT NULL DEFAULT '[]')",
      )
      rawDb.execSQL("CREATE INDEX IF NOT EXISTS idx_fonts_family ON fonts(familyName)")
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS undo_entries (rowId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectId TEXT NOT NULL, sequenceIndex INTEGER NOT NULL, isRedoBranch INTEGER NOT NULL, label TEXT NOT NULL, documentJson TEXT NOT NULL, createdAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS palettes (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, colorsJson TEXT NOT NULL, isBuiltIn INTEGER NOT NULL, updatedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS recipes (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL, payloadJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS vault_assets (id TEXT NOT NULL PRIMARY KEY, assetSha256 TEXT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL, collectionName TEXT NOT NULL, tagsCsv TEXT NOT NULL, isFavorite INTEGER NOT NULL, isProcedural INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL("CREATE INDEX IF NOT EXISTS idx_vault_category ON vault_assets(category)")
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS brand_kits (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, fontSha256 TEXT, fontDisplayName TEXT NOT NULL, colorsJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS effect_stacks (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, payloadJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS books (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, activePageIndex INTEGER NOT NULL, masterDocumentJson TEXT, pagesJson TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS checkpoints (id TEXT NOT NULL PRIMARY KEY, projectId TEXT, label TEXT NOT NULL, payloadJson TEXT NOT NULL, sha256 TEXT NOT NULL, createdAt INTEGER NOT NULL)",
      )

      rawDb.execSQL(
        "INSERT INTO projects VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        arrayOf<Any?>("e01_doc", "Nocturne Study", 3000, 3000, 0xFF100D14.toInt(), 1, "FINISHED", docJson, null, 100L, 200L),
      )
      rawDb.execSQL(
        "INSERT INTO palettes VALUES (?, ?, ?, ?, ?)",
        arrayOf<Any?>("pal_legacy", "Legacy Velvet", "[${0xFF100D14.toInt()},${0xFFC00065.toInt()}]", 0, 123L),
      )
      rawDb.beginTransaction()
      try {
        for (i in 0 until 3867) {
          rawDb.execSQL(
            "INSERT INTO fonts VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>("sha_e01_$i", "Foundry $i", "Regular", "f_$i.ttf", "/fonts/f_$i.ttf", 0, 10L, 20L, "[]"),
          )
        }
        rawDb.setTransactionSuccessful()
      } finally {
        rawDb.endTransaction()
      }
      rawDb.version = 2
    } finally {
      rawDb.close()
    }

    val roomDb =
      Room.databaseBuilder(context, CallilatheDatabase::class.java, dbFile.absolutePath)
        .addMigrations(CallilatheDatabase.MIGRATION_1_2, CallilatheDatabase.MIGRATION_2_3, CallilatheDatabase.MIGRATION_3_4)
        .allowMainThreadQueries()
        .build()
    try {
      assertEquals(3867, roomDb.fontDao().getAllFontsOnce().size)
      assertEquals("Nocturne Study", roomDb.projectDao().getAllProjectsOnce().first().title)
      val pal = roomDb.libraryDao().getAllPalettesOnce().first { it.id == "pal_legacy" }
      assertEquals("Legacy Velvet", pal.name)
      assertEquals("Atelier", pal.collectionName)
      assertEquals("", pal.tagsCsv)
      assertEquals(0, pal.sortOrder)
      assertEquals("[]", pal.lockedIndicesJson)
      assertEquals("[]", pal.gradientStopsJson)
      assertEquals(0f, pal.gradientAngleDeg, 0.0001f)
    } finally {
      roomDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `hsv roundtrip and hex parser handle 3 6 8 digit and invalid forms`() {
    val sample = Color.argb(200, 192, 0, 101)
    val hsv = ColorLabEngine.rgbToHsv(sample)
    val round = ColorLabEngine.hsvToArgb(hsv[0], hsv[1], hsv[2], Color.alpha(sample))
    assertEquals(Color.alpha(sample), Color.alpha(round))
    assertTrue(abs(Color.red(sample) - Color.red(round)) <= 1)
    assertTrue(abs(Color.green(sample) - Color.green(round)) <= 1)
    assertTrue(abs(Color.blue(sample) - Color.blue(round)) <= 1)

    assertEquals(0xFFFF00AA.toInt(), ColorLabEngine.parseHexColor("#F0A"))
    assertEquals(0xFFC00065.toInt(), ColorLabEngine.parseHexColor("c00065"))
    assertEquals(0x804C23E6.toInt(), ColorLabEngine.parseHexColor("#804C23E6"))
    assertNull(ColorLabEngine.parseHexColor("#12345"))
    assertNull(ColorLabEngine.parseHexColor("NOTHEX"))
    assertEquals("#C00065", ColorLabEngine.formatHex(0xFFC00065.toInt(), includeAlpha = false))
    assertEquals("#804C23E6", ColorLabEngine.formatHex(0x804C23E6.toInt(), includeAlpha = true))
  }

  @Test
  fun `all six harmony modes support adjustable counts and preserve alpha`() {
    val anchor = Color.argb(180, 192, 0, 101)
    for (type in HarmonyType.entries) {
      val list = ColorLabEngine.generateHarmony(anchor, type, count = 6)
      assertEquals("Harmony $type should produce 6 swatches", 6, list.size)
      list.forEach { assertEquals(180, Color.alpha(it)) }
      val two = ColorLabEngine.generateHarmony(anchor, type, count = 2)
      assertEquals(2, two.size)
    }
    assertEquals(2, ColorLabEngine.generateHarmony(anchor, HarmonyType.COMPLEMENTARY, count = 0).size)
    assertEquals(3, ColorLabEngine.generateHarmony(anchor, HarmonyType.SPLIT_COMPLEMENTARY, count = 0).size)
    assertEquals(3, ColorLabEngine.generateHarmony(anchor, HarmonyType.TRIADIC, count = 0).size)
    assertEquals(4, ColorLabEngine.generateHarmony(anchor, HarmonyType.TETRADIC, count = 0).size)
  }

  @Test
  fun `sampleSourceBitmapColor returns exact pixel from raw bitmap`() {
    val bmp = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
    try {
      bmp.eraseColor(Color.BLACK)
      bmp.setPixel(9, 0, Color.MAGENTA)
      bmp.setPixel(0, 9, Color.CYAN)
      assertEquals(Color.MAGENTA, ColorLabEngine.sampleSourceBitmapColor(bmp, 1f, 0f))
      assertEquals(Color.CYAN, ColorLabEngine.sampleSourceBitmapColor(bmp, 0f, 1f))
      assertEquals(Color.BLACK, ColorLabEngine.sampleSourceBitmapColor(bmp, 0.5f, 0.5f))
    } finally {
      bmp.recycle()
    }
  }

  @Test
  fun `chromatic variations shift luminance or saturation monotonically`() {
    val base = 0xFFC00065.toInt()
    val tints = ChromaticCompositionTools.generateVariations(base, ChromaticVariationKind.TINT, steps = 5)
    assertEquals(5, tints.size)
    assertTrue(ChromaticCompositionTools.relativeLuminance(tints.last()) > ChromaticCompositionTools.relativeLuminance(tints.first()))

    val shades = ChromaticCompositionTools.generateVariations(base, ChromaticVariationKind.SHADE, steps = 5)
    assertEquals(5, shades.size)
    assertTrue(ChromaticCompositionTools.relativeLuminance(shades.last()) < ChromaticCompositionTools.relativeLuminance(shades.first()))

    val sats = ChromaticCompositionTools.generateVariations(base, ChromaticVariationKind.SATURATION, steps = 5)
    assertTrue(ColorLabEngine.rgbToHsl(sats.last())[1] > ColorLabEngine.rgbToHsl(sats.first())[1])

    val tones = ChromaticCompositionTools.generateVariations(base, ChromaticVariationKind.TONE, steps = 5)
    assertTrue(ColorLabEngine.rgbToHsl(tones.last())[1] < ColorLabEngine.rgbToHsl(tones.first())[1])
  }

  @Test
  fun `gradient construction and interpolation hit stop endpoints and midpoints`() {
    val spec = ChromaticCompositionTools.buildGradientFromPalette(listOf(Color.BLACK, Color.WHITE), angleDeg = 90f)
    assertEquals(2, spec.stops.size)
    assertEquals(90f, spec.angleDeg, 0.001f)
    assertEquals(Color.BLACK, ChromaticCompositionTools.interpolateGradient(spec.stops, 0f))
    assertEquals(Color.WHITE, ChromaticCompositionTools.interpolateGradient(spec.stops, 1f))
    val mid = ChromaticCompositionTools.interpolateGradient(spec.stops, 0.5f)
    assertTrue(Color.red(mid) in 126..129)
    assertEquals(16, ChromaticCompositionTools.sampleGradient(spec, 16).size)
  }

  @Test
  fun `wcag contrast inspector reports exact ratios and handles translucency`() {
    val bw = ChromaticCompositionTools.inspectContrast(Color.BLACK, Color.WHITE)
    assertEquals(21f, bw.ratio, 0.05f)
    assertTrue(bw.aaNormal && bw.aaLarge && bw.aaaNormal && bw.aaaLarge)

    val same = ChromaticCompositionTools.inspectContrast(0xFFC00065.toInt(), 0xFFC00065.toInt())
    assertEquals(1f, same.ratio, 0.01f)
    assertFalse(same.aaNormal)
    assertFalse(same.aaLarge)

    val translucent = ChromaticCompositionTools.inspectContrast(Color.argb(64, 0, 0, 0), Color.WHITE)
    assertTrue(translucent.ratio > 1.2f && translucent.ratio < 4.5f)
  }

  @Test
  fun `colorway variant strictly preserves locked swatch indices`() {
    val colors = listOf(0xFF100D14.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt(), 0xFF4C23E6.toInt())
    val locked = setOf(0, 2)
    val variant = ChromaticCompositionTools.generateColorwayVariant(colors, locked, variantStep = 1, hueShiftDeg = 25f)
    assertEquals(colors.size, variant.size)
    assertEquals(colors[0], variant[0])
    assertEquals(colors[2], variant[2])
    assertTrue(variant[1] != colors[1] || variant[3] != colors[3])
  }

  @Test
  fun `palette json and plain hex import export roundtrip preserves metadata`() {
    val original =
      NamedPalette(
        id = "p_export",
        name = "Noir Orchid",
        colorsArgb = listOf(0xFF100D14.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt()),
        collectionName = "Runway",
        tags = listOf("editorial", "dark"),
        sortOrder = 4,
        lockedIndices = setOf(0),
        gradient =
          PaletteGradientSpec(
            stops = listOf(GradientStop(0f, 0xFF100D14.toInt()), GradientStop(1f, 0xFFC00065.toInt())),
            angleDeg = 45f,
          ),
      )

    val envelope = ChromaticCompositionTools.exportPalettesJson(listOf(original))
    val imported = ChromaticCompositionTools.importPalettesPayload(envelope).getOrThrow()
    assertEquals(1, imported.size)
    val pal = imported.first()
    assertEquals("Noir Orchid", pal.name)
    assertEquals("Runway", pal.collectionName)
    assertEquals(listOf("editorial", "dark"), pal.tags)
    assertEquals(setOf(0), pal.lockedIndices)
    assertEquals(original.colorsArgb, pal.colorsArgb)
    assertEquals(45f, pal.gradient.angleDeg, 0.01f)
    assertEquals(2, pal.gradient.stops.size)

    val hexList = ChromaticCompositionTools.exportPaletteHexList(original)
    val fromHex = ChromaticCompositionTools.importPalettesPayload(hexList, fallbackName = "Hex Drop").getOrThrow()
    assertEquals("Hex Drop", fromHex.first().name)
    assertEquals(original.colorsArgb, fromHex.first().colorsArgb)
  }

  @Test
  fun `repository palette collections reorder selective apply and gradient application work`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, CallilatheDatabase::class.java).allowMainThreadQueries().build()
    try {
      val repo = LibraryRepository(context, db)
      repo.savePalette("First", listOf(0xFF100D14.toInt(), 0xFFC00065.toInt()), collectionName = "A", tags = listOf("noir"))
      repo.savePalette("Second", listOf(0xFF4C23E6.toInt(), 0xFFE7D7B5.toInt()), collectionName = "B", tags = listOf("gold"))

      val before = repo.palettes.first()
      assertEquals(listOf("First", "Second"), before.map { it.name })
      repo.reorderPalette(before[1].id, -1)
      val after = repo.palettes.first()
      assertEquals(listOf("Second", "First"), after.map { it.name })

      val exported = repo.exportAllPalettesJson()
      val importedCount = repo.importPalettesPayload(exported).getOrThrow()
      assertEquals(2, importedCount)
      assertEquals(4, repo.palettes.first().size)

      val text = TextLayer(id = "t1", name = "Title", text = "VANITY", colorArgb = Color.WHITE, centerX = 500f, centerY = 300f)
      val shape = ShapeLayer(id = "s1", name = "Rule", kind = ShapeKind.RECTANGLE, fillArgb = Color.BLACK, centerX = 500f, centerY = 500f)
      val img = ImageLayer(id = "i1", name = "Plate", assetSha256 = "abc", sourceWidth = 100, sourceHeight = 100, centerX = 500f, centerY = 700f, baseWidth = 200f, baseHeight = 200f)
      val doc =
        CompositionDocument(
          id = "d1",
          title = "Selective",
          widthPx = 1000,
          heightPx = 1000,
          backgroundColorArgb = Color.BLACK,
          isTransparent = true,
          layers = listOf(text, shape, img),
          selectedLayerId = "s1",
        )
      val paletteColors = listOf(0xFF112233.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt())
      val selective =
        repo.applyPaletteSelective(
          doc = doc,
          colorsArgb = paletteColors,
          applyToBackground = true,
          applyToText = true,
          applyToShapes = false,
          applyToImages = false,
          respectExistingSlots = false,
        )
      assertEquals(0xFF112233.toInt(), selective.backgroundColorArgb)
      assertFalse(selective.isTransparent)
      assertEquals(0xFFC00065.toInt(), (selective.layers[0] as TextLayer).colorArgb)
      assertEquals(Color.BLACK, (selective.layers[1] as ShapeLayer).fillArgb)

      val gradSpec =
        PaletteGradientSpec(
          stops = listOf(GradientStop(0f, 0xFF100D14.toInt()), GradientStop(1f, 0xFFC00065.toInt())),
          angleDeg = 90f,
        )
      val withGrad = repo.applyGradientToSelectedLayer(doc, gradSpec)
      val gradShape = withGrad.layers[1] as ShapeLayer
      assertEquals(0xFF100D14.toInt(), gradShape.fillArgb)
      assertEquals(0xFFC00065.toInt(), gradShape.effects.secondaryColorArgb)
      assertNotNull(gradShape.effects.gradient)
      assertEquals(GradientDirection.VERTICAL, gradShape.effects.gradient)
    } finally {
      db.close()
    }
  }
}
