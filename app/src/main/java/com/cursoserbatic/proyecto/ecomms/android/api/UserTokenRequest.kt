package com.cursoserbatic.proyecto.ecomms.android.api

/**
 * Request DTO para registrar token FCM.
 * userId es opcional: si no se proporciona, se obtiene del token JWT en el backend.
 */
data class UserTokenRequest(
    val userId: Int? = null,
    val fcmToken: String,
    val deviceType: String,
    val deviceName: String
)
