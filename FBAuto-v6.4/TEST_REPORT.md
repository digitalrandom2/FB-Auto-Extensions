# Test report: 6.4 (30 December 2026)

Run on a Windows 11 PC with Gradle, and in a new LDPlayer 14 copy (Android 14, x86_64).

| Check | Result |
|---|---|
| Unit tests (`:app:testDebugUnitTest`) | 50 passed: 39 older ones, 11 for the startup screen and update |
| Startup screen from the launcher, with a square test ad | Shown until Continue, upright and in landscape |
| Opened without the launcher category | No startup screen |
| No ad place answers | The startup screen closes by itself and the app opens |
| Top ad on the normal screen | Shown |
| Update without the install permission | Opens the right Android setting |
| Update with a wrong SHA-256 | Refused, file deleted |
| Another app's APK, through a real GitHub release link and its redirect | Refused |
| Good update, 6.4 to a test 6.5 | Android asked for confirmation; installed |

The ads came from a local AdHub. The update checks used a side-by-side test app with a local website list, signed with Android's test key.

The public file is a release build. The older debug builds let anyone with a USB cable read the app's data.

Not tested: a real phone or tablet, posting to Facebook with 6.4, an update signed with the private key, and the live AdHub.
