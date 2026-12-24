package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.data.repository.AssetStorageRepository
import com.example.data.repository.ProsceniumRepository
import com.example.domain.model.CropFitMode
import com.example.domain.model.NormalizedRect
import com.example.domain.model.ProsceniumCellContent
import com.example.domain.model.ProsceniumCropRatio
import com.example.domain.model.ProsceniumFrameSimulation
import com.example.domain.proscenium.ProsceniumEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class M1ProsceniumRobolectricTest {

  @Test
  fun proofFixtureEnvelopeClawRegisterTopRowAndChronologicalExportOrder() {
    val board = ProsceniumEngine.createDefaultProofBoard()
    assertEquals(listOf("Sealed Envelope", "Claw Holding Cash", "Ornate Cash Register"), board.drafts.map { it.title })

    // Step 0: Before
    val before = ProsceniumEngine.projectGrid(board, 0)
    assertEquals(0, before.leavingVisibleRows.size)
    assertEquals(listOf("Prior 01 · Study", "Prior 02 · Velvet", "Prior 03 · Brass"), before.topRow.map { (it as ProsceniumCellContent.PriorCell).tile.label })

    // Step 1: Post 1 (Envelope)
    val s1 = ProsceniumEngine.projectGrid(board, 1)
    assertEquals("Sealed Envelope", (s1.topRow[0] as ProsceniumCellContent.DraftCell).post.title)
    assertEquals(listOf("Prior 06 · Ink"), s1.leavingVisibleRows.map { it.label })

    // Step 2: Post 2 (Claw)
    val s2 = ProsceniumEngine.projectGrid(board, 2)
    assertEquals("Claw Holding Cash", (s2.topRow[0] as ProsceniumCellContent.DraftCell).post.title)
    assertEquals("Sealed Envelope", (s2.topRow[1] as ProsceniumCellContent.DraftCell).post.title)
    assertEquals(2, s2.leavingVisibleRows.size)

    // Step 3: Post 3 (Register) -> top row MUST be [Register, Claw, Envelope]
    val s3 = ProsceniumEngine.projectGrid(board, 3)
    val topTitles = s3.topRow.map { (it as ProsceniumCellContent.DraftCell).post.title }
    assertEquals(listOf("Ornate Cash Register", "Claw Holding Cash", "Sealed Envelope"), topTitles)
    // Export order remains strictly chronological
    assertEquals(listOf("Sealed Envelope", "Claw Holding Cash", "Ornate Cash Register"), board.drafts.map { it.title })
    assertEquals(3, s3.leavingVisibleRows.size)
  }

  @Test
  fun pinnedPriorTileStaysFixedAndShiftsUnpinnedItems() {
    var board = ProsceniumEngine.createDefaultProofBoard()
    board = ProsceniumEngine.togglePriorPin(board, "prior_2") // Slot index 1 pinned
    val proj = ProsceniumEngine.projectGrid(board, 3)

    // Slot 0 = Register, Slot 1 = PINNED Prior 02, Slot 2 = Claw, Slot 3 = Envelope
    assertEquals("Ornate Cash Register", (proj.visibleCells[0] as ProsceniumCellContent.DraftCell).post.title)
    assertEquals("Prior 02 · Velvet", (proj.visibleCells[1] as ProsceniumCellContent.PriorCell).tile.label)
    assertEquals("Claw Holding Cash", (proj.visibleCells[2] as ProsceniumCellContent.DraftCell).post.title)
    assertEquals("Sealed Envelope", (proj.visibleCells[3] as ProsceniumCellContent.DraftCell).post.title)
  }

  @Test
  fun independentCropRatiosNeverMutateOtherRatiosOrStretchMaster() {
    val board = ProsceniumEngine.createDefaultProofBoard()
    val original = board.drafts.first()

    val modifiedSquare = ProsceniumEngine.updateCropForRatio(
      post = original,
      ratio = ProsceniumCropRatio.SQUARE_1_1,
      simulation = ProsceniumFrameSimulation(
        fitMode = CropFitMode.FILL,
        offsetX = 0.75f,
        offsetY = -0.5f,
        zoom = 1.6f,
        focalRegion = NormalizedRect(0.0f, 0.0f, 0.25f, 0.25f),
      ),
    )

    // 1:1 updated; 3:4, 4:5, 9:16 completely unchanged
    assertEquals(1.6f, modifiedSquare.crops.getValue(ProsceniumCropRatio.SQUARE_1_1).zoom, 0.001f)
    assertEquals(1.0f, modifiedSquare.crops.getValue(ProsceniumCropRatio.PORTRAIT_3_4).zoom, 0.001f)
    assertEquals(0f, modifiedSquare.crops.getValue(ProsceniumCropRatio.PORTRAIT_4_5).offsetX, 0.001f)
    assertEquals(CropFitMode.FILL, modifiedSquare.crops.getValue(ProsceniumCropRatio.STORY_9_16).fitMode)

    // Non-stretching aspect check & focal warning detection
    val placement = ProsceniumEngine.computeCropPlacement(
      srcWidth = 2000,
      srcHeight = 1000,
      dstWidth = 1000f,
      dstHeight = 1000f,
      sim = modifiedSquare.crops.getValue(ProsceniumCropRatio.SQUARE_1_1),
    )
    assertEquals(placement.srcRect.width() / placement.srcRect.height(), 1f, 0.01f)
    assertTrue(placement.focalWarning)

    // FIT mode never clips focal box
    val fitPlacement = ProsceniumEngine.computeCropPlacement(
      srcWidth = 2000,
      srcHeight = 1000,
      dstWidth = 1000f,
      dstHeight = 1000f,
      sim = ProsceniumFrameSimulation(fitMode = CropFitMode.FIT, focalRegion = NormalizedRect(0f, 0f, 1f, 1f)),
    )
    assertFalse(fitPlacement.focalWarning)
    assertTrue(fitPlacement.isLetterboxed)
  }

  @Test
  fun reorderingPostsNeverReordersCarouselSlidesAndViceVersa() {
    val board = ProsceniumEngine.createDefaultProofBoard()
    val envSlidesBefore = board.drafts[0].slides.map { it.id }

    val reorderedBoard = ProsceniumEngine.reorderDraftPost(board, 0, 2)
    assertEquals(listOf("Claw Holding Cash", "Ornate Cash Register", "Sealed Envelope"), reorderedBoard.drafts.map { it.title })
    assertEquals(envSlidesBefore, reorderedBoard.drafts.last().slides.map { it.id })

    val envWithSwappedSlides = ProsceniumEngine.reorderSlideInPost(reorderedBoard.drafts.last(), 0, 1)
    assertEquals(envSlidesBefore.reversed(), envWithSwappedSlides.slides.map { it.id })
    // Board post order unaffected
    assertEquals(listOf("Claw Holding Cash", "Ornate Cash Register", "Sealed Envelope"), reorderedBoard.drafts.map { it.title })
  }

  @Test
  fun offlinePersistenceLongCaptionStaleRefreshAndExportBundleIntegrity() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CallilatheDatabase.getInstance(context)
    val assetRepo = AssetStorageRepository(context, db.assetDao(), db.fontDao())
    val repo1 = ProsceniumRepository(context, assetRepo)

    val longCaption = "Long editorial caption ".repeat(35).trim()
    var board = ProsceniumEngine.createDefaultProofBoard(linkedDocId = "doc_1", linkedDocUpdatedAt = 1000L)
    board = ProsceniumEngine.reorderDraftPost(board, 1, 0) // Claw first, Envelope second
    board = board.copy(
      activeStep = 3,
      drafts = board.drafts.map { p ->
        if (p.id == "draft_envelope") p.copy(caption = longCaption) else p
      },
    )
    repo1.saveBoard(board)

    // Simulated restart: fresh repository loads offline saved board
    val repo2 = ProsceniumRepository(context, assetRepo)
    val reloaded = repo2.loadOrCreateBoard()
    assertEquals(listOf("Claw Holding Cash", "Sealed Envelope", "Ornate Cash Register"), reloaded.drafts.map { it.title })
    val env = reloaded.drafts.first { it.id == "draft_envelope" }
    assertEquals(longCaption, env.caption)
    assertEquals(3, reloaded.activeStep)

    // Revision staleness & explicit refresh
    assertTrue(ProsceniumEngine.isPostRevisionStale(env, latestDocUpdatedAt = 2500L))
    val refreshed = ProsceniumEngine.refreshPostRevision(env, "doc_1", 2500L)
    assertFalse(ProsceniumEngine.isPostRevisionStale(refreshed, latestDocUpdatedAt = 2500L))

    // Export full local rehearsal ZIP (using low-memory bounded maxMediaEdge=256 and one missing source)
    val tmpDir = File(context.cacheDir, "m1_export_test_${System.nanoTime()}").apply { mkdirs() }
    val largeBmp = Bitmap.createBitmap(1600, 1600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
    try {
      val withMissing = reloaded.copy(
        drafts = reloaded.drafts.mapIndexed { idx, p ->
          if (idx == 0) p.copy(slides = p.slides.map { it.copy(assetSha256 = "missing_sha_xyz") })
          else if (idx == 2) p.copy(slides = p.slides.map { it.copy(assetSha256 = "large_sha_ok") })
          else p
        },
      )
      val outZip = File(tmpDir, "rehearsal.zip")
      val exportRes = repo2.exportRehearsalZipToFile(
        board = withMissing,
        destinationFile = outZip,
        maxMediaEdge = 256,
        bitmapProvider = { sha -> if (sha == "large_sha_ok") largeBmp else null },
      ).getOrThrow()

      assertTrue(exportRes.missingSourceWarnings.any { it.contains("missing_sha_xyz") })
      assertEquals(4, exportRes.mediaCount) // 1 + 2 slides + 1 = 4 media entries

      ZipFile(outZip).use { zf ->
        val names = zf.entries().toList().map { it.name }.sorted()
        assertTrue(names.contains("00_contact_sheet.png"))
        assertTrue(names.contains("captions_and_alt_text.txt"))
        assertTrue(names.contains("manifest.json"))
        val mediaNames = names.filter { it.startsWith("media/") }
        assertTrue(mediaNames[0].startsWith("media/01_"))
        assertTrue(mediaNames[1].startsWith("media/02_s01_"))
        assertTrue(mediaNames[2].startsWith("media/02_s02_"))
        assertTrue(mediaNames[3].startsWith("media/03_"))

        val captions = zf.getInputStream(zf.getEntry("captions_and_alt_text.txt")).readBytes().toString(Charsets.UTF_8)
        assertTrue(captions.contains(longCaption))
        assertTrue(captions.contains("NOT published"))

        val manifest = JSONObject(zf.getInputStream(zf.getEntry("manifest.json")).readBytes().toString(Charsets.UTF_8))
        assertEquals("MADE_LOCAL_EXPORT_NOT_PUBLISHED", manifest.getString("exportStatus"))
        assertEquals(1, manifest.getInt("schemaVersion"))
      }

      // Cancellation leaves pre-existing destination file untouched
      val protectedFile = File(tmpDir, "existing_export.zip").apply { writeText("ORIGINAL_EXPORT_DATA") }
      val job = launch {
        cancel(CancellationException("user cancelled"))
        repo2.exportRehearsalZipToFile(withMissing, protectedFile)
      }
      job.join()
      assertEquals("ORIGINAL_EXPORT_DATA", protectedFile.readText())
    } finally {
      if (!largeBmp.isRecycled) largeBmp.recycle()
      tmpDir.deleteRecursively()
    }
  }
}
