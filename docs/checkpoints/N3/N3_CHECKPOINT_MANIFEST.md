# CALLILATHE X — Phase N3 Intelligence, Optical P1 & Deep Precision Checkpoint

- **Application ID**: `com.cristofleur.callilathe`
- **Version**: `1.3-n3` (`versionCode = 3`)
- **Debug APK (`docs/checkpoints/N3/callilathe-x-n3-debug.apk`)**: `19 MB`, `SHA-256: 56ee158ecc64178b4617f40a78ff53cc98eb86d82954c3a0db4c95c860e46e49`
- **Source Archive (`docs/checkpoints/N3/callilathe-x-n3-source.tar.gz`)**: `39 MB`
- **Build & Test Result (`./gradlew :app:testDebugUnitTest :app:assembleDebug`)**: **23 tests passed, 0 failed, 0 skipped** across 12 test suites (`PhaseN3FeaturesTest` 5/5 under native Skia `@GraphicsMode(NATIVE)` plus all 18 N1/N2 suites).

## Implemented N3 Scope
- **Pure Offline Heuristic Automatic Dissection & Batch Queue**: `SegmentationMode.OFFLINE_SUBJECT` (`Subject (Heuristic)`), `SegmentationMode.COLOR_KEY` (`Color Key`), and `SegmentationMode.MANUAL` with zero cloud API calls or downloads; structured cancellable batch queue with per-item error isolation and isolated matte export into Asset Storage / Vault.
- **True Source-Resolution 4000% Deep-Zoom Masking**: Normalized `[0..1]` source coordinates (`MaskOp.BrushStroke`, `MaskOp.Polygon`, `MaskOp.Invert`, `MaskOp.AlphaMatte`) with deterministic software alpha compositing in `DissectionEngine`.
- **Darkroom P1 Extensions**: Live 64-bin RGB + Luma histogram (`HistogramData`) with shadow/highlight clipping percentages, interactive 4-channel tone curves (`Master`/`R`/`G`/`B`), `.cube` 3D LUT file import (`parseCubeLut`) + intensity mix, Linear & Radial local gradient masks (`LocalGradientMask`), Clarity, Texture, Dehaze, Noise Reduction, Chromatic Aberration, and Before/RAW split toggle.
- **Seamless Material Tiling & Glyph Coverage Inspection**: Scaled/offset/rotated seamless tiling (`MaterialTileSettings`) across procedural & imported textures, plus `TypographicSorceryEngine.inspectCoverage` reporting `Paint.hasGlyph` missing clusters and synthetic Bold/Italic indicators.
