package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.ChamberKey
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TypographyRole
import com.example.domain.vestiary.VestiaryEngine
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedGlyphIcon
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import com.example.ui.theme.VestiarySurfaceOverlay

enum class CommandTarget {
  GENESIS,
  ARCHIVE,
  LAYERS,
  MULTIPLICATION,
  COLOR_LAB,
  CHROMATIC_ISOLATION,
  DARKROOM,
  DARKROOM_SUPREME,
  DISSECTION,
  AUTO_DISSECTION,
  FONT_FOUNDRY,
  TYPE_ATELIER,
  MATERIAL_VAULT,
  MATERIAL_FOUNDRY,
  FORM_PHANTOM,
  EXPORT,
  PRESERVATION,
  PERSONALIZATION,
  EXPERIMENTAL_LAB,
  SPECIMEN_CHAMBER,
  IDENTITY_AUTOMATION,
  REINCARNATION,
  EDITIONS_STUDIO,
  WORKFLOW_STUDIO,
  PROSCENIUM,
  VESTIARY,
  FIELD_MANUAL,
}

private fun commandPurpose(target: CommandTarget): String = when (target) {
  CommandTarget.GENESIS -> "Create a new canvas"
  CommandTarget.ARCHIVE -> "Open saved projects"
  CommandTarget.LAYERS -> "Select, reorder and group elements"
  CommandTarget.MULTIPLICATION -> "Pages, master designs and colorways"
  CommandTarget.COLOR_LAB -> "Pick colors and build palettes"
  CommandTarget.CHROMATIC_ISOLATION -> "Recolor selected hues"
  CommandTarget.DARKROOM -> "Adjust a selected photo"
  CommandTarget.DARKROOM_SUPREME -> "Develop and batch-grade photographs"
  CommandTarget.DISSECTION -> "Erase and restore masks"
  CommandTarget.AUTO_DISSECTION -> "Automatic background removal"
  CommandTarget.EXPERIMENTAL_LAB -> "Light, ornament and surface experiments"
  CommandTarget.SPECIMEN_CHAMBER -> "Moodboard and reference notes"
  CommandTarget.IDENTITY_AUTOMATION -> "Brand kits, formats and CSV batch"
  CommandTarget.REINCARNATION -> "Transfer a composition blueprint"
  CommandTarget.EDITIONS_STUDIO -> "Proofs, variations, editions and evidence"
  CommandTarget.WORKFLOW_STUDIO -> "Print, SVG, adjustment layers and history"
  CommandTarget.FONT_FOUNDRY -> "Find and import fonts"
  CommandTarget.TYPE_ATELIER -> "Draw glyphs and build typefaces"
  CommandTarget.MATERIAL_VAULT -> "Store textures and assets"
  CommandTarget.MATERIAL_FOUNDRY -> "Create seamless textures and finishes"
  CommandTarget.FORM_PHANTOM -> "Shapes, vector editing and shadows"
  CommandTarget.EXPORT -> "Save PNG, JPEG and editable files"
  CommandTarget.PROSCENIUM -> "Preview a social release sequence"
  CommandTarget.PRESERVATION -> "Backup, verify and restore"
  CommandTarget.PERSONALIZATION -> "Readability and editing preferences"
  CommandTarget.VESTIARY -> "Customize the app identity"
  CommandTarget.FIELD_MANUAL -> "Instructions and practice projects"
}

private data class CommandEntry(
  val target: CommandTarget,
  val label: String,
  val glyph: ArmedGlyph,
  val keywords: String = "",
)

private data class CommandSection(
  val id: String,
  val title: String,
  val items: List<CommandEntry>,
)

