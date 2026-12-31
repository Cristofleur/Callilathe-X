package com.example.ui.screens.typeatelier

import android.graphics.Bitmap
import android.graphics.Typeface
import com.example.data.local.FontEntity
import com.example.domain.typeatelier.AlchemyDraft
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ChamberKey
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.SharedLightRig
import com.example.domain.model.TypeAtelierLibraryState
import com.example.domain.model.TypeAtelierProject
import com.example.domain.model.TypeProjectMode
import com.example.domain.typeatelier.TrueTypeFontCompiler
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import com.example.domain.model.TypographyRole
import com.example.ui.theme.VelvetAtmosphereBackdrop

enum class TypeAtelierTab(val label: String) {
  ALCHEMY("LETTER ALCHEMY"),
  GENESIS("GENESIS"),
  SCRIPTORIUM("SCRIPTORIUM"),
  COMPONENTS("COMPONENTS"),
  OPTICAL("OPTICAL"),
  MORPH("MORPH"),
  ILLUMINATE("ILLUMINATE"),
  FORGE("FORGE"),
}

/**
 * M5 — TYPE ATELIER: The Manufacture of Language Made Visible.
 * Unified native studio connecting Genesis (M5.1), Scriptorium (M5.2),
 * Anatomy of Form (M5.3), Optical Chamber (M5.4), Metamorphosis (M5.5),
 * Illuminated Alphabet (M5.7), and Font Forge (M5.8).
 */
