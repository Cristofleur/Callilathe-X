package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.math.AlignMode
import com.example.domain.math.CropEdge
import com.example.domain.model.BrandKit
import com.example.domain.model.ChromaticAuthorityState
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CropInsets
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerEffectStack
import com.example.domain.model.LayerItem
import com.example.domain.model.MaskOp
import com.example.domain.model.MaterialTileSettings
import com.example.domain.model.NamedPalette
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.PaletteGradientSpec
import com.example.domain.model.SavedChromaticRecipe
import com.example.domain.model.SavedSorceryPreset
import com.example.domain.model.ShapeKind
import com.example.domain.model.TextLayer
import com.example.domain.model.TypographicSorceryState
import com.example.domain.model.UiDensityMode
import com.example.ui.TransformSubTab
import com.example.ui.ViewportState
import com.example.ui.WorkstationTool
import com.example.ui.components.BlendEffectsControlBay
import com.example.ui.components.ChromaticIsolationControlBay
import com.example.ui.components.ColorLabControlBay
import com.example.ui.components.DarkroomControlBay
import com.example.ui.components.DissectionControlBay
import com.example.ui.components.ExportControlBay
import com.example.ui.components.LayersControlBay
import com.example.ui.components.MaskBrushSettings
import com.example.ui.components.StageInteractionMode
import com.example.ui.components.TransformControlBay
import com.example.ui.components.TypeControlBay
import com.example.ui.components.WorkstationStage
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TypographyRole
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.LocalActiveChamberOverride
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalActiveWorkspace
import com.example.ui.theme.LocalNeutralLightActive
import com.example.ui.components.CanvasLayoutPolicy
import com.example.ui.theme.LocalOpenFieldManual
import com.example.ui.theme.LocalPersonalization
import com.example.ui.theme.LocalVestiaryAssetBitmap
import com.example.ui.theme.LocalVestiaryTypography
import com.example.ui.theme.VestiarySurfaceOverlay
import kotlin.math.roundToInt

