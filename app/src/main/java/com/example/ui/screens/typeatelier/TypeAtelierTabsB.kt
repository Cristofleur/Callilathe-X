package com.example.ui.screens.typeatelier

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.IntentionalOverlapNote
import com.example.domain.model.KerningPair
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.MetamorphosisSpec
import com.example.domain.model.OpticalProofMode
import com.example.domain.model.SharedLightRig
import com.example.domain.model.TypeAtelierProject
import com.example.domain.typeatelier.TrueTypeFontCompiler
import com.example.domain.typeatelier.TypeAtelierEngine
import com.example.ui.components.ArmedActionButton
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import com.example.domain.model.TypographyRole
import kotlin.math.roundToInt

/**
 * M5.4 (Optical Chamber), M5.5 (Metamorphosis), M5.7 (Illuminated Alphabet), and M5.8 (Font Forge).
 */
@Composable
internal fun OpticalChamberTabContent(
  project: TypeAtelierProject,
  onUpdateProject: (TypeAtelierProject) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current

  var activeWord by remember { mutableStateOf(project.proofStrings.firstOrNull() ?: "CALLILATHE") }
  var proofMode by remember { mutableStateOf(OpticalProofMode.SILHOUETTE) }
  var selectedPairIdx by remember { mutableStateOf(0) }

  val proofBitmap =
    remember(activeWord, proofMode, project) {
      TypeAtelierEngine.renderProofBitmap(
        word = activeWord,
        project = project,
        mode = proofMode,
        previousVersion = project.versions.lastOrNull(),
      )
    }
  DisposableEffect(proofBitmap) {
    onDispose { if (!proofBitmap.isRecycled) proofBitmap.recycle() }
  }

  val collisions = remember(activeWord, project) { TypeAtelierEngine.detectCollisionWarnings(activeWord, project) }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("OPTICAL PROOF CHAMBER", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        project.proofStrings.forEach { w ->
          ArmedActionButton(label = w, selected = w == activeWord, onClick = { activeWord = w })
        }
      }
      AtelierInputRow("Proof Word", activeWord, { activeWord = it.uppercase() }, "CALLILATHE")
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OpticalProofMode.entries.forEach { m ->
          ArmedActionButton(label = m.label.uppercase(), selected = m == proofMode, onClick = { proofMode = m })
        }
      }
      Image(
        bitmap = proofBitmap.asImageBitmap(),
        contentDescription = "Optical proof for $activeWord",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().height(150.dp).background(Color(wc.stage)).border(1.dp, Color(wc.line)),
      )

      if (collisions.isEmpty()) {
        Text("No unexpected glyph overlaps detected.", style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(0xFF9AC8C0))
      } else {
        collisions.forEach { col ->
          Row(
            modifier = Modifier.fillMaxWidth().background(Color(wc.stage)).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = if (col.isIntentional) "${col.leftGlyph}/${col.rightGlyph} overlap ${col.overlapUnits}u (Documented)" else "COLLISION: ${col.leftGlyph}/${col.rightGlyph} (${col.overlapUnits}u)",
              style = typeRoles.style(TypographyRole.NUMERICAL),
              color = if (col.isIntentional) Color(0xFFD6A860) else Color(0xFFD66082),
              modifier = Modifier.weight(1f),
            )
            if (!col.isIntentional) {
              ArmedActionButton(
                label = "MARK INTENTIONAL",
                onClick = {
                  val note = IntentionalOverlapNote(col.pairKey, "Intentional optical tuck")
                  onUpdateProject(project.copy(intentionalOverlaps = project.intentionalOverlaps + note))
                },
              )
            }
          }
        }
      }

      if (project.kerningPairs.isNotEmpty()) {
        val pair = project.kerningPairs[selectedPairIdx.coerceIn(0, project.kerningPairs.lastIndex)]
        Text("KERNING PAIRS", style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          project.kerningPairs.forEachIndexed { idx, kp ->
            val lName = project.glyphs.firstOrNull { it.key == kp.leftKey }?.glyphName ?: kp.leftKey
            val rName = project.glyphs.firstOrNull { it.key == kp.rightKey }?.glyphName ?: kp.rightKey
            ArmedActionButton(
              label = "$lName$rName ${kp.kernUnits}",
              selected = idx == selectedPairIdx,
              onClick = { selectedPairIdx = idx },
            )
          }
        }
        MetricSlider("Kern", pair.kernUnits.toFloat(), -160f..120f) { v ->
          val nextPairs =
            project.kerningPairs.mapIndexed { idx, kp ->
              if (idx == selectedPairIdx) kp.copy(kernUnits = v.roundToInt()) else kp
            }
          onUpdateProject(project.copy(kerningPairs = nextPairs))
        }
      }
    }
  }
}

