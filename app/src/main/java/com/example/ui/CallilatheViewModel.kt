package com.example.ui

import com.example.domain.typography.TypographicSorceryEngine
import com.example.domain.typography.TextSizePolicy
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.CallilatheDatabase
import com.example.data.local.CheckpointEntity
import com.example.data.local.FontEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.VaultAssetEntity
import com.example.data.repository.AssetStorageRepository
import com.example.data.repository.BatchExportManager
import com.example.data.repository.Edition018Migrator
import com.example.data.repository.ExpansionRepository
import com.example.data.repository.LibraryRepository
import com.example.data.repository.MigrationDryRunReport
import com.example.data.repository.NamedExportBitmap
import com.example.data.repository.ProjectRepository
import com.example.data.repository.ProsceniumRepository
import com.example.data.repository.StorageBreakdown
import com.example.data.repository.DarkroomSessionRepository
import com.example.data.repository.MaterialFoundryRepository
import com.example.data.repository.VestiaryRepository
import com.example.domain.automation.ProductionAutomationEngine
import com.example.domain.automation.ReincarnationEngine
import com.example.domain.dsp.AutomaticDissectionEngine
import com.example.domain.dsp.DissectionBatchInput
import com.example.domain.dsp.WorkflowRefinementsEngine
import com.example.domain.model.AdjustmentLayerKind
import com.example.domain.model.AdjustmentLayerSpec
import com.example.domain.model.BooleanOpKind
import com.example.domain.model.CustomBrushSpec
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.FormatTargetSpec
import com.example.domain.model.GestureMappingPreferences
import com.example.domain.model.HistoryBranchNode
import com.example.domain.model.IdentityKit
import com.example.domain.model.LightArchitectState
import com.example.domain.model.OpticalInspectionMode
import com.example.domain.model.OrnamentKind
import com.example.domain.model.OrnamentSpec
import com.example.domain.model.PdfPrintOptions
import com.example.domain.model.ReincarnationBlueprint
import com.example.domain.model.ReincarnationSelection
import com.example.domain.model.SpecimenBoardItem
import com.example.domain.model.SurfaceSimulatorState
import com.example.domain.render.ExperimentalInstrumentsEngine
import com.example.domain.math.AlignMode
import com.example.domain.math.CropEdge
import com.example.domain.math.LayerGeometry
import com.example.domain.model.BookDocument
import com.example.domain.model.BookPage
import com.example.domain.model.BrandKit
import com.example.domain.model.CanvasPreset
import com.example.domain.model.ChromaticAuthorityState
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CropInsets
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.LayerEffects
import com.example.domain.model.LayerEffectStack
import com.example.domain.model.LayerItem
import com.example.domain.model.MaskOp
import com.example.domain.model.MaterialTileSettings
import com.example.domain.model.NamedPalette
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.PaletteGradientSpec
import com.example.domain.model.PersonalizationPreferences
import com.example.domain.model.ProsceniumBoard
import com.example.domain.model.ProsceniumPost
import com.example.domain.model.ProsceniumSlide
import com.example.domain.proscenium.ProsceniumEngine
import com.example.domain.model.ArtworkIdentityKit
import com.example.domain.model.AuntieMameConfig
import com.example.domain.model.AuntieMameMode
import com.example.domain.model.CounterpointMode
import com.example.domain.model.GlyphCollection
import com.example.domain.model.LauncherIconAlias
import com.example.domain.model.OpeningDestination
import com.example.domain.model.PendingWardrobeProposal
import com.example.domain.model.SessionPreset
import com.example.domain.model.SnapshotRestoreScope
import com.example.domain.model.VestiaryImportReport
import com.example.domain.model.VestiaryState
import com.example.domain.model.Wardrobe
import com.example.domain.model.WardrobeVersionSnapshot
import com.example.domain.model.WorkspaceProfile
import com.example.domain.vestiary.VestiaryCodec
import com.example.domain.vestiary.VestiaryEngine
import com.example.domain.model.SavedChromaticRecipe
import com.example.domain.model.SavedSorceryPreset
import com.example.domain.model.SegmentationMode
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import com.example.domain.model.TypographicSorceryState
import com.example.domain.model.VaultCategory
import com.example.domain.render.CompositionRenderer
import com.example.ui.components.CommandTarget
import com.example.ui.components.MaskBrushSettings
import com.example.ui.components.StageInteractionMode
import com.example.ui.screens.AutoDissectionQueueState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

enum class AppScreen {
  THRESHOLD,
  ARCHIVE,
  GENESIS,
  WORKSTATION,
  FONT_FOUNDRY,
  TYPE_ATELIER,
  MATERIAL_VAULT,
  MATERIAL_FOUNDRY,
  FORM_PHANTOM,
  MULTIPLICATION,
  AUTO_DISSECTION,
  PRESERVATION,
  PERSONALIZATION,
  EXPERIMENTAL_LAB,
  SPECIMEN_CHAMBER,
  IDENTITY_AUTOMATION,
  REINCARNATION,
  EDITIONS_STUDIO,
  WORKFLOW_STUDIO,
  PROSCENIUM,
  VESTIARY,
  DARKROOM_SUPREME,
  FIELD_MANUAL,
}

enum class WorkstationTool {
  TRANSFORM,
  TYPE,
  BLEND,
  COLOR,
  CHROMATIC,
  DARKROOM,
  DISSECTION,
  LAYERS,
  EXPORT,
}

enum class TransformSubTab {
  POSITION,
  SIZE,
  ROTATE,
  CROP,
}