@Composable
fun TypeAtelierScreen(
  library: TypeAtelierLibraryState,
  materialRecipes: List<MaterialRecipe>,
  sharedLight: SharedLightRig,
  statusMessage: String?,
  isBusy: Boolean,
  onSelectProject: (String) -> Unit,
  onCreateProject: (familyName: String, styleName: String, mode: TypeProjectMode, targetWord: String) -> Unit,
  onUpdateProject: (TypeAtelierProject) -> Unit,
  onSaveVersionSnapshot: (label: String) -> Unit,
  onRestoreVersion: (versionId: String) -> Unit,
  onCompileAndReimportTtf: (uniqueSuffix: String?) -> Unit,
  onExportHandoffScript: () -> Unit,
  onExportIlluminatedPng: (word: String, recipe: MaterialRecipe, continuous: Boolean, worldLocked: Boolean) -> Unit,
  onApplyExportedFontToCanvas: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  fonts: List<FontEntity> = emptyList(),
  defaultTypeface: Typeface? = null,
  loadTypefaceAsync: suspend (String?) -> Typeface? = { null },
  hasDocument: Boolean = false,
  onTransferLettering: (AlchemyDraft, Typeface, Int) -> Unit = { _, _, _ -> },
) {
  BackHandler { onBack() }

  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current

  val activeProject =
    remember(library) {
      library.projects.firstOrNull { it.id == library.activeProjectId } ?: library.projects.firstOrNull()
    }

  var activeTab by remember { mutableStateOf(TypeAtelierTab.ALCHEMY) }
  var selectedGlyphKey by remember(activeProject?.id) {
    mutableStateOf(
      activeProject?.glyphs?.firstOrNull { it.glyphName == "A" }?.key
        ?: activeProject?.glyphs?.firstOrNull { it.codePoint > 0x20 }?.key
        ?: activeProject?.glyphs?.firstOrNull()?.key
    )
  }

  val undoStack = remember(activeProject?.id) { mutableListOf<TypeAtelierProject>() }
  val redoStack = remember(activeProject?.id) { mutableListOf<TypeAtelierProject>() }

  fun commitEdit(next: TypeAtelierProject) {
    activeProject?.let {
      undoStack.add(it)
      if (undoStack.size > 30) undoStack.removeAt(0)
      redoStack.clear()
    }
    onUpdateProject(next)
  }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      ChamberHeaderBar(
        chamberKey = ChamberKey.TYPE_ATELIER,
        defaultTitle = "TYPE ATELIER",
        helpTopicId = "atelier",
        onBack = onBack,
        backContentDescription = "Back from Type Atelier",
        backTestTag = "type_atelier_back_button",
        trailingContent = {
          if (activeTab != TypeAtelierTab.ALCHEMY) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ArmedActionButton(
              label = "UNDO",
              enabled = undoStack.isNotEmpty(),
              onClick = {
                if (undoStack.isNotEmpty() && activeProject != null) {
                  redoStack.add(activeProject)
                  onUpdateProject(undoStack.removeAt(undoStack.lastIndex))
                }
              },
              testTag = "type_atelier_undo_button",
            )
            ArmedActionButton(
              label = "REDO",
              enabled = redoStack.isNotEmpty(),
              onClick = {
                if (redoStack.isNotEmpty() && activeProject != null) {
                  undoStack.add(activeProject)
                  onUpdateProject(redoStack.removeAt(redoStack.lastIndex))
                }
              },
              testTag = "type_atelier_redo_button",
            )
          }
        },
      )

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      // Active project summary + tab rail
      if (activeProject != null && activeTab != TypeAtelierTab.ALCHEMY) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${activeProject.familyName} · ${activeProject.styleName}",
              style = typeRoles.style(TypographyRole.HEADING),
              color = Color(wc.textPrimary),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${activeProject.mode.label} · ${activeProject.glyphs.size} glyphs · ${activeProject.components.size} comps · v${activeProject.versionCounter}",
              style = typeRoles.style(TypographyRole.NUMERICAL),
              color = Color(wc.textSecondary),
              maxLines = 1,
            )
          }
          ArmedActionButton(
            label = "SAVE SNAPSHOT",
            onClick = { onSaveVersionSnapshot("Manual v${activeProject.versionCounter + 1}") },
            testTag = "type_atelier_snapshot_button",
          )
        }
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        TypeAtelierTab.entries.forEach { tab ->
          ArmedActionButton(
            label = tab.label,
            selected = tab == activeTab,
            onClick = { activeTab = tab },
            testTag = "type_atelier_tab_${tab.name.lowercase()}",
          )
        }
      }

      HorizontalDivider(color = Color(wc.line).copy(alpha = 0.65f))

      if (!statusMessage.isNullOrBlank()) {
        Surface(
          color = Color(wc.panel),
          border = BorderStroke(1.dp, Color(wc.active).copy(alpha = 0.6f)),
          shape = RoundedCornerShape(2.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
          Text(
            text = statusMessage,
            style = typeRoles.style(TypographyRole.ANNOTATION),
            color = Color(wc.textPrimary),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      if (activeTab == TypeAtelierTab.ALCHEMY) {
        Column(
          modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LetterAlchemyContent(
            fonts = fonts,
            defaultTypeface = defaultTypeface,
            loadTypefaceAsync = loadTypefaceAsync,
            hasDocument = hasDocument,
            isBusy = isBusy,
            onTransfer = onTransferLettering,
          )
          Spacer(Modifier.height(24.dp))
        }
      } else if (activeProject == null) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
          Text(
            "No typeface study loaded.",
            style = typeRoles.style(TypographyRole.BODY),
            color = Color(wc.textSecondary),
          )
        }
      } else {
        // Horizontal glyph picker shared by Scriptorium & Components tabs
        if (activeTab == TypeAtelierTab.SCRIPTORIUM || activeTab == TypeAtelierTab.COMPONENTS) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            activeProject.glyphs.forEach { g ->
              val label = if (g.glyphName == "space") "␣" else g.glyphName
              ArmedActionButton(
                label = label,
                selected = g.key == selectedGlyphKey,
                onClick = { selectedGlyphKey = g.key },
                testTag = "glyph_pick_${g.glyphName}",
              )
            }
          }
        }

        Column(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 14.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          when (activeTab) {
            TypeAtelierTab.ALCHEMY -> Unit
            TypeAtelierTab.GENESIS ->
              GenesisTabContent(
                library = library,
                project = activeProject,
                onSelectProject = onSelectProject,
                onCreateProject = onCreateProject,
                onUpdateProject = ::commitEdit,
              )
            TypeAtelierTab.SCRIPTORIUM ->
              ScriptoriumTabContent(
                project = activeProject,
                selectedGlyphKey = selectedGlyphKey,
                onUpdateProject = ::commitEdit,
              )
            TypeAtelierTab.COMPONENTS ->
              ComponentsTabContent(
                project = activeProject,
                selectedGlyphKey = selectedGlyphKey,
                onUpdateProject = ::commitEdit,
              )
            TypeAtelierTab.OPTICAL ->
              OpticalChamberTabContent(
                project = activeProject,
                onUpdateProject = ::commitEdit,
              )
            TypeAtelierTab.MORPH ->
              MetamorphosisTabContent(
                project = activeProject,
                onUpdateProject = ::commitEdit,
              )
            TypeAtelierTab.ILLUMINATE ->
              IlluminatedAlphabetTabContent(
                project = activeProject,
                materialRecipes = materialRecipes,
                sharedLight = sharedLight,
                onExportIlluminatedPng = onExportIlluminatedPng,
              )
            TypeAtelierTab.FORGE ->
              FontForgeTabContent(
                project = activeProject,
                isBusy = isBusy,
                onCompileAndReimportTtf = onCompileAndReimportTtf,
                onExportHandoffScript = onExportHandoffScript,
                onApplyExportedFontToCanvas = onApplyExportedFontToCanvas,
                onRestoreVersion = onRestoreVersion,
              )
          }
          Spacer(modifier = Modifier.height(24.dp))
        }
      }
    }
  }
}
