package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.data.local.PaletteEntity
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Migration1To2RobolectricTest {

  @Test
  fun `non destructive v1 to v2 migration preserves 300 plus fonts projects assets and undo stacks`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = File(context.cacheDir, "migration_v1_v2_test_${System.nanoTime()}.db")
    if (dbFile.exists()) dbFile.delete()

    val sampleDoc = CompositionDocument(id = "p_n1", title = "Cristofleur Study", widthPx = 3000, heightPx = 3000)
    val docJson = DocumentCodec.encode(sampleDoc)

    // 1. Create authentic N1 v1 SQLite database manually with version = 1
    val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    try {
      rawDb.execSQL(
        """
        CREATE TABLE IF NOT EXISTS projects (
          id TEXT NOT NULL PRIMARY KEY,
          title TEXT NOT NULL,
          widthPx INTEGER NOT NULL,
          heightPx INTEGER NOT NULL,
          backgroundColorArgb INTEGER NOT NULL,
          isTransparent INTEGER NOT NULL,
          status TEXT NOT NULL,
          documentJson TEXT NOT NULL,
          thumbnailPath TEXT,
          createdAt INTEGER NOT NULL,
          updatedAt INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      rawDb.execSQL(
        """
        CREATE TABLE IF NOT EXISTS assets (
          sha256 TEXT NOT NULL PRIMARY KEY,
          originalName TEXT NOT NULL,
          mimeType TEXT NOT NULL,
          widthPx INTEGER NOT NULL,
          heightPx INTEGER NOT NULL,
          filePath TEXT NOT NULL,
          importedAt INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      rawDb.execSQL(
        """
        CREATE TABLE IF NOT EXISTS fonts (
          sha256 TEXT NOT NULL PRIMARY KEY,
          familyName TEXT NOT NULL,
          styleName TEXT NOT NULL,
          fileName TEXT NOT NULL,
          filePath TEXT NOT NULL,
          isFavorite INTEGER NOT NULL,
          lastUsedAt INTEGER NOT NULL,
          importedAt INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      rawDb.execSQL(
        """
        CREATE TABLE IF NOT EXISTS undo_entries (
          rowId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
          projectId TEXT NOT NULL,
          sequenceIndex INTEGER NOT NULL,
          isRedoBranch INTEGER NOT NULL,
          label TEXT NOT NULL,
          documentJson TEXT NOT NULL,
          createdAt INTEGER NOT NULL
        )
        """.trimIndent(),
      )

      rawDb.execSQL(
        "INSERT INTO projects VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        arrayOf<Any?>("p_n1", "Cristofleur Study", 3000, 3000, 0xFF100D14.toInt(), 1, "DRAFT", docJson, null, 100L, 200L),
      )
      rawDb.execSQL(
        "INSERT INTO assets VALUES (?, ?, ?, ?, ?, ?, ?)",
        arrayOf<Any?>("asset_sha_1", "portrait.png", "image/png", 1024, 1024, "/tmp/portrait.png", 100L),
      )
      rawDb.execSQL(
        "INSERT INTO undo_entries (projectId, sequenceIndex, isRedoBranch, label, documentJson, createdAt) VALUES (?, ?, ?, ?, ?, ?)",
        arrayOf<Any?>("p_n1", 0, 0, "Initial", docJson, 100L),
      )

      // Seed 350 imported fonts (mirroring physical device upgrade safety check)
      rawDb.beginTransaction()
      try {
        for (i in 0 until 350) {
          val sha = "font_sha_%04d".format(i)
          val fav = if (i % 10 == 0) 1 else 0
          rawDb.execSQL(
            "INSERT INTO fonts VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(sha, "Atelier Family $i", "Regular", "font_$i.ttf", "/tmp/font_$i.ttf", fav, 50L, 100L),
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

    // 2. Open via Room with strict MIGRATION_1_2 (zero fallbackToDestructiveMigration)
    val roomDb =
      Room.databaseBuilder(context, CallilatheDatabase::class.java, dbFile.absolutePath)
        .addMigrations(CallilatheDatabase.MIGRATION_1_2, CallilatheDatabase.MIGRATION_2_3, CallilatheDatabase.MIGRATION_3_4)
        .allowMainThreadQueries()
        .build()
    try {
      val projects = roomDb.projectDao().getAllProjectsOnce()
      assertEquals(1L, projects.size.toLong())
      assertEquals("Cristofleur Study", projects.first().title)

      val asset = roomDb.assetDao().getBySha256("asset_sha_1")
      assertNotNull(asset)
      assertEquals("portrait.png", asset!!.originalName)

      val undo = roomDb.undoDao().getUndoStack("p_n1")
      assertEquals(1L, undo.size.toLong())

      val fonts = roomDb.fontDao().getAllFontsOnce()
      assertEquals(350L, fonts.size.toLong())
      assertTrue(fonts.all { it.collectionsJson == "[]" })
      assertEquals(35L, fonts.count { it.isFavorite }.toLong())

      // Verify new v2 tables work cleanly post-migration
      roomDb.libraryDao().upsertPalette(
        PaletteEntity(
          id = "pal_1",
          name = "Armed Satin",
          colorsJson = "[16711935]",
          isBuiltIn = false,
          updatedAt = 300L,
        ),
      )
      assertEquals(1L, roomDb.libraryDao().getAllPalettesOnce().size.toLong())
    } finally {
      roomDb.close()
      dbFile.delete()
    }
  }
}
