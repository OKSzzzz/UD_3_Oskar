package com.example.listareproduccion

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private data class Pista(val titulo: String, val audio: Int)

    private val pistas = listOf(
        Pista("Pista uno", R.raw.pista1),
        Pista("Pista dos", R.raw.pista2),
        Pista("Pista tres", R.raw.pista3),
        Pista("Pista rota", R.raw.pista_rota) // Reto: archivo dañado
    )

    private var reproductor: MediaPlayer? = null
    private var preparado = false
    private var arrastrando = false
    private var erroresSeguidos = 0
    private var direccion = 1 // 1 = siguiente, -1 = anterior

    // Estado que se conserva al girar la pantalla
    private var indice = 0
    private var posicion = 0
    private var sonando = false

    private lateinit var tvPista: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var sbProgreso: SeekBar
    private lateinit var btnPlay: Button
    private lateinit var giroDisco: ObjectAnimator

    // Actualiza la barra cuatro veces por segundo
    private val handler = Handler(Looper.getMainLooper())
    private val actualizador = object : Runnable {
        override fun run() {
            if (preparado && !arrastrando) {
                mostrarProgreso(reproductor?.currentPosition ?: 0)
            }
            handler.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        volumeControlStream = AudioManager.STREAM_MUSIC

        if (savedInstanceState != null) {
            indice = savedInstanceState.getInt("indice")
            posicion = savedInstanceState.getInt("posicion")
            sonando = savedInstanceState.getBoolean("sonando")
        }

        tvPista = findViewById(R.id.tvPista)
        tvTiempo = findViewById(R.id.tvTiempo)
        sbProgreso = findViewById(R.id.sbProgreso)
        btnPlay = findViewById(R.id.btnPlay)

        val disco = findViewById<View>(R.id.ivDisco)
        giroDisco = ObjectAnimator.ofFloat(disco, View.ROTATION, 0f, 360f).apply {
            duration = 4000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
        }

        btnPlay.setOnClickListener { alternarPlay() }
        findViewById<Button>(R.id.btnAnterior).setOnClickListener { cambiarPista(-1) }
        findViewById<Button>(R.id.btnSiguiente).setOnClickListener { cambiarPista(1) }

        sbProgreso.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) mostrarTiempo(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                arrastrando = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                arrastrando = false
                if (preparado) reproductor?.seekTo(seekBar.progress)
            }
        })
    }

    override fun onStart() {
        super.onStart()
        cargarPista()
        handler.post(actualizador)
    }

    override fun onPause() {
        super.onPause()
        guardarPosicion()
    }

    override fun onStop() {
        super.onStop()
        guardarPosicion()
        handler.removeCallbacks(actualizador)
        liberarReproductor()
        actualizarEstado()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("indice", indice)
        outState.putInt("posicion", posicion)
        outState.putBoolean("sonando", sonando)
    }

    override fun onDestroy() {
        super.onDestroy()
        giroDisco.cancel()
    }

    // ---------- Reproducción ----------

    private fun cargarPista() {
        liberarReproductor()
        val pista = pistas[indice]
        tvPista.text = getString(R.string.info_pista, indice + 1, pistas.size, pista.titulo)
        sbProgreso.max = 0
        mostrarProgreso(0)
        actualizarEstado()

        val nuevo = MediaPlayer()
        reproductor = nuevo

        nuevo.setOnPreparedListener {
            preparado = true
            erroresSeguidos = 0
            sbProgreso.max = it.duration
            it.seekTo(posicion)
            mostrarProgreso(posicion)
            if (sonando) it.start()
            actualizarEstado()
        }
        nuevo.setOnCompletionListener { cambiarPista(1) }
        nuevo.setOnErrorListener { _, _, _ ->
            saltarPistaRota()
            true // Error tratado: no se llama a onCompletion
        }

        try {
            resources.openRawResourceFd(pista.audio).use {
                nuevo.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            nuevo.prepareAsync()
        } catch (e: Exception) {
            // Un archivo dañado también puede fallar aquí
            saltarPistaRota()
        }
    }

    private fun cambiarPista(paso: Int) {
        direccion = paso
        // Sumar el tamaño evita índices negativos: la lista es circular
        indice = (indice + paso + pistas.size) % pistas.size
        posicion = 0
        cargarPista()
    }

    private fun saltarPistaRota() {
        val aviso = getString(R.string.pista_error, pistas[indice].titulo)
        Toast.makeText(this, aviso, Toast.LENGTH_SHORT).show()
        erroresSeguidos++
        if (erroresSeguidos >= pistas.size) {
            // Fallan todas: se para para no entrar en un bucle infinito
            sonando = false
            liberarReproductor()
            actualizarEstado()
        } else {
            cambiarPista(direccion)
        }
    }

    private fun alternarPlay() {
        sonando = !sonando
        if (reproductor == null) {
            cargarPista()
        } else if (preparado) {
            if (sonando) reproductor?.start() else reproductor?.pause()
        }
        actualizarEstado()
    }

    private fun guardarPosicion() {
        if (preparado) posicion = reproductor?.currentPosition ?: 0
    }

    private fun liberarReproductor() {
        preparado = false
        reproductor?.release()
        reproductor = null
    }

    // ---------- Pantalla ----------

    private fun actualizarEstado() {
        btnPlay.setText(if (sonando) R.string.pausa else R.string.play)
        if (preparado && sonando) {
            if (giroDisco.isStarted) giroDisco.resume() else giroDisco.start()
        } else {
            giroDisco.pause()
        }
    }

    private fun mostrarProgreso(ms: Int) {
        sbProgreso.progress = ms
        mostrarTiempo(ms)
    }

    private fun mostrarTiempo(ms: Int) {
        tvTiempo.text = getString(R.string.tiempo, formatear(ms), formatear(sbProgreso.max))
    }

    // 12000 ms -> 0:12
    private fun formatear(ms: Int): String {
        val segundos = ms / 1000
        return "%d:%02d".format(segundos / 60, segundos % 60)
    }
}
