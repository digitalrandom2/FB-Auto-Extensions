# Facebook Auto Post ("FB Auto") v6.2 — complete handoff (every flow, function and feature)

**v6.3 (versionCode 63), December 27, 2026:** v6.2 plus two ad places from Digital Random | AdHub, in test mode, in
`FBAuto-v6.3/`. Read its section in `FBAuto-v6.3/README.md`; everything below still applies. Tested on an Android 9
emulator with a local AdHub service, not on a phone.

**v6.4 (versionCode 65):** see `FBAuto-v6.4/DEVELOPMENT_HANDOFF.md`. Adds launcher-only startup screen, square startup AdHub place,
cached `/v1/site` update checks, verified APK download and Android PackageInstaller confirmation. Tested with 50 unit tests and in LDPlayer;
see `FBAuto-v6.4/TEST_REPORT.md`.

Version **6.2** (versionCode 62), December 25, 2026. Files sent in chat: `FBAuto-v6.2.zip` (source),
`FBAutoPost-2-upload.zip` (repo-root layout: `FBAuto-v6.2/` + `.github/workflows/build-apk.yml`), `build-apk.yml`
(GitHub workflow), `FB-Auto-v6.0-Screens-Flows-Features.pdf` (17-page illustrated guide; screens drawn from the code;
also as images `screens/page-03.png` … `page-17.png`, plus `screens/top-strip.png` for v6.1),
`FB-Auto-review-and-new-flows.pdf` (12-page design review).
**To continue in a new chat:** attach `FBAuto-v6.2.zip` + this file and say **"continue FB Auto from v6.2"**.

**Status:** **v6.2 builds on GitHub** (Dec 26): repo **`digitalrandom2/FB-Auto-Extensions`** (public; Claude has push
access via the connected GitHub account), run #1 `51901135634` — `assembleDebug` BUILD SUCCESSFUL, unit tests BUILD
SUCCESSFUL, APK `FBAuto-v6.2-debug-1.apk` = **194 MB** (4 ABIs). So the youtubedl-android interop compiled as written.
**Not yet run on a device.** Last version confirmed on a real device: v4.8-era behaviour on the user's tablet (Dec 8).

**Related project note:** `AutoVDO 3.0 (Digital Random | Auto VDO) — design handoff.md` — the user's other app (Kotlin,
`com.digitalrandom.autovdo`, tested on a Galaxy Note 10+) whose **Edit styles** (shape 9:16/1:1/4:5, zoom 100–200%,
focus left/middle/right/auto/follow subject, speed 1×–3× keeping pitch, quality up to 4K, H.264/H.265, metadata
wipe/random/keep) are what the user wants in FB Auto's auto edit. Asked the user for the Auto VDO 2.6 source to port
its editor (not received yet). FB Auto v6.1 still only fits 9:16 + trims, for link jobs only.

---

## 1. What the app is

An Android app (Java, Facebook-style UI built in code, no layout XML) that posts **Reels (videos), Photos and Text**
to Facebook **fully automatically on a daily schedule**, by operating the **Facebook app** (`com.facebook.katana`) and/or
**Facebook Lite** (`com.facebook.lite`) through an **AccessibilityService** — tapping, typing and pressing Back like a
person. Every action is written to the log before it is done.

Items come from **posting jobs**. A job = app (📘 Facebook / ⚡ Lite) × type (🎬 Reels / 🖼 Photos / 📝 Text), so up to
6 jobs. Each job's items come from a **📁 folder** the user fills, or (Reels only) a **🔗 link** to the user's **own**
TikTok/YouTube channel: FB Auto downloads new videos, fits them to 9:16, trims them, captions them and posts them.

Posts go to **whatever profile/Page is open** in that app (the user opens the Page once and leaves it; FB Auto never
switches Pages). Reports go to **Telegram and/or email**.

Runs on **real Android phones** and **emulators** (LDPlayer incl. Chinese edition, MuMu, BlueStacks, Nox, MEmu) —
**one APK** (v6.2); phone vs emulator is detected at runtime.

---

## 2. Identity, build and CI

- Package/namespace/app ID `com.autopost.reels`, name "Facebook Auto Post" / "FB Auto". **One APK** (v6.2; the v5.2–6.1
  `phone`/`ldplayer` flavors were removed, `app/src/ldplayer` deleted): `defaultConfig.ndk.abiFilters 'arm64-v8a',
  'armeabi-v7a', 'x86_64', 'x86'` (~150–200 MB). Old "FB Auto LD" (`com.autopost.reels.ld`) on emulators → uninstall.
