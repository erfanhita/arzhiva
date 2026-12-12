<div align="center">

# ARZHIVA

**Open-source, client-side encrypted personal cloud storage for Android, Windows, Linux, and macOS.**

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-234E5E.svg)](LICENSE)
[![Release v1.0.0](https://img.shields.io/github/v/release/erfanhita/arzhiva?color=6E5528)](https://github.com/erfanhita/arzhiva/releases/latest)
[![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF.svg)](https://kotlinlang.org/docs/multiplatform.html)
[![Compose Multiplatform](https://img.shields.io/badge/UI-Compose_Multiplatform-4285F4.svg)](https://www.jetbrains.com/compose-multiplatform/)

Turn private Telegram channels into a zero-knowledge encrypted cloud vault with `AES-256-GCM` chunks, offline Room SQLite search, `512 MiB` resumable splitting (`20+ GiB` files), local `WebDAV` mounting, and LAN/QR cross-device pairing.

If ARZHIVA is useful for your workflow or KMP architecture study, consider giving the repo a **Star**.

[Download Installers (`v1.0.0`)](#download-prebuilt-installers-v100) · [Setup Guide](#quick-start--telegram-api-setup) · [Architecture & ADRs](#architecture--adrs) · [Product Page](https://erfanhita.com/projects/arzhiva/)

</div>

---

## Real Interface Showcase

| Desktop Encrypted Vault (`1280×800`) | Storage Channels & Local WebDAV (`127.0.0.1:8551`) |
| :---: | :---: |
| ![ARZHIVA desktop file explorer and vault view](./docs/screenshots/arzhiva-desktop-vault.webp) | ![ARZHIVA desktop channels and WebDAV bridge](./docs/screenshots/arzhiva-desktop-files.webp) |

| Android Vault Browser | Cross-Device LAN & QR Pairing |
| :---: | :---: |
| ![ARZHIVA Android mobile file vault browser](./docs/screenshots/arzhiva-mobile-vault.webp) | ![ARZHIVA LAN Wi-Fi and QR pairing dialog](./docs/screenshots/arzhiva-ui-3.webp) |

---

## Why ARZHIVA? (Comparison with Plain Telegram Storage)

| Capability | Plain Telegram Saved Messages | ARZHIVA (`v1.0.0`) |
| :--- | :--- | :--- |
| **Zero-Knowledge File & Filename Privacy** | Files & metadata sit readable on Telegram servers | `AES-256-GCM` encrypts bytes & metadata on device before upload |
| **Large Media (> 2 GiB / 4 GiB limits)** | Fails above client single-file limit | Automatic `512 MiB` split & resume with `SHA-256` verification (`20+ GiB`) |
| **Desktop File Explorer Integration** | Requires manual download inside chat | Built-in local WebDAV bridge (`127.0.0.1:8551`) for OS mounts |
| **Offline Folder & Vault Browsing** | Needs active connection to inspect chats | Local Room SQLite catalog browsable offline |
| **Shared Multi-OS Codebase** | Separate clients | `839` Kotlin files via Compose Multiplatform + `100` unit tests |

---

## Download Prebuilt Installers (`v1.0.0`)

Prebuilt signed packages are ready directly on [GitHub Releases](https://github.com/erfanhita/arzhiva/releases/latest) — no local build required:

| Platform | Package Format | Direct Download (`v1.0.0`) |
| :--- | :--- | :--- |
| **Windows (x64)** | Windows Installer (`.msi`) | [`Arzhiva-1.0.0.msi`](https://github.com/erfanhita/arzhiva/releases/download/v1.0.0/Arzhiva-1.0.0.msi) |
| **Linux (Universal)** | Portable AppImage (`.AppImage`) | [`Arzhiva-1.0.0-x86_64.AppImage`](https://github.com/erfanhita/arzhiva/releases/download/v1.0.0/Arzhiva-1.0.0-x86_64.AppImage) |
| **Ubuntu / Debian** | Debian Package (`.deb`) | [`arzhiva_1.0.0_amd64.deb`](https://github.com/erfanhita/arzhiva/releases/download/v1.0.0/arzhiva_1.0.0_amd64.deb) |
| **macOS** | Disk Image (`.dmg`) | [`Arzhiva-1.0.0.dmg`](https://github.com/erfanhita/arzhiva/releases/download/v1.0.0/Arzhiva-1.0.0.dmg) |
| **Android (Modern Phones)** | Signed ARM64 APK | [`Arzhiva-1.0.0-arm64-v8a-release.apk`](https://github.com/erfanhita/arzhiva/releases/download/v1.0.0/Arzhiva-1.0.0-arm64-v8a-release.apk) |
| **Android (Universal)** | Signed Universal APK | [`Arzhiva-1.0.0-universal-release.apk`](https://github.com/erfanhita/arzhiva/releases/download/v1.0.0/Arzhiva-1.0.0-universal-release.apk) |

---

## Quick Start & Telegram API Setup

ARZHIVA uses a bring-your-own-keys (**BYOK**) setup ([ADR 0004](docs/adr/0004-local-env-telegram-api-credentials.md)). No shared middleware server sits between your device and Telegram, and API credentials are never embedded in the repository.

### 1. For End Users (Prebuilt Installers)
1. Visit [my.telegram.org](https://my.telegram.org) and create an app under **API development tools** to get your `api_id` and `api_hash`.
2. Launch ARZHIVA and enter your `api_id` + `api_hash` directly on the onboarding screen (with optional proxy support for restricted networks).
3. Sign in with your Telegram account and pick or create a private target channel. Every upload is encrypted locally before leaving your device.
4. *(Desktop WebDAV)* Enable the local WebDAV toggle inside ARZHIVA and mount `http://127.0.0.1:8551` in your OS file manager or media player.

### 2. For Developers (Building From Source)

```bash
git clone https://github.com/erfanhita/arzhiva.git
cd arzhiva
cp .env.example .env
# Add TELEGRAM_API_ID and TELEGRAM_API_HASH inside .env (never commit .env!)
```

Run tests or build directly via Gradle:

```bash
# Run all 100 unit tests across 4 Gradle suites (shared, ui, desktop, android)
./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest

# Launch Desktop JVM app directly
./gradlew :desktop:run

# Build release Android APKs & desktop packages
./gradlew :android:assembleRelease
./gradlew :desktop:packageMsi       # Windows
./gradlew :desktop:packageAppImage  # Linux portable
./gradlew :desktop:packageDebUser   # Ubuntu / Debian
./gradlew :desktop:packageDmg       # macOS
```

> **Security rule:** Never commit `.env`, `local.properties`, keystores (`*.jks`, `*.keystore`), or TDLib/TDLight session directories.

---

## Architecture & ADRs

ARZHIVA separates business rules, cryptography, storage providers, and UI cleanly across `839` tracked Kotlin files using unidirectional dependencies (`Presentation -> Domain <- Data`):

```text
arzhiva/
├── shared/                     # Kotlin Multiplatform core (commonMain, jvmCommonMain, androidMain, desktopMain)
│   └── .../teledrive/
│       ├── core/               # AES-256-GCM crypto, 512 MiB chunking, SHA-256, WebDAV, LAN pairing, proxy
│       ├── domain/             # Pure Kotlin domain models, StorageProvider ports, stateless use cases
│       ├── data/               # Room KMP SQLite DB + migrations, manifest codecs, sync conflict repair
│       └── providers/telegram/ # Telegram MTProto StorageProvider adapter
├── ui/                         # Shared Compose Multiplatform screens, Arzhiva Glass tokens & ViewModels
├── android/                    # Android shell, Media3 player, WorkManager, Android Keystore, TDLib JNI
├── desktop/                    # Desktop JVM launcher, VLCJ media playback, tray, WebDAV server, TDLight
└── docs/adr/                   # 4 Architecture Decision Records
```

Documented tradeoffs live in [`docs/adr/`](docs/adr/):
- [ADR 0001 — TeleDrive Foundation & Kotlin Multiplatform Clean Architecture](docs/adr/0001-teledrive-base-and-kmp-clean-architecture.md)
- [ADR 0002 — Multi-Provider Storage Abstraction](docs/adr/0002-storage-provider-abstraction.md)
- [ADR 0003 — 20 GiB File Chunking, Resume & Integrity Verification](docs/adr/0003-20gb-chunking-and-integrity-verification.md)
- [ADR 0004 — Local `.env` Telegram API Credentials Configuration](docs/adr/0004-local-env-telegram-api-credentials.md)

---

## Frequently Asked Questions (Technical & Security)

**Can Telegram read my filenames or file contents stored with ARZHIVA?**
No. ARZHIVA encrypts every `512 MiB` chunk and metadata manifest locally with `AES-256-GCM` on your device before TDLib uploads opaque blocks to your private Telegram channel.

**Do I need an external backend server or monthly subscription?**
No. There is zero intermediary backend or subscription fee. Your device communicates directly with Telegram over TDLib/MTProto while storing search indexes locally inside SQLite Room.

**Which operating systems are supported in `v1.0.0`?**
Prebuilt installers are published for Windows (`.msi`), Linux (`.AppImage` and `.deb`), macOS (`.dmg`), and Android (`.apk`), compiled from the shared Kotlin Multiplatform core.

---

## License, Maintainer & Links

- **Maintainer:** [Erfan Hita](https://github.com/erfanhita) · [erfanhita.com](https://erfanhita.com/) · [Product Showcase](https://erfanhita.com/projects/arzhiva/)
- **License & Attribution:** Licensed under the [Apache License 2.0](LICENSE) — see [NOTICE](NOTICE). ARZHIVA is a Clean Architecture Kotlin Multiplatform derivative of [`Mahmud0808/TeleDrive`](https://github.com/Mahmud0808/TeleDrive).
