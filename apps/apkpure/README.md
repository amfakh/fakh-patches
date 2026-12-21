# APKPure

Patches for **APKPure** (`com.apkpure.aegon`), version `3.20.8604`, as an APK from APKPure.

## Patches

Every patch is on by default. Morphe Manager groups them by category.

| Category | Patch | Default | What it does |
|---|---|---|---|
| Ads | Hide ads | On | Removes the splash ad and every ad slot by not starting the ad system. |
| Ads | Skip splash ad | On | Removes the full-screen ad and its countdown when the app starts. |
| Ads | Hide promo popups | On | Removes the full-screen promotional popups that advertise a game or app. |
| Ads | Hide Must-Have Apps popup | On | Removes the "Must-Have Apps" popup that offers a list of apps to install. |
| Ads | Hide floating promo | On | Removes the floating promo, such as the prize wheel, from the Store. |
| Ads | Hide Exploring card | On | Removes the "Choose categories" card that starts the Exploring game recommendations. |
| Ads | Hide sponsored app rows | On | Removes the sponsored apps marked "AD" from search results and other app lists. |
| Ads | Hide app detail ads | On | Removes the sponsored video banner at the top of an app's detail page. |
| Ads | Hide game tools card | On | Removes the Game Booster card and the tools card around it from game pages. |
| Ads | Hide Telegram channel card | On | Removes the APKPure Telegram channel card from every page. |
| Ads | Hide toolbar Telegram button | On | Removes the Telegram button that replaces the share icon in the app detail toolbar. |
| Ads | Hide Me page promos | On | Removes the Game Discount banner and the APKPure Telegram channel card from the Me page. |
| Ads | Hide app management recommendations | On | Removes Weekly Recommend Apps and the APKPure Telegram channel card from the App Management tabs. |
| Ads | Hide cleaner | On | Removes the junk cleaner card and the Battery Saver, App Cleaner, Large Files and More Functions shortcuts from the Me page. |
| Ads | Disable animated images | On | Shows the first frame of animated images, such as the shining icons of sponsored apps. |
| Appearance | Disable share icon animation | On | Keeps the share icon on the app detail page fixed instead of cycling through the icons of other apps. |
| Appearance | Static search hint | On | Keeps the search box on its own "Search apps & games" text instead of rotating through server hints. |
| Navigation bar | Hide Games and Tools tabs | On | Removes the Games and Tools tabs from the navigation bar. |
| Privacy | Disable analytics | On | Turns off analytics and tracking (Firebase, Facebook App Events, AppMetrica, Tencent Bugly, RMonitor, Beacon and Qimei device IDs). |
| Privacy | Disable auto scan | On | Stops the Me page from scanning the storage for junk files every time it opens. |
| Privacy | Hide improvement plan dialog | On | Removes the User Experience Improvement Plan dialog that asks to send Android device info. |

## How the patches work

**Hide ads** does not start the ad system, which also removes the splash ad. **Skip splash ad** covers a splash ad the server still sends: it opens the Store at once, the same exit the app takes when it has no ad.

Most "Hide" patches stub the bind method of the card class the server places on a page, so the card stays hidden wherever it appears. Cards that are a top-level list item also get a height of 0, so no empty gap is left behind.

**Hide Games and Tools tabs** removes the two entries from the tab list the navigation bar is built from, so only Store and Me are left.

**Disable share icon animation** makes the experiment lookup answer "off" for the share animation. **Hide toolbar Telegram button** drops the community button the server sends, so the toolbar keeps its share icon. **Static search hint** stops the server hints from replacing the search box text.

**Disable analytics** stubs the Firebase, Facebook, AppMetrica, Tencent Bugly, RMonitor, Beacon and Qimei startup and report paths.

## Known limits

- **Hide Games and Tools tabs**: links or notifications that open one of the removed tabs were not tested.
- **Skip splash ad**: the server did not send a splash ad while testing, so the skip was checked only as a clean start in under a second.
- **Hide toolbar Telegram button** and **Disable share icon animation** were checked on one app page each.
- Tencent HTTPDNS, the Datong and VideoReport event SDKs and the Vungle, Bigo and apicfast providers are not patched.

## Build

See the [repo README](../../README.md).

## Test on desktop

With [morphe-desktop](https://github.com/MorpheApp/morphe-cli/releases) (needs Java 21):

```bash
java -jar morphe-desktop-2.2.0-all.jar patch -p patches/build/libs/patches-<version>.mpp -o apkpure-patched.apk <APKPure 3.20.8604 APK>
```
