<p align="center">
  <img src="docs/icons/zap.svg" width="72" alt="" />
  <img src="docs/icons/wifi.svg" width="48" alt="" />
  <img src="docs/icons/terminal.svg" width="48" alt="" />
  <img src="docs/icons/radio.svg" width="48" alt="" />
</p>

# airfiber jbr3ak

<img src="docs/icons/smartphone.svg" width="20" alt="" /> Material 3 Android application for enabling persistent root SSH on Jio JIDU 6j01 / 6j11 routers over the local network, then testing the front-panel RGB LED over that SSH session. Built with Google's [Material Components for Android](https://github.com/material-components/material-components-android) (`com.google.android.material:material:1.14.0`): `MaterialToolbar`, outlined `TextInputLayout` / `TextInputEditText`, `MaterialButton`, `MaterialCardView`, `ChipGroup`, and `LinearProgressIndicator`, on a `Theme.Material3.Dark.NoActionBar` tonal palette. Supports Android 8.0 (API 26) through Android 16 (API 36).

Licensed under the [MIT License](LICENSE). Free and open-source software.

## <img src="docs/icons/shield-check.svg" width="22" alt="" /> Disclaimer and responsibility

The owner, maintainer, copyright holder, and contributors take **no responsibility** for anything that happens as a result of using this software. There is no warranty of any kind. By using it you accept all risk, including loss of warranty, breach of service terms, service interruption, configuration damage, or permanent hardware damage.

Use this only on hardware you own or are explicitly authorized to modify. Do not point it at a network or device you do not control. The maintainer does not endorse or encourage unauthorized access to any system and accepts no liability for misuse by third parties.

This project is independent and is not affiliated with, endorsed by, or connected to Jio, Reliance Jio Infocomm, Sercomm, MediaTek, Qualcomm, or OpenWrt. All trademarks belong to their respective owners.

**Public repository hygiene:** no personal router passwords, Wi-Fi keys, serial numbers, or device backups are committed here. The built-in defaults are the stock management URL `https://192.168.31.1` and the documented factory password `Jiocentrum`; enter your own admin password in the app field. Do not paste real credentials into issues, pull requests, or screenshots.

## <img src="docs/icons/cpu.svg" width="22" alt="" /> What the app does

<img src="docs/icons/zap.svg" width="18" alt="" /> Takes a router admin URL and password, pre-filled with defaults when left blank. The big red **start jb** button runs two injection routes in order and prints verbose timestamped logs to an inset terminal:

1. `setDosPreventions` / `icmpControl` — serves the installer on an unprivileged LAN port (`8080`) that the router fetches itself, then restores the previous DoS-prevention settings.
2. `changeUserPassword` / password-history hash — direct in-band `passwd -d root` and `dropbear -p 22` bootstrap when the first route does not land.

<img src="docs/icons/key-round.svg" width="18" alt="" /> Installer writes `/etc/init.d/idu-ssh` (`START=99`) so Dropbear survives reboots (the vendor's `/etc/init.d/dropbear` disables SSH on Release boots and there is no `/etc/init.d/rc.local`).

<img src="docs/icons/terminal.svg" width="18" alt="" /> On success reveals an SSH command (`ssh root@<host>`) with an SVG copy button, and an LED test panel.

<img src="docs/icons/lightbulb.svg" width="18" alt="" /> LED test panel: 7 preset colour swatches (red, green, blue, yellow, cyan, magenta, white), a hand-drawn HSV colour wheel with no brightness control, and an SVG power button that turns the LED off. Commands write `0` or `255` to `/sys/class/leds/led0_r/brightness`, `/sys/class/leds/led0_g/brightness`, and `/sys/class/leds/led0_b/brightness` over the root SSH session via JSch (`com.github.mwiede:jsch`, BSD-3-Clause / ISC).

The three RGB channels on these boards are binary GPIO outputs. The colour wheel therefore maps the picked colour to the nearest on/off RGB combination; there is no dimming or brightness channel on this hardware.

<img src="docs/icons/camera.svg" width="18" alt="" /> Screenshots are allowed: the window clears `FLAG_SECURE` so OS screen capture works, and the header camera button saves a PNG of the app to `Pictures/airfiber-jbr3ak` (or the app's external pictures directory on Android 8–9).

<img src="docs/icons/radio.svg" width="18" alt="" /> Auto-update: the overflow **check for updates** button polls the GitHub Releases API, compares the latest tag against the installed version, downloads the APK to the app cache, and prompts to install. Installation hands off to the package installer, so the running app does not restart. Requires installing from unknown sources for this app.

## <img src="docs/icons/package.svg" width="22" alt="" /> Building with GitHub Actions

The repository compiles automatically on every push to `main` and pull request, and can also be triggered manually from **Actions → build apk → Run workflow**. Every `main` push or manual run publishes a GitHub Release (`v1.5.<build>`) with the installable APK attached.

1. `.github/workflows/build.yml` starts an `ubuntu-latest` runner.
2. `actions/setup-java@v4` installs Temurin JDK 17.
3. `android-actions/setup-android@v3` installs the Android command-line tools; `sdkmanager` adds `platforms;android-36` and `build-tools;36.0.0`.
4. `./gradlew assembleDebug --no-daemon --stacktrace` resolves Gradle 8.13, Android Gradle Plugin 8.13.2, Material 1.14.0, JSch 0.2.26 and AndroidSVG 1.4 from Google Maven and Maven Central, then builds the APK with `compileSdk 36` and `targetSdk 36`.
5. `actions/upload-artifact@v4` publishes `airfiber-jbr3ak-debug`, and `softprops/action-gh-release@v2` attaches `airfiber-jbr3ak-1.5.apk` to the run's GitHub Release. Download it from **Releases** (or the run's Artifacts section) and install on Android 8.0 through Android 16 with `adb install` or by opening the file on the phone.

Android 16 (API 36) enforces edge-to-edge for `targetSdk 36`; the app applies system-bar insets to its root view so the controls stay clear of the status and navigation bars.

Local build with the same toolchain:

```sh
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

## <img src="docs/icons/radio.svg" width="22" alt="" /> Notes

- Phone and router must share the same LAN and subnet, with AP/client isolation off and no VPN active, because the router initiates the callback to the phone on port 8080.
- The installer clears root's password (`passwd -d root`), so passwordless `ssh root@<router>` works from the LAN until you set one with `passwd` over SSH.
- The app code is a clean-room implementation of the router's own JSON-RPC API. It does not bundle or derive from `idu-unlock`, which is licensed under PolyForm Noncommercial 1.0.0.

## <img src="docs/icons/scale.svg" width="22" alt="" /> License and icons

App code: MIT ([LICENSE](LICENSE)). All UI icons are premade [Lucide](https://lucide.dev) SVGs (ISC License, see [docs/icons/LICENSE](docs/icons/LICENSE)), loaded from `assets/icons/` at runtime through AndroidSVG. Coloured copies in `docs/icons/` power the graphics in this README; the launcher foreground is the same Lucide Zap converted to an Android VectorDrawable because the launcher manifest requires a drawable resource. No emoji are used anywhere in the app.
