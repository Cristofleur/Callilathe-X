# CALLILATHE X — M2.1 Expanded Vestiary Audit & Completion Report

- **Release**: `12.0-m2.1` (`versionCode = 12`)
- **Permanent Application ID**: `com.cristofleur.callilathe`
- **Namespace**: `com.example`
- **Room Schema**: `v4` (unchanged — zero destructive migrations)
- **Status**: Complete and stopped before **M3 (Darkroom)** awaiting owner acceptance.

---

## 1. Preserved Checkpoints & Artifacts

| Checkpoint | Path | Status on Disk | SHA-256 |
| --- | --- | --- | --- |
| **M2 (`11.0-m2`) APK** | `docs/checkpoints/M2/callilathe-x-m2-debug.apk` | Preserved untouched (20 MB) | `4ec85b2a6c678045a6a2884a6c4058b2efd02d99d4d6738fb415f3c1bd95097d` |
| **M2 (`11.0-m2`) Source** | `docs/checkpoints/M2/M2_source_sha256.txt` | Hash manifest & `test_results/` preserved; `.tar.gz` not present on disk after session snapshot | `eb61e0fc5b28faf1db67a5a06d5c7db7961bfa588bef391e954e340e2f06abc2` (recorded) |
| **M2.1 (`12.0-m2.1`) Debug APK** | `docs/checkpoints/M2_1/callilathe-x-m2.1-debug.apk` | Verified (20 MB) | `6ec2dea62c53cd26d8ea9cdba02037dda1466021ffd3b032e177e41042d625e2` |
| **M2.1 (`12.0-m2.1`) Source Archive** | `docs/checkpoints/M2_1/callilathe-x-m2.1-source.tar.gz` | Verified (43 MB, keystores/secrets/build dirs excluded) | `b238fd570c8baf436a2e7be2baeae61c711b7965748fdc03c1179e723698bb93` |
| **M2.1 Test Results** | `docs/checkpoints/M2_1/test_results/*.xml` | **18 suites · 64 tests · 0 failures · 0 errors · 0 skipped** | — |

---

## 2. Implementation Matrix — Numbered Capabilities (1–12)

