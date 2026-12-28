# Facebook Auto Post ("FB Auto") v6.3 — by Digital Random (Android)

**FB Auto** posts random videos (Reels), photos or text from folders on the phone to Facebook, on a daily
schedule or with "Post now", by operating the **full Facebook app** (`com.facebook.katana`) through Android
accessibility. Top bar: **Facebook Auto Post**.

It is built from **FB Lite Auto v2.4** (same features, logging, per-type settings and tested flows), switched to
the full Facebook app. App ID `com.autopost.reels`, version 4.0 (versionCode 40), so it replaces FB Auto v3.4.
FB Lite Auto (`com.autopost.lite`) can stay installed next to it.

## v6.3.1 — Digital Random fonts
`Fonts.java` loads the fonts from `res/font`: Display for bold text of 18 sp and more, Sans for the rest. Dialogs get Sans from
`res/values-v26/styles.xml` on Android 8 and newer. The log keeps its fixed-width font. The fonts have the line height of
Android's own font, so layouts keep their size. Khmer and emoji come from the phone. `res/raw/dr_font_license.txt` must stay in the app.

## v6.3 — two ad places (Digital Random | AdHub, test mode)
The main screen can show an ad at the top (below the Page and location strip) and one at the bottom of the page, on every
tab. In AdHub, under **Ad slots** (`fb-auto`: `top`, and `home` = bottom), each place can be shown or hidden and be small
(640 × 100) or big (640 × 200). The word on the ad, "Ad" or "Sponsor", is chosen there too. Without an ad a place takes
no space. A tap anywhere on the ad opens its link. Ads are only inside FB Auto's own main screen, never over Facebook or
another app, and not in the job editor or the report settings.

- `Ads.java` is the only link to AdHub; the SDK is in `app/libs/`. Settings are in `gradle.properties`:
  `adhubEndpoint` (empty = no ads, no question, no counting) and `adhubTest` (`false` only for a release, after the app
  is switched to Live in AdHub).
- The user is asked once whether use may be counted, after the setup check. **More → 📊 Usage counting** changes the
  answer; turning it off deletes the data. Counted feature: `post_now`. Pages, posts, captions and links are never sent.
- While FB Auto works by itself (`Poster.isBusy()`) the ads are invisible, and `WakeActivity` and other automatic screen
  starts are not passed to AdHub, so scheduled posts add no visits or ad views.
- **Side-by-side test app:** `gradle :app:assembleAdtest` builds "FB Auto Ad Test" (`com.autopost.reels.adtest`). It
  installs next to the real FB Auto, so its settings and jobs stay. It is signed with the build PC's Android test key.
  Don't give both apps posting jobs: both would operate the same Facebook app.

## v6.2 — one APK for everything
Phone and LDPlayer builds merged: one APK for real phones and all emulators; phone/emulator detected at runtime
(More → Device type to override). See "One APK for phones and emulators" below.

## v6.1 — top strip: Page + location
Under the blue top bar, on every tab: **Posting to** — each app's open Page ("📘 MUO Feed ✓ ready", "⚡ MUO Lite",
"Page not read yet", "⚠️ not installed / not allowed"; tap = read the Page again) — and **📍 the device's internet
location** from its IP address ("🇰🇭 Phnom Penh, Cambodia · IP 203.0.113.5 · 5 min ago"; tap = check again). Looked up
over HTTPS from ipwho.is (then ipapi.co, then ipinfo.io), kept 30 minutes; a change of IP is written to the log. It is the
internet provider's / VPN's location, so it is approximate.

## v6.0 — new, simpler app + link jobs

**Screens** (bottom tabs): 🏠 **Home** — big on/off switch, "Next: ⚡ 🎬 at 14:00 · in 23 min", live card while posting or
downloading (with Stop), one card per app (Page name, today's posts per type, next time, link videos ready), small
earnings, 📤 Post 1 now (pick the job), last posts. 📋 **Jobs** — every posting job (📘 Facebook / ⚡ Lite × 🎬 Reels /
🖼 Photos / 📝 Text) with on/off, source, how many are left/ready, schedule, warnings; tap to edit, ＋ New.
📣 **Reports** — status + settings. ⚙️ **More** — setup check, device name, lock after posting, earnings & Page name per
app, link downloader update, log (copy), stop everything, advanced (notification access, battery, App ID, earnings link).
A red bar appears whenever posting can't work, and opens the **setup check** (language English, portrait on LDPlayer,
Android version, Accessibility, notifications, battery, screen lock, apps installed, device name). It is shown on first open.

**Job editor** in 4 steps: ① app & type → ② source (📁 folder, or 🔗 link for Reels) → ③ when (posts per day, first
post, every …, live times) → ④ caption & after posting, summary, on/off. Editing jumps straight to any step.

