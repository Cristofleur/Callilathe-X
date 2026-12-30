package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.math.AlignMode
import com.example.domain.math.LayerGeometry
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CropInsets
import com.example.domain.model.DocumentCodec
import com.example.domain.model.GradientDirection
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.LayerClipShape
import com.example.domain.model.LayerEffectStack
import com.example.domain.model.LayerItem
import com.example.domain.model.MaterialTileSettings
import com.example.domain.model.NamedPalette
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import com.example.ui.TransformSubTab
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedGlyphIcon
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import kotlin.math.roundToInt

@Composable
fun TransformControlBay(
  doc: CompositionDocument,
  subTab: TransformSubTab,
  onSelectSubTab: (TransformSubTab) -> Unit,
  onUpdateLayer: (String, (LayerItem) -> LayerItem) -> Unit,
  onUpdateCrop: (CropInsets) -> Unit,
  onToggleSnapToCanvas: () -> Unit,
  onFitLayer: (Boolean) -> Unit,
  onCenterLayer: () -> Unit,
) {
  val selected = doc.selectedLayer

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TransformSubTab.entries.forEach { tab ->
        val isSel = tab == subTab
        Surface(
          onClick = { onSelectSubTab(tab) },
          shape = RoundedCornerShape(3.dp),
          color = if (isSel) ArmedElegancePalette.Aubergine.copy(alpha = 0.6f) else ArmedElegancePalette.PanelElevated,
          border = BorderStroke(1.dp, if (isSel) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
          modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("transform_tab_${tab.name.lowercase()}"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
              text = tab.name,
              fontFamily = DmMonoFamily,
              fontSize = 10.sp,
              letterSpacing = 1.1.sp,
              color = if (isSel) ArmedElegancePalette.Ivory else ArmedElegancePalette.Platinum,
            )
          }
        }
      }
    }

    if (selected == null) {
      Text(
        text = stringResource(R.string.bay_no_layer_selected),
        fontFamily = DmSansFamily,
        fontSize = 13.sp,
        color = ArmedElegancePalette.Platinum.copy(alpha = 0.8f),
      )
      return@Column
    }

    when (subTab) {
      TransformSubTab.POSITION -> {
        var cx by remember(selected.id, selected.centerX) { mutableFloatStateOf(selected.centerX) }
        var cy by remember(selected.id, selected.centerY) { mutableFloatStateOf(selected.centerY) }
        ParameterSliderRow(
          label = "CENTER X",
          value = cx,
          range = (-doc.widthPx * 0.5f)..(doc.widthPx * 1.5f),
          valueText = "${cx.roundToInt()} px",
          onValueChange = { cx = it },
          onChangeFinished = {
            onUpdateLayer("Move X") { l -> LayerGeometry.translateLayer(l, cx - l.centerX, 0f) }
          },
          onReset = { onUpdateLayer("Center X") { l -> LayerGeometry.translateLayer(l, doc.widthPx / 2f - l.centerX, 0f) } },
        )
        ParameterSliderRow(
          label = "CENTER Y",
          value = cy,
          range = (-doc.heightPx * 0.5f)..(doc.heightPx * 1.5f),
          valueText = "${cy.roundToInt()} px",
          onValueChange = { cy = it },
          onChangeFinished = {
            onUpdateLayer("Move Y") { l -> LayerGeometry.translateLayer(l, 0f, cy - l.centerY) }
          },
          onReset = { onUpdateLayer("Center Y") { l -> LayerGeometry.translateLayer(l, 0f, doc.heightPx / 2f - l.centerY) } },
        )
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(label = "SNAP: ${if (doc.snapToCanvas) "ON" else "OFF"}", selected = doc.snapToCanvas, onClick = onToggleSnapToCanvas)
          ArmedActionButton(label = "FIT 90%", onClick = { onFitLayer(false) }, testTag = "transform_fit_button")
          ArmedActionButton(label = "FILL 100%", onClick = { onFitLayer(true) }, testTag = "transform_fill_button")
          ArmedActionButton(label = "CENTER", onClick = onCenterLayer, testTag = "transform_center_button")
        }
      }

      TransformSubTab.SIZE -> {
        val currentW = selected.visibleWidth
        val currentH = selected.visibleHeight
        var widthDraft by remember(selected.id, currentW) { mutableFloatStateOf(currentW) }
        var heightDraft by remember(selected.id, currentH) { mutableFloatStateOf(currentH) }
        ParameterSliderRow(
          label = if (selected is TextLayer) "BOX WIDTH" else "WIDTH",
          value = widthDraft,
          range = if (selected is TextLayer) 1f..maxOf(doc.widthPx * 4f, currentW) else 80f..(doc.widthPx * 1.6f),
          valueText = "${widthDraft.roundToInt()} px",
          onValueChange = { widthDraft = it },
          onChangeFinished = {
            onUpdateLayer("Resize width") { l ->
              when (l) {
                is ImageLayer -> {
                  val ratio = l.visibleWidth / l.visibleHeight.coerceAtLeast(1f)
                  LayerGeometry.resizeImageVisible(l, widthDraft, (widthDraft / ratio).coerceAtLeast(24f))
                }
                is TextLayer -> l.copy(boxWidth = widthDraft, autoWidth = false)
                is ShapeLayer -> l.copy(width = widthDraft)
              }
            }
          },
        )
        if (selected is ShapeLayer) {
          ParameterSliderRow(
            label = "HEIGHT",
            value = heightDraft,
            range = 40f..(doc.heightPx * 1.6f),
            valueText = "${heightDraft.roundToInt()} px",
            onValueChange = { heightDraft = it },
            onChangeFinished = {
              onUpdateLayer("Resize height") { l -> if (l is ShapeLayer) l.copy(height = heightDraft) else l }
            },
          )
        }
        var opacityDraft by remember(selected.id, selected.opacity) { mutableFloatStateOf(selected.opacity * 100f) }
        ParameterSliderRow(
          label = "OPACITY",
          value = opacityDraft,
          range = 5f..100f,
          valueText = "${opacityDraft.roundToInt()}%",
          onValueChange = { opacityDraft = it },
          onChangeFinished = {
            val op = (opacityDraft / 100f).coerceIn(0.05f, 1f)
            onUpdateLayer("Opacity") { l ->
              when (l) {
                is ImageLayer -> l.copy(opacity = op)
                is TextLayer -> l.copy(opacity = op)
                is ShapeLayer -> l.copy(opacity = op)
              }
            }
          },
        )
      }

      TransformSubTab.ROTATE -> {
        var rot by remember(selected.id, selected.rotationDeg) { mutableFloatStateOf(selected.rotationDeg) }
        var skew by remember(selected.id, selected.effects.skewXDeg) { mutableFloatStateOf(selected.effects.skewXDeg) }
        ParameterSliderRow(
          label = "ROTATION",
          value = rot,
          range = -180f..180f,
          valueText = "${rot.roundToInt()}°",
          onValueChange = { rot = it },
          onChangeFinished = {
            onUpdateLayer("Rotate") { l ->
              when (l) {
                is ImageLayer -> l.copy(rotationDeg = rot)
                is TextLayer -> l.copy(rotationDeg = rot)
                is ShapeLayer -> l.copy(rotationDeg = rot)
              }
            }
          },
          onReset = {
            onUpdateLayer("Reset rotation") { l ->
              when (l) {
                is ImageLayer -> l.copy(rotationDeg = 0f)
                is TextLayer -> l.copy(rotationDeg = 0f)
                is ShapeLayer -> l.copy(rotationDeg = 0f)
              }
            }
          },
        )
        ParameterSliderRow(
          label = "SKEW X",
          value = skew,
          range = -45f..45f,
          valueText = "${skew.roundToInt()}°",
          onValueChange = { skew = it },
          onChangeFinished = {
            onUpdateLayer("Skew") { l ->
              val fx = l.effects.copy(skewXDeg = skew)
              when (l) {
                is ImageLayer -> l.copy(effects = fx)
                is TextLayer -> l.copy(effects = fx)
                is ShapeLayer -> l.copy(effects = fx)
              }
            }
          },
        )
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(label = "-90°", onClick = {
            onUpdateLayer("Rotate -90°") { l ->
              val r = l.rotationDeg - 90f
              when (l) {
                is ImageLayer -> l.copy(rotationDeg = r)
                is TextLayer -> l.copy(rotationDeg = r)
                is ShapeLayer -> l.copy(rotationDeg = r)
              }
            }
          })
          ArmedActionButton(label = "+90°", onClick = {
            onUpdateLayer("Rotate +90°") { l ->
              val r = l.rotationDeg + 90f
              when (l) {
                is ImageLayer -> l.copy(rotationDeg = r)
                is TextLayer -> l.copy(rotationDeg = r)
                is ShapeLayer -> l.copy(rotationDeg = r)
              }
            }
          })
          ArmedActionButton(
            label = "FLIP H",
            selected = selected.effects.flipX,
            onClick = {
              onUpdateLayer("Flip H") { l ->
                val fx = l.effects.copy(flipX = !l.effects.flipX)
                when (l) {
                  is ImageLayer -> l.copy(effects = fx)
                  is TextLayer -> l.copy(effects = fx)
                  is ShapeLayer -> l.copy(effects = fx)
                }
              }
            },
          )
          ArmedActionButton(
            label = "FLIP V",
            selected = selected.effects.flipY,
            onClick = {
              onUpdateLayer("Flip V") { l ->
                val fx = l.effects.copy(flipY = !l.effects.flipY)
                when (l) {
                  is ImageLayer -> l.copy(effects = fx)
                  is TextLayer -> l.copy(effects = fx)
                  is ShapeLayer -> l.copy(effects = fx)
                }
              }
            },
          )
        }
      }

      TransformSubTab.CROP -> {
        val img = selected as? ImageLayer
        if (img == null) {
          Text(
            text = stringResource(R.string.bay_crop_images_only),
            fontFamily = DmSansFamily,
            fontSize = 13.sp,
            color = ArmedElegancePalette.Platinum.copy(alpha = 0.8f),
          )
        } else {
          var l by remember(img.id, img.crop) { mutableFloatStateOf(img.crop.left * 100f) }
          var t by remember(img.id, img.crop) { mutableFloatStateOf(img.crop.top * 100f) }
          var r by remember(img.id, img.crop) { mutableFloatStateOf(img.crop.right * 100f) }
          var b by remember(img.id, img.crop) { mutableFloatStateOf(img.crop.bottom * 100f) }
          ParameterSliderRow("LEFT CROP", l, 0f..80f, "${l.roundToInt()}%", { l = it }, { onUpdateCrop(CropInsets(l / 100f, t / 100f, r / 100f, b / 100f)) })
          ParameterSliderRow("TOP CROP", t, 0f..80f, "${t.roundToInt()}%", { t = it }, { onUpdateCrop(CropInsets(l / 100f, t / 100f, r / 100f, b / 100f)) })
          ParameterSliderRow("RIGHT CROP", r, 0f..80f, "${r.roundToInt()}%", { r = it }, { onUpdateCrop(CropInsets(l / 100f, t / 100f, r / 100f, b / 100f)) })
          ParameterSliderRow("BOTTOM CROP", b, 0f..80f, "${b.roundToInt()}%", { b = it }, { onUpdateCrop(CropInsets(l / 100f, t / 100f, r / 100f, b / 100f)) })
          ArmedActionButton(label = "RESET CROP", onClick = { onUpdateCrop(CropInsets()) })
        }
      }
    }
  }
}

