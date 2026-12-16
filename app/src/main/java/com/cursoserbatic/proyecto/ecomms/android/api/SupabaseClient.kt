package com.cursoserbatic.proyecto.ecomms.android.api

import android.util.Log
import com.cursoserbatic.proyecto.ecomms.android.BuildConfig
import com.cursoserbatic.proyecto.ecomms.android.models.LoginResponse
import com.google.gson.Gson
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class SupabaseClient {

    companion object {
        private const val TAG = "SupabaseClient"
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val apiBaseUrl: String = BuildConfig.API_BASE_URL
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL
    private val supabaseKey: String = BuildConfig.SUPABASE_ANON_KEY

    init {
        // Log para verificar configuración
        Log.d(TAG, "=== SupabaseClient inicializado ===")
        Log.d(TAG, "API Base URL: ${apiBaseUrl.ifEmpty { "NO CONFIGURADO" }}")
        Log.d(TAG, "Supabase URL: ${supabaseUrl.ifEmpty { "NO CONFIGURADO" }}")
        Log.d(TAG, "Supabase Key configurado: ${if (supabaseKey.isNotEmpty()) "SÍ (longitud: ${supabaseKey.length})" else "NO"}")

        // Validación y advertencias
        if (apiBaseUrl.isEmpty()) {
            Log.e(TAG, "ERROR: API Base URL no configurada - el login no funcionará")
        } else if (apiBaseUrl.contains("127.0.0.1") || apiBaseUrl.contains("localhost")) {
            Log.e(TAG, "ADVERTENCIA: Estás usando 127.0.0.1 o localhost")
            Log.e(TAG, "  - En EMULADOR: usa 'http://10.0.2.2:8080/api'")
            Log.e(TAG, "  - En DISPOSITIVO FÍSICO: usa tu IP local (ej: 'http://192.168.1.100:8080/api')")
            Log.e(TAG, "  - Después de cambiar build.gradle, haz 'Build > Rebuild Project'")
        }
    }

    /**
     * Método de login que usa la API del backend Spring Boot
     * El backend espera: { "username": "...", "password": "..." }
     * Y devuelve: { "token": "...", "username": "...", "email": "...", "roles": [...] }
     */
    fun login(username: String, password: String, callback: ApiCallback<LoginResponse>) {
        Log.d(TAG, "=== Iniciando proceso de login ===")
        Log.d(TAG, "Username: $username")
        Log.d(TAG, "Password length: ${password.length}")

        // Verificar configuración antes de hacer la petición
        if (apiBaseUrl.isEmpty()) {
            Log.e(TAG, "ERROR: API Base URL no configurado")
            callback.onError("API Base URL no configurado. Verifica build.gradle")
            return
        }

        try {
            val json = JSONObject()
                .put("username", username)
                .put("password", password)

            val requestUrl = "$apiBaseUrl/login"
            Log.d(TAG, "URL de petición: $requestUrl")
            Log.d(TAG, "Request body: ${json.toString().replace(password, "***")}")

            val body = json.toString().toRequestBody(JSON)
            val request = Request.Builder()
                .url(requestUrl)
                .post(body)
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .build()

            Log.d(TAG, "Enviando petición de login al backend...")
            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e(TAG, "=== ERROR en petición de login ===")
                    Log.e(TAG, "Tipo de error: ${e.javaClass.simpleName}")
                    Log.e(TAG, "Mensaje: ${e.message}")
                    Log.e(TAG, "URL intentada: ${call.request().url}")
                    e.cause?.let { Log.e(TAG, "Causa: ${it.message}") }
                    e.printStackTrace()
                    callback.onError("Error de red: ${e.message}. Verifica que el servidor esté corriendo y la URL sea correcta.")
                }

                @Throws(IOException::class)
                override fun onResponse(call: Call, response: Response) {
                    val responseBody = response.body?.string() ?: ""
                    val responseCode = response.code

                    Log.d(TAG, "=== Respuesta recibida ===")
                    Log.d(TAG, "Código de respuesta: $responseCode")
                    Log.d(TAG, "Mensaje: ${response.message}")

                    if (response.isSuccessful) {
                        Log.d(TAG, "Login exitoso - parseando respuesta...")
                        try {
                            val loginResponse = gson.fromJson(responseBody, LoginResponse::class.java)
                            val token = loginResponse?.token
                            if (loginResponse != null && token != null) {
                                Log.d(TAG, "Token JWT recibido (longitud: ${token.length})")
                                Log.d(TAG, "Username: ${loginResponse.username}")
                                Log.d(TAG, "Email: ${loginResponse.email}")
                                Log.d(TAG, "Roles: ${loginResponse.roles ?: "null"}")
                                callback.onSuccess(loginResponse)
                            } else {
                                Log.e(TAG, "ERROR: Respuesta exitosa pero sin token")
                                Log.e(TAG, "LoginResponse parseado: ${if (loginResponse != null) "no null pero sin token" else "null"}")
                                callback.onError("Respuesta inválida del servidor: falta el token")
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "ERROR al parsear respuesta de login")
                            Log.e(TAG, "Excepción: ${e.javaClass.simpleName}")
                            Log.e(TAG, "Mensaje: ${e.message}")
                            e.printStackTrace()
                            callback.onError("Error al procesar respuesta: ${e.message}")
                        }
                    } else {
                        Log.e(TAG, "=== Login fallido ===")
                        Log.e(TAG, "Código HTTP: $responseCode")
                        Log.e(TAG, "Response body completo: $responseBody")
                        try {
                            val errorJson = JSONObject(responseBody)
                            val errorMsg = errorJson.optString(
                                "message",
                                errorJson.optString("error", errorJson.optString("msg", "Login failed"))
                            )
                            Log.e(TAG, "Mensaje de error extraído: $errorMsg")
                            callback.onError(errorMsg)
                        } catch (e: JSONException) {
                            Log.e(TAG, "No se pudo parsear el error como JSON")
                            Log.e(TAG, "Response body: $responseBody")
                            callback.onError("Login failed: HTTP $responseCode - $responseBody")
                        }
                    }
                }
            })
        } catch (e: JSONException) {
            Log.e(TAG, "ERROR al crear petición de login")
            Log.e(TAG, "Excepción: ${e.javaClass.simpleName}")
            Log.e(TAG, "Mensaje: ${e.message}")
            e.printStackTrace()
            callback.onError("Failed to create request: ${e.message}")
        }
    }

    fun registerDevice(
        userId: String?,
        fcmToken: String?,
        accessToken: String?,
        callback: ApiCallback<Void>
    ) {
        if (supabaseUrl.isEmpty()) {
            callback.onError("Supabase no configurado")
            return
        }

        try {
            val json = JSONObject()
                .put("user_id", userId)
                .put("fcm_token", fcmToken)
                .put("device_type", "android")

            val body = json.toString().toRequestBody(JSON)
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/user_devices")
                .post(body)
                .addHeader("apikey", supabaseKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .build()

            client.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e(TAG, "Device registration failed", e)
                    callback.onError("Failed to register device")
                }

                @Throws(IOException::class)
                override fun onResponse(call: Call, response: Response) {
                    if (response.isSuccessful || response.code == 201) {
                        Log.d(TAG, "Device registered successfully")
                        callback.onSuccess(null)
                    } else {
                        Log.e(TAG, "Device registration failed: ${response.code}")
                        callback.onError("Failed to register device: ${response.code}")
                    }
                }
            })
        } catch (e: JSONException) {
            Log.e(TAG, "Failed to create device registration request", e)
            callback.onError("Failed to create request")
        }
    }

    fun logout(accessToken: String?, callback: ApiCallback<Void>) {
        if (supabaseUrl.isEmpty()) {
            callback.onSuccess(null)
            return
        }

        val request = Request.Builder()
            .url("$supabaseUrl/auth/v1/logout")
            .post("".toRequestBody(JSON))
            .addHeader("apikey", supabaseKey)
            .addHeader("Authorization", "Bearer $accessToken")
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "Logout request failed", e)
                callback.onError("Logout failed")
            }

            override fun onResponse(call: Call, response: Response) {
                if (response.isSuccessful) {
                    callback.onSuccess(null)
                } else {
                    callback.onError("Logout failed: ${response.code}")
                }
            }
        })
    }

    /**
     * Método para verificar la conexión con el backend API
     * Hace una petición simple a un endpoint público para verificar conectividad
     * Usa /api/delivery/active que es explícitamente público según SecurityConfig
     */
    fun testConnection(callback: ApiCallback<Boolean>) {
        Log.d(TAG, "=== Verificando conexión con Backend API ===")
        Log.d(TAG, "URL base: $apiBaseUrl")

        if (apiBaseUrl.isEmpty()) {
            Log.e(TAG, "ERROR: API Base URL no configurado")
            callback.onError("API Base URL no configurado")
            return
        }

        // Usamos /api/delivery/active que es explícitamente público (GET permitido sin autenticación)
        // según SecurityConfig línea 122: .requestMatchers(HttpMethod.GET, "/api/delivery/active").permitAll()
        val request = Request.Builder()
            .url("$apiBaseUrl/delivery/active")
            .get()
            .addHeader("Accept", "application/json")
            .build()

        Log.d(TAG, "Enviando petición de prueba a: ${request.url}")
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "=== ERROR: No se pudo conectar al Backend API ===")
                Log.e(TAG, "URL intentada: ${call.request().url}")
                Log.e(TAG, "Error: ${e.message}")
                Log.e(TAG, "Tipo: ${e.javaClass.simpleName}")
                e.cause?.let { Log.e(TAG, "Causa: ${it.message}") }
                e.printStackTrace()
                callback.onError("No se pudo conectar al servidor: ${e.message}. Verifica que el servidor esté corriendo y la URL sea correcta.")
            }

            @Throws(IOException::class)
            override fun onResponse(call: Call, response: Response) {
                val code = response.code
                val body = response.body?.string() ?: ""

                Log.d(TAG, "=== Respuesta de prueba de conexión ===")
                Log.d(TAG, "Código HTTP: $code")
                Log.d(TAG, "Mensaje: ${response.message}")
                Log.d(TAG, "Response body: ${if (body.length > 200) body.substring(0, 200) + "..." else body}")

                // Cualquier respuesta del servidor (incluso 404, 500, etc.) indica que hay conectividad
                // Solo un error de red indicaría falta de conexión
                // 200 = éxito, otros códigos = servidor responde pero puede haber error de endpoint
                if (code in 200..599) {
                    Log.d(TAG, "✓ Backend API es accesible (código: $code)")
                    callback.onSuccess(true)
                } else {
                    Log.w(TAG, "⚠ Respuesta inesperada del servidor: $code")
                    // Aún consideramos que hay conexión si el servidor responde
                    callback.onSuccess(true)
                }
            }
        })
    }
}
