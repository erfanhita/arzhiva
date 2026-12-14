# Comprehensive Changelog From Upstream (TeleDrive -> ARZHIVA)

> **Last Updated:** 2026-12-13  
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

---

## 11. ARZHIVA 2.0: Local-First Multi-Source Personal File Manager, LocalSend v2, FTS4 Unified Search & OS Bridges (Phases 0–4)

- **Architecture & License Guardrails (`docs/adr/0005-arzhiva-2-local-first-multi-source-architecture.md`):**
  - Strictly server-free, OCR-free, and GPL/AGPL-free; reuses mature Apache-2.0 / MIT libraries (`Ktor 3.4.4` client + CIO server, `com.anggrayudi:storage` SimpleStorage `3.1.0`, `com.hierynomus:smbj` `0.15.0`, `com.hierynomus:sshj` `0.50.0`), attributed in `NOTICE`.
- **Phase 0 — Local-First Entry, Room v20 & Vendor-Neutral Core (`shared/`, `ui/`):**
  - **Room Schema `19 -> 20` (`TeleDriveDatabase.kt`, `Migrations.kt`, `20.json`):** Added `storage_sources`, `content_objects`, `file_locations`, `file_versions`, `tags`, `file_tags`, and `unified_search_fts` (`@Fts4`) tables plus optional `latitude`, `longitude`, `cameraModel`, and `sourceId` columns on `files`, backfilling `files.sourceId = 'tg:' || chatId` and seeding `storage_sources` from `storage_channels`.
  - **Domain & Core Transfer (`domain/storage/`, `core/transfer/`):** Added `StorageProviderType`, `StorageSource`, `StorageEntry`, `FileLocationBadge`, `FileTag`, `FileVersion`, `StreamingStorageProvider`, `SourceCredentialResolver`, `StorageSourceRepository` / `StorageSourceRepositoryImpl`, `EncryptedSourceCredentialStore`, `CrossSourceTransferCoordinator`, and updated `TelegramStorageProviderAdapter` + `ChannelRepositoryImpl` (`tg:<chatId>` sync).
  - **Local-First Launch (`AppViewModel.kt`, `ArzhivaApp.kt`, `AppNavHost.kt`, `AppNavigationShell.kt`, `OnboardingScreen.kt`):** App opens directly to `Route.Home` with an automatic `local:device` source; TDLib starts only when Telegram credentials already exist, making Telegram connection on-demand and cancellable without blocking local usage.
- **Phase 1 — Local Storage Provider, LocalSend Protocol v2 & Core UI Overhaul (`shared/`, `desktop/`, `android/`, `ui/`):**
  - **Local Storage Provider (`providers/local/`):** Added `LocalFileSystemBridge`, `JvmLocalFileSystemBridge`, `LocalStorageProvider`, `DesktopLocalFileSystemBridge`, and `AndroidLocalFileSystemBridge` (internal storage, external/SD volumes, and Android SAF via SimpleStorage).
  - **LocalSend Protocol v2 (`core/localsend/`, `domain/localsend/`):** Implemented `LocalSendDiscovery` (UDP `224.0.0.167:53317` with VPN/tunnel filtering), `LocalSendServer` (embedded Ktor CIO receiver `/info`, `/register`, `/prepare-upload`, `/upload`, `/cancel`, SHA-256 verification, Quick Save/PIN approval), `LocalSendClient` (Ktor OkHttp LAN sender), `AndroidMulticastLockController`, and `LocalSendRepositoryImpl`.
  - **UI Overhaul (`NearbyScreen.kt`, `NearbyViewModel.kt`, `HomeScreen.kt`, `FilesScreen.kt`, `MultiSourceFilesBrowser.kt`, `AppNavigationShell.kt`, `PreviewViewModel.kt`):** Added Nearby Share tab/navigation, `HomeSourcesHubCard`, non-blocking Telegram prompt, `SourceSwitcherStrip`, hierarchical multi-source file browser (create folder, rename, delete, Cross-Source Copy/Move dialog, Send via LocalSend peer picker), and local file preview support (`Route.Preview(localPath = ...)`).
- **Phase 2 — Multi-Cloud & NAS Providers & Sources/Transfers UI (`shared/`, `desktop/`, `ui/`):**
  - **Operational Providers (`providers/s3/`, `providers/webdav/`, `providers/smb/`, `providers/sftp/`):** Added `S3StorageProvider` (Ktor OkHttp + AWS SigV4 for AWS S3, Cloudflare R2, Backblaze B2, ArvanCloud, MinIO), `WebDavStorageProvider` (RFC 4918 `PROPFIND`/`MKCOL`/`PUT`/`GET`/`MOVE`/`DELETE`), `SmbStorageProvider` (`smbj`), and `SftpStorageProvider` (`sshj`), all registered in `StorageProviderRegistry` via `SharedJvmDiModules.kt` (`LOCAL`, `TELEGRAM`, `S3`, `WEBDAV`, `SMB`, `SFTP`) plus `"java.xml"` & `"java.security.jgss"` in `desktop/build.gradle.kts`.
  - **Sources & Unified Transfers UI (`AddSourceDialog.kt`, `ChannelsViewModel.kt`, `ChannelsScreen.kt`, `TransfersViewModel.kt`, `TransfersScreen.kt`):** Added multi-provider wizard with inline Test Connection & S3 presets, upgraded `ChannelsScreen` into a Sources & Vaults Hub, guarded Telegram init errors in local-first mode, and surfaced Nearby Wi-Fi (LocalSend) transfers inside `TransfersScreen`.
- **Phase 3 — Unified Search (FTS4), Tags, Cross-Source SHA-256 Dedupe & File Versioning (`shared/`, `ui/`):**
  - **Unified Search & Tags:** Implemented `UnifiedSearchRepository` / `UnifiedSearchRepositoryImpl` (Room `@Fts4` with sanitized prefix queries and tag/source filters) and `TagRepository` / `TagRepositoryImpl`, hooked browsed source indexing & tag helpers into `FilesViewModel.kt`, and added source & tag filter chips + multi-source hits to `SearchViewModel.kt`, `SearchUiState.kt`, `SearchScreen.kt`, and `AppNavHost.kt`.
  - **Cross-Source Dedupe & Version History:** Extended `StorageInsights` / `StorageInsightsAnalyzer.analyzeCrossSourceMirrors` / `ObserveStorageInsightsUseCase` to detect SHA-256 verified local+cloud mirrors eligible for safe **"Free Up Local Space"** (with confirmation dialog in `ChannelsScreen.kt`), implemented `FileVersionRepository` / `FileVersionRepositoryImpl` (`FileVersionDao.byId`), and added Tags + Version History UI inside `FileInfoSheet.kt`.
