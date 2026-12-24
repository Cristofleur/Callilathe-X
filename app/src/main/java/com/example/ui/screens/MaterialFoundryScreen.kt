package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.dsp.MaterialChannelBundle
import com.example.domain.dsp.MaterialFoundryEngine
import com.example.domain.model.ChamberKey
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.MaterialDiagnosticMetrics
import com.example.domain.model.MaterialLibraryState
import com.example.domain.model.MaterialProofSurface
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.MaterialRecipeCategory
import com.example.domain.model.MaterialSpaceMode
import com.example.domain.model.MaterialStarterStudies
import com.example.domain.model.MaterialWearStroke
import com.example.domain.model.NamedPalette
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.SharedLightRig
import com.example.domain.model.TypographyRole
import com.example.domain.model.WearBrushMode
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ArmedColorPickerDialog
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.screens.material.MaterialApplyTabContent
import com.example.ui.screens.material.MaterialCaptureTabContent
import com.example.ui.screens.material.MaterialFinishTabContent
import com.example.ui.screens.material.MaterialLibraryTabContent
import com.example.ui.screens.material.MaterialLightTabContent
import com.example.ui.screens.material.MaterialRepeatTabContent
import com.example.ui.screens.material.MaterialWearTabContent
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import com.example.ui.theme.VelvetAtmosphereBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

enum class MaterialFoundryTab(val label: String) {
  LIBRARY("LIBRARY"),
  CAPTURE("CAPTURE"),
  REPEAT("REPEAT"),
  FINISH("FINISH"),
  WEAR("WEAR"),
  LIGHT("LIGHT"),
  APPLY("APPLY"),
}

private enum class MaterialChannelView(val label: String) {
  LIT("LIT"),
  ALBEDO("ALBEDO"),
  RELIEF("RELIEF"),
  ROUGH("ROUGH"),
  WEAR("WEAR"),
}

