package com.example.bltscanner.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.bltscanner.presentation.detail.BleDeviceDetailScreen
import com.example.bltscanner.presentation.scanner.HomeScannerScreen
import com.example.bltscanner.model.BleDeviceItem
import kotlinx.serialization.Serializable

@Serializable
object ScannerListRoute

@Composable
fun BltScannerNavHost(
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ScannerListRoute,
        modifier = modifier
    ) {
        composable<ScannerListRoute> {
            HomeScannerScreen(
                onDeviceClick = { device ->
                    navController.navigate(device)
                }
            )
        }

        composable<BleDeviceItem> { backStackEntry ->
            val device: BleDeviceItem = backStackEntry.toRoute()

            BleDeviceDetailScreen(
                device = device,
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
