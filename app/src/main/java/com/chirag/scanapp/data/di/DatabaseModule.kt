package com.chirag.scanapp.data.di

import android.content.Context
import androidx.room.Room
import com.chirag.scanapp.data.local.DocumentDao
import com.chirag.scanapp.data.local.FolderDao
import com.chirag.scanapp.data.local.MIGRATION_1_2
import com.chirag.scanapp.data.local.MIGRATION_2_3
import com.chirag.scanapp.data.local.MIGRATION_3_4
import com.chirag.scanapp.data.local.MIGRATION_4_5
import com.chirag.scanapp.data.local.MIGRATION_5_6
import com.chirag.scanapp.data.local.ScanDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ScanDatabase =
        Room.databaseBuilder(context, ScanDatabase::class.java, DATABASE_NAME)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
            .build()

    @Provides
    fun provideDocumentDao(database: ScanDatabase): DocumentDao = database.documentDao()

    @Provides
    fun provideFolderDao(database: ScanDatabase): FolderDao = database.folderDao()

    private const val DATABASE_NAME = "scan_app.db"
}
