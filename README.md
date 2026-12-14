<div align="center">

# UniLink for Android

**Stay signed in to your university Wi-Fi: automatically, reliably, and without touching the browser.**

[![Build APK](../../actions/workflows/build-apk.yml/badge.svg)](../../actions/workflows/build-apk.yml)
[![Release](https://img.shields.io/github/v/release/Mrzzan05/UniLink-Android)](../../releases/latest)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/license-GPL--3.0--or--later-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)

[**Download the latest APK**](../../releases/latest) · [فارسی](README_FA.md) · [Changelog](CHANGELOG.md)

</div>

---

UniLink signs you in to Sophos / Cyberoam captive portals (built for Urmia University's **UUWN**) and keeps the session alive in the background. It is the Android companion to the Windows version of UniLink.

Phones close browser tabs, sleep the screen and often run a VPN, and each of those breaks a portal session. UniLink handles sign-in and keepalives from a lightweight background service, wrapped in the high-contrast **UniLink Noir** interface.

## Features

| | |
|---|---|
| **UniLink Noir UI** | High-contrast **AMOLED Pure Black**, **Carbon**, **Midnight Ink**, and **Editorial Light** surfaces, **8 selectable accent colors** (Acid Lime, Ice, Mint, Chalk, Ember, Violet, Gold, Rose), ambient top glow, and **Noir Studio** live customization. |
| **Custom Bilingual Typography** | Bundled open-source **Vazirmatn** for Persian (RTL), **Archivo / Archivo Expanded** for English, and **JetBrains Mono** tabular numerals for uptime odometers, data counters, SHA-256 fingerprints, and logs. |
| **3 Connect Control Styles** | Choose between the signature **Morphing Pill** (shrinks into a spinner while signing in), **Orbital Ring**, or **Slide-to-Connect** right in Settings. |
| **Floating 4-Tab Dock & Mini Pill** | Elastic sliding bottom dock (`Connection`, `Accounts`, `Activity`, `Settings`) with a floating live **Mini Status Pill** on other tabs and 1-tap access to Campus Networks from the Connection header and Settings. |
| **VPN-Safe + Split-Tunnel Helper** | Portal traffic is bound to the physical Wi-Fi interface, so it works while a VPN is on. If a strict VPN refuses direct binding (`EPERM`), UniLink retries safely over the default route and shows an interactive split-tunneling guide. |
| **Multiple Accounts & Quick Switch** | Accounts are tried in order (or **Most data first**). Tap the Active Account card on Connection (or hold the Accounts tab) to switch accounts instantly. Monthly quota limits lift automatically on renewal or fresh usage checks. |
| **Remaining Data Tracking** | Reads each account's remaining monthly data from the university user portal (`gate1.urmia.ac.ir:8450`), with total remaining GB summary, per-account refresh, and color-coded remaining-data bars across Connection, Accounts, Quick Settings tile, widget, and notification. |
| **Certificate Pinning** | Both the sign-in portal and usage portal use SHA-256 leaf certificate pinning with one-time user approval (with 1-tap fingerprint copy). No password is ever sent before approval, and HTTP redirects are refused. |
| **Encrypted Storage** | Accounts and settings are encrypted with AES-256-GCM using a non-exportable Android Keystore key, written asynchronously off the main thread with boot-error data-loss protection. |
| **Battery-Smart Background Service** | Persistent notification with live remaining data and a quick **Pause / Connect** action, optional CPU/Wi-Fi locks, **AlarmManager** Doze wakeups when CPU wake lock is off, and a per-brand battery guide. |
| **Adaptive Icon, Tile & Noir Widget** | Android 13+ Adaptive + Monochrome themed icon, smart Quick Settings tile, and a matching AMOLED Noir home-screen widget. |
| **Filterable Activity Console** | Monospace diagnostic log (`All / Issues / Usage` filters) with 1-tap **Copy** and **Share**. Passwords and student numbers are never logged. |

## Install

1. Open the [latest release](../../releases/latest) on your phone and download `UniLink-vX.Y.Z.apk`.
2. Open the file and allow **Install unknown apps** if Android asks.
3. Complete the short first-run tour and allow **Location** (Android only reveals the Wi-Fi SSID to apps that have it; location is never stored or sent), **Notifications**, and **Unrestricted battery**.
4. **Accounts** tab → **+** → add your student number and password.
5. Join `UUWN`. On the **Connection** tab a certificate card appears: compare its SHA-256 fingerprint with your browser's login page, then tap **Trust this certificate**.

After that UniLink signs in automatically whenever you are on campus Wi-Fi. Releases share the same signing key, so updating keeps all accounts and settings intact.

Optionally add the **Quick Settings tile** or the **Noir home-screen widget** (long-press home screen → Widgets → UniLink).

## The four tabs (+ Campus Networks)

- **Connection**: Split-Flap status board, live uptime odometer, primary Connect control (`Pill / Ring / Slide`), Active Account & remaining-data card (tap to switch accounts), contextual alerts (Wi-Fi off, VPN blocked, rejected passwords, portal & usage certificates), and session telemetry.
- **Accounts**: total remaining GB summary, add/edit/reorder/disable/set default via Noir bottom sheets, **Refresh all** and per-account refresh, 1-tap **Use this account**.
- **Activity**: monospace console with `All / Issues / Usage` filters, **Copy**, **Share**, and **Clear**.
- **Settings**: **Campus Networks** manager (SSIDs, portal URLs, usage portal URL, keepalive interval, timezone, certificate pins, Urmia preset restore), **Noir Studio** (surfaces, 8 accents, connect style, dock & pill toggles), language, auto sign-in, battery locks, permissions, per-brand battery guide, tour, and update checker.

## Battery

Many phones (Samsung, Xiaomi, Huawei, Oppo, Vivo…) kill background apps aggressively. **Settings → Battery guide** lists step-by-step instructions for your phone brand first.

In Settings you can tune battery usage with two switches:

- **Keep CPU awake**: holds a partial wake lock while on campus Wi-Fi for exact timers. When switched **off**, UniLink automatically falls back to low-power **Android Doze alarms (`AlarmManager`)** to wake up for keepalives and save significant battery.
- **Keep Wi-Fi at full power**: keeps the Wi-Fi radio low-latency while the screen is off.

Watch the **Session telemetry** strip on the Connection tab (successful, failed, and late keepalives) to find your lightest reliable setup.

## Troubleshooting

**VPN blocks UniLink (`Binding socket to network … EPERM`)**
Strict VPN modes forbid direct Wi-Fi binding. Exclude UniLink in your VPN's **Split Tunneling / Per-app proxy** settings (or enable **Allow LAN / Bypass local network**). When blocked, UniLink displays an in-app card with exact steps for V2rayNG, MahsaNG, Hiddify, Nekobox, and ZedSecure.

**"Waiting for campus Wi-Fi" while connected**
Grant **Location** permission (Android hides the Wi-Fi name otherwise — UniLink now immediately re-reads the SSID once granted), or enable portal-only matching in **Networks**.

**Remaining data shows a certificate or network error**
The usage page (`gate1.urmia.ac.ir:8450`) uses the same Wi-Fi binding and certificate pinning. Approve its certificate directly from the Connection or Accounts tab, and exclude UniLink from strict VPNs.

**Anything else**
Open an issue and paste the log from **Activity → Copy / Share**. Passwords and student numbers are never included.

## Build it yourself

Push to GitHub and the **Build APK** workflow builds both minified release and debug APKs automatically:

- Every push to `main` builds `UniLink-release-apk` and `UniLink-debug-apk` under **Actions → latest run → Artifacts**.
- Pushing a version tag (e.g. `v2.0.0`) verifies the private release signing key and publishes a **GitHub Release** with the APK and its SHA-256 checksum:

```bash
git tag v2.0.0
git push origin v2.0.0
```

Locally: open in Android Studio (JDK 17+, Android SDK 35) or run `./gradlew assembleRelease` (Gradle 8.9). Unit tests run automatically before assembling any APK.

## License & Disclaimer

UniLink is free software under **GNU GPL v3 or later** (see [LICENSE](LICENSE)). Bundled fonts (**Vazirmatn**, **Archivo**, **JetBrains Mono**) are licensed under the SIL Open Font License (OFL).

UniLink is an independent, unofficial project not affiliated with any university or with Sophos. Use it only with accounts you are authorized to use, and follow your institution's network policy.
