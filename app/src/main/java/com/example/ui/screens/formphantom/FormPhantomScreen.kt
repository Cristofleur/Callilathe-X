package com.example.ui.screens.formphantom

import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.formphantom.GeometryFoundryEngine
import com.example.domain.model.ChamberKey
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ContourBooleanOp
import com.example.domain.model.FormCategory
import com.example.domain.model.FormGeometrySpec
import com.example.domain.model.FormPhantomCodec
import com.example.domain.model.FormPreset
import com.example.domain.model.FormVaultItem
import com.example.domain.model.FormWarpMode
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.NamedPalette
import com.example.domain.model.PhantomShadowSpec
import com.example.domain.model.PhantomShadowType
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TypographyRole
import com.example.domain.render.CompositionRenderer
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.CanvasLayoutPolicy
import com.example.ui.components.ArmedCard
import com.example.ui.components.ArmedColorPickerDialog
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.components.SectionLabel
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import java.util.UUID
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class FormPhantomTab(val label: String, val plainLabel: String) {
  GEOMETRY("GEOMETRY", "Shapes"),
  PHANTOM("PHANTOM", "Shadows"),
}

private fun shadowTypeShortLabel(type: PhantomShadowType): String = when (type) {
  PhantomShadowType.DROP -> "DROP"
  PhantomShadowType.DIRECTIONAL_CAST -> "CAST"
  PhantomShadowType.CONTACT -> "CONTACT"
  PhantomShadowType.INNER -> "INNER"
  PhantomShadowType.AMBIENT -> "AMBIENT"
  PhantomShadowType.PROJECTED -> "PROJECTED"
}