**🔗 Link jobs (Reels):** paste your own TikTok profile or YouTube channel link (or one video). FB Auto keeps
1–3 days of posts downloaded and ready (yt-dlp, never the same video twice), makes each one ready for Reels — **fit to
9:16** (the video over a blurred copy of itself, no black bars, 1080×1920 for HD) and **trimmed** (1 min / 90 s / 3 min /
full) — writes the video's own text as its caption, and the normal schedule posts it. Checks run about every 30 min
when stock is low (every 20 min when none is ready), and a post that finds nothing ready asks for a check (at most once
per 15 min) and goes out as soon as a video is ready. Downloaded copies are deleted after posting. The downloader updates
itself weekly (More → Update downloader). Report "🚫 No videos ready from your link" when it runs dry.

## What it does
- **What to post:** tick list ☑ 🎬 Videos (Reels) · ☑ 🖼 Images (Photos) · ☐ 📝 Text. Each ticked type runs on
  **its own schedule**, with its own folder, When to post, Caption and After posting (tap 🎬 / 🖼 / 📝 to see and
  change that type's settings).
- **Posts go to** the profile/Page that Facebook is using at that moment. To post as a Page, switch to it in
  Facebook yourself and leave it there.
- **Caption:** same-name `.txt` (falls back to the file name) or the file name; a leading "0123." / "0124-" is
  removed. Text posts: coloured background random / fixed number / none (texts over ~130 characters go out plain).
- **After posting:** move to `Posted` · delete (asks first) · keep (starts over when all are posted).
- **Earnings dashboard**, **Control centre** (START/STOP · POST 1 NOW · ⏹ STOP ALL JOBS), **Recent posts**,
  **Log** with 📋 Copy the whole log.
- The screen is locked after every posting job.

## How a post is made in full Facebook
1. Wake + unlock (no secure lock), then a **fresh start**: Back to Facebook's home (old drafts answered with
   Discard), Home, close Facebook (unless an earlier upload is still running).
2. Hand the item to Facebook, in this order (the next way is tried only **before** Post/Share):
   - **Videos:** Reels share target → official `SHARE_TO_REEL` (optional App ID) → plain video share
     (the way that worked last time goes first) → **composer route**.
   - **Images:** photo share → **composer route**.
   - **Text:** home → What's on your mind? → text → background → Post.
   - *Composer route:* the item is copied into the gallery (`Movies/FB Auto` or `Pictures/FB Auto`) as the newest
     item → home → **What's on your mind?** → **Photo/video** → our tile → Next/Done → caption → **Post**.
3. Pop-ups with a known answer are closed, the caption is typed (never twice), then **Post/Share is tapped once**.
4. Facebook's upload notification is followed (Retry once on failure).
5. File moved/deleted/kept, gallery copy removed after 30 min, earnings checked every 6 h, screen locked.

A share that lands on a caption-only screen with no Post/Share/Next for 30 s counts as a dead end, and the next
way is tried. Every tap, typed text and Back/Home/Recent/Lock press is written to the Log **before** it is done,
with what was seen on each screen ("🔎 …").

## Profile/Page name and earnings (v4.1)
- **Now posting as:** when the app opens it asks "Read the Page name from Facebook?" (Read it / Not now,
  "Remember my choice"; change it later on the card: ask me / read automatically / don't read). Reading opens
  Facebook's ☰ Menu (fb://bookmarks when there's no Menu button) and takes the **active** profile/Page — the one
  labelled "MUO Feed, see your profile" — never "Yara Sim, switch into your profile" (your account). If that label
  is missing it opens the ⌄ profile switcher and takes the one with ✓. Then it comes back and shows it big.
- **Earnings:** Facebook's dashboard link first; if that doesn't show the dashboard → ☰ Menu (the button named
  "Menu", else `fb://bookmarks`, else the ☰ icon found on the screen picture) → "See more" if needed →
  **Creator Dashboard** / Professional dashboard → Earnings. The home feed is never scrolled; every screen seen is
  logged ("🔎 Earnings: …").

## Notification access (upload tracking)
Android has no pop-up for notification access; apps can only open the Settings switch. FB Auto asks with a
dialog when it opens and access is off (it opens FB Auto's own switch on Android 11+), shows ✅/⚠️ status at the top,
asks Android to restart the watcher if it's allowed but not running, and warns in the Log when a post starts without
it. Greyed-out switch (Android 13+, app installed from an APK): Settings → Apps → Facebook Auto Post → ⋮ →
Allow restricted settings.
A **🔔 Notification access** button is always at the top of the main screen (and in Details & advanced). The app
checks for its own watcher exactly: an older FB Auto's grant that is still listed doesn't count — switch FB Auto OFF
and ON in that screen.

## Which version is running? (v4.5)
- The version is shown under the title ("by Digital Random · v4.9").
- The Log is kept in a file: it survives updates and restarts. Each time the app opens it writes
  "📱 FB Auto v4.9 opened · Accessibility: on/OFF · upload tracking: on/off".
- "Ready: FB Auto vX can operate Facebook" appears only when Accessibility connects. **After every update switch FB
  Auto OFF and ON in Accessibility** — until then the app can't operate Facebook (it can't read the Page name either;
  the Page-name card says so in red).

