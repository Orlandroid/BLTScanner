package com.example.bltscanner.di

import com.example.bltscanner.bluetooth.AndroidBluetoothAdapterProvider
import com.example.bltscanner.bluetooth.BluetoothAdapterProvider
import com.example.bltscanner.utils.AndroidPermissionChecker
import com.example.bltscanner.utils.PermissionChecker
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SystemModule {

    @Binds
    @Singleton
    abstract fun bindPermissionChecker(
        impl: AndroidPermissionChecker
    ): PermissionChecker

    @Binds
    @Singleton
    abstract fun bindBluetoothAdapterProvider(
        impl: AndroidBluetoothAdapterProvider
    ): BluetoothAdapterProvider
}
