package com.kagzio.doc.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID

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

/** Adds thumbnail_path column for CSV/XLSX preview images. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN thumbnail_path TEXT")
    }
}

/** Adds the folders table and the folder_id column on documents for content-based categorization. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `folders` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `label` TEXT NOT NULL,
                `description` TEXT NOT NULL DEFAULT '',
                `color` INTEGER NOT NULL DEFAULT 0,
                `is_seed` INTEGER NOT NULL DEFAULT 1,
                `created_at` INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("ALTER TABLE documents ADD COLUMN folder_id TEXT")
    }
}

/** Adds the recent_searches table to track documents opened via search. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `recent_searches` (
                `document_id` INTEGER NOT NULL PRIMARY KEY,
                `title` TEXT NOT NULL,
                `opened_at` INTEGER NOT NULL
            )
        """.trimIndent())
    }
}

/** Adds last_updated_at column to folders so deletions and mutations update the folder timestamp. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE folders ADD COLUMN last_updated_at INTEGER NOT NULL DEFAULT 0")
    }
}

/** Adds the trash_documents table for soft-deleted documents with 30-day retention. */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `trash_documents` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `original_document_id` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `deleted_at` INTEGER NOT NULL,
                `pageCount` INTEGER NOT NULL,
                `pagePaths` TEXT NOT NULL,
                `pdf_path` TEXT,
                `summary` TEXT,
                `keyPoints` TEXT,
                `hashtags` TEXT,
                `document_type` INTEGER NOT NULL DEFAULT 0,
                `source_path` TEXT,
                `thumbnail_path` TEXT,
                `folder_id` TEXT
            )
        """.trimIndent())
    }
}

/** Adds the is_favourite column so documents can be marked as favourites. */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN is_favourite INTEGER NOT NULL DEFAULT 0")
    }
}

/** Stable cloud identities and last acknowledged revisions for conflict-safe sync. */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN sync_id TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE documents ADD COLUMN sync_revision INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE documents ADD COLUMN sync_fingerprint TEXT")
        db.execSQL("ALTER TABLE folders ADD COLUMN sync_id TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE folders ADD COLUMN sync_revision INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE folders ADD COLUMN sync_fingerprint TEXT")
        db.query("SELECT id FROM documents").use { cursor ->
            while (cursor.moveToNext()) db.execSQL("UPDATE documents SET sync_id=? WHERE id=?", arrayOf<Any?>(UUID.randomUUID().toString(), cursor.getLong(0)))
        }
        db.query("SELECT id FROM folders").use { cursor ->
            while (cursor.moveToNext()) db.execSQL("UPDATE folders SET sync_id=? WHERE id=?", arrayOf<Any?>(UUID.randomUUID().toString(), cursor.getString(0)))
        }
    }
}

val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS sync_tombstones (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, kind TEXT NOT NULL, syncId TEXT NOT NULL)")
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN original_file_name TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN owner_user_id TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE folders ADD COLUMN owner_user_id TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE trash_documents ADD COLUMN owner_user_id TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE sync_tombstones ADD COLUMN ownerUserId TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE documents SET updated_at = createdAt WHERE updated_at = 0")
        db.execSQL("ALTER TABLE documents ADD COLUMN drive_file_id TEXT")
        db.execSQL("ALTER TABLE documents ADD COLUMN drive_metadata_version INTEGER NOT NULL DEFAULT 1")

        db.execSQL("ALTER TABLE folders ADD COLUMN drive_file_id TEXT")
        db.execSQL("ALTER TABLE folders ADD COLUMN drive_metadata_version INTEGER NOT NULL DEFAULT 1")

        db.execSQL("ALTER TABLE trash_documents ADD COLUMN sync_id TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE trash_documents ADD COLUMN drive_file_id TEXT")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS drive_accounts (
                kagzio_user_id TEXT NOT NULL PRIMARY KEY,
                google_account_id TEXT NOT NULL,
                email TEXT NOT NULL,
                display_name TEXT NOT NULL,
                photo_url TEXT,
                root_folder_id TEXT,
                linked_at INTEGER NOT NULL,
                last_sync_at INTEGER NOT NULL,
                sync_error TEXT
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS drive_asset_mappings (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                owner_user_id TEXT NOT NULL,
                google_account_id TEXT NOT NULL,
                entity_kind TEXT NOT NULL,
                local_key TEXT NOT NULL,
                drive_file_id TEXT NOT NULL,
                sha256 TEXT,
                metadata_version INTEGER NOT NULL DEFAULT 1,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_drive_asset_mappings_owner_user_id_google_account_id_entity_kind_local_key ON drive_asset_mappings (owner_user_id, google_account_id, entity_kind, local_key)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS drive_pending_ops (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                owner_user_id TEXT NOT NULL,
                google_account_id TEXT NOT NULL,
                op_type TEXT NOT NULL,
                entity_kind TEXT NOT NULL,
                local_key TEXT NOT NULL,
                drive_file_id TEXT,
                payload_json TEXT,
                retry_count INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }
}