@Composable
fun BlendEffectsControlBay(
  doc: CompositionDocument,
  palettes: List<NamedPalette>,
  onUpdateLayer: (String, (LayerItem) -> LayerItem) -> Unit,
) {
  val selected = doc.selectedLayer
  var colorDialogTarget by remember { mutableStateOf<String?>(null) }

  if (selected == null) {
    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
      Text(stringResource(R.string.bay_no_layer_selected), color = ArmedElegancePalette.Platinum, fontFamily = DmSansFamily)
    }
    return
  }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SectionLabel("16 BLEND MODES")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      LayerBlendMode.entries.forEach { mode ->
        ArmedActionButton(
          label = mode.displayName.uppercase(),
          selected = selected.blendMode == mode,
          onClick = {
            onUpdateLayer("Blend: ${mode.displayName}") { l ->
              when (l) {
                is ImageLayer -> l.copy(blendMode = mode)
                is TextLayer -> l.copy(blendMode = mode)
                is ShapeLayer -> l.copy(blendMode = mode)
              }
            }
          },
          testTag = "blend_${mode.name.lowercase()}",
        )
      }
    }

    var op by remember(selected.id, selected.opacity) { mutableFloatStateOf(selected.opacity * 100f) }
    ParameterSliderRow(
      label = "OPACITY",
      value = op,
      range = 0f..100f,
      valueText = "${op.roundToInt()}%",
      onValueChange = { op = it },
      onChangeFinished = {
        val v = (op / 100f).coerceIn(0f, 1f)
        onUpdateLayer("Opacity") { l ->
          when (l) {
            is ImageLayer -> l.copy(opacity = v)
            is TextLayer -> l.copy(opacity = v)
            is ShapeLayer -> l.copy(opacity = v)
          }
        }
      },
    )

    SectionLabel("CLIP SHAPE & VECTOR TRIM")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      LayerClipShape.entries.forEach { cs ->
        ArmedActionButton(
          label = cs.label.uppercase(),
          selected = selected.effects.clipShape == cs,
          onClick = {
            onUpdateLayer("Clip ${cs.label}") { l ->
              val fx = l.effects.copy(clipShape = cs)
              when (l) {
                is ImageLayer -> l.copy(effects = fx)
                is TextLayer -> l.copy(effects = fx)
                is ShapeLayer -> l.copy(effects = fx)
              }
            }
          },
        )
      }
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      GradientDirection.entries.forEach { gd ->
        ArmedActionButton(
          label = "GRAD: ${gd.label.uppercase()}",
          selected = selected.effects.gradient == gd,
          onClick = {
            onUpdateLayer("Gradient ${gd.label}") { l ->
              val fx = l.effects.copy(gradient = gd)
              when (l) {
                is ImageLayer -> l.copy(effects = fx)
                is TextLayer -> l.copy(effects = fx)
                is ShapeLayer -> l.copy(effects = fx)
              }
            }
          },
        )
      }
    }

    var strokeW by remember(selected.id, selected.effects.strokeWidthPx) { mutableFloatStateOf(selected.effects.strokeWidthPx) }
    ParameterSliderRow(
      label = "STROKE WIDTH",
      value = strokeW,
      range = 0f..32f,
      valueText = "${strokeW.roundToInt()} px",
      onValueChange = { strokeW = it },
      onChangeFinished = {
        onUpdateLayer("Stroke") { l ->
          val fx = l.effects.copy(strokeWidthPx = strokeW)
          when (l) {
            is ImageLayer -> l.copy(effects = fx)
            is TextLayer -> l.copy(effects = fx)
            is ShapeLayer -> l.copy(effects = fx)
          }
        }
      },
    )

    var shadowBlur by remember(selected.id, selected.effects.shadowBlurPx) { mutableFloatStateOf(selected.effects.shadowBlurPx) }
    ParameterSliderRow(
      label = "SHADOW BLUR",
      value = shadowBlur,
      range = 0f..64f,
      valueText = "${shadowBlur.roundToInt()} px",
      onValueChange = { shadowBlur = it },
      onChangeFinished = {
        onUpdateLayer("Shadow") { l ->
          val fx = l.effects.copy(shadowBlurPx = shadowBlur, shadowOffsetY = if (shadowBlur > 0.5f && l.effects.shadowOffsetY == 0f) 10f else l.effects.shadowOffsetY)
          when (l) {
            is ImageLayer -> l.copy(effects = fx)
            is TextLayer -> l.copy(effects = fx)
            is ShapeLayer -> l.copy(effects = fx)
          }
        }
      },
    )

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      if (selected is ShapeLayer) {
        InkSwatchButton("FILL INK", selected.fillArgb, { colorDialogTarget = "shapeFill" })
      }
      InkSwatchButton("GRADIENT 2", selected.effects.secondaryColorArgb, { colorDialogTarget = "secondary" })
      InkSwatchButton("STROKE INK", selected.effects.strokeColorArgb, { colorDialogTarget = "stroke" })
      InkSwatchButton("SHADOW INK", selected.effects.shadowColorArgb, { colorDialogTarget = "shadow" })
    }
  }

  colorDialogTarget?.let { target ->
    val init =
      when (target) {
        "shapeFill" -> (selected as? ShapeLayer)?.fillArgb ?: 0xFF39234F.toInt()
        "secondary" -> selected.effects.secondaryColorArgb
        "stroke" -> selected.effects.strokeColorArgb
        else -> selected.effects.shadowColorArgb
      }
    ArmedColorPickerDialog(
      title = "SELECT INK",
      initialArgb = init,
      palettes = palettes,
      onDismiss = { colorDialogTarget = null },
      onConfirm = { picked ->
        colorDialogTarget = null
        onUpdateLayer("Ink update") { l ->
          when (target) {
            "shapeFill" -> if (l is ShapeLayer) l.copy(fillArgb = picked) else l
            "secondary" -> {
              val fx = l.effects.copy(secondaryColorArgb = picked)
              when (l) {
                is ImageLayer -> l.copy(effects = fx)
                is TextLayer -> l.copy(effects = fx)
                is ShapeLayer -> l.copy(effects = fx)
              }
            }
            "stroke" -> {
              val fx = l.effects.copy(strokeColorArgb = picked)
              when (l) {
                is ImageLayer -> l.copy(effects = fx)
                is TextLayer -> l.copy(effects = fx)
                is ShapeLayer -> l.copy(effects = fx)
              }
            }
            else -> {
              val fx = l.effects.copy(shadowColorArgb = picked)
              when (l) {
                is ImageLayer -> l.copy(effects = fx)
                is TextLayer -> l.copy(effects = fx)
                is ShapeLayer -> l.copy(effects = fx)
              }
            }
          }
        }
      },
    )
  }
}

