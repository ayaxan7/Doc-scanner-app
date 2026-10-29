package com.chirag.scanapp.core.di

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.dispatchers.DefaultAppDispatchers
import com.chirag.scanapp.core.time.Clock
import com.chirag.scanapp.core.time.SystemClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CoreModule {

    @Provides
    @Singleton
    fun provideAppDispatchers(): AppDispatchers = DefaultAppDispatchers()

    @Provides
    @Singleton
    fun provideClock(): Clock = SystemClock()
}
