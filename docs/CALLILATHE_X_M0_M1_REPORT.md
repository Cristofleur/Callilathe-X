# CALLILATHE X — Magnum Opus M0 & M1 Execution Report

- **Owner**: Cristofleur
- **Identity**: Armed Elegance (preserved; permanent reset choice)
- **Application ID**: `com.cristofleur.callilathe` (unchanged)
- **Namespace**: `com.example` (unchanged)
- **Actual App Version**: `versionCode = 10`, `versionName = "10.0"` (`app/build.gradle.kts`, preserved; not downgraded)
- **SDK Levels**: `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`
- **Storage Schema**: Room **v4** (`callilathe_x.db`, non-destructive `MIGRATION_1_2 → MIGRATION_2_3 → MIGRATION_3_4`; no destructive fallback) + DataStore prefs + atomic local JSON for M1 Proscenium (`filesDir/proscenium/active_board.json`)
- **Source Revision**: Non-Git workspace snapshot (`NO_GIT`); pre-change baseline preserved at `docs/checkpoints/M0/callilathe-x-m0-prechange-source.tar.gz`
- **Scope Boundary**: Stopped at **M1** for the first real creative commission. **M2–M6** remain in the backlog.

---

## 1. M0 Inventory, Signing Constraints & Unavailable Artifacts

- **Distribution / Signing Route**:
  - `debug.keystore` **IS present** (`CN=Android Debug`, SHA-256 `12:80:75:95:10:F6:DA:81:32:F7:75:64:B1:F7:58:D2:12:12:BC:EB:DD:45:CB:A1:4D:A6:5B:A0:9E:90:E8:78`).
  - `my-upload-key.jks` (Play release upload key) is **UNAVAILABLE** in this workspace.
  - **Constraint**: A debug APK (`callilathe-x-m1-debug.apk`) **cannot** update an existing Google Play-signed installation in place. Never uninstall or clear data on the live device to resolve a signature mismatch.
- **Android Auto Backup**: `AndroidManifest.xml` has `android:allowBackup="true"` with commented-out `res/xml/backup_rules.xml`; Auto Backup is not configured as a reliable backup for large Room databases or binary assets.
- **3,867 Fonts**: Treated strictly as a **previously reported count** from owner device feedback; never equated with synthetic test fixtures.
- **Unavailable Prior Artifacts (honestly reported)**:
  - `N0/` and `N1/` contain both APKs and `.tar.gz` source archives.
  - `N2/`, `N3/`, `N4/`, `E01/`, and `E10_RC/` contain APKs, SHA-256 files, manifests, and XML test results, but their `.tar.gz` source archives are **UNAVAILABLE** in this workspace snapshot.
- **M0 Prerequisite Repaired**:
  - `PreservationScreen.kt` previously displayed a stale `"Room Schema: v2"` diagnostic label; updated to `"Room Schema: v4 (Non-Destructive Upgrade Preserved)"`.
- **Portable Recovery Path Added (`PortableRecoveryManager.kt`)**:
  - Exports atomic, versioned (`manifestVersion = 1`) ZIP bundles containing `document.json`, `revisions/`, `palettes.json`, binary `assets/`, permitted `fonts/`, `unknownFeatures`, and per-entry SHA-256 checksums.
  - Supports dry-run inspection (`inspectBundle`) classifying assets as `included`, `relink_only`, or `missing`, reporting `conflicts`, `unknownFeatures`, and SHA-256 mismatches without touching live DB/files.
  - Supports staged, non-destructive restore (`restoreToDirectory`) with `ABORT_ON_CONFLICT` vs `KEEP_BOTH_NEW_ID` and automatic staging rollback on corruption/error.
  - **Automated Proof (`M0PortableRecoveryRobolectricTest`)**: Verified on an isolated synthetic project (2 generated PNG images, 1 permitted bundled font `res/font/dm_sans.ttf`, 1 `MaskOp` brush+polygon mask, 1 palette, 1 saved revision). Passed missing-file detection, conflict handling, corrupted-ZIP rollback, and restoration after simulated process death.

---

## 2. E01–E10 Implementation Status Table

