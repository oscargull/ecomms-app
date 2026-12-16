package com.cursoserbatic.proyecto.ecomms.android

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.cursoserbatic.proyecto.ecomms.android.api.ApiCallback
import com.cursoserbatic.proyecto.ecomms.android.api.ApiResponse
import com.cursoserbatic.proyecto.ecomms.android.api.RetrofitClient
import com.cursoserbatic.proyecto.ecomms.android.api.SupabaseClient
import com.cursoserbatic.proyecto.ecomms.android.api.UserTokenRequest
import com.cursoserbatic.proyecto.ecomms.android.models.LoginResponse
import com.cursoserbatic.proyecto.ecomms.android.utils.SessionManager
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.messaging.FirebaseMessaging

class LoginActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "LoginActivity"
    }

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var emailLayout: TextInputLayout
    private lateinit var passwordLayout: TextInputLayout
    private lateinit var loginButton: Button
    private lateinit var progressBar: ProgressBar

    private lateinit var supabaseClient: SupabaseClient
    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        Log.d(TAG, "=== LoginActivity creada ===")

        // Initialize
        Log.d(TAG, "Inicializando SupabaseClient...")
        supabaseClient = SupabaseClient()
        sessionManager = SessionManager(this)
        Log.d(TAG, "SupabaseClient y SessionManager inicializados")

        // Find views
        emailInput = findViewById(R.id.email_input)
        passwordInput = findViewById(R.id.password_input)
        emailLayout = findViewById(R.id.email_layout)
        passwordLayout = findViewById(R.id.password_layout)
        loginButton = findViewById(R.id.login_button)
        progressBar = findViewById(R.id.progress_bar)
        Log.d(TAG, "Todos los views encontrados correctamente")

        // Set click listener
        loginButton.setOnClickListener {
            Log.d(TAG, "Botón de login presionado")
            attemptLogin()
        }

        // Verificar conexión con Supabase al iniciar
        testSupabaseConnection()
    }

    private fun attemptLogin() {
        Log.d(TAG, "=== Iniciando intento de login ===")

        // Reset errors
        emailLayout.error = null
        passwordLayout.error = null

        // Get input values
        val usernameOrEmail = emailInput.text.toString().trim()
        val password = passwordInput.text.toString().trim()

        Log.d(TAG, "Username/Email ingresado: $usernameOrEmail")
        Log.d(TAG, "Longitud de password: ${password.length}")

        // Validate inputs
        var isValid = true

        if (usernameOrEmail.isEmpty()) {
            Log.w(TAG, "Validación fallida: Username/Email vacío")
            emailLayout.error = getString(R.string.login_user_required)
            isValid = false
        } else if (usernameOrEmail.length < 3) {
            Log.w(TAG, "Validación fallida: Username/Email muy corto")
            emailLayout.error = getString(R.string.login_user_short)
            isValid = false
        } else {
            Log.d(TAG, "Username/Email válido")
        }

        if (password.isEmpty()) {
            Log.w(TAG, "Validación fallida: Password vacío")
            passwordLayout.error = getString(R.string.login_password_required)
            isValid = false
        } else if (password.length < 6) {
            Log.w(TAG, "Validación fallida: Password muy corto (mínimo 6 caracteres)")
            passwordLayout.error = getString(R.string.login_password_short)
            isValid = false
        } else {
            Log.d(TAG, "Password válido")
        }

        if (!isValid) {
            Log.w(TAG, "Validación fallida, no se procederá con el login")
            return
        }

        Log.d(TAG, "Validación exitosa, procediendo con login...")

        // Show loading
        setLoading(true)

        // Perform login
        // El backend espera "username" y acepta tanto username como email
        Log.d(TAG, "Llamando a supabaseClient.login() con username/email...")
        supabaseClient.login(usernameOrEmail, password, object : ApiCallback<LoginResponse> {
            override fun onSuccess(result: LoginResponse?) {
                Log.d(TAG, "=== Callback onSuccess recibido ===")
                Log.d(TAG, "LoginResponse recibido: ${if (result != null) "no null" else "null"}")

                // Validar que result no sea null
                if (result == null) {
                    Log.e(TAG, "ERROR: LoginResponse es null")
                    runOnUiThread {
                        setLoading(false)
                        Toast.makeText(this@LoginActivity, R.string.login_bad_response, Toast.LENGTH_LONG).show()
                    }
                    return
                }

                // Validar que el token no sea null
                val token = result.token
                if (token.isNullOrEmpty()) {
                    Log.e(TAG, "ERROR: Token es null o vacío")
                    runOnUiThread {
                        setLoading(false)
                        Toast.makeText(this@LoginActivity, R.string.login_bad_response, Toast.LENGTH_LONG).show()
                    }
                    return
                }

                // Log información de la respuesta
                Log.d(TAG, "Token JWT: presente (longitud: ${token.length})")
                Log.d(TAG, "Username: ${result.username ?: "null"}")
                Log.d(TAG, "Email: ${result.email ?: "null"}")
                Log.d(TAG, "Roles: ${result.roles ?: "null"}")

                runOnUiThread {
                    try {
                        // Save session
                        Log.d(TAG, "Guardando sesión...")

                        // Usamos username como ID, con fallback a email si username es null
                        var userId = result.username
                        if (userId.isNullOrEmpty()) {
                            userId = result.email
                            Log.w(TAG, "Username es null, usando email como userId: $userId")
                        }

                        if (userId.isNullOrEmpty()) {
                            throw Exception("No se pudo obtener userId (username o email)")
                        }

                        // Obtener email con fallback a username
                        var email = result.email
                        if (email.isNullOrEmpty()) {
                            email = result.username
                            Log.w(TAG, "Email es null, usando username como email: $email")
                        }

                        // Obtener el rol del usuario (VENDEDOR, CLIENTE, ADMIN)
                        var userRole: String? = null
                        val roles = result.roles
                        if (!roles.isNullOrEmpty()) {
                            // Buscar el rol principal (VENDEDOR, CLIENTE o ADMIN)
                            userRole = roles.firstOrNull { it == "VENDEDOR" || it == "CLIENTE" || it == "ADMIN" }
                            // Si no encontramos un rol específico, usar el primero
                            if (userRole == null) {
                                userRole = roles.first()
                            }
                        }
                        Log.d(TAG, "Rol del usuario: ${userRole ?: "null"}")

                        sessionManager.createLoginSession(
                            token, // JWT token
                            null, // No hay refresh token en este formato
                            userId,
                            email ?: userId, // Fallback final
                            userRole // Rol del usuario
                        )
                        Log.d(TAG, "Sesión guardada exitosamente - userId: $userId, email: $email, role: $userRole")

                        // Register FCM token (no crítico si falla)
                        Log.d(TAG, "Registrando token FCM...")
                        try {
                            registerFCMToken(userId, token)
                        } catch (e: Exception) {
                            Log.w(TAG, "Advertencia: No se pudo registrar FCM token (no crítico)", e)
                            // No bloqueamos el login si falla el registro de FCM
                        }

                        // Navigate to main activity
                        Log.d(TAG, "Navegando a MainActivity...")
                        startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                        finish()
                        Log.d(TAG, "Login completado exitosamente")
                    } catch (e: Exception) {
                        Log.e(TAG, "ERROR al procesar login exitoso", e)
                        Log.e(TAG, "Excepción: ${e.javaClass.simpleName}")
                        Log.e(TAG, "Mensaje: ${e.message}")
                        e.printStackTrace()
                        setLoading(false)
                        Toast.makeText(this@LoginActivity, getString(R.string.login_failed, e.message), Toast.LENGTH_LONG).show()
                    }
                }
            }

            override fun onError(error: String) {
                Log.e(TAG, "=== Callback onError recibido ===")
                Log.e(TAG, "Mensaje de error: $error")
                runOnUiThread {
                    setLoading(false)
                    Log.d(TAG, "Mostrando toast de error al usuario")
                    Toast.makeText(this@LoginActivity, getString(R.string.login_failed, error), Toast.LENGTH_LONG).show()
                }
            }
        })
    }

    /**
     * Método para verificar la conexión con el Backend API
     * Hace una petición simple para verificar que el servidor responde
     */
    private fun testSupabaseConnection() {
        Log.d(TAG, "=== Verificando conexión con Backend API ===")
        supabaseClient.testConnection(object : ApiCallback<Boolean> {
            override fun onSuccess(result: Boolean?) {
                Log.d(TAG, "✓ Conexión con Backend API verificada exitosamente")
            }

            override fun onError(error: String) {
                Log.e(TAG, "✗ Error al verificar conexión con Backend API: $error")
                runOnUiThread {
                    Toast.makeText(
                        this@LoginActivity,
                        R.string.server_unreachable,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        })
    }

    /**
     * Registra el token FCM después del login exitoso
     */
    private fun registerFCMToken(userId: String, accessToken: String) {
        FirebaseMessaging.getInstance().getToken()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val fcmToken = task.result
                    if (fcmToken != null) {
                        Log.d(TAG, "=== FCM TOKEN OBTENIDO ===")
                        Log.d(TAG, "Usuario: $userId")
                        Log.d(TAG, "Token length: ${fcmToken.length}")

                        // userId es opcional, se obtiene del JWT en el backend
                        val request = UserTokenRequest(
                            userId = null, // userId se obtiene del JWT
                            fcmToken = fcmToken,
                            deviceType = "android",
                            deviceName = Build.MODEL
                        )

                        RetrofitClient.registerUserToken(
                            request,
                            accessToken,
                            object : ApiCallback<ApiResponse> {
                                override fun onSuccess(result: ApiResponse?) {
                                    Log.d(TAG, "Dispositivo registrado para notificaciones")
                                }

                                override fun onError(error: String) {
                                    Log.e(TAG, "Error al registrar token FCM: $error")
                                    // No mostramos toast de error para no interrumpir el flujo de login
                                }
                            }
                        )
                    }
                }
            }
    }

    private fun setLoading(loading: Boolean) {
        progressBar.visibility = if (loading) View.VISIBLE else View.INVISIBLE
        loginButton.isEnabled = !loading
        emailInput.isEnabled = !loading
        passwordInput.isEnabled = !loading
    }
}
