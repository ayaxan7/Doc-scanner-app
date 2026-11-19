package com.kagzio.doc.core.di

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.dispatchers.DefaultAppDispatchers
import com.kagzio.doc.core.time.Clock
import com.kagzio.doc.core.time.SystemClock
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