- **Phase 4 — OS File Access, EXIF Geo/Camera, Cross-Platform UI Parity & Release Build (`desktop/`, `android/`, `ui/`):**
  - **Multi-Source Desktop WebDAV (`DesktopLocalWebDavServer.kt`):** Exposed enabled `StorageSources` under `/sources/<sourceId>/` on `127.0.0.1` (`PROPFIND`, `GET`, `HEAD`, `MKCOL`, `PUT`, `DELETE`, `MOVE`) while keeping legacy root paths read-only.
  - **Android Storage Access Framework (`ArzhivaDocumentsProvider.kt`, `AndroidManifest.xml`):** Implemented `DocumentsProvider` exposing all enabled sources cleanly to the Android Files picker.
  - **EXIF Geo & Camera Metadata (`MediaInfo.kt`, `AndroidMediaMetadataExtractor.kt`, `DesktopMediaMetadataExtractor.kt`, `GalleryScreen.kt`, `FileInfoSheet.kt`):** Extracted `latitude`, `longitude`, and `cameraModel`, persisted them in `FileRepositoryImpl` / `BackupRepositoryImpl`, rendered them in `FileInfoSheet`, and added a `"Geo / Camera"` EXIF filter chip in `GalleryScreen`.
  - **UI Parity, R8 & Verification:**
    - Expanded `DesktopMobileParityRenderTest.kt` to cover Desktop wide & Mobile compact renders of local-first `HomeScreen`, `NearbyScreen`, `ChannelsScreen`, and `SearchScreen`.
    - Added R8 keep/`-dontwarn` rules in `android/proguard-rules.pro` for Ktor, SMBJ, SSHJ, BouncyCastle, and `kotlinx.serialization`.
    - Verified `./gradlew :android:assembleRelease -PsplitAbis=true --console=plain`: **`Arzhiva-1.0.0-arm64-v8a-release.apk` = `19,133,333` bytes (`18.25 MiB`)**, `armeabi-v7a` = `18,009,771` bytes (`17.18 MiB`), `universal` = `45,801,971` bytes (`43.68 MiB`).
    - Verified zero `com.drdisagree.teledrive.data.` imports in `ui/src`, `Main.kt`, `TeleDriveApplication.kt`, and `ArzhivaDocumentsProvider.kt`.
    - **Camera RAW Previews & Linux `.deb` Launcher Icon (`MimeTypes.kt`, `RawPreviewExtractor.kt`, `PreviewContentResolver.kt`, `desktop/build.gradle.kts`):** Added RAW camera extensions (`.cr2`, `.cr3`, `.nef`, `.arw`, `.dng`, `.orf`, `.rw2`, `.raf`, `.pef`, `.srw`) + `RawPreviewExtractor` (TIFF IFD strip/JPEG offset traversal + ISO/marker scan fallback) for previewing camera RAW photos; fixed `packageDebUser` so `/opt/arzhiva/lib/Arzhiva.png` and `/usr/share/icons/hicolor/512x512/apps/arzhiva.png` install the ARZHIVA icon instead of Java's Duke placeholder.
    - Verified all 4 unit-test suites (`./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest --console=plain`): **107 suites (`shared` 86, `ui` 9, `desktop` 6, `android` 6), 361/361 tests passing (0 failures, 0 errors, 0 skipped)** — including `Migration19To20Test`, `StorageSourceRepositoryTest`, `CrossSourceTransferCoordinatorTest`, `LocalStorageProviderTest`, `LocalSendProtocolTest`, `NearbyViewModelTest`, `S3StorageProviderTest`, `WebDavStorageProviderTest`, `SmbSftpAndRegistryTest`, `UnifiedSearchFtsTest`, `TagRepositoryTest`, `CrossSourceDedupeInsightsTest`, `FileVersionHistoryTest`, `RawPreviewExtractorTest`, and expanded `DesktopLocalWebDavServerTest` / `DesktopMobileParityRenderTest`.

---

## 12. Usability, Interactive Design Overhaul & Linux Launcher Icon Fix

- **Hidden Files Filtered by Default (`shared/`, `desktop/`, `android/`, `ui/`):**
  - Added `includeHidden: Boolean = false` across `LocalFileSystemBridge`, `JvmLocalFileSystemBridge`, `DesktopLocalFileSystemBridge`, `AndroidLocalFileSystemBridge`, `StorageProvider.listEntries`, `LocalStorageProvider`, `StorageSourceRepository`, and `StorageSourceRepositoryImpl`.
  - Fixed dot-directory leakage (`.config`, `.cache`, `.local`, `.thumbnails`, `.git`) in `JvmLocalFileSystemBridge.kt`; hidden files and folders stay hidden by default until the user toggles **Show Hidden Files** from the folder overflow menu in `MultiSourceFilesBrowser.kt`.
  - Added unit test `hides hidden files and dot folders by default unless includeHidden is true` in `LocalStorageProviderTest.kt`.
- **Linux `.deb` Launcher & Dock Icon Fix (`desktop/build.gradle.kts`):**
  - Replaced legacy `arzhiva-Arzhiva.desktop` with package-owned `/usr/share/applications/arzhiva.desktop` using direct `Icon=/opt/arzhiva/lib/Arzhiva.png` (`182,396` bytes) and `StartupWMClass=Arzhiva`, plus multi-resolution `48x48`, `128x128`, `256x256`, and `512x512` PNGs in `/usr/share/icons/hicolor/`.
  - Updated `ROBUST_POSTINST` / `ROBUST_POSTRM` to delete stale `/usr/share/applications/arzhiva-Arzhiva.desktop` entries that caused GNOME Shell to keep displaying Java's cached Duke icon, and refreshed `gtk-update-icon-cache` and `update-desktop-database`.
- **Adaptive ActionMenu & SortMenu Redesign (`ActionMenu.kt`, `MenuAction.kt`, `SortMenu.kt`, `FilesContent.kt`):**
  - Replaced stock unstyled Material3 dropdown strips across the app (`ActionMenu`, `AddActionsDropdown`, `SortMenu`, and desktop right-click `PointerMenu`) with an adaptive design: frosted thumb-zone `ModalBottomSheet` (`ArzhivaGlassSheetSurface`, `52dp` rows, `36dp` tinted icon badges) on compact mobile viewports and calibrated rounded glass popovers (`RoundedCornerShape(18.dp)`, hover tint, press-scale spring, auto-emphasized upload items, separated danger-red destructive items) on desktop/tablet.
- **Purpose-First Device Browser & Cloud Upload Flow (`FilesViewModel.kt`, `MultiSourceFilesBrowser.kt`, `FilesScreen.kt`, `AppNavHost.kt`):**
  - Replaced the `"Up"` button with a proper `ArrowBack` glass button + scrollable clickable **Breadcrumb Trail** (`This Device › Folder › Subfolder`) and fixed Android hardware Back + TopBar Back (`AppBackHandler`) so navigating subfolders steps up one level instead of exiting to Home.
  - Added long-press & `Select` multi-select with a floating thumb-zone **Batch Action Dock** (`Upload`, `Send Nearby`, `Delete`, `Select All`) plus 1-tap `CloudUpload` buttons on local rows.
  - Wired single and batch uploads directly to connected Telegram Vault (`importAndUpload`) or S3/WebDAV/SMB/SFTP clouds (with recursive folder transfer) via `UploadDestinationDialog`, opening `AddSourceDialog` immediately if no cloud is connected yet.
  - Added a prominent **`+ Add Cloud`** chip to `SourceSwitcherStrip` and wired inline `AddSourceDialog` directly inside `FilesScreen` and `HomeScreen`.
