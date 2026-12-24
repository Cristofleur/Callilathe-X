package com.example.domain.manual

import com.example.ui.components.CommandTarget

enum class FieldManualGroup(val label: String) {
  ESSENTIALS("Essentials"),
  TYPE_COLOR("Type & Color"),
  FORM_SHADOW("Form & Shadow"),
  PHOTOGRAPHY("Photography"),
  MATERIALS("Materials"),
  PRODUCTION("Production"),
  PRESERVATION("Preservation"),
}

data class FieldManualTopic(
  val id: String,
  val title: String,
  val plainName: String,
  val group: FieldManualGroup,
  val routeTarget: CommandTarget?,
  val requiresProject: Boolean,
  val prerequisites: String,
  val howToEnter: String,
  val steps: List<String>,
  val expectedResult: String,
  val saveUndoCancel: String,
  val troubleshooting: String,
  val limitations: String,
  val verificationStatus: String,
)

data class GlossaryEntry(
  val term: String,
  val definition: String,
)

data class PracticeDemoSpec(
  val id: String,
  val code: String,
  val title: String,
  val subtitle: String,
  val destination: CommandTarget,
  val steps: List<String>,
  val resetNote: String,
)

object FieldManualContent {
  const val MANUAL_VERSION = "24.0-final (versionCode 24)"

  val THREE_RULES: List<Pair<String, String>> = listOf(
    "Project first" to "Create or reopen an editable composition in Archive or Genesis before adjusting tools.",
    "Layer second" to "Select the exact image, text, or shape layer you want to change. Available controls adapt to the selected layer.",
    "Preview, then preserve" to "Inspect the live result, save an editable project revision, and export a separate PNG/JPG/ZIP output.",
  )

  val GLOSSARY: List<GlossaryEntry> = listOf(
    GlossaryEntry("Layer", "An independent image, text, or shape stacked inside a composition so it can move, hide, lock, or style separately."),
    GlossaryEntry("Mask", "A reversible black/white cutout attached to a photo that hides parts of the image without deleting original pixels."),
    GlossaryEntry("Alpha", "Per-pixel transparency information in a PNG or masked layer. Shadows follow real visible alpha edges."),
    GlossaryEntry("Recipe", "A saved list of editable settings (such as a darkroom grade or material finish) you can reapply or tweak later."),
    GlossaryEntry("Revision", "A saved historical snapshot of a composition, negative, or material so you can compare or revert safely."),
    GlossaryEntry("Export", "A flattened image or portable package written outside the active project. Exporting never publishes online."),
    GlossaryEntry("Source", "The original untouched photo, font file, or project revision referenced by edits, proofs, and editions."),
    GlossaryEntry("Selection", "The layer or item currently targeted by sliders, color pickers, shadows, or shape controls."),
    GlossaryEntry("Branch", "An independent editable copy forked from a proof, fitting preview, or earlier revision without altering the original."),
    GlossaryEntry("Edition", "A persistent release record tying artwork, format sizes, credits, advisory mark, and privacy flags to a source revision."),
    GlossaryEntry("Sidebearing", "Horizontal empty space on the left or right of a drawn glyph that controls spacing before kerning."),
    GlossaryEntry("Kerning", "Specific pair spacing adjustments (for example, A next to V) applied on top of normal advance widths."),
  )

  val PRACTICE_DEMOS: List<PracticeDemoSpec> = listOf(
    PracticeDemoSpec(
      id = "demo_album_cover",
      code = "01",
      title = "3000 × 3000 Album Cover",
      subtitle = "Synthetic geometric stage, arch frame & editable title",
      destination = CommandTarget.LAYERS,
      steps = listOf(
        "Tap Load Demo to open the synthetic 3000 × 3000 square cover.",
        "Tap the title layer and open Type in Workstation to edit words, font, or color.",
        "Open Form & Phantom → GEOMETRY to insert an ornament or adjust the arch shape.",
        "Open Form & Phantom → PHANTOM and tap + CAST to give the arch or title a shadow.",
        "Open Proscenium from Command to rehearse portrait and story crops.",
      ),
      resetNote = "Reset Demo replaces only this disposable practice cover; your real projects are never modified.",
    ),
    PracticeDemoSpec(
      id = "demo_cutout_shadow",
      code = "02",
      title = "Transparent Cutout + Shadows",
      subtitle = "Synthetic alpha emblem with soft edge & interior hole",
      destination = CommandTarget.FORM_PHANTOM,
      steps = listOf(
        "Tap Load Demo to open a transparent synthetic emblem over a contrasting ground.",
        "Open Form & Phantom → PHANTOM · SHADOWS.",
        "Confirm the empty state reads: \"No shadows yet. Add a shadow to the selected layer.\"",
        "Tap + CAST, inspect the live shadow stack and sliders, then tap + CONTACT to ground it.",
        "Verify the shadow follows the cutout silhouette and interior hole — never a fake rectangle.",
      ),
      resetNote = "Reset Demo restores the synthetic cutout with zero shadows.",
    ),
    PracticeDemoSpec(
      id = "demo_material_text",
      code = "03",
      title = "Material Swatch → Live Text",
      subtitle = "Synthetic woven swatch paired with editable CALLILATHE title",
      destination = CommandTarget.MATERIAL_FOUNDRY,
      steps = listOf(
        "Tap Load Demo to open the synthetic woven-swatch cover.",
        "Open Material Foundry from Command, preview a procedural or swatch recipe, and save it.",
        "Return to Workstation, select the CALLILATHE text layer, and apply the material fill.",
        "Edit the text word and confirm the material stays live and editable.",
      ),
      resetNote = "Reset Demo restores the starter swatch composition.",
    ),
    PracticeDemoSpec(
      id = "demo_release_collection",
      code = "04",
      title = "17th Proof → Editions → Proscenium",
      subtitle = "Synthetic cover ready for 1+16 proofs & sibling editions",
      destination = CommandTarget.EDITIONS_STUDIO,
      steps = listOf(
        "Tap Load Demo to open the synthetic vanity proof cover (portrait & signature ready).",
        "Open Editions & Reincarnation → 17TH PROOF.",
        "Choose Axis A (Typography) and Axis B (Material), then tap GENERATE 17 PROOFS.",
        "Promote one cell or Mix X + Y into a new editable branch without altering the original.",
        "Switch to EDITIONS, pin a provisional edition, generate 5 formats, and send to Proscenium.",
      ),
      resetNote = "Reset Demo restores the clean synthetic cover.",
    ),
  )

