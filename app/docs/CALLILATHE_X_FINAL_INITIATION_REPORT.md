# CALLILATHE X — The Final Initiation Report

**Baseline**: `versionCode = 24`, `versionName = "24.0-final"` (bumped from `23` / `"23.0"` while preserving `22.0-m6` and all prior checkpoints)  
**Identity Preserved**: `applicationId = "com.cristofleur.callilathe"`, `namespace = "com.example"`, Room schema **v4** (zero destructive migrations), existing signing configuration untouched.  
**Archive & APK Safety**: Offline-only, zero network permissions/calls, zero ad SDKs, zero broad storage permissions.

---

## 1. Root Causes Identified from the 4 Physical Screenshots

| Screenshot | Symptom Observed | Root Cause in Source | Structural Fix |
| --- | --- | --- | --- |
| `Screenshot_20261223-223644` (M6 `17TH PROOF`) | Overlapping controls stacked inside cards; header mislabeled `ARCHIVE` | `ArmedCard` wrapped `content: @Composable () -> Unit` in a `Box`, stacking every multi-child caller at `(0,0)`. `ChamberHeaderBar` preferred `VestiaryEngine.chamberDisplayTitle(...)` over `defaultTitle`, and `M6EditionsStudioScreen` reused `ChamberKey.ARCHIVE`. | Converted `ArmedCard` to `ColumnScope` with `Column(verticalArrangement = Arrangement.spacedBy(8.dp))` and `12.dp` padding. Added 5 dedicated `ChamberKey` entries (`DARKROOM_SUPREME`, `TYPE_ATELIER`, `FORM_PHANTOM`, `EDITIONS_STUDIO`, `FIELD_MANUAL`). Updated `ChamberHeaderBar` precedence so explicit `ChamberOverride.displayTitle` wins, then `defaultTitle`, then Vestiary fallback. |
| `Screenshot_20261223-223655` (M6 `EVIDENCE`) | Switches, resume shelf, stage chips, and text fields collided vertically; header mislabeled `ARCHIVE` | Same `ArmedCard` `Box` bug and shared `ChamberKey.ARCHIVE`, plus non-wrapping chip rows and tight field labels. | Rebuilt `M6EditionsStudioScreen` with separated `ArmedCard` sections, `FlowRow` wrapping for stage chips, `.imePadding()`, dynamic header (`"EDITIONS & REINCARNATION"` or `"PRESENTATION · PRIVACY CURTAIN"` when enabled), explicit missing-source/missing-edition guidance, and disabled reason on `RECORD EVIDENCE`. |
| `Screenshot_20261223-223716` (FP `GEOMETRY`) | SVG label overlapped input field and preset cards; header mislabeled `MATERIAL FOUNDRY`; unclear behavior when an `IMAGE` layer is selected | Same `ArmedCard` `Box` bug and reused `ChamberKey.MATERIAL_FOUNDRY`. | Rebuilt `FormPhantomScreen` under `ChamberKey.FORM_PHANTOM` (`"FORM & PHANTOM"`) with `GEOMETRY · SHAPES` and `PHANTOM · SHADOWS` tabs, stationary `204.dp` preview stage with `fp_selection_badge`, explicit `fp_geometry_selection_hint` for non-shape layers, separated Search / Category / Preset gallery / Safe SVG Path Import input & button, and readable Form Vault rows. |
| `Screenshot_20261223-223720` (FP `PHANTOM`) | Shadow type chips clipped horizontally with confusing empty lower area; header mislabeled `MATERIAL FOUNDRY` | Same `ChamberKey.MATERIAL_FOUNDRY` header bug and un-wrapped chip row with no empty state. | Replaced with `FlowRow` containing all 6 shadow add buttons (`+ DROP`, `+ CAST`, `+ CONTACT`, `+ INNER`, `+ AMBIENT`, `+ PROJECTED`), explicit empty state (`"No shadows yet. Add a shadow to the selected layer."` with alpha/opaque tip), active shadow stack (`Switch`, `DUPLICATE`, `DELETE`), 360° drag handle, `SHADOW COLOR` / `M4 LIGHT` / `DETACH TO LAYER`, and all 11 sliders. |

Additional polish applied across live chambers:
- `DarkroomSupremeScreen` wired to `ChamberKey.DARKROOM_SUPREME`, `TypeAtelierScreen` wired to `ChamberKey.TYPE_ATELIER`.
- Removed redundant inner `Column`/`padding` wrappers inside `ArmedCard` in `DarkroomSupremeTabsA.kt`, `DarkroomSupremeTabsB.kt`, `ProsceniumScreen.kt`, and `PreservationScreen.kt`.
- `ArmedColorPickerDialog` body made vertically scrollable with wardrobe color tokens (`wc.active`, `wc.textSecondary`).
- `WorkstationScreen` top bar icons wrapped in a horizontally scrollable `Row` (`widthIn(min = 68.dp)` on document title) plus contextual `?` Help button.
- `ThresholdScreen` utility links (`FIELD MANUAL`, `VESTIARY`, `TECHNICIANS`) wrapped in `FlowRow`.
- `CommandDrawerSheet` updated with top `"HELP & FIELD MANUAL"` section (expanded by default), `"Editions & Reincarnation"` rename, and exact `chamberKeyFor` mapping for all 15 `ChamberKey` entries.