private val COMMAND_SECTIONS =
  listOf(
    CommandSection(
      id = "guide",
      title = "HELP & FIELD MANUAL",
      items =
        listOf(
          CommandEntry(
            CommandTarget.FIELD_MANUAL,
            "Field Manual & Practice Demos",
            ArmedGlyph.FILES,
            "help guide manual tutorial instructions glossary demo practice troubleshoot shadow proof",
          ),
        ),
    ),
    CommandSection(
      id = "composition",
      title = "COMPOSITION",
      items =
        listOf(
          CommandEntry(CommandTarget.GENESIS, "Genesis", ArmedGlyph.ADD),
          CommandEntry(CommandTarget.ARCHIVE, "Archive", ArmedGlyph.FILES),
          CommandEntry(CommandTarget.LAYERS, "Layers", ArmedGlyph.LAYERS),
          CommandEntry(CommandTarget.MULTIPLICATION, "Multiplication", ArmedGlyph.GRID),
        ),
    ),
    CommandSection(
      id = "labs",
      title = "CREATIVE LABS",
      items =
        listOf(
          CommandEntry(CommandTarget.COLOR_LAB, "Color Lab", ArmedGlyph.COLOR),
          CommandEntry(CommandTarget.CHROMATIC_ISOLATION, "Chromatic Isolation", ArmedGlyph.EYEDROPPER),
          CommandEntry(CommandTarget.DARKROOM, "Darkroom", ArmedGlyph.ADJUST),
          CommandEntry(CommandTarget.DARKROOM_SUPREME, "Darkroom Supreme", ArmedGlyph.ADJUST, "negative raw contact sheet curves color grading incision light skeptical mirror"),
          CommandEntry(CommandTarget.DISSECTION, "Dissection", ArmedGlyph.MASK, "get rid of background remove cutout mask"),
          CommandEntry(CommandTarget.AUTO_DISSECTION, "Auto Dissection", ArmedGlyph.EFFECTS, "remove background automatic subject cutout"),
          CommandEntry(CommandTarget.EXPERIMENTAL_LAB, "Experimental Lab", ArmedGlyph.EFFECTS, "light ornament foil surface"),
          CommandEntry(CommandTarget.FORM_PHANTOM, "Form & Phantom", ArmedGlyph.SHAPE, "shape vector boolean shadow drop cast contact inner eyedropper color vault"),
          CommandEntry(CommandTarget.SPECIMEN_CHAMBER, "Specimen Chamber", ArmedGlyph.GRID, "moodboard reference notes"),
        ),
    ),
    CommandSection(
      id = "faculties",
      title = "EXPANSION & AUTOMATION",
      items =
        listOf(
          CommandEntry(CommandTarget.IDENTITY_AUTOMATION, "Identity & Batch", ArmedGlyph.FILES, "csv batch brand kit"),
          CommandEntry(CommandTarget.REINCARNATION, "Reincarnation Engine", ArmedGlyph.BLEND, "blueprint clone style transfer"),
          CommandEntry(CommandTarget.EDITIONS_STUDIO, "Editions & Reincarnation", ArmedGlyph.GRID, "seventeenth proof 17 edition batch guide commission fitting evidence privacy m6"),
          CommandEntry(CommandTarget.WORKFLOW_STUDIO, "Workflow Studio", ArmedGlyph.ADJUST, "svg pdf boolean vectorize mesh"),
        ),
    ),
    CommandSection(
      id = "libraries",
      title = "LIBRARIES",
      items =
        listOf(
          CommandEntry(CommandTarget.FONT_FOUNDRY, "Font Foundry", ArmedGlyph.TEXT, "typeface font glyphs"),
          CommandEntry(CommandTarget.TYPE_ATELIER, "Type Atelier", ArmedGlyph.TEXT, "glyph bezier font forge ttf scriptorium optical kerning"),
          CommandEntry(CommandTarget.MATERIAL_VAULT, "Material Vault", ArmedGlyph.PHOTO, "put velvet inside text texture material fill"),
          CommandEntry(CommandTarget.MATERIAL_FOUNDRY, "Material Foundry", ArmedGlyph.SHAPE, "put velvet inside text seamless texture pattern"),
        ),
    ),
    CommandSection(
      id = "files",
      title = "FILES",
      items =
        listOf(
          CommandEntry(CommandTarget.EXPORT, "Export", ArmedGlyph.EXPORT, "png jpg json zip save"),
          CommandEntry(CommandTarget.PROSCENIUM, "Proscenium Rehearsal", ArmedGlyph.GRID, "rehearse release grid carousel crop post offline"),
          CommandEntry(CommandTarget.PRESERVATION, "Preservation", ArmedGlyph.LOCK, "backup recovery restore checkpoint"),
        ),
    ),
    CommandSection(
      id = "preferences",
      title = "PREFERENCES",
      items =
        listOf(
          CommandEntry(CommandTarget.VESTIARY, "The Vestiary", ArmedGlyph.EFFECTS, "theme wardrobe colors fonts icon entrance auntie mame neutral light workspace"),
          CommandEntry(CommandTarget.PERSONALIZATION, "Personalization", ArmedGlyph.ADJUST, "density scale contrast settings"),
        ),
    ),
  )

