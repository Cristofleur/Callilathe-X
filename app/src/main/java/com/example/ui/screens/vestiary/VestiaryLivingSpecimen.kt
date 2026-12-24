package com.example.ui.screens.vestiary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.SemanticColorTokens
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TransitionStyle
import com.example.domain.model.TypographyRole
import com.example.domain.model.Wardrobe
import com.example.domain.vestiary.VestiaryEngine
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphIcon
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.LocalVestiaryTypeface
import com.example.ui.theme.VestiaryTextureLayer
import com.example.ui.theme.resolveVestiaryFontFamily

/**
 * Living Specimen — full interactive specimen sheet presenting every typography role,
 * semantic swatch, contrast pair, all 29 glyphs, texture surfaces, UI controls,
 * and transition test under the currently displayed wardrobe.
 */
@Composable
fun VestiaryLivingSpecimenDialog(
  wardrobe: Wardrobe,
  onDismiss: () -> Unit,
) {
  val c = wardrobe.colors
  val typefaceResolver = LocalVestiaryTypeface.current
  val audit = remember(wardrobe.colors, wardrobe.textures) { VestiaryEngine.auditWardrobeContrast(wardrobe) }
  var sampleText by remember { mutableStateOf("CALLILATHE · Applied Vanity 018") }
  var sampleSwitch by remember { mutableStateOf(true) }
  var sampleSlider by remember { mutableFloatStateOf(64f) }
  var showMotionDemo by remember { mutableStateOf(true) }

  val motionDuration = when {
    wardrobe.atmospherics.reducedMotion || wardrobe.atmospherics.transitionStyle == TransitionStyle.INSTANT -> 0
    wardrobe.atmospherics.transitionStyle == TransitionStyle.SILK_FADE -> 420
    else -> 160
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    containerColor = Color(c.background),
    modifier = Modifier.fillMaxWidth(0.95f).testTag("vestiary_living_specimen_dialog"),
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "LIVING SPECIMEN · ${wardrobe.name.uppercase()}",
          fontFamily = BodoniModaFamily,
          fontSize = 17.sp,
          letterSpacing = 1.6.sp,
          color = Color(c.textPrimary),
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onDismiss) {
          Text("CLOSE", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.accentPrimary))
        }
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().height(540.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = sampleText,
          onValueChange = { sampleText = it },
          label = { Text("Live Specimen Phrase", fontFamily = DmMonoFamily, fontSize = 9.sp) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        // 1. All 9 Typography Roles
        SectionLabel("9 TYPOGRAPHY ROLES")
        TypographyRole.entries.forEach { role ->
          val spec = wardrobe.typography[role]
          val fam = resolveVestiaryFontFamily(spec, DmSansFamily, typefaceResolver)
          val sz = (spec?.fontSizeSp ?: role.defaultSizeSp).coerceIn(9f, 30f)
          Surface(color = Color(c.panel), border = BorderStroke(1.dp, Color(c.line)), shape = RoundedCornerShape(3.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(8.dp)) {
              Text("${role.label.uppercase()} · ${sz.toInt()}sp · ${spec?.bundledFamily ?: role.defaultFamily}", fontFamily = DmMonoFamily, fontSize = 8.sp, color = Color(c.accentSecondary))
              Text(
                text = if (spec?.uppercase == true) sampleText.uppercase() else sampleText,
                fontFamily = fam,
                fontSize = sz.sp,
                fontStyle = if (spec?.italic == true) FontStyle.Italic else FontStyle.Normal,
                fontWeight = if ((spec?.weight ?: 400f) >= 600f) FontWeight.SemiBold else FontWeight.Normal,
                letterSpacing = (spec?.letterSpacingSp ?: role.defaultTrackingSp).sp,
                color = Color(c.textPrimary),
              )
            }
          }
        }

        ArmedStarDivider()

        // 2. All 17 Semantic Color Tokens
        SectionLabel("17 SEMANTIC CHROMATIC TOKENS")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          SemanticColorTokens.EDITABLE_ROLES.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              pair.forEach { (key, label) ->
                val argb = c.getByRole(key)
                Row(
                  modifier = Modifier.weight(1f).background(Color(c.panel), RoundedCornerShape(3.dp)).border(1.dp, Color(c.line), RoundedCornerShape(3.dp)).padding(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(modifier = Modifier.size(22.dp).background(Color(argb), RoundedCornerShape(2.dp)).border(1.dp, Color(c.line), RoundedCornerShape(2.dp)))
                  Spacer(Modifier.width(6.dp))
                  Column {
                    Text(label, fontFamily = DmSansFamily, fontSize = 10.sp, color = Color(c.textPrimary))
                    Text(VestiaryEngine.formatColorHex(argb), fontFamily = DmMonoFamily, fontSize = 8.sp, color = Color(c.textSecondary))
                  }
                }
              }
            }
          }
        }

        // 3. Contrast Matrix
        SectionLabel("CONTRAST PROOFING MATRIX")
        audit.forEach { item ->
          val badge = if (item.passesAA) Color(c.success) else if (item.passesAALarge) Color(c.warning) else Color(c.danger)
          Row(
            modifier = Modifier.fillMaxWidth().background(Color(item.effectiveBackgroundArgb), RoundedCornerShape(3.dp)).border(1.dp, Color(c.line), RoundedCornerShape(3.dp)).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(item.pairName, fontFamily = DmSansFamily, fontSize = 11.sp, color = Color(item.foregroundArgb), modifier = Modifier.weight(1f))
            Text("${String.format(java.util.Locale.US, "%.2f", item.ratio)}:1", fontFamily = DmMonoFamily, fontSize = 10.sp, color = badge)
          }
        }

        // 4. All 29 Glyphs
        SectionLabel("ALL 29 CUSTOMIZABLE GLYPHS")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedGlyph.entries.chunked(5).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              row.forEach { glyph ->
                val isOverridden = glyph.name in wardrobe.glyphOverrides
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier.weight(1f).background(Color(c.panel), RoundedCornerShape(3.dp)).border(1.dp, if (isOverridden) Color(c.accentPrimary) else Color(c.line), RoundedCornerShape(3.dp)).padding(6.dp),
                ) {
                  ArmedGlyphIcon(glyph, tint = Color(c.textPrimary), iconSize = 18.dp)
                  Text(glyph.name.take(6), fontFamily = DmMonoFamily, fontSize = 7.sp, color = if (isOverridden) Color(c.accentPrimary) else Color(c.textSecondary))
                }
              }
            }
          }
        }

        // 5. Surface Material Samples
        SectionLabel("SURFACE MATERIAL SLOTS")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          SurfaceTextureSlot.entries.forEach { slot ->
            val tex = wardrobe.textures[slot]
            Box(
              modifier = Modifier.size(72.dp).background(Color(c.panel), RoundedCornerShape(3.dp)).border(1.dp, Color(c.line), RoundedCornerShape(3.dp)),
              contentAlignment = Alignment.BottomStart,
            ) {
              VestiaryTextureLayer(tex, modifier = Modifier.matchParentSize())
              Text(slot.label.uppercase(), fontFamily = DmMonoFamily, fontSize = 8.sp, color = Color(c.textPrimary), modifier = Modifier.padding(4.dp))
            }
          }
        }

        // 6. Controls & Motion Specimen
        SectionLabel("INTERACTIVE CONTROLS & MOTION")
        Surface(color = Color(c.panel), border = BorderStroke(1.dp, Color(c.line)), shape = RoundedCornerShape(3.dp), modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("Sample Toggle", fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
              Switch(checked = sampleSwitch, onCheckedChange = { sampleSwitch = it })
            }
            ParameterSliderRow("SPECIMEN SLIDER", sampleSlider, 0f..100f, "${sampleSlider.toInt()}%", onValueChange = { sampleSlider = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ArmedActionButton("MOTION TEST (${wardrobe.atmospherics.transitionStyle.label.uppercase()})", onClick = { showMotionDemo = !showMotionDemo })
            }
            AnimatedVisibility(
              visible = showMotionDemo,
              enter = fadeIn(tween(motionDuration)),
              exit = fadeOut(tween(motionDuration)),
            ) {
              Surface(color = Color(c.accentPrimary).copy(alpha = 0.2f), border = BorderStroke(1.dp, Color(c.accentPrimary)), shape = RoundedCornerShape(3.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Transition: ${motionDuration}ms · Reduced Motion: ${if (wardrobe.atmospherics.reducedMotion) "ON" else "OFF"}", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textPrimary), modifier = Modifier.padding(8.dp))
              }
            }
          }
        }
      }
    },
    confirmButton = {},
  )
}
