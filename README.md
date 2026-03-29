# 💀 SleepKiller — The Unstoppable Alarm

<p align="center">
  <img src="app/src/main/res/drawable/half_faced_scary_robot.png" width="280" alt="SleepKiller Banner"/>
</p>

<p align="center">
  <b>An Android alarm app so aggressive, it won't stop until you prove you're awake.</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-red?style=for-the-badge&logo=android"/>
  <img src="https://img.shields.io/badge/Language-Kotlin-darkred?style=for-the-badge&logo=kotlin"/>
  <img src="https://img.shields.io/badge/MinSDK-26-black?style=for-the-badge"/>
  <img src="https://img.shields.io/badge/Theme-Red%20%26%20Black-red?style=for-the-badge"/>
</p>

---

## 🔥 What is SleepKiller?

**SleepKiller** is a next-level Android alarm application built for people who simply cannot wake up. Unlike any normal alarm:

- It plays **all your selected MP3s back-to-back, non-stop**
- The alarm **cannot be dismissed** until you enter your **pre-set 6-digit PIN**
- Volume controls are **locked** — you cannot change the volume while the alarm rings
- The alarm **persists even if you close the app**
- The full UI is **visually terrifying** to make sure you're mentally awake 🔴

---

## ✨ Features

### 🎬 Cinematic Intro
- App opens with a **full-screen scary robot** face slowly zooming toward you
- The text *"Hi, Sleep addicted... I am your nightmare — SLEEP KILLER"* fades in and **shakes like spoken words** (lip-movement animation)
- 12 seconds of immersive opening before the setup begins

### 🌀 Hell Tunnel Background
- Every setup screen has a **custom animated background**
- Concentric red elliptical rings rush outward from the center — like **speeding through a hell tunnel at 100 km/hr**
- Built entirely with a custom `Canvas` view (`HellTunnelView.kt`) — silky smooth 60fps
- Radial perspective lines, red glow effects, and depth halos

### ⏰ Step-by-Step Setup Wizard
Each step is **full-screen** with smooth fade+slide transitions:

| Step | Description |
|------|-------------|
| **1. TIME PROTOCOL** | Select the alarm time using a time picker. The app shows a **human status emoji** matching the selected hour (e.g. 😴 Deep Sleep at 2 AM, 🍱 Lunch at 12 PM) |
| **2. AUDIO REPOSITORY** | Mount multiple MP3 files from your device using the system file picker |
| **3. EXECUTION CONFIG** | Choose **playback sequence** (Random / Sequential / Alphabetical) and set your **6-digit deactivation PIN** |
| **4. SLEEP KILLER ACTIVATE** | One big dramatic button to engage the protocol |
| **5. COUNTDOWN** | Full-screen live countdown `HH:MM:SS` showing time until the alarm fires. Abort requires your PIN |

### 💀 Lock Screen Overlay (Alarm Ringing)
- The scary robot **takes over your screen** as background
- Text reads **"SYSTEM LOCKED"** and **"AUTHENTICATION REQUIRED"**
- Enter the correct PIN to disarm
- **Back button is disabled**
- **Volume keys are captured** — no escaping by lowering the volume

---

## 📂 Project Structure

```
sleepkiller/
├── app/src/main/
│   ├── java/com/madan/sleepkiller/
│   │   ├── MainActivity.kt          # 5-step animated setup wizard
│   │   ├── AlarmReceiver.kt         # BroadcastReceiver for alarm trigger
│   │   ├── AlarmService.kt          # Foreground service — plays MP3s non-stop
│   │   ├── LockScreenActivity.kt    # PIN lock screen when alarm rings
│   │   └── HellTunnelView.kt        # Custom Canvas view — animated hell tunnel
│   ├── res/
│   │   ├── layout/
│   │   │   ├── activity_main.xml    # Main wizard layout (all 5 steps in one FrameLayout)
│   │   │   └── activity_lock_screen.xml
│   │   ├── drawable/
│   │   │   ├── half_faced_scary_robot.png
│   │   │   ├── deep_hell.png
│   │   │   └── bg_gradient_lock.xml
│   │   └── values/
│   │       ├── colors.xml
│   │       ├── strings.xml
│   │       └── themes.xml
│   └── AndroidManifest.xml
├── sleepkiller.apk                  # Ready-to-install debug APK
└── README.md
```

