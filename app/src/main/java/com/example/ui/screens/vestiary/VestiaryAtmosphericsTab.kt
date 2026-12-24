package com.example.ui.screens.vestiary

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AuntieMameConfig
import com.example.domain.model.AuntieMameMode
import com.example.domain.model.AuntieMameRule
import com.example.domain.model.TransitionStyle
import com.example.domain.model.VestiaryState
import com.example.domain.model.Wardrobe
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * M2.4 — Atmospherics & Reincarnation:
 * Audio/haptics/transitions/battery/ornament, Auntie Mame Protocol (Friday 3:17 AM/PM, safe boundaries, preview/veto),
 * Variation Generator, Seamstress selective inheritance, Chameleon photo interior builder, and Neutral Light proofing.
 */
@Composable
fun VestiaryAtmosphericsTab(
  state: VestiaryState,
  isProtected: Boolean,
  onMutateWardrobe: (String, (Wardrobe) -> Wardrobe) -> Unit,
  onUpdateAuntieMame: ((AuntieMameConfig) -> AuntieMameConfig) -> Unit,
  onTriggerMameTestNow: () -> Unit,
  onToggleNeutralLightLock: () -> Unit,
  onGenerateSeededVariation: (Long, Float, Boolean, Boolean) -> Unit,
  onApplyVariationCandidate: (Wardrobe) -> Unit = {},
  onClearEntranceOnly: () -> Unit = {},
  onSeamstressInherit: (String, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
  onChameleonFromPhoto: (Uri) -> Unit,
  onImportAudio: (Uri, Boolean) -> Unit = { _, _ -> },
  onTestPlayAudio: (Boolean) -> Unit = {},
  onClearAudio: (Boolean) -> Unit = {},
) {
  val w = state.displayedWardrobe
  val c = w.colors
  val atm = w.atmospherics
  val mame = state.auntieMame

  var seed by remember { mutableStateOf(317L) }
  var varStrength by remember { mutableFloatStateOf(0.45f) }
  var lockType by remember { mutableStateOf(true) }
  var lockTex by remember { mutableStateOf(true) }

  var seamSourceId by remember { mutableStateOf(state.wardrobes.firstOrNull { it.id != w.id }?.id ?: w.id) }
  var inhColors by remember { mutableStateOf(true) }
  var inhType by remember { mutableStateOf(false) }
  var inhTex by remember { mutableStateOf(false) }
  var inhEnt by remember { mutableStateOf(false) }
  var inhAtm by remember { mutableStateOf(false) }
  var inhCh by remember { mutableStateOf(false) }

  val chameleonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) onChameleonFromPhoto(uri)
  }
  var pendingAudioIsEntrance by remember { mutableStateOf(true) }
  val audioImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) onImportAudio(uri, pendingAudioIsEntrance)
  }

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // ── Neutral Light Proofing ──
    SectionLabel("NEUTRAL LIGHT PROOFING (UI ONLY)")
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, if (state.neutralLight.isActive) Color(c.warning) else Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Strips all decorative color & texture from UI chrome without modifying artwork pixels, viewport, undo history, or exports.", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(
            label = if (state.neutralLight.locked) "UNLOCK NEUTRAL LIGHT" else "LOCK NEUTRAL LIGHT",
            selected = state.neutralLight.locked,
            onClick = onToggleNeutralLightLock,
            testTag = "vestiary_tab_neutral_lock",
          )
        }
      }
    }

    // ── Atmospherics ──
    SectionLabel("ATMOSPHERICS & MOTION · M2.4")
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ParameterSliderRow("ORNAMENT INTENSITY", atm.ornamentIntensity * 100f, 0f..100f, "${(atm.ornamentIntensity * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Ornament intensity") { it.copy(atmospherics = it.atmospherics.copy(ornamentIntensity = v / 100f)) }
        })
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TransitionStyle.entries.forEach { ts ->
            ArmedActionButton(
              label = ts.label.uppercase(),
              selected = atm.transitionStyle == ts,
              enabled = !isProtected,
              onClick = { onMutateWardrobe("Transition") { it.copy(atmospherics = it.atmospherics.copy(transitionStyle = ts)) } },
            )
          }
        }
        AtmToggle("Confirmation Sound (Local)", atm.confirmSoundEnabled, !isProtected) { v -> onMutateWardrobe("Confirm sound") { it.copy(atmospherics = it.atmospherics.copy(confirmSoundEnabled = v)) } }
        ParameterSliderRow("CONFIRM VOLUME", atm.confirmSoundVolume * 100f, 0f..100f, "${(atm.confirmSoundVolume * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Confirm volume") { it.copy(atmospherics = it.atmospherics.copy(confirmSoundVolume = v / 100f)) }
        })
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(label = if (atm.confirmSoundAssetSha256 != null) "REPLACE CLIP" else "IMPORT CLIP", enabled = !isProtected, onClick = {
            pendingAudioIsEntrance = false
            audioImportLauncher.launch(arrayOf("audio/*"))
          })
          ArmedActionButton(label = "TEST", onClick = { onTestPlayAudio(false) })
          if (atm.confirmSoundAssetSha256 != null) {
            ArmedActionButton(label = "CLEAR", enabled = !isProtected, onClick = { onClearAudio(false) })
          }
        }
        AtmToggle("Entrance Sound (Local)", atm.entranceSoundEnabled, !isProtected) { v -> onMutateWardrobe("Entrance sound") { it.copy(atmospherics = it.atmospherics.copy(entranceSoundEnabled = v)) } }
        ParameterSliderRow("ENTRANCE VOLUME", atm.entranceSoundVolume * 100f, 0f..100f, "${(atm.entranceSoundVolume * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Entrance volume") { it.copy(atmospherics = it.atmospherics.copy(entranceSoundVolume = v / 100f)) }
        })
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(label = if (atm.entranceSoundAssetSha256 != null) "REPLACE CLIP" else "IMPORT CLIP", enabled = !isProtected, onClick = {
            pendingAudioIsEntrance = true
            audioImportLauncher.launch(arrayOf("audio/*"))
          })
          ArmedActionButton(label = "TEST", onClick = { onTestPlayAudio(true) })
          if (atm.entranceSoundAssetSha256 != null) {
            ArmedActionButton(label = "CLEAR", enabled = !isProtected, onClick = { onClearAudio(true) })
          }
        }
        AtmToggle("Haptics", atm.hapticsEnabled, !isProtected) { v -> onMutateWardrobe("Haptics") { it.copy(atmospherics = it.atmospherics.copy(hapticsEnabled = v)) } }
        AtmToggle("Reduced Motion", atm.reducedMotion, !isProtected) { v -> onMutateWardrobe("Reduced motion") { it.copy(atmospherics = it.atmospherics.copy(reducedMotion = v)) } }
        AtmToggle("Battery-Conscious Rendering", atm.batteryConsciousRendering, !isProtected) { v -> onMutateWardrobe("Battery mode") { it.copy(atmospherics = it.atmospherics.copy(batteryConsciousRendering = v)) } }
      }
    }

    // ── Auntie Mame Protocol ──
    SectionLabel("AUNTIE MAME PROTOCOL (SAFE BOUNDARIES ONLY)")
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth().testTag("vestiary_auntie_mame_panel"),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Evaluates on studio open or safe session boundaries — never during strokes, color sampling, proofing, or export. No background scheduler needed.", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          AuntieMameMode.entries.forEach { mode ->
            ArmedActionButton(
              label = mode.label.uppercase(),
              selected = mame.mode == mode,
              onClick = { onUpdateAuntieMame { it.copy(mode = mode) } },
            )
          }
        }
        AtmToggle("Require Preview & Veto", mame.requirePreviewVeto, true) { v -> onUpdateAuntieMame { it.copy(requirePreviewVeto = v) } }

        if (state.activeEntranceOnlyWardrobeId != null) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Entrance-only dressing active", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.warning), modifier = Modifier.weight(1f))
            ArmedActionButton(label = "CLEAR", onClick = onClearEntranceOnly)
          }
        }

        if (mame.mode == AuntieMameMode.NEXT_LAUNCH) {
          Text("Next-Launch Wardrobe:", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.accentSecondary))
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.wardrobes.forEach { target ->
              ArmedActionButton(label = target.name.uppercase(), selected = mame.nextLaunchWardrobeId == target.id, onClick = { onUpdateAuntieMame { it.copy(nextLaunchWardrobeId = target.id) } })
            }
          }
        }

        if (mame.mode == AuntieMameMode.ENTRANCE_ONLY) {
          Text("Entrance-Only Wardrobe (Threshold Only):", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.accentSecondary))
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.wardrobes.forEach { target ->
              ArmedActionButton(label = target.name.uppercase(), selected = mame.entranceOnlyWardrobeId == target.id, onClick = { onUpdateAuntieMame { it.copy(entranceOnlyWardrobeId = target.id) } })
            }
          }
        }

        // Full multi-rule scheduler editor (no background worker; evaluated at launch/safe boundaries)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(
            label = "+ ADD RULE",
            onClick = {
              val defaultW = state.wardrobes.firstOrNull { it.id != state.activeWardrobeId }?.id ?: state.wardrobes.first().id
              onUpdateAuntieMame { cfg ->
                cfg.copy(
                  rules = cfg.rules + AuntieMameRule(
                    label = "Rule ${cfg.rules.size + 1}",
                    wardrobeId = defaultW,
                    daysOfWeek = setOf(Calendar.FRIDAY),
                    hour12 = 3,
                    minute = 17,
                    isPm = true,
                  ),
                )
              }
            },
          )
          ArmedActionButton(label = "TEST PREVIEW", onClick = onTriggerMameTestNow)
        }

        val rulesToShow = if (mame.rules.isEmpty()) listOf(
          AuntieMameRule(id = "rule_friday_317", label = "Friday Salon", wardrobeId = state.wardrobes.first().id, daysOfWeek = setOf(Calendar.FRIDAY), hour12 = 3, minute = 17, isPm = true),
        ) else mame.rules

        val dayPairs = listOf(Calendar.SUNDAY to "SU", Calendar.MONDAY to "MO", Calendar.TUESDAY to "TU", Calendar.WEDNESDAY to "WE", Calendar.THURSDAY to "TH", Calendar.FRIDAY to "FR", Calendar.SATURDAY to "SA")

        rulesToShow.forEachIndexed { idx, rule ->
          fun replaceRule(updated: AuntieMameRule) {
            onUpdateAuntieMame { cfg ->
              val base = if (cfg.rules.isEmpty()) listOf(rule) else cfg.rules
              cfg.copy(rules = base.mapIndexed { i, r -> if (i == idx) updated else r })
            }
          }
          Surface(color = Color(c.stage), shape = RoundedCornerShape(3.dp), border = BorderStroke(1.dp, Color(c.line)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${rule.label} · ${rule.hour12}:${"%02d".format(rule.minute)} ${if (rule.isPm) "PM" else "AM"}", fontFamily = DmMonoFamily, fontSize = 11.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
                Switch(checked = rule.enabled, onCheckedChange = { en -> replaceRule(rule.copy(enabled = en)) })
              }
              Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                dayPairs.forEach { (calDay, lbl) ->
                  val active = calDay in rule.daysOfWeek
                  ArmedActionButton(label = lbl, selected = active, onClick = {
                    val nextDays = if (active && rule.daysOfWeek.size > 1) rule.daysOfWeek - calDay else rule.daysOfWeek + calDay
                    replaceRule(rule.copy(daysOfWeek = nextDays))
                  })
                }
              }
              Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ArmedActionButton(label = "H−", onClick = { replaceRule(rule.copy(hour12 = if (rule.hour12 <= 1) 12 else rule.hour12 - 1)) })
                ArmedActionButton(label = "H+", onClick = { replaceRule(rule.copy(hour12 = if (rule.hour12 >= 12) 1 else rule.hour12 + 1)) })
                ArmedActionButton(label = "M−", onClick = { replaceRule(rule.copy(minute = (rule.minute + 59) % 60)) })
                ArmedActionButton(label = "M+", onClick = { replaceRule(rule.copy(minute = (rule.minute + 1) % 60)) })
                ArmedActionButton(label = "AM", selected = !rule.isPm, onClick = { replaceRule(rule.copy(isPm = false)) })
                ArmedActionButton(label = "PM", selected = rule.isPm, onClick = { replaceRule(rule.copy(isPm = true)) })
                if (mame.rules.size > 1) {
                  ArmedActionButton(label = "DEL", onClick = { onUpdateAuntieMame { cfg -> cfg.copy(rules = cfg.rules.filterIndexed { i, _ -> i != idx }) } })
                }
              }
              Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.wardrobes.forEach { target ->
                  ArmedActionButton(label = target.name.take(12).uppercase(), selected = rule.wardrobeId == target.id, onClick = { replaceRule(rule.copy(wardrobeId = target.id)) })
                }
              }
            }
          }
        }
        Text("Surprise Collection:", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.accentSecondary))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          state.wardrobes.forEach { candidate ->
            val inCol = candidate.id in mame.selectedCollectionIds
            ArmedActionButton(
              label = (if (inCol) "✓ " else "") + candidate.name.uppercase(),
              selected = inCol,
              onClick = {
                onUpdateAuntieMame { cfg ->
                  val next = if (inCol) cfg.selectedCollectionIds - candidate.id else cfg.selectedCollectionIds + candidate.id
                  cfg.copy(selectedCollectionIds = next)
                }
              },
            )
          }
        }
      }
    }

    // ── Seeded Variation Generator ──
    SectionLabel("SEEDED VARIATION GENERATOR")
    Surface(color = Color(c.panel), border = BorderStroke(1.dp, Color(c.line)), shape = RoundedCornerShape(3.dp), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ParameterSliderRow("STRENGTH", varStrength * 100f, 10f..100f, "${(varStrength * 100f).roundToInt()}%", onValueChange = { varStrength = it / 100f })
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(label = if (lockType) "✓ LOCK TYPE" else "UNLOCK TYPE", selected = lockType, onClick = { lockType = !lockType })
          ArmedActionButton(label = if (lockTex) "✓ LOCK TEX" else "UNLOCK TEX", selected = lockTex, onClick = { lockTex = !lockTex })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(label = "SEED +1", onClick = { seed += 1 })
          ArmedActionButton(
            label = "GENERATE STRIP",
            accent = true,
            onClick = { onGenerateSeededVariation(seed, varStrength, lockType, lockTex) },
            testTag = "vestiary_generate_variation",
          )
        }
        if (state.lastVariationCandidates.isNotEmpty()) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.lastVariationCandidates.forEach { cand ->
              ArmedActionButton(
                label = "TRY ${cand.name.takeLast(9).uppercase()}",
                selected = state.fittingRoomWardrobeId == cand.id,
                onClick = { onApplyVariationCandidate(cand) },
              )
            }
          }
        }
      }
    }

    // ── Seamstress (Selective Inheritance) ──
    SectionLabel("SEAMSTRESS · SELECTIVE INHERITANCE")
    Surface(color = Color(c.panel), border = BorderStroke(1.dp, Color(c.line)), shape = RoundedCornerShape(3.dp), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          state.wardrobes.filter { it.id != w.id }.forEach { src ->
            ArmedActionButton(label = src.name.uppercase(), selected = seamSourceId == src.id, onClick = { seamSourceId = src.id })
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton("COLORS", selected = inhColors, onClick = { inhColors = !inhColors })
          ArmedActionButton("TYPE", selected = inhType, onClick = { inhType = !inhType })
          ArmedActionButton("TEXTURES", selected = inhTex, onClick = { inhTex = !inhTex })
          ArmedActionButton("ENTRANCE", selected = inhEnt, onClick = { inhEnt = !inhEnt })
          ArmedActionButton("ATMOSPHERICS", selected = inhAtm, onClick = { inhAtm = !inhAtm })
          ArmedActionButton("CHAMBERS", selected = inhCh, onClick = { inhCh = !inhCh })
        }
        ArmedActionButton(
          label = if (isProtected) "DUPLICATE TARGET FIRST" else "INHERIT SELECTED INTO ${w.name.uppercase()}",
          enabled = !isProtected,
          onClick = { onSeamstressInherit(seamSourceId, inhColors, inhType, inhTex, inhEnt, inhAtm, inhCh) },
        )
      }
    }

    // ── Chameleon (Photo-Derived Interior) ──
    SectionLabel("CHAMELEON · BUILD FROM PHOTOGRAPH")
    ArmedActionButton(
      label = "NEW FROM PHOTOGRAPH",
      accent = true,
      onClick = { chameleonLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
      testTag = "vestiary_chameleon_button",
    )
  }
}

@Composable
private fun AtmToggle(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Text(label, fontFamily = DmSansFamily, fontSize = 12.sp, modifier = Modifier.weight(1f))
    Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
  }
}
