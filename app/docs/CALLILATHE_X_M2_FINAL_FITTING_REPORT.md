# CALLILATHE X — M2 Final Fitting Report

**Milestone**: M2 Final Fitting (Pre-M3 Darkroom Supreme Gate)  
**Owner**: Cristofleur  
**Identity**: Armed Elegance  
**Application ID**: `com.cristofleur.callilathe` (`namespace = "com.example"`, unchanged)  
**Database Schema**: Room v4 (unchanged, non-destructive)  
**Status**: **Built, unit-tested, and archived — STOPPED before M3 Darkroom Supreme pending owner acceptance.**

---

## 1. Version Baseline Reconciliation

| Stage | `versionCode` | `versionName` | Status |
|---|---|---|---|
| Prior documented report (`docs/CALLILATHE_X_M2_AUDIT_AND_COMPLETION.md`) | `12` | `12.0-m2.1` | Historical checkpoint |
| Actual `app/build.gradle.kts` baseline at start of Final Fitting | `14` | `14.0` | Preserved — not downgraded |
| **M2 Final Fitting (this build)** | **`15`** | **`15.0-m2-final`** | Compiled, tested, archived |

No changes were made to `applicationId`, `namespace`, `signingConfigs`, Room schema version, `CompositionRenderer`, or artwork `TextLayer` font resolution.

---

## 2. Typography Role Audit (All 9 Customizable Roles)

### Live Theme & Control Wiring
`Theme.kt` now exposes `LocalVestiaryTypography` (`VestiaryRoleStyles`) covering all 9 `TypographyRole` values (`WORDMARK`, `CHAMBER_TITLE`, `HEADING`, `NAVIGATION`, `BUTTON`, `BODY`, `NUMERICAL`, `ANNOTATION`, `ENTRANCE_TEXT`) including font family (custom imported font SHA-256 with safe bundled fallback), size, line height, tracking, weight, italic, and uppercase formatting.

| Typography Role | Live Destinations Wired |
|---|---|
| `WORDMARK` | `ThresholdScreen` custom wordmark text, `CallilatheXTheme` `displayLarge`, `VestiaryPreviews` |
| `CHAMBER_TITLE` | `ChamberHeaderBar` across all secondary chambers (`ARCHIVE`, `GENESIS`, `FONT_FOUNDRY`, `MATERIAL_VAULT`, `MATERIAL_FOUNDRY`, `PROSCENIUM`, `VESTIARY`, `PRESERVATION`), `WorkstationScreen` top bar, `CommandDrawerSheet` header, `VestiaryPreviews` |
| `HEADING` | `ArchiveScreen` empty state, `GenesisScreen` subtitle, `WorkstationScreen` rename dialog, `CallilatheXTheme` `titleMedium` |
| `NAVIGATION` | `SectionLabel` (shared across Workstation & labs), `ThresholdScreen` footer links, `GenesisScreen` section header, `CommandDrawerSheet` group titles |
| `BUTTON` | `ArmedActionButton`, `ThresholdScreen` primary/resume/reset CTAs, `ArchiveScreen` bottom CTA, `WorkstationScreen` viewport controls & rename dialog buttons |
| `BODY` | `ArchiveScreen` search/empty/card titles, `CommandDrawerSheet` command labels & search placeholder, `PreservationScreen` migration copy, `CallilatheXTheme` `bodyMedium` |
| `NUMERICAL` | `ParameterSliderRow` value readouts, `WorkstationScreen` zoom readout, `ArchiveScreen` dimension labels, `CommandDrawerSheet` collapse glyphs |
| `ANNOTATION` | `ParameterSliderRow` labels, `ThresholdScreen` edition/safe-mode tags, `ProsceniumScreen` rehearsal subtitle, `CommandDrawerSheet` active doc badge |
| `ENTRANCE_TEXT` | `ThresholdScreen` tagline |

