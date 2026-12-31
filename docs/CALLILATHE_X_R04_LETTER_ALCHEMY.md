# R04.1 — LETTER ALCHEMY
## The Anatomy of Letters

Base: R03 SOVEREIGN HAND (64cd931cd9d3d4faa69372e99a17adc4f4ffd261).

Type Atelier now opens into an approachable lettering study. Existing Genesis, Scriptorium, Components, Optical, Morph, Illuminate and Forge tabs survive unchanged. No existing project, font, material or document schema is migrated.

### Use
1. Open Font Foundry → Type Atelier (or open Type Atelier directly).
2. Start with NOIR, or type lettering and tap Set lettering. Setting new lettering replaces the current draft as one undoable operation.
3. Choose the house display face or any already-imported font. Search by family/style.
4. Select any individual occurrence. Width, height, rotation, skew, horizontal shift, baseline shift, mirror, reset, duplication and removal are independent. Drag the selected occurrence on the preview. Undo/redo works at gesture granularity and branches correctly after undo.
5. Open/create a Workstation composition first; return to Type Atelier, then Send artwork to Workstation. It adds a new transparent image layer, scaled proportionally inside the destination document. The source lettering draft remains editable.

### Boundaries
- One local draft is automatically persisted (including font reference and transforms); undo history is session-local. No existing preference or database keys are reused.
- Up to 48 occurrences; glyph contours are read from the Android typeface. Complex connected scripts and color glyphs/emoji aren't guaranteed; empty outlines cannot be sent.
- The workstation receives transparent raster artwork (maximum 2048 px), not an editable vector layer or installable font. Editable contours, multi-study management and font engineering belong to subsequent milestones.
- R04 does not change application ID, namespace, version, signing, fonts, projects or materials.
- Verify on Galaxy A16: choose an imported display font, edit repeated letters independently, drag and undo, leave/reopen/relaunch, transfer into a composition with pre-existing layers, check aspect ratio/transparency and workstation undo. Existing font studies must still open.
- CI is disposable debug signing and is NOT a valid in-place Play update. Keep the live installation; no uninstall. The AI Studio/Play project must retain its own signing and version; increment beyond the actual live version only when preparing a release.
