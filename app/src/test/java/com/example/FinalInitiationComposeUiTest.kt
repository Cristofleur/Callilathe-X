package com.example

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.domain.formphantom.GeometryFoundryEngine
import com.example.domain.manual.FieldManualContent
import com.example.domain.manual.FieldManualDemoFactory
import com.example.domain.model.ChamberKey
import com.example.domain.model.CompositionDocument
import com.example.domain.model.FormPhantomCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.M6StudioState
import com.example.domain.model.PhantomShadowSpec
import com.example.domain.model.ProofAxisKind
import com.example.ui.screens.editions.M6EditionsStudioScreen
import com.example.ui.screens.editions.M6Tab
import com.example.ui.screens.formphantom.FormPhantomScreen
import com.example.ui.screens.formphantom.FormPhantomTab
import com.example.ui.screens.manual.FieldManualScreen
import com.example.ui.theme.CallilatheXTheme
import com.example.ui.theme.ChamberIdentityProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w360dp-h800dp-xhdpi")
class FinalInitiationComposeUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun assertVerticallySeparated(labelA: String, tagA: String, labelB: String, tagB: String) {
    composeTestRule.onNodeWithTag(tagB).performScrollTo()
    val nodeA = composeTestRule.onNodeWithTag(tagA).fetchSemanticsNode()
    val nodeB = composeTestRule.onNodeWithTag(tagB).fetchSemanticsNode()
    val a = Rect(
      left = nodeA.positionInRoot.x,
      top = nodeA.positionInRoot.y,
      right = nodeA.positionInRoot.x + nodeA.size.width,
      bottom = nodeA.positionInRoot.y + nodeA.size.height,
    )
    val b = Rect(
      left = nodeB.positionInRoot.x,
      top = nodeB.positionInRoot.y,
      right = nodeB.positionInRoot.x + nodeB.size.width,
      bottom = nodeB.positionInRoot.y + nodeB.size.height,
    )
    assertTrue("$labelA must have positive layout bounds ($a)", a.width > 0f && a.height > 0f)
    assertTrue("$labelB must have positive layout bounds ($b)", b.width > 0f && b.height > 0f)
    assertFalse(
      "$labelA ($a) must NOT overlap $labelB ($b)",
      a.overlaps(b),
    )
    assertTrue(
      "$labelA bottom (${a.bottom}) must sit at or above $labelB top (${b.top})",
      a.bottom <= b.top + 1.5f,
    )
  }

  private fun sampleImageDoc(): CompositionDocument {
    val img = ImageLayer(
      name = "42080 Copy",
      assetSha256 = "sample_sha",
      sourceWidth = 1080,
      sourceHeight = 1350,
      centerX = 540f,
      centerY = 675f,
      baseWidth = 1080f,
      baseHeight = 1350f,
    )
    return CompositionDocument(
      title = "42080 Copy",
      widthPx = 1080,
      heightPx = 1350,
      layers = listOf(img),
      selectedLayerId = img.id,
    )
  }

  @Test
  fun editions17thProof_correctHeaderAndZeroOverlapAndGenerates() {
    var generated = false
    var openedDiff = false
    var seenAxisX: ProofAxisKind? = null

    composeTestRule.setContent {
      CallilatheXTheme(darkTheme = true) {
        ChamberIdentityProvider(ChamberKey.EDITIONS_STUDIO) {
          M6EditionsStudioScreen(
            activeDocument = sampleImageDoc(),
            state = M6StudioState(),
            formVaultItems = emptyList(),
            resolvePreviewBitmap = { null },
            resolveTypeface = { null },
            defaultDisplayTypeface = null,
            onGenerateProofSheet = { x, _, _ ->
              generated = true
              seenAxisX = x
            },
            onPromoteProofCell = { _, _ -> },
            onPromoteMixedProof = { _, _, _ -> },
            onCreateEdition = { _, _, _, _, _, _, _ -> },
            onForkCoutureSibling = {},
            onGenerateEditionFormats = { _, _ -> },
            onSendEditionToProscenium = {},
            onRunSampleBatch = {},
            onRetryBatchRow = { _, _ -> },
            onDeriveGuideFromVault = {},
            onDeriveGuideFromActiveDoc = {},
            onApplyGuideToActiveDoc = {},
            onToggleGuideInExport = {},
            onCreateCommissionCard = { _, _, _, _ -> },
            onAcceptFittingBranch = { _, _, _ -> },
            onRecordEvidence = { _, _, _, _, _ -> },
            onToggleRediscovery = {},
            onUpdatePrivacyCurtain = {},
            onExportProductionPackage = {},
            onOpenReincarnationDiff = { openedDiff = true },
            onBack = {},
            initialTab = M6Tab.PROOF17,
          )
        }
      }
    }

    // Header MUST read EDITIONS & REINCARNATION (NOT ARCHIVE)
    composeTestRule.onNodeWithText("EDITIONS & REINCARNATION", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("ARCHIVE", ignoreCase = false).assertDoesNotExist()

    assertVerticallySeparated("seed_input", "m6_seed_input", "generate_17_btn", "m6_generate_17_btn")
    assertVerticallySeparated("generate_17_btn", "m6_generate_17_btn", "open_reincarnation_btn", "m6_open_reincarnation_btn")

    // Interactive taps fire real callbacks
    composeTestRule.onNodeWithTag("m6_generate_17_btn").performScrollTo().performClick()
    assertTrue("Tapping GENERATE 17 PROOFS must invoke handler", generated)
    assertEquals(ProofAxisKind.TYPOGRAPHY, seenAxisX)

    composeTestRule.onNodeWithTag("m6_open_reincarnation_btn").performScrollTo().performClick()
    assertTrue("Tapping OPEN REINCARNATION DIFF must invoke handler", openedDiff)
  }

  @Test
  fun editionsEvidence_compact320dpAndLargeFontScale_zeroOverlap() {
    composeTestRule.setContent {
      val baseDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.4f)) {
        CallilatheXTheme(darkTheme = true) {
          ChamberIdentityProvider(ChamberKey.EDITIONS_STUDIO) {
            var state by remember { mutableStateOf(M6StudioState()) }
            Box(modifier = Modifier.width(320.dp)) {
              M6EditionsStudioScreen(
                activeDocument = sampleImageDoc(),
                state = state,
                formVaultItems = emptyList(),
                resolvePreviewBitmap = { null },
                resolveTypeface = { null },
                defaultDisplayTypeface = null,
                onGenerateProofSheet = { _, _, _ -> },
                onPromoteProofCell = { _, _ -> },
                onPromoteMixedProof = { _, _, _ -> },
                onCreateEdition = { _, _, _, _, _, _, _ -> },
                onForkCoutureSibling = {},
                onGenerateEditionFormats = { _, _ -> },
                onSendEditionToProscenium = {},
                onRunSampleBatch = {},
                onRetryBatchRow = { _, _ -> },
                onDeriveGuideFromVault = {},
                onDeriveGuideFromActiveDoc = {},
                onApplyGuideToActiveDoc = {},
                onToggleGuideInExport = {},
                onCreateCommissionCard = { _, _, _, _ -> },
                onAcceptFittingBranch = { _, _, _ -> },
                onRecordEvidence = { _, _, _, _, _ -> },
                onToggleRediscovery = { state = state.copy(rediscoveryEnabled = it) },
                onUpdatePrivacyCurtain = { state = state.copy(privacyCurtain = it) },
                onExportProductionPackage = {},
                onOpenReincarnationDiff = {},
                onBack = {},
                initialTab = M6Tab.EVIDENCE,
              )
            }
          }
        }
      }
    }

    assertVerticallySeparated("privacy_switch", "m6_privacy_switch_row", "rediscovery_switch", "m6_rediscovery_switch_row")
    assertVerticallySeparated("rediscovery_switch", "m6_rediscovery_switch_row", "stage_row", "m6_evidence_stage_row")
    assertVerticallySeparated("stage_row", "m6_evidence_stage_row", "ev_ref_input", "m6_ev_ref_input")
    assertVerticallySeparated("ev_ref_input", "m6_ev_ref_input", "ev_notes_input", "m6_ev_notes_input")
    assertVerticallySeparated("ev_notes_input", "m6_ev_notes_input", "record_evidence_btn", "m6_record_evidence_btn")

    // Privacy Curtain switch updates header honestly
    composeTestRule.onNodeWithTag("m6_privacy_curtain_switch").performScrollTo().performClick()
    composeTestRule.onNodeWithText("PRESENTATION · PRIVACY CURTAIN", substring = true).assertIsDisplayed()
  }

  @Test
  fun formPhantomGeometry_correctHeaderExplainsImageSelectionAndSeparatesSvg() {
    var addedPresetId: String? = null

    composeTestRule.setContent {
      CallilatheXTheme(darkTheme = true) {
        ChamberIdentityProvider(ChamberKey.FORM_PHANTOM) {
          FormPhantomScreen(
            activeDocument = sampleImageDoc(),
            formVaultItems = emptyList(),
            materialRecipes = emptyList(),
            palettes = emptyList(),
            bitmapGeneration = 0,
            resolvePreviewBitmap = { null },
            resolveTypeface = { null },
            defaultDisplayTypeface = null,
            onAddPresetLayer = { addedPresetId = it.id },
            onUpdateShapeGeometry = {},
            onUpdateShapeFillAndStroke = { _, _, _ -> },
            onConvertToVector = {},
            onRevertToParametric = {},
            onApplyBooleanOp = {},
            onImportSvg = {},
            onSaveToFormVault = {},
            onInsertFormVaultItem = {},
            onDeleteFormVaultItem = {},
            onApplyMaterialRecipeToShape = {},
            onUpdateShadows = {},
            onDetachShadowToLayer = {},
            onBack = {},
            initialTab = FormPhantomTab.GEOMETRY,
          )
        }
      }
    }

    composeTestRule.onNodeWithText("FORM & PHANTOM", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("MATERIAL FOUNDRY", ignoreCase = false).assertDoesNotExist()
    composeTestRule.onNodeWithTag("fp_geometry_selection_hint").assertIsDisplayed()
    val stageBefore = composeTestRule.onNodeWithTag("fp_preview_stage").fetchSemanticsNode()
    val stageOrigin = stageBefore.positionInRoot
    val stageSize = stageBefore.size

    assertVerticallySeparated("preset_search", "fp_preset_search", "category_row", "fp_category_row")
    assertVerticallySeparated("category_row", "fp_category_row", "preset_gallery", "fp_preset_gallery")
    assertVerticallySeparated("svg_input", "fp_svg_input", "svg_import_btn", "fp_svg_import_btn")
    val stageAfter = composeTestRule.onNodeWithTag("fp_preview_stage").fetchSemanticsNode()
    assertEquals("Scrolling controls must not move artwork", stageOrigin, stageAfter.positionInRoot)
    assertEquals("Scrolling controls must not resize artwork", stageSize, stageAfter.size)
    composeTestRule.onNodeWithTag("fp_tab_phantom").performClick()
    composeTestRule.onNodeWithTag("fp_phantom_empty_state").assertIsDisplayed()
    composeTestRule.onNodeWithTag("fp_tab_geometry").performClick()
    composeTestRule.onNodeWithTag("fp_geometry_selection_hint").assertIsDisplayed()

    // Inserting a preset while IMAGE is selected works cleanly
    val firstPreset = GeometryFoundryEngine.PRESETS.first()
    composeTestRule.onNodeWithTag("fp_preset_${firstPreset.id}").performScrollTo().performClick()
    assertEquals(firstPreset.id, addedPresetId)
  }

  @Test
  fun formPhantomShadow_emptyStateThenAddCastDuplicateAndDelete() {
    var latestShadows: List<PhantomShadowSpec> = emptyList()

    composeTestRule.setContent {
      CallilatheXTheme(darkTheme = true) {
        ChamberIdentityProvider(ChamberKey.FORM_PHANTOM) {
          var doc by remember { mutableStateOf(sampleImageDoc()) }
          FormPhantomScreen(
            activeDocument = doc,
            formVaultItems = emptyList(),
            materialRecipes = emptyList(),
            palettes = emptyList(),
            bitmapGeneration = 0,
            resolvePreviewBitmap = { null },
            resolveTypeface = { null },
            defaultDisplayTypeface = null,
            onAddPresetLayer = {},
            onUpdateShapeGeometry = {},
            onUpdateShapeFillAndStroke = { _, _, _ -> },
            onConvertToVector = {},
            onRevertToParametric = {},
            onApplyBooleanOp = {},
            onImportSvg = {},
            onSaveToFormVault = {},
            onInsertFormVaultItem = {},
            onDeleteFormVaultItem = {},
            onApplyMaterialRecipeToShape = {},
            onUpdateShadows = { list ->
              latestShadows = list
              val updated = doc.selectedLayer?.let { FormPhantomCodec.writeShadows(it, list) }
              if (updated != null) {
                doc = doc.copy(layers = doc.layers.map { if (it.id == updated.id) updated else it })
              }
            },
            onDetachShadowToLayer = {},
            onBack = {},
            initialTab = FormPhantomTab.PHANTOM,
          )
        }
      }
    }

    composeTestRule.onNodeWithText("No shadows yet. Add a shadow to the selected layer.").assertIsDisplayed()
    assertVerticallySeparated("shadow_add_row", "fp_shadow_add_row", "phantom_empty_state", "fp_phantom_empty_state")

    // Tap + CAST and confirm real shadow creation + visible controls
    composeTestRule.onNodeWithTag("fp_add_shadow_directional_cast").performClick()
    assertEquals(1, latestShadows.size)
    val castId = latestShadows.first().id
    composeTestRule.onNodeWithTag("fp_shadow_item_$castId").assertIsDisplayed()
    composeTestRule.onNodeWithTag("fp_shadow_handle_pad").performScrollTo().assertIsDisplayed()

    // Duplicate creates 2nd independent shadow
    composeTestRule.onNodeWithTag("fp_dup_shadow_$castId").performScrollTo().performClick()
    assertEquals(2, latestShadows.size)

    // Delete removes original
    composeTestRule.onNodeWithTag("fp_del_shadow_$castId").performScrollTo().performClick()
    assertEquals(1, latestShadows.size)
  }

  @Test
  fun fieldManual_offlineSearchAndExportsAndSyntheticAlphaDemo() {
    var loadedDemoId: String? = null
    var returnedFromHelp = false
    composeTestRule.setContent {
      CallilatheXTheme(darkTheme = true) {
        ChamberIdentityProvider(ChamberKey.FIELD_MANUAL) {
          FieldManualScreen(
            initialTopicId = "phantom",
            hasActiveProject = true,
            onOpenTarget = {},
            onLoadDemo = { id, _, _ -> loadedDemoId = id },
            onBack = { returnedFromHelp = true },
          )
        }
      }
    }

    composeTestRule.onNodeWithText("FIELD MANUAL", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("manual_contextual_topic").assertIsDisplayed()
    composeTestRule.onNodeWithTag("manual_return_to_tool").assertIsDisplayed().performClick()
    assertTrue("Return to previous screen must invoke back handler", returnedFromHelp)
    composeTestRule.onNodeWithTag("manual_topic_phantom").assertIsDisplayed()
    composeTestRule.onNodeWithTag("manual_load_demo_cutout_shadow").performScrollTo().performClick()
    assertEquals("demo_cutout_shadow", loadedDemoId)

    // Search narrows offline results accurately
    composeTestRule.onNodeWithTag("manual_search_input").performScrollTo().performTextInput("backup")
    composeTestRule.onNodeWithTag("manual_topic_export").performScrollTo().assertIsDisplayed()

    // Synthetic cutout PNG actually has transparent corners AND an interior transparent hole
    val emblemBytes = FieldManualDemoFactory.buildTransparentEmblemPngBytes(256)
    val emblem = BitmapFactory.decodeByteArray(emblemBytes, 0, emblemBytes.size)
    assertEquals("Corner must be transparent", 0, Color.alpha(emblem.getPixel(0, 0)))
    assertEquals("Interior arch hole must be transparent", 0, Color.alpha(emblem.getPixel(128, 112)))
    emblem.recycle()

    // Exports include exact version & all topics
    val md = FieldManualContent.exportToMarkdown()
    val html = FieldManualContent.exportToHtml()
    assertTrue(md.contains("24.0-final"))
    assertTrue(html.contains("24.0-final"))
    assertTrue(md.contains("Phantom Shadow Atelier"))
    assertTrue(html.contains("The 17th Proof"))
  }
}