- `Device.emu()` = runtime detection (`Device.emulatorName()`: build strings via tested `nameFrom(all, abi)` — ldplayer/
  ldmnq/changzhi → LDPlayer, mumu/nemu/netease → MuMu, bluestacks/bstk, nox, microvirt/memu, vbox86/ranchu/goldfish/
  sdk_gphone/emulator → Emulator, any x86 ABI → Emulator; then files /system/bin/ldinit, nemuVM-prop, nox-prop,
  microvirt-prop, bstfolderd) unless the user overrides in More → 🖥 Device type (base pref `deviceKind`
  auto/phone/emulator; `Device.init(c)` called from `Poster.initLog`). Helpers `buildName`, `badge`, `where`, `exampleName`.
- minSdk 24, target/compile 34, AGP 8.5.2, Gradle 8.7, JDK 17, Java 11 source. `buildFeatures.buildConfig true`.
- Signing: private key in the GitHub Actions secrets `FBAUTO_KEYSTORE_BASE64` + `FBAUTO_KEYSTORE_PASSWORD`, made with
  `tools/new-signing-key.ps1` (every build installs over the previous one). Never commit a key or password. The old
  `fbauto.keystore` is public in the git history: do not use it again.
- Dependencies: `io.github.junkfood02.youtubedl-android:library:0.18.1` + `:ffmpeg:0.18.1` (yt-dlp + Python +
  ffmpeg + quickjs, GPL-3.0), `platform('org.jetbrains.kotlin:kotlin-bom:1.8.22')`; tests JUnit 4.13.2.
  `packaging.jniLibs.useLegacyPackaging true` (binaries run from nativeLibraryDir), META-INF license/notice excludes.
  APKs are ~60–100 MB because of Python/ffmpeg.
- Icon: the Digital Random "DR" logo on white (`mipmap-*`; `ic_launcher_mono` for themed icons). Full logo with text (not used on a screen yet): `drawable-nodpi/app_logo.png`.
- Module `:fakefb` = a fake `com.facebook.katana` for emulator tests (has a "deadEndShare" mode). No fake Lite.
- **GitHub (current): `digitalrandom2/FB-Auto-Extensions`** — layout: `FBAuto-v6.2/` (project), `.github/workflows/
  build-apk.yml`, `docs/` (guide PDF, review PDF, `screens/*.png`, `HANDOFF.md`), root `README.md`, `.gitignore`.
  Claude pushes to `main` and runs the workflow with `gh workflow run build-apk.yml` / `gh run watch` (artifact download
  into the Claude workspace is blocked by its network rules; read size/errors from `gh run view --log`).
- Older repo: public `naysambo/FBAutoPost-2` (versions up to FBAuto-8 / ReelsAutoPoster; Claude has no push access).
  Each version goes in a new folder (FBAuto-1 … FBAuto-8, FBAuto-v4.9, FBAuto-v6.2 …). Workflow `.github/workflows/build-apk.yml` (also inside the zip): picks the newest
  `FBAuto*` folder (`sort -V`, or input `project_dir`), reads `versionName`, runs `:app:assembleDebug`, uploads
  `FBAuto-v<ver>-debug-<run>.apk`, then `:app:testDebugUnitTest` (continue-on-error). (Dec 25: no push access to
  FBAutoPost-2; Dec 26: user created FB-Auto-Extensions and connected GitHub as digitalrandom2 → pushed there.) Build errors: run Summary → "Annotations" (logs need sign-in).
- After installing an update: Accessibility → FB Auto → switch OFF and ON (Android often disables it on update).
- Local verification (Claude workspace): stub `R` + stub `BuildConfig` (VERSION_NAME, APPLICATION_ID) in
  `/tmp/cc/gen`, library stubs in `/tmp/cc/stubout`, `javac --release 11` against `/tmp/tools/android-34.jar`; unit tests
  via a JUnit stand-in (`Run`). Lesson: a stub R once hid a wrong namespace — always check `app/build.gradle`.
  Lesson: classes used by unit tests must not create Android objects (e.g. `Handler`) in static fields.

---

## 3. Source files (app/src/main/java/com/autopost/reels)

