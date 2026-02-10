package com.docnest.app.data.remote

import android.content.Context
import com.docnest.app.data.local.TokenManager
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: DocNestApi? = null

    @Volatile
    private var cachedOkHttp: OkHttpClient? = null

    fun getTokenManager(context: Context): TokenManager = TokenManager(context.applicationContext)

    fun getOkHttpClient(context: Context): OkHttpClient {
        val existing = cachedOkHttp
        if (existing != null) return existing

        val tokenManager = getTokenManager(context)
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(tokenManager))
            .addInterceptor(logging)
            .authenticator(TokenAuthenticator(tokenManager))
            .build()
            .also { cachedOkHttp = it }
    }

    fun getApi(context: Context): DocNestApi {
        val tokenManager = getTokenManager(context)
        val baseUrl = tokenManager.getBaseUrl()
        val current = cachedApi
        if (current != null && cachedBaseUrl == baseUrl) {
            return current
        }

        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(getOkHttpClient(context))
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        return retrofit.create(DocNestApi::class.java).also {
            cachedBaseUrl = baseUrl
            cachedApi = it
        }
    }

    fun reset() {
        cachedApi = null
        cachedBaseUrl = null
    }
}
