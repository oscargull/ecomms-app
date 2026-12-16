package com.cursoserbatic.proyecto.ecomms.android.models

/**
 * Modelo de usuario simplificado
 * Compatible con el formato del backend
 */
data class User(
    val id: String? = null,
    val username: String? = null,
    val email: String? = null,
    val createdAt: String? = null
)