| Phase | Key Source Files | Automated Tests | Known Gaps / Pending Device Checks |
| --- | --- | --- | --- |
| **E01** Chromatic Composition | `ColorLabEngine.kt`, `ChromaticCompositionTools.kt`, `ChromaticPickerWidgets.kt`, `ColorLabPaletteManager.kt`, `LibraryRepository.kt` | `PhaseE01ChromaticCompositionTest` (10/10 pass) | Device touch feel & SAF round-trip pending. |
| **E02** Material Imbuement | `MaterialImbuementEngine.kt`, `ExpansionCodec.kt`, `CompositionRenderer.kt` | `PhaseE02ToE10ExpansionTest` (pass) | Interactive shader perf & nested clips pending device check. |
| **E03** Surgical Dissection | `AutomaticDissectionEngine.kt`, `AutomaticDissectionScreen.kt` | `PhaseE02ToE10ExpansionTest`, `PhaseN3FeaturesTest` | Offline heuristic + guided filter (no neural alpha matting); hair/fur/lace/translucent fabrics need manual brush refinement. |
| **E04** Unbounded Canvas | `UnboundedCanvasEngine.kt`, `CompositionRenderer.kt` | `PhaseE02ToE10ExpansionTest` (pass) | Peak RAM & freeform pan/zoom pending Galaxy A16 5G check. |
| **E05** Launcher Identity | `res/drawable/ic_launcher_art.png`, `ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `mipmap-anydpi-v26/*`, `mipmap-*/*` | Compile/package verified | One UI squircle/circle/mask framing pending device check. |
| **E06** Typographic Faculties | `TypographicSorceryEngine.kt`, `ExpansionRepository.kt` (`typographic_styles`) | `PhaseE02ToE10ExpansionTest`, `PhaseN3FeaturesTest` | Variable axes on device fonts & live 3,867-font scroll pending. |
| **E07** Experimental Faculties | `ExperimentalInstrumentsEngine.kt`, `ExperimentalLabScreen.kt`, `SpecimenChamberScreen.kt` | `PhaseE02ToE10ExpansionTest` (pass) | Foil/bevel/hard-light visuals & branch UX pending device check. |
| **E08** Identity & Automation | `ProductionAutomationEngine.kt`, `IdentityAutomationScreen.kt` | `PhaseE02ToE10ExpansionTest` (pass) | Large CSV batch speed & SAF export pending device check. |
| **E09** Reincarnation Engine | `ReincarnationEngine.kt`, `ReincarnationScreen.kt` | `PhaseE02ToE10ExpansionTest` (pass) | Multi-layer visual blueprint round-trip pending device check. |
| **E10** Workflow Refinements | `WorkflowRefinementsEngine.kt`, `WorkflowStudioScreen.kt`, `CommandDrawerSheet.kt` | `PhaseE02ToE10ExpansionTest` (pass) | Native `PdfDocument` binary writer & `Matrix.setPolyToPoly` visual projection pending real device (unimplemented in Robolectric JVM). |

---

## 3. M1 Proscenium — Local Offline Release Rehearsal

- **Location**: Reachable from both **Command** (`CommandDrawerSheet` → `Proscenium Rehearsal`, with purpose-based search keywords) and **Export** (`ExportControlBay` → `PROSCENIUM`).
- **Offline Architecture**: Zero social login, zero uploads, zero online sync, zero publishing. Persists atomically to `filesDir/proscenium/active_board.json` with zero Room schema changes.
- **Capabilities Implemented**:
  - Default proof board **BLACK LACE PAYROLL** with 6 replaceable prior sample tiles (clearly marked as stand-ins), 3 reorderable draft posts (`Sealed Envelope`, `Claw Holding Cash`, `Ornate Cash Register`), manual Photo Picker image import (zero broad storage permissions), and a background-free **Start Empty** toggle.
  - Chronological release order with **Before / Post 1 / Post 2 / Post 3** scrubber; new releases enter the first unpinned slot and shift older unpinned tiles; **pinned cells stay fixed**; **"What leaves the room?"** lists pushed-out prior tiles.
  - Accessible `EARLIER ↑` / `LATER ↓` reorder equivalents (never reorders slides inside a carousel); independent carousel slide reordering (never reorders posts).
  - Independent crop simulations for `1:1`, `3:4`, `4:5`, and `9:16` (`FILL` / `SHOW FULL (FIT)`, X/Y offset, zoom, focal protection region + clipping warning). Never stretches images or mutates master documents.
  - Linked source revision pinning with **STALE PREVIEW** detection and explicit **REFRESH REV** action.
  - Local atomic rehearsal ZIP export (`00_contact_sheet.png`, chronological `media/01_...`, `media/02_...`, `media/03_...`, `captions_and_alt_text.txt`, versioned `manifest.json` stamped `MADE_LOCAL_EXPORT_NOT_PUBLISHED`, excluding UI labels, guides, and wardrobe textures). Leaves existing destination files untouched on failure or cancellation.
- **Automated Proof (`M1ProsceniumRobolectricTest`, 5/5 pass)**:
  - Release `Envelope → Claw → Register` yields final top row `[Register, Claw, Envelope]` while export order remains `[Envelope, Claw, Register]`.
  - Pinned cell preservation, independent crop isolation, non-stretching math & focal warning, slide/post reorder isolation, restart persistence with long caption, stale-revision refresh, missing-source warning, low-memory bounded export (`maxMediaEdge = 256`), and cancellation safety all passed.

---

## 4. Changed & Created Files (M0 + M1)
- **Modified**:
  - `app/src/main/java/com/example/ui/screens/PreservationScreen.kt` (Schema diagnostic v2 → v4)
  - `app/src/main/java/com/example/ui/components/CommandDrawerSheet.kt` (added `PROSCENIUM` + purpose keywords)
  - `app/src/main/java/com/example/ui/components/WorkstationControlBays.kt` (added `PROSCENIUM` button in Export bay)
  - `app/src/main/java/com/example/ui/screens/WorkstationScreen.kt` (wired `onOpenProscenium`)
  - `app/src/main/java/com/example/ui/CallilatheViewModel.kt` (added `AppScreen.PROSCENIUM`, `ProsceniumRepository`, state flow & actions)
  - `app/src/main/java/com/example/MainActivity.kt` (rendered `ProsceniumScreen`)
- **Created**:
  - `app/src/main/java/com/example/data/repository/PortableRecoveryManager.kt`
  - `app/src/main/java/com/example/domain/model/ProsceniumModels.kt`
  - `app/src/main/java/com/example/domain/proscenium/ProsceniumEngine.kt`
  - `app/src/main/java/com/example/data/repository/ProsceniumRepository.kt`
  - `app/src/main/java/com/example/ui/screens/ProsceniumScreen.kt`
  - `app/src/test/java/com/example/M0PortableRecoveryRobolectricTest.kt`
  - `app/src/test/java/com/example/M1ProsceniumRobolectricTest.kt`

---

## 5. Build, Test Results & Recoverable Checkpoints

- **Command**: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
- **Result**: **BUILD SUCCESSFUL** — **17 suites, 53/53 tests passed, 0 failures, 0 errors, 0 skipped**.
- **Pre-change M0 Source Checkpoint** (no keystores/secrets): `docs/checkpoints/M0/callilathe-x-m0-prechange-source.tar.gz` (42 MB, SHA-256 `6ffd20ba51a86e27e7d9203bb46489ad3f1969e378bfafc442ded6f86e6ab0db`).
- **Post-M1 Checkpoint** (no keystores/secrets):
  - `docs/checkpoints/M1/callilathe-x-m1-debug.apk` (20 MB, SHA-256 `1039e78d200852113576e9f884bf83e4445cffd2d9ecd2729c8c083f71942f02`)
  - `docs/checkpoints/M1/callilathe-x-m1-source.tar.gz` (42 MB, SHA-256 `e5162ec12e81434250cc299ec9cad68c129aa20ab16b5e9227ecf583bf5c52d1`)
  - `docs/checkpoints/M1/test_results/*.xml` (17 JUnit XML reports)
- **Physical Device Evidence**: **PENDING** (no Android Emulator or ADB in this cloud container). Inspect safely in the AI Studio Streaming Emulator or on a separate test device/profile — do not overwrite a Play-signed install with this debug APK.
- **Backlog Held Until Authorized**: **M2 (Vestiary)**, **M3 (Darkroom)**, **M4 (Material Foundry)**, **M5 (Type Atelier)**, **M6 (Editions)**.
