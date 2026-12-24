# CALLILATHE X — M2 THE VESTIARY Report

**Owner:** Cristofleur  
**Identity:** Armed Elegance (protected permanent reset identity)  
**Application ID:** `com.cristofleur.callilathe`  
**Version:** `versionName = "11.0-m2"`, `versionCode = 11` (bumped above `10`)  
**Room Schema Version:** `4` (unchanged — zero migration risk)  
**Programme Boundary:** **STOPPED AT M2** — M3–M6 remain in the backlog until owner acceptance.

---

## 1. M1 Proscenium — Owner-Reported Acceptance Record

Recorded strictly as **owner-reported acceptance results** from physical-device review:

| # | Creative Commission Check | Status |
|---|---|---|
| 1 | Sequencing | Owner-Accepted (Pass) |
| 2 | Publication preview | Owner-Accepted (Pass) |
| 3 | Grid displacement | Owner-Accepted (Pass) |
| 4 | Independent crops | Owner-Accepted (Pass) |
| 5 | Caption preservation | Owner-Accepted (Pass) |
| 6 | Persistence | Owner-Accepted (Pass) |
| 7 | Export | Owner-Accepted (Pass) |

---

## 2. Checkpoints & Integrity Hashes

All checkpoint archives exclude `debug.keystore`, `debug.keystore.base64`, `*.jks`, `*.keystore`, `.env`, build caches, and nested `docs/checkpoints/`.

| Artifact | Path | Size | SHA-256 |
|---|---|---|---|
| Pre-Change M2 Source | `docs/checkpoints/M2_prechange/callilathe-x-m2-prechange-source.tar.gz` | 42M | `895e0327fae1d93537485084e40134308407381eb9c9d511f5b36a12fc86efc1` |
| Post-M2 Source | `docs/checkpoints/M2/callilathe-x-m2-source.tar.gz` | 42M | `eb61e0fc5b28faf1db67a5a06d5c7db7961bfa588bef391e954e340e2f06abc2` |
| Post-M2 Debug APK | `docs/checkpoints/M2/callilathe-x-m2-debug.apk` | 20M | `4ec85b2a6c678045a6a2884a6c4058b2efd02d99d4d6738fb415f3c1bd95097d` |
| JUnit/Robolectric XML | `docs/checkpoints/M2/test_results/*.xml` | 18 suites | See Section 5 |

---

## 3. M2.1–M2.5 Architecture & Implemented Scope

Persistent identity state is stored offline and atomically outside disposable cache directories:
- **State file:** `filesDir/vestiary/vestiary_state.json` (versioned data-only JSON with unknown-field preservation and corrupt-file backup + safe-mode fallback)
- **Asset store:** `filesDir/vestiary/assets/` (SHA-256 addressed textures, emblems, wordmarks, custom glyphs)
- **Database safety:** Room stays cleanly at **schema v4** — zero table or migration changes, zero risk to imported fonts, projects, rehearsals, palettes, or Material Vault assets.
- **Dependencies & Permissions:** Zero new third-party dependencies, zero `INTERNET` permission, zero `WebView`, zero ads/cloud/telemetry.

### Inaugural Wardrobes
- **Armed Elegance** (permanent, protected reset identity)
- **Arterial Salon** (editable)
- **Necrotic Pearl** (editable)
- **Poison Conservatory** (editable)

### Core Files Added / Updated
- **Models & Engine:** `domain/model/VestiaryModels.kt`, `domain/vestiary/VestiaryEngine.kt`, `domain/vestiary/VestiaryCodec.kt`
- **Repository:** `data/repository/VestiaryRepository.kt` (atomic persistence, asset store, portable ZIP export/dry-run inspect/commit with zip-slip/executable/SVG/oversize rejection, 512×512 PNG rendering, `ShortcutManagerCompat` pinned shortcuts, optional `ToneGenerator` confirm tone)
- **Theming & Integration:** `ui/theme/Theme.kt`, `ui/theme/ArmedEleganceMarks.kt`, `ui/theme/ArmedEleganceGlyphs.kt`, `ui/screens/ThresholdScreen.kt`, `ui/screens/PersonalizationScreen.kt`, `ui/screens/WorkstationScreen.kt`, `ui/components/CommandDrawerSheet.kt`, `ui/CallilatheViewModel.kt`, `MainActivity.kt`
- **Vestiary UI (`ui/screens/vestiary/`):** `VestiaryScreen.kt`, `VestiaryPreviews.kt`, `VestiaryConstitutionTab.kt` (M2.1), `VestiaryHeraldryTab.kt` (M2.2), `VestiaryArchitectureTab.kt` (M2.3), `VestiaryAtmosphericsTab.kt` (M2.4), `VestiaryPreservationTab.kt` (M2.5)
- **Automated Tests:** `app/src/test/java/com/example/M2VestiaryRobolectricTest.kt`