  val TOPICS: List<FieldManualTopic> = listOf(
    FieldManualTopic(
      id = "start",
      title = "Getting Started",
      plainName = "Create & save your first project",
      group = FieldManualGroup.ESSENTIALS,
      routeTarget = CommandTarget.GENESIS,
      requiresProject = false,
      prerequisites = "No project required.",
      howToEnter = "Threshold → Enter Laboratory → Genesis (+ icon in Archive) or Command → Genesis.",
      steps = listOf(
        "Choose a canvas size (3000 × 3000 for a square cover) or enter custom pixel dimensions.",
        "Choose transparent background for cutouts or a solid background for finished artwork.",
        "Import a photo, then add editable text or a shape layer from the Workstation top toolbar.",
        "Select a layer to move, scale, style, or add shadows. Save your project before exporting a PNG.",
      ),
      expectedResult = "Your editable project stays intact in Archive while exports create separate flattened image files.",
      saveUndoCancel = "Projects autosave continuously; use Undo/Redo arrows in Workstation for recent edits.",
      troubleshooting = "If controls look disabled, check whether a project is open and whether the correct layer type is selected.",
      limitations = "Debug APKs and source archives do not back up your personal projects; use Preservation for backups.",
      verificationStatus = "Live wiring · Automated pass · Physical device re-check pending",
    ),
    FieldManualTopic(
      id = "threshold",
      title = "Threshold & Archive",
      plainName = "Enter, resume, and find projects",
      group = FieldManualGroup.ESSENTIALS,
      routeTarget = CommandTarget.ARCHIVE,
      requiresProject = false,
      prerequisites = "Works even when the Archive is empty.",
      howToEnter = "Launch app (Threshold) → Enter Laboratory → Archive. Also Command → Archive.",
      steps = listOf(
        "Tap Enter Laboratory on Threshold (or Resume Last if a previous project exists).",
        "Search, open, duplicate, rename, or delete projects inside Archive.",
        "Tap + in the header to create a new composition in Genesis.",
        "Use Field Manual on Threshold or the ? button in any header to return to this guide.",
      ),
      expectedResult = "The Archive header reads ARCHIVE (unless you renamed it in Vestiary). Opening a project loads Workstation.",
      saveUndoCancel = "Duplicate a project before risky experiments. Delete prompts before removing a project.",
      troubleshooting = "Fixed in 24.0-final: Editions & Reincarnation now has its own EDITIONS & REINCARNATION header and is never labeled ARCHIVE.",
      limitations = "None for local project listing.",
      verificationStatus = "Repaired in 24.0-final · Automated pass",
    ),
    FieldManualTopic(
      id = "workstation",
      title = "Workstation & Layers",
      plainName = "Move, resize, reorder, and organize objects",
      group = FieldManualGroup.ESSENTIALS,
      routeTarget = CommandTarget.LAYERS,
      requiresProject = true,
      prerequisites = "An open composition with at least one layer.",
      howToEnter = "Open any project from Archive, or Command → Layers.",
      steps = listOf(
        "Tap an object on stage or choose it inside the Layers bay.",
        "Drag to move or use Transform controls for exact dimensions, rotation, and flip.",
        "Use the scrollable top action bar to add Text, Photo, Shape, Undo, Redo, Export, or Help.",
        "Toggle Lock or Visibility, reorder layers, duplicate, or delete from Layers.",
      ),
      expectedResult = "Only the selected layer changes while all other layers preserve their exact state.",
      saveUndoCancel = "Autosave persists changes; Undo/Redo reverses step-by-step.",
      troubleshooting = "If drag pans the view instead of moving artwork, toggle Hand mode off. Locked layers ignore drags.",
      limitations = "Very narrow 320dp screens scroll the top action cluster horizontally to preserve 48dp touch targets.",
      verificationStatus = "Live wiring · Toolbar repaired in 24.0-final",
    ),
    FieldManualTopic(
      id = "transform",
      title = "Transform & Crop",
      plainName = "Resize, rotate, and crop non-destructively",
      group = FieldManualGroup.ESSENTIALS,
      routeTarget = CommandTarget.LAYERS,
      requiresProject = true,
      prerequisites = "An open project with an image, text, or shape layer selected.",
      howToEnter = "Workstation → Transform bay.",
      steps = listOf(
        "Adjust width/height, lock aspect ratio, rotation, flip, or align/center.",
        "For image edge crops, adjust left/right/top/bottom insets rather than scaling.",
        "Use Undo if an edge adjustment shifts further than expected.",
      ),
      expectedResult = "Source pixels are preserved inside the image layer while only the visible framing updates.",
      saveUndoCancel = "Non-destructive crop insets reset to 0 anytime; Undo reverses changes.",
      troubleshooting = "Removing an opaque photo background requires Dissection, not Crop.",
      limitations = "Perspective handles are supported in Form & Phantom / Transform.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "type",
      title = "Typographic Sorcery",
      plainName = "Editable display titles and text styling",
      group = FieldManualGroup.TYPE_COLOR,
      routeTarget = CommandTarget.FONT_FOUNDRY,
      requiresProject = true,
      prerequisites = "An open composition with a Text layer selected.",
      howToEnter = "Workstation → + Text → Type bay.",
      steps = listOf(
        "Enter or edit your words directly in the text input.",
        "Select a bundled or imported font from Font Foundry.",
        "Adjust size, tracking, line spacing, alignment, box width, color, opacity, or stroke.",
        "Apply a saved Material Foundry fill to keep textured lettering editable.",
      ),
      expectedResult = "Glyphs update live without flattening or rasterizing your words.",
      saveUndoCancel = "Always keep an editable project copy before exporting PNG/JPG.",
      troubleshooting = "If characters look blank, choose a font supporting those glyphs. Widen the text box if lines wrap early.",
      limitations = "Complex multi-script shaping depends on the chosen font file.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "font",
      title = "Font Foundry & Title Tribunal",
      plainName = "Import, search, and compare fonts",
      group = FieldManualGroup.TYPE_COLOR,
      routeTarget = CommandTarget.FONT_FOUNDRY,
      requiresProject = false,
      prerequisites = "Local .ttf or .otf font files for custom imports.",
      howToEnter = "Command → Font Foundry.",
      steps = listOf(
        "Tap Import to add local .ttf/.otf font files.",
        "Search by family/style, star favorites, or filter by tags.",
        "Type a real title in Title Tribunal to audition candidates side-by-side.",
        "Tap a font to apply it to the currently selected text layer.",
      ),
      expectedResult = "Valid fonts appear immediately without disturbing existing projects or earlier font versions.",
      saveUndoCancel = "Keep earlier font versions used by older saved compositions.",
      troubleshooting = "Extract ZIP bundles before importing. Corrupted font files are rejected safely.",
      limitations = "Independent validation of exotic external TTFs remains an open track.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "color",
      title = "Universal Color Lab",
      plainName = "Pick, sample, and save colors",
      group = FieldManualGroup.TYPE_COLOR,
      routeTarget = CommandTarget.COLOR_LAB,
      requiresProject = true,
      prerequisites = "A color-editable property (text, fill, stroke, shadow, or wardrobe).",
      howToEnter = "Tap any color swatch in any chamber, or Command → Color Lab.",
      steps = listOf(
        "Use HEX, RGB, HSL, or the color wheel inside the scrollable picker dialog.",
        "Tap EYEDROPPER to sample a color directly from the composition or reference.",
        "Tap + PALETTE to save the color into your personal palette.",
        "Tap APPLY to confirm or CANCEL to leave the original color unchanged.",
      ),
      expectedResult = "Only the targeted color property updates; the source image stays untouched.",
      saveUndoCancel = "Cancel restores the previous swatch; Apply records it in Recent Colors.",
      troubleshooting = "Scroll the picker dialog vertically on small phones or large font sizes to reach all swatches.",
      limitations = "Eyedropper requires a visible image/canvas source.",
      verificationStatus = "Live wiring · Scroll repaired in 24.0-final",
    ),
    FieldManualTopic(
      id = "geometry",
      title = "Geometry Foundry",
      plainName = "Insert and customize shapes & vectors",
      group = FieldManualGroup.FORM_SHADOW,
      routeTarget = CommandTarget.FORM_PHANTOM,
      requiresProject = true,
      prerequisites = "Open project. Inserting works with any layer selected; node/shape edits require a SHAPE layer.",
      howToEnter = "Command → Form & Phantom → GEOMETRY · SHAPES.",
      steps = listOf(
        "Search presets or tap a category chip (ALL, Geometric, Ornamental, etc.).",
        "Tap any preset card to insert it as a new editable shape layer.",
        "With the new shape selected, adjust Sides, Star Ratio, Corner Radius, Offset, Skew, Perspective, or Warp.",
        "Use TO VECTOR / REVERT, Boolean ops (with shape below), Safe SVG Path Import, or Save to Form Vault.",
      ),
      expectedResult = "A new shape layer appears on the live preview stage and its parameters update cleanly.",
      saveUndoCancel = "TO VECTOR keeps an undoable parametric original so REVERT restores it.",
      troubleshooting = "If you have an IMAGE layer selected, Geometry explains why node edits wait for a SHAPE layer while still letting you insert shapes.",
      limitations = "External SVG scripts/links are ignored for safety.",
      verificationStatus = "Repaired in 24.0-final · Automated Compose bounds pass",
    ),
    FieldManualTopic(
      id = "phantom",
      title = "Phantom Shadow Atelier",
      plainName = "Add alpha-aware silhouette shadows",
      group = FieldManualGroup.FORM_SHADOW,
      routeTarget = CommandTarget.FORM_PHANTOM,
      requiresProject = true,
      prerequisites = "Select any image, text, or shape layer. Use a transparent PNG or masked cutout for silhouette shadows.",
      howToEnter = "Command → Form & Phantom → PHANTOM · SHADOWS.",
      steps = listOf(
        "Verify the empty state reads: \"No shadows yet. Add a shadow to the selected layer.\"",
        "Tap + DROP, + CAST, + CONTACT, + INNER, + AMBIENT, or + PROJECTED.",
        "Select the newly added shadow in the Shadow Stack to toggle, DUPLICATE, or DELETE it.",
        "Drag the 360° pad or adjust Direction, Projection Length, Offset X/Y, Blur, Spread, Opacity, Color, Scale, Skew, and Perspective.",
      ),
      expectedResult = "Shadow count increments immediately and renders from the layer's real alpha silhouette (including interior holes).",
      saveUndoCancel = "Use the switch to hide a shadow temporarily, or DELETE / Undo to remove it.",
      troubleshooting = "Opaque photos cast rectangular edges because every pixel has alpha = 255. Remove the background first in Dissection or test Demo 02.",
      limitations = "Very large multi-shadow canvases consume more memory on older phones.",
      verificationStatus = "Repaired in 24.0-final · Automated pixel & Compose pass",
    ),
    FieldManualTopic(
      id = "darkroom",
      title = "Darkroom Supreme",
      plainName = "Non-destructive photo grading & curves",
      group = FieldManualGroup.PHOTOGRAPHY,
      routeTarget = CommandTarget.DARKROOM_SUPREME,
      requiresProject = false,
      prerequisites = "Ingest one or more photos inside the Negative tab.",
      howToEnter = "Command → Darkroom Supreme.",
      steps = listOf(
        "Ingest photos in NEGATIVE, set ratings/picks/rejects, and inspect EXIF/decode status.",
        "Grade exposure, white balance, shadows/highlights, and RGB/luma curves in LIGHT.",
        "Save reusable finishes and sync selected properties across frames in CONTACT.",
        "Use BEFORE/GRADED in the header to compare against the untouched original.",
      ),
      expectedResult = "Header reads DARKROOM SUPREME; originals stay preserved separately from recipes.",
      saveUndoCancel = "Restore any saved non-destructive revision in Negative or Contact.",
      troubleshooting = "If tabs look empty, ingest a photograph in NEGATIVE first.",
      limitations = "True sensor RAW, HDR, wide-gamut color management, and learned denoise remain open research tracks.",
      verificationStatus = "Header & cards repaired in 24.0-final · Automated pass",
    ),
    FieldManualTopic(
      id = "chromatic",
      title = "Chromatic Isolation",
      plainName = "Recolor one hue range selectively",
      group = FieldManualGroup.PHOTOGRAPHY,
      routeTarget = CommandTarget.CHROMATIC_ISOLATION,
      requiresProject = true,
      prerequisites = "An image layer selected in Workstation (or Darkroom Supreme).",
      howToEnter = "Command → Chromatic Isolation.",
      steps = listOf(
        "Sample the target hue to recolor and refine bandwidth/falloff.",
        "Use subtract/protected pins or masks to guard skin, lips, or flowers of similar hue.",
        "Shift hue, saturation, and luminance while toggling Before/After.",
      ),
      expectedResult = "Only the masked region shifts color while highlights and texture remain intact.",
      saveUndoCancel = "Remove any color range node or Undo to revert cleanly.",
      troubleshooting = "Global hue targeting alone cannot tell separate objects apart; add a protect mask.",
      limitations = "Automatic object separation is heuristic rather than neural semantic matting.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "dissection",
      title = "Dissection & Auto Dissection",
      plainName = "Remove backgrounds & inspect transparent edges",
      group = FieldManualGroup.PHOTOGRAPHY,
      routeTarget = CommandTarget.AUTO_DISSECTION,
      requiresProject = true,
      prerequisites = "A photo layer (or multiple photos for bulk queue).",
      howToEnter = "Command → Dissection or Command → Auto Dissection.",
      steps = listOf(
        "Run automatic or color-based isolation, then preview on black, white, and checkerboard.",
        "Refine hair, lace, and holes with restore/erase brush strokes and feathering.",
        "Keep the editable mask attached to the original or export a transparent PNG.",
      ),
      expectedResult = "Cutout areas become transparent while original source pixels remain recoverable.",
      saveUndoCancel = "Undo mask strokes or Clear Mask to start over.",
      troubleshooting = "If fine dark hair vanishes, paint it back with the Restore brush.",
      limitations = "Offline segmentation is not guaranteed neural semantic matting; inspect edges zoomed in.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "materialvault",
      title = "Material Vault",
      plainName = "Browse and reuse saved textures",
      group = FieldManualGroup.MATERIALS,
      routeTarget = CommandTarget.MATERIAL_VAULT,
      requiresProject = false,
      prerequisites = "Import a texture or save one from Material Foundry.",
      howToEnter = "Command → Material Vault.",
      steps = listOf(
        "Search saved textures by name or tag.",
        "Select an asset to preview and insert into the open composition.",
      ),
      expectedResult = "Textures stay organized independently of individual projects.",
      saveUndoCancel = "Deleting a vault item warns you; projects keep linked assets.",
      troubleshooting = "If empty, import a swatch or create a procedural recipe in Material Foundry.",
      limitations = "Missing external files must be relinked manually.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "material",
      title = "Material Foundry",
      plainName = "Manufacture seamless textures & live fills",
      group = FieldManualGroup.MATERIALS,
      routeTarget = CommandTarget.MATERIAL_FOUNDRY,
      requiresProject = false,
      prerequisites = "An imported cloth/surface swatch photo or procedural seed.",
      howToEnter = "Command → Material Foundry.",
      steps = listOf(
        "Choose or create a material recipe from a swatch or procedural generator.",
        "Correct perspective/lighting, heal seams in 3×3 repeat view, and tune relief/wear/sheen.",
        "Save the recipe and apply it as a live fill to a selected text or shape layer.",
      ),
      expectedResult = "Header reads MATERIAL FOUNDRY (never Form & Phantom). Filled text stays editable.",
      saveUndoCancel = "Fork recipes to test variations; restore earlier recipe revisions anytime.",
      troubleshooting = "If you previously saw Geometry/Phantom under Material Foundry, that mislabeling is fixed in 24.0-final.",
      limitations = "Physical-device shader/export timing checks remain open.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "atelier",
      title = "Type Atelier",
      plainName = "Draw glyphs & export your own font",
      group = FieldManualGroup.MATERIALS,
      routeTarget = CommandTarget.TYPE_ATELIER,
      requiresProject = false,
      prerequisites = "Create a full or title-cut typeface project.",
      howToEnter = "Command → Type Atelier.",
      steps = listOf(
        "In GENESIS, create a full alphabet or restricted title-cut project.",
        "Draw or import vector outlines in SCRIPTORIUM and set metrics/sidebearings.",
        "Tune spacing/kerning in OPTICAL, build components in COMPONENTS, and export static TTF in FORGE.",
      ),
      expectedResult = "Header reads TYPE ATELIER (never Font Foundry). Exported TTF can reimport into Font Foundry.",
      saveUndoCancel = "Use header UNDO/REDO and version snapshots before risky outline edits.",
      troubleshooting = "Always export with a unique family/version name so existing projects keep their original font.",
      limitations = "Independent fontTools validation of compiled TTFs remains an open obligation.",
      verificationStatus = "Header repaired in 24.0-final · Automated pass",
    ),
    FieldManualTopic(
      id = "vestiary",
      title = "The Vestiary",
      plainName = "Theme the app without altering artwork",
      group = FieldManualGroup.ESSENTIALS,
      routeTarget = CommandTarget.VESTIARY,
      requiresProject = false,
      prerequisites = "Duplicate a protected wardrobe before customizing.",
      howToEnter = "Threshold → VESTIARY or Command → The Vestiary.",
      steps = listOf(
        "Select Armed Elegance (protected reset identity) or duplicate an editable wardrobe.",
        "Customize colors, textures, typography roles, emblems, and per-chamber titles/accents.",
        "Use Fitting Room to audition changes safely before committing.",
      ),
      expectedResult = "Only the studio chrome changes — exported artwork pixels and artwork fonts stay untouched.",
      saveUndoCancel = "Emergency Reset restores Armed Elegance safely anytime.",
      troubleshooting = "If a custom font reduces readability, reset to Armed Elegance or enable Neutral Light.",
      limitations = "Some secondary dialogs retain default body fallback fonts for legibility.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "proscenium",
      title = "Proscenium",
      plainName = "Rehearse social grids & crops offline",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.PROSCENIUM,
      requiresProject = false,
      prerequisites = "Works with sample board, empty board, or pinned editions/projects.",
      howToEnter = "Command → Proscenium Rehearsal.",
      steps = listOf(
        "Step through Before, Post 1, Post 2, and Post 3 to inspect grid displacement.",
        "Edit captions, alt text, and independent square/portrait/story crops.",
        "Export numbered media, contact sheet, and notes locally.",
      ),
      expectedResult = "Newest posts display first in grid preview while exported files preserve chronological order.",
      saveUndoCancel = "Offline rehearsal never logs in, uploads, or publishes anywhere.",
      troubleshooting = "Use Refresh/Relink if a pinned source revision changed.",
      limitations = "Local export is not social publication.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "proof",
      title = "The 17th Proof",
      plainName = "Generate 1 original + 16 controlled variations",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.EDITIONS_STUDIO,
      requiresProject = true,
      prerequisites = "An open editable project with at least one layer (portrait & signature protected automatically).",
      howToEnter = "Command → Editions & Reincarnation → 17TH PROOF.",
      steps = listOf(
        "Confirm your source composition is shown in the SOURCE COMPOSITION card.",
        "Select Axis A (4 values) and Axis B (4 values) and optionally adjust the deterministic seed.",
        "Tap GENERATE 17 PROOFS to inspect Cell #0 (Original) plus 16 combinations.",
        "Promote a single cell or pick X + Y cells and tap MIX → NEW BRANCH.",
      ),
      expectedResult = "Header reads EDITIONS & REINCARNATION. Source remains untouched while promoted variations become independent projects.",
      saveUndoCancel = "Promoted branches are separate projects; regenerating with the same seed reproduces exact results.",
      troubleshooting = "Fixed in 24.0-final: Reincarnation Diff now lives in its own separate card below proof controls with zero overlap.",
      limitations = "Full-resolution bitmaps render only on promotion/export to bound memory.",
      verificationStatus = "Repaired in 24.0-final · Automated Compose bounds pass",
    ),
    FieldManualTopic(
      id = "reincarnation",
      title = "Reincarnation Diff",
      plainName = "Copy chosen changes between revisions",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.REINCARNATION,
      requiresProject = true,
      prerequisites = "Two distinct saved revisions plus a target composition.",
      howToEnter = "Editions & Reincarnation → 17TH PROOF → OPEN REINCARNATION DIFF, or Command → Reincarnation Engine.",
      steps = listOf(
        "Capture or select donor and target states.",
        "Choose only the properties you want to transfer (absolute or relative).",
        "Review skipped missing roles and confirm private masks/assets remain blocked.",
      ),
      expectedResult = "Selected changes apply without overwriting target source images or personal masks.",
      saveUndoCancel = "Undo or keep historical revisions intact.",
      troubleshooting = "Flattened PNGs carry no editable layer diffs; use saved project revisions.",
      limitations = "Requires matching semantic layer roles or explicit skip handling.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "editions",
      title = "Editions & Batch",
      plainName = "Release records, 5 formats & fault-isolated batch runs",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.EDITIONS_STUDIO,
      requiresProject = true,
      prerequisites = "An open composition to pin as a provisional release edition or batch template.",
      howToEnter = "Command → Editions & Reincarnation → EDITIONS or BATCH.",
      steps = listOf(
        "Enter Title, Artist, optional Album, note, credits, advisory treatment, and privacy flag.",
        "Tap PIN PROVISIONAL EDITION, then GEN 5 FORMATS or FORK COUTURE SIBLING.",
        "Tap SEND TO PROSCENIUM to pin a 3-post sequence.",
        "Switch to BATCH to run fault-isolated preview validation and retry individual failed rows.",
      ),
      expectedResult = "Provisional and couture siblings remain independent immutable records; healthy batch rows survive individual failures.",
      saveUndoCancel = "Export Package saves a SHA-256 checksummed production archive.",
      troubleshooting = "If an edition seems missing on Evidence, check whether Privacy Curtain is hiding private-restricted items.",
      limitations = "Batch runs locally on device; large multi-format renders take longer on entry hardware.",
      verificationStatus = "Repaired in 24.0-final · Automated pass",
    ),
    FieldManualTopic(
      id = "guides",
      title = "Guides & Photograph to Commission",
      plainName = "Reusable framing rules & shoot cards",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.EDITIONS_STUDIO,
      requiresProject = false,
      prerequisites = "Optional open document for deriving guides directly.",
      howToEnter = "Command → Editions & Reincarnation → GUIDES.",
      steps = listOf(
        "Name a guide and derive rules from the active composition or Form Vault.",
        "Leave Export OFF (Separate) to keep construction guides out of final exports.",
        "Create a Photograph to Commission card specifying subject, light, framing, and forbidden clichés.",
      ),
      expectedResult = "Guides stay separate from exported artwork unless explicitly switched ON.",
      saveUndoCancel = "Toggle Export ON/OFF anytime without altering artwork pixels.",
      troubleshooting = "Guide overlays are 2D proportional anchors, not 3D reconstruction.",
      limitations = "Camera shoot overlay verification on physical hardware remains open.",
      verificationStatus = "Repaired in 24.0-final · Automated pass",
    ),
    FieldManualTopic(
      id = "fitting",
      title = "Reversible Fitting",
      plainName = "Save named alternative directions safely",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.EDITIONS_STUDIO,
      requiresProject = true,
      prerequisites = "An open editable composition.",
      howToEnter = "Command → Editions & Reincarnation → FITTING.",
      steps = listOf(
        "Pick a target kind (Color, Material, Typography, Layout, etc.).",
        "Enter a branch name and art-direction note.",
        "Tap SAVE BRANCH SNAPSHOT to keep the alternative separate from the baseline.",
      ),
      expectedResult = "Named branch snapshots appear in the list without overwriting the original project.",
      saveUndoCancel = "Leaving without saving never modifies the baseline edition.",
      troubleshooting = "Open a project first if Save Branch Snapshot is disabled.",
      limitations = "Physical-device ergonomics check pending.",
      verificationStatus = "Repaired in 24.0-final · Automated pass",
    ),
    FieldManualTopic(
      id = "evidence",
      title = "Evidence & Privacy Curtain",
      plainName = "Independent work states & local presentation filter",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.EDITIONS_STUDIO,
      requiresProject = false,
      prerequisites = "A visible release edition is required to attach an Evidence record.",
      howToEnter = "Command → Editions & Reincarnation → EVIDENCE.",
      steps = listOf(
        "Toggle Enable Privacy Curtain and Show experiment rediscovery shelf independently.",
        "Verify the Target edition shown in Archive of Evidence (or tap GO TO EDITIONS TAB).",
        "Select CONCEIVED, MADE, FINISHED, or WITNESSED — these are independent declarations.",
        "Enter a required evidence reference (brief, SHA, or encounter) and optional notes, then tap RECORD EVIDENCE.",
      ),
      expectedResult = "Privacy Curtain hides private editions and redacts contact credits inside local presentation views; Draft Witness never relabels an edition as Finished.",
      saveUndoCancel = "Turning off Privacy Curtain immediately shows private editions again locally.",
      troubleshooting = "Fixed in 24.0-final: switches, resume shelf, stage chips, and text fields are now cleanly separated in vertical cards.",
      limitations = "Privacy Curtain cannot protect files after you export or share them outside Callilathe X.",
      verificationStatus = "Repaired in 24.0-final · Automated Compose bounds pass",
    ),
    FieldManualTopic(
      id = "export",
      title = "Export & Preservation",
      plainName = "Output finished files & safeguard backups",
      group = FieldManualGroup.PRESERVATION,
      routeTarget = CommandTarget.PRESERVATION,
      requiresProject = false,
      prerequisites = "Accessible local storage via Android Storage Access Framework (no broad storage permission).",
      howToEnter = "Workstation → Export, or Command → Preservation.",
      steps = listOf(
        "For finished images, export PNG (transparent cutout support), JPG, SVG, or PDF from Workstation.",
        "For complete project safety, open Preservation and export a full backup archive.",
        "Before restoring any backup, review the dry-run validation report (counts & SHA-256 checksum).",
        "Keep signed updates matching com.cristofleur.callilathe — never uninstall to fix an update error.",
      ),
      expectedResult = "Exported files open independently; your editable projects remain safe inside the app.",
      saveUndoCancel = "Restores perform dry-run verification before committing any Room database transaction.",
      troubleshooting = "Never rely on an APK or source ZIP as a personal artwork backup.",
      limitations = "Physical-device SAF import/export round-trip should be confirmed on your phone.",
      verificationStatus = "Live wiring · Automated pass",
    ),
    FieldManualTopic(
      id = "blend",
      title = "Blend & Effects",
      plainName = "Combine a layer with the artwork beneath it",
      group = FieldManualGroup.FORM_SHADOW,
      routeTarget = CommandTarget.LAYERS,
      requiresProject = true,
      prerequisites = "Open a project and select a visible layer.",
      howToEnter = "Workstation → Blend.",
      steps = listOf("Choose a blend mode; compare Normal with Multiply or Screen on a contrasting background.", "Adjust opacity and inspect the whole composition."),
      expectedResult = "A layer blends with the artwork underneath rather than recoloring the source file.",
      saveUndoCancel = "Undo unwanted edits and save the composition.",
      troubleshooting = "A solid layer with nothing visible beneath it may show little difference.",
      limitations = "The appearance depends on the layer content and underlying pixels.",
      verificationStatus = "Source inspected · Device verification pending",
    ),
    FieldManualTopic(
      id = "batch",
      title = "Edition Batch",
      plainName = "Render multiple release variations",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.EDITIONS_STUDIO,
      requiresProject = true,
      prerequisites = "Open a project and prepare edition records.",
      howToEnter = "Command → Editions & Reincarnation → BATCH.",
      steps = listOf("Select the editions you intend to process.", "Run the batch; inspect its results and retry individual failed jobs when available."),
      expectedResult = "Successful jobs produce their own outputs; failures should remain identifiable.",
      saveUndoCancel = "Keep the source composition and inspect exports before distribution.",
      troubleshooting = "If no editions appear, create one in EDITIONS first.",
      limitations = "Large exports are constrained by device memory and available space.",
      verificationStatus = "Source inspected · Device verification pending",
    ),
    FieldManualTopic(
      id = "multiplication",
      title = "Multiplication",
      plainName = "Pages, master templates and colorways",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.MULTIPLICATION,
      requiresProject = true,
      prerequisites = "Open an editable project.",
      howToEnter = "Command → Multiplication.",
      steps = listOf("Create a book from the active document if none exists; add or duplicate pages.", "Use MASTERS to capture the active master or choose a palette in the colorway controls."),
      expectedResult = "The book contains separately editable pages and optional shared template or palette changes.",
      saveUndoCancel = "Inspect every page before syncing or exporting a ZIP/contact sheet.",
      troubleshooting = "If the controls are empty, create a book first.",
      limitations = "Master synchronization can update multiple pages; inspect changes before proceeding.",
      verificationStatus = "Source inspected · Device verification pending",
    ),
    FieldManualTopic(
      id = "experimental",
      title = "Experimental Lab",
      plainName = "Experiment with lighting, ornament and surfaces",
      group = FieldManualGroup.MATERIALS,
      routeTarget = CommandTarget.EXPERIMENTAL_LAB,
      requiresProject = true,
      prerequisites = "Open a project and select an appropriate layer.",
      howToEnter = "Command → Experimental Lab.",
      steps = listOf("Explore Light Architect, Ornamentation Engine or Surface Simulator controls.", "Name and fork a Parallel Reality when you want an alternate branch."),
      expectedResult = "The selected experiment or alternate branch can be inspected in the project.",
      saveUndoCancel = "Keep a revision before experimenting; activate a branch deliberately.",
      troubleshooting = "Open the Specimen Chamber to record the visual direction you are exploring.",
      limitations = "Some controls depend on layer type and the chosen experiment.",
      verificationStatus = "Source inspected · Device verification pending",
    ),
    FieldManualTopic(
      id = "specimen",
      title = "Specimen Chamber",
      plainName = "Keep notes, reference colors and inspiration",
      group = FieldManualGroup.ESSENTIALS,
      routeTarget = CommandTarget.SPECIMEN_CHAMBER,
      requiresProject = false,
      prerequisites = "A reference, note, color value or font name you want to record.",
      howToEnter = "Command → Specimen Chamber.",
      steps = listOf("Select a specimen kind and enter a title and reference or notes.", "Pin the specimen and inspect it in the list."),
      expectedResult = "An organized reference entry appears in the specimen list.",
      saveUndoCancel = "Keep useful entries; delete only those you no longer need.",
      troubleshooting = "Use a descriptive title to distinguish similar references.",
      limitations = "A reference entry is not automatically an applied material or edit.",
      verificationStatus = "Source inspected · Device verification pending",
    ),
    FieldManualTopic(
      id = "identity",
      title = "Identity & Batch",
      plainName = "Apply reusable brand kits and generate formats",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.IDENTITY_AUTOMATION,
      requiresProject = true,
      prerequisites = "Open a composition before applying or exporting a kit.",
      howToEnter = "Command → Identity & Batch.",
      steps = listOf("Name a kit and choose the available identity settings; save it.", "Select APPLY for a saved kit or review the CSV rows before exporting a batch."),
      expectedResult = "Reusable kits and batch outputs support repeated designs.",
      saveUndoCancel = "Save a source revision first; inspect each output.",
      troubleshooting = "Check the active project and CSV field requirements if export is unavailable.",
      limitations = "Kit application and batch export are separate actions.",
      verificationStatus = "Source inspected · Device verification pending",
    ),
    FieldManualTopic(
      id = "workflow",
      title = "Workflow Studio",
      plainName = "Vector, print, effects and revision utilities",
      group = FieldManualGroup.PRODUCTION,
      routeTarget = CommandTarget.WORKFLOW_STUDIO,
      requiresProject = true,
      prerequisites = "Open a composition; select the required layers for effects or vector operations.",
      howToEnter = "Command → Workflow Studio.",
      steps = listOf("Choose the relevant adjustment, vector, effect transfer or history action.", "For print, choose DPI and marks; export a PDF and inspect the result."),
      expectedResult = "The chosen tool performs its own operation or writes its own export.",
      saveUndoCancel = "Create a named checkpoint before experimental edits; restore deliberately.",
      troubleshooting = "Boolean operations require compatible selected shapes; export needs a project.",
      limitations = "SVG and PDF capabilities depend on the artwork and supported export features.",
      verificationStatus = "Source inspected · Device verification pending",
    ),
    FieldManualTopic(
      id = "personalization",
      title = "Personalization",
      plainName = "Change editing comfort and accessibility",
      group = FieldManualGroup.ESSENTIALS,
      routeTarget = CommandTarget.PERSONALIZATION,
      requiresProject = false,
      prerequisites = "No artwork is required.",
      howToEnter = "Command → Personalization.",
      steps = listOf("Set density, contrast, motion and optional rail labels.", "Choose hand mode, default canvas transparency or preferred export format; use Vestiary for visual identity."),
      expectedResult = "Preferences change how the instrument behaves rather than editing the artwork.",
      saveUndoCancel = "Switch settings back as desired.",
      troubleshooting = "Enable glyph labels if icons are unclear.",
      limitations = "Visual identity assets and custom chamber styling live in Vestiary.",
      verificationStatus = "Source inspected · Device verification pending",
    ),
  )

