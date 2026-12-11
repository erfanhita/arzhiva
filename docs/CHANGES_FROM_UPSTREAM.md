# Comprehensive Changelog From Upstream (TeleDrive -> ARZHIVA)

> **Last Updated:** 2026-12-11  
> **Upstream Base:** `Mahmud0808/TeleDrive` (Apache License 2.0)  
> **Maintainer & Derivative Author:** Erfan Hita (`https://github.com/erfanhita/arzhiva`, `https://github.com/erfanhita`)  
> **Application Identity:** ARZHIVA (`applicationId = "com.arzhiva.app"`, `rootProject.name = "Arzhiva"`)  
> **Purpose:** Maintain an accurate, verifiable record of all architectural, UI/UX, feature, build-size, transfer-engine, resilience, and branding modifications applied on top of upstream TeleDrive.

---

## 1. Complete UI Redesign & Design System (Arzhiva Glass)

- **Dedicated Design System (`ui/.../presentation/designsystem/`):**
  - Designed and implemented the **Arzhiva Glass** visual system across modular files:
    - `ArzhivaTokens.kt` (color, elevation/depth, radius, spacing, and typography tokens)
    - `ArzhivaGlass.kt` (frosted glass surfaces, translucency, and edge lighting)
    - `ArzhivaBrandMark.kt` (cross-platform ARZHIVA emblem renderer)
    - `ArzhivaChrome.kt`, `ArzhivaButtons.kt`, `ArzhivaInputs.kt`, `ArzhivaBadges.kt`, `ArzhivaStates.kt`
- **Self-Contained Icon Set (`ArzhivaIcons`):**
  - Extracted **195 Material vector icons** into self-contained Compose `ImageVector` definitions under `ui/.../presentation/designsystem/icons/`.
  - Removed the heavy `material-icons-extended` dependency completely.
- **Removal of Legacy Android Material Views:**
  - Removed `com.google.android.material:material` and replaced color harmonization with a pure-Kotlin HSV implementation in `Harmonize.kt`.
- **Navigation Shell & Screen Redesign:**
  - Split and redesigned the root application shell into `ArzhivaApp.kt` and `AppNavigationShell.kt`.
  - Redesigned and modularized core screens: `HomeScreen`, `FilesScreen`, `OnboardingScreen`, `SettingsSectionScreen`, `GalleryScreen`, `TransfersScreen`, `PairingScreen`, and shared UI components.

---

## 2. New Capabilities & Architecture Decision Records (ADR 0001–0004)

- **20+ GiB Large File Support & SHA-256 Integrity Verification (`docs/adr/0003-20gb-chunking-and-integrity-verification.md`):**
  - Preserved `512 MiB` chunking (`FileParts.PART_SIZE`) with resumable transfers from the last completed part.
  - Enforced mandatory `SHA-256` verification on both reassembled multipart downloads (`finishParts`) and single-part downloads (`finalizeDownload`).
  - Added `LargeFile20GiBPlanAndReassemblyTest` covering 20+ GiB chunk planning, AES-256-GCM encryption, and byte-for-byte reassembly.
- **Multi-Provider Storage Abstraction (`docs/adr/0002-storage-provider-abstraction.md`):**
  - Defined vendor-neutral contracts under `shared/.../domain/storage/`: `StorageProvider`, `StorageProviderType`, `StorageCapabilities`, `StorageModels`, and `StorageProviderRegistry`.
  - Isolated Telegram/MTProto transport behind `shared/.../providers/telegram/TelegramStorageProviderAdapter.kt` so future backends (Google Drive, S3, OneDrive, WebDAV, or custom engines) can be added without modifying Domain or UI layers.
- **Secure Local `.env` Configuration for Telegram API Credentials (`docs/adr/0004-local-env-telegram-api-credentials.md`):**
  - Added `EnvTelegramCredentialsParser`, `TelegramEnvCredentialsProvider`, `DesktopEnvCredentialsProvider`, and `AndroidEnvCredentialsProvider`.
  - Committed a blank `.env.example` and excluded `.env` / `local.properties` via `.gitignore` to keep API credentials out of source control and Git history.
- **Desktop Local WebDAV Server:**
  - Defined `domain/webdav/LocalWebDavController.kt` and implemented `desktop/.../webdav/DesktopLocalWebDavServer.kt` to expose cloud files as a local WebDAV drive/folder.
