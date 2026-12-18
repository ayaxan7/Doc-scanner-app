package com.kagzio.doc.data.di

import android.content.Context
import androidx.room.Room
import com.kagzio.doc.data.local.DocumentDao
import com.kagzio.doc.data.local.DriveAccountDao
import com.kagzio.doc.data.local.DriveAssetMappingDao
import com.kagzio.doc.data.local.DrivePendingOpDao
import com.kagzio.doc.data.local.FolderDao
import com.kagzio.doc.data.local.MIGRATION_1_2
import com.kagzio.doc.data.local.MIGRATION_2_3
import com.kagzio.doc.data.local.MIGRATION_3_4
import com.kagzio.doc.data.local.MIGRATION_4_5
import com.kagzio.doc.data.local.MIGRATION_5_6
import com.kagzio.doc.data.local.MIGRATION_6_7
import com.kagzio.doc.data.local.MIGRATION_7_8
import com.kagzio.doc.data.local.MIGRATION_8_9
import com.kagzio.doc.data.local.MIGRATION_9_10
import com.kagzio.doc.data.local.MIGRATION_10_11
import com.kagzio.doc.data.local.MIGRATION_11_12
import com.kagzio.doc.data.local.MIGRATION_12_13
import com.kagzio.doc.data.local.MIGRATION_13_14
import com.kagzio.doc.data.local.MIGRATION_14_15
import com.kagzio.doc.data.local.RecentSearchDao
import com.kagzio.doc.data.local.ScanDatabase
import com.kagzio.doc.data.local.TrashDao
import com.kagzio.doc.data.local.SyncTombstoneDao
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
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13,
                MIGRATION_13_14,
                MIGRATION_14_15,
            )
            .build()

    @Provides
    fun provideDocumentDao(database: ScanDatabase): DocumentDao = database.documentDao()

    @Provides
    fun provideFolderDao(database: ScanDatabase): FolderDao = database.folderDao()

    @Provides
    fun provideRecentSearchDao(database: ScanDatabase): RecentSearchDao = database.recentSearchDao()

    @Provides
    fun provideTrashDao(database: ScanDatabase): TrashDao = database.trashDao()

    @Provides
    fun provideSyncTombstoneDao(database: ScanDatabase): SyncTombstoneDao = database.syncTombstoneDao()

    @Provides
    fun provideDriveAccountDao(database: ScanDatabase): DriveAccountDao = database.driveAccountDao()

    @Provides
    fun provideDriveAssetMappingDao(database: ScanDatabase): DriveAssetMappingDao = database.driveAssetMappingDao()

    @Provides
    fun provideDrivePendingOpDao(database: ScanDatabase): DrivePendingOpDao = database.drivePendingOpDao()

    private const val DATABASE_NAME = "scan_app.db"
}
