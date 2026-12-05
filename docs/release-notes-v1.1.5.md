# ExLeitor 1.1.5

- Added a saved Compact/Extended gallery layout preference. Extended is the default and requests the E-Hentai thumbnail layout.
- Fixed thumbnail parsing for E-Hentai Extended rows (`.gl1e img`).
- Search and Popular refresh when the catalog or gallery layout changes.
- Improved image loading with bounded retries for temporary CDN and connection failures.
- Beta diagnostic log export remains limited to beta builds and is not shown in this stable version.

Build verification: `./gradlew assembleRelease`.
