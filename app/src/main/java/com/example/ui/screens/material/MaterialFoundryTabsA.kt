package com.example.ui.screens.material

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.dsp.MaterialFoundryEngine
import com.example.domain.model.MaterialLibraryState
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.MaterialRecipeCategory
import com.example.domain.model.MaterialRepeatMode
import com.example.domain.model.MaterialSourceKind
import com.example.domain.model.NormalizedRect
import com.example.domain.model.ProceduralMaterialKind
import com.example.domain.model.TypographyRole
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.InkSwatchButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun MaterialLibraryTabContent(
  library: MaterialLibraryState,
  activeRecipe: MaterialRecipe,
  onSelectRecipe: (String) -> Unit,
  onCreateProcedural: (String, MaterialRecipeCategory) -> Unit,
  onForkRecipe: (MaterialRecipe, String) -> Unit,
  onRenameRecipe: (String, String) -> Unit,
  onDeleteRecipe: (String) -> Unit,
  onCommitRevision: (String, String) -> Unit,
  onRestoreRevision: (String, String) -> Unit,
  onExportPackageZipUri: (Uri) -> Unit,
  onImportPackageUri: (Uri) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  var newName by remember { mutableStateOf("") }
  var revNote by remember { mutableStateOf("Study pass") }
  var authorNoteDraft by remember(activeRecipe.id) { mutableStateOf(activeRecipe.provenance.authorNote) }

  val exportZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
    if (uri != null) onExportPackageZipUri(uri)
  }
  val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) onImportPackageUri(uri)
  }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionLabel("MATERIAL RECIPES & STUDIES")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      library.recipes.forEach { rec ->
        ArmedActionButton(
          label = rec.name.uppercase(),
          selected = rec.id == activeRecipe.id,
          onClick = { onSelectRecipe(rec.id) },
          modifier = Modifier.testTag("mat_recipe_chip_${rec.id}"),
        )
      }
    }

    OutlinedTextField(
      value = newName,
      onValueChange = { newName = it },
      label = { Text("New / Fork / Rename title") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("mat_recipe_name_input"),
    )

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("NEW", onClick = {
        onCreateProcedural(newName.ifBlank { "Custom Material ${library.recipes.size + 1}" }, activeRecipe.category)
        newName = ""
      })
      ArmedActionButton("FORK VARIANT", accent = true, onClick = {
        onForkRecipe(activeRecipe, newName.ifBlank { "${activeRecipe.name} II" })
        newName = ""
      }, modifier = Modifier.testTag("mat_fork_recipe_button"))
      ArmedActionButton("RENAME", onClick = {
        if (newName.isNotBlank()) {
          onRenameRecipe(activeRecipe.id, newName.trim())
          newName = ""
        }
      })
      if (library.recipes.size > 1) {
        ArmedActionButton("DELETE", onClick = { onDeleteRecipe(activeRecipe.id) })
      }
    }

    Surface(
      shape = RoundedCornerShape(3.dp),
      color = Color(wc.panel),
      border = BorderStroke(1.dp, Color(wc.line)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("GENEALOGY & PROVENANCE", style = type.style(TypographyRole.HEADING), color = Color(wc.active), fontSize = 11.sp)
        Text("Source: ${activeRecipe.texture.sourceKind.label} · Category: ${activeRecipe.category.label}", style = type.style(TypographyRole.ANNOTATION), color = Color(wc.textPrimary), fontSize = 11.sp)
        activeRecipe.provenance.studyOrigin?.let {
          Text("Study: $it", style = type.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary), fontSize = 10.sp)
        }
        activeRecipe.provenance.parentRecipeName?.let {
          Text("Forked from: $it", style = type.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary), fontSize = 10.sp)
        }
        if (authorNoteDraft.isNotBlank()) {
          Text(authorNoteDraft, style = type.style(TypographyRole.BODY), color = Color(wc.textSecondary), fontSize = 11.sp)
        }
        Text(MaterialFoundryEngine.HONEST_MAPS_DISCLOSURE, style = type.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary).copy(alpha = 0.78f), fontSize = 10.sp)
      }
    }

    SectionLabel("PORTABLE PACKAGE (.ZIP) & REVISIONS")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("EXPORT ZIP", accent = true, onClick = {
        val safe = activeRecipe.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "material" }
        exportZipLauncher.launch("${safe}_m4.zip")
      }, modifier = Modifier.testTag("mat_export_zip_button"))
      ArmedActionButton("IMPORT ZIP / JSON", onClick = {
        importLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
      })
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlinedTextField(
        value = revNote,
        onValueChange = { revNote = it },
        label = { Text("Revision note") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      ArmedActionButton("SAVE REV", onClick = { onCommitRevision(activeRecipe.id, revNote.ifBlank { "Snapshot" }) })
    }

    if (activeRecipe.revisions.isNotEmpty()) {
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        activeRecipe.revisions.reversed().forEach { rev ->
          ArmedActionButton("↺ ${rev.label}", onClick = { onRestoreRevision(activeRecipe.id, rev.id) })
        }
      }
    }
  }
}

