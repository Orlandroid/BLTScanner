package com.example.bltscanner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.bltscanner.ui.theme.BltScannerTheme
import com.example.bltscanner.utils.hasRequiredBluetoothPermissions
import java.util.Locale
import java.util.UUID
import kotlin.math.pow

enum class BleConnectionState(
    val label: String
) {
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    DISCONNECTED("Disconnected")
}

data class GattServiceInfo(
    val uuid: String,
    val name: String,
    val characteristics: List<GattCharacteristicInfo>
)

data class GattCharacteristicInfo(
    val uuid: String,
    val name: String,
    val properties: String,
    val canRead: Boolean,
    val rawCharacteristic: BluetoothGattCharacteristic
)

private val BATTERY_SERVICE_UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
private val BATTERY_LEVEL_CHAR_UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleDeviceDetailScreen(
    device: BleDeviceItem,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var connectionState by remember { mutableStateOf(BleConnectionState.DISCONNECTED) }
    var batteryLevel by remember { mutableStateOf<Int?>(null) }
    var shouldConnect by remember { mutableStateOf(false) }
    var activeGatt by remember { mutableStateOf<BluetoothGatt?>(null) }

    var discoveredServices by remember { mutableStateOf<List<GattServiceInfo>>(emptyList()) }
    val readValues = remember { mutableStateMapOf<String, String>() }

    val bluetoothManager = remember(context) {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }
    val bluetoothAdapter = bluetoothManager?.adapter

    BackHandler {
        try {
            if (context.hasRequiredBluetoothPermissions()) {
                activeGatt?.disconnect()
                activeGatt?.close()
            }
        } catch (e: Exception) {
            Log.e("BLE_GATT", "Error disconnecting on back press", e)
        }
        onBackClick()
    }

    DisposableEffect(shouldConnect, device.address) {
        if (!shouldConnect || bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            return@DisposableEffect onDispose {}
        }

        connectionState = BleConnectionState.CONNECTING

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
                Log.d("BLE_GATT", "onConnectionStateChange status: $status, newState: $newState")
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            Log.d("BLE_GATT", "Connected to GATT server: ${device.address}")
                            connectionState = BleConnectionState.CONNECTED
                            gatt?.discoverServices()
                        } else {
                            Log.e("BLE_GATT", "Connection failed with GATT status: $status")
                            connectionState = BleConnectionState.DISCONNECTED
                            shouldConnect = false
                        }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        Log.d("BLE_GATT", "Disconnected from GATT server: ${device.address} (Status: $status)")
                        connectionState = BleConnectionState.DISCONNECTED
                        shouldConnect = false
                        discoveredServices = emptyList()
                    }
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS && gatt != null) {
                    val serviceList = gatt.services.map { service ->
                        val charList = service.characteristics.map { char ->
                            val canRead = (char.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                            GattCharacteristicInfo(
                                uuid = char.uuid.toString(),
                                name = getCharacteristicFriendlyName(char.uuid.toString()),
                                properties = getCharacteristicPropertiesString(char.properties),
                                canRead = canRead,
                                rawCharacteristic = char
                            )
                        }
                        GattServiceInfo(
                            uuid = service.uuid.toString(),
                            name = getServiceFriendlyName(service.uuid.toString()),
                            characteristics = charList
                        )
                    }
                    discoveredServices = serviceList

                    val batteryService = gatt.getService(BATTERY_SERVICE_UUID)
                    val batteryChar = batteryService?.getCharacteristic(BATTERY_LEVEL_CHAR_UUID)
                    if (batteryChar != null) {
                        gatt.readCharacteristic(batteryChar)
                    }
                }
            }

            @Deprecated("Used for compatibility across SDK levels")
            override fun onCharacteristicRead(
                gatt: BluetoothGatt?,
                characteristic: BluetoothGattCharacteristic?,
                status: Int
            ) {
                if (status == BluetoothGatt.GATT_SUCCESS && characteristic != null) {
                    @Suppress("DEPRECATION")
                    val rawBytes = characteristic.value
                    val uuidStr = characteristic.uuid.toString()

                    if (characteristic.uuid == BATTERY_LEVEL_CHAR_UUID) {
                        val level = rawBytes?.getOrNull(0)?.toInt()?.and(0xFF)
                        if (level != null) {
                            batteryLevel = level
                        }
                    }

                    val displayValue = if (rawBytes != null && rawBytes.isNotEmpty()) {
                        try {
                            String(rawBytes, Charsets.UTF_8).trim()
                                .ifEmpty { rawBytes.joinToString(" ") { "%02X".format(it) } }
                        } catch (_: Exception) {
                            rawBytes.joinToString(" ") { "%02X".format(it) }
                        }
                    } else {
                        "Empty"
                    }
                    readValues[uuidStr] = displayValue
                }
            }
        }

        try {
            if (context.hasRequiredBluetoothPermissions()) {
                val remoteDevice = bluetoothAdapter.getRemoteDevice(device.address)
                val gattInstance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    remoteDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                } else {
                    remoteDevice.connectGatt(context, false, gattCallback)
                }
                activeGatt = gattInstance
            }
        } catch (e: Exception) {
            Log.e("BLE_GATT", "Error connecting to device", e)
            connectionState = BleConnectionState.DISCONNECTED
            shouldConnect = false
        }

        onDispose {
            try {
                if (context.hasRequiredBluetoothPermissions()) {
                    activeGatt?.disconnect()
                    activeGatt?.close()
                    activeGatt = null
                }
            } catch (e: Exception) {
                Log.e("BLE_GATT", "Error disconnecting", e)
            }
            connectionState = BleConnectionState.DISCONNECTED
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Device Details") },
                navigationIcon = {
                    TextButton(onClick = {
                        try {
                            if (context.hasRequiredBluetoothPermissions()) {
                                activeGatt?.disconnect()
                                activeGatt?.close()
                            }
                        } catch (_: Exception) {}
                        onBackClick()
                    }) {
                        Text(
                            text = "← Back",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "MAC Address",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = device.address,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item {
                ConnectionStatusCard(
                    connectionState = connectionState,
                    isConnecting = shouldConnect,
                    onConnectClick = { shouldConnect = true },
                    onDisconnectClick = { shouldConnect = false }
                )
            }

            batteryLevel?.let { level ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Battery Information",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            DetailRow(label = "Battery Level", value = "$level%")
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { level / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Signal Information",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        DetailRow(
                            label = "Signal Strength (RSSI)",
                            value = "${device.rssi} dBm"
                        )

                        val signalQuality = when {
                            device.rssi >= -60 -> "Strong Signal (Very Close)"
                            device.rssi >= -80 -> "Medium Signal (Nearby)"
                            else -> "Weak Signal (Far away)"
                        }
                        DetailRow(
                            label = "Signal Quality",
                            value = signalQuality
                        )

                        val estimatedDistanceMeters = calculateDistance(device.rssi)
                        val distanceText = String.format(
                            Locale.US,
                            "%.2f m (~%.1f ft)",
                            estimatedDistanceMeters,
                            estimatedDistanceMeters * 3.28084
                        )
                        DetailRow(
                            label = "Estimated Distance",
                            value = distanceText
                        )
                    }
                }
            }

            if (discoveredServices.isNotEmpty()) {
                item {
                    Text(
                        text = "Discovered GATT Services (${discoveredServices.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(discoveredServices) { service ->
                    GattServiceCard(
                        service = service,
                        readValues = readValues,
                        onReadClick = { charInfo ->
                            try {
                                if (context.hasRequiredBluetoothPermissions()) {
                                    activeGatt?.readCharacteristic(charInfo.rawCharacteristic)
                                }
                            } catch (e: Exception) {
                                Log.e("BLE_GATT", "Error reading characteristic", e)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GattServiceCard(
    service: GattServiceInfo,
    readValues: Map<String, String>,
    onReadClick: (GattCharacteristicInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = service.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "UUID: ${service.uuid}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(modifier = Modifier.height(12.dp))

            service.characteristics.forEachIndexed { index, charInfo ->
                if (index > 0) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                }
                GattCharacteristicRow(
                    charInfo = charInfo,
                    readValue = readValues[charInfo.uuid],
                    onReadClick = { onReadClick(charInfo) }
                )
            }
        }
    }
}

@Composable
private fun GattCharacteristicRow(
    charInfo: GattCharacteristicInfo,
    readValue: String?,
    onReadClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = charInfo.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = charInfo.uuid,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = "Properties: ${charInfo.properties}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (charInfo.canRead) {
                OutlinedButton(
                    onClick = onReadClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Read", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        readValue?.let { valStr ->
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Value: $valStr",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(6.dp)
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionState: BleConnectionState,
    isConnecting: Boolean,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (backgroundColor, textColor) = when (connectionState) {
        BleConnectionState.CONNECTING -> Color(0xFFFFF3CD) to Color(0xFF856404)
        BleConnectionState.CONNECTED -> Color(0xFFD4EDDA) to Color(0xFF155724)
        BleConnectionState.DISCONNECTED -> Color(0xFFF8D7DA) to Color(0xFF721C24)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Connection Status",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = backgroundColor,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = connectionState.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (connectionState == BleConnectionState.DISCONNECTED && !isConnecting) {
                    Button(onClick = onConnectClick) {
                        Text("Connect")
                    }
                } else {
                    OutlinedButton(onClick = onDisconnectClick) {
                        Text("Disconnect")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun calculateDistance(rssi: Int, txPowerAt1m: Int = -59): Double {
    if (rssi == 0) return -1.0
    val ratio = (txPowerAt1m - rssi) / (10.0 * 2.0)
    return 10.0.pow(ratio)
}

private fun getServiceFriendlyName(uuidStr: String): String {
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

private fun getCharacteristicFriendlyName(uuidStr: String): String {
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

private fun getCharacteristicPropertiesString(props: Int): String {
    val propList = mutableListOf<String>()
    if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) propList.add("READ")
    if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 || (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) propList.add("WRITE")
    if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) propList.add("NOTIFY")
    if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) propList.add("INDICATE")
    return if (propList.isEmpty()) "NONE" else propList.joinToString(", ")
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun BleDeviceDetailScreenPreview() {
    BltScannerTheme {
        BleDeviceDetailScreen(
            device = BleDeviceItem(
                name = "Smart Fitness Watch",
                address = "00:11:22:33:44:55",
                rssi = -55
            ),
            onBackClick = {}
        )
    }
}
