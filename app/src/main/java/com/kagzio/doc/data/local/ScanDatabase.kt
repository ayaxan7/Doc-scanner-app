package com.kagzio.doc.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        DocumentEntity::class,
        FolderEntity::class,
        RecentSearchEntity::class,
        TrashDocumentEntity::class,
        SyncTombstoneEntity::class,
        DriveAccountEntity::class,
        DriveAssetMappingEntity::class,
        DrivePendingOpEntity::class,
    ],
    version = 15,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ScanDatabase : RoomDatabase() {

    abstract fun documentDao(): DocumentDao

    abstract fun folderDao(): FolderDao

    abstract fun recentSearchDao(): RecentSearchDao

    abstract fun trashDao(): TrashDao

    abstract fun syncTombstoneDao(): SyncTombstoneDao

    abstract fun driveAccountDao(): DriveAccountDao

    abstract fun driveAssetMappingDao(): DriveAssetMappingDao

    abstract fun drivePendingOpDao(): DrivePendingOpDao
}
