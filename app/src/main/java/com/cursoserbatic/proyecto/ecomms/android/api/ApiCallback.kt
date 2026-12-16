package com.cursoserbatic.proyecto.ecomms.android.api

/**
 * Callback genérico para las peticiones al backend.
 * [onSuccess] recibe null cuando la operación no devuelve cuerpo (logout, registro de dispositivo).
 */
interface ApiCallback<T> {
    fun onSuccess(result: T?)
    fun onError(error: String)
}
