package com.zwiedzak.data.network

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class GroupApiTest {
    @Test
    fun deleteGroupUsesGroupResourceEndpoint() = runBlocking {
        var method: String? = null
        var path: String? = null
        var confirmation: String? = null
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            method = chain.request().method
            path = chain.request().url.encodedPath
            confirmation = chain.request().url.queryParameter("confirmNonEmpty")
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(204)
                .message("No Content")
                .body("".toResponseBody(null))
                .build()
        }.build()
        val api = Retrofit.Builder()
            .baseUrl("http://localhost/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)

        val response = api.deleteGroup("group-id", true)

        assertEquals(204, response.code())
        assertEquals("DELETE", method)
        assertEquals("/api/v1/groups/group-id", path)
        assertEquals("true", confirmation)
    }
}
