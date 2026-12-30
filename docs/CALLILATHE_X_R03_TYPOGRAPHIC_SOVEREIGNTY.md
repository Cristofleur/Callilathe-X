# R03 — Typographic Sovereignty

Predecessor: R02 (unbroken canvas). Source-only until native CI and device checks.
- Replace 24–420 px UI and 8–800 px collective-transform limits with 0.5–32,768 document-pixel range, logarithmic slider, exact decimal entry and canvas-height presets.
- Free-width mode retains explicit line breaks; wrapping is a separate choice. Numeric width in Transform switches to wrapped mode.
- Double/halve and corner resize scale typography and geometry proportionally; fit/fill scale actual type, not merely its box.
- Reflow selection geometry through existing renderer layout on type edits and font switches. Existing saved autoWidth flag retained. No schema, app ID, key or font library change.
- Correct R02 preview-height test for float rounding (0.01 px tolerance).
- Verify native render/export, undo, imported fonts and huge lettering on Galaxy A16. The guard is intentional: no promise of unlimited Android glyph rasterization or arbitrary text length. Font-dependent overhang and artistic path bounds still need visual checks. CI uses disposable debug signing; never uninstall a live Play install to test it.
