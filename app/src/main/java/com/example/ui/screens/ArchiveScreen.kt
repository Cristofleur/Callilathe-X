package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.domain.model.ChamberKey
import com.example.domain.model.DocumentStatus
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TypographyRole
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedGlyphIcon
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.FelinePrimaryMark
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import com.example.ui.theme.VelvetAtmosphereBackdrop
import com.example.ui.theme.VestiarySurfaceOverlay
import java.io.File

private enum class ArchiveFilter(val label: String) {
  ALL("ALL"),
  DRAFTS("DRAFTS"),
  FINISHED("FINISHED"),
}

private enum class ArchiveSort(val label: String) {
  LAST_EDITED("Last edited"),
  TITLE("Name A–Z"),
}

@Composable
fun ArchiveScreen(
  projects: List<ProjectEntity>,
  onBack: () -> Unit,
  onNewComposition: () -> Unit,
  onOpenProject: (String) -> Unit,
  onDuplicateProject: (String) -> Unit,
  onRenameProject: (String, String) -> Unit,
  onToggleStatus: (String) -> Unit,
  onDeleteProject: (String) -> Unit,
  onOpenCommandDrawer: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  var query by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(ArchiveFilter.ALL) }
  var sort by remember { mutableStateOf(ArchiveSort.LAST_EDITED) }
  var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }
  var renameText by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<ProjectEntity?>(null) }

  val visibleProjects =
    remember(projects, query, filter, sort) {
      val trimmed = query.trim().lowercase()
      val filtered =
        projects.filter { p ->
          val matchesFilter =
            when (filter) {
              ArchiveFilter.ALL -> true
              ArchiveFilter.DRAFTS -> p.status == DocumentStatus.DRAFT.name
              ArchiveFilter.FINISHED -> p.status == DocumentStatus.FINISHED.name
            }
          val matchesQuery =
            trimmed.isEmpty() ||
              p.title.lowercase().contains(trimmed) ||
              "${p.widthPx}x${p.heightPx}".contains(trimmed)
          matchesFilter && matchesQuery
        }
      when (sort) {
        ArchiveSort.LAST_EDITED -> filtered.sortedByDescending { it.updatedAt }
        ArchiveSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
      }
    }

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
        chamberKey = ChamberKey.ARCHIVE,
        defaultTitle = stringResource(R.string.archive_title),
        onBack = onBack,
        backContentDescription = stringResource(R.string.a11y_back),
        backTestTag = "archive_back_button",
        trailingContent = {
          ArmedGlyphButton(
            glyph = ArmedGlyph.ADD,
            contentDescription = stringResource(R.string.archive_new_composition),
            onClick = onNewComposition,
            testTag = "archive_add_button",
          )
          ArmedGlyphButton(
            glyph = ArmedGlyph.MENU,
            contentDescription = "Command drawer",
            onClick = onOpenCommandDrawer,
            testTag = "archive_menu_button",
          )
        },
      )

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      Spacer(modifier = Modifier.height(10.dp))

      // Search input
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(48.dp)
            .background(Color(wc.panel), RoundedCornerShape(3.dp))
            .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ArmedGlyphIcon(
          glyph = ArmedGlyph.SEARCH,
          tint = Color(wc.textSecondary),
          iconSize = 18.dp,
        )
        BasicTextField(
          value = query,
          onValueChange = { query = it },
          singleLine = true,
          cursorBrush = SolidColor(Color(wc.active)),
          textStyle =
            TextStyle(
              fontFamily = roleStyles.family(TypographyRole.BODY),
              fontSize = 14.sp,
              color = Color(wc.textPrimary),
            ),
          modifier = Modifier.weight(1f).testTag("archive_search_input"),
          decorationBox = { inner ->
            if (query.isEmpty()) {
              Text(
                text = stringResource(R.string.archive_search_hint),
                fontFamily = roleStyles.family(TypographyRole.BODY),
                fontSize = 14.sp,
                color = Color(wc.textSecondary).copy(alpha = 0.6f),
              )
            }
            inner()
          },
        )
        if (query.isNotEmpty()) {
          ArmedGlyphButton(
            glyph = ArmedGlyph.CLOSE,
            contentDescription = stringResource(R.string.a11y_clear_search),
            onClick = { query = "" },
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Filter & Sort bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ArchiveFilter.entries.forEach { tab ->
            val selected = tab == filter
            Column(
              modifier =
                Modifier
                  .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                  .clickable { filter = tab }
                  .padding(horizontal = 8.dp, vertical = 10.dp)
                  .testTag("archive_filter_${tab.name.lowercase()}"),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = tab.label,
                fontFamily = DmMonoFamily,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                color = if (selected) ArmedElegancePalette.Ivory else ArmedElegancePalette.Platinum.copy(alpha = 0.72f),
              )
              Spacer(modifier = Modifier.height(4.dp))
              if (selected) {
                Box(
                  modifier =
                    Modifier
                      .width(36.dp)
                      .height(2.dp)
                      .background(ArmedElegancePalette.Magenta),
                )
              }
            }
          }
        }

        Surface(
          onClick = {
            sort = if (sort == ArchiveSort.LAST_EDITED) ArchiveSort.TITLE else ArchiveSort.LAST_EDITED
          },
          color = Color.Transparent,
          shape = RoundedCornerShape(3.dp),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("archive_sort_button"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
              text = sort.label,
              fontFamily = DmMonoFamily,
              fontSize = 11.sp,
              color = ArmedElegancePalette.Platinum,
            )
          }
        }
      }

      HorizontalDivider(color = ArmedElegancePalette.Line.copy(alpha = 0.65f))

      if (visibleProjects.isEmpty()) {
        Box(
          modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            FelinePrimaryMark(modifier = Modifier.size(68.dp))
            Text(
              text =
                if (projects.isEmpty()) {
                  stringResource(R.string.archive_empty_title)
                } else {
                  stringResource(R.string.archive_no_matches)
                },
              fontFamily = roleStyles.family(TypographyRole.HEADING),
              fontSize = 15.sp,
              color = Color(wc.textPrimary),
            )
            Text(
              text = stringResource(R.string.archive_empty_body),
              fontFamily = roleStyles.family(TypographyRole.BODY),
              fontSize = 13.sp,
              color = Color(wc.textSecondary).copy(alpha = 0.8f),
              textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
          }
        }
      } else {
        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 158.dp),
          contentPadding = PaddingValues(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f).fillMaxWidth().testTag("archive_grid"),
        ) {
          items(visibleProjects, key = { it.id }) { project ->
            ArchiveProjectCard(
              project = project,
              onOpen = { onOpenProject(project.id) },
              onDuplicate = { onDuplicateProject(project.id) },
              onRename = {
                renameText = project.title
                renameTarget = project
              },
              onToggleStatus = { onToggleStatus(project.id) },
              onDelete = { deleteTarget = project },
            )
          }
        }
      }

      // Pinned bottom CTA matching Plate 02
      Surface(
        onClick = onNewComposition,
        shape = RoundedCornerShape(3.dp),
        color = Color(wc.background).copy(alpha = 0.92f),
        border = BorderStroke(1.5.dp, Color(wc.accentPrimary)),
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(52.dp)
            .testTag("archive_new_composition_button"),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          VestiarySurfaceOverlay(slot = SurfaceTextureSlot.BUTTON, modifier = Modifier.matchParentSize())
          Text(
            text = roleStyles.format(TypographyRole.BUTTON, stringResource(R.string.archive_new_composition)),
            fontFamily = roleStyles.family(TypographyRole.BUTTON),
            fontSize = 13.sp,
            letterSpacing = 2.2.sp,
            color = Color(wc.textPrimary),
          )
        }
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = ArmedElegancePalette.Panel,
      title = {
        Text(
          text = stringResource(R.string.dialog_rename_project),
          color = ArmedElegancePalette.Ivory,
        )
      },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
          label = { Text(stringResource(R.string.label_title)) },
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onRenameProject(target.id, renameText)
            renameTarget = null
          },
        ) {
          Text(stringResource(R.string.action_save), color = ArmedElegancePalette.Active)
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) {
          Text(stringResource(R.string.action_cancel), color = ArmedElegancePalette.Platinum)
        }
      },
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      containerColor = ArmedElegancePalette.Panel,
      title = {
        Text(
          text = stringResource(R.string.dialog_delete_project_title),
          color = ArmedElegancePalette.Ivory,
        )
      },
      text = {
        Text(
          text = stringResource(R.string.dialog_delete_project_body, target.title),
          color = ArmedElegancePalette.Platinum,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteProject(target.id)
            deleteTarget = null
          },
        ) {
          Text(stringResource(R.string.action_delete), color = ArmedElegancePalette.Danger)
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) {
          Text(stringResource(R.string.action_cancel), color = ArmedElegancePalette.Platinum)
        }
      },
    )
  }
}