### Honest Remaining Hard-Coded Font Count
Before Final Fitting: **420** occurrences of `BodoniModaFamily`/`DmSansFamily`/`DmMonoFamily` across 36 UI files.  
After Final Fitting: **370** occurrences remaining (exact `grep` total across `app/src/main/java/com/example/ui/`). Remaining occurrences are concentrated in:
- Intentional definitions/fallbacks: `Theme.kt` (19), `Type.kt` (11), `ArmedEleganceGlyphs.kt` (1), `ThresholdScreen.kt` (4 fallback args), `VestiaryPreviews.kt` (6 fallback args).
- Specimen comparison UI: `VestiaryLivingSpecimen.kt` (16).
- Secondary/sub-tab labels not yet migrated from direct family references: `ProsceniumScreen.kt` (26), `PreservationScreen.kt` (21), `VestiaryArchitectureTab.kt` (20), `VestiaryConstitutionTab.kt` (17), `VestiaryPreservationTab.kt` (16), `WorkstationControlBays.kt` (16), `FontFoundryScreen.kt` (15), `VestiaryHeraldryTab.kt` (14), `GenesisScreen.kt` (14), `WorkflowStudioScreen.kt` (13), `MultiplicationScreen.kt` (13), `ExperimentalLabScreen.kt` (13), `VestiaryAtmosphericsTab.kt` (10), `WorkstationTypeBay.kt` (10), `PersonalizationScreen.kt` (9), `MaterialVaultScreen.kt` (9), `IdentityAutomationScreen.kt` (9), `AutomaticDissectionScreen.kt` (9), `WorkstationColorAndChromaticBays.kt` (9), `ColorLabPaletteManager.kt` (9), `ChromaticPickerWidgets.kt` (9), `VestiaryScreen.kt` (8), `ReincarnationScreen.kt` (8), `SpecimenChamberScreen.kt` (7), `WorkstationDarkroomAndDissectionBays.kt` (5), `ArchiveScreen.kt` (4).

Artwork fonts (`CompositionRenderer` and `TextLayer`) are completely untouched and isolated from interface typography.

---

## 3. `ChamberOverride` Live Wiring Matrix (All 10 Chambers)

`MainActivity.kt` now wraps every `ChamberKey` screen in `ChamberIdentityProvider(chamberKey)`, which live-applies `accentOverrideArgb`, `panelOverrideArgb`, `backgroundOverrideArgb`, `titleFontSha256`, `emblemAssetSha256`, and `compactOverride` (`COMPACT`/`SPACIOUS`) while respecting Neutral Light proofing. `ChamberHeaderBar` renders `displayTitle` and `emblemAssetSha256`.

| ChamberKey | Screen | `ChamberIdentityProvider` | Live Title | Live Crest | Accent / Panel / BG / Title Font | Density Override |
|---|---|---|---|---|---|---|
| `THRESHOLD` | `ThresholdScreen` | ✅ | ✅ Edition line | ✅ Custom/override emblem | ✅ | N/A (centered scroll) |
| `ARCHIVE` | `ArchiveScreen` | ✅ | ✅ `ChamberHeaderBar` | ✅ `ChamberHeaderBar` | ✅ | Inherited via `LocalPersonalization` |
| `GENESIS` | `GenesisScreen` | ✅ | ✅ `ChamberHeaderBar` | ✅ `ChamberHeaderBar` | ✅ | Inherited |
| `WORKSTATION` | `WorkstationScreen` | ✅ | ✅ Top bar prefix | ✅ Top bar crest | ✅ | ✅ Drives `bayHeight` (`196dp`/`224dp`/`252dp`) |
| `FONT_FOUNDRY` | `FontFoundryScreen` | ✅ | ✅ `ChamberHeaderBar` | ✅ `ChamberHeaderBar` | ✅ | Inherited |
| `MATERIAL_VAULT` | `MaterialVaultScreen` | ✅ | ✅ `ChamberHeaderBar` | ✅ `ChamberHeaderBar` | ✅ | Inherited |
| `MATERIAL_FOUNDRY` | `MaterialFoundryScreen` | ✅ | ✅ `ChamberHeaderBar` | ✅ `ChamberHeaderBar` | ✅ | Inherited |
| `PROSCENIUM` | `ProsceniumScreen` | ✅ | ✅ `ChamberHeaderBar` | ✅ `ChamberHeaderBar` | ✅ | Inherited |
| `VESTIARY` | `VestiaryScreen` | ✅ | ✅ `ChamberHeaderBar` | ✅ `ChamberHeaderBar` | ✅ | Inherited |
| `PRESERVATION` | `PreservationScreen` | ✅ | ✅ `ChamberHeaderBar` | ✅ `ChamberHeaderBar` | ✅ | Inherited |

