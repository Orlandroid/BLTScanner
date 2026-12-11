package com.example.bltscanner.bluetooth

import android.bluetooth.BluetoothGattCharacteristic

object BleUtils {
    fun getServiceFriendlyName(uuidStr: String): String {
        val upper = uuidStr.uppercase()
        return when {
            upper.contains("1800") -> "Generic Access Service"
            upper.contains("1801") -> "Generic Attribute Service"
            upper.contains("180A") -> "Device Information Service"
            upper.contains("180F") -> "Battery Service"
            upper.contains("180D") -> "Heart Rate Service"
            upper.contains("1805") -> "Current Time Service"
            upper.contains("1802") -> "Immediate Alert Service"
            else -> "Custom GATT Service"
        }
    }

    fun getCharacteristicFriendlyName(uuidStr: String): String {
        val upper = uuidStr.uppercase()
        return when {
            upper.contains("2A00") -> "Device Name"
            upper.contains("2A01") -> "Appearance"
            upper.contains("2A19") -> "Battery Level"
            upper.contains("2A29") -> "Manufacturer Name"
            upper.contains("2A24") -> "Model Number"
            upper.contains("2A25") -> "Serial Number"
            upper.contains("2A27") -> "Hardware Revision"
            upper.contains("2A28") -> "Software Revision"
            else -> "GATT Characteristic"
        }
    }

    fun getCharacteristicPropertiesString(props: Int): String {
        val propList = mutableListOf<String>()
        if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) propList.add("READ")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 || (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) propList.add("WRITE")
        if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) propList.add("NOTIFY")
        if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) propList.add("INDICATE")
        return if (propList.isEmpty()) "NONE" else propList.joinToString(", ")
    }
}
