# CALLILATHE X — Migration, Recovery & In-Place Upgrade Guide (`2.0-rc1`)

- **Owner**: Cristofleur
- **Permanent Application ID**: `com.cristofleur.callilathe`
- **Upgrade Version**: `versionCode = 9`, `versionName = "2.0-rc1"` (supersedes `versionCode = 8` / `1.1-e01` and earlier `N0`–`N4` builds)
- **Signing Identity**: Preserved identically (`debugConfig` for local APK sideloading; `release` for Google Play upload signing).

## 1. Non-Destructive Room Database Migration Chain (`v1 → v4`)

`CallilatheDatabase` **never** calls `fallbackToDestructiveMigration()`. Every upgrade preserves all existing records:

- **`MIGRATION_1_2` (N1 → N2/N4)**: Adds library, chromatic recipe, optical LUT, material, book, and preservation structures without altering `projects`, `assets`, `fonts`, or `undo_entries`.
- **`MIGRATION_2_3` (N4 → E01)**: Uses additive `ALTER TABLE palettes ADD COLUMN ...` statements for collections, tags, sort order, locked swatch indices, and gradient specs.
- **`MIGRATION_3_4` (E01 → E10_RC / `2.0-rc1`)**: Strictly additive `CREATE TABLE IF NOT EXISTS` for 6 new tables:
  1. `typographic_styles` (E06 reusable variable-font / outline / material text styles)
  2. `identity_kits` (E08 brand & identity kits)
  3. `reincarnations` (E09 reusable composition blueprints)
  4. `custom_brushes` (E10 custom brush definitions)
  5. `specimen_items` (E07 Specimen Chamber moodboard entries)
  6. `history_branches` (E07 Parallel Realities branching snapshots)

All existing rows in `projects`, `assets`, `fonts` (including all **3,867+ imported fonts**), `palettes`, and `undo_entries` are untouched. New layer/document expansion properties (E02 material imbuement, E04 unbounded canvas, E07 lighting/ornament/finish, E10 adjustments/perspective/mesh/heal strokes) serialize losslessly inside `extraFieldsJson`, preserving backward compatibility with Edition 018 and N1–E01 documents.

## 2. In-Place Upgrade Instructions (Do NOT Uninstall)

1. **Never uninstall** the currently installed `CALLILATHE X` app on your device and **never tap Clear Data / Clear Storage**. Uninstalling would wipe the private app database containing the 3,867 imported fonts and project files.
2. Confirm the APK checksum before installing:
   - File: `docs/checkpoints/E10_RC/callilathe-x-2.0-rc1-debug.apk`
   - Expected SHA-256: `6be29ea56d7693990d982b5d6fcc75eb39855787364dabfe18b8952ba94bec90`
3. **Debug APK sideload (same `debug.keystore` signature)**: Tap the downloaded `callilathe-x-2.0-rc1-debug.apk` on your Samsung Galaxy S23 or A16 5G and choose **Update**. Android will perform an in-place upgrade over any prior build signed with the same debug certificate.
4. **If your installed build came from your personal Google Play library**: Wait to publish the release AAB via AI Studio's Publish flow (which uses the `release` upload keystore) rather than sideloading a debug-signed APK over a Play-signed install — Android strictly rejects signature mismatches without data loss.
5. On first launch after upgrading:
   - Room automatically runs `MIGRATION_3_4` (or chains from an older installed version).
   - Open **Font Foundry** to confirm all 3,867+ fonts and previews remain intact.
   - Open **Archive** to confirm prior projects, layers, and palettes open normally.

## 3. Checkpoint Recovery Inventory

| Checkpoint | Path | Notes |
| --- | --- | --- |
| `N0`–`N4` | `docs/checkpoints/N0/` … `N4/` | Original baseline & Edition 018 parity milestones preserved intact |
| `E01` | `docs/checkpoints/E01/` | Pre-E02 Chromatic Composition checkpoint (`versionCode = 8`, `1.1-e01`) |
| `E10_RC` | `docs/checkpoints/E10_RC/` | Current release candidate (`versionCode = 9`, `2.0-rc1`): APK + SHA-256 + 216 MB source archive + 15 JUnit XML reports |

### Source Recovery Command (if ever needed)
To inspect or restore the `E10_RC` source tree without overwriting your live workspace:
```bash
mkdir -p /tmp/callilathe-e10-rc-restore
tar -xzf docs/checkpoints/E10_RC/callilathe-x-2.0-rc1-source.tar.gz -C /tmp/callilathe-e10-rc-restore
```
Note: Never downgrade `versionCode` or install an older DB-schema APK on top of a v4 database in place; SQLite refuses automatic downgrades to protect user data.