- **2-Step Visual "Connect a Cloud" Wizard & Clearer Navigation (`AddSourceDialog.kt`, `HomeScreen.kt`, `HomeViewModel.kt`, `ChannelsScreen.kt`, `AppNavigationShell.kt`, `strings.xml`):**
  - Redesigned `AddSourceDialog` into a 2-step flow: Step 1 presents a visual 2-column grid of large icon cards (`Telegram Cloud`, `S3 Cloud`, `WebDAV Cloud`, `Home NAS`, `SFTP Server`, `Local Folder`); Step 2 reveals only the chosen provider's focused fields with Back, Test, and Connect buttons.
  - Simplified `HomeSourcesHubCard` (`My Clouds & Drives` with direct `+ Add Cloud` and `Send Nearby` cards, removing verbose instructional banner copy) and renamed navigation labels to everyday language (`Clouds & Drives`, `Send Nearby`, mobile dock `Send`).
- **Jargon-Free "Send Nearby" Screen (`NearbyScreen.kt`):**
  - Simplified the main view to two instantly legible cards: a status-glow **Ready to Receive** toggle card (with tappable device name & save folder pills) and a **Send to Device** card with large phone/computer cards and direct **Send Files** buttons, moving IP/port, Auto-Accept, and Connect by IP into a clean Settings gear **Options** dialog.
- **Verification:**
  - Verified all 4 unit & UI test suites (`./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest --console=plain`): **107 suites, 362/362 tests passing (0 failures, 0 errors, 0 skipped)**.
  - Verified Clean Architecture (`0` `com.drdisagree.teledrive.data.` imports in `ui/src`, `Main.kt`, `TeleDriveApplication.kt`).
  - Verified Linux `.deb` (`desktop/build/deb/arzhiva_1.0.0_amd64.deb`, `118M`) contains `/usr/share/applications/arzhiva.desktop`, `/opt/arzhiva/lib/Arzhiva.png` (`182,396` bytes), and `48/128/256/512` hicolor PNGs.
  - Verified Android split-ABI release build (`./gradlew :android:assembleRelease -PsplitAbis=true --console=plain`): `Arzhiva-1.0.0-arm64-v8a-release.apk` = **`19,156,065` bytes (`18.27 MiB`)**, `armeabi-v7a` = `18,032,507` bytes (`17.20 MiB`), `universal` = `45,824,703` bytes (`43.70 MiB`); installed and launched cleanly on `SM_S928B` (`R5CX233RL3Z`).

---

## 13. Pre-Upload Review & Bulk Cleanup, Inline Device Thumbnails & Universal Format Previews

- **Pre-Upload Confirmation & Bulk Cancel/Cleanup (`shared/`, `ui/`, `android/`, `desktop/`):**
  - Added `UploadPreflightSummary.kt` (`domain/storage`) and `UploadPreflightScanner.kt` (`core/files`) plus `FileImporter.inspect(...)` (`DesktopFileImporter`, `AndroidFileImporter`) to recursively count files, folders, total bytes, category counts, and sample filenames non-destructively (supporting directories with tens of thousands of nested files).
  - Created `UploadReviewDialog.kt` showing live scan progress, total byte size, file/folder counts, "Large upload" warning pill (`>= 50 files` or `>= 500 MiB`), category badges, and sample items before any upload starts.
  - Wired confirmation dialogs into `FilesViewModel`, `FilesScreen`, `MultiSourceFilesBrowser`, `HomeViewModel`, and `HomeScreen` for file picks, folder picks, drag-and-drop, and multi-source device-to-cloud uploads.
  - Upgraded `BlockingProgressDialog.kt` with a `Cancel & Clean Up` action for large preparing batches.
  - Implemented `TransferRepository.cancelAllAndCleanup()` (`TransferRepositoryImpl`, `TransferDao.deleteCancelledAndFailed()`, `FileDao.deleteCancelledUploadEntries()`, `StorageInspector.clearAllUploadScratch()`) and wired a 1-tap `Cancel All & Clean Up` button + `ActionMenu` into `TransfersViewModel` and `TransfersScreen` (cancels queued/running/paused/failed jobs, removes un-uploaded catalog rows, and deletes temporary `staging/`, `parts/`, `cross_staging/`, and orphaned `imports/` files while never touching original user files on disk).
- **Inline Thumbnails While Browsing Local / Device Files (`MultiSourceFilesBrowser.kt`, `LocalEntryThumbnailModel.kt`, `LocalThumbnailFetcher.kt`, `MediaModule.kt`, `Main.kt`):**
  - Registered `LocalThumbnailFetcherFactory`, `SvgDecoder.Factory()`, and `VideoFrameDecoder.Factory()` (Android) inside Coil's singleton `ImageLoader`.
  - Device rows in `MultiSourceFilesBrowser.kt` now render `48dp` inline thumbnails directly from local files (standard photos, SVG/SVGZ vectors, camera RAW embedded JPEGs, video frames with a play badge overlay, APK icons, ICO/PSD previews, and Desktop PDF first-page thumbnails) before clicking, falling back cleanly to color-coded category badges.
- **Universal File Format Preview & Mature OSS Integrations (`MimeTypes.kt`, `RichDocumentExtractor.kt`, `ArchiveInspector.kt`, `RichDocumentAndTableViewer.kt`, `PreviewContentResolver.kt`, `PreviewScreen.kt`, `DesktopPreviewScreen.kt`, `DesktopPreviewBridges.kt`, `AndroidSqliteInspector.kt`):**
  - Added Apache-2.0 / MIT / 0BSD open-source libraries (attributed in `NOTICE`):
    - **`io.coil-kt.coil3:coil-svg:3.6.3`** (`ui/commonMain`) for `.svg` / `.svgz` vector previews and thumbnails across Android and Desktop.
    - **`org.apache.commons:commons-compress:1.28.0` + `org.tukaani:xz:1.12`** (`ui/jvmCommonMain`, with R8 rules in `android/proguard-rules.pro`) for `.tar`, `.tgz`, `.tar.gz`, `.tbz2`, `.tar.bz2`, `.txz`, `.tar.xz`, `.7z`, `.gz`, `.bz2`, `.xz`, `.deb`, `.ar`, `.cpio`, `.zip`, `.cbz`, `.jar`, `.war`, `.aar`, `.ipa`, and `.apk` inspection plus direct compressed text/log reading.
    - **`org.apache.pdfbox:pdfbox:3.0.8`** (`desktop` only) via `DesktopPdfRenderer` for inline multi-page PDF viewing and page thumbnails inside `DesktopPreviewScreen.kt`.
    - **`org.apache.commons:commons-imaging:1.0.0-alpha6`** (`desktop` only) via `DesktopImageTranscoder` for `.tif`, `.tiff`, `.psd`, `.tga`, `.ico`, `.cur`, `.pcx`, `.pbm`, `.pgm`, `.ppm`, `.pnm`, `.xbm`, `.xpm`.
  - Built zero-bloat `RichDocumentExtractor.kt` + shared UI `RichDocumentViewer` & `DataTableViewer`: previews `.docx`, `.pptx`, `.odt`, `.odp`, `.epub`, `.rtf`, `.eml`, `.vcf`, `.ics`, `.html`/`.htm`, spreadsheets (`.csv`, `.tsv`, `.xlsx`, `.ods` multi-sheet table grid), SQLite databases (`.db`/`.sqlite`/`.sqlite3` via `DesktopSqliteInspector` / `AndroidSqliteInspector`), `.ico`/`.psd` embedded images, 70+ code/config/log formats, and printable UTF-8 text sniffing for extensionless files (`Makefile`, `Dockerfile`, `README`, `LICENSE`), while keeping `Video/mp2t` intact for `.TS` transport streams.
  - Upgraded the preview overflow `DropdownMenu` in both `PreviewScreen.kt` and `DesktopPreviewScreen.kt` to adaptive `ActionMenu`.
