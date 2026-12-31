package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.ChamberKey
import com.example.domain.model.ImageLayer
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import com.example.domain.model.TransitionStyle
import com.example.domain.vestiary.VestiaryEngine
import com.example.ui.AppScreen
import com.example.ui.CallilatheViewModel
import com.example.ui.components.CommandDrawerSheet
import com.example.ui.components.LocalUniversalColorLab
import com.example.ui.components.UniversalColorLabHost
import androidx.compose.runtime.CompositionLocalProvider
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.AutomaticDissectionScreen
import com.example.ui.screens.ExperimentalLabScreen
import com.example.ui.screens.FontFoundryScreen
import com.example.ui.screens.GenesisScreen
import com.example.ui.screens.IdentityAutomationScreen
import com.example.ui.screens.MaterialFoundryScreen
import com.example.ui.screens.MaterialVaultScreen
import com.example.ui.screens.MultiplicationScreen
import com.example.ui.screens.PersonalizationScreen
import com.example.ui.screens.PreservationScreen
import com.example.ui.screens.ProsceniumScreen
import com.example.ui.screens.ReincarnationScreen
import com.example.ui.screens.SpecimenChamberScreen
import com.example.ui.screens.ThresholdScreen
import com.example.ui.screens.WorkflowStudioScreen
import com.example.ui.screens.WorkstationScreen
import com.example.ui.screens.vestiary.VestiaryScreen
import com.example.ui.screens.darkroom.DarkroomSupremeScreen
import com.example.ui.screens.typeatelier.TypeAtelierScreen
import com.example.ui.screens.formphantom.FormPhantomScreen
import com.example.ui.screens.editions.M6EditionsStudioScreen
import com.example.ui.screens.manual.FieldManualScreen
import com.example.ui.theme.CallilatheXTheme
import com.example.ui.theme.ChamberIdentityProvider
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalOpenFieldManual

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    setContent {
      CallilatheAppRoot()
    }
  }
}

@Composable
fun CallilatheAppRoot(viewModel: CallilatheViewModel = viewModel()) {
  val personalization by viewModel.personalization.collectAsStateWithLifecycle()
  val vestiaryState by viewModel.vestiaryState.collectAsStateWithLifecycle()
  val universalColorState by viewModel.universalColorState.collectAsStateWithLifecycle()
  val colorLabHost = remember(universalColorState) {
    UniversalColorLabHost(
      recentColorsArgb = universalColorState.recentColorsArgb,
      resolveSampleBitmap = viewModel::resolveUniversalSampleBitmap,
      onRecordRecentColor = viewModel::recordUniversalRecentColor,
      onSaveToPersonalPalette = viewModel::saveUniversalColorToPalette,
    )
  }
  CallilatheXTheme(
    darkTheme = true,
    personalization = personalization,
    vestiaryState = vestiaryState,
    assetBitmapResolver = viewModel::resolveVestiaryBitmap,
    typefaceResolver = viewModel::resolveTypeface,
  ) {
    CompositionLocalProvider(
      LocalUniversalColorLab provides colorLabHost,
      LocalOpenFieldManual provides { topicId -> viewModel.openFieldManual(topicId) },
    ) {
      CallilatheApp(viewModel = viewModel)
    }
  }
}

