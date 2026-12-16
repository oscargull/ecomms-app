package com.cursoserbatic.proyecto.ecomms.android.models

/**
 * Modelo de respuesta de login que coincide con JwtResponse del backend Spring Boot
 * Formato: { "token": "...", "username": "...", "email": "...", "roles": [...] }
 *
 * Gson rellena estos campos por reflexión y puede dejarlos sin valor, por eso son nullable.
 */
data class LoginResponse(
    val token: String? = null,
    val username: String? = null,
    val email: String? = null,
    val roles: Set<String>? = null
)
