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

/** Adds the stored PDF path column for app-storage PDF renditions. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN pdf_path TEXT")
    }
}

/** Adds document_type and source_path columns so non-image documents (CSV) can be stored. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN document_type INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE documents ADD COLUMN source_path TEXT")
    }
}