@Composable
fun MaterialCaptureTabContent(
  recipe: MaterialRecipe,
  compareRawSwatch: Boolean,
  onToggleCompareRaw: () -> Unit,
  onImportSwatchUri: (Uri) -> Unit,
  onUpdateRecipe: ((MaterialRecipe) -> MaterialRecipe) -> Unit,
  onPickColor: (String) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val cap = recipe.texture.capture
  val tex = recipe.texture

  val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) onImportSwatchUri(uri)
  }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionLabel("SWATCH SOURCE & CAPTURE")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("IMPORT PHOTO SWATCH", accent = true, onClick = {
        photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      }, modifier = Modifier.testTag("mat_import_swatch_button"))
      ArmedActionButton(
        "PROCEDURAL",
        selected = tex.sourceKind != MaterialSourceKind.CAPTURED_PHOTO,
        onClick = { onUpdateRecipe { it.copy(texture = it.texture.copy(sourceKind = MaterialSourceKind.PROCEDURAL)) } },
      )
      if (cap.sourceSha256 != null) {
        ArmedActionButton("COMPARE RAW", selected = compareRawSwatch, onClick = onToggleCompareRaw)
      }
    }

    if (tex.sourceKind == MaterialSourceKind.CAPTURED_PHOTO && cap.sourceSha256 != null) {
      Text(
        "Original preserved: ${cap.originalFileName ?: cap.sourceSha256.take(12)} · SHA ${cap.sourceSha256.take(10)}",
        style = type.style(TypographyRole.ANNOTATION),
        color = Color(wc.textSecondary),
        fontSize = 10.sp,
      )
      SectionLabel("PERSPECTIVE RECTIFICATION (4-CORNER)")
      ParameterSliderRow("TOP-LEFT X", cap.quadTlX, 0f..0.4f, "${"%.2f".format(cap.quadTlX)}", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(capture = it.texture.capture.copy(quadTlX = v))) }
      })
      ParameterSliderRow("TOP-RIGHT X", cap.quadTrX, 0.6f..1f, "${"%.2f".format(cap.quadTrX)}", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(capture = it.texture.capture.copy(quadTrX = v))) }
      })
      ParameterSliderRow("BOTTOM-LEFT X", cap.quadBlX, 0f..0.4f, "${"%.2f".format(cap.quadBlX)}", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(capture = it.texture.capture.copy(quadBlX = v))) }
      })
      ParameterSliderRow("BOTTOM-RIGHT X", cap.quadBrX, 0.6f..1f, "${"%.2f".format(cap.quadBrX)}", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(capture = it.texture.capture.copy(quadBrX = v))) }
      })
      val inset = cap.cropRect.left
      ParameterSliderRow("CROP INSET", inset, 0f..0.3f, "${(inset * 100f).roundToInt()}%", { v ->
        onUpdateRecipe {
          it.copy(
            texture = it.texture.copy(
              capture = it.texture.capture.copy(cropRect = NormalizedRect(v, v, 1f - v, 1f - v).clamped()),
            ),
          )
        }
      })
      SectionLabel("UNEVEN-LIGHTING REMOVAL & RULER")
      ParameterSliderRow("FLATTEN LIGHTING", cap.flattenLightingStrength * 100f, 0f..100f, "${(cap.flattenLightingStrength * 100f).roundToInt()}%", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(capture = it.texture.capture.copy(flattenLightingStrength = v / 100f))) }
      })
      ParameterSliderRow("RULER (MM / TILE)", cap.rulerMmPerTile ?: 50f, 5f..500f, "${(cap.rulerMmPerTile ?: 50f).roundToInt()} mm", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(capture = it.texture.capture.copy(rulerMmPerTile = v))) }
      })
      ArmedActionButton("RESET RECTIFICATION", onClick = {
        onUpdateRecipe {
          it.copy(
            texture = it.texture.copy(
              capture = it.texture.capture.copy(
                quadTlX = 0f, quadTlY = 0f, quadTrX = 1f, quadTrY = 0f,
                quadBrX = 1f, quadBrY = 1f, quadBlX = 0f, quadBlY = 1f,
                cropRect = NormalizedRect(0f, 0f, 1f, 1f),
                flattenLightingStrength = 0f,
              ),
            ),
          )
        }
      })
    } else {
      SectionLabel("PROCEDURAL SURFACE BASE")
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProceduralMaterialKind.entries.forEach { k ->
          ArmedActionButton(k.label.uppercase(), selected = tex.proceduralKind == k, onClick = {
            onUpdateRecipe { it.copy(texture = it.texture.copy(proceduralKind = k, sourceKind = MaterialSourceKind.PROCEDURAL)) }
          })
        }
      }
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InkSwatchButton("GROUND", tex.groundArgb, { onPickColor("ground") })
        InkSwatchButton("SURFACE", tex.surfaceArgb, { onPickColor("surface") })
        InkSwatchButton("ACCENT", tex.accentArgb, { onPickColor("accent") })
      }
      ParameterSliderRow("DETAIL SCALE", tex.detailScale, 4f..48f, "${tex.detailScale.roundToInt()}", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(detailScale = v)) }
      })
      ParameterSliderRow("INTENSITY", tex.intensityPercent, 10f..100f, "${tex.intensityPercent.roundToInt()}%", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(intensityPercent = v)) }
      })
      ParameterSliderRow("FIBER DENSITY", tex.fiberDensity * 100f, 0f..100f, "${(tex.fiberDensity * 100f).roundToInt()}%", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(fiberDensity = v / 100f)) }
      })
      ParameterSliderRow("TWO-SCALE PITTING", tex.pittingAmount * 100f, 0f..100f, "${(tex.pittingAmount * 100f).roundToInt()}%", { v ->
        onUpdateRecipe { it.copy(texture = it.texture.copy(pittingAmount = v / 100f)) }
      })
      ArmedActionButton("RANDOMIZE SEED (${tex.seed})", onClick = {
        onUpdateRecipe { it.copy(texture = it.texture.copy(seed = Random.nextInt(1, 99999))) }
      })
    }
  }
}

