<p align="center">
  <img src="docs/icons/zap.svg" width="76" alt="airfiber jbr3ak logo" />
</p>

<h1 align="center">airfiber jbr3ak</h1>

<p align="center">
  <strong>One-tap root SSH unlock &amp; control panel for Jio JIDU 6j01 / 6j11 routers — right from your Android phone.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%20–%2016-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8-16" />
  <img src="https://img.shields.io/badge/Target-JIDU%206j01%20%2F%206j11-FF5252?style=for-the-badge&logo=wifi&logoColor=white" alt="JIDU 6j01 / 6j11" />
  <img src="https://img.shields.io/badge/License-MIT-7C4DFF?style=for-the-badge" alt="MIT License" />
  <a href="https://github.com/MINEOGO/JIDU-JBR3AK/releases/latest">
    <img src="https://img.shields.io/github/v/release/MINEOGO/JIDU-JBR3AK?style=for-the-badge&color=00BFA5&label=Latest%20APK" alt="Latest Release" />
  </a>
</p>

---

> [!WARNING]
> **Use only on routers you own.** Unlocking or modifying router firmware carries risk of warranty loss, service interruption, or damage. You assume all responsibility for running this tool. Not affiliated with Jio, Reliance, Sercomm, MediaTek, Qualcomm, or OpenWrt.

## ✨ Features

| Feature | What it does |
| :--- | :--- |
| <img src="docs/icons/zap.svg" width="16" alt="" /> **One-Tap Jailbreak** | Runs both unlock routes automatically over your LAN and installs persistent root SSH (`/etc/init.d/idu-ssh`) that survives reboots. |
| <img src="docs/icons/shield-check.svg" width="16" alt="" /> **State Memory & Verification** | Remembers whether your router is already unlocked and verifies live root SSH (`id -u == 0`) on launch and anytime with the **Verify** button. |
| <img src="docs/icons/lightbulb.svg" width="16" alt="" /> **RGB LED Control** | 7 color presets, an interactive HSV color wheel, live preview swatch, and an instant OFF button. |
| <img src="docs/icons/terminal.svg" width="16" alt="" /> **SSH Terminal** | Built-in remote shell with quick command chips (`uname -a`, `uptime`, `free -m`, `df -h`, `ps`, `ls /etc`) and smooth auto-scrolling output. |
| <img src="docs/icons/package.svg" width="16" alt="" /> **Interactive File Manager** | Browse `/`, create files and folders, edit &amp; save configs directly over SSH, and delete entries with confirmation. |
| <img src="docs/icons/cpu.svg" width="16" alt="" /> **Live System Stats** | Real-time dashboard (updates every 2.5s) with smooth rolling counters, progress bars, and auto-scaling memory units (`B`/`KB`/`MB`/`GB`). |
| <img src="docs/icons/wifi.svg" width="16" alt="" /> **Connected Devices** | Clean per-device cards showing hostname, IP, MAC, and live `ONLINE`/`BLOCKED` status — with one-tap **Block/Unblock**, **Speed Limit**, and quick actions. |
| <img src="docs/icons/shield-check.svg" width="16" alt="" /> **Firewall &amp; Port Forwards** | View and remove active `DROP`/`REJECT` rules, add new IP/port blocks, create TCP port forwards, and reload the firewall without typing raw commands. |
| <img src="docs/icons/zap.svg" width="16" alt="" /> **Traffic Redirect** | Redirect HTTP, DNS, HTTPS, TCP, or UDP requests from a specific device (or all devices) to any destination `IP:port` with one-tap removal. *(HTTPS note: port `443` triggers a TLS cert warning unless the destination serves a trusted certificate.)* |
| <img src="docs/icons/radio.svg" width="16" alt="" /> **Services &amp; Diagnostics** | Restart Dropbear/dnsmasq/network, renew WAN, reboot router, set a root password, back up `/etc/config`, inspect `logread`/`dmesg`, and run Ping/Traceroute/DNS. |
| <img src="docs/icons/camera.svg" width="16" alt="" /> **Built-in Screenshots** | Tap the camera button in the top bar to save a PNG straight to `Pictures/airfiber-jbr3ak`. |
| <img src="docs/icons/download.svg" width="16" alt="" /> **Signed In-App Updates** | Every release APK is consistently signed with CI secrets and tagged with its exact build version, so updates install cleanly without conflicts. |

## 🧭 Navigation

Open the **hamburger menu** in the top-left corner to jump between:

- **Core:** Jailbreak, LED Control
- **Terminal & Files:** SSH Terminal, File Manager (browse, create, edit, delete)
- **Router & Network:** System Stats (live), Network Tools (Connected Devices, Firewall &amp; Port Forwards, Ping/Traceroute/DNS), Services &amp; System (restarts, backups, root password, logs)

## ⚙️ How the Unlock Works

```mermaid
flowchart LR
    A["Phone on LAN<br/>(starts HTTP :8080)"] --> B["Router WCGI Login"]
    B --> C["Route 1: setDosPreventions<br/>(icmpControl callback)"]
    C -->|"Fetches installer"| D["Persistent Dropbear<br/>(/etc/init.d/idu-ssh)"]
    C -.->|"If blocked"| E["Route 2: changeUserPassword<br/>(direct bootstrap)"]
    E --> D
    D --> F["Root SSH Verified<br/>(uid = 0 on :22)"]
```

1. **Route 1 (`setDosPreventions` / `icmpControl`)** — hosts a small installer on port `8080`, triggers the router to fetch and run it, then restores the previous DoS prevention settings.
2. **Route 2 (`changeUserPassword`)** — fallback direct bootstrap running `passwd -d root` and starting `dropbear -p 22` if Route 1 doesn't land.
3. **Persistence** — writes `/etc/init.d/idu-ssh` (`START=99`) so SSH stays enabled across reboots.

> [!TIP]
> Make sure your phone and router are on the **same LAN/subnet** with **VPN off** and **AP/client isolation disabled**, since the router connects back to your phone on port `8080`.

> [!NOTE]
> The installer clears the `root` password (`passwd -d root`) so passwordless `ssh root@<router>` works on your local network. If you set a password with `passwd` later, the app will automatically prompt you for it whenever SSH asks for authentication.

## 📦 Download & Install

Grab the latest APK from the [**Releases page**](https://github.com/MINEOGO/JIDU-JBR3AK/releases/latest) and install it on Android 8.0 or newer.

<details>
<summary><strong>🛠️ Building from source</strong></summary>

```sh
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

GitHub Actions automatically builds and publishes a release APK on every push to `main` (and via manual dispatch under **Actions → build apk → Run workflow**).

</details>

<details>
<summary><strong>🔐 Defaults &amp; repo hygiene</strong></summary>

- Default admin URL: `https://192.168.31.1`
- Default factory password: `Jiocentrum`
- No personal credentials, Wi-Fi keys, serial numbers, or device backups are committed to this repository. Please scrub them from issues and screenshots too.

</details>

## 📄 License

Released under the [MIT License](LICENSE). Clean-room implementation of the router's JSON-RPC API. UI icons from [Lucide](https://lucide.dev) (ISC License, see [docs/icons/LICENSE](docs/icons/LICENSE)).

---

<p align="center">
  If <strong>airfiber jbr3ak</strong> helped unlock or manage your router, consider leaving a <strong>⭐ star</strong> so others can find it!
</p>
