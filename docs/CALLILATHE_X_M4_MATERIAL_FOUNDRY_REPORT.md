# CALLILATHE X — M4: Material Foundry Completion Report

**Date:** 2026-12-22  
**Baseline Preserved:** `versionCode = 17`, `versionName = "17.0"` (M3 Darkroom Supreme accepted; `docs/checkpoints/M3_FINAL/` manifests, checksums, and 19 XML reports intact)  
**M4 Milestone Build:** `versionCode = 18`, `versionName = "18.0-m4"`  
**Application ID:** `com.cristofleur.callilathe` (`namespace = "com.example"`, unchanged)  
**Room Schema:** v4 (unchanged; zero destructive migrations — Material Foundry libraries and immutable raw swatches stored atomically in `files/materials/`)  
**Signing:** Existing `signingConfigs` (`release` and `debugConfig`) untouched  
**Status:** **STOPPED before M5 — Type Atelier**, pending owner acceptance.

---

## 1. Implementation Matrix (M4.1–M4.7)

| Increment | Capability | Implementation | Status |
|---|---|---|---|
| **M4.1 — Swatch Capture & Rectification** | Photo Picker ingestion (zero storage permissions), immutable raw original archival (`files/materials/originals/<sha256>.orig`), 4-corner perspective homography unwarping, crop inset, physical ruler calibration (`mm / tile`), separable box-filter flat-field uneven-lighting removal, raw vs processed comparison | `MaterialFoundryRepository.kt`, `MaterialFoundryEngine.kt`, `MaterialFoundryTabsA.kt` | Implemented & JVM/Robolectric Verified |
| **M4.2 — Seamless Repeat & Join Healing** | `OFFSET_WRAP`, `MIRROR_XY`, and `HALF_DROP` repeat strategies, raised-cosine border cross-blend join healing, edge softness, live objective seam-energy diagnostics (`raw → healed` L1 RGB delta & % reduction), dual-scale **3×3 Flat**, **Curved Sphere**, and **Live Glyph** proof surfaces | `MaterialFoundryEngine.kt`, `MaterialFoundryScreen.kt`, `MaterialFoundryTabsA.kt` | Implemented & JVM/Robolectric Verified |
| **M4.3 — Multi-Channel Material Recipes & Finishes** | Strict separation of **Texture** (pattern/image pixels), **Finish** (roughness, metallic sheen, anisotropic nap angle, 2D relief depth, detached glint, contour rim, recess occlusion, tarnish), and **MaterialRecipe**. Generates aligned albedo, relief, roughness, wear mask, and lit repeat tile. Editable starter studies: **Noir Plum Silk Velvet**, **Rotting Gold**, and **The Necrotic Pearl** | `MaterialFoundryModels.kt`, `MaterialFoundryEngine.kt`, `MaterialFoundryTabsA.kt` | Implemented & JVM/Robolectric Verified |
| **M4.4 — Localized Wear, Polish & Chipping Masks** | Non-destructive vector wear brush (`POLISH`, `TARNISH`, `CHIP`, `ERASE`) authored directly by dragging on the swatch viewport; undo/clear controls; crisp core erase falloff; standalone grayscale `wear_mask.png` export | `MaterialFoundryEngine.kt`, `MaterialFoundryScreen.kt`, `MaterialFoundryTabsB.kt`, `MaterialFoundryRepository.kt` | Implemented & JVM/Robolectric Verified |
| **M4.5 — Shared Lighting Instrument** | Single `SharedLightRig` (azimuth 0–360°, elevation, intensity, warmth, ambient, cast shadow strength, lock angle for reproducible static export) with explicit channel links (`linkFoil`, `linkFibers`, `linkEmboss`, `linkCastShadow`) synced atomically to document metadata (`ExpansionCodec` key `m4_sharedLight`) | `MaterialFoundryModels.kt`, `ExpansionCodec.kt`, `MaterialFoundryEngine.kt`, `MaterialFoundryTabsB.kt` | Implemented & JVM/Robolectric Verified |
| **M4.6 — Live Typographic & Shape Fills** | Backward-compatible `MaterialFillBinding` (`ExpansionCodec` key `m4_materialBinding`) extending E02 `MaterialFillSpec` across live `TextLayer` and `ShapeLayer`. Supports continuous-across-word vs deterministic per-glyph grain, `FOLLOW_OBJECT` vs `WORLD_LOCKED` canvas space, live text reflow, optional emboss contour edge, and `SharedLightRig` cast shadow. Strictly isolated from Vestiary UI wardrobes | `TypographicSorceryEngine.kt`, `CompositionRenderer.kt`, `ExpansionCodec.kt`, `MaterialFoundryTabsB.kt`, `CallilatheViewModel.kt` | Implemented & JVM/Robolectric Verified |
| **M4.7 — Genealogy, Provenance & Portable Libraries** | Atomic JSON library persistence (`files/materials/foundry_library.json`), recipe CRUD (create, fork variant with `parentRecipeId`/`parentRecipeName`, rename, delete), immutable revision history snapshots & restore, portable `.zip` package export (`recipe.json`, `repeat_tile.png`, `preview.png`, `relief_map.png`, `roughness_map.png`, `wear_mask.png`, `provenance.txt`, and `raw_swatch.orig` when photo-sourced), and round-trip ZIP/JSON import reproducing identical finish pixels | `MaterialFoundryCodec.kt`, `MaterialFoundryRepository.kt`, `MaterialFoundryTabsA.kt`, `CallilatheViewModel.kt` | Implemented & JVM/Robolectric Verified |

---

## 2. Automated Verification & Acceptance Results

