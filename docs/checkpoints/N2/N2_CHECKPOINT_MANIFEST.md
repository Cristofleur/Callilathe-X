# CALLILATHE X — Phase N2 Full Edition 018 Parity Checkpoint

- **Application ID**: `com.cristofleur.callilathe`
- **Version**: `1.2-n2` (`versionCode = 2`)
- **Debug APK (`docs/checkpoints/N2/callilathe-x-n2-debug.apk`)**: `19 MB`, `SHA-256: b7a41adf74d96c0bdf8802acc6a53b5cc65d869ea9195f3efb52920f3747c4e7`
- **Source Archive (`docs/checkpoints/N2/callilathe-x-n2-source.tar.gz`)**: `39 MB`
- **Build & Test Result (`./gradlew :app:testDebugUnitTest :app:assembleDebug`)**: **18 tests passed, 0 failed, 0 skipped** across 11 test suites (`BootstrapInfoTest` 2/2, `BuildEnvironmentProviderRobolectricTest` 1/1, `DocumentCodecTest` 1/1, `ExampleRobolectricTest` 1/1, `ExampleUnitTest` 1/1, `LayerGeometryTest` 3/3, `ProjectRepositoryRobolectricTest` 1/1, `SfntParserTest` 2/2, `Migration1To2RobolectricTest` 1/1, `Blend16AndDspTest` 3/3, `Edition018AndBatchExportTest` 2/2).

## Implemented N2 Parity Scope
- **Non-Destructive Room v1 -> v2 Migration (`MIGRATION_1_2`)**: Preserves all existing N1 projects, immutable image assets, undo history, and all 3,867+ imported fonts (`ALTER TABLE fonts ADD COLUMN collectionsJson` + indexed `familyName`), while adding `palettes`, `recipes`, `vault_assets`, `brand_kits`, `effect_stacks`, `books`, and `checkpoints`.
- **Blend16 & Unified Composition Renderer**: Full 16 W3C blend modes (`Blend16Engine`), Shape/Effect/Gradient layers, Drop Shadow / Outline Stroke / Linear & Radial Gradient / Skew X / Flip X/Y / Circle & Rounded Mask clipping.
- **Color Lab & Chromatic Authority**: Eyedropper, Harmony generator (Complementary, Analogous, Triadic, Split-Complementary), 7-Ink bitmap extraction, Palette persistence, Chromatic Isolation rules (Flat / Shift / Tone / Erase + bounded regions + Edge-Cut), and 8-band HSL + 3-way Shadow/Midtone/Highlight Chromatic Authority preserving neutral grays.
- **Dissection & Material Alchemy**: Brush / Polygon / Invert masking, Duotone, Noir, Chrome, Posterize, Heat Map, analog grain, and vignette.
- **Darkroom & Optical Presets**: 5 built-in film/print presets, Exposure/Contrast/Highlights/Shadows/Whites/Blacks/Temperature/Tint/Vibrance/Saturation, RGB+Master Tone Curves, Halftone, and Threshold.
- **Font Foundry & Typographic Sorcery**: 4,000+-font grouped collection browser, Straight/Arc/Circle/Wave/Arch/Tilt path layouts, Letter Case, Synthetic Bold/Italic, decorations, and per-grapheme transforms.
- **Multiplication, Material Vault & Foundry, Preservation**: Multi-page Books, 6-slot Colorways, batch ZIP & contact sheet exports, 7 procedural texture generators, Edition 018 archive dry-run inspection + transactional import with unknown-field preservation, and full-res PNG/JPG/JSON exports.
