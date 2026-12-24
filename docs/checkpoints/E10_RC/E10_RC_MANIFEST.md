# CALLILATHE X — E10_RC Checkpoint Manifest (`2.0-rc1`)

- **Owner**: Cristofleur
- **Identity**: Armed Elegance
- **Application ID**: `com.cristofleur.callilathe` (permanent; unchanged)
- **Namespace**: `com.example` (unchanged)
- **Version**: `versionCode = 9`, `versionName = "2.0-rc1"`
- **Room Database Version**: `4` (non-destructive migration chain `v1 → v2 → v3 → v4`)
- **Signing Configuration**: Preserved intact (`debugConfig` / `release` unchanged)
- **Checkpoint Date**: 2026-12-18

## Artifacts in This Checkpoint

| Artifact | Size | SHA-256 |
| --- | --- | --- |
| `callilathe-x-2.0-rc1-debug.apk` | 19 MB | `6be29ea56d7693990d982b5d6fcc75eb39855787364dabfe18b8952ba94bec90` |
| `callilathe-x-2.0-rc1-source.tar.gz` | 216 MB | `8c0a408a3fbff13c01d2f705740b14a3a8afc930953c598e5dd516422c3585c4` |
| `E10_RC_apk_sha256.txt` | 121 B | Checksum record for `callilathe-x-2.0-rc1-debug.apk` |
| `test_results/*.xml` | 15 XML files | JUnit/Robolectric reports from `:app:testDebugUnitTest` |

## Automated Verification Summary

Command: `./gradlew :app:testDebugUnitTest :app:assembleDebug`  
Result: **BUILD SUCCESSFUL** — **15 test suites, 47 tests passed, 0 failures, 0 errors, 0 skipped**.

### Per-Suite Test Counts
- `Blend16AndDspTest`: 3/3 passed
- `BootstrapInfoTest`: 2/2 passed
- `BuildEnvironmentProviderRobolectricTest`: 1/1 passed
- `DocumentCodecTest`: 1/1 passed
- `Edition018AndBatchExportTest`: 2/2 passed
- `ExampleRobolectricTest`: 1/1 passed
- `ExampleUnitTest`: 1/1 passed
- `LayerGeometryTest`: 3/3 passed
- `Migration1To2RobolectricTest`: 1/1 passed
- `PhaseE01ChromaticCompositionTest`: 10/10 passed
- `PhaseE02ToE10ExpansionTest`: 10/10 passed (includes Room v3→v4 migration preserving 3,867 fonts + all 6 expansion tables + E02–E10 engine checks; note: native `PdfDocument` binary writer is unavailable under Robolectric JVM SDK 36, so PDF point/bleed metrics are verified on JVM and binary PDF output is tracked as pending physical-device verification)
- `PhaseN3FeaturesTest`: 5/5 passed
- `PhaseN4PolishAndPersonalizationTest`: 4/4 passed
- `ProjectRepositoryRobolectricTest`: 1/1 passed
- `SfntParserTest`: 2/2 passed

## Prior Checkpoints Preserved
All earlier checkpoints remain intact under `docs/checkpoints/`: `N0/`, `N1/`, `N2/`, `N3/`, `N4/`, and `E01/`.

## Verification Boundary Notice
No Android Emulator or ADB runtime is available in this cloud build container. Compilation and Robolectric/JVM tests do **not** verify live GPU rendering, physical touch responsiveness, real-device `PdfDocument` binary generation, `Matrix.setPolyToPoly` visual output, launcher icon framing on OEM home screens, or sustained memory pressure with 3,867 fonts on physical hardware. See `docs/CALLILATHE_X_PHYSICAL_DEVICE_ACCEPTANCE_TESTS.md`.