@Composable
fun CallilatheApp(viewModel: CallilatheViewModel) {
  val screen by viewModel.screen.collectAsStateWithLifecycle()
  val manualVisible by viewModel.fieldManualVisible.collectAsStateWithLifecycle()
  val manualTopic by viewModel.fieldManualTopicId.collectAsStateWithLifecycle()
  val formPhantomTab by viewModel.formPhantomTab.collectAsStateWithLifecycle()
  val editionsTab by viewModel.editionsTab.collectAsStateWithLifecycle()
  val projects by viewModel.projects.collectAsStateWithLifecycle()
  val fonts by viewModel.fonts.collectAsStateWithLifecycle()
  val lastActiveId by viewModel.lastActiveProjectId.collectAsStateWithLifecycle()
  val activeDoc by viewModel.activeDocument.collectAsStateWithLifecycle()
  val viewport by viewModel.viewport.collectAsStateWithLifecycle()
  val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
  val transformSubTab by viewModel.transformSubTab.collectAsStateWithLifecycle()
  val interactionMode by viewModel.interactionMode.collectAsStateWithLifecycle()
  val maskBrush by viewModel.maskBrush.collectAsStateWithLifecycle()
  val pendingPolygonPoints by viewModel.pendingPolygonPoints.collectAsStateWithLifecycle()
  val beforeAfterRaw by viewModel.beforeAfterRaw.collectAsStateWithLifecycle()
  val sampledColorArgb by viewModel.sampledColorArgb.collectAsStateWithLifecycle()
  val eyedropperSourceOnly by viewModel.eyedropperSourceOnly.collectAsStateWithLifecycle()
  val palettes by viewModel.palettes.collectAsStateWithLifecycle()
  val chromaticRecipes by viewModel.chromaticRecipes.collectAsStateWithLifecycle()
  val sorceryPresets by viewModel.sorceryPresets.collectAsStateWithLifecycle()
  val vaultAssets by viewModel.vaultAssets.collectAsStateWithLifecycle()
  val brandKits by viewModel.brandKits.collectAsStateWithLifecycle()
  val effectStacks by viewModel.effectStacks.collectAsStateWithLifecycle()
  val activeBook by viewModel.activeBook.collectAsStateWithLifecycle()
  val checkpoints by viewModel.checkpoints.collectAsStateWithLifecycle()
  val personalization by viewModel.personalization.collectAsStateWithLifecycle()
  val autoDissectionQueue by viewModel.autoDissectionQueue.collectAsStateWithLifecycle()
  val dryRunReport by viewModel.dryRunReport.collectAsStateWithLifecycle()
  val hasPendingImportJson by viewModel.hasPendingImportJson.collectAsStateWithLifecycle()
  val storageBreakdown by viewModel.storageBreakdown.collectAsStateWithLifecycle()
  val integritySummary by viewModel.integritySummary.collectAsStateWithLifecycle()
  val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
  val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val bitmapGeneration by viewModel.bitmapGeneration.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
  val identityKits by viewModel.identityKits.collectAsStateWithLifecycle()
  val reincarnations by viewModel.reincarnations.collectAsStateWithLifecycle()
  val specimenItems by viewModel.specimenItems.collectAsStateWithLifecycle()
  val customBrushes by viewModel.customBrushes.collectAsStateWithLifecycle()
  val historyBranches by viewModel.historyBranches.collectAsStateWithLifecycle()
  val gesturePrefs by viewModel.gesturePrefs.collectAsStateWithLifecycle()
  val inspectionMode by viewModel.inspectionMode.collectAsStateWithLifecycle()
  val prosceniumBoard by viewModel.prosceniumBoard.collectAsStateWithLifecycle()
  val vestiaryState by viewModel.vestiaryState.collectAsStateWithLifecycle()
  val vestiaryImportReport by viewModel.vestiaryImportReport.collectAsStateWithLifecycle()
  val vestiaryAssetCount by viewModel.vestiaryAssetCount.collectAsStateWithLifecycle()
  val darkroomSession by viewModel.darkroomSession.collectAsStateWithLifecycle()
  val materialLibrary by viewModel.materialLibrary.collectAsStateWithLifecycle()
  val typeAtelierLibrary by viewModel.typeAtelierLibrary.collectAsStateWithLifecycle()
  val formVaultItems by viewModel.formVaultItems.collectAsStateWithLifecycle()
  val m6State by viewModel.m6State.collectAsStateWithLifecycle()

  var commandDrawerOpen by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val lifecycleOwner = LocalLifecycleOwner.current

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
        viewModel.flushAutosaveNow()
      }
      if (event == Lifecycle.Event.ON_STOP) {
        viewModel.stopAndReleaseVestiaryAudio()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
    viewModel.clearStatusMessage()
  }

  val activeWardrobeColors = LocalActiveWardrobe.current.colors
  val activeAtmospherics = vestiaryState.displayedWardrobe.atmospherics
  val transitionDurationMs = remember(activeAtmospherics.transitionStyle, activeAtmospherics.reducedMotion) {
    if (activeAtmospherics.reducedMotion) {
      0
    } else {
      when (activeAtmospherics.transitionStyle) {
        TransitionStyle.INSTANT -> 0
        TransitionStyle.CRISP -> 140
        TransitionStyle.SILK_FADE -> 360
      }
    }
  }
  val fontShaSet = remember(fonts) { fonts.map { it.sha256 }.toSet() }
  val vestiaryDiagnostics = remember(vestiaryState, vestiaryAssetCount, fontShaSet) {
    VestiaryEngine.computeDiagnostics(
      state = vestiaryState,
      storedAssetCount = vestiaryAssetCount,
      fontExists = { sha -> sha in fontShaSet },
    )
  }

  Scaffold(
    containerColor = androidx.compose.ui.graphics.Color(activeWardrobeColors.background),
    snackbarHost = {
      SnackbarHost(hostState = snackbarHostState) { data ->
        Snackbar(
          snackbarData = data,
          containerColor = androidx.compose.ui.graphics.Color(activeWardrobeColors.panelElevated),
          contentColor = androidx.compose.ui.graphics.Color(activeWardrobeColors.textPrimary),
        )
      }
    },
  ) { innerPadding ->
    @Suppress("UNUSED_VARIABLE")
    val ignored = innerPadding
    Box(modifier = Modifier.fillMaxSize()) {
      AnimatedContent(
        targetState = screen,
        transitionSpec = {
          fadeIn(animationSpec = tween(transitionDurationMs)) togetherWith
            fadeOut(animationSpec = tween(transitionDurationMs))
        },
        label = "callilathe_screen_transition",
      ) { currentScreen ->
      when (currentScreen) {
        AppScreen.THRESHOLD -> {
          ChamberIdentityProvider(ChamberKey.THRESHOLD) {
            val canResume = lastActiveId != null && projects.any { it.id == lastActiveId }
            ThresholdScreen(
              hasResumableProject = canResume,
              onEnterLaboratory = { viewModel.navigateTo(AppScreen.ARCHIVE) },
              onResumeLast = { viewModel.resumeLastProject() },
              onOpenVestiary = { viewModel.navigateTo(AppScreen.VESTIARY) },
              onOpenFieldManual = { viewModel.openFieldManual("start") },
              onTechniciansBypass = { viewModel.openTechniciansEntranceBypass(toWorkstation = false) },
              onEmergencyReset = viewModel::emergencyResetVestiary,
            )
          }
        }

        AppScreen.ARCHIVE -> {
          ChamberIdentityProvider(ChamberKey.ARCHIVE) {
            ArchiveScreen(
              projects = projects,
              onBack = { viewModel.navigateTo(AppScreen.THRESHOLD) },
              onNewComposition = { viewModel.navigateTo(AppScreen.GENESIS) },
              onOpenProject = viewModel::openProject,
              onDuplicateProject = viewModel::duplicateProjectInArchive,
              onRenameProject = viewModel::renameProjectInArchive,
              onToggleStatus = viewModel::toggleProjectStatusInArchive,
              onDeleteProject = viewModel::deleteProjectInArchive,
              onOpenCommandDrawer = { commandDrawerOpen = true },
            )
          }
        }

        AppScreen.GENESIS -> {
          ChamberIdentityProvider(ChamberKey.GENESIS) {
            GenesisScreen(
              onBack = { viewModel.navigateTo(AppScreen.ARCHIVE) },
              onCreateComposition = viewModel::createProjectFromGenesis,
              defaultTransparentGround = personalization.transparentNewCanvasDefault,
            )
          }
        }

        AppScreen.WORKSTATION -> {
          val doc = activeDoc
          if (doc == null) {
            ChamberIdentityProvider(ChamberKey.ARCHIVE) {
              ArchiveScreen(
                projects = projects,
                onBack = { viewModel.navigateTo(AppScreen.THRESHOLD) },
                onNewComposition = { viewModel.navigateTo(AppScreen.GENESIS) },
                onOpenProject = viewModel::openProject,
                onDuplicateProject = viewModel::duplicateProjectInArchive,
                onRenameProject = viewModel::renameProjectInArchive,
                onToggleStatus = viewModel::toggleProjectStatusInArchive,
                onDeleteProject = viewModel::deleteProjectInArchive,
                onOpenCommandDrawer = { commandDrawerOpen = true },
              )
            }
          } else {
            ChamberIdentityProvider(ChamberKey.WORKSTATION) {
              WorkstationScreen(
              doc = doc,
              viewport = viewport,
              activeTool = activeTool,
              transformSubTab = transformSubTab,
              interactionMode = interactionMode,
              maskBrush = maskBrush,
              pendingPolygonPoints = pendingPolygonPoints,
              beforeAfterRaw = beforeAfterRaw,
              sampledColorArgb = sampledColorArgb,
              eyedropperSourceOnly = eyedropperSourceOnly,
              palettes = palettes,
              chromaticRecipes = chromaticRecipes,
              sorceryPresets = sorceryPresets,
              brandKits = brandKits,
              effectStacks = effectStacks,
              canUndo = canUndo,
              canRedo = canRedo,
              isBusy = isBusy,
              bitmapGeneration = bitmapGeneration,
              resolvePreviewBitmap = viewModel::resolvePreviewBitmap,
              resolveTypeface = viewModel::resolveTypeface,
              defaultDisplayTypeface = viewModel.defaultDisplayTypeface,
              onBackToArchive = {
                viewModel.flushAutosaveNow()
                viewModel.navigateTo(AppScreen.ARCHIVE)
              },
              onOpenCommandDrawer = { commandDrawerOpen = true },
              onRenameDocument = viewModel::renameActiveProject,
              onAddTextLayer = { viewModel.addTextLayer() },
              onAddShapeLayer = viewModel::addShapeLayer,
              onImportPhotoUri = viewModel::importPhotoUri,
              onReplaceImageUri = viewModel::replaceImageLayerUri,
              onOpenFontFoundry = { viewModel.navigateTo(AppScreen.FONT_FOUNDRY) },
              onOpenMultiplication = { viewModel.navigateTo(AppScreen.MULTIPLICATION) },
              onOpenProscenium = { viewModel.navigateTo(AppScreen.PROSCENIUM) },
              onOpenAutoDissection = { viewModel.navigateTo(AppScreen.AUTO_DISSECTION) },
              onUndo = viewModel::undo,
              onRedo = viewModel::redo,
              onSetActiveTool = viewModel::setActiveTool,
              onSetTransformSubTab = viewModel::setTransformSubTab,
              onSetInteractionMode = viewModel::setInteractionMode,
              onToggleEyedropper = viewModel::toggleEyedropperMode,
              onToggleEyedropperSourceMode = viewModel::toggleEyedropperSourceMode,
              onSetSampledColor = viewModel::setSampledColor,
              onEyedropperColorSampled = viewModel::onEyedropperSampled,
              onUpdateMaskBrush = viewModel::updateMaskBrush,
              onCommitMaskBrushStroke = viewModel::commitMaskBrushStroke,
              onAddMaskPolygonVertex = viewModel::addMaskPolygonVertex,
              onCommitPolygonMask = viewModel::commitPendingPolygonMask,
              onClearPendingPolygon = viewModel::clearPendingPolygon,
              onInvertMask = viewModel::invertSelectedMask,
              onUndoLastMaskOp = viewModel::undoLastMaskOp,
              onClearMask = viewModel::clearSelectedMask,
              onToggleBeforeAfter = viewModel::toggleBeforeAfter,
              onUpdateViewport = viewModel::updateViewport,
              onSetZoom = viewModel::setZoomMultiplier,
              onToggleHandMode = viewModel::toggleHandMode,
              onResetViewportFit = viewModel::resetViewportFit,
              onToggleFocusMode = viewModel::toggleFocusMode,
              onSelectAtPoint = { x, y -> viewModel.selectLayerAtCanvasPoint(x, y) != null },
              onSelectLayer = viewModel::selectLayer,
              onToggleMultiSelect = viewModel::toggleMultiSelect,
              onGroupSelected = viewModel::groupSelected,
              onUngroupSelected = viewModel::ungroupSelected,
              onAlignDistribute = viewModel::alignDistribute,
              onCollectiveTransform = viewModel::collectiveTransform,
              onBeginGesture = viewModel::beginInteractiveGesture,
              onMoveLayerBy = viewModel::dragSelectedLayerBy,
              onResizeCornerBy = viewModel::resizeSelectedLayerCornerBy,
              onCropEdgeBy = viewModel::cropSelectedImageEdgeBy,
              onCommitGesture = viewModel::commitInteractiveGesture,
              onUpdateLayerNumeric = viewModel::updateSelectedTransformNumeric,
              onUpdateTextLayer = viewModel::updateSelectedTextLayer,
              onUpdateImageLayer = viewModel::updateSelectedImageLayer,
              onUpdateCrop = viewModel::updateSelectedImageCrop,
              onToggleSnapToCanvas = viewModel::toggleSnapToCanvas,
              onFitLayer = viewModel::fitSelectedLayerToCanvas,
              onCenterLayer = viewModel::centerSelectedLayerOnCanvas,
              onApplyInkToSelection = viewModel::applyInkToSelection,
              onApplyGradientToSelection = viewModel::applyGradientToSelection,
              onSavePalette = viewModel::savePalette,
              onSavePaletteFull = viewModel::savePaletteFull,
              onTogglePaletteSwatchLock = viewModel::togglePaletteSwatchLock,
              onReorderPalette = viewModel::reorderPalette,
              onUpdatePaletteMeta = viewModel::updatePaletteMeta,
              onDuplicatePalette = viewModel::duplicatePalette,
              onDeletePalette = viewModel::deletePalette,
              onApplyPaletteSelective = viewModel::applyPaletteSelective,
              onImportPalettesPayload = viewModel::importPalettesPayload,
              onImportPalettesFromUri = viewModel::importPalettesFromUri,
              onExportPalettesToUri = viewModel::exportAllPalettesToUri,
              onSaveChromaticRecipe = viewModel::saveChromaticRecipe,
              onSaveSorceryPreset = viewModel::saveSorceryPreset,
              onApplyBrandKit = viewModel::applyBrandKit,
              onSaveBrandKit = viewModel::saveBrandKit,
              onToggleTileSettings = viewModel::toggleTileSettings,
              onSaveEffectStack = viewModel::saveEffectStack,
              onApplyEffectStack = viewModel::applyEffectStack,
              onMoveLayerOrder = viewModel::moveLayerOrder,
              onToggleVisibility = viewModel::toggleLayerVisibility,
              onToggleLock = viewModel::toggleLayerLock,
              onDuplicateLayer = viewModel::duplicateLayer,
              onRenameLayer = viewModel::renameLayer,
              onDeleteLayer = viewModel::deleteLayer,
              onExportPngToUri = viewModel::exportPngToUri,
              onExportJpgToUri = viewModel::exportJpgToUri,
              onExportProjectJsonToUri = viewModel::exportProjectJsonToUri,
              onToggleNeutralLightLock = viewModel::toggleNeutralLightLock,
              onSetNeutralLightHold = viewModel::setNeutralLightHold,
            )
            }
          }
        }

        AppScreen.FONT_FOUNDRY -> {
          ChamberIdentityProvider(ChamberKey.FONT_FOUNDRY) {
            val selectedTextFont = (activeDoc?.selectedLayer as? TextLayer)?.fontSha256
            FontFoundryScreen(
              fonts = fonts,
              selectedFontSha256 = selectedTextFont,
              isBusy = isBusy,
              loadTypefaceAsync = viewModel::loadTypefaceAsync,
              onImportFontUris = viewModel::importFontUris,
              onSelectFont = viewModel::applyFontToSelectedTextLayer,
              onToggleFavorite = viewModel::toggleFontFavorite,
              onToggleFontCollection = viewModel::toggleFontCollection,
              onExportFontsBackupUri = viewModel::exportFontsBackupUri,
              onOpenTypeAtelier = { viewModel.navigateTo(AppScreen.TYPE_ATELIER) },
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        AppScreen.TYPE_ATELIER -> {
          ChamberIdentityProvider(ChamberKey.TYPE_ATELIER) {
            TypeAtelierScreen(
              library = typeAtelierLibrary,
              materialRecipes = materialLibrary.recipes,
              sharedLight = materialLibrary.sharedLight,
              statusMessage = statusMessage,
              isBusy = isBusy,
              onSelectProject = viewModel::selectTypeAtelierProject,
              onCreateProject = viewModel::createTypeAtelierProject,
              onUpdateProject = viewModel::updateTypeAtelierProject,
              onSaveVersionSnapshot = viewModel::saveTypeAtelierSnapshot,
              onRestoreVersion = viewModel::restoreTypeAtelierVersion,
              onCompileAndReimportTtf = viewModel::compileAndReimportTypeAtelierTtf,
              onExportHandoffScript = viewModel::exportTypeAtelierHandoffScript,
              onExportIlluminatedPng = viewModel::exportTypeAtelierIlluminatedPng,
              onApplyExportedFontToCanvas = viewModel::applyExportedTypeAtelierFontToCanvas,
              onBack = viewModel::returnFromSecondary,
              fonts = fonts,
              defaultTypeface = viewModel.defaultDisplayTypeface,
              loadTypefaceAsync = viewModel::loadTypefaceAsync,
              hasDocument = activeDoc != null,
              onTransferLettering = viewModel::insertLetterAlchemyArtwork,
            )
          }
        }

        AppScreen.MATERIAL_VAULT -> {
          ChamberIdentityProvider(ChamberKey.MATERIAL_VAULT) {
            MaterialVaultScreen(
              items = vaultAssets,
              hasActiveDocument = activeDoc != null,
              hasSelectedImageLayer = activeDoc?.selectedLayer is ImageLayer,
              loadPreviewBitmapAsync = viewModel::loadVaultPreviewAsync,
              onBatchImportUris = viewModel::batchImportVaultUris,
              onSaveSelectedLayerToVault = viewModel::saveSelectedLayerToVault,
              onInsertVaultItem = viewModel::insertVaultItemIntoActiveDoc,
              onUpdateVaultItem = viewModel::updateVaultItem,
              onDeleteVaultItem = viewModel::deleteVaultItem,
              onOpenMaterialFoundry = { viewModel.navigateTo(AppScreen.MATERIAL_FOUNDRY) },
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        AppScreen.MATERIAL_FOUNDRY -> {
          ChamberIdentityProvider(ChamberKey.MATERIAL_FOUNDRY) {
            MaterialFoundryScreen(
              library = materialLibrary,
              palettes = palettes,
              hasActiveDocument = activeDoc != null,
              hasSelectedTextLayer = activeDoc?.selectedLayer is TextLayer,
              hasSelectedShapeLayer = activeDoc?.selectedLayer is ShapeLayer,
              loadRawSwatchBitmap = viewModel::loadRawSwatchBitmap,
              onSelectRecipe = viewModel::selectMaterialRecipe,
              onCreateProcedural = viewModel::createCustomMaterialRecipe,
              onForkRecipe = viewModel::forkMaterialRecipe,
              onRenameRecipe = viewModel::renameMaterialRecipe,
              onDeleteRecipe = viewModel::deleteMaterialRecipe,
              onUpdateActiveRecipe = viewModel::updateActiveMaterialRecipe,
              onCommitRevision = viewModel::commitMaterialRevision,
              onRestoreRevision = viewModel::restoreMaterialRevision,
              onUpdateSharedLight = viewModel::updateSharedLightRig,
              onApplyLightToActiveDoc = viewModel::syncSharedLightToActiveDocument,
              onImportSwatchUri = viewModel::importMaterialSwatchUri,
              onExportPackageZipUri = viewModel::exportActiveMaterialZipUri,
              onImportPackageUri = viewModel::importMaterialPackageUri,
              onExportWearMaskUri = viewModel::exportActiveWearMaskUri,
              onSaveToVault = viewModel::saveGeneratedMaterialToVault,
              onInsertIntoComposition = viewModel::insertGeneratedMaterial,
              onApplyLiveFillToSelectedLayer = viewModel::applyLiveMaterialFillToSelectedLayer,
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        AppScreen.FORM_PHANTOM -> {
          ChamberIdentityProvider(ChamberKey.FORM_PHANTOM) {
            FormPhantomScreen(
              activeDocument = activeDoc,
              formVaultItems = formVaultItems,
              materialRecipes = materialLibrary.recipes,
              palettes = palettes,
              bitmapGeneration = bitmapGeneration,
              resolvePreviewBitmap = viewModel::resolvePreviewBitmap,
              resolveTypeface = viewModel::resolveTypeface,
              defaultDisplayTypeface = viewModel.defaultDisplayTypeface,
              onAddPresetLayer = viewModel::addFormPresetLayer,
              onUpdateShapeGeometry = viewModel::updateSelectedShapeGeometry,
              onUpdateShapeFillAndStroke = viewModel::updateSelectedShapeFillAndStroke,
              onConvertToVector = viewModel::convertSelectedShapeToVector,
              onRevertToParametric = viewModel::revertSelectedShapeToParametric,
              onApplyBooleanOp = viewModel::applyFormBooleanOp,
              onImportSvg = viewModel::importSvgAsShapeLayer,
              onSaveToFormVault = viewModel::saveSelectedShapeToFormVault,
              onInsertFormVaultItem = viewModel::insertFormVaultItem,
              onDeleteFormVaultItem = viewModel::deleteFormVaultItem,
              onApplyMaterialRecipeToShape = viewModel::applyMaterialRecipeToSelectedShape,
              onUpdateShadows = viewModel::updateSelectedLayerShadows,
              onDetachShadowToLayer = viewModel::detachShadowToIndependentLayer,
              initialTab = formPhantomTab,
              onTabSelected = viewModel::selectFormPhantomTab,
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        AppScreen.MULTIPLICATION -> {
          MultiplicationScreen(
            activeBook = activeBook,
            activeDocument = activeDoc,
            palettes = palettes,
            isBusy = isBusy,
            onCreateBookFromActiveDoc = viewModel::createBookFromActiveDoc,
            onAddPage = viewModel::addBookPage,
            onDuplicatePage = viewModel::duplicateBookPage,
            onDeletePage = viewModel::deleteBookPage,
            onMovePage = viewModel::moveBookPage,
            onSelectPageToEdit = viewModel::selectBookPageToEdit,
            onCaptureMaster = viewModel::captureMasterFromActivePage,
            onSyncMasterToPages = viewModel::syncMasterToBookPages,
            onAssignBackgroundSlot = viewModel::assignBackgroundColorSlot,
            onAssignSelectedLayerFillSlot = viewModel::assignSelectedLayerFillSlot,
            onApplyPaletteToActivePage = viewModel::applyPaletteToActivePage,
            onGenerateColorwayPages = viewModel::generateBookColorwayPages,
            onExportPagesZipUri = viewModel::exportBookPagesZipUri,
            onExportContactSheetUri = viewModel::exportBookContactSheetUri,
            onBack = viewModel::returnFromSecondary,
          )
        }

        AppScreen.AUTO_DISSECTION -> {
          AutomaticDissectionScreen(
            selectedImageLayer = activeDoc?.selectedLayer as? ImageLayer,
            queueState = autoDissectionQueue,
            onRunSingleLayerIsolation = viewModel::runSingleLayerIsolation,
            onApplySingleToSelectedLayer = viewModel::applySingleIsolationToSelectedLayer,
            onRunBatchUris = viewModel::runAutoDissectionBatchUris,
            onCancelQueue = viewModel::cancelAutoDissectionQueue,
            onExportBatchZipUri = viewModel::exportAutoDissectionBatchZipUri,
            onOpenManualDissection = {
              viewModel.setActiveTool(com.example.ui.WorkstationTool.DISSECTION)
              viewModel.navigateTo(AppScreen.WORKSTATION)
            },
            onBack = viewModel::returnFromSecondary,
          )
        }

        AppScreen.PRESERVATION -> {
          ChamberIdentityProvider(ChamberKey.PRESERVATION) {
            PreservationScreen(
              checkpoints = checkpoints,
              dryRunReport = dryRunReport,
              hasPendingImportJson = hasPendingImportJson,
              storageBreakdown = storageBreakdown,
              integritySummary = integritySummary,
              isBusy = isBusy,
              onSaveCheckpointNow = viewModel::saveCheckpointNow,
              onRestoreCheckpoint = viewModel::restoreCheckpoint,
              onVerifyCheckpoint = viewModel::verifyCheckpoint,
              onExportArchiveUri = viewModel::exportArchiveUri,
              onInspectImportUri = viewModel::inspectImportUri,
              onCommitPendingImport = viewModel::commitPendingImport,
              onDismissDryRun = viewModel::dismissDryRun,
              onRefreshStorageAndIntegrity = viewModel::refreshStorageAndIntegrity,
              onClearCacheOnly = viewModel::clearCacheOnly,
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        AppScreen.PERSONALIZATION -> {
          PersonalizationScreen(
            preferences = personalization,
            onUpdatePreferences = viewModel::updatePersonalization,
            onBack = viewModel::returnFromSecondary,
            onOpenVestiary = { viewModel.navigateTo(AppScreen.VESTIARY) },
          )
        }

        AppScreen.EXPERIMENTAL_LAB -> {
          ExperimentalLabScreen(
            activeDocument = activeDoc,
            onUpdateLight = viewModel::updateLightArchitect,
            onUpdateOrnament = viewModel::updateOrnament,
            onUpdateSurface = viewModel::updateSurfaceSimulator,
            onCreateRealityBranch = viewModel::createRealityBranch,
            onSwitchRealityBranch = viewModel::switchRealityBranch,
            onOpenSpecimenChamber = { viewModel.navigateTo(AppScreen.SPECIMEN_CHAMBER) },
            onBack = viewModel::returnFromSecondary,
          )
        }

        AppScreen.SPECIMEN_CHAMBER -> {
          SpecimenChamberScreen(
            items = specimenItems,
            onAddItem = viewModel::addSpecimenItem,
            onDeleteItem = viewModel::deleteSpecimenItem,
            onBack = viewModel::returnFromSecondary,
          )
        }

        AppScreen.IDENTITY_AUTOMATION -> {
          IdentityAutomationScreen(
            activeDocument = activeDoc,
            identityKits = identityKits,
            onSaveKitFromActive = viewModel::saveIdentityKitFromActive,
            onApplyKit = viewModel::applyIdentityKitToActive,
            onDeleteKit = viewModel::deleteIdentityKit,
            onAdaptFormat = viewModel::adaptActiveFormat,
            onExportCsvBatchZip = viewModel::exportCsvBatchZipUri,
            onImportCsvUri = viewModel::importCsvTextFromUri,
            onBack = viewModel::returnFromSecondary,
          )
        }

        AppScreen.REINCARNATION -> {
          ReincarnationScreen(
            activeDocument = activeDoc,
            blueprints = reincarnations,
            onCaptureBlueprint = viewModel::captureReincarnationBlueprint,
            onApplyBlueprint = viewModel::applyReincarnationBlueprint,
            onDeleteBlueprint = viewModel::deleteReincarnationBlueprint,
            onBack = viewModel::returnFromSecondary,
          )
        }

        AppScreen.EDITIONS_STUDIO -> {
          ChamberIdentityProvider(ChamberKey.EDITIONS_STUDIO) {
            M6EditionsStudioScreen(
              activeDocument = activeDoc,
              state = m6State,
              formVaultItems = formVaultItems,
              resolvePreviewBitmap = viewModel::resolvePreviewBitmap,
              resolveTypeface = viewModel::resolveTypeface,
              defaultDisplayTypeface = viewModel.defaultDisplayTypeface,
              onGenerateProofSheet = viewModel::generateM6ProofSheet,
              onPromoteProofCell = viewModel::promoteM6ProofCell,
              onPromoteMixedProof = viewModel::promoteM6MixedProof,
              onCreateEdition = viewModel::createM6Edition,
              onForkCoutureSibling = viewModel::forkM6CoutureSibling,
              onGenerateEditionFormats = viewModel::generateM6EditionFormats,
              onSendEditionToProscenium = viewModel::sendM6EditionToProscenium,
              onRunSampleBatch = viewModel::runM6SampleBatch,
              onRetryBatchRow = viewModel::retryM6BatchRow,
              onDeriveGuideFromVault = viewModel::deriveM6GuideFromVault,
              onDeriveGuideFromActiveDoc = viewModel::deriveM6GuideFromActiveDoc,
              onApplyGuideToActiveDoc = viewModel::applyM6GuideToActiveDoc,
              onToggleGuideInExport = viewModel::toggleM6GuideInExport,
              onCreateCommissionCard = viewModel::createM6CommissionCard,
              onAcceptFittingBranch = viewModel::acceptM6FittingBranch,
              onRecordEvidence = viewModel::recordM6Evidence,
              onToggleRediscovery = viewModel::toggleM6Rediscovery,
              onUpdatePrivacyCurtain = viewModel::updateM6PrivacyCurtain,
              onExportProductionPackage = viewModel::exportM6ProductionPackage,
              onOpenReincarnationDiff = { viewModel.navigateTo(AppScreen.REINCARNATION) },
              initialTab = editionsTab,
              onTabSelected = viewModel::selectEditionsTab,
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        AppScreen.WORKFLOW_STUDIO -> {
          WorkflowStudioScreen(
            activeDocument = activeDoc,
            inspectionMode = inspectionMode,
            customBrushes = customBrushes,
            historyBranches = historyBranches,
            gesturePrefs = gesturePrefs,
            onSetInspectionMode = viewModel::setInspectionMode,
            onAddAdjustmentLayer = viewModel::addAdjustmentLayer,
            onApplyBooleanOp = viewModel::applyBooleanOpToShapes,
            onVectorizeSelectedLayer = viewModel::vectorizeSelectedImageLayer,
            onCopyEffects = viewModel::copySelectedEffects,
            onPasteEffects = viewModel::pasteEffectsToSelected,
            onExportSvgUri = viewModel::exportSvgToUri,
            onImportSvgUri = viewModel::importSvgFromUri,
            onExportPdfUri = viewModel::exportPdfToUri,
            onExtractAssetsZipUri = viewModel::extractLayersZipUri,
            onSaveBrush = viewModel::saveCustomBrush,
            onDeleteBrush = viewModel::deleteCustomBrush,
            onSaveHistoryBranch = viewModel::saveHistoryBranch,
            onRestoreHistoryBranch = viewModel::restoreHistoryBranch,
            onUpdateGesturePrefs = viewModel::updateGesturePrefs,
            onBack = viewModel::returnFromSecondary,
          )
        }

        AppScreen.PROSCENIUM -> {
          ChamberIdentityProvider(ChamberKey.PROSCENIUM) {
            ProsceniumScreen(
              board = prosceniumBoard,
              activeDocumentId = activeDoc?.id,
              activeDocumentTitle = activeDoc?.title,
              activeDocumentUpdatedAt = activeDoc?.updatedAt,
              isBusy = isBusy,
              loadPreviewBitmap = { sha -> viewModel.resolvePreviewBitmap(sha) },
              onSetStep = viewModel::setProsceniumStep,
              onToggleEmptyBoard = viewModel::toggleProsceniumEmptyBoard,
              onResetSampleBoard = viewModel::resetProsceniumSampleBoard,
              onTogglePriorPin = viewModel::toggleProsceniumPriorPin,
              onReplacePriorImage = viewModel::replaceProsceniumPriorImage,
              onMovePost = viewModel::moveProsceniumPost,
              onUpdatePost = viewModel::updateProsceniumPost,
              onImportSlideImage = viewModel::importProsceniumSlideImage,
              onReorderSlide = viewModel::reorderProsceniumSlide,
              onLinkActiveDocument = viewModel::linkActiveDocumentToProsceniumPost,
              onRefreshPostRevision = viewModel::refreshProsceniumPostRevision,
              onExportRehearsalZipUri = viewModel::exportProsceniumRehearsalZipUri,
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        AppScreen.VESTIARY -> {
          ChamberIdentityProvider(ChamberKey.VESTIARY) {
            VestiaryScreen(
              state = vestiaryState,
              fonts = fonts,
              vaultAssets = vaultAssets,
              hasActiveDocument = activeDoc != null,
              importReport = vestiaryImportReport,
              assetInventoryCount = vestiaryAssetCount,
              onSelectWardrobe = viewModel::selectVestiaryWardrobe,
              onStartFittingRoom = viewModel::startFittingRoom,
              onCommitFittingRoom = viewModel::commitFittingRoom,
              onExitFittingRoom = viewModel::exitFittingRoom,
              onDuplicateWardrobe = viewModel::duplicateVestiaryWardrobe,
              onRenameWardrobe = viewModel::renameVestiaryWardrobe,
              onDeleteWardrobe = viewModel::deleteVestiaryWardrobe,
              onMutateWardrobe = viewModel::mutateActiveVestiaryWardrobe,
              onImportFontUris = viewModel::importFontUris,
              onExtractPhotoPalette = viewModel::extractVestiaryPhotoPalette,
              onImportImageToVestiary = viewModel::importImageToVestiary,
              onImportSvgToVestiary = viewModel::importSvgToVestiary,
              onUseActiveDocumentAsAsset = viewModel::useActiveDocumentAsVestiaryAsset,
              onUseVaultAssetInVestiary = viewModel::useVaultAssetInVestiary,
              onExportAdaptiveIconPng = viewModel::exportAdaptiveIconPng,
              onRequestPinnedShortcut = viewModel::requestVestiaryPinnedShortcut,
              onApplyLauncherAlias = viewModel::applyLauncherAliasSelection,
              onSelectWorkspace = viewModel::selectVestiaryWorkspace,
              onDuplicateWorkspace = viewModel::duplicateVestiaryWorkspace,
              onDeleteWorkspace = viewModel::deleteVestiaryWorkspace,
              onMutateWorkspace = viewModel::mutateActiveWorkspace,
              onSelectIdentityKit = viewModel::selectArtworkIdentityKit,
              onSaveSessionPreset = viewModel::saveSessionPreset,
              onApplySessionPreset = viewModel::applySessionPreset,
              onUpdateAuntieMame = viewModel::updateAuntieMame,
              onTriggerMameTestNow = viewModel::triggerAuntieMamePreviewNow,
              onAcceptMameProposal = viewModel::acceptAuntieMameProposal,
              onVetoMameProposal = viewModel::vetoAuntieMameProposal,
              onToggleNeutralLightLock = viewModel::toggleNeutralLightLock,
              onGenerateSeededVariation = viewModel::generateSeededVariation,
              onApplyVariationCandidate = viewModel::applyVariationCandidate,
              onClearEntranceOnly = viewModel::clearEntranceOnlyWardrobe,
              onGenerateCounterpoint = viewModel::generateCounterpointWardrobe,
              onSeamstressInherit = viewModel::seamstressInheritFrom,
              onChameleonFromPhoto = viewModel::chameleonFromPhotoUri,
              onSaveGlyphCollection = viewModel::saveGlyphCollection,
              onApplyGlyphCollection = viewModel::applyGlyphCollection,
              onDeleteGlyphCollection = viewModel::deleteGlyphCollection,
              onSaveIdentityKit = viewModel::saveArtworkIdentityKit,
              onDuplicateIdentityKit = viewModel::duplicateArtworkIdentityKit,
              onDeleteIdentityKit = viewModel::deleteArtworkIdentityKit,
              onDeleteSessionPreset = viewModel::deleteSessionPreset,
              onSaveSnapshot = viewModel::saveVestiarySnapshot,
              onRestoreSnapshotSelective = viewModel::restoreVestiarySnapshotSelective,
              onDeleteSnapshot = viewModel::deleteVestiarySnapshot,
              onSetWardrobeTags = viewModel::setWardrobeCollectionTags,
              onTechniciansBypass = viewModel::openTechniciansEntranceBypass,
              diagnostics = vestiaryDiagnostics,
              onExportWardrobeZip = viewModel::exportVestiaryWardrobeZip,
              onInspectImportZip = viewModel::inspectVestiaryImportUri,
              onCommitImport = viewModel::commitVestiaryImport,
              onDismissImportReport = viewModel::dismissVestiaryImportReport,
              onEmergencyReset = viewModel::emergencyResetVestiary,
              onImportAudio = viewModel::importVestiaryAudio,
              onTestPlayAudio = viewModel::testPlayVestiaryAudio,
              onClearAudio = viewModel::clearVestiaryAudio,
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        AppScreen.DARKROOM_SUPREME -> {
          ChamberIdentityProvider(ChamberKey.DARKROOM_SUPREME) {
            DarkroomSupremeScreen(
              session = darkroomSession,
              isBusy = isBusy,
              loadOriginalBitmap = viewModel::loadDarkroomOriginalBitmap,
              onIngestUris = viewModel::ingestDarkroomUris,
              onSelectNegative = viewModel::selectDarkroomNegative,
              onSetCompareNegative = viewModel::setDarkroomCompareNegative,
              onSetRatingAndFlag = viewModel::setDarkroomRatingAndFlag,
              onSetReference = viewModel::setDarkroomReference,
              onUpdateRecipe = viewModel::updateDarkroomRecipe,
              onCommitRevision = viewModel::commitDarkroomRevision,
              onRestoreRevision = viewModel::restoreDarkroomRevision,
              onSaveFinish = viewModel::saveDarkroomFinish,
              onApplyFinish = viewModel::applyDarkroomFinish,
              onDuplicateFinish = viewModel::duplicateDarkroomFinish,
              onDeleteFinish = viewModel::deleteDarkroomFinish,
              onImportFinishJson = viewModel::importDarkroomFinishJson,
              onImportCubeLut = viewModel::importDarkroomCubeLut,
              onSyncFromReference = viewModel::syncDarkroomFromReference,
              onExportBatchZipUri = viewModel::exportDarkroomBatchZipUri,
              onOpenAutoDissection = { viewModel.navigateTo(AppScreen.AUTO_DISSECTION) },
              onBack = viewModel::returnFromSecondary,
            )
          }
        }

        // Legacy saved routes are migrated to Archive by the ViewModel.
        AppScreen.FIELD_MANUAL -> Unit
      }
      }

      // Keep the chamber composed while help is open. The modal prevents accidental edits.
      if (manualVisible) {
        Dialog(
          onDismissRequest = viewModel::returnFromFieldManual,
          properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false),
        ) {
          ChamberIdentityProvider(ChamberKey.FIELD_MANUAL) {
            FieldManualScreen(
              initialTopicId = manualTopic,
              hasActiveProject = activeDoc != null,
              onOpenTarget = viewModel::handleCommandTarget,
              onOpenLesson = viewModel::openFieldManualLesson,
              onLoadDemo = viewModel::loadOrResetFieldManualDemo,
              onBack = viewModel::returnFromFieldManual,
            )
          }
        }
      }

      CommandDrawerSheet(
        visible = commandDrawerOpen,
        activeDocTitle = activeDoc?.title,
        onDismiss = { commandDrawerOpen = false },
        onSelectCommand = { target ->
          commandDrawerOpen = false
          viewModel.handleCommandTarget(target)
        },
      )
    }
  }
}
