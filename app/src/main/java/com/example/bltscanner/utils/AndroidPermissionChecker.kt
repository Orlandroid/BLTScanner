package com.example.bltscanner.utils

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPermissionChecker @Inject constructor(
    @param:ApplicationContext private val context: Context
) : PermissionChecker {
    override fun hasBluetoothPermissions(): Boolean {
        return context.hasRequiredBluetoothPermissions()
    }
}