@Composable
internal fun MetamorphosisTabContent(
  project: TypeAtelierProject,
  onUpdateProject: (TypeAtelierProject) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current

  var draft by remember(project.metamorphosis) { mutableStateOf(project.metamorphosis) }
  val previewProject = remember(project, draft) { project.copy(metamorphosis = draft) }
  val previewBmp =
    remember(previewProject) {
      TypeAtelierEngine.renderProofBitmap("CALLILATHE", previewProject, OpticalProofMode.SILHOUETTE, widthPx = 960, heightPx = 260)
    }
  DisposableEffect(previewBmp) {
    onDispose { if (!previewBmp.isRecycled) previewBmp.recycle() }
  }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("TYPOGRAPHIC METAMORPHOSIS", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      Text(
        MetamorphosisSpec.HONEST_STATIC_DISCLOSURE,
        style = typeRoles.style(TypographyRole.ANNOTATION),
        color = Color(0xFFD6A860),
      )
      Image(
        bitmap = previewBmp.asImageBitmap(),
        contentDescription = "Metamorphosis preview",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().height(120.dp).background(Color(wc.stage)).border(1.dp, Color(wc.line)),
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Width ${"%.2f".format(draft.widthScale)}×", style = typeRoles.style(TypographyRole.NUMERICAL), color = Color(wc.textSecondary))
        Slider(value = draft.widthScale, onValueChange = { draft = draft.copy(widthScale = it) }, valueRange = 0.7f..1.4f, modifier = Modifier.weight(1f))
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Slant ${draft.slantDeg.roundToInt()}°", style = typeRoles.style(TypographyRole.NUMERICAL), color = Color(wc.textSecondary))
        Slider(value = draft.slantDeg, onValueChange = { draft = draft.copy(slantDeg = it) }, valueRange = -18f..18f, modifier = Modifier.weight(1f))
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Weight ${draft.weightDelta.roundToInt()}", style = typeRoles.style(TypographyRole.NUMERICAL), color = Color(wc.textSecondary))
        Slider(value = draft.weightDelta, onValueChange = { draft = draft.copy(weightDelta = it) }, valueRange = -18f..28f, modifier = Modifier.weight(1f))
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Contrast ${"%.2f".format(draft.contrastRatio)}", style = typeRoles.style(TypographyRole.NUMERICAL), color = Color(wc.textSecondary))
        Slider(value = draft.contrastRatio, onValueChange = { draft = draft.copy(contrastRatio = it) }, valueRange = 0.7f..1.8f, modifier = Modifier.weight(1f))
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Ornament ${"%.2f".format(draft.ornamentScale)}×", style = typeRoles.style(TypographyRole.NUMERICAL), color = Color(wc.textSecondary))
        Slider(value = draft.ornamentScale, onValueChange = { draft = draft.copy(ornamentScale = it) }, valueRange = 0.6f..1.6f, modifier = Modifier.weight(1f))
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ArmedActionButton(
          label = "ACCEPT VARIATION",
          onClick = {
            val accepted = draft.copy(accepted = true, label = "Morph ${project.metamorphosisHistory.size + 1}")
            onUpdateProject(
              project.copy(
                metamorphosis = accepted,
                metamorphosisHistory = project.metamorphosisHistory + accepted,
              )
            )
          },
          testTag = "morph_accept_button",
        )
        ArmedActionButton(
          label = "REVERT NEUTRAL",
          onClick = {
            val neutral = MetamorphosisSpec()
            draft = neutral
            onUpdateProject(project.copy(metamorphosis = neutral))
          },
        )
      }
    }
  }
}

@Composable
internal fun IlluminatedAlphabetTabContent(
  project: TypeAtelierProject,
  materialRecipes: List<MaterialRecipe>,
  sharedLight: SharedLightRig,
  onExportIlluminatedPng: (word: String, recipe: MaterialRecipe, continuous: Boolean, worldLocked: Boolean) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current

  var word by remember { mutableStateOf("CALLILATHE") }
  var selectedRecipeId by remember(materialRecipes) { mutableStateOf(materialRecipes.firstOrNull()?.id) }
  var continuous by remember { mutableStateOf(true) }
  var worldLocked by remember { mutableStateOf(false) }

  val activeRecipe = materialRecipes.firstOrNull { it.id == selectedRecipeId } ?: materialRecipes.firstOrNull()
  val previewBmp: Bitmap? =
    remember(word, activeRecipe, sharedLight, continuous, worldLocked, project) {
      activeRecipe?.let {
        TypeAtelierEngine.renderIlluminatedArtwork(
          word = word,
          project = project,
          recipe = it,
          light = sharedLight,
          continuousAcrossWord = continuous,
          worldLocked = worldLocked,
          widthPx = 960,
          heightPx = 320,
        )
      }
    }
  DisposableEffect(previewBmp) {
    onDispose { if (previewBmp != null && !previewBmp.isRecycled) previewBmp.recycle() }
  }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("THE ILLUMINATED ALPHABET (M4 MATERIALS)", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      Text(
        "Exports high-res transparent PNG lettering artwork independently of static .ttf binaries.",
        style = typeRoles.style(TypographyRole.ANNOTATION),
        color = Color(wc.textSecondary),
      )
      AtelierInputRow("Word", word, { word = it.uppercase() }, "CALLILATHE")
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        materialRecipes.forEach { rec ->
          ArmedActionButton(
            label = rec.name.uppercase(),
            selected = rec.id == activeRecipe?.id,
            onClick = { selectedRecipeId = rec.id },
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ArmedActionButton(
          label = if (continuous) "FILL: CONTINUOUS" else "FILL: PER-GLYPH",
          selected = continuous,
          onClick = { continuous = !continuous },
        )
        ArmedActionButton(
          label = if (worldLocked) "WORLD LOCKED" else "FOLLOW OBJECT",
          selected = worldLocked,
          onClick = { worldLocked = !worldLocked },
        )
      }
      previewBmp?.let { bmp ->
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = "Illuminated lettering preview",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxWidth().height(150.dp).background(Color(wc.stage)).border(1.dp, Color(wc.line)),
        )
      }
      ArmedActionButton(
        label = "EXPORT TRANSPARENT PNG ARTWORK",
        enabled = activeRecipe != null,
        onClick = {
          activeRecipe?.let { onExportIlluminatedPng(word, it, continuous, worldLocked) }
        },
        testTag = "illuminated_export_png_button",
      )
    }
  }
}

