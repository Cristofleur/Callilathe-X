# CALLILATHE X — M6: Editions & Reincarnation Report

**Milestone:** M6 — Editions & Reincarnation ("The Multiplication of Possibility")  
**Version:** `versionCode = 22`, `versionName = "22.0-m6"` (advanced from `21` / `"21.0-fp"`)  
**Application ID:** `com.cristofleur.callilathe` (unchanged)  
**Namespace:** `com.example` (unchanged)  
**Database Schema:** Room v4 (unchanged, zero destructive migrations)  
**Signing Configs:** Unchanged (`release` and `debugConfig` preserved)  
**Status:** Verified via JVM/Robolectric unit suite and debug APK build; **stopped before public publish** for final Magnum Opus integration audit and owner acceptance.

---

## 1. Baseline & FP 872 KB Source Archive Audit

Before beginning M6 edits, the preserved Form & Phantom (`21.0-fp`) baseline was inspected:

- **Previous APK SHA-256 (`docs/checkpoints/FP_FINAL/FP_apk_sha256.txt`):** `f7341f3349dddf9890c6c7f7ff860134c4bae74ba52851ee27428a46a4085514`
- **Previous Source Archive SHA-256 (`docs/checkpoints/FP_FINAL/FP_source_sha256.txt`):** `42c4bce352acf8a9c3da706ff67fd8cb569b9387af455cfab7b427672b57fdd0` (872 KB)
- **Completeness Finding (Omissions Detected):** The 872 KB FP source archive contained only `app/src`, `app/build.gradle.kts`, `settings.gradle.kts`, and `metadata.json`. It **omitted** the following root build files required for standalone Gradle recovery:
  - `build.gradle.kts` (root)
  - `gradle.properties`
  - `gradlew`
  - `gradle/libs.versions.toml`
  - `gradle/wrapper/gradle-wrapper.jar`
  - `gradle/wrapper/gradle-wrapper.properties`
  - `.env.example`
  - `.gitignore`
- **Remediation in M6 Archive:** The M6 checkpoint manifest (`docs/checkpoints/M6_FINAL/M6_source_manifest.txt`) includes and verifies all 9 critical build files alongside `app/src`, `.env.example`, and `.gitignore` (240 total entries, 976,506 bytes / 954 KB compressed, SHA-256 `2e34a6f34bb6ac1f0f002bfc6e76b3458c0251a4b2dcdeb5e393e4d759c195c4`). Binary APKs, AABs, tarballs, and keystores are excluded from the repository to stay well below the 256 MiB upload limit (current workspace size: `48M`).
- **External Dependencies Required for Standalone Rebuild:**
  - Android SDK (`compileSdk 36`, `targetSdk 36`, `minSdk 24`)
  - JDK 11+ (Gradle 9.3.1 wrapper included)
  - Maven Central & Google Maven repositories (for dependencies declared in `gradle/libs.versions.toml`)
  - Private signing keystores (`debug.keystore` auto-generated for debug builds; Play release upload keystore kept strictly outside source archives)
  - No `app/google-services.json` is present or required; no network calls, ad SDKs, or cloud backends are used.

---

## 2. M6.1–M6.7 Implementation Matrix

