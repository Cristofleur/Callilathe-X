# CALLILATHE X — Excess of Faculties (E01–E10) Implementation Audit & Phase E01 Status

- **Owner**: Cristofleur
- **Identity**: Armed Elegance
- **Application ID**: `com.cristofleur.callilathe`
- **Current Build**: `versionCode = 8`, `versionName = "1.1-e01"`
- **Prior Checkpoints**: `N0`–`N4` preserved untouched.

## Factual Baseline Audit (E01–E10)

| Phase | Scope | Baseline Status | Notes |
| --- | --- | --- | --- |
| **E01** | Chromatic Composition | **Completed (this milestone)** | Previously partial (4 harmonies, 7-color extract, 8-band HSL, 3-way inks, basic picker, comp-only eyedropper, flat Room palettes). Upgraded to full manual swatch builder (1–24), HEX/RGB/HSL/HSV, color wheel + S/V field + alpha, dual-source eyedropper (`SRC: COMP` / `SRC: RAW IMG`), adjustable image extraction (3–12), named/searchable/reorderable/taggable collections, swatch locking, all 6 harmonies + adjustable counts (2–12), tint/shade/saturation/tone variations, multi-stop gradient builder, JSON/HEX import & export (SAF file + paste), selective/global palette apply, locked colorway generation, and WCAG 2.1 AA/AAA contrast inspection. |
| **E02** | Material Imbuement | Partial / Pending | `MaterialTreatmentState` (duotone/metal/poster/invert/thresh) and `MaterialTileSettings` exist on `ImageLayer`; basic `GradientDirection` exists on text/shape. Absent: image/texture fills inside editable text/glyphs/shapes/custom paths/groups, nested clipping masks, multi-material layers. |
| **E03** | Surgical Dissection | Partial / Pending | Offline heuristic `AutomaticDissectionEngine` (`OFFLINE_SUBJECT`, `COLOR_KEY`, `MANUAL`, downsampled 224px) and `DissectionEngine` brush/polygon/invert/AlphaMatte exist. Absent: foreground/background scribble guidance, multi-subject selection, erosion/dilation, color-fringe removal, brush hardness/flow, mask-only preview mode, tiled high-res matte refinement. |
| **E04** | Unbounded Canvas | Partial / Pending | Fixed canvas up to `3000×3000`+ in Genesis and `ViewportState` pan/zoom up to 40x exist. Absent: expandable/freeform workspace modes, sparse/tiled renderer, artboards/export regions, rulers/guides/bleed/safe zones, carousel slicing. |
| **E05** | Launcher Identity | Asset Received / Pending | Existing feline adaptive launcher icon active. Owner-supplied new master `/public/assets/aistudio/Callilathe_logo_fafc9766.jpg` ingested (deep indigo/noir woodgrain with crimson/burgundy blackletter "C" monogram and diamond accents; note slight indigo border strip on top/right edges to crop/pad cleanly when building E05). |
| **E06** | Typographic Faculties | Partial / Pending | Lazy `FontFoundryScreen` (3,867+ fonts), SFNT parser, `TypographicSorceryEngine` paths/per-grapheme transforms/coverage audit exist. Absent: simultaneous multi-font custom specimen Audition view, side-by-side comparison, variable font axes, editable text outlines, material fills inside glyphs, reusable typographic styles. |
| **E07** | Experimental Artistic Faculties | Absent | Light Architect, Ornamentation Engine, Parallel Realities branches, Specimen Chamber moodboards, Surface Simulator bevel/emboss/foil/holo. |
| **E08** | Identity & Production Automation | Partial / Pending | Basic `BrandKit` and `MultiplicationScreen` (multi-page books, 6 ink slots, ZIP/contact sheet) exist. Absent: CSV data merge, variable fields, linked objects, full identity kits. |
| **E09** | Reincarnation Engine | Absent | Only narrow `LayerEffectStack` and chromatic/optical/sorcery recipes exist. |
| **E10** | Professional Workflow Refinements | Partial / Pending | Room undo/redo journal, effect stacks, group align/distribute exist. Absent: adjustment layers, boolean geometry, perspective transform, gradient meshes, heal/clone, grayscale/mirror inspection, branching history, SVG import/export, PDF print export, custom brushes, searchable Quick Command palette. |

## Phase E01 Changes Implemented
- **Models**: `LibraryModels.kt` — `GradientStop`, `PaletteGradientSpec`, `ChromaticVariationKind`, `ContrastReport`, and extended `NamedPalette` (`collectionName`, `tags`, `sortOrder`, `lockedIndices`, `gradient`).
- **Database**: `CallilatheDatabase.kt` — Room v3 with non-destructive `MIGRATION_2_3` (`ALTER TABLE palettes ADD COLUMN ...`) preserving all 3,867+ fonts, projects, assets, undo stacks, and legacy palettes.
- **DSP / Logic**: `ColorLabEngine.kt` (HSV/RGB/HSL, `#RGB`/`#RRGGBB`/`#AARRGGBB` hex parsing, `formatHex`, `sampleSourceBitmapColor`, all 6 harmonies with counts `2..12`) and `ChromaticCompositionTools.kt` (variations, gradient interpolation, WCAG 2.1 contrast with alpha compositing, locked colorway variants, JSON/HEX import-export).
- **Repository**: `LibraryRepository.kt` — full metadata mapping, ordering, duplication, `importPalettesPayload`, `exportAllPalettesJson`, `applyPaletteSelective`, `applyGradientToSelectedLayer`.
- **UI**: `ChromaticPickerWidgets.kt` (color wheel, S/V field, alpha, HEX/RGB/HSL/HSV, interactive gradient stop bar, WCAG contrast inspector), `ColorLabPaletteManager.kt` (search, collection/tag filters, reorder, lock toggles, metadata dialog, selective apply dialog, JSON/HEX view & import), upgraded `ArmedColorPickerDialog`, `WorkstationColorAndChromaticBays.kt`, and `WorkstationStage.kt` dual-source eyedropper (`SRC: COMP` / `SRC: RAW IMG`).
- **Wiring**: `CallilatheViewModel.kt`, `WorkstationScreen.kt` (with SAF `CreateDocument` / `OpenDocument` launchers for `callilathe-palettes.json`), and `MainActivity.kt`.
- **Version & Tests**: `app/build.gradle.kts` (`versionCode = 8`, `versionName = "1.1-e01"`), `PhaseE01ChromaticCompositionTest.kt` (10 tests), plus updated `Migration1To2RobolectricTest.kt` and `PhaseN4PolishAndPersonalizationTest.kt` to chain `MIGRATION_1_2` + `MIGRATION_2_3`.

## Verification Status
- **Automated (Verified)**: `./gradlew :app:testDebugUnitTest --rerun-tasks` → **37 / 37 passed** (14 suites, 0 failures); `:app:assembleDebug` → **succeeded**.
- **Manual / Physical Device (Pending)**: On-device verification of touch feel, color wheel drag responsiveness, SAF file picker round-trip, and performance on Samsung Galaxy S23 and Galaxy A16 5G.
- **Minor Compiler Warnings (Non-blocking)**: Pre-existing `DocumentCodec.kt:110`, minor redundant `!!` / `?:` warnings in `WorkstationColorAndChromaticBays.kt`, and `Unit` loop expressions in `WorkstationStage.kt`.

## Remaining Work
- Next authorized milestone: **Phase E02 — Material Imbuement**, followed sequentially by **E03** (Surgical Dissection), **E04** (Unbounded Canvas), **E05** (new Launcher Identity from `Callilathe_logo_fafc9766.jpg`), and **E06–E10**.