@Composable
fun MaterialRepeatTabContent(
  recipe: MaterialRecipe,
  secondaryScale: Boolean,
  onToggleSecondaryScale: () -> Unit,
  onUpdateRecipe: ((MaterialRecipe) -> MaterialRecipe) -> Unit,
) {
  val rep = recipe.texture.repeat
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionLabel("SEAMLESS TILING STRATEGY")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      MaterialRepeatMode.entries.forEach { mode ->
        ArmedActionButton(mode.label.uppercase(), selected = rep.mode == mode, onClick = {
          onUpdateRecipe { it.copy(texture = it.texture.copy(repeat = it.texture.repeat.copy(mode = mode))) }
        })
      }
    }
    ParameterSliderRow("WRAP OFFSET X", rep.offsetX, 0f..1f, "${(rep.offsetX * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(texture = it.texture.copy(repeat = it.texture.repeat.copy(offsetX = v))) }
    })
    ParameterSliderRow("WRAP OFFSET Y", rep.offsetY, 0f..1f, "${(rep.offsetY * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(texture = it.texture.copy(repeat = it.texture.repeat.copy(offsetY = v))) }
    })
    ParameterSliderRow("JOIN HEAL STRENGTH", rep.healStrength * 100f, 0f..100f, "${(rep.healStrength * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(texture = it.texture.copy(repeat = it.texture.repeat.copy(healStrength = v / 100f))) }
    })
    ParameterSliderRow("SEAM BAND WIDTH", rep.seamWidthFraction * 100f, 5f..35f, "${(rep.seamWidthFraction * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(texture = it.texture.copy(repeat = it.texture.repeat.copy(seamWidthFraction = v / 100f))) }
    })
    ArmedActionButton(
      label = if (secondaryScale) "PROOF SCALE: FINE (2×)" else "PROOF SCALE: PRIMARY (1×)",
      selected = secondaryScale,
      onClick = onToggleSecondaryScale,
    )
    ParameterSliderRow("EDGE SOFTNESS", recipe.edgeSoftness * 100f, 0f..35f, "${(recipe.edgeSoftness * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(edgeSoftness = v / 100f) }
    })
  }
}

