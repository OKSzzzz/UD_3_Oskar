package com.example.reproductorvideo

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class MainActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null

    // Estado que se conserva al girar la pantalla
    private var indice = 0
    private var posicion = 0L
    private var reproducir = true // true: empieza solo al abrir la app

    private lateinit var playerView: PlayerView
    private lateinit var tvVideo: TextView
    private lateinit var tvEstado: TextView
    private lateinit var tvError: TextView
    private lateinit var panelError: View
    private lateinit var btnAnterior: Button
    private lateinit var btnSiguiente: Button

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            Log.d(TAG, "Estado: ${nombreEstado(playbackState)}")
            actualizarPantalla()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            Log.d(TAG, "Vídeo: ${mediaItem?.mediaMetadata?.title}")
            actualizarPantalla()
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Error: ${error.errorCodeName}", error)
        }

        // También avisa (con null) cuando el error desaparece
        override fun onPlayerErrorChanged(error: PlaybackException?) {
            actualizarPantalla()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState != null) {
            indice = savedInstanceState.getInt("indice")
            posicion = savedInstanceState.getLong("posicion")
            reproducir = savedInstanceState.getBoolean("reproducir")
        }

        playerView = findViewById(R.id.playerView)
        tvVideo = findViewById(R.id.tvVideo)
        tvEstado = findViewById(R.id.tvEstado)
        tvError = findViewById(R.id.tvError)
        panelError = findViewById(R.id.panelError)
        btnAnterior = findViewById(R.id.btnAnterior)
        btnSiguiente = findViewById(R.id.btnSiguiente)

        btnAnterior.setOnClickListener {
            player?.seekToPreviousMediaItem()
            prepararSiParado()
        }
        btnSiguiente.setOnClickListener {
            player?.seekToNextMediaItem()
            prepararSiParado()
        }
        findViewById<Button>(R.id.btnReintentar).setOnClickListener {
            prepararSiParado()
            player?.play()
        }
    }

    override fun onStart() {
        super.onStart()
        crearPlayer()
    }

    override fun onPause() {
        super.onPause()
        guardarPosicion()
    }

    override fun onStop() {
        super.onStop()
        guardarPosicion()
        liberarPlayer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("indice", indice)
        outState.putLong("posicion", posicion)
        outState.putBoolean("reproducir", reproducir)
    }

    // ---------- Reproductor ----------

    private fun crearPlayer() {
        val nuevo = ExoPlayer.Builder(this).build()
        player = nuevo
        playerView.player = nuevo
        Log.d(TAG, "Estado: ${nombreEstado(nuevo.playbackState)} (inicial)")

        nuevo.addListener(listener)
        nuevo.setMediaItems(crearLista(), indice, posicion)
        nuevo.playWhenReady = reproducir
        nuevo.prepare()
        actualizarPantalla()
    }

    private fun crearLista(): List<MediaItem> {
        val subtitulos = MediaItem.SubtitleConfiguration
            .Builder(Uri.parse("asset:///subtitulos.vtt"))
            .setMimeType(MimeTypes.TEXT_VTT)
            .setLanguage("es")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT) // Activados al empezar
            .build()

        val local = MediaItem.Builder()
            .setUri(Uri.parse("android.resource://$packageName/${R.raw.video_prueba}"))
            .setSubtitleConfigurations(listOf(subtitulos))
            .setMediaMetadata(titulo(R.string.titulo_local))
            .build()

        val red = MediaItem.Builder()
            .setUri(getString(R.string.url_video_red))
            .setMediaMetadata(titulo(R.string.titulo_red))
            .build()

        return listOf(local, red)
    }

    private fun titulo(texto: Int): MediaMetadata =
        MediaMetadata.Builder().setTitle(getString(texto)).build()

    // Tras un error, ExoPlayer queda en STATE_IDLE y hay que volver a prepararlo.
    // Conserva la posición, así que sigue donde falló.
    private fun prepararSiParado() {
        val p = player ?: return
        if (p.playbackState == Player.STATE_IDLE) p.prepare()
    }

    private fun guardarPosicion() {
        val p = player ?: return
        indice = p.currentMediaItemIndex
        posicion = p.currentPosition
        reproducir = p.playWhenReady
    }

    private fun liberarPlayer() {
        playerView.player = null
        player?.removeListener(listener)
        player?.release()
        player = null
    }

    // ---------- Pantalla ----------

    private fun actualizarPantalla() {
        val p = player ?: return
        val error = p.playerError

        tvVideo.text = getString(
            R.string.info_video,
            p.currentMediaItemIndex + 1,
            p.mediaItemCount,
            p.currentMediaItem?.mediaMetadata?.title ?: ""
        )
        btnAnterior.isEnabled = p.hasPreviousMediaItem()
        btnSiguiente.isEnabled = p.hasNextMediaItem()

        tvEstado.setText(
            when {
                error != null -> R.string.estado_error
                p.playbackState == Player.STATE_BUFFERING -> R.string.estado_cargando
                p.playbackState == Player.STATE_READY -> R.string.estado_listo
                p.playbackState == Player.STATE_ENDED -> R.string.estado_terminado
                else -> R.string.estado_parado
            }
        )

        panelError.visibility = if (error != null) View.VISIBLE else View.GONE
        if (error != null) tvError.setText(mensajeError(error))
    }

    private fun mensajeError(error: PlaybackException): Int = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> R.string.error_conexion

        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> R.string.error_servidor
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> R.string.error_no_encontrado

        // 3xxx: error al leer el archivo. 4xxx: error al decodificarlo.
        in 3000..4999 -> R.string.error_formato
        else -> R.string.error_generico
    }

    private fun nombreEstado(estado: Int): String = when (estado) {
        Player.STATE_IDLE -> "STATE_IDLE"
        Player.STATE_BUFFERING -> "STATE_BUFFERING"
        Player.STATE_READY -> "STATE_READY"
        Player.STATE_ENDED -> "STATE_ENDED"
        else -> "desconocido"
    }

    companion object {
        private const val TAG = "E3Video"
    }
}
