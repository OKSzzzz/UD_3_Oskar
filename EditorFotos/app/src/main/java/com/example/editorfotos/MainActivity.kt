package com.example.editorfotos

import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Conserva la foto al girar la pantalla. */
class EditorViewModel : ViewModel() {
    var foto: Bitmap? = null
}

class MainActivity : AppCompatActivity() {

    private lateinit var datos: EditorViewModel
    private var trabajando = false

    private lateinit var ivFoto: ImageView
    private lateinit var tvMensaje: TextView
    private lateinit var swGrises: CompoundButton
    private lateinit var tvBrillo: TextView
    private lateinit var sbBrillo: SeekBar
    private lateinit var tvContraste: TextView
    private lateinit var sbContraste: SeekBar
    private lateinit var tvCalidad: TextView
    private lateinit var sbCalidad: SeekBar
    private lateinit var tvComparacion: TextView
    private lateinit var rgFormato: RadioGroup
    private lateinit var btnElegir: Button
    private lateinit var btnRotar: Button
    private lateinit var btnComparar: Button
    private lateinit var btnGuardar: Button

    private val selector =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) abrirFoto(uri) // null: se cerró sin elegir
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        datos = ViewModelProvider(this)[EditorViewModel::class.java]

        ivFoto = findViewById(R.id.ivFoto)
        tvMensaje = findViewById(R.id.tvMensaje)
        swGrises = findViewById(R.id.swGrises)
        tvBrillo = findViewById(R.id.tvBrillo)
        sbBrillo = findViewById(R.id.sbBrillo)
        tvContraste = findViewById(R.id.tvContraste)
        sbContraste = findViewById(R.id.sbContraste)
        tvCalidad = findViewById(R.id.tvCalidad)
        sbCalidad = findViewById(R.id.sbCalidad)
        tvComparacion = findViewById(R.id.tvComparacion)
        rgFormato = findViewById(R.id.rgFormato)
        btnElegir = findViewById(R.id.btnElegir)
        btnRotar = findViewById(R.id.btnRotar)
        btnComparar = findViewById(R.id.btnComparar)
        btnGuardar = findViewById(R.id.btnGuardar)

        btnElegir.setOnClickListener {
            selector.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        btnRotar.setOnClickListener {
            datos.foto = datos.foto?.let { rotar(it, 90) }
            mostrarFoto()
        }
        btnComparar.setOnClickListener { comparar() }
        btnGuardar.setOnClickListener { guardar() }

        swGrises.setOnCheckedChangeListener { _, _ -> mostrarAjustes() }
        sbBrillo.setOnSeekBarChangeListener(alCambiar { mostrarAjustes() })
        sbContraste.setOnSeekBarChangeListener(alCambiar { mostrarAjustes() })
        sbCalidad.setOnSeekBarChangeListener(alCambiar { mostrarAjustes() })

        mostrarFoto()
        mostrarAjustes()
    }

    // ---------- Acciones (en segundo plano para no bloquear la pantalla) ----------

    private fun abrirFoto(uri: Uri) = trabajar(R.string.msg_error_abrir) {
        datos.foto = withContext(Dispatchers.IO) { cargarReducida(contentResolver, uri) }
        tvComparacion.text = ""
        mostrarFoto()
    }

    private fun comparar() {
        val foto = datos.foto ?: return
        val filtro = filtroActual()
        val calidad = sbCalidad.progress
        trabajar(R.string.msg_error_guardar) {
            val resultados = withContext(Dispatchers.Default) {
                val editada = aplicarFiltro(foto, filtro)
                Formato.entries.map { medir(editada, it, calidad) }
            }
            // En Logcat salen como filas de tabla, listas para pegar en el README
            resultados.forEach {
                val textoCalidad = if (it.formato == Formato.PNG) "-" else "${it.calidad}"
                Log.d(
                    TAG,
                    "| %s | %s | %.1f | %.1f |".format(it.formato.nombre, textoCalidad, it.kb, it.ms)
                )
            }
            tvComparacion.text = resultados.joinToString("\n") {
                "%s: %.1f KB · %.1f ms".format(it.formato.nombre, it.kb, it.ms)
            }
        }
    }

    private fun guardar() {
        val foto = datos.foto ?: return
        val filtro = filtroActual()
        val calidad = sbCalidad.progress
        val formato = when (rgFormato.checkedRadioButtonId) {
            R.id.rbPng -> Formato.PNG
            R.id.rbWebp -> Formato.WEBP
            else -> Formato.JPEG
        }
        trabajar(R.string.msg_error_guardar) {
            val nombre = withContext(Dispatchers.IO) {
                guardarEnGaleria(contentResolver, aplicarFiltro(foto, filtro), formato, calidad)
            }
            tvMensaje.text = getString(R.string.msg_guardada, nombre)
        }
    }

    private fun trabajar(mensajeError: Int, accion: suspend () -> Unit) {
        lifecycleScope.launch {
            trabajando = true
            actualizarBotones()
            try {
                accion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error", e)
                tvMensaje.setText(mensajeError)
            } finally {
                trabajando = false
                actualizarBotones()
            }
        }
    }

    // ---------- Pantalla ----------

    private fun mostrarFoto() {
        val foto = datos.foto
        ivFoto.setImageBitmap(foto)
        if (foto != null) {
            tvMensaje.text = getString(R.string.msg_tamano, foto.width, foto.height)
        }
        actualizarBotones()
    }

    private fun mostrarAjustes() {
        tvBrillo.text = getString(R.string.brillo, sbBrillo.progress - 100)
        tvContraste.text = getString(R.string.contraste, sbContraste.progress)
        tvCalidad.text = getString(R.string.calidad, sbCalidad.progress)
        ivFoto.colorFilter = filtroActual()
    }

    private fun filtroActual(): ColorMatrixColorFilter = crearFiltro(
        grises = swGrises.isChecked,
        brillo = sbBrillo.progress - 100f,
        contraste = sbContraste.progress / 100f
    )

    private fun actualizarBotones() {
        val hayFoto = datos.foto != null && !trabajando
        btnElegir.isEnabled = !trabajando
        btnRotar.isEnabled = hayFoto
        btnComparar.isEnabled = hayFoto
        btnGuardar.isEnabled = hayFoto
    }

    private fun alCambiar(accion: () -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
            accion()
        }

        override fun onStartTrackingTouch(seekBar: SeekBar) {}
        override fun onStopTrackingTouch(seekBar: SeekBar) {}
    }
}
