# Mesh2Ride 🏍️📡

**OsmAnd group riding plugin** powered by **Meshtastic LoRa mesh** for real-time rider location sharing.

## What It Does

Mesh2Ride bridges Meshtastic mesh network position data into OsmAnd maps. Riders equipped with LoRa devices (with GPS) share their positions over the mesh, and Mesh2Ride displays all group members as markers on OsmAnd's map — in real-time, with customizable intervals.

## Architecture

```
LoRa Devices ←→ Meshtastic App ←→ Mesh2Ride → OsmAnd Map Layer
    (RF)           (BLE)          (AIDL)      (lightweight)
```

- **BLE connection** — Smartphone connects to LoRa device via Bluetooth through the Meshtastic app
- **Lightweight map layer** — Rider positions are drawn on a single OsmAnd user layer (no GPX, no heavy overlays)
- **AIDL dual-bridge** — Communicates with both Meshtastic and OsmAnd via their respective AIDL interfaces
- **Min 120s interval** — Prevents LoRa mesh network congestion

## Requirements

- Android 8.0+ (API 26+)
- **OsmAnd** or **OsmAnd+** installed
- **Meshtastic** Android app installed and connected to a LoRa device
- All riders on the **same Meshtastic channel** (shared encryption key)
- Each rider identified by their **4-character node name**

## Setup

1. Configure all rider LoRa devices on the same Meshtastic channel (shared key)
2. Ensure each device has a unique 4-character short name
3. Install Mesh2Ride, OsmAnd, and Meshtastic on your Android phone
4. Open Mesh2Ride → Settings → Select your OsmAnd version
5. Adjust update interval as needed
6. Press **Start Ride** — riders appear on OsmAnd map!

## Build

```bash
# Clone and build
cd Mesh2Ride
./gradlew assembleDebug

# Install on device
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Settings

| Setting | Default | Range | Description |
|---|---|---|---|
| Update Interval | 120s | 120–600s | OsmAnd map refresh frequency (min 120s to prevent mesh congestion) |
| Stale Timeout | 5 min | 1–30 min | Remove inactive riders |
| Show Speed | On | — | Speed label on markers |
| Show Heading | On | — | Direction arrows on markers |
| OsmAnd Package | OsmAnd+ | OsmAnd/OsmAnd+ | Which OsmAnd to use |

## Tech Stack

- **Kotlin** + **Jetpack Compose** (Material3)
- **Hilt** (dependency injection)
- **DataStore** (settings persistence)
- **OsmAnd AIDL API** (map layer management)
- **Meshtastic AIDL API** (mesh position data)
- **Foreground Service** (background ride tracking)

## License

MIT
