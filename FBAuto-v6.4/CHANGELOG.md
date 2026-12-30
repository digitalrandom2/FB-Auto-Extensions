# Changelog

## 6.4
- New app icon: the post with a clock from the Digital Random website.
- Added a launcher-only startup screen with square AdHub startup slot and cached/background site manifest refresh.
- Added user-initiated update download, progress, exact size/SHA-256 verification, installed package and signer checks, and Android PackageInstaller confirmation.
- Added install permission guidance and active-post checks. Posting/scheduling/accessibility implementation copied unchanged from v6.3.1.
- Restricted GitHub release redirects, added the site response cap and prevented install during posts due within 10 minutes.
- Added startup lifecycle cleanup, throttled download progress, partial APK cleanup and tests for redirect, due-soon, per-app show=false, offline, missing file and launcher-only rules.