  fun exportToMarkdown(): String = buildString {
    appendLine("# CALLILATHE X — Owner's Field Manual")
    appendLine("**Version:** $MANUAL_VERSION  ")
    appendLine("**Package:** `com.cristofleur.callilathe` (offline-first, zero cloud, zero ad SDKs)")
    appendLine()
    appendLine("## First, the Three Rules")
    THREE_RULES.forEachIndexed { idx, (h, b) -> appendLine("${idx + 1}. **$h:** $b") }
    appendLine()
    appendLine("## Four Guided Practice Demos (Synthetic Assets Only)")
    PRACTICE_DEMOS.forEach { d ->
      appendLine("### Demo ${d.code} — ${d.title}")
      appendLine(d.subtitle)
      d.steps.forEachIndexed { i, s -> appendLine("${i + 1}. $s") }
      appendLine("_${d.resetNote}_")
      appendLine()
    }
    appendLine("## Glossary")
    GLOSSARY.forEach { g -> appendLine("- **${g.term}:** ${g.definition}") }
    appendLine()
    appendLine("## Chamber & Tool Guide")
    TOPICS.forEach { t ->
      appendLine("### ${t.title} — ${t.plainName}")
      appendLine("- **Group:** ${t.group.label}")
      appendLine("- **How to enter:** ${t.howToEnter}")
      appendLine("- **Prerequisites:** ${t.prerequisites}")
      appendLine("- **Steps:**")
      t.steps.forEachIndexed { i, s -> appendLine("  ${i + 1}. $s") }
      appendLine("- **Expected result:** ${t.expectedResult}")
      appendLine("- **Save / Undo / Cancel:** ${t.saveUndoCancel}")
      appendLine("- **Troubleshooting:** ${t.troubleshooting}")
      appendLine("- **Limitations:** ${t.limitations}")
      appendLine("- **Verification:** ${t.verificationStatus}")
      appendLine()
    }
    appendLine("## Install, Update & Backup Safety")
    appendLine("- Always install updates signed with the same key for `com.cristofleur.callilathe`. Never uninstall to fix an update error.")
    appendLine("- Use **Preservation → Export Archive** to safeguard personal projects, masks, palettes, and fonts.")
  }