- **LAN & QR Device Pairing:**
  - Added `domain/pairing/DevicePairingModels.kt`, `core/pairing/DevicePairingCodec.kt`, `core/pairing/LanPairingService.kt`, `data/repository/DeviceSyncRepositoryImpl.kt`, and `presentation/pairing/` UI.
- **Storage Insights Analytics:**
  - Added `domain/insights/StorageInsights.kt`, `StorageInsightsAnalyzer.kt`, and `ObserveStorageInsightsUseCase.kt`.

---

## 3. Clean Architecture Restructuring & Package Reorganization

- **Strict Unidirectional Dependency Rule (`Presentation -> Domain <- Data`):**
  - Achieved **0 architectural violations** across Presentation and application entry points (`HomeViewModel`, `ChannelsViewModel`, `AppViewModel`, `SettingsViewModel`, `PreviewContentResolver`, `TeleDriveApplication`, and `Main.kt` contain zero `data.*` imports).
  - Moved `LocalDataWiper` to `shared/.../domain/repository/LocalDataWiper.kt`.
  - Added domain contracts and use cases: `DriveMetrics.kt`, `DriveMaintenance.kt`, `ObserveStorageInsightsUseCase.kt`, and `RunStartupMaintenanceUseCase.kt`.
  - Expanded `FileRepository`, `ChannelRepository`, and `CacheRepository` interfaces to eliminate direct UI access to the Data layer.
- **Centralized Koin DI & Room Migrations:**
  - Consolidated shared DI modules into `shared/.../di/SharedCommonDiModules.kt` and `SharedJvmDiModules.kt`, removing `UseCaseModule` from `domain/usecase/`.
  - Added centralized `ALL_MIGRATIONS` in `Migrations.kt` while keeping full Room schema compatibility (`shared/schemas/`).
- **Package Reorganization (132+ Files Moved) & Decomposition of Large Files:**
  - Moved 16 folder-merge/sync classes from `data/repository/` to `data/sync/` (keeping only `*RepositoryImpl.kt` implementations in `data/repository/`).
  - Split `ui/.../presentation/components/` into 9 focused subpackages: `collection`, `dialog`, `file`, `menu`, `pointer`, `qr`, `scroll`, `skeleton`, `status`.
  - Split `ui/.../presentation/platform/` into `picker`, `qr`, `system` and moved `:ui` `core/{media,permissions}` to `presentation/{media,permissions}`.
  - Split `android/.../presentation/preview/` into `player`, `pdf`, `archive`, `link`.
  - Decomposed 6 oversized UI files into single-responsibility files:
    - `TeleDriveApp.kt` -> `ArzhivaApp.kt` + `AppNavigationShell.kt`
    - `ArzhivaComponents.kt` -> 5 focused files in `designsystem/`
    - `OnboardingScreen.kt` -> 4 files
    - `FilesScreen.kt` -> 2 files
    - `SettingsSectionScreen.kt` -> 4 files
    - `HomeScreen.kt` -> 2 files

---

## 4. Dead Code, Unused Resources & Upstream Cleanup

- **Removed Unused Files & Upstream Artifacts:**
  - Deleted unused code files: `UiState.kt`, `AppLinks.kt`, `StorageOverview.kt`, `DpRect.kt`, `ConnectionDot.kt`, `RefreshAction.kt`, `HomeSkeleton.kt`.
  - Removed unused upstream repository assets: `android/src/main/keepRules/`, `android/src/main/ic_launcher-playstore.png`, `website/`, `.github/workflows/pages.yml`, `.github/screenshots/`, and localized `README.{es,id,it,pt-BR,ru,zh-CN}.md`.
  - Rewrote `README.md` to reflect ARZHIVA's current architecture, BYOK setup, and build commands.
- **Internal Dead-Code Cleanup:**
  - Removed unused constructor parameters from `SettingsViewModel` (`telegramClient`, `appLockManager`), `PartUploader` (`thumbnailStore`), and `ThumbnailFetcher` (`options`).
  - Removed unused functions and constants (`timestampFor`, `REQUEST_QUEUE`, `NoopDeviceSyncRepository`, `urlsIn`, `ArzhivaSurface`, `ArzhivaGlassViewportHost`).
  - Removed **94+ unused imports** (0 remaining) and **60+ unused string resources** across all 7 locale files in `:ui` and `:desktop`.

