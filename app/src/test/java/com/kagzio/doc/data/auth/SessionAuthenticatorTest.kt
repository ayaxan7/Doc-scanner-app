package com.kagzio.doc.data.auth

import androidx.test.core.app.ApplicationProvider
import okhttp3.Cookie
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionAuthenticatorTest {
    private val server = MockWebServer()
    private lateinit var cookies: PersistentCookieJar
    private lateinit var users: AuthUserStore
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server.start()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        cookies = PersistentCookieJar(context)
        users = AuthUserStore(context)
        cookies.clear()
        users.save(AuthUser("test-user", "Test User", "+911234567890"))
        cookies.saveFromResponse(server.url("/"), listOf(
            Cookie.Builder().name("sf_at").value("expired-access")
                .hostOnlyDomain(server.hostName).path("/").build(),
            Cookie.Builder().name("sf_rt").value("valid-refresh")
                .hostOnlyDomain(server.hostName).path("/api/auth").build(),
        ))
        client = OkHttpClient.Builder().cookieJar(cookies)
            .authenticator(SessionAuthenticator(cookies, users, server.url("/").toString()))
            .build()
    }

    @After
    fun tearDown() {
        client.connectionPool.evictAll()
        client.dispatcher.executorService.shutdown()
        server.shutdown()
        cookies.clear()
        users.clear()
    }

    private fun request() = client.newCall(Request.Builder().url(server.url("/api/notifications")).build())
        .execute().use { it.code }

    @Test
    fun `expired access refreshes with required header and retries with new cookie`() {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(200)
            .addHeader("Set-Cookie", "sf_at=new-access; Path=/")
            .addHeader("Set-Cookie", "sf_rt=new-refresh; Path=/api/auth"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

        assertEquals(200, request())
        server.takeRequest(1, TimeUnit.SECONDS)!!
        val refresh = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("/api/auth/refresh", refresh.path)
        assertEquals("POST", refresh.method)
        assertEquals("XMLHttpRequest", refresh.getHeader("X-Requested-With"))
        assertTrue(refresh.getHeader("Cookie")!!.contains("sf_rt=valid-refresh"))
        val retry = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertTrue(retry.getHeader("Cookie")!!.contains("sf_at=new-access"))
        assertNotNull(users.user.value)
    }

    @Test
    fun `forbidden and server failures preserve login and cookies`() {
        for (status in listOf(403, 500)) {
            server.enqueue(MockResponse().setResponseCode(401))
            server.enqueue(MockResponse().setResponseCode(status))
            assertEquals(401, request())
            assertNotNull(users.user.value)
            assertTrue(cookies.loadForRequest(server.url("/api/auth/refresh"))
                .any { it.name == "sf_rt" })
        }
    }

    @Test
    fun `invalid refresh session clears login`() {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(401, request())
        assertNull(users.user.value)
        assertTrue(cookies.loadForRequest(server.url("/api/auth/refresh")).isEmpty())
    }
}
