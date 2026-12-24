package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.data.repository.AssetStorageRepository
import com.example.data.repository.BatchExportManager
import com.example.data.repository.Edition018Migrator
import com.example.data.repository.LibraryRepository
import com.example.domain.model.BookPage
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ShapeLayer
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Edition018AndBatchExportTest {

  private lateinit var context: Context
  private lateinit var db: CallilatheDatabase
  private lateinit var assetRepo: AssetStorageRepository
  private lateinit var libraryRepo: LibraryRepository
  private lateinit var migrator: Edition018Migrator
  private lateinit var exportManager: BatchExportManager

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, CallilatheDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    assetRepo = AssetStorageRepository(context, db.assetDao(), db.fontDao())
    libraryRepo = LibraryRepository(context, db)
    migrator = Edition018Migrator(db, assetRepo, libraryRepo)
    exportManager = BatchExportManager(context, assetRepo)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `dry run inspection and transactional import preserve edition 018 projects palettes and extra fields`() = runTest {
    val legacyDump =
      JSONObject()
        .put(
          "data",
          JSONObject()
            .put(
              "project",
              JSONObject()
                .put("title", "018 Royal Plate")
                .put("width", 1200)
                .put("height", 1200)
                .put("custom018Tag", "preserve_me")
                .put(
                  "layers",
                  JSONArray().put(
                    JSONObject()
                      .put("type", "text")
                      .put("text", "SILHOUETTE")
                      .put("x", 600.0)
                      .put("y", 600.0)
                      .put("fontSize", 96.0)
                      .put("legacyNodeAttr", 42),
                  ),
                ),
            )
            .put(
              "palettes",
              JSONArray().put(
                JSONObject()
                  .put("name", "018 Silk")
                  .put("colors", JSONArray().put("#C00065").put("#E7D7B5")),
              ),
            ),
        )
        .toString()

    val report = migrator.inspectArchive(legacyDump)
    assertTrue(report.isValid)
    assertEquals(1, report.projectCount)
    assertEquals(1, report.paletteCount)

    val result = migrator.commitImport(legacyDump).getOrThrow()
    assertEquals(1, result.projectsImported)
    assertEquals(1, result.palettesImported)

    val projects = db.projectDao().getAllProjectsOnce()
    assertEquals(1, projects.size)
    assertTrue(projects.first().documentJson.contains("custom018Tag"))
    assertTrue(projects.first().documentJson.contains("legacyNodeAttr"))
  }

  @Test
  fun `batch zip export writes valid png archives and contact sheet renders cleanly`() = runTest {
    val p1 =
      CompositionDocument(
        id = "pg1",
        title = "Plate One",
        widthPx = 240,
        heightPx = 240,
        isTransparent = false,
        layers = listOf(ShapeLayer(id = "s1", name = "Frame", centerX = 120f, centerY = 120f, width = 120f, height = 120f)),
      )
    val p2 = CompositionDocument(id = "pg2", title = "Plate Two", widthPx = 240, heightPx = 240, isTransparent = false)

    val zipFile = File(context.cacheDir, "n2_export_${System.nanoTime()}.zip")
    val sheetFile = File(context.cacheDir, "n2_sheet_${System.nanoTime()}.png")
    try {
      val report =
        exportManager.exportNamedDocumentsZip(
          items = listOf("Plate_1" to p1, "Plate_2" to p2),
          destinationUri = Uri.fromFile(zipFile),
          fallbackTypeface = null,
        )
      assertEquals(2, report.succeededCount)
      assertEquals(0, report.failedCount)
      assertTrue(zipFile.exists() && zipFile.length() > 100L)

      val entryNames = mutableListOf<String>()
      ZipInputStream(zipFile.inputStream()).use { zis ->
        var e = zis.nextEntry
        while (e != null) {
          entryNames += e.name
          assertTrue(zis.readBytes().isNotEmpty())
          e = zis.nextEntry
        }
      }
      assertEquals(2, entryNames.size)

      val sheetResult =
        exportManager.exportBookContactSheetPng(
          pages = listOf(BookPage(name = "Page 1", document = p1), BookPage(name = "Page 2", document = p2)),
          destinationUri = Uri.fromFile(sheetFile),
          fallbackTypeface = null,
          columns = 2,
          sheetCellSize = 180,
        )
      assertTrue(sheetResult.isSuccess)
      assertTrue(sheetFile.exists() && sheetFile.length() > 100L)
    } finally {
      zipFile.delete()
      sheetFile.delete()
    }
  }
}
