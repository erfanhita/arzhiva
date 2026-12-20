# Project Workspace Rules — ARZHIVA

## Mandatory Changelog Rule (`docs/CHANGES_FROM_UPSTREAM.md`)
- Whenever you make **any** code, UI, build, architecture, configuration, or documentation change in this repository, you **MUST** record that change accurately in `docs/CHANGES_FROM_UPSTREAM.md` before finishing the task.
- Include:
  - What changed (feature, bugfix, refactor, optimization, or removal)
  - Affected modules / key files
  - Any measurable impact (e.g., build size, test count, timeouts) and verification status
- Keep `docs/CHANGES_FROM_UPSTREAM.md` clean, chronological/grouped by topic, and free of unverified claims.

## Mandatory Shared UI Component Reuse Rule
- **Before writing any new UI widget, button, filter chip/bar, banner, card, dialog, or empty state**, search `ui/src/jvmCommonMain/kotlin/com/arzhiva/presentation/designsystem/` and sibling screens in the same feature area for an existing component and reuse it directly (extending it with optional parameters if needed rather than duplicating it).
- All storage sources (This Device, Downloads, Google Drive, Telegram, S3, WebDAV, SMB, SFTP) **MUST** use the exact same shared UI patterns and components — for example, `CategoryFilterPill` for category/type filter chips, `ArzhivaActionPill` for toolbar action clusters, `ArzhivaPrimaryButton` / `ArzhivaSecondaryButton` for buttons, `ArzhivaBadgeChip` for status/quota pills, `ArzhivaInlineBanner` for info tips, and `ArzhivaEmptyState` for empty states.
- **Do NOT** introduce mismatched one-off shapes, heights, colors, or duplicate components for the same UX role across different tabs or providers.
- For media players (video/audio seekbars, timestamps, and skip back/forward controls), **always** force `LayoutDirection.Ltr` so playback timelines behave consistently in RTL languages.
