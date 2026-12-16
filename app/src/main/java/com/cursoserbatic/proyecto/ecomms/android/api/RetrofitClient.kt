package com.cursoserbatic.proyecto.ecomms.android.api

import android.util.Log
import com.cursoserbatic.proyecto.ecomms.android.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Cliente Retrofit para comunicación con el backend Spring Boot
 */
object RetrofitClient {

    private const val TAG = "RetrofitClient"

    val api: ApiService = buildApi()

    private fun buildApi(): ApiService {
        val apiBaseUrl = BuildConfig.API_BASE_URL

        // Solo método, URL y código: cabeceras y cuerpo llevan el token de sesión y el de FCM
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }

        // Interceptor para asegurar headers JSON
        val headerInterceptor = Interceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .build()
            chain.proceed(request)
        }

        // Configurar OkHttpClient
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(headerInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        // Configurar Retrofit
        val retrofit = Retrofit.Builder()
            .baseUrl(apiBaseUrl + "/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        Log.d(TAG, "RetrofitClient inicializado con base URL: $apiBaseUrl")

        return retrofit.create(ApiService::class.java)
    }

    /**
     * Registra un token FCM en el backend
     * userId es opcional - si no se proporciona, se obtiene del token JWT
     */
    fun registerUserToken(
        request: UserTokenRequest,
        accessToken: String?,
        callback: ApiCallback<ApiResponse>
    ) {
        val authHeader = "Bearer $accessToken"

        api.registerUserToken(authHeader, request).enqueue(object : Callback<ApiResponse> {
            override fun onResponse(call: Call<ApiResponse>, response: Response<ApiResponse>) {
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Log.d(TAG, "Token registrado: ${body.message}")
                    callback.onSuccess(body)
                } else {
                    var errorMsg = "Error al registrar token: ${response.code()}"
                    try {
                        response.errorBody()?.let { errorMsg += " - ${it.string()}" }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error al leer error body", e)
                    }
                    Log.e(TAG, errorMsg)
                    callback.onError(errorMsg)
                }
            }

            override fun onFailure(call: Call<ApiResponse>, t: Throwable) {
                Log.e(TAG, "Error de red al registrar token FCM", t)
                callback.onError("Error de red: ${t.message}")
            }
        })
    }

    /**
     * Desactiva un token FCM específico
     */
    fun deactivateToken(
        fcmToken: String,
        accessToken: String?,
        callback: ApiCallback<ApiResponse>
    ) {
        val authHeader = "Bearer $accessToken"

        api.deactivateToken(authHeader, fcmToken).enqueue(object : Callback<ApiResponse> {
            override fun onResponse(call: Call<ApiResponse>, response: Response<ApiResponse>) {
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Log.d(TAG, "Token FCM desactivado exitosamente")
                    callback.onSuccess(body)
                } else {
                    val errorMsg = "Error al desactivar token: ${response.code()}"
                    Log.e(TAG, errorMsg)
                    callback.onError(errorMsg)
                }
            }

            override fun onFailure(call: Call<ApiResponse>, t: Throwable) {
                Log.e(TAG, "Error de red al desactivar token FCM", t)
                callback.onError("Error de red: ${t.message}")
            }
        })
    }
}
