package com.cursoserbatic.proyecto.ecomms.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.cursoserbatic.proyecto.ecomms.android.utils.SessionManager

class SplashActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "SplashActivity"
        private const val SPLASH_DELAY = 2000L // 2 seconds
    }

    private lateinit var requestPermissionLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        // Registrar el launcher para solicitar permisos
        requestPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                Log.d(TAG, "✅ Permiso de notificaciones otorgado")
            } else {
                Log.w(TAG, "❌ Permiso de notificaciones denegado")
                Toast.makeText(
                    this,
                    "Las notificaciones están deshabilitadas. Puedes habilitarlas en Configuración.",
                    Toast.LENGTH_LONG
                ).show()
            }
            // Continuar con el flujo normal
            navigateToNextScreen()
        }

        // Solicitar permiso de notificaciones si es Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                Log.d(TAG, "Solicitando permiso de notificaciones...")
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                Log.d(TAG, "Permiso de notificaciones ya otorgado")
                navigateToNextScreen()
            }
        } else {
            // Android 12 o inferior - el permiso se otorga automáticamente
            Log.d(TAG, "Android 12 o inferior - permiso de notificaciones otorgado automáticamente")
            navigateToNextScreen()
        }
    }

    private fun navigateToNextScreen() {
        val sessionManager = SessionManager(this)

        Handler(Looper.getMainLooper()).postDelayed({
            val intent = if (sessionManager.isLoggedIn()) {
                Intent(this, MainActivity::class.java)
            } else {
                Intent(this, LoginActivity::class.java)
            }
            startActivity(intent)
            finish()
        }, SPLASH_DELAY)
    }
}
