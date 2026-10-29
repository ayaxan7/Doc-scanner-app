package com.chirag.scanapp.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import java.util.concurrent.Executor
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DocumentDaoTest {

    private val directExecutor = Executor { it.run() }

    private lateinit var database: ScanDatabase
    private lateinit var dao: DocumentDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ScanDatabase::class.java,
        )
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()
        dao = database.documentDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun entity(
        title: String,
        createdAt: Long,
        pageCount: Int = 1,
        pagePaths: List<String> = listOf("/pages/1.jpg"),
    ) = DocumentEntity(
        title = title,
        createdAt = createdAt,
        pageCount = pageCount,
        pagePaths = pagePaths,
    )

    @Test
    fun insertAssignsAGeneratedId() = runTest {
        val id = dao.insert(entity("Invoice", 1_000L))

        assertTrue(id > 0)
        assertEquals("Invoice", dao.getAllDocuments().single().title)
        assertEquals(id, dao.getAllDocuments().single().id)
    }

    @Test
    fun getAllReturnsNewestFirst() = runTest {
        dao.insert(entity("Old", 1_000L))
        dao.insert(entity("New", 3_000L))
        dao.insert(entity("Middle", 2_000L))

        assertEquals(
            listOf("New", "Middle", "Old"),
            dao.getAllDocuments().map { it.title },
        )
    }

    @Test
    fun searchMatchesAPartialTitleIgnoringCase() = runTest {
        dao.insert(entity("October Invoice", 1_000L))
        dao.insert(entity("november receipt", 2_000L))
        dao.insert(entity("Shopping list", 3_000L))

        val results = dao.searchDocuments("INVOICE")

        assertEquals(listOf("October Invoice"), results.map { it.title })
    }

    @Test
    fun searchWithNoMatchReturnsNothing() = runTest {
        dao.insert(entity("Invoice", 1_000L))

        assertEquals(emptyList<DocumentEntity>(), dao.searchDocuments("passport"))
    }

    @Test
    fun searchOnAnEmptyTableReturnsNothing() = runTest {
        assertEquals(emptyList<DocumentEntity>(), dao.searchDocuments("anything"))
    }

    @Test
    fun pagePathsRoundTripThroughTheTypeConverter() = runTest {
        val paths = listOf("/pages/a.jpg", "/pages/b.jpg", "/pages/c.jpg")
        dao.insert(entity("Bundle", 1_000L, pageCount = 3, pagePaths = paths))

        assertEquals(paths, dao.getAllDocuments().single().pagePaths)
        assertEquals(3, dao.getAllDocuments().single().pageCount)
    }

    @Test
    fun observeEmitsTheStoredRows() = runTest {
        dao.insert(entity("First", 1_000L))

        dao.observeDocuments().test {
            val first = awaitItem()
            assertEquals(listOf("First"), first.map { it.title })

            dao.insert(entity("Second", 2_000L))

            assertEquals(
                listOf("Second", "First"),
                awaitItem().map { it.title },
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun observeStartsEmptyOnAFreshDatabase() = runTest {
        dao.observeDocuments().test {
            assertEquals(emptyList<DocumentEntity>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
