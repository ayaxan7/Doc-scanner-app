package com.kagzio.doc.data.local

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.Executor
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.kagzio.doc.domain.model.DocumentType

/**
 * Builds a real v1 database with raw SQL, then opens it with Room v2 so the
 * migration is the only thing that can make it readable.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {

    private val directExecutor = Executor { it.run() }

    private lateinit var database: ScanDatabase

    @Before
    fun setUp() {
        createVersion1Database()
        database = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ScanDatabase::class.java,
            DATABASE_NAME,
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15)
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        ApplicationProvider.getApplicationContext<android.content.Context>()
            .deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun `existing rows survive the migration`() = runTest {
        val entities = database.documentDao().getAllDocuments()

        assertEquals(2, entities.size)
        assertEquals(listOf("Newer", "Older"), entities.map { it.title })
    }

    @Test
    fun `page paths still round trip through the converter`() = runTest {
        val entity = database.documentDao().getAllDocuments().first { it.title == "Older" }

        assertEquals(listOf("/p/1.jpg", "/p/2.jpg"), entity.pagePaths)
        assertEquals(2, entity.pageCount)
        assertEquals(1_000L, entity.createdAt)
    }

    @Test
    fun `new columns start out null`() = runTest {
        val entity = database.documentDao().getAllDocuments().first { it.title == "Older" }

        assertNull(entity.summary)
        assertNull(entity.keyPoints)
        assertNull(entity.hashtags)
        assertNull(entity.pdfPath)
        assertEquals(DocumentType.SCANNED.storedValue, entity.documentType)
        assertNull(entity.sourcePath)
    }

    @Test
    fun `v14 to v15 migration backfills updatedAt and creates drive tables`() = runTest {
        val entity = database.documentDao().getAllDocuments().first { it.title == "Older" }
        assertEquals(1_000L, entity.updatedAt)
        assertNull(entity.driveFileId)
        assertEquals(1, entity.driveMetadataVersion)
        assertNull(database.driveAccountDao().getAccount("u1"))
        assertEquals(0, database.drivePendingOpDao().getPending("u1", "g1").size)
    }

    @Test
    fun `a v3 database migrates to v4 adding document_type and source_path`() = runTest {
        // setUp opened a v1 database migrated to v4; close and reset it so this test owns the file.
        database.close()
        val context: android.content.Context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(DATABASE_NAME)
        createVersion3Database()
        database = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ScanDatabase::class.java,
            DATABASE_NAME,
        )
            .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15)
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()

        val entities = database.documentDao().getAllDocuments()
        assertEquals(1, entities.size)
        val entity = entities.first()
        assertEquals("Legacy Scan", entity.title)
        assertEquals(DocumentType.SCANNED.storedValue, entity.documentType)
        assertNull(entity.sourcePath)

        // The migrated database accepts writes to the new columns.
        database.documentDao().updateDocument(
            documentId = entity.id,
            title = "Legacy Scan",
            pageCount = entity.pageCount,
            pagePaths = entity.pagePaths,
            documentType = DocumentType.CSV.storedValue,
            sourcePath = "/data/user/0/com.chirag.scanapp/files/import.csv",
        )
        val updated = database.documentDao().getById(entity.id)!!
        assertEquals(DocumentType.CSV, DocumentType.fromStoredValue(updated.documentType))
        assertEquals("/data/user/0/com.chirag.scanapp/files/import.csv", updated.sourcePath)
    }

    @Test
    fun `the migrated database accepts analysis writes`() = runTest {
        val id = database.documentDao().getAllDocuments().first { it.title == "Older" }.id

        database.documentDao().updateAnalysis(
            documentId = id,
            title = "October Invoice",
            summary = "An invoice.",
            keyPoints = listOf("Total 120"),
            hashtags = listOf("invoice"),
        )

        val entity = database.documentDao().getById(id)!!
        assertEquals("October Invoice", entity.title)
        assertEquals("An invoice.", entity.summary)
        assertEquals(listOf("Total 120"), entity.keyPoints)
        assertEquals(listOf("invoice"), entity.hashtags)
    }

    /** Creates a v3 `documents` table (with pdf_path and analysis columns) and inserts one row. */
    private fun createVersion3Database() {
        val callback = object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `documents` (
                      `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      `title` TEXT NOT NULL,
                      `createdAt` INTEGER NOT NULL,
                      `pageCount` INTEGER NOT NULL,
                      `pagePaths` TEXT NOT NULL,
                      `pdf_path` TEXT,
                      `summary` TEXT,
                      `keyPoints` TEXT,
                      `hashtags` TEXT
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "INSERT INTO `documents` (`title`,`createdAt`,`pageCount`,`pagePaths`,`pdf_path`,`summary`,`keyPoints`,`hashtags`) VALUES ('Legacy Scan', 1_000, 1, '/p/1.jpg', NULL, NULL, NULL, NULL)",
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(
            ApplicationProvider.getApplicationContext(),
        )
            .name(DATABASE_NAME)
            .callback(callback)
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        helper.writableDatabase.close()
        helper.close()
    }

    private fun createVersion1Database() {
        val separator = Char(1).toString()
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `documents` (
                      `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      `title` TEXT NOT NULL,
                      `createdAt` INTEGER NOT NULL,
                      `pageCount` INTEGER NOT NULL,
                      `pagePaths` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                insert(db, "Older", 1_000L, 2, listOf("/p/1.jpg", "/p/2.jpg"), separator)
                insert(db, "Newer", 2_000L, 1, listOf("only"), separator)
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(
            ApplicationProvider.getApplicationContext(),
        )
            .name(DATABASE_NAME)
            .callback(callback)
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        helper.writableDatabase.close()
        helper.close()
    }

    private fun insert(
        db: SupportSQLiteDatabase,
        title: String,
        createdAt: Long,
        pageCount: Int,
        pagePaths: List<String>,
        separator: String,
    ) {
        db.execSQL(
            "INSERT INTO `documents` (`title`,`createdAt`,`pageCount`,`pagePaths`) VALUES (?,?,?,?)",
            arrayOf<Any>(title, createdAt, pageCount, pagePaths.joinToString(separator)),
        )
    }

    private companion object {
        const val DATABASE_NAME = "migration_test.db"
    }
}