| File | Role |
|---|---|
| `Poster` | AccessibilityService: the posting engine, earnings reader, Page-name reader, pop-up closer, wake/lock, log |
| `Scheduler` | exact alarms for posting times over all jobs of both apps; due/retry logic; `Boot` receiver |
| `Prefs` | all settings per app (`Config`, per-type `TypeCfg`), counts, slots, recent, reservations |
| `Target` | 📘/⚡ app identity; `Target.wrap(ctx, app)` = per-app settings via a `Lite` ContextWrapper |
| `Folder` | scan folders (SAF tree or plain path), pick random, captions (.txt pairing), after-post move/delete, cleanup queue |
| `Gallery` | copy an item into the phone gallery (MediaStore, Android 10+) for the composer route; removes it after 30 min |
| `MediaProvider` | content provider `${applicationId}.media` that hands files to Facebook |
| `Uploads` | NotificationListenerService: Facebook/Lite upload %, Posted/Failed, Retry; forwards other notices to Reports |
| `Screen`, `Words`, `Vision` | reading the screen (accessibility nodes), label matching, screenshot pixel finders (Android 11+) |
| `Earnings`, `PageName` | earnings parsing/history/link; Page-name parsing |
| `Reports`, `ReportText`, `Notices`, `ReportsActivity` | Telegram/email reporting, message building, Facebook-notice classifier, settings screen |
| `LinkGrabber`, `LinkText`, `VideoEdit` | link jobs: download (yt-dlp), pure rules (tested), 9:16/trim (ffmpeg) |
| `IpLocation` (v6.1) | device's internet location from its public IP (HTTPS, free services), cached 30 min |
| `BaseActivity`, `MainActivity`, `JobActivity` | v6 UI: shared look; 4-tab main screen + top strip + setup; 4-step job editor |
| `Device` | build type, language/portrait/Android checks, device name, setup-done flag |
| `WakeActivity` | turns the screen on / dismisses a non-secure keyguard |

Manifest: `Poster` (accessibility, config `xml/accessibility_config.xml`: window state/content events, interactive
windows, gestures, screenshots), `Uploads` (notification listener), receivers `Scheduler`, `Scheduler$Boot`
(BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED), `Reports$Tick`, `LinkGrabber$Tick`; activities
`MainActivity` (launcher), `JobActivity`, `ReportsActivity`, `WakeActivity`; permissions KILL_BACKGROUND_PROCESSES,
SCHEDULE_EXACT_ALARM (≤32), USE_EXACT_ALARM, RECEIVE_BOOT_COMPLETED, WAKE_LOCK, INTERNET,
REQUEST_IGNORE_BATTERY_OPTIMIZATIONS; `<queries>` for katana, lite and SEND/SHARE_TO_REEL intents.

---

## 4. Settings and stored data

- `Target.wrap(c, app)`: FB = normal Context; LITE = `Lite` ContextWrapper mapping SharedPreferences
  `reels` → `reels_lite`, `reels_earnings` → `reels_earnings_lite`. So every Prefs/Earnings/Folder function works per app.
- **Shared (base "reels")**: `running` (the one on/off switch for everything), `lockAfter`, `deviceName`, `setupDone`,
  `jobApp`/`jobName` (post in progress, for cut-off release), `uiTarget` (old v5 screen).
- **Per app, per type** `<type>.` keys (type = reel/image/text): `enabled`, `every`, `everyHours`, `perDay`, `startTime`,
  `captionTxt`, `afterPost` (move/delete/keep), `source` (folder/link; reels only), `link`, `fit916`, `maxSec`, `keepDays`;
  folders `folder` (reels), `folderImage`, `folderText`. Per app: `textBg` (random/number/off), `bgNumber`, `appId`.
- Counts: `countDay`, `today.<type>`, `total.<type>`, `schedToday.<type>`; `lastSlotDone.<type>` ("yyyy-MM-dd HH:mm");
  `wakeRetried.<type>`; recent results (last 30, `name/ok/note/t`); picked/posted names (reservations); `goodShareWay`.
- Page name: `pageName`, `pageNameAt`, `pageNameBy` (names from before v4.3 ignored); `nameOnOpen` (unused since v6.0).
- Link state: prefs `links` (`<app>.at`, `<app>.result`, `updatedAt`); archive `files/links/<app>-reels.archive`;
  link job folder `<externalFilesDir>/links/<app>-reels`; work dir `cache/linkwork/<app>`.
