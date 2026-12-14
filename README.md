<div align="center">

# ARZHIVA

**Free, open-source file manager for Android, Windows, and Linux — encrypt and upload phone or PC files to unlimited Telegram cloud storage and safely free up device space.**

**English** · [**فارسی (Persian)**](docs/README.fa.md)

[![License: GNU AGPLv3](https://img.shields.io/badge/License-AGPLv3-234E5E.svg)](LICENSE)
[![Release v2.0.0](https://img.shields.io/github/v/release/erfanhita/arzhiva?color=6E5528)](https://github.com/erfanhita/arzhiva/releases/latest)
[![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF.svg)](https://kotlinlang.org/docs/multiplatform.html)
[![Compose Multiplatform](https://img.shields.io/badge/UI-Compose_Multiplatform-4285F4.svg)](https://www.jetbrains.com/compose-multiplatform/)

Running out of phone or laptop storage and tired of monthly cloud subscriptions?  
ARZHIVA opens straight to your local device files with zero sign-up walls, lets you encrypt and upload photos, videos, and 20+ GiB files into unlimited Telegram cloud storage (or your own S3, WebDAV, SMB/NAS, and SFTP drives), reclaims local space safely in one tap, and transfers files over local Wi-Fi even while VPNs are turned on.

If ARZHIVA helps your workflow or KMP architecture research, consider starring the repository.

[Download (`v2.0.0`)](#download-prebuilt-installers-v200) · [What It Does](#what-arzhiva-does-for-you) · [Quick Start](#quick-start-in-3-steps) · [Security Model](#security--privacy-model) · [Architecture & ADRs](#architecture--adrs) · [Product Page](https://erfanhita.com/projects/arzhiva/)

</div>

---

## Real Interface Showcase

| Desktop File Explorer & Encrypted Cloud (`1280×800`) | Clouds, Drives & Local WebDAV (`127.0.0.1:8551`) |
| :---: | :---: |
| ![ARZHIVA desktop file explorer and vault view](./docs/screenshots/arzhiva-desktop-vault.webp) | ![ARZHIVA desktop channels and WebDAV bridge](./docs/screenshots/arzhiva-desktop-files.webp) |

| Android File Manager & Cloud Browser | Sync Phone / PC Account (QR & PIN) |
| :---: | :---: |
| ![ARZHIVA Android mobile file vault browser](./docs/screenshots/arzhiva-mobile-vault.webp) | ![ARZHIVA Sync Phone and PC QR pairing dialog](./docs/screenshots/arzhiva-ui-3.webp) |

| Send Nearby Desktop (Wi-Fi + VPN Bypass Active) | Send Nearby Android (Wi-Fi + VPN Bypass Active) |
| :---: | :---: |
| ![ARZHIVA Desktop Send Nearby discovering phone with VPN Wi-Fi bypass active](./docs/screenshots/arzhiva-desktop-nearby.webp) | ![ARZHIVA Android Send Nearby discovering desktop with VPN Wi-Fi bypass active](./docs/screenshots/arzhiva-mobile-nearby.webp) |

---

## What ARZHIVA Does for You

- **Unlimited Encrypted Telegram Cloud (Past the 2 GiB Limit):** Turn a private Telegram channel into free unlimited cloud storage. Client-side `AES-256-GCM` locks both file contents and filenames before upload, automatically splitting large files (`20+ GiB`) into resumable `512 MiB` chunks verified with `SHA-256`.
- **Safe "Move to Cloud & Free Space":** Review exact file counts and sizes before uploading, then let ARZHIVA verify `SHA-256`-matched cloud mirrors so you can free up phone or laptop storage in one tap.
- **Instant Local-First File Manager (No Telegram Required):** Opens directly to your phone or computer folders on first launch with one-tap categories (Photos, Videos, PDFs, Documents, Audio, Archives), inline thumbnails, and hidden system files filtered out by default.
- **Phone-to-PC & Cloud-to-Device Wi-Fi Transfer With VPNs On (`Send Nearby`):** Built-in **LocalSend v2** support (`HTTP`/`HTTPS` on port `53317`) sends files between Android, Windows, and Linux without USB cables or internet usage. Stream files directly from connected **Telegram, S3, WebDAV, SMB/NAS, or SFTP** drives to nearby devices (or save incoming files directly to a cloud vault), switch cleanly to **Reverse-Pull fallback** when firewalls block one direction, and isolate LAN sockets (`224.0.0.167:53317`) on physical Wi-Fi and mobile hotspot interfaces so `v2ray`, `Hiddify`, `Clash`, or `WireGuard` stay connected without dropping internet. Supports **Quick Save**, **PIN protection**, **manual IP entry**, and **Android 17 `ACCESS_LOCAL_NETWORK`**.
- **All Clouds & Home Drives in One Workspace:** Pair local folders and Telegram channels with **S3** (AWS, Cloudflare R2, Backblaze B2, ArvanCloud, MinIO), **WebDAV**, **SMB/NAS** network shares, and **SFTP** servers.
- **Universal Previews, Offline Search & OS Mounting:** Search offline across every source (`FTS4`) with tags and file versioning; preview camera RAW, SVG, PSD, multi-page PDFs, Office documents, archives (`ZIP`/`7z`/`TAR`), SQLite DBs, and 70+ code formats; mount encrypted clouds via Desktop **Local WebDAV Server** (`127.0.0.1:8551`) or Android **Files** (`DocumentsProvider`).

---

## Comparison: Plain Telegram vs. ARZHIVA `v2.0.0`

| Capability | Plain Telegram Saved Messages | ARZHIVA `v2.0.0` |
| :--- | :--- | :--- |
| **File & Filename Privacy** | Files and filenames sit readable on Telegram servers | `AES-256-GCM` encrypts bytes & filenames on device before upload |
| **Large Files (> 2 GiB / 4 GiB)** | Fails above single-message limit | Automatic `512 MiB` split, resume & `SHA-256` verification (`20+ GiB`) |
| **Freeing Up Device Storage** | Manual upload, manual delete, high risk of losing files | Guided **Move to Cloud & Free Space** with `SHA-256` mirror check |
| **Offline File Manager** | Needs active network & chat scrolling | Local-first file manager + offline `FTS4` search across 6 source types |
| **Phone-to-PC Without Internet** | Uploads through internet servers | Built-in **Send Nearby (LocalSend v2)** over Wi-Fi/Hotspot: VPN-safe discovery, Cloud-to-Device streaming, Receive-to-Cloud, Reverse-Pull & PIN |
| **OS File Explorer Mounting** | Must download manually inside chat | Local WebDAV bridge (`127.0.0.1:8551`) + Android `DocumentsProvider` |

---

## Download Prebuilt Installers (`v2.0.0`)

Prebuilt packages are published directly on [GitHub Releases](https://github.com/erfanhita/arzhiva/releases/latest):

| Platform | Package Format | Direct Download (`v2.0.0`) | Notes |
| :--- | :--- | :--- | :--- |
| **Android (Modern Phones)** | Signed ARM64 APK (`~18.6 MiB`) | [`Arzhiva-2.0.0-arm64-v8a-release.apk`](https://github.com/erfanhita/arzhiva/releases/download/v2.0.0/Arzhiva-2.0.0-arm64-v8a-release.apk) | Recommended for most Android phones |
| **Android (Universal)** | Signed Universal APK | [`Arzhiva-2.0.0-universal-release.apk`](https://github.com/erfanhita/arzhiva/releases/download/v2.0.0/Arzhiva-2.0.0-universal-release.apk) | Works on all Android CPU architectures |
| **Windows (x64)** | Windows Installer (`.msi`) | [`Arzhiva-2.0.0.msi`](https://github.com/erfanhita/arzhiva/releases/download/v2.0.0/Arzhiva-2.0.0.msi) | Includes bundled playback runtime |
| **Linux (Universal)** | Portable AppImage | [`Arzhiva-2.0.0-x86_64.AppImage`](https://github.com/erfanhita/arzhiva/releases/download/v2.0.0/Arzhiva-2.0.0-x86_64.AppImage) | Make executable (`chmod +x`) and run |
| **Ubuntu / Debian** | Debian Package (`.deb`) | [`arzhiva_2.0.0_amd64.deb`](https://github.com/erfanhita/arzhiva/releases/download/v2.0.0/arzhiva_2.0.0_amd64.deb) | Install via `sudo apt install ./arzhiva_2.0.0_amd64.deb` |
| **macOS (Apple Silicon)** | Disk Image (`.dmg`) | [`Arzhiva-2.0.0.dmg`](https://github.com/erfanhita/arzhiva/releases/download/v2.0.0/Arzhiva-2.0.0.dmg) | **Experimental / Unsigned** — built in CI, not yet tested on physical Mac hardware |

---

## Quick Start in 3 Steps

1. **Install and browse immediately:** Install the Android, Windows, or Linux package and browse your device files right away with zero account registration.
2. **Connect unlimited Telegram cloud or any drive (optional):** Open **Clouds & Drives** to attach S3, WebDAV, SMB/NAS, SFTP, or a private Telegram channel using your own free `api_id` and `api_hash` from [my.telegram.org](https://my.telegram.org) (BYOK — see [ADR 0004](docs/adr/0004-local-env-telegram-api-credentials.md)).
3. **Upload, free up space, or send over Wi-Fi:** Use **Move to Cloud** to back up and reclaim phone/PC storage, **Send Nearby** for direct Wi-Fi sharing, or turn on **Local WebDAV Server** (`127.0.0.1:8551`) on Desktop / open ARZHIVA in Android's **Files** app.

---

## Security & Privacy Model

| Layer | How ARZHIVA Protects Your Data |
| :--- | :--- |
| **Zero Intermediary Servers** | Your device connects directly to Telegram or your chosen cloud/NAS server. No central ARZHIVA backend or user account exists. |
| **On-Device Credentials** | Cloud keys and credentials are protected via Android Keystore or local desktop encryption. |
| **Inside Your Telegram Channel** | With encryption enabled, both file contents and filenames are encrypted on-device with `AES-256-GCM` prior to upload. |
| **Recovery & Deletion Control** | Only you hold your recovery passphrase, and deleting a file gives an explicit choice between Trash or permanent deletion from both the app and Telegram. |

---

## Building From Source & Running Tests

```bash
git clone https://github.com/erfanhita/arzhiva.git
cd arzhiva
cp .env.example .env
# Optional: put TELEGRAM_API_ID and TELEGRAM_API_HASH in .env (never commit .env!)

# Run all 387 automated tests across 116 Gradle suites (shared, ui, desktop, android)
./gradlew :shared:desktopTest :ui:desktopTest :desktop:test :android:testDebugUnitTest

# Run the Desktop JVM app
./gradlew :desktop:run

# Build release packages
./gradlew :android:assembleRelease
./gradlew :desktop:packageMsi
./gradlew :desktop:packageAppImage
./gradlew :desktop:packageDebUser
```

> **Security rule:** Never commit `.env`, `local.properties`, signing keystores (`*.jks`, `*.keystore`), or TDLib/TDLight session directories.

---

## Architecture & ADRs

ARZHIVA cleanly separates presentation, business rules, cryptography, and storage adapters across **`928` Kotlin Multiplatform files** (`Presentation -> Domain <- Data`, `0` Clean Architecture violations):

```text
arzhiva/
├── shared/                     # KMP core (commonMain, jvmCommonMain, androidMain, desktopMain)
│   └── .../teledrive/
│       ├── core/               # AES-256-GCM crypto, 512 MiB chunking, SHA-256, LocalSend v2, VPN bypass
│       ├── domain/             # Pure Kotlin models, StreamingStorageProvider ports, stateless use cases
│       ├── data/               # Room SQLite v21 + FTS4 unified search, tags, file versions, manifest codecs
│       └── providers/          # Local, Telegram MTProto, S3, WebDAV, SMB/NAS, SFTP adapters
├── ui/                         # Shared Compose Multiplatform screens & ViewModels
├── android/                    # Android shell, Media3 player, WorkManager, Keystore, DocumentsProvider
├── desktop/                    # Desktop JVM launcher, VLCJ playback, tray, Local WebDAV Server
└── docs/adr/                   # 5 Architecture Decision Records (0001–0005)
```

- [ADR 0001 — TeleDrive Foundation & Kotlin Multiplatform Clean Architecture](docs/adr/0001-teledrive-base-and-kmp-clean-architecture.md)
- [ADR 0002 — Multi-Provider Storage Abstraction](docs/adr/0002-storage-provider-abstraction.md)
- [ADR 0003 — 20 GiB File Chunking, Resume & Integrity Verification](docs/adr/0003-20gb-chunking-and-integrity-verification.md)
- [ADR 0004 — Local `.env` Telegram API Credentials Configuration](docs/adr/0004-local-env-telegram-api-credentials.md)
- [ADR 0005 — ARZHIVA 2.0 Local-First Multi-Source Architecture](docs/adr/0005-arzhiva-2-local-first-multi-source-architecture.md)

---

## License, Brand Policy & Attribution

- **License:** ARZHIVA (`v2.0.0+`) is licensed under the **[GNU Affero General Public License v3.0 (GNU AGPLv3)](LICENSE)**. Any redistributed modification or network-hosted derivative must disclose its complete source code under GNU AGPLv3 and preserve all copyright and attribution notices.
- **Trademark & Brand Protection:** The names **"ARZHIVA"** and **"آرژیوا"**, application ID `com.arzhiva.app`, and ARZHIVA logo assets are **not** licensed for use in unofficial forks. Forks must adopt a distinct name, branding, and application ID (see [NOTICE](NOTICE)).
- **Upstream Attribution:** Derived from [`Mahmud0808/TeleDrive`](https://github.com/Mahmud0808/TeleDrive) (`Apache License 2.0`, preserved in [`THIRD_PARTY_LICENSES/APACHE-2.0.txt`](THIRD_PARTY_LICENSES/APACHE-2.0.txt)). See [NOTICE](NOTICE) and [docs/CHANGES_FROM_UPSTREAM.md](docs/CHANGES_FROM_UPSTREAM.md).
- **Maintainer:** [Erfan Hita](https://github.com/erfanhita) · [erfanhita.com](https://erfanhita.com/) · [English Product Page](https://erfanhita.com/projects/arzhiva/) · [صفحه فارسی محصول](https://erfanhita.com/fa/projects/arzhiva/)

---

## Support Independent Development

ARZHIVA is built and maintained independently under GNU AGPLv3 with no ads, trackers, or paid tiers. If it helps your workflow, optional USDT contributions help support ongoing maintenance and multi-platform testing.

<details>
<summary><strong>View USDT (BNB Smart Chain · BEP20) details & QR code</strong></summary>

<br>

| Field | Value |
| :--- | :--- |
| **Cryptocurrency** | USDT (Tether) |
| **Network** | BNB Smart Chain |
| **Standard** | `BEP20` |

**Wallet Address (click copy icon on the right):**

```text
0x8035a4dEbC778803934A343FF27a2C702eb70BcA
```

<img src="./docs/assets/usdt-bep20-qr.jpg" alt="QR code for USDT wallet address 0x8035a4dEbC778803934A343FF27a2C702eb70BcA on BNB Smart Chain (BEP20)" width="210" height="210" />

> **Warning:** Only send USDT via BNB Smart Chain (BEP20). Sending assets through another network may result in permanent loss of funds.

</details>
