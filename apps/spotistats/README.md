# stats.fm

Patches for **stats.fm for Spotify** (`dev.netlob.spotistats`, "Spotistats" on APKMirror), version `2.18.0`, as an APKM.

## Patches

| Category | Patch | What it does |
|---|---|---|
| Feature | Fix Spotify login | Makes "Login with Spotify" work by signing in on Spotify's web page inside the app, instead of switching to the Spotify app, which refuses a patched app. |
| Feature | Hide rating prompt | Removes the "Are you enjoying the app?" dialog that asks to rate the app. |
| Premium | Unlock top albums | Unlocks the top albums list and removes ads; the ad SDKs never start. Until you import your streaming history, albums only count the streams stats.fm has synced, and Spotify's top tracks stay at 50. |
| Premium | Unlock stats without import | Opens the Stats tab, sorting by streams or minutes and the today, this week, year and custom date ranges without an imported streaming history. They only count the streams stats.fm has synced. The top lists for 4 weeks, 6 months and lifetime keep Spotify's order. The Stats tab needs the sort order set to "Number of streams" or "Time played". Needs "Unlock top albums". |
| Privacy | Disable analytics | Stops Revenew (and the AppsFlyer, Mixpanel, Rudderstack, Meta, Purchasely, AppLovin and ironSource SDKs it starts), Sentry, Adjust, Facebook App Events and the Facebook SDK's config downloads at startup, and turns off Firebase Analytics, Crashlytics, Performance and Sessions. |
| Privacy | Spoof device ID | Replaces the device ID and model stats.fm sends with a random per-install ID and a generic phone model. |

## How the unlock works

The app is Flutter, so its screens and its Plus check are Dart code compiled into `libapp.so`, not
dex. The server sends an `isPlus` flag in the user profile, the app stores it (false when missing), and
the Plus screens and every ad slot read it. The patch rewrites those two stores in the 64-bit ARM
build of `libapp.so` so the flag is always true. The server decides on its own what a free account gets, so
anything it withholds stays empty.

The profile also says whether a streaming history was imported, once for the account (`hasImported`) and once per
connected service. **Unlock stats without import** makes the app read the first as true and skips the check of the
second.

Every settings change sends the whole profile back to stats.fm (`PUT v1/me`). In it, `hasImported` carries the real
import state of the connected Spotify account, and `isPlus` is true only when the server sent a Plus start date
(`plusSinceAt`), so the server never gets the forced values.

The app also ships ad SDKs (AdMob, AppLovin, ironSource, Unity, Vungle, BidMachine, Bigo, Mintegral)
that start from content providers. The patch disables those providers and Unity's start-up entry.

Revenew's start-up call answers Dart with a success without starting the SDK, and its later event, user ID and logout calls do nothing and report success. The app's remote config comes from Revenew too, so the patch answers it with the app's built-in defaults and a page order that opens the home screen after login. Flags stats.fm changes on its server have no effect. Sentry's DSN in `libapp.so` becomes an empty string, which turns Sentry off.

The main screen opens the rating dialog every few launches, and the Top screen when the list type changes. Both first
read the `app_review_enabled` flag. **Hide rating prompt** makes both checks in `libapp.so` false.

Only the 64-bit ARM library is patched, so the patched app is meant for arm64 phones.

## Getting the APK

Download the `2.18.0` APKM from APKMirror.

## Build

See the [repo README](../../README.md).
