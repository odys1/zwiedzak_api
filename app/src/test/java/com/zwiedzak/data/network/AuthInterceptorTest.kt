package com.zwiedzak.data.network

import com.zwiedzak.data.auth.SessionAccess
import com.zwiedzak.data.auth.TokenSnapshot
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthInterceptorTest {
    private class FakeSession : SessionAccess {
        var current: TokenSnapshot? = TokenSnapshot("old-token", 1)
        var expirations = 0
        var group: String? = "group-a"
        var deniedGroups = mutableListOf<String>()

        override fun tokenSnapshot(): TokenSnapshot? = current
        override fun activeGroupId(): String? = group
        override fun groupAccessDenied(snapshot: TokenSnapshot, groupId: String) {
            if (current == snapshot && group == groupId) {
                deniedGroups.add(groupId)
                group = null
            }
        }
        override fun expireIfCurrent(snapshot: TokenSnapshot) {
            if (current == snapshot) {
                current = null
                expirations++
            }
        }
    }

    @Test
    fun protectedUnauthorizedExpiresSessionOnlyOnce() {
        val session = FakeSession()
        val client = client(session) { request ->
            assertNotNull(request.header("Authorization"))
            401
        }
        client.newCall(Request.Builder().url("http://localhost/protected").build()).execute().close()
        assertNull(session.current)
        assertEquals(1, session.expirations)
    }

    @Test
    fun optionalUnauthorizedExpiresSessionAndRetriesAnonymously() {
        val session = FakeSession()
        val headers = mutableListOf<String?>()
        val client = client(session) { request ->
            headers.add(request.header("Authorization"))
            if (headers.size == 1) 401 else 200
        }
        val response = client.newCall(Request.Builder().url("http://localhost/optional").build()).execute()
        response.use { assertEquals(200, it.code) }
        assertEquals(listOf("Bearer old-token", null), headers)
        assertEquals(1, session.expirations)
    }

    @Test
    fun loginUnauthorizedAndServerErrorsDoNotExpireSession() {
        val session = FakeSession()
        val client = client(session) { request ->
            if (request.url.encodedPath == "/login") {
                assertNull(request.header("Authorization"))
                401
            } else {
                500
            }
        }
        client.newCall(Request.Builder().url("http://localhost/login").build()).execute().close()
        client.newCall(Request.Builder().url("http://localhost/protected").build()).execute().close()
        assertNotNull(session.current)
        assertEquals(0, session.expirations)
    }

    @Test
    fun lateUnauthorizedDoesNotExpireNewSession() {
        val session = FakeSession()
        val client = client(session) {
            session.current = TokenSnapshot("new-token", 2)
            401
        }
        client.newCall(Request.Builder().url("http://localhost/protected").build()).execute().close()
        assertEquals(TokenSnapshot("new-token", 2), session.current)
        assertEquals(0, session.expirations)
    }

    @Test
    fun groupHeaderIsRestrictedToAuthenticatedPlaceRequests() {
        val session = FakeSession()
        val client = client(session) { request ->
            when (request.url.encodedPath) {
                "/api/v1/places/nearby" -> assertEquals("group-a", request.header("X-Group-Id"))
                else -> assertNull(request.header("X-Group-Id"))
            }
            200
        }
        client.newCall(Request.Builder().url("http://localhost/api/v1/places/nearby").build()).execute().close()
        client.newCall(Request.Builder().url("http://localhost/api/v1/groups").build()).execute().close()
        client.newCall(Request.Builder().url("http://localhost/login").build()).execute().close()
    }

    @Test
    fun groupAccessDenialDoesNotClearANewlySelectedGroup() {
        val session = FakeSession()
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor({ session }, { false }, { false }))
            .addInterceptor { chain ->
                session.group = "group-b"
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(403).message("test")
                    .body("""{"error":"GROUP_ACCESS_DENIED"}""".toResponseBody()).build()
            }.build()
        client.newCall(Request.Builder().url("http://localhost/api/v1/places/123").build()).execute().close()
        assertEquals("group-b", session.group)
        assertTrue(session.deniedGroups.isEmpty())
    }

    @Test
    fun groupAccessDenialClearsOnlyTheDeniedGroup() {
        val session = FakeSession()
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor({ session }, { false }, { false }))
            .addInterceptor { chain ->
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(403).message("test")
                    .body("""{"error":"GROUP_ACCESS_DENIED"}""".toResponseBody()).build()
            }.build()
        client.newCall(Request.Builder().url("http://localhost/api/v1/places/123").build()).execute().close()
        assertNull(session.group)
        assertEquals(listOf("group-a"), session.deniedGroups)
    }

    private fun client(session: FakeSession, reply: (Request) -> Int): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(
                AuthInterceptor(
                    session = { session },
                    isPublicRequest = { it.url.encodedPath == "/login" || it.url.encodedPath == "/optional" },
                    supportsOptionalAuthentication = { it.url.encodedPath == "/optional" }
                )
            )
            .addInterceptor { chain ->
                val request = chain.request()
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(reply(request))
                    .message("test")
                    .body("".toResponseBody())
                    .build()
            }
            .build()
}
