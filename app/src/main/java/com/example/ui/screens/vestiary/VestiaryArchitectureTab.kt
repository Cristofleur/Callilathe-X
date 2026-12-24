package com.example.ui.screens.vestiary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ArtworkIdentityKit
import com.example.domain.model.InspectorPosition
import com.example.domain.model.OpeningDestination
import com.example.domain.model.SessionPreset
import com.example.domain.model.UiDensityMode
import com.example.domain.model.VestiaryState
import com.example.domain.model.WorkspaceHandedness
import com.example.domain.model.WorkspaceProfile
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily

/**
 * M2.3 — The Architecture:
 * Independent Workspace Profiles (toolbar order, pinning, handedness, density, button size, opening destination),
 * Artwork Identity Kits (strictly separate from UI wardrobes), and Session Presets with explicit switches.
 */
@Composable
fun VestiaryArchitectureTab(
  state: VestiaryState,
  onSelectWorkspace: (String) -> Unit,
  onDuplicateWorkspace: (String) -> Unit,
  onDeleteWorkspace: (String) -> Unit,
  onMutateWorkspace: ((WorkspaceProfile) -> WorkspaceProfile) -> Unit,
  onSelectIdentityKit: (String) -> Unit,
  onSaveIdentityKit: (ArtworkIdentityKit) -> Unit = {},
  onDuplicateIdentityKit: (ArtworkIdentityKit) -> Unit = {},
  onDeleteIdentityKit: (String) -> Unit = {},
  onSaveSessionPreset: (SessionPreset) -> Unit,
  onApplySessionPreset: (SessionPreset, Boolean, Boolean, Boolean) -> Unit,
  onDeleteSessionPreset: (String) -> Unit = {},
) {
  val c = state.displayedWardrobe.colors
  val ws = state.activeWorkspace
  val kit = state.activeIdentityKit
  var newPresetName by remember { mutableStateOf("") }
  var wsRenameDraft by remember(ws.id, ws.name) { mutableStateOf(ws.name) }
  var kitNameDraft by remember(kit.id, kit.name) { mutableStateOf(kit.name) }
  var kitCopyrightDraft by remember(kit.id, kit.copyrightLine) { mutableStateOf(kit.copyrightLine) }
  var kitWordmarkDraft by remember(kit.id, kit.wordmarkText) { mutableStateOf(kit.wordmarkText) }
  var switchW by remember { mutableStateOf(true) }
  var switchWs by remember { mutableStateOf(true) }
  var switchKit by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SectionLabel("WORKSPACE PROFILES · INDEPENDENT FROM WARDROBE")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      state.workspaces.forEach { profile ->
        ArmedActionButton(
          label = profile.name.uppercase(),
          selected = profile.id == ws.id,
          onClick = { onSelectWorkspace(profile.id) },
          testTag = "vestiary_ws_${profile.id}",
        )
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      ArmedActionButton(label = "DUPLICATE WS", onClick = { onDuplicateWorkspace("${ws.name} Copy") })
      if (!ws.isBuiltIn) {
        ArmedActionButton(label = "DELETE WS", onClick = { onDeleteWorkspace(ws.id) })
      }
    }
    if (!ws.isBuiltIn) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = wsRenameDraft, onValueChange = { wsRenameDraft = it }, label = { Text("Rename Workspace", fontFamily = DmMonoFamily, fontSize = 9.sp) }, singleLine = true, modifier = Modifier.weight(1f))
        ArmedActionButton(label = "RENAME", onClick = { if (wsRenameDraft.isNotBlank()) onMutateWorkspace { it.copy(name = wsRenameDraft.trim()) } })
      }
    }

    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(ws.description.ifBlank { "Independent activity layout profile. Never modifies artwork pixels." }, fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))

        Text("HANDEDNESS & INSPECTOR", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.accentSecondary))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          WorkspaceHandedness.entries.forEach { h ->
            ArmedActionButton(label = h.label.uppercase(), selected = ws.handedness == h, onClick = { onMutateWorkspace { it.copy(handedness = h) } })
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          InspectorPosition.entries.forEach { ip ->
            ArmedActionButton(label = ip.label.uppercase(), selected = ws.inspectorPosition == ip, onClick = { onMutateWorkspace { it.copy(inspectorPosition = ip) } })
          }
        }

        Text("DENSITY & OPENING DESTINATION", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.accentSecondary))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          UiDensityMode.entries.forEach { d ->
            ArmedActionButton(label = d.label.uppercase(), selected = ws.density == d, onClick = { onMutateWorkspace { it.copy(density = d) } })
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OpeningDestination.entries.forEach { dest ->
            ArmedActionButton(label = dest.label.uppercase(), selected = ws.openingDestination == dest, onClick = { onMutateWorkspace { it.copy(openingDestination = dest) } })
          }
        }

        ParameterSliderRow("MINIMUM BUTTON TARGET", ws.buttonSizeDp.toFloat(), 48f..64f, "${ws.buttonSizeDp}dp", onValueChange = { v ->
          onMutateWorkspace { it.copy(buttonSizeDp = v.toInt().coerceIn(48, 64)) }
        })

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Show Tool Rail Labels", fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
          Switch(checked = ws.showGlyphLabels, onCheckedChange = { v -> onMutateWorkspace { it.copy(showGlyphLabels = v) } })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Default Hand Mode on Open", fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
          Switch(checked = ws.defaultHandMode, onCheckedChange = { v -> onMutateWorkspace { it.copy(defaultHandMode = v) } })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Strict Two-Finger Pan Protection", fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
          Switch(checked = ws.strictTwoFingerPan, onCheckedChange = { v -> onMutateWorkspace { it.copy(strictTwoFingerPan = v) } })
        }
      }
    }

    // ── Toolbar Order & Pinning ──
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      BoxOrTitle("TOOLBAR ORDER & PINNED TOOLS", modifier = Modifier.weight(1f))
      ArmedActionButton(
        label = "RESET ORDER",
        onClick = {
          onMutateWorkspace { cur ->
            cur.copy(toolbarOrder = listOf("TRANSFORM", "TYPE", "BLEND", "COLOR", "CHROMATIC", "DARKROOM", "DISSECTION", "LAYERS", "EXPORT"))
          }
        },
      )
    }
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(Color(c.stage), RoundedCornerShape(3.dp)).border(1.dp, Color(c.line), RoundedCornerShape(3.dp)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      ws.toolbarOrder.forEach { t ->
        val pinned = t in ws.pinnedTools
        Surface(color = if (pinned) Color(c.accentPrimary).copy(alpha = 0.22f) else Color(c.panel), border = BorderStroke(1.dp, if (pinned) Color(c.accentPrimary) else Color(c.line)), shape = RoundedCornerShape(2.dp)) {
          Text((if (pinned) "★ " else "") + t.take(6), fontFamily = DmMonoFamily, fontSize = 8.sp, color = Color(c.textPrimary), modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
        }
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      ws.toolbarOrder.forEachIndexed { idx, toolName ->
        val pinned = toolName in ws.pinnedTools
        Row(
          modifier = Modifier.fillMaxWidth().background(Color(c.panel), RoundedCornerShape(3.dp)).border(1.dp, Color(c.line), RoundedCornerShape(3.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(toolName, fontFamily = DmMonoFamily, fontSize = 11.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
          ArmedActionButton(
            label = if (pinned) "PINNED" else "PIN",
            selected = pinned,
            onClick = {
              onMutateWorkspace { cur ->
                val next = if (pinned) cur.pinnedTools - toolName else cur.pinnedTools + toolName
                cur.copy(pinnedTools = next)
              }
            },
          )
          Spacer(Modifier.width(4.dp))
          ArmedActionButton(
            label = "↑",
            enabled = idx > 0,
            onClick = {
              onMutateWorkspace { cur ->
                val list = cur.toolbarOrder.toMutableList()
                val item = list.removeAt(idx)
                list.add(idx - 1, item)
                cur.copy(toolbarOrder = list)
              }
            },
          )
          Spacer(Modifier.width(4.dp))
          ArmedActionButton(
            label = "↓",
            enabled = idx < ws.toolbarOrder.lastIndex,
            onClick = {
              onMutateWorkspace { cur ->
                val list = cur.toolbarOrder.toMutableList()
                val item = list.removeAt(idx)
                list.add(idx + 1, item)
                cur.copy(toolbarOrder = list)
              }
            },
          )
        }
      }
    }

    // ── Artwork Identity Kits (Strictly Separate from UI Wardrobes) ──
    SectionLabel("ARTWORK IDENTITY KITS (NEVER AUTO-APPLIED)")
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Selected Kit: ${kit.name} · ${kit.copyrightLine} · Default: ${kit.defaultExportFormat.label}", fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary))
        Text("Identity kits store artwork palettes, wordmarks, copyright lines and export defaults separately from UI themes.", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          state.identityKits.forEach { k ->
            ArmedActionButton(label = k.name.uppercase(), selected = k.id == kit.id, onClick = { onSelectIdentityKit(k.id) })
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(label = "DUPLICATE KIT", onClick = { onDuplicateIdentityKit(kit) })
          if (!kit.isBuiltIn) {
            ArmedActionButton(label = "DELETE KIT", onClick = { onDeleteIdentityKit(kit.id) })
          }
        }
        OutlinedTextField(value = kitNameDraft, onValueChange = { kitNameDraft = it }, label = { Text("Kit Name", fontFamily = DmMonoFamily, fontSize = 9.sp) }, singleLine = true, enabled = !kit.isBuiltIn, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = kitWordmarkDraft, onValueChange = { kitWordmarkDraft = it }, label = { Text("Artwork Wordmark", fontFamily = DmMonoFamily, fontSize = 9.sp) }, singleLine = true, enabled = !kit.isBuiltIn, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = kitCopyrightDraft, onValueChange = { kitCopyrightDraft = it }, label = { Text("Copyright Line", fontFamily = DmMonoFamily, fontSize = 9.sp) }, singleLine = true, enabled = !kit.isBuiltIn, modifier = Modifier.fillMaxWidth())
        if (!kit.isBuiltIn) {
          ArmedActionButton(
            label = "SAVE KIT",
            accent = true,
            onClick = {
              onSaveIdentityKit(kit.copy(name = kitNameDraft.trim().ifBlank { kit.name }, wordmarkText = kitWordmarkDraft.trim(), copyrightLine = kitCopyrightDraft.trim()))
            },
          )
        }
      }
    }

    // ── Session Presets with Explicit Independent Switches ──
    SectionLabel("SESSION PRESETS (EXPLICIT SWITCHES)")
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = newPresetName,
            onValueChange = { newPresetName = it },
            placeholder = { Text("New preset name", fontFamily = DmMonoFamily, fontSize = 10.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          ArmedActionButton(
            label = "SAVE",
            onClick = {
              onSaveSessionPreset(
                SessionPreset(
                  name = newPresetName.trim().ifBlank { "${state.activeWardrobe.name} + ${ws.name}" },
                  wardrobeId = state.activeWardrobeId,
                  workspaceId = ws.id,
                  identityKitId = kit.id,
                  applyWardrobe = switchW,
                  applyWorkspace = switchWs,
                  applyIdentityKit = switchKit,
                ),
              )
              newPresetName = ""
            },
          )
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(label = if (switchW) "✓ WARDROBE" else "WARDROBE", selected = switchW, onClick = { switchW = !switchW })
          ArmedActionButton(label = if (switchWs) "✓ WORKSPACE" else "WORKSPACE", selected = switchWs, onClick = { switchWs = !switchWs })
          ArmedActionButton(label = if (switchKit) "✓ ART KIT" else "ART KIT", selected = switchKit, onClick = { switchKit = !switchKit })
        }
        state.sessionPresets.forEach { preset ->
          Row(
            modifier = Modifier.fillMaxWidth().background(Color(c.stage), RoundedCornerShape(3.dp)).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(preset.name, fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary))
              Text("W:${if (preset.applyWardrobe) "ON" else "OFF"} · WS:${if (preset.applyWorkspace) "ON" else "OFF"} · Kit:${if (preset.applyIdentityKit) "ON" else "OFF"}", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.textSecondary))
            }
            ArmedActionButton(
              label = "APPLY",
              onClick = { onApplySessionPreset(preset, switchW && preset.applyWardrobe, switchWs && preset.applyWorkspace, switchKit && preset.applyIdentityKit) },
            )
            Spacer(Modifier.width(4.dp))
            ArmedActionButton(label = "DEL", onClick = { onDeleteSessionPreset(preset.id) })
          }
        }
      }
    }
  }
}

@Composable
private fun BoxOrTitle(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    fontFamily = DmMonoFamily,
    fontSize = 10.sp,
    letterSpacing = 1.4.sp,
    color = Color(com.example.ui.theme.LocalActiveWardrobe.current.colors.accentSecondary),
    modifier = modifier,
  )
}