*`CommandDrawerSheet` also reflects custom `displayTitle` and preserves original search aliases.*

---

## 4. `SurfaceTextureSlot` Live Wiring Matrix (All 6 Slots)

`VestiaryTextureLayer` was fixed during Final Fitting to blend `MULTIPLY`/`SCREEN`/`OVERLAY` directly against the live underlying canvas using `android.graphics.BlendMode` (API 29+) / `PorterDuffXfermode` (pre-API 29), removing an empty `saveLayer` that previously caused those modes to blend against transparent pixels.

| Slot | Live Regions Connected | Controls Verified |
|---|---|---|
| `BACKDROP` | `VelvetAtmosphereBackdrop` (all chamber screens) & `WorkstationScreen` root | Opacity, scale, rotation, `REPEAT`/`MIRROR`/`CLAMP`, tint, `NORMAL`/`MULTIPLY`/`SCREEN`/`OVERLAY` |
| `PANEL` | `WorkstationScreen` inspector bay (portrait & wide), `CommandDrawerSheet` | Same |
| `HEADER` | `ChamberHeaderBar` (8 chambers) & `WorkstationScreen` top toolbar | Same |
| `BUTTON` | `ArmedActionButton`, `ThresholdScreen` primary CTA, `ArchiveScreen` bottom CTA | Same |
| `CARD` | `ArmedCard` (`ProsceniumScreen` notice card, `PreservationScreen` migration card, shared reusable card) | Same |
| `ENTRANCE` | `ThresholdScreen` (`VelvetAtmosphereBackdrop(..., textureSlot = ENTRANCE)`) | Same |

---

## 5. Audio, Launcher Icons, and Pixel Loupe

### Local Imported Audio (`VestiaryRepository`, `VestiaryAtmosphericsTab`, `MainActivity`, `CallilatheViewModel`)
- Separate `entranceSoundAssetSha256` / `entranceSoundVolume` and `confirmSoundAssetSha256` / `confirmSoundVolume` with independent enable/disable toggles.
- Bounded import (`MAX_AUDIO_BYTES = 6 MB`), stored under `files/vestiary/assets/$sha.audio`.
- `inspectPortableThemeStream` and `extractAssetsFromZip` were **fixed** during Final Fitting after a new unit test caught `.audio` entries being skipped during ZIP inspection/extraction.
- Lifecycle-safe `MediaPlayer` playback with `ON_STOP` release (`MainActivity.kt`), `onCleared()` release, and `emergencyResetVestiary()` release. Falls back to volume-scaled `ToneGenerator` only when no custom clip is imported.

### Packaged Launcher Icon Alternatives (`AndroidManifest.xml`, `VestiaryRepository`)
- Added 4 **disabled-by-default** `<activity-alias>` entries reusing the exact approved feline vector paths scaled into the 108dp adaptive icon safe zone: `.LauncherArterial`, `.LauncherPearl`, `.LauncherPoison`, `.LauncherMono`.
- **Safety correction applied**: `applyLauncherAlias` never calls `COMPONENT_ENABLED_STATE_DISABLED` on `.MainActivity` (which is the `targetActivity` for all 4 aliases). Disabling `.MainActivity` would break launching on Android launchers; keeping it always enabled guarantees safe launches, while enabling an alternate alias displays the chosen icon alongside the protected original entry. Returning to `DEFAULT_ARMED` hides all 4 aliases.
- Arbitrary imported icon artwork remains supported via `ShortcutManagerCompat` pinned shortcuts.

