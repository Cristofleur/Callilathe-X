package com.example.ui.screens.darkroom

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.dsp.DarkroomEngine
import com.example.domain.dsp.DarkroomSupremeEngine
import com.example.domain.dsp.HistogramData
import com.example.domain.model.BackgroundProofMode
import com.example.domain.model.ChamberKey
import com.example.domain.model.ClippingDisplayMode
import com.example.domain.model.DarkroomDevelopRecipe
import com.example.domain.model.DarkroomPerfMetrics
import com.example.domain.model.DarkroomSession
import com.example.domain.model.DarkroomSupremeCodec
import com.example.domain.model.NegativeAsset
import com.example.domain.model.NegativeFlag
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.PhotoFinishPreset
import com.example.domain.model.SkepticalInspectionState
import com.example.domain.model.SyncPropertyMask
import com.example.domain.model.TypographyRole
import com.example.ui.components.CanvasLayoutPolicy
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class DarkroomSupremeTab(val label: String) {
  NEGATIVE("NEGATIVE"),
  LIGHT("LIGHT"),
  COLOR("COLOR"),
  DISSECT("DISSECT"),
  ANATOMIST("ANATOMIST"),
  OPTICS("OPTICS"),
  CONTACT("CONTACT"),
}

@Composable
fun DarkroomSupremeScreen(
  session: DarkroomSession,
  isBusy: Boolean,
  loadOriginalBitmap: (NegativeAsset, Int) -> Bitmap?,
  onIngestUris: (List<Uri>) -> Unit,
  onSelectNegative: (String) -> Unit,
  onSetCompareNegative: (String?) -> Unit,
  onSetRatingAndFlag: (String, Int, NegativeFlag) -> Unit,
  onSetReference: (String) -> Unit,
  onUpdateRecipe: (String, (DarkroomDevelopRecipe) -> DarkroomDevelopRecipe) -> Unit,
  onCommitRevision: (String) -> Unit,
  onRestoreRevision: (String) -> Unit,
  onSaveFinish: (String, String) -> Unit,
  onApplyFinish: (PhotoFinishPreset) -> Unit,
  onDuplicateFinish: (PhotoFinishPreset) -> Unit,
  onDeleteFinish: (String) -> Unit,
  onImportFinishJson: (String) -> Unit,
  onImportCubeLut: (String, String) -> Unit,
  onSyncFromReference: (SyncPropertyMask, List<String>) -> Unit,
  onExportBatchZipUri: (Uri, List<String>, Boolean) -> Unit,
  onOpenAutoDissection: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val context = LocalContext.current

  var activeTab by remember { mutableStateOf(DarkroomSupremeTab.NEGATIVE) }
  var inspection by remember { mutableStateOf(SkepticalInspectionState()) }
  var proofMode by remember { mutableStateOf(BackgroundProofMode.TRANSPARENT_CHECKER) }
  var wbPickingMode by remember { mutableStateOf(false) }
  var zoom by remember { mutableFloatStateOf(1f) }
  var pan by remember { mutableStateOf(Offset.Zero) }
  var showBeforeOriginal by remember { mutableStateOf(false) }

  val selected = session.negatives.firstOrNull { it.id == session.selectedNegativeId }
    ?: session.negatives.firstOrNull()
  val compareTarget = session.negatives.firstOrNull { it.id == session.compareNegativeId }

  var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
  var compareBmp by remember { mutableStateOf<Bitmap?>(null) }
  var histogram by remember { mutableStateOf(HistogramData(IntArray(64), IntArray(64), IntArray(64), IntArray(64), 0f, 0f)) }
  var perfMetrics by remember { mutableStateOf<DarkroomPerfMetrics?>(null) }

  val pickPhotosLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
      if (uris.isNotEmpty()) onIngestUris(uris)
    }
  val pickCubeLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
        val name = uri.lastPathSegment?.substringAfterLast('/')?.take(36) ?: "lut.cube"
        if (raw != null) onImportCubeLut(name, raw)
      }
    }
  val exportZipLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      if (uri != null) {
        val targets = session.negatives.filter { it.flag != NegativeFlag.REJECT }.map { it.id }
          .ifEmpty { session.negatives.map { it.id } }
        onExportBatchZipUri(uri, targets, true)
      }
    }
  val importFinishLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
        if (raw != null) onImportFinishJson(raw)
      }
    }

  LaunchedEffect(selected?.id, selected?.recipe, inspection, showBeforeOriginal) {
    if (selected == null) {
      previewBmp = null
      perfMetrics = null
      return@LaunchedEffect
    }
    withContext(Dispatchers.Default) {
      val src = loadOriginalBitmap(selected, 960) ?: return@withContext
      try {
        if (showBeforeOriginal) {
          previewBmp = src.copy(Bitmap.Config.ARGB_8888, false)
          histogram = DarkroomEngine.computeHistogram(src)
          perfMetrics = null
        } else {
          val out = DarkroomSupremeEngine.renderForPreview(src, selected.recipe, maxLongEdgePx = 960, inspection = inspection)
          previewBmp = out.bitmap
          perfMetrics = out.metrics
          histogram = DarkroomEngine.computeHistogram(out.bitmap)
        }
      } finally {
        if (!src.isRecycled) src.recycle()
      }
    }
  }

  LaunchedEffect(compareTarget?.id, compareTarget?.recipe) {
    if (compareTarget == null) {
      compareBmp = null
      return@LaunchedEffect
    }
    withContext(Dispatchers.Default) {
      val src = loadOriginalBitmap(compareTarget, 480) ?: return@withContext
      try {
        compareBmp = DarkroomSupremeEngine.renderForPreview(src, compareTarget.recipe, maxLongEdgePx = 480).bitmap
      } finally {
        if (!src.isRecycled) src.recycle()
      }
    }
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(wc.background))
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    val previewHeight = CanvasLayoutPolicy.previewHeight(maxHeight.value, 340f).dp
    Column(modifier = Modifier.fillMaxSize()) {
    ChamberHeaderBar(
      chamberKey = ChamberKey.DARKROOM_SUPREME,
      defaultTitle = "DARKROOM SUPREME",
      helpTopicId = "darkroom",
      onBack = onBack,
      backContentDescription = "Return from Darkroom Supreme",
      backTestTag = "darkroom_supreme_back",
      trailingContent = {
        ArmedActionButton(
          label = if (showBeforeOriginal) "GRADED" else "BEFORE",
          selected = showBeforeOriginal,
          accent = showBeforeOriginal,
          onClick = { showBeforeOriginal = !showBeforeOriginal },
          testTag = "darkroom_supreme_before_toggle",
        )
      },
    )

    // Fixed artwork viewport with responsive pinch/zoom/pan + optional linked compare
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(previewHeight)
        .testTag("darkroom_supreme_preview_stage")
        .padding(horizontal = 10.dp)
        .background(if (inspection.neutralBackground) Color(0xFF808080) else Color(0xFF0A080E), RoundedCornerShape(4.dp))
        .border(1.dp, Color(wc.line), RoundedCornerShape(4.dp))
        .clipToBounds()
        .pointerInput(selected?.id, wbPickingMode) {
          detectTapGestures(
            onDoubleTap = {
              zoom = if (zoom > 1.2f) 1f else 2.5f
              pan = Offset.Zero
            },
            onTap = { tap ->
              if (wbPickingMode && selected != null && previewBmp != null) {
                val bmp = previewBmp!!
                val nx = (tap.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                val ny = (tap.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                val px = bmp.getPixel((nx * (bmp.width - 1)).roundToInt(), (ny * (bmp.height - 1)).roundToInt())
                val (tempShift, tintShift) = DarkroomEngine.estimateWhiteBalanceShift(px)
                onUpdateRecipe("WB sample") { r ->
                  r.copy(grade = r.grade.copy(temperature = tempShift, tint = tintShift))
                }
                wbPickingMode = false
              }
            },
          )
        }
        .pointerInput(Unit) {
          detectTransformGestures { _, panDelta, gestureZoom, _ ->
            zoom = (zoom * gestureZoom).coerceIn(1f, 8f)
            if (zoom > 1.05f) {
              pan += panDelta
            } else {
              pan = Offset.Zero
            }
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      if (selected == null || previewBmp == null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = if (isBusy) "Processing…" else "Ingest local photographs to begin M3 development.",
            fontFamily = type.family(TypographyRole.BODY),
            fontSize = 12.sp,
            color = Color(wc.textSecondary),
          )
          ArmedActionButton(
            label = "INGEST PHOTOS",
            accent = true,
            onClick = { pickPhotosLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            testTag = "darkroom_ingest_empty_btn",
          )
        }
      } else {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
            previewBmp?.let { bmp ->
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Darkroom preview for ${selected.displayName}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                  },
              )
            }
          }
          if (compareTarget != null && compareBmp != null) {
            Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
              Image(
                bitmap = compareBmp!!.asImageBitmap(),
                contentDescription = "Comparison frame ${compareTarget.displayName}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                  },
              )
            }
          }
        }
        // Subtle telemetry badge (preview-only)
        perfMetrics?.let { m ->
          Text(
            text = "${m.widthPx}×${m.heightPx} · ${m.durationMs}ms · ${(m.estimatedPeakBytes / (1024 * 1024)).coerceAtLeast(1)}MB${if (inspection.hasAnyAidActive) " · AID ON" else ""}",
            fontFamily = type.family(TypographyRole.NUMERICAL),
            fontSize = 9.sp,
            color = Color(wc.warning),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(6.dp)
              .background(Color(0xAA0A080E), RoundedCornerShape(2.dp))
              .padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
    }

    // Compact Skeptical Mirror preview-only inspection strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 10.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      ArmedActionButton("MIRROR", selected = inspection.mirrored, onClick = { inspection = inspection.copy(mirrored = !inspection.mirrored) }, testTag = "mirror_aid_btn")
      ArmedActionButton("GRAY", selected = inspection.grayscale, onClick = { inspection = inspection.copy(grayscale = !inspection.grayscale) })
      ArmedActionButton("THUMB", selected = inspection.thumbnailView, onClick = { inspection = inspection.copy(thumbnailView = !inspection.thumbnailView) })
      ArmedActionButton("NEUTRAL", selected = inspection.neutralBackground, onClick = { inspection = inspection.copy(neutralBackground = !inspection.neutralBackground) })
      ArmedActionButton("SIDE LT", selected = inspection.sweepHardSideLight, onClick = { inspection = inspection.copy(sweepHardSideLight = !inspection.sweepHardSideLight) })
      ArmedActionButton(
        "CLIP:${inspection.showClipping.label.uppercase()}",
        selected = inspection.showClipping != ClippingDisplayMode.OFF,
        onClick = {
          val next = ClippingDisplayMode.entries[(inspection.showClipping.ordinal + 1) % ClippingDisplayMode.entries.size]
          inspection = inspection.copy(showClipping = next)
        },
      )
      ArmedActionButton("MASK OVL", selected = inspection.showAffectedRangeOverlay, onClick = { inspection = inspection.copy(showAffectedRangeOverlay = !inspection.showAffectedRangeOverlay) })
    }

    // Primary M3.1–M3.7 tab bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 10.dp, vertical = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      DarkroomSupremeTab.entries.forEach { tab ->
        ArmedActionButton(
          label = tab.label,
          selected = activeTab == tab,
          accent = activeTab == tab,
          onClick = { activeTab = tab },
          testTag = "darkroom_tab_${tab.name.lowercase()}",
        )
      }
    }

    // Active inspector pane
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (activeTab) {
        DarkroomSupremeTab.NEGATIVE -> NegativeTabContent(
          session = session,
          selected = selected,
          compareTarget = compareTarget,
          onIngest = { pickPhotosLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
          onSelect = onSelectNegative,
          onSetCompare = onSetCompareNegative,
          onSetRatingAndFlag = onSetRatingAndFlag,
          onSetReference = onSetReference,
          onRestoreRevision = onRestoreRevision,
        )
        DarkroomSupremeTab.LIGHT -> LightTabContent(
          selected = selected,
          histogram = histogram,
          wbPickingMode = wbPickingMode,
          onToggleWbPicker = { wbPickingMode = !wbPickingMode },
          onUpdateRecipe = onUpdateRecipe,
          onCommitRevision = onCommitRevision,
        )
        DarkroomSupremeTab.COLOR -> ColorSovereigntyTabContent(
          selected = selected,
          showOverlay = inspection.showAffectedRangeOverlay,
          onToggleOverlay = { inspection = inspection.copy(showAffectedRangeOverlay = !inspection.showAffectedRangeOverlay) },
          onUpdateRecipe = onUpdateRecipe,
          onCommitRevision = onCommitRevision,
        )
        DarkroomSupremeTab.DISSECT -> DissectSupremeTabContent(
          proofMode = proofMode,
          onSelectProofMode = { proofMode = it },
          onOpenAutoDissection = onOpenAutoDissection,
        )
        DarkroomSupremeTab.ANATOMIST -> AnatomistTabContent(
          selected = selected,
          onUpdateRecipe = onUpdateRecipe,
          onCommitRevision = onCommitRevision,
        )
        DarkroomSupremeTab.OPTICS -> OpticsTabContent(
          session = session,
          selected = selected,
          onUpdateRecipe = onUpdateRecipe,
          onImportCube = { pickCubeLauncher.launch(arrayOf("*/*")) },
          onSaveFinish = onSaveFinish,
          onApplyFinish = onApplyFinish,
          onDuplicateFinish = onDuplicateFinish,
          onDeleteFinish = onDeleteFinish,
          onImportFinishJson = { importFinishLauncher.launch(arrayOf("application/json", "*/*")) },
          onCommitRevision = onCommitRevision,
        )
        DarkroomSupremeTab.CONTACT -> ContactChamberTabContent(
          session = session,
          onSyncFromReference = onSyncFromReference,
          onExportZip = { exportZipLauncher.launch("${session.title.replace(' ', '_')}.zip") },
          onRestoreRevision = onRestoreRevision,
          onCommitRevision = onCommitRevision,
        )
      }
    }
    }
  }
}
