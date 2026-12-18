# E3 · Reproductor de vídeo

Reproductor en Kotlin, con vistas XML y Media3 (ExoPlayer).

## Funciones

- **Nivel 1:** `PlayerView` que reproduce `video_prueba.mp4` al abrir la app.
- **Nivel 2:** lista con un vídeo local y otro en red, botones Anterior/Siguiente y estado en español.
- **Reto:** subtítulos VTT en el vídeo local, mensaje de error comprensible con botón Reintentar, y posición conservada al girar la pantalla.

## Secuencia de estados en Logcat

Filtro usado: `tag:E3Video`

| Estado | Significado | Texto en pantalla |
|---|---|---|
| `STATE_IDLE` | Sin preparar, o detenido por un error | Parado / Error |
| `STATE_BUFFERING` | Cargando datos | Cargando… |
| `STATE_READY` | Puede reproducir | Listo |
| `STATE_ENDED` | Ha terminado la lista | Terminado |

Secuencia observada al abrir la app y dejar que termine la lista:

```
PENDIENTE: pegar aquí las líneas de Logcat
```

Secuencia observada sin conexión y después de pulsar Reintentar:

```
PENDIENTE: pegar aquí las líneas de Logcat
```

`STATE_READY` no significa que el vídeo se esté moviendo: también está en ese estado cuando está en pausa. Para saberlo se usa `isPlaying`.

## Cómo funciona

- **Lista:** `setMediaItems()` recibe los dos vídeos, y ExoPlayer pasa solo del primero al segundo. Por eso `STATE_ENDED` solo aparece al final de la lista.
- **Subtítulos:** `assets/subtitulos.vtt` se añade al vídeo local con `SubtitleConfiguration`.
- **Errores:** según `errorCode` se muestra un mensaje u otro. Tras un error el reproductor queda en `STATE_IDLE`, y Reintentar llama a `prepare()`, que continúa en la misma posición.
- **Giro de pantalla:** índice, posición y `playWhenReady` se guardan en `onSaveInstanceState()`.
- **Ciclo de vida:** ExoPlayer se crea en `onStart()` y se libera en `onStop()`.

## Documentación consultada

- Media3 ExoPlayer: https://developer.android.com/media/media3/exoplayer
- Eventos del reproductor: https://developer.android.com/media/media3/exoplayer/listening-to-player-events


## Imagen

![Ejercicio 3](Ej3.png)