### Highlights by Sub-Phase
- **M2.1 The Constitution:** 9 independent typography roles reusing the imported font library (+ batch import), metrics, variable axes, live specimens, safe fallback; semantic color tokens, gradients, HEX/RGB/HSL input, photo palette sampling, color locks, contrast audit over textured surfaces with readable substitute suggestions, and chamber-level overrides.
- **M2.2 Heraldry & Materiality:** Editable entrance designer, emblem/wordmark/backdrop image & safe SVG import, custom glyph overrides preserving semantic IDs and accessible labels, Icon Foundry (adaptive & monochrome previews, 512×512 PNG export, safe launcher alias preview, `ShortcutManagerCompat` pinned shortcuts), and surface textures from files/photos/Material Vault with tiling, scale, rotation, tint, opacity, blend mode, and per-surface assignment.
- **M2.3 The Architecture:** Independent Workspace profiles (toolbar order, pinned tools, handedness, inspector position on wide displays, density, `>=48dp` button sizing, glyph labels, opening destination, custom chamber titles preserving original search aliases in `CommandDrawerSheet`), Artwork Identity Kits (strictly separate from UI wardrobes), and Session Presets with explicit switches.
- **M2.4 Atmospherics & Reincarnation:** Optional local audio confirm tone, haptics, transitions, reduced motion, battery-conscious rendering, ornament intensity; **Auntie Mame Protocol** (manual, next-launch, optional day/time rules including **Friday 3:17 AM/PM**, entrance-only, surprise within collection, preview/veto, safe session boundary only, zero background scheduler); deterministic seed-based variation generator; Fitting Room temporary preview; Seamstress selective inheritance; Chameleon photo-derived interior builder; UI-only **Neutral Light** proofing toggle.
- **M2.5 Preservation & Verification:** Version history & selective restore, duplicate/rename/delete custom wardrobes (`Armed Elegance` protected), validated versioned data-only portable ZIP import/export, Safe Mode launch & emergency reset, and automated proof of identical decoded artwork pixels across all 4 inaugural wardrobes + custom imported + Neutral Light.

---

## 4. Defect Found & Fixed During Verification

1. **Compile fixes:** Updated 5 legacy `displayName` references to match `FontEntity` (`familyName`, `styleName`, `fileName`) and `VaultAssetEntity` (`name`), and aligned `ShapeLayer` (`kind`, `fillArgb`, `width`, `height`) and `TextLayer` (`boxWidth`, `estimatedHeight`) parameter names in `M2VestiaryRobolectricTest.kt`.
2. **Real contrast-engine bug caught by Robolectric:** `VestiaryEngine.suggestReadableSubstitute` previously used a `0.45` luminance cutoff and only searched one direction, failing to reach WCAG AA (`>=4.5:1`) on mid-tone textured backgrounds (e.g., `lum ≈ 0.331`). Fixed to use the true WCAG midpoint (`0.179`), evaluate both lighter and darker searches, and fall back to the highest-contrast extreme.

---

## 5. Automated Build & Test Results

Command: `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`  
Result: **`BUILD SUCCESSFUL`** — **58 tests completed, 0 failures, 0 errors, 0 skipped** (18 suites):

