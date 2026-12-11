# ADR 0002 — Multi-Provider Storage Abstraction

- **Status:** Accepted
- **Context:** Phase 1 operates exclusively on Telegram MTProto, while Phase 2+ must support Google Drive, OneDrive, Dropbox, S3, WebDAV, and Local Storage without rewriting the core domain or transfer UX.
- **Decision:** Define vendor-neutral contracts in `shared/src/commonMain/.../domain/storage/` (`StorageProvider`, `StorageProviderType`, `StorageCapabilities`, `StorageModels`, `StorageProviderRegistry`) and isolate all Telegram/MTProto/FloodWait/512 MiB chunking inside `providers/telegram/TelegramStorageProviderAdapter`.
- **Consequences:** Future storage backends implement `StorageProvider` and register in `StorageProviderRegistry` with zero impact on domain models or ViewModels.
