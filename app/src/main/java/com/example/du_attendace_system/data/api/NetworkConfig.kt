package com.example.du_attendace_system.data.api

import com.example.du_attendace_system.data.auth.FirebaseAuthManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object NetworkConfig {

    // Default host configuration for Android Emulator (10.0.2.2 connects to host localhost)
    var baseUrl: String = "http://10.0.2.2:8080/api/v1/"
        private set

    var authToken: String? = null

    fun updateBaseUrl(newUrl: String) {
        val formattedUrl = if (newUrl.endsWith("/")) newUrl else "$newUrl/"
        if (baseUrl != formattedUrl) {
            baseUrl = formattedUrl
            synchronized(this) {
                retrofit = null
                apiServiceInstance = null
            }
        }
    }

    @Volatile
    private var retrofit: Retrofit? = null

    @Volatile
    private var apiServiceInstance: ApiService? = null

    private fun getOkHttpClient(): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val authInterceptor = Interceptor { chain ->
            val requestBuilder = chain.request().newBuilder()
                .header("Accept", "application/json")
                .header("User-Agent", "DU-Instructor-Android-App/1.0")

            authToken?.let { token ->
                if (token.isNotBlank()) {
                    requestBuilder.header("Authorization", if (token.startsWith("Bearer ")) token else "Bearer $token")
                }
            }

            val response = chain.proceed(requestBuilder.build())

            // Handle HTTP 401 Unauthorized Response (Token Expired)
            if (response.code == 401) {
                synchronized(this) {
                    try {
                        // Attempt token refresh via Firebase Auth
                        val newToken = runBlocking { FirebaseAuthManager.getIdToken(forceRefresh = true) }
                        if (newToken.isNotBlank()) {
                            authToken = newToken
                            response.close()
                            val retryRequest = chain.request().newBuilder()
                                .header("Accept", "application/json")
                                .header("User-Agent", "DU-Instructor-Android-App/1.0")
                                .header("Authorization", if (newToken.startsWith("Bearer ")) newToken else "Bearer $newToken")
                                .build()
                            return@Interceptor chain.proceed(retryRequest)
                        }
                    } catch (e: Exception) {
                        authToken = null
                    }
                }
            }

            response
        }

        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    fun getApiService(): ApiService {
        return apiServiceInstance ?: synchronized(this) {
            apiServiceInstance ?: buildRetrofit().create(ApiService::class.java).also {
                apiServiceInstance = it
            }
        }
    }

    private fun buildRetrofit(): Retrofit {
        val newRetrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(getOkHttpClient())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        retrofit = newRetrofit
        return newRetrofit
    }
}