@Composable
fun MaterialFoundryScreen(
  library: MaterialLibraryState,
  palettes: List<NamedPalette>,
  hasActiveDocument: Boolean,
  hasSelectedTextLayer: Boolean,
  hasSelectedShapeLayer: Boolean,
  loadRawSwatchBitmap: (String?) -> Bitmap?,
  onSelectRecipe: (String) -> Unit,
  onCreateProcedural: (String, MaterialRecipeCategory) -> Unit,
  onForkRecipe: (MaterialRecipe, String) -> Unit,
  onRenameRecipe: (String, String) -> Unit,
  onDeleteRecipe: (String) -> Unit,
  onUpdateActiveRecipe: ((MaterialRecipe) -> MaterialRecipe) -> Unit,
  onCommitRevision: (String, String) -> Unit,
  onRestoreRevision: (String, String) -> Unit,
  onUpdateSharedLight: ((SharedLightRig) -> SharedLightRig) -> Unit,
  onApplyLightToActiveDoc: () -> Unit,
  onImportSwatchUri: (Uri) -> Unit,
  onExportPackageZipUri: (Uri) -> Unit,
  onImportPackageUri: (Uri) -> Unit,
  onExportWearMaskUri: (Uri) -> Unit,
  onSaveToVault: (name: String, bitmap: Bitmap) -> Unit,
  onInsertIntoComposition: (name: String, bitmap: Bitmap, blend: LayerBlendMode, opacity: Float, seamlessTile: Boolean) -> Unit,
  onApplyLiveFillToSelectedLayer: (
    recipe: MaterialRecipe,
    bitmap: Bitmap,
    blend: LayerBlendMode,
    opacity: Float,
    scale: Float,
    continuousAcrossWord: Boolean,
    spaceMode: MaterialSpaceMode,
    embossEdge: Float,
  ) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current

  val activeRecipe = remember(library) {
    library.recipes.firstOrNull { it.id == library.activeRecipeId }
      ?: library.recipes.firstOrNull()
      ?: MaterialStarterStudies.noirPlumVelvet()
  }

  var activeTab by remember { mutableStateOf(MaterialFoundryTab.LIBRARY) }
  var proofSurface by remember { mutableStateOf(MaterialProofSurface.FLAT_3X3) }
  var channelView by remember { mutableStateOf(MaterialChannelView.LIT) }
  var secondaryScale by remember { mutableStateOf(false) }
  var compareRawSwatch by remember { mutableStateOf(false) }
  var proofWord by remember { mutableStateOf("FLEUROGRAPHIA") }
  var pickTarget by remember { mutableStateOf<String?>(null) }

  var wearBrushMode by remember { mutableStateOf(WearBrushMode.POLISH) }
  var wearBrushRadius by remember { mutableFloatStateOf(0.09f) }
  var wearBrushStrength by remember { mutableFloatStateOf(0.88f) }
  val activeDragPoints = remember { mutableStateListOf<NormalizedPoint>() }

  var bundleState by remember { mutableStateOf<MaterialChannelBundle?>(null) }
  var proofBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var metrics by remember { mutableStateOf(MaterialDiagnosticMetrics()) }

  val rawSwatch = remember(activeRecipe.texture.capture.sourceSha256) {
    loadRawSwatchBitmap(activeRecipe.texture.capture.sourceSha256)
  }

  LaunchedEffect(activeRecipe, library.sharedLight, proofSurface, channelView, secondaryScale, compareRawSwatch, proofWord, rawSwatch) {
    val result = withContext(Dispatchers.Default) {
      val b = MaterialFoundryEngine.renderBundle(
        recipe = activeRecipe,
        light = library.sharedLight,
        capturedSource = rawSwatch,
        sizePx = 224,
      )
      val sourceTile = when (channelView) {
        MaterialChannelView.LIT -> b.litTile
        MaterialChannelView.ALBEDO -> b.albedo
        MaterialChannelView.RELIEF -> b.reliefMap
        MaterialChannelView.ROUGH -> b.roughnessMap
        MaterialChannelView.WEAR -> b.wearMask
      }
      val displayBmp = when {
        compareRawSwatch && rawSwatch != null && !rawSwatch.isRecycled -> rawSwatch
        proofSurface == MaterialProofSurface.FLAT_3X3 -> {
          val mult = if (secondaryScale) activeRecipe.texture.repeat.secondaryScaleMultiplier else 1f
          MaterialFoundryEngine.render3x3RepeatProof(sourceTile, outSize = 360, scaleMultiplier = mult)
        }
        proofSurface == MaterialProofSurface.CURVED -> {
          MaterialFoundryEngine.renderCurvedSphereProof(sourceTile, library.sharedLight, outSize = 320)
        }
        proofSurface == MaterialProofSurface.GLYPH -> {
          MaterialFoundryEngine.renderGlyphProof(sourceTile, proofWord, library.sharedLight, continuousAcrossWord = true)
        }
        else -> sourceTile
      }
      b to displayBmp
    }
    bundleState = result.first
    proofBitmap = result.second
    metrics = result.first.metrics
  }

  DisposableEffect(Unit) {
    onDispose {
      bundleState?.recycleAll()
      bundleState = null
    }
  }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      ChamberHeaderBar(
        chamberKey = ChamberKey.MATERIAL_FOUNDRY,
        defaultTitle = "MATERIAL FOUNDRY",
        onBack = onBack,
        backContentDescription = stringResource(R.string.a11y_back),
        backTestTag = "material_foundry_back",
        trailingContent = {
          Text(
            text = activeRecipe.name.take(18).uppercase(),
            style = type.style(TypographyRole.ANNOTATION),
            color = Color(wc.active),
            fontSize = 10.sp,
          )
        },
      )

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      // Live Proof Viewport with optional fingertip wear stroke authoring
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp)
          .aspectRatio(if (proofSurface == MaterialProofSurface.GLYPH) 2.2f else 1.55f)
          .background(Color(wc.stage), RoundedCornerShape(3.dp))
          .border(1.dp, if (activeTab == MaterialFoundryTab.WEAR) Color(wc.active) else Color(wc.line), RoundedCornerShape(3.dp))
          .clipToBounds()
          .pointerInput(activeTab, wearBrushMode, wearBrushRadius, wearBrushStrength) {
            if (activeTab == MaterialFoundryTab.WEAR) {
              detectDragGestures(
                onDragStart = { offset ->
                  activeDragPoints.clear()
                  activeDragPoints.add(NormalizedPoint((offset.x / size.width).coerceIn(0f, 1f), (offset.y / size.height).coerceIn(0f, 1f)))
                },
                onDrag = { change, _ ->
                  change.consume()
                  val pt = NormalizedPoint((change.position.x / size.width).coerceIn(0f, 1f), (change.position.y / size.height).coerceIn(0f, 1f))
                  activeDragPoints.add(pt)
                },
                onDragEnd = {
                  if (activeDragPoints.isNotEmpty()) {
                    val stroke = MaterialWearStroke(
                      id = UUID.randomUUID().toString(),
                      mode = wearBrushMode,
                      points = activeDragPoints.toList(),
                      radiusFraction = wearBrushRadius,
                      strength = wearBrushStrength,
                    )
                    onUpdateActiveRecipe { it.copy(wearStrokes = it.wearStrokes + stroke) }
                    activeDragPoints.clear()
                  }
                },
                onDragCancel = { activeDragPoints.clear() },
              )
            }
          }
          .testTag("material_proof_viewport"),
        contentAlignment = Alignment.Center,
      ) {
        proofBitmap?.takeIf { !it.isRecycled }?.let { bmp ->
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = activeRecipe.name,
            contentScale = if (proofSurface == MaterialProofSurface.CURVED || proofSurface == MaterialProofSurface.GLYPH) ContentScale.Fit else ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        // Subtle objective diagnostic pill
        Surface(
          shape = RoundedCornerShape(2.dp),
          color = Color(wc.stage).copy(alpha = 0.82f),
          border = BorderStroke(0.5.dp, Color(wc.line)),
          modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
        ) {
          Text(
            text = "SEAM ${"%.1f".format(metrics.rawSeamEnergy)}→${"%.1f".format(metrics.healedSeamEnergy)} (-${metrics.reductionPercent.toInt()}%) · ${metrics.renderDurationMs}ms",
            style = type.style(TypographyRole.NUMERICAL),
            color = Color(wc.textSecondary),
            fontSize = 9.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }

      // Proof surface + channel strip
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        MaterialProofSurface.entries.forEach { ps ->
          ArmedActionButton(ps.label.uppercase(), selected = proofSurface == ps && !compareRawSwatch, onClick = {
            compareRawSwatch = false
            proofSurface = ps
          })
        }
        MaterialChannelView.entries.forEach { cv ->
          ArmedActionButton(cv.label, selected = channelView == cv && !compareRawSwatch, onClick = {
            compareRawSwatch = false
            channelView = cv
          })
        }
      }

      // 7-Tab Navigation Bar
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        MaterialFoundryTab.entries.forEach { tab ->
          ArmedActionButton(
            label = tab.label,
            selected = activeTab == tab,
            accent = activeTab == tab,
            onClick = { activeTab = tab },
            modifier = Modifier.testTag("mat_tab_${tab.name.lowercase()}"),
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when (activeTab) {
          MaterialFoundryTab.LIBRARY -> MaterialLibraryTabContent(
            library = library,
            activeRecipe = activeRecipe,
            onSelectRecipe = onSelectRecipe,
            onCreateProcedural = onCreateProcedural,
            onForkRecipe = onForkRecipe,
            onRenameRecipe = onRenameRecipe,
            onDeleteRecipe = onDeleteRecipe,
            onCommitRevision = onCommitRevision,
            onRestoreRevision = onRestoreRevision,
            onExportPackageZipUri = onExportPackageZipUri,
            onImportPackageUri = onImportPackageUri,
          )
          MaterialFoundryTab.CAPTURE -> MaterialCaptureTabContent(
            recipe = activeRecipe,
            compareRawSwatch = compareRawSwatch,
            onToggleCompareRaw = { compareRawSwatch = !compareRawSwatch },
            onImportSwatchUri = onImportSwatchUri,
            onUpdateRecipe = onUpdateActiveRecipe,
            onPickColor = { pickTarget = it },
          )
          MaterialFoundryTab.REPEAT -> MaterialRepeatTabContent(
            recipe = activeRecipe,
            secondaryScale = secondaryScale,
            onToggleSecondaryScale = { secondaryScale = !secondaryScale },
            onUpdateRecipe = onUpdateActiveRecipe,
          )
          MaterialFoundryTab.FINISH -> MaterialFinishTabContent(
            recipe = activeRecipe,
            onUpdateRecipe = onUpdateActiveRecipe,
            onPickColor = { pickTarget = it },
          )
          MaterialFoundryTab.WEAR -> MaterialWearTabContent(
            recipe = activeRecipe,
            brushMode = wearBrushMode,
            brushRadius = wearBrushRadius,
            brushStrength = wearBrushStrength,
            onSelectBrushMode = { wearBrushMode = it },
            onBrushRadiusChange = { wearBrushRadius = it },
            onBrushStrengthChange = { wearBrushStrength = it },
            onUndoWearStroke = {
              onUpdateActiveRecipe { it.copy(wearStrokes = it.wearStrokes.dropLast(1)) }
            },
            onClearWearStrokes = {
              onUpdateActiveRecipe { it.copy(wearStrokes = emptyList()) }
            },
            onExportWearMaskUri = onExportWearMaskUri,
          )
          MaterialFoundryTab.LIGHT -> MaterialLightTabContent(
            light = library.sharedLight,
            onUpdateLight = onUpdateSharedLight,
            onApplyLightToActiveDoc = onApplyLightToActiveDoc,
            hasActiveDocument = hasActiveDocument,
          )
          MaterialFoundryTab.APPLY -> MaterialApplyTabContent(
            hasActiveDocument = hasActiveDocument,
            hasSelectedTextLayer = hasSelectedTextLayer,
            hasSelectedShapeLayer = hasSelectedShapeLayer,
            proofWord = proofWord,
            onProofWordChange = { proofWord = it },
            onSaveToVault = {
              val tile = MaterialFoundryEngine.renderBundle(activeRecipe, library.sharedLight, rawSwatch, sizePx = 512).litTile
              onSaveToVault(activeRecipe.name, tile)
            },
            onInsertLayer = { blend, opacity, seamless ->
              val tile = MaterialFoundryEngine.renderBundle(activeRecipe, library.sharedLight, rawSwatch, sizePx = if (seamless) 512 else 768).litTile
              onInsertIntoComposition(activeRecipe.name, tile, blend, opacity, seamless)
            },
            onApplyToSelectedLayer = { blend, opacity, scale, continuous, spaceMode, embossEdge ->
              val tile = MaterialFoundryEngine.renderBundle(activeRecipe, library.sharedLight, rawSwatch, sizePx = 512).litTile
              onApplyLiveFillToSelectedLayer(activeRecipe, tile, blend, opacity, scale, continuous, spaceMode, embossEdge)
            },
          )
        }
      }
    }
  }

  pickTarget?.let { target ->
    val initialColor = when (target) {
      "ground" -> activeRecipe.texture.groundArgb
      "surface" -> activeRecipe.texture.surfaceArgb
      "accent" -> activeRecipe.texture.accentArgb
      "rim" -> activeRecipe.finish.rimColorArgb
      "tarnish" -> activeRecipe.finish.tarnishColorArgb
      "polish" -> activeRecipe.finish.polishColorArgb
      "chip" -> activeRecipe.finish.chipSubstrateArgb
      else -> activeRecipe.texture.surfaceArgb
    }
    ArmedColorPickerDialog(
      title = "${target.uppercase()} INK",
      initialArgb = initialColor,
      palettes = palettes,
      onDismiss = { pickTarget = null },
      onConfirm = { picked ->
        onUpdateActiveRecipe { r ->
          when (target) {
            "ground" -> r.copy(texture = r.texture.copy(groundArgb = picked))
            "surface" -> r.copy(texture = r.texture.copy(surfaceArgb = picked))
            "accent" -> r.copy(texture = r.texture.copy(accentArgb = picked))
            "rim" -> r.copy(finish = r.finish.copy(rimColorArgb = picked))
            "tarnish" -> r.copy(finish = r.finish.copy(tarnishColorArgb = picked))
            "polish" -> r.copy(finish = r.finish.copy(polishColorArgb = picked))
            "chip" -> r.copy(finish = r.finish.copy(chipSubstrateArgb = picked))
            else -> r
          }
        }
        pickTarget = null
      },
    )
  }
}