@Composable
fun WorkstationScreen(
  doc: CompositionDocument,
  viewport: ViewportState,
  activeTool: WorkstationTool,
  transformSubTab: TransformSubTab,
  interactionMode: StageInteractionMode,
  maskBrush: MaskBrushSettings,
  pendingPolygonPoints: List<NormalizedPoint>,
  beforeAfterRaw: Boolean,
  sampledColorArgb: Int,
  eyedropperSourceOnly: Boolean,
  palettes: List<NamedPalette>,
  chromaticRecipes: List<SavedChromaticRecipe>,
  sorceryPresets: List<SavedSorceryPreset>,
  brandKits: List<BrandKit>,
  effectStacks: List<LayerEffectStack>,
  canUndo: Boolean,
  canRedo: Boolean,
  isBusy: Boolean,
  bitmapGeneration: Int,
  resolvePreviewBitmap: (String) -> Bitmap?,
  resolveTypeface: (String?) -> Typeface?,
  defaultDisplayTypeface: Typeface?,
  onBackToArchive: () -> Unit,
  onOpenCommandDrawer: () -> Unit,
  onRenameDocument: (String) -> Unit,
  onAddTextLayer: () -> Unit,
  onAddShapeLayer: (ShapeKind) -> Unit,
  onImportPhotoUri: (Uri) -> Unit,
  onReplaceImageUri: (String, Uri) -> Unit,
  onOpenFontFoundry: () -> Unit,
  onOpenMultiplication: () -> Unit,
  onOpenProscenium: () -> Unit = {},
  onOpenAutoDissection: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onSetActiveTool: (WorkstationTool) -> Unit,
  onSetTransformSubTab: (TransformSubTab) -> Unit,
  onSetInteractionMode: (StageInteractionMode) -> Unit,
  onToggleEyedropper: () -> Unit,
  onToggleEyedropperSourceMode: () -> Unit,
  onSetSampledColor: (Int) -> Unit,
  onEyedropperColorSampled: (Int) -> Unit,
  onUpdateMaskBrush: (MaskBrushSettings) -> Unit,
  onCommitMaskBrushStroke: (MaskOp.BrushStroke) -> Unit,
  onAddMaskPolygonVertex: (NormalizedPoint) -> Unit,
  onCommitPolygonMask: (Boolean, Float) -> Unit,
  onClearPendingPolygon: () -> Unit,
  onInvertMask: () -> Unit,
  onUndoLastMaskOp: () -> Unit,
  onClearMask: () -> Unit,
  onToggleBeforeAfter: () -> Unit,
  onUpdateViewport: ((ViewportState) -> ViewportState) -> Unit,
  onSetZoom: (Float) -> Unit,
  onToggleHandMode: () -> Unit,
  onResetViewportFit: () -> Unit,
  onToggleFocusMode: () -> Unit,
  onSelectAtPoint: (Float, Float) -> Boolean,
  onSelectLayer: (String) -> Unit,
  onToggleMultiSelect: (String) -> Unit,
  onGroupSelected: (String) -> Unit,
  onUngroupSelected: () -> Unit,
  onAlignDistribute: (AlignMode) -> Unit,
  onCollectiveTransform: (Float, Float, Float, Float) -> Unit,
  onBeginGesture: () -> Unit,
  onMoveLayerBy: (Float, Float) -> Unit,
  onResizeCornerBy: (Float, Float) -> Unit,
  onCropEdgeBy: (CropEdge, Float, Float) -> Unit,
  onCommitGesture: (String) -> Unit,
  onUpdateLayerNumeric: (String, (LayerItem) -> LayerItem) -> Unit,
  onUpdateTextLayer: (String, (TextLayer) -> TextLayer) -> Unit,
  onUpdateImageLayer: (String, (ImageLayer) -> ImageLayer) -> Unit,
  onUpdateCrop: (CropInsets) -> Unit,
  onToggleSnapToCanvas: () -> Unit,
  onFitLayer: (Boolean) -> Unit,
  onCenterLayer: () -> Unit,
  onApplyInkToSelection: (Int) -> Unit,
  onApplyGradientToSelection: (PaletteGradientSpec) -> Unit,
  onSavePalette: (String, List<Int>) -> Unit,
  onSavePaletteFull: (String, List<Int>, String, List<String>, Set<Int>, PaletteGradientSpec) -> Unit,
  onTogglePaletteSwatchLock: (NamedPalette, Int) -> Unit,
  onReorderPalette: (String, Int) -> Unit,
  onUpdatePaletteMeta: (NamedPalette, String, String, List<String>) -> Unit,
  onDuplicatePalette: (NamedPalette) -> Unit,
  onDeletePalette: (String) -> Unit,
  onApplyPaletteSelective: (NamedPalette, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
  onImportPalettesPayload: (String) -> Unit,
  onImportPalettesFromUri: (Uri) -> Unit,
  onExportPalettesToUri: (Uri) -> Unit,
  onSaveChromaticRecipe: (String, ChromaticAuthorityState) -> Unit,
  onSaveSorceryPreset: (String, TypographicSorceryState) -> Unit,
  onApplyBrandKit: (BrandKit) -> Unit,
  onSaveBrandKit: (String, String?, String, List<Int>) -> Unit,
  onToggleTileSettings: (String, MaterialTileSettings) -> Unit,
  onSaveEffectStack: (String) -> Unit,
  onApplyEffectStack: (LayerEffectStack) -> Unit,
  onMoveLayerOrder: (String, Int) -> Unit,
  onToggleVisibility: (String) -> Unit,
  onToggleLock: (String) -> Unit,
  onDuplicateLayer: (String) -> Unit,
  onRenameLayer: (String, String) -> Unit,
  onDeleteLayer: (String) -> Unit,
  onExportPngToUri: (Uri, Boolean) -> Unit,
  onExportJpgToUri: (Uri, Int, Int) -> Unit,
  onExportProjectJsonToUri: (Uri) -> Unit,
  onToggleNeutralLightLock: () -> Unit = {},
  onSetNeutralLightHold: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler {
    if (viewport.focusMode) {
      onToggleFocusMode()
    } else if (interactionMode != StageInteractionMode.STANDARD) {
      onSetInteractionMode(StageInteractionMode.STANDARD)
    } else {
      onBackToArchive()
    }
  }

  val personalization = LocalPersonalization.current
  val activeWardrobe = LocalActiveWardrobe.current
  val activeWorkspace = LocalActiveWorkspace.current
  val neutralLightActive = LocalNeutralLightActive.current
  val roleStyles = LocalVestiaryTypography.current
  val chamberOverride = LocalActiveChamberOverride.current
  val bitmapResolver = LocalVestiaryAssetBitmap.current
  val wc = activeWardrobe.colors
  val chamberCrestBmp = remember(chamberOverride?.emblemAssetSha256) {
    chamberOverride?.emblemAssetSha256?.let { bitmapResolver(it) }
  }
  var showRenameDialog by remember { mutableStateOf(false) }
  var renameDraft by remember { mutableStateOf(doc.title) }
  var pendingExportTransparency by remember { mutableStateOf(doc.isTransparent) }
  var pendingJpgQuality by remember { mutableIntStateOf(92) }
  var pendingJpgMatte by remember { mutableIntStateOf(0xFF100D14.toInt()) }
  var pendingReplaceLayerId by remember { mutableStateOf<String?>(null) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onImportPhotoUri(uri)
    }

  val replacePhotoLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val target = pendingReplaceLayerId
      pendingReplaceLayerId = null
      if (uri != null && target != null) onReplaceImageUri(target, uri)
    }

  val exportPngLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
      if (uri != null) onExportPngToUri(uri, pendingExportTransparency)
    }

  val exportJpgLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
      if (uri != null) onExportJpgToUri(uri, pendingJpgQuality, pendingJpgMatte)
    }

  val exportJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) onExportProjectJsonToUri(uri)
    }

  val exportPalettesJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) onExportPalettesToUri(uri)
    }

  val importPalettesFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportPalettesFromUri(uri)
    }

  val isCropMode = activeTool == WorkstationTool.TRANSFORM && transformSubTab == TransformSubTab.CROP

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color(wc.background))
        .statusBarsPadding()
        .navigationBarsPadding(),
  ) {
    VestiarySurfaceOverlay(slot = SurfaceTextureSlot.BACKDROP, modifier = Modifier.fillMaxSize())
    val isWideLayout = CanvasLayoutPolicy.usesSideInspector(maxWidth.value, maxHeight.value)
    val preferredBayHeight =
      when (personalization.density) {
        UiDensityMode.COMPACT -> 196.dp
        UiDensityMode.SPACIOUS -> 252.dp
        UiDensityMode.ADAPTIVE -> 224.dp
      }

    val bayHeight = CanvasLayoutPolicy.dockHeight(maxHeight.value, preferredBayHeight.value).dp
    val inspectorWidth = CanvasLayoutPolicy.inspectorWidth(maxWidth.value).dp

    Column(modifier = Modifier.fillMaxSize()) {
      if (!viewport.focusMode) {
        Box(modifier = Modifier.fillMaxWidth().background(Color(wc.background))) {
          VestiarySurfaceOverlay(slot = SurfaceTextureSlot.HEADER, modifier = Modifier.matchParentSize())
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ArmedGlyphButton(
              glyph = ArmedGlyph.BACK,
              contentDescription = stringResource(R.string.a11y_back),
              onClick = onBackToArchive,
              testTag = "workstation_back_button",
            )
            if (chamberCrestBmp != null) {
              Image(
                bitmap = chamberCrestBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(22.dp).padding(end = 4.dp),
              )
            }
            val titlePrefix = chamberOverride?.displayTitle?.takeIf { it.isNotBlank() }?.let { "$it · " } ?: ""
            val openManual = LocalOpenFieldManual.current
            Text(
              text = roleStyles.format(TypographyRole.CHAMBER_TITLE, "$titlePrefix${doc.title}"),
              fontFamily = roleStyles.family(TypographyRole.CHAMBER_TITLE),
              fontSize = 14.sp,
              color = Color(wc.textPrimary),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier =
                Modifier
                  .weight(1f)
                  .defaultMinSize(minHeight = 48.dp)
                  .clickable {
                    renameDraft = doc.title
                    showRenameDialog = true
                  }
                  .padding(horizontal = 6.dp, vertical = 14.dp)
                  .testTag("workstation_title"),
            )
            Row(
              modifier = Modifier.weight(1.35f, fill = false).horizontalScroll(rememberScrollState()),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ArmedGlyphButton(
                glyph = ArmedGlyph.TEXT,
                contentDescription = stringResource(R.string.action_add_text_layer),
                onClick = onAddTextLayer,
                testTag = "top_add_text_button",
              )
              ArmedGlyphButton(
                glyph = ArmedGlyph.PHOTO,
                contentDescription = stringResource(R.string.action_import_photo),
                onClick = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                testTag = "top_add_photo_button",
              )
              ArmedGlyphButton(
                glyph = ArmedGlyph.SHAPE,
                contentDescription = "Add Shape Layer",
                onClick = { onAddShapeLayer(ShapeKind.RECTANGLE) },
                testTag = "top_add_shape_button",
              )
              ArmedGlyphButton(
                glyph = ArmedGlyph.UNDO,
                contentDescription = stringResource(R.string.action_undo),
                enabled = canUndo,
                onClick = onUndo,
                testTag = "top_undo_button",
              )
              ArmedGlyphButton(
                glyph = ArmedGlyph.REDO,
                contentDescription = stringResource(R.string.action_redo),
                enabled = canRedo,
                onClick = onRedo,
                testTag = "top_redo_button",
              )
              ArmedGlyphButton(
                glyph = ArmedGlyph.EXPORT,
                contentDescription = stringResource(R.string.tool_export),
                selected = activeTool == WorkstationTool.EXPORT,
                onClick = { onSetActiveTool(WorkstationTool.EXPORT) },
                testTag = "top_export_button",
              )
            }
            IconButton(
              onClick = {
                val topic = when (activeTool) {
                  WorkstationTool.TRANSFORM -> "transform"
                  WorkstationTool.TYPE -> "type"
                  WorkstationTool.BLEND -> "blend"
                  WorkstationTool.COLOR -> "color"
                  WorkstationTool.CHROMATIC -> "chromatic"
                  WorkstationTool.DARKROOM -> "darkroom"
                  WorkstationTool.DISSECTION -> "dissection"
                  WorkstationTool.EXPORT -> "export"
                  else -> "workstation"
                }
                openManual(topic)
              },
              modifier = Modifier.testTag("workstation_help_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = "Open Field Manual help",
                tint = Color(wc.accentSecondary),
                modifier = Modifier.size(20.dp),
              )
            }
            ArmedGlyphButton(
              glyph = ArmedGlyph.MENU,
              contentDescription = stringResource(R.string.a11y_command_drawer),
              onClick = onOpenCommandDrawer,
              testTag = "workstation_menu_button",
            )
          }
        }
        HorizontalDivider(color = Color(wc.line))
      }

      if (isBusy) {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().height(2.dp),
          color = Color(wc.active),
          trackColor = Color(wc.panel),
        )
      }

      @Composable
      fun RenderBay() {
        DockedToolContent(
          doc = doc,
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
          isBusy = isBusy,
          resolvePreviewBitmap = resolvePreviewBitmap,
          resolveTypeface = resolveTypeface,
          defaultDisplayTypeface = defaultDisplayTypeface,
          onSelectSubTab = onSetTransformSubTab,
          onUpdateLayer = onUpdateLayerNumeric,
          onUpdateCrop = onUpdateCrop,
          onToggleSnapToCanvas = onToggleSnapToCanvas,
          onFitLayer = onFitLayer,
          onCenterLayer = onCenterLayer,
          onAddTextLayer = onAddTextLayer,
          onOpenFontFoundry = onOpenFontFoundry,
          onUpdateTextLayer = onUpdateTextLayer,
          onSaveSorceryPreset = onSaveSorceryPreset,
          onSetInteractionMode = onSetInteractionMode,
          onToggleEyedropper = onToggleEyedropper,
          onToggleEyedropperSourceMode = onToggleEyedropperSourceMode,
          onSetSampledColor = onSetSampledColor,
          onApplyInkToSelection = onApplyInkToSelection,
          onApplyGradientToSelection = onApplyGradientToSelection,
          onSavePalette = onSavePalette,
          onSavePaletteFull = onSavePaletteFull,
          onTogglePaletteSwatchLock = onTogglePaletteSwatchLock,
          onReorderPalette = onReorderPalette,
          onUpdatePaletteMeta = onUpdatePaletteMeta,
          onDuplicatePalette = onDuplicatePalette,
          onDeletePalette = onDeletePalette,
          onApplyPaletteSelective = onApplyPaletteSelective,
          onImportPalettesPayload = onImportPalettesPayload,
          onTriggerExportPalettesFile = { exportPalettesJsonLauncher.launch("callilathe-palettes.json") },
          onTriggerImportPalettesFile = { importPalettesFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
          onSaveChromaticRecipe = onSaveChromaticRecipe,
          onApplyBrandKit = onApplyBrandKit,
          onSaveBrandKit = onSaveBrandKit,
          onUpdateImageLayer = onUpdateImageLayer,
          onToggleBeforeAfter = onToggleBeforeAfter,
          onUpdateMaskBrush = onUpdateMaskBrush,
          onCommitPolygonMask = onCommitPolygonMask,
          onClearPendingPolygon = onClearPendingPolygon,
          onInvertMask = onInvertMask,
          onUndoLastMaskOp = onUndoLastMaskOp,
          onClearMask = onClearMask,
          onSetZoom = onSetZoom,
          onOpenAutoDissection = onOpenAutoDissection,
          onSelectLayer = onSelectLayer,
          onToggleMultiSelect = onToggleMultiSelect,
          onGroupSelected = onGroupSelected,
          onUngroupSelected = onUngroupSelected,
          onAlignDistribute = onAlignDistribute,
          onCollectiveTransform = onCollectiveTransform,
          onAddShapeLayer = onAddShapeLayer,
          onReplaceImageLayer = { lid ->
            pendingReplaceLayerId = lid
            replacePhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          onToggleTileSettings = onToggleTileSettings,
          onSaveEffectStack = onSaveEffectStack,
          onApplyEffectStack = onApplyEffectStack,
          onMoveLayerOrder = onMoveLayerOrder,
          onToggleVisibility = onToggleVisibility,
          onToggleLock = onToggleLock,
          onDuplicateLayer = onDuplicateLayer,
          onRenameLayer = onRenameLayer,
          onDeleteLayer = onDeleteLayer,
          onTriggerExportPng = { cleanName, transparent ->
            pendingExportTransparency = transparent
            exportPngLauncher.launch(cleanName)
          },
          onTriggerExportJpg = { cleanName, quality, matte ->
            pendingJpgQuality = quality
            pendingJpgMatte = matte
            exportJpgLauncher.launch(cleanName)
          },
          onTriggerExportProjectJson = { cleanName -> exportJsonLauncher.launch(cleanName) },
          onOpenMultiplication = onOpenMultiplication,
          onOpenProscenium = onOpenProscenium,
        )
      }

      if (isWideLayout) {
        val inspectorOnStart = activeWorkspace.inspectorPosition == com.example.domain.model.InspectorPosition.SIDE_START ||
          (activeWorkspace.handedness == com.example.domain.model.WorkspaceHandedness.LEFT && activeWorkspace.inspectorPosition == com.example.domain.model.InspectorPosition.BOTTOM)
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
          @Composable
          fun WideInspector() {
            if (!viewport.focusMode) {
              Column(
                modifier =
                  Modifier
                    .width(inspectorWidth)
                    .fillMaxHeight()
                    .background(Color(wc.panel))
                    .border(1.dp, Color(wc.line)),
              ) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                  VestiarySurfaceOverlay(slot = SurfaceTextureSlot.PANEL, modifier = Modifier.matchParentSize())
                  RenderBay()
                }
                HorizontalDivider(color = Color(wc.line))
                WorkstationToolRail(
                  activeTool = activeTool,
                  showLabels = personalization.showOptionalGlyphLabels,
                  toolbarOrder = activeWorkspace.toolbarOrder,
                  pinnedTools = activeWorkspace.pinnedTools,
                  onSelectTool = onSetActiveTool,
                )
              }
            }
          }
          if (inspectorOnStart) WideInspector()
          Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            WorkstationStage(
              doc = doc,
              viewport = viewport,
              isCropMode = isCropMode,
              interactionMode = interactionMode,
              maskBrush = maskBrush,
              pendingPolygonPoints = pendingPolygonPoints,
              beforeAfterRaw = beforeAfterRaw,
              eyedropperSourceOnly = eyedropperSourceOnly,
              bitmapGeneration = bitmapGeneration,
              resolvePreviewBitmap = resolvePreviewBitmap,
              resolveTypeface = resolveTypeface,
              defaultDisplayTypeface = defaultDisplayTypeface,
              onViewportChange = onUpdateViewport,
              onSelectAtPoint = onSelectAtPoint,
              onBeginGesture = onBeginGesture,
              onMoveLayerBy = onMoveLayerBy,
              onResizeCornerBy = onResizeCornerBy,
              onCropEdgeBy = onCropEdgeBy,
              onCommitGesture = onCommitGesture,
              onEyedropperColorSampled = onEyedropperColorSampled,
              onCommitMaskBrushStroke = onCommitMaskBrushStroke,
              onAddMaskPolygonVertex = onAddMaskPolygonVertex,
              modifier = Modifier.weight(1f).fillMaxWidth().testTag("workstation_canvas_stage"),
            )
            StageViewportBar(
              viewport = viewport,
              neutralLightActive = neutralLightActive,
              onToggleNeutralLight = onToggleNeutralLightLock,
              onSetNeutralLightHold = onSetNeutralLightHold,
              onToggleHand = onToggleHandMode,
              onResetFit = onResetViewportFit,
              onToggleFocus = onToggleFocusMode,
            )
          }
          if (!inspectorOnStart) WideInspector()
        }
      } else {
        WorkstationStage(
          doc = doc,
          viewport = viewport,
          isCropMode = isCropMode,
          interactionMode = interactionMode,
          maskBrush = maskBrush,
          pendingPolygonPoints = pendingPolygonPoints,
          beforeAfterRaw = beforeAfterRaw,
          eyedropperSourceOnly = eyedropperSourceOnly,
          bitmapGeneration = bitmapGeneration,
          resolvePreviewBitmap = resolvePreviewBitmap,
          resolveTypeface = resolveTypeface,
          defaultDisplayTypeface = defaultDisplayTypeface,
          onViewportChange = onUpdateViewport,
          onSelectAtPoint = onSelectAtPoint,
          onBeginGesture = onBeginGesture,
          onMoveLayerBy = onMoveLayerBy,
          onResizeCornerBy = onResizeCornerBy,
          onCropEdgeBy = onCropEdgeBy,
          onCommitGesture = onCommitGesture,
          onEyedropperColorSampled = onEyedropperColorSampled,
          onCommitMaskBrushStroke = onCommitMaskBrushStroke,
          onAddMaskPolygonVertex = onAddMaskPolygonVertex,
          modifier = Modifier.weight(1f).fillMaxWidth().testTag("workstation_canvas_stage"),
        )
        StageViewportBar(
          viewport = viewport,
          neutralLightActive = neutralLightActive,
          onToggleNeutralLight = onToggleNeutralLightLock,
          onSetNeutralLightHold = onSetNeutralLightHold,
          onToggleHand = onToggleHandMode,
          onResetFit = onResetViewportFit,
          onToggleFocus = onToggleFocusMode,
        )
        if (!viewport.focusMode) {
          HorizontalDivider(color = androidx.compose.ui.graphics.Color(activeWardrobe.colors.line))
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(bayHeight)
                .testTag("workstation_control_bay")
                .background(Color(wc.panel)),
          ) {
            VestiarySurfaceOverlay(slot = SurfaceTextureSlot.PANEL, modifier = Modifier.matchParentSize())
            RenderBay()
          }
          HorizontalDivider(color = androidx.compose.ui.graphics.Color(activeWardrobe.colors.line))
          WorkstationToolRail(
            activeTool = activeTool,
            showLabels = personalization.showOptionalGlyphLabels,
            toolbarOrder = activeWorkspace.toolbarOrder,
            pinnedTools = activeWorkspace.pinnedTools,
            onSelectTool = onSetActiveTool,
          )
        }
      }
    }
  }

  if (showRenameDialog) {
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      containerColor = Color(wc.panel),
      title = {
        Text(
          stringResource(R.string.dialog_rename_project),
          fontFamily = roleStyles.family(TypographyRole.HEADING),
          color = Color(wc.textPrimary),
        )
      },
      text = { OutlinedTextField(value = renameDraft, onValueChange = { renameDraft = it }, singleLine = true) },
      confirmButton = {
        TextButton(onClick = { onRenameDocument(renameDraft); showRenameDialog = false }) {
          Text(
            stringResource(R.string.action_save),
            fontFamily = roleStyles.family(TypographyRole.BUTTON),
            color = Color(wc.active),
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showRenameDialog = false }) {
          Text(
            stringResource(R.string.action_cancel),
            fontFamily = roleStyles.family(TypographyRole.BUTTON),
            color = Color(wc.textSecondary),
          )
        }
      },
    )
  }
}