---

## 2. Complete Native Offline Field Manual

- **Engine & Content** (`app/src/main/java/com/example/domain/manual/FieldManualModels.kt`): Version `24.0-final`, 3 golden rules, 12-term glossary, **24 source-aligned topics** with prerequisites, step-by-step instructions, expected results, save/undo/cancel notes, troubleshooting, honest limitations, and verification status, plus `exportToMarkdown()` and `exportToHtml()`.
- **4 Disposable Synthetic Practice Demos** (`app/src/main/java/com/example/domain/manual/FieldManualDemoFactory.kt`): Generates synthetic PNG assets (radial stage, transparent gothic arch with verified interior transparent cutout hole, woven swatch) and 4 `[DEMO 01–04]` `CompositionDocument`s prefixed `field_manual_demo_`, loadable and resettable from the manual without touching user projects.
- **Native UI** (`app/src/main/java/com/example/ui/screens/manual/FieldManualScreen.kt`): Searchable offline reader with filter chips, expandable topic cards, deep links with missing-project guard, `LOAD DEMO` / `RESET DEMO`, and `SHARE HTML` / `SHARE MARKDOWN`.
- **Contextual Help Wiring**: `LocalOpenFieldManual` in `Theme.kt` + automatic `48.dp` `?` Help `IconButton` in `ChamberHeaderBar` across chambers, `WorkstationScreen`, `ThresholdScreen`, and `CommandDrawerSheet`.
- **Bundled Standalone Copy**: `app/src/main/assets/field_manual.html` (included in both APK and verified source manifest).

---

## 3. Automated Test Verification Matrix

Command executed: `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`  
Result: **BUILD SUCCESSFUL** — **24 suites, 103 tests, 0 failures, 0 errors, 0 skipped**.

| Test Suite | Tests | Failures | Errors | Skipped | Time (s) |
| --- | ---: | ---: | ---: | ---: | ---: |
| `com.example.Blend16AndDspTest` | 3 | 0 | 0 | 0 | 0.218 |
| `com.example.BootstrapInfoTest` | 2 | 0 | 0 | 0 | 0.003 |
| `com.example.BuildEnvironmentProviderRobolectricTest` | 1 | 0 | 0 | 0 | 0.031 |
| `com.example.DocumentCodecTest` | 1 | 0 | 0 | 0 | 0.045 |
| `com.example.Edition018AndBatchExportTest` | 2 | 0 | 0 | 0 | 0.383 |
| `com.example.ExampleRobolectricTest` | 1 | 0 | 0 | 0 | 0.035 |
| `com.example.ExampleUnitTest` | 1 | 0 | 0 | 0 | 0.001 |
| `com.example.FPFormPhantomRobolectricTest` | 3 | 0 | 0 | 0 | 0.360 |
| `com.example.FinalInitiationComposeUiTest` | 5 | 0 | 0 | 0 | 10.141 |
| `com.example.LayerGeometryTest` | 3 | 0 | 0 | 0 | 0.011 |
| `com.example.M0PortableRecoveryRobolectricTest` | 1 | 0 | 0 | 0 | 0.158 |
| `com.example.M1ProsceniumRobolectricTest` | 5 | 0 | 0 | 0 | 0.422 |
| `com.example.M2VestiaryRobolectricTest` | 16 | 0 | 0 | 0 | 12.114 |
| `com.example.M3DarkroomSupremeRobolectricTest` | 7 | 0 | 0 | 0 | 4.931 |
| `com.example.M4MaterialFoundryRobolectricTest` | 7 | 0 | 0 | 0 | 1.060 |
| `com.example.M5TypeAtelierRobolectricTest` | 8 | 0 | 0 | 0 | 0.560 |
| `com.example.M6EditionsAcceptanceTest` | 4 | 0 | 0 | 0 | 0.214 |
| `com.example.Migration1To2RobolectricTest` | 1 | 0 | 0 | 0 | 0.229 |
| `com.example.PhaseE01ChromaticCompositionTest` | 10 | 0 | 0 | 0 | 1.021 |
| `com.example.PhaseE02ToE10ExpansionTest` | 10 | 0 | 0 | 0 | 0.960 |
| `com.example.PhaseN3FeaturesTest` | 5 | 0 | 0 | 0 | 0.638 |
| `com.example.PhaseN4PolishAndPersonalizationTest` | 4 | 0 | 0 | 0 | 0.424 |
| `com.example.ProjectRepositoryRobolectricTest` | 1 | 0 | 0 | 0 | 0.090 |
| `com.example.SfntParserTest` | 2 | 0 | 0 | 0 | 0.003 |
| **TOTAL** | **103** | **0** | **0** | **0** | — |

