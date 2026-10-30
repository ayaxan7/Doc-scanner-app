package com.chirag.scanapp.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds the AI analysis columns. Title is rewritten in place when it changes. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN summary TEXT")
        db.execSQL("ALTER TABLE documents ADD COLUMN keyPoints TEXT")
        db.execSQL("ALTER TABLE documents ADD COLUMN hashtags TEXT")
    }
}