@Composable
fun LayersControlBay(
  doc: CompositionDocument,
  effectStacks: List<LayerEffectStack>,
  resolvePreviewBitmap: (String) -> Bitmap?,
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
  onMoveLayer: (String, Int) -> Unit,
  onToggleVisibility: (String) -> Unit,
  onToggleLock: (String) -> Unit,
  onDuplicateLayer: (String) -> Unit,
  onRenameLayer: (String, String) -> Unit,
  onDeleteLayer: (String) -> Unit,
) {
  var renameTarget by remember { mutableStateOf<LayerItem?>(null) }
  var renameDraft by remember { mutableStateOf("") }
  var showGroupDialog by remember { mutableStateOf(false) }
  var groupNameDraft by remember { mutableStateOf("Ornament Group") }
  var showStackDialog by remember { mutableStateOf(false) }
  var stackNameDraft by remember { mutableStateOf("Velvet Stack") }

  val reversedLayers = remember(doc.layers) { doc.layers.asReversed() }
  val multiCount = doc.effectiveSelectedIds().size
  val selectedImg = doc.selectedLayer as? ImageLayer

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Shape creation + Layer Sovereignty header
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ShapeKind.entries.forEach { sk ->
        ArmedActionButton(label = "+ ${sk.label.uppercase()}", onClick = { onAddShapeLayer(sk) }, testTag = "add_shape_${sk.name.lowercase()}")
      }
      if (selectedImg != null) {
        ArmedActionButton(label = "REPLACE IMG", onClick = { onReplaceImageLayer(selectedImg.id) }, accent = true)
      }
    }

    // Seamless Tile controls if ImageLayer selected
    if (selectedImg != null) {
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        ArmedActionButton(
          label = "TILE: ${if (selectedImg.tileSettings.isSeamlessTile) "ON" else "OFF"}",
          selected = selectedImg.tileSettings.isSeamlessTile,
          onClick = {
            onToggleTileSettings(
              selectedImg.id,
              selectedImg.tileSettings.copy(isSeamlessTile = !selectedImg.tileSettings.isSeamlessTile),
            )
          },
        )
        if (selectedImg.tileSettings.isSeamlessTile) {
          ArmedActionButton(label = "SCALE -", onClick = {
            onToggleTileSettings(selectedImg.id, selectedImg.tileSettings.copy(scale = (selectedImg.tileSettings.scale - 0.25f).coerceIn(0.25f, 6f)))
          })
          ArmedActionButton(label = "SCALE +", onClick = {
            onToggleTileSettings(selectedImg.id, selectedImg.tileSettings.copy(scale = (selectedImg.tileSettings.scale + 0.25f).coerceIn(0.25f, 6f)))
          })
          ArmedActionButton(label = "ROT 15°", onClick = {
            onToggleTileSettings(selectedImg.id, selectedImg.tileSettings.copy(rotationDeg = (selectedImg.tileSettings.rotationDeg + 15f) % 360f))
          })
        }
      }
    }

    // Multi-select Group / Align / Collective Controls
    if (multiCount >= 2) {
      SectionLabel("SOVEREIGNTY ($multiCount SELECTED)")
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ArmedActionButton(label = "GROUP", onClick = { showGroupDialog = true })
        ArmedActionButton(label = "UNGROUP", onClick = onUngroupSelected)
        ArmedActionButton(label = "LEFT", onClick = { onAlignDistribute(AlignMode.LEFT) })
        ArmedActionButton(label = "CX", onClick = { onAlignDistribute(AlignMode.CENTER_X) })
        ArmedActionButton(label = "RIGHT", onClick = { onAlignDistribute(AlignMode.RIGHT) })
        ArmedActionButton(label = "TOP", onClick = { onAlignDistribute(AlignMode.TOP) })
        ArmedActionButton(label = "CY", onClick = { onAlignDistribute(AlignMode.CENTER_Y) })
        ArmedActionButton(label = "BOTTOM", onClick = { onAlignDistribute(AlignMode.BOTTOM) })
        if (multiCount >= 3) {
          ArmedActionButton(label = "DIST X", onClick = { onAlignDistribute(AlignMode.DISTRIBUTE_X) })
          ArmedActionButton(label = "DIST Y", onClick = { onAlignDistribute(AlignMode.DISTRIBUTE_Y) })
        }
      }
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ArmedActionButton(label = "GRP SCALE 90%", onClick = { onCollectiveTransform(0f, 0f, 0.9f, 0f) })
        ArmedActionButton(label = "GRP SCALE 110%", onClick = { onCollectiveTransform(0f, 0f, 1.1f, 0f) })
        ArmedActionButton(label = "GRP ROT -15°", onClick = { onCollectiveTransform(0f, 0f, 1f, -15f) })
        ArmedActionButton(label = "GRP ROT +15°", onClick = { onCollectiveTransform(0f, 0f, 1f, 15f) })
      }
    }

    // Effect Stacks bar
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton(label = "SAVE STACK", onClick = { showStackDialog = true }, enabled = doc.selectedLayer != null)
      effectStacks.forEach { st ->
        ArmedActionButton(label = "APPLY: ${st.name.take(12)}", onClick = { onApplyEffectStack(st) })
      }
    }

    if (reversedLayers.isEmpty()) {
      Text(
        text = stringResource(R.string.layers_empty_hint),
        fontFamily = DmSansFamily,
        fontSize = 13.sp,
        color = ArmedElegancePalette.Platinum.copy(alpha = 0.8f),
      )
    } else {
      reversedLayers.forEach { layer ->
        val isSelected = layer.id == doc.selectedLayerId
        val isMulti = layer.id in doc.multiSelectedIds
        val thumb =
          if (layer is ImageLayer) {
            remember(layer.assetSha256) { resolvePreviewBitmap(layer.assetSha256)?.asImageBitmap() }
          } else null
        Surface(
          onClick = { onSelectLayer(layer.id) },
          shape = RoundedCornerShape(3.dp),
          color = if (isSelected) ArmedElegancePalette.Aubergine.copy(alpha = 0.55f) else ArmedElegancePalette.PanelElevated,
          border =
            BorderStroke(
              1.dp,
              when {
                isSelected -> ArmedElegancePalette.Active
                isMulti -> ArmedElegancePalette.Poison
                else -> ArmedElegancePalette.Line
              },
            ),
          modifier = Modifier.fillMaxWidth().testTag("layer_row_${layer.id}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ArmedGlyphButton(
              glyph = ArmedGlyph.CHECK,
              contentDescription = "Select multiple ${layer.name}",
              selected = isMulti,
              onClick = { onToggleMultiSelect(layer.id) },
            )
            Box(
              modifier =
                Modifier
                  .size(34.dp)
                  .background(ArmedElegancePalette.Stage, RoundedCornerShape(2.dp))
                  .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(2.dp)),
              contentAlignment = Alignment.Center,
            ) {
              if (thumb != null) {
                Image(bitmap = thumb, contentDescription = layer.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
              } else {
                ArmedGlyphIcon(
                  glyph = when (layer) {
                    is TextLayer -> ArmedGlyph.TEXT
                    is ShapeLayer -> ArmedGlyph.SHAPE
                    is ImageLayer -> ArmedGlyph.PHOTO
                  },
                  tint = ArmedElegancePalette.Ivory,
                  iconSize = 15.dp,
                )
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(
              modifier =
                Modifier
                  .weight(1f)
                  .defaultMinSize(minHeight = 48.dp)
                  .clickable {
                    renameTarget = layer
                    renameDraft = layer.name
                  },
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = layer.name,
                fontFamily = DmSansFamily,
                fontSize = 13.sp,
                color = ArmedElegancePalette.Ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val groupPrefix = layer.groupName?.let { "[$it] · " } ?: ""
              Text(
                text = "$groupPrefix${layer.blendMode.displayName} · ${(layer.opacity * 100f).roundToInt()}%",
                fontFamily = DmMonoFamily,
                fontSize = 9.sp,
                color = ArmedElegancePalette.Platinum.copy(alpha = 0.78f),
                maxLines = 1,
              )
            }
            ArmedGlyphButton(
              glyph = ArmedGlyph.EYE,
              contentDescription = "Toggle visibility",
              selected = layer.visible,
              onClick = { onToggleVisibility(layer.id) },
            )
            ArmedGlyphButton(
              glyph = ArmedGlyph.LOCK,
              contentDescription = "Toggle lock",
              selected = layer.locked,
              onClick = { onToggleLock(layer.id) },
            )
            ArmedGlyphButton(
              glyph = ArmedGlyph.DUPLICATE,
              contentDescription = "Duplicate layer",
              onClick = { onDuplicateLayer(layer.id) },
            )
            ArmedActionButton(label = "▲", onClick = { onMoveLayer(layer.id, +1) })
            ArmedActionButton(label = "▼", onClick = { onMoveLayer(layer.id, -1) })
            ArmedGlyphButton(
              glyph = ArmedGlyph.DELETE,
              contentDescription = "Delete layer",
              onClick = { onDeleteLayer(layer.id) },
            )
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("RENAME LAYER", color = ArmedElegancePalette.Ivory) },
      text = { OutlinedTextField(value = renameDraft, onValueChange = { renameDraft = it }, singleLine = true) },
      confirmButton = {
        TextButton(onClick = { onRenameLayer(target.id, renameDraft); renameTarget = null }) {
          Text("SAVE", color = ArmedElegancePalette.Active)
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) }
      },
    )
  }

  if (showGroupDialog) {
    AlertDialog(
      onDismissRequest = { showGroupDialog = false },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("GROUP SELECTED LAYERS", color = ArmedElegancePalette.Ivory) },
      text = { OutlinedTextField(value = groupNameDraft, onValueChange = { groupNameDraft = it }, singleLine = true) },
      confirmButton = {
        TextButton(onClick = { onGroupSelected(groupNameDraft); showGroupDialog = false }) {
          Text("GROUP", color = ArmedElegancePalette.Active)
        }
      },
      dismissButton = {
        TextButton(onClick = { showGroupDialog = false }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) }
      },
    )
  }

  if (showStackDialog) {
    AlertDialog(
      onDismissRequest = { showStackDialog = false },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("SAVE EFFECT STACK", color = ArmedElegancePalette.Ivory) },
      text = { OutlinedTextField(value = stackNameDraft, onValueChange = { stackNameDraft = it }, singleLine = true) },
      confirmButton = {
        TextButton(onClick = { onSaveEffectStack(stackNameDraft); showStackDialog = false }) {
          Text("SAVE", color = ArmedElegancePalette.Active)
        }
      },
      dismissButton = {
        TextButton(onClick = { showStackDialog = false }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) }
      },
    )
  }
}

