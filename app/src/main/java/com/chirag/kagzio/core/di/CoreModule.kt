package com.chirag.kagzio.core.di

import com.chirag.kagzio.core.dispatchers.AppDispatchers
import com.chirag.kagzio.core.dispatchers.DefaultAppDispatchers
import com.chirag.kagzio.core.time.Clock
import com.chirag.kagzio.core.time.SystemClock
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
