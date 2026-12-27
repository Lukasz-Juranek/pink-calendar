# Pink Calendar (Różowy kalendarz)

A period and cycle calendar for Android, in English and Polish (it follows the phone's language).

- **Home**: the cycle as a ring of days. Red dots are the period, petals are fertile and ordinary days, the flower is
  estimated ovulation and striped dots are the next expected period. Tap a day to open it.
  The button in the middle marks the start or end of a period
- **Calendar**: scrolling months with cycle days, plus a year view (tap the year), search and a legend (⋮)
- **Any day**: period start and end, flow, intimacy, mood, symptoms, temperature, weight and a note. Every tap is saved at once
- **Overview**: usual, shortest and longest cycle, recent cycles, symptoms, temperature and weight
- **Articles**: eight short ones; Home suggests those that fit the current day
- **Smart assistant**: learns cycle and period length from the last six records, shows a daily hint and points out
  symptoms that come back around the same day. Simple arithmetic on the phone, no AI service
- **Reminders**: period, fertile days and pill, optionally with discreet wording
- Four colour themes, app lock (fingerprint, face or phone PIN), save to and load from a file

## Privacy

The app has no internet permission. Data is kept in one JSON file in the app's private storage and is left out of
cloud backups. A copy saved from Settings is **not encrypted**.

## How estimates work

All of it is in `Cycles.kt`. The next period is the last start plus the cycle length. Ovulation is 14 days before
the next period, and fertile days run from 5 days before it to 1 day after. When a period is late, the expected start
moves along with today. These are averages: not contraception and not a diagnosis.

## Building

Every push to `main` runs the tests and builds a signed APK on GitHub Actions, published on the **Releases** page.
Open that page on your phone and install `PinkCalendar.apk` (allow "install unknown apps" for your browser).
Each run also keeps the screenshots the tests draw, as the `screens` artifact.

The signing key is in the `KEYSTORE_B64` / `KEYSTORE_PASSWORD` repo secrets, so new builds install as updates over
old ones. Keep a backup of `keystore/release.p12` and `keystore/password.txt`. They are gitignored.

### Local build

Needs JDK 17 or 21, the Android SDK (platform 35) and Gradle 8.11.1.

```sh
gradle assembleRelease      # app/build/outputs/apk/release/app-release.apk
gradle testDebugUnitTest    # unit and screen tests; screenshots go to app/build/screens
```

Without the `SIGNING_*` variables the APK is signed with the debug key, which Android will not accept as an update to
a Releases build. To sign locally, set `SIGNING_STORE_FILE` to `keystore/release.p12` and `SIGNING_PASSWORD` to the
contents of `keystore/password.txt`.

Texts are in `res/values*/strings.xml`, articles in `res/raw*/articles.json`.
