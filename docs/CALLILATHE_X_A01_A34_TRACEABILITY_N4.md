# CALLILATHE X — Phase N4 Master Traceability Matrix (A01–A34 & C01–C05)

**Application ID**: `com.cristofleur.callilathe`  
**Release Candidate**: `1.0-rc1` (`versionCode = 4`)  
**Checkpoints Preserved**: `docs/checkpoints/N0/`, `N1/`, `N2/`, `N3/`, `N4/`  
**Automated Verification (`./gradlew :app:testDebugUnitTest --rerun-tasks :app:assembleDebug`)**: **27 tests passed, 0 failed, 0 skipped, 0 errors** across 13 suites.

> **Verification Honesty Rule**: Cloud execution cannot deploy via ADB or run interactive tests on physical phones. Entries distinguish strictly between:
> - **ROBOLECTRIC-PASS / JVM-PASS**: Executed and asserted in unit or Robolectric SDK 36 tests (with native Skia `@GraphicsMode(NATIVE)` where noted).
> - **COMPILE-VERIFIED**: Kotlin/Compose implementation compiled cleanly into `callilathe-x-n4-debug.apk`.
> - **PHYSICAL-DEVICE-PENDING**: Requires sideloading `callilathe-x-n4-debug.apk` onto the owner's Samsung Galaxy S23 & Galaxy A16 5G.

## 1. Functional & Architectural Traceability (A01–A34)