@Composable
private fun StageViewportBar(
  viewport: ViewportState,
  neutralLightActive: Boolean,
  onToggleNeutralLight: () -> Unit,
  onSetNeutralLightHold: (Boolean) -> Unit,
  onToggleHand: () -> Unit,
  onResetFit: () -> Unit,
  onToggleFocus: () -> Unit,
) {
  val c = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val numFont = type.family(TypographyRole.NUMERICAL)
  val btnFont = type.family(TypographyRole.BUTTON)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(Color(c.stage))
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ArmedGlyphButton(
      glyph = ArmedGlyph.HAND,
      contentDescription = stringResource(R.string.a11y_hand_mode),
      selected = viewport.handMode,
      onClick = onToggleHand,
      testTag = "stage_hand_button",
    )
    Text(
      text = "${(viewport.zoomMultiplier * 100f).roundToInt()}%",
      fontFamily = numFont,
      fontSize = 12.sp,
      color = Color(c.textPrimary),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Surface(
      shape = RoundedCornerShape(3.dp),
      color = if (neutralLightActive) Color(c.active).copy(alpha = 0.25f) else Color(c.panel),
      border = BorderStroke(1.dp, if (neutralLightActive) Color(c.active) else Color(c.line)),
      modifier = Modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .semantics {
          role = Role.Button
          contentDescription = "Neutral Light proofing: tap to lock, press and hold for momentary view"
        }
        .pointerInput(Unit) {
          detectTapGestures(
            onPress = {
              onSetNeutralLightHold(true)
              try {
                tryAwaitRelease()
              } finally {
                onSetNeutralLightHold(false)
              }
            },
            onLongPress = {
              // Hold engaged via onPress; suppress toggle on release
            },
            onTap = { onToggleNeutralLight() },
          )
        }
        .testTag("stage_neutral_light_button"),
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
        Text(
          text = type.format(TypographyRole.BUTTON, if (neutralLightActive) "LIGHT●" else "LIGHT"),
          fontFamily = btnFont,
          fontSize = 10.sp,
          color = Color(c.textPrimary),
        )
      }
    }
    Surface(
      onClick = onResetFit,
      shape = RoundedCornerShape(3.dp),
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("stage_fit_button"),
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(type.format(TypographyRole.BUTTON, "FIT"), fontFamily = btnFont, fontSize = 11.sp, color = Color(c.textPrimary))
      }
    }
    ArmedGlyphButton(
      glyph = ArmedGlyph.ZOOM,
      contentDescription = stringResource(R.string.a11y_focus_mode),
      selected = viewport.focusMode,
      onClick = onToggleFocus,
      testTag = "stage_focus_button",
    )
  }
}