| Test Suite | Tests | Failures | Errors | Skipped | Time |
|---|---:|---:|---:|---:|---:|
| `Blend16AndDspTest` | 3 | 0 | 0 | 0 | 0.246s |
| `BootstrapInfoTest` | 2 | 0 | 0 | 0 | 0.002s |
| `BuildEnvironmentProviderRobolectricTest` | 1 | 0 | 0 | 0 | 0.040s |
| `DocumentCodecTest` | 1 | 0 | 0 | 0 | 0.043s |
| `Edition018AndBatchExportTest` | 2 | 0 | 0 | 0 | 0.585s |
| `ExampleRobolectricTest` | 1 | 0 | 0 | 0 | 0.041s |
| `ExampleUnitTest` | 1 | 0 | 0 | 0 | 0.001s |
| `LayerGeometryTest` | 3 | 0 | 0 | 0 | 0.012s |
| `M0PortableRecoveryRobolectricTest` | 1 | 0 | 0 | 0 | 0.191s |
| `M1ProsceniumRobolectricTest` | 5 | 0 | 0 | 0 | 0.465s |
| `M2VestiaryRobolectricTest` | 5 | 0 | 0 | 0 | 8.503s |
| `Migration1To2RobolectricTest` | 1 | 0 | 0 | 0 | 0.214s |
| `PhaseE01ChromaticCompositionTest` | 10 | 0 | 0 | 0 | 5.484s |
| `PhaseE02ToE10ExpansionTest` | 10 | 0 | 0 | 0 | 0.969s |
| `PhaseN3FeaturesTest` | 5 | 0 | 0 | 0 | 0.651s |
| `PhaseN4PolishAndPersonalizationTest` | 4 | 0 | 0 | 0 | 0.361s |
| `ProjectRepositoryRobolectricTest` | 1 | 0 | 0 | 0 | 0.093s |
| `SfntParserTest` | 2 | 0 | 0 | 0 | 0.005s |
| **TOTAL** | **58** | **0** | **0** | **0** | — |

---

## 6. Signing & Upgrade Compatibility Notes

- `applicationId` remains permanently `com.cristofleur.callilathe`; `versionCode` is `11` (`11.0-m2`).
- `signingConfigs` and `debug.keystore` were not modified.
- Because the Play upload key (`my-upload-key.jks`) is unavailable in this environment, the checkpoint APK (`callilathe-x-m2-debug.apk`) is debug-signed and **cannot** overwrite a Google Play–signed installation in place. Do **not** uninstall or clear storage on a live install containing the 3,867 fonts or user projects.

---

## 7. Honest Remaining Gaps

1. **Launcher icon aliases:** Prepackaged `<activity-alias>` manifest entries were intentionally not added so primary `.MainActivity` and the approved feline launcher icon remain permanently intact. Icon Foundry provides adaptive/monochrome preview, 512×512 PNG export, and `ShortcutManagerCompat` pinned shortcuts; arbitrary replacement of the primary app-drawer icon is restricted by Android OS policy.
2. **Local audio:** Uses Android `ToneGenerator` confirmation tones rather than arbitrary custom audio-file playback.
3. **Photo eyedropper inside Vestiary:** Uses photo-extracted palette swatches rather than a live pixel-tap loupe directly inside the Vestiary color tab.
4. **Neutral Light trigger:** The Workstation `LIGHT` button toggles Neutral Light lock on tap; momentary press-and-hold is not yet wired to `pointerInput`.
5. **Chamber title display outside Command Drawer:** Custom renamed chamber titles are applied and alias-searchable inside `CommandDrawerSheet`; individual chamber header bars still display their built-in titles unless further wired.
6. **Non-blocking compiler warnings:** Minor unnecessary `!!` / always-true warnings exist in `VestiaryRepository.kt` (lines 292, 295), `CallilatheViewModel.kt` (line 2336), `ProsceniumScreen.kt` (line 402), and `PhaseE02ToE10ExpansionTest.kt` (line 133).

---

## 8. Physical-Device Acceptance Checklist (Pending Owner Review)

Not claimed as verified in this JVM/Robolectric environment:
- Visual review of **Armed Elegance**, **Arterial Salon**, **Necrotic Pearl**, and **Poison Conservatory** on Galaxy S23 / A16 5G displays.
- One UI behavior for `ShortcutManagerCompat` pinned shortcuts and exported 512×512 launcher PNGs.
- Live legibility and contrast over imported textures at varied screen brightness levels.
- `>=48dp` touch target comfort and left-handed wide-layout ergonomics (foldable/tablet or landscape).
- Local `ToneGenerator` confirm tone and haptic feel.
- Scrolling/search/selection performance across all **3,867 imported fonts** inside the M2.1 Constitution tab.
- Real Auntie Mame Friday 3:17 AM/PM next-launch preview/veto dialog across cold restarts.
- Portable wardrobe ZIP round-trip via Android SAF document picker, plus Safe Mode recovery.
