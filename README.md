# FB-Auto-Extensions

**Facebook Auto Post ("FB Auto")** — an Android app by Digital Random that posts Reels, Photos and Text to Facebook
and Facebook Lite automatically, every day, on your schedule.

- 🔗 **Link jobs:** paste your own TikTok profile or YouTube channel link. FB Auto downloads each new video once, fits it
  to 9:16 for Reels, trims it, writes its caption and posts it.
- 📁 **Folder jobs:** videos, photos or .txt texts from a folder on the device.
- 📘 Facebook and ⚡ Facebook Lite, each with its own jobs and times; posts go to the Page that's open in each app.
- 📣 Telegram & email reports, 🔒 setup check, 📍 Page + IP location at the top of the app.
- **One APK** for real Android phones **and** emulators (LDPlayer, MuMu, BlueStacks, Nox, MEmu) — detected at runtime.

## Repository layout

| Path | What |
|---|---|
| `FBAuto-v6.2/` | The Android project (Gradle). Each new version goes in a new `FBAuto-v…` folder. |
| `.github/workflows/build-apk.yml` | Builds the newest `FBAuto*` folder and uploads `FBAuto-v<version>-debug-<run>.apk`. |
| `docs/FB-Auto-v6.0-Screens-Flows-Features.pdf` | Illustrated guide: every screen, flow and feature. |
| `docs/screens/` | The guide pages as images, plus the v6.1 top strip. |
| `docs/FB-Auto-review-and-new-flows.pdf` | Code review and the design of the v6 interface. |
| `docs/HANDOFF.md` | Complete technical handoff (every flow, function, setting and rule). |

## Build the APK

1. Open **Actions → Build FBAuto APK → Run workflow** (leave the folder box empty: it picks the newest `FBAuto*` folder).
2. When the run finishes, download **FBAuto-v6.2-debug-N.apk** from the run's page (Artifacts).
3. If it fails, the error is on the run's Summary page under **Annotations**.

## Install

1. Install the APK on the phone or in the emulator window (allow "install unknown apps").
2. Open FB Auto: the **Setup check** shows what to switch on (Accessibility, Notification access, battery).
   After every update: Accessibility → FB Auto → switch **OFF and ON** again.
3. Add a posting job (link or folder), choose the times, and turn the switch on.

Emulator settings: Android 11+ (LDPlayer 14, MuMu 12), 4 CPU cores, 4096 MB RAM, phone resolution 720×1280 DPI 320
(portrait), Android language English. If an older "FB Auto LD" app is installed in an emulator, uninstall it first.

## Signing

Builds are signed with the key in `FBAuto-v6.2/app/fbauto.keystore` so updates install over each other. This repository
is public, so that key is public too — fine for testing; use a private key (GitHub Secrets) before giving the app to
customers.

Only post content you own or have permission to post.