@Composable
private fun WorkstationToolRail(
  activeTool: WorkstationTool,
  showLabels: Boolean,
  toolbarOrder: List<String> = emptyList(),
  pinnedTools: List<String> = emptyList(),
  onSelectTool: (WorkstationTool) -> Unit,
) {
  val c = LocalActiveWardrobe.current.colors
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(androidx.compose.ui.graphics.Color(c.background))
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 6.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val base =
      listOf(
        Triple(WorkstationTool.TRANSFORM, ArmedGlyph.TRANSFORM, "TRANSFORM"),
        Triple(WorkstationTool.TYPE, ArmedGlyph.TEXT, "TYPE"),
        Triple(WorkstationTool.BLEND, ArmedGlyph.BLEND, "BLEND"),
        Triple(WorkstationTool.COLOR, ArmedGlyph.COLOR, "COLOR"),
        Triple(WorkstationTool.CHROMATIC, ArmedGlyph.EYEDROPPER, "ISOLATE"),
        Triple(WorkstationTool.DARKROOM, ArmedGlyph.ADJUST, "DARKROOM"),
        Triple(WorkstationTool.DISSECTION, ArmedGlyph.MASK, "DISSECT"),
        Triple(WorkstationTool.LAYERS, ArmedGlyph.LAYERS, "LAYERS"),
        Triple(WorkstationTool.EXPORT, ArmedGlyph.EXPORT, "EXPORT"),
      )
    val orderMap = toolbarOrder.withIndex().associate { (i, name) -> name to i }
    val entries = base.sortedWith(
      compareBy<Triple<WorkstationTool, ArmedGlyph, String>> { if (it.first.name in pinnedTools) 0 else 1 }
        .thenBy { orderMap[it.first.name] ?: 99 },
    )
    entries.forEach { (tool, glyph, label) ->
      val isPinned = tool.name in pinnedTools
      ArmedGlyphButton(
        glyph = glyph,
        label = if (showLabels) (if (isPinned) "★$label" else label) else null,
        contentDescription = if (isPinned) "$label (Pinned)" else label,
        selected = activeTool == tool,
        onClick = { onSelectTool(tool) },
        testTag = "rail_tool_${tool.name.lowercase()}",
      )
    }
  }
}

