package com.zwiedzak.data.network

import com.zwiedzak.data.model.CategoryNameRequest
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class CategoryApiTest {
    @Test
    fun categoryManagementUsesAdminEndpoints() = runBlocking {
        val requests = mutableListOf<Triple<String, String, String>>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val body = Buffer()
            request.body?.writeTo(body)
            requests.add(Triple(request.method, request.url.encodedPath, body.readUtf8()))
            val payload = when (request.method) {
                "GET" -> """{"role":"admin"}"""
                "DELETE" -> """{"status":"deleted"}"""
                else -> """{"code":"cat_123","name":"Muzeum"}"""
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(payload.toResponseBody(null)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("http://localhost/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService::class.java)

        assertEquals("admin", api.getCurrentUser().role)
        api.createCategory(CategoryNameRequest("Muzeum"))
        api.renameCategory("cat_123", CategoryNameRequest("Muzeum"))
        api.deleteCategory("cat_123")

        assertEquals(
            listOf(
                Triple("GET", "/api/v1/me", ""),
                Triple("POST", "/api/v1/admin/categories", """{"name":"Muzeum"}"""),
                Triple("PATCH", "/api/v1/admin/categories/cat_123", """{"name":"Muzeum"}"""),
                Triple("DELETE", "/api/v1/admin/categories/cat_123", "")
            ),
            requests
        )
    }
}
