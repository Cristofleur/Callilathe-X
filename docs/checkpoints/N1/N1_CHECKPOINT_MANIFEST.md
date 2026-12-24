# CALLILATHE X — Phase N1 Vertical Slice Checkpoint

- **Application ID**: `com.cristofleur.callilathe`
- **Version**: `1.0` (`versionCode = 1`)
- **Debug APK (`docs/checkpoints/N1/callilathe-x-n1-debug.apk`)**: `18 MB`, `SHA-256: 8ac4aadd941aa56b5da40063c6abf9c422fb6057ad57e3594da6ab1ac33ff619`
- **Build Result**: `compile_applet` PASSED (`BUILD SUCCESSFUL`).
- **Unit & Robolectric Test Result (`:app:testDebugUnitTest`)**: **12 tests passed, 0 failed, 0 skipped** across 8 suites (`BootstrapInfoTest` 2/2, `BuildEnvironmentProviderRobolectricTest` 1/1, `DocumentCodecTest` 1/1, `ExampleRobolectricTest` 1/1, `ExampleUnitTest` 1/1, `LayerGeometryTest` 3/3, `ProjectRepositoryRobolectricTest` 1/1, `SfntParserTest` 2/2).

## Implemented N1 Scope (Strict Vertical Slice)
- **Armed Elegance Identity**: Exact color palette (`noir`, `stage`, `panel`, `line`, `aubergine`, `violet`, `magenta`, `active`, `poison`, `ivory`, `platinum`, `brass`), crisp `3.dp` corners, interim OFL typography (`Bodoni Moda`, `DM Sans`, `DM Mono`), exact feline mark + blade-serif `CALLILATHE` wordmark, and all 29 custom sharp-line vector glyphs (`48.dp` minimum targets).
- **Adaptive Launcher Icon**: Exact Armed Elegance feline adaptive vector layers + 1024px launcher master raster mipmaps (`mdpi`–`xxxhdpi`, square + circular-masked round).
- **Screens**: `Threshold` (enter + resume last composition), `Archive` (search, filter, sort, thumbnails, rename/duplicate/status/delete), `Genesis` (`3000 × 3000` album cover preset, custom `64..6000` dimensions, aspect lock, transparent vs solid ground), `Workstation` (fixed stage + docked bay + Focus mode + tablet/landscape side inspector), and `Font Foundry` (SFNT binary parser + batch `.ttf`/`.otf` import + search/favorites/recent).
- **Editor & Storage**: Room persistence (`CallilatheDatabase`), SHA-256 immutable asset & font files, `ExifInterface` orientation normalization, Photo Picker (`PickVisualMedia`), layer drag/resize/rotate/opacity/reorder/lock/hide/duplicate/delete, independent stationary top/right/bottom/left edge crop, separated pinch/pan/`Hand` viewport navigation, disk-backed Room undo/redo, `SavedStateHandle` + lifecycle autosave recovery, and true full-resolution transparent PNG export via SAF (`CreateDocument`).

## Remaining Gates (Stopped at N1 for Owner Testing)
- Physical installation and device verification on **Samsung Galaxy S23** and **Galaxy A16 5G** (airplane mode, process death recovery, 100+ font stress check, and real PNG export inspection).
- Phase N2–N4 features remain intentionally deferred per milestone plan.