| Subdivision | Primary Source Files | Connected Live Behavior | Test Verification | Open / Device Items |
|---|---|---|---|---|
| **M6.1 — The Seventeenth Proof** | `M6EditionsModels.kt`, `SeventeenthProofEngine.kt`, `M6EditionsStudioScreen.kt` (`17TH PROOF` tab), `CallilatheViewModel.kt` | Deterministic 1 untouched original + 16 variations (`4×4`) across 9 `ProofAxisKind` options (`PLACEMENT`, `TYPOGRAPHY`, `CHROMATICA`, `MATERIAL`, `LIGHTING`, `SHADOWS`, `TEXTURE_SCALE`, `CROPPING`, `ORNAMENTATION`); protected layer IDs & properties (`primary_image`, `signature`); per-variant change manifests; cross-axis mixing (`promoteMixedSelection`) promoted to independent editable projects via `ProjectRepository.createProject` + `autosaveProject`; bounded lazy thumbnails. | Verified in `m61_seventeenthProofProtectsPortraitAndSignatureAndSupportsCrossAxisMix` | Physical-device GPU/scroll fluidity on 3000×3000 source docs |
| **M6.2 — Reincarnation** | `ReincarnationDiffEngine.kt`, `M6EditionsModels.kt` | Structured revision diff, semantic role inference (`TITLE`, `GARMENT`, `PORTRAIT`, `GROUND`, `SIGNATURE`, `EMBLEM`, `ACCENT`), `ABSOLUTE` vs `RELATIVE` delta transfer (`image.brightness`, `image.contrast`, `layer.opacity`, `layer.centerY`, `text.fontSizePx`), visible `SKIPPED_MISSING` mapping log when target roles are absent, automatic default exclusion & hard block of `private.maskOps`, `private.healStrokes`, and `private.assetSha256`. | Verified in `m62_reincarnationDiffTransfersRelativeDeltaBlocksPrivateMasksAndSkipsMissingRoles` | Owner visual inspection of complex multi-layer role remapping |
| **M6.3 — Edition Engine & Batch** | `EditionAndBatchEngine.kt`, `M6EditionsCodec.kt`, `M6EditionsRepository.kt`, `M6EditionsStudioScreen.kt` (`EDITIONS` & `BATCH` tabs) | Persistent immutable release records (`editionFamilyId`, sibling provisional/couture forks), 5-format artifact generation reusing `ProductionAutomationEngine`, 3-post Proscenium pinning with privacy propagation, fault-isolated local batch runner (overflow detection, missing-asset handling, cancellation, single-row retry), batch contact sheet bitmap renderer, atomic persistence at `files/m6_editions/m6_state.json`, SHA-256 checksummed portable production package export/restore (rejects tampered checksums). | Verified in `m63_editionFormatsProsceniumBatchIsolationRetryAndPackageRoundTrip` | On-device SAF export/import & memory headroom for large batches |
| **M6.4 — Compositional Inheritance** | `M6CraftEngines.kt` (`CompositionalGuideEngine`), `M6EditionsStudioScreen.kt` (`GUIDES` tab) | Reusable geometric/proportional/inverted-triangle guides derived from Form Vault items or saved compositions; `includeInExport = false` by default; transparent guide overlay renderer. | Verified in `m64_to_m67_guidesFittingCommissionEvidenceAndPrivacyCurtain` | Live canvas snapping ergonomics on handheld screens |
| **M6.5 — The Reversible Fitting** | `M6CraftEngines.kt` (`ReversibleFittingEngine`), `M6EditionsStudioScreen.kt` (`FITTING` tab) | Non-destructive preview sessions for color/layout alternatives, exact original restoration on reject/cancel, acceptance into an independent named branch preserving art-direction notes. | Verified in `m64_to_m67_guidesFittingCommissionEvidenceAndPrivacyCurtain` | Multi-step undo/redo touch feel on device |
| **M6.6 — Photograph to Commission** | `M6CraftEngines.kt` (`PhotographCommissionEngine`), `M6EditionsStudioScreen.kt` (`GUIDES` tab) | Editable assignment cards (subject, lighting, framing, forbidden cliché), transparent framing guide PNG export, manual correspondence anchor drift & `PROTECTED_CLIP` alignment exception evaluation. | Verified in `m64_to_m67_guidesFittingCommissionEvidenceAndPrivacyCurtain` | Camera shoot overlay verification on physical hardware |
| **M6.7 — Archive of Evidence & Privacy Curtain** | `M6CraftEngines.kt` (`EvidenceAndPrivacyEngine`), `M6EditionsStudioScreen.kt` (`EVIDENCE` tab) | Independent `CONCEIVED`, `MADE`, `FINISHED`, `WITNESSED` records requiring non-empty evidence refs; draft witnessing never relabels editions as `FINISHED`; Privacy Curtain presentation filter hiding private editions and redacting contact details/credits. | Verified in `m64_to_m67_guidesFittingCommissionEvidenceAndPrivacyCurtain` | Full end-to-end presentation walkthrough by owner |

Navigation & wiring completed via `CommandTarget.EDITIONS_STUDIO` in `CommandDrawerSheet.kt`, `AppScreen.EDITIONS_STUDIO` in `CallilatheViewModel.kt`, and routing in `MainActivity.kt`.

---

## 3. Verification & Test Results

Command executed: `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`  
Result: **`BUILD SUCCESSFUL in 59s`** (`49 actionable tasks: 6 executed, 43 up-to-date`)  
Totals: **23 test suites, 98 tests, 0 failures, 0 errors, 0 skipped.**