@Composable
private fun DockedToolContent(
  doc: CompositionDocument,
  activeTool: WorkstationTool,
  transformSubTab: TransformSubTab,
  interactionMode: StageInteractionMode,
  maskBrush: MaskBrushSettings,
  pendingPolygonPoints: List<NormalizedPoint>,
  beforeAfterRaw: Boolean,
  sampledColorArgb: Int,
  eyedropperSourceOnly: Boolean,
  palettes: List<NamedPalette>,
  chromaticRecipes: List<SavedChromaticRecipe>,
  sorceryPresets: List<SavedSorceryPreset>,
  brandKits: List<BrandKit>,
  effectStacks: List<LayerEffectStack>,
  isBusy: Boolean,
  resolvePreviewBitmap: (String) -> Bitmap?,
  resolveTypeface: (String?) -> Typeface?,
  defaultDisplayTypeface: Typeface?,
  onSelectSubTab: (TransformSubTab) -> Unit,
  onUpdateLayer: (String, (LayerItem) -> LayerItem) -> Unit,
  onUpdateCrop: (CropInsets) -> Unit,
  onToggleSnapToCanvas: () -> Unit,
  onFitLayer: (Boolean) -> Unit,
  onCenterLayer: () -> Unit,
  onAddTextLayer: () -> Unit,
  onOpenFontFoundry: () -> Unit,
  onUpdateTextLayer: (String, (TextLayer) -> TextLayer) -> Unit,
  onSaveSorceryPreset: (String, TypographicSorceryState) -> Unit,
  onSetInteractionMode: (StageInteractionMode) -> Unit,
  onToggleEyedropper: () -> Unit,
  onToggleEyedropperSourceMode: () -> Unit,
  onSetSampledColor: (Int) -> Unit,
  onApplyInkToSelection: (Int) -> Unit,
  onApplyGradientToSelection: (PaletteGradientSpec) -> Unit,
  onSavePalette: (String, List<Int>) -> Unit,
  onSavePaletteFull: (String, List<Int>, String, List<String>, Set<Int>, PaletteGradientSpec) -> Unit,
  onTogglePaletteSwatchLock: (NamedPalette, Int) -> Unit,
  onReorderPalette: (String, Int) -> Unit,
  onUpdatePaletteMeta: (NamedPalette, String, String, List<String>) -> Unit,
  onDuplicatePalette: (NamedPalette) -> Unit,
  onDeletePalette: (String) -> Unit,
  onApplyPaletteSelective: (NamedPalette, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
  onImportPalettesPayload: (String) -> Unit,
  onTriggerExportPalettesFile: () -> Unit,
  onTriggerImportPalettesFile: () -> Unit,
  onSaveChromaticRecipe: (String, ChromaticAuthorityState) -> Unit,
  onApplyBrandKit: (BrandKit) -> Unit,
  onSaveBrandKit: (String, String?, String, List<Int>) -> Unit,
  onUpdateImageLayer: (String, (ImageLayer) -> ImageLayer) -> Unit,
  onToggleBeforeAfter: () -> Unit,
  onUpdateMaskBrush: (MaskBrushSettings) -> Unit,
  onCommitPolygonMask: (Boolean, Float) -> Unit,
  onClearPendingPolygon: () -> Unit,
  onInvertMask: () -> Unit,
  onUndoLastMaskOp: () -> Unit,
  onClearMask: () -> Unit,
  onSetZoom: (Float) -> Unit,
  onOpenAutoDissection: () -> Unit,
  onSelectLayer: (String) -> Unit,
  onToggleMultiSelect: (String) -> Unit,
  onGroupSelected: (String) -> Unit,
  onUngroupSelected: () -> Unit,
  onAlignDistribute: (AlignMode) -> Unit,
  onCollectiveTransform: (Float, Float, Float, Float) -> Unit,
  onAddShapeLayer: (ShapeKind) -> Unit,
  onReplaceImageLayer: (String) -> Unit,
  onToggleTileSettings: (String, MaterialTileSettings) -> Unit,
  onSaveEffectStack: (String) -> Unit,
  onApplyEffectStack: (LayerEffectStack) -> Unit,
  onMoveLayerOrder: (String, Int) -> Unit,
  onToggleVisibility: (String) -> Unit,
  onToggleLock: (String) -> Unit,
  onDuplicateLayer: (String) -> Unit,
  onRenameLayer: (String, String) -> Unit,
  onDeleteLayer: (String) -> Unit,
  onTriggerExportPng: (String, Boolean) -> Unit,
  onTriggerExportJpg: (String, Int, Int) -> Unit,
  onTriggerExportProjectJson: (String) -> Unit,
  onOpenMultiplication: () -> Unit,
  onOpenProscenium: () -> Unit = {},
) {
  when (activeTool) {
    WorkstationTool.TRANSFORM ->
      TransformControlBay(
        doc = doc,
        subTab = transformSubTab,
        onSelectSubTab = onSelectSubTab,
        onUpdateLayer = onUpdateLayer,
        onUpdateCrop = onUpdateCrop,
        onToggleSnapToCanvas = onToggleSnapToCanvas,
        onFitLayer = onFitLayer,
        onCenterLayer = onCenterLayer,
      )
    WorkstationTool.TYPE ->
      TypeControlBay(
        doc = doc,
        palettes = palettes,
        sorceryPresets = sorceryPresets,
        resolveTypeface = resolveTypeface,
        defaultDisplayTypeface = defaultDisplayTypeface,
        onAddTextLayer = onAddTextLayer,
        onOpenFontFoundry = onOpenFontFoundry,
        onUpdateTextLayer = onUpdateTextLayer,
        onSaveSorceryPreset = onSaveSorceryPreset,
      )
    WorkstationTool.BLEND ->
      BlendEffectsControlBay(
        doc = doc,
        palettes = palettes,
        onUpdateLayer = onUpdateLayer,
      )
    WorkstationTool.COLOR ->
      ColorLabControlBay(
        doc = doc,
        palettes = palettes,
        recipes = chromaticRecipes,
        brandKits = brandKits,
        sampledColorArgb = sampledColorArgb,
        eyedropperActive = interactionMode == StageInteractionMode.EYEDROPPER,
        eyedropperSourceOnly = eyedropperSourceOnly,
        resolvePreviewBitmap = resolvePreviewBitmap,
        onToggleEyedropper = onToggleEyedropper,
        onToggleEyedropperSourceMode = onToggleEyedropperSourceMode,
        onSetSampledColor = onSetSampledColor,
        onApplyInkToSelection = onApplyInkToSelection,
        onApplyGradientToSelection = onApplyGradientToSelection,
        onSavePalette = onSavePalette,
        onSavePaletteFull = onSavePaletteFull,
        onTogglePaletteSwatchLock = onTogglePaletteSwatchLock,
        onReorderPalette = onReorderPalette,
        onUpdatePaletteMeta = onUpdatePaletteMeta,
        onDuplicatePalette = onDuplicatePalette,
        onDeletePalette = onDeletePalette,
        onApplyPaletteSelective = onApplyPaletteSelective,
        onImportPalettesPayload = onImportPalettesPayload,
        onTriggerExportPalettesFile = onTriggerExportPalettesFile,
        onTriggerImportPalettesFile = onTriggerImportPalettesFile,
        onSaveRecipe = onSaveChromaticRecipe,
        onApplyBrandKit = onApplyBrandKit,
        onSaveBrandKit = onSaveBrandKit,
        onUpdateImageLayer = onUpdateImageLayer,
      )
    WorkstationTool.CHROMATIC ->
      ChromaticIsolationControlBay(
        doc = doc,
        palettes = palettes,
        eyedropperActive = interactionMode == StageInteractionMode.EYEDROPPER,
        sampledColorArgb = sampledColorArgb,
        onToggleEyedropper = onToggleEyedropper,
        onUpdateImageLayer = onUpdateImageLayer,
      )
    WorkstationTool.DARKROOM ->
      DarkroomControlBay(
        doc = doc,
        palettes = palettes,
        beforeAfterRaw = beforeAfterRaw,
        resolvePreviewBitmap = resolvePreviewBitmap,
        onToggleBeforeAfter = onToggleBeforeAfter,
        onUpdateImageLayer = onUpdateImageLayer,
      )
    WorkstationTool.DISSECTION ->
      DissectionControlBay(
        doc = doc,
        palettes = palettes,
        interactionMode = interactionMode,
        maskBrush = maskBrush,
        pendingPolygonPoints = pendingPolygonPoints,
        onSetInteractionMode = onSetInteractionMode,
        onUpdateMaskBrush = onUpdateMaskBrush,
        onCommitPolygonMask = onCommitPolygonMask,
        onClearPendingPolygon = onClearPendingPolygon,
        onInvertMask = onInvertMask,
        onUndoLastMaskOp = onUndoLastMaskOp,
        onClearMask = onClearMask,
        onSetZoom = onSetZoom,
        onOpenAutoDissection = onOpenAutoDissection,
        onUpdateImageLayer = onUpdateImageLayer,
      )
    WorkstationTool.LAYERS ->
      LayersControlBay(
        doc = doc,
        effectStacks = effectStacks,
        resolvePreviewBitmap = resolvePreviewBitmap,
        onSelectLayer = onSelectLayer,
        onToggleMultiSelect = onToggleMultiSelect,
        onGroupSelected = onGroupSelected,
        onUngroupSelected = onUngroupSelected,
        onAlignDistribute = onAlignDistribute,
        onCollectiveTransform = onCollectiveTransform,
        onAddShapeLayer = onAddShapeLayer,
        onReplaceImageLayer = onReplaceImageLayer,
        onToggleTileSettings = onToggleTileSettings,
        onSaveEffectStack = onSaveEffectStack,
        onApplyEffectStack = onApplyEffectStack,
        onMoveLayer = onMoveLayerOrder,
        onToggleVisibility = onToggleVisibility,
        onToggleLock = onToggleLock,
        onDuplicateLayer = onDuplicateLayer,
        onRenameLayer = onRenameLayer,
        onDeleteLayer = onDeleteLayer,
      )
    WorkstationTool.EXPORT ->
      ExportControlBay(
        doc = doc,
        isBusy = isBusy,
        onTriggerExportPng = onTriggerExportPng,
        onTriggerExportJpg = onTriggerExportJpg,
        onTriggerExportProjectJson = onTriggerExportProjectJson,
        onOpenMultiplication = onOpenMultiplication,
        onOpenProscenium = onOpenProscenium,
      )
  }
}
