# ADR 0001 — TeleDrive Foundation & Kotlin Multiplatform Clean Architecture

- **Status:** Accepted
- **Context:** We need a cross-platform (Android + Linux/Windows/macOS Desktop) personal Telegram Cloud Storage app with offline Room indexing, E2E encryption, auto-backup, and 20+ GiB file support.
- **Decision:** Keep `Mahmud0808/TeleDrive` as the permanent codebase with its four Gradle modules (`:shared`, `:ui`, `:android`, `:desktop`) and strict unidirectional dependency rule (`presentation -> domain <- data`, with TDLib/TDLight isolated behind `TelegramClient`).
- **Consequences:** Existing Room schemas (`shared/schemas/`), crypto (`StreamCrypto`), transfer engine (`PartUploader`/`PartDownloader`), and Koin DI graphs remain intact while new features extend cleanly via interfaces.
