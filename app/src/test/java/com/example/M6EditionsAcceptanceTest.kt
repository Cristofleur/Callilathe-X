package com.example

import android.app.Application
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.M6EditionsRepository
import com.example.domain.editions.CompositionalGuideEngine
import com.example.domain.editions.EditionAndBatchEngine
import com.example.domain.editions.EvidenceAndPrivacyEngine
import com.example.domain.editions.PhotographCommissionEngine
import com.example.domain.editions.ReincarnationDiffEngine
import com.example.domain.editions.ReversibleFittingEngine
import com.example.domain.editions.SeventeenthProofEngine
import com.example.domain.model.AdjustmentTransferMode
import com.example.domain.model.AdvisoryTreatment
import com.example.domain.model.BatchRowStatus
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CorrespondenceAnchor
import com.example.domain.model.DocumentCodec
import com.example.domain.model.EditionBatchRow
import com.example.domain.model.EditionFormatKind
import com.example.domain.model.EvidenceStage
import com.example.domain.model.FittingOption
import com.example.domain.model.FittingTargetKind
import com.example.domain.model.FormGeometrySpec
import com.example.domain.model.FormVaultItem
import com.example.domain.model.ImageLayer
import com.example.domain.model.MaskOp
import com.example.domain.model.PrivacyCurtainConfig
import com.example.domain.model.ProofAxisKind
import com.example.domain.model.ProsceniumBoard
import com.example.domain.model.RoleMappingStatus
import com.example.domain.model.SemanticLayerRole
import com.example.domain.model.TextLayer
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class M6EditionsAcceptanceTest {

  private fun buildVanityCover(): CompositionDocument {
    val portrait = ImageLayer(
      name = "Primary Portrait",
      assetSha256 = "vanity_portrait_sha",
      sourceWidth = 3000,
      sourceHeight = 3000,
      centerX = 1500f,
      centerY = 1500f,
      baseWidth = 2800f,
      baseHeight = 2800f,
      maskOps = listOf(MaskOp.Invert),
    )
    val title = TextLayer(
      name = "Main Title",
      text = "THE PROLIFERATION OF VANITY",
      fontDisplayName = "Bodoni Moda",
      fontSizePx = 148f,
      colorArgb = 0xFFE7D7B5.toInt(),
      centerX = 1500f,
      centerY = 520f,
      boxWidth = 2400f,
    )
    val sig = TextLayer(
      name = "Artist Signature",
      text = "CRISTOFLEUR",
      fontDisplayName = "DM Sans",
      fontSizePx = 48f,
      colorArgb = 0xFFC8A477.toInt(),
      centerX = 1500f,
      centerY = 2760f,
      boxWidth = 1200f,
    )
    return CompositionDocument(
      title = "The Proliferation of Vanity",
      widthPx = 3000,
      heightPx = 3000,
      backgroundColorArgb = 0xFF100D14.toInt(),
      layers = listOf(portrait, title, sig),
      selectedLayerId = title.id,
    )
  }

  @Test
  fun m61_seventeenthProofProtectsPortraitAndSignatureAndSupportsCrossAxisMix() {
    val cover = buildVanityCover()
    val portraitId = cover.layers[0].id
    val sigId = cover.layers[2].id

    val sheet = SeventeenthProofEngine.generateSheet(
      source = cover,
      axisX = SeventeenthProofEngine.defaultAxis(ProofAxisKind.TYPOGRAPHY),
      axisY = SeventeenthProofEngine.defaultAxis(ProofAxisKind.MATERIAL),
      protectedLayerIds = setOf(portraitId, sigId),
      protectedProperties = setOf("primary_image", "signature"),
      seed = 17006L,
    )

    assertEquals("Must produce 1 original + 16 variations", 17, sheet.variants.size)
    assertTrue(sheet.variants.first().isOriginal)
    assertEquals(0, sheet.variants.first().cellIndex)

    // Determinism check: regenerating with same seed yields identical manifests & docs
    val sheet2 = SeventeenthProofEngine.generateSheet(
      source = cover,
      axisX = SeventeenthProofEngine.defaultAxis(ProofAxisKind.TYPOGRAPHY),
      axisY = SeventeenthProofEngine.defaultAxis(ProofAxisKind.MATERIAL),
      protectedLayerIds = setOf(portraitId, sigId),
      protectedProperties = setOf("primary_image", "signature"),
      seed = 17006L,
    )
    assertEquals(sheet.variants[6].documentJson, sheet2.variants[6].documentJson)

    // Protected primary portrait and signature stay untouched across all 16 variants
    sheet.variants.drop(1).forEach { v ->
      val decoded = DocumentCodec.decode(v.documentJson)!!
      val pLayer = decoded.layers[0] as ImageLayer
      val sLayer = decoded.layers[2] as TextLayer
      assertEquals("Primary image asset must stay protected", "vanity_portrait_sha", pLayer.assetSha256)
      assertEquals("Signature size must stay protected", 48f, sLayer.fontSizePx, 0.01f)
      assertTrue("Each variation must carry a change manifest", v.manifest.isNotEmpty())
      assertTrue("Protected signature skip must appear in manifest", v.manifest.any { it.protectedSkipped })
    }

    // Cherry-pick X from cell #3 (Monument 1.18x) and Y from cell #13 (Heavy Patina) into independent editable branch
    val mixed = SeventeenthProofEngine.promoteMixedSelection(sheet, xVariantCellIndex = 3, yVariantCellIndex = 13)!!
    assertNotEquals(cover.id, mixed.id)
    val mixedTitle = mixed.layers[1] as TextLayer
    assertTrue("Mixed title must inherit X-axis Monument scale", mixedTitle.fontSizePx > 160f)
    assertEquals("Untouched original remains unchanged", 148f, (cover.layers[1] as TextLayer).fontSizePx, 0.01f)
  }

  @Test
  fun m62_reincarnationDiffTransfersRelativeDeltaBlocksPrivateMasksAndSkipsMissingRoles() {
    val base = buildVanityCover()
    val modified = base.copy(
      layers = base.layers.map { l ->
        when {
          l is ImageLayer -> l.copy(
            assetSha256 = "different_private_sha",
            maskOps = listOf(MaskOp.Invert, MaskOp.Invert),
            adjustments = l.adjustments.copy(brightness = 80f, contrast = 125f),
          )
          l is TextLayer && l.name == "Main Title" -> l.copy(fontSizePx = 180f)
          else -> l
        }
      },
    )

    val report = ReincarnationDiffEngine.diffRevisions(base, modified)
    val brProp = report.changes.first { it.propertyKey == "image.brightness" }
    val maskProp = report.changes.first { it.propertyKey == "private.maskOps" }
    val assetProp = report.changes.first { it.propertyKey == "private.assetSha256" }
    val titleSizeProp = report.changes.first { it.propertyKey == "text.fontSizePx" }

    assertTrue("Private mask must be flagged", maskProp.isPrivateOrPersonal)
    assertFalse("Private mask must NOT be selected by default", maskProp.selectedByDefault)
    assertTrue("Private source asset must be flagged", assetProp.isPrivateOrPersonal)
    assertEquals(-20f, brProp.numericDelta ?: 0f, 0.01f)

    // Target 1: Has portrait (110 brightness baseline) and title -> test RELATIVE brightness (-20 => 90) & private mask block
    val target1 = CompositionDocument(
      title = "Target With Portrait",
      widthPx = 1080,
      heightPx = 1350,
      layers = listOf(
        ImageLayer(
          name = "Model Portrait",
          assetSha256 = "target_own_sha",
          sourceWidth = 1080,
          sourceHeight = 1350,
          centerX = 540f,
          centerY = 675f,
          baseWidth = 1080f,
          baseHeight = 1350f,
          adjustments = (base.layers[0] as ImageLayer).adjustments.copy(brightness = 110f),
        ),
        TextLayer(
          name = "Headline Title",
          text = "SECOND WORK",
          fontSizePx = 90f,
          centerX = 540f,
          centerY = 200f,
          boxWidth = 900f,
        ),
      ),
    )
    val res1 = ReincarnationDiffEngine.applySelectiveDelta(
      targetDoc = target1,
      donorDoc = modified,
      deltaReport = report,
      selectedPropertyIds = setOf(brProp.id, maskProp.id, assetProp.id, titleSizeProp.id),
      modesByPropertyId = mapOf(brProp.id to AdjustmentTransferMode.RELATIVE),
    )
    val outPortrait = res1.outputDocument.layers[0] as ImageLayer
    assertEquals("Relative -20 brightness applied to 110 should give 90", 90f, outPortrait.adjustments.brightness, 0.01f)
    assertEquals("Target asset SHA must NEVER be overwritten", "target_own_sha", outPortrait.assetSha256)
    assertTrue("Target masks must stay untouched", outPortrait.maskOps.isEmpty())
    assertEquals("Both private mask & private asset must be blocked", 2, res1.blockedPrivateCount)

    // Target 2: Missing Portrait role -> must visibly skip missing role
    val target2 = CompositionDocument(
      title = "Text Only Composition",
      widthPx = 1080,
      heightPx = 1080,
      layers = listOf(
        TextLayer(
          name = "Main Title",
          text = "PURE TYPE",
          fontSizePx = 100f,
          centerX = 540f,
          centerY = 540f,
          boxWidth = 900f,
        ),
      ),
    )
    val res2 = ReincarnationDiffEngine.applySelectiveDelta(
      targetDoc = target2,
      donorDoc = modified,
      deltaReport = report,
      selectedPropertyIds = setOf(brProp.id, titleSizeProp.id),
    )
    assertEquals(1, res2.skippedMissingCount)
    assertTrue(res2.mappingLog.any { it.status == RoleMappingStatus.SKIPPED_MISSING })
    assertEquals(180f, (res2.outputDocument.layers[0] as TextLayer).fontSizePx, 0.01f)
  }

  @Test
  fun m63_editionFormatsProsceniumBatchIsolationRetryAndPackageRoundTrip(): Unit = runBlocking {
    val cover = buildVanityCover()
    val provisional = EditionAndBatchEngine.createEdition(
      doc = cover,
      title = "The Proliferation of Vanity",
      artist = "Cristofleur",
      album = "ARMED ELEGANCE I",
      oneSentenceNote = "Seventeen mirrors in obsidian glass.",
      credits = "Photography: private@example.com",
      advisory = AdvisoryTreatment.EXPLICIT_TEXT,
      isPrivateRestricted = false,
      versionLabel = "v1 · Provisional Sleeve",
    )
    val withFormats = EditionAndBatchEngine.generateArtifacts(
      provisional,
      listOf(
        EditionFormatKind.PROVISIONAL_SLEEVE,
        EditionFormatKind.COUTURE_SLEEVE,
        EditionFormatKind.PORTRAIT_POST,
        EditionFormatKind.STORY,
        EditionFormatKind.LYRIC_ARTIFACT,
      ),
    )
    assertEquals(5, withFormats.artifacts.size)

    // Fork couture sibling without overwriting historical provisional edition
    val coutureSibling = EditionAndBatchEngine.forkSiblingEdition(withFormats, cover, "v2 · Couture Sleeve")
    assertEquals(withFormats.editionFamilyId, coutureSibling.editionFamilyId)
    assertNotEquals(withFormats.id, coutureSibling.id)
    assertEquals("v1 · Provisional Sleeve", withFormats.versionLabel)

    // Rehearse 3-post Proscenium sequence pinned to edition
    val board = EditionAndBatchEngine.buildProsceniumSequenceFromEdition(withFormats, ProsceniumBoard())
    assertEquals(3, board.drafts.size)
    assertTrue(board.drafts.all { it.isPinned && it.sourceDocumentId == withFormats.id })

    // Fault-isolated batch: 1 success, 1 title overflow, 1 missing asset, 1 cancelled
    val rows = listOf(
      EditionBatchRow(0, "VANITY I", "Cristofleur", "asset_ok", EditionFormatKind.PORTRAIT_POST),
      EditionBatchRow(1, "A VERY LONG OVERFLOWING TITLE THAT EXCEEDS ALLOWED BOX WIDTH", "Cristofleur", "asset_ok", EditionFormatKind.STORY),
      EditionBatchRow(2, "VANITY III", "Cristofleur", "asset_missing", EditionFormatKind.LYRIC_ARTIFACT),
      EditionBatchRow(3, "VANITY IV", "Cristofleur", "asset_ok", EditionFormatKind.PORTRAIT_POST),
    )
    val batch = EditionAndBatchEngine.runBatch(cover, rows, setOf("asset_ok"), maxTitleChars = 34, cancelAtRowIndex = 3)
    assertEquals(BatchRowStatus.SUCCESS, batch.rows[0].status)
    assertEquals(BatchRowStatus.OVERFLOW, batch.rows[1].status)
    assertEquals(BatchRowStatus.MISSING_ASSET, batch.rows[2].status)
    assertEquals(BatchRowStatus.CANCELLED, batch.rows[3].status)
    assertTrue(batch.cancelled)

    // Individual retry fixes row 1 without altering healthy row 0
    val retried = EditionAndBatchEngine.retrySingleRow(
      report = batch,
      rowIndex = 1,
      template = cover,
      availableAssetRefs = setOf("asset_ok"),
      updatedRow = batch.rows[1].copy(title = "VANITY II · SHORT"),
    )
    assertEquals(BatchRowStatus.SUCCESS, retried.rows[1].status)
    assertEquals(1, retried.rows[1].retryCount)
    assertEquals(batch.rows[0].outputDocumentJson, retried.rows[0].outputDocumentJson)

    // Contact sheet renders cleanly
    val sheetBmp = EditionAndBatchEngine.renderBatchContactSheet(retried)
    assertTrue(sheetBmp.width > 200 && sheetBmp.height > 100)
    sheetBmp.recycle()

    // Save and restore complete checksummed production package
    val app = ApplicationProvider.getApplicationContext<Application>()
    val repo1 = M6EditionsRepository(app)
    repo1.loadAll()
    repo1.updateState { it.copy(editions = listOf(withFormats, coutureSibling), batchReports = listOf(retried)) }
    val pkg = repo1.exportProductionPackage("Vanity Final Package")

    // Corrupted checksum must fail cleanly
    val tampered = pkg.replace("Vanity Final Package", "Vanity Final Package").replaceFirst("payloadSha256\":\"", "payloadSha256\":\"0000")
    assertTrue(M6EditionsRepository(app).restoreProductionPackage(tampered, mergeHistorical = false).isFailure)

    // Clean restore preserves both historical editions
    val repo2 = M6EditionsRepository(app)
    val restored = repo2.restoreProductionPackage(pkg, mergeHistorical = false)
    assertTrue(restored.isSuccess)
    assertEquals(2, restored.getOrThrow().editions.size)
    assertEquals("v1 · Provisional Sleeve", restored.getOrThrow().editions[0].versionLabel)
    assertEquals("v2 · Couture Sleeve", restored.getOrThrow().editions[1].versionLabel)
  }

  @Test
  fun m64_to_m67_guidesFittingCommissionEvidenceAndPrivacyCurtain() {
    val cover = buildVanityCover()

    // M6.4 Compositional Inheritance (separate from export by default)
    val tri = CompositionalGuideEngine.createInvertedTriangleGuide()
    assertFalse("Guide must NOT export by default", tri.includeInExport)
    val vaultGuide = CompositionalGuideEngine.deriveFromFormVault(FormVaultItem(name = "Sigil", geometry = FormGeometrySpec(presetId = "arm_1")))
    assertFalse(vaultGuide.includeInExport)
    val overlay = CompositionalGuideEngine.renderGuideOverlayBitmap(tri, 240, 240)
    assertEquals("Corners of transparent guide stay transparent", 0, Color.alpha(overlay.getPixel(0, 0)))
    overlay.recycle()

    // M6.5 Reversible Fitting restores exact original on cancel/reject
    val session = ReversibleFittingEngine.startSession(cover)
    val altDoc = cover.copy(backgroundColorArgb = 0xFF3A1020.toInt())
    val opt = FittingOption(targetKind = FittingTargetKind.COLOR, label = "Arterial Plum", previewDocumentJson = DocumentCodec.encode(altDoc), artDirectionNote = "Warmer evening velvet")
    val preview = ReversibleFittingEngine.previewOption(opt)!!
    assertEquals(0xFF3A1020.toInt(), preview.backgroundColorArgb)
    val restored = ReversibleFittingEngine.restoreOriginal(session)!!
    assertEquals(cover.backgroundColorArgb, restored.backgroundColorArgb)
    val branch = ReversibleFittingEngine.acceptToNamedBranch(opt, "Evening Plum Branch", "Hold for couture sleeve")
    assertEquals("Hold for couture sleeve", branch.artDirectionNote)

    // M6.6 Photograph to Commission transparent framing guide + protected anchor clip check
    val card = PhotographCommissionEngine.createAssignmentFromCover(cover, "Lace silhouette", "35° key", "Upper safe zone", "No flash")
    val framePng = PhotographCommissionEngine.renderTransparentFramingGuide(card, 320, 400)
    assertEquals(0, Color.alpha(framePng.getPixel(0, 0)))
    framePng.recycle()
    val exceptions = PhotographCommissionEngine.evaluateSessionAlignment(
      card.anchors,
      listOf(CorrespondenceAnchor(label = "Eyes", normX = 0.50f, normY = 0.02f, protectedFeature = true)),
    )
    assertTrue("Severe shift on protected Eyes must emit PROTECTED_CLIP", exceptions.any { it.anchorLabel == "Eyes" && it.severity == "PROTECTED_CLIP" })

    // M6.7 Archive of Evidence enforces non-empty refs & Privacy Curtain filters private editions + contacts
    val edPublic = EditionAndBatchEngine.createEdition(cover, "Public Work", "Cristofleur", credits = "agent@private.test", isPrivateRestricted = false)
    val edPrivate = EditionAndBatchEngine.createEdition(cover, "Client Proof", "Cristofleur", credits = "client@private.test", isPrivateRestricted = true)
    assertTrue("Blank evidence ref must be rejected", EvidenceAndPrivacyEngine.recordEvidence(edPublic, EvidenceStage.CONCEIVED, "  ").isFailure)
    val draftWitness = EvidenceAndPrivacyEngine.recordEvidence(edPublic, EvidenceStage.WITNESSED, "Studio critique #4", isDraftWitness = true).getOrThrow()
    assertTrue(draftWitness.isDraftWitness)
    assertNotEquals("Draft witness never relabels edition as Finished", EvidenceStage.FINISHED, edPublic.status)

    val presented = EvidenceAndPrivacyEngine.filterEditionsForPresentation(
      listOf(edPublic, edPrivate),
      PrivacyCurtainConfig(enabled = true, hideContactDetails = true),
    )
    assertEquals(1, presented.size)
    assertEquals("Public Work", presented[0].title)
    assertEquals("[Withheld by Privacy Curtain]", presented[0].credits)
  }
}
