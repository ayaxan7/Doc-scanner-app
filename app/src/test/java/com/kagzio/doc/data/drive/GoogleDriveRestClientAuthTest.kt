package com.kagzio.doc.data.drive

import com.google.gson.Gson
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class GoogleDriveRestClientAuthTest {
    @Test
    fun `forbidden requests do not invalidate authorization`() {
        val server = MockWebServer()
        server.start()
        try {
            val client = GoogleDriveRestClient(Gson()).apply {
                apiBaseUrl = server.url("/drive/v3").toString().trimEnd('/')
            }
            for (reason in listOf("accessNotConfigured", "insufficientPermissions", "insufficientFilePermissions")) {
                server.enqueue(MockResponse().setResponseCode(403)
                    .setBody("{\"error\":{\"errors\":[{\"reason\":\"$reason\"}]}}"))
                val error = runCatching { client.getFileMetadata("test-token", "test-file") }.exceptionOrNull()
                assertTrue("Expected permission error for $reason, got $error", error is DrivePermissionException)
                assertFalse(error is DriveUnauthorizedException)
            }
            server.enqueue(MockResponse().setResponseCode(401))
            assertTrue(runCatching { client.getFileMetadata("test-token", "test-file") }
                .exceptionOrNull() is DriveUnauthorizedException)
        } finally {
            server.shutdown()
        }
    }
}