  fun exportToHtml(): String = buildString {
    fun esc(s: String) = s
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")

    appendLine("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">")
    appendLine("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
    appendLine("<title>CALLILATHE X — Field Manual ($MANUAL_VERSION)</title>")
    appendLine("<style>:root{color-scheme:dark;--bg:#141119;--panel:#211c27;--gold:#d8dc95;--text:#eee9e2;--muted:#c4bbc9;--line:#514858}*{box-sizing:border-box}body{margin:0;font-family:system-ui,sans-serif;background:var(--bg);color:var(--text);line-height:1.55}main{max-width:860px;margin:auto;padding:24px 16px 64px}h1,h2{font-family:Georgia,serif;color:var(--gold)}details,.card{background:var(--panel);border:1px solid var(--line);border-radius:6px;padding:12px 14px;margin:10px 0}summary{cursor:pointer;font-weight:600;min-height:44px;display:flex;align-items:center}input{width:100%;padding:12px;background:var(--panel);color:var(--text);border:1px solid var(--line);border-radius:6px;font-size:16px}.meta{color:var(--muted);font-size:13px}@media print{body{background:#fff;color:#000}details,.card{background:#fff;color:#000}}</style></head><body><main>")
    appendLine("<div class=\"meta\">MAGNUM OPUS · ${esc(MANUAL_VERSION)} · OFFLINE SOURCE-VERIFIED MANUAL</div>")
    appendLine("<h1>CALLILATHE X — Field Manual</h1>")
    appendLine("<p>What to select, what to do, what should happen, and what to check when it does not.</p>")
    appendLine("<h2>Three Golden Rules</h2><div class=\"card\"><ol>")
    THREE_RULES.forEach { (h, b) -> appendLine("<li><b>${esc(h)}:</b> ${esc(b)}</li>") }
    appendLine("</ol></div>")
    appendLine("<input id=\"q\" type=\"search\" placeholder=\"Search topics, shadows, proof, backup…\">")
    appendLine("<h2>Guided Practice Demos</h2>")
    PRACTICE_DEMOS.forEach { d ->
      appendLine("<div class=\"card\"><b>Demo ${esc(d.code)} — ${esc(d.title)}</b><div class=\"meta\">${esc(d.subtitle)}</div><ol>")
      d.steps.forEach { s -> appendLine("<li>${esc(s)}</li>") }
      appendLine("</ol><div class=\"meta\">${esc(d.resetNote)}</div></div>")
    }
    appendLine("<h2>Glossary</h2><div class=\"card\"><ul>")
    GLOSSARY.forEach { g -> appendLine("<li><b>${esc(g.term)}:</b> ${esc(g.definition)}</li>") }
    appendLine("</ul></div><h2>Chambers &amp; Tools</h2>")
    TOPICS.forEach { t ->
      appendLine("<details><summary>${esc(t.title)} — ${esc(t.plainName)}</summary>")
      appendLine("<p class=\"meta\">${esc(t.group.label)} · ${esc(t.verificationStatus)}</p>")
      appendLine("<p><b>How to enter:</b> ${esc(t.howToEnter)}</p>")
      appendLine("<p><b>Prerequisites:</b> ${esc(t.prerequisites)}</p><ol>")
      t.steps.forEach { s -> appendLine("<li>${esc(s)}</li>") }
      appendLine("</ol><p><b>Expected result:</b> ${esc(t.expectedResult)}</p>")
      appendLine("<p><b>Save / Undo / Cancel:</b> ${esc(t.saveUndoCancel)}</p>")
      appendLine("<p><b>If it does not work:</b> ${esc(t.troubleshooting)}</p>")
      appendLine("<p><b>Limitations:</b> ${esc(t.limitations)}</p></details>")
    }
    appendLine("<script>const q=document.getElementById('q'),d=[...document.querySelectorAll('details')];q.addEventListener('input',()=>{const t=q.value.trim().toLowerCase();d.forEach(e=>{e.hidden=!e.textContent.toLowerCase().includes(t);if(t&&!e.hidden)e.open=true;});});</script>")
    appendLine("</main></body></html>")
  }
}