private enum class ExportFormatTab(val label: String) {
  PNG("PNG"),
  JPG("JPG"),
  PROJECT("PROJECT JSON"),
}

@Composable
fun ExportControlBay(
  doc: CompositionDocument,
  isBusy: Boolean,
  onTriggerExportPng: (fileName: String, transparent: Boolean) -> Unit,
  onTriggerExportJpg: (fileName: String, quality: Int, matteArgb: Int) -> Unit,
  onTriggerExportProjectJson: (fileName: String) -> Unit,
  onOpenMultiplication: () -> Unit,
  onOpenProscenium: () -> Unit = {},
) {
  var formatTab by remember { mutableStateOf(ExportFormatTab.PNG) }
  var transparentExport by remember(doc.id, doc.isTransparent) { mutableStateOf(doc.isTransparent) }
  var jpgQuality by remember { mutableIntStateOf(92) }
  var matteArgb by remember { mutableIntStateOf(0xFF100D14.toInt()) }
  var showMattePicker by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ExportFormatTab.entries.forEach { tab ->
        ArmedActionButton(
          label = tab.label,
          selected = formatTab == tab,
          onClick = { formatTab = tab },
        )
      }
      ArmedActionButton(label = "MULTIPAGE / ZIP", onClick = onOpenMultiplication)
      ArmedActionButton(
        label = "PROSCENIUM",
        accent = true,
        onClick = onOpenProscenium,
        testTag = "export_open_proscenium",
      )
    }

    Text(
      text = "SOURCE OUTPUT: ${doc.widthPx} × ${doc.heightPx} PX · ${doc.layers.count { it.visible }} VISIBLE LAYERS",
      fontFamily = DmMonoFamily,
      fontSize = 11.sp,
      color = ArmedElegancePalette.Ivory,
    )

    when (formatTab) {
      ExportFormatTab.PNG -> {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
          Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.export_preserve_alpha), fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory)
            Text(
              text = if (transparentExport) stringResource(R.string.export_alpha_rgba) else stringResource(R.string.export_alpha_flattened),
              fontFamily = DmMonoFamily,
              fontSize = 10.sp,
              color = ArmedElegancePalette.Platinum.copy(alpha = 0.78f),
            )
          }
          Switch(
            checked = transparentExport,
            onCheckedChange = { transparentExport = it },
            colors = SwitchDefaults.colors(checkedThumbColor = ArmedElegancePalette.Ivory, checkedTrackColor = ArmedElegancePalette.Active),
            modifier = Modifier.testTag("export_transparency_switch"),
          )
        }
        Surface(
          onClick = { onTriggerExportPng(DocumentCodec.sanitizeFileName(doc.title, "png"), transparentExport) },
          enabled = !isBusy,
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Noir,
          border = BorderStroke(1.5.dp, ArmedElegancePalette.Magenta),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_png_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.export_cta_png), fontFamily = DmSansFamily, fontSize = 12.sp, letterSpacing = 1.8.sp, color = ArmedElegancePalette.Ivory)
          }
        }
      }

      ExportFormatTab.JPG -> {
        ParameterSliderRow(
          label = "JPG QUALITY",
          value = jpgQuality.toFloat(),
          range = 40f..100f,
          valueText = "$jpgQuality%",
          onValueChange = { jpgQuality = it.roundToInt() },
        )
        InkSwatchButton(label = "MATTE BACKGROUND", colorArgb = matteArgb, onClick = { showMattePicker = true })
        Surface(
          onClick = { onTriggerExportJpg(DocumentCodec.sanitizeFileName(doc.title, "jpg"), jpgQuality, matteArgb) },
          enabled = !isBusy,
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Noir,
          border = BorderStroke(1.5.dp, ArmedElegancePalette.Magenta),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_jpg_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text("EXPORT FULL-RES JPG", fontFamily = DmSansFamily, fontSize = 12.sp, letterSpacing = 1.8.sp, color = ArmedElegancePalette.Ivory)
          }
        }
      }

      ExportFormatTab.PROJECT -> {
        Text(
          text = "Saves editable Schema v2 JSON retaining all layers, Chromatic/Darkroom recipes, and typographic sorcery.",
          fontFamily = DmSansFamily,
          fontSize = 12.sp,
          color = ArmedElegancePalette.Platinum,
        )
        Surface(
          onClick = { onTriggerExportProjectJson(DocumentCodec.sanitizeFileName(doc.title, "json")) },
          enabled = !isBusy,
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Noir,
          border = BorderStroke(1.5.dp, ArmedElegancePalette.Magenta),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_json_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text("EXPORT PROJECT JSON", fontFamily = DmSansFamily, fontSize = 12.sp, letterSpacing = 1.8.sp, color = ArmedElegancePalette.Ivory)
          }
        }
      }
    }
  }

  if (showMattePicker) {
    ArmedColorPickerDialog(
      title = "JPG MATTE INK",
      initialArgb = matteArgb,
      onDismiss = { showMattePicker = false },
      onConfirm = { matteArgb = it; showMattePicker = false },
    )
  }
}
