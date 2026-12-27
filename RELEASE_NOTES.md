## What's New

- **Zero-limit in-app updates**: Switched the Android updater from GitHub's rate-limited REST API to direct release redirects and asset downloads, so update checks work reliably without hitting API limits.
- **In-app release notes**: Update prompts now display the major changes for each release directly inside Settings before you download.
- **Hero & UI polish**: Fixed hero scalloped frame layout, Qibla hub and Tracker streak badge alignment, Bangla/English countdown clipping, and Tracker day-detail bottom sheet framing.
- **Simpler, private backups**: Removed the experimental Google Drive cloud backup flow and unnecessary auth dependencies. Local JSON export/import and Android Auto Backup remain active.
- **Release notes automation**: Every future release will automatically carry curated major changes from `RELEASE_NOTES.md` alongside a clean fallback summary of changes since the previous tag.
