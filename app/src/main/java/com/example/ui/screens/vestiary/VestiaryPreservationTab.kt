package com.example.ui.screens.vestiary

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.domain.model.SnapshotRestoreScope
import com.example.domain.model.VestiaryDiagnostics
import com.example.domain.model.VestiaryImportReport
import com.example.domain.model.VestiaryState
import com.example.domain.model.Wardrobe
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.SectionLabel
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * M2.5 — Preservation & Verification:
 * Wardrobe library, duplicate/rename/delete custom, version history snapshots & restore,
 * validated portable local ZIP import/export with dry-run report, asset provenance, and Emergency Reset.
 */
@Composable
fun VestiaryPreservationTab(
  state: VestiaryState,
  importReport: VestiaryImportReport?,
  assetInventoryCount: Int,
  onSelectWardrobe: (String) -> Unit,
  onStartFittingRoom: (String) -> Unit,
  onDuplicateWardrobe: (Wardrobe, String) -> Unit,
  onRenameWardrobe: (String, String) -> Unit,
  onDeleteWardrobe: (String) -> Unit,
  onSaveSnapshot: (String) -> Unit,
  onRestoreSnapshotSelective: (String, SnapshotRestoreScope) -> Unit,
  onDeleteSnapshot: (String) -> Unit = {},
  onSetWardrobeTags: (String, Set<String>) -> Unit = { _, _ -> },
  onOpenLivingSpecimen: () -> Unit = {},
  onTechniciansBypass: (Boolean) -> Unit = {},
  diagnostics: VestiaryDiagnostics? = null,
  onExportWardrobeZip: (Uri) -> Unit,
  onInspectImportZip: (Uri) -> Unit,
  onCommitImport: () -> Unit,
  onDismissImportReport: () -> Unit,
  onEmergencyReset: () -> Unit,
) {
  val w = state.displayedWardrobe
  val c = w.colors
  var renameDraft by remember(w.id, w.name) { mutableStateOf(w.name) }
  var snapshotNote by remember { mutableStateOf("") }
  var restoreScope by remember { mutableStateOf(SnapshotRestoreScope.FULL) }
  var collectorQuery by remember { mutableStateOf("") }
  var selectedTag by remember { mutableStateOf<String?>(null) }
  var newTagDraft by remember { mutableStateOf("") }
  val fmt = remember { SimpleDateFormat("MMM d HH:mm", Locale.US) }
  val allTags = remember(state.wardrobes) { state.wardrobes.flatMap { it.collectionTags }.toSet().sorted() }
  val visibleWardrobes = remember(state.wardrobes, collectorQuery, selectedTag) {
    val q = collectorQuery.trim().lowercase()
    state.wardrobes.filter { item ->
      val tagOk = selectedTag == null || selectedTag in item.collectionTags
      val qOk = q.isEmpty() || item.name.lowercase().contains(q) || item.provenanceNote.lowercase().contains(q) || item.collectionTags.any { it.lowercase().contains(q) }
      tagOk && qOk
    }
  }

  val exportZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
    if (uri != null) onExportWardrobeZip(uri)
  }
  val importZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) onInspectImportZip(uri)
  }

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // ── Collector: Search & Tag Shelves ──
    SectionLabel("COLLECTOR · WARDROBE LIBRARY (${visibleWardrobes.size}/${state.wardrobes.size})")
    OutlinedTextField(
      value = collectorQuery,
      onValueChange = { collectorQuery = it },
      placeholder = { Text("Filter wardrobes by name, provenance or tag…", fontFamily = DmMonoFamily, fontSize = 10.sp) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("vestiary_collector_search"),
    )
    if (allTags.isNotEmpty()) {
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ArmedActionButton(label = "ALL", selected = selectedTag == null, onClick = { selectedTag = null })
        allTags.forEach { t ->
          ArmedActionButton(label = t.uppercase(), selected = selectedTag == t, onClick = { selectedTag = if (selectedTag == t) null else t })
        }
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      ArmedActionButton(label = "LIVING SPECIMEN", accent = true, onClick = onOpenLivingSpecimen, testTag = "vestiary_open_living_specimen")
    }
    visibleWardrobes.forEach { item ->
      val isActive = item.id == state.activeWardrobeId
      val isPreview = item.id == state.fittingRoomWardrobeId
      Surface(
        color = if (isActive) Color(c.panelElevated) else Color(c.panel),
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) Color(c.accentPrimary) else Color(c.line)),
        shape = RoundedCornerShape(3.dp),
        modifier = Modifier.fillMaxWidth().testTag("vestiary_wardrobe_card_${item.id}"),
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              listOf(item.colors.background, item.colors.panel, item.colors.accentPrimary, item.colors.textPrimary).forEach { col ->
                Box(modifier = Modifier.size(12.dp).background(Color(col)).border(0.5.dp, Color(c.line)))
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(item.name + if (item.isProtectedBuiltIn) " (PROTECTED)" else "", fontFamily = DmSansFamily, fontSize = 13.sp, color = Color(c.textPrimary))
              Text("v${item.version} · ${if (isPreview) "FITTING ROOM" else if (isActive) "ACTIVE" else item.provenanceNote.take(40)}", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.textSecondary))
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ArmedActionButton(label = if (isActive) "ACTIVE" else "WEAR", selected = isActive, onClick = { onSelectWardrobe(item.id) })
            ArmedActionButton(label = "TRY ON", selected = isPreview, onClick = { onStartFittingRoom(item.id) })
            ArmedActionButton(label = "COPY", onClick = { onDuplicateWardrobe(item, "${item.name} Copy") })
            if (!item.isProtectedBuiltIn) {
              ArmedActionButton(label = "DEL", onClick = { onDeleteWardrobe(item.id) })
            }
          }
        }
      }
    }

    // ── Rename & Version Snapshots ──
    if (!w.isProtectedBuiltIn) {
      SectionLabel("RENAME ACTIVE WARDROBE")
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = renameDraft,
          onValueChange = { renameDraft = it },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        ArmedActionButton(label = "RENAME", onClick = { onRenameWardrobe(w.id, renameDraft) })
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = newTagDraft,
        onValueChange = { newTagDraft = it },
        placeholder = { Text("Add collector tag (e.g. Salon, Print)…", fontFamily = DmMonoFamily, fontSize = 10.sp) },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      ArmedActionButton(label = "TAG +", onClick = {
        val clean = newTagDraft.trim()
        if (clean.isNotEmpty()) {
          onSetWardrobeTags(w.id, w.collectionTags + clean)
          newTagDraft = ""
        }
      })
    }

    SectionLabel("VERSION HISTORY & SELECTIVE RESTORE")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      SnapshotRestoreScope.entries.forEach { sc ->
        ArmedActionButton(label = sc.label.uppercase(), selected = restoreScope == sc, onClick = { restoreScope = sc })
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = snapshotNote,
        onValueChange = { snapshotNote = it },
        placeholder = { Text("Snapshot note…", fontFamily = DmMonoFamily, fontSize = 10.sp) },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      ArmedActionButton(label = "SAVE VER", onClick = { onSaveSnapshot(snapshotNote.ifBlank { "Manual save" }); snapshotNote = "" })
    }
    val snaps = state.versionHistory.filter { it.wardrobeId == w.id }.reversed().take(6)
    if (snaps.isEmpty()) {
      Text("No saved snapshots yet for ${w.name}.", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))
    } else {
      snaps.forEach { snap ->
        Row(
          modifier = Modifier.fillMaxWidth().background(Color(c.panel), RoundedCornerShape(3.dp)).border(1.dp, Color(c.line), RoundedCornerShape(3.dp)).padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("v${snap.version} · ${snap.note}", fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary))
            Text(fmt.format(Date(snap.savedAt)), fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.textSecondary))
          }
          ArmedActionButton(label = restoreScope.label.uppercase(), enabled = !w.isProtectedBuiltIn, onClick = { onRestoreSnapshotSelective(snap.snapshotId, restoreScope) })
          Spacer(Modifier.width(4.dp))
          ArmedActionButton(label = "×", onClick = { onDeleteSnapshot(snap.snapshotId) })
        }
      }
    }

    // ── Portable Local Theme Import / Export ──
    SectionLabel("PORTABLE LOCAL THEME BUNDLES · M2.5")
    Surface(color = Color(c.panel), border = BorderStroke(1.dp, Color(c.line)), shape = RoundedCornerShape(3.dp), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Data-only versioned manifests with SHA-256 verification. Blocks unsafe paths, executables & malformed SVGs. Preserves $assetInventoryCount local asset(s) outside disposable cache.", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(
            label = "EXPORT ZIP",
            onClick = { exportZipLauncher.launch("callilathe-wardrobe-${w.name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}.zip") },
            testTag = "vestiary_export_zip",
          )
          ArmedActionButton(
            label = "IMPORT & VALIDATE",
            onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) },
            testTag = "vestiary_import_zip",
          )
        }
        if (importReport != null) {
          Surface(
            color = if (importReport.valid) Color(c.success).copy(alpha = 0.14f) else Color(c.danger).copy(alpha = 0.16f),
            border = BorderStroke(1.dp, if (importReport.valid) Color(c.success) else Color(c.danger)),
            shape = RoundedCornerShape(3.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                if (importReport.valid) "VALIDATED: ${importReport.wardrobeName} (manifest v${importReport.manifestVersion}, ${importReport.includedAssets} asset(s))"
                else "IMPORT REJECTED",
                fontFamily = DmMonoFamily,
                fontSize = 10.sp,
                color = Color(c.textPrimary),
              )
              importReport.errors.forEach { Text("• $it", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.danger)) }
              importReport.warnings.forEach { Text("• $it", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.warning)) }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (importReport.valid) ArmedActionButton(label = "ADD WARDROBE", accent = true, onClick = onCommitImport)
                ArmedActionButton(label = "DISMISS", onClick = onDismissImportReport)
              }
            }
          }
        }
      }
    }

    // ── Technicians' Entrance & Diagnostics ──
    SectionLabel("TECHNICIANS' ENTRANCE · SAFE MODE & DIAGNOSTICS")
    Surface(
      color = Color(c.danger).copy(alpha = 0.12f),
      border = BorderStroke(1.dp, Color(c.danger)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth().testTag("vestiary_technicians_entrance"),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          if (state.safeModeActive) "Safe Mode Active: ${state.safeModeReason ?: "Corrupted theme recovered"}"
          else "Armed Elegance remains permanently protected as the emergency reset identity. Resetting never deletes projects, fonts, or rehearsals.",
          fontFamily = DmMonoFamily,
          fontSize = 10.sp,
          color = Color(c.textPrimary),
        )
        if (diagnostics != null) {
          Text(
            "Schema v${diagnostics.schemaVersion} · Wardrobes: ${diagnostics.wardrobeCount} (${diagnostics.customWardrobeCount} custom) · Workspaces: ${diagnostics.workspaceCount} · Kits: ${diagnostics.identityKitCount} · Glyph sets: ${diagnostics.glyphCollectionCount} · Assets: ${diagnostics.storedAssetCount} · Missing fonts: ${diagnostics.missingFontRoleCount} · Contrast warnings: ${diagnostics.failingContrastCount}",
            fontFamily = DmMonoFamily,
            fontSize = 9.sp,
            color = Color(c.textSecondary),
          )
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(label = "BYPASS → WORKSTATION", onClick = { onTechniciansBypass(true) })
          ArmedActionButton(label = "BYPASS → ARCHIVE", onClick = { onTechniciansBypass(false) })
        }
        ArmedActionButton(label = "EMERGENCY RESET TO ARMED ELEGANCE", onClick = onEmergencyReset, testTag = "vestiary_emergency_reset")
      }
    }
  }
}
