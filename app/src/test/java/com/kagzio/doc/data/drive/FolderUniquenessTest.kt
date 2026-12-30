package com.kagzio.doc.data.drive

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.data.local.ScanDatabase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FolderUniquenessTest {
    @Test
    fun `app rejects duplicate names through insert and sync upsert without changing existing folder`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ScanDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val dao = db.folderDao()
            val original = FolderEntity(id = "original", label = "Tax Documents", ownerUserId = "user")
            dao.insert(original)
            val duplicate = original.copy(id = "duplicate", label = "  TAX   documents  ")
            assertTrue(runCatching { dao.insert(duplicate) }.exceptionOrNull() is IllegalArgumentException)
            assertTrue(runCatching { dao.upsert(duplicate) }.exceptionOrNull() is IllegalArgumentException)
            assertEquals(listOf(original), dao.getAllFolders())
            dao.insert(duplicate.copy(ownerUserId = "another-user"))
            assertEquals(2, dao.getAllFolders().size)
            dao.upsert(original.copy(description = "Updated description"))
            assertEquals("Updated description", dao.getFolder("original")?.description)
        } finally { db.close() }
    }

    @Test
    fun `returns folders from most recently updated to oldest`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ScanDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val dao = db.folderDao()
            dao.insert(FolderEntity("old", "Zebra", ownerUserId = "user", createdAt = 100L, lastUpdatedAt = 100L))
            dao.insert(FolderEntity("new", "Alpha", ownerUserId = "user", createdAt = 200L, lastUpdatedAt = 300L))

            assertEquals(listOf("new", "old"), dao.getAllFolders().map { it.id })
        } finally { db.close() }
    }

    @Test
    fun `Drive reuses existing same name folder without a create request`() {
        val server = MockWebServer()
        server.start()
        try {
            val client = GoogleDriveRestClient(Gson()).apply {
                apiBaseUrl = server.url("/drive/v3").toString().trimEnd('/')
            }
            server.enqueue(MockResponse().setBody("""{"files":[{"id":"existing","name":"Tax Documents","mimeType":"application/vnd.google-apps.folder","trashed":false}]}"""))
            val folder = client.createFolder("token", " TAX   documents ", "root-folder")
            assertEquals("existing", folder.id)
            assertEquals(1, server.requestCount)
            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertTrue(request.requestUrl!!.queryParameter("q")!!.contains("'root-folder' in parents"))
        } finally { server.shutdown() }
    }
}
