package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.CheckpointEntity
import com.example.data.repository.MigrationDryRunReport
import com.example.data.repository.StorageBreakdown
import com.example.domain.model.ChamberKey
import com.example.domain.model.TypographyRole
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ArmedCard
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.components.SectionLabel
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import com.example.ui.theme.VelvetAtmosphereBackdrop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PreservationScreen(
  checkpoints: List<CheckpointEntity>,
  dryRunReport: MigrationDryRunReport?,
  hasPendingImportJson: Boolean,
  storageBreakdown: StorageBreakdown?,
  integritySummary: String?,
  isBusy: Boolean,
  onSaveCheckpointNow: () -> Unit,
  onRestoreCheckpoint: (CheckpointEntity) -> Unit,
  onVerifyCheckpoint: (CheckpointEntity) -> Unit,
  onExportArchiveUri: (Uri) -> Unit,
  onInspectImportUri: (Uri) -> Unit,
  onCommitPendingImport: () -> Unit,
  onDismissDryRun: () -> Unit,
  onRefreshStorageAndIntegrity: () -> Unit,
  onClearCacheOnly: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  LaunchedEffect(Unit) {
    onRefreshStorageAndIntegrity()
  }

  val exportArchiveLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) onExportArchiveUri(uri)
    }

  val openArchiveLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onInspectImportUri(uri)
    }

  var pendingLabel by remember { mutableStateOf("") }
  val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

  val wc = LocalActiveWardrobe.current.colors
  val roleStyles = LocalVestiaryTypography.current

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      ChamberHeaderBar(
        chamberKey = ChamberKey.PRESERVATION,
        defaultTitle = stringResource(R.string.preservation_title),
        onBack = onBack,
        backContentDescription = stringResource(R.string.a11y_back),
        backTestTag = "preservation_back_button",
      )

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 20.dp))

      if (isBusy) {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          color = androidx.compose.ui.graphics.Color(wc.active),
          trackColor = androidx.compose.ui.graphics.Color(wc.panel),
        )
      }

      Column(
        modifier =
          Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Section 1: Edition 018 Migration & Full Archive Backup
        ArmedCard(contentPadding = 12.dp, verticalSpacing = 10.dp) {
            SectionLabel("EDITION 018 MIGRATION & ARCHIVE")
            Text(
              text = "All imports inspect checksums and project structures in a dry-run report before any Room transaction is committed.",
              fontFamily = roleStyles.family(TypographyRole.BODY),
              fontSize = 12.sp,
              color = androidx.compose.ui.graphics.Color(wc.textSecondary),
            )
            Surface(
              onClick = {
                pendingLabel = "Import from Edition 018"
                openArchiveLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              },
              enabled = !isBusy,
              shape = RoundedCornerShape(3.dp),
              color = ArmedElegancePalette.Noir,
              border = BorderStroke(1.5.dp, ArmedElegancePalette.Magenta),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("preservation_import_edition_018"),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp, horizontal = 14.dp)) {
                Text(
                  text = stringResource(R.string.preservation_import_edition_018).uppercase(),
                  fontFamily = DmSansFamily,
                  fontSize = 13.sp,
                  letterSpacing = 1.6.sp,
                  color = ArmedElegancePalette.Ivory,
                )
              }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ArmedActionButton(
                label = "EXPORT ARCHIVE",
                onClick = { exportArchiveLauncher.launch("callilathe-x-archive.json") },
                enabled = !isBusy,
                testTag = "preservation_export_archive",
              )
              ArmedActionButton(
                label = "RESTORE ARCHIVE",
                onClick = {
                  pendingLabel = "Archive Restore"
                  openArchiveLauncher.launch(arrayOf("application/json", "*/*"))
                },
                enabled = !isBusy,
                testTag = "preservation_restore_archive",
              )
            }
        }

        // Dry-Run Inspection Report Card
        if (dryRunReport != null && hasPendingImportJson) {
          Surface(
            shape = RoundedCornerShape(3.dp),
            color = ArmedElegancePalette.PanelElevated,
            border = BorderStroke(1.5.dp, if (dryRunReport.isValid) ArmedElegancePalette.Active else ArmedElegancePalette.Danger),
            modifier = Modifier.fillMaxWidth().testTag("preservation_dry_run_card"),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              SectionLabel("DRY-RUN VALIDATION REPORT (${pendingLabel.ifBlank { dryRunReport.formatLabel }})")
              Text("Format: ${dryRunReport.formatLabel}", fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory)
              Text("SHA-256: ${dryRunReport.checksumSha256.take(24)}…", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Poison)
              Text(
                text = "Projects: ${dryRunReport.projectCount} · Book Pages: ${dryRunReport.bookPageCount} · Images: ${dryRunReport.imageAssetCount}",
                fontFamily = DmMonoFamily,
                fontSize = 11.sp,
                color = ArmedElegancePalette.Ivory,
              )
              Text(
                text = "Fonts: ${dryRunReport.fontCount} · Palettes: ${dryRunReport.paletteCount} · Vault: ${dryRunReport.vaultCount} · Kits: ${dryRunReport.brandKitCount}",
                fontFamily = DmMonoFamily,
                fontSize = 11.sp,
                color = ArmedElegancePalette.Platinum,
              )
              dryRunReport.conflicts.forEach { c ->
                Text("CONFLICT: $c", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Brass)
              }
              dryRunReport.warnings.forEach { w ->
                Text("WARNING: $w", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Danger)
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArmedActionButton(
                  label = "COMMIT MIGRATION",
                  accent = true,
                  enabled = dryRunReport.isValid && !isBusy,
                  onClick = onCommitPendingImport,
                  testTag = "preservation_commit_migration",
                )
                ArmedActionButton(
                  label = "DISMISS",
                  onClick = onDismissDryRun,
                )
              }
            }
          }
        }

        // Section 2: Rolling Recovery Checkpoints
        Surface(
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Panel,
          border = BorderStroke(1.dp, ArmedElegancePalette.Line),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              SectionLabel("ROLLING RECOVERY CHECKPOINTS (${checkpoints.size})", modifier = Modifier.weight(1f))
              ArmedActionButton(
                label = "SAVE NOW",
                accent = true,
                enabled = !isBusy,
                onClick = onSaveCheckpointNow,
                testTag = "preservation_save_now",
              )
            }
            if (checkpoints.isEmpty()) {
              Text(
                text = "No checkpoints saved yet. Tap SAVE NOW before major archive refactors.",
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = ArmedElegancePalette.Platinum,
              )
            } else {
              checkpoints.forEach { cp ->
                Column(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .background(ArmedElegancePalette.Noir, RoundedCornerShape(3.dp))
                      .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
                      .padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(cp.label, fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory)
                  Text(
                    text = "${dateFmt.format(Date(cp.createdAt))} · SHA-256 ${cp.sha256.take(12)}",
                    fontFamily = DmMonoFamily,
                    fontSize = 10.sp,
                    color = ArmedElegancePalette.Platinum,
                  )
                  Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArmedActionButton("RESTORE", onClick = { onRestoreCheckpoint(cp) }, enabled = !isBusy)
                    ArmedActionButton("VERIFY SHA", onClick = { onVerifyCheckpoint(cp) })
                  }
                }
              }
            }
          }
        }

        // Section 3: Storage Breakdown & Safe Cache Trim
        Surface(
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Panel,
          border = BorderStroke(1.dp, ArmedElegancePalette.Line),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("STORAGE & INTEGRITY AUDIT")
            storageBreakdown?.let { sb ->
              Text(
                text = "Lossless Image Assets: ${formatBytes(sb.assetsBytes)} (${sb.assetsCount} files)",
                fontFamily = DmMonoFamily,
                fontSize = 11.sp,
                color = ArmedElegancePalette.Ivory,
              )
              Text(
                text = "Font Foundry Archive: ${formatBytes(sb.fontsBytes)} (${sb.fontsCount} fonts)",
                fontFamily = DmMonoFamily,
                fontSize = 11.sp,
                color = ArmedElegancePalette.Ivory,
              )
              Text(
                text = "Thumbnails & Cache: ${formatBytes(sb.cacheBytes)}",
                fontFamily = DmMonoFamily,
                fontSize = 11.sp,
                color = ArmedElegancePalette.Platinum,
              )
            }
            integritySummary?.let { summary ->
              Text(summary, fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Poison)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ArmedActionButton(
                label = "VALIDATE ARCHIVE",
                onClick = onRefreshStorageAndIntegrity,
                enabled = !isBusy,
                testTag = "preservation_validate_archive",
              )
              ArmedActionButton(
                label = "CLEAR CACHE ONLY",
                onClick = onClearCacheOnly,
                enabled = !isBusy,
                testTag = "preservation_clear_cache",
              )
            }
          }
        }

        // Section 4: Runtime Diagnostics
        Surface(
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Panel,
          border = BorderStroke(1.dp, ArmedElegancePalette.Line),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionLabel("RUNTIME DIAGNOSTICS")
            Text("Application ID: ${BuildConfig.APPLICATION_ID}", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum)
            Text("Build: ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum)
            Text("Room Schema: v4 (Non-Destructive Upgrade Preserved)", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Ivory)
            Text("Network Calls: Offline-First (Zero Telemetry / Cloud AI)", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum)
          }
        }
      }
    }
  }
}

private fun formatBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  return String.format(Locale.US, "%.2f MB", mb)
}
