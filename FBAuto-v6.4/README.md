# FB Auto v6.4

Android app `com.autopost.reels`, version 6.4 (versionCode 65), copied from v6.3.1. AdHub is configured for release mode. Existing `top` and `home` slots remain, with a square `startup` slot.

On a fresh launcher open while no post is active, the startup screen shows the app logo, name, current version, the startup ad, Update and Continue. The cached AdHub site manifest is read immediately; the service refresh runs in the background. Continue builds the normal page in the same MainActivity instance. A post running, alarm, notification, service, WakeActivity or explicit MainActivity intent does not enter the startup screen.

The Update action reads `apps["fb-auto"].file` from the cached site manifest and refreshes it in the background. It accepts HTTPS URLs on github.com under `/digitalrandom2/`; release redirects are limited to five hops on HTTPS `github.com`, `objects.githubusercontent.com` or `release-assets.githubusercontent.com`. It checks exact bytes and SHA-256, then checks package name, requested version and signing certificate against the installed app. Android PackageInstaller presents the confirmation screen. Android 8+ install permission guidance opens when needed. Installation is refused while a post is running, when a post is due, or when a scheduled post is due within 10 minutes. The site response is capped at 512 KiB. The cached APK is deleted after the installer session is committed or fails.

`adhubEndpoint` and `adhubTest` are Gradle properties in `gradle.properties`; release uses the production AdHub endpoint and `adhubTest=false`. The bundled `adhub-1.6.0.aar` is binary. Its view supports square 640 × 640 display units and its 2,000 px image-dimension limit accepts 1280 × 1280 artwork. Its cache byte limit is 5 MiB, so 2 MiB artwork is below that limit; the binary does not establish a separate server-side upload cap. AdHub 1.3.0 has no public creative-visible getter, so startup reads its private `AdBannerView.shown` SDK state.

## Verification

32 pure Java checks passed using JDK 17 (version/URL/size/hash and startup gate rules). JUnit was not run. Android compilation was attempted but `javac` could not read `%LOCALAPPDATA%\Android\Sdk\platforms\android-35\android.jar` (`Access is denied`). No Gradle wrapper is present. GitHub Actions supervisor build remains needed.