---

## 5. Build Size Optimization (Android & Desktop)

| Build Artifact | Before | After | Reduction |
| :--- | :---: | :---: | :---: |
| Android Release APK (`arm64-v8a`) | `27.17 MiB` | `13.34 MiB` | **-50.9%** |
| Android Universal Release APK | `93.00 MiB` | `38.77 MiB` | **-58.3%** |
| Desktop Linux Distributable | `228.76 MiB` | `190.99 MiB` | **-37.77 MiB (-16.5%)** |

- **Key Build Changes:**
  - Removed `material-icons-extended` (**-36.02 MiB** on Desktop) and `com.google.android.material:material`.
  - Moved `androidx.sqlite:sqlite-bundled` from `commonMain` to `desktopMain` in `shared/build.gradle.kts` (**-1.02 MiB** per ABI on Android).
  - Removed unused or duplicate dependencies: `media3-exoplayer-hls`, `adaptive-navigation-suite`, `adaptive`, redundant `zip4j`/`zxing` in `:android`, duplicate `telephoto.zoomable`, and duplicate `jna-jpms`/`jna-platform-jpms` from `vlcj` in `:desktop`.
  - Enabled `localeFilters`, `packaging.resources.excludes`, compressed `.so` native libs via `useLegacyPackaging = true` (suited for direct APK distribution), and debug-signing fallback for local release builds in `android/build.gradle.kts`.
  - Trimmed the Desktop JVM runtime in `desktop/build.gradle.kts` by removing unused `jlink` modules (`java.sql`, `java.naming`, `java.instrument`) and excluding Windows/macOS plugins from Linux packages.
  - **Technical Note:** Desktop ProGuard remains disabled due to a known Compose Multiplatform 1.12.0 + Gradle 9 compatibility issue (`ExternalToolRunner.kt:68`).

---

## 6. High-Throughput, Unstable-Network Transfer Engine Upgrades

Changes implemented across `shared/.../core/transfer/`, `StorageInspector.kt`, and `TransferRepositoryImpl.kt` (preserving Room schemas and DI contracts):

1. **Smart Upload Concurrency (`TransferQueueDrainer.kt`):**
   - Lifted the strict single-upload limit for small and medium files, supporting up to **3 concurrent uploads** (`MAX_UPLOAD_CONCURRENCY = 3`, governed by user `transferConcurrency` and `TelegramPacer`).
   - Large files (`>= 512 MiB`) remain exclusive (1 at a time) to protect RAM, disk cache, and bandwidth and prevent Telegram `FloodWait` penalties.
2. **One-Part-Ahead Upload Pipelining (`PartUploader.kt`):**
   - While TDLib uploads part `N`, part `N+1` is prepared and encrypted asynchronously on `Dispatchers.IO` (when at least `3 × 512 MiB` free disk space is available).
   - Preserves strictly sequential `HashAccumulator` ordering and immediately interrupts background encryption on pause/cancel via `CancellableInputStream`.
3. **One-Part-Ahead Download Prefetch (`PartDownloader.kt`):**
   - While decrypting and appending part `N` to the output file, part `N+1` starts downloading in the background (when `needed + 256 MiB` free space is available).
   - Isolates part `N+1` errors lazily so part `N` commits cleanly even if the network drops mid-prefetch.
   - Preserves TDLib partial download files on pause or disconnect for byte-level resume.
4. **Resilience to Frequent Disconnects Without Re-Encryption (`TransferExecutor.kt`, `PartUploader.kt`, `StorageInspector.kt`, `TransferRepositoryImpl.kt`):**
   - Writes encrypted staging files (`cache/staging/<fileId>.tde` + `.meta`) and encrypted part files (`cache/parts/<fileId>.<index>.part` + `.meta`) atomically (`.tmp -> rename`) with source fingerprints (`size:lastModified:storedSize`).
   - Preserves encrypted staging files across **Pause, transient disconnects, timeouts, and retries**, avoiding wasted CPU/battery re-encryption with new salts and allowing TDLib to resume the identical local file.
   - Safely calls `HashAccumulator.abandon()` when reusing cached parts on retry to prevent partial hashes.
   - Deletes temporary files only on **Completed**, **Upload verification failure (`DAMAGED`)**, **explicit user Cancel (including `PAUSED` transfers)**, or **source file modification**.
