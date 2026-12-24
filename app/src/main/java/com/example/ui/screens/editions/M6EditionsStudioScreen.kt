package com.example.ui.screens.editions

import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.editions.EditionAndBatchEngine
import com.example.domain.editions.EvidenceAndPrivacyEngine
import com.example.domain.editions.SeventeenthProofEngine
import com.example.domain.model.AdvisoryTreatment
import com.example.domain.model.BatchRowStatus
import com.example.domain.model.ChamberKey
import com.example.domain.model.CompositionDocument
import com.example.domain.model.EditionFormatKind
import com.example.domain.model.EditionRecord
import com.example.domain.model.EvidenceStage
import com.example.domain.model.FittingTargetKind
import com.example.domain.model.FormVaultItem
import com.example.domain.model.M6StudioState
import com.example.domain.model.PrivacyCurtainConfig
import com.example.domain.model.ProofAxisKind
import com.example.domain.model.TypographyRole
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ArmedCard
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.components.SectionLabel
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography

enum class M6Tab(val label: String, val helpTopicId: String) {
  PROOF17("17TH PROOF", "proof"),
  EDITIONS("EDITIONS", "editions"),
  BATCH("BATCH", "batch"),
  GUIDES("GUIDES", "guides"),
  FITTING("FITTING", "fitting"),
  EVIDENCE("EVIDENCE", "evidence"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun M6EditionsStudioScreen(
  activeDocument: CompositionDocument?,
  state: M6StudioState,
  formVaultItems: List<FormVaultItem>,
  resolvePreviewBitmap: (String) -> Bitmap?,
  resolveTypeface: (String?) -> Typeface?,
  defaultDisplayTypeface: Typeface?,
  onGenerateProofSheet: (ProofAxisKind, ProofAxisKind, Long) -> Unit,
  onPromoteProofCell: (String, Int) -> Unit,
  onPromoteMixedProof: (String, Int, Int) -> Unit,
  onCreateEdition: (title: String, artist: String, album: String?, note: String, credits: String, advisory: AdvisoryTreatment, privateRestricted: Boolean) -> Unit,
  onForkCoutureSibling: (EditionRecord) -> Unit,
  onGenerateEditionFormats: (String, List<EditionFormatKind>) -> Unit,
  onSendEditionToProscenium: (EditionRecord) -> Unit,
  onRunSampleBatch: () -> Unit,
  onRetryBatchRow: (String, Int) -> Unit,
  onDeriveGuideFromVault: (FormVaultItem) -> Unit,
  onDeriveGuideFromActiveDoc: (String) -> Unit,
  onApplyGuideToActiveDoc: (String) -> Unit,
  onToggleGuideInExport: (String) -> Unit,
  onCreateCommissionCard: (subject: String, light: String, framing: String, forbidden: String) -> Unit,
  onAcceptFittingBranch: (FittingTargetKind, String, String) -> Unit,
  onRecordEvidence: (editionId: String, stage: EvidenceStage, ref: String, notes: String, isDraftWitness: Boolean) -> Unit,
  onToggleRediscovery: (Boolean) -> Unit,
  onUpdatePrivacyCurtain: (PrivacyCurtainConfig) -> Unit,
  onExportProductionPackage: () -> Unit,
  onOpenReincarnationDiff: () -> Unit,
  onBack: () -> Unit,
  initialTab: M6Tab = M6Tab.PROOF17,
  onTabSelected: (M6Tab) -> Unit = {},
) {
  BackHandler(onBack = onBack)

  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current

  var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
  val bodyScroll = remember(activeTab) { ScrollState(0) }
  var axisX by remember { mutableStateOf(ProofAxisKind.TYPOGRAPHY) }
  var axisY by remember { mutableStateOf(ProofAxisKind.MATERIAL) }
  var seedInput by remember { mutableStateOf("17006") }
  var pickXCell by remember { mutableIntStateOf(1) }
  var pickYCell by remember { mutableIntStateOf(5) }

  var edTitle by remember { mutableStateOf(activeDocument?.title ?: "THE PROLIFERATION OF VANITY") }
  var edArtist by remember { mutableStateOf("Cristofleur") }
  var edAlbum by remember { mutableStateOf("") }
  var edNote by remember { mutableStateOf("") }
  var edCredits by remember { mutableStateOf("") }
  var edAdvisory by remember { mutableStateOf(AdvisoryTreatment.NONE) }
  var edPrivate by remember { mutableStateOf(false) }

  var guideNameDraft by remember { mutableStateOf("Cover Placement Rule") }
  var fitNoteDraft by remember { mutableStateOf("") }
  var fitLabelDraft by remember { mutableStateOf("Gilded Alt") }
  var fitKind by remember { mutableStateOf(FittingTargetKind.MATERIAL) }

  var commSubject by remember { mutableStateOf("Seated silhouette in black lace") }
  var commLight by remember { mutableStateOf("Single oblique window key, 35°") }
  var commFraming by remember { mutableStateOf("Upper negative space for title") }
  var commForbidden by remember { mutableStateOf("No centered flash or stock bokeh") }

  var evRefDraft by remember { mutableStateOf("") }
  var evNotesDraft by remember { mutableStateOf("") }
  var evStage by remember { mutableStateOf(EvidenceStage.CONCEIVED) }
  var evDraftOnly by remember { mutableStateOf(false) }
  var selectedEditionId by remember { mutableStateOf<String?>(null) }

  val visibleEditions = remember(state.editions, state.privacyCurtain) {
    EvidenceAndPrivacyEngine.filterEditionsForPresentation(state.editions, state.privacyCurtain)
  }
  val targetEdition = visibleEditions.firstOrNull { it.id == selectedEditionId } ?: visibleEditions.firstOrNull()
  val resumeItems = remember(state.resumeShelf, state.rediscoveryEnabled) {
    EvidenceAndPrivacyEngine.buildResumeShelf(state)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(wc.background))
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    ChamberHeaderBar(
      chamberKey = ChamberKey.EDITIONS_STUDIO,
      defaultTitle = if (state.privacyCurtain.enabled) "PRESENTATION · PRIVACY CURTAIN" else "EDITIONS & REINCARNATION",
      helpTopicId = activeTab.helpTopicId,
      onBack = onBack,
      backContentDescription = "Return from Editions & Reincarnation",
      backTestTag = "m6_back_button",
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .testTag("m6_tab_bar"),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      M6Tab.entries.forEach { tab ->
        ArmedActionButton(
          label = tab.label,
          selected = activeTab == tab,
          onClick = { activeTab = tab; onTabSelected(tab) },
          testTag = "m6_tab_${tab.name.lowercase()}",
        )
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .imePadding()
        .verticalScroll(bodyScroll)
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag("m6_scroll_body"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when (activeTab) {
        M6Tab.PROOF17 -> {
          // Source & prerequisites card
          ArmedCard(borderColor = if (activeDocument == null) Color(wc.warning) else Color(wc.line)) {
            SectionLabel("SOURCE COMPOSITION")
            if (activeDocument == null) {
              Text(
                "No project is open yet. Open an editable project in Archive or create one in Genesis before generating variations.",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.warning), fontSize = 12.sp),
                modifier = Modifier.testTag("m6_proof_missing_source"),
              )
            } else {
              Text(
                "${activeDocument.title} · ${activeDocument.widthPx}×${activeDocument.heightPx} · ${activeDocument.layers.size} layer${if (activeDocument.layers.size == 1) "" else "s"}",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp),
              )
              Text(
                "Protected by default: Primary image & signature layers stay untouched across all 16 variations.",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.accentSecondary), fontSize = 11.sp),
              )
            }
          }

          // Axis A/B & generation controls
          ArmedCard {
            SectionLabel("17TH PROOF · VARIATIONS (1 ORIGINAL + 16)")
            Text(
              "Axis A (4 values)",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ProofAxisKind.entries.forEach { k ->
                ArmedActionButton(
                  label = k.label.uppercase(),
                  selected = axisX == k,
                  onClick = { axisX = k },
                  testTag = "m6_axis_x_${k.name.lowercase()}",
                )
              }
            }
            Text(
              "Values: ${SeventeenthProofEngine.defaultAxis(axisX).values.joinToString(" · ")}",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
              "Axis B (4 values)",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ProofAxisKind.entries.forEach { k ->
                ArmedActionButton(
                  label = k.label.uppercase(),
                  selected = axisY == k,
                  onClick = { axisY = k },
                  testTag = "m6_axis_y_${k.name.lowercase()}",
                )
              }
            }
            Text(
              "Values: ${SeventeenthProofEngine.defaultAxis(axisY).values.joinToString(" · ")}",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
            )

            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
              value = seedInput,
              onValueChange = { seedInput = it.filter(Char::isDigit).take(12) },
              label = { Text("Variation Seed (deterministic)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("m6_seed_input"),
            )
            ArmedActionButton(
              label = "GENERATE 17 PROOFS",
              accent = true,
              enabled = activeDocument != null,
              onClick = { onGenerateProofSheet(axisX, axisY, seedInput.toLongOrNull() ?: 17006L) },
              modifier = Modifier.fillMaxWidth(),
              testTag = "m6_generate_17_btn",
            )
            if (activeDocument == null) {
              Text(
                "Open a project first to enable proof generation.",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
              )
            }
          }

          // Completely separate Reincarnation Diff action card (never overlays controls!)
          ArmedCard {
            SectionLabel("REINCARNATION DIFF · COPY SELECTED CHANGES")
            Text(
              "Compare two saved revisions and selectively transfer chosen properties while skipping missing roles and blocking private masks.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            ArmedActionButton(
              label = "OPEN REINCARNATION DIFF",
              onClick = onOpenReincarnationDiff,
              modifier = Modifier.fillMaxWidth(),
              testTag = "m6_open_reincarnation_btn",
            )
          }

          val latestSheet = state.proofSheets.lastOrNull()
          if (latestSheet == null) {
            ArmedCard {
              SectionLabel("PROOF SHEET")
              Text(
                "No proof sheet generated yet. Choose Axis A and Axis B above and tap GENERATE 17 PROOFS.",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
              )
            }
          } else {
            ArmedCard {
              SectionLabel("${latestSheet.sourceTitle} · SEED ${latestSheet.seed} (${latestSheet.variants.size} CELLS)")
              Text(
                "Protected: ${latestSheet.protectedProperties.joinToString(", ")}",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.accentSecondary), fontSize = 11.sp),
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                latestSheet.variants.forEach { v ->
                  val thumb = remember(v.documentJson) {
                    SeventeenthProofEngine.renderProofThumbnail(v, resolvePreviewBitmap, resolveTypeface, defaultDisplayTypeface, 140)
                  }
                  Surface(
                    color = if (v.isOriginal) Color(wc.aubergine).copy(alpha = 0.5f) else Color(wc.panelElevated),
                    border = BorderStroke(1.dp, if (v.cellIndex == pickXCell || v.cellIndex == pickYCell) Color(wc.active) else Color(wc.line)),
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier.width(136.dp).clickable {
                      if (!v.isOriginal) {
                        if (v.col in 0..3) pickXCell = v.cellIndex
                        if (v.row in 0..3) pickYCell = v.cellIndex
                      }
                    },
                  ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                      if (thumb != null && !thumb.isRecycled) {
                        Image(
                          bitmap = thumb.asImageBitmap(),
                          contentDescription = if (v.isOriginal) "Original proof" else "Variation ${v.cellIndex}",
                          contentScale = ContentScale.Fit,
                          modifier = Modifier.fillMaxWidth().height(84.dp).background(Color(wc.stage)),
                        )
                      }
                      Text(
                        if (v.isOriginal) "0 · ORIGINAL" else "#${v.cellIndex} · ${v.xValueLabel}",
                        style = type.style(TypographyRole.NUMERICAL).copy(color = Color(wc.textPrimary), fontSize = 10.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        if (v.isOriginal) "Untouched" else v.yValueLabel,
                        style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
                        maxLines = 1,
                      )
                      ArmedActionButton(
                        label = "PROMOTE",
                        onClick = { onPromoteProofCell(latestSheet.id, v.cellIndex) },
                        modifier = Modifier.fillMaxWidth(),
                      )
                    }
                  }
                }
              }
              ArmedActionButton(
                label = "MIX X(#$pickXCell) + Y(#$pickYCell) → NEW BRANCH",
                accent = true,
                onClick = { onPromoteMixedProof(latestSheet.id, pickXCell, pickYCell) },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }

        M6Tab.EDITIONS -> {
          ArmedCard {
            SectionLabel("CREATE RELEASE EDITION RECORD")
            Text(
              "Pin an editable composition to an immutable release record with credits, advisory mark, and privacy status.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            OutlinedTextField(value = edTitle, onValueChange = { edTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = edArtist, onValueChange = { edArtist = it }, label = { Text("Artist") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = edAlbum, onValueChange = { edAlbum = it }, label = { Text("Album (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = edNote, onValueChange = { edNote = it }, label = { Text("One-sentence note") }, minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = edCredits, onValueChange = { edCredits = it }, label = { Text("Credits") }, minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth())
            Text("Advisory treatment", style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              AdvisoryTreatment.entries.forEach { adv ->
                ArmedActionButton(label = adv.label.uppercase(), selected = edAdvisory == adv, onClick = { edAdvisory = adv })
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Switch(checked = edPrivate, onCheckedChange = { edPrivate = it })
              Text(
                "Mark as private restricted edition (hidden when Privacy Curtain is active)",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
                modifier = Modifier.weight(1f),
              )
            }
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              ArmedActionButton(
                label = "PIN PROVISIONAL EDITION",
                accent = true,
                enabled = activeDocument != null,
                onClick = { onCreateEdition(edTitle, edArtist, edAlbum.ifBlank { null }, edNote, edCredits, edAdvisory, edPrivate) },
                testTag = "m6_create_edition_btn",
              )
              ArmedActionButton(label = "EXPORT PACKAGE", onClick = onExportProductionPackage)
            }
            if (activeDocument == null) {
              Text(
                "Open a project first to pin a new edition.",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.warning), fontSize = 10.sp),
              )
            }
          }

          if (visibleEditions.isEmpty()) {
            ArmedCard {
              SectionLabel("RELEASE EDITIONS")
              Text(
                if (state.privacyCurtain.enabled && state.editions.isNotEmpty()) {
                  "All editions are currently hidden by Privacy Curtain."
                } else {
                  "No release editions pinned yet. Create one above to generate 5 formats or fork couture siblings."
                },
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
              )
            }
          } else {
            visibleEditions.forEach { ed ->
              ArmedCard {
                Text("${ed.title} · ${ed.versionLabel}", style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp))
                Text(
                  "${ed.artist} · ${ed.status.label} · ${ed.artifacts.size} output${if (ed.artifacts.size == 1) "" else "s"}${if (ed.isPrivateRestricted) " · PRIVATE" else ""}",
                  style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
                )
                Text(
                  "Pinned: ${ed.pinnedRevisionId} · ${ed.advisory.label}",
                  style = type.style(TypographyRole.NUMERICAL).copy(color = Color(wc.accentSecondary), fontSize = 10.sp),
                )
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  ArmedActionButton(
                    label = "GEN 5 FORMATS",
                    onClick = {
                      onGenerateEditionFormats(
                        ed.id,
                        listOf(
                          EditionFormatKind.PROVISIONAL_SLEEVE,
                          EditionFormatKind.COUTURE_SLEEVE,
                          EditionFormatKind.PORTRAIT_POST,
                          EditionFormatKind.STORY,
                          EditionFormatKind.LYRIC_ARTIFACT,
                        ),
                      )
                    },
                  )
                  ArmedActionButton(label = "FORK COUTURE SIBLING", onClick = { onForkCoutureSibling(ed) })
                  ArmedActionButton(label = "SEND TO PROSCENIUM", accent = true, onClick = { onSendEditionToProscenium(ed) })
                }
              }
            }
          }
        }