## Changing the schedule during the day (v4.9)
"Posts per day" counts scheduled posts of that type today. When you change a type's When to post (every, hours/
minutes, posts per day, start time), that type's count starts again from 0, so every time shown under "Every day at"
posts. The Log says "📅 New schedule for Photos (03:13, 03:15) — today's scheduled count starts again from 0".
A posting time that already posted is still never posted twice.

## Counts per type (v4.9)
Posts today and total posts are counted separately for 🎬 Reels, 🖼 Photos and 📝 Text: under the hero numbers,
in the Earnings card ("📊 Today: 🎬 1 · 🖼 2 · 📝 0 / 📈 Total: …"), in the status line ("scheduled today 🖼 2/2 ·
🎬 1/3") and with an emoji in Recent posts. Per-type totals start with v4.8 (older posts are in the overall total).

## 📣 Reports by Telegram & email (v4.9)
Main screen → **📣 Set up reports**. Messages go to **your own Telegram bot** and **your own Gmail** (through a small
Google Apps Script you paste once). No other servers. Code: `Reports.java` (engine), `ReportText.java` (message
format, splitting, checks, the script), `Notices.java` (sorting Facebook's notices), `ReportsActivity.java` (setup).

**Setup (step by step on the screen)**
- Telegram: Open @BotFather → /newbot → paste the token → **Check token** (shows your bot's name) → **Open my
  bot** → Start (or add it to a group / make it a channel admin) → **🔎 Find my chat ID** → pick → **Send a test**.
- Email: type the address → **📋 Copy the script** (or **📤 Send it to myself** to open it on a computer) →
  script.google.com → paste → run **authorize** → Deploy as Web app (Execute as: Me, Who has access: Anyone) → paste
  the /exec URL → **Send a test**. The script only sends to that address and only with the 18-character secret.
- **Save** checks: token looks like 123456789:AAH…, a chat is chosen, the URL is a script.google.com /exec address,
  the email is valid, and warns when no notice type is ticked. Changes are also kept automatically.

**What is sent**
| Message | When |
|---|---|
| ✅ Posted | after every successful post — after its file step and (at most every 30 min) a fresh earnings read |
| ❌ Post failed / ⚠️ Check Facebook (may be live) / 🔐 Not logged in (≤ every 3 h) | when a post ends badly |
| 📁 Posted, but the file step failed | moving/deleting the original failed (also the delayed 15-min one) |
| ⚠️ Running low / 🚫 Folder empty | fewer than N left (per type, 0 = off): once a day; empty: once |
| 🛠️ Problem | any other ⚠️ line in the Log (Accessibility off when a post was due, folder access…), same one ≤ every 6 h |
| 🔔 / ‼️ Facebook notices | Facebook's own phone notifications, sorted (©️ 🚫 ⛔ 🔐 at once; 📉 💰 ⚖️ ℹ️ every 15 min–12 h) |
| 👀 Now watching | first time notices are on: what is already there (up to 10) |
| 📊 Full daily report | once a day at your time (or as soon as the phone is back on); reads earnings first |
| ✅ Test message | Send a test |

Daily report: Summary · Earnings · Each post today · Failures (+ older since the last report) · Next 24 hours ·
Folders (left, days left, ⚠️ RUNNING LOW) · Facebook notices · Activity (7 days, this month, all time) · Problems
grouped (×n) · Settings.

**Sending:** every message goes to the outbox (up to 50); failures are retried after 1, 2, 4 … minutes (at most
hourly) for 2 days, then dropped and logged. Telegram messages over 3,900 characters are split (1/3), (2/3)… with the
Page line on each. Errors are explained in plain words (wrong token, chat not found, wrong secret…). Status per
channel and the number waiting show on the main screen and the Reports screen.

**Different from the browser version:** Facebook notices come from Facebook's notifications on the phone (no page is
opened, nothing is marked as read; needs 🔔 Notification access). There is no "Page status page" reader, and no
backups (FB Auto has none). Reports go out while the phone is on and FB Auto may run in the background.

## ⚡ Facebook Lite (v5.0)
FB Auto now also posts to **Facebook Lite** (`com.facebook.lite`), completely separately from full Facebook.

- **Switch at the top:** `📘 Facebook | ⚡ Facebook Lite`. Everything below it belongs to the app you pick:
  its own Videos / Images / Text folders, its own schedules (times, posts per day), its own Page-name card,
  its own earnings, its own counts and its own Recent list. Pick different folders so Lite posts other videos.
- **START / STOP** is one switch for both apps. START checks every ticked type in both apps.
- **Both due at once:** one posts first; the other waits and is tried again 3 minutes later.
- **How Lite posts:** videos and photos via Share to Facebook Lite (or Lite's own composer when sharing isn't
  offered); text via Lite's "What's on your mind?" composer. Same flows as FB Lite Auto v2.4.
- **Page name in Lite:** Lite's menu can't be read, so open the ⌄ profile switcher in Lite once (tap your name at
  the top) — FB Auto reads the ticked Page from it and shows it on the Lite card.
- **Earnings in Lite:** read from Lite's professional dashboard (the chart tab), like v2.4.
- **Reports:** messages say which app (⚡Lite tag); the daily report has a 📘 Facebook block and a ⚡ Facebook Lite
  block (shown once Lite has something set up). Low-stock warnings are per app.
- **Log:** Lite lines start with `⚡Lite`.

## One APK for phones and emulators (v6.2)
One build makes **one APK** — `FBAuto-v6.2-debug-N.apk` — that works on **real Android phones** and on **emulators**
(LDPlayer, MuMu, BlueStacks, Nox, MEmu…). It carries native code for ARM (phones) and x86 (emulators), so it is bigger
(roughly 150–200 MB, mostly the link downloader's Python + ffmpeg for 4 processor types).

At runtime FB Auto detects where it runs (build strings, emulator files, x86 CPU) and adapts:

| | Real phone | Emulator |
|---|---|---|
| Lock screen after posting | on by default | off by default (window stays visible) |
| Setup check extra | screen lock must be None/Swipe | portrait phone screen required |
| Top bar | 📱 Phone | 🖥 LDPlayer / MuMu / … |

If detection is ever wrong: More → 🖥 Device type → Auto / Phone / Emulator.
App ID `com.autopost.reels` (updates FB Auto on phones). If an older "FB Auto LD" (v5.2–6.1 LDPlayer build) is
installed on an emulator, uninstall it and install this one.

**Recommended emulator window:** Android 11+ (LDPlayer 14, MuMu 12) · 4 CPU cores · 4096 MB RAM · phone resolution
720×1280 DPI 320 (portrait) · 30 FPS · root off · Android language English · local time zone · auto-update off for
Facebook & Lite · 8 GB+ free SSD. PC: virtualization (VT) on, ~4 GB RAM per window + 6 GB, never sleep.

**GitHub workflow:** `.github/workflows/build-apk.yml` (in this zip) builds the newest `FBAuto*` folder and uploads the APK.

## Build the APK (GitHub)
1. New repository → **Add file → Upload files** → drag the contents of the `FBAuto` folder → Commit.
2. Actions → the finished ✅ run → Artifacts → **FBAuto-apk** (`FBAuto.apk`).
3. The emulator tests (Android 11 and 14) run against `:fakefb`, a stand-in Facebook app with the package
   `com.facebook.katana`. **Tests only — never install it on a phone.**

The APK is signed with a private key kept in GitHub Actions secrets (see "Signing" in the main README), so every later
build installs over this one. An FB Auto signed with the old key has to be uninstalled once first.

## After installing
1. Accessibility → **FB Auto** ON. After every update switch it **OFF and ON** again (screen-picture permission).
2. Notification access ON (upload tracking), battery "run in background".
3. Facebook installed, signed in, switched to the profile/Page to post as.
4. The Log should say "Ready: FB Auto v4.9 can operate Facebook".

## Tests
- `app/src/test` (24): schedule maths, per-type settings, earnings reading, label cleaning, route order,
  Recent-apps card rule, screen-picture finders on made-up screens.
- `app/src/androidTest` (emulator): reel via Reels share, **dead-end share → composer route**, name caption +
  delete, keep/no repeats, failed upload retried, empty folder, earnings, Post now vs daily limit,
  wake/unlock/lock, same slot never twice, picked item never twice, photo with caption, text backgrounds,
  lock when the screen was already on, Android pop-up, stop all jobs mid-post, posts to the open profile,
  fresh start discards an old draft, Reels + Photos each on their own schedule.

## Not built (on purpose)
Random "human-like" scrolling of Home/Video/Notifications to make Facebook treat the automation as a person. That
would mean getting around Facebook's automation checks. Safer: fewer posts per day, real captions, or Meta
Business Suite's own scheduler.