### Color Selection Pixel Loupe (`VestiaryColorLoupe.kt`, `VestiaryConstitutionTab.kt`)
- Added `VestiaryColorLoupeDialog` (accessible via `PIXEL LOUPE` next to `SAMPLE FROM PHOTO`) with tap/drag reticle, live **9×9 nearest-neighbor magnified loupe**, exact pixel coordinates, HEX/RGB readout, and `APPLY TO <ROLE>`.
- Pure helper `sampleBitmapPixelClamped(bitmap, normX, normY)` is unit-tested for corners, center, and out-of-bounds clamping.

---

## 6. Exposed Controls Status (Honest Classification)

| Capability | Status | Notes |
|---|---|---|
| 9 typography roles (global theme, headers, controls, Threshold, Workstation bar) | **Live production** | Remaining secondary-tab literal font families documented in §2 |
| 10 `ChamberOverride` identities (title, crest, accent, panel, BG, title font, density) | **Live production** | `compactOverride` visibly resizes Workstation bay; other chambers inherit density via `LocalPersonalization` |
| 6 `SurfaceTextureSlot`s (opacity, scale, rotation, tiling, tint, blending) | **Live production** | `NORMAL`/`MULTIPLY`/`SCREEN`/`OVERLAY` blend visibly over underlying surfaces |
| Local audio clip import, independent volumes, enable/disable, ZIP bundling, `ON_STOP` release | **Live production** | Playback falls back to `ToneGenerator` when no clip is set |
| 4 packaged `<activity-alias>` launcher alternatives | **Live production (with platform caveat)** | `.MainActivity` remains enabled to avoid breaking alias targets across OEM launchers |
| Custom arbitrary launcher icon replacement | **Platform limitation** | Android disallows dynamic launcher icon bitmaps; supported via `ShortcutManagerCompat` pinned shortcuts + 512px PNG export |
| Imported image pixel loupe & clamping | **Live production** | 9×9 magnified nearest-neighbor sampling |
| Wardrobe-editor mini previews (`Entrance`, `Workstation`, `Input`, `Dialog`) | **Preview only (live-bound)** | Reflect edits inside Vestiary immediately |
| Auntie Mame scheduled rules | **Live on launch / safe boundaries** | Does not run background alarms or alter artwork mid-stroke |

---

## 7. Build, Test & Checkpoint Verification

### Gradle Build & Unit/Robolectric Tests
Command: `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`  
Result: **`BUILD SUCCESSFUL`**  
Aggregate XML results: **`SUITES=18, TESTS=69, SKIPPED=0, FAILURES=0, ERRORS=0`**

New M2 Final Fitting tests added to `M2VestiaryRobolectricTest.kt` (all passing):
1. `wardrobeTransitionsLeaveDocumentUndoHistoryAndExportedArtworkUnchanged` (`GraphicsMode.NATIVE` integration test across Armed Elegance, Arterial Salon, Necrotic Pearl, Poison Conservatory, Counterpoint, Chamber-overridden/6-slot-textured custom wardrobe, Neutral Light, and return to Armed Elegance — asserts identical `DocumentCodec.encode` JSON, undo stack, redo stack, and exported PNG SHA-256).
2. `audioConfigCodecVolumeAndLegacyCompatibility` (proves `.audio` asset inventory, codec round-trip, ZIP export + inspection counting `includedAssets == 1`, and legacy JSON fallback defaults).
3. `launcherAliasesAreRegisteredAndKeepMainActivityEnabled` (proves all 4 manifest `<activity-alias>` entries exist, switch exclusively, restore default, and never disable `.MainActivity`).
4. `sampleBitmapPixelClampsAndReturnsExactColor` (corners, interior, and out-of-bounds clamping).
5. `chamberOverrideAndAllSixSurfaceTextureSlotsRoundTrip` (all 10 `ChamberKey` overrides and all 6 `SurfaceTextureSlot`s across tiling modes and blend modes).

