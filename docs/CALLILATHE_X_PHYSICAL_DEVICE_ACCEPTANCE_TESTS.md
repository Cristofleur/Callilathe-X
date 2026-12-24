# CALLILATHE X — Physical-Device Acceptance Tests (`2.0-rc1`)

> **Why This Checklist Exists**: Cloud container builds have no Android Emulator or ADB. Automated Robolectric/JVM tests (`47/47 passed`) do **not** validate real GPU shaders, native `PdfDocument` binary writing, real `Matrix.setPolyToPoly` projection rendering, One UI launcher masks, touch ergonomics, or Galaxy S23 / A16 5G RAM budgets.

**Target Devices**:
1. **Samsung Galaxy S23** (flagship GPU/display baseline)
2. **Samsung Galaxy A16 5G** (mid-range RAM/CPU/storage baseline)

---

## 1. Upgrade, Data Integrity & Launcher Identity (Critical Gate)
- [ ] **In-Place Upgrade (A31)**: Install `2.0-rc1` (`versionCode = 9`) directly over the existing installation without uninstalling. Confirm **Font Foundry** still shows all **3,867+ imported fonts** with live typeface previews, favorites, and search responsiveness.
- [ ] **Existing Archive & Palettes (A26–A29, E01)**: Open at least 2 pre-existing projects and custom E01 palettes. Verify layers, blend modes, undo/redo history, and swatch locks are intact.
- [ ] **New Launcher Icon (E05)**: Inspect `CALLILATHE X` on Samsung One UI home screen (squircle, circle, and app drawer). Confirm the crimson/burgundy blackletter "C" monogram sits centered cleanly on `#0B0623` with no clipped strokes or bright border seam.
- [ ] **Offline Airplane Mode (A30)**: Enable Airplane Mode, force-stop and relaunch app. Confirm every screen, studio, and export works without prompts or errors.

## 2. E02–E10 Expansion Checks

### E02 — Material Imbuement
- [ ] Apply a photographic texture fill inside an editable text layer and a custom shape/path. Adjust independent scale, rotation, X/Y offset, repeat/mirror mode, tint, and opacity.
- [ ] Nest a layer using a clipping mask (`clippingParentId`) and verify smooth rendering on both S23 and A16 5G.

### E03 — Surgical Dissection (Edge & Heuristic Quality Check)
- [ ] Test automatic background removal on **5 difficult subjects**: hair, fur, lace, metallic jewelry, and translucent fabric.
- [ ] Paint foreground/background scribble guidance, run edge refinement + color-fringe decontamination, toggle mask-only preview, and refine manually with erase/restore brushes.
- [ ] Confirm the honest offline heuristic limitation notice is clearly visible and the original source image remains completely untouched.

### E04 — The Unbounded Canvas
- [ ] Switch between Fixed, Vertically Expandable, Horizontally Expandable, and Freeform canvas modes. Pan/zoom smoothly while layers extend past initial bounds.
- [ ] Confirm rulers/ticks, guide snapping, artboard export, and carousel slicing produce crisp non-OOM bitmaps on Galaxy A16 5G.

### E06 — Typographic Faculties
- [ ] Load a variable font (e.g., `wght`/`wdth`/`ital`) on API 26+ and scrub variable axes smoothly.
- [ ] Test outline-only text, material fill inside glyphs, save a reusable Typographic Style to Room v4, restart app, and confirm the saved style persists.

### E07 — Experimental Artistic Faculties (`ExperimentalLabScreen` & `SpecimenChamberScreen`)
- [ ] Test Light Architect, Ornamentation Engine, and Surface Finish (foil/bevel/chrome/hard-light blend). Check visual parity against Armed Elegance tokens.
- [ ] Create and switch between Parallel Reality branches and verify undo/layer states isolate cleanly.
- [ ] Save and reload Specimen Chamber moodboard entries after app restart.

### E08 — Identity & Production Automation (`IdentityAutomationScreen`)
- [ ] Create and persist an Identity Kit in Room v4.
- [ ] Run a CSV data merge (with quoted commas per RFC-4180) and verify variable substitution across generated documents.
- [ ] Test multi-format layout adaptation and linked object propagation.

### E09 — Reincarnation Engine (`ReincarnationScreen`)
- [ ] Capture a blueprint from a styled composition, apply selectively to a different document (e.g., ornaments + colors without layout), and confirm the **source document is unmodified** and cloned layers have independent IDs.

### E10 — Professional Workflow Refinements (`WorkflowStudioScreen` & `CommandDrawerSheet`)
- [ ] **Perspective Warp (`Matrix.setPolyToPoly`)**: Enable warp, drag corner ratios, and verify true trapezoidal projection renders cleanly on-device (Robolectric JVM shadow does not emulate projection matrices).
- [ ] **Print-Ready PDF Export (`PdfDocument`)**: Export a composition with `300 DPI`, bleed, crop marks, registration marks, and title slug. Open the saved `.pdf` in a PDF viewer and confirm `%PDF-` file integrity, crisp artwork, and accurate margins/marks (Robolectric JVM SDK 36 lacks native `PdfDocument` writer).
- [ ] Test Adjustment Layers, Boolean Ops (`UNION` / `INTERSECT` / `DIFFERENCE`), Mask Vectorization, Gradient Mesh, Heal/Clone strokes, Optical Inspection (grayscale/mirror), SVG export + re-import round-trip, and searchable Quick Command Drawer.

## 3. Accessibility & Commissions (A32, C01–C05)
- [ ] Confirm all controls across the 5 new studios have comfortable `>= 48.dp` touch targets and TalkBack reads meaningful content descriptions.
- [ ] Smoke-test all 5 Owner Commissions (**C01 Editorial**, **C02 Chromatic Apparition**, **C03 Sonic Artifact 3000×3000**, **C04 Client Document**, **C05 Proliferation ZIP**) end-to-end on both devices.

## 4. Sign-Off Record
| Device | Android Version | Upgrade Preserved 3,867 Fonts? | PDF Export Verified? | E03 Edge QC Noted? | Result / Date |
| --- | --- | --- | --- | --- | --- |
| Samsung Galaxy S23 | _____ | [ ] Yes / [ ] No | [ ] Yes / [ ] No | [ ] Yes / [ ] No | ___________ |
| Samsung Galaxy A16 5G | _____ | [ ] Yes / [ ] No | [ ] Yes / [ ] No | [ ] Yes / [ ] No | ___________ |
