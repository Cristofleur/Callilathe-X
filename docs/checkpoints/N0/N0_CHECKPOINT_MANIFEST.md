# CALLILATHE X — Phase N0 Checkpoint Manifest

- **Application ID**: `com.cristofleur.callilathe`
- **Namespace**: `com.example` (template directory structure preserved)
- **Version**: `1.0` (`versionCode = 1`)
- **SDK Profile**: `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`
- **Launcher Identity**: Exact Armed Elegance adaptive feline vector layers (`ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`) + 1024px launcher master raster mipmaps (`mdpi`–`xxxhdpi`, round + square)

## Preserved N0 Artifacts (`docs/checkpoints/N0/`)
1. `callilathe-x-n0-source.tar.gz` — Snapshot of the exact Phase N0 Gradle/Kotlin/Compose source tree prior to Phase N1 construction.
2. `callilathe-x-n0-debug.apk` — Compiled N0 debug APK (`SHA-256: 79d38d5e72f398d952bc22957affe1ccdaca94bc4ac35dd8d484e60f7abafa27`).
3. `N0_build_log.txt` — `:app:assembleDebug` Gradle build log (`BUILD SUCCESSFUL`).
4. `N0_test_run.log` & `test_results/*.xml` — Full `:app:testDebugUnitTest` run (`5 tests, 0 failures, 0 errors`: `BootstrapInfoTest` 2/2, `BuildEnvironmentProviderRobolectricTest` 1/1, `ExampleRobolectricTest` 1/1, `ExampleUnitTest` 1/1).

## Owner APK Download & Private Installation Access (Requirement 7)
- **Confirmed Accessible**:
  1. **Workspace ZIP Export / GitHub Sync**: Exporting the project ZIP from AI Studio includes `docs/checkpoints/N0/callilathe-x-n0-debug.apk`, `callilathe-x-n0-source.tar.gz`, logs, and all native source code; syncing to GitHub provides the full Gradle project to build independently via `./gradlew assembleDebug` or GitHub Actions.
  2. **AI Studio APK/AAB Export**: AI Studio's Settings / Build menu supports generating downloadable APKs/AABs from the current project state, alongside the browser Streaming Android Emulator preview.
- **Confirmed Limitations**:
  - This cloud container has no `adb` or physical USB access to Galaxy S23 or Galaxy A16 5G; sideloading or private Play track testing must be initiated by the owner from the exported APK/AAB.
  - N0 checks verify build, resource resolution, and `BuildEnvironmentProvider` unit/Robolectric behavior only — offline runtime, accessibility, persistence, and PNG export remain **UNVERIFIED** until Phase N1 builds and physical device tests run.