---

## 🛠️ Tech Stack

| Component | Technology |
|-----------|-----------|
| Language | Kotlin |
| UI Framework | Android XML + Material Design 3 |
| Background Service | `ForegroundService` with `MediaPlayer` |
| Alarm Scheduling | `AlarmManager.setExactAndAllowWhileIdle` |
| Persistent Storage | `SharedPreferences` + `Gson` |
| Animation | `ObjectAnimator`, `ViewPropertyAnimator`, Custom `Canvas` |
| File Picker | `ActivityResultContracts.OpenMultipleDocuments` |
| Coroutines | `kotlinx.coroutines` (countdown timer) |
| Lock Screen | `KeyguardManager` + Window flags |

---

## 📲 Installation

### Option A — Direct APK Install
1. Download [`sleepkiller.apk`](./sleepkiller.apk) from this repo
2. Transfer to your Android device
3. Enable **"Install from Unknown Sources"** in Settings
4. Install and open

### Option B — Build from Source
**Requirements:** Android Studio Hedgehog+, JDK 17, Android SDK 34

```bash
git clone https://github.com/Rajnayak0/sleepkiller.git
cd sleepkiller
./gradlew assembleDebug
# APK at: app/build/outputs/apk/debug/app-debug.apk
```

---

## 🔐 Permissions Required

| Permission | Purpose |
|-----------|---------|
| `SCHEDULE_EXACT_ALARM` | Fire alarm at exact time |
| `WAKE_LOCK` | Keep CPU alive when alarm fires |
| `FOREGROUND_SERVICE` | Keep music playing when app is closed |
| `READ_MEDIA_AUDIO` | Access user's MP3 files |
| `SYSTEM_ALERT_WINDOW` | Overlay lock screen with alarm UI |
| `USE_FULL_SCREEN_INTENT` | Take over screen when alarm fires |
| `DISABLE_KEYGUARD` | Show alarm over the device lock screen |
| `RECEIVE_BOOT_COMPLETED` | Re-schedule alarm after reboot |

---

## 🎵 Playback Order Options

| Mode | Behaviour |
|------|-----------|
| **Random Core** | Shuffles all selected MP3s on each alarm fire |
| **Sequential Timeline** | Plays in the exact order you selected the files |
| **Alphabetic Sort** | Sorts files A→Z by filename before playing |

---

## 📸 Screenshots

> *(Install and run for the full cinematic experience)*

| Intro | Setup | Countdown | Alarm |
|-------|-------|-----------|-------|
| 🤖 Robot zooms in | 🌀 Hell tunnel wizard | ⏱️ Live countdown | 💀 Cannot escape |

---

## 🧠 How It Works — Architecture

```
User sets alarm
    │
    ▼
AlarmManager (setExactAndAllowWhileIdle)
    │ (at set time)
    ▼
AlarmReceiver (BroadcastReceiver)
    │
    ├──► AlarmService.startForeground()   → plays MP3 files continuously
    │
    └──► LockScreenActivity.start()       → covers screen, blocks back/volume
              │
              └── User enters correct PIN
                        │
                        ▼
                  AlarmService.STOP_ALARM  → music stops
                  Activity finishes
```

---

## 🚀 Developer

**Madan / Rajnayak0**
- GitHub: [@Rajnayak0](https://github.com/Rajnayak0)

---

## 📄 License

This project is open source. Feel free to use, modify, and share.

---

<p align="center">
  <i>"The only alarm that guarantees you're truly awake."</i><br/>
  <b>— SleepKiller 💀</b>
</p>
