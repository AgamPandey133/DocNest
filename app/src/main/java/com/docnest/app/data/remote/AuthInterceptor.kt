package com.docnest.app.data.remote

import com.docnest.app.data.local.TokenManager
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import org.json.JSONObject

class AuthInterceptor(private val tokenManager: TokenManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenManager.getAccessToken()
        val request = if (!token.isNullOrBlank() && original.header("Authorization") == null) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

class TokenAuthenticator(private val tokenManager: TokenManager) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.header("X-Refresh-Attempt") != null) return null
        val refreshToken = tokenManager.getRefreshToken() ?: return null

        val baseUrl = tokenManager.getBaseUrl()
        val client = OkHttpClient()
        val body = JSONObject().put("refreshToken", refreshToken).toString()
            .toRequestBody("application/json".toMediaType())

        val refreshReq = Request.Builder()
            .url("${baseUrl}api/v1/users/refresh-access-token")
            .post(body)
            .build()

        return try {
            client.newCall(refreshReq).execute().use { refreshResp ->
                if (!refreshResp.isSuccessful) return null
                val raw = refreshResp.body?.string() ?: return null
                val data = JSONObject(raw).optJSONObject("data") ?: return null
                val newAccess = data.optString("accessToken")
                val newRefresh = data.optString("refreshToken")
                if (newAccess.isBlank()) return null

                tokenManager.saveTokens(newAccess, newRefresh.ifBlank { null })
                response.request.newBuilder()
                    .header("Authorization", "Bearer $newAccess")
                    .header("X-Refresh-Attempt", "1")
                    .build()
            }
        } catch (_: Exception) {
            null
        }
    }
}
