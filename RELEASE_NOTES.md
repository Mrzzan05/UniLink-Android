## UniLink Android v2.0.0 — Noir Redesign & Core Reliability

### Brand-new Noir UI
- **UniLink Noir design system:** crisp high-contrast dark surfaces (**AMOLED Pure Black**, **Carbon**, **Midnight Ink**) plus an **Editorial Light** mode, **8 selectable accent colors** (default: Acid Lime), and ambient top status glow.
- **Bilingual typography:** bundled open-source **Vazirmatn** for Persian (RTL), **Archivo / Archivo Expanded** for English, and **JetBrains Mono** (`tnum`) for timers, data counters, fingerprints and logs.
- **Redesigned Connection Command Deck:** mechanical Split-Flap status board, live rolling uptime odometer, active account & remaining-data hero card with 1-tap switching, and **3 selectable Connect controls** (**Morphing Pill**, **Orbital Ring**, **Slide-to-Connect**).
- **4-tab Elastic Floating Dock + Mini Status Pill:** fluid sliding tab indicator, compact live connection pill on secondary tabs, and quick access to Campus Networks from both the header chip and Settings.
- **Noir Studio, Console & Bottom Sheets:** live appearance studio in Settings, filterable Activity console with 1-tap Copy & Share, sleek Noir bottom sheets for accounts and networks, **Adaptive + Monochrome launcher icon**, and a matching **Noir home-screen widget**.

### Reliability, Battery & Bug Fixes
- **Safer encrypted storage:** disk writes and Keystore encryption now run on a serialized background thread (never blocking UI) and refuse to overwrite encrypted files on a transient boot-time Keystore error.
- **Fixed OkHttp thread-pool leak:** portal, usage, and update clients now share a single OkHttp Dispatcher instead of spawning new thread pools on every keepalive.
- **Engine stability & real uptime:** fixed race conditions in account switching, pause/sign-out and keepalive; replaced non-thread-safe `SimpleDateFormat` with `DateTimeFormatter`; anchored uptime in the engine so it never resets on reopen or rotation; instant UI/notification language updates.
- **Lower-battery Doze wakeups:** turning off *Keep CPU awake* now schedules low-power `AlarmManager` wakeups for keepalives. Persistent notification also gains a quick **Pause / Connect** action and remaining data display.
- **Usage & Wi-Fi fixes:** fixed inverted progress bar and quota check in Account Switcher, added usage-portal certificate approval right on the Connection tab, added per-account Refresh button, restored the **Wi-Fi is off** card, added an interactive **VPN Split-Tunneling** helper card, added `usageUrl` editing in Networks, and improved Wi-Fi roaming & Location permission recovery.

### Update
Install `UniLink-v2.0.0.apk` over your previous release; your encrypted accounts and settings are preserved. The signing certificate SHA-256 is printed at the bottom of these notes (see `SECURITY.md`).

> Unofficial project, not affiliated with any university or with Sophos. Use only accounts you are authorized to use.