5. **Larger I/O Buffers:**
   - Increased stream read/write and crypto buffers from `8 KiB` to **`256 KiB`** in `TransferExecutor`, `PartUploader`, and `PartDownloader`.
6. **Unit Tests (`TransferPipelineAndResumeTest.kt`):**
   - Added coverage for upload concurrency, `>= 512 MiB` exclusivity, upload/download pipelining, staging preservation across pause/errors, cleanup on cancel/completion, and automatic rebuild when source files change.

---

## 7. VPN / Telegram Unreachability Detection & Global Retry Banner

- **Connection Health Monitor (`ConnectionHealth.kt`):**
  - Detects when the device has network connectivity but Telegram is unreachable (e.g., VPN disabled while TDLib hangs on `CONNECTING`), escalating to `UNREACHABLE` after **12 seconds** (and re-evaluating within 10 seconds on manual `Retry`).
- **Global Error Banner with Retry & Proxy Shortcuts (`ConnectionErrorBanner.kt`, `ArzhivaApp.kt`, `AppViewModel.kt`, `AppNavigationShell.kt`, `HomeScreen.kt`):**
  - Displays a frosted glass status banner across mobile, desktop, and onboarding screens whenever connectivity fails, offering direct **Retry** and **Proxy** actions.
  - Automatically resumes sync and queued transfers as soon as connectivity returns.
- **True TDLib Socket Reset (`DesktopTelegramClient.kt`, `TdLibTelegramClient.kt`, `TdlibNetworkWatcher.kt`):**
  - `reconnect()` cycles through `NetworkTypeNone` before reapplying the active network type so stale half-open sockets created before a VPN toggle are torn down immediately.
  - Lowered `REQUEST_TIMEOUT_MS` from `45s` to `25s` and Android `TdlibNetworkWatcher` debounce from `10s` to `3s` with `TRANSPORT_VPN` monitoring.
- **Fast-Fail Transfers While Disconnected (`TransferExecutor.kt`, `TransferQueueDrainer.kt`):**
  - Added `.failWhenIdle(...)` to `uploadInParts` (fixing indefinite stalls on multipart uploads during VPN drops).
  - Fails fast after **15 seconds** of idle disconnect with a clear message (`Could not connect to Telegram. Check your VPN or proxy and try again.`), performing up to 1 automatic retry with `reconnect()` while keeping encrypted staging files intact.
- **Unit Tests (`ConnectionHealthTest.kt`, `TransferPipelineAndResumeTest.kt`, `ConnectionStatusTest.kt`):**
  - Verified the `CONNECTING -> UNREACHABLE -> RECONNECTING -> CONNECTED` lifecycle, fast-fail transfer behavior, and staging preservation.
- **Mandatory Changelog Policy (`AGENTS.md`):**
  - Added repository-level `AGENTS.md` requiring all future code, UI, build, architecture, configuration, or documentation changes to be documented in `docs/CHANGES_FROM_UPSTREAM.md`.

---

## 8. Unified Rebranding to ARZHIVA

- **Project & Build Identifiers:**
  - Set `rootProject.name = "Arzhiva"` in `settings.gradle.kts`, updated Android `applicationId` and macOS `bundleID` to `com.arzhiva.app`, Android theme to `Theme.Arzhiva`, and Desktop package/binary names to `Arzhiva` / `arzhiva`.
  - Updated pairing deep link to `arzhiva://pair` and pairing token prefix to `ARZ1:` in `AndroidManifest.xml` and `DevicePairingCodec.kt`.
  - Updated default data/download paths to `~/.local/share/Arzhiva`, `Downloads/Arzhiva`, logs to `arzhiva.log` / `arzhiva-log.txt`, env overrides to `ARZHIVA_ENV_FILE` / `arzhiva.env.file`, and default channel title to `ARZHIVA`.