- **Verification:**
  - Verified all 4 unit & UI test suites (`./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest --console=plain`): **109 suites, 366/366 tests passing (0 failures, 0 errors, 0 skipped)**, including `UploadPreflightAndUniversalPreviewTest` and `ArchiveInspectorTest`.
  - Verified Clean Architecture (`0` `com.drdisagree.teledrive.data.` imports in `ui/src`, `desktop/.../Main.kt`, `android/.../TeleDriveApplication.kt`).
  - Verified Linux `.deb` (`desktop/build/deb/arzhiva_1.0.0_amd64.deb`, `125M`) bundles `pdfbox-3.0.8`, `commons-imaging-1.0.0-alpha6`, `commons-compress-1.28.0`, `coil-svg-jvm-3.6.3`, and `xz-1.12`.
  - Verified Android split-ABI release build (`./gradlew :android:assembleRelease -PsplitAbis=true --console=plain`): `Arzhiva-1.0.0-arm64-v8a-release.apk` = **`19,428,853` bytes (`18.53 MiB`)**, `armeabi-v7a` = `18,305,295` bytes (`17.46 MiB`), `universal` = `46,097,491` bytes (`43.96 MiB`); installed and launched cleanly on `SM_S928B` (`R5CX233RL3Z`, PID `8579`).

---

## 14. Quick Category Browser Inside `This Device` & In-App `My Device` Entry From Home

- **One-Tap Device Category Browsing (`This Device` / `local:device`) Without Removing Folder Browser:**
  - Added `DeviceFileCategory` (`FOLDERS`, `PHOTOS`, `VIDEOS`, `PDFS`, `DOCUMENTS`, `AUDIO`, `ARCHIVES`) in `shared/commonMain` and `DeviceFileCategoryMatcher` (`core/files`) so users can browse all device **Photos**, **Videos**, **PDFs**, **Docs**, **Audio**, or **Archives** with 1 tap while keeping **Folders** (exact existing directory & breadcrumb browser) intact as the default mode.
  - Extended `StorageProvider.scanByCategory`, `StorageSourceRepository.scanLocalCategory`, `StorageSourceRepositoryImpl.scanLocalCategory`, `LocalFileSystemBridge.scanByCategory`, and `LocalStorageProvider.scanByCategory` with bounded, symlink-safe scanning sorted newest-first (`modifiedAt DESC`) and skipping dot/hidden folders (by default) plus build caches (`node_modules`, `.git`, `.gradle`, `build`, `target`, `__pycache__`, `.thumbnails`, `Android/data`, `Android/obb`).
  - Implemented platform-native scanning in `JvmLocalFileSystemBridge`, `DesktopLocalFileSystemBridge` (standard user folders + removable mounts), and `AndroidLocalFileSystemBridge` (`MediaStore.Images`, `MediaStore.Video`, `MediaStore.Audio`, `MediaStore.Files` combined with `DCIM`, `Pictures`, `Download`, `Documents`, `Movies`, `Music`, and external volumes). Added `READ_MEDIA_AUDIO` manifest/permission mapping (`AndroidManifest.xml`, `AppPermission.MEDIA_AUDIO`, `AppPermissionManifest.kt`) so Audio files scan smoothly on Android 13+.
- **Accessible Category Grid & Card UI (`DeviceCategoryBrowserComponents.kt`, `MultiSourceFilesBrowser.kt`, `FilesViewModel.kt`, `FilesScreen.kt`):**
  - Added `DeviceCategoryBar` (large high-contrast icon + 1-word pills right above the folder browser when viewing `LOCAL`), `DeviceCategoryHeaderBar` (count, Grid/List toggle, Select All, Refresh), inline `DeviceCategoryPermissionBanner` when Android media/all-files access is needed, and `DeviceMediaCategoryGrid` (responsive thumbnail grid with corner check pills so single-tap selection works without discovering long-press, video play indicator, parent-folder label scrim, and backed-up badge).
  - Updated `MultiSourceEntryRow` with `showParentFolder` so `PDFs`, `Docs`, `Audio`, and `Archives` list cards display their containing folder (`Downloads · 1.2 MB`) alongside 1-tap cloud upload and previews.
  - Preserved `Pick files from system…` / `Pick folder from system…` as optional entries inside the `This Device` overflow `ActionMenu`, and updated system Back / topbar Back to return from category modes cleanly to `Folders`.
