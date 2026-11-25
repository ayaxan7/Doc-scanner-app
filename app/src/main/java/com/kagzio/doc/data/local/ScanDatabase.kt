package com.kagzio.doc.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [DocumentEntity::class, FolderEntity::class, RecentSearchEntity::class],
    version = 7,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ScanDatabase : RoomDatabase() {

    abstract fun documentDao(): DocumentDao

    abstract fun folderDao(): FolderDao

    abstract fun recentSearchDao(): RecentSearchDao
}
