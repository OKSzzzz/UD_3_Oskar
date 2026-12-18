package com.example.sonidos

import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Bundle
import android.widget.Button
import android.widget.CompoundButton
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    // Se crean en onStart() y se liberan en onStop()
    private var soundPool: SoundPool? = null
    private var musica: MediaPlayer? = null

    private var idTambor = 0
    private var idCampana = 0
    private var idLaser = 0

    // Se conservan al salir de la app o girar la pantalla
    private var musicaActiva = false
    private var posicionMusica = 0

    private lateinit var botonesEfectos: List<Button>
    private lateinit var btnMusica: Button
    private lateinit var sbVolumen: SeekBar
    private lateinit var tvVolumen: TextView
    private lateinit var sbVelocidad: SeekBar
    private lateinit var tvVelocidad: TextView
    private lateinit var swSilencio: CompoundButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Las teclas de volumen controlan el volumen multimedia
        volumeControlStream = AudioManager.STREAM_MUSIC

        musicaActiva = savedInstanceState?.getBoolean(CLAVE_ACTIVA) ?: false
        posicionMusica = savedInstanceState?.getInt(CLAVE_POSICION) ?: 0

        val btnTambor = findViewById<Button>(R.id.btnTambor)
        val btnCampana = findViewById<Button>(R.id.btnCampana)
        val btnLaser = findViewById<Button>(R.id.btnLaser)
        botonesEfectos = listOf(btnTambor, btnCampana, btnLaser)
        btnMusica = findViewById(R.id.btnMusica)
        sbVolumen = findViewById(R.id.sbVolumen)
        tvVolumen = findViewById(R.id.tvVolumen)
        sbVelocidad = findViewById(R.id.sbVelocidad)
        tvVelocidad = findViewById(R.id.tvVelocidad)
        swSilencio = findViewById(R.id.swSilencio)

        btnTambor.setOnClickListener { reproducirEfecto(idTambor) }
        btnCampana.setOnClickListener { reproducirEfecto(idCampana) }
        btnLaser.setOnClickListener { reproducirEfecto(idLaser) }
        btnMusica.setOnClickListener { alternarMusica() }

        sbVolumen.setOnSeekBarChangeListener(alCambiar { aplicarVolumen() })
        sbVelocidad.setOnSeekBarChangeListener(alCambiar { mostrarVelocidad() })
        swSilencio.setOnCheckedChangeListener { _, _ -> aplicarVolumen() }
    }

    override fun onStart() {
        super.onStart()
        crearSoundPool()
        crearMusica()
        aplicarVolumen()
        mostrarVelocidad()
    }

    override fun onPause() {
        super.onPause()
        posicionMusica = musica?.currentPosition ?: 0
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(CLAVE_ACTIVA, musicaActiva)
        outState.putInt(CLAVE_POSICION, posicionMusica)
    }

    override fun onStop() {
        super.onStop()
        soundPool?.release()
        soundPool = null
        musica?.release()
        musica = null
    }

    // ---------- Efectos (SoundPool) ----------

    private fun crearSoundPool() {
        // load() es asíncrono: los botones se activan cuando los 3 están listos
        botonesEfectos.forEach { it.isEnabled = false }
        var cargados = 0

        val atributos = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val pool = SoundPool.Builder()
            .setMaxStreams(MAX_STREAMS)
            .setAudioAttributes(atributos)
            .build()

        pool.setOnLoadCompleteListener { _, _, estado ->
            if (estado == 0) cargados++ // 0 = cargado correctamente
            if (cargados == botonesEfectos.size) {
                botonesEfectos.forEach { it.isEnabled = true }
            }
        }

        idTambor = pool.load(this, R.raw.efecto_tambor, 1)
        idCampana = pool.load(this, R.raw.efecto_beep, 1)
        idLaser = pool.load(this, R.raw.efecto_boing, 1)
        soundPool = pool
    }

    private fun reproducirEfecto(idSonido: Int) {
        if (swSilencio.isChecked) return
        // play(id, volIzq, volDer, prioridad, repeticiones, velocidad)
        soundPool?.play(idSonido, 1f, 1f, 1, 0, velocidad())
    }

    // La SeekBar va de 0 a 15: equivale a 0,5x - 2,0x en pasos de 0,1
    private fun velocidad(): Float = (5 + sbVelocidad.progress) / 10f

    private fun mostrarVelocidad() {
        tvVelocidad.text = getString(R.string.velocidad, velocidad())
    }

    // ---------- Música (MediaPlayer) ----------

    private fun crearMusica() {
        // create() ya llama a prepare()
        val reproductor = MediaPlayer.create(this, R.raw.pista1)
        if (reproductor != null) {
            reproductor.isLooping = true
            reproductor.seekTo(posicionMusica)
            if (musicaActiva) {
                reproductor.start()
            }
        }
        musica = reproductor
        actualizarBotonMusica()
    }

    private fun alternarMusica() {
        val reproductor = musica ?: return
        musicaActiva = !musicaActiva
        if (musicaActiva) reproductor.start() else reproductor.pause()
        actualizarBotonMusica()
    }

    private fun actualizarBotonMusica() {
        btnMusica.setText(if (musicaActiva) R.string.pausa else R.string.play)
    }

    private fun aplicarVolumen() {
        tvVolumen.text = getString(R.string.volumen, sbVolumen.progress)
        // setVolume() espera valores entre 0.0 y 1.0
        val volumen = if (swSilencio.isChecked) 0f else sbVolumen.progress / 100f
        musica?.setVolume(volumen, volumen)
    }

    // ---------- Utilidades ----------

    private fun alCambiar(accion: () -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
            accion()
        }
        override fun onStartTrackingTouch(seekBar: SeekBar) {}
        override fun onStopTrackingTouch(seekBar: SeekBar) {}
    }

    companion object {
        private const val MAX_STREAMS = 6
        private const val CLAVE_ACTIVA = "musicaActiva"
        private const val CLAVE_POSICION = "posicionMusica"
    }
}