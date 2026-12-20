# Archived Partial Locales Backup

These 6 incomplete locale folders were moved out of active Compose resources on 2026-12-20 so that ARZHIVA ships only 100%-complete languages (`en` and `fa`) in Myket, Cafe Bazaar, Direct Android, and Desktop builds.

## Coverage Snapshot at Backup Time
- `values-es`: 801 / 1506 (53.2%)
- `values-it`: 801 / 1506 (53.2%)
- `values-id`: 798 / 1506 (53.0%)
- `values-pt-rBR`: 798 / 1506 (53.0%)
- `values-ru`: 798 / 1506 (53.0%)
- `values-zh-rCN`: 798 / 1506 (53.0%)

## How to Restore a Locale Later
Once a locale's `strings.xml` reaches full parity with `ui/src/commonMain/composeResources/values/strings.xml`:
1. Copy `locales-backup/ui/<locale>/` back to `ui/src/commonMain/composeResources/<locale>/`.
2. Copy `locales-backup/desktop/<locale>/` back to `desktop/src/main/composeResources/<locale>/`.
3. Re-add the language tag to `androidResources.localeFilters` in `android/build.gradle.kts`.
4. Add the enum value to `AppLanguage.SUPPORTED_IN_PICKER` in `shared/src/commonMain/kotlin/com/arzhiva/domain/model/AppLanguage.kt`.
