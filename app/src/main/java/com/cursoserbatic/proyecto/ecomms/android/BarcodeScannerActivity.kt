package com.cursoserbatic.proyecto.ecomms.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Actividad para escanear códigos de barras usando la cámara del dispositivo.
 * Solicita permisos de cámara si es necesario y extrae el número del código de barras.
 */
class BarcodeScannerActivity : AppCompatActivity() {

    companion object {
        private const val CAMERA_PERMISSION_REQUEST_CODE = 100
    }

    private lateinit var previewView: PreviewView
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var barcodeScanner: BarcodeScanner
    private var isProcessing = false // Flag para evitar múltiples detecciones

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_barcode_scanner)

        previewView = findViewById(R.id.preview_view)

        // Configurar opciones del escáner de códigos de barras
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_CODE_93,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX
            )
            .build()

        barcodeScanner = BarcodeScanning.getClient(options)

        // Ejecutor para procesar imágenes de la cámara
        cameraExecutor = Executors.newSingleThreadExecutor()

        // Verificar y solicitar permisos de cámara
        if (checkCameraPermission()) {
            startCamera()
        } else {
            requestCameraPermission()
        }
    }

    /**
     * Verifica si se tiene permiso de cámara
     */
    private fun checkCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /**
     * Solicita permiso de cámara al usuario
     */
    private fun requestCameraPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.CAMERA),
            CAMERA_PERMISSION_REQUEST_CODE
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera()
            } else {
                Toast.makeText(this, R.string.scanner_permission, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    /**
     * Inicia la cámara y configura el análisis de códigos de barras
     */
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()

                // Preview
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)

                // Selector de cámara (cámara trasera)
                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                // Análisis de imagen para detectar códigos de barras
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    processImageProxy(imageProxy)
                }

                // Unbind use cases antes de rebind
                cameraProvider.unbindAll()

                // Bind use cases a la cámara
                cameraProvider.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )
            } catch (e: ExecutionException) {
                Toast.makeText(this, getString(R.string.scanner_failed, e.message), Toast.LENGTH_SHORT).show()
                finish()
            } catch (e: InterruptedException) {
                Toast.makeText(this, getString(R.string.scanner_failed, e.message), Toast.LENGTH_SHORT).show()
                finish()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /**
     * Procesa la imagen de la cámara para detectar códigos de barras
     */
    private fun processImageProxy(imageProxy: ImageProxy) {
        // Evitar procesar múltiples imágenes simultáneamente
        if (isProcessing) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val image = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees
        )

        isProcessing = true
        barcodeScanner.process(image)
            .addOnSuccessListener { barcodes ->
                if (barcodes.isNotEmpty() && !isFinishing) {
                    // Obtener el primer código de barras detectado
                    val barcodeValue = barcodes[0].rawValue

                    if (!barcodeValue.isNullOrEmpty()) {
                        // Retornar el resultado al MainActivity
                        val resultIntent = Intent()
                        resultIntent.putExtra("barcode_number", barcodeValue)
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    }
                }
                isProcessing = false
                imageProxy.close()
            }
            .addOnFailureListener {
                isProcessing = false
                imageProxy.close()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::barcodeScanner.isInitialized) barcodeScanner.close()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
    }
}
