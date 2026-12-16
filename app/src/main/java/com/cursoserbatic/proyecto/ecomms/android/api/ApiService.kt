package com.cursoserbatic.proyecto.ecomms.android.api

import com.cursoserbatic.proyecto.ecomms.android.models.Business
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Interfaz Retrofit para el API de registro de tokens FCM
 */
interface ApiService {

    /**
     * Registra un token FCM en el backend.
     * El userId se obtiene del token JWT si no se proporciona en el request.
     */
    @POST("user-tokens/register")
    fun registerUserToken(
        @Header("Authorization") authorization: String,
        @Body request: UserTokenRequest
    ): Call<ApiResponse>

    /**
     * Obtiene todos los tokens activos de un usuario
     */
    @GET("user-tokens/user/{userId}")
    fun getUserTokens(
        @Header("Authorization") authorization: String,
        @Path("userId") userId: String
    ): Call<Any>

    /**
     * Desactiva un token FCM específico
     */
    @DELETE("user-tokens/deactivate")
    fun deactivateToken(
        @Header("Authorization") authorization: String,
        @Query("fcmToken") fcmToken: String
    ): Call<ApiResponse>

    /**
     * Desactiva todos los tokens de un usuario
     */
    @DELETE("user-tokens/user/{userId}")
    fun deactivateAllUserTokens(
        @Header("Authorization") authorization: String,
        @Path("userId") userId: String
    ): Call<ApiResponse>

    /**
     * Tienda del usuario autenticado. Responde 200 sin cuerpo si no tiene ninguna.
     */
    @GET("businesses/my-business")
    fun getMyBusiness(@Header("Authorization") authorization: String): Call<Business>

    /**
     * Agrega un producto al inventario del negocio del usuario autenticado usando un código de barras
     */
    @POST("businesses/my-business/inventory/scan")
    fun addProductByBarcode(
        @Header("Authorization") authorization: String,
        @Body request: Map<String, String>
    ): Call<ApiResponse>
}
