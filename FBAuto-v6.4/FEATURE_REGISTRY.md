# Feature registry

| Feature | v6.4 |
|---|---|
| AdHub `top` and `home` | Preserved, release mode |
| Startup AdHub slot | `startup`, square AdBannerView |
| Startup launch gating | Fresh MAIN + LAUNCHER only; suppressed while Poster is busy |
| Startup continue | Builds the normal page in the existing MainActivity instance; resume hooks run once |
| Manifest | `/v1/site`, cached in private preferences and refreshed asynchronously |
| Update checks | Numeric dotted version comparison; missing file and `show:false` mean no update |
| Download checks | HTTPS github.com/digitalrandom2 path; up to 5 HTTPS redirects on the three approved GitHub hosts; exact byte count and SHA-256 |
| Install checks | Same package, requested version and signing certificate; PackageInstaller user confirmation |
| Install scheduling | Blocks active posts and posts due now or within 10 minutes |
| Installer permission | Android 8+ settings guidance |
| Cleanup | Cancel on leaving startup; remove partial APK and delete APK after commit/failure |
| Site response | 512 KiB maximum |
| AdHub implementation | Gradle endpoint property, test=false; bundled 1.3.0 binary AAR |
| Posting behavior | Copied unchanged from v6.3.1; update refuses while posting |