        M6Tab.BATCH -> {
          ArmedCard {
            SectionLabel("STRUCTURED BATCH · BULK RUN")
            Text(
              "Runs fault-isolated validation covering healthy rows, title overflow, missing asset isolation, cancellation, and single-row retry.",
              style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
            )
            ArmedActionButton(
              label = "RUN ACCEPTANCE BATCH PREVIEW",
              accent = true,
              enabled = activeDocument != null,
              onClick = onRunSampleBatch,
              modifier = Modifier.fillMaxWidth(),
              testTag = "m6_run_batch_btn",
            )
            if (activeDocument == null) {
              Text(
                "Open a template project first to run a batch.",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.warning), fontSize = 10.sp),
              )
            }
          }
          state.batchReports.lastOrNull()?.let { report ->
            val sheetBmp = remember(report) { EditionAndBatchEngine.renderBatchContactSheet(report) }
            ArmedCard {
              SectionLabel("REPORT: ${report.successCount} OK · ${report.overflowCount} OVERFLOW · ${report.missingCount} MISSING")
              Image(
                bitmap = sheetBmp.asImageBitmap(),
                contentDescription = "Batch contact sheet",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(160.dp).background(Color(wc.stage)),
              )
              report.rows.forEach { row ->
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(wc.panelElevated), RoundedCornerShape(3.dp))
                    .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp))
                    .padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    "#${row.rowIndex + 1} ${row.title} · ${row.status.label}",
                    style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
                  )
                  Text(
                    row.message,
                    style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
                  )
                  if (row.status != BatchRowStatus.SUCCESS) {
                    ArmedActionButton(label = "RETRY ROW", onClick = { onRetryBatchRow(report.id, row.rowIndex) })
                  }
                }
              }
            }
          }
        }

        M6Tab.GUIDES -> {
          ArmedCard {
            SectionLabel("COMPOSITIONAL INHERITANCE · GUIDES")
            Text(
              "Guides help align new compositions and stay excluded from exports unless you switch Export ON.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            OutlinedTextField(value = guideNameDraft, onValueChange = { guideNameDraft = it }, label = { Text("Guide Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ArmedActionButton(
                label = "DERIVE FROM ACTIVE DOC",
                enabled = activeDocument != null,
                onClick = { onDeriveGuideFromActiveDoc(guideNameDraft.ifBlank { "Saved Guide" }) },
              )
              formVaultItems.firstOrNull()?.let { fv ->
                ArmedActionButton(label = "DERIVE FROM ${fv.name.uppercase()}", onClick = { onDeriveGuideFromVault(fv) })
              }
            }
          }
          if (state.guides.isEmpty()) {
            ArmedCard {
              Text(
                "No saved guides yet. Derive one from the active composition or a Form Vault item above.",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
              )
            }
          } else {
            state.guides.forEach { g ->
              ArmedCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(g.name, style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp))
                    Text(
                      "${g.kind.label} · ${g.rules.size} role rule${if (g.rules.size == 1) "" else "s"} · Export: ${if (g.includeInExport) "ON" else "OFF (Separate)"}",
                      style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
                    )
                  }
                  Switch(checked = g.includeInExport, onCheckedChange = { onToggleGuideInExport(g.id) })
                }
                ArmedActionButton(
                  label = "APPLY TO ACTIVE COMPOSITION",
                  enabled = activeDocument != null,
                  onClick = { onApplyGuideToActiveDoc(g.id) },
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
          ArmedCard {
            SectionLabel("PHOTOGRAPH TO COMMISSION")
            Text(
              "Define lighting, framing, and forbidden clichés before a shoot.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            OutlinedTextField(value = commSubject, onValueChange = { commSubject = it }, label = { Text("Subject") }, minLines = 1, maxLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = commLight, onValueChange = { commLight = it }, label = { Text("Lighting Direction") }, minLines = 1, maxLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = commFraming, onValueChange = { commFraming = it }, label = { Text("Framing & Title-Safe Area") }, minLines = 1, maxLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = commForbidden, onValueChange = { commForbidden = it }, label = { Text("Forbidden Cliché") }, minLines = 1, maxLines = 2, modifier = Modifier.fillMaxWidth())
            ArmedActionButton(
              label = "SAVE ASSIGNMENT CARD",
              accent = true,
              onClick = { onCreateCommissionCard(commSubject, commLight, commFraming, commForbidden) },
              modifier = Modifier.fillMaxWidth(),
            )
            state.commissions.forEach { c ->
              Text(
                "• ${c.title}: ${c.subject} (${c.anchors.size} anchors)",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textPrimary), fontSize = 11.sp),
              )
            }
          }
        }

        M6Tab.FITTING -> {
          ArmedCard {
            SectionLabel("REVERSIBLE FITTING · TRY-ON BRANCH")
            Text(
              "Save alternative directions into independent named branches with art-direction notes. Your original edition stays untouched.",
              style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
            )
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FittingTargetKind.entries.forEach { fk ->
                ArmedActionButton(label = fk.label.uppercase(), selected = fitKind == fk, onClick = { fitKind = fk })
              }
            }
            OutlinedTextField(value = fitLabelDraft, onValueChange = { fitLabelDraft = it }, label = { Text("Branch Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = fitNoteDraft, onValueChange = { fitNoteDraft = it }, label = { Text("Art-Direction Note") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
            ArmedActionButton(
              label = "SAVE BRANCH SNAPSHOT",
              accent = true,
              enabled = activeDocument != null,
              onClick = { onAcceptFittingBranch(fitKind, fitLabelDraft, fitNoteDraft) },
              modifier = Modifier.fillMaxWidth(),
            )
            if (activeDocument == null) {
              Text(
                "Open a project first to save a branch snapshot.",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.warning), fontSize = 10.sp),
              )
            }
          }
          if (state.fittingBranches.isEmpty()) {
            ArmedCard {
              Text(
                "No fitting branches saved yet.",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
              )
            }
          } else {
            state.fittingBranches.forEach { b ->
              ArmedCard {
                Text("${b.name} (${b.targetKind.label})", style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp))
                if (b.artDirectionNote.isNotBlank()) {
                  Text(b.artDirectionNote, style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp))
                }
              }
            }
          }
        }

        M6Tab.EVIDENCE -> {
          // Separate Privacy Curtain card with independent switches & honest scope note
          ArmedCard {
            SectionLabel("PRIVACY CURTAIN")
            Row(
              modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("m6_privacy_switch_row"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Switch(
                checked = state.privacyCurtain.enabled,
                onCheckedChange = { en -> onUpdatePrivacyCurtain(state.privacyCurtain.copy(enabled = en)) },
                modifier = Modifier.testTag("m6_privacy_curtain_switch"),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  "Enable Privacy Curtain",
                  style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp),
                )
                Text(
                  "Hides private-restricted editions and redacts contact details inside presentation views.",
                  style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
                )
              }
            }
            Text(
              "Honest scope: Privacy Curtain only filters screens inside this app. It cannot protect files after you export or share them outside Callilathe X.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.accentSecondary), fontSize = 10.sp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
              modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("m6_rediscovery_switch_row"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Switch(
                checked = state.rediscoveryEnabled,
                onCheckedChange = onToggleRediscovery,
                modifier = Modifier.testTag("m6_rediscovery_switch"),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  "Show experiment rediscovery shelf",
                  style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 13.sp),
                )
                Text(
                  "Quietly surfaces paused sketches and open proof decisions below.",
                  style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
                )
              }
            }
          }

          // Separate Resume Shelf card
          ArmedCard {
            SectionLabel("RESUME SHELF (${resumeItems.size})")
            if (resumeItems.isEmpty()) {
              Text(
                "No open creative threads right now. New proof sheets and editions appear here automatically.",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
              )
            } else {
              resumeItems.forEach { item ->
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(wc.panelElevated), RoundedCornerShape(3.dp))
                    .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp))
                    .padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    "${if (item.isExperimentRediscovery) "◇ " else "◆ "}${item.title}",
                    style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
                  )
                  Text(
                    item.pendingDecision,
                    style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
                  )
                }
              }
            }
          }

          // Separate Archive of Evidence card
          ArmedCard {
            SectionLabel("ARCHIVE OF EVIDENCE")
            Text(
              "Conceived, Made, Finished, and Witnessed are independent declarations. Exporting a file does not mark it Finished or Published.",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            if (targetEdition == null) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(Color(wc.panelElevated), RoundedCornerShape(3.dp))
                  .border(1.dp, Color(wc.warning), RoundedCornerShape(3.dp))
                  .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  "No visible release edition selected. Pin an edition first in the Editions tab (or turn off Privacy Curtain if all editions are private).",
                  style = type.style(TypographyRole.BODY).copy(color = Color(wc.warning), fontSize = 12.sp),
                  modifier = Modifier.testTag("m6_evidence_missing_edition"),
                )
                ArmedActionButton(
                  label = "GO TO EDITIONS TAB",
                  onClick = { activeTab = M6Tab.EDITIONS; onTabSelected(M6Tab.EDITIONS) },
                )
              }
            } else {
              Text(
                "Target edition: ${targetEdition.title} · ${targetEdition.versionLabel}",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.accentSecondary), fontSize = 12.sp),
                modifier = Modifier.testTag("m6_evidence_target"),
              )
              if (visibleEditions.size > 1) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  visibleEditions.forEach { ed ->
                    ArmedActionButton(
                      label = ed.title.take(18),
                      selected = targetEdition.id == ed.id,
                      onClick = { selectedEditionId = ed.id },
                    )
                  }
                }
              }
            }

            Text(
              "Select stage",
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth().testTag("m6_evidence_stage_row"),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              EvidenceStage.entries.forEach { st ->
                ArmedActionButton(
                  label = st.label.uppercase(),
                  selected = evStage == st,
                  onClick = { evStage = st },
                  testTag = "m6_ev_stage_${st.name.lowercase()}",
                )
              }
            }

            OutlinedTextField(
              value = evRefDraft,
              onValueChange = { evRefDraft = it },
              label = { Text("Required Evidence Reference (Brief / SHA / Encounter)") },
              minLines = 1,
              maxLines = 3,
              modifier = Modifier.fillMaxWidth().testTag("m6_ev_ref_input"),
            )
            OutlinedTextField(
              value = evNotesDraft,
              onValueChange = { evNotesDraft = it },
              label = { Text("Notes (optional)") },
              minLines = 2,
              maxLines = 4,
              modifier = Modifier.fillMaxWidth().testTag("m6_ev_notes_input"),
            )
            if (evStage == EvidenceStage.WITNESSED) {
              Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Switch(checked = evDraftOnly, onCheckedChange = { evDraftOnly = it })
                Text(
                  "Mark as Draft Witness (never relabels an edition as Finished)",
                  style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
                  modifier = Modifier.weight(1f),
                )
              }
            }
            ArmedActionButton(
              label = "RECORD EVIDENCE",
              accent = true,
              enabled = targetEdition != null && evRefDraft.isNotBlank(),
              onClick = {
                if (targetEdition != null) {
                  onRecordEvidence(targetEdition.id, evStage, evRefDraft.trim(), evNotesDraft.trim(), evDraftOnly)
                  evRefDraft = ""
                  evNotesDraft = ""
                }
              },
              modifier = Modifier.fillMaxWidth(),
              testTag = "m6_record_evidence_btn",
            )
            if (targetEdition != null && evRefDraft.isBlank()) {
              Text(
                "Enter an evidence reference above to enable Record Evidence.",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
              )
            }

            if (state.evidenceRecords.isNotEmpty()) {
              Spacer(modifier = Modifier.height(4.dp))
              SectionLabel("SAVED RECORDS (${state.evidenceRecords.size})")
              state.evidenceRecords.forEach { r ->
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(wc.panelElevated), RoundedCornerShape(3.dp))
                    .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp))
                    .padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    "[${r.stage.label}${if (r.isDraftWitness) " · DRAFT" else ""}] ${r.title}",
                    style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
                  )
                  Text(
                    "Ref: ${r.evidenceRef}",
                    style = type.style(TypographyRole.NUMERICAL).copy(color = Color(wc.accentSecondary), fontSize = 10.sp),
                  )
                  if (r.notes.isNotBlank()) {
                    Text(
                      r.notes,
                      style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
                    )
                  }
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(28.dp))
    }
  }
}