data class ViewportState(
  val zoomMultiplier: Float = 1f,
  val panX: Float = 0f,
  val panY: Float = 0f,
  val handMode: Boolean = false,
  val focusMode: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CallilatheViewModel(
  application: Application,
  private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

  private val db = CallilatheDatabase.getInstance(application)
  private val assetRepo = AssetStorageRepository(application, db.assetDao(), db.fontDao())
  private val projectRepo = ProjectRepository(application, db)
  private val libraryRepo = LibraryRepository(application, db)
  private val expansionRepo = ExpansionRepository(application, db)
  private val prosceniumRepo = ProsceniumRepository(application, assetRepo)
  private val vestiaryRepo = VestiaryRepository(application)
  private val darkroomRepo = DarkroomSessionRepository(application)
  private val materialRepo = MaterialFoundryRepository(application)
  private val typeAtelierRepo = com.example.data.repository.TypeAtelierRepository(application)
  private val formVaultRepo = com.example.data.repository.FormVaultRepository(application)
  val formVaultItems: StateFlow<List<com.example.domain.model.FormVaultItem>> = formVaultRepo.vaultItems
  val universalColorState: StateFlow<com.example.domain.model.UniversalColorState> = formVaultRepo.colorState
  private val m6Repo = com.example.data.repository.M6EditionsRepository(application)
  val m6State: StateFlow<com.example.domain.model.M6StudioState> = m6Repo.state
  private val migrator = Edition018Migrator(db, assetRepo, libraryRepo)
  private val batchExporter = BatchExportManager(application, assetRepo)

  private val initialScreen =
    savedStateHandle.get<String>(KEY_SCREEN)
      ?.let { runCatching { AppScreen.valueOf(it) }.getOrNull() }
      ?.takeUnless { it == AppScreen.FIELD_MANUAL }
      ?: if (savedStateHandle.get<String>(KEY_SCREEN) == AppScreen.FIELD_MANUAL.name) AppScreen.ARCHIVE else AppScreen.THRESHOLD

  private val _screen = MutableStateFlow(initialScreen)
  val screen: StateFlow<AppScreen> = _screen.asStateFlow()

  private var chamberHistory: List<AppScreen> = emptyList()
  private val _fieldManualVisible = MutableStateFlow(false)
  val fieldManualVisible: StateFlow<Boolean> = _fieldManualVisible.asStateFlow()
  private val _formPhantomTab = MutableStateFlow(com.example.ui.screens.formphantom.FormPhantomTab.GEOMETRY)
  val formPhantomTab = _formPhantomTab.asStateFlow()
  private val _editionsTab = MutableStateFlow(com.example.ui.screens.editions.M6Tab.PROOF17)
  val editionsTab = _editionsTab.asStateFlow()

  fun selectFormPhantomTab(tab: com.example.ui.screens.formphantom.FormPhantomTab) { _formPhantomTab.value = tab }
  fun selectEditionsTab(tab: com.example.ui.screens.editions.M6Tab) { _editionsTab.value = tab }
  private val _fieldManualTopicId = MutableStateFlow<String?>(null)
  val fieldManualTopicId: StateFlow<String?> = _fieldManualTopicId.asStateFlow()

  private val _activeDocument = MutableStateFlow<CompositionDocument?>(null)
  val activeDocument: StateFlow<CompositionDocument?> = _activeDocument.asStateFlow()

  private val _viewport = MutableStateFlow(ViewportState())
  val viewport: StateFlow<ViewportState> = _viewport.asStateFlow()

  private val _activeTool = MutableStateFlow(WorkstationTool.TRANSFORM)
  val activeTool: StateFlow<WorkstationTool> = _activeTool.asStateFlow()

  private val _transformSubTab = MutableStateFlow(TransformSubTab.POSITION)
  val transformSubTab: StateFlow<TransformSubTab> = _transformSubTab.asStateFlow()

  private val _interactionMode = MutableStateFlow(StageInteractionMode.STANDARD)
  val interactionMode: StateFlow<StageInteractionMode> = _interactionMode.asStateFlow()

  private val _maskBrush = MutableStateFlow(MaskBrushSettings())
  val maskBrush: StateFlow<MaskBrushSettings> = _maskBrush.asStateFlow()

  private val _pendingPolygonPoints = MutableStateFlow<List<NormalizedPoint>>(emptyList())
  val pendingPolygonPoints: StateFlow<List<NormalizedPoint>> = _pendingPolygonPoints.asStateFlow()

  private val _beforeAfterRaw = MutableStateFlow(false)
  val beforeAfterRaw: StateFlow<Boolean> = _beforeAfterRaw.asStateFlow()

  private val _sampledColorArgb = MutableStateFlow(0xFFF34DAD.toInt())
  val sampledColorArgb: StateFlow<Int> = _sampledColorArgb.asStateFlow()

  private val _eyedropperSourceOnly = MutableStateFlow(false)
  val eyedropperSourceOnly: StateFlow<Boolean> = _eyedropperSourceOnly.asStateFlow()

  private val _bitmapGeneration = MutableStateFlow(0)
  val bitmapGeneration: StateFlow<Int> = _bitmapGeneration.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _activeBookId = MutableStateFlow<String?>(null)
  private val _autoDissectionQueue = MutableStateFlow(AutoDissectionQueueState())
  val autoDissectionQueue: StateFlow<AutoDissectionQueueState> = _autoDissectionQueue.asStateFlow()

  private val _pendingSingleMatte = MutableStateFlow<MaskOp.AlphaMatte?>(null)

  private val _darkroomSession = MutableStateFlow(
    com.example.domain.model.DarkroomSession(
      id = "default",
      title = "Darkroom Session",
      finishes = DarkroomSessionRepository.defaultFinishes(),
    ),
  )
  val darkroomSession: StateFlow<com.example.domain.model.DarkroomSession> = _darkroomSession.asStateFlow()

  private val _materialLibrary = MutableStateFlow(
    com.example.domain.model.MaterialLibraryState(
      activeRecipeId = com.example.domain.model.MaterialStarterStudies.STUDY_ID_VELVET,
      recipes = com.example.domain.model.MaterialStarterStudies.createAll(),
    ),
  )
  val materialLibrary: StateFlow<com.example.domain.model.MaterialLibraryState> = _materialLibrary.asStateFlow()

  private val _typeAtelierLibrary = MutableStateFlow(com.example.domain.model.TypeAtelierLibraryState())
  val typeAtelierLibrary: StateFlow<com.example.domain.model.TypeAtelierLibraryState> = _typeAtelierLibrary.asStateFlow()

  private var lastExportedTypeAtelierFontSha: String? = null

  private val _pendingImportRawJson = MutableStateFlow<String?>(null)
  val hasPendingImportJson: StateFlow<Boolean> =
    MutableStateFlow(false).apply {
      viewModelScope.launch {
        _pendingImportRawJson.collect { value = !it.isNullOrBlank() }
      }
    }

  private val _dryRunReport = MutableStateFlow<MigrationDryRunReport?>(null)
  val dryRunReport: StateFlow<MigrationDryRunReport?> = _dryRunReport.asStateFlow()

  private val _storageBreakdown = MutableStateFlow<StorageBreakdown?>(null)
  val storageBreakdown: StateFlow<StorageBreakdown?> = _storageBreakdown.asStateFlow()

  private val _integritySummary = MutableStateFlow<String?>(null)
  val integritySummary: StateFlow<String?> = _integritySummary.asStateFlow()

  val projects: StateFlow<List<ProjectEntity>> =
    projectRepo.allProjects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val fonts: StateFlow<List<FontEntity>> =
    assetRepo.allFonts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val lastActiveProjectId: StateFlow<String?> =
    projectRepo.lastActiveProjectId.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val palettes: StateFlow<List<NamedPalette>> =
    libraryRepo.palettes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val chromaticRecipes: StateFlow<List<SavedChromaticRecipe>> =
    libraryRepo.chromaticRecipes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val sorceryPresets: StateFlow<List<SavedSorceryPreset>> =
    libraryRepo.sorceryPresets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val vaultAssets: StateFlow<List<VaultAssetEntity>> =
    libraryRepo.vaultAssets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val brandKits: StateFlow<List<BrandKit>> =
    libraryRepo.brandKits.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val effectStacks: StateFlow<List<LayerEffectStack>> =
    libraryRepo.effectStacks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val books: StateFlow<List<BookDocument>> =
    libraryRepo.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val activeBook: StateFlow<BookDocument?> =
    combine(books, _activeBookId) { allBooks, selectedId ->
      allBooks.firstOrNull { it.id == selectedId } ?: allBooks.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val checkpoints: StateFlow<List<CheckpointEntity>> =
    libraryRepo.checkpoints.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val personalization: StateFlow<PersonalizationPreferences> =
    libraryRepo.personalization.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PersonalizationPreferences())

  val identityKits: StateFlow<List<IdentityKit>> =
    expansionRepo.identityKits.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val reincarnations: StateFlow<List<ReincarnationBlueprint>> =
    expansionRepo.reincarnations.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val specimenItems: StateFlow<List<SpecimenBoardItem>> =
    expansionRepo.specimenItems.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val customBrushes: StateFlow<List<CustomBrushSpec>> =
    expansionRepo.customBrushes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val historyBranches: StateFlow<List<HistoryBranchNode>> =
    expansionRepo.historyBranches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val gesturePrefs: StateFlow<GestureMappingPreferences> =
    expansionRepo.gesturePreferences.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GestureMappingPreferences())

  private val _inspectionMode = MutableStateFlow(OpticalInspectionMode.NORMAL)
  val inspectionMode: StateFlow<OpticalInspectionMode> = _inspectionMode.asStateFlow()

  private val _prosceniumBoard = MutableStateFlow(ProsceniumEngine.createDefaultProofBoard())
  val prosceniumBoard: StateFlow<ProsceniumBoard> = _prosceniumBoard.asStateFlow()

  private val _vestiaryState = MutableStateFlow(VestiaryEngine.createDefaultState())
  val vestiaryState: StateFlow<VestiaryState> = _vestiaryState.asStateFlow()

  private val _vestiaryImportReport = MutableStateFlow<VestiaryImportReport?>(null)
  val vestiaryImportReport: StateFlow<VestiaryImportReport?> = _vestiaryImportReport.asStateFlow()

  private val _vestiaryAssetCount = MutableStateFlow(0)
  val vestiaryAssetCount: StateFlow<Int> = _vestiaryAssetCount.asStateFlow()

  private var pendingVestiaryImportZipBytes: ByteArray? = null

  private var copiedEffectsClipboard: LayerEffects? = null

  val canUndo: StateFlow<Boolean> =
    _activeDocument
      .flatMapLatest { doc -> if (doc == null) flowOf(false) else projectRepo.observeCanUndo(doc.id) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val canRedo: StateFlow<Boolean> =
    _activeDocument
      .flatMapLatest { doc -> if (doc == null) flowOf(false) else projectRepo.observeCanRedo(doc.id) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  private var pendingGestureBaseline: CompositionDocument? = null
  private var debouncedSaveJob: Job? = null
  private var thumbnailJob: Job? = null
  private var autoDissectionJob: Job? = null

  val defaultDisplayTypeface: Typeface? by lazy {
    runCatching { ResourcesCompat.getFont(getApplication(), R.font.bodoni_moda) }.getOrNull()
  }

  init {
    viewModelScope.launch {
      libraryRepo.ensureSeedPalettes()
      _prosceniumBoard.value = prosceniumRepo.loadOrCreateBoard(
        linkedDocId = _activeDocument.value?.id,
        linkedDocUpdatedAt = _activeDocument.value?.updatedAt,
      )
      _darkroomSession.value = darkroomRepo.loadOrCreateSession()
      _materialLibrary.value = materialRepo.loadOrCreateLibrary()
      _typeAtelierLibrary.value = typeAtelierRepo.loadOrSeed()
      formVaultRepo.loadAll()
      m6Repo.loadAll()
      val loadedVestiary = vestiaryRepo.loadState()
      val proposal = VestiaryEngine.evaluateAuntieMameOnLaunch(
        loadedVestiary,
        isSafeBoundaryNow = VestiaryEngine.isSafeBoundary(false, false, loadedVestiary.neutralLight.isActive, _isBusy.value),
      )
      val withProposal = if (proposal != null) {
        if (loadedVestiary.auntieMame.requirePreviewVeto) {
          loadedVestiary.copy(pendingMameProposal = proposal)
        } else if (loadedVestiary.auntieMame.mode == AuntieMameMode.ENTRANCE_ONLY) {
          loadedVestiary.copy(
            activeEntranceOnlyWardrobeId = proposal.targetWardrobeId,
            auntieMame = loadedVestiary.auntieMame.copy(
              lastAppliedRuleId = proposal.ruleId,
              lastTriggeredDateKey = proposal.dateKey,
            ),
          )
        } else {
          loadedVestiary.copy(
            activeWardrobeId = proposal.targetWardrobeId,
            activeEntranceOnlyWardrobeId = null,
            auntieMame = loadedVestiary.auntieMame.copy(
              lastAppliedRuleId = proposal.ruleId,
              lastTriggeredDateKey = proposal.dateKey,
            ),
          )
        }
      } else loadedVestiary
      _vestiaryState.value = withProposal
      _vestiaryAssetCount.value = vestiaryRepo.getAssetInventory().size
      val entAtm = withProposal.entranceWardrobe.atmospherics
      vestiaryRepo.playOptionalEntranceTone(entAtm.entranceSoundEnabled, entAtm.entranceSoundAssetSha256, entAtm.entranceSoundVolume)

      // Apply workspace opening destination only on clean initial Threshold boot
      if (initialScreen == AppScreen.THRESHOLD && !withProposal.safeModeActive && withProposal.pendingMameProposal == null) {
        when (withProposal.activeWorkspace.openingDestination) {
          OpeningDestination.THRESHOLD -> Unit
          OpeningDestination.ARCHIVE -> navigateTo(AppScreen.ARCHIVE)
          OpeningDestination.PROSCENIUM -> navigateTo(AppScreen.PROSCENIUM)
          OpeningDestination.VESTIARY -> navigateTo(AppScreen.VESTIARY)
          OpeningDestination.RESUME_LAST -> {
            val targetId = savedStateHandle.get<String>(KEY_PROJECT_ID) ?: lastActiveProjectId.value
            if (!targetId.isNullOrBlank()) {
              val loadedDoc = projectRepo.loadProject(targetId)
              if (loadedDoc != null) {
                _activeDocument.value = loadedDoc
                preloadLayerBitmaps(loadedDoc)
                navigateTo(AppScreen.WORKSTATION)
              }
            }
          }
        }
      }
    }
    val restoredProjectId = savedStateHandle.get<String>(KEY_PROJECT_ID)
    if (restoredProjectId != null && initialScreen != AppScreen.THRESHOLD && initialScreen != AppScreen.ARCHIVE) {
      viewModelScope.launch {
        val loaded = projectRepo.loadProject(restoredProjectId)
        if (loaded != null) {
          _activeDocument.value = loaded
          preloadLayerBitmaps(loaded)
        } else if (initialScreen == AppScreen.WORKSTATION) {
          navigateTo(AppScreen.ARCHIVE)
        }
      }
    }
  }

  fun navigateTo(target: AppScreen) {
    if (target == AppScreen.FIELD_MANUAL) {
      openFieldManual()
      return
    }
    val cur = _screen.value
    _fieldManualVisible.value = false
    if (target != cur) {
      chamberHistory = ChamberNavigation.advance(chamberHistory, cur, target)
    }
    _screen.value = target
    savedStateHandle[KEY_SCREEN] = target.name
  }

  fun returnFromSecondary() {
    val back = ChamberNavigation.retreat(chamberHistory, _screen.value, _activeDocument.value != null)
    chamberHistory = back.remaining
    _fieldManualVisible.value = false
    _screen.value = back.destination
    savedStateHandle[KEY_SCREEN] = back.destination.name
  }

  fun handleCommandTarget(target: CommandTarget) {
    when (target) {
      CommandTarget.GENESIS -> navigateTo(AppScreen.GENESIS)
      CommandTarget.ARCHIVE -> navigateTo(AppScreen.ARCHIVE)
      CommandTarget.MULTIPLICATION -> navigateTo(AppScreen.MULTIPLICATION)
      CommandTarget.AUTO_DISSECTION -> navigateTo(AppScreen.AUTO_DISSECTION)
      CommandTarget.FONT_FOUNDRY -> navigateTo(AppScreen.FONT_FOUNDRY)
      CommandTarget.TYPE_ATELIER -> navigateTo(AppScreen.TYPE_ATELIER)
      CommandTarget.MATERIAL_VAULT -> navigateTo(AppScreen.MATERIAL_VAULT)
      CommandTarget.MATERIAL_FOUNDRY -> navigateTo(AppScreen.MATERIAL_FOUNDRY)
      CommandTarget.FORM_PHANTOM -> navigateTo(AppScreen.FORM_PHANTOM)
      CommandTarget.PRESERVATION -> navigateTo(AppScreen.PRESERVATION)
      CommandTarget.PERSONALIZATION -> navigateTo(AppScreen.PERSONALIZATION)
      CommandTarget.EXPERIMENTAL_LAB -> navigateTo(AppScreen.EXPERIMENTAL_LAB)
      CommandTarget.SPECIMEN_CHAMBER -> navigateTo(AppScreen.SPECIMEN_CHAMBER)
      CommandTarget.IDENTITY_AUTOMATION -> navigateTo(AppScreen.IDENTITY_AUTOMATION)
      CommandTarget.REINCARNATION -> navigateTo(AppScreen.REINCARNATION)
      CommandTarget.EDITIONS_STUDIO -> navigateTo(AppScreen.EDITIONS_STUDIO)
      CommandTarget.WORKFLOW_STUDIO -> navigateTo(AppScreen.WORKFLOW_STUDIO)
      CommandTarget.PROSCENIUM -> navigateTo(AppScreen.PROSCENIUM)
      CommandTarget.VESTIARY -> navigateTo(AppScreen.VESTIARY)
      CommandTarget.LAYERS -> openToolOrArchive(WorkstationTool.LAYERS)
      CommandTarget.COLOR_LAB -> openToolOrArchive(WorkstationTool.COLOR)
      CommandTarget.CHROMATIC_ISOLATION -> openToolOrArchive(WorkstationTool.CHROMATIC)
      CommandTarget.DARKROOM -> openToolOrArchive(WorkstationTool.DARKROOM)
      CommandTarget.DARKROOM_SUPREME -> navigateTo(AppScreen.DARKROOM_SUPREME)
      CommandTarget.DISSECTION -> openToolOrArchive(WorkstationTool.DISSECTION)
      CommandTarget.EXPORT -> openToolOrArchive(WorkstationTool.EXPORT)
      CommandTarget.FIELD_MANUAL -> openFieldManual(null)
    }
  }

  fun openFieldManual(topicId: String? = null) {
    _fieldManualTopicId.value = topicId
    _fieldManualVisible.value = true
  }

  fun returnFromFieldManual() {
    _fieldManualVisible.value = false
  }

  /** Open the exact tool demonstrated by a Field Manual article. */
  fun openFieldManualLesson(topicId: String, target: CommandTarget) {
    when (topicId) {
      "transform" -> openToolOrArchive(WorkstationTool.TRANSFORM)
      "type" -> openToolOrArchive(WorkstationTool.TYPE)
      "blend" -> openToolOrArchive(WorkstationTool.BLEND)
      "geometry", "phantom" -> {
        selectFormPhantomTab(if (topicId == "phantom") com.example.ui.screens.formphantom.FormPhantomTab.PHANTOM else com.example.ui.screens.formphantom.FormPhantomTab.GEOMETRY)
        handleCommandTarget(target)
      }
      "proof", "editions", "batch", "guides", "fitting", "evidence" -> {
        selectEditionsTab(when (topicId) {
          "editions" -> com.example.ui.screens.editions.M6Tab.EDITIONS
          "batch" -> com.example.ui.screens.editions.M6Tab.BATCH
          "guides" -> com.example.ui.screens.editions.M6Tab.GUIDES
          "fitting" -> com.example.ui.screens.editions.M6Tab.FITTING
          "evidence" -> com.example.ui.screens.editions.M6Tab.EVIDENCE
          else -> com.example.ui.screens.editions.M6Tab.PROOF17
        })
        handleCommandTarget(target)
      }
      else -> handleCommandTarget(target)
    }
  }

  fun loadOrResetFieldManualDemo(
    demoId: String,
    reset: Boolean,
    destination: CommandTarget,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val fullId = "${com.example.domain.manual.FieldManualDemoFactory.DEMO_ID_PREFIX}$demoId"
        val existing = if (!reset) projectRepo.loadProject(fullId) else null
        val doc = if (existing != null) {
          existing
        } else {
          val stageSha = assetRepo.importRawImageBytes(
            "demo_stage.png",
            com.example.domain.manual.FieldManualDemoFactory.buildDemoStagePngBytes(),
          ).getOrThrow().sha256
          val emblemSha = assetRepo.importRawImageBytes(
            "demo_cutout_emblem.png",
            com.example.domain.manual.FieldManualDemoFactory.buildTransparentEmblemPngBytes(),
          ).getOrThrow().sha256
          val swatchSha = assetRepo.importRawImageBytes(
            "demo_woven_swatch.png",
            com.example.domain.manual.FieldManualDemoFactory.buildSyntheticSwatchPngBytes(),
          ).getOrThrow().sha256
          val created = com.example.domain.manual.FieldManualDemoFactory.createDemoDocument(
            demoId = demoId,
            stageSha256 = stageSha,
            emblemSha256 = emblemSha,
            swatchSha256 = swatchSha,
          )
          projectRepo.autosaveProject(created)
          created
        }
        savedStateHandle[KEY_PROJECT_ID] = doc.id
        projectRepo.setLastActiveProjectId(doc.id)
        _activeDocument.value = doc
        preloadLayerBitmaps(doc)
        _statusMessage.value = if (reset) "Demo reset: ${doc.title}" else "Loaded demo: ${doc.title}"
        handleCommandTarget(destination)
      } catch (t: Throwable) {
        _statusMessage.value = "Could not load demo: ${t.message ?: "error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun openToolOrArchive(tool: WorkstationTool) {
    if (_activeDocument.value != null) {
      _activeTool.value = tool
      navigateTo(AppScreen.WORKSTATION)
    } else {
      _statusMessage.value = "Open or create a composition first."
      navigateTo(AppScreen.ARCHIVE)
    }
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun resumeLastProject() {
    viewModelScope.launch {
      val id = projectRepo.getLastActiveProjectId()
      if (id == null) {
        navigateTo(AppScreen.ARCHIVE)
        return@launch
      }
      openProject(id)
    }
  }

  fun openProject(projectId: String) {
    viewModelScope.launch {
      val loaded = projectRepo.loadProject(projectId)
      if (loaded == null) {
        _statusMessage.value = "Project record could not be loaded."
        return@launch
      }
      _activeDocument.value = loaded
      savedStateHandle[KEY_PROJECT_ID] = loaded.id
      projectRepo.setLastActiveProjectId(loaded.id)
      _viewport.value = ViewportState(handMode = personalization.value.defaultHandMode)
      _interactionMode.value = StageInteractionMode.STANDARD
      _pendingPolygonPoints.value = emptyList()
      _beforeAfterRaw.value = false
      _activeTool.value = if (loaded.selectedLayer is TextLayer) WorkstationTool.TYPE else WorkstationTool.TRANSFORM
      preloadLayerBitmaps(loaded)
      navigateTo(AppScreen.WORKSTATION)
    }
  }

  fun createProjectFromGenesis(
    title: String,
    preset: CanvasPreset,
    widthPx: Int,
    heightPx: Int,
    isTransparent: Boolean,
    backgroundColorArgb: Int,
  ) {
    viewModelScope.launch {
      val finalTitle =
        title.trim().ifEmpty {
          if (preset == CanvasPreset.ALBUM_3000) "Composition 3000" else "Untitled Study"
        }
      val doc =
        projectRepo.createProject(
          title = finalTitle,
          widthPx = widthPx.coerceIn(64, 6000),
          heightPx = heightPx.coerceIn(64, 6000),
          isTransparent = isTransparent,
          backgroundColorArgb = backgroundColorArgb,
        )
      _activeDocument.value = doc
      savedStateHandle[KEY_PROJECT_ID] = doc.id
      _viewport.value = ViewportState(handMode = personalization.value.defaultHandMode)
      _interactionMode.value = StageInteractionMode.STANDARD
      _activeTool.value = WorkstationTool.TRANSFORM
      _transformSubTab.value = TransformSubTab.POSITION
      scheduleThumbnailRefresh(doc)
      navigateTo(AppScreen.WORKSTATION)
    }
  }

  fun duplicateProjectInArchive(projectId: String) {
    viewModelScope.launch {
      val copy = projectRepo.duplicateProject(projectId)
      if (copy != null) {
        preloadLayerBitmaps(copy)
        scheduleThumbnailRefresh(copy)
        _statusMessage.value = "Duplicated \"${copy.title}\"."
      }
    }
  }

  fun renameProjectInArchive(projectId: String, title: String) {
    viewModelScope.launch {
      projectRepo.renameProject(projectId, title)
      val cur = _activeDocument.value
      if (cur?.id == projectId) {
        _activeDocument.value = cur.copy(title = title.trim().ifEmpty { cur.title })
      }
    }
  }

  fun toggleProjectStatusInArchive(projectId: String) {
    viewModelScope.launch { projectRepo.toggleProjectStatus(projectId) }
  }

  fun deleteProjectInArchive(projectId: String) {
    viewModelScope.launch {
      projectRepo.deleteProject(projectId)
      if (_activeDocument.value?.id == projectId) {
        _activeDocument.value = null
        savedStateHandle.remove<String>(KEY_PROJECT_ID)
      }
    }
  }

  fun renameActiveProject(title: String) {
    val current = _activeDocument.value ?: return
    val clean = title.trim()
    if (clean.isEmpty() || clean == current.title) return
    commitDocumentChange("Rename project") { it.copy(title = clean) }
  }

  fun setActiveTool(tool: WorkstationTool) {
    _activeTool.value = tool
    if (tool != WorkstationTool.COLOR && tool != WorkstationTool.CHROMATIC && _interactionMode.value == StageInteractionMode.EYEDROPPER) {
      _interactionMode.value = StageInteractionMode.STANDARD
    }
    if (tool != WorkstationTool.DISSECTION && (_interactionMode.value == StageInteractionMode.MASK_BRUSH || _interactionMode.value == StageInteractionMode.MASK_POLYGON)) {
      _interactionMode.value = StageInteractionMode.STANDARD
    }
    if (tool != WorkstationTool.DARKROOM) {
      _beforeAfterRaw.value = false
    }
  }

  fun setTransformSubTab(tab: TransformSubTab) {
    _transformSubTab.value = tab
  }

  fun setInteractionMode(mode: StageInteractionMode) {
    _interactionMode.value = mode
  }

  fun toggleEyedropperMode() {
    _interactionMode.value =
      if (_interactionMode.value == StageInteractionMode.EYEDROPPER) StageInteractionMode.STANDARD
      else StageInteractionMode.EYEDROPPER
  }

  fun toggleEyedropperSourceMode() {
    _eyedropperSourceOnly.value = !_eyedropperSourceOnly.value
  }

  fun updateMaskBrush(settings: MaskBrushSettings) {
    _maskBrush.value = settings
  }

  fun toggleBeforeAfter() {
    _beforeAfterRaw.value = !_beforeAfterRaw.value
  }

  fun setSampledColor(argb: Int) {
    _sampledColorArgb.value = argb
  }

  fun onEyedropperSampled(argb: Int) {
    _sampledColorArgb.value = argb
    _interactionMode.value = StageInteractionMode.STANDARD
    _statusMessage.value = "Sampled #${"%06X".format(argb and 0xFFFFFF)}."
  }

  fun updateViewport(transform: (ViewportState) -> ViewportState) {
    val updated = transform(_viewport.value)
    _viewport.value = updated.copy(zoomMultiplier = updated.zoomMultiplier.coerceIn(0.25f, 40f))
  }

  fun setZoomMultiplier(zoom: Float) {
    updateViewport { it.copy(zoomMultiplier = zoom) }
  }

  fun resetViewportFit() {
    _viewport.value = _viewport.value.copy(zoomMultiplier = 1f, panX = 0f, panY = 0f)
  }

  fun toggleHandMode() {
    _viewport.value = _viewport.value.copy(handMode = !_viewport.value.handMode)
  }

  fun toggleFocusMode() {
    _viewport.value = _viewport.value.copy(focusMode = !_viewport.value.focusMode)
  }

  fun importPhotoUri(uri: Uri) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = assetRepo.importImageUri(uri)
      _isBusy.value = false
      res
        .onSuccess { asset ->
          assetRepo.loadPreviewBitmap(asset.sha256)
          _bitmapGeneration.value++
          val scale = minOf((doc.widthPx * 0.78f) / asset.widthPx.toFloat(), (doc.heightPx * 0.78f) / asset.heightPx.toFloat())
          val baseW = (asset.widthPx * scale).coerceAtLeast(120f)
          val baseH = (asset.heightPx * scale).coerceAtLeast(120f)
          val layer =
            ImageLayer(
              name = asset.originalName.substringBeforeLast('.').ifBlank { "Image" },
              assetSha256 = asset.sha256,
              sourceWidth = asset.widthPx,
              sourceHeight = asset.heightPx,
              centerX = doc.widthPx / 2f,
              centerY = doc.heightPx / 2f,
              baseWidth = baseW,
              baseHeight = baseH,
            )
          commitDocumentChange("Add image layer") { current ->
            current.copy(layers = current.layers + layer, selectedLayerId = layer.id, multiSelectedIds = emptySet())
          }
          _activeTool.value = WorkstationTool.TRANSFORM
          _statusMessage.value = "Imported ${asset.widthPx}×${asset.heightPx} lossless image."
        }
        .onFailure { _statusMessage.value = it.message ?: "Image import failed." }
    }
  }

  fun replaceImageLayerUri(layerId: String, uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = assetRepo.importImageUri(uri)
      _isBusy.value = false
      res
        .onSuccess { asset ->
          assetRepo.loadPreviewBitmap(asset.sha256)
          _bitmapGeneration.value++
          commitDocumentChange("Replace image preserving frame") { current ->
            current.updateLayer(layerId) { l ->
              if (l is ImageLayer) {
                l.copy(
                  assetSha256 = asset.sha256,
                  sourceWidth = asset.widthPx,
                  sourceHeight = asset.heightPx,
                )
              } else l
            }
          }
          _statusMessage.value = "Replaced image source; bounds, crop & grades preserved."
        }
        .onFailure { _statusMessage.value = it.message ?: "Image replacement failed." }
    }
  }

  fun addTextLayer(initialText: String = "AFTER THE HOUR") {
    val doc = _activeDocument.value ?: return
    val sizePx = (minOf(doc.widthPx, doc.heightPx) * 0.065f).coerceIn(48f, 320f)
    val boxW = (doc.widthPx * 0.78f).coerceAtLeast(240f)
    val estH = measureTextHeight(initialText, null, sizePx, boxW)
    val layer =
      TextLayer(
        name = initialText.take(24).ifBlank { "Type Layer" },
        text = initialText,
        fontSha256 = null,
        fontDisplayName = "Bodoni Moda Italic",
        fontSizePx = sizePx,
        colorArgb = 0xFFE7D7B5.toInt(),
        centerX = doc.widthPx / 2f,
        centerY = doc.heightPx / 2f,
        boxWidth = boxW,
        estimatedHeight = estH,
      )
    commitDocumentChange("Add type layer") { current ->
      current.copy(layers = current.layers + layer, selectedLayerId = layer.id, multiSelectedIds = emptySet())
    }
    _activeTool.value = WorkstationTool.TYPE
  }

  fun addShapeLayer(kind: ShapeKind) {
    val doc = _activeDocument.value ?: return
    val dim = minOf(doc.widthPx, doc.heightPx) * 0.36f
    val layer =
      ShapeLayer(
        name = kind.label,
        kind = kind,
        fillArgb = _sampledColorArgb.value,
        centerX = doc.widthPx / 2f,
        centerY = doc.heightPx / 2f,
        width = dim,
        height = dim,
      )
    commitDocumentChange("Add ${kind.label} shape") { current ->
      current.copy(layers = current.layers + layer, selectedLayerId = layer.id, multiSelectedIds = emptySet())
    }
    _activeTool.value = WorkstationTool.BLEND
  }

  fun importFontUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _isBusy.value = true
      val result = assetRepo.importFontUris(uris)
      _isBusy.value = false
      val parts = mutableListOf<String>()
      if (result.importedCount > 0) parts += "${result.importedCount} imported"
      if (result.duplicateCount > 0) parts += "${result.duplicateCount} duplicate skipped"
      if (result.failedCount > 0) parts += "${result.failedCount} invalid rejected"
      _statusMessage.value = "Fonts: ${parts.joinToString(" · ")}"
    }
  }

  fun toggleFontFavorite(font: FontEntity) {
    viewModelScope.launch { assetRepo.toggleFontFavorite(font.sha256, !font.isFavorite) }
  }

  fun toggleFontCollection(sha256: String, tag: String) {
    viewModelScope.launch { assetRepo.toggleFontCollection(sha256, tag) }
  }

  suspend fun loadTypefaceAsync(sha256: String?): Typeface? = assetRepo.loadTypefaceAsync(sha256)

  fun exportFontsBackupUri(uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      val res =
        withContext(Dispatchers.IO) {
          runCatching {
            val json = assetRepo.exportFontsBackupJson(includeBinary = true)
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
              it.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot write font backup file.")
          }
        }
      _isBusy.value = false
      res.onSuccess { _statusMessage.value = "Exported Font Foundry backup JSON." }
        .onFailure { _statusMessage.value = it.message ?: "Font backup export failed." }
    }
  }

  fun applyFontToSelectedTextLayer(font: FontEntity?) {
    val doc = _activeDocument.value ?: return
    val textLayer = doc.selectedLayer as? TextLayer ?: return
    viewModelScope.launch {
      if (font != null) assetRepo.markFontUsed(font.sha256)
      val display = if (font == null) "Bodoni Moda Italic" else "${font.familyName} (${font.styleName})"
      commitDocumentChange("Change typeface") { current ->
        current.updateLayer(textLayer.id) { l ->
          if (l is TextLayer) reflowTextLayer(l.copy(fontSha256 = font?.sha256, fontDisplayName = display)) else l
        }
      }
      returnFromSecondary()
    }
  }

  fun selectLayer(layerId: String?) {
    val doc = _activeDocument.value ?: return
    if (doc.selectedLayerId == layerId && doc.multiSelectedIds.isEmpty()) return
    val updated = doc.copy(selectedLayerId = layerId, multiSelectedIds = emptySet())
    _activeDocument.value = updated
    scheduleDebouncedSave(updated)
  }

  fun selectLayerAtCanvasPoint(canvasX: Float, canvasY: Float): LayerItem? {
    val doc = _activeDocument.value ?: return null
    val hit = doc.layers.asReversed().firstOrNull { LayerGeometry.hitTest(it, canvasX, canvasY) }
    selectLayer(hit?.id)
    return hit
  }

  fun beginInteractiveGesture() {
    if (pendingGestureBaseline == null) pendingGestureBaseline = _activeDocument.value
  }

  fun dragSelectedLayerBy(canvasDx: Float, canvasDy: Float) {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer ?: return
    if (selected.locked) return
    val rawCx = selected.centerX + canvasDx
    val rawCy = selected.centerY + canvasDy
    val snapped =
      if (doc.snapToCanvas) {
        LayerGeometry.snapDeltaToCanvas(selected, rawCx, rawCy, doc.widthPx, doc.heightPx)
      } else {
        com.example.domain.math.CanvasPoint(rawCx, rawCy)
      }
    _activeDocument.value =
      doc.updateLayer(selected.id) { layer ->
        when (layer) {
          is ImageLayer -> layer.copy(centerX = snapped.x, centerY = snapped.y)
          is TextLayer -> layer.copy(centerX = snapped.x, centerY = snapped.y)
          is ShapeLayer -> layer.copy(centerX = snapped.x, centerY = snapped.y)
        }
      }
  }

  fun cropSelectedImageEdgeBy(edge: CropEdge, canvasDx: Float, canvasDy: Float) {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer as? ImageLayer ?: return
    if (selected.locked) return
    _activeDocument.value =
      doc.updateLayer(selected.id) { layer ->
        if (layer is ImageLayer) LayerGeometry.applyCropEdgeDelta(layer, edge, canvasDx, canvasDy) else layer
      }
  }

  fun resizeSelectedLayerCornerBy(canvasDx: Float, canvasDy: Float) {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer ?: return
    if (selected.locked) return
    val localDelta = LayerGeometry.deltaToLocal(canvasDx, canvasDy, selected.rotationDeg)
    _activeDocument.value =
      doc.updateLayer(selected.id) { layer ->
        when (layer) {
          is ImageLayer -> {
            val curW = layer.visibleWidth.coerceAtLeast(24f)
            val curH = layer.visibleHeight.coerceAtLeast(24f)
            val ratio = curW / curH
            val nextW = (curW + localDelta.x * 2f).coerceAtLeast(36f)
            val nextH = (nextW / ratio).coerceAtLeast(36f)
            LayerGeometry.resizeImageVisible(layer, nextW, nextH)
          }
          is TextLayer -> {
            val sx = localDelta.x * 2f / layer.boxWidth.coerceAtLeast(1f)
            val sy = localDelta.y * 2f / layer.estimatedHeight.coerceAtLeast(1f)
            val delta = if (kotlin.math.abs(sx) >= kotlin.math.abs(sy)) sx else sy
            reflowTextLayer(TextSizePolicy.scale(layer, 1f + delta))
          }
          is ShapeLayer -> {
            val ratio = (layer.width / layer.height.coerceAtLeast(1f)).coerceIn(0.1f, 10f)
            val nextW = (layer.width + localDelta.x * 2f).coerceAtLeast(24f)
            layer.copy(width = nextW, height = (nextW / ratio).coerceAtLeast(24f))
          }
        }
      }
  }

  fun commitInteractiveGesture(label: String) {
    val baseline = pendingGestureBaseline ?: return
    pendingGestureBaseline = null
    val current = _activeDocument.value ?: return
    if (baseline.structurallyEqualsForHistory(current)) return
    viewModelScope.launch {
      projectRepo.commitHistoryMutation(baseline, current, label)
      scheduleThumbnailRefresh(current)
    }
  }

  fun updateSelectedTransformNumeric(
    label: String = "Transform layer",
    block: (LayerItem) -> LayerItem,
  ) {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer ?: return
    if (selected.locked && label != "Lock layer") return
    commitDocumentChange(label) { current -> current.updateLayer(selected.id) { layer ->
      val next = block(layer)
      if (next is TextLayer && layer is TextLayer &&
        (next.boxWidth != layer.boxWidth || next.fontSizePx != layer.fontSizePx || next.autoWidth != layer.autoWidth)) {
        reflowTextLayer(next)
      } else next
    } }
  }

  fun updateSelectedImageCrop(crop: CropInsets) {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer as? ImageLayer ?: return
    if (selected.locked) return
    commitDocumentChange("Crop layer") { current ->
      current.updateLayer(selected.id) { layer -> if (layer is ImageLayer) LayerGeometry.setCropInsets(layer, crop) else layer }
    }
  }

  fun toggleSnapToCanvas() {
    val doc = _activeDocument.value ?: return
    val next = doc.copy(snapToCanvas = !doc.snapToCanvas)
    _activeDocument.value = next
    scheduleDebouncedSave(next)
  }

  fun updateSelectedTextLayer(
    label: String = "Edit typography",
    transform: (TextLayer) -> TextLayer,
  ) {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer as? TextLayer ?: return
    if (selected.locked) return
    val updated = transform(selected)
    val finalized = reflowTextLayer(updated.copy(name = updated.text.take(24).ifBlank { updated.name }))
    commitDocumentChange(label) { current -> current.updateLayer(selected.id) { finalized } }
  }

  fun updateSelectedImageLayer(
    label: String,
    transform: (ImageLayer) -> ImageLayer,
  ) {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer as? ImageLayer ?: return
    commitDocumentChange(label) { current ->
      current.updateLayer(selected.id) { l -> if (l is ImageLayer) transform(l) else l }
    }
  }

  fun fitSelectedLayerToCanvas(fillMode: Boolean = false) {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer ?: return
    if (selected.locked) return
    commitDocumentChange(if (fillMode) "Fill canvas" else "Fit layer") { current ->
      current.updateLayer(selected.id) { layer -> LayerGeometry.fitLayerToCanvas(layer, current.widthPx, current.heightPx, fillMode) }
    }
  }

  fun centerSelectedLayerOnCanvas() {
    val doc = _activeDocument.value ?: return
    val selected = doc.selectedLayer ?: return
    if (selected.locked) return
    commitDocumentChange("Center layer") { current ->
      current.updateLayer(selected.id) { layer ->
        when (layer) {
          is ImageLayer -> {
            val offsetLocal = LayerGeometry.localToCanvas(layer.localVisibleCenterX, layer.localVisibleCenterY, 0f, 0f, layer.rotationDeg)
            layer.copy(centerX = current.widthPx / 2f - offsetLocal.x, centerY = current.heightPx / 2f - offsetLocal.y)
          }
          is TextLayer -> layer.copy(centerX = current.widthPx / 2f, centerY = current.heightPx / 2f)
          is ShapeLayer -> layer.copy(centerX = current.widthPx / 2f, centerY = current.heightPx / 2f)
        }
      }
    }
  }

  fun commitMaskBrushStroke(stroke: MaskOp.BrushStroke) {
    if (stroke.points.isEmpty()) return
    updateSelectedImageLayer(if (stroke.restore) "Mask restore stroke" else "Mask erase stroke") { img ->
      img.copy(maskOps = img.maskOps + stroke)
    }
  }

  fun addMaskPolygonVertex(pt: NormalizedPoint) {
    _pendingPolygonPoints.value = _pendingPolygonPoints.value + pt
  }

  fun commitPendingPolygonMask(keepInside: Boolean, featherPercent: Float) {
    val pts = _pendingPolygonPoints.value
    if (pts.size < 3) return
    _pendingPolygonPoints.value = emptyList()
    _interactionMode.value = StageInteractionMode.STANDARD
    updateSelectedImageLayer("Polygon mask") { img ->
      img.copy(maskOps = img.maskOps + MaskOp.Polygon(keepInside, pts, featherPercent))
    }
  }

  fun clearPendingPolygon() {
    _pendingPolygonPoints.value = emptyList()
  }

  fun invertSelectedMask() {
    updateSelectedImageLayer("Invert mask") { img -> img.copy(maskOps = img.maskOps + MaskOp.Invert) }
  }

  fun undoLastMaskOp() {
    updateSelectedImageLayer("Undo mask op") { img ->
      if (img.maskOps.isEmpty()) img else img.copy(maskOps = img.maskOps.dropLast(1))
    }
  }

  fun clearSelectedMask() {
    updateSelectedImageLayer("Clear mask") { img -> img.copy(maskOps = emptyList()) }
  }

  fun toggleMultiSelect(layerId: String) {
    val doc = _activeDocument.value ?: return
    val base = doc.effectiveSelectedIds()
    val next = if (layerId in base && base.size > 1) base - layerId else base + layerId
    _activeDocument.value = doc.copy(multiSelectedIds = next, selectedLayerId = layerId)
  }

  fun groupSelected(groupName: String) {
    val doc = _activeDocument.value ?: return
    val ids = doc.effectiveSelectedIds()
    if (ids.isEmpty()) return
    val clean = groupName.trim().ifEmpty { "Layer Group" }
    commitDocumentChange("Group layers") { current ->
      current.copy(
        layers = current.layers.map { l ->
          if (l.id in ids) setLayerGroup(l, clean) else l
        },
      )
    }
  }

  fun ungroupSelected() {
    val doc = _activeDocument.value ?: return
    val ids = doc.effectiveSelectedIds()
    if (ids.isEmpty()) return
    commitDocumentChange("Ungroup layers") { current ->
      current.copy(layers = current.layers.map { l -> if (l.id in ids) setLayerGroup(l, null) else l })
    }
  }

  fun alignDistribute(mode: AlignMode) {
    val doc = _activeDocument.value ?: return
    val ids = doc.effectiveSelectedIds()
    if (ids.size < 2) return
    commitDocumentChange("Align ${mode.name}") { current ->
      current.copy(layers = LayerGeometry.alignAndDistribute(current.layers, ids, mode))
    }
  }

  fun collectiveTransform(dx: Float, dy: Float, scaleFactor: Float, rotDeg: Float) {
    val doc = _activeDocument.value ?: return
    val ids = doc.effectiveSelectedIds()
    if (ids.size < 2) return
    commitDocumentChange("Collective transform") { current ->
      current.copy(layers = LayerGeometry.transformCollective(current.layers, ids, dx, dy, scaleFactor, rotDeg))
    }
  }

  fun toggleTileSettings(layerId: String, settings: MaterialTileSettings) {
    commitDocumentChange("Material tile") { current ->
      current.updateLayer(layerId) { l -> if (l is ImageLayer) l.copy(tileSettings = settings) else l }
    }
  }

  fun saveEffectStack(name: String) {
    val layer = _activeDocument.value?.selectedLayer ?: return
    viewModelScope.launch {
      val stack =
        LayerEffectStack(
          name = name,
          blendMode = layer.blendMode,
          opacity = layer.opacity,
          effects = layer.effects,
          adjustments = (layer as? ImageLayer)?.adjustments ?: com.example.domain.model.BasicAdjustments(),
          materialTreatment = (layer as? ImageLayer)?.materialTreatment ?: com.example.domain.model.MaterialTreatmentState(),
          opticalGrade = (layer as? ImageLayer)?.opticalGrade,
        )
      libraryRepo.saveEffectStack(stack)
      _statusMessage.value = "Saved Effect Stack \"${stack.name}\"."
    }
  }

  fun applyEffectStack(stack: LayerEffectStack) {
    val selected = _activeDocument.value?.selectedLayer ?: return
    commitDocumentChange("Apply ${stack.name}") { current ->
      current.updateLayer(selected.id) { l ->
        when (l) {
          is ImageLayer ->
            l.copy(
              blendMode = stack.blendMode,
              opacity = stack.opacity,
              effects = stack.effects,
              adjustments = stack.adjustments,
              materialTreatment = stack.materialTreatment,
              opticalGrade = stack.opticalGrade ?: l.opticalGrade,
            )
          is TextLayer -> l.copy(blendMode = stack.blendMode, opacity = stack.opacity, effects = stack.effects)
          is ShapeLayer -> l.copy(blendMode = stack.blendMode, opacity = stack.opacity, effects = stack.effects)
        }
      }
    }
  }

  fun applyInkToSelection(argb: Int) {
    val selected = _activeDocument.value?.selectedLayer ?: return
    commitDocumentChange("Apply Ink") { current ->
      current.updateLayer(selected.id) { l ->
        when (l) {
          is TextLayer -> l.copy(colorArgb = argb)
          is ShapeLayer -> l.copy(fillArgb = argb)
          is ImageLayer -> l.copy(materialTreatment = l.materialTreatment.copy(lightArgb = argb))
        }
      }
    }
  }

  fun applyGradientToSelection(gradient: PaletteGradientSpec) {
    if (_activeDocument.value?.selectedLayer == null) {
      _statusMessage.value = "Select a layer to apply gradient."
      return
    }
    commitDocumentChange("Apply gradient") { current ->
      libraryRepo.applyGradientToSelectedLayer(current, gradient)
    }
  }

  fun savePalette(name: String, colors: List<Int>) {
    viewModelScope.launch {
      libraryRepo.savePalette(name, colors)
      _statusMessage.value = "Saved palette \"$name\"."
    }
  }

  fun savePaletteFull(
    name: String,
    colors: List<Int>,
    collectionName: String,
    tags: List<String>,
    lockedIndices: Set<Int>,
    gradient: PaletteGradientSpec,
  ) {
    viewModelScope.launch {
      libraryRepo.savePalette(
        name = name,
        colorsArgb = colors,
        collectionName = collectionName,
        tags = tags,
        lockedIndices = lockedIndices,
        gradient = gradient,
      )
      _statusMessage.value = "Saved palette \"$name\"."
    }
  }

  fun togglePaletteSwatchLock(palette: NamedPalette, index: Int) {
    viewModelScope.launch {
      val nextLocks =
        if (index in palette.lockedIndices) palette.lockedIndices - index
        else palette.lockedIndices + index
      libraryRepo.updatePaletteMeta(palette = palette, newLocks = nextLocks)
    }
  }

  fun reorderPalette(id: String, delta: Int) {
    viewModelScope.launch { libraryRepo.reorderPalette(id, delta) }
  }

  fun updatePaletteMeta(
    palette: NamedPalette,
    newName: String,
    newCollection: String,
    newTags: List<String>,
  ) {
    viewModelScope.launch {
      libraryRepo.updatePaletteMeta(
        palette = palette,
        newName = newName,
        newCollection = newCollection,
        newTags = newTags,
      )
      _statusMessage.value = "Updated palette \"$newName\"."
    }
  }

  fun duplicatePalette(palette: NamedPalette) {
    viewModelScope.launch {
      libraryRepo.savePalette(
        name = "${palette.name} Copy",
        colorsArgb = palette.colorsArgb,
        collectionName = palette.collectionName,
        tags = palette.tags,
        lockedIndices = palette.lockedIndices,
        gradient = palette.gradient,
      )
      _statusMessage.value = "Duplicated \"${palette.name}\"."
    }
  }

  fun deletePalette(id: String) {
    viewModelScope.launch {
      libraryRepo.deletePalette(id)
      _statusMessage.value = "Deleted palette."
    }
  }

  fun applyPaletteSelective(
    palette: NamedPalette,
    toBackground: Boolean,
    toText: Boolean,
    toShapes: Boolean,
    toImages: Boolean,
    respectExistingSlots: Boolean,
  ) {
    if (_activeDocument.value == null) return
    commitDocumentChange("Apply palette ${palette.name}") { current ->
      libraryRepo.applyPaletteSelective(
        doc = current,
        colorsArgb = palette.colorsArgb,
        applyToBackground = toBackground,
        applyToText = toText,
        applyToShapes = toShapes,
        applyToImages = toImages,
        respectExistingSlots = respectExistingSlots,
      )
    }
    _statusMessage.value = "Applied \"${palette.name}\"."
  }

  fun importPalettesPayload(raw: String) {
    viewModelScope.launch {
      libraryRepo.importPalettesPayload(raw)
        .onSuccess { count -> _statusMessage.value = "Imported $count palette(s)." }
        .onFailure { _statusMessage.value = it.message ?: "Palette import failed." }
    }
  }

  fun importPalettesFromUri(uri: Uri) {
    viewModelScope.launch {
      val raw =
        withContext(Dispatchers.IO) {
          runCatching {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use {
              it.bufferedReader(Charsets.UTF_8).readText()
            }
          }.getOrNull()
        }
      if (raw.isNullOrBlank()) {
        _statusMessage.value = "Palette file could not be read."
      } else {
        importPalettesPayload(raw)
      }
    }
  }

  fun exportAllPalettesToUri(uri: Uri) {
    viewModelScope.launch {
      val res =
        withContext(Dispatchers.IO) {
          runCatching {
            val json = libraryRepo.exportAllPalettesJson()
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
              it.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot write palette JSON file.")
          }
        }
      res.onSuccess { _statusMessage.value = "Exported palette library JSON." }
        .onFailure { _statusMessage.value = it.message ?: "Palette export failed." }
    }
  }

  fun saveChromaticRecipe(name: String, state: ChromaticAuthorityState) {
    viewModelScope.launch {
      libraryRepo.saveChromaticRecipe(name, state)
      _statusMessage.value = "Saved Chromatic Recipe \"$name\"."
    }
  }

  fun saveSorceryPreset(name: String, state: TypographicSorceryState) {
    viewModelScope.launch {
      libraryRepo.saveSorceryPreset(name, state)
      _statusMessage.value = "Saved Sorcery Preset \"$name\"."
    }
  }

  fun saveBrandKit(name: String, fontSha256: String?, fontDisplayName: String, colors: List<Int>) {
    viewModelScope.launch {
      libraryRepo.saveBrandKit(name, fontSha256, fontDisplayName, colors)
      _statusMessage.value = "Saved Brand Kit \"$name\"."
    }
  }

  fun applyBrandKit(kit: BrandKit) {
    val selected = _activeDocument.value?.selectedLayer ?: return
    val primaryInk = kit.colorsArgb.firstOrNull() ?: return
    commitDocumentChange("Apply Brand Kit ${kit.name}") { current ->
      current.updateLayer(selected.id) { l ->
        when (l) {
          is TextLayer ->
            l.copy(
              fontSha256 = kit.fontSha256 ?: l.fontSha256,
              fontDisplayName = if (kit.fontSha256 != null) kit.fontDisplayName else l.fontDisplayName,
              colorArgb = primaryInk,
            )
          is ShapeLayer ->
            l.copy(
              fillArgb = primaryInk,
              effects = l.effects.copy(secondaryColorArgb = kit.colorsArgb.getOrElse(1) { primaryInk }),
            )
          is ImageLayer -> l
        }
      }
    }
  }

  fun moveLayerOrder(layerId: String, delta: Int) {
    commitDocumentChange("Reorder layer") { current ->
      val idx = current.layers.indexOfFirst { it.id == layerId }
      if (idx < 0) return@commitDocumentChange current
      val target = (idx + delta).coerceIn(0, current.layers.lastIndex)
      if (idx == target) return@commitDocumentChange current
      val mutable = current.layers.toMutableList()
      val item = mutable.removeAt(idx)
      mutable.add(target, item)
      current.copy(layers = mutable)
    }
  }

  fun toggleLayerVisibility(layerId: String) {
    commitDocumentChange("Toggle visibility") { current ->
      current.updateLayer(layerId) { l ->
        when (l) {
          is ImageLayer -> l.copy(visible = !l.visible)
          is TextLayer -> l.copy(visible = !l.visible)
          is ShapeLayer -> l.copy(visible = !l.visible)
        }
      }
    }
  }

  fun toggleLayerLock(layerId: String) {
    commitDocumentChange("Toggle lock") { current ->
      current.updateLayer(layerId) { l ->
        when (l) {
          is ImageLayer -> l.copy(locked = !l.locked)
          is TextLayer -> l.copy(locked = !l.locked)
          is ShapeLayer -> l.copy(locked = !l.locked)
        }
      }
    }
  }

  fun duplicateLayer(layerId: String) {
    commitDocumentChange("Duplicate layer") { current ->
      val idx = current.layers.indexOfFirst { it.id == layerId }
      if (idx < 0) return@commitDocumentChange current
      val src = current.layers[idx]
      val copy =
        when (src) {
          is ImageLayer -> src.copy(id = UUID.randomUUID().toString(), name = "${src.name} Copy", centerX = src.centerX + 48f, centerY = src.centerY + 48f)
          is TextLayer -> src.copy(id = UUID.randomUUID().toString(), name = "${src.name} Copy", centerX = src.centerX + 48f, centerY = src.centerY + 48f)
          is ShapeLayer -> src.copy(id = UUID.randomUUID().toString(), name = "${src.name} Copy", centerX = src.centerX + 48f, centerY = src.centerY + 48f)
        }
      val mutable = current.layers.toMutableList()
      mutable.add(idx + 1, copy)
      current.copy(layers = mutable, selectedLayerId = copy.id)
    }
  }

  fun renameLayer(layerId: String, newName: String) {
    val clean = newName.trim()
    if (clean.isEmpty()) return
    commitDocumentChange("Rename layer") { current ->
      current.updateLayer(layerId) { l ->
        when (l) {
          is ImageLayer -> l.copy(name = clean)
          is TextLayer -> l.copy(name = clean)
          is ShapeLayer -> l.copy(name = clean)
        }
      }
    }
  }

  fun deleteLayer(layerId: String) {
    commitDocumentChange("Delete layer") { current ->
      val nextLayers = current.layers.filterNot { it.id == layerId }
      val nextSelected = if (current.selectedLayerId == layerId) nextLayers.lastOrNull()?.id else current.selectedLayerId
      current.copy(layers = nextLayers, selectedLayerId = nextSelected, multiSelectedIds = current.multiSelectedIds - layerId)
    }
  }

  // Vault & Material Foundry
  suspend fun loadVaultPreviewAsync(sha256: String): Bitmap? = assetRepo.loadPreviewBitmap(sha256, maxEdge = 600)

  fun batchImportVaultUris(uris: List<Uri>, category: VaultCategory) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _isBusy.value = true
      var imported = 0
      uris.forEach { uri ->
        assetRepo.importImageUri(uri).onSuccess { asset ->
          libraryRepo.saveVaultAsset(asset.sha256, asset.originalName.substringBeforeLast('.'), category)
          imported++
        }
      }
      _isBusy.value = false
      _statusMessage.value = "Vault: imported $imported material(s)."
    }
  }

  fun saveSelectedLayerToVault() {
    val img = _activeDocument.value?.selectedLayer as? ImageLayer ?: return
    viewModelScope.launch {
      libraryRepo.saveVaultAsset(img.assetSha256, img.name, VaultCategory.OTHER, collectionName = "Workstation")
      _statusMessage.value = "Saved \"${img.name}\" to Material Vault."
    }
  }

  fun insertVaultItemIntoActiveDoc(item: VaultAssetEntity, asTile: Boolean) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      val bmp = assetRepo.loadPreviewBitmap(item.assetSha256)
      val w = bmp?.width ?: 1024
      val h = bmp?.height ?: 1024
      _bitmapGeneration.value++
      val scale = minOf((doc.widthPx * 0.72f) / w.coerceAtLeast(1), (doc.heightPx * 0.72f) / h.coerceAtLeast(1))
      val layer =
        ImageLayer(
          name = item.name,
          assetSha256 = item.assetSha256,
          sourceWidth = w,
          sourceHeight = h,
          centerX = doc.widthPx / 2f,
          centerY = doc.heightPx / 2f,
          baseWidth = if (asTile) doc.widthPx.toFloat() else (w * scale).coerceAtLeast(120f),
          baseHeight = if (asTile) doc.heightPx.toFloat() else (h * scale).coerceAtLeast(120f),
          tileSettings = MaterialTileSettings(isSeamlessTile = asTile),
        )
      commitDocumentChange("Insert from Vault") { current ->
        current.copy(layers = current.layers + layer, selectedLayerId = layer.id)
      }
      navigateTo(AppScreen.WORKSTATION)
    }
  }

  fun updateVaultItem(item: VaultAssetEntity) {
    viewModelScope.launch { libraryRepo.updateVaultAsset(item) }
  }

  fun deleteVaultItem(id: String) {
    viewModelScope.launch { libraryRepo.deleteVaultAsset(id) }
  }

  fun saveGeneratedMaterialToVault(name: String, bitmap: Bitmap) {
    viewModelScope.launch {
      _isBusy.value = true
      val asset = assetRepo.saveGeneratedBitmapAsAsset(name, bitmap)
      libraryRepo.saveVaultAsset(asset.sha256, name, VaultCategory.TEXTURES, collectionName = "Material Foundry", isProcedural = true)
      _isBusy.value = false
      _statusMessage.value = "Saved \"$name\" to Material Vault."
    }
  }

  fun insertGeneratedMaterial(name: String, bitmap: Bitmap, blend: LayerBlendMode, opacity: Float, seamlessTile: Boolean) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val asset = assetRepo.saveGeneratedBitmapAsAsset(name, bitmap)
      assetRepo.loadPreviewBitmap(asset.sha256)
      _bitmapGeneration.value++
      _isBusy.value = false
      val layer =
        ImageLayer(
          name = name,
          assetSha256 = asset.sha256,
          sourceWidth = asset.widthPx,
          sourceHeight = asset.heightPx,
          centerX = doc.widthPx / 2f,
          centerY = doc.heightPx / 2f,
          baseWidth = doc.widthPx.toFloat(),
          baseHeight = doc.heightPx.toFloat(),
          blendMode = blend,
          opacity = opacity,
          tileSettings = MaterialTileSettings(isSeamlessTile = seamlessTile, scale = 1f),
        )
      commitDocumentChange("Insert procedural texture") { current ->
        current.copy(layers = current.layers + layer, selectedLayerId = layer.id)
      }
      navigateTo(AppScreen.WORKSTATION)
    }
  }

  // Multiplication (Multipage Books & Colorways)
  fun createBookFromActiveDoc() {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      val book = libraryRepo.createBookFromDocument("${doc.title} Book", doc)
      _activeBookId.value = book.id
      _statusMessage.value = "Created book \"${book.title}\"."
    }
  }

  fun addBookPage() {
    val book = activeBook.value ?: return
    val baseDoc = _activeDocument.value ?: book.pages.lastOrNull()?.document ?: return
    val nextPage = BookPage(name = "Page ${book.pages.size + 1}", document = baseDoc.copy(id = UUID.randomUUID().toString()))
    updateActiveBook(book.copy(pages = book.pages + nextPage, activePageIndex = book.pages.size))
  }

  fun duplicateBookPage(index: Int) {
    val book = activeBook.value ?: return
    val src = book.pages.getOrNull(index) ?: return
    val copy = BookPage(name = "${src.name} Copy", document = src.document.copy(id = UUID.randomUUID().toString()))
    val mutable = book.pages.toMutableList()
    mutable.add(index + 1, copy)
    updateActiveBook(book.copy(pages = mutable, activePageIndex = index + 1))
  }

  fun deleteBookPage(index: Int) {
    val book = activeBook.value ?: return
    if (book.pages.size <= 1) return
    val mutable = book.pages.toMutableList()
    mutable.removeAt(index)
    updateActiveBook(book.copy(pages = mutable, activePageIndex = book.activePageIndex.coerceIn(0, mutable.lastIndex)))
  }

  fun moveBookPage(fromIndex: Int, delta: Int) {
    val book = activeBook.value ?: return
    val toIndex = (fromIndex + delta).coerceIn(0, book.pages.lastIndex)
    if (fromIndex == toIndex) return
    val mutable = book.pages.toMutableList()
    val item = mutable.removeAt(fromIndex)
    mutable.add(toIndex, item)
    updateActiveBook(book.copy(pages = mutable, activePageIndex = toIndex))
  }

  fun selectBookPageToEdit(index: Int) {
    val book = activeBook.value ?: return
    val page = book.pages.getOrNull(index) ?: return
    viewModelScope.launch {
      libraryRepo.upsertBook(book.copy(activePageIndex = index))
      _activeDocument.value = page.document
      preloadLayerBitmaps(page.document)
      navigateTo(AppScreen.WORKSTATION)
    }
  }

  fun captureMasterFromActivePage() {
    val book = activeBook.value ?: return
    val masterDoc = _activeDocument.value ?: book.pages.getOrNull(book.activePageIndex)?.document ?: return
    updateActiveBook(book.copy(masterDocument = masterDoc))
    _statusMessage.value = "Captured Master layout."
  }

  fun syncMasterToBookPages() {
    val book = activeBook.value ?: return
    val master = book.masterDocument ?: return
    val synced = book.pages.map { p ->
      p.copy(document = p.document.copy(layers = master.layers, widthPx = master.widthPx, heightPx = master.heightPx))
    }
    updateActiveBook(book.copy(pages = synced))
    _statusMessage.value = "Synced Master across ${synced.size} pages."
  }

  fun assignBackgroundColorSlot(slot: Int) {
    commitDocumentChange("Background Ink Slot") { it.copy(backgroundColorSlot = slot) }
  }

  fun assignSelectedLayerFillSlot(slot: Int) {
    val selected = _activeDocument.value?.selectedLayer ?: return
    commitDocumentChange("Assign Ink Slot $slot") { current ->
      current.updateLayer(selected.id) { l ->
        val nextSlots = l.colorSlots.toMutableMap().apply { put("fill", slot) }
        when (l) {
          is TextLayer -> l.copy(colorSlots = nextSlots)
          is ShapeLayer -> l.copy(colorSlots = nextSlots)
          is ImageLayer -> l.copy(colorSlots = nextSlots)
        }
      }
    }
  }

  fun applyPaletteToActivePage(palette: NamedPalette) {
    commitDocumentChange("Apply colorway ${palette.name}") { doc ->
      libraryRepo.applyPaletteColorways(doc, palette.colorsArgb)
    }
  }

  fun generateBookColorwayPages(selectedPalettes: List<NamedPalette>) {
    val book = activeBook.value ?: return
    val sourceDoc = _activeDocument.value ?: book.pages.getOrNull(book.activePageIndex)?.document ?: return
    val generated =
      selectedPalettes.map { pal ->
        BookPage(
          name = pal.name,
          document = libraryRepo.applyPaletteColorways(sourceDoc.copy(id = UUID.randomUUID().toString()), pal.colorsArgb),
        )
      }
    updateActiveBook(book.copy(pages = book.pages + generated))
    _statusMessage.value = "Generated ${generated.size} colorway pages."
  }

  fun exportBookPagesZipUri(uri: Uri) {
    val book = activeBook.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val items = book.pages.map { it.name to it.document }
      val report = batchExporter.exportNamedDocumentsZip(items, uri, defaultDisplayTypeface)
      _isBusy.value = false
      _statusMessage.value = "Exported ${report.succeededCount} book pages ZIP (${report.failedCount} failed)."
    }
  }

  fun exportBookContactSheetUri(uri: Uri) {
    val book = activeBook.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = batchExporter.exportBookContactSheetPng(book.pages, uri, defaultDisplayTypeface)
      _isBusy.value = false
      res.onSuccess { _statusMessage.value = "Exported $it." }
        .onFailure { _statusMessage.value = it.message ?: "Contact sheet export failed." }
    }
  }

  private fun updateActiveBook(book: BookDocument) {
    _activeBookId.value = book.id
    viewModelScope.launch { libraryRepo.upsertBook(book) }
  }

  // N3 Offline Heuristic Auto Dissection Queue
  fun runSingleLayerIsolation(mode: SegmentationMode, tolerance: Float, feather: Float, refine: Boolean) {
    val imgLayer = _activeDocument.value?.selectedLayer as? ImageLayer ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res =
        withContext(Dispatchers.Default) {
          val src = assetRepo.loadPreviewBitmap(imgLayer.assetSha256) ?: return@withContext null
          val matte = AutomaticDissectionEngine.generateMatte(src, mode, tolerance, feather, refine)
          val isolated = AutomaticDissectionEngine.renderIsolatedBitmap(src, listOf(matte))
          matte to isolated
        }
      _isBusy.value = false
      if (res != null) {
        _pendingSingleMatte.value = res.first
        _autoDissectionQueue.value = _autoDissectionQueue.value.copy(singlePreviewBitmap = res.second)
      }
    }
  }

  fun applySingleIsolationToSelectedLayer() {
    val matte = _pendingSingleMatte.value ?: return
    updateSelectedImageLayer("Apply ${matte.mode.label}") { img ->
      val filtered = img.maskOps.filterNot { it is MaskOp.AlphaMatte }
      img.copy(maskOps = filtered + matte)
    }
    _statusMessage.value = "Applied non-destructive ${matte.mode.label} matte."
    navigateTo(AppScreen.WORKSTATION)
  }

  fun runAutoDissectionBatchUris(uris: List<Uri>, mode: SegmentationMode, tolerance: Float, feather: Float, refine: Boolean) {
    if (uris.isEmpty()) return
    autoDissectionJob?.cancel()
    autoDissectionJob =
      viewModelScope.launch {
        _autoDissectionQueue.value = _autoDissectionQueue.value.copy(isRunning = true, doneCount = 0, totalCount = uris.size, results = emptyList())
        try {
          val inputs =
            uris.mapIndexed { idx, uri ->
              DissectionBatchInput(
                id = idx.toString(),
                name = uri.lastPathSegment?.substringAfterLast('/') ?: "Item_${idx + 1}",
                bitmapLoader = {
                  val asset = assetRepo.importImageUri(uri).getOrNull()
                  if (asset != null) assetRepo.loadPreviewBitmap(asset.sha256) else null
                },
              )
            }
          val results =
            AutomaticDissectionEngine.runBatchQueue(
              items = inputs,
              mode = mode,
              tolerance = tolerance,
              feather = feather,
              refineEdges = refine,
              onProgress = { done, total, name ->
                _autoDissectionQueue.value = _autoDissectionQueue.value.copy(doneCount = done, totalCount = total, currentItemName = name)
              },
              onSaveIsolatedAsset = { name, bmp -> assetRepo.saveGeneratedBitmapAsAsset(name, bmp).sha256 },
            )
          _autoDissectionQueue.value = _autoDissectionQueue.value.copy(isRunning = false, results = results)
        } catch (_: CancellationException) {
          _autoDissectionQueue.value = _autoDissectionQueue.value.copy(isRunning = false, currentItemName = "Cancelled")
          _statusMessage.value = "Batch dissection cancelled."
        }
      }
  }

  fun cancelAutoDissectionQueue() {
    autoDissectionJob?.cancel()
  }

  fun exportAutoDissectionBatchZipUri(uri: Uri) {
    val results = _autoDissectionQueue.value.results
    if (results.isEmpty()) return
    viewModelScope.launch {
      _isBusy.value = true
      val items =
        results.map { r ->
          val bmp = r.isolatedAssetSha256?.let { assetRepo.loadFullResBitmap(it) }
          NamedExportBitmap(fileName = r.name, bitmap = bmp, errorMessage = r.error)
        }
      val report = batchExporter.exportProcessedBitmapsZip(items, uri)
      items.forEach { it.bitmap?.let { b -> if (!b.isRecycled) b.recycle() } }
      _isBusy.value = false
      _statusMessage.value = "Batch ZIP: ${report.succeededCount} PNGs saved (${report.failedCount} failed)."
    }
  }

  // Preservation & Personalization
  fun saveCheckpointNow() {
    viewModelScope.launch {
      _isBusy.value = true
      val cp = libraryRepo.saveRecoveryCheckpoint(_activeDocument.value, "Manual Snapshot", projects.value)
      _isBusy.value = false
      _statusMessage.value = "Checkpoint saved (${cp.sha256.take(8)})."
    }
  }

  fun restoreCheckpoint(cp: CheckpointEntity) {
    viewModelScope.launch {
      val ok = libraryRepo.verifyCheckpointChecksum(cp)
      if (!ok) {
        _statusMessage.value = "Checkpoint SHA-256 verification failed."
        return@launch
      }
      runCatching {
        val root = JSONObject(cp.payloadJson)
        val activeObj = root.optJSONObject("activeDocument")
        if (activeObj != null) {
          val doc = DocumentCodec.decodeFromJsonObject(activeObj)
          projectRepo.autosaveProject(doc)
          _activeDocument.value = doc
          preloadLayerBitmaps(doc)
        }
      }.onSuccess { _statusMessage.value = "Restored checkpoint \"${cp.label}\"." }
        .onFailure { _statusMessage.value = it.message ?: "Restore failed." }
    }
  }

  fun verifyCheckpoint(cp: CheckpointEntity) {
    viewModelScope.launch {
      val ok = libraryRepo.verifyCheckpointChecksum(cp)
      _statusMessage.value = if (ok) "SHA-256 verified (${cp.sha256.take(12)})." else "SHA-256 mismatch detected."
    }
  }

  fun exportArchiveUri(uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      val res =
        withContext(Dispatchers.IO) {
          runCatching {
            val raw = migrator.exportFullArchiveJson(includeFontsAndAssets = true)
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
              it.write(raw.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot write archive JSON.")
          }
        }
      _isBusy.value = false
      res.onSuccess { _statusMessage.value = "Full Callilathe archive exported." }
        .onFailure { _statusMessage.value = it.message ?: "Archive export failed." }
    }
  }

  fun inspectImportUri(uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      val raw =
        withContext(Dispatchers.IO) {
          runCatching {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use {
              it.bufferedReader(Charsets.UTF_8).readText()
            }
          }.getOrNull()
        }
      if (raw.isNullOrBlank()) {
        _isBusy.value = false
        _statusMessage.value = "Selected file could not be read."
        return@launch
      }
      _pendingImportRawJson.value = raw
      _dryRunReport.value = migrator.inspectArchive(raw)
      _isBusy.value = false
    }
  }

  fun commitPendingImport() {
    val raw = _pendingImportRawJson.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = migrator.commitImport(raw)
      _isBusy.value = false
      res
        .onSuccess { r ->
          _pendingImportRawJson.value = null
          _dryRunReport.value = null
          refreshStorageAndIntegrity()
          _statusMessage.value = "Migrated ${r.projectsImported} projects, ${r.assetsImported} assets, ${r.fontsImported} fonts, ${r.palettesImported} palettes."
        }
        .onFailure { _statusMessage.value = it.message ?: "Migration rolled back safely." }
    }
  }

  fun dismissDryRun() {
    _pendingImportRawJson.value = null
    _dryRunReport.value = null
  }

  fun refreshStorageAndIntegrity() {
    viewModelScope.launch {
      _storageBreakdown.value = assetRepo.computeStorageBreakdown()
      _integritySummary.value = migrator.validateArchiveIntegrity()
    }
  }

  fun clearCacheOnly() {
    viewModelScope.launch {
      _isBusy.value = true
      assetRepo.clearCachesOnly()
      refreshStorageAndIntegrity()
      _isBusy.value = false
      _statusMessage.value = "Cleared transient thumbnail & render caches; originals preserved."
    }
  }

  fun updatePersonalization(transform: (PersonalizationPreferences) -> PersonalizationPreferences) {
    viewModelScope.launch { libraryRepo.updatePersonalization(transform) }
  }

  // Undo / Redo & Single Document Exports
  fun undo() {
    val current = _activeDocument.value ?: return
    viewModelScope.launch {
      val restored = projectRepo.undo(current) ?: return@launch
      _activeDocument.value = restored
      preloadLayerBitmaps(restored)
      scheduleThumbnailRefresh(restored)
    }
  }

  fun redo() {
    val current = _activeDocument.value ?: return
    viewModelScope.launch {
      val restored = projectRepo.redo(current) ?: return@launch
      _activeDocument.value = restored
      preloadLayerBitmaps(restored)
      scheduleThumbnailRefresh(restored)
    }
  }

  fun exportPngToUri(destinationUri: Uri, transparentBackground: Boolean) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = batchExporter.exportSingleImage(doc, destinationUri, asJpg = false, jpgQuality = 100, matteColorArgb = doc.backgroundColorArgb, transparentBackground = transparentBackground, fallbackTypeface = defaultDisplayTypeface)
      _isBusy.value = false
      res.onSuccess { _statusMessage.value = "Exported full-resolution $it." }
        .onFailure { _statusMessage.value = it.message ?: "PNG export failed." }
    }
  }

  fun exportJpgToUri(destinationUri: Uri, quality: Int, matteArgb: Int) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = batchExporter.exportSingleImage(doc, destinationUri, asJpg = true, jpgQuality = quality, matteColorArgb = matteArgb, transparentBackground = false, fallbackTypeface = defaultDisplayTypeface)
      _isBusy.value = false
      res.onSuccess { _statusMessage.value = "Exported full-resolution $it." }
        .onFailure { _statusMessage.value = it.message ?: "JPG export failed." }
    }
  }

  fun exportProjectJsonToUri(destinationUri: Uri) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val res = batchExporter.exportEditableProjectJson(doc, destinationUri)
      _isBusy.value = false
      res.onSuccess { _statusMessage.value = "Exported $it." }
        .onFailure { _statusMessage.value = it.message ?: "Project JSON export failed." }
    }
  }

  fun flushAutosaveNow() {
    val doc = _activeDocument.value ?: return
    debouncedSaveJob?.cancel()
    viewModelScope.launch {
      projectRepo.autosaveProject(doc)
      generateAndPersistThumbnail(doc)
    }
  }

  fun resolvePreviewBitmap(sha256: String): Bitmap? = assetRepo.getPreviewBitmapCached(sha256)

  fun resolveTypeface(fontSha256: String?): Typeface? = assetRepo.getTypeface(fontSha256)

  private fun setLayerGroup(layer: LayerItem, groupName: String?): LayerItem =
    when (layer) {
      is ImageLayer -> layer.copy(groupName = groupName)
      is TextLayer -> layer.copy(groupName = groupName)
      is ShapeLayer -> layer.copy(groupName = groupName)
    }

  private fun commitDocumentChange(label: String, transform: (CompositionDocument) -> CompositionDocument) {
    val previous = _activeDocument.value ?: return
    val next = transform(previous)
    if (previous.structurallyEqualsForHistory(next) && previous.selectedLayerId == next.selectedLayerId && previous.multiSelectedIds == next.multiSelectedIds) {
      return
    }
    _activeDocument.value = next
    if (previous.structurallyEqualsForHistory(next)) {
      scheduleDebouncedSave(next)
      return
    }
    viewModelScope.launch {
      projectRepo.commitHistoryMutation(previous, next, label)
      scheduleThumbnailRefresh(next)
    }
  }

  private fun scheduleDebouncedSave(doc: CompositionDocument) {
    debouncedSaveJob?.cancel()
    debouncedSaveJob = viewModelScope.launch { delay(300L); projectRepo.autosaveProject(doc) }
  }

  private fun scheduleThumbnailRefresh(doc: CompositionDocument) {
    thumbnailJob?.cancel()
    thumbnailJob = viewModelScope.launch { delay(450L); generateAndPersistThumbnail(doc) }
  }

  private suspend fun generateAndPersistThumbnail(doc: CompositionDocument) {
    val path =
      withContext(Dispatchers.Default) {
        val maxSide = maxOf(doc.widthPx, doc.heightPx).toFloat().coerceAtLeast(1f)
        val scale = (320f / maxSide).coerceIn(0.02f, 1f)
        val thumb = CompositionRenderer.renderFullResBitmap(doc, { sha -> assetRepo.getPreviewBitmapCached(sha) }, { sha -> assetRepo.getTypeface(sha) }, defaultDisplayTypeface, scale)
        try { assetRepo.writeProjectThumbnail(doc.id, thumb) } finally { if (!thumb.isRecycled) thumb.recycle() }
      }
    if (path != null) projectRepo.autosaveProject(doc, thumbnailPath = path)
  }

  private suspend fun preloadLayerBitmaps(doc: CompositionDocument) {
    var loadedAny = false
    for (layer in doc.layers) {
      if (layer is ImageLayer && assetRepo.getPreviewBitmapCached(layer.assetSha256) == null) {
        if (assetRepo.loadPreviewBitmap(layer.assetSha256) != null) loadedAny = true
      }
    }
    if (loadedAny) _bitmapGeneration.value++
  }

  private fun reflowTextLayer(layer: TextLayer): TextLayer {
    val safe = layer.copy(fontSizePx = TextSizePolicy.bounded(layer.fontSizePx), boxWidth = layer.boxWidth.coerceAtLeast(1f))
    val paint = TextPaint()
    TypographicSorceryEngine.configurePaint(paint, safe, assetRepo.getTypeface(safe.fontSha256), defaultDisplayTypeface)
    val layout = TypographicSorceryEngine.layout(safe, paint)
    return safe.copy(
      boxWidth = if (safe.autoWidth) layout.contentWidth.coerceAtLeast(1f) else safe.boxWidth,
      estimatedHeight = layout.contentHeight.coerceAtLeast(1f),
    )
  }

  private fun measureTextHeight(text: String, fontSha256: String?, fontSizePx: Float, boxWidth: Float): Float {
    val displayText = text.ifEmpty { "A" }
    val paint = TextPaint().apply {
      textSize = fontSizePx
      typeface = assetRepo.getTypeface(fontSha256) ?: defaultDisplayTypeface
    }
    val width = boxWidth.roundToInt().coerceAtLeast(64)
    val layout = StaticLayout.Builder.obtain(displayText, 0, displayText.length, paint, width)
      .setAlignment(Layout.Alignment.ALIGN_CENTER)
      .setIncludePad(false)
      .build()
    return layout.height.toFloat().coerceAtLeast(fontSizePx * 1.2f)
  }

  // ── E07–E10 Excess of Faculties Actions ──

  private fun applyDocEdit(label: String, transform: (CompositionDocument) -> CompositionDocument) {
    val cur = _activeDocument.value ?: return
    val next = transform(cur)
    _activeDocument.value = next
    _bitmapGeneration.value++
    viewModelScope.launch {
      projectRepo.commitHistoryMutation(cur, next, label)
    }
  }

  fun updateLightArchitect(state: LightArchitectState) {
    applyDocEdit("Light Architect") { doc ->
      ExpansionCodec.withDocMeta(doc) { it.copy(lightArchitect = state) }
    }
  }

  fun updateOrnament(spec: OrnamentSpec) {
    applyDocEdit("Ornamentation") { doc ->
      ExpansionCodec.withDocMeta(doc) { it.copy(ornament = spec) }
    }
  }

  fun updateSurfaceSimulator(state: SurfaceSimulatorState) {
    applyDocEdit("Surface Finish") { doc ->
      ExpansionCodec.withDocMeta(doc) { it.copy(surface = state) }
    }
  }

  fun createRealityBranch(name: String) {
    applyDocEdit("Fork Reality: $name") { doc ->
      ExperimentalInstrumentsEngine.createRealityBranch(doc, name)
    }
    _statusMessage.value = "Forked reality \"$name\""
  }

  fun switchRealityBranch(branchId: String) {
    val cur = _activeDocument.value ?: return
    val next = ExperimentalInstrumentsEngine.switchRealityBranch(cur, branchId) ?: return
    _activeDocument.value = next
    _bitmapGeneration.value++
    viewModelScope.launch { projectRepo.autosaveProject(next, thumbnailPath = null) }
    _statusMessage.value = "Activated alternate reality"
  }

  fun addSpecimenItem(item: SpecimenBoardItem) {
    viewModelScope.launch { expansionRepo.saveSpecimenItem(item) }
    _statusMessage.value = "Pinned specimen \"${item.label}\""
  }

  fun deleteSpecimenItem(id: String) {
    viewModelScope.launch { expansionRepo.deleteSpecimenItem(id) }
  }

  fun saveIdentityKitFromActive(name: String, signature: String, ornament: OrnamentKind) {
    val doc = _activeDocument.value ?: return
    val textLayer = doc.layers.filterIsInstance<TextLayer>().firstOrNull()
    val colors = buildList {
      add(doc.backgroundColorArgb)
      doc.layers.filterIsInstance<ShapeLayer>().firstOrNull()?.let { add(it.fillArgb) }
      textLayer?.let { add(it.colorArgb) }
    }.distinct()
    val kit = IdentityKit(
      name = name,
      primaryFontSha256 = textLayer?.fontSha256,
      primaryFontName = textLayer?.fontDisplayName ?: "Bodoni Moda Italic",
      signatureText = signature,
      paletteColorsArgb = colors.ifEmpty { listOf(0xFF100D14.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt()) },
      defaultOrnament = ornament,
      templateDocumentJson = DocumentCodec.encode(doc),
    )
    viewModelScope.launch { expansionRepo.saveIdentityKit(kit) }
    _statusMessage.value = "Saved Identity Kit \"$name\""
  }

  fun applyIdentityKitToActive(kit: IdentityKit) {
    applyDocEdit("Apply Identity: ${kit.name}") { doc ->
      ProductionAutomationEngine.applyIdentityKit(doc, kit)
    }
    _statusMessage.value = "Applied Identity Kit \"${kit.name}\""
  }

  fun deleteIdentityKit(id: String) {
    viewModelScope.launch { expansionRepo.deleteIdentityKit(id) }
  }

  fun adaptActiveFormat(target: FormatTargetSpec) {
    applyDocEdit("Adapt Format: ${target.label}") { doc ->
      ProductionAutomationEngine.adaptDocumentToFormat(doc, target)
    }
    _statusMessage.value = "Adapted canvas to ${target.label}"
  }

  fun importCsvTextFromUri(uri: Uri, onLoaded: (String) -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
      val text = runCatching {
        getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
      }.getOrDefault("")
      withContext(Dispatchers.Main) {
        if (text.isNotBlank()) onLoaded(text) else _statusMessage.value = "CSV file was empty or unreadable."
      }
    }
  }

  fun exportCsvBatchZipUri(csvText: String, targetUri: Uri) {
    val doc = _activeDocument.value ?: return
    val rows = ProductionAutomationEngine.parseCsvRows(csvText)
    if (rows.isEmpty()) return
    _isBusy.value = true
    viewModelScope.launch(Dispatchers.Default) {
      val res = runCatching {
        val merged = ProductionAutomationEngine.mergeCsvIntoDocuments(doc, rows)
        val out = getApplication<Application>().contentResolver.openOutputStream(targetUri) ?: error("Cannot open ZIP target")
        out.use { raw ->
          java.util.zip.ZipOutputStream(raw).use { zos ->
            merged.forEachIndexed { idx, variant ->
              val bmp = CompositionRenderer.renderFullResBitmap(
                variant,
                bitmapResolver = { sha -> assetRepo.getPreviewBitmapCached(sha) },
                typefaceResolver = { sha -> assetRepo.getTypeface(sha) },
                fallbackTextTypeface = defaultDisplayTypeface,
                scale = (1080f / maxOf(variant.widthPx, variant.heightPx).coerceAtLeast(1)).coerceAtMost(1f),
              )
              try {
                zos.putNextEntry(java.util.zip.ZipEntry("variant_${idx + 1}.png"))
                bmp.compress(Bitmap.CompressFormat.PNG, 100, zos)
                zos.closeEntry()
              } finally {
                if (!bmp.isRecycled) bmp.recycle()
              }
            }
          }
        }
        merged.size
      }
      withContext(Dispatchers.Main) {
        _isBusy.value = false
        _statusMessage.value = res.fold(
          onSuccess = { "Exported $it merged PNG variants to ZIP." },
          onFailure = { "Batch export failed: ${it.message}" },
        )
      }
    }
  }

  fun captureReincarnationBlueprint(name: String, tagsCsv: String, notes: String) {
    val doc = _activeDocument.value ?: return
    val tags = tagsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val bp = ReincarnationEngine.captureBlueprint(doc, name, doc.title, tags, notes)
    viewModelScope.launch { expansionRepo.saveReincarnation(bp) }
    _statusMessage.value = "Captured blueprint \"$name\""
  }

  fun applyReincarnationBlueprint(bp: ReincarnationBlueprint, selection: ReincarnationSelection) {
    applyDocEdit("Reincarnate: ${bp.name}") { doc ->
      ReincarnationEngine.applyBlueprint(doc, bp, selection)
    }
    _statusMessage.value = "Applied blueprint \"${bp.name}\" as independent clone"
  }

  fun deleteReincarnationBlueprint(id: String) {
    viewModelScope.launch { expansionRepo.deleteReincarnation(id) }
  }

  fun setInspectionMode(mode: OpticalInspectionMode) {
    _inspectionMode.value = mode
    _statusMessage.value = "Inspection mode: ${mode.label}"
  }

  fun addAdjustmentLayer(kind: AdjustmentLayerKind) {
    applyDocEdit("Add ${kind.label} Adjustment") { doc ->
      val base = ShapeLayer(
        name = "${kind.label} Adj.",
        kind = ShapeKind.RECTANGLE,
        fillArgb = 0x00000000,
        centerX = doc.widthPx * 0.5f,
        centerY = doc.heightPx * 0.5f,
        width = doc.widthPx.toFloat(),
        height = doc.heightPx.toFloat(),
        opacity = 0.85f,
      )
      val adjLayer = ExpansionCodec.withLayerMeta(base) {
        it.copy(adjustment = AdjustmentLayerSpec(kind = kind, amount = 25f))
      }
      doc.copy(layers = doc.layers + adjLayer)
    }
  }

  fun applyBooleanOpToShapes(op: BooleanOpKind) {
    val doc = _activeDocument.value ?: return
    val shapes = doc.layers.filterIsInstance<ShapeLayer>()
    if (shapes.size < 2) {
      _statusMessage.value = "Add at least two shape layers for Boolean geometry."
      return
    }
    val a = shapes[shapes.size - 2]
    val b = shapes[shapes.size - 1]
    val result = WorkflowRefinementsEngine.applyBooleanOp(a, b, op)
    applyDocEdit("Boolean ${op.label}") { cur ->
      cur.copy(layers = cur.layers.filterNot { it.id == a.id || it.id == b.id } + result, selectedLayerId = result.id)
    }
  }

  fun vectorizeSelectedImageLayer() {
    val doc = _activeDocument.value ?: return
    val img = doc.selectedLayer as? ImageLayer ?: run {
      _statusMessage.value = "Select an image layer first to vectorize."
      return
    }
    val bmp = assetRepo.getPreviewBitmapCached(img.assetSha256) ?: return
    val pts = WorkflowRefinementsEngine.vectorizeMaskToPath(bmp)
    val base = ShapeLayer(
      name = "${img.name} Vector",
      kind = ShapeKind.RECTANGLE,
      fillArgb = 0xFFE7D7B5.toInt(),
      centerX = img.centerX,
      centerY = img.centerY,
      width = img.baseWidth,
      height = img.baseHeight,
    )
    val vec = ExpansionCodec.withLayerMeta(base) { it.copy(customPath = pts) }
    applyDocEdit("Vectorize Silhouette") { cur -> cur.copy(layers = cur.layers + vec, selectedLayerId = vec.id) }
  }

  fun copySelectedEffects() {
    val l = _activeDocument.value?.selectedLayer ?: return
    copiedEffectsClipboard = l.effects
    _statusMessage.value = "Copied effects from \"${l.name}\""
  }

  fun pasteEffectsToSelected() {
    val fx = copiedEffectsClipboard ?: run {
      _statusMessage.value = "Copy effects from a layer first."
      return
    }
    val l = _activeDocument.value?.selectedLayer ?: return
    applyDocEdit("Paste Effects") { doc ->
      doc.updateLayer(l.id) { item ->
        when (item) {
          is ImageLayer -> item.copy(effects = fx)
          is TextLayer -> item.copy(effects = fx)
          is ShapeLayer -> item.copy(effects = fx)
        }
      }
    }
  }

  fun exportSvgToUri(uri: Uri) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch(Dispatchers.IO) {
      val svg = WorkflowRefinementsEngine.exportSvg(doc)
      val res = runCatching {
        getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(svg.toByteArray(Charsets.UTF_8)) }
      }
      withContext(Dispatchers.Main) {
        _statusMessage.value = if (res.isSuccess) "Exported SVG vector composition." else "SVG export failed."
      }
    }
  }

  fun importSvgFromUri(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val xml = runCatching {
        getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
      }.getOrDefault("")
      if (xml.isNotBlank()) {
        val imported = WorkflowRefinementsEngine.importSvg(xml)
        withContext(Dispatchers.Main) {
          applyDocEdit("Import SVG Layers") { cur -> cur.copy(layers = cur.layers + imported.layers) }
          _statusMessage.value = "Imported ${imported.layers.size} SVG elements."
        }
      }
    }
  }

  fun exportPdfToUri(uri: Uri, options: PdfPrintOptions) {
    val doc = _activeDocument.value ?: return
    _isBusy.value = true
    viewModelScope.launch(Dispatchers.Default) {
      val res = runCatching {
        val bmp = CompositionRenderer.renderFullResBitmap(
          doc,
          bitmapResolver = { sha -> assetRepo.getPreviewBitmapCached(sha) },
          typefaceResolver = { sha -> assetRepo.getTypeface(sha) },
          fallbackTextTypeface = defaultDisplayTypeface,
          scale = (1600f / maxOf(doc.widthPx, doc.heightPx).coerceAtLeast(1)).coerceAtMost(1f),
        )
        val bytes = try {
          WorkflowRefinementsEngine.exportPdfBytes(doc, bmp, options, doc.title)
        } finally {
          if (!bmp.isRecycled) bmp.recycle()
        }
        getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Cannot write PDF")
      }
      withContext(Dispatchers.Main) {
        _isBusy.value = false
        _statusMessage.value = if (res.isSuccess) "Exported print-ready PDF (${options.dpi} DPI)." else "PDF export failed: ${res.exceptionOrNull()?.message}"
      }
    }
  }

  fun extractLayersZipUri(uri: Uri) {
    val doc = _activeDocument.value ?: return
    _isBusy.value = true
    viewModelScope.launch(Dispatchers.Default) {
      val res = runCatching {
        val out = getApplication<Application>().contentResolver.openOutputStream(uri) ?: error("Cannot open ZIP target")
        out.use { raw ->
          java.util.zip.ZipOutputStream(raw).use { zos ->
            doc.layers.forEachIndexed { idx, layer ->
              val singleDoc = doc.copy(isTransparent = true, layers = listOf(layer))
              val bmp = CompositionRenderer.renderFullResBitmap(
                singleDoc,
                bitmapResolver = { sha -> assetRepo.getPreviewBitmapCached(sha) },
                typefaceResolver = { sha -> assetRepo.getTypeface(sha) },
                fallbackTextTypeface = defaultDisplayTypeface,
                scale = (1080f / maxOf(doc.widthPx, doc.heightPx).coerceAtLeast(1)).coerceAtMost(1f),
              )
              try {
                val safeName = layer.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "layer" }
                zos.putNextEntry(java.util.zip.ZipEntry("${idx + 1}_${safeName}.png"))
                bmp.compress(Bitmap.CompressFormat.PNG, 100, zos)
                zos.closeEntry()
              } finally {
                if (!bmp.isRecycled) bmp.recycle()
              }
            }
          }
        }
        doc.layers.size
      }
      withContext(Dispatchers.Main) {
        _isBusy.value = false
        _statusMessage.value = res.fold(
          onSuccess = { "Extracted $it layer PNGs to ZIP." },
          onFailure = { "Layer extraction failed: ${it.message}" },
        )
      }
    }
  }

  fun saveCustomBrush(brush: CustomBrushSpec) {
    viewModelScope.launch { expansionRepo.saveCustomBrush(brush) }
    _statusMessage.value = "Saved brush \"${brush.name}\""
  }

  fun deleteCustomBrush(id: String) {
    viewModelScope.launch { expansionRepo.deleteCustomBrush(id) }
  }

  fun saveHistoryBranch(label: String) {
    val doc = _activeDocument.value ?: return
    val node = HistoryBranchNode(projectId = doc.id, label = label, documentJson = DocumentCodec.encode(doc))
    viewModelScope.launch { expansionRepo.saveHistoryBranch(node) }
    _statusMessage.value = "Saved history branch \"$label\""
  }

  fun restoreHistoryBranch(node: HistoryBranchNode) {
    val restored = DocumentCodec.decode(node.documentJson) ?: return
    _activeDocument.value = restored
    _bitmapGeneration.value++
    viewModelScope.launch { projectRepo.autosaveProject(restored, thumbnailPath = null) }
    _statusMessage.value = "Restored branch \"${node.label}\""
  }

  fun updateGesturePrefs(prefs: GestureMappingPreferences) {
    viewModelScope.launch { expansionRepo.saveGesturePreferences(prefs) }
  }

  // ── M1: Proscenium Offline Rehearsal ──

  private fun mutateProscenium(transform: (ProsceniumBoard) -> ProsceniumBoard) {
    val updated = transform(_prosceniumBoard.value).copy(updatedAt = System.currentTimeMillis())
    _prosceniumBoard.value = updated
    viewModelScope.launch { prosceniumRepo.saveBoard(updated) }
  }

  fun setProsceniumStep(step: Int) = mutateProscenium { it.copy(activeStep = step.coerceIn(0, it.drafts.size)) }

  fun toggleProsceniumEmptyBoard() = mutateProscenium { it.copy(isEmptyBoard = !it.isEmptyBoard, activeStep = 0) }

  fun resetProsceniumSampleBoard() {
    val doc = _activeDocument.value
    val fresh = ProsceniumEngine.createDefaultProofBoard(doc?.id, doc?.updatedAt)
    _prosceniumBoard.value = fresh
    viewModelScope.launch { prosceniumRepo.saveBoard(fresh) }
    _statusMessage.value = "Reset Proscenium proof board (BLACK LACE PAYROLL)."
  }

  fun toggleProsceniumPriorPin(priorId: String) = mutateProscenium {
    ProsceniumEngine.togglePriorPin(it, priorId)
  }

  fun replaceProsceniumPriorImage(priorId: String, uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = assetRepo.importImageUri(uri)
      _isBusy.value = false
      res.onSuccess { asset ->
        mutateProscenium { b ->
          b.copy(
            priorTiles = b.priorTiles.map { t ->
              if (t.id == priorId) t.copy(assetSha256 = asset.sha256, label = asset.originalName.take(20), isSampleStandIn = false)
              else t
            },
          )
        }
        _statusMessage.value = "Replaced prior tile with ${asset.originalName}."
      }.onFailure { _statusMessage.value = "Image import failed: ${it.message}" }
    }
  }

  fun moveProsceniumPost(fromIndex: Int, toIndex: Int) = mutateProscenium {
    ProsceniumEngine.reorderDraftPost(it, fromIndex, toIndex)
  }

  fun updateProsceniumPost(postId: String, transform: (ProsceniumPost) -> ProsceniumPost) = mutateProscenium { b ->
    b.copy(drafts = b.drafts.map { p -> if (p.id == postId) transform(p) else p })
  }

  fun reorderProsceniumSlide(postId: String, fromIndex: Int, toIndex: Int) = mutateProscenium { b ->
    b.copy(drafts = b.drafts.map { p -> if (p.id == postId) ProsceniumEngine.reorderSlideInPost(p, fromIndex, toIndex) else p })
  }

  fun importProsceniumSlideImage(postId: String, slideId: String?, uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = assetRepo.importImageUri(uri)
      _isBusy.value = false
      res.onSuccess { asset ->
        mutateProscenium { b ->
          b.copy(
            drafts = b.drafts.map { p ->
              if (p.id != postId) p
              else if (slideId != null) {
                p.copy(slides = p.slides.map { s -> if (s.id == slideId) s.copy(assetSha256 = asset.sha256, title = asset.originalName.take(22)) else s })
              } else {
                p.copy(slides = p.slides + ProsceniumSlide(title = asset.originalName.take(22), assetSha256 = asset.sha256))
              }
            },
          )
        }
        _statusMessage.value = "Imported ${asset.originalName} into Proscenium."
      }.onFailure { _statusMessage.value = "Image import failed: ${it.message}" }
    }
  }

  fun linkActiveDocumentToProsceniumPost(postId: String) {
    val doc = _activeDocument.value ?: return
    mutateProscenium { b ->
      b.copy(drafts = b.drafts.map { p -> if (p.id == postId) ProsceniumEngine.refreshPostRevision(p, doc.id, doc.updatedAt) else p })
    }
    _statusMessage.value = "Linked \"${doc.title}\" revision to post."
  }

  fun refreshProsceniumPostRevision(postId: String) {
    val doc = _activeDocument.value ?: return
    mutateProscenium { b ->
      b.copy(drafts = b.drafts.map { p -> if (p.id == postId) ProsceniumEngine.refreshPostRevision(p, doc.id, doc.updatedAt) else p })
    }
    _statusMessage.value = "Refreshed post preview to latest saved revision."
  }

  fun exportProsceniumRehearsalZipUri(uri: Uri) {
    val board = _prosceniumBoard.value
    viewModelScope.launch {
      _isBusy.value = true
      val res = prosceniumRepo.exportRehearsalZipToUri(board, uri, fallbackTypeface = defaultDisplayTypeface)
      _isBusy.value = false
      res.onSuccess { r ->
        mutateProscenium { b ->
          b.copy(drafts = b.drafts.map { it.copy(exportRecord = "Made local export (${r.manifestSha256.take(8)})") })
        }
        val warn = if (r.missingSourceWarnings.isNotEmpty()) " (${r.missingSourceWarnings.size} missing source)" else ""
        _statusMessage.value = "Exported ${r.mediaCount} chronological media + sheet + manifest$warn. Not published."
      }.onFailure { err ->
        _statusMessage.value = "Proscenium export failed safely: ${err.message}"
      }
    }
  }

  // ── M2: The Vestiary (Identity-Authoring Environment) ──

  fun resolveVestiaryBitmap(sha: String?): Bitmap? = vestiaryRepo.getAssetBitmap(sha)

  private fun mutateVestiary(persist: Boolean = true, transform: (VestiaryState) -> VestiaryState) {
    val next = transform(_vestiaryState.value)
    _vestiaryState.value = next
    if (persist) viewModelScope.launch { vestiaryRepo.saveState(next) }
  }

  fun selectVestiaryWardrobe(id: String) {
    val st = _vestiaryState.value
    if (st.wardrobes.none { it.id == id }) return
    mutateVestiary { it.copy(activeWardrobeId = id, fittingRoomWardrobeId = null, safeModeActive = false, safeModeReason = null) }
    val confAtm = _vestiaryState.value.activeWardrobe.atmospherics
    vestiaryRepo.playOptionalConfirmationTone(confAtm.confirmSoundEnabled, confAtm.confirmSoundAssetSha256, confAtm.confirmSoundVolume)
    _statusMessage.value = "Switched wardrobe to \"${_vestiaryState.value.activeWardrobe.name}\". Artwork unchanged."
  }

  fun startFittingRoom(id: String) = mutateVestiary(persist = false) { it.copy(fittingRoomWardrobeId = id) }

  fun commitFittingRoom() {
    val previewId = _vestiaryState.value.fittingRoomWardrobeId ?: return
    selectVestiaryWardrobe(previewId)
  }

  fun exitFittingRoom() = mutateVestiary(persist = false) { it.copy(fittingRoomWardrobeId = null) }

  fun duplicateVestiaryWardrobe(source: Wardrobe, newName: String) {
    val copy = VestiaryEngine.duplicateAsCustom(source, newName)
    mutateVestiary { it.copy(wardrobes = it.wardrobes + copy, activeWardrobeId = copy.id, fittingRoomWardrobeId = null) }
    _statusMessage.value = "Created editable wardrobe \"${copy.name}\"."
  }

  fun renameVestiaryWardrobe(id: String, newName: String) {
    val clean = newName.trim()
    if (clean.isBlank()) return
    mutateVestiary { st ->
      st.copy(wardrobes = st.wardrobes.map { if (it.id == id && !it.isProtectedBuiltIn) it.copy(name = clean, updatedAt = System.currentTimeMillis()) else it })
    }
    _statusMessage.value = "Renamed wardrobe to \"$clean\"."
  }

  fun deleteVestiaryWardrobe(id: String) {
    val target = _vestiaryState.value.wardrobes.firstOrNull { it.id == id } ?: return
    if (target.isProtectedBuiltIn) {
      _statusMessage.value = "Armed Elegance is protected and cannot be deleted."
      return
    }
    mutateVestiary { st ->
      val remaining = st.wardrobes.filterNot { it.id == id }
      val nextActive = if (st.activeWardrobeId == id) VestiaryEngine.ARMED_ELEGANCE_ID else st.activeWardrobeId
      st.copy(wardrobes = remaining, activeWardrobeId = nextActive, fittingRoomWardrobeId = null)
    }
    _statusMessage.value = "Deleted wardrobe \"${target.name}\"."
  }

  fun mutateActiveVestiaryWardrobe(reason: String, transform: (Wardrobe) -> Wardrobe) {
    mutateVestiary { st ->
      val targetId = st.fittingRoomWardrobeId ?: st.activeWardrobeId
      val current = st.wardrobes.firstOrNull { it.id == targetId } ?: return@mutateVestiary st
      if (current.isProtectedBuiltIn) return@mutateVestiary st
      val updated = transform(current).copy(version = current.version + 1, updatedAt = System.currentTimeMillis())
      st.copy(wardrobes = st.wardrobes.map { if (it.id == targetId) updated else it })
    }
  }

  fun saveVestiarySnapshot(note: String) {
    val w = _vestiaryState.value.displayedWardrobe
    val snap = WardrobeVersionSnapshot(
      wardrobeId = w.id,
      version = w.version,
      note = note.trim().ifBlank { "Snapshot" },
      wardrobeJson = VestiaryCodec.encodeWardrobeOnly(w),
    )
    mutateVestiary { it.copy(versionHistory = (it.versionHistory + snap).takeLast(80)) }
    _statusMessage.value = "Saved version v${w.version} snapshot."
  }

  fun restoreVestiarySnapshotSelective(snapshotId: String, scope: SnapshotRestoreScope) {
    val snap = _vestiaryState.value.versionHistory.firstOrNull { it.snapshotId == snapshotId } ?: return
    val restored = VestiaryCodec.decodeWardrobeOnly(snap.wardrobeJson).getOrNull() ?: return
    mutateVestiary { st ->
      st.copy(
        wardrobes = st.wardrobes.map { target ->
          if (target.id == snap.wardrobeId && !target.isProtectedBuiltIn) {
            VestiaryEngine.restoreSnapshotSelective(target, restored, scope)
          } else target
        },
      )
    }
    _statusMessage.value = "Restored ${scope.label} from v${snap.version}."
  }

  fun deleteVestiarySnapshot(snapshotId: String) {
    mutateVestiary { st -> st.copy(versionHistory = st.versionHistory.filterNot { it.snapshotId == snapshotId }) }
  }

  fun setWardrobeCollectionTags(wardrobeId: String, tags: Set<String>) {
    mutateVestiary { st ->
      st.copy(
        wardrobes = st.wardrobes.map { w ->
          if (w.id == wardrobeId) w.copy(collectionTags = tags, updatedAt = System.currentTimeMillis()) else w
        },
      )
    }
  }

  fun saveGlyphCollection(name: String) {
    val w = _vestiaryState.value.displayedWardrobe
    val cleanName = name.trim().ifBlank { "${w.name} Glyphs" }
    val col = GlyphCollection(name = cleanName, overrides = w.glyphOverrides)
    mutateVestiary { it.copy(glyphCollections = it.glyphCollections + col) }
    _statusMessage.value = "Saved glyph collection \"$cleanName\" (${col.overrides.size} override(s))."
  }

  fun applyGlyphCollection(collectionId: String) {
    val st = _vestiaryState.value
    val col = st.glyphCollections.firstOrNull { it.id == collectionId } ?: return
    val target = st.displayedWardrobe
    if (target.isProtectedBuiltIn) {
      _statusMessage.value = "Duplicate Armed Elegance before applying a glyph collection."
      return
    }
    mutateVestiary { s ->
      s.copy(
        wardrobes = s.wardrobes.map { w ->
          if (w.id == target.id) w.copy(glyphOverrides = col.overrides, glyphCollectionId = col.id, version = w.version + 1) else w
        },
      )
    }
    _statusMessage.value = "Applied glyph collection \"${col.name}\"."
  }

  fun deleteGlyphCollection(collectionId: String) {
    mutateVestiary { st -> st.copy(glyphCollections = st.glyphCollections.filterNot { it.id == collectionId }) }
  }

  fun saveArtworkIdentityKit(kit: ArtworkIdentityKit) {
    mutateVestiary { st ->
      val exists = st.identityKits.any { it.id == kit.id }
      val next = if (exists) st.identityKits.map { if (it.id == kit.id) kit.copy(updatedAt = System.currentTimeMillis()) else it }
      else st.identityKits + kit.copy(updatedAt = System.currentTimeMillis())
      st.copy(identityKits = next, activeIdentityKitId = kit.id)
    }
    _statusMessage.value = "Saved artwork identity kit \"${kit.name}\"."
  }

  fun duplicateArtworkIdentityKit(source: ArtworkIdentityKit) {
    val copy = source.copy(id = UUID.randomUUID().toString(), name = "${source.name} Copy", isBuiltIn = false, updatedAt = System.currentTimeMillis())
    mutateVestiary { it.copy(identityKits = it.identityKits + copy, activeIdentityKitId = copy.id) }
    _statusMessage.value = "Duplicated identity kit \"${copy.name}\"."
  }

  fun deleteArtworkIdentityKit(kitId: String) {
    mutateVestiary { st ->
      val next = st.identityKits.filterNot { it.id == kitId && !it.isBuiltIn }
      if (next.isEmpty()) return@mutateVestiary st
      st.copy(identityKits = next, activeIdentityKitId = if (st.activeIdentityKitId == kitId) next.first().id else st.activeIdentityKitId)
    }
  }

  fun deleteSessionPreset(presetId: String) {
    mutateVestiary { st -> st.copy(sessionPresets = st.sessionPresets.filterNot { it.id == presetId }) }
  }

  fun clearEntranceOnlyWardrobe() {
    mutateVestiary { it.copy(activeEntranceOnlyWardrobeId = null) }
    _statusMessage.value = "Entrance now matches active wardrobe."
  }

  fun openTechniciansEntranceBypass(toWorkstation: Boolean) {
    viewModelScope.launch {
      if (toWorkstation) {
        val targetId = _activeDocument.value?.id ?: lastActiveProjectId.value
        if (!targetId.isNullOrBlank()) {
          val doc = _activeDocument.value ?: projectRepo.loadProject(targetId)
          if (doc != null) {
            _activeDocument.value = doc
            preloadLayerBitmaps(doc)
            navigateTo(AppScreen.WORKSTATION)
            _statusMessage.value = "Technicians' Entrance bypassed Threshold straight to Workstation."
            return@launch
          }
        }
      }
      navigateTo(AppScreen.ARCHIVE)
      _statusMessage.value = "Technicians' Entrance opened Archive directly."
    }
  }

  fun toggleNeutralLightLock() {
    mutateVestiary { st ->
      st.copy(neutralLight = st.neutralLight.copy(locked = !st.neutralLight.locked, momentaryHeld = false))
    }
    val on = _vestiaryState.value.neutralLight.locked
    _statusMessage.value = if (on) "Neutral Light LOCKED (UI only — artwork pixels unchanged)." else "Neutral Light unlocked."
  }

  fun setNeutralLightHold(held: Boolean) {
    mutateVestiary(persist = false) { st -> st.copy(neutralLight = st.neutralLight.copy(momentaryHeld = held)) }
  }

  fun selectVestiaryWorkspace(id: String) {
    mutateVestiary { it.copy(activeWorkspaceId = id) }
    _statusMessage.value = "Switched workspace to \"${_vestiaryState.value.activeWorkspace.name}\"."
  }

  fun duplicateVestiaryWorkspace(name: String) {
    val src = _vestiaryState.value.activeWorkspace
    val copy = src.copy(id = UUID.randomUUID().toString(), name = name, isBuiltIn = false, updatedAt = System.currentTimeMillis())
    mutateVestiary { it.copy(workspaces = it.workspaces + copy, activeWorkspaceId = copy.id) }
    _statusMessage.value = "Created workspace \"${copy.name}\"."
  }

  fun deleteVestiaryWorkspace(id: String) {
    mutateVestiary { st ->
      val next = st.workspaces.filterNot { it.id == id && !it.isBuiltIn }
      if (next.isEmpty()) return@mutateVestiary st
      st.copy(workspaces = next, activeWorkspaceId = if (st.activeWorkspaceId == id) next.first().id else st.activeWorkspaceId)
    }
  }

  fun mutateActiveWorkspace(transform: (WorkspaceProfile) -> WorkspaceProfile) {
    mutateVestiary { st ->
      val curId = st.activeWorkspaceId
      st.copy(workspaces = st.workspaces.map { if (it.id == curId) transform(it).copy(updatedAt = System.currentTimeMillis()) else it })
    }
  }

  fun selectArtworkIdentityKit(id: String) {
    mutateVestiary { it.copy(activeIdentityKitId = id) }
    _statusMessage.value = "Selected artwork identity kit (existing artworks unchanged)."
  }

  fun saveSessionPreset(preset: SessionPreset) {
    mutateVestiary { it.copy(sessionPresets = it.sessionPresets + preset) }
    _statusMessage.value = "Saved session preset \"${preset.name}\"."
  }

  fun applySessionPreset(preset: SessionPreset, doWardrobe: Boolean, doWorkspace: Boolean, doKit: Boolean) {
    mutateVestiary { st ->
      st.copy(
        activeWardrobeId = if (doWardrobe && st.wardrobes.any { it.id == preset.wardrobeId }) preset.wardrobeId else st.activeWardrobeId,
        activeWorkspaceId = if (doWorkspace && st.workspaces.any { it.id == preset.workspaceId }) preset.workspaceId else st.activeWorkspaceId,
        activeIdentityKitId = if (doKit && st.identityKits.any { it.id == preset.identityKitId }) preset.identityKitId else st.activeIdentityKitId,
      )
    }
    _statusMessage.value = "Applied preset \"${preset.name}\" (W:$doWardrobe WS:$doWorkspace Kit:$doKit)."
  }

  fun updateAuntieMame(transform: (AuntieMameConfig) -> AuntieMameConfig) {
    mutateVestiary { it.copy(auntieMame = transform(it.auntieMame)) }
  }

  fun triggerAuntieMamePreviewNow() {
    val st = _vestiaryState.value
    val target = st.auntieMame.rules.firstOrNull { it.enabled }?.wardrobeId
      ?: st.auntieMame.entranceOnlyWardrobeId
      ?: st.auntieMame.nextLaunchWardrobeId
      ?: st.wardrobes.firstOrNull { it.id != st.activeWardrobeId }?.id
      ?: st.activeWardrobeId
    val label = if (st.auntieMame.mode == AuntieMameMode.ENTRANCE_ONLY) "Entrance-only preview" else "Manual preview of Auntie Mame transition"
    mutateVestiary(persist = false) {
      it.copy(pendingMameProposal = PendingWardrobeProposal(targetWardrobeId = target, reason = label))
    }
  }

  fun acceptAuntieMameProposal() {
    val prop = _vestiaryState.value.pendingMameProposal ?: return
    mutateVestiary { st ->
      val validTarget = st.wardrobes.any { it.id == prop.targetWardrobeId }
      if (st.auntieMame.mode == AuntieMameMode.ENTRANCE_ONLY) {
        st.copy(
          activeEntranceOnlyWardrobeId = if (validTarget) prop.targetWardrobeId else st.activeEntranceOnlyWardrobeId,
          pendingMameProposal = null,
          auntieMame = st.auntieMame.copy(lastAppliedRuleId = prop.ruleId, lastTriggeredDateKey = prop.dateKey),
        )
      } else {
        st.copy(
          activeWardrobeId = if (validTarget) prop.targetWardrobeId else st.activeWardrobeId,
          activeEntranceOnlyWardrobeId = null,
          pendingMameProposal = null,
          auntieMame = st.auntieMame.copy(lastAppliedRuleId = prop.ruleId, lastTriggeredDateKey = prop.dateKey),
        )
      }
    }
    _statusMessage.value = if (_vestiaryState.value.auntieMame.mode == AuntieMameMode.ENTRANCE_ONLY) {
      "Auntie Mame dressed the Threshold entrance only."
    } else {
      "Auntie Mame changed the room."
    }
  }

  fun vetoAuntieMameProposal() {
    mutateVestiary(persist = false) { it.copy(pendingMameProposal = null) }
    _statusMessage.value = "Auntie Mame proposal vetoed."
  }

  fun generateSeededVariation(seed: Long, strength: Float, lockType: Boolean, lockTex: Boolean) {
    val base = _vestiaryState.value.displayedWardrobe
    val variant = VestiaryEngine.generateSeededVariation(base, seed, strength, lockType, lockTex)
    val alt1 = VestiaryEngine.generateSeededVariation(base, seed + 1, strength, lockType, lockTex)
    val alt2 = VestiaryEngine.generateSeededVariation(base, seed + 2, strength, lockType, lockTex)
    mutateVestiary {
      it.copy(
        wardrobes = it.wardrobes + variant,
        fittingRoomWardrobeId = variant.id,
        lastVariationCandidates = listOf(variant, alt1, alt2),
      )
    }
    _statusMessage.value = "Generated \"${variant.name}\" (+2 comparison candidates) in Fitting Room."
  }

  fun applyVariationCandidate(candidate: Wardrobe) {
    mutateVestiary { st ->
      val exists = st.wardrobes.any { it.id == candidate.id }
      val list = if (exists) st.wardrobes else st.wardrobes + candidate
      st.copy(wardrobes = list, fittingRoomWardrobeId = candidate.id)
    }
    _statusMessage.value = "Trying candidate \"${candidate.name}\" in Fitting Room."
  }

  fun generateCounterpointWardrobe(mode: CounterpointMode) {
    val base = _vestiaryState.value.displayedWardrobe
    val counterpart = VestiaryEngine.generateCounterpointWardrobe(base, mode)
    mutateVestiary { it.copy(wardrobes = it.wardrobes + counterpart, fittingRoomWardrobeId = counterpart.id) }
    _statusMessage.value = "Counterpoint \"${counterpart.name}\" opened in Fitting Room."
  }

  fun seamstressInheritFrom(sourceId: String, colors: Boolean, type: Boolean, tex: Boolean, ent: Boolean, atm: Boolean, ch: Boolean) {
    val st = _vestiaryState.value
    val source = st.wardrobes.firstOrNull { it.id == sourceId } ?: return
    val target = st.displayedWardrobe
    if (target.isProtectedBuiltIn) {
      _statusMessage.value = "Duplicate Armed Elegance before inheriting properties."
      return
    }
    val updated = VestiaryEngine.seamstressInherit(target, source, colors, type, tex, ent, atm, ch)
    mutateVestiary { s -> s.copy(wardrobes = s.wardrobes.map { if (it.id == target.id) updated else it }) }
    _statusMessage.value = "Inherited selected traits from \"${source.name}\"."
  }

  fun chameleonFromPhotoUri(uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = vestiaryRepo.importRasterAssetUri(uri, 768)
      _isBusy.value = false
      res.onSuccess { (sha, _) ->
        val bmp = vestiaryRepo.getAssetBitmap(sha)
        val palette = if (bmp != null) com.example.domain.dsp.ColorLabEngine.extractPalette(bmp, 6) else emptyList()
        if (palette.isNotEmpty()) {
          val derived = VestiaryEngine.chameleonFromPalette(_vestiaryState.value.activeWardrobe, palette, "Chameleon Study", sha)
          mutateVestiary { it.copy(wardrobes = it.wardrobes + derived, fittingRoomWardrobeId = derived.id) }
          _vestiaryAssetCount.value = vestiaryRepo.getAssetInventory().size
          _statusMessage.value = "Derived \"${derived.name}\" from photo in Fitting Room."
        } else {
          _statusMessage.value = "Could not extract palette from image."
        }
      }.onFailure { _statusMessage.value = "Photo import failed: ${it.message}" }
    }
  }

  fun extractVestiaryPhotoPalette(uri: Uri, onResult: (List<Int>) -> Unit) {
    viewModelScope.launch {
      val res = vestiaryRepo.importRasterAssetUri(uri, 512)
      res.onSuccess { (sha, _) ->
        val bmp = vestiaryRepo.getAssetBitmap(sha)
        val cols = if (bmp != null) com.example.domain.dsp.ColorLabEngine.extractPalette(bmp, 6) else emptyList()
        withContext(Dispatchers.Main) { onResult(cols) }
      }.onFailure { _statusMessage.value = "Sampling failed: ${it.message}" }
    }
  }

  fun importImageToVestiary(uri: Uri, onStored: (String, String) -> Unit) {
    viewModelScope.launch {
      val res = vestiaryRepo.importRasterAssetUri(uri, 1024)
      res.onSuccess { (sha, dims) ->
        _vestiaryAssetCount.value = vestiaryRepo.getAssetInventory().size
        withContext(Dispatchers.Main) { onStored(sha, dims) }
        _statusMessage.value = "Imported UI asset ($dims)."
      }.onFailure { _statusMessage.value = "Asset import failed: ${it.message}" }
    }
  }

  fun importSvgToVestiary(uri: Uri, onStored: (String) -> Unit) {
    viewModelScope.launch {
      val res = vestiaryRepo.importSvgAssetUri(uri)
      res.onSuccess { sha ->
        _vestiaryAssetCount.value = vestiaryRepo.getAssetInventory().size
        withContext(Dispatchers.Main) { onStored(sha) }
        _statusMessage.value = "Imported validated SVG asset."
      }.onFailure { _statusMessage.value = "SVG rejected: ${it.message}" }
    }
  }

  fun useActiveDocumentAsVestiaryAsset(onStored: (String) -> Unit) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch(Dispatchers.Default) {
      val res = runCatching {
        val bmp = CompositionRenderer.renderFullResBitmap(
          doc,
          bitmapResolver = { sha -> assetRepo.getPreviewBitmapCached(sha) },
          typefaceResolver = { sha -> assetRepo.getTypeface(sha) },
          fallbackTextTypeface = defaultDisplayTypeface,
          scale = (768f / maxOf(doc.widthPx, doc.heightPx).coerceAtLeast(1)).coerceAtMost(1f),
        )
        try {
          vestiaryRepo.storeBitmapAsVestiaryAsset(bmp).getOrThrow()
        } finally {
          if (!bmp.isRecycled) bmp.recycle()
        }
      }
      withContext(Dispatchers.Main) {
        res.onSuccess { sha ->
          _vestiaryAssetCount.value = vestiaryRepo.getAssetInventory().size
          onStored(sha)
          _statusMessage.value = "Assigned snapshot of \"${doc.title}\" (original artwork untouched)."
        }.onFailure { _statusMessage.value = "Snapshot failed: ${it.message}" }
      }
    }
  }

  fun useVaultAssetInVestiary(item: VaultAssetEntity, onStored: (String) -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
      val bmp = assetRepo.getPreviewBitmapCached(item.assetSha256)
      if (bmp == null) {
        withContext(Dispatchers.Main) { _statusMessage.value = "Vault asset bitmap unavailable." }
        return@launch
      }
      val res = vestiaryRepo.storeBitmapAsVestiaryAsset(bmp)
      withContext(Dispatchers.Main) {
        res.onSuccess { sha ->
          _vestiaryAssetCount.value = vestiaryRepo.getAssetInventory().size
          onStored(sha)
          _statusMessage.value = "Assigned Material Vault item \"${item.name}\"."
        }.onFailure { _statusMessage.value = "Vault copy failed: ${it.message}" }
      }
    }
  }

  fun exportVestiaryWardrobeZip(uri: Uri) {
    val w = _vestiaryState.value.displayedWardrobe
    viewModelScope.launch {
      _isBusy.value = true
      val res = runCatching {
        val out = getApplication<Application>().contentResolver.openOutputStream(uri) ?: error("Cannot open destination.")
        out.use { vestiaryRepo.exportWardrobeZipToStream(w, it).getOrThrow() }
      }
      _isBusy.value = false
      _statusMessage.value = res.fold(
        onSuccess = { "Exported portable wardrobe \"${w.name}\" (${it.take(8)})." },
        onFailure = { "Export failed: ${it.message}" },
      )
    }
  }

  fun inspectVestiaryImportUri(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val bytes = runCatching {
        getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
      }.getOrNull()
      if (bytes == null || bytes.isEmpty()) {
        withContext(Dispatchers.Main) { _statusMessage.value = "Import cancelled or unreadable." }
        return@launch
      }
      pendingVestiaryImportZipBytes = bytes
      val report = vestiaryRepo.inspectPortableThemeStream(bytes.inputStream(), isZipHint = true)
      withContext(Dispatchers.Main) { _vestiaryImportReport.value = report }
    }
  }

  fun commitVestiaryImport() {
    val report = _vestiaryImportReport.value ?: return
    val raw = report.pendingWardrobeJson ?: return
    viewModelScope.launch {
      val bytes = pendingVestiaryImportZipBytes
      if (bytes != null && bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
        vestiaryRepo.commitImportedAssetsFromZip(bytes.inputStream())
      }
      val decoded = VestiaryCodec.decodeWardrobeOnly(raw).getOrNull()
      if (decoded != null) {
        val safeCopy = decoded.copy(id = UUID.randomUUID().toString(), isProtectedBuiltIn = false, isBuiltInInaugural = false)
        mutateVestiary { it.copy(wardrobes = it.wardrobes + safeCopy, activeWardrobeId = safeCopy.id) }
        _vestiaryAssetCount.value = vestiaryRepo.getAssetInventory().size
        _statusMessage.value = "Imported wardrobe \"${safeCopy.name}\"."
      }
      pendingVestiaryImportZipBytes = null
      _vestiaryImportReport.value = null
    }
  }

  fun dismissVestiaryImportReport() {
    pendingVestiaryImportZipBytes = null
    _vestiaryImportReport.value = null
  }

  fun exportAdaptiveIconPng(uri: Uri) {
    val cfg = _vestiaryState.value.displayedWardrobe.iconFoundry
    viewModelScope.launch(Dispatchers.IO) {
      val res = runCatching {
        val bmp = vestiaryRepo.renderAdaptiveIconBitmap(cfg, 512)
        try {
          val out = getApplication<Application>().contentResolver.openOutputStream(uri) ?: error("Cannot open output.")
          out.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
          if (!bmp.isRecycled) bmp.recycle()
        }
      }
      withContext(Dispatchers.Main) {
        _statusMessage.value = if (res.isSuccess) "Exported 512×512 adaptive icon PNG." else "Icon export failed: ${res.exceptionOrNull()?.message}"
      }
    }
  }

  fun requestVestiaryPinnedShortcut(label: String) {
    val cfg = _vestiaryState.value.displayedWardrobe.iconFoundry
    val res = vestiaryRepo.requestPinnedShortcut(cfg, label)
    _statusMessage.value = res.getOrElse { "Shortcut unavailable: ${it.message}" }
  }

  fun importVestiaryAudio(uri: Uri, isEntrance: Boolean) {
    viewModelScope.launch {
      vestiaryRepo.importAudioAsset(uri).onSuccess { sha ->
        mutateActiveVestiaryWardrobe(if (isEntrance) "Entrance audio" else "Confirm audio") { w ->
          val atm = w.atmospherics
          w.copy(
            atmospherics = if (isEntrance) {
              atm.copy(entranceSoundEnabled = true, entranceSoundAssetSha256 = sha)
            } else {
              atm.copy(confirmSoundEnabled = true, confirmSoundAssetSha256 = sha)
            },
          )
        }
        _statusMessage.value = "Imported local ${if (isEntrance) "entrance" else "confirmation"} audio clip."
      }.onFailure { err ->
        _statusMessage.value = err.message ?: "Failed to import audio clip."
      }
    }
  }

  fun testPlayVestiaryAudio(isEntrance: Boolean) {
    val atm = _vestiaryState.value.displayedWardrobe.atmospherics
    if (isEntrance) {
      vestiaryRepo.playAudioCue(enabled = true, assetSha256 = atm.entranceSoundAssetSha256, volume = atm.entranceSoundVolume, isEntrance = true)
    } else {
      vestiaryRepo.playAudioCue(enabled = true, assetSha256 = atm.confirmSoundAssetSha256, volume = atm.confirmSoundVolume, isEntrance = false)
    }
  }

  fun clearVestiaryAudio(isEntrance: Boolean) {
    vestiaryRepo.stopAndReleaseAllAudio()
    mutateActiveVestiaryWardrobe(if (isEntrance) "Clear entrance audio" else "Clear confirm audio") { w ->
      val atm = w.atmospherics
      w.copy(
        atmospherics = if (isEntrance) atm.copy(entranceSoundAssetSha256 = null) else atm.copy(confirmSoundAssetSha256 = null),
      )
    }
    _statusMessage.value = "Cleared custom ${if (isEntrance) "entrance" else "confirmation"} audio (reverts to system tone if enabled)."
  }

  fun stopAndReleaseVestiaryAudio() {
    vestiaryRepo.stopAndReleaseAllAudio()
  }

  override fun onCleared() {
    vestiaryRepo.stopAndReleaseAllAudio()
    super.onCleared()
  }

  fun applyLauncherAliasSelection(alias: LauncherIconAlias) {
    val w = _vestiaryState.value.displayedWardrobe
    if (!w.isProtectedBuiltIn) {
      mutateActiveVestiaryWardrobe("Launcher alias") { it.copy(iconFoundry = it.iconFoundry.copy(selectedAlias = alias)) }
    }
    vestiaryRepo.applyLauncherAlias(alias).onSuccess { msg ->
      _statusMessage.value = msg
    }.onFailure { err ->
      _statusMessage.value = "Alias switch declined (${err.message ?: "launcher restriction"}). Primary icon remains safe; use Pin Shortcut or Export PNG."
    }
  }

  fun emergencyResetVestiary() {
    vestiaryRepo.stopAndReleaseAllAudio()
    val fresh = VestiaryEngine.createDefaultState()
    _vestiaryState.value = fresh
    viewModelScope.launch { vestiaryRepo.saveState(fresh) }
    _statusMessage.value = "Emergency reset complete: Armed Elegance restored. Projects & fonts untouched."
  }

  private fun CompositionDocument.updateLayer(layerId: String, block: (LayerItem) -> LayerItem): CompositionDocument =
    copy(layers = layers.map { if (it.id == layerId) block(it) else it })

  // ── M3 DARKROOM SUPREME ─────────────────────────────────────────────────────

  private fun persistDarkroom(updated: com.example.domain.model.DarkroomSession) {
    val stamped = updated.copy(updatedAtMs = System.currentTimeMillis())
    _darkroomSession.value = stamped
    viewModelScope.launch { darkroomRepo.saveSessionAtomic(stamped) }
  }

  fun loadDarkroomOriginalBitmap(asset: com.example.domain.model.NegativeAsset, maxLongEdgePx: Int): Bitmap? =
    darkroomRepo.decodeOriginalBitmap(asset.assetSha256, maxLongEdgePx = maxLongEdgePx, orientation = asset.metadata.exifOrientation)

  fun ingestDarkroomUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val added = mutableListOf<com.example.domain.model.NegativeAsset>()
        uris.forEach { uri ->
          darkroomRepo.ingestOriginalUri(uri).onSuccess { added += it }
        }
        if (added.isNotEmpty()) {
          val cur = _darkroomSession.value
          persistDarkroom(
            cur.copy(
              negatives = cur.negatives + added,
              selectedNegativeId = cur.selectedNegativeId ?: added.first().id,
            ),
          )
          _statusMessage.value = "Ingested ${added.size} original(s) non-destructively."
        } else {
          _statusMessage.value = "No supported photographic originals could be decoded."
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun selectDarkroomNegative(id: String) {
    persistDarkroom(_darkroomSession.value.copy(selectedNegativeId = id))
  }

  fun setDarkroomCompareNegative(id: String?) {
    persistDarkroom(_darkroomSession.value.copy(compareNegativeId = id))
  }

  fun setDarkroomRatingAndFlag(id: String, rating: Int, flag: com.example.domain.model.NegativeFlag) {
    val cur = _darkroomSession.value
    persistDarkroom(
      cur.copy(
        negatives = cur.negatives.map { n ->
          if (n.id == id) n.copy(rating = rating.coerceIn(0, 5), flag = flag, updatedAtMs = System.currentTimeMillis()) else n
        },
      ),
    )
  }

  fun setDarkroomReference(id: String) {
    val cur = _darkroomSession.value
    persistDarkroom(cur.copy(negatives = cur.negatives.map { n -> n.copy(isReference = n.id == id) }))
    _statusMessage.value = "Reference frame updated."
  }

  fun updateDarkroomRecipe(
    label: String,
    block: (com.example.domain.model.DarkroomDevelopRecipe) -> com.example.domain.model.DarkroomDevelopRecipe,
  ) {
    val cur = _darkroomSession.value
    val selId = cur.selectedNegativeId ?: cur.negatives.firstOrNull()?.id ?: return
    persistDarkroom(
      cur.copy(
        negatives = cur.negatives.map { n ->
          if (n.id == selId) n.copy(recipe = block(n.recipe), updatedAtMs = System.currentTimeMillis()) else n
        },
      ),
    )
  }

  fun commitDarkroomRevision(label: String) {
    val cur = _darkroomSession.value
    val selId = cur.selectedNegativeId ?: cur.negatives.firstOrNull()?.id ?: return
    persistDarkroom(
      cur.copy(
        negatives = cur.negatives.map { n ->
          if (n.id != selId) n else {
            val entry = com.example.domain.model.NegativeHistoryEntry(label = label, recipe = n.recipe)
            n.copy(history = (n.history + entry).takeLast(40), lastAcceptedRevisionId = entry.id)
          }
        },
      ),
    )
    _statusMessage.value = "Saved revision: $label"
  }

  fun restoreDarkroomRevision(revisionId: String) {
    val cur = _darkroomSession.value
    val selId = cur.selectedNegativeId ?: cur.negatives.firstOrNull()?.id ?: return
    persistDarkroom(
      cur.copy(
        negatives = cur.negatives.map { n ->
          if (n.id != selId) n else {
            val rev = n.history.firstOrNull { it.id == revisionId } ?: return@map n
            n.copy(recipe = rev.recipe, updatedAtMs = System.currentTimeMillis())
          }
        },
      ),
    )
    _statusMessage.value = "Restored historical revision."
  }

  fun saveDarkroomFinish(name: String, description: String) {
    val cur = _darkroomSession.value
    val sel = cur.negatives.firstOrNull { it.id == cur.selectedNegativeId } ?: return
    val finish = com.example.domain.model.PhotoFinishPreset(
      name = name,
      description = description,
      effects = sel.recipe.effectStack,
      colorGrade = sel.recipe.threeWayGrade,
      masterCurve = sel.recipe.grade.masterCurve,
      lutName = sel.recipe.activeLutName,
      lutSize = sel.recipe.activeLutSize,
      lutDataFlatRgb = sel.recipe.activeLutFlatRgb,
    )
    persistDarkroom(cur.copy(finishes = cur.finishes + finish))
    _statusMessage.value = "Saved finish: $name"
  }

  fun applyDarkroomFinish(finish: com.example.domain.model.PhotoFinishPreset) {
    updateDarkroomRecipe("Apply finish ${finish.name}") { r ->
      com.example.domain.dsp.DarkroomSupremeEngine.applyFinishPreset(r, finish)
    }
    _statusMessage.value = "Applied finish: ${finish.name}"
  }

  fun duplicateDarkroomFinish(finish: com.example.domain.model.PhotoFinishPreset) {
    val cur = _darkroomSession.value
    persistDarkroom(cur.copy(finishes = cur.finishes + finish.copy(id = UUID.randomUUID().toString(), name = "${finish.name} Copy")))
  }

  fun deleteDarkroomFinish(finishId: String) {
    val cur = _darkroomSession.value
    persistDarkroom(cur.copy(finishes = cur.finishes.filterNot { it.id == finishId }))
  }

  fun importDarkroomFinishJson(rawJson: String) {
    com.example.domain.model.DarkroomSupremeCodec.decodeFinishPortableJson(rawJson).onSuccess { fin ->
      val cur = _darkroomSession.value
      persistDarkroom(cur.copy(finishes = cur.finishes + fin.copy(id = UUID.randomUUID().toString())))
      _statusMessage.value = "Imported finish: ${fin.name}"
    }.onFailure { err ->
      _statusMessage.value = err.message ?: "Invalid finish JSON."
    }
  }

  fun importDarkroomCubeLut(fallbackName: String, rawText: String) {
    com.example.domain.model.DarkroomSupremeCodec.validateAndParseCubeLut(rawText).onSuccess { (sz, flat, title) ->
      val display = title.ifBlank { fallbackName }
      updateDarkroomRecipe("Import LUT $display") { r ->
        val hasLutNode = r.effectStack.any { it.kind == com.example.domain.model.OpticalEffectKind.LUT }
        val nextStack = if (hasLutNode) r.effectStack else r.effectStack + com.example.domain.model.OpticalEffectNode(
          kind = com.example.domain.model.OpticalEffectKind.LUT,
          label = "LUT: $display",
          intensity = 100f,
        )
        r.copy(activeLutName = display, activeLutSize = sz, activeLutFlatRgb = flat, effectStack = nextStack)
      }
      _statusMessage.value = "Loaded 3D LUT ($sz³): $display"
    }.onFailure { err ->
      _statusMessage.value = err.message ?: "Invalid .cube LUT file."
    }
  }

  fun syncDarkroomFromReference(mask: com.example.domain.model.SyncPropertyMask, targetIds: List<String>) {
    val cur = _darkroomSession.value
    val ref = cur.negatives.firstOrNull { it.isReference } ?: cur.negatives.firstOrNull { it.id == cur.selectedNegativeId } ?: return
    val idSet = targetIds.toSet()
    persistDarkroom(
      cur.copy(
        negatives = cur.negatives.map { n ->
          if (n.id !in idSet) n else {
            val prev = com.example.domain.model.NegativeHistoryEntry(label = "Before sync from ${ref.displayName}", recipe = n.recipe)
            n.copy(
              recipe = com.example.domain.dsp.DarkroomSupremeEngine.applySyncMask(ref.recipe, n.recipe, mask),
              history = (n.history + prev).takeLast(40),
              updatedAtMs = System.currentTimeMillis(),
            )
          }
        },
      ),
    )
    _statusMessage.value = "Synced approved settings to ${targetIds.size} frame(s). Crops/masks/retouching preserved."
  }

  fun exportDarkroomBatchZipUri(uri: Uri, negativeIds: List<String>, includeContactSheet: Boolean) {
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val configs = negativeIds.map { id ->
          com.example.domain.model.BatchExportItemConfig(negativeId = id)
        }
        val out = withContext(Dispatchers.IO) {
          getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
            darkroomRepo.exportBatchZip(_darkroomSession.value, configs, stream, includeContactSheet)
          } ?: Result.failure(IllegalStateException("Could not open export destination."))
        }
        out.onSuccess { count ->
          _statusMessage.value = "Exported $count frame(s) + contact sheet ZIP (inspection aids excluded)."
        }.onFailure { err ->
          _statusMessage.value = err.message ?: "Batch export failed."
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  // ── M4: Material Foundry ──────────────────────────────────────────────────

  private fun persistMaterialLibrary(next: com.example.domain.model.MaterialLibraryState) {
    _materialLibrary.value = next
    viewModelScope.launch { materialRepo.saveLibraryAtomic(next) }
  }

  fun loadRawSwatchBitmap(sha256: String?): Bitmap? =
    materialRepo.loadRawSwatchBitmap(sha256, maxEdgePx = 768)

  fun selectMaterialRecipe(id: String) {
    val cur = _materialLibrary.value
    if (cur.recipes.none { it.id == id }) return
    persistMaterialLibrary(cur.copy(activeRecipeId = id))
  }

  fun createCustomMaterialRecipe(name: String, category: com.example.domain.model.MaterialRecipeCategory) {
    val cur = _materialLibrary.value
    val created = MaterialFoundryRepository.createCustomProcedural(name, category)
    persistMaterialLibrary(cur.copy(activeRecipeId = created.id, recipes = cur.recipes + created))
    _statusMessage.value = "Created material recipe \"${created.name}\"."
  }

  fun forkMaterialRecipe(parent: com.example.domain.model.MaterialRecipe, newName: String) {
    val cur = _materialLibrary.value
    val forked = MaterialFoundryRepository.forkRecipe(parent, newName)
    persistMaterialLibrary(cur.copy(activeRecipeId = forked.id, recipes = cur.recipes + forked))
    _statusMessage.value = "Forked \"${forked.name}\" from \"${parent.name}\"."
  }

  fun renameMaterialRecipe(id: String, newName: String) {
    val cur = _materialLibrary.value
    val clean = newName.trim().ifBlank { return }
    persistMaterialLibrary(
      cur.copy(
        recipes = cur.recipes.map { r ->
          if (r.id == id) r.copy(name = clean, provenance = r.provenance.copy(updatedAt = System.currentTimeMillis())) else r
        },
      ),
    )
    _statusMessage.value = "Renamed recipe to \"$clean\"."
  }

  fun deleteMaterialRecipe(id: String) {
    val cur = _materialLibrary.value
    if (cur.recipes.size <= 1) return
    val remaining = cur.recipes.filterNot { it.id == id }
    val nextActive = if (cur.activeRecipeId == id) remaining.firstOrNull()?.id else cur.activeRecipeId
    persistMaterialLibrary(cur.copy(activeRecipeId = nextActive, recipes = remaining))
    _statusMessage.value = "Removed material recipe."
  }

  fun updateActiveMaterialRecipe(transform: (com.example.domain.model.MaterialRecipe) -> com.example.domain.model.MaterialRecipe) {
    val cur = _materialLibrary.value
    val targetId = cur.activeRecipeId ?: cur.recipes.firstOrNull()?.id ?: return
    persistMaterialLibrary(
      cur.copy(
        recipes = cur.recipes.map { r ->
          if (r.id == targetId) {
            val next = transform(r)
            next.copy(provenance = next.provenance.copy(updatedAt = System.currentTimeMillis()))
          } else r
        },
      ),
    )
  }

  fun commitMaterialRevision(recipeId: String, label: String) {
    val cur = _materialLibrary.value
    persistMaterialLibrary(
      cur.copy(
        recipes = cur.recipes.map { r ->
          if (r.id != recipeId) r else {
            val snap = com.example.domain.model.MaterialRevisionEntry(
              label = label.ifBlank { "Snapshot" },
              texture = r.texture,
              finish = r.finish,
              wearStrokes = r.wearStrokes,
              lightSnapshot = cur.sharedLight,
            )
            r.copy(revisions = (r.revisions + snap).takeLast(30))
          }
        },
      ),
    )
    _statusMessage.value = "Saved material revision \"$label\"."
  }

  fun restoreMaterialRevision(recipeId: String, revisionId: String) {
    val cur = _materialLibrary.value
    val target = cur.recipes.firstOrNull { it.id == recipeId } ?: return
    val rev = target.revisions.firstOrNull { it.id == revisionId } ?: return
    persistMaterialLibrary(
      cur.copy(
        sharedLight = rev.lightSnapshot,
        recipes = cur.recipes.map { r ->
          if (r.id != recipeId) r else r.copy(
            texture = rev.texture,
            finish = rev.finish,
            wearStrokes = rev.wearStrokes,
            provenance = r.provenance.copy(updatedAt = System.currentTimeMillis()),
          )
        },
      ),
    )
    _statusMessage.value = "Restored revision \"${rev.label}\"."
  }

  fun updateSharedLightRig(transform: (com.example.domain.model.SharedLightRig) -> com.example.domain.model.SharedLightRig) {
    val cur = _materialLibrary.value
    persistMaterialLibrary(cur.copy(sharedLight = transform(cur.sharedLight)))
  }

  fun syncSharedLightToActiveDocument() {
    val rig = _materialLibrary.value.sharedLight
    commitDocumentChange("Sync Shared Light Rig") { doc ->
      com.example.domain.model.ExpansionCodec.withDocMeta(doc) { meta ->
        meta.copy(sharedLight = rig)
      }
    }
    _statusMessage.value = "Shared light (${rig.azimuthDeg.roundToInt()}°) synced to active document."
  }

  fun importMaterialSwatchUri(uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      try {
        materialRepo.ingestSwatchUri(uri).onSuccess { (sha, fileName) ->
          updateActiveMaterialRecipe { r ->
            r.copy(
              texture = r.texture.copy(
                sourceKind = com.example.domain.model.MaterialSourceKind.CAPTURED_PHOTO,
                capture = r.texture.capture.copy(
                  sourceSha256 = sha,
                  originalFileName = fileName,
                ),
              ),
              provenance = r.provenance.copy(isEstimatedMaps = true, updatedAt = System.currentTimeMillis()),
            )
          }
          _statusMessage.value = "Captured swatch \"$fileName\" (original preserved)."
        }.onFailure { err ->
          _statusMessage.value = err.message ?: "Could not import swatch image."
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun exportActiveMaterialZipUri(uri: Uri) {
    val cur = _materialLibrary.value
    val active = cur.recipes.firstOrNull { it.id == cur.activeRecipeId } ?: cur.recipes.firstOrNull() ?: return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val result = withContext(Dispatchers.IO) {
          getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
            materialRepo.exportRecipePackageZip(active, cur.sharedLight, stream)
          } ?: Result.failure(IllegalStateException("Could not open export destination."))
        }
        result.onSuccess { count ->
          _statusMessage.value = "Exported portable material ZIP ($count entries: recipe + maps + provenance)."
        }.onFailure { err ->
          _statusMessage.value = err.message ?: "Material ZIP export failed."
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun importMaterialPackageUri(uri: Uri) {
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val resolver = getApplication<Application>().contentResolver
        val mime = resolver.getType(uri) ?: ""
        val isZip = mime.contains("zip", ignoreCase = true) || uri.toString().endsWith(".zip", ignoreCase = true)
        val result = withContext(Dispatchers.IO) {
          resolver.openInputStream(uri)?.use { stream ->
            materialRepo.importRecipeStream(stream, isZip = isZip)
          } ?: Result.failure(IllegalStateException("Could not read selected file."))
        }
        result.onSuccess { imported ->
          val cur = _materialLibrary.value
          val safeCopy = imported.copy(id = UUID.randomUUID().toString())
          persistMaterialLibrary(cur.copy(activeRecipeId = safeCopy.id, recipes = cur.recipes + safeCopy))
          _statusMessage.value = "Imported material \"${safeCopy.name}\"."
        }.onFailure { err ->
          _statusMessage.value = err.message ?: "Invalid material package."
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun exportActiveWearMaskUri(uri: Uri) {
    val cur = _materialLibrary.value
    val active = cur.recipes.firstOrNull { it.id == cur.activeRecipeId } ?: cur.recipes.firstOrNull() ?: return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val result = withContext(Dispatchers.IO) {
          getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
            materialRepo.exportWearMaskPng(active, cur.sharedLight, stream)
          } ?: Result.failure(IllegalStateException("Could not open export destination."))
        }
        result.onSuccess {
          _statusMessage.value = "Exported wear mask PNG for \"${active.name}\"."
        }.onFailure { err ->
          _statusMessage.value = err.message ?: "Wear mask export failed."
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun applyLiveMaterialFillToSelectedLayer(
    recipe: com.example.domain.model.MaterialRecipe,
    bitmap: Bitmap,
    blend: LayerBlendMode,
    opacity: Float,
    scale: Float,
    continuousAcrossWord: Boolean,
    spaceMode: com.example.domain.model.MaterialSpaceMode,
    embossEdge: Float,
  ) {
    val doc = _activeDocument.value ?: return
    val target = doc.selectedLayer ?: return
    if (target !is TextLayer && target !is ShapeLayer) return
    val rig = _materialLibrary.value.sharedLight
    viewModelScope.launch {
      _isBusy.value = true
      val asset = assetRepo.saveGeneratedBitmapAsAsset(recipe.name, bitmap)
      assetRepo.loadPreviewBitmap(asset.sha256)
      _bitmapGeneration.value++
      _isBusy.value = false
      commitDocumentChange("Fill ${target.name} with ${recipe.name}") { current ->
        val withLight = com.example.domain.model.ExpansionCodec.withDocMeta(current) { dm ->
          dm.copy(sharedLight = dm.sharedLight ?: rig)
        }
        withLight.copy(
          layers = withLight.layers.map { l ->
            if (l.id != target.id) l else {
              com.example.domain.model.ExpansionCodec.withLayerMeta(l) { meta ->
                meta.copy(
                  materialFill = meta.materialFill.copy(
                    enabled = true,
                    assetSha256 = asset.sha256,
                    scale = scale,
                    opacity = opacity,
                    blendMode = blend,
                    repeatX = true,
                    repeatY = true,
                  ),
                  materialBinding = com.example.domain.model.MaterialFillBinding(
                    recipeId = recipe.id,
                    recipeName = recipe.name,
                    continuousAcrossWord = continuousAcrossWord,
                    spaceMode = spaceMode,
                    embossEdgeStrength = embossEdge,
                    glyphSeed = recipe.texture.seed,
                  ),
                )
              }
            }
          },
        )
      }
      navigateTo(AppScreen.WORKSTATION)
      _statusMessage.value = "Applied live material \"${recipe.name}\" to ${target.name}."
    }
  }

  // ── M5 — Type Atelier actions ───────────────────────────────────────────────

  fun selectTypeAtelierProject(projectId: String) {
    viewModelScope.launch {
      typeAtelierRepo.selectActiveProject(projectId)
      _typeAtelierLibrary.value = typeAtelierRepo.library.value
    }
  }

  fun createTypeAtelierProject(
    familyName: String,
    styleName: String,
    mode: com.example.domain.model.TypeProjectMode,
    targetWord: String,
  ) {
    viewModelScope.launch {
      val created = com.example.domain.typeatelier.TypeAtelierEngine.createNewProject(familyName, styleName, mode, targetWord)
      _typeAtelierLibrary.value = typeAtelierRepo.upsertProject(created, makeActive = true)
      _statusMessage.value = "Created Type Atelier study \"${created.familyName}\"."
    }
  }

  fun updateTypeAtelierProject(updated: com.example.domain.model.TypeAtelierProject) {
    viewModelScope.launch {
      _typeAtelierLibrary.value = typeAtelierRepo.upsertProject(updated, makeActive = true)
    }
  }

  fun saveTypeAtelierSnapshot(label: String) {
    val cur = activeTypeAtelierProject() ?: return
    val nextVer = cur.versionCounter + 1
    val snap =
      com.example.domain.model.TypeProjectVersion(
        versionNumber = nextVer,
        label = label.ifBlank { "v$nextVer" },
        metrics = cur.metrics,
        glyphs = cur.glyphs,
        components = cur.components,
        kerningPairs = cur.kerningPairs,
        metamorphosis = cur.metamorphosis,
      )
    viewModelScope.launch {
      val updated = cur.copy(versionCounter = nextVer, versions = cur.versions + snap)
      _typeAtelierLibrary.value = typeAtelierRepo.upsertProject(updated, makeActive = true)
      _statusMessage.value = "Saved snapshot \"${snap.label}\"."
    }
  }

  fun restoreTypeAtelierVersion(versionId: String) {
    val cur = activeTypeAtelierProject() ?: return
    val snap = cur.versions.firstOrNull { it.id == versionId } ?: return
    viewModelScope.launch {
      val restored =
        cur.copy(
          metrics = snap.metrics,
          glyphs = snap.glyphs,
          components = snap.components,
          kerningPairs = snap.kerningPairs,
          metamorphosis = snap.metamorphosis,
        )
      _typeAtelierLibrary.value = typeAtelierRepo.upsertProject(restored, makeActive = true)
      _statusMessage.value = "Restored ${snap.label}."
    }
  }

  fun compileAndReimportTypeAtelierTtf(uniqueSuffix: String?) {
    val cur = activeTypeAtelierProject() ?: return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val tag = uniqueSuffix?.takeIf { it.isNotBlank() } ?: "v${cur.versionCounter}"
        val result =
          withContext(Dispatchers.Default) {
            com.example.domain.typeatelier.TrueTypeFontCompiler.compileStaticTtf(
              project = cur,
              versionTag = tag,
              uniqueFamilySuffix = tag,
            )
          }
        val bytes = result.bytes
        if (bytes == null || result.error != null) {
          _statusMessage.value = "TTF export blocked: ${result.error ?: "Validation failed."}"
          return@launch
        }
        val safeName = "${cur.familyName.replace(Regex("[^A-Za-z0-9_-]"), "_")}_$tag.ttf"
        typeAtelierRepo.saveCompiledTtf(safeName, bytes)
        val verify =
          withContext(Dispatchers.IO) {
            com.example.domain.typeatelier.TrueTypeFontCompiler.verifyWithAndroidTypeface(
              bytes = bytes,
              expectedFamily = cur.familyName,
              testChars = "CALLILATHE",
              cacheDir = getApplication<Application>().cacheDir,
            )
          }
        val imported =
          assetRepo.importRawFontBytes(
            fileName = safeName,
            bytes = bytes,
            collections = listOf("Type Atelier", "Private Study"),
          )
        imported.onSuccess { font ->
          lastExportedTypeAtelierFontSha = font.sha256
        }
        val record =
          com.example.domain.model.CompiledFontExportRecord(
            familyName = "${cur.familyName} $tag",
            styleName = cur.styleName,
            versionTag = tag,
            sha256 = result.sha256 ?: "",
            byteSize = bytes.size,
            glyphCount = result.validation.glyphCount,
            independentVerifyPassed = verify.passed,
            independentVerifyNote = verify.note,
          )
        val nextProject = cur.copy(versionCounter = cur.versionCounter + 1, exports = cur.exports + record)
        _typeAtelierLibrary.value = typeAtelierRepo.upsertProject(nextProject, makeActive = true)
        _statusMessage.value = "Compiled & re-imported \"$safeName\" (${bytes.size} bytes). ${verify.note}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun exportTypeAtelierHandoffScript() {
    val cur = activeTypeAtelierProject() ?: return
    viewModelScope.launch {
      val file = typeAtelierRepo.exportHandoffScript(cur)
      _statusMessage.value = "Exported fontTools handoff script: ${file.name}."
    }
  }

  fun exportTypeAtelierIlluminatedPng(
    word: String,
    recipe: com.example.domain.model.MaterialRecipe,
    continuous: Boolean,
    worldLocked: Boolean,
  ) {
    val cur = activeTypeAtelierProject() ?: return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val light = _materialLibrary.value.sharedLight
        val file =
          withContext(Dispatchers.Default) {
            val bmp =
              com.example.domain.typeatelier.TypeAtelierEngine.renderIlluminatedArtwork(
                word = word,
                project = cur,
                recipe = recipe,
                light = light,
                continuousAcrossWord = continuous,
                worldLocked = worldLocked,
                widthPx = 1280,
                heightPx = 480,
              )
            try {
              typeAtelierRepo.exportIlluminatedPng("${cur.familyName}_${word}", bmp)
            } finally {
              if (!bmp.isRecycled) bmp.recycle()
            }
          }
        _statusMessage.value = "Saved transparent lettering PNG: ${file.name}."
      } finally {
        _isBusy.value = false
      }
    }
  }

  /** Adds an aspect-preserving transparent artwork layer without replacing existing layers. */
  fun insertLetterAlchemyArtwork(
    draft: com.example.domain.typeatelier.AlchemyDraft,
    typeface: Typeface,
    colorArgb: Int,
  ) {
    val destination = _activeDocument.value ?: run {
      _statusMessage.value = "Open a composition before transferring lettering."
      return
    }
    if (_isBusy.value) return
    _isBusy.value = true
    viewModelScope.launch {
      try {
        val asset = withContext(Dispatchers.Default) {
          val bitmap = com.example.domain.typeatelier.LetterAlchemyRenderer.bitmap(draft, typeface, colorArgb)
          try {
            assetRepo.saveGeneratedBitmapAsAsset("Letter Alchemy - " + draft.text.take(48), bitmap)
          } finally {
            bitmap.recycle()
          }
        }
        assetRepo.loadPreviewBitmap(asset.sha256)
        _bitmapGeneration.value++
        val current = _activeDocument.value
        if (current == null || current.id != destination.id) {
          _statusMessage.value = "Composition changed during transfer; original documents were untouched."
          return@launch
        }
        val scale = minOf(
          current.widthPx * 0.75f / asset.widthPx.coerceAtLeast(1),
          current.heightPx * 0.75f / asset.heightPx.coerceAtLeast(1),
        )
        val layer = ImageLayer(
          name = "Letter Alchemy - " + draft.text.take(32),
          assetSha256 = asset.sha256,
          sourceWidth = asset.widthPx,
          sourceHeight = asset.heightPx,
          centerX = current.widthPx / 2f,
          centerY = current.heightPx / 2f,
          baseWidth = asset.widthPx * scale,
          baseHeight = asset.heightPx * scale,
        )
        commitDocumentChange("Insert Letter Alchemy artwork") {
          it.copy(layers = it.layers + layer, selectedLayerId = layer.id, multiSelectedIds = emptySet())
        }
        navigateTo(AppScreen.WORKSTATION)
        _statusMessage.value = "Lettering added as transparent artwork. Your Alchemy draft is preserved."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _statusMessage.value = "Lettering transfer failed: ${e.message ?: "unknown error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun applyExportedTypeAtelierFontToCanvas() {
    val sha = lastExportedTypeAtelierFontSha
    val doc = _activeDocument.value
    if (sha == null) {
      _statusMessage.value = "Compile & re-import a .ttf font first."
      return
    }
    if (doc == null) {
      _statusMessage.value = "Open a composition to apply the exported typeface."
      return
    }
    val textLayer = doc.selectedLayer as? TextLayer
    if (textLayer == null) {
      _statusMessage.value = "Select a text layer in Workstation to apply the exported font."
      return
    }
    commitDocumentChange("Apply exported Type Atelier font") { d ->
      d.copy(layers = d.layers.map { if (it.id == textLayer.id && it is TextLayer) it.copy(fontSha256 = sha) else it })
    }
    navigateTo(AppScreen.WORKSTATION)
    _statusMessage.value = "Applied exported Type Atelier font to ${textLayer.name}."
  }

  private fun activeTypeAtelierProject(): com.example.domain.model.TypeAtelierProject? {
    val lib = _typeAtelierLibrary.value
    return lib.projects.firstOrNull { it.id == lib.activeProjectId } ?: lib.projects.firstOrNull()
  }

  // ── Form & Phantom (FP01–FP03) actions ──────────────────────────────────────

  fun addFormPresetLayer(preset: com.example.domain.model.FormPreset) {
    val doc = _activeDocument.value ?: run {
      _statusMessage.value = "Open or create a composition first."
      return
    }
    val dim = minOf(doc.widthPx, doc.heightPx) * 0.42f
    val geo = com.example.domain.model.FormGeometrySpec(
      presetId = preset.id,
      originalPresetId = preset.id,
      polygonSides = preset.defaultSides,
      starInnerRatio = preset.defaultInnerRatio,
      cornerRadius = preset.defaultCornerRatio,
    )
    val baseLayer = ShapeLayer(
      name = preset.name,
      kind = ShapeKind.RECTANGLE,
      fillArgb = _sampledColorArgb.value,
      centerX = doc.widthPx * 0.5f,
      centerY = doc.heightPx * 0.5f,
      width = dim,
      height = dim,
    )
    val layer = com.example.domain.model.FormPhantomCodec.writeGeometry(baseLayer, geo) as ShapeLayer
    commitDocumentChange("Add ${preset.name}") { current ->
      current.copy(layers = current.layers + layer, selectedLayerId = layer.id, multiSelectedIds = emptySet())
    }
    _statusMessage.value = "Added form \"${preset.name}\"."
  }

  fun updateSelectedShapeGeometry(spec: com.example.domain.model.FormGeometrySpec) {
    val shape = _activeDocument.value?.selectedLayer as? ShapeLayer ?: return
    commitDocumentChange("Edit shape geometry") { current ->
      current.copy(
        layers = current.layers.map { l ->
          if (l.id == shape.id) com.example.domain.model.FormPhantomCodec.writeGeometry(l, spec) else l
        },
      )
    }
  }

  fun updateSelectedShapeFillAndStroke(fillArgb: Int?, strokeArgb: Int?, strokeWidthPx: Float?) {
    val shape = _activeDocument.value?.selectedLayer as? ShapeLayer ?: return
    commitDocumentChange("Update shape style") { current ->
      current.copy(
        layers = current.layers.map { l ->
          if (l.id == shape.id && l is ShapeLayer) {
            l.copy(
              fillArgb = fillArgb ?: l.fillArgb,
              effects = l.effects.copy(
                strokeColorArgb = strokeArgb ?: l.effects.strokeColorArgb,
                strokeWidthPx = strokeWidthPx ?: l.effects.strokeWidthPx,
              ),
            )
          } else l
        },
      )
    }
  }

  fun convertSelectedShapeToVector() {
    val shape = _activeDocument.value?.selectedLayer as? ShapeLayer ?: return
    val currentGeo = com.example.domain.model.FormPhantomCodec.readGeometry(shape)
    val converted = com.example.domain.formphantom.GeometryFoundryEngine.convertToEditableVector(currentGeo)
    updateSelectedShapeGeometry(converted)
    _statusMessage.value = "Converted \"${shape.name}\" to editable vector (original retained)."
  }

  fun revertSelectedShapeToParametric() {
    val shape = _activeDocument.value?.selectedLayer as? ShapeLayer ?: return
    val currentGeo = com.example.domain.model.FormPhantomCodec.readGeometry(shape)
    val reverted = com.example.domain.formphantom.GeometryFoundryEngine.revertToParametric(currentGeo)
    updateSelectedShapeGeometry(reverted)
    _statusMessage.value = "Reverted \"${shape.name}\" to parametric preset."
  }

  fun applyFormBooleanOp(op: com.example.domain.model.ContourBooleanOp) {
    val doc = _activeDocument.value ?: return
    val shapes = doc.layers.filterIsInstance<ShapeLayer>()
    val active = doc.selectedLayer as? ShapeLayer ?: run {
      _statusMessage.value = "Select a shape layer first."
      return
    }
    val idx = shapes.indexOfFirst { it.id == active.id }
    val other = if (idx > 0) shapes[idx - 1] else shapes.firstOrNull { it.id != active.id }
    if (other == null) {
      _statusMessage.value = "Add a second shape layer to run ${op.name}."
      return
    }
    val contoursA = com.example.domain.formphantom.GeometryFoundryEngine.resolveContours(
      com.example.domain.model.FormPhantomCodec.readGeometry(other)
    )
    val contoursB = com.example.domain.formphantom.GeometryFoundryEngine.resolveContours(
      com.example.domain.model.FormPhantomCodec.readGeometry(active)
    )
    val combined = com.example.domain.formphantom.GeometryFoundryEngine.booleanOp(contoursA, contoursB, op)
    val currentGeo = com.example.domain.model.FormPhantomCodec.readGeometry(active)
    val nextGeo = currentGeo.copy(
      isConvertedToVector = true,
      originalPresetId = currentGeo.originalPresetId ?: currentGeo.presetId,
      vectorContours = combined,
    )
    updateSelectedShapeGeometry(nextGeo)
    _statusMessage.value = "Applied Boolean ${op.name} (${other.name} + ${active.name})."
  }

  fun importSvgAsShapeLayer(rawSvg: String) {
    val doc = _activeDocument.value ?: run {
      _statusMessage.value = "Open a composition before importing SVG."
      return
    }
    val res = com.example.domain.formphantom.GeometryFoundryEngine.importSafeSvg(rawSvg)
    res.onFailure { err ->
      _statusMessage.value = "SVG rejected: ${err.message ?: "invalid syntax"}"
    }.onSuccess { contours ->
      val dim = minOf(doc.widthPx, doc.heightPx) * 0.44f
      val geo = com.example.domain.model.FormGeometrySpec(
        isConvertedToVector = true,
        vectorContours = contours,
      )
      val baseLayer = ShapeLayer(
        name = "SVG Form",
        kind = ShapeKind.RECTANGLE,
        fillArgb = _sampledColorArgb.value,
        centerX = doc.widthPx * 0.5f,
        centerY = doc.heightPx * 0.5f,
        width = dim,
        height = dim,
      )
      val layer = com.example.domain.model.FormPhantomCodec.writeGeometry(baseLayer, geo) as ShapeLayer
      commitDocumentChange("Import SVG form") { current ->
        current.copy(layers = current.layers + layer, selectedLayerId = layer.id, multiSelectedIds = emptySet())
      }
      _statusMessage.value = "Imported safe SVG (${contours.size} contours)."
    }
  }

  fun saveSelectedShapeToFormVault(name: String) {
    val shape = _activeDocument.value?.selectedLayer as? ShapeLayer ?: return
    val geo = com.example.domain.model.FormPhantomCodec.readGeometry(shape)
    val item = com.example.domain.model.FormVaultItem(
      name = name.trim().ifBlank { shape.name },
      category = com.example.domain.model.FormCategory.ARMED_ELEGANCE,
      tags = listOf("custom", "vault"),
      geometry = geo,
      fillArgb = shape.fillArgb,
      strokeArgb = shape.effects.strokeColorArgb,
      strokeWidthPx = shape.effects.strokeWidthPx,
    )
    viewModelScope.launch {
      formVaultRepo.saveToVault(item)
      _statusMessage.value = "Saved \"${item.name}\" to Form Vault."
    }
  }

  fun insertFormVaultItem(item: com.example.domain.model.FormVaultItem) {
    val doc = _activeDocument.value ?: return
    val dim = minOf(doc.widthPx, doc.heightPx) * 0.4f
    val baseLayer = ShapeLayer(
      name = item.name,
      kind = ShapeKind.RECTANGLE,
      fillArgb = item.fillArgb,
      centerX = doc.widthPx * 0.5f,
      centerY = doc.heightPx * 0.5f,
      width = dim,
      height = dim,
      effects = LayerEffects(strokeColorArgb = item.strokeArgb, strokeWidthPx = item.strokeWidthPx),
    )
    val layer = com.example.domain.model.FormPhantomCodec.writeGeometry(baseLayer, item.geometry) as ShapeLayer
    commitDocumentChange("Insert ${item.name} from Vault") { current ->
      current.copy(layers = current.layers + layer, selectedLayerId = layer.id, multiSelectedIds = emptySet())
    }
    _statusMessage.value = "Inserted \"${item.name}\" from Form Vault."
  }

  fun deleteFormVaultItem(id: String) {
    viewModelScope.launch {
      formVaultRepo.deleteFromVault(id)
      _statusMessage.value = "Removed form from Vault."
    }
  }

  fun applyMaterialRecipeToSelectedShape(recipe: com.example.domain.model.MaterialRecipe) {
    val target = _activeDocument.value?.selectedLayer as? ShapeLayer ?: return
    val rig = _materialLibrary.value.sharedLight
    viewModelScope.launch {
      _isBusy.value = true
      val bundle = withContext(Dispatchers.Default) {
        val src = loadRawSwatchBitmap(recipe.texture.capture.sourceSha256)
        com.example.domain.dsp.MaterialFoundryEngine.renderBundle(recipe, rig, src, sizePx = 256)
      }
      val litCopy = bundle.litTile.copy(Bitmap.Config.ARGB_8888, false)
      bundle.recycleAll()
      val asset = assetRepo.saveGeneratedBitmapAsAsset(recipe.name, litCopy)
      assetRepo.loadPreviewBitmap(asset.sha256)
      if (!litCopy.isRecycled) litCopy.recycle()
      _bitmapGeneration.value++
      _isBusy.value = false
      commitDocumentChange("Apply ${recipe.name} material to ${target.name}") { current ->
        val withLight = ExpansionCodec.withDocMeta(current) { dm -> dm.copy(sharedLight = dm.sharedLight ?: rig) }
        withLight.copy(
          layers = withLight.layers.map { l ->
            if (l.id != target.id) l else {
              ExpansionCodec.withLayerMeta(l) { meta ->
                meta.copy(
                  materialFill = meta.materialFill.copy(
                    enabled = true,
                    assetSha256 = asset.sha256,
                    scale = recipe.tileScale,
                    opacity = 1f,
                    repeatX = true,
                    repeatY = true,
                  ),
                  materialBinding = com.example.domain.model.MaterialFillBinding(
                    recipeId = recipe.id,
                    recipeName = recipe.name,
                    glyphSeed = recipe.texture.seed,
                  ),
                )
              }
            }
          },
        )
      }
      _statusMessage.value = "Bound M4 material \"${recipe.name}\" to ${target.name}."
    }
  }

  fun updateSelectedLayerShadows(shadows: List<com.example.domain.model.PhantomShadowSpec>) {
    val target = _activeDocument.value?.selectedLayer ?: return
    commitDocumentChange("Update Phantom shadows") { current ->
      current.copy(
        layers = current.layers.map { l ->
          if (l.id == target.id) com.example.domain.model.FormPhantomCodec.writeShadows(l, shadows) else l
        },
      )
    }
  }

  fun detachShadowToIndependentLayer(shadowId: String) {
    val doc = _activeDocument.value ?: return
    val target = doc.selectedLayer ?: return
    val shadows = com.example.domain.model.FormPhantomCodec.readShadows(target)
    val spec = shadows.firstOrNull { it.id == shadowId } ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val rig = ExpansionCodec.readDocMeta(doc).sharedLight
      val rendered = withContext(Dispatchers.Default) {
        val srcBmp: Bitmap? = when (target) {
          is ImageLayer -> resolvePreviewBitmap(target.assetSha256)
          is ShapeLayer -> {
            val sw = target.width.roundToInt().coerceIn(32, 512)
            val sh = target.height.roundToInt().coerceIn(32, 512)
            val b = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(b)
            c.translate(sw * 0.5f, sh * 0.5f)
            val rect = android.graphics.RectF(-sw * 0.5f, -sh * 0.5f, sw * 0.5f, sh * 0.5f)
            val path = com.example.domain.formphantom.GeometryFoundryEngine.buildLayerPath(
              com.example.domain.model.FormPhantomCodec.readGeometry(target), rect
            )
            c.drawPath(path, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
              style = android.graphics.Paint.Style.FILL
              color = android.graphics.Color.WHITE
            })
            b
          }
          is TextLayer -> {
            val tw = target.boxWidth.roundToInt().coerceIn(32, 512)
            val th = target.estimatedHeight.roundToInt().coerceIn(32, 512)
            val b = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(b)
            c.translate(tw * 0.5f, th * 0.5f)
            com.example.domain.typography.TypographicSorceryEngine.drawTextLayer(
              canvas = c,
              layer = target,
              resolvedTypeface = resolveTypeface(target.fontSha256),
              fallbackTypeface = defaultDisplayTypeface,
              materialBitmap = null,
              sharedLight = rig,
              docWidthPx = doc.widthPx.toFloat(),
              docHeightPx = doc.heightPx.toFloat(),
            )
            b
          }
        }
        srcBmp?.let { com.example.domain.formphantom.PhantomShadowEngine.renderShadow(it, spec, rig) }
      }
      if (rendered == null) {
        _isBusy.value = false
        _statusMessage.value = "Could not detach empty shadow."
        return@launch
      }
      val asset = assetRepo.saveGeneratedBitmapAsAsset("${target.name} ${spec.name}", rendered.bitmap)
      assetRepo.loadPreviewBitmap(asset.sha256)
      val outW = rendered.bitmap.width
      val outH = rendered.bitmap.height
      rendered.recycle()
      _bitmapGeneration.value++
      _isBusy.value = false

      val detachedLayer = ImageLayer(
        name = "${target.name} · Detached ${spec.type.label}",
        assetSha256 = asset.sha256,
        sourceWidth = outW,
        sourceHeight = outH,
        centerX = target.centerX + rendered.offsetLeftPx * 0.5f,
        centerY = target.centerY + rendered.offsetTopPx * 0.5f,
        baseWidth = outW.toFloat(),
        baseHeight = outH.toFloat(),
      )
      commitDocumentChange("Detach ${spec.name} to layer") { current ->
        val idx = current.layers.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
        val updatedSource = com.example.domain.model.FormPhantomCodec.writeShadows(
          target,
          shadows.map { if (it.id == shadowId) it.copy(enabled = false, detachedAsLayerId = detachedLayer.id) else it },
        )
        val nextLayers = current.layers.toMutableList()
        nextLayers[idx] = updatedSource
        nextLayers.add(idx, detachedLayer)
        current.copy(layers = nextLayers, selectedLayerId = detachedLayer.id)
      }
      _statusMessage.value = "Detached shadow into independent editable layer."
    }
  }

  // ── FP03 — Universal Color Lab host callbacks ───────────────────────────────

  fun recordUniversalRecentColor(argb: Int) {
    viewModelScope.launch { formVaultRepo.recordRecentColor(argb) }
  }

  fun saveUniversalColorToPalette(argb: Int) {
    val existing = palettes.value.firstOrNull()
    val colors = ((existing?.colorsArgb ?: emptyList()) + argb).distinct().take(24)
    val name = existing?.name ?: "Universal Lab Palette"
    savePalette(name, colors)
    _statusMessage.value = "Saved color to \"$name\"."
  }

  fun resolveUniversalSampleBitmap(source: com.example.domain.model.ColorSampleSource): Bitmap? {
    val doc = _activeDocument.value
    return when (source) {
      com.example.domain.model.ColorSampleSource.COMPOSITION -> {
        if (doc == null) null else runCatching {
          val scale = (320f / maxOf(doc.widthPx, doc.heightPx).coerceAtLeast(1).toFloat()).coerceIn(0.08f, 1f)
          CompositionRenderer.renderFullResBitmap(
            doc = doc,
            bitmapResolver = ::resolvePreviewBitmap,
            typefaceResolver = ::resolveTypeface,
            fallbackTextTypeface = defaultDisplayTypeface,
            scale = scale,
            useProcessedCache = true,
          )
        }.getOrNull()
      }
      com.example.domain.model.ColorSampleSource.SELECTED_LAYER -> {
        val img = doc?.selectedLayer as? ImageLayer ?: return null
        resolvePreviewBitmap(img.assetSha256)
      }
      com.example.domain.model.ColorSampleSource.REFERENCE_IMAGE -> {
        val refNeg = _darkroomSession.value.negatives.firstOrNull { it.isReference }
          ?: _darkroomSession.value.negatives.firstOrNull()
        refNeg?.let { loadDarkroomOriginalBitmap(it, 640) }
      }
      com.example.domain.model.ColorSampleSource.VESTIARY_REFERENCE -> {
        val w = _vestiaryState.value.displayedWardrobe
        w.textures.values.firstNotNullOfOrNull { resolveVestiaryBitmap(it.assetSha256) }
      }
    }
  }

  // ── M6 — Editions & Reincarnation actions ──────────────────────────────────

  fun generateM6ProofSheet(
    axisXKind: com.example.domain.model.ProofAxisKind,
    axisYKind: com.example.domain.model.ProofAxisKind,
    seed: Long,
  ) {
    val doc = _activeDocument.value ?: run {
      _statusMessage.value = "Open or create a composition first."
      return
    }
    viewModelScope.launch {
      val sheet = withContext(Dispatchers.Default) {
        com.example.domain.editions.SeventeenthProofEngine.generateSheet(
          source = doc,
          axisX = com.example.domain.editions.SeventeenthProofEngine.defaultAxis(axisXKind),
          axisY = com.example.domain.editions.SeventeenthProofEngine.defaultAxis(axisYKind),
          seed = seed,
        )
      }
      m6Repo.updateState { it.copy(proofSheets = (it.proofSheets + sheet).takeLast(12)) }
      _statusMessage.value = "Generated 17 proofs (1 original + 16 variations, seed $seed)."
    }
  }

  fun promoteM6ProofCell(sheetId: String, cellIndex: Int) {
    val sheet = m6Repo.state.value.proofSheets.firstOrNull { it.id == sheetId } ?: return
    val promoted = com.example.domain.editions.SeventeenthProofEngine.promoteVariant(sheet, cellIndex) ?: return
    viewModelScope.launch {
      val created = projectRepo.createProject(promoted.title, promoted.widthPx, promoted.heightPx, promoted.isTransparent, promoted.backgroundColorArgb)
      val saved = promoted.copy(id = created.id)
      projectRepo.autosaveProject(saved)
      _activeDocument.value = saved
      _statusMessage.value = "Promoted Proof #$cellIndex to independent editable project \"${saved.title}\"."
      navigateTo(AppScreen.WORKSTATION)
    }
  }

  fun promoteM6MixedProof(sheetId: String, xCell: Int, yCell: Int) {
    val sheet = m6Repo.state.value.proofSheets.firstOrNull { it.id == sheetId } ?: return
    val promoted = com.example.domain.editions.SeventeenthProofEngine.promoteMixedSelection(sheet, xCell, yCell) ?: return
    viewModelScope.launch {
      val created = projectRepo.createProject(promoted.title, promoted.widthPx, promoted.heightPx, promoted.isTransparent, promoted.backgroundColorArgb)
      val saved = promoted.copy(id = created.id)
      projectRepo.autosaveProject(saved)
      _activeDocument.value = saved
      _statusMessage.value = "Promoted mixed variant (X#$xCell + Y#$yCell) as independent branch."
      navigateTo(AppScreen.WORKSTATION)
    }
  }

  fun createM6Edition(
    title: String,
    artist: String,
    album: String?,
    note: String,
    credits: String,
    advisory: com.example.domain.model.AdvisoryTreatment,
    privateRestricted: Boolean,
  ) {
    val doc = _activeDocument.value ?: return
    val edition = com.example.domain.editions.EditionAndBatchEngine.createEdition(
      doc = doc,
      title = title,
      artist = artist,
      album = album,
      oneSentenceNote = note,
      credits = credits,
      advisory = advisory,
      isPrivateRestricted = privateRestricted,
    )
    viewModelScope.launch {
      m6Repo.updateState { it.copy(editions = listOf(edition) + it.editions) }
      _statusMessage.value = "Pinned immutable edition \"${edition.title}\" (${edition.pinnedRevisionId})."
    }
  }

  fun forkM6CoutureSibling(historical: com.example.domain.model.EditionRecord) {
    val doc = _activeDocument.value ?: return
    val sibling = com.example.domain.editions.EditionAndBatchEngine.forkSiblingEdition(
      historical = historical,
      newDoc = doc,
      newVersionLabel = "v${System.currentTimeMillis() % 100} · Couture Sleeve",
    )
    viewModelScope.launch {
      m6Repo.updateState { it.copy(editions = listOf(sibling) + it.editions) }
      _statusMessage.value = "Forked couture sibling edition; original historical record preserved."
    }
  }

  fun generateM6EditionFormats(editionId: String, formats: List<com.example.domain.model.EditionFormatKind>) {
    viewModelScope.launch {
      m6Repo.updateState { cur ->
        cur.copy(
          editions = cur.editions.map { e ->
            if (e.id == editionId) com.example.domain.editions.EditionAndBatchEngine.generateArtifacts(e, formats) else e
          },
        )
      }
      _statusMessage.value = "Generated ${formats.size} edition output formats."
    }
  }

  fun sendM6EditionToProscenium(edition: com.example.domain.model.EditionRecord) {
    viewModelScope.launch {
      val nextBoard = com.example.domain.editions.EditionAndBatchEngine.buildProsceniumSequenceFromEdition(
        edition = edition,
        existingBoard = _prosceniumBoard.value,
      )
      prosceniumRepo.saveBoard(nextBoard)
      _prosceniumBoard.value = nextBoard
      _statusMessage.value = "Loaded 3-post pinned rehearsal for \"${edition.title}\" in Proscenium."
      navigateTo(AppScreen.PROSCENIUM)
    }
  }

  fun runM6SampleBatch() {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      val rows = listOf(
        com.example.domain.model.EditionBatchRow(0, "BLACK LACE PAYROLL", "Cristofleur", "ok_asset_1", com.example.domain.model.EditionFormatKind.PORTRAIT_POST),
        com.example.domain.model.EditionBatchRow(1, "THE PROLIFERATION OF VANITY AND EXCESSIVE ORNAMENTAL TITLES OVERFLOW", "Cristofleur", "ok_asset_1", com.example.domain.model.EditionFormatKind.STORY),
        com.example.domain.model.EditionBatchRow(2, "RELIC WITH A PULSE", "Cristofleur", "missing_sha_999", com.example.domain.model.EditionFormatKind.LYRIC_ARTIFACT),
      )
      val report = com.example.domain.editions.EditionAndBatchEngine.runBatch(doc, rows, setOf("ok_asset_1"))
      m6Repo.updateState { it.copy(batchReports = (it.batchReports + report).takeLast(10)) }
      _statusMessage.value = "Batch complete: ${report.successCount} OK · ${report.overflowCount} overflow · ${report.missingCount} missing."
    }
  }

  fun retryM6BatchRow(reportId: String, rowIndex: Int) {
    val doc = _activeDocument.value ?: return
    viewModelScope.launch {
      m6Repo.updateState { cur ->
        cur.copy(
          batchReports = cur.batchReports.map { r ->
            if (r.id != reportId) r else {
              val fixedRow = r.rows.firstOrNull { it.rowIndex == rowIndex }?.let { old ->
                old.copy(title = old.title.take(30), assetRef = "ok_asset_1")
              }
              com.example.domain.editions.EditionAndBatchEngine.retrySingleRow(r, rowIndex, doc, setOf("ok_asset_1"), fixedRow)
            }
          },
        )
      }
      _statusMessage.value = "Retried batch row #${rowIndex + 1}."
    }
  }

  fun deriveM6GuideFromVault(item: com.example.domain.model.FormVaultItem) {
    val g = com.example.domain.editions.CompositionalGuideEngine.deriveFromFormVault(item)
    viewModelScope.launch {
      m6Repo.updateState { it.copy(guides = it.guides + g) }
      _statusMessage.value = "Derived compositional guide from \"${item.name}\"."
    }
  }

  fun deriveM6GuideFromActiveDoc(name: String) {
    val doc = _activeDocument.value ?: return
    val g = com.example.domain.editions.CompositionalGuideEngine.deriveFromComposition(doc, name)
    viewModelScope.launch {
      m6Repo.updateState { it.copy(guides = it.guides + g) }
      _statusMessage.value = "Saved compositional guide \"$name\"."
    }
  }

  fun applyM6GuideToActiveDoc(guideId: String) {
    val guide = m6Repo.state.value.guides.firstOrNull { it.id == guideId } ?: return
    commitDocumentChange("Apply guide ${guide.name}") { doc ->
      com.example.domain.editions.CompositionalGuideEngine.applyGuideToDocument(doc, guide)
    }
    _statusMessage.value = "Applied guide \"${guide.name}\" by semantic role."
  }

  fun toggleM6GuideInExport(guideId: String) {
    viewModelScope.launch {
      m6Repo.updateState { cur ->
        cur.copy(guides = cur.guides.map { if (it.id == guideId) it.copy(includeInExport = !it.includeInExport) else it })
      }
    }
  }

  fun createM6CommissionCard(subject: String, light: String, framing: String, forbidden: String) {
    val doc = _activeDocument.value ?: CompositionDocument(title = "Commission Study", widthPx = 1080, heightPx = 1350)
    val card = com.example.domain.editions.PhotographCommissionEngine.createAssignmentFromCover(doc, subject, light, framing, forbidden)
    viewModelScope.launch {
      m6Repo.updateState { it.copy(commissions = listOf(card) + it.commissions) }
      _statusMessage.value = "Saved commission assignment card \"${card.title}\"."
    }
  }

  fun acceptM6FittingBranch(kind: com.example.domain.model.FittingTargetKind, name: String, note: String) {
    val doc = _activeDocument.value ?: return
    val opt = com.example.domain.model.FittingOption(
      targetKind = kind,
      label = name,
      previewDocumentJson = com.example.domain.model.DocumentCodec.encode(doc),
      artDirectionNote = note,
    )
    val rec = com.example.domain.editions.ReversibleFittingEngine.acceptToNamedBranch(opt, name, note)
    viewModelScope.launch {
      m6Repo.updateState { it.copy(fittingBranches = listOf(rec) + it.fittingBranches) }
      _statusMessage.value = "Saved fitting branch \"${rec.name}\"."
    }
  }

  fun recordM6Evidence(
    editionId: String,
    stage: com.example.domain.model.EvidenceStage,
    evidenceRef: String,
    notes: String,
    isDraftWitness: Boolean,
  ) {
    val edition = m6Repo.state.value.editions.firstOrNull { it.id == editionId } ?: return
    val res = com.example.domain.editions.EvidenceAndPrivacyEngine.recordEvidence(edition, stage, evidenceRef, notes, isDraftWitness)
    res.onFailure { _statusMessage.value = it.message }
      .onSuccess { rec ->
        viewModelScope.launch {
          m6Repo.updateState { it.copy(evidenceRecords = listOf(rec) + it.evidenceRecords) }
          _statusMessage.value = "Recorded ${stage.label} evidence (${rec.evidenceRef})."
        }
      }
  }

  fun toggleM6Rediscovery(enabled: Boolean) {
    viewModelScope.launch { m6Repo.updateState { it.copy(rediscoveryEnabled = enabled) } }
  }

  fun updateM6PrivacyCurtain(config: com.example.domain.model.PrivacyCurtainConfig) {
    viewModelScope.launch {
      m6Repo.updateState { it.copy(privacyCurtain = config) }
      _statusMessage.value = if (config.enabled) "Privacy Curtain enabled." else "Privacy Curtain lowered."
    }
  }

  fun exportM6ProductionPackage() {
    viewModelScope.launch {
      val json = m6Repo.exportProductionPackage()
      val outFile = java.io.File(getApplication<Application>().filesDir, "m6_editions/production_package_latest.json")
      withContext(Dispatchers.IO) { outFile.writeText(json, Charsets.UTF_8) }
      _statusMessage.value = "Exported checksummed M6 package (${json.length / 1024} KB)."
    }
  }

  companion object {
    private const val KEY_SCREEN = "active_screen"
    private const val KEY_PROJECT_ID = "active_project_id"
  }
}