@Composable
private fun ArchiveProjectCard(
  project: ProjectEntity,
  onOpen: () -> Unit,
  onDuplicate: () -> Unit,
  onRename: () -> Unit,
  onToggleStatus: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val thumbBitmap =
    remember(project.thumbnailPath, project.updatedAt) {
      val path = project.thumbnailPath ?: return@remember null
      val file = File(path)
      if (!file.exists()) return@remember null
      runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
    }
  val isFinished = project.status == DocumentStatus.FINISHED.name

  Surface(
    onClick = onOpen,
    shape = RoundedCornerShape(3.dp),
    color = ArmedElegancePalette.Panel,
    border = BorderStroke(1.dp, ArmedElegancePalette.Line),
    modifier = Modifier.fillMaxWidth().testTag("project_card_${project.id}"),
  ) {
    Column {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .aspectRatio(1.1f)
            .clipToBounds()
            .background(ArmedElegancePalette.Stage),
        contentAlignment = Alignment.Center,
      ) {
        if (project.isTransparent) {
          CheckerboardPreview(modifier = Modifier.fillMaxSize(), cellDp = 10f)
        } else {
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .background(Color(project.backgroundColorArgb)),
          )
        }
        if (thumbBitmap != null) {
          Image(
            bitmap = thumbBitmap,
            contentDescription = project.title,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          FelinePrimaryMark(modifier = Modifier.size(44.dp))
        }
      }

      Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            val cardRoleStyles = LocalVestiaryTypography.current
            val cardColors = LocalActiveWardrobe.current.colors
            Text(
              text = project.title,
              fontFamily = cardRoleStyles.family(TypographyRole.BODY),
              fontSize = 13.sp,
              color = Color(cardColors.textPrimary),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${project.widthPx} × ${project.heightPx}",
              fontFamily = cardRoleStyles.family(TypographyRole.NUMERICAL),
              fontSize = 10.sp,
              color = Color(cardColors.textSecondary).copy(alpha = 0.78f),
            )
          }

          Box {
            IconButton(
              onClick = { menuExpanded = true },
              modifier = Modifier.testTag("project_menu_${project.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.a11y_project_options, project.title),
                tint = ArmedElegancePalette.Platinum,
              )
            }
            DropdownMenu(
              expanded = menuExpanded,
              onDismissRequest = { menuExpanded = false },
              containerColor = ArmedElegancePalette.PanelElevated,
            ) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_rename), color = ArmedElegancePalette.Ivory) },
                onClick = {
                  menuExpanded = false
                  onRename()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_duplicate), color = ArmedElegancePalette.Ivory) },
                onClick = {
                  menuExpanded = false
                  onDuplicate()
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    if (isFinished) stringResource(R.string.action_mark_draft) else stringResource(R.string.action_mark_finished),
                    color = ArmedElegancePalette.Ivory,
                  )
                },
                onClick = {
                  menuExpanded = false
                  onToggleStatus()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = ArmedElegancePalette.Danger) },
                onClick = {
                  menuExpanded = false
                  onDelete()
                },
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
          modifier =
            Modifier
              .border(
                1.dp,
                if (isFinished) ArmedElegancePalette.Brass else ArmedElegancePalette.Line,
                RoundedCornerShape(2.dp),
              )
              .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = if (isFinished) "FINISHED" else "DRAFT",
            fontFamily = DmMonoFamily,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
            color = if (isFinished) ArmedElegancePalette.Poison else ArmedElegancePalette.Platinum,
          )
        }
      }
    }
  }
}

@Composable
fun CheckerboardPreview(
  modifier: Modifier = Modifier,
  cellDp: Float = 14f,
) {
  Canvas(modifier = modifier.clipToBounds()) {
    val cellPx = (cellDp * density).coerceAtLeast(8f)
    val cols = (size.width / cellPx).toInt() + 1
    val rows = (size.height / cellPx).toInt() + 1
    drawRect(color = ArmedElegancePalette.CheckerDark)
    for (r in 0 until rows) {
      for (c in 0 until cols) {
        if ((r + c) % 2 == 0) {
          drawRect(
            color = ArmedElegancePalette.CheckerLight,
            topLeft = Offset(c * cellPx, r * cellPx),
            size = Size(cellPx, cellPx),
          )
        }
      }
    }
  }
}