- **Gradle Command:** `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`
- **Result:** `BUILD SUCCESSFUL in 1m 4s`
- **Test Totals:** **20 suites, 83/83 tests passed, 0 failures, 0 errors, 0 skipped** (all 76 prior M0–M3 tests + all 7 new M4 suites in `M4MaterialFoundryRobolectricTest.kt`).
- **M4 Suite Coverage:**
  - `m41_swatchCapturePerspectiveRectificationAndLightingFlattening`: Confirmed raw swatch SHA-256 immutability and >50% reduction in uneven left-to-right lamp gradient after 4-corner rectification + flat-field normalization.
  - `m42_seamlessRepeatEliminatesJoinAndRendersAll3ProofSurfaces`: Confirmed `OFFSET_WRAP` + cosine join healing reduces wrap seam energy by >65%; `MIRROR_XY` verified minimal; rendered all 3 proofs (3×3 flat, curved sphere, live glyph).
  - `m43_threeMagnumOpusStudiesExhibitSignaturePhysicalResponses`:
    - **Noir Plum Silk Velvet:** Turning nap angle `0° → 90°` shifts lit appearance cleanly while leaving base albedo delta `0.00`.
    - **Rotting Gold:** Adding a fingertip `POLISH` stroke brightens/alters metal path cleanly.
    - **The Necrotic Pearl:** Sweeping light azimuth `10° → 190°` shifts the grazing contour rim highlight across the obsidian undulation.
  - `m44_wearPolishChipMasksAreNonDestructiveAndExportablePng`: Verified wear mask export produces valid PNG, and `ERASE` restores underlying surface pixels cleanly (`< 1.0` RGB delta after tightening erase core falloff).
  - `m45_sharedLightRigLinksChannelsAndPersistsInDocument`: Verified unlinking foil/emboss changes rendered output and `SharedLightRig` persists cleanly in document metadata (`ExpansionCodec`).
  - `m46_liveTypographicFillsReflowAndKeepBindingOnTextAndShapes`: Verified editing text `"CALLILATHE" → "LILAC"` preserves live material fill, per-glyph/continuous mode, and `WORLD_LOCKED` / `FOLLOW_OBJECT` binding on both Text and Shape layers.
  - `m47_genealogyPortableZipRoundTripAndDeterministicReopen`: Verified fork genealogy, 8-entry ZIP package export, re-import with raw swatch preservation, identical `litTile` pixels upon reopen (`Δ = 0.00`), and full library JSON codec round-trip.

---

## 3. Honest Disclosures & Research-Track Non-Claims

- **2D Map Estimates:** Relief and roughness maps inferred from a single swatch photograph are **2D estimates**, not photogrammetry or measured BRDF capture.
- **Simulated 2D Lighting:** `SharedLightRig` evaluates 2D relief/normal estimates and explicit masks; flat photographs cannot reveal genuinely hidden 3D geometry.
- **Retained Darkroom M3 Research Tracks:** True camera RAW Bayer demosaicing, calibrated wide-gamut output (Display P3 / ProPhoto), HDR gain maps, learned neural denoising, and neural semantic matting remain open research tracks.

---

## 4. Checkpoints & Integrity Hashes

Directory: `docs/checkpoints/M4_FINAL/` (keeping workspace archive well below the 256 MiB AI Studio publish limit; `docs/checkpoints/M3_FINAL/` manifests/checksums/XMLs intact)

- `callilathe-x-m4-debug.apk` (21 MB) — SHA-256: `de4d6303c4a5841b4d51bbb386d6c98b340fafc5f30ad8dddc91e96c8ec0558a` (`sha256sum -c`: **OK**)
- M4 source snapshot (43 MB gzip, excludes `app/build`, `.gradle`, `build`, `.kotlin`, `docs/checkpoints`, keystores, `.env`) — SHA-256: `da30bb1f9e42ad114fe9eaf163452f5902b0b67b4da0a9ee8d4286b6254d183a` *(tarball verified and removed after hashing to avoid duplicating 43 MB inside the publishing workspace; `M4_source_sha256.txt` preserved)*
- `test_results/*.xml` (all 20 JUnit XML reports copied)

*Note on prior checkpoints:* Per snapshot state prior to M4, older checkpoint `.apk` binaries (`M2_FINAL`, `M3_FINAL`, and earlier) were previously removed to keep the compressed source archive under the 256 MiB publishing cap; all manifests, checksums, and JUnit XML reports remain preserved on disk.

---

## 5. Open Requirements Register (Retained)

- **Vestiary typography coverage (open):** Remaining literal font references in secondary sub-tabs/fallbacks (~370 refs from M2 Final Fitting).
- **Darkroom M3 research tracks (open):** True RAW Bayer demosaicing, Display P3/ProPhoto wide gamut, HDR gain maps, neural denoising, neural semantic matting.
- **Physical-device verification checklist (open — cannot be executed in headless build container):**
  - Upgrade-in-place preserving 3,867 imported fonts, projects, palettes, Darkroom sessions, and Vestiary wardrobes.
  - Real camera swatch capture via Photo Picker, perspective corner unwarping, uneven-light removal, and physical ruler calibration.
  - Fingertip wear/polish/chip brush responsiveness directly on the OLED viewport.
  - Real-device GPU/CPU latency on 1024 px material tiles and live text reflow with heavy custom fonts.
  - Visual verification of **Material Foundry** across all 4 inaugural wardrobes confirming zero wardrobe contamination of exported tiles/fills.
  - Previously open M2/M3 physical-device checks (launcher alias switching, `ON_STOP` audio lifecycle, Darkroom OLED portrait evaluation, 12–48 MP memory profiling).

**Next Step:** **STOPPED before M5 — Type Atelier.** Awaiting owner acceptance of M4 Material Foundry.
