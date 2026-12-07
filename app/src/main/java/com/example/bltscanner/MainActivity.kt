package com.example.bltscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.bltscanner.ui.theme.BltScannerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BltScannerTheme {
                var selectedDevice by remember { mutableStateOf<BleDeviceItem?>(null) }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    if (selectedDevice == null) {
                        HomeScannerScreen(
                            modifier = Modifier.padding(innerPadding),
                            onDeviceClick = { device -> selectedDevice = device }
                        )
                    } else {
                        BleDeviceDetailScreen(
                            device = selectedDevice!!,
                            onBackClick = { selectedDevice = null },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}
