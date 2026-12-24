package com.example.ui.screens.vestiary

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.FontEntity
import com.example.data.local.VaultAssetEntity
import com.example.domain.model.ArtworkIdentityKit
import com.example.domain.model.AuntieMameConfig
import com.example.domain.model.ChamberKey
import com.example.domain.model.CounterpointMode
import com.example.domain.model.LauncherIconAlias
import com.example.domain.model.SessionPreset
import com.example.domain.model.SnapshotRestoreScope
import com.example.domain.model.VestiaryDiagnostics
import com.example.domain.model.VestiaryImportReport
import com.example.domain.model.VestiaryState
import com.example.domain.model.Wardrobe
import com.example.domain.model.WorkspaceProfile
import com.example.domain.vestiary.VestiaryEngine
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.VelvetAtmosphereBackdrop

enum class VestiaryTab(val label: String) {
  PRESERVATION("WARDROBES"),
  CONSTITUTION("CONSTITUTION"),
  HERALDRY("HERALDRY"),
  ARCHITECTURE("ARCHITECTURE"),
  ATMOSPHERICS("ATMOSPHERICS"),
}

@Composable
fun VestiaryScreen(
  state: VestiaryState,
  fonts: List<FontEntity>,
  vaultAssets: List<VaultAssetEntity>,
  hasActiveDocument: Boolean,
  importReport: VestiaryImportReport?,
  assetInventoryCount: Int,
  onSelectWardrobe: (String) -> Unit,
  onStartFittingRoom: (String) -> Unit,
  onCommitFittingRoom: () -> Unit,
  onExitFittingRoom: () -> Unit,
  onDuplicateWardrobe: (Wardrobe, String) -> Unit,
  onRenameWardrobe: (String, String) -> Unit,
  onDeleteWardrobe: (String) -> Unit,
  onMutateWardrobe: (String, (Wardrobe) -> Wardrobe) -> Unit,
  onImportFontUris: (List<Uri>) -> Unit,
  onExtractPhotoPalette: (Uri, (List<Int>) -> Unit) -> Unit,
  onImportImageToVestiary: (Uri, (String, String) -> Unit) -> Unit,
  onImportSvgToVestiary: (Uri, (String) -> Unit) -> Unit,
  onUseActiveDocumentAsAsset: ((String) -> Unit) -> Unit,
  onUseVaultAssetInVestiary: (VaultAssetEntity, (String) -> Unit) -> Unit,
  onExportAdaptiveIconPng: (Uri) -> Unit,
  onRequestPinnedShortcut: (String) -> Unit,
  onApplyLauncherAlias: (LauncherIconAlias) -> Unit,
  onSelectWorkspace: (String) -> Unit,
  onDuplicateWorkspace: (String) -> Unit,
  onDeleteWorkspace: (String) -> Unit,
  onMutateWorkspace: ((WorkspaceProfile) -> WorkspaceProfile) -> Unit,
  onSelectIdentityKit: (String) -> Unit,
  onSaveSessionPreset: (SessionPreset) -> Unit,
  onApplySessionPreset: (SessionPreset, Boolean, Boolean, Boolean) -> Unit,
  onUpdateAuntieMame: ((AuntieMameConfig) -> AuntieMameConfig) -> Unit,
  onTriggerMameTestNow: () -> Unit,
  onAcceptMameProposal: () -> Unit,
  onVetoMameProposal: () -> Unit,
  onToggleNeutralLightLock: () -> Unit,
  onGenerateSeededVariation: (Long, Float, Boolean, Boolean) -> Unit,
  onApplyVariationCandidate: (Wardrobe) -> Unit,
  onClearEntranceOnly: () -> Unit,
  onGenerateCounterpoint: (CounterpointMode) -> Unit,
  onSeamstressInherit: (String, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
  onChameleonFromPhoto: (Uri) -> Unit,
  onImportAudio: (Uri, Boolean) -> Unit = { _, _ -> },
  onTestPlayAudio: (Boolean) -> Unit = {},
  onClearAudio: (Boolean) -> Unit = {},
  onSaveGlyphCollection: (String) -> Unit,
  onApplyGlyphCollection: (String) -> Unit,
  onDeleteGlyphCollection: (String) -> Unit,
  onSaveIdentityKit: (ArtworkIdentityKit) -> Unit,
  onDuplicateIdentityKit: (ArtworkIdentityKit) -> Unit,
  onDeleteIdentityKit: (String) -> Unit,
  onDeleteSessionPreset: (String) -> Unit,
  onSaveSnapshot: (String) -> Unit,
  onRestoreSnapshotSelective: (String, SnapshotRestoreScope) -> Unit,
  onDeleteSnapshot: (String) -> Unit,
  onSetWardrobeTags: (String, Set<String>) -> Unit,
  onTechniciansBypass: (Boolean) -> Unit,
  diagnostics: VestiaryDiagnostics,
  onExportWardrobeZip: (Uri) -> Unit,
  onInspectImportZip: (Uri) -> Unit,
  onCommitImport: () -> Unit,
  onDismissImportReport: () -> Unit,
  onEmergencyReset: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  var activeTab by remember { mutableStateOf(VestiaryTab.PRESERVATION) }
  var showLivingSpecimen by remember { mutableStateOf(false) }
  val wardrobe = state.displayedWardrobe
  val c = wardrobe.colors
  val isFittingRoom = state.fittingRoomWardrobeId != null
  val haptics = LocalHapticFeedback.current
  val pulseHaptic = {
    if (wardrobe.atmospherics.hapticsEnabled) {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
    ) {
      ChamberHeaderBar(
        chamberKey = ChamberKey.VESTIARY,
        defaultTitle = "THE VESTIARY",
        onBack = onBack,
        backContentDescription = stringResource(R.string.a11y_back),
        backTestTag = "vestiary_back_button",
      ) {
        ArmedActionButton(
          label = if (state.neutralLight.locked) "LIGHT ON" else "LIGHT",
          selected = state.neutralLight.isActive,
          onClick = onToggleNeutralLightLock,
          testTag = "vestiary_header_neutral_light",
        )
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      if (isFittingRoom) {
        Surface(
          color = Color(c.accentPrimary).copy(alpha = 0.18f),
          border = BorderStroke(1.dp, Color(c.accentPrimary)),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("FITTING ROOM: ${wardrobe.name}", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
            ArmedActionButton(label = "KEEP", accent = true, onClick = onCommitFittingRoom)
            Spacer(Modifier.padding(4.dp))
            ArmedActionButton(label = "EXIT", onClick = onExitFittingRoom)
          }
        }
      }

      // Tab Strip
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        VestiaryTab.entries.forEach { tab ->
          ArmedActionButton(
            label = tab.label,
            selected = activeTab == tab,
            accent = activeTab == tab,
            onClick = {
              pulseHaptic()
              activeTab = tab
            },
            testTag = "vestiary_tab_${tab.name.lowercase()}",
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        VestiaryLivePreviews(wardrobe = wardrobe)

        when (activeTab) {
          VestiaryTab.PRESERVATION -> VestiaryPreservationTab(
            state = state,
            importReport = importReport,
            assetInventoryCount = assetInventoryCount,
            onSelectWardrobe = { id ->
              pulseHaptic()
              onSelectWardrobe(id)
            },
            onStartFittingRoom = { id ->
              pulseHaptic()
              onStartFittingRoom(id)
            },
            onDuplicateWardrobe = onDuplicateWardrobe,
            onRenameWardrobe = onRenameWardrobe,
            onDeleteWardrobe = onDeleteWardrobe,
            onSaveSnapshot = onSaveSnapshot,
            onRestoreSnapshotSelective = onRestoreSnapshotSelective,
            onDeleteSnapshot = onDeleteSnapshot,
            onSetWardrobeTags = onSetWardrobeTags,
            onOpenLivingSpecimen = { showLivingSpecimen = true },
            onTechniciansBypass = onTechniciansBypass,
            diagnostics = diagnostics,
            onExportWardrobeZip = onExportWardrobeZip,
            onInspectImportZip = onInspectImportZip,
            onCommitImport = onCommitImport,
            onDismissImportReport = onDismissImportReport,
            onEmergencyReset = onEmergencyReset,
          )
          VestiaryTab.CONSTITUTION -> VestiaryConstitutionTab(
            wardrobe = wardrobe,
            fonts = fonts,
            isProtected = wardrobe.isProtectedBuiltIn,
            onMutateWardrobe = onMutateWardrobe,
            onImportFontUris = onImportFontUris,
            onExtractPhotoPalette = onExtractPhotoPalette,
            onImportImageToVestiary = onImportImageToVestiary,
            onDuplicateFirst = { onDuplicateWardrobe(wardrobe, "${wardrobe.name} Custom") },
            onGenerateCounterpoint = { mode ->
              pulseHaptic()
              onGenerateCounterpoint(mode)
            },
          )
          VestiaryTab.HERALDRY -> VestiaryHeraldryTab(
            wardrobe = wardrobe,
            glyphCollections = state.glyphCollections,
            vaultAssets = vaultAssets,
            hasActiveDocument = hasActiveDocument,
            isProtected = wardrobe.isProtectedBuiltIn,
            onMutateWardrobe = onMutateWardrobe,
            onImportImageToVestiary = onImportImageToVestiary,
            onImportSvgToVestiary = onImportSvgToVestiary,
            onUseActiveDocumentAsAsset = onUseActiveDocumentAsAsset,
            onUseVaultAssetInVestiary = onUseVaultAssetInVestiary,
            onSaveGlyphCollection = onSaveGlyphCollection,
            onApplyGlyphCollection = onApplyGlyphCollection,
            onDeleteGlyphCollection = onDeleteGlyphCollection,
            onExportAdaptiveIconPng = onExportAdaptiveIconPng,
            onRequestPinnedShortcut = onRequestPinnedShortcut,
            onApplyLauncherAlias = onApplyLauncherAlias,
          )
          VestiaryTab.ARCHITECTURE -> VestiaryArchitectureTab(
            state = state,
            onSelectWorkspace = onSelectWorkspace,
            onDuplicateWorkspace = onDuplicateWorkspace,
            onDeleteWorkspace = onDeleteWorkspace,
            onMutateWorkspace = onMutateWorkspace,
            onSelectIdentityKit = onSelectIdentityKit,
            onSaveIdentityKit = onSaveIdentityKit,
            onDuplicateIdentityKit = onDuplicateIdentityKit,
            onDeleteIdentityKit = onDeleteIdentityKit,
            onSaveSessionPreset = onSaveSessionPreset,
            onApplySessionPreset = onApplySessionPreset,
            onDeleteSessionPreset = onDeleteSessionPreset,
          )
          VestiaryTab.ATMOSPHERICS -> VestiaryAtmosphericsTab(
            state = state,
            isProtected = wardrobe.isProtectedBuiltIn,
            onMutateWardrobe = onMutateWardrobe,
            onUpdateAuntieMame = onUpdateAuntieMame,
            onTriggerMameTestNow = onTriggerMameTestNow,
            onToggleNeutralLightLock = onToggleNeutralLightLock,
            onGenerateSeededVariation = onGenerateSeededVariation,
            onApplyVariationCandidate = onApplyVariationCandidate,
            onClearEntranceOnly = onClearEntranceOnly,
            onSeamstressInherit = onSeamstressInherit,
            onChameleonFromPhoto = onChameleonFromPhoto,
            onImportAudio = onImportAudio,
            onTestPlayAudio = onTestPlayAudio,
            onClearAudio = onClearAudio,
          )
        }
      }
    }
  }

  val proposal = state.pendingMameProposal
  if (proposal != null) {
    val target = state.wardrobes.firstOrNull { it.id == proposal.targetWardrobeId }
    AlertDialog(
      onDismissRequest = onVetoMameProposal,
      containerColor = Color(c.panelElevated),
      title = { Text("AUNTIE MAME PROPOSAL", fontFamily = DmMonoFamily, fontSize = 13.sp, color = Color(c.textPrimary)) },
      text = {
        Text(
          "${proposal.reason}\nTarget interior: ${target?.name ?: "Unknown"}\nArtwork pixels & project state will not change.",
          fontFamily = DmSansFamily,
          fontSize = 13.sp,
          color = Color(c.textSecondary),
        )
      },
      confirmButton = {
        TextButton(onClick = onAcceptMameProposal, modifier = Modifier.testTag("mame_accept_button")) {
          Text("WEAR", fontFamily = DmMonoFamily, color = Color(c.accentPrimary))
        }
      },
      dismissButton = {
        TextButton(onClick = onVetoMameProposal, modifier = Modifier.testTag("mame_veto_button")) {
          Text("VETO", fontFamily = DmMonoFamily, color = Color(c.textSecondary))
        }
      },
    )
  }

  if (showLivingSpecimen) {
    VestiaryLivingSpecimenDialog(
      wardrobe = wardrobe,
      onDismiss = { showLivingSpecimen = false },
    )
  }
}
