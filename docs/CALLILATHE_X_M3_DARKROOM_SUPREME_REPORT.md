# CALLILATHE X — M3: DARKROOM SUPREME Completion Report

**Date:** 2026-12-21  
**Baseline Preserved:** `versionCode = 15`, `versionName = "15.0-m2-final"` (`docs/checkpoints/M2_FINAL/` untouched)  
**M3 Milestone Build:** `versionCode = 16`, `versionName = "16.0-m3"`  
**Application ID:** `com.cristofleur.callilathe` (`namespace = "com.example"`, unchanged)  
**Room Schema:** v4 (unchanged; zero destructive migrations — Darkroom sessions stored atomically in `files/darkroom/`)  
**Signing:** Existing `signingConfigs` (`release` and `debugConfig`) untouched  
**Status:** **STOPPED before M4 — Material Foundry**, pending owner acceptance.

---

## 1. Implementation Matrix (M3.1–M3.7)

| Increment | Capability | Implementation | Status |
|---|---|---|---|
| **M3.1 — The Negative** | Immutable original ingestion (Photo Picker, SHA-256 original file storage), EXIF extraction (`androidx.exifinterface`), ratings (0–5), flags (`NONE`/`PICK`/`REJECT`), reference selection, pinned comparison view, non-destructive revision history, explicit RAW vs embedded-preview vs unsupported-research status | `DarkroomSessionRepository.kt`, `DarkroomSupremeModels.kt`, `DarkroomSupremeTabsA.kt` | Implemented & JVM/Robolectric Verified |
| **M3.2 — The Anatomy of Light** | Exposure (with exact numeric entry), RGB Temperature/Tint + neutral-point WB sampler (explicitly labeled non-RAW SDR shift), highlights/shadows/whites/blacks, parametric tonal bands, Fritsch–Carlson monotonic cubic spline curves (no ringing/overshoot), 64-bin RGB/luma histogram, clipping overlay (preview-only), 3-way lift/gamma/gain color grading, Vestiary invariance | `DarkroomEngine.kt`, `DarkroomSupremeEngine.kt`, `DarkroomSupremeTabsA.kt` | Implemented & JVM/Robolectric Verified |
| **M3.3 — Chromatic Sovereignty** | Sampled H/S/L color ranges with soft falloff, specular preservation, affected-pixel overlay (preview-only), protected sample pins with drift report, composable masks (`BRUSH`, `POLYGON`, `GRADIENT`, `HUE_RANGE`, `LUMINANCE_RANGE`) with `UNION`/`SUBTRACT`/`INTERSECT`/`INVERT` | `DarkroomSupremeEngine.kt`, `DarkroomSupremeTabsA.kt` | Implemented & JVM/Robolectric Verified |
| **M3.4 — Dissection Supreme** | Extends `AutomaticDissectionEngine` & `DissectionEngine` with FG/BG scribble guidance, edge shift/smoothness/feather/decontamination, partial alpha preservation, separate editable shadow layer, uncertain-edge band visualization, 8 background proofs (`Checker`, `Ivory`, `Black`, `Poison Gold`, `Neutral 50%`, `Custom`, `Mask Matte`, `Uncertain Band`), retryable/cancellable bulk queue with item-level errors, honest heuristic disclosure | `DissectionSupremeEngine.kt`, `DarkroomSupremeTabsA.kt` | Implemented & JVM/Robolectric Verified |
| **M3.5 — The Anatomist** | Non-destructive dodge & burn (shadows/midtones/highlights targeting), explicit-source clone & heal (clean no-op if source point unset), independent luminance vs chromatic NR separation, broad vs fine detail, thresholded texture-aware sharpening, horizon leveling & perspective keystone + optional auto-crop, zero auto-beauty smoothing | `DarkroomSupremeEngine.kt`, `DarkroomSupremeTabsB.kt` | Implemented & JVM/Robolectric Verified |
| **M3.6 — Atmospheric Optics** | Reorderable non-destructive effect stack (`LUT`, `SPLIT_TONE`, `GRAIN`, `HALATION`, `DIFFUSION`, `VIGNETTE`, `DIRECTED_LIGHT`, `INCISION_OF_LIGHT`, `CHROMATIC_ABERRATION`, `LIGHT_LEAK`), bounded/validated 3D `.cube` LUT import (4 MB / 65³ cap, trilinear interpolation), portable finish preset JSON save/duplicate/import, Skeptical Mirror preview-only inspection bar strictly excluded from export | `DarkroomSupremeCodec.kt`, `DarkroomSupremeEngine.kt`, `DarkroomSupremeScreen.kt`, `DarkroomSupremeTabsB.kt` | Implemented & JVM/Robolectric Verified |
| **M3.7 — The Contact Chamber** | Selective sync (`crop`, `localMasks`, `retouching`, `subjectCorrections` **FALSE by default**), batch export ZIP with per-item format/quality/size settings, offline contact sheet PNG (`ContactSheetRenderer`), historical revision restore | `DarkroomSupremeEngine.kt`, `ContactSheetRenderer.kt`, `DarkroomSessionRepository.kt`, `DarkroomSupremeTabsB.kt` | Implemented & JVM/Robolectric Verified |

---

## 2. Automated Verification & Acceptance Results