- IP location (v6.1): prefs `iploc` (`ip`, `city`, `region`, `country`, `code`, `source`, `at`, `error`).
- Reports: prefs `reports` (settings, outbox ≤ 50, history 62 days, problems, notices, per-app keys prefixed `lite.`).
- Log: memory (600 lines) + `files/log.txt` (kept across updates).

---

## 5. Screens (v6.x)

### Top bar, top strip (v6.1) & problem bar
- Blue bar: "FB Auto" + "<device name> · v6.2 · 📱 Phone / 🖥 <emulator name>"; pill ● Running / ⏸ Stopped / ⚡ Working.
- **Top strip (white, under the bar, on every tab):** "POSTING TO" + one line per app that is installed or has jobs:
  "📘 MUO Feed ✓ ready" (green ✓ when installed + Accessibility on + Page known), "📘 Facebook · Page not read yet",
  "⚠️ not installed", "⚠️ not allowed" (Accessibility off). Tap a line = read that app's Page again (📘 opens ☰ Menu;
  ⚡ toast: tap your name ⌄ in Lite). Second line: "📍 🇰🇭 Phnom Penh, Cambodia · IP 203.0.113.5 · 5 min ago"
  ("Finding this device's location…", "Location unavailable (no internet?) · tap to retry"); tap = look up again.
- `IpLocation`: HTTPS GET `https://ipwho.is/` → else `https://ipapi.co/json/` → else `https://ipinfo.io/json`
  (8 s timeouts, no keys); cached 30 min; refreshed on resume and every ~20 s render if stale; a changed IP is logged
  "📍 Internet location changed: …". Approximate (provider/VPN location). `line()` and `flag()` are unit-tested.
- Red bar "⚠️ Posting can't work: fix N things ›" on every tab when there are **blocking problems** (Accessibility off,
  language not English/Khmer, LDPlayer landscape, phone with PIN/pattern lock, no Facebook app) → opens Setup check.
- Screen refreshes live every second; full redraw on resume, on engine changes (debounced) and every 20 s.

### ✅ Setup check (first open, red bar, More)
Rows that turn green by themselves: Language (Open language settings), Screen portrait (LD only), Android version
(warning < 11), "FB Auto can control Facebook" (Accessibility, Fix it), "Sees Facebook's upload progress" (notification
access, warning), "Runs in the background" (battery, warning), Screen lock None/Swipe (phone only), Apps installed,
Device name (Set name). Done → Jobs + editor if no jobs, else Home. "Continue anyway" when something still blocks.

### 🏠 Home
Status card: "● Running"/"⏸ Stopped", big switch, "Next: 📘 🎬 Reels at 13:30 · in 23 min". Switching on runs
`readyToStart()` (Accessibility on, ≥1 job, apps installed, valid times, folder jobs not empty — link jobs may start
empty) and says what's missing. Live card while working (Poster status + link downloader status) with **Stop**
(ends current post only). "No posting jobs yet" card + "＋ Add a posting job". Per-app card: Page name, done/quota
today, per-type counts, next time, "🔗 N videos ready from your link". Small earnings per app (▲/▼ change).
**📤 Post 1 now** → dialog of set-up jobs with ready counts (doesn't count toward the daily limit). Last posts (both apps,
newest first, ✅/❌ + reason).