| # | Capability | `11.0-m2` Audit | `12.0-m2.1` Status | Primary Source Files | Automated Tests |
| --- | --- | --- | --- | --- | --- |
| 1 | Independent interface typography roles & custom font imports | Partially implemented | **Fully implemented** (9 roles, width/opticalSize/uppercase/italic controls, batch font import, global `uiTypeScale`, safe fallback) | `VestiaryModels.kt`, `VestiaryConstitutionTab.kt`, `VestiaryEngine.kt`, `CallilatheViewModel.kt` | `constitutionTypographyFallbackContrastAuditAndChamberAliases`, `computeDiagnosticsReportsMissingFontsAndContrastIssues` |
| 2 | Editable wordmarks, emblems, application branding & Icon Foundry | Partially implemented | **Fully implemented with documented platform limit** (wordmark PNG/text toggle, SVG/PNG emblem import, quick-resume toggle, `foregroundScale`, exact approved feline vector mark exported in 512×512 PNG & pinned shortcuts; no manifest `<activity-alias>` swapping) | `VestiaryHeraldryTab.kt`, `ThresholdScreen.kt`, `VestiaryRepository.kt` | `renderAdaptiveIconBitmapDrawsFelineVectorMarkPixels` (Robolectric `GraphicsMode.NATIVE`) |
| 3 | Complete semantic chromatic customization | Partially implemented | **Fully implemented** (17 tokens, HEX/RGB/HSL, role locks, photo palette derivation, WCAG textured contrast audit + substitute, panel & backdrop gradients with `angleDeg`, `highContrast` hairlines, dynamic `Scaffold`/`Snackbar` theming) | `VestiaryConstitutionTab.kt`, `VestiaryEngine.kt`, `MainActivity.kt` | `constitutionTypographyFallbackContrastAuditAndChamberAliases`, `identicalDecodedArtworkPixelsAcrossAllWardrobesImportedAndNeutralLight` |
| 4 | Imported textures & individually customizable interface surfaces | Partially implemented | **Fully implemented** (6 `SurfaceTextureSlot`s, reusable `VestiaryTextureLayer` via `BitmapShader` + `Matrix` with real `REPEAT`/`MIRROR`/`CLAMP`, scale, rotation, tint amount, and `NORMAL`/`MULTIPLY`/`SCREEN`/`OVERLAY` blend modes; live in backdrop & mini Workstation preview) | `ArmedEleganceMarks.kt`, `VestiaryHeraldryTab.kt`, `VestiaryPreviews.kt` | `portableZipValidationSecurityCorruptSafeModeAndPersistence`, `identicalDecodedArtworkPixelsAcrossAllWardrobesImportedAndNeutralLight` |
| 5 | Custom tool icons & glyph collections | Partially implemented | **Fully implemented** (all 29 `ArmedGlyph.entries` selectable, per-glyph tint & asset overrides, named `GlyphCollection` save/apply/delete) | `VestiaryHeraldryTab.kt`, `VestiaryCodec.kt`, `CallilatheViewModel.kt` | `glyphCollectionCollectionTagsAndLegacyJsonBackwardCompatibility` |
| 6 | Visual interface & toolbar rearrangement | Partially implemented | **Fully implemented** (visual chip strip, `RESET ORDER`, `★` pinned tool prioritization inside `WorkstationToolRail`, handedness & inspector placement) | `VestiaryArchitectureTab.kt`, `WorkstationScreen.kt` | `portableZipValidationSecurityCorruptSafeModeAndPersistence` |
| 7 | Independent chamber identities & custom names | Partially implemented | **Fully implemented** (custom chamber title/accent/compact/reset, original search aliases retained in Command Drawer, Vestiary header reflects custom title) | `VestiaryConstitutionTab.kt`, `VestiaryScreen.kt`, `CommandDrawerSheet.kt`, `VestiaryEngine.kt` | `constitutionTypographyFallbackContrastAuditAndChamberAliases` |
| 8 | Editable Threshold entrance compositions | Partially implemented | **Fully implemented** (emblem mode/scale/offset, wordmark PNG/text, backdrop overlay alpha, custom edition tag/tagline/enter/resume labels, `showWordmark` & `showQuickResume`) | `ThresholdScreen.kt`, `VestiaryHeraldryTab.kt` | `auntieMameEntranceOnlyScopesThresholdWithoutChangingStudio` |
| 9 | Custom atmospherics, local sounds, haptics & transitions | Partially implemented | **Fully implemented with documented audio limit** (live `AnimatedContent` screen transitions for `INSTANT`/`CRISP`/`SILK_FADE` respecting `reducedMotion`, optional `LocalHapticFeedback` pulses, optional `ToneGenerator` entrance/confirm tones) | `MainActivity.kt`, `VestiaryScreen.kt`, `VestiaryAtmosphericsTab.kt`, `VestiaryRepository.kt` | Codec round-trip covered in `M2VestiaryRobolectricTest` |
| 10 | Auntie Mame Protocol & local Reincarnation variation engine | Partially implemented | **Fully implemented** (multi-rule editor with days/H/M/AM-PM/target wardrobe, `NEXT_LAUNCH` & isolated `ENTRANCE_ONLY` scoping via `entranceWardrobe`, safe-boundary gating, veto/accept dialog, deterministic seeded variation strip with clickable candidates) | `VestiaryAtmosphericsTab.kt`, `ThresholdScreen.kt`, `CallilatheViewModel.kt`, `VestiaryEngine.kt` | `auntieMameFriday317AmPmAndSafeBoundaryGating`, `auntieMameEntranceOnlyScopesThresholdWithoutChangingStudio`, `variationSeamstressAndChameleonGenerators` |
| 11 | Independent purpose-built workstations | Partially implemented | **Fully implemented** (workspace rename, duplicate/delete, `OpeningDestination` honored on clean boot, editable/duplicable/deletable `ArtworkIdentityKit`, `SessionPreset` delete, explicit independent switches) | `VestiaryArchitectureTab.kt`, `CallilatheViewModel.kt`, `WorkstationScreen.kt` | `portableZipValidationSecurityCorruptSafeModeAndPersistence` |
| 12 | Historical wardrobe archive with portable import/export | Fully implemented | **Fully implemented (enhanced)** (selective `SnapshotRestoreScope` restore: FULL/COLORS/TYPOGRAPHY/TEXTURES/ENTRANCE/ATMOSPHERICS, snapshot delete, validated ZIP export/import with dry-run & zip-slip/executable rejection, SVG safety checks, Armed Elegance protection) | `VestiaryPreservationTab.kt`, `VestiaryEngine.kt`, `VestiaryRepository.kt` | `restoreSnapshotSelectiveScopesAndProtectsArmedElegance`, `portableZipValidationSecurityCorruptSafeModeAndPersistence` |

---

## 3. Implementation Matrix — Named Faculties (8)