### Highlights of `FinalInitiationComposeUiTest`
1. `editions17thProof_correctHeaderAndZeroOverlapAndGenerates` — confirms `EDITIONS & REINCARNATION` header (no `ARCHIVE`), non-overlapping vertical layout bounds between seed input / generate button / diff button, and real tap callbacks.
2. `editionsEvidence_compact320dpAndLargeFontScale_zeroOverlap` — confirms zero vertical overlap across all controls at **320dp width + `1.4f` font scale**, and Privacy Curtain switch dynamically updates the header to `PRESENTATION · PRIVACY CURTAIN`.
3. `formPhantomGeometry_correctHeaderExplainsImageSelectionAndSeparatesSvg` — confirms `FORM & PHANTOM` header (no `MATERIAL FOUNDRY`), visible hint for `IMAGE` layer selection, separated search/category/gallery/SVG input & button, and preset insertion callback.
4. `formPhantomShadow_emptyStateThenAddCastDuplicateAndDelete` — confirms empty state, `+ CAST` creation, shadow stack card & 360° handle visibility, `DUPLICATE` (1→2), and `DELETE` (2→1).
5. `fieldManual_offlineSearchAndExportsAndSyntheticAlphaDemo` — confirms offline search narrowing, demo loader callback, real PNG alpha transparency on both corners and interior gothic arch hole (`alpha == 0`), and `24.0-final` Markdown/HTML exports.

`M2VestiaryRobolectricTest.chamberOverrideAndAllSixSurfaceTextureSlotsRoundTrip` was updated from hardcoded `10` to `15` to reflect the 5 new dedicated `ChamberKey` entries while still round-tripping all 15 chambers and all 6 surface texture slots.

---

## 4. Checksums, Recoverable Source Manifest & Workspace Hygiene

- **Debug APK**: `app/build/outputs/apk/debug/app-debug.apk` (`21M`)  
  - **SHA-256**: `6fb7a26c059d52f49f86834422f656cd67c05cb295eae0ebddddcf071819bdd2`  
  - Saved to: `docs/checkpoints/FINAL_INITIATION/FINAL_INITIATION_apk_sha256.txt`
- **Complete Recoverable Source Archive** (986K compressed, 248 entries, verified then removed from `/tmp`):  
  - **SHA-256**: `e6df66db894d5eff585f153d68bdf3aeaf342cbab2d3dd6c3fb860903c0c0906`  
  - Checksum saved to: `docs/checkpoints/FINAL_INITIATION/FINAL_INITIATION_source_sha256.txt`  
  - Full manifest saved to: `docs/checkpoints/FINAL_INITIATION/FINAL_INITIATION_source_manifest.txt`  
  - Verified `PRESENT`: `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew`, `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, `.env.example`, `metadata.json`, `app/src/main/assets/field_manual.html`, `app/src/main/AndroidManifest.xml`.
- **Test XMLs archived**: `docs/checkpoints/FINAL_INITIATION/test_results/TEST-*.xml` (24 suites).
- **Workspace size (excluding Gradle/build caches)**: `49M` (comfortably under the 256 MiB upload limit). `docs/checkpoints/FINAL_INITIATION/` is `45K`.

---

## 5. Honest Visual Verification & Remaining Requirements Register

### Visual Verification Note
No physical Android device, Android Emulator, or `adb` runtime is available inside the cloud build container. Accordingly, **physical-device screenshot re-verification of the 4 repaired screens remains OPEN** for the owner to confirm on hardware. Automated layout verification in this environment relies on real Compose layout/bounds assertions in Robolectric (`FinalInitiationComposeUiTest` at `w360dp-h800dp` and `320dp` + `fontScale = 1.4f`).

### Safe Update & Backup Checklist
- Install `24.0-final` over the existing `com.cristofleur.callilathe` installation using the same signing key to preserve Room v4 data, fonts, assets, wardrobes, material recipes, typeface projects, and projects.
- Export portable backups from Preservation / Wardrobe Archive before testing destructive or experimental edits.
- Do **not** publish publicly until physical-device review of the 4 repaired screens passes.

### Open Requirements Register
1. **Physical-Device Visual Re-Check (Owner Device)**: Re-capture and inspect M6 `17TH PROOF`, M6 `EVIDENCE`, FP `GEOMETRY`, FP `PHANTOM`, and `FIELD MANUAL` on Samsung Galaxy S23 / A16 5G (including large font scale and dark/light wardrobes).
2. **Vestiary Secondary Typography Coverage**: Full audit of minor/secondary labels across legacy dialogs and sub-panels.
3. **Photographic Research**: True sensor-RAW demosaicing, HDR/wide-gamut export pipelines, and learned/neural denoise research (current Darkroom Supreme distinguishes RAW development metadata vs embedded preview decoding honestly).
4. **Neural Semantic Matting**: On-device ML subject segmentation beyond current alpha/luma/mask workflows.
5. **External Font Validation**: External `fontTools` / OpenType table conformance testing on exported TTF artifacts.
6. **Hardware Performance & Audio Verification**: Real-device latency, haptic feel, local audio playback, and thermal behavior under large multi-layer documents.