@Composable
fun MaterialFinishTabContent(
  recipe: MaterialRecipe,
  onUpdateRecipe: ((MaterialRecipe) -> MaterialRecipe) -> Unit,
  onPickColor: (String) -> Unit,
) {
  val fin = recipe.finish
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionLabel("FINISH RESPONSE (SEPARATE FROM TEXTURE)")
    ParameterSliderRow("ROUGHNESS", fin.roughness * 100f, 5f..100f, "${(fin.roughness * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(roughness = v / 100f)) }
    })
    ParameterSliderRow("METALLIC SHEEN", fin.metallic * 100f, 0f..100f, "${(fin.metallic * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(metallic = v / 100f)) }
    })
    ParameterSliderRow("NAP ANGLE", fin.napAngleDeg, 0f..360f, "${fin.napAngleDeg.roundToInt()}°", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(napAngleDeg = v)) }
    })
    ParameterSliderRow("ANISOTROPY / VELVET", fin.anisotropy * 100f, 0f..100f, "${(fin.anisotropy * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(anisotropy = v / 100f)) }
    })
    ParameterSliderRow("RELIEF DEPTH (2D)", fin.reliefDepth * 100f, 0f..100f, "${(fin.reliefDepth * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(reliefDepth = v / 100f)) }
    })
    ParameterSliderRow("GLINT STRENGTH", fin.glintStrength * 100f, 0f..100f, "${(fin.glintStrength * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(glintStrength = v / 100f)) }
    })
    ParameterSliderRow("DETACHED GLINT OFFSET", fin.glintOffsetDeg, -180f..180f, "${fin.glintOffsetDeg.roundToInt()}°", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(glintOffsetDeg = v)) }
    })
    ParameterSliderRow("CONTOUR RIM (PEARL)", fin.rimStrength * 100f, 0f..100f, "${(fin.rimStrength * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(rimStrength = v / 100f)) }
    })
    ParameterSliderRow("RECESS OCCLUSION", fin.occlusionStrength * 100f, 0f..100f, "${(fin.occlusionStrength * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(occlusionStrength = v / 100f)) }
    })
    ParameterSliderRow("TARNISH IN RECESSES", fin.tarnishAmount * 100f, 0f..100f, "${(fin.tarnishAmount * 100f).roundToInt()}%", { v ->
      onUpdateRecipe { it.copy(finish = it.finish.copy(tarnishAmount = v / 100f)) }
    })
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      InkSwatchButton("RIM", fin.rimColorArgb, { onPickColor("rim") })
      InkSwatchButton("TARNISH", fin.tarnishColorArgb, { onPickColor("tarnish") })
      InkSwatchButton("POLISH", fin.polishColorArgb, { onPickColor("polish") })
      InkSwatchButton("SUBSTRATE", fin.chipSubstrateArgb, { onPickColor("chip") })
    }
  }
}