@Composable
internal fun FontForgeTabContent(
  project: TypeAtelierProject,
  isBusy: Boolean,
  onCompileAndReimportTtf: (uniqueSuffix: String?) -> Unit,
  onExportHandoffScript: () -> Unit,
  onApplyExportedFontToCanvas: () -> Unit,
  onRestoreVersion: (versionId: String) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current

  val validation = remember(project) { TrueTypeFontCompiler.validateProject(project) }
  var versionSuffix by remember { mutableStateOf("v${project.versionCounter}") }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, if (validation.canExportTtf) Color(0xFF9AC8C0) else Color(0xFFD66082)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("THE FONT FORGE (STATIC .TTF COMPILER)", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      Text(
        "Validation: ${if (validation.canExportTtf) "READY FOR EXPORT" else "BLOCKED"} · ${validation.glyphCount} glyphs · ${validation.contourCount} contours · ${validation.issues.size} notice(s)",
        style = typeRoles.style(TypographyRole.NUMERICAL),
        color = if (validation.canExportTtf) Color(0xFF9AC8C0) else Color(0xFFD66082),
      )
      validation.issues.take(6).forEach { issue ->
        Text(
          "[${issue.severity}] ${issue.glyphName}: ${issue.message}",
          style = typeRoles.style(TypographyRole.ANNOTATION),
          color = if (issue.severity == "ERROR") Color(0xFFD66082) else Color(0xFFD6A860),
        )
      }
      AtelierInputRow("Version Tag", versionSuffix, { versionSuffix = it }, "v${project.versionCounter}")
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ArmedActionButton(
          label = "COMPILE & RE-IMPORT .TTF",
          enabled = validation.canExportTtf && !isBusy,
          onClick = { onCompileAndReimportTtf(versionSuffix.ifBlank { null }) },
          testTag = "forge_compile_ttf_button",
        )
        ArmedActionButton(
          label = "APPLY TO CANVAS",
          enabled = project.exports.isNotEmpty(),
          onClick = onApplyExportedFontToCanvas,
          testTag = "forge_apply_canvas_button",
        )
        ArmedActionButton(
          label = "EXPORT FONTTOOLS SCRIPT",
          onClick = onExportHandoffScript,
          testTag = "forge_export_handoff_button",
        )
      }
    }
  }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text("EXPORT HISTORY (${project.exports.size})", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      if (project.exports.isEmpty()) {
        Text("No static .ttf exports compiled yet.", style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary))
      } else {
        project.exports.reversed().forEach { exp ->
          Column(modifier = Modifier.fillMaxWidth().background(Color(wc.stage)).padding(8.dp)) {
            Text(
              "${exp.familyName} (${exp.versionTag}) · ${exp.byteSize} bytes · ${exp.glyphCount} glyphs",
              style = typeRoles.style(TypographyRole.BODY),
              color = Color(wc.textPrimary),
            )
            Text(
              exp.independentVerifyNote,
              style = typeRoles.style(TypographyRole.ANNOTATION),
              color = if (exp.independentVerifyPassed) Color(0xFF9AC8C0) else Color(0xFFD6A860),
            )
          }
        }
      }
    }
  }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text("VERSION ARCHIVE (${project.versions.size})", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      project.versions.reversed().forEach { ver ->
        Row(
          modifier = Modifier.fillMaxWidth().background(Color(wc.stage)).padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            ver.label,
            style = typeRoles.style(TypographyRole.BODY),
            color = Color(wc.textPrimary),
            modifier = Modifier.weight(1f),
          )
          ArmedActionButton(
            label = "RESTORE",
            onClick = { onRestoreVersion(ver.id) },
            testTag = "forge_restore_${ver.versionNumber}",
          )
        }
      }
    }
  }
}