| Faculty | `11.0-m2` Audit | `12.0-m2.1` Status | Primary Source Files | Automated Tests |
| --- | --- | --- | --- | --- |
| **Chameleon** | Fully implemented | **Fully implemented** (photo-derived interior preserving readable contrast) | `VestiaryAtmosphericsTab.kt`, `VestiaryEngine.kt` | `variationSeamstressAndChameleonGenerators` |
| **Fitting Room** | Fully implemented | **Fully implemented** (live trial banner with KEEP/EXIT without overwriting active wardrobe) | `VestiaryScreen.kt`, `CallilatheViewModel.kt` | Exercised via state flow |
| **Seamstress** | Fully implemented | **Fully implemented** (selective subsystem inheritance across wardrobes) | `VestiaryAtmosphericsTab.kt`, `VestiaryEngine.kt` | `variationSeamstressAndChameleonGenerators` |
| **Counterpoint** | **Absent** | **Fully implemented** (`INVERTED_POLARITY`, `COMPLEMENTARY`, `SPLIT_COMPLEMENTARY`, `MONOCHROME_PROOF`; honors locked roles and enforces AA text contrast) | `VestiaryEngine.kt`, `VestiaryConstitutionTab.kt`, `CallilatheViewModel.kt` | `counterpointGeneratesAllFourModesWithLocksAndReadability` |
| **Living Specimen** | Partially implemented | **Fully implemented** (interactive dialog showing all 9 type roles with editable phrase, 17 semantic swatches + HEX, contrast matrix, all 29 glyphs, all 6 texture slots, live switch/slider controls, transition demo) | `VestiaryLivingSpecimen.kt`, `VestiaryScreen.kt`, `VestiaryPreservationTab.kt` | Visual review on physical device |
| **Neutral Chamber** | Partially implemented | **Fully implemented** (tap-to-lock **and** momentary press-and-hold via `detectTapGestures` in `StageViewportBar`, strips UI chrome without changing artwork pixels) | `WorkstationScreen.kt`, `CallilatheViewModel.kt`, `ThresholdScreen.kt` | `identicalDecodedArtworkPixelsAcrossAllWardrobesImportedAndNeutralLight`, `auntieMameEntranceOnlyScopesThresholdWithoutChangingStudio` |
| **Collector** | Partially implemented | **Fully implemented** (wardrobe search, `collectionTags` filter chips + tag editor, `GlyphCollection` save/apply/delete) | `VestiaryPreservationTab.kt`, `VestiaryHeraldryTab.kt`, `VestiaryCodec.kt` | `glyphCollectionCollectionTagsAndLegacyJsonBackwardCompatibility` |
| **Technicians' Entrance** | Partially implemented | **Fully implemented** (live `VestiaryDiagnostics` readout, Safe Mode banner, Emergency Reset, `BYPASS → WORKSTATION` and `BYPASS → ARCHIVE` actions from both Threshold and Vestiary) | `VestiaryPreservationTab.kt`, `ThresholdScreen.kt`, `VestiaryEngine.kt`, `CallilatheViewModel.kt` | `computeDiagnosticsReportsMissingFontsAndContrastIssues` |

---

## 4. Honest Remaining Limitations

1. **Launcher Icon Aliases**: No `<activity-alias>` manifest entries were added so the installed `.MainActivity` launcher icon can never be broken or hidden on upgrade. Icon Foundry renders the exact approved feline vector mark to 512×512 PNG and supports `ShortcutManagerCompat` pinned home-screen shortcuts.
2. **Local Audio**: Entrance and confirmation sounds use Android `ToneGenerator` tones rather than custom imported `.wav`/`.ogg` sound file playback.
3. **Photo Palette vs Live Pixel Loupe inside Vestiary**: Vestiary derives palettes from imported photos; it does not include an interactive pixel-magnifier loupe directly on the Vestiary tab (live eyedropper sampling remains in the Workstation stage).
4. **Signing Compatibility**: `docs/checkpoints/M2_1/callilathe-x-m2.1-debug.apk` is signed with the environment `debug.keystore` and cannot overwrite a Play-signed installation directly without matching Play/upload signing.
5. **No Emulator Verification**: All 64 automated checks ran via JVM/Robolectric (including `GraphicsMode.NATIVE` pixel verification for Icon Foundry). On-device haptics, transitions, pinned shortcuts, and screen-reader behavior require physical-device review.

---

## 5. Physical-Device Acceptance Checklist (Before M3)

1. Open **The Vestiary → Constitution** and run all 4 **Counterpoint** modes; verify locked roles stay unchanged and text remains readable.
2. Open **Living Specimen** from **Wardrobes**; edit the specimen phrase, check all 29 glyphs and 6 texture slots, and toggle the transition test.
3. In **Workstation**, test **tap** on `LIGHT` (locks Neutral Chamber) and **press-and-hold** on `LIGHT` (momentary neutral proofing that releases when lifted).
4. In **Atmospherics**, add an **Auntie Mame** rule set to `ENTRANCE_ONLY` and verify Threshold changes independently of the studio interior.
5. In **Wardrobes → Preservation**, tag a custom wardrobe, filter by tag in **Collector**, test selective snapshot restore (`COLORS` vs `ENTRANCE`), and verify **Technicians' Entrance** diagnostics + bypass button from **Threshold**.
6. Export an adaptive icon PNG from **Heraldry → Icon Foundry** and confirm the crisp feline mark (magenta rim, obsidian body, poison-gold eye).
