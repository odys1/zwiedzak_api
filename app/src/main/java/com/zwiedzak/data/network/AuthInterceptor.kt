package com.zwiedzak.data.network

import com.zwiedzak.data.auth.SessionAccess
import com.google.gson.JsonParser
import com.google.gson.JsonParseException
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

internal class AuthInterceptor(
    private val session: () -> SessionAccess?,
    private val isPublicRequest: (Request) -> Boolean,
    private val supportsOptionalAuthentication: (Request) -> Boolean
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val sessionAccess = session()
        val snapshot = sessionAccess?.tokenSnapshot()
        val useToken = snapshot != null &&
            (!isPublicRequest(original) || supportsOptionalAuthentication(original))
        val request = if (useToken) {
            original.newBuilder().header("Authorization", "Bearer ${snapshot!!.token}").apply {
                val path = original.url.encodedPath
                if (path.endsWith("/api/v1/places") || path.contains("/api/v1/places/") ||
                    path.contains("/api/v1/images/") || path.endsWith("/api/v1/me/places")) {
                    sessionAccess?.activeGroupId()?.let { header("X-Group-Id", it) }
                }
            }.build()
        } else {
            original
        }
        val response = chain.proceed(request)
        val groupId = request.header("X-Group-Id")
        if (response.code == 403 && useToken && groupId != null) {
            val error = try {
                val body = JsonParser.parseString(response.peekBody(4096).string())
                val value = if (body.isJsonObject) body.asJsonObject.get("error") else null
                if (value != null && value.isJsonPrimitive && value.asJsonPrimitive.isString) value.asString else null
            } catch (_: JsonParseException) {
                null
            }
            if (error == "GROUP_ACCESS_DENIED") {
                sessionAccess?.groupAccessDenied(snapshot!!, groupId)
            }
        }
        if (response.code != 401 || !useToken) return response

        sessionAccess?.expireIfCurrent(snapshot!!)
        if (!supportsOptionalAuthentication(original)) return response

        response.close()
        return chain.proceed(original.newBuilder().removeHeader("Authorization").removeHeader("X-Group-Id").build())
    }
}
