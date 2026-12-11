# ADR 0004 — Local `.env` Telegram API Credentials Configuration

- **Status:** Accepted
- **Context:** API ID and API Hash must never be hardcoded in tracked source files or logged, yet local builds and desktop runs should read `.env` automatically for effortless startup and future rotation.
- **Decision:** Store `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` in gitignored `.env` (with `.env.example` committed). Provide `EnvTelegramCredentialsParser` and `TelegramEnvCredentialsProvider` in `:shared`, implemented by `DesktopEnvCredentialsProvider` (reads `.env` / `../.env` / `~/.local/share/TeleDrive/.env` / OS env) and `AndroidEnvCredentialsProvider` (reads `BuildConfig` fields populated at build time from root `.env` if present). `TelegramAuthRepositoryImpl` prioritizes user-stored encrypted credentials and falls back seamlessly to `.env`.
- **Consequences:** Zero secrets in source or git history, simple plain-file editing, and automatic runtime loading by `TelegramClient`.
