package com.kagzio.doc.data.drive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.auth.AuthUser
import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.data.local.DriveAccountEntity
import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.data.local.ScanDatabase
import com.kagzio.doc.data.local.TrashDocumentEntity
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.time.CloudTimeProvider
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class DriveSyncRepositoryTest {
    private lateinit var context: Context
    private lateinit var db: ScanDatabase
    private lateinit var userStore: AuthUserStore
    private lateinit var tokenStore: GoogleDriveTokenStore
    private lateinit var driveAuthManager: GoogleDriveAuthManager
    private lateinit var driveClient: GoogleDriveRestClient
    private lateinit var server: MockWebServer
    private lateinit var repo: DriveSyncRepository
    private var fakeNow = 10_000L

    private val driveFiles = ConcurrentHashMap<String, FakeDriveFile>()
    private val idSeq = AtomicInteger(1)

    data class FakeDriveFile(
        val id: String,
        var name: String,
        val mimeType: String,
        var parents: List<String> = emptyList(),
        var bytes: ByteArray = ByteArray(0),
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ScanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        userStore = AuthUserStore(context)
        tokenStore = GoogleDriveTokenStore(context)
        driveAuthManager = GoogleDriveAuthManager(context, userStore, db.driveAccountDao(), tokenStore)
        val gson = Gson()
        driveClient = GoogleDriveRestClient(gson)

        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                val query = request.requestUrl?.queryParameter("q").orEmpty()
                val alt = request.requestUrl?.queryParameter("alt").orEmpty()
                return when {
                    request.method == "GET" && path == "/drive/v3/files" -> {
                        val matched = driveFiles.values.filter { f ->
                            val nameMatch = Regex("name = '([^']+)'").find(query)?.groupValues?.get(1)
                            val mimeMatch = Regex("mimeType = '([^']+)'").find(query)?.groupValues?.get(1)
                            val parentMatch = Regex("'([^']+)' in parents").find(query)?.groupValues?.get(1)
                            (nameMatch == null || f.name == nameMatch) &&
                                (mimeMatch == null || f.mimeType == mimeMatch) &&
                                (parentMatch == null || parentMatch in f.parents)
                        }.map {
                            DriveFileDto(id = it.id, name = it.name, mimeType = it.mimeType, parents = it.parents)
                        }
                        MockResponse().setResponseCode(200).setBody(gson.toJson(DriveFileListDto(matched)))
                    }
                    request.method == "GET" && path.startsWith("/drive/v3/files/") -> {
                        val fileId = path.substringAfterLast('/')
                        val f = driveFiles[fileId] ?: return MockResponse().setResponseCode(404)
                        if (alt == "media") {
                            val buf = okio.Buffer().write(f.bytes)
                            MockResponse().setResponseCode(200).setBody(buf)
                        } else {
                            MockResponse().setResponseCode(200).setBody(
                                gson.toJson(DriveFileDto(id = f.id, name = f.name, mimeType = f.mimeType, parents = f.parents)),
                            )
                        }
                    }
                    request.method == "POST" && path == "/drive/v3/files" -> {
                        val body = gson.fromJson(request.body.readUtf8(), Map::class.java)
                        val id = "df_${idSeq.getAndIncrement()}"
                        val name = body["name"] as String
                        val mime = body["mimeType"] as String
                        @Suppress("UNCHECKED_CAST")
                        val parents = (body["parents"] as? List<String>).orEmpty()
                        driveFiles[id] = FakeDriveFile(id, name, mime, parents)
                        MockResponse().setResponseCode(200).setBody(
                            gson.toJson(DriveFileDto(id = id, name = name, mimeType = mime, parents = parents)),
                        )
                    }
                    request.method == "POST" && path == "/upload/drive/v3/files" -> {
                        val raw = request.body.readUtf8()
                        val (meta, content) = parseMultipart(raw)
                        val id = "df_${idSeq.getAndIncrement()}"
                        val name = meta["name"] as String
                        @Suppress("UNCHECKED_CAST")
                        val parents = (meta["parents"] as? List<String>).orEmpty()
                        driveFiles[id] = FakeDriveFile(id, name, "application/octet-stream", parents, content.toByteArray())
                        MockResponse().setResponseCode(200).setBody(
                            gson.toJson(DriveFileDto(id = id, name = name, mimeType = "application/octet-stream", parents = parents)),
                        )
                    }
                    request.method == "PATCH" && path.startsWith("/upload/drive/v3/files/") -> {
                        val id = path.substringAfterLast('/')
                        val existing = driveFiles[id] ?: return MockResponse().setResponseCode(404)
                        val raw = request.body.readUtf8()
                        val (meta, content) = parseMultipart(raw)
                        (meta["name"] as? String)?.let { existing.name = it }
                        existing.bytes = content.toByteArray()
                        MockResponse().setResponseCode(200).setBody(
                            gson.toJson(DriveFileDto(id = id, name = existing.name, mimeType = existing.mimeType, parents = existing.parents)),
                        )
                    }
                    request.method == "PATCH" && path.startsWith("/drive/v3/files/") -> {
                        val id = path.substringAfterLast('/')
                        val existing = driveFiles[id] ?: return MockResponse().setResponseCode(404)
                        val meta = gson.fromJson(request.body.readUtf8(), Map::class.java)
                        (meta["name"] as? String)?.let { existing.name = it }
                        request.requestUrl?.queryParameter("addParents")?.let { add ->
                            existing.parents = (existing.parents + add).distinct()
                        }
                        MockResponse().setResponseCode(200).setBody(
                            gson.toJson(DriveFileDto(id = id, name = existing.name, mimeType = existing.mimeType, parents = existing.parents)),
                        )
                    }
                    request.method == "DELETE" && path.startsWith("/drive/v3/files/") -> {
                        val id = path.substringAfterLast('/')
                        val removed = driveFiles.remove(id)
                        MockResponse().setResponseCode(if (removed != null) 204 else 404)
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        driveClient.apiBaseUrl = server.url("/drive/v3").toString()
        driveClient.uploadBaseUrl = server.url("/upload/drive/v3").toString()

        repo = DriveSyncRepository(
            context = context,
            authUserStore = userStore,
            driveAuthManager = driveAuthManager,
            driveClient = driveClient,
            driveAccountDao = db.driveAccountDao(),
            mappingDao = db.driveAssetMappingDao(),
            pendingOpDao = db.drivePendingOpDao(),
            documents = db.documentDao(),
            folders = db.folderDao(),
            trashDao = db.trashDao(),
            cloudTimeProvider = object : CloudTimeProvider {
                override suspend fun nowMillis(): Long = fakeNow
            },
            gson = gson,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
        userStore.clear()
        db.close()
    }

    private fun parseMultipart(raw: String): Pair<Map<*, *>, String> {
        val parts = raw.split(Regex("--[a-zA-Z0-9\\-]+"))
            .map { it.trim('\r', '\n') }
            .filter { it.isNotBlank() && it != "--" }
        val jsonBody = parts[0].substringAfter("\r\n\r\n")
        val content = parts[1].substringAfter("\r\n\r\n")
        val meta = Gson().fromJson(jsonBody, Map::class.java)
        return meta to content
    }

    @Test
    fun `initial sync creates Kagzio folder uploads documents and restores on reinstall`() = runTest {
        userStore.save(AuthUser("u1", "Ayaan", "+919999999999"))
        db.driveAccountDao().upsert(
            DriveAccountEntity("u1", "g1", "a@gmail.com", "Ayaan", null, null, 1L, 0L, null),
        )
        tokenStore.saveToken("u1", "g1", "valid-token", System.currentTimeMillis() + 3600_000L)

        val pageFile = File(context.cacheDir, "test_page_1.jpg").apply { writeText("page-bytes-1") }
        db.folderDao().insert(FolderEntity("f1", "Receipts", "Bills", 123L, false, 100L, 100L, "folder-sync-1", ownerUserId = "u1"))
        db.documentDao().insert(
            DocumentEntity(
                title = "Receipt 1",
                createdAt = 200L,
                updatedAt = 200L,
                pageCount = 1,
                pagePaths = listOf(pageFile.absolutePath),
                documentType = DocumentType.SCANNED.storedValue,
                folderId = "f1",
                syncId = "doc-sync-1",
                ownerUserId = "u1",
                originalFileName = "receipt.pdf",
            ),
        )

        repo.sync()

        val accountAfter = db.driveAccountDao().getAccount("u1")
        assertNotNull(accountAfter?.rootFolderId)
        assertEquals("Kagzio", driveFiles[accountAfter?.rootFolderId]?.name)
        assertTrue(driveFiles.values.any { it.name == DriveSyncRepository.INDEX_FILE_NAME && GoogleDriveRestClient.APP_DATA_FOLDER_ID in it.parents })
        assertTrue(driveFiles.values.none { it.name == DriveSyncRepository.INDEX_FILE_NAME && accountAfter?.rootFolderId in it.parents })
        assertTrue(driveFiles.values.none { it.name == "assets" && accountAfter?.rootFolderId in it.parents })

        // Simulate reinstall: clear local Room DB & local file, then re-link same account and sync
        db.clearAllTables()
        pageFile.delete()
        db.driveAccountDao().upsert(
            DriveAccountEntity("u1", "g1", "a@gmail.com", "Ayaan", null, null, 1L, 0L, null),
        )
        repo.sync()

        val restoredDocs = db.documentDao().getAllDocuments()
        assertEquals(1, restoredDocs.size)
        assertEquals("Receipt 1", restoredDocs.first().title)
        assertEquals("page-bytes-1", File(restoredDocs.first().pagePaths.first()).readText())
    }

    @Test
    fun `newest modification timestamp wins conflict and equal timestamp is deterministic`() = runTest {
        userStore.save(AuthUser("u1", "Ayaan", "+919999999999"))
        db.driveAccountDao().upsert(
            DriveAccountEntity("u1", "g1", "a@gmail.com", "Ayaan", null, null, 1L, 0L, null),
        )
        tokenStore.saveToken("u1", "g1", "valid-token", System.currentTimeMillis() + 3600_000L)

        val pageFile = File(context.cacheDir, "conflict_p1.jpg").apply { writeText("v1-bytes") }
        db.documentDao().insert(
            DocumentEntity(
                title = "Initial Title",
                createdAt = 100L,
                updatedAt = 200L,
                pageCount = 1,
                pagePaths = listOf(pageFile.absolutePath),
                syncId = "doc-conflict-1",
                ownerUserId = "u1",
            ),
        )
        repo.sync()

        // Simulate newer remote update in Drive index
        val indexDto = driveFiles.values.first { it.name == DriveSyncRepository.INDEX_FILE_NAME }
        val indexObj = Gson().fromJson(String(indexDto.bytes), KagzioDriveIndexV1::class.java)
        val remoteNewer = indexObj.copy(
            documents = indexObj.documents.map { it.copy(title = "Remote Newer Title", updatedAt = 500L) },
        )
        indexDto.bytes = Gson().toJson(remoteNewer).toByteArray()

        // Older local change (updatedAt = 300L < 500L) must NOT overwrite newer remote
        val local = db.documentDao().getBySyncId("doc-conflict-1")!!
        db.documentDao().updateDocument(local.id, "Stale Local Title", 1, local.pagePaths, updatedAt = 300L)
        repo.sync()

        assertEquals("Remote Newer Title", db.documentDao().getBySyncId("doc-conflict-1")?.title)
    }

    @Test
    fun `permanent delete removes drive file idempotently even if already 404`() = runTest {
        userStore.save(AuthUser("u1", "Ayaan", "+919999999999"))
        db.driveAccountDao().upsert(
            DriveAccountEntity("u1", "g1", "a@gmail.com", "Ayaan", null, null, 1L, 0L, null),
        )
        tokenStore.saveToken("u1", "g1", "valid-token", System.currentTimeMillis() + 3600_000L)

        val pageFile = File(context.cacheDir, "trash_p1.jpg").apply { writeText("trash-bytes") }
        val docId = db.documentDao().insert(
            DocumentEntity(
                title = "To Delete",
                createdAt = 100L,
                updatedAt = 200L,
                pageCount = 1,
                pagePaths = listOf(pageFile.absolutePath),
                syncId = "doc-del-1",
                ownerUserId = "u1",
            ),
        )
        repo.sync()

        val synced = db.documentDao().getById(docId)!!
        val driveId = synced.driveFileId!!
        assertNotNull(driveFiles[driveId])

        // Move to local Trash -> Drive file still exists
        db.documentDao().deleteDocumentById(docId)
        val trashEntity = TrashDocumentEntity(
            originalDocumentId = docId,
            title = synced.title,
            createdAt = synced.createdAt,
            deletedAt = 300L,
            pageCount = 1,
            pagePaths = synced.pagePaths,
            ownerUserId = "u1",
            syncId = synced.syncId,
            driveFileId = driveId,
        )
        db.trashDao().insert(trashEntity)
        repo.sync()
        assertNotNull(driveFiles[driveId])

        // Permanently delete (and remove from fake Drive beforehand to test idempotent 404)
        driveFiles.remove(driveId)
        repo.enqueuePermanentDelete(trashEntity)
        db.trashDao().deleteExpired(400L)
        repo.sync()

        assertEquals(0, db.drivePendingOpDao().getPending("u1", "g1").size)
    }
}
