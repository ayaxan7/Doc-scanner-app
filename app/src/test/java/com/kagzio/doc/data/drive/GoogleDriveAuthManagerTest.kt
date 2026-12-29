package com.kagzio.doc.data.drive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kagzio.doc.data.auth.AuthApi
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.auth.AuthUser
import com.kagzio.doc.data.local.ScanDatabase
import com.kagzio.doc.data.worker.CloudSyncScheduler
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GoogleDriveAuthManagerTest {
    private lateinit var context: Context
    private lateinit var db: ScanDatabase
    private lateinit var userStore: AuthUserStore
    private lateinit var tokenStore: GoogleDriveTokenStore
    private lateinit var authManager: GoogleDriveAuthManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ScanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        userStore = AuthUserStore(context)
        tokenStore = GoogleDriveTokenStore(context)
        authManager = GoogleDriveAuthManager(
            context = context,
            authUserStore = userStore,
            driveAccountDao = db.driveAccountDao(),
            tokenStore = tokenStore,
        )
    }

    @After
    fun tearDown() {
        userStore.clear()
        db.close()
    }

    @Test
    fun `background authorization targets linked account and only Drive scopes`() {
        val request = authManager.backgroundAuthorizationRequest("linked@example.com")
        assertEquals("linked@example.com", request.account?.name)
        assertEquals("com.google", request.account?.type)
        assertEquals(
            setOf(GoogleDriveAuthManager.DRIVE_FILE_SCOPE, GoogleDriveAuthManager.DRIVE_APP_DATA_SCOPE),
            request.requestedScopes.map { it.scopeUri }.toSet(),
        )
    }

    @Test(expected = DriveLinkException::class)
    fun `partial consent cannot start sync`() {
        authManager.requireDriveScopes(listOf(GoogleDriveAuthManager.DRIVE_FILE_SCOPE))
    }

    @Test
    fun `both Drive permissions allow sync`() {
        authManager.requireDriveScopes(listOf(
            GoogleDriveAuthManager.DRIVE_FILE_SCOPE,
            GoogleDriveAuthManager.DRIVE_APP_DATA_SCOPE,
        ))
    }

    @Test
    fun `first google account links successfully and same account reuses connection`() = runTest {
        userStore.save(AuthUser("kagzio-1", "User One", "+911234567890"))

        val first = authManager.validateAndLinkAccount(
            kagzioUserId = "kagzio-1",
            googleAccountId = "google-sub-1",
            email = "one@gmail.com",
            displayName = "One",
            photoUrl = "https://lh3.googleusercontent.com/photo1",
        )
        assertEquals("google-sub-1", first.googleAccountId)
        assertEquals("one@gmail.com", first.email)

        val second = authManager.validateAndLinkAccount(
            kagzioUserId = "kagzio-1",
            googleAccountId = "google-sub-1",
            email = "one@gmail.com",
            displayName = "One Updated",
            photoUrl = "https://lh3.googleusercontent.com/photo2",
        )
        assertEquals("google-sub-1", second.googleAccountId)
        assertEquals("https://lh3.googleusercontent.com/photo2", second.photoUrl)
    }

    @Test
    fun `different google account is rejected when kagzio account already linked`() = runTest {
        userStore.save(AuthUser("kagzio-1", "User One", "+911234567890"))
        authManager.validateAndLinkAccount(
            kagzioUserId = "kagzio-1",
            googleAccountId = "google-sub-1",
            email = "one@gmail.com",
            displayName = "One",
            photoUrl = null,
        )

        var rejectedMessage: String? = null
        try {
            authManager.validateAndLinkAccount(
                kagzioUserId = "kagzio-1",
                googleAccountId = "google-sub-2",
                email = "two@gmail.com",
                displayName = "Two",
                photoUrl = null,
            )
        } catch (e: DriveLinkException) {
            rejectedMessage = e.message
        }

        assertTrue(rejectedMessage?.contains("already linked") == true)
        assertEquals("google-sub-1", db.driveAccountDao().getAccount("kagzio-1")?.googleAccountId)
    }

    @Test
    fun `drive accounts and tokens and work names are isolated per kagzio user`() = runTest {
        authManager.validateAndLinkAccount("kagzio-1", "g-1", "a@gmail.com", "A", null)
        authManager.validateAndLinkAccount("kagzio-2", "g-2", "b@gmail.com", "B", null)

        tokenStore.saveToken("kagzio-1", "g-1", "tok-1")
        tokenStore.saveToken("kagzio-2", "g-2", "tok-2")

        assertEquals("tok-1", tokenStore.getTokenIfFresh("kagzio-1", "g-1"))
        assertNull(tokenStore.getTokenIfFresh("kagzio-1", "g-2"))
        assertEquals("tok-2", tokenStore.getTokenIfFresh("kagzio-2", "g-2"))

        assertNotEquals(
            CloudSyncScheduler.uniqueOnceName("kagzio-1", "g-1"),
            CloudSyncScheduler.uniqueOnceName("kagzio-2", "g-2"),
        )
    }

    @Test
    fun `disconnect clears linked account and token so user can link any google account later`() = runTest {
        userStore.save(AuthUser("kagzio-1", "User One", "+911234567890"))
        authManager.validateAndLinkAccount(
            kagzioUserId = "kagzio-1",
            googleAccountId = "google-sub-1",
            email = "one@gmail.com",
            displayName = "One",
            photoUrl = "https://lh3.googleusercontent.com/photo1",
        )
        tokenStore.saveToken("kagzio-1", "google-sub-1", "tok-1")

        val disconnectedId = authManager.disconnect("kagzio-1")
        assertEquals("google-sub-1", disconnectedId)
        assertNull(db.driveAccountDao().getAccount("kagzio-1"))
        assertNull(tokenStore.getTokenIfFresh("kagzio-1", "google-sub-1"))

        val relinked = authManager.validateAndLinkAccount(
            kagzioUserId = "kagzio-1",
            googleAccountId = "google-sub-2",
            email = "two@gmail.com",
            displayName = "Two",
            photoUrl = "https://lh3.googleusercontent.com/photo2",
        )
        assertEquals("google-sub-2", relinked.googleAccountId)
        assertEquals("two@gmail.com", relinked.email)
    }

    @Test
    fun `legacy sync endpoints are removed from AuthApi`() {
        val paths = AuthApi::class.java.methods.flatMap { method ->
            method.annotations.mapNotNull { ann ->
                when (ann) {
                    is retrofit2.http.GET -> ann.value
                    is retrofit2.http.PUT -> ann.value
                    is retrofit2.http.DELETE -> ann.value
                    is retrofit2.http.POST -> ann.value
                    else -> null
                }
            }
        }
        assertTrue(paths.none { it.contains("api/sync") })
    }
}
