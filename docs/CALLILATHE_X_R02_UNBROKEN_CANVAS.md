# R02 — The Unbroken Canvas (source candidate)

Based on R01, independently checkpointed. The native R01 build assembled under Java 17 but fourteen existing Robolectric suites could not start because Android 36 requires Java 21; the corrected R01 CI run is pending.

- The workstation dock is bounded by window-local available height, leaving more stage space on small screens; wide landscape uses a proportionally sized side inspector.
- Workstation help is permanently visible outside the horizontally scrolling action strip. The viewport controls scroll on narrow screens rather than getting squeezed.
- Form & Phantom and Darkroom Supreme previews scale with available height; artwork remains outside independently scrolling control panes. Form selection metadata is outside the preview so it cannot cover artwork.
- Form & Phantom and Editions reset control-scroll position on tab change, including deep links. Long Form mode labels can wrap to two lines.
- Four pure layout-policy tests added; existing overlap tests retained.

## Verification gate
Run the Java 21 R01/R02 validation workflow and review every test outcome. Test 320–360 dp narrow portrait, 480 dp short portrait, landscape, split screen, enlarged text, keyboard, tab switching, scrolling controls without moving artwork, focus mode and preview badges. No renderer, database, signing, user assets or application ID changes. No claim of complete app-wide visual repair or physical-device acceptance until observed.
