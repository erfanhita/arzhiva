# ARZHIVA

Cross-platform personal cloud storage for **Android**, **Windows**, **Linux**, and **macOS** backed by a private Telegram channel—with offline Room indexing, client-side AES-256-GCM encryption, automatic folder backup, 20+ GiB 512 MiB split/resume transfers with SHA-256 integrity verification, local WebDAV access, and LAN/QR device pairing.

- **Maintainer:** [Erfan Hita](https://github.com/erfanhita)
- **Repository:** [github.com/erfanhita/arzhiva](https://github.com/erfanhita/arzhiva)
- **License:** Apache License 2.0 (derivative of `Mahmud0808/TeleDrive`, see [LICENSE](LICENSE) and [NOTICE](NOTICE))

## Local Configuration (Telegram API Keys)

ARZHIVA uses a bring-your-own-keys (BYOK) Telegram setup and never embeds `TELEGRAM_API_ID` or `TELEGRAM_API_HASH` in source control.

1. Obtain your `api_id` and `api_hash` from [my.telegram.org](https://my.telegram.org).
2. Copy `.env.example` to `.env` (gitignored) for local desktop development, or enter your keys directly inside the app during onboarding:
   ```bash
   cp .env.example .env
   ```
3. Never commit `.env`, `local.properties`, keystores (`*.jks`, `*.keystore`), or TDLib/TDLight session directories.

## Architecture (Clean Architecture + Kotlin Multiplatform)

ARZHIVA follows modern **Kotlin Multiplatform & Compose Multiplatform Clean Architecture** with strict unidirectional dependencies (`Presentation -> Domain <- Data`):

```text
.
├── shared/                     # KMP core library (commonMain, jvmCommonMain, androidMain, desktopMain)
│   └── src/.../teledrive/
│       ├── core/               # Cross-cutting infrastructure (crypto, transfer, media, telegram, files, pairing, network, power, proxy, publish, security, update)
│       ├── di/                 # Centralized Koin DI modules (SharedCommonDiModules, SharedJvmDiModules)
│       ├── domain/             # Pure Kotlin business layer (zero Room/TDLib/Koin dependencies)
│       │   ├── insights/       # Storage analytics engine
│       │   ├── model/          # Domain entities & value objects
│       │   ├── pairing/        # LAN & QR device pairing contracts
│       │   ├── repository/     # Repository & port interfaces (FileRepository, ChannelRepository, CacheRepository, DriveMaintenance, LocalDataWiper, ...)
│       │   ├── storage/        # Vendor-neutral multi-provider StorageProvider contracts (ADR 0002)
│       │   ├── sync/           # Conflict resolution & sync safety guards
│       │   ├── usecase/        # Stateless domain use cases (ObserveStorageInsightsUseCase, RunStartupMaintenanceUseCase, MakeAvailableOfflineUseCase, ...)
│       │   └── webdav/         # Local WebDAV controller contract
│       ├── data/               # Outermost persistence, remote & synchronization layer
│       │   ├── local/          # Room KMP database, DAOs, entities, migrations (ALL_MIGRATIONS), preferences, query builders
│       │   ├── mapper/         # Entity <-> Domain mappers
│       │   ├── remote/telegram/# Telegram manifest & folder-state codecs
│       │   ├── repository/     # Concrete *RepositoryImpl implementations only
│       │   └── sync/           # Folder state merging, manifest publishing, snapshot & ownership repair engines
│       └── providers/telegram/ # Telegram MTProto StorageProvider adapter
│
├── ui/                         # Shared Compose Multiplatform UI & ViewModels
│   └── src/.../teledrive/presentation/
│       ├── ArzhivaApp.kt & AppNavigationShell.kt
│       ├── components/         # Reusable UI grouped by responsibility (collection, dialog, file, menu, pointer, qr, scroll, skeleton, status)
│       ├── designsystem/       # Arzhiva Glass tokens, surfaces, modular components & self-contained ArzhivaIcons
│       ├── media/ & permissions/
│       ├── navigation/ & theme/
│       ├── platform/           # Platform UI bridges (picker, qr, system)
│       └── <features>/         # Feature-scoped screens & ViewModels (applock, channels, collection, files, gallery, home, note, onboarding, pairing, preview, proxy, search, settings, transfers, trash)
│
├── android/                    # Thin Android launcher, Media3 player, WorkManager, Keystore & TDLib JNI client
│   └── .../presentation/preview/{player,pdf,archive,link}
│
├── desktop/                    # Thin Desktop JVM launcher, VLCJ player, tray, local WebDAV & TDLight client
└── docs/adr/                   # Architecture Decision Records (ADR 0001–0004)
```

## Build & Verification

### Run All Unit Tests
```bash
./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest
```

### Android Builds
```bash
# Debug APKs (per-ABI + universal)
./gradlew :android:assembleDebug

# Release APKs (R8 full shrinking + resource shrinking + locale filtering)
./gradlew :android:assembleRelease
```

### Desktop Builds
```bash
# Run desktop app
./gradlew :desktop:run

# Distributable app image
./gradlew :desktop:createDistributable

# Platform packages
./gradlew :desktop:packageDebUser       # Linux .deb
./gradlew :desktop:packageAppImage      # Linux AppImage
./gradlew :desktop:packageMsi           # Windows .msi
./gradlew :desktop:packageDmg           # macOS .dmg
```

## License & Attribution

Licensed under the **Apache License 2.0** — see [LICENSE](LICENSE) and [NOTICE](NOTICE). ARZHIVA is a redesigned, Clean Architecture derivative of [Mahmud0808/TeleDrive](https://github.com/Mahmud0808/TeleDrive).
