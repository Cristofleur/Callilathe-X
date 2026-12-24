package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ChamberKey
import com.example.domain.model.CropFitMode
import com.example.domain.model.NormalizedRect
import com.example.domain.model.ProsceniumBoard
import com.example.domain.model.ProsceniumCellContent
import com.example.domain.model.ProsceniumCropRatio
import com.example.domain.model.ProsceniumFrameSimulation
import com.example.domain.model.ProsceniumPost
import com.example.domain.model.TypographyRole
import com.example.domain.proscenium.ProsceniumEngine
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ArmedCard
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.components.ParameterSliderRow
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

/**
 * M1 Proscenium — Local Offline Release Rehearsal.
 *
 * Strictly offline: zero social login, zero uploads, zero cloud synchronization, zero publishing.
 * Reordering posts never reorders slides inside a carousel; switching crop ratios never mutates
 * other ratios or source master documents.
 */
@Composable
fun ProsceniumScreen(
  board: ProsceniumBoard,
  activeDocumentId: String?,
  activeDocumentTitle: String?,
  activeDocumentUpdatedAt: Long?,
  isBusy: Boolean,
  loadPreviewBitmap: suspend (String) -> Bitmap?,
  onSetStep: (Int) -> Unit,
  onToggleEmptyBoard: () -> Unit,
  onResetSampleBoard: () -> Unit,
  onTogglePriorPin: (String) -> Unit,
  onReplacePriorImage: (priorId: String, uri: Uri) -> Unit,
  onMovePost: (fromIndex: Int, toIndex: Int) -> Unit,
  onUpdatePost: (postId: String, transform: (ProsceniumPost) -> ProsceniumPost) -> Unit,
  onImportSlideImage: (postId: String, slideId: String?, uri: Uri) -> Unit,
  onReorderSlide: (postId: String, fromIndex: Int, toIndex: Int) -> Unit,
  onLinkActiveDocument: (postId: String) -> Unit,
  onRefreshPostRevision: (postId: String) -> Unit,
  onExportRehearsalZipUri: (Uri) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  var selectedPostId by remember(board.id) { mutableStateOf(board.drafts.firstOrNull()?.id) }
  var pendingPriorReplaceId by remember { mutableStateOf<String?>(null) }
  var pendingSlideTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }

  val selectedPostIndex = board.drafts.indexOfFirst { it.id == selectedPostId }.takeIf { it >= 0 } ?: 0
  val selectedPost = board.drafts.getOrNull(selectedPostIndex)

  val projection = remember(board) { ProsceniumEngine.projectGrid(board, board.activeStep) }

  val pickPriorPhoto =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val pid = pendingPriorReplaceId
      pendingPriorReplaceId = null
      if (uri != null && pid != null) onReplacePriorImage(pid, uri)
    }

  val pickSlidePhoto =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val target = pendingSlideTarget
      pendingSlideTarget = null
      if (uri != null && target != null) onImportSlideImage(target.first, target.second, uri)
    }

  val exportZipLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      if (uri != null) onExportRehearsalZipUri(uri)
    }

  val wc = LocalActiveWardrobe.current.colors
  val roleStyles = LocalVestiaryTypography.current

  // Background-free empty state uses plain dark surface; normal studio keeps Armed Elegance backdrop
  val content: @Composable () -> Unit = {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      ChamberHeaderBar(
        chamberKey = ChamberKey.PROSCENIUM,
        defaultTitle = "PROSCENIUM",
        onBack = onBack,
        backContentDescription = "Back",
        backTestTag = "proscenium_back_button",
        trailingContent = {
          ArmedGlyphButton(
            glyph = ArmedGlyph.EXPORT,
            contentDescription = "Export rehearsal ZIP",
            onClick = { exportZipLauncher.launch("proscenium-rehearsal.zip") },
            enabled = !isBusy,
            testTag = "proscenium_export_zip_button",
          )
        },
      )
      Text(
        text = roleStyles.format(TypographyRole.ANNOTATION, "${board.name} · LOCAL OFFLINE REHEARSAL"),
        fontFamily = roleStyles.family(TypographyRole.ANNOTATION),
        fontSize = 9.sp,
        color = Color(wc.accentSecondary),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
      )

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 20.dp))

      if (isBusy) {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          color = Color(wc.active),
          trackColor = Color(wc.panel),
        )
      }

      Column(
        modifier =
          Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Explicit offline / non-publication notice
        ArmedCard(contentPadding = 10.dp) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "OFFLINE REHEARSAL ONLY — No login, upload, sync, or publication. Export creates a local Made record.",
              fontFamily = DmMonoFamily,
              fontSize = 10.sp,
              color = ArmedElegancePalette.Platinum,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            ArmedActionButton(
              label = if (board.isEmptyBoard) "SAMPLE BOARD" else "START EMPTY",
              onClick = onToggleEmptyBoard,
              testTag = "proscenium_toggle_empty_board",
            )
          }
        }

        // Release Scrubber: Before / Post 1 / Post 2 / Post 3
        Surface(
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Panel,
          border = BorderStroke(1.dp, ArmedElegancePalette.Line),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              SectionLabel("RELEASE SCRUBBER", modifier = Modifier.weight(1f))
              Text(
                text = "Step ${projection.step}/${board.drafts.size}",
                fontFamily = DmMonoFamily,
                fontSize = 10.sp,
                color = ArmedElegancePalette.Poison,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ArmedActionButton(
                label = "BEFORE",
                selected = board.activeStep == 0,
                onClick = { onSetStep(0) },
                testTag = "proscenium_step_0",
              )
              board.drafts.forEachIndexed { idx, post ->
                ArmedActionButton(
                  label = "POST ${idx + 1}",
                  selected = board.activeStep == idx + 1,
                  onClick = { onSetStep(idx + 1) },
                  testTag = "proscenium_step_${idx + 1}",
                )
              }
              ArmedActionButton(
                label = "RESET PROOF",
                onClick = onResetSampleBoard,
                testTag = "proscenium_reset_proof",
              )
            }
            Text(
              text = "Chronological release: ${board.drafts.mapIndexed { i, p -> "${i + 1}. ${p.title}" }.joinToString("  →  ")}",
              fontFamily = DmMonoFamily,
              fontSize = 10.sp,
              color = ArmedElegancePalette.Platinum,
            )
          }
        }

        // 3-Column Projected Wall
        Surface(
          shape = RoundedCornerShape(3.dp),
          color = if (board.isEmptyBoard) Color.Black else ArmedElegancePalette.Panel,
          border = BorderStroke(1.dp, ArmedElegancePalette.Line),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("PROJECTED 3-COLUMN WALL (TOP ROW = NEWEST)")
            val rows = projection.visibleCells.chunked(ProsceniumEngine.COLUMNS)
            rows.forEachIndexed { rIdx, rowCells ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                rowCells.forEachIndexed { cIdx, cell ->
                  ProsceniumGridCellView(
                    cell = cell,
                    isSelected = cell is ProsceniumCellContent.DraftCell && cell.post.id == selectedPost?.id,
                    isStale = cell is ProsceniumCellContent.DraftCell &&
                      cell.post.sourceDocumentId == activeDocumentId &&
                      ProsceniumEngine.isPostRevisionStale(cell.post, activeDocumentUpdatedAt),
                    loadPreviewBitmap = loadPreviewBitmap,
                    onClickDraft = { postId -> selectedPostId = postId },
                    onTogglePriorPin = onTogglePriorPin,
                    onReplacePrior = { pid ->
                      pendingPriorReplaceId = pid
                      pickPriorPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).testTag("proscenium_cell_${rIdx}_$cIdx"),
                  )
                }
                repeat(ProsceniumEngine.COLUMNS - rowCells.size) {
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }

            if (projection.leavingVisibleRows.isNotEmpty()) {
              Surface(
                shape = RoundedCornerShape(3.dp),
                color = ArmedElegancePalette.Noir,
                border = BorderStroke(1.dp, ArmedElegancePalette.Brass),
                modifier = Modifier.fillMaxWidth().testTag("proscenium_leaving_rows_card"),
              ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "WHAT LEAVES THE ROOM (${projection.leavingVisibleRows.size})",
                    fontFamily = DmMonoFamily,
                    fontSize = 10.sp,
                    color = ArmedElegancePalette.Brass,
                  )
                  Text(
                    text = projection.leavingVisibleRows.joinToString(", ") { it.label },
                    fontFamily = DmSansFamily,
                    fontSize = 11.sp,
                    color = ArmedElegancePalette.Ivory,
                  )
                }
              }
            }
          }
        }

        // Draft Post Queue (accessible reorder equivalents — never reorders carousel slides)
        Surface(
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Panel,
          border = BorderStroke(1.dp, ArmedElegancePalette.Line),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("CHRONOLOGICAL DRAFT ORDER")
            board.drafts.forEachIndexed { idx, post ->
              val isSel = post.id == selectedPost?.id
              val stale = activeDocumentId != null &&
                post.sourceDocumentId == activeDocumentId &&
                ProsceniumEngine.isPostRevisionStale(post, activeDocumentUpdatedAt)
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .background(if (isSel) ArmedElegancePalette.PanelElevated else ArmedElegancePalette.Noir, RoundedCornerShape(3.dp))
                    .border(1.dp, if (isSel) ArmedElegancePalette.Active else ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
                    .clickable { selectedPostId = post.id }
                    .padding(10.dp)
                    .testTag("proscenium_draft_row_$idx"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = "${idx + 1}. ${post.title}",
                    fontFamily = DmSansFamily,
                    fontSize = 13.sp,
                    color = ArmedElegancePalette.Ivory,
                    modifier = Modifier.weight(1f),
                  )
                  Text(
                    text = "${post.activeRatio.label} · ${post.slides.size} slide${if (post.slides.size == 1) "" else "s"}",
                    fontFamily = DmMonoFamily,
                    fontSize = 10.sp,
                    color = ArmedElegancePalette.Platinum,
                  )
                }
                if (stale) {
                  Text(
                    text = "STALE PREVIEW: Linked revision has newer edits.",
                    fontFamily = DmMonoFamily,
                    fontSize = 10.sp,
                    color = ArmedElegancePalette.Danger,
                  )
                }
                Row(
                  modifier = Modifier.horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  ArmedActionButton(
                    label = "EARLIER ↑",
                    enabled = idx > 0,
                    onClick = { onMovePost(idx, idx - 1) },
                    testTag = "proscenium_move_earlier_$idx",
                  )
                  ArmedActionButton(
                    label = "LATER ↓",
                    enabled = idx < board.drafts.lastIndex,
                    onClick = { onMovePost(idx, idx + 1) },
                    testTag = "proscenium_move_later_$idx",
                  )
                  if (stale && activeDocumentId != null) {
                    ArmedActionButton(
                      label = "REFRESH REV",
                      accent = true,
                      onClick = { onRefreshPostRevision(post.id) },
                      testTag = "proscenium_refresh_rev_$idx",
                    )
                  }
                }
              }
            }
          }
        }

        // Selected Draft Inspector: Independent Crop Simulation, Artwork Preview, Metadata, Carousel Slides
        if (selectedPost != null) {
          val activeRatio = selectedPost.activeRatio
          val sim = selectedPost.crops[activeRatio] ?: ProsceniumFrameSimulation()
          val leadSlide = selectedPost.slides.firstOrNull()
          var leadBmp by remember(leadSlide?.assetSha256) { mutableStateOf<Bitmap?>(null) }
          LaunchedEffect(leadSlide?.assetSha256) {
            leadBmp = leadSlide?.assetSha256?.let { loadPreviewBitmap(it) }
          }

          val previewWarning = remember(leadBmp, sim, activeRatio) {
            val bmp = leadBmp
            if (bmp != null) {
              ProsceniumEngine.computeCropPlacement(
                bmp.width, bmp.height,
                1000f, 1000f / activeRatio.aspect,
                sim,
              ).focalWarning
            } else {
              false
            }
          }

          Surface(
            shape = RoundedCornerShape(3.dp),
            color = ArmedElegancePalette.Panel,
            border = BorderStroke(1.dp, ArmedElegancePalette.Line),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              SectionLabel("INSPECT: ${selectedPost.title.uppercase()}")

              // Keep artwork visible during editing
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(Color.Black, RoundedCornerShape(3.dp))
                    .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier
                      .aspectRatio(activeRatio.aspect, matchHeightConstraintsFirst = activeRatio.aspect <= 1f)
                      .background(Color(leadSlide?.placeholderColorArgb ?: 0xFF39234F.toInt()))
                      .border(1.dp, if (previewWarning) ArmedElegancePalette.Danger else ArmedElegancePalette.Brass)
                      .clipToBounds(),
                  contentAlignment = Alignment.Center,
                ) {
                  val bmp = leadBmp
                  if (bmp != null && !bmp.isRecycled) {
                    Image(
                      bitmap = bmp.asImageBitmap(),
                      contentDescription = selectedPost.altText.ifBlank { selectedPost.title },
                      contentScale = if (sim.fitMode == CropFitMode.FIT) ContentScale.Fit else ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                      Text(
                        text = leadSlide?.placeholderGlyph ?: "◆",
                        fontFamily = BodoniModaFamily,
                        fontSize = 36.sp,
                        color = ArmedElegancePalette.Ivory,
                      )
                      Text(
                        text = "${activeRatio.label} · ${sim.fitMode.label}",
                        fontFamily = DmMonoFamily,
                        fontSize = 9.sp,
                        color = ArmedElegancePalette.Platinum,
                      )
                    }
                  }
                }
              }

              if (previewWarning) {
                Text(
                  text = "FOCAL PROTECTION WARNING: Protected region is clipped in ${activeRatio.label}. Switch to Show Full or adjust offset.",
                  fontFamily = DmMonoFamily,
                  fontSize = 10.sp,
                  color = ArmedElegancePalette.Danger,
                )
              }

              // Independent crop ratio chips
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                ProsceniumCropRatio.entries.forEach { ratio ->
                  ArmedActionButton(
                    label = ratio.label,
                    selected = activeRatio == ratio,
                    onClick = { onUpdatePost(selectedPost.id) { it.copy(activeRatio = ratio) } },
                    testTag = "proscenium_ratio_${ratio.name.lowercase()}",
                  )
                }
              }

              // Fit / Fill & Focal Protection
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                ArmedActionButton(
                  label = "FILL",
                  selected = sim.fitMode == CropFitMode.FILL,
                  onClick = {
                    onUpdatePost(selectedPost.id) {
                      ProsceniumEngine.updateCropForRatio(it, activeRatio, sim.copy(fitMode = CropFitMode.FILL))
                    }
                  },
                )
                ArmedActionButton(
                  label = "SHOW FULL (FIT)",
                  selected = sim.fitMode == CropFitMode.FIT,
                  onClick = {
                    onUpdatePost(selectedPost.id) {
                      ProsceniumEngine.updateCropForRatio(it, activeRatio, sim.copy(fitMode = CropFitMode.FIT))
                    }
                  },
                )
                ArmedActionButton(
                  label = if (sim.focalRegion != null) "CLEAR FOCAL BOX" else "PROTECT CENTER",
                  selected = sim.focalRegion != null,
                  onClick = {
                    val nextFocal = if (sim.focalRegion != null) null else NormalizedRect(0.2f, 0.2f, 0.8f, 0.8f)
                    onUpdatePost(selectedPost.id) {
                      ProsceniumEngine.updateCropForRatio(it, activeRatio, sim.copy(focalRegion = nextFocal))
                    }
                  },
                )
              }

              ParameterSliderRow(
                label = "OFFSET X (${activeRatio.label})",
                value = sim.offsetX,
                range = -1f..1f,
                valueText = "%.2f".format(sim.offsetX),
                onValueChange = { v ->
                  onUpdatePost(selectedPost.id) {
                    ProsceniumEngine.updateCropForRatio(it, activeRatio, sim.copy(offsetX = v))
                  }
                },
              )
              ParameterSliderRow(
                label = "OFFSET Y (${activeRatio.label})",
                value = sim.offsetY,
                range = -1f..1f,
                valueText = "%.2f".format(sim.offsetY),
                onValueChange = { v ->
                  onUpdatePost(selectedPost.id) {
                    ProsceniumEngine.updateCropForRatio(it, activeRatio, sim.copy(offsetY = v))
                  }
                },
              )
              ParameterSliderRow(
                label = "ZOOM (${activeRatio.label})",
                value = sim.zoom,
                range = 1f..3f,
                valueText = "%.2fx".format(sim.zoom),
                onValueChange = { v ->
                  onUpdatePost(selectedPost.id) {
                    ProsceniumEngine.updateCropForRatio(it, activeRatio, sim.copy(zoom = v))
                  }
                },
              )

              // Linked source revision actions
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                ArmedActionButton(
                  label = "REPLACE LEAD IMAGE",
                  onClick = {
                    pendingSlideTarget = selectedPost.id to selectedPost.slides.firstOrNull()?.id
                    pickSlidePhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  },
                )
                ArmedActionButton(
                  label = "ADD SLIDE",
                  onClick = {
                    pendingSlideTarget = selectedPost.id to null
                    pickSlidePhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  },
                )
                if (activeDocumentId != null) {
                  ArmedActionButton(
                    label = "LINK DOC: ${(activeDocumentTitle ?: "Active").take(14)}",
                    onClick = { onLinkActiveDocument(selectedPost.id) },
                  )
                }
              }

              // Carousel slide reordering (strictly independent from board post order)
              if (selectedPost.slides.isNotEmpty()) {
                SectionLabel("CAROUSEL SLIDES (${selectedPost.slides.size}) — INDEPENDENT OF POST ORDER")
                selectedPost.slides.forEachIndexed { sIdx, slide ->
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .background(ArmedElegancePalette.Noir, RoundedCornerShape(3.dp))
                        .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = "${sIdx + 1}. ${slide.title}",
                      fontFamily = DmMonoFamily,
                      fontSize = 11.sp,
                      color = ArmedElegancePalette.Ivory,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    ArmedActionButton(
                      label = "←",
                      enabled = sIdx > 0,
                      onClick = { onReorderSlide(selectedPost.id, sIdx, sIdx - 1) },
                    )
                    ArmedActionButton(
                      label = "→",
                      enabled = sIdx < selectedPost.slides.lastIndex,
                      onClick = { onReorderSlide(selectedPost.id, sIdx, sIdx + 1) },
                    )
                  }
                }
              }

              OutlinedTextField(
                value = selectedPost.caption,
                onValueChange = { txt -> onUpdatePost(selectedPost.id) { it.copy(caption = txt) } },
                label = { Text("Caption (supports long copy)", fontFamily = DmMonoFamily, fontSize = 10.sp) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("proscenium_caption_input"),
              )
              OutlinedTextField(
                value = selectedPost.altText,
                onValueChange = { txt -> onUpdatePost(selectedPost.id) { it.copy(altText = txt) } },
                label = { Text("Alt Text (accessible description)", fontFamily = DmMonoFamily, fontSize = 10.sp) },
                minLines = 1,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("proscenium_alt_text_input"),
              )
              OutlinedTextField(
                value = selectedPost.credits,
                onValueChange = { txt -> onUpdatePost(selectedPost.id) { it.copy(credits = txt) } },
                label = { Text("Credits / Notes", fontFamily = DmMonoFamily, fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )

              ArmedActionButton(
                label = "EXPORT REHEARSAL BUNDLE (.ZIP)",
                accent = true,
                enabled = !isBusy,
                onClick = { exportZipLauncher.launch("proscenium-rehearsal.zip") },
                testTag = "proscenium_export_bundle_cta",
              )
            }
          }
        }
      }
    }
  }

  if (board.isEmptyBoard) {
    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
      content()
    }
  } else {
    VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
      content()
    }
  }
}