### Verified `M2_FINAL` Checkpoint Artifacts (`docs/checkpoints/M2_FINAL/`)
| File | Size | SHA-256 (verified via `sha256sum -c`) |
|---|---|---|
| `callilathe-x-m2-final-debug.apk` | 21M | `0b7eacd8b85b4412c7ea59b7436035a5511c95102ea7257dd7308736210af750` |
| `callilathe-x-m2-final-source.tar.gz` | 43M | `6d6e0e3486a1a0d87d94be8462ca027b10252eb581cfb4ee684bc51599b092d8` |
| `test_results/*.xml` | 18 XML suites | Copied from `app/build/test-results/testDebugUnitTest/` |

`callilathe-x-m2-final-source.tar.gz` was verified readable with `tar -tzf ... > /dev/null` and excludes `docs/checkpoints`, `app/build`, `build`, `.gradle`, `debug.keystore*`, `*.jks`, `*.keystore`, and `.env`.

### Honest Disclosure: Historical Source Archives on Disk
Verified via `find docs/checkpoints -name "*.tar.gz"`:
- **Present `.tar.gz` archives**: `N0/callilathe-x-n0-source.tar.gz` (16M), `N1/callilathe-x-n1-source.tar.gz` (17M), **`M2_FINAL/callilathe-x-m2-final-source.tar.gz` (43M)**.
- **Missing historical `.tar.gz` archives**: `M0`, `M1`, `M2`, `M2_prechange`, `M2_1`, `N2`, `N3`, `N4`, `E01`, `E10_RC` do **not** have `.tar.gz` source archives on disk (manifests, SHA-256 checksum files, APKs, and XML test reports remain where previously recorded).

### Signing Compatibility Note
`callilathe-x-m2-final-debug.apk` is signed with the environment's `debug.keystore`. It installs cleanly over prior debug-signed builds, but **cannot** perform an in-place upgrade over a Google Play App Signing / private-Play-library build unless distributed through the same Play signing identity.

---

## 8. Physical-Device Acceptance Checklist (Before M3 Darkroom Supreme)

1. **In-place upgrade & data preservation**: Confirm existing projects, imported fonts (3,867), palettes, Material Vault assets, Proscenium rehearsals, and preferences remain intact.
2. **Typography roles**: In Vestiary → Constitution, switch `CHAMBER_TITLE`, `BUTTON`, `NAVIGATION`, `NUMERICAL`, and `ENTRANCE_TEXT` to distinct fonts/uppercase settings; confirm live updates on `Threshold`, `Archive`, `Workstation` bar, and `CommandDrawerSheet` while artwork `TextLayer` fonts stay unchanged.
3. **Chamber overrides**: Override `displayTitle`, `accent`, `panel`, `background`, `crest`, and `compactOverride` for `WORKSTATION` and `ARCHIVE`; enter those chambers to verify live application, then toggle Neutral Light to confirm proofing neutrality.
4. **All 6 texture slots**: Assign a texture to `BACKDROP`, `PANEL`, `HEADER`, `BUTTON`, `CARD`, and `ENTRANCE`; test opacity, scale, rotation, `REPEAT`/`MIRROR`/`CLAMP`, and `NORMAL`/`MULTIPLY`/`SCREEN`/`OVERLAY` blending on real hardware.
5. **Local audio lifecycle**: Import distinct entrance and confirm clips, adjust independent volumes, test playback, background the app (`ON_STOP`), confirm playback stops cleanly, and re-open. Test exporting and re-importing the wardrobe ZIP to confirm `.audio` round-trips.
6. **Packaged launcher icons**: Enable `Arterial Salon` (or `Pearl`/`Poison`/`Mono`), verify the new icon appears and launches cleanly while the original `Armed Elegance` entry remains safe; return to `Armed Elegance` and verify alternate aliases hide.
7. **Pixel loupe**: Open `PIXEL LOUPE` on an imported reference photo, drag the reticle across highlights/shadows, verify magnified 9×9 cells and HEX readout match, and apply to a color role.
8. **Artwork invariance**: Switch through `Arterial Salon`, `Necrotic Pearl`, `Poison Conservatory`, and Neutral Light with an open composition; export PNG before/after and confirm identical artwork appearance, undo stack, and document state.

---

**Next Gate**: Stop here and await Cristofleur's owner acceptance of M2 Final Fitting before commencing **M3 — Darkroom Supreme**.
