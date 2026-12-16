package com.cursoserbatic.proyecto.ecomms.android.api

/**
 * Response DTO para respuestas del API.
 * Gson rellena estos campos por reflexión y puede dejarlos sin valor, por eso son nullable.
 */
data class ApiResponse(
    val success: Boolean? = null,
    val message: String? = null,
    val tokenId: String? = null
)