@Composable
private fun ProsceniumGridCellView(
  cell: ProsceniumCellContent,
  isSelected: Boolean,
  isStale: Boolean,
  loadPreviewBitmap: suspend (String) -> Bitmap?,
  onClickDraft: (String) -> Unit,
  onTogglePriorPin: (String) -> Unit,
  onReplacePrior: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val sha =
    when (cell) {
      is ProsceniumCellContent.DraftCell -> cell.post.slides.firstOrNull()?.assetSha256
      is ProsceniumCellContent.PriorCell -> cell.tile.assetSha256
      ProsceniumCellContent.EmptyCell -> null
    }
  var bmp by remember(sha) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(sha) { bmp = sha?.let { loadPreviewBitmap(it) } }

  val borderColor =
    when {
      isSelected -> ArmedElegancePalette.Active
      isStale -> ArmedElegancePalette.Danger
      cell is ProsceniumCellContent.PriorCell && cell.tile.isPinned -> ArmedElegancePalette.Brass
      else -> ArmedElegancePalette.Line
    }

  val desc =
    when (cell) {
      is ProsceniumCellContent.DraftCell -> "Draft release ${cell.releaseNumber}: ${cell.post.title}"
      is ProsceniumCellContent.PriorCell -> "${cell.tile.label}${if (cell.tile.isPinned) " (pinned)" else ""}"
      ProsceniumCellContent.EmptyCell -> "Empty grid cell"
    }

  Box(
    modifier =
      modifier
        .aspectRatio(0.75f)
        .defaultMinSize(minHeight = 48.dp)
        .background(
          color =
            when (cell) {
              is ProsceniumCellContent.DraftCell -> Color(cell.post.slides.firstOrNull()?.placeholderColorArgb ?: 0xFF39234F.toInt())
              is ProsceniumCellContent.PriorCell -> Color(cell.tile.placeholderColorArgb)
              ProsceniumCellContent.EmptyCell -> Color.Transparent
            },
          shape = RoundedCornerShape(3.dp),
        )
        .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(3.dp))
        .semantics { contentDescription = desc }
        .clickable(enabled = cell !is ProsceniumCellContent.EmptyCell) {
          when (cell) {
            is ProsceniumCellContent.DraftCell -> onClickDraft(cell.post.id)
            is ProsceniumCellContent.PriorCell -> onTogglePriorPin(cell.tile.id)
            ProsceniumCellContent.EmptyCell -> Unit
          }
        }
        .padding(4.dp),
  ) {
    val loaded = bmp
    if (loaded != null && !loaded.isRecycled) {
      Image(
        bitmap = loaded.asImageBitmap(),
        contentDescription = desc,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }

    when (cell) {
      is ProsceniumCellContent.DraftCell -> {
        Column(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "POST ${cell.releaseNumber}${if (isStale) " !" else ""}",
            fontFamily = DmMonoFamily,
            fontSize = 8.sp,
            color = if (isStale) ArmedElegancePalette.Danger else ArmedElegancePalette.Poison,
            modifier = Modifier.background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 3.dp, vertical = 1.dp),
          )
          if (loaded == null) {
            Text(
              text = cell.post.slides.firstOrNull()?.placeholderGlyph ?: "◆",
              fontFamily = BodoniModaFamily,
              fontSize = 24.sp,
              color = ArmedElegancePalette.Ivory,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Text(
            text = cell.post.title,
            fontFamily = DmMonoFamily,
            fontSize = 8.sp,
            color = ArmedElegancePalette.Ivory,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 3.dp, vertical = 1.dp),
          )
        }
      }
      is ProsceniumCellContent.PriorCell -> {
        Column(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = if (cell.tile.isPinned) "PIN" else "PRIOR",
              fontFamily = DmMonoFamily,
              fontSize = 8.sp,
              color = if (cell.tile.isPinned) ArmedElegancePalette.Brass else ArmedElegancePalette.Platinum,
              modifier = Modifier.background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 3.dp, vertical = 1.dp),
            )
            Text(
              text = "IMG",
              fontFamily = DmMonoFamily,
              fontSize = 8.sp,
              color = ArmedElegancePalette.Active,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .background(Color.Black.copy(alpha = 0.6f))
                  .clickable { onReplacePrior(cell.tile.id) }
                  .padding(horizontal = 3.dp, vertical = 1.dp),
            )
          }
          if (loaded == null) {
            Text(
              text = cell.tile.placeholderGlyph,
              fontFamily = BodoniModaFamily,
              fontSize = 20.sp,
              color = ArmedElegancePalette.Platinum,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Text(
            text = cell.tile.label,
            fontFamily = DmMonoFamily,
            fontSize = 8.sp,
            color = ArmedElegancePalette.Platinum,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 3.dp, vertical = 1.dp),
          )
        }
      }
      ProsceniumCellContent.EmptyCell -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("EMPTY", fontFamily = DmMonoFamily, fontSize = 8.sp, color = ArmedElegancePalette.Line)
        }
      }
    }
  }
}