private fun shadowTypePlainHint(type: PhantomShadowType): String = when (type) {
  PhantomShadowType.DROP -> "Offset shadow behind object"
  PhantomShadowType.DIRECTIONAL_CAST -> "Angled cast silhouette"
  PhantomShadowType.CONTACT -> "Soft ground anchor shadow"
  PhantomShadowType.INNER -> "Engraved shadow inside edges"
  PhantomShadowType.AMBIENT -> "Wide diffuse darkness"
  PhantomShadowType.PROJECTED -> "Wall/floor perspective shadow"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormPhantomScreen(
  activeDocument: CompositionDocument?,
  formVaultItems: List<FormVaultItem>,
  materialRecipes: List<MaterialRecipe>,
  palettes: List<NamedPalette>,
  bitmapGeneration: Int,
  resolvePreviewBitmap: (String) -> Bitmap?,
  resolveTypeface: (String?) -> Typeface?,
  defaultDisplayTypeface: Typeface?,
  onAddPresetLayer: (FormPreset) -> Unit,
  onUpdateShapeGeometry: (FormGeometrySpec) -> Unit,
  onUpdateShapeFillAndStroke: (fillArgb: Int?, strokeArgb: Int?, strokeWidthPx: Float?) -> Unit,
  onConvertToVector: () -> Unit,
  onRevertToParametric: () -> Unit,
  onApplyBooleanOp: (ContourBooleanOp) -> Unit,
  onImportSvg: (String) -> Unit,
  onSaveToFormVault: (String) -> Unit,
  onInsertFormVaultItem: (FormVaultItem) -> Unit,
  onDeleteFormVaultItem: (String) -> Unit,
  onApplyMaterialRecipeToShape: (MaterialRecipe) -> Unit,
  onUpdateShadows: (List<PhantomShadowSpec>) -> Unit,
  onDetachShadowToLayer: (String) -> Unit,
  onBack: () -> Unit,
  initialTab: FormPhantomTab = FormPhantomTab.GEOMETRY,
  onTabSelected: (FormPhantomTab) -> Unit = {},
) {
  BackHandler(onBack = onBack)

  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current

  var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
  var selectedCategory by remember { mutableStateOf<FormCategory?>(null) }
  var presetQuery by remember { mutableStateOf("") }
  var vaultQuery by remember { mutableStateOf("") }
  var vaultNameDraft by remember { mutableStateOf("Custom Form") }
  var svgDraft by remember { mutableStateOf("") }
  var selectedShadowId by remember { mutableStateOf<String?>(null) }
  var colorDialogTarget by remember { mutableStateOf<String?>(null) }
  var previewTick by remember { mutableIntStateOf(0) }

  val selectedLayer = activeDocument?.selectedLayer
  val selectedShape = selectedLayer as? ShapeLayer
  val selectedLayerType =
    when {
      selectedLayer == null -> "NONE"
      selectedShape != null -> "SHAPE"
      else -> selectedLayer::class.simpleName?.removeSuffix("Layer")?.uppercase() ?: "LAYER"
    }
  val geoSpec = remember(selectedShape) {
    if (selectedShape != null) FormPhantomCodec.readGeometry(selectedShape) else FormGeometrySpec()
  }
  val shadows = remember(selectedLayer) {
    if (selectedLayer != null) FormPhantomCodec.readShadows(selectedLayer) else emptyList()
  }
  val activeShadow = shadows.firstOrNull { it.id == selectedShadowId } ?: shadows.firstOrNull()

  val filteredPresets = remember(selectedCategory, presetQuery) {
    GeometryFoundryEngine.searchPresets(selectedCategory, presetQuery)
  }
  val filteredVault = remember(formVaultItems, vaultQuery) {
    val q = vaultQuery.trim().lowercase()
    if (q.isEmpty()) formVaultItems
    else formVaultItems.filter {
      it.name.lowercase().contains(q) ||
        it.category.label.lowercase().contains(q) ||
        it.tags.any { t -> t.lowercase().contains(q) }
    }
  }

  val previewBitmap = remember(activeDocument, bitmapGeneration, previewTick) {
    val doc = activeDocument ?: return@remember null
    runCatching {
      val maxDim = 540f
      val scale = (maxDim / maxOf(doc.widthPx, doc.heightPx).coerceAtLeast(1).toFloat()).coerceIn(0.08f, 1f)
      CompositionRenderer.renderFullResBitmap(
        doc = doc,
        bitmapResolver = resolvePreviewBitmap,
        typefaceResolver = resolveTypeface,
        fallbackTextTypeface = defaultDisplayTypeface,
        scale = scale,
        useProcessedCache = true,
      )
    }.getOrNull()
  }

  when (val target = colorDialogTarget) {
    "fill" -> {
      ArmedColorPickerDialog(
        title = "SHAPE FILL",
        initialArgb = selectedShape?.fillArgb ?: wc.accentPrimary,
        palettes = palettes,
        onDismiss = { colorDialogTarget = null },
        onConfirm = { c ->
          onUpdateShapeFillAndStroke(c, null, null)
          previewTick++
          colorDialogTarget = null
        },
      )
    }
    "stroke" -> {
      ArmedColorPickerDialog(
        title = "SHAPE STROKE",
        initialArgb = selectedShape?.effects?.strokeColorArgb ?: wc.textPrimary,
        palettes = palettes,
        onDismiss = { colorDialogTarget = null },
        onConfirm = { c ->
          onUpdateShapeFillAndStroke(null, c, null)
          previewTick++
          colorDialogTarget = null
        },
      )
    }
    else -> {
      if (target != null && target.startsWith("shadow:")) {
        val shId = target.removePrefix("shadow:")
        val sh = shadows.firstOrNull { it.id == shId }
        if (sh != null) {
          ArmedColorPickerDialog(
            title = "SHADOW · ${sh.type.label.uppercase()}",
            initialArgb = sh.colorArgb,
            palettes = palettes,
            onDismiss = { colorDialogTarget = null },
            onConfirm = { c ->
              onUpdateShadows(shadows.map { if (it.id == shId) it.copy(colorArgb = c) else it })
              previewTick++
              colorDialogTarget = null
            },
          )
        }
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
    val previewHeight = CanvasLayoutPolicy.previewHeight(maxHeight.value, 320f).dp
    val bodyScroll = remember(activeTab) { ScrollState(0) }
    Column(modifier = Modifier.fillMaxSize()) {
    ChamberHeaderBar(
      chamberKey = ChamberKey.FORM_PHANTOM,
      defaultTitle = "FORM & PHANTOM",
      helpTopicId = if (activeTab == FormPhantomTab.GEOMETRY) "geometry" else "phantom",
      onBack = onBack,
      backContentDescription = "Return from Form & Phantom",
      backTestTag = "fp_back_button",
    )

    // Stationary live preview stage
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(previewHeight)
        .testTag("fp_preview_stage")
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .background(Color(wc.stage), RoundedCornerShape(4.dp))
        .border(1.dp, Color(wc.line), RoundedCornerShape(4.dp)),
      contentAlignment = Alignment.Center,
    ) {
      if (previewBitmap != null && !previewBitmap.isRecycled) {
        Image(
          bitmap = previewBitmap.asImageBitmap(),
          contentDescription = "Live composition preview",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize().padding(6.dp),
        )
      } else {
        Text(
          "No active composition. Open a project in Archive or create one in Genesis to preview shapes and shadows.",
          style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
          modifier = Modifier.padding(16.dp),
        )
      }
    }
    if (selectedLayer != null) {
        Surface(
          color = Color(wc.panelElevated).copy(alpha = 0.92f),
          shape = RoundedCornerShape(3.dp),
          border = BorderStroke(1.dp, Color(wc.line)),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("fp_selection_badge"),
        ) {
          Text(
            text = "${selectedLayer.name} · $selectedLayerType · ${shadows.size} shadow${if (shadows.size == 1) "" else "s"}",
            style = type.style(TypographyRole.NUMERICAL).copy(color = Color(wc.textPrimary), fontSize = 10.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
    }

    // Mode tabs with plain-language pairing
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FormPhantomTab.entries.forEach { tab ->
        ArmedActionButton(
          label = "${tab.label} · ${tab.plainLabel.uppercase()}",
          selected = activeTab == tab,
          onClick = { activeTab = tab; onTabSelected(tab) },
          modifier = Modifier.weight(1f),
          maxLabelLines = 2,
          testTag = "fp_tab_${tab.name.lowercase()}",
        )
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .imePadding()
        .verticalScroll(bodyScroll)
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag("fp_scroll_body"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (activeTab == FormPhantomTab.GEOMETRY) {
        // Prerequisite clarity when non-shape layer is selected
        if (selectedShape == null) {
          ArmedCard(borderColor = Color(wc.accentSecondary)) {
            SectionLabel("SELECTION NOTE · $selectedLayerType SELECTED")
            Text(
              if (activeDocument == null) {
                "Open or create a project first to insert shapes into a composition."
              } else {
                "You currently have an $selectedLayerType layer selected. You can still insert any shape below as a new layer. To edit vector nodes, corners, or Boolean operations, select a SHAPE layer."
              },
              style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
              modifier = Modifier.testTag("fp_geometry_selection_hint"),
            )
          }
        }

        // Preset browser (104+ presets across 8 categories)
        ArmedCard {
          SectionLabel("GEOMETRY FOUNDRY · SHAPES (${GeometryFoundryEngine.PRESETS.size})")
          OutlinedTextField(
            value = presetQuery,
            onValueChange = { presetQuery = it },
            label = { Text("Search shapes") },
            placeholder = { Text("Arches, stars, runes, frames…", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("fp_preset_search"),
          )
          Text(
            "Filter by category",
            style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .testTag("fp_category_row"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ArmedActionButton(
              label = "ALL",
              selected = selectedCategory == null,
              onClick = { selectedCategory = null },
              testTag = "fp_cat_all",
            )
            FormCategory.entries.forEach { cat ->
              ArmedActionButton(
                label = cat.label.uppercase(),
                selected = selectedCategory == cat,
                onClick = { selectedCategory = cat },
                testTag = "fp_cat_${cat.name.lowercase()}",
              )
            }
          }
          Text(
            "Showing ${filteredPresets.size} form${if (filteredPresets.size == 1) "" else "s"} — tap a card to add as a new layer",
            style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
          )
          if (filteredPresets.isEmpty()) {
            Text(
              "No shapes match \"${presetQuery.trim()}\". Clear the search or choose ALL categories.",
              style = type.style(TypographyRole.BODY).copy(color = Color(wc.warning), fontSize = 12.sp),
            )
          } else {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("fp_preset_gallery"),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              filteredPresets.take(36).forEach { preset ->
                Surface(
                  color = if (geoSpec.presetId == preset.id) Color(wc.aubergine).copy(alpha = 0.55f) else Color(wc.panelElevated),
                  border = BorderStroke(1.dp, if (geoSpec.presetId == preset.id) Color(wc.active) else Color(wc.line)),
                  shape = RoundedCornerShape(3.dp),
                  modifier = Modifier
                    .width(136.dp)
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable(enabled = activeDocument != null) {
                      onAddPresetLayer(preset)
                      previewTick++
                    }
                    .testTag("fp_preset_${preset.id}"),
                ) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      preset.name,
                      style = type.style(TypographyRole.BODY).copy(
                        color = if (activeDocument != null) Color(wc.textPrimary) else Color(wc.line),
                        fontSize = 12.sp,
                      ),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      "${preset.category.label}${if (preset.hasHollowInner) " · Hole" else ""}",
                      style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }

        // Active shape parameters
        if (selectedShape != null) {
          ArmedCard {
            SectionLabel("SHAPE PARAMETERS · ${if (geoSpec.isConvertedToVector) "EDITABLE VECTOR" else "PARAMETRIC"}")
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ArmedActionButton(
                label = "FILL COLOR",
                onClick = { colorDialogTarget = "fill" },
                testTag = "fp_fill_color_btn",
              )
              ArmedActionButton(
                label = "STROKE COLOR",
                onClick = { colorDialogTarget = "stroke" },
                testTag = "fp_stroke_color_btn",
              )
              ArmedActionButton(
                label = "TO VECTOR",
                onClick = {
                  onConvertToVector()
                  previewTick++
                },
                enabled = !geoSpec.isConvertedToVector,
                testTag = "fp_convert_vector_btn",
              )
              ArmedActionButton(
                label = "REVERT",
                onClick = {
                  onRevertToParametric()
                  previewTick++
                },
                enabled = geoSpec.isConvertedToVector && geoSpec.originalPresetId != null,
                testTag = "fp_revert_parametric_btn",
              )
            }

            FpSlider("Sides", geoSpec.polygonSides.toFloat(), 3f, 24f, "${geoSpec.polygonSides}") {
              onUpdateShapeGeometry(geoSpec.copy(polygonSides = it.roundToInt()))
              previewTick++
            }
            FpSlider("Star Inner Ratio", geoSpec.starInnerRatio, 0.15f, 0.9f, "${(geoSpec.starInnerRatio * 100).roundToInt()}%") {
              onUpdateShapeGeometry(geoSpec.copy(starInnerRatio = it))
              previewTick++
            }
            FpSlider("Corner Radius", geoSpec.cornerRadius, 0f, 0.5f, "${(geoSpec.cornerRadius * 100).roundToInt()}%") {
              onUpdateShapeGeometry(geoSpec.copy(cornerRadius = it))
              previewTick++
            }
            FpSlider("Contour Offset", geoSpec.contourOffsetPx, -40f, 60f, "${geoSpec.contourOffsetPx.roundToInt()} px") {
              onUpdateShapeGeometry(geoSpec.copy(contourOffsetPx = it))
              previewTick++
            }
            FpSlider("Skew X", geoSpec.skewXDeg, -45f, 45f, "${geoSpec.skewXDeg.roundToInt()}°") {
              onUpdateShapeGeometry(geoSpec.copy(skewXDeg = it))
              previewTick++
            }
            FpSlider("Perspective X", geoSpec.perspectiveX, -0.4f, 0.4f, "${"%.2f".format(geoSpec.perspectiveX)}") {
              onUpdateShapeGeometry(geoSpec.copy(perspectiveX = it))
              previewTick++
            }
            SectionLabel("WARP MODE")
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FormWarpMode.entries.forEach { wm ->
                ArmedActionButton(
                  label = wm.label.uppercase(),
                  selected = geoSpec.warpMode == wm,
                  onClick = {
                    onUpdateShapeGeometry(
                      geoSpec.copy(
                        warpMode = wm,
                        warpStrength = if (wm != FormWarpMode.NONE && geoSpec.warpStrength == 0f) 0.35f else geoSpec.warpStrength,
                      ),
                    )
                    previewTick++
                  },
                )
              }
            }
            if (geoSpec.warpMode != FormWarpMode.NONE) {
              FpSlider("Warp Strength", geoSpec.warpStrength, -0.9f, 0.9f, "${"%.2f".format(geoSpec.warpStrength)}") {
                onUpdateShapeGeometry(geoSpec.copy(warpStrength = it))
                previewTick++
              }
            }
            FpSlider("Stroke Width", selectedShape.effects.strokeWidthPx, 0f, 32f, "${selectedShape.effects.strokeWidthPx.roundToInt()} px") {
              onUpdateShapeFillAndStroke(null, null, it)
              previewTick++
            }
            FpSlider("Dash Length", geoSpec.strokeDashPx, 0f, 60f, "${geoSpec.strokeDashPx.roundToInt()} px") {
              onUpdateShapeGeometry(geoSpec.copy(strokeDashPx = it, strokeGapPx = if (geoSpec.strokeGapPx <= 0f) 10f else geoSpec.strokeGapPx))
              previewTick++
            }
            Row(
              modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Round stroke caps & joins", style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp))
              Switch(
                checked = geoSpec.strokeCapRound,
                onCheckedChange = {
                  onUpdateShapeGeometry(geoSpec.copy(strokeCapRound = it, strokeJoinRound = it))
                  previewTick++
                },
              )
            }
            SectionLabel("REVERSIBLE BOOLEAN OPS (WITH SHAPE BELOW)")
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ContourBooleanOp.entries.forEach { op ->
                ArmedActionButton(
                  label = op.name,
                  onClick = {
                    onApplyBooleanOp(op)
                    previewTick++
                  },
                  testTag = "fp_bool_${op.name.lowercase()}",
                )
              }
            }
            if (materialRecipes.isNotEmpty()) {
              SectionLabel("MATERIAL FOUNDRY FILL")
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                materialRecipes.take(10).forEach { recipe ->
                  ArmedActionButton(
                    label = recipe.name.uppercase(),
                    onClick = {
                      onApplyMaterialRecipeToShape(recipe)
                      previewTick++
                    },
                  )
                }
              }
            }
          }
        }

        // Safe SVG import (clean vertical separation!)
        ArmedCard {
          SectionLabel("SAFE SVG PATH IMPORT")
          Text(
            "Paste a simple SVG snippet or path to insert it as a new editable shape layer. External scripts and links are ignored.",
            style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
          )
          OutlinedTextField(
            value = svgDraft,
            onValueChange = { svgDraft = it },
            label = { Text("SVG markup") },
            placeholder = { Text("<svg><path d=\"M 0 0 L 100 0 L 50 100 Z\"/></svg>", fontSize = 11.sp) },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("fp_svg_input"),
          )
          ArmedActionButton(
            label = "IMPORT SVG AS SHAPE",
            onClick = {
              onImportSvg(svgDraft)
              previewTick++
            },
            enabled = activeDocument != null && svgDraft.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            testTag = "fp_svg_import_btn",
          )
          if (activeDocument == null) {
            Text(
              "Open or create a project first to import SVG paths.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.warning), fontSize = 10.sp),
            )
          } else if (svgDraft.isBlank()) {
            Text(
              "Paste SVG markup above to enable Import.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
            )
          }
        }

        // Personal Form Vault
        ArmedCard {
          SectionLabel("PERSONAL FORM VAULT (${formVaultItems.size})")
          OutlinedTextField(
            value = vaultQuery,
            onValueChange = { vaultQuery = it },
            label = { Text("Search saved forms") },
            placeholder = { Text("Filter by name, category, or tag…", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("fp_vault_search"),
          )
          if (selectedShape != null) {
            OutlinedTextField(
              value = vaultNameDraft,
              onValueChange = { vaultNameDraft = it },
              label = { Text("Name for saved form") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            ArmedActionButton(
              label = "SAVE SELECTED SHAPE TO VAULT",
              onClick = { onSaveToFormVault(vaultNameDraft.ifBlank { selectedShape.name }) },
              accent = true,
              modifier = Modifier.fillMaxWidth(),
              testTag = "fp_vault_save_btn",
            )
          }
          if (filteredVault.isEmpty()) {
            Text(
              if (formVaultItems.isEmpty()) "No saved forms yet. Select a shape layer to save a custom silhouette here."
              else "No saved forms match \"${vaultQuery.trim()}\".",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
          } else {
            filteredVault.forEach { item ->
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(Color(wc.panelElevated), RoundedCornerShape(3.dp))
                  .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp))
                  .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    item.name,
                    style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp),
                  )
                  Text(
                    item.category.label,
                    style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  ArmedActionButton(
                    label = "INSERT",
                    enabled = activeDocument != null,
                    onClick = {
                      onInsertFormVaultItem(item)
                      previewTick++
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "fp_vault_insert_${item.id}",
                  )
                  ArmedActionButton(
                    label = "DEL",
                    onClick = { onDeleteFormVaultItem(item.id) },
                    testTag = "fp_vault_del_${item.id}",
                  )
                }
              }
            }
          }
        }
      } else {
        // FP02 — PHANTOM SHADOW ATELIER (Shadows)
        if (selectedLayer == null) {
          ArmedCard {
            SectionLabel("NO LAYER SELECTED")
            Text(
              "Select an image, text, or shape layer in Workstation (or insert a shape in Geometry) to add alpha-aware Phantom shadows.",
              style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
            )
          }
        } else {
          ArmedCard {
            SectionLabel("ADD SHADOW · ${selectedLayer.name.uppercase()}")
            Text(
              "Shadows follow the visible alpha silhouette of this layer. Transparent PNGs cast their real cutout shape; fully opaque photos cast their rectangular edge until masked in Dissection.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth().testTag("fp_shadow_add_row"),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              PhantomShadowType.entries.forEach { sType ->
                ArmedActionButton(
                  label = "+ ${shadowTypeShortLabel(sType)}",
                  onClick = {
                    val created = PhantomShadowSpec(
                      name = "${sType.label} Shadow",
                      type = sType,
                      directionDeg = if (sType == PhantomShadowType.DIRECTIONAL_CAST) 35f else 135f,
                      offsetX = if (sType == PhantomShadowType.CONTACT) 0f else 16f,
                      offsetY = if (sType == PhantomShadowType.CONTACT) 10f else 22f,
                      projectionLength = if (sType == PhantomShadowType.DIRECTIONAL_CAST || sType == PhantomShadowType.PROJECTED) 110f else 0f,
                      blurRadiusPx = when (sType) {
                        PhantomShadowType.CONTACT -> 8f
                        PhantomShadowType.AMBIENT -> 28f
                        else -> 14f
                      },
                      opacity = if (sType == PhantomShadowType.CONTACT) 0.72f else 0.58f,
                    )
                    onUpdateShadows(shadows + created)
                    selectedShadowId = created.id
                    previewTick++
                  },
                  testTag = "fp_add_shadow_${sType.name.lowercase()}",
                )
              }
            }
          }

          if (shadows.isEmpty()) {
            ArmedCard(borderColor = Color(wc.accentSecondary)) {
              SectionLabel("SHADOW STACK · EMPTY")
              Text(
                "No shadows yet. Add a shadow to the selected layer.",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp),
                modifier = Modifier.testTag("fp_phantom_empty_state"),
              )
              Text(
                "Tip: Tap + CAST for a directional silhouette shadow, or + CONTACT to ground the subject.",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
              )
            }
          } else {
            ArmedCard {
              SectionLabel("SHADOW STACK (${shadows.size})")
              shadows.forEach { sh ->
                val isSelected = activeShadow?.id == sh.id
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isSelected) Color(wc.aubergine).copy(alpha = 0.42f) else Color(wc.panelElevated), RoundedCornerShape(3.dp))
                    .border(1.dp, if (isSelected) Color(wc.active) else Color(wc.line), RoundedCornerShape(3.dp))
                    .clickable { selectedShadowId = sh.id }
                    .padding(10.dp)
                    .testTag("fp_shadow_item_${sh.id}"),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(22.dp)
                        .background(Color(sh.colorArgb), RoundedCornerShape(3.dp))
                        .border(1.dp, Color(wc.textPrimary), RoundedCornerShape(3.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(sh.name, style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp))
                      Text(
                        "${shadowTypePlainHint(sh.type)} · ${sh.directionDeg.roundToInt()}° · ${if (sh.linkToSharedLight) "M4 Light" else "Free"}",
                        style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
                      )
                    }
                    Switch(
                      checked = sh.enabled,
                      onCheckedChange = { en ->
                        onUpdateShadows(shadows.map { if (it.id == sh.id) it.copy(enabled = en) else it })
                        previewTick++
                      },
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    ArmedActionButton(
                      label = "DUPLICATE",
                      onClick = {
                        val copy = sh.copy(
                          id = UUID.randomUUID().toString(),
                          name = "${sh.name} Copy",
                          offsetX = sh.offsetX + 12f,
                          offsetY = sh.offsetY + 12f,
                        )
                        onUpdateShadows(shadows + copy)
                        selectedShadowId = copy.id
                        previewTick++
                      },
                      modifier = Modifier.weight(1f),
                      testTag = "fp_dup_shadow_${sh.id}",
                    )
                    ArmedActionButton(
                      label = "DELETE",
                      onClick = {
                        val remaining = shadows.filterNot { it.id == sh.id }
                        onUpdateShadows(remaining)
                        if (selectedShadowId == sh.id) selectedShadowId = remaining.firstOrNull()?.id
                        previewTick++
                      },
                      modifier = Modifier.weight(1f),
                      testTag = "fp_del_shadow_${sh.id}",
                    )
                  }
                }
              }
            }
          }

          if (activeShadow != null) {
            fun patch(fn: (PhantomShadowSpec) -> PhantomShadowSpec) {
              onUpdateShadows(shadows.map { if (it.id == activeShadow.id) fn(it) else it })
              previewTick++
            }

            ArmedCard {
              SectionLabel("EDIT · ${activeShadow.name.uppercase()}")
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(148.dp)
                  .background(Color(wc.stage), RoundedCornerShape(4.dp))
                  .border(1.dp, Color(wc.line), RoundedCornerShape(4.dp))
                  .pointerInput(activeShadow.id) {
                    detectDragGestures { change, _ ->
                      change.consume()
                      val cx = size.width * 0.5f
                      val cy = size.height * 0.5f
                      val dx = change.position.x - cx
                      val dy = change.position.y - cy
                      val deg = ((atan2(dy, dx) * 180.0 / PI).toFloat() + 360f) % 360f
                      patch { it.copy(directionDeg = deg, offsetX = dx.coerceIn(-120f, 120f), offsetY = dy.coerceIn(-120f, 120f)) }
                    }
                  }
                  .testTag("fp_shadow_handle_pad"),
              ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val c = Offset(size.width * 0.5f, size.height * 0.5f)
                  drawCircle(Color(wc.line), radius = 44.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
                  val rad = activeShadow.directionDeg * (PI / 180.0)
                  val hx = c.x + (cos(rad) * 44.dp.toPx()).toFloat()
                  val hy = c.y + (sin(rad) * 44.dp.toPx()).toFloat()
                  drawLine(Color(wc.active), c, Offset(hx, hy), 2.dp.toPx())
                  drawCircle(Color(wc.textPrimary), radius = 5.dp.toPx(), center = c)
                  drawCircle(Color(wc.active), radius = 9.dp.toPx(), center = Offset(hx, hy))
                }
                Text(
                  "Drag handle to steer direction & offset",
                  style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
                  modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp),
                )
              }

              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                ArmedActionButton(
                  label = "SHADOW COLOR",
                  onClick = { colorDialogTarget = "shadow:${activeShadow.id}" },
                  testTag = "fp_shadow_color_btn",
                )
                ArmedActionButton(
                  label = if (activeShadow.linkToSharedLight) "M4 LIGHT: ON" else "M4 LIGHT: OFF",
                  selected = activeShadow.linkToSharedLight,
                  onClick = { patch { it.copy(linkToSharedLight = !it.linkToSharedLight) } },
                  testTag = "fp_shadow_light_link_btn",
                )
                ArmedActionButton(
                  label = "DETACH TO LAYER",
                  accent = true,
                  onClick = {
                    onDetachShadowToLayer(activeShadow.id)
                    previewTick++
                  },
                  testTag = "fp_shadow_detach_btn",
                )
              }

              FpSlider("Direction", activeShadow.directionDeg, 0f, 360f, "${activeShadow.directionDeg.roundToInt()}°") { v -> patch { it.copy(directionDeg = v) } }
              FpSlider("Projection Length", activeShadow.projectionLength, 0f, 320f, "${activeShadow.projectionLength.roundToInt()} px") { v -> patch { it.copy(projectionLength = v) } }
              FpSlider("Offset X", activeShadow.offsetX, -160f, 160f, "${activeShadow.offsetX.roundToInt()} px") { v -> patch { it.copy(offsetX = v) } }
              FpSlider("Offset Y", activeShadow.offsetY, -160f, 160f, "${activeShadow.offsetY.roundToInt()} px") { v -> patch { it.copy(offsetY = v) } }
              FpSlider("Blur", activeShadow.blurRadiusPx, 0f, 72f, "${activeShadow.blurRadiusPx.roundToInt()} px") { v -> patch { it.copy(blurRadiusPx = v) } }
              FpSlider("Spread", activeShadow.spreadPx, -20f, 30f, "${activeShadow.spreadPx.roundToInt()} px") { v -> patch { it.copy(spreadPx = v) } }
              FpSlider("Opacity", activeShadow.opacity, 0f, 1f, "${(activeShadow.opacity * 100).roundToInt()}%") { v -> patch { it.copy(opacity = v) } }
              FpSlider("Scale X", activeShadow.scaleX, 0.3f, 2.2f, "${"%.2f".format(activeShadow.scaleX)}") { v -> patch { it.copy(scaleX = v) } }
              FpSlider("Scale Y", activeShadow.scaleY, 0.3f, 2.2f, "${"%.2f".format(activeShadow.scaleY)}") { v -> patch { it.copy(scaleY = v) } }
              FpSlider("Skew X", activeShadow.skewXDeg, -60f, 60f, "${activeShadow.skewXDeg.roundToInt()}°") { v -> patch { it.copy(skewXDeg = v) } }
              FpSlider("Perspective", activeShadow.perspective, -0.5f, 0.5f, "${"%.2f".format(activeShadow.perspective)}") { v -> patch { it.copy(perspective = v) } }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(28.dp))
    }
    }
  }
}

@Composable
private fun FpSlider(
  label: String,
  value: Float,
  min: Float,
  max: Float,
  display: String,
  onChange: (Float) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp))
      Text(display, style = type.style(TypographyRole.NUMERICAL).copy(color = Color(wc.textPrimary), fontSize = 11.sp))
    }
    Slider(value = value.coerceIn(min, max), onValueChange = onChange, valueRange = min..max)
  }
}
