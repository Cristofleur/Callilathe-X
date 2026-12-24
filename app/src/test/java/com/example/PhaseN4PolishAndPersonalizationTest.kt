package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.data.repository.LibraryRepository
import com.example.domain.model.AccentThemeChoice
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DefaultExportFormat
import com.example.domain.model.DocumentCodec
import com.example.domain.model.UiDensityMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhaseN4PolishAndPersonalizationTest {

  @Test
  fun `release candidate preserves permanent applicationId and monotone versionCode`() {
    assertEquals("com.cristofleur.callilathe", BuildConfig.APPLICATION_ID)
    assertTrue(BuildConfig.VERSION_CODE >= 6)
    assertTrue(BuildConfig.VERSION_NAME.isNotBlank())
  }

  @Test
  fun `n4 string copy uses Import from Edition 018 rather than legacy typo`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val label = context.getString(R.string.preservation_import_edition_018)
    assertEquals("Import from Edition 018", label)
    assertFalse(label.contains("To Edition 018", ignoreCase = true))
  }

  @Test
  fun `personalization datastore persists density accent contrast and export defaults`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, CallilatheDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = LibraryRepository(context, db)
      repo.updatePersonalization { current ->
        current.copy(
          density = UiDensityMode.COMPACT,
          accent = AccentThemeChoice.ROYAL_AUBERGINE,
          textureIntensity = 0.6f,
          highContrast = true,
          reducedMotion = true,
          defaultHandMode = true,
          showOptionalGlyphLabels = false,
          uiTypeScale = 1.2f,
          transparentNewCanvasDefault = false,
          preferredExportFormat = DefaultExportFormat.ZIP,
        )
      }
      val persisted = repo.personalization.first()
      assertEquals(UiDensityMode.COMPACT, persisted.density)
      assertEquals(AccentThemeChoice.ROYAL_AUBERGINE, persisted.accent)
      assertEquals(0.6f, persisted.textureIntensity, 0.001f)
      assertTrue(persisted.highContrast)
      assertTrue(persisted.reducedMotion)
      assertTrue(persisted.defaultHandMode)
      assertFalse(persisted.showOptionalGlyphLabels)
      assertEquals(1.2f, persisted.uiTypeScale, 0.001f)
      assertFalse(persisted.transparentNewCanvasDefault)
      assertEquals(DefaultExportFormat.ZIP, persisted.preferredExportFormat)
    } finally {
      db.close()
    }
  }

  @Test
  fun `v1 to v2 migration retains exact 3867 font library count without loss`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = File(context.cacheDir, "migration_3867_fonts_${System.nanoTime()}.db")
    if (dbFile.exists()) dbFile.delete()

    val doc = CompositionDocument(id = "rc_doc", title = "Vespera", widthPx = 3000, heightPx = 3000)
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
        "CREATE TABLE IF NOT EXISTS fonts (sha256 TEXT NOT NULL PRIMARY KEY, familyName TEXT NOT NULL, styleName TEXT NOT NULL, fileName TEXT NOT NULL, filePath TEXT NOT NULL, isFavorite INTEGER NOT NULL, lastUsedAt INTEGER NOT NULL, importedAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "CREATE TABLE IF NOT EXISTS undo_entries (rowId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectId TEXT NOT NULL, sequenceIndex INTEGER NOT NULL, isRedoBranch INTEGER NOT NULL, label TEXT NOT NULL, documentJson TEXT NOT NULL, createdAt INTEGER NOT NULL)",
      )
      rawDb.execSQL(
        "INSERT INTO projects VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        arrayOf<Any?>("rc_doc", "Vespera", 3000, 3000, 0xFF100D14.toInt(), 1, "FINISHED", docJson, null, 100L, 200L),
      )

      rawDb.beginTransaction()
      try {
        for (i in 0 until 3867) {
          rawDb.execSQL(
            "INSERT INTO fonts VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>("sha_3867_$i", "Foundry Family $i", "Regular", "f_$i.ttf", "/fonts/f_$i.ttf", if (i % 25 == 0) 1 else 0, 10L, 20L),
          )
        }
        rawDb.setTransactionSuccessful()
      } finally {
        rawDb.endTransaction()
      }
      rawDb.version = 1
    } finally {
      rawDb.close()
    }

    val roomDb =
      Room.databaseBuilder(context, CallilatheDatabase::class.java, dbFile.absolutePath)
        .addMigrations(CallilatheDatabase.MIGRATION_1_2, CallilatheDatabase.MIGRATION_2_3, CallilatheDatabase.MIGRATION_3_4)
        .allowMainThreadQueries()
        .build()
    try {
      val fonts = roomDb.fontDao().getAllFontsOnce()
      assertEquals(3867L, fonts.size.toLong())
      val projects = roomDb.projectDao().getAllProjectsOnce()
      assertEquals(1L, projects.size.toLong())
      assertEquals("Vespera", projects.first().title)
    } finally {
      roomDb.close()
      dbFile.delete()
    }
  }
}
