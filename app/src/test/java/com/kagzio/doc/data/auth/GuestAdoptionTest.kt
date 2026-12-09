package com.kagzio.doc.data.auth

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.data.local.ScanDatabase
import com.kagzio.doc.data.local.SettingsPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class GuestAdoptionTest {
    @Test
    fun successfulLoginClaimsOnlyGuestDataAndKeepsFolderLinks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ScanDatabase::class.java).allowMainThreadQueries().build()
        val server = MockWebServer()
        server.start()
        try {
            val userStore = AuthUserStore(context).also { it.clear() }
            val settings = SettingsPreferences(context).also { it.setCloudSyncEnabled(false) }
            val api = Retrofit.Builder().baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create()).build().create(AuthApi::class.java)
            val repository = AuthRepository(api, Gson(), userStore, PersistentCookieJar(context), db, settings, context)
            db.folderDao().insert(FolderEntity(id = "guest-folder", label = "Guest"))
            val guestId = db.documentDao().insert(DocumentEntity(title = "Guest scan", createdAt = 1, pageCount = 1, pagePaths = listOf("scan.jpg"), folderId = "guest-folder"))
            val otherId = db.documentDao().insert(DocumentEntity(title = "Private", createdAt = 1, pageCount = 1, pagePaths = emptyList(), ownerUserId = "other-account"))
            server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"OTP_INVALID"}}"""))
            assertTrue(repository.verifyOtp("9999999999", "Test", "000000", true).isFailure)
            assertEquals("", db.documentDao().getById(guestId)?.ownerUserId)
            assertNull(userStore.user.value)

            server.enqueue(MockResponse().setBody("""{"user":{"id":"account-a","name":"Test","phone":"+919999999999"}}"""))
            assertTrue(repository.verifyOtp("9999999999", "Test", "123456", true).isSuccess)
            assertEquals("account-a", db.documentDao().getById(guestId)?.ownerUserId)
            assertEquals("guest-folder", db.documentDao().getById(guestId)?.folderId)
            assertEquals("account-a", db.folderDao().getFolder("guest-folder")?.ownerUserId)
            assertEquals("other-account", db.documentDao().getById(otherId)?.ownerUserId)

            userStore.clear()
            server.enqueue(MockResponse().setBody("""{"user":{"id":"account-b","name":"Next","phone":"+918888888888"}}"""))
            assertTrue(repository.verifyOtp("8888888888", "Next", "123456", true).isSuccess)
            assertEquals("account-a", db.documentDao().getById(guestId)?.ownerUserId)
        } finally {
            db.close()
            server.shutdown()
        }
    }

    @Test
    fun guestIdentityIsStableAndNotAccountSpecific() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = GuestDeviceIdentity(context).id
        AuthUserStore(context).clear()
        assertEquals(first, GuestDeviceIdentity(context).id)
        assertTrue(first.matches(Regex("[a-f0-9]{64}")))
    }
}