- **Symbols, Assets & Localization (15 Renamed Files + 163 Updated Files):**
  - Renamed design-system symbols and files (`ArzhivaApp.kt`, `ArzhivaIcons.kt`, `ArzhivaGlass.kt`, `ArzhivaTokens.kt`, `ArzhivaBadges.kt`, `ArzhivaBrandMark.kt`, `ArzhivaButtons.kt`, `ArzhivaChrome.kt`, `ArzhivaInputs.kt`, `ArzhivaStates.kt`, `ArzhivaDesignSystemRenderTest.kt`).
  - Updated Desktop icons, Linux packaging (`desktop/icons/Arzhiva.{png,ico,icns}`, `desktop/packaging/linux/arzhiva.desktop`, `AppRun`, `build-appimage.sh`), and all 7 UI locale files to `ARZHIVA`.

---

## 9. Final Teal-Cobalt ARZHIVA Logo & Cross-Platform WebP Standardization

- **Custom Brand Identity Assets:**
  - Produced the transparent teal-cobalt phoenix-and-vault emblem with clean edges for both light and dark themes and a deep sapphire radial backdrop (`#062A6C -> #061A46 -> #060C1C`) for app icons.
- **Android (`android/src/main/res/`):**
  - Generated standard **WebP** densities (`mdpi` through `xxxhdpi`) for adaptive launcher foregrounds (`mipmap-*/ic_launcher_foreground.webp` within the `66dp` safe circle), Material You monochrome icons (`mipmap-*/ic_launcher_monochrome.webp`), legacy icons (`ic_launcher.webp` / `ic_launcher_round.webp`) with `drawable/ic_launcher_background.xml`, notification icons (`drawable-*/ic_notification.webp`), and Android TV banners (`drawable-xhdpi/tv_banner.webp`, `drawable-xxhdpi/tv_banner.webp`).
- **Desktop & Shared UI (`desktop/` & `ui/`):**
  - Standardized **WebP** assets under `ui/src/commonMain/composeResources/drawable/` (`arzhiva_brand_mark.webp`, `ic_launcher.webp`, `ic_launcher_monochrome.webp`) consumed by `ArzhivaBrandMark.kt`.
  - Regenerated Desktop squircle icons (`desktop/icons/Arzhiva.png`, multi-size `Arzhiva.ico`, `Arzhiva.icns` up to `1024px`, and `desktop/src/main/composeResources/drawable/app_icon.png`).

---

## 10. Custom About Screen, GitHub Preparation & Apache 2.0 Attribution

- **Customized About Screen (`ui/.../presentation/settings/AboutSection.kt` & `values/strings.xml`):**
  - Added maintainer attribution (`Maintained by Erfan Hita · github.com/erfanhita`) to the About hero card.
  - Added a dedicated **Project & Developer** section with maintainer attribution and clickable external links to the GitHub repository (`https://github.com/erfanhita/arzhiva`), GitHub profile (`https://github.com/erfanhita`), and Apache License 2.0 file (`https://github.com/erfanhita/arzhiva/blob/main/LICENSE`).
  - Included developer and repository metadata in the `Copy build summary` clipboard output.
- **Release Update Endpoint (`shared/.../core/update/UpdateChecker.kt`):**
  - Pointed `DEFAULT_RELEASES_URL` to `https://api.github.com/repos/erfanhita/arzhiva/releases/latest` with constructor override support.
- **Apache 2.0 Compliance, Documentation & Repository Security:**
  - Added `NOTICE` attributing upstream `Mahmud0808/TeleDrive`, `ARZHIVA` derivative authorship (`Copyright 2026 Erfan Hita`), and key open-source dependencies.
  - Preserved upstream copyright in `LICENSE` and added derivative copyright for `Erfan Hita` in accordance with Apache License 2.0 Section 4(c).
  - Hardened `.gitignore` to block `.env*` (except `.env.example`), signing keystores (`*.jks`, `*.keystore`, `key.properties`), local databases, and `tdlib/` / `tdlight/` sessions.
  - Updated GitHub Actions default branch references in `.github/workflows/build.yml` and `.github/workflows/release.yml` from `master` to `main`, and documented `.env` BYOK setup in `README.md`.
- **Verification:**
  - Verified all 4 unit-test suites (`./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest`): **93 suites, 343/343 tests passing (0 failures, 0 skipped)** without `.env` or `local.properties`.
  - Verified automated Zero-Leak security scan across all 974 tracked files: **0 findings**.
