package com.cursoserbatic.proyecto.ecomms.android

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.cursoserbatic.proyecto.ecomms.android.api.ApiCallback
import com.cursoserbatic.proyecto.ecomms.android.api.ApiResponse
import com.cursoserbatic.proyecto.ecomms.android.api.RetrofitClient
import com.cursoserbatic.proyecto.ecomms.android.api.SupabaseClient
import com.cursoserbatic.proyecto.ecomms.android.utils.SessionManager
import com.cursoserbatic.proyecto.ecomms.android.models.Business
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.EOFException

class MainActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager
    private lateinit var supabaseClient: SupabaseClient

    private lateinit var storeName: TextView
    private lateinit var storeDetail: TextView
    private lateinit var mapView: MapView
    private lateinit var scanButton: Button
    private lateinit var scannerLauncher: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this) // has to run before the layout inflates the MapView
        setContentView(R.layout.activity_main)

        // Initialize
        sessionManager = SessionManager(this)
        supabaseClient = SupabaseClient()

        // Inicializar el launcher para el escáner de códigos de barras
        scannerLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult
            val barcodeNumber = result.data?.getStringExtra("barcode_number")
            if (!barcodeNumber.isNullOrEmpty()) {
                // Agregar producto al inventario del negocio
                addProductToInventory(barcodeNumber)
            }
        }

        // Setup toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false) // the logo is the title

        // Find views
        storeName = findViewById(R.id.store_name)
        storeDetail = findViewById(R.id.store_detail)
        mapView = findViewById(R.id.map_view)
        mapView.onCreate(savedInstanceState)
        scanButton = findViewById(R.id.scan_button)

        // Scan button click - Launch barcode scanner
        scanButton.setOnClickListener {
            val scannerIntent = Intent(this, BarcodeScannerActivity::class.java)
            scannerLauncher.launch(scannerIntent)
        }

        loadStore()
    }

    private fun loadStore() {
        val authHeader = "Bearer ${sessionManager.getAccessToken()}"
        RetrofitClient.api.getMyBusiness(authHeader).enqueue(object : Callback<Business> {
            override fun onResponse(call: Call<Business>, response: Response<Business>) {
                val store = response.body()
                if (store == null) storeName.setText(R.string.store_failed) else showStore(store)
            }

            override fun onFailure(call: Call<Business>, t: Throwable) {
                // Gson throws EOFException on the empty 200 the backend sends when there is no store
                storeName.setText(if (t is EOFException) R.string.store_none else R.string.store_failed)
            }
        })
    }

    private fun showStore(store: Business) {
        if (isDestroyed) return
        storeName.text = store.name
        storeDetail.text = listOfNotNull(store.address, store.city).filter { it != store.name }.distinct().joinToString(", ")

        val lat = store.latitude ?: return
        val lng = store.longitude ?: return
        mapView.getMapAsync { map ->
            map.uiSettings.setAllGesturesEnabled(false)
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(lat, lng)).zoom(16.0).tilt(45.0).build()
            // Same look as the web map: recolour() from ecomms, applied once and saved
            map.setStyle(Style.Builder().fromUri("asset://map_style.json")) {
                mapView.visibility = View.VISIBLE
                findViewById<View>(R.id.store_marker).visibility = View.VISIBLE
            }
        }
    }

    // MapView needs the activity lifecycle passed on by hand
    override fun onStart() { super.onStart(); mapView.onStart() }
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { mapView.onPause(); super.onPause() }
    override fun onStop() { mapView.onStop(); super.onStop() }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }
    override fun onDestroy() { mapView.onDestroy(); super.onDestroy() }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_notifications) {
            // TODO: Show notifications list/history
            Toast.makeText(this, R.string.notifications_soon, Toast.LENGTH_SHORT).show()
            return true
        }
        if (item.itemId == R.id.action_logout) {
            showLogoutConfirmation()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun showLogoutConfirmation() {
        AlertDialog.Builder(this)
            .setMessage(R.string.logout_confirm)
            .setPositiveButton(R.string.action_logout) { _, _ -> performLogout() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun performLogout() {
        val accessToken = sessionManager.getAccessToken()

        supabaseClient.logout(accessToken, object : ApiCallback<Void> {
            override fun onSuccess(result: Void?) {
                runOnUiThread {
                    sessionManager.logout()
                    goToLogin()
                }
            }

            override fun onError(error: String) {
                runOnUiThread {
                    // Even if API logout fails, clear local session
                    sessionManager.logout()
                    goToLogin()
                }
            }
        })
    }

    private fun goToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    /**
     * Agrega un producto al inventario del negocio usando el código de barras escaneado
     */
    private fun addProductToInventory(barcode: String) {
        val accessToken = sessionManager.getAccessToken()
        if (accessToken.isNullOrEmpty()) {
            goToLogin()
            return
        }

        // Mostrar mensaje de carga
        Toast.makeText(this, getString(R.string.scan_sending, barcode), Toast.LENGTH_SHORT).show()

        // Preparar el request
        val request = mapOf("barcode" to barcode)

        val authHeader = "Bearer $accessToken"

        // Llamar al endpoint
        RetrofitClient.api.addProductByBarcode(authHeader, request).enqueue(object : Callback<ApiResponse> {
            override fun onResponse(call: Call<ApiResponse>, response: Response<ApiResponse>) {
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    var message = body.message
                    if (message.isNullOrEmpty()) {
                        message = "Producto agregado al inventario exitosamente"
                    }
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                } else {
                    var errorMsg = getString(R.string.scan_failed, response.code().toString())
                    try {
                        response.errorBody()?.let { errorMsg += " - ${it.string()}" }
                    } catch (e: Exception) {
                        // Ignorar error al leer error body
                    }
                    Toast.makeText(this@MainActivity, errorMsg, Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<ApiResponse>, t: Throwable) {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.scan_failed, t.message),
                    Toast.LENGTH_LONG
                ).show()
            }
        })
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Prevent going back to login
        AlertDialog.Builder(this)
            .setMessage(R.string.exit_confirm)
            .setPositiveButton(R.string.exit) { _, _ -> finishAffinity() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
