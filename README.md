# BLTScanner - Bluetooth Low Energy Android App

`BLTScanner` is a modern Android application built with **Jetpack Compose**, **Kotlin Coroutines / Flows**, and **Android BLE APIs**. It provides real-time Bluetooth Low Energy (BLE) peripheral scanning, signal analysis, type-safe navigation, and GATT connection / service discovery.

---

## 🚀 Key Features

* 📡 **Real-Time BLE Scanning**: Uses `callbackFlow` and `awaitClose` to stream discovered BLE devices reactively.
* 📶 **RSSI Signal Sorting & Distance Estimation**: Automatically sorts peripherals by signal strength and estimates approximate distance in meters and feet.
* ⏳ **Stale Device Timeout**: 10-second expiration filter eliminates UI jumping and flickering when scan packets fluctuate.
* 🔋 **Reactive Bluetooth Detection**: Registers a `BroadcastReceiver` to handle Bluetooth state changes (ON/OFF) instantly without requiring app restarts.
* 🗺️ **Type-Safe Navigation**: Leverages Jetpack Navigation Compose 2.8+ and `kotlinx.serialization` for type-safe object passing between screens.
* 🔗 **Bluetooth GATT Connection**: Connects to peripherals over GATT using `BluetoothDevice.TRANSPORT_LE` with connection state badges (**Connecting** / **Connected** / **Disconnected**).
* 🔍 **GATT Services & Characteristics Discovery**: Discovers all services and characteristics, mapping standard Bluetooth SIG UUIDs (Device Info, Battery Service, Generic Access) to user-friendly names.
* 📖 **Characteristic Reading**: Interactive **Read** button executes `gatt.readCharacteristic()` and displays live characteristic data.

---

## 🏗️ Architecture & Tech Stack

* **UI**: [Jetpack Compose](https://developer.android.com/jetpack/compose) with Material Design 3.
* **Navigation**: Jetpack Navigation Compose with Kotlin Serialization (`@Serializable`).
* **Asynchronous & Reactive**: Kotlin Coroutines, `callbackFlow`, `awaitClose`, `StateFlow`, `ScannerViewModel`.
* **Bluetooth APIs**: `BluetoothLeScanner`, `BluetoothGatt`, `BluetoothGattCallback`, `ScanRecord`.

---

## 🛠️ How to Test with nRF Connect

1. **Install nRF Connect**: Download **nRF Connect for Mobile** on a second Android device or iPhone from the Play Store / App Store.
2. **Set up an Advertiser**:
   * Open **nRF Connect** and navigate to the **Advertiser** tab.
   * Tap **"+"** to add an advertiser profile.
   * Add **Battery Service (`0x180F`)** with a Battery Level characteristic (`0x2A19`).
   * Add **Device Information Service (`0x180A`)** with Manufacturer Name (`0x2A29`).
3. **Start Advertising**: Tap **Start Advertising** on the second device.
4. **Scan & Connect in BLTScanner**:
   * Open `BLTScanner` on your main device.
   * Grant Bluetooth & Location permissions if prompted.
   * Tap on the advertising device in the list to open **Device Details**.
   * Tap **Connect** to establish a GATT connection and inspect discovered services & read characteristic values!

---

## 📋 Requirements & Permissions

* **Min SDK**: 24 (Android 7.0)
* **Target SDK**: 37 (Android 15+)
* **Permissions**: `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `ACCESS_FINE_LOCATION`