| ID | Scope | Native Implementation | Automated Evidence | Physical Device Status |
|---|---|---|---|---|
| **A01** | Canvas presets, `3000×3000` custom size, transparent & solid ground | `GenesisScreen`, `CompositionDocument`, `DocumentCodec` | **JVM-PASS** (`DocumentCodecTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A02** | Photo import with alpha & EXIF + SHA-256 immutable store | `AssetStorage`, `ProjectRepository`, `Import` flow | **ROBOLECTRIC-PASS** (`ProjectRepositoryRobolectricTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A03** | Layer transforms, drag/resize/rotate/skew/flip, ratio lock | `LayerGeometry`, `WorkstationStage`, `WorkstationControlBays` | **JVM-PASS** (`LayerGeometryTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A04** | Image-local normalized `CropInsets` with stationary pixels | `CropInsets`, inverse-matrix crop handles | **JVM-PASS** (`LayerGeometryTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A05** | Pinch/pan/Hand viewport nav up to 4000% isolated from undo | `ViewportState`, `WorkstationStage` | **COMPILE-VERIFIED** | **PHYSICAL-DEVICE-PENDING** |
| **A06** | Stationary stage, 29 glyphs, Focus mode, bounded control bay | `WorkstationScreen`, `ArmedIcons`, `ArmedControls` | **COMPILE-VERIFIED** (`48.dp` ergonomics audited) | **PHYSICAL-DEVICE-PENDING** |
| **A07** | 16 Blend Modes, Opacity, Shapes, Vector clip masks, Effects | `RenderEngine`, `Blend16` pixel pipeline | **ROBOLECTRIC-PASS** (`Blend16AndDspTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A08** | Font Foundry batch import, SFNT parser, search, favs, recent | `SfntParser`, `FontEntity`, `FontFoundryScreen` | **JVM-PASS + ROBOLECTRIC-PASS** (`SfntParserTest`, `Migration1To2RobolectricTest`) | **PHYSICAL-DEVICE-PENDING** (live 3,867-font scroll check on S23/A16 5G) |
| **A09** | Paragraph typography: align, spacing, case, synthetic style banner | `WorkstationTypeBay`, `TypographicSorceryEngine` | **ROBOLECTRIC-PASS** (`PhaseN3FeaturesTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A10–A11** | Typographic Sorcery paths, per-glyph transforms, Unicode cabinet, glyph coverage (`Paint.hasGlyph`) | `TypographicSorceryEngine`, `UnicodeCabinetDialog` | **ROBOLECTRIC-PASS** (`PhaseN3FeaturesTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A12** | Color Lab eyedropper, 7-color extraction, harmonies, custom palettes | `ColorLabEngine`, `WorkstationColorAndChromaticBays` | **ROBOLECTRIC-PASS** (`Blend16AndDspTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A13** | Chromatic Laboratory non-destructive rules & region box | `ColorLabEngine`, `WorkstationColorAndChromaticBays` | **ROBOLECTRIC-PASS** (`Blend16AndDspTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A14** | Chromatic Authority 8-band HSL mixer + 3-way S/M/H tonal inks + recipes | `ColorLabEngine` (`mixPixels16`), `LibraryRepository` | **ROBOLECTRIC-PASS** (`Blend16AndDspTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A15** | 7 curated Armed Elegance palettes + custom ink saving | `SeedPalettes`, `LibraryDao`, `PaletteEntity` | **ROBOLECTRIC-PASS** (`Migration1To2RobolectricTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A16** | Dissection & Material Alchemy + 4000% normalized source-pixel masks | `DissectionEngine`, `WorkstationDarkroomAndDissectionBays` | **ROBOLECTRIC-PASS** (`PhaseN3FeaturesTest` NATIVE Skia) | **PHYSICAL-DEVICE-PENDING** |
| **A17** | Offline heuristic edge/subject dissection & batch queue (zero cloud) | `AutomaticDissectionEngine` (`OFFLINE_SUBJECT`, `COLOR_KEY`, `MANUAL`) | **ROBOLECTRIC-PASS** (`PhaseN3FeaturesTest` NATIVE Skia) | **PHYSICAL-DEVICE-PENDING** |
| **A18** | Optical Lab / Darkroom: curves, `.cube` 3D LUTs, 64-bin histogram, linear/radial masks, P1 sliders | `OpticalLabEngine`, `WorkstationDarkroomAndDissectionBays` | **ROBOLECTRIC-PASS** (`Blend16AndDspTest`, `PhaseN3FeaturesTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A19–A20** | Material Cabinet & Foundry + seamless tiling (`MaterialTileSettings`) | `ProceduralMaterialEngine`, `MaterialScreens` | **ROBOLECTRIC-PASS** (`PhaseN3FeaturesTest` NATIVE Skia) | **PHYSICAL-DEVICE-PENDING** |
| **A21–A23** | Multiplication Engine: multi-page books, 6 color slots, batch ZIP & contact sheets | `BookExportEngine`, `BookScreens`, `CallilatheViewModel` | **ROBOLECTRIC-PASS** (`Edition018AndBatchExportTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A24–A25** | Sovereign Workshop: multi-select, align/distribute, Brand Kits, Effect Stacks, find/replace | `WorkshopTools`, `WorkshopScreen`, `LibraryRepository` | **COMPILE-VERIFIED** | **PHYSICAL-DEVICE-PENDING** |
| **A26–A29** | Integrity Engine: Room WAL, rolling checkpoints, Edition 018 dry-run migration + unknown-field retention | `Edition018Migrator`, `CallilatheDatabase.MIGRATION_1_2`, `PreservationScreen` | **ROBOLECTRIC-PASS** (`Migration1To2RobolectricTest`, `Edition018AndBatchExportTest`, `PhaseN4PolishAndPersonalizationTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A30** | Offline-first airplane-mode autonomy (zero WebView, zero cloud accounts/ads) | Manifest, `build.gradle.kts`, offline domain engines | **COMPILE-VERIFIED** (0 `WebView`, Firebase disabled) | **PHYSICAL-DEVICE-PENDING** |
| **A31** | In-place upgrade continuity protecting 3,867 fonts & user archives | `com.cristofleur.callilathe`, `versionCode 4`, `MIGRATION_1_2` | **ROBOLECTRIC-PASS** (`Migration1To2RobolectricTest`, `PhaseN4PolishAndPersonalizationTest` 3,867-font fixture) | **PHYSICAL-DEVICE-PENDING** (overwrite N1 APK on owner device) |
| **A32** | Accessibility, TalkBack semantics, `48.dp` touch targets, `PersonalizationPreferences` | `WorkstationColorAndChromaticBays`, `ArmedControls`, `PersonalizationScreen` | **ROBOLECTRIC-PASS** (`PhaseN4PolishAndPersonalizationTest`) | **PHYSICAL-DEVICE-PENDING** (TalkBack & orientation check) |
| **A33** | Full-resolution transparent PNG & matte JPG export parity | `RenderEngine`, `ProjectRepository` | **ROBOLECTRIC-PASS** (`Blend16AndDspTest`, `Edition018AndBatchExportTest`) | **PHYSICAL-DEVICE-PENDING** |
| **A34** | Experimental / N3 advanced features (offline heuristics, `.cube` LUTs, deep-zoom masks, glyph audit) | `AutomaticDissectionEngine`, `OpticalLabEngine`, `DissectionEngine`, `TypographicSorceryEngine` | **ROBOLECTRIC-PASS** (`PhaseN3FeaturesTest`) | **PHYSICAL-DEVICE-PENDING** |

## 2. Five Owner Commissions (C01–C05)

| Commission | Workflow Target | Automated Readiness | Device Sign-Off |
|---|---|---|---|
| **C01 — Editorial** | Photo import + typographic layout + blend + PNG export | Engine/Export unit tests passing | **PHYSICAL-DEVICE-PENDING** (Galaxy S23 & A16 5G) |
| **C02 — Chromatic Apparition** | Chromatic rules + 8-band Authority + Darkroom grade | DSP/LUT/Blend unit tests passing | **PHYSICAL-DEVICE-PENDING** (Galaxy S23 & A16 5G) |
| **C03 — Sonic Artifact (3000×3000)** | 3000px square canvas + procedural material + sorcery type | Geometry/Codec/Tile unit tests passing | **PHYSICAL-DEVICE-PENDING** (Galaxy S23 & A16 5G) |
| **C04 — Client Document** | Brand Kit + Effect Stack + Edition 018 JSON preservation | Migration & Book codec tests passing | **PHYSICAL-DEVICE-PENDING** (Galaxy S23 & A16 5G) |
| **C05 — Proliferation (6+ Variants + ZIP)** | Multi-page book + 6 color slots + ZIP archive export | `Edition018AndBatchExportTest` passing | **PHYSICAL-DEVICE-PENDING** (Galaxy S23 & A16 5G) |
