package com.example.bltscanner.di

import com.example.bltscanner.data.repository.AndroidBleConnectionRepositoryImpl
import com.example.bltscanner.data.repository.AndroidBleScannerRepositoryImpl
import com.example.bltscanner.data.repository.AndroidBleStateRepositoryImpl
import com.example.bltscanner.domain.repository.BleConnectionRepository
import com.example.bltscanner.domain.repository.BleScannerRepository
import com.example.bltscanner.domain.repository.BleStateRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindBleConnectionRepository(
        impl: AndroidBleConnectionRepositoryImpl
    ): BleConnectionRepository

    @Binds
    @Singleton
    abstract fun bindBleScannerRepository(
        impl: AndroidBleScannerRepositoryImpl
    ): BleScannerRepository

    @Binds
    @Singleton
    abstract fun bindBleStateRepository(
        impl: AndroidBleStateRepositoryImpl
    ): BleStateRepository
}
