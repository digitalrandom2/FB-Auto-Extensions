# Development handoff: FB Auto v6.4

Project: `FBAuto-v6.4/`, Java Android app id `com.autopost.reels`, version 6.4 / versionCode 65. Based on v6.3.1. Release-mode AdHub retains `top` and `home` and adds `startup`.

MainActivity always arms Reports and LinkGrabber, writes its open log and chooses setup. A separate `StartupScreen` view is shown only for a fresh MAIN + LAUNCHER intent while `Poster.isBusy()` is false. Continue or the two-second no-ad/no-update close builds the normal view in the same MainActivity instance, then runs its resume hooks once. It reads the private cached `/v1/site` manifest before an asynchronous refresh and always offers Continue. Scheduled and explicit MainActivity entry points do not carry the launcher category. MainActivity's ticker, renderer, listener and delayed callbacks guard use before build and after destruction.

The update path parses `apps["fb-auto"].file`, accepts HTTPS github.com URLs under `/digitalrandom2/`, then permits up to five HTTPS redirects on github.com, objects.githubusercontent.com and release-assets.githubusercontent.com. It verifies exact byte count and SHA-256, confirms package id/version and installed signing certificate, and commits through PackageInstaller so Android asks the user. Android 8+ unknown-source permission is checked and its settings page is opened when needed. Installs are blocked during a post and when a scheduled post is due within 10 minutes. The 512 KiB site response cap, canceled-download cleanup and PackageInstaller failure cleanup are in UpdateManager.

`adhubEndpoint` is a Gradle property and `adhubTest=false` in this release config. The bundled ad library is `adhub-1.6.0.aar`, built from digital-random-adhub `sdks/android` (branch `claude/startup-ad-place`). It accepts square art up to 1 MB, and `setMaxHeight` lets the startup ad be bigger than a banner. There is no public question for "is an ad showing", so `Ads.hasCreative` reads the private field `AdBannerView.shown`.

Test results are in TEST_REPORT.md. There is no Gradle wrapper; GitHub Actions builds with the private key. Android can need FB Auto switched off and on in Accessibility after an update.