| Test Suite | Tests | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| `com.example.Blend16AndDspTest` | 3 | 0 | 0 | 0 | 8.249 |
| `com.example.BootstrapInfoTest` | 2 | 0 | 0 | 0 | 0.005 |
| `com.example.BuildEnvironmentProviderRobolectricTest` | 1 | 0 | 0 | 0 | 0.064 |
| `com.example.DocumentCodecTest` | 1 | 0 | 0 | 0 | 0.062 |
| `com.example.Edition018AndBatchExportTest` | 2 | 0 | 0 | 0 | 0.924 |
| `com.example.ExampleRobolectricTest` | 1 | 0 | 0 | 0 | 0.063 |
| `com.example.ExampleUnitTest` | 1 | 0 | 0 | 0 | 0.000 |
| `com.example.FPFormPhantomRobolectricTest` | 3 | 0 | 0 | 0 | 2.982 |
| `com.example.LayerGeometryTest` | 3 | 0 | 0 | 0 | 0.014 |
| `com.example.M0PortableRecoveryRobolectricTest` | 1 | 0 | 0 | 0 | 0.236 |
| `com.example.M1ProsceniumRobolectricTest` | 5 | 0 | 0 | 0 | 0.459 |
| `com.example.M2VestiaryRobolectricTest` | 16 | 0 | 0 | 0 | 5.899 |
| `com.example.M3DarkroomSupremeRobolectricTest` | 7 | 0 | 0 | 0 | 5.239 |
| `com.example.M4MaterialFoundryRobolectricTest` | 7 | 0 | 0 | 0 | 1.135 |
| `com.example.M5TypeAtelierRobolectricTest` | 8 | 0 | 0 | 0 | 0.655 |
| `com.example.M6EditionsAcceptanceTest` | 4 | 0 | 0 | 0 | 0.226 |
| `com.example.Migration1To2RobolectricTest` | 1 | 0 | 0 | 0 | 0.214 |
| `com.example.PhaseE01ChromaticCompositionTest` | 10 | 0 | 0 | 0 | 0.980 |
| `com.example.PhaseE02ToE10ExpansionTest` | 10 | 0 | 0 | 0 | 0.933 |
| `com.example.PhaseN3FeaturesTest` | 5 | 0 | 0 | 0 | 0.576 |
| `com.example.PhaseN4PolishAndPersonalizationTest` | 4 | 0 | 0 | 0 | 0.345 |
| `com.example.ProjectRepositoryRobolectricTest` | 1 | 0 | 0 | 0 | 0.071 |
| `com.example.SfntParserTest` | 2 | 0 | 0 | 0 | 0.002 |
| **TOTAL (23 suites)** | **98** | **0** | **0** | **0** | — |

The acceptance commission **"The Proliferation of Vanity"** ran cleanly inside `M6EditionsAcceptanceTest`, exercising: 1+16 proof generation with protected portrait and signature, cross-axis promotion, revision diff with relative delta + private-mask blocking + missing-role skip, 5-format edition artifacts + sibling couture fork, 3-post Proscenium sequence pinning, fault-isolated batch (`SUCCESS`, `OVERFLOW`, `MISSING_ASSET`, `CANCELLED`), single-row retry, contact-sheet bitmap rendering, checksummed package round-trip + tamper rejection, compositional guides, reversible fitting, commission framing guide + protected anchor clip warning, evidence record validation, and Privacy Curtain filtering.

---

## 4. Checksums & Checkpoint Artifacts

- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk` (21 MB)
  - **SHA-256:** `b299fab51d9c705e990d9d1fa998c85fcd813b4a8ee269877fd01d4b2d703988`
  - Recorded in: `docs/checkpoints/M6_FINAL/M6_apk_sha256.txt`
- **Complete M6 Source Archive** (tar.gz verified and removed from `/tmp` after checksumming):
  - **Size:** `976,506` bytes (`954 KB`, 240 entries)
  - **SHA-256:** `2e34a6f34bb6ac1f0f002bfc6e76b3458c0251a4b2dcdeb5e393e4d759c195c4`
  - Recorded in: `docs/checkpoints/M6_FINAL/M6_source_sha256.txt` and `docs/checkpoints/M6_FINAL/M6_source_manifest.txt`
- **Test XML Reports:** `docs/checkpoints/M6_FINAL/test_results/TEST-*.xml` (23 files)

---

## 5. Performance & Memory Notes

- A single uncompressed `3000×3000` ARGB_8888 canvas occupies `~34.3 MiB`.
- `SeventeenthProofEngine` stores compact JSON documents lazily and bounds grid preview rendering rather than allocating 17 simultaneous full-resolution bitmaps in RAM.
- Full-resolution document creation/export occurs only on explicit promotion (`promoteMixedSelection` -> `ProjectRepository`) or export request.
- Contact sheet generation renders directly onto bounded preview dimensions and callers recycle temporary bitmaps.

---

## 6. Retained Open Requirements & Next Audit Gate

These tracks remain explicitly open across milestones (not resolved by JVM/Robolectric tests alone):
1. Remaining Vestiary typography role coverage across secondary dialogs.
2. Photographic RAW/HDR/matting research items carried from M3.
3. External third-party font validation items carried from M5.
4. Physical-device acceptance checks (e.g., Galaxy S23 / A16 5G): touch latency, thermal behavior on 3000×3000 exports, SAF file pickers, haptics, and audio playback.

### Owner Acceptance Checklist (Final Magnum Opus Integration Audit)
- [ ] Open `EDITIONS STUDIO` from Command Drawer and generate a 1+16 proof sheet from an existing project with portrait & signature protected.
- [ ] Cross-mix an X and Y cell and promote to a new editable branch; verify the original project is untouched.
- [ ] Fork a provisional sleeve into a couture sibling and inspect both records side-by-side.
- [ ] Run a mixed batch (healthy row, long overflowing title, missing asset, cancelled row), retry the overflowing row, and verify the healthy row is unaffected.
- [ ] Export and re-import a checksummed production package; confirm tampered checksums are rejected.
- [ ] Enable Privacy Curtain and verify private editions and contact credits are hidden from presentation views.
- [ ] Confirm standalone rebuild from the complete M6 source layout before authorizing any final Magnum Opus release or publish step.
