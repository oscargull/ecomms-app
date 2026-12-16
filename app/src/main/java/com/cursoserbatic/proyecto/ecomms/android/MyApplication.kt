package com.cursoserbatic.proyecto.ecomms.android

import android.app.Application
import android.os.Build
import android.util.Log
import com.cursoserbatic.proyecto.ecomms.android.api.ApiCallback
import com.cursoserbatic.proyecto.ecomms.android.api.ApiResponse
import com.cursoserbatic.proyecto.ecomms.android.api.RetrofitClient
import com.cursoserbatic.proyecto.ecomms.android.api.UserTokenRequest
import com.cursoserbatic.proyecto.ecomms.android.utils.SessionManager
import com.google.firebase.messaging.FirebaseMessaging

/**
 * Application class para inicializar FCM y registrar token al iniciar la app
 */
class MyApplication : Application() {

    companion object {
        private const val TAG = "MyApplication"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "=== MyApplication onCreate ===")

        // Obtener token FCM y enviar al backend
        FirebaseMessaging.getInstance().getToken()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val fcmToken = task.result
                    if (fcmToken != null) {
                        Log.d(TAG, "FCM Token obtenido")

                        // Enviar token al backend si el usuario está logueado
                        sendTokenToBackend(fcmToken)
                    }
                } else {
                    Log.e(TAG, "Error al obtener FCM token", task.exception)
                }
            }
    }

    /**
     * Envía el token FCM al backend
     * Solo se envía si el usuario está autenticado
     */
    private fun sendTokenToBackend(fcmToken: String) {
        val sessionManager = SessionManager(this)

        if (!sessionManager.isLoggedIn()) {
            Log.d(TAG, "Usuario no logueado, el token se registrará después del login")
            return
        }

        val accessToken = sessionManager.getAccessToken()
        if (accessToken == null) {
            Log.w(TAG, "No se puede registrar token: accessToken es null")
            return
        }

        // userId es opcional, se obtiene del JWT en el backend
        val request = UserTokenRequest(
            userId = null, // userId se obtiene del JWT
            fcmToken = fcmToken,
            deviceType = "android",
            deviceName = Build.MODEL
        )

        Log.d(TAG, "Registrando token FCM para usuario autenticado")
        RetrofitClient.registerUserToken(
            request,
            accessToken,
            object : ApiCallback<ApiResponse> {
                override fun onSuccess(result: ApiResponse?) {
                    Log.d(TAG, "Token registrado: ${result?.message ?: "exitoso"}")
                }

                override fun onError(error: String) {
                    Log.e(TAG, "Error al registrar token FCM: $error")
                }
            }
        )
    }
}