- **Gradle Command:** `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`
- **Result:** `BUILD SUCCESSFUL`
- **Test Totals:** **19 suites, 76/76 tests passed, 0 failures, 0 errors, 0 skipped** (all 69 prior M0–M2 tests + all 7 new M3 suites in `M3DarkroomSupremeRobolectricTest.kt`).
- **Scarlet Dissection Commission (Automated Fixture):**
  - Synthesized 240×240 portrait fixture containing red mouth, red glove, red anthurium, white eye specular highlight, textured skin patch, and green shadow reflection.
  - Glove isolated via composable polygon mask + red H/S/L range + protected mouth/flower/eye pins and shifted toward **plum** (`ΔRGB > 45`, increased blue channel).
  - Mouth, flower, and eye highlight stayed within `< 2.0` RGB delta; skin luminance variance stayed within `< 2.0` of source; green shadow reflection cast reduced by `> 60%`; glove edit verified independently reversible.
  - Approved atmospheric grade synced to **9 additional portraits** (10 total) with `crop`/`localMasks`/`retouching`/`subjectCorrections` excluded by default; all 10 exported into a single ZIP + `contact_sheet.png` (11 entries).
- **Edge Fixtures (Automated):** Dark subject ring with jewelry hole, cast floor shadow, fine hair strands, and ivory floor verified with FG/BG scribbles, shadow extraction, all 8 background proofs, partial-failure retry recovery, and clean coroutine cancellation.
- **Inspection & Vestiary Isolation:** Verified Skeptical Mirror (`mirrored`, `grayscale`, `thumbnail`, `clipping`, `sweepHardSideLight`) alters **preview only** and never contaminates `renderForExport`; `DarkroomSupremeEngine` holds zero references to Vestiary wardrobe state.
- **Crash-Safety Hardening Found & Fixed During Testing:** Wrapped `BitmapFactory.decodeByteArray` bounds probing in `runCatching` inside `DarkroomSessionRepository.ingestOriginalBytes` so truncated/unsupported TIFF/RAW headers report `RAW_UNSUPPORTED_RESEARCH` cleanly instead of throwing.

### Measured Performance (JVM/Robolectric Host)
- `tiled_1200x1200`: **1044 ms**, estimated peak buffer **18 MB**, **9 tiles** (512 px tile, 16 px overlap).
- `batch_export_10_portraits` (JPEG 512 px long edge + contact sheet PNG): **824 ms**, ZIP size **147,214 bytes**.
- *Note:* Real mobile CPU/GPU timings, peak native heap, thermal throttling, and touch responsiveness require physical-device verification (see Section 5).

---

## 3. Independent Research Tracks (Explicit Non-Claims)

| Track | Current Status in M3 | Honest Scope / Limitation |
|---|---|---|
| True camera RAW Bayer demosaicing | **Research track** | `.dng`/`.cr2`/`.cr3`/`.nef`/`.arw` files are flagged `RAW_EMBEDDED_PREVIEW_ONLY` or `RAW_UNSUPPORTED_RESEARCH`. No verified offline LibRaw/demosaicing native engine is bundled. |
| Calibrated wide-gamut output (Display P3 / ProPhoto) | **Research track** | Pipeline operates in standard 8-bit ARGB SDR (`sRGB`). |
| HDR gain maps | **Research track** | SDR output throughout; no Ultra HDR / ISO 21496-1 gain map encoder bundled. |
| Learned neural denoising | **Research track** | Pure Kotlin spatial luminance/chromatic NR separation; not a learned denoiser. |
| Neural semantic matting | **Research track** | Pure offline heuristic border-prior + color-key + fast guided filter matting (`OFFLINE_SUBJECT` / `COLOR_KEY`). Fine hair, lace, glass, and low-contrast edges may require FG/BG scribbles or manual brush refinement. |

CALLILATHE X M3 makes **no claim** of photographic parity with established desktop commercial RAW processors.

---

## 4. Checkpoints & Integrity Hashes

Directory: `docs/checkpoints/M3_FINAL/` (with prior `docs/checkpoints/M2_FINAL/` preserved intact)

- `callilathe-x-m3-debug.apk` (21 MB) — SHA-256: `2ef1ef867a0d6e989a48a1a30daca4d33faf57280f258a6cda6a1cfae3b4f070` (`sha256sum -c`: **OK**)
- `callilathe-x-m3-source.tar.gz` (43 MB, excludes checkpoints/build/gradle/keystores/`.env`) — SHA-256: `57736ddd0a14e868273b71641ad25b2946a295d34d93c1bf9a9db7259b6f2117` (`tar -tzf` & `sha256sum -c`: **OK**)
- `test_results/*.xml` (all 19 JUnit XML reports copied)

---

## 5. Open Requirements Register (Retained from M2 + Physical Device)

- **Vestiary typography coverage (open):** Remaining literal font references in secondary sub-tabs/fallback sites (~370 refs documented in `CALLILATHE_X_M2_FINAL_FITTING_REPORT.md`) remain explicitly open.
- **Physical-device verification checklist (open — cannot be executed in headless build container):**
  - Upgrade-in-place from `15.0-m2-final` APK preserving all 3,867 imported fonts, projects, palettes, and Vestiary wardrobes.
  - Real camera JPEG/PNG/DNG Photo Picker ingestion & EXIF rotation validation.
  - Pinch-to-zoom/pan viewport feel, WB neutral-point tap accuracy, and curve drag ergonomics.
  - Actual Android device memory/latency profiling on 12 MP–48 MP originals.
  - Real portrait creative commission evaluation on physical OLED display (owner preference).
  - Launcher alias switching, custom audio playback/stop on `ON_STOP`, and ChamberOverride visual check.
  - Visual verification of **Darkroom Supreme** across all 4 inaugural wardrobes confirming zero wardrobe contamination of exported photos.

**Next Step:** **STOPPED before M4 — Material Foundry.** Awaiting owner acceptance of M3 Darkroom Supreme.
