package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.data.local.PaletteEntity
import com.example.data.local.ProjectEntity
import com.example.data.repository.PortableRecoveryAssetInput
import com.example.data.repository.PortableRecoveryBundleRequest
import com.example.data.repository.PortableRecoveryFontInput
import com.example.data.repository.PortableRecoveryManager
import com.example.data.repository.RecoveryConflictPolicy
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.MaskOp
import com.example.domain.model.NamedPalette
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.TextLayer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class M0PortableRecoveryRobolectricTest {

  private fun syntheticPngBytes(color: Int, size: Int = 32): ByteArray {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(color)
    val baos = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
    bmp.recycle()
    return baos.toByteArray()
  }

  private fun loadBundledPermittedFontBytes(context: Context): ByteArray {
    return context.resources.openRawResource(R.font.dm_sans).use { it.readBytes() }
  }

  @Test
  fun syntheticPortableRecoveryRoundTripMissingConflictRollbackAndProcessDeath() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val workDir = File(context.cacheDir, "m0_recovery_test_${System.nanoTime()}").apply { mkdirs() }
    try {
      // Build synthetic project: 2 images, 1 permitted bundled font, 1 mask, 1 palette, 1 saved revision
      val img1Bytes = syntheticPngBytes(Color.rgb(60, 12, 50))
      val img2Bytes = syntheticPngBytes(Color.rgb(215, 195, 155))
      val img1Sha = PortableRecoveryManager.sha256Hex(img1Bytes)
      val img2Sha = PortableRecoveryManager.sha256Hex(img2Bytes)
      val fontBytes = loadBundledPermittedFontBytes(context)
      val fontSha = PortableRecoveryManager.sha256Hex(fontBytes)

      val maskOps = listOf(
        MaskOp.BrushStroke(
          restore = false,
          diameterPercent = 18f,
          softnessPercent = 25f,
          opacityPercent = 90f,
          points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.8f, 0.8f)),
        ),
        MaskOp.Polygon(
          keepInside = true,
          points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.9f, 0.1f), NormalizedPoint(0.5f, 0.9f)),
          featherPercent = 4f,
        ),
      )

      val layer1 = ImageLayer(
        name = "Synthetic Glove Plate",
        assetSha256 = img1Sha,
        sourceWidth = 32,
        sourceHeight = 32,
        centerX = 500f,
        centerY = 500f,
        baseWidth = 600f,
        baseHeight = 600f,
        maskOps = maskOps,
      )
      val layer2 = ImageLayer(
        name = "Synthetic Ivory Field",
        assetSha256 = img2Sha,
        sourceWidth = 32,
        sourceHeight = 32,
        centerX = 500f,
        centerY = 500f,
        baseWidth = 1000f,
        baseHeight = 1000f,
      )
      val typeLayer = TextLayer(
        name = "Synthetic Title",
        text = "CALLILATHE",
        fontSha256 = fontSha,
        fontDisplayName = "DM Sans",
        centerX = 500f,
        centerY = 250f,
        boxWidth = 800f,
      )

      val docV1 = CompositionDocument(
        id = "syn_proj_m0",
        title = "Synthetic M0 Study",
        widthPx = 1000,
        heightPx = 1000,
        isTransparent = false,
        backgroundColorArgb = Color.BLACK,
        layers = listOf(layer2, layer1),
        updatedAt = 1000L,
      )
      val docV2 = docV1.copy(layers = listOf(layer2, layer1, typeLayer), updatedAt = 2000L)
      val palette = NamedPalette(
        id = "syn_pal_1",
        name = "Synthetic Satin",
        colorsArgb = listOf(0xFF100D14.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt()),
        isBuiltIn = false,
        updatedAt = 2000L,
        collectionName = "Synthetic",
        tags = listOf("m0", "test"),
      )

      // 1. Export full portable bundle
      val bundleZip = File(workDir, "synthetic_recovery.zip")
      val exportReport = PortableRecoveryManager.exportBundle(
        request = PortableRecoveryBundleRequest(
          document = docV2,
          savedRevisions = listOf("Before title layer" to docV1),
          palettes = listOf(palette),
          assets = listOf(
            PortableRecoveryAssetInput(img1Sha, "glove.png", img1Bytes),
            PortableRecoveryAssetInput(img2Sha, "ivory.png", img2Bytes),
          ),
          fonts = listOf(
            PortableRecoveryFontInput(fontSha, "DM Sans", "Regular", "dm_sans.ttf", fontBytes, permittedToBundle = true),
          ),
          extraUnknownFeatures = mapOf("futureFeatureX" to "preserved-value"),
        ),
        destinationZip = bundleZip,
      ).getOrThrow()

      assertTrue(exportReport.isValid)
      assertEquals(2, exportReport.includedAssets.size)
      assertEquals(1, exportReport.includedFonts.size)
      assertEquals(1, exportReport.revisionCount)
      assertEquals(1, exportReport.paletteCount)
      assertEquals(0, exportReport.missingAssets.size)
      assertTrue(exportReport.unknownFeatures.contains("futureFeatureX"))

      // 2. Missing-file detection
      val missingZip = File(workDir, "synthetic_missing.zip")
      val missingReport = PortableRecoveryManager.exportBundle(
        request = PortableRecoveryBundleRequest(
          document = docV2,
          savedRevisions = emptyList(),
          palettes = listOf(palette),
          assets = listOf(PortableRecoveryAssetInput(img1Sha, "glove.png", img1Bytes)), // img2 intentionally omitted
          fonts = listOf(PortableRecoveryFontInput(fontSha, "DM Sans", "Regular", "dm_sans.ttf", fontBytes)),
        ),
        destinationZip = missingZip,
      ).getOrThrow()
      assertTrue(missingReport.missingAssets.contains(img2Sha))
      assertEquals(1, missingReport.includedAssets.size)

      // 3. Conflict handling (ABORT vs KEEP_BOTH_NEW_ID)
      val destDir = File(workDir, "restored_env")
      val abortRes = PortableRecoveryManager.restoreToDirectory(
        bundleZip = bundleZip,
        destinationDir = destDir,
        conflictPolicy = RecoveryConflictPolicy.ABORT_ON_CONFLICT,
        existingProjectIds = setOf("syn_proj_m0"),
        existingProjectTitles = setOf("Synthetic M0 Study"),
      )
      assertFalse(abortRes.success)
      assertTrue(abortRes.report.conflicts.isNotEmpty())
      assertFalse(destDir.exists())

      val keepBothRes = PortableRecoveryManager.restoreToDirectory(
        bundleZip = bundleZip,
        destinationDir = destDir,
        conflictPolicy = RecoveryConflictPolicy.KEEP_BOTH_NEW_ID,
        existingProjectIds = setOf("syn_proj_m0"),
        existingProjectTitles = setOf("Synthetic M0 Study"),
      )
      assertTrue(keepBothRes.success)
      assertNotEquals("syn_proj_m0", keepBothRes.restoredProjectId)
      assertTrue(keepBothRes.restoredDocument!!.title.contains("(Recovered)"))

      // 4. Non-destructive rollback on corrupted entry checksum
      val sentinel = File(destDir, "existing_live_sentinel.txt").apply { writeText("DO_NOT_TOUCH") }
      val corruptZip = File(workDir, "corrupt.zip")
      ZipFile(bundleZip).use { zf ->
        ZipOutputStream(FileOutputStream(corruptZip)).use { zos ->
          val entries = zf.entries()
          while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            var bytes = zf.getInputStream(e).readBytes()
            if (e.name == "document.json") {
              bytes = (bytes.toString(Charsets.UTF_8) + " ").toByteArray(Charsets.UTF_8) // breaks SHA-256
            }
            zos.putNextEntry(ZipEntry(e.name))
            zos.write(bytes)
            zos.closeEntry()
          }
        }
      }
      val corruptRes = PortableRecoveryManager.restoreToDirectory(corruptZip, destDir)
      assertFalse(corruptRes.success)
      assertTrue(corruptRes.report.checksumMismatches.any { it.contains("document.json") })
      assertEquals("DO_NOT_TOUCH", sentinel.readText())
      // Ensure no leftover staging folders
      assertTrue(workDir.listFiles()?.none { it.name.startsWith(".restore_stage_") } == true)

      // 5. Restoration after simulated process death (fresh DB instance + isolated dir)
      val dbFile = File(workDir, "isolated_process_death.db")
      val freshDir = File(workDir, "after_death_env")
      val restoreOk = PortableRecoveryManager.restoreToDirectory(bundleZip, freshDir)
      assertTrue(restoreOk.success)
      assertArrayEquals(img1Bytes, restoreOk.restoredAssetFiles.getValue(img1Sha).readBytes())
      assertArrayEquals(img2Bytes, restoreOk.restoredAssetFiles.getValue(img2Sha).readBytes())
      assertArrayEquals(fontBytes, restoreOk.restoredFontFiles.getValue(fontSha).readBytes())

      val db1 = Room.databaseBuilder(context, CallilatheDatabase::class.java, dbFile.absolutePath)
        .allowMainThreadQueries()
        .build()
      val rDoc = restoreOk.restoredDocument!!
      db1.projectDao().upsertProject(
        ProjectEntity(
          id = rDoc.id,
          title = rDoc.title,
          widthPx = rDoc.widthPx,
          heightPx = rDoc.heightPx,
          backgroundColorArgb = rDoc.backgroundColorArgb,
          isTransparent = rDoc.isTransparent,
          status = rDoc.status.name,
          documentJson = DocumentCodec.encode(rDoc),
          thumbnailPath = null,
          createdAt = rDoc.createdAt,
          updatedAt = rDoc.updatedAt,
        ),
      )
      val rPal = restoreOk.restoredPalettes.single()
      db1.libraryDao().upsertPalette(
        PaletteEntity(
          id = rPal.id,
          name = rPal.name,
          colorsJson = "[${rPal.colorsArgb.joinToString(",")}]",
          isBuiltIn = false,
          updatedAt = rPal.updatedAt,
        ),
      )
      db1.close() // simulated process death

      val db2 = Room.databaseBuilder(context, CallilatheDatabase::class.java, dbFile.absolutePath)
        .allowMainThreadQueries()
        .build()
      try {
        val reloaded = db2.projectDao().getProjectById("syn_proj_m0")
        assertNotNull(reloaded)
        val decoded = DocumentCodec.decode(reloaded!!.documentJson)
        assertEquals(3, decoded.layers.size)
        val reloadedGlove = decoded.layers.filterIsInstance<ImageLayer>().first { it.assetSha256 == img1Sha }
        assertEquals(2, reloadedGlove.maskOps.size)
        assertEquals(1, restoreOk.restoredRevisions.size)
        assertEquals("Before title layer", restoreOk.restoredRevisions.first().first)
        assertEquals(1, db2.libraryDao().getAllPalettesOnce().size)
      } finally {
        db2.close()
      }
    } finally {
      workDir.deleteRecursively()
    }
  }
}