@Composable
fun CommandDrawerSheet(
  visible: Boolean,
  activeDocTitle: String?,
  onDismiss: () -> Unit,
  onSelectCommand: (CommandTarget) -> Unit,
) {
  if (!visible) return

  val wardrobe = LocalActiveWardrobe.current
  val wc = wardrobe.colors
  val roleStyles = LocalVestiaryTypography.current
  var query by remember { mutableStateOf("") }
  var expandedSections by remember {
    mutableStateOf(setOf("guide", "composition", "labs", "faculties", "libraries", "files", "preferences"))
  }
  fun chamberKeyFor(target: CommandTarget): ChamberKey? = when (target) {
    CommandTarget.GENESIS -> ChamberKey.GENESIS
    CommandTarget.ARCHIVE -> ChamberKey.ARCHIVE
    CommandTarget.DARKROOM_SUPREME -> ChamberKey.DARKROOM_SUPREME
    CommandTarget.FONT_FOUNDRY -> ChamberKey.FONT_FOUNDRY
    CommandTarget.TYPE_ATELIER -> ChamberKey.TYPE_ATELIER
    CommandTarget.MATERIAL_VAULT -> ChamberKey.MATERIAL_VAULT
    CommandTarget.MATERIAL_FOUNDRY -> ChamberKey.MATERIAL_FOUNDRY
    CommandTarget.FORM_PHANTOM -> ChamberKey.FORM_PHANTOM
    CommandTarget.EDITIONS_STUDIO -> ChamberKey.EDITIONS_STUDIO
    CommandTarget.PROSCENIUM -> ChamberKey.PROSCENIUM
    CommandTarget.VESTIARY -> ChamberKey.VESTIARY
    CommandTarget.PRESERVATION -> ChamberKey.PRESERVATION
    CommandTarget.FIELD_MANUAL -> ChamberKey.FIELD_MANUAL
    else -> null
  }
  val filteredSections = remember(query, wardrobe.chamberOverrides) {
    val q = query.trim().lowercase()
    if (q.isEmpty()) COMMAND_SECTIONS
    else COMMAND_SECTIONS.mapNotNull { sec ->
      val hits = sec.items.filter { entry ->
        val ck = chamberKeyFor(entry.target)
        val matchesChamber = ck != null && VestiaryEngine.chamberMatchesSearch(wardrobe, ck, q)
        matchesChamber ||
          entry.label.lowercase().contains(q) ||
          sec.title.lowercase().contains(q) ||
          entry.keywords.lowercase().contains(q) ||
          commandPurpose(entry.target).lowercase().contains(q)
      }
      if (hits.isEmpty()) null else sec.copy(items = hits)
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(ArmedElegancePalette.Noir.copy(alpha = 0.72f))
          .clickable(onClick = onDismiss),
    ) {
      Surface(
        color = Color(wc.surround),
        border = BorderStroke(1.dp, Color(wc.line)),
        modifier =
          Modifier
            .fillMaxHeight()
            .width(308.dp)
            .clickable(enabled = false) {}
            .statusBarsPadding()
            .navigationBarsPadding(),
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          VestiarySurfaceOverlay(slot = SurfaceTextureSlot.PANEL, modifier = Modifier.matchParentSize())
          Column(modifier = Modifier.fillMaxSize()) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = roleStyles.format(TypographyRole.CHAMBER_TITLE, "COMMAND"),
                  fontFamily = roleStyles.family(TypographyRole.CHAMBER_TITLE),
                  fontSize = 22.sp,
                  letterSpacing = 2.6.sp,
                  color = Color(wc.textPrimary),
                )
                if (!activeDocTitle.isNullOrBlank()) {
                  Text(
                    text = activeDocTitle,
                    fontFamily = roleStyles.family(TypographyRole.ANNOTATION),
                    fontSize = 10.sp,
                    color = Color(wc.warning),
                  )
                }
              }
              ArmedGlyphButton(
                glyph = ArmedGlyph.CLOSE,
                contentDescription = "Close command drawer",
                onClick = onDismiss,
                testTag = "command_close_button",
              )
            }

            ArmedStarDivider(modifier = Modifier.padding(horizontal = 12.dp))

            OutlinedTextField(
              value = query,
              onValueChange = { query = it },
              placeholder = { Text("Quick command search…", fontFamily = roleStyles.family(TypographyRole.BODY), fontSize = 11.sp) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("command_search_input"),
            )

            Column(
              modifier =
                Modifier
                  .weight(1f)
                  .verticalScroll(rememberScrollState())
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (filteredSections.isEmpty()) {
                Text("No matching tools. Try a plain-language task, like shadow, resize, font, or backup.", color = Color(wc.textSecondary), modifier = Modifier.padding(12.dp))
              }
              filteredSections.forEach { section ->
                val isOpen = query.isNotBlank() || section.id in expandedSections
                Column(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .background(Color(wc.panel), RoundedCornerShape(3.dp))
                      .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp)),
                ) {
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable {
                          expandedSections =
                            if (isOpen) expandedSections - section.id else expandedSections + section.id
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = roleStyles.format(TypographyRole.NAVIGATION, section.title),
                      fontFamily = roleStyles.family(TypographyRole.NAVIGATION),
                      fontSize = 11.sp,
                      letterSpacing = 1.6.sp,
                      color = Color(wc.accentSecondary),
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = if (isOpen) "−" else "+",
                      fontFamily = roleStyles.family(TypographyRole.NUMERICAL),
                      fontSize = 14.sp,
                      color = Color(wc.textSecondary),
                    )
                  }

                  if (isOpen) {
                    HorizontalDivider(color = Color(wc.line).copy(alpha = 0.6f))
                    section.items.forEach { entry ->
                      Row(
                        modifier =
                          Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                              onDismiss()
                              onSelectCommand(entry.target)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("cmd_${entry.target.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                      ) {
                        ArmedGlyphIcon(
                          glyph = entry.glyph,
                          tint = Color(wc.accentPrimary),
                          iconSize = 18.dp,
                        )
                        val ck = chamberKeyFor(entry.target)
                        val displayLabel = if (ck != null) VestiaryEngine.chamberDisplayTitle(wardrobe, ck) else entry.label
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = displayLabel,
                            fontFamily = roleStyles.family(TypographyRole.BODY),
                            fontSize = 14.sp,
                            color = Color(wc.textPrimary),
                          )
                          Text(
                            text = commandPurpose(entry.target),
                            fontFamily = roleStyles.family(TypographyRole.ANNOTATION),
                            fontSize = 11.sp,
                            color = Color(wc.textSecondary),
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
