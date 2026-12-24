# CALLILATHE X — FORM & PHANTOM Report (`21.0-fp`)

**Status**: Complete & Verified (`versionCode = 21`, `versionName = "21.0-fp"`, stopped before M6 — Editions & Reincarnation)
**Application ID**: `com.cristofleur.callilathe` (`namespace = "com.example"`, unchanged)
**Signing / Schema**: Existing `signingConfigs` untouched; Room schema v4 untouched (FP data persisted in `extraFieldsJson` keys `fp01_geometry` / `fp02_shadows` and atomic JSON files under `files/form_phantom/`).

## Build & Automated Test Verification
- Command: `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`
- Result: **BUILD SUCCESSFUL**
- Test suites: **22 suites, 94 tests, 0 failures, 0 errors, 0 skipped**
- APK SHA-256 (`app/build/outputs/apk/debug/app-debug.apk`): `f7341f3349dddf9890c6c7f7ff860134c4bae74ba52851ee27428a46a4085514`
- Source Archive SHA-256 (`callilathe_x_fp_source.tar.gz`, 872 KB, computed via `/tmp` and removed to stay well under the 256 MiB workspace archive limit): `42c4bce352acf8a9c3da706ff67fd8cb569b9387af455cfab7b427672b57fdd0`
- Checkpoint records: `docs/checkpoints/FP_FINAL/` (`FP_apk_sha256.txt`, `FP_source_sha256.txt`, `test_results/*.xml`)

## FP01 — Geometry Foundry
- **104 distinct configurable vector presets** (`GeometryFoundryEngine.PRESETS`): 13 per category across Geometric, Architectural, Ornamental, Symbolic, Botanical, Celestial, Abstract, and Armed Elegance.
- Parametric controls: sides, star inner ratio, corner radius, chamfer, skew X/Y, perspective X/Y, warp modes (`NONE`, `ARC`, `WAVE`, `BULGE`, `PINCH`, `FLAG`), contour offsets, stroke dash/gap/cap/join.
- Reversible parametric-to-vector conversion (`convertToEditableVector` / `revertToParametric`) retaining `originalPresetId` and editable Bézier `GlyphContour`s with `EVEN_ODD` hollow hole support.
- Reversible Boolean operations (`UNION`, `SUBTRACT`, `INTERSECT`), safe SVG import rejecting `<script>`/`javascript:`/unsafe content, and M4 Material Foundry live fill binding (`applyMaterialRecipeToSelectedShape`).
- Persistent searchable **Form Vault** (`FormVaultRepository`, atomic JSON at `files/form_phantom/form_vault.json`, pre-seeded with Armed Dagger Star and Necrotic Pearl Ring).

## FP02 — Phantom Shadow Atelier
- Pure-Kotlin alpha-aware rasterizer (`PhantomShadowEngine`) supporting all 6 shadow types: `DROP`, `DIRECTIONAL_CAST`, `CONTACT`, `INNER`, `AMBIENT`, and `PROJECTED`.
- Strictly derived from actual visible alpha channels (fractional edges + interior holes) — never rectangular PNG bounding boxes.
- Integrated into `CompositionRenderer` for **`ImageLayer`**, **`ShapeLayer`**, and **`TextLayer`**: outer shadows draw freely beyond layer bounds without clipping; `INNER` shadows clip strictly inside actual visible alpha.
- Fixed during verification: `DROP` and `AMBIENT` now strictly honor exact `offsetX`/`offsetY` without applying an implicit `projectionLength` offset.
- Unrestricted 360° direction drag handle, independent numerical sliders, M4 `SharedLightRig` linkage toggle, multiple independent shadows per object, and **Detach to Layer** rendering an independent editable `ImageLayer`.
- **Feline silhouette test** (`fp02_felineTransparentPngDirectionalCastAndContactShadowsHaveZeroRectangularFrame`): verified 160×160 transparent feline PNG with fur/whisker fractional alpha edges and interior curled-tail circular hole — confirmed expanded unclipped cast bounds, transparent outer corners (`alpha == 0`), transparent interior hole in crisp `DROP` shadow, independent 180° direction shift, `SharedLightRig` linkage, and lossless codec round-trip.

## FP03 — Universal Color Lab & Picker Audit
- Shared `UniversalColorLabHost` injected at the app root via `CompositionLocalProvider(LocalUniversalColorLab)` in `MainActivity.kt`.
- Non-mutating `sampleBitmapColor(bitmap, normX, normY, mode)` supporting `1×1`, `3×3`, `5×5`, and `9×9` region averaging, deep 9×9 nearest-neighbor loupe, source switching (`COMPOSITION`, `SELECTED_LAYER`, `REFERENCE_IMAGE`, `VESTIARY_REFERENCE`), recent-color deduplication & atomic persistence, and one-tap Save to Personal Palette.
- Audited all color-picker call sites across the entire app (12 call sites across 7 files — all route through `UniversalEyedropperLoupeDialog` / `LocalUniversalColorLab`):

| Screen / File | Component | Lines |
| --- | --- | --- |
| `ui/components/ArmedControls.kt` | `ArmedColorPickerDialog` (core host) | 377 |
| `ui/screens/vestiary/VestiaryColorLoupe.kt` | `VestiaryColorLoupeDialog` (delegates to `UniversalEyedropperLoupeDialog`) | 68 |
| `ui/screens/vestiary/VestiaryConstitutionTab.kt` | `VestiaryColorLoupeDialog` | 259 |
| `ui/screens/MaterialFoundryScreen.kt` | `ArmedColorPickerDialog` | 428 |
| `ui/screens/formphantom/FormPhantomScreen.kt` | `ArmedColorPickerDialog` (fill, stroke, shadow) | 171, 184, 201 |
| `ui/components/WorkstationDarkroomAndDissectionBays.kt` | `ArmedColorPickerDialog` | 325, 473 |
| `ui/components/WorkstationColorAndChromaticBays.kt` | `ArmedColorPickerDialog` | 483, 683 |
| `ui/components/WorkstationControlBays.kt` | `ArmedColorPickerDialog` | 499, 951 |
| `ui/components/WorkstationTypeBay.kt` | `ArmedColorPickerDialog` | 390, 404 |

## Honest Limitations & Physical-Device Checklist
- Automated tests run under JVM/Robolectric SDK 33; visual Skia rendering, touch latency, full-resolution export memory pressure on large canvases, and live preview ergonomics still require physical Android device verification.
- On-canvas preview inside `FormPhantomScreen` renders at capped display resolution (`<= 540px` long edge) for responsive interactive slider editing; full-res export uses `CompositionRenderer.renderFullResBitmap` with `UnboundedCanvasEngine.computeSafeRenderScale`.
- Stopped before **M6 — Editions & Reincarnation** pending owner review.
