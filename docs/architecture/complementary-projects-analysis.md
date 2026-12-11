# Complementary Projects Analysis (Phase 1 Selection)

TeleDrive (`Mahmud0808/TeleDrive`) is the permanent foundation of this codebase. Below is a concise evaluation of complementary repositories reviewed for reusable patterns and architectural upgrades—selecting **only** high-value components without importing unrelated runtimes or replacing TeleDrive's Kotlin Multiplatform engine.

| Repository | Stack | Notable Capabilities | Adopted / Adapted in Phase 1 | Deferred / Excluded |
| --- | --- | --- | --- | --- |
| **TeleDrive** *(Base)* | Kotlin Multiplatform, Compose Multiplatform, TDLib/tdlight, Room KMP, AES-256-GCM | Offline Room index, 512 MiB split/resume (`FileParts`, `PartUploader`, `PartDownloader`), streaming decryption, backup & recovery | Preserved as the core engine | Stock M3 purple/blue presentation replaced by bespoke Vault Atelier UI |
| **caamer20/Telegram-Drive** | Rust, Tauri, React | Fast large-file pipeline, clean chunk telemetry, end-to-end verification | Rolling transfer telemetry (ETA + part progress), strict download SHA-256 verification on single & multi-part transfers | Rust/Tauri runtime |
| **Hilbras/OmniCloud** | TypeScript | Client-side E2E key separation & multi-target storage modeling | Multi-provider abstraction contracts (`StorageProvider` / `StorageProviderRegistry`) | Node/web server backend |
| **NeritonDias/telecollection** | Go, Wails | Simple personal-drive UX & collection tagging | Clean drive/provider separation in Vault UI | Go/Wails runtime |
| **Sam8r/TGWebDrive** | JavaScript | WebDAV/REST sharing, streaming previews | Phase 2 capability flag design on `StorageCapabilities` | Central server / multi-user auth |
| **denilson-polonio/tcloud** | JavaScript | Zero-cost Telegram storage UX | Simplified `.env` runtime onboarding flow | Web-only backend |
| **rclone/rclone** | Go | Canonical storage backend interface (`Fs`, `Object`, `Features`), retry/hash discipline | Vendor-neutral `StorageProvider` + `StorageCapabilities` contracts for Google Drive, OneDrive, Dropbox, S3, WebDAV, Local | Go CLI / FUSE mount |
| **restic/restic** | Go | Content-addressed verification & snapshot integrity | Strict SHA-256 verification before marking local/downloaded files complete | Packfile repository format |
| **syncthing/syncthing** | Go | Deterministic conflict resolution (`KEEP_BOTH` timestamped conflict suffix) | `SyncConflictPolicy` & `SyncConflictResolver` in `domain/sync/` | P2P block-exchange protocol |
