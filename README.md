# Quicklinks — AI Assistant, Beauty Calendar & Quick Tools Widgets

Four Android home-screen widgets in one tiny app, designed and built entirely on a phone with [Termux](https://termux.dev) — no PC, no Android Studio.

**Designed by [@baliboyish](https://github.com/baliboyish) · Built with Muse AI × CopyPaste Department**

**Current release: v1.17.0** — decluttered widgets (icon + short label only, no subtexts or taglines, borderless cells floating on the panel), the new eighth **Neon** theme (matte dark panel, per-brand neon glow), Gallery preview theme swatches with a 3D flip, and companion-app micro-interactions (sliding segmented pill, swatch press/ring, "+ Add" checkmark morph, rolling Active counter, swipe-to-dismiss help sheet, themed slider panel with tick marks). Cream theme by default, with eight per-widget themes you can flip from inside the app (Cream, Dark, Cupertino, Fiesta, Arcade, Nothing, Frosted, Neon).

## The widgets

### 1. AI Assistant
Five borderless cells that open the native apps (with a web fallback if an app isn't installed): **ChatGPT, Claude, Muse, DeepSeek, Gemini** — icon, short label and accent line only, decluttered in v1.17.0.

### 2. AI Assistant — Strip (4×1)
The slim edition: icon, name and one accent line per cell, in a single row.

### 3. Beauty Calendar
A real month calendar (month arrows, today pill, event dots from your calendar after a one-time permission tap, plus a summary line counting the month's event days) plus **Quick Controls**:
- **Real one-tap Wi-Fi, Bluetooth and flashlight toggles** — not shortcuts to settings, actual toggles. If a legacy toggle call ever fails on your device, the tile falls back to opening the system Settings panel instead of silently doing nothing
- Media & ring volume bars that open a floating panel with a **truly draggable slider** (widgets alone can't receive drag gestures, so a tiny activity does it)

### 4. Quick Tools — Strip (4×1)
Five everyday shortcuts in one row: **Morphe, Termux, GitHub, Outlook, Gmail** — native app if installed, web fallback if not.

## Themes

The default look is **Cream** — warm cream panels, ink text, orange today pill. Since v1.9.0 every placed widget can individually switch themes: open the app, find the **Widget Themes** section, and flip each widget between the eight themes — **Cream** (default), **Dark** (near-black panel, ivory text, same accent colors, v1.9.0), **Cupertino**, **Fiesta** and **Arcade** (v1.10.0), **Nothing** (Nothing OS style, v1.11.0), **Frosted** (frosted glass, v1.12.0), and **Neon** (matte #0D0D12 panel with per-brand neon glow, v1.17.0). The Gallery tab previews every theme with a flip animation before you commit. It re-renders in place — no removing and re-adding widgets.

## The trick that makes the toggles possible

The app targets **API 28** (`android.target-sdk: 28` in `project.yml`). Android blocks `WifiManager.setWifiEnabled()` for apps targeting API 29+, and `BluetoothAdapter.enable()` for API 33+ — which is why the big widget apps lost their real toggles years ago. A sideloaded app that still targets 28 keeps them. The honest trade-off: this build can't go to the Play Store (which demands a current target API), so it's sideload-only — the "full power" edition.

## Build it yourself

You need Termux (from F-Droid) on an Android phone and [termux-builder](https://github.com/rianprei/termux-builder):

```bash
pkg install termux-builder   # plus its documented setup
# termux-builder builds against the TARGET platform; for target 28 you also
# need the official android-28 platform in ~/.termux-builder/sdk/platforms/
cd quicklinks-widgets
termux-builder build .
```

Then install `.build/quicklinks-debug.apk`. The project signs with a standard Android **debug** keystore (`debug.keystore`, not included in this repo — drop in your own, or let your builder generate one; `project.yml` expects the usual `androiddebugkey` / `android` defaults).

> Note: build outputs (`.build/`, `build/`) are gitignored. The full source is in this repo, including every icon PNG under `src/res/drawable/` and `src/res/drawable-nodpi/`.

## Install (no building)

Grab the APK from [Releases](../../releases), allow "install from unknown sources" for your file manager, and add the widgets from your launcher's widget picker (they're listed under **Quicklinks**). Play Protect will warn about an "unknown developer" — that's normal for sideloads.

## Permissions (and why)

`ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE`, `BLUETOOTH`/`BLUETOOTH_ADMIN` — the toggles (and reading their state). `FLASHLIGHT`, `MODIFY_AUDIO_SETTINGS` — torch and volume. `READ_CALENDAR` — only for event dots and the event-days summary, requested in-app when you tap the month title; deny it and everything else still works.

---
*Born as an "ide gabut" (a random idle idea) on 25 October 2026, live on a home screen the same day.*
