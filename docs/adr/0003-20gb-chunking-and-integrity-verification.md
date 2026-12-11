# ADR 0003 — 20 GiB File Chunking, Resume & Integrity Verification

- **Status:** Accepted
- **Context:** Telegram enforces per-document size limits (~2 GiB regular / ~4 GiB premium), whereas users must store, browse, download, and verify 20+ GiB files as a single logical file.
- **Decision:** Preserve `FileParts.PART_SIZE = 512 MiB`, `PartUploader`, `PartDownloader`, `FilePartDao`, and `RemoteFileManifest.PART_VERSION`. Enforce SHA-256 verification on both multi-part reassembled files (`finishParts`) and single-part downloads (`finalizeDownload`) whenever `contentHash` is recorded, and expose part/speed/ETA telemetry.
- **Consequences:** Interrupted uploads resume from the last completed 512 MiB part, interrupted downloads resume from the last written part offset, and corrupted reassemblies are rejected before surfacing to the user.
