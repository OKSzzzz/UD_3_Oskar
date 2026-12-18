package com.example.grabadoranotas

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10

class MainActivity : AppCompatActivity() {

    private var grabador: MediaRecorder? = null // Distinto de null: está grabando
    private var reproductor: MediaPlayer? = null
    private var archivoActual: File? = null
    private var ultimaNota: File? = null
    private var inicio = 0L

    private lateinit var tvCronometro: TextView
    private lateinit var pbNivel: ProgressBar
    private lateinit var btnGrabar: Button
    private lateinit var tvMensaje: TextView
    private lateinit var tvNota: TextView
    private lateinit var btnEscuchar: Button

    // Carpeta privada de la app: no necesita permiso de almacenamiento
    private val carpeta: File
        get() = File(filesDir, "notas").apply { mkdirs() }

    private val pedirPermiso =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) empezarGrabacion() else tvMensaje.setText(R.string.msg_sin_permiso)
        }

    // Cronómetro y medidor de nivel, cada 100 ms
    private val handler = Handler(Looper.getMainLooper())
    private val actualizador = object : Runnable {
        override fun run() {
            val g = grabador ?: return
            mostrarTiempo(SystemClock.elapsedRealtime() - inicio)
            pbNivel.progress = nivel(g.maxAmplitude)
            handler.postDelayed(this, 100)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvCronometro = findViewById(R.id.tvCronometro)
        pbNivel = findViewById(R.id.pbNivel)
        btnGrabar = findViewById(R.id.btnGrabar)
        tvMensaje = findViewById(R.id.tvMensaje)
        tvNota = findViewById(R.id.tvNota)
        btnEscuchar = findViewById(R.id.btnEscuchar)

        btnGrabar.setOnClickListener {
            if (grabador == null) comprobarPermiso() else detenerGrabacion()
        }
        btnEscuchar.setOnClickListener {
            if (reproductor == null) escuchar() else pararReproduccion()
        }

        // El nombre lleva la fecha, así que la última nota es la mayor
        ultimaNota = carpeta.listFiles()?.maxByOrNull { it.name }
        mostrarTiempo(0)
        actualizarPantalla()
    }

    // Al pasar a segundo plano se para todo. La nota se guarda si dura 1 s o más.
    override fun onStop() {
        super.onStop()
        detenerGrabacion()
        pararReproduccion()
    }

    // ---------- Permiso ----------

    private fun comprobarPermiso() {
        val permiso = Manifest.permission.RECORD_AUDIO
        when {
            ContextCompat.checkSelfPermission(this, permiso) ==
                PackageManager.PERMISSION_GRANTED -> empezarGrabacion()

            // true si el usuario ya lo denegó antes
            shouldShowRequestPermissionRationale(permiso) ->
                AlertDialog.Builder(this)
                    .setTitle(R.string.permiso_titulo)
                    .setMessage(R.string.permiso_explicacion)
                    .setPositiveButton(R.string.continuar) { _, _ -> pedirPermiso.launch(permiso) }
                    .setNegativeButton(R.string.ahora_no) { _, _ ->
                        tvMensaje.setText(R.string.msg_sin_permiso)
                    }
                    .show()

            else -> pedirPermiso.launch(permiso)
        }
    }

    // ---------- Grabación ----------

    private fun empezarGrabacion() {
        pararReproduccion()
        val fecha = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val archivo = File(carpeta, "nota_$fecha.m4a")
        val nuevo = crearGrabador()

        try {
            // El orden importa: fuente, formato, codificador, archivo, prepare, start
            nuevo.setAudioSource(MediaRecorder.AudioSource.MIC)
            nuevo.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            nuevo.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            nuevo.setAudioSamplingRate(44100)
            nuevo.setAudioEncodingBitRate(96000)
            nuevo.setOutputFile(archivo.absolutePath)
            nuevo.prepare()
            nuevo.start()
        } catch (e: Exception) {
            Log.e(TAG, "Error al empezar a grabar", e)
            nuevo.release()
            archivo.delete()
            tvMensaje.setText(R.string.msg_error_grabar)
            return
        }

        grabador = nuevo
        archivoActual = archivo
        inicio = SystemClock.elapsedRealtime()
        Log.d(TAG, "Grabando en ${archivo.absolutePath}")
        tvMensaje.setText(R.string.msg_grabando)
        actualizarPantalla()
        handler.post(actualizador)
    }

    @Suppress("DEPRECATION")
    private fun crearGrabador(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else MediaRecorder()

    private fun detenerGrabacion() {
        val g = grabador ?: return
        val archivo = archivoActual ?: return
        val duracion = SystemClock.elapsedRealtime() - inicio
        grabador = null
        archivoActual = null
        handler.removeCallbacks(actualizador)

        // stop() lanza RuntimeException si no llegó a grabarse audio válido
        val correcta = try {
            g.stop()
            true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Grabación sin datos válidos", e)
            false
        }
        g.release()

        when {
            duracion < DURACION_MINIMA -> {
                archivo.delete()
                tvMensaje.setText(R.string.msg_descartada)
            }
            !correcta -> {
                archivo.delete()
                tvMensaje.setText(R.string.msg_error_grabar)
            }
            else -> {
                ultimaNota = archivo
                tvMensaje.setText(R.string.msg_guardada)
            }
        }
        pbNivel.progress = 0
        actualizarPantalla()
    }

    // Pasa la amplitud (0-32767) a decibelios y de -60..0 dB a 0..100.
    // El oído percibe el volumen de forma logarítmica, no lineal.
    private fun nivel(amplitud: Int): Int {
        if (amplitud <= 0) return 0
        val db = 20 * log10(amplitud / 32767.0)
        return ((db + 60) / 60 * 100).toInt().coerceIn(0, 100)
    }

    // ---------- Reproducción ----------

    private fun escuchar() {
        val nota = ultimaNota ?: return
        val nuevo = MediaPlayer()
        try {
            nuevo.setDataSource(nota.absolutePath)
            nuevo.setOnCompletionListener { pararReproduccion() }
            nuevo.prepare()
            nuevo.start()
            reproductor = nuevo
        } catch (e: Exception) {
            Log.e(TAG, "Error al reproducir", e)
            nuevo.release()
            tvMensaje.setText(R.string.msg_error_escuchar)
        }
        actualizarPantalla()
    }

    private fun pararReproduccion() {
        reproductor?.release()
        reproductor = null
        actualizarPantalla()
    }

    // ---------- Pantalla ----------

    private fun actualizarPantalla() {
        val grabando = grabador != null
        btnGrabar.setText(if (grabando) R.string.detener else R.string.grabar)
        // Si la pantalla se apagara sola, la app pasaría a segundo plano
        btnGrabar.keepScreenOn = grabando

        btnEscuchar.setText(if (reproductor != null) R.string.parar else R.string.escuchar)
        btnEscuchar.isEnabled = !grabando && ultimaNota != null

        val nota = ultimaNota
        tvNota.text = if (nota == null) {
            getString(R.string.sin_notas)
        } else {
            getString(R.string.info_nota, nota.name, nota.length() / 1024.0)
        }
    }

    private fun mostrarTiempo(ms: Long) {
        val segundos = ms / 1000
        tvCronometro.text = "%02d:%02d".format(segundos / 60, segundos % 60)
    }

    companion object {
        private const val TAG = "E4Grabadora"
        private const val DURACION_MINIMA = 1000L
    }
}
