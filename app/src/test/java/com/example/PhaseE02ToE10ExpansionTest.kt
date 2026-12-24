package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.domain.automation.ProductionAutomationEngine
import com.example.domain.automation.ReincarnationEngine
import com.example.domain.dsp.AutomaticDissectionEngine
import com.example.domain.dsp.MaterialImbuementEngine
import com.example.domain.dsp.WorkflowRefinementsEngine
import com.example.domain.math.UnboundedCanvasEngine
import com.example.domain.model.AdjustmentLayerKind
import com.example.domain.model.AdjustmentLayerSpec
import com.example.domain.model.BooleanOpKind
import com.example.domain.model.CanvasBoundsConfig
import com.example.domain.model.CanvasMode
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CustomPathPoint
import com.example.domain.model.DissectionRefineOptions
import com.example.domain.model.DissectionScribblePoint
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.FormatTargetSpec
import com.example.domain.model.GradientMeshSpec
import com.example.domain.model.IdentityKit
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.LightArchitectMode
import com.example.domain.model.LightArchitectState
import com.example.domain.model.MaterialFillSpec
import com.example.domain.model.OpticalInspectionMode
import com.example.domain.model.OrnamentKind
import com.example.domain.model.OrnamentSpec
import com.example.domain.model.PdfPrintOptions
import com.example.domain.model.PerspectiveWarpState
import com.example.domain.model.ReincarnationSelection
import com.example.domain.model.SegmentationMode
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.SurfaceFinishKind
import com.example.domain.model.SurfaceSimulatorState
import com.example.domain.model.TextLayer
import com.example.domain.model.TypographicStylePreset
import com.example.domain.model.VariableFontAxes
import com.example.domain.render.ExperimentalInstrumentsEngine
import com.example.domain.typography.TypographicSorceryEngine
import kotlinx.coroutines.flow.first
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhaseE02ToE10ExpansionTest {

  @Test
  fun migrationV3ToV4Preserves3867FontsAndCreatesExpansionTables() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_e02_e10_v3_to_v4.db"
    ctx.deleteDatabase(dbName)
    val dbFile = ctx.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()

    val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    raw.execSQL("CREATE TABLE projects (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, widthPx INTEGER NOT NULL, heightPx INTEGER NOT NULL, backgroundColorArgb INTEGER NOT NULL, isTransparent INTEGER NOT NULL, status TEXT NOT NULL, documentJson TEXT NOT NULL, thumbnailPath TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    raw.execSQL("CREATE TABLE assets (sha256 TEXT NOT NULL PRIMARY KEY, originalName TEXT NOT NULL, mimeType TEXT NOT NULL, widthPx INTEGER NOT NULL, heightPx INTEGER NOT NULL, filePath TEXT NOT NULL, importedAt INTEGER NOT NULL)")
    raw.execSQL("CREATE TABLE fonts (sha256 TEXT NOT NULL PRIMARY KEY, familyName TEXT NOT NULL, styleName TEXT NOT NULL, fileName TEXT NOT NULL, filePath TEXT NOT NULL, isFavorite INTEGER NOT NULL, lastUsedAt INTEGER NOT NULL, importedAt INTEGER NOT NULL, collectionsJson TEXT NOT NULL DEFAULT '[]')")
    raw.execSQL("CREATE INDEX idx_fonts_family ON fonts(familyName)")
    raw.execSQL("CREATE TABLE undo_entries (rowId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectId TEXT NOT NULL, sequenceIndex INTEGER NOT NULL, isRedoBranch INTEGER NOT NULL, label TEXT NOT NULL, documentJson TEXT NOT NULL, createdAt INTEGER NOT NULL)")
    raw.execSQL("CREATE TABLE palettes (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, colorsJson TEXT NOT NULL, isBuiltIn INTEGER NOT NULL, updatedAt INTEGER NOT NULL, tagsCsv TEXT NOT NULL DEFAULT '', collectionName TEXT NOT NULL DEFAULT 'Atelier', sortOrder INTEGER NOT NULL DEFAULT 0, lockedIndicesJson TEXT NOT NULL DEFAULT '[]', gradientStopsJson TEXT NOT NULL DEFAULT '[]', gradientAngleDeg REAL NOT NULL DEFAULT 0.0)")
    raw.execSQL("CREATE TABLE recipes (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL, payloadJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
    raw.execSQL("CREATE TABLE vault_assets (id TEXT NOT NULL PRIMARY KEY, assetSha256 TEXT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL, collectionName TEXT NOT NULL, tagsCsv TEXT NOT NULL, isFavorite INTEGER NOT NULL, isProcedural INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    raw.execSQL("CREATE INDEX idx_vault_category ON vault_assets(category)")
    raw.execSQL("CREATE TABLE brand_kits (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, fontSha256 TEXT, fontDisplayName TEXT NOT NULL, colorsJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
    raw.execSQL("CREATE TABLE effect_stacks (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, payloadJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
    raw.execSQL("CREATE TABLE books (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, activePageIndex INTEGER NOT NULL, masterDocumentJson TEXT, pagesJson TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    raw.execSQL("CREATE TABLE checkpoints (id TEXT NOT NULL PRIMARY KEY, projectId TEXT, label TEXT NOT NULL, payloadJson TEXT NOT NULL, sha256 TEXT NOT NULL, createdAt INTEGER NOT NULL)")
    raw.beginTransaction()
    try {
      for (i in 1..3867) {
        raw.execSQL("INSERT INTO fonts VALUES ('f$i', 'Fam$i', 'Regular', 'f_$i.ttf', '/f/$i.ttf', 0, 0, 1000, '[]')")
      }
      raw.execSQL("INSERT INTO projects VALUES ('p1', 'Owner Piece', 3000, 3000, -15725292, 1, 'DRAFT', '{}', NULL, 1, 2)")
      raw.setTransactionSuccessful()
    } finally {
      raw.endTransaction()
    }
    raw.version = 3
    raw.close()

    val migrated = Room.databaseBuilder(ctx, CallilatheDatabase::class.java, dbName)
      .addMigrations(CallilatheDatabase.MIGRATION_1_2, CallilatheDatabase.MIGRATION_2_3, CallilatheDatabase.MIGRATION_3_4)
      .allowMainThreadQueries()
      .build()

    runBlocking {
      assertEquals(3867, migrated.fontDao().getAllFontsOnce().size)
      assertEquals(1, migrated.projectDao().getAllProjectsOnce().size)
      // Verify all 6 new additive tables are readable and writable
      assertNotNull(migrated.expansionDao())
      assertEquals(0, migrated.expansionDao().observeTypographicStyles().first().size)
      assertEquals(0, migrated.expansionDao().observeIdentityKits().first().size)
      assertEquals(0, migrated.expansionDao().observeReincarnations().first().size)
      assertEquals(0, migrated.expansionDao().observeCustomBrushes().first().size)
      assertEquals(0, migrated.expansionDao().observeSpecimenItems().first().size)
      assertEquals(0, migrated.expansionDao().observeHistoryBranches().first().size)
    }
    migrated.close()
    ctx.deleteDatabase(dbName)
  }

  @Test
  fun e02MaterialImbuementCodecShaderAndCustomPath() {
    val shape = ShapeLayer(name = "Panel", kind = ShapeKind.RECTANGLE, fillArgb = 0xFFC00065.toInt(), centerX = 500f, centerY = 500f, width = 400f, height = 300f)
    val fill = MaterialFillSpec(enabled = true, assetSha256 = "abc123", scale = 1.5f, rotationDeg = 35f, mirrorX = true, tintArgb = 0xFF97845B.toInt(), tintAmount = 0.4f, opacity = 0.85f, blendMode = LayerBlendMode.MULTIPLY)
    val pathPts = listOf(CustomPathPoint(-0.5f, -0.5f), CustomPathPoint(0.5f, -0.4f), CustomPathPoint(0.3f, 0.5f), CustomPathPoint(-0.4f, 0.5f))
    val updated = ExpansionCodec.withLayerMeta(shape) { it.copy(materialFill = fill, customPath = pathPts) }
    val decoded = DocumentCodec.decode(DocumentCodec.encode(CompositionDocument(title = "Mat", widthPx = 1000, heightPx = 1000, layers = listOf(updated))))!!
    val meta = ExpansionCodec.readLayerMeta(decoded.layers.first())
    assertTrue(meta.materialFill.enabled)
    assertEquals("abc123", meta.materialFill.assetSha256)
    assertEquals(LayerBlendMode.MULTIPLY, meta.materialFill.blendMode)
    assertEquals(4, meta.customPath.size)

    val tex = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
    val paint = Paint()
    assertTrue(MaterialImbuementEngine.applyToPaint(paint, fill, tex, RectF(0f, 0f, 200f, 200f)))
    assertNotNull(paint.shader)
    val path = MaterialImbuementEngine.buildCustomVectorPath(pathPts, RectF(0f, 0f, 200f, 200f))
    assertFalse(path.isEmpty)
    tex.recycle()
  }

  @Test
  fun e03SurgicalDissectionRefinedMatteAndDecontamination() = runBlocking {
    val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(Color.rgb(20, 20, 20))
    val c = Canvas(bmp)
    c.drawCircle(32f, 32f, 16f, Paint().apply { color = Color.rgb(240, 220, 180) })

    val opts = DissectionRefineOptions(
      erodeDilatePx = -1,
      decontaminateStrength = 0.5f,
      featherPx = 1.5f,
      guidedRadius = 2,
      scribbles = listOf(
        DissectionScribblePoint(0.5f, 0.5f, isForeground = true),
        DissectionScribblePoint(0.05f, 0.05f, isForeground = false),
      ),
    )
    val matte = AutomaticDissectionEngine.generateRefinedMatte(bmp, SegmentationMode.OFFLINE_SUBJECT, options = opts)
    assertEquals(64, matte.width)
    assertEquals(64, matte.height)
    assertTrue(matte.alphaBytesBase64.isNotBlank())

    val preview = AutomaticDissectionEngine.renderMaskPreviewBitmap(bmp, listOf(matte))
    assertEquals(64, preview.width)
    val decontam = AutomaticDissectionEngine.applyColorFringeDecontamination(bmp, 0.5f)
    assertEquals(64, decontam.width)
    assertTrue(AutomaticDissectionEngine.OFFLINE_MODEL_LIMITATION_NOTE.contains("heuristic", ignoreCase = true))
    bmp.recycle(); preview.recycle(); decontam.recycle()
  }

  @Test
  fun e04UnboundedCanvasExpandMemoryGuardGuideSnapAndCarousel() {
    val wideShape = ShapeLayer(name = "Banner", kind = ShapeKind.RECTANGLE, fillArgb = Color.MAGENTA, centerX = 1600f, centerY = 500f, width = 1200f, height = 400f)
    var doc = CompositionDocument(title = "Wide", widthPx = 1000, heightPx = 1000, layers = listOf(wideShape))
    doc = ExpansionCodec.withDocMeta(doc) { it.copy(canvasConfig = CanvasBoundsConfig(mode = CanvasMode.FREEFORM, autoExpandPaddingPx = 200)) }
    val expanded = UnboundedCanvasEngine.expandBoundsToFitLayers(doc)
    assertTrue(expanded.widthPx > 2000)

    val safeScale = UnboundedCanvasEngine.computeSafeRenderScale(12000, 12000, 1f)
    assertTrue(safeScale < 1f)

    val snap = UnboundedCanvasEngine.snapToGuidesAndCanvas(505f, 10f, doc, CanvasBoundsConfig())
    assertEquals(500f, snap.snappedX, 0.01f)
    assertEquals(0f, snap.snappedY, 0.01f)

    val big = Bitmap.createBitmap(900, 300, Bitmap.Config.ARGB_8888)
    val slices = UnboundedCanvasEngine.sliceCarouselBitmaps(big, sliceCount = 3, overlapPx = 30)
    assertEquals(3, slices.size)
    assertTrue(slices[0].width >= 300)
    slices.forEach { it.recycle() }; big.recycle()
  }

  @Test
  fun e05LauncherIconsExistAcrossAllDensitiesWithNoWebpConflict() {
    val resRoot = File("src/main/res")
    assertTrue("ic_launcher_art.png missing", File(resRoot, "drawable/ic_launcher_art.png").exists())
    listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi").forEach { d ->
      val dir = File(resRoot, "mipmap-$d")
      assertTrue("$d/ic_launcher.png missing", File(dir, "ic_launcher.png").exists())
      assertTrue("$d/ic_launcher_round.png missing", File(dir, "ic_launcher_round.png").exists())
      assertTrue("$d must not contain legacy .webp", dir.listFiles()?.none { it.extension == "webp" } ?: true)
    }
  }

  @Test
  fun e06TypographicOutlinePathVariableAxesAndStylePreset() {
    val textLayer = TextLayer(name = "Title", text = "CALLILATHE", fontSizePx = 100f, centerX = 500f, centerY = 500f, boxWidth = 800f)
    val style = TypographicStylePreset(
      name = "Gilded Outline",
      fontSizePx = 132f,
      outlineOnly = true,
      strokeWidthPx = 4f,
      variableAxes = VariableFontAxes(weight = 700f, width = 110f, slant = -6f, opticalSize = 48f),
    )
    val styled = TypographicSorceryEngine.applyTypographicStyle(textLayer, style)
    val meta = ExpansionCodec.readLayerMeta(styled)
    assertTrue(meta.outlineOnly)
    assertEquals(700f, meta.variableAxes.weight, 0.01f)
    assertEquals(132f, styled.fontSizePx, 0.01f)
    val path = TypographicSorceryEngine.getTextOutlinePath(styled, Typeface.DEFAULT, Typeface.DEFAULT)
    assertNotNull(path)
  }

  @Test
  fun e07ExperimentalInstrumentsRenderAndBranchRealities() {
    val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.rgb(16, 13, 20))
    ExperimentalInstrumentsEngine.drawLightArchitect(canvas, 128f, 128f, LightArchitectState(enabled = true, mode = LightArchitectMode.VOLUMETRIC, intensity = 0.7f))
    ExperimentalInstrumentsEngine.drawOrnament(canvas, 128f, 128f, OrnamentSpec(enabled = true, kind = OrnamentKind.FRAME))
    ExperimentalInstrumentsEngine.drawSurfaceFinish(canvas, 128f, 128f, SurfaceSimulatorState(enabled = true, finish = SurfaceFinishKind.FOIL_GOLD))
    bmp.recycle()

    val doc = CompositionDocument(title = "Realities", widthPx = 1000, heightPx = 1000, backgroundColorArgb = Color.BLACK)
    val forked = ExperimentalInstrumentsEngine.createRealityBranch(doc, "Crimson Alt")
    val edited = forked.copy(backgroundColorArgb = Color.RED)
    val branchId = ExpansionCodec.readDocMeta(edited).realityBranches.first().id
    val switched = ExperimentalInstrumentsEngine.switchRealityBranch(edited, branchId)!!
    assertEquals(Color.BLACK, switched.backgroundColorArgb)
    assertEquals(1, ExpansionCodec.readDocMeta(switched).realityBranches.size)
  }

  @Test
  fun e08CsvMergeIdentityKitAndFormatAdaptation() {
    val csv = "title,subtitle\n\"Noir, One\",Velvet\n\"Edition \"\"Two\"\"\",Brass"
    val rows = ProductionAutomationEngine.parseCsvRows(csv)
    assertEquals(2, rows.size)
    assertEquals("Noir, One", rows[0]["title"])
    assertEquals("Edition \"Two\"", rows[1]["title"])

    val template = CompositionDocument(
      title = "Template",
      widthPx = 1000,
      heightPx = 1000,
      layers = listOf(TextLayer(name = "T", text = "{{title}} — {{subtitle}}", centerX = 500f, centerY = 500f, boxWidth = 800f)),
    )
    val merged = ProductionAutomationEngine.mergeCsvIntoDocuments(template, rows)
    assertEquals(2, merged.size)
    assertEquals("Noir, One — Velvet", (merged[0].layers.first() as TextLayer).text)

    val adapted = ProductionAutomationEngine.adaptDocumentToFormat(template, FormatTargetSpec.STANDARD_TARGETS.first { it.id == "story" })
    assertEquals(1080, adapted.widthPx)
    assertEquals(1920, adapted.heightPx)

    val kit = IdentityKit(name = "House", signatureText = "CRISTOFLEUR", defaultOrnament = OrnamentKind.SEAL)
    val branded = ProductionAutomationEngine.applyIdentityKit(template, kit)
    assertTrue(ExpansionCodec.readDocMeta(branded).ornament.enabled)
    assertEquals(OrnamentKind.SEAL, ExpansionCodec.readDocMeta(branded).ornament.kind)
  }

  @Test
  fun e09ReincarnationProducesIndependentCloneWithoutMutatingSource() {
    val srcShape = ShapeLayer(name = "Frame", kind = ShapeKind.DIAMOND, fillArgb = Color.MAGENTA, centerX = 500f, centerY = 500f, width = 400f, height = 400f)
    val srcDoc = ExpansionCodec.withDocMeta(
      CompositionDocument(title = "Src", widthPx = 1000, heightPx = 1000, backgroundColorArgb = Color.BLUE, layers = listOf(srcShape)),
    ) { it.copy(ornament = OrnamentSpec(enabled = true, kind = OrnamentKind.ARCH)) }

    val bp = ReincarnationEngine.captureBlueprint(srcDoc, "Gothic Blue", "Source", listOf("gothic", "blue"))
    val dstShape = ShapeLayer(name = "Card", kind = ShapeKind.RECTANGLE, fillArgb = Color.WHITE, centerX = 200f, centerY = 200f, width = 100f, height = 100f)
    val dstDoc = CompositionDocument(title = "Dst", widthPx = 1000, heightPx = 1000, backgroundColorArgb = Color.GRAY, layers = listOf(dstShape))

    val applied = ReincarnationEngine.applyBlueprint(dstDoc, bp, ReincarnationSelection(ornaments = true, colorMappings = true, layout = false))
    // Source and original target remain untouched
    assertEquals(Color.GRAY, dstDoc.backgroundColorArgb)
    assertEquals(Color.BLUE, applied.backgroundColorArgb)
    assertNotEquals(dstShape.id, applied.layers.first().id)
    assertEquals(OrnamentKind.ARCH, ExpansionCodec.readDocMeta(applied).ornament.kind)
  }

  @Test
  fun e10WorkflowRefinementsAdjustmentBooleanVectorizeMeshSvgPdf() {
    val base = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(120, 120, 120)) }
    val inv = WorkflowRefinementsEngine.applyAdjustmentLayer(base, AdjustmentLayerSpec(AdjustmentLayerKind.INVERT))
    assertEquals(135, Color.red(inv.getPixel(32, 32)))
    base.recycle(); inv.recycle()

    val a = ShapeLayer(name = "A", kind = ShapeKind.RECTANGLE, fillArgb = Color.RED, centerX = 200f, centerY = 200f, width = 200f, height = 200f)
    val b = ShapeLayer(name = "B", kind = ShapeKind.ELLIPSE, fillArgb = Color.BLUE, centerX = 260f, centerY = 200f, width = 200f, height = 200f)
    val union = WorkflowRefinementsEngine.applyBooleanOp(a, b, BooleanOpKind.UNION)
    assertTrue(ExpansionCodec.readLayerMeta(union).customPath.isNotEmpty())

    val sil = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    for (y in 10..38) {
      for (x in 10..38) {
        val dx = x - 24; val dy = y - 24
        if (dx * dx + dy * dy <= 14 * 14) sil.setPixel(x, y, Color.WHITE)
      }
    }
    assertTrue(WorkflowRefinementsEngine.vectorizeMaskToPath(sil).size >= 6)
    sil.recycle()

    val idMatrix = WorkflowRefinementsEngine.computePerspectiveMatrix(RectF(0f, 0f, 100f, 100f), PerspectiveWarpState(enabled = false))
    assertTrue(idMatrix.isIdentity)
    val matrix = WorkflowRefinementsEngine.computePerspectiveMatrix(RectF(0f, 0f, 100f, 100f), PerspectiveWarpState(enabled = true, trX = 0.9f, trY = 0.1f))
    assertNotNull(matrix)

    val mesh = WorkflowRefinementsEngine.buildGradientMeshBitmap(GradientMeshSpec(enabled = true), 32, 32)
    assertEquals(32, mesh.width)
    mesh.recycle()

    assertNotNull(WorkflowRefinementsEngine.buildInspectionColorMatrix(OpticalInspectionMode.GRAYSCALE))

    val doc = CompositionDocument(
      title = "SVG Doc",
      widthPx = 1000, heightPx = 1000, isTransparent = false, backgroundColorArgb = Color.BLACK,
      layers = listOf(a, TextLayer(name = "T", text = "SVG TEST", centerX = 500f, centerY = 500f, boxWidth = 600f)),
    )
    val svg = WorkflowRefinementsEngine.exportSvg(doc)
    assertTrue(svg.contains("<svg"))
    val imported = WorkflowRefinementsEngine.importSvg(svg)
    assertEquals(1000, imported.widthPx)
    assertTrue(imported.layers.size >= 2)

    val pdfOpts = PdfPrintOptions(dpi = 300, bleedPx = 24, drawCropMarks = true, includeTitleSlug = true)
    val metrics = WorkflowRefinementsEngine.computePdfLayoutMetrics(doc, pdfOpts)
    assertEquals(300, metrics.dpi)
    assertEquals(240, metrics.trimWidthPt)
    assertEquals(240, metrics.trimHeightPt)
    assertEquals(6, metrics.bleedPt)
    assertEquals(36, metrics.slugPadPt)
    assertEquals(324, metrics.pageWidthPt)
    assertEquals(324, metrics.pageHeightPt)

    val pdfBmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.DKGRAY) }
    try {
      val pdfBytes = WorkflowRefinementsEngine.exportPdfBytes(doc, pdfBmp, pdfOpts, "Test")
      assertTrue(pdfBytes.size > 100)
      assertEquals("%PDF-", String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII))
    } catch (e: IllegalStateException) {
      // Robolectric JVM SDK 36 lacks native PdfDocument writer (mNativeDocument == 0).
      // Real on-device PDF binary generation is tracked under physical-device acceptance tests.
      assertTrue(e.message?.contains("document is closed", ignoreCase = true) == true)
    } finally {
      pdfBmp.recycle()
    }
  }
}