- **In-App `My Device` Jump From Home / Recent Instead of Leaving to OS File Manager (`HomeScreen.kt`, `HomeDashboardPanels.kt`, `AppNavHost.kt`, `FilesViewModel.kt`):**
  - Replaced OS system file/folder picker launches on `HomeScreen` (`CommandActionBar` quick actions and `RecentFilesPanel`'s Upload actions) with direct in-app navigation to `Route.Files(sourceId = "local:device")` (`Upload Files` -> `FOLDERS`, `Device Photos` -> `PHOTOS`).
  - Updated `AppNavHost.kt`'s `isRoot` check (`folderId == null && sourceId == null && initialFilter == null`) and `FilesViewModel.init` (`ensureLocalSource()` for `"local:device"`) so jumping into `My Device` from Home works on fresh installs and returns cleanly to Home on Back.
- **Verification:**
  - Verified unit & UI render tests across all 4 Gradle test modules (`./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest --console=plain`): **109 suites, 368/368 tests passing (0 failures, 0 errors, 0 skipped)**, including category scanning tests in `LocalStorageProviderTest` and desktop/mobile parity renders in `DesktopMobileParityRenderTest`.
  - Verified Clean Architecture (`0` `com.drdisagree.teledrive.data.` imports in `ui/src`, `Main.kt`, `TeleDriveApplication.kt`).
  - Verified Linux `.deb` (`./gradlew :desktop:packageDebUser --console=plain`): `desktop/build/deb/arzhiva_1.0.0_amd64.deb` (`130,271,408` bytes / `125M`).
  - Verified Android split-ABI release build (`./gradlew :android:assembleRelease -PsplitAbis=true --console=plain`): `Arzhiva-1.0.0-arm64-v8a-release.apk` (`19,445,937` bytes / `18.55 MiB`), `armeabi-v7a` (`18,322,375` bytes / `17.47 MiB`), `universal` (`46,114,575` bytes / `43.98 MiB`); installed cleanly via `adb install -r` and launched on `SM_S928B` (`R5CX233RL3Z`, PID `14906`).

---

## 15. VPN-Resilient `Send Nearby` Discovery & Direct Wi-Fi Socket Bypass

- **Platform Direct-LAN Network Binding (`LocalLanNetworkBinding.kt`, `JvmLocalLanNetworkBinding.kt`, `AndroidLocalLanNetworkBinding.kt`, `NetworkModule.kt`, `SharedJvmDiModules.kt`):**
  - Added `LocalLanNetworkBinding` + `LanInterfaceAddress` so Send Nearby binds UDP discovery sockets and private-LAN TCP transfers directly to physical Wi-Fi / Ethernet interfaces even when VPN tunnels (`tun0`, `wg0`, `v2ray`, `clash`, `xray`, `nekobox`, `hiddify`, `tailscale`) or Android `TRANSPORT_VPN` are active.
  - Implemented `AndroidLocalLanNetworkBinding` using `ConnectivityManager` to pick `TRANSPORT_WIFI` / `TRANSPORT_ETHERNET` (without `TRANSPORT_VPN`), merge direct interface/hotspot IPv4 addresses and broadcasts, bind UDP discovery sockets (`network.bindSocket`), and provide `network.socketFactory` (`directLanSocketFactory()`) dynamically per socket.
  - Filtered virtual/tunnel adapters and Clash/Sing-box fake-IP ranges (`198.18.0.0/15`) in `JvmLocalLanNetworkBinding`.
- **Multi-Path Discovery, Active `/24` Fallback Probe & Client Bypass (`LocalSendDiscovery.kt`, `LocalSendClient.kt`, `LocalSendRepositoryImpl.kt`):**
  - Upgraded `LocalSendDiscovery` to bind `IP_MULTICAST_IF` per non-tunnel LAN interface on outbound `224.0.0.167:53317` announcements, send directed subnet UDP broadcasts (`e.g. 192.168.1.255:53317`), enable `broadcast = true` + Android `bindUdpSocket` on the listener, reply directly over unicast + multicast/broadcast, and generate capped `/24` candidate hosts via `candidateSubnetHosts()`.
  - Upgraded `LocalSendClient` with a dynamic `DelegatingLanSocketFactory` that routes RFC1918 private LAN HTTP requests (`/info`, `/register`, `/prepare-upload`, `/upload`, `/cancel`) through `directLanSocketFactory()` while keeping non-LAN / mesh VPN targets (such as Tailscale `100.64.x.x` or loopback `127.0.0.1`) on the default socket path; fast-fails with `AppError.PermissionDenied` when OS lockdown/firewall blocks local LAN sockets (`SecurityException` / `EPERM`).
  - Added `probeFastSubnetHost` (`450ms` connect timeout, concurrency `64`) and reciprocal `POST /api/localsend/v2/register` inside `LocalSendRepositoryImpl.scanPeers()` and `startReceiving()` so peers on both sides still discover each other when VPN or AP rules drop multicast.
- **VPN Diagnostics UI (`LocalSendModels.kt`, `NearbyScreen.kt`):**
  - Added `vpnActive` and `vpnBlockingLan` to `LocalSendState` and clean single-line status chips in `ReceiveCard` and `SendToDevicesCard` (`"VPN active · Direct Wi-Fi bypass on"` vs `"VPN blocking local Wi-Fi · Allow LAN in VPN"` when strict lockdown prevents local LAN connections).
- **Verification:**
  - Verified unit & UI render tests across all 4 Gradle modules (`./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest --console=plain`): **109 suites, 369/369 tests passing (0 failures, 0 errors, 0 skipped)**, including new VPN tunnel/broadcast/subnet/socket-bypass diagnostic tests in `LocalSendProtocolTest` and parity renders in `DesktopMobileParityRenderTest`.
  - Verified Clean Architecture (`0` `com.drdisagree.teledrive.data.` imports in `ui/src`, `desktop/.../Main.kt`, `android/.../TeleDriveApplication.kt`).
  - Verified Linux `.deb` (`./gradlew :desktop:packageDebUser --console=plain`): `desktop/build/deb/arzhiva_1.0.0_amd64.deb` (`130,310,598` bytes / `125M`).
  - Verified Android split-ABI release build (`./gradlew :android:assembleRelease -PsplitAbis=true --console=plain`): `Arzhiva-1.0.0-arm64-v8a-release.apk` (`19,451,009` bytes / `18.55 MiB`), `armeabi-v7a` (`18,327,447` bytes / `17.48 MiB`), `universal` (`46,119,647` bytes / `43.98 MiB`); paired and installed via wireless ADB (`192.168.1.160:44755`) and launched cleanly on `SM_S928B` (PID `30198`).

### 16. Linux Desktop Video Crash, Native Skia Leak, Thumbnail OOM & Single-Instance Fixes
- **Terminated runaway processes & diagnosed root causes** after Linux froze during video playback (caught 3 concurrent `/opt/arzhiva/bin/Arzhiva` instances up to `916% CPU` / `27.1%` of `61 GiB` RAM each):
  1. **Desktop video thumbnail OOM (`SkiaImageDecoder.readByteArray()` on multi-GB video files):** Desktop lacked Android's `VideoFrameDecoder`, so `LocalThumbnailFetcher` fell through to raw `fileResult(file, mime)` for `MimeTypes.supportsInlineThumbnail` videos, loading full `.mkv`/`.mp4` movies into JVM heap `byte[]` allocations and driving G1GC CPU thrash (`916% CPU`).
  2. **Native C++ Skia `Bitmap` leak (~350 MB/s on 1080p) & off-EDT state mutation:** `ComposeVideoSurface.kt` allocated a new Skia `Bitmap`, called both `allocPixels` and `installPixels` per frame, never called `bitmap.close()`, shared a single mutable pixel array, and updated Compose snapshot state from native `libVLC` threads. Empirical RSS test jumped `+961 MB` (MP4) to `+1,103 MB` (10-bit x265 MKV) in 90 frames.
  3. **`SingleInstanceLock` GC drop + uncapped JVM heap:** `Main.kt` discarded the `SingleInstanceLock` reference (allowing `FileChannel` GC/Cleaner release and concurrent instance launches), while `desktop/build.gradle.kts` had no `-Xmx` bound.
- **Changes implemented:**
  - `ui/.../presentation/preview/PreviewBridges.kt` & `LocalThumbnailFetcher.kt`: Added `PlatformVideoThumbnailer` abstraction + `allowRawVideoDecode` flag (`false` by default for Desktop, `true` in `android/.../MediaModule.kt` where Coil's `VideoFrameDecoder` is registered), capped raw `fileResult` fallback to `MimeTypes.isImage(mime)` files `<= 48 MiB`.
  - `desktop/.../media/DesktopPreviewBridges.kt` & `di/DesktopModules.kt`: Added `DesktopVideoThumbnailer` using cached `ffmpeg` frame extraction (`Semaphore(2)`, `4s` timeout watchdog, `2 MiB` output cap, disk cache under `cacheDir/local-video-thumbs`).
  - `desktop/.../media/player/ComposeVideoSurface.kt`: Replaced leaking surface with `ComposeVideoFrameSink` using a 3-slot ping-pong `ByteArray` ring, coalesced `SwingUtilities.invokeLater` backpressure, direct `installPixels` without `allocPixels`, and a 4-slot retired Skia `Bitmap` ring calling `.close()`.
  - `desktop/.../media/player/VlcPlayback.kt` & `DesktopMediaPlayer.kt`: Disabled Linux hardware decoding (`--avcodec-hw=none`) for software `vmem` stability, marshalled VLC listener callbacks onto the Swing EDT guarded by `AtomicBoolean disposed`, and offloaded `player.controls().stop(); player.release()` onto a dedicated daemon `releaseExecutor`.
  - `desktop/.../SingleInstanceLock.kt`, `Main.kt`, & `desktop/build.gradle.kts`: Retained `SingleInstanceLock` + shutdown hook `release()`, caught `OverlappingFileLockException` cleanly (closing the channel and returning `false`), and capped Desktop JVM heap at `-Xmx2048m`.
- **Verification & Package:**
  - Added regression suites `ui/.../LocalThumbnailFetcherTest.kt` and `desktop/.../DesktopVideoMediaRegressionTest.kt`.
  - Verified all 4 Gradle test suites pass (`111` suites / `373` tests: `shared` 87/299, `ui` 11/33, `desktop` 7/17, `android` 6/24; `0` failures, `0` errors, `0` skipped) and Clean Architecture check `CLEAN_ARCH_OK` (`0` violations).
  - Rebuilt Linux package (`./gradlew :desktop:packageDebUser --console=plain`): `desktop/build/deb/arzhiva_1.0.0_amd64.deb` (`130,328,532` bytes / `124.29 MiB`), confirmed `-Xmx2048m` in `Arzhiva.cfg`, and verified packaged `ComposeVideoFrameSink` + live 1080p `libVLC` playback stays flat in native memory (`frame=30 rssMB=391`, `frame=60 rssMB=393`, `frame=90 rssMB=394`, dropping to `endMB=297` after `sink.close()` and `factory.release()`).

### 17. Zero-Bloat Cache Cleanup, Safe Move ("Free Space"), Direct App + Telegram Deletion & Channel Isolation
- **Zero-Bloat Cache, Scratch & Orphan Cleanup:**
  - Updated [StorageInspector.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/core/files/StorageInspector.kt), [AndroidFileImporter.kt](android/src/main/java/com/drdisagree/teledrive/core/files/AndroidFileImporter.kt), and [DesktopFileImporter.kt](desktop/src/main/kotlin/com/drdisagree/teledrive/desktop/files/DesktopFileImporter.kt) so `isStagedPath`, `isStaged`, `sweepOrphans`, `clearUploadScratch`, and `clearAllUploadScratch` also cover `cacheDir/cross_imports` and `cacheDir/upload-thumbs` (plus `clearUploadThumbnail` and `pruneOldestFirst` helpers).
  - Updated [TransferExecutor.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/core/transfer/TransferExecutor.kt) to clean `cacheDir/upload-thumbs/<fileId>.jpg` in `finally` for both single-file and multi-part uploads.
  - Updated [CacheRepositoryImpl.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/data/repository/CacheRepositoryImpl.kt) (with `FileDao?` and `TransferDao?` wired) and [TransferDao.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/data/local/dao/TransferDao.kt) (`hasActiveTransfers()`) so `refreshStats()`, `clearTemp()`, `clearThumbnails()`, and `enforceLimit(maxBytes)` account for and prune `upload-thumbs`, unreferenced `cross_imports`, and `local-video-thumbs`, and invoke `telegramClient.clearDownloadedFiles()` when idle (`!hasActiveTransfers()`) and over the total or TDLib cache cap (`maxOf(256 MiB, maxBytes / 2)`).
  - Wired `CacheRepository.enforceLimit` after queue drain in [TransferQueueDrainer.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/core/transfer/TransferQueueDrainer.kt) (`TransferDrainResult.COMPLETED`) and scheduled 12h cache enforcement + 24h `TrashRepository.clearExpired` maintenance in [DesktopMaintenanceScheduler.kt](desktop/src/main/kotlin/com/drdisagree/teledrive/desktop/transfer/DesktopMaintenanceScheduler.kt).
- **Safe Move (`deleteAfterUpload`) & 1-Tap Free Up Device Space (DB v21):**
  - Bumped Room database version to `21` in [TeleDriveDatabase.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/data/local/database/TeleDriveDatabase.kt), added `MIGRATION_20_21` (`ALTER TABLE transfers ADD COLUMN deleteAfterUpload INTEGER NOT NULL DEFAULT 0`) to `ALL_MIGRATIONS` in [Migrations.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/data/local/database/Migrations.kt), updated [21.json](shared/schemas/com.drdisagree.teledrive.data.local.database.TeleDriveDatabase/21.json), and updated migration test harnesses ([LegacyDatabase.kt](shared/src/desktopTest/kotlin/com/drdisagree/teledrive/data/local/LegacyDatabase.kt), [Migration19To20Test.kt](shared/src/desktopTest/kotlin/com/drdisagree/teledrive/data/local/Migration19To20Test.kt), [ReleaseUpgradeMigrationTest.kt](shared/src/desktopTest/kotlin/com/drdisagree/teledrive/data/local/ReleaseUpgradeMigrationTest.kt)).
  - Added per-transfer `deleteAfterUpload` to [TransferEntity.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/data/local/entity/TransferEntity.kt), [TransferTask.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/domain/model/TransferTask.kt), [TransferMapper.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/data/mapper/TransferMapper.kt), `TransferDao.setDeleteAfterUpload`, [TransferRepository.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/domain/repository/TransferRepository.kt), and [TransferRepositoryImpl.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/data/repository/TransferRepositoryImpl.kt) (`enqueueMoveUpload`).
  - Updated `TransferExecutor.releaseLocalCopy` to delete verified user local copies when `transfer.deleteAfterUpload` is set OR on `BACKUP` transfers when `prefs.deleteAfterUpload` is active.
  - Updated [UploadReviewDialog.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/components/dialog/UploadReviewDialog.kt) with `"Upload & Keep on Device"` vs `"Move to Cloud & Free Space"` selection cards, threaded `deleteAfterUpload` & `targetChatId` through [PendingImport.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/files/PendingImport.kt), [FolderConflict.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/files/FolderConflict.kt), [FilesViewModel.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/files/FilesViewModel.kt), and [HomeViewModel.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/home/HomeViewModel.kt), and added 1-tap `Free Space` reclaimable banners across [FilesScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/files/FilesScreen.kt), [MultiSourceFilesBrowser.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/files/MultiSourceFilesBrowser.kt), and [HomeScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/home/HomeScreen.kt) (with `LocalDeleteConsentLauncher` support).
- **Direct Permanent Deletion (App + Telegram) & Desktop Trash Cleanup:**
  - Updated [TrashRepositoryImpl.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/data/repository/TrashRepositoryImpl.kt) so `deleteFolderPermanently` handles active (untrashed) folders by moving them to trash in-chat first and deleting all descendant files and Telegram messages, and cleans up `cross_imports` staged copies in `deleteStagedCopy`.
  - Added shared `DeleteChoiceDialog` (`"Move to Trash"` vs `"Delete from App & Telegram"`) in [ConfirmDialog.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/components/dialog/ConfirmDialog.kt) and wired direct permanent deletion across [FilesScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/files/FilesScreen.kt), [GalleryScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/gallery/GalleryScreen.kt) (+ [GalleryViewModel.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/gallery/GalleryViewModel.kt)), [CollectionScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/collection/CollectionScreen.kt) (+ [CollectionViewModel.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/collection/CollectionViewModel.kt)), [SearchScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/search/SearchScreen.kt) (+ [SearchViewModel.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/search/SearchViewModel.kt)), [PreviewScreen.kt](android/src/main/java/com/drdisagree/teledrive/presentation/preview/PreviewScreen.kt), [DesktopPreviewScreen.kt](desktop/src/main/kotlin/com/drdisagree/teledrive/desktop/ui/DesktopPreviewScreen.kt), [HomeScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/home/HomeScreen.kt), and [PreviewViewModel.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/preview/PreviewViewModel.kt).
- **Channel Switching & Data Isolation Fixes:**
  - Fixed `FileDao.observeAlbumsScoped` cover subquery (`AND c.chatId IS :chatId`) and added `namesInFolderScoped` / `namesInFolderExcludingScoped` in [FileDao.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/data/local/dao/FileDao.kt) and [FreeName.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/data/sync/FreeName.kt).
  - Added `targetChatId` scoping to `resolveImportFolder`, `folderNamesIn`, `fileIdsNamed`, `importLocalFile`, `findDuplicate`, and `reviveTrashedCopy` in [FileRepository.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/domain/repository/FileRepository.kt) and [FileRepositoryImpl.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/data/repository/FileRepositoryImpl.kt), setting `sourceId = "tg:<chatId>"` on imported files.
  - Updated `FilesViewModel.selectSource`, `uploadEntriesToSource`, and [FilesScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/files/FilesScreen.kt) so switching Telegram channel tabs calls `channelRepository.switchTo(chatId)`, aligns strip selection with `activeChannelId`, and routes `Local -> Telegram` uploads/moves to the selected destination channel's `legacyChatId`.
- **Tests, Packaging & Verification:**
  - Added regression test suites [Migration20To21AndChannelIsolationTest.kt](shared/src/desktopTest/kotlin/com/drdisagree/teledrive/data/local/Migration20To21AndChannelIsolationTest.kt), [SpaceCleanupAndDirectDeleteTest.kt](shared/src/desktopTest/kotlin/com/drdisagree/teledrive/core/transfer/SpaceCleanupAndDirectDeleteTest.kt), and [FilesChannelAndMoveTest.kt](ui/src/desktopTest/kotlin/com/drdisagree/teledrive/presentation/files/FilesChannelAndMoveTest.kt) (and updated test fakes in [BackupScanTest.kt](shared/src/desktopTest/kotlin/com/drdisagree/teledrive/data/repository/BackupScanTest.kt) and [DesktopMobileParityRenderTest.kt](ui/src/desktopTest/kotlin/com/drdisagree/teledrive/presentation/qa/DesktopMobileParityRenderTest.kt)).
  - Verified all 4 Gradle test suites pass (`114` suites / `381` tests: `shared` 89/305, `ui` 12/35, `desktop` 7/17, `android` 6/24; `0` failures, `0` errors, `0` skipped) and Clean Architecture check `CLEAN_ARCH_OK` (`0` violations).
  - Built release packages (`./gradlew :desktop:packageDebUser :android:assembleRelease -PsplitAbis=true --console=plain`):
    - `desktop/build/deb/arzhiva_1.0.0_amd64.deb`: `130,435,432` bytes (`124.39 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-arm64-v8a-release.apk`: `19,470,869` bytes (`18.57 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-armeabi-v7a-release.apk`: `18,347,307` bytes (`17.50 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-x86_64-release.apk`: `19,314,072` bytes (`18.42 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-x86-release.apk`: `19,939,827` bytes (`19.02 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-universal-release.apk`: `46,139,507` bytes (`44.00 MiB`)

### 18. Desktop PDF Category Scan Fix, Home Header Navigation & Clouds & Drives UI/UX Polish
- **Desktop & Cross-Platform Local Category Scanning Fixes (`This Device -> PDFs`):**
  - Updated [DeviceFileCategoryMatcher.kt](shared/src/commonMain/kotlin/com/drdisagree/teledrive/core/files/DeviceFileCategoryMatcher.kt) to skip heavy build/toolchain/dependency cache subtrees (`.dart_tool`, `.pub-cache`, `.cargo`, `.rustup`, `.npm`, `.nvm`, `pods`, `.next`, `.nuxt`, `00-toolchains`, `toolchains`, `android-sdk`, `/android/sdk/`, `/cmake-build-`, Windows system trees) during automatic category discovery without limiting explicit folder browsing.
  - Updated [JvmLocalFileSystemBridge.kt](shared/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/providers/local/JvmLocalFileSystemBridge.kt) (`DEFAULT_SCAN_DEPTH = 14`, `PER_SUBTREE_MAX_VISITED = 35_000`, `DEFAULT_MAX_VISITED = 160_000`) to detect default `user.home` roots, scan standard user folders (`Downloads`, `Documents`, `Desktop`, etc.) completely first, and allocate an isolated inspection budget per depth-1 subtree (`scanWithSubtreeFairness`) so heavy repositories/SDKs never starve deep user PDFs (depth 8+).
  - Updated [DesktopLocalFileSystemBridge.kt](desktop/src/main/kotlin/com/drdisagree/teledrive/desktop/files/DesktopLocalFileSystemBridge.kt) to parse Linux `~/.config/user-dirs.dirs`, include `/run/media`, `/run/media/$USER`, `/media/$USER`, `/mnt`, `/Volumes`, and accessible secondary partitions (`extraSearchRoots`) even when `local:device` uses default `user.home`.
  - Updated [AndroidLocalFileSystemBridge.kt](android/src/main/java/com/drdisagree/teledrive/core/files/AndroidLocalFileSystemBridge.kt) so default external storage root still uses MediaStore fast-path alongside bounded folder scanning.
- **Home Top-Left Navigation Fix (`Clouds & Drives`):**
  - Updated [DriveAvatarSwitcher.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/components/menu/DriveAvatarSwitcher.kt) to accept `onClick` with press feedback and `Role.Button` semantics while keeping vertical drag drive-cycling intact.
  - Updated [HomeScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/home/HomeScreen.kt) so clicking the top-left active channel avatar OR the top-left `ArzhivaBrandMark` (in local mode) navigates directly to `Clouds & Drives` (`onOpenChannels`), and wired [AppNavigationShell.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/AppNavigationShell.kt) top-left sidebar brand row to `Route.Channels`.
- **Manage -> Clouds & Drives UI/UX Upgrade & Local Folder Picker:**
  - Updated [ChannelsScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/channels/ChannelsScreen.kt) to deduplicate Telegram vault sources from `Device & Cloud Drives`, add a top `StorageOverviewCard` (`Active: ...`, `Browse Files` CTA, reclaimable space shortcut), add provider-colored icon tiles to `StorageSourceRow`, render 2-column cards on wide viewports, replace uppercase/technical jargon (`Multi-Part 512M+`, `SHA-256`) with calm plain labels (`Large Files`, `Network Drive (WebDAV)` with explicit `Copy` button), add direct `"Open"`/`"Use"` + `"Browse Files"` actions on `ChannelRow`, and replace the oversized disconnected-Telegram empty wall with a compact inline connect card.
  - Updated [AddSourceDialog.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/channels/AddSourceDialog.kt) with a graphical `Choose Folder…` button (`LocalFolderPicker`) for adding pinned `Local Folder` sources on Desktop and Android.
- **Tests, Packaging & Verification:**
  - Added deep-PDF and toolchain-exclusion test in [LocalStorageProviderTest.kt](shared/src/desktopTest/kotlin/com/drdisagree/teledrive/providers/local/LocalStorageProviderTest.kt), [DesktopLocalFileSystemBridgeTest.kt](desktop/src/test/kotlin/com/drdisagree/teledrive/desktop/files/DesktopLocalFileSystemBridgeTest.kt), and Compose UI tests in [HomeTopLeftAndChannelsUiTest.kt](ui/src/desktopTest/kotlin/com/drdisagree/teledrive/presentation/home/HomeTopLeftAndChannelsUiTest.kt).
  - Verified all 4 Gradle test suites pass (`116` suites / `386` tests: `shared` 89/306, `ui` 13/38, `desktop` 8/18, `android` 6/24; `0` failures, `0` errors, `0` skipped) and Clean Architecture check `CLEAN_ARCH_OK` (`0` violations).
  - Rebuilt release packages (`./gradlew :desktop:packageDebUser :android:assembleRelease -PsplitAbis=true --console=plain`):
    - `desktop/build/deb/arzhiva_1.0.0_amd64.deb`: `130,475,628` bytes (`124.43 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-arm64-v8a-release.apk`: `19,472,049` bytes (`18.57 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-armeabi-v7a-release.apk`: `18,348,491` bytes (`17.50 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-x86_64-release.apk`: `19,315,256` bytes (`18.42 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-x86-release.apk`: `19,941,007` bytes (`19.02 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-universal-release.apk`: `46,140,687` bytes (`44.00 MiB`)

### 19. Search Duplicate Filter Row Fix, Clouds & Drives Layout Declutter & Local WebDAV Clarity
- **Search Screen Duplicate Source Filter Row Fix:**
  - Removed two redundant copy-pasted `if (state.sources.size > 1 || state.tags.isNotEmpty())` filter chip rows from the pre-search empty state and zero-results empty state in [SearchScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/search/SearchScreen.kt), retaining the single canonical source/tag filter bar in the search header.
- **Clouds & Drives Decluttering, Responsive Spacing & WebDAV Label Clarity:**
  - Added explicit `horizontalArrangement = Arrangement.spacedBy(12.dp)` and `verticalArrangement = Arrangement.spacedBy(2.dp)` in [ArzhivaChrome.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/designsystem/ArzhivaChrome.kt) (`ArzhivaSectionHeader`) so section titles/subtitles never crowd trailing action controls.
  - Updated [ChannelsScreen.kt](ui/src/jvmCommonMain/kotlin/com/drdisagree/teledrive/presentation/channels/ChannelsScreen.kt) to remove duplicate competing CTAs (`Add Cloud` inside `StorageOverviewCard`, `Add Folder` inside `sources-header`, and duplicate `Connect` inside `vaults-header` when Telegram is disconnected), simplify narrow-viewport `StorageOverviewCard` actions to a single `"Open"` button (plus a full-width `"Free X on Device"` button only when reclaimable space exists), make the disconnected Telegram banner stack cleanly on narrow screens, add clear vertical section separation (`Modifier.padding(top = 10.dp)`), and rename the desktop local WebDAV card clearly to `"Local WebDAV Server"` with responsive wide/narrow Port + Start/Stop/Rotate Token controls.
- **Tests, Packaging & Verification:**
  - Updated [HomeTopLeftAndChannelsUiTest.kt](ui/src/desktopTest/kotlin/com/drdisagree/teledrive/presentation/home/HomeTopLeftAndChannelsUiTest.kt) for the `"Local WebDAV Server"` label and added `SearchScreen renders source filter chip row exactly once before searching` asserting `All Sources` and `This Device` each appear once.
  - Verified all 4 Gradle test suites pass (`116` suites / `387` tests: `shared` 89/306, `ui` 13/39, `desktop` 8/18, `android` 6/24; `0` failures, `0` errors, `0` skipped), Clean Architecture check `CLEAN_ARCH_OK` (`0` violations), and visual inspection of desktop `Clouds & Drives` render.
  - Rebuilt release packages (`./gradlew :desktop:packageDebUser :android:assembleRelease -PsplitAbis=true --console=plain`):
    - `desktop/build/deb/arzhiva_1.0.0_amd64.deb`: `130,475,882` bytes (`124.43 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-arm64-v8a-release.apk`: `19,479,213` bytes (`18.58 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-armeabi-v7a-release.apk`: `18,355,655` bytes (`17.51 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-x86_64-release.apk`: `19,322,420` bytes (`18.43 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-x86-release.apk`: `19,948,171` bytes (`19.02 MiB`)
    - `android/build/outputs/apk/release/Arzhiva-1.0.0-universal-release.apk`: `46,147,851` bytes (`44.01 MiB`)

### 20. Release `v2.0.0` Bump, GNU AGPLv3 Copyleft License & Bilingual Documentation
- **License Hardening (`GNU AGPLv3` + Brand Protection):**
  - Transitioned ARZHIVA from Apache 2.0 to **GNU Affero General Public License v3.0 (`LICENSE`)** starting with `v2.0.0` (fully compatible with upstream Apache 2.0 TeleDrive and desktop `VLCJ` GPLv3) to prevent proprietary closed-source forks or network-hosted clones without full source disclosure.
  - Preserved the full upstream Apache License 2.0 text in `THIRD_PARTY_LICENSES/APACHE-2.0.txt` and added explicit ARZHIVA trademark/brand-name protection plus upstream attribution in `NOTICE` and `ui/src/commonMain/composeResources/values/strings.xml`.
- **Version & Bilingual README Upgrade:**
  - Bumped `gradle/libs.versions.toml` to `appVersion = "2.0.0"` and `appVersionCode = "2"`.
  - Upgraded `README.md` with a user-first explanation, `v2.0.0` download matrix (including an explicit experimental/unsigned note for macOS `.dmg`), and added full RTL Persian documentation in `docs/README.fa.md`.
