# Old Phone Auto

Turns an old Android phone into an Android Auto screen for the car. The old phone runs this app;
your main phone connects to it by USB or wireless and shows Android Auto on it.

## Install

1. On the old phone, open the [latest release](https://github.com/jayparmar1507/old-phone-auto/releases/latest) and download the APK.
2. Open it. Android asks once to allow installs from your browser.

Developer mode is not needed.

## Connect by wireless

The app uses **Native** wireless mode by default, so the main phone needs no extra app.

1. On the main phone, install or update Android Auto, and turn on Bluetooth and Wi-Fi.
2. On the old phone, run the setup, choose Wi-Fi as the connection and allow the permissions it asks for.
3. Pair the two phones over Bluetooth, then open Old Phone Auto and accept Android Auto on the main phone.

On a Xiaomi or Redmi phone, also allow **Autostart** for the app and set its battery saver to
**No restrictions**, or the system may close it. If the app cannot create its Wi-Fi network, disconnect
the old phone from other Wi-Fi, or tap the message to use its hotspot instead.

The main phone must be an Android phone. iPhones use CarPlay, which needs an Apple certificate this app does not include.

## Updates

The app looks for a new version when it opens, at most every 12 hours and never while Android Auto
is connected. Tap **Update**, then **Install**. To check by hand, use **Check for updates** in Settings.
The first update asks once to allow installs from Old Phone Auto.

This repository must be public for updates to work, because the app downloads them without a login.

## Releasing

Each push to `main` that changes the app is built, signed and published by
`.github/workflows/release.yml`. It needs one repository secret, `SIGNING_KEY`
(Settings → Secrets and variables → Actions). Keep a private copy of that key: without it, installed
apps can no longer be updated and must be removed and installed again.

## Credits and license

Based on [Open Headunit](https://github.com/andreknieriem/open-headunit) (formerly Headunit Revived)
by André Rinas, itself based on headunit by Michael Reid. Imported at commit `3b9ffc71fbd4` on
31 December 2026 and changed since: own name, package id and look, and updates installed inside the app.
Their guide is in [docs/UPSTREAM_README.md](docs/UPSTREAM_README.md).

The Overpass typeface (`app/src/main/res/font`) is under the SIL Open Font License 1.1, see [docs/OVERPASS_LICENSE.txt](docs/OVERPASS_LICENSE.txt).

Licensed under the GNU AGPL v3, see [LICENSE](LICENSE). Not affiliated with Google or Android Auto.
