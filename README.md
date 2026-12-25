# JIDU CONTROL UNIT

Skeuomorphic Android application for enabling persistent root SSH on Jio JIDU 6j01 / 6j11 routers over the local network, then testing the front-panel RGB LED over that SSH session.

Licensed under the [MIT License](LICENSE). Free and open-source software.

## Disclaimer and responsibility

The owner, maintainer, copyright holder, and contributors take **no responsibility** for anything that happens as a result of using this software. There is no warranty of any kind. By using it you accept all risk, including loss of warranty, breach of service terms, service interruption, configuration damage, or permanent hardware damage.

Use this only on hardware you own or are explicitly authorized to modify. Do not point it at a network or device you do not control. The maintainer does not endorse or encourage unauthorized access to any system and accepts no liability for misuse by third parties.

This project is independent and is not affiliated with, endorsed by, or connected to Jio, Reliance Jio Infocomm, Sercomm, MediaTek, Qualcomm, or OpenWrt. All trademarks belong to their respective owners.

**Public repository hygiene:** no personal router passwords, Wi-Fi keys, serial numbers, or device backups are committed here. The built-in defaults are the stock management URL `https://192.168.31.1` and the documented factory password `Jiocentrum`; enter your own admin password in the app field. Do not paste real credentials into issues, pull requests, or screenshots.

## What the app does

- Takes a router admin URL and password, pre-filled with defaults when left blank.
- Big red **start jb** button runs two injection routes in order and prints verbose timestamped logs to an inset phosphor terminal:
  1. `setDosPreventions` / `icmpControl` — serves the installer on an unprivileged LAN port (`8080`) that the router fetches itself, then restores the previous DoS-prevention settings.
  2. `changeUserPassword` / password-history hash — direct in-band `passwd -d root` and `dropbear -p 22` bootstrap when the first route does not land.
- Installer writes `/etc/init.d/idu-ssh` (`START=99`) so Dropbear survives reboots (the vendor's `/etc/init.d/dropbear` disables SSH on Release boots and there is no `/etc/init.d/rc.local`).
- On success reveals an SSH command (`ssh root@<host>`) with an SVG copy button, and an LED test panel.
- LED test panel: 7 preset colour swatches (red, green, blue, yellow, cyan, magenta, white), a hand-drawn HSV colour wheel with no brightness control, and an SVG power button that turns the LED off. Commands run over the root SSH session via JSch (`com.github.mwiede:jsch`, BSD-3-Clause / ISC).

The three RGB channels on these boards (`/sys/class/leds/led0_r`, `led0_g`, `led0_b`) are binary GPIO outputs. The colour wheel therefore maps the picked colour to the nearest on/off RGB combination; there is no dimming or brightness channel on this hardware.

All button icons are Android vector drawables built from SVG path data (`res/drawable/ic_*.xml`). No emoji are used anywhere in the app.

## Building with GitHub Actions

The repository compiles automatically on every push to `main` and pull request, and can also be triggered manually from **Actions → build apk → Run workflow**. Every `main` push or manual run publishes a GitHub Release (`v1.1.<build>`) with the installable APK attached.

1. `.github/workflows/build.yml` starts an `ubuntu-latest` runner.
2. `actions/setup-java@v4` installs Temurin JDK 17.
3. `android-actions/setup-android@v3` installs the Android command-line tools; `sdkmanager` adds `platforms;android-36` and `build-tools;36.0.0`.
4. `./gradlew assembleDebug --no-daemon --stacktrace` resolves Gradle 8.13, Android Gradle Plugin 8.13.2 and JSch 0.2.26 from Google Maven and Maven Central, then builds the APK with `compileSdk 36` and `targetSdk 36`.
5. `actions/upload-artifact@v4` publishes `jidu-control-debug`, and `softprops/action-gh-release@v2` attaches `JIDU-CONTROL-1.1.apk` to the run's GitHub Release. Download it from **Releases** (or the run's Artifacts section) and install on Android 8.0 (API 26) through Android 16 (API 36) with `adb install` or by opening the file on the phone.

Android 16 (API 36) enforces edge-to-edge for `targetSdk 36`; the app applies system-bar and cutout insets to its root view so the controls stay clear of the status and navigation bars.

Local build with the same toolchain:

```sh
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

## Notes

- Phone and router must share the same LAN and subnet, with AP/client isolation off and no VPN active, because the router initiates the callback to the phone on port 8080.
- The installer clears root's password (`passwd -d root`), so passwordless `ssh root@<router>` works from the LAN until you set one with `passwd` over SSH.
- The app code is a clean-room implementation of the router's own JSON-RPC API. It does not bundle or derive from `idu-unlock`, which is licensed under PolyForm Noncommercial 1.0.0.