### 📋 Jobs
"Posting jobs" + "＋ New". Per app (📘 then ⚡; "· not installed"), per type a card: switch (job on/off), source
("🔗 TikTok · tiktok.com/@x" / "📁 Pictures/Quotes"), "N ready/left · 4/day from 08:00, every 3 h", warnings ("Folder is
empty", "Running low — about 1 day left", app not installed), link "Checked 12 min ago · 3 new / ❌ reason" +
"🔄 Check link now". Unset jobs greyed "Not set up · tap to set up". Tap → editor.

### ✏️ Job editor (`JobActivity`)
Blue bar (✕ + "New job · app · type"), step bars App · Source · When · Finish (tappable when editing), Back/Next footer.
1. **App & type**: app cards (Installed ✓ / Not installed), chips 🎬 Reels / 🖼 Photos / 📝 Text, note if it exists.
2. **Source**: Reels chips 🔗 From a link / 📁 From a folder.
   - Link: field (+ 📋 Paste, cleaned by `LinkText.normalize`), **Test link** (flat listing: "✅ TikTok · name · 30+ videos
     found" / "✅ One video …" / plain error), examples; "✂️ Make it ready for Reels": Fit to 9:16 switch, Longest video
     1 min / **90 s (default)** / 3 min / Full length, Keep ready 1 / **2** / 3 days.
   - Folder: name, "N waiting · M in the folder", Choose folder (SAF, persisted read+write), shared-folder warning,
     can't-move/delete warning, LDPlayer hint.
3. **When**: posts/day chips 1,2,3,4,6,8,12,Other (1–48); first post (TimePicker, 24 h); every 30 min…6 h, Other
   (minutes); live "Posts every day at …" + "Only N of M fit before midnight".
4. **Finish**: caption (folder: From the .txt file / The file name; link: automatic, the video's own text; text jobs:
   🎨 background Random / Always #N / None), after posting (Move to "Posted" / Delete (confirm) / Keep; link jobs always
   delete), summary (days the folder lasts / kept ready), "Job is on", "🗑 Remove this job" (editing).
   Save → `Prefs.save`, reschedule, `LinkGrabber.arm`, link → immediate `checkNow`.

### 📣 Reports tab
Status (✈️ Telegram ✅/❌, ✉️ Email ✅/❌, waiting count, next daily report), "Set up reports / Open report settings"
→ `ReportsActivity`, device-name tip.

### ⚙️ More
Setup check · Device name · Lock the screen after posting (phone default on, LD default off) · per app: Page name,
earnings amount + 30-day chart, ↻ Earnings, ↻ Page name (Lite: open ⌄ switcher in Lite) · ⬇️ Link downloader
(Update downloader; only with link jobs) · 📜 Log (last 80 lines, 📋 Copy) · ⏹ Stop everything now (confirm; schedule
off) · 🧩 Advanced (Notification access, Battery, Facebook App ID, Earnings page link) · about line.

---

## 6. Scheduling

- Times per job: from `startTime`, every N h/min, `perDay` times, only those before midnight (`Prefs.slots`).
- `Scheduler.reschedule`: one `setAlarmClock` at the earliest next time over all scheduled jobs of both apps
  (`nextAll`; Lite skipped if not installed); a job whose daily quota is done moves to tomorrow's first time.
- On alarm: cleanup both apps' delayed files, `LinkGrabber.tick`, then `dueAll` → {app, type, slot}. Busy → retry in
  3 min. Otherwise `postNext("Scheduled", type, app)`; slot marked done only if the post started. Another job still due
  → retry in 3 min. A missed time (device off) posts as soon as possible that same slot period.
- One post per slot (`lastSlotDone`); daily limit per type; changing a job's times resets today's count for that type
  (so every new time posts). Post now never counts toward limits.
- Wake failure → one extra try 3 min later per slot. Boot/time change/update → re-arm everything.

## 7. The posting engine (`Poster`)

Phases: IDLE, WAKING, RESETTING, OPENING, COMPOSING, CONFIRMING, UPLOADING, FINISHING, EARNINGS, PAGE_NAME. Tick every 1.2 s.
1. **Pick**: random item of the job not posted/reserved; reserve it (`markPicked`); record `jobApp/jobName`.
   Text job with empty .txt → skipped (stays reserved). Link job with nothing ready → `LinkGrabber.requestSoon`
   (≥ 15 min apart) and return (the 3-min retry posts it once ready).
2. **Wake**: screen on; non-secure lock dismissed (WakeActivity); one retry; PIN/pattern can't be unlocked.
3. **Fresh start (RESETTING)**: open the app, Back to home answering "Discard post?/Leave?" with Discard, Home, kill
   background process (not while an earlier upload runs).
4. **Hand over (OPENING)** — routes (`ways`), each tried in order, fallback only **before** Share:
   - 📘 Reels: share ways — goodShareWay first, then 1 (reel share target), 0 (`com.facebook.reels.SHARE_TO_REEL`,
     optional App ID extra), 2 (video share) → 5 (composer route). Photos: 3 (photo share) → 5. Text: 4 (home →
     "What's on your mind?").
   - ⚡ Lite: Text → 4; Reels/Photos → 5 on Android 10+ (Lite's shared-file screen has no usable Post button), else
     share ways / 3.
   - Route 5 (composer): copy item to gallery (newest), home → "What's on your mind?" (or its grey pill found on a
     screenshot) → Create post → Photos/videos (or green icon) → gallery tile matching the item's colour signature
     (camera tile skipped) → Next/Done → caption → Post. Android "allow photos" dialogs are allowed.
   - Dead-end share screen → next way after 30 s.
5. **COMPOSING**: Next → caption typed (hint tapped first; keyboard closed) → text background (text jobs) → tap
   **Share now / Post exactly once**.
6. **CONFIRMING**: accepted when the exact tapped button is gone and the feed is back; caption still there = not accepted.
   Logged out (login screen) → fail "Facebook was logged out" (🔐 alert).
7. **UPLOADING**: follow Facebook's notification (`Uploads`: %; failed → press Retry once; never re-share). No
   notification → grace 30 s photos / 60 s videos; upload > 45 min → stop watching, keep the file.
8. **Success**: count, recent, report (earnings first if wanted, ≤ every 30 min), earnings refresh every 6 h,
   remember good share way; after posting: move to "Posted"/delete/keep — immediately if upload confirmed, else
   15 min later (`queueCleanup`); gallery copies removed after 30 min.
9. **Fail**: before Share → item freed + gallery copy removed; after Share → stays reserved ("⚠️ Check Facebook").
   ❌ recorded, alert sent. Then Home and **lock** (if `lockAfter`, after Facebook has gone home, not if more work queued).
- Android pop-up closer: "… keeps stopping" → Close app; "… isn't responding" → Wait; others → Back.
- `stop()` (switch off): ends the job, no lock. `stopAll()`: ends job + earnings check + all waiting steps, frees the
  item if Share wasn't tapped. **Cut-off release**: on service (re)connect, an item reserved before Share is freed.
- Passive reading while IDLE (either app): earnings screen opened by the user is saved; ⌄ profile switcher → Page name.

## 8. Earnings and Page name

- 📘 Earnings: open the earnings link (default `https://www.facebook.com/professional_dashboard/`; actually opens the
  feed on the tablet) → else ☰ Menu via `fb://bookmarks` (no "Menu" button on the tablet; ☰ found on screenshot) →
  Creator/Professional Dashboard → Monetization; amount parsed (`Earnings.findEarning`), one point per day, 30-day chart.
  Never scrolls the feed (`feedShown`). Refresh from More; automatic every 6 h after posts; before report alerts.
- ⚡ Lite earnings: home → dashboard chart icon tab (vision route from FB Lite Auto v2.1/2.4).
- 📘 Page name: ☰ Menu label "X, see your profile" = active Page ("Y, switch into your profile" = the account) →
  saved; "<App> is posting as …". ⚡ Lite: read passively when the user opens Lite's ⌄ profile switcher (the ✓ item).
  Never asked on open since v6.0; shown in the v6.1 top strip (tap to re-read) and in More (↻ Page name).

## 9. Link jobs (v6.0)

- `LinkText` (pure, unit-tested): `normalize` (link inside pasted text, adds https, trims punctuation), `site`,
  `isChannel`, `wantReady = clamp(perDay × keepDays, 2, 30)`, `fileName` (letters of all languages incl. Khmer, digits,
  `- _ , . ( ) ' ! & #`, ≤ 80, never empty/hidden), `caption` (title; description if title generic or cut; ≤ 2000),
  `is916` (±0.03), `plan` COPY/TRIM_ONLY/REENCODE, `target` 1080×1920 (HD) or 720×1280, `ffmpegArgs`, `archiveCount`,
  `reachedMax`, `reason` (plain errors: no internet, private, sign-in/bot check, unsupported, removed, 429).
- `LinkGrabber.refill` (single background thread, wake lock ≤ 45 min): yt-dlp with `--download-archive`,
  `--max-downloads n`, `--playlist-end 100`, `--match-filter "!is_live & live_status!=?is_upcoming"`,
  `-S res:1080,vcodec:h264,ext:mp4:m4a`, `--merge-output-format mp4`, `-o <work>/%(id)s.%(ext)s`,
  `-o infojson:<work>/%(id)s`, `--write-info-json`, `--no-mtime --no-overwrites --ignore-errors`, socket timeout 30,
  retries 5. Then per video: `VideoEdit.make` → copy to `<folder>/<Title>.mp4` + `<Title>.txt` caption; log ✅/⚠️;
  `<app>.at/result` saved. Errors are still processed for files that did download.
- `VideoEdit`: MediaMetadataRetriever (size, rotation, duration); COPY / TRIM_ONLY (`-c copy -t`) / REENCODE (filter:
  quarter-size blurred zoomed background `boxblur=10:2` scaled up + video scaled to fit, overlay centred, yuv420p,
  libx264 veryfast crf 22 high, AAC 128k 44.1 kHz, `-t maxSec`, `+faststart`). Non-mp4 COPY → re-pack; failures:
  re-pack → re-encode, libx264 → mpeg4 (`-q:v 3`), else keep original + note. Runs `nativeLibraryDir/libffmpeg.so`,
  LD_LIBRARY_PATH `noBackup/youtubedl-android/packages/{ffmpeg,python}/usr/lib`, 25-min timeout. Verified locally with
  real ffmpeg (1920×1080 → 1080×1920, 90 s; mpeg4 fallback; trim copy).
- When: `LinkGrabber$Tick` every 30 min while a link job exists (+ every Scheduler alarm), only while running and
  ready < wanted: gap 20 min if none ready, 1 h if < half, 3 h otherwise. Save job / "Check link now" → immediate
  (manual gets ≥ 1 new). Weekly `updateYoutubeDL(STABLE)`; More → Update downloader. `test` = `--flat-playlist -J
  --playlist-end 30`.
- Link jobs: folder = app storage path (no picking), after posting always delete, never re-downloaded (archive).
  Reports: only "🚫 No videos ready from your link" (no low-stock alerts).
- User's choice: links point to **their own** TikTok/YouTube; edit = **Fit 9:16 for Reels** (+ trim).
- Wanted next (user, Dec 21/25): Auto VDO-style edit options (zoom, crop/shape, focus, speed, quality, codec, metadata)
  for link and folder jobs — waiting for the Auto VDO 2.6 source.

## 10. Reports (Telegram & email)

- `ReportsActivity` (step by step): Telegram bot token + chat ID (finder via getUpdates), email via the user's own
  Google Apps Script URL + secret (script text provided), which alerts, daily report time, low-stock level per type,
  Send a test, Full report now, Send waiting now, Clear waiting, Check Facebook now. Auto-saves.
- Outbox ≤ 50, per-channel progress, retries 1, 2, 4 … 60 min, give up after 2 days; Telegram HTML pieces < 3,900
  chars with the Page on each; plain-language errors.
- Messages: ✅ Posted (app, type, timing, route, file, earnings, today's counts), ❌ Not posted / ⚠️ Check Facebook,
  🔐 logged out (≤ 3 h), 📁 file problems, 🚫 Folder empty / ⚠️ Running low (per app), 🚫 No videos ready from link,
  ⚠️ problems (from "⚠️" log lines, ≤ every 6 h each), Facebook notices from notifications (`Notices`: ©️ copyright,
  🚫 violation, ⛔ restriction, 🔐 security (important ‼️), 📉 reach, 💰 money, ⚖️ appeal, ℹ️ other; EN + Khmer words).
- Header "Page · device name" (`Reports.withDevice`); Lite messages tagged ⚡Lite. (IP location is not in reports yet.)
- Daily report (refreshes 📘 then ⚡ earnings first; safety send after 6 min): device, per app block (Page, earnings,
  each post, failures, next 24 h, folders/stock), notices, activity (7 days/month/all time), problems, settings.
  Overdue → as soon as possible. `Reports$Tick` every 15 min (outbox, low stock every 30 min, notices).

## 11. Phone vs emulator (one APK, detected at runtime)

| | Real phone | Emulator (LDPlayer, MuMu, BlueStacks, Nox, MEmu…) |
|---|---|---|
| Lock after posting | on by default | off by default |
| Setup check extra | screen lock must be None/Swipe | portrait phone screen required |
| Top bar | 📱 Phone | 🖥 <emulator name> |
| Texts | "this phone" | "this LDPlayer/MuMu/emulator window" |

Recommended emulator window: **Android 11+ (LDPlayer 14, MuMu 12)** · 4 CPU cores · 4096 MB (Lite-only 2/3072) · phone
720×1280 DPI 320 portrait · 30 FPS · root off · **Android language English** · local time zone · auto-update off for
Facebook & Lite · 8 GB+ free SSD. PC: virtualization on, ~4 GB RAM per window + 6 GB, never sleep. Android 9 instances:
no screenshots (Android 11+) and no Lite composer route (Android 10+) — not recommended. Test a minimized window for a day.

## 12. Rules that must not break

- Share/Post is tapped **exactly once** per item; never re-share after Share (no double posts).
- Item reserved at pick time; freed only if the job fails/stops **before** Share (or was cut off before Share).
- One post per scheduled slot; daily limit per type; Post now doesn't count.
- Only one job at a time; others wait 3-min retries (never dropped).
- Files moved/deleted only after Facebook finished uploading (or 15 min later); link videos never downloaded twice.
- Fallback routes only before Share. Never scroll Facebook's feed when reading earnings.
- Every action logged first; "⚠️" log lines become report problems.
- Posts go to the Page open in the app; FB Auto never switches Pages.

## 13. Tests

- Unit (`app/src/test/.../LogicTest.java`, 39): slots/schedules, captions, word matching, earnings parsing, Page names,
  report text/splitting/settings checks, notices, Target, link cleaning, file names/captions, edit plans/ffmpeg args,
  downloader errors, IP location text/flags, emulator detection.
- Emulator (`app/src/androidTest/.../EmulatorTest.java`, with `:fakefb`): page-name read, share flows, dead-end share,
  schedule reset + per-type counts (t34), daily report sections + time rule (t35). Not run on CI.

## 14. Version history and user decisions

- v4.0 (Dec 7): built from FB Lite Auto v2.4 for full Facebook. 4.1 earnings via ☰ Menu + "NOW POSTING AS" card.
  4.2 notification-access dialog. 4.3 Page name from "X, see your profile"; ask/always/never. 4.4 exact Share check,
  exact ComponentName check. 4.5 version shown, persistent log. 4.6 feedShown, unlock retry, round logo. 4.7 schedule
  change resets count. 4.8 per-type counts. Confirmed on the tablet (Dec 8): reels/photos post, upload tracking,
  earnings, Page name "MUO Feed".
- v4.9 (Dec 17): Telegram/email reports ported from the user's browser extension.
- v5.0 (Dec 21): ⚡ Facebook Lite with own folders, types, separate schedules, own Page card/earnings/counts/Recent.
- v5.1: review fixes (Lite in `<queries>`, cut-off job release, earnings for the right app, `lockAfter` honoured,
  language/Android warnings). User: the Page is always already open in both apps.
- v5.2: phone/ldplayer flavors; provider authority from `BuildConfig.APPLICATION_ID`; workflow builds both.
- v6.0: new 4-tab UI + setup check + job editor (user approved the PDF design; all 7 decisions as recommended:
  jobs + 4 tabs, customer sets English (no Chinese words), LDPlayer 14, Page name quiet, earnings small on Home,
  device name, UI in English); link jobs (own TikTok/YouTube, fit 9:16 + trim); device name in reports.
- v6.1 (Dec 25): top strip on every tab — Page each app is ready to post to + device's IP location (user request:
  "Add current page name which is opened and ready for post. Current city address base on ip address location at the
  top of the front app").
- v6.2 (Dec 25): one APK for real phones + all emulators (user: "merge it to 1 file that work with all real android
  device, ldplayer, mumu"); runtime detection + More → Device type; workflow builds one APK. User also asked to push to
  GitHub — not possible (no GitHub connection); repo-ready upload zip provided.
- **Declined (do not build):** random "human-like" scrolling to look like a person / avoid automation detection.

## 15. Not yet / next

- ✅ First CI build done (v6.2, 194 MB). Optional: per-ABI split APKs or dropping x86 to cut size.
- First device runs: setup check, a folder job, a link job (TikTok profile) end to end, LDPlayer x86_64 yt-dlp/ffmpeg,
  Lite posting, reports test message, top strip (Page + location; the location services must be reachable from the
  device). Replace the drawn screens in the guide PDF with real screenshots.
- Auto VDO-style edit styles (needs Auto VDO 2.6 source). Optional: IP location in reports.
- Lite earnings route may need tuning; Chinese words not added; Page scan & switch (FB Auto v3.4) not added.
- Text posts haven't been set up by the user yet; Vision finders are tuned to Lite (fallbacks only).
