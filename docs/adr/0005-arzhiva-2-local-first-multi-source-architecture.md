# ADR 0005: ARZHIVA 2.0 — Local-First Multi-Source Architecture

- **Status:** Accepted (Implemented in Phases 0–4)
- **Date:** 2026-12-13
- **Supersedes / Extends:** ADR 0001–0004 (single-Telegram-vault onboarding model)

## Context

ARZHIVA 1.x forced Telegram API/phone onboarding at first install and wired core file/transfer flows directly to `TelegramClient`. Users wanted a **local-first multi-source personal file manager** that opens directly to local device files on first launch, connects Telegram vaults and cloud/NAS providers (S3/R2/B2/ArvanCloud, WebDAV, SMB, SFTP) on demand, transfers files locally over Wi-Fi without cloud round-trips, searches across all sources offline, and exposes files to host operating systems — **without** introducing self-hosted server dependencies, Docker/PostgreSQL backends, heavy OCR/ML models, or restrictive GPL/AGPL code.

## Decision

1. **Local-First Entry & On-Demand Telegram Vaults:**
   - Start destination is always `Route.Home` paired with an automatic `local:device` `StorageSource` ensured via Room v20 (`MIGRATION_19_20`).
   - TDLib only starts automatically when stored Telegram credentials exist; connecting Telegram moves cleanly to an on-demand action from Home, Sources & Vaults (`ChannelsScreen`), or Settings.

2. **Vendor-Neutral Multi-Source Core (Apache-2.0 / MIT Stack):**
   - **Room v20 Content-Location Graph:** Separates `ContentObjectEntity` (SHA-256 content identity + EXIF media metadata) from `FileLocationEntity` (per-source presence across `StorageSourceEntity`), alongside `FileVersionEntity`, `TagEntity`/`FileTagEntity`, and `UnifiedSearchFtsEntity` (`@Fts4`).
   - **Operational Providers implementing `StreamingStorageProvider`:**
     - `LocalStorageProvider` (`JvmLocalFileSystemBridge` on Desktop, `AndroidLocalFileSystemBridge` + `SimpleStorage` Apache-2.0 on Android).
     - `TelegramStorageProviderAdapter` (zero-knowledge `AES-256-GCM` `512 MiB` chunked vault).
     - `S3StorageProvider` (Ktor OkHttp + AWS SigV4 for AWS S3, Cloudflare R2, Backblaze B2, ArvanCloud, MinIO).
     - `WebDavStorageProvider` (Ktor OkHttp RFC 4918 `PROPFIND`/`MKCOL`/`PUT`/`GET`/`MOVE`/`DELETE`).
     - `SmbStorageProvider` (`com.hierynomus:smbj` Apache-2.0 for LAN/NAS shares).
     - `SftpStorageProvider` (`com.hierynomus:sshj` Apache-2.0 for SSH/SFTP servers).
   - **Cross-Source Transfer:** `CrossSourceTransferCoordinator` streams bytes between any pair of registered `StreamingStorageProvider`s with SHA-256 verification and optional destination encryption.

3. **Zero-Config LAN Transfers (LocalSend Protocol v2):**
   - Embedded Ktor CIO receiver (`LocalSendServer`) and Ktor OkHttp sender (`LocalSendClient`) + UDP multicast peer discovery (`LocalSendDiscovery` on `224.0.0.167:53317`) following LocalSend Protocol v2 (Apache-2.0), streaming directly to Local folders or any enabled `StorageSource`.

4. **Unified Index, Dedupe & Versioning:**
   - `UnifiedSearchRepositoryImpl` provides sanitized FTS4 prefix search with source and tag filters.
   - `StorageInsightsAnalyzer.analyzeCrossSourceMirrors` distinguishes same-source redundant duplicates from verified local+cloud SHA-256 mirrors eligible for safe **"Free Up Local Space"**.
   - `FileVersionRepositoryImpl` tracks version history, retention pruning, and SHA-256 verification.

5. **OS-Native File Access & EXIF Metadata:**
   - `DesktopLocalWebDavServer` exposes enabled sources under `/sources/<sourceId>/` on `127.0.0.1` (while preserving legacy read-only vault paths).
   - Android `ArzhivaDocumentsProvider` (`android.provider.DocumentsProvider`) surfaces enabled sources directly inside Android's system Files picker.
   - `AndroidMediaMetadataExtractor` (`ExifInterface`) and `DesktopMediaMetadataExtractor` (`ImageMetadataReader`) extract capture time, camera make/model, and GPS coordinates.

## Consequences

- **Positive:** Immediate offline utility on install; full multi-cloud & LAN NAS flexibility; Apache-2.0 license purity preserved; zero server infrastructure required.
- **Trade-offs:** Adding Ktor, SimpleStorage, SMBJ, and SSHJ increases Android release binary footprint slightly (tracked in `docs/CHANGES_FROM_UPSTREAM.md` and enforced < 25 MiB arm64 split APK).
