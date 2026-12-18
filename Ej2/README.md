# E2 · Lista de reproducción

Reproductor de música en Kotlin, con vistas XML y `MediaPlayer`.

## Funciones

- **Nivel 1:** barra de progreso que avanza, permite saltar y muestra el tiempo (`0:12 / 0:20`).
- **Nivel 2:** lista circular con Anterior/Siguiente, número y título de la pista, y paso automático.
- **Reto:** pista dañada avisada y saltada sin cerrar la app, disco que gira solo mientras suena, y pista, posición y estado conservados al girar la pantalla.

## ¿Qué pasa si `onError` devuelve `false`?

Significa que el error no se ha tratado, y `MediaPlayer` llama entonces a `onCompletion`.

En esta app, `onCompletion` pasa a la siguiente pista. Como `onError` ya salta la pista rota, con `false` se podría saltar dos veces y perder una pista buena. Por eso devuelve `true`: el error está tratado y no se llama a `onCompletion`.

Sin `OnErrorListener` ocurre lo mismo que con `false`.

## Cómo funciona

- **Progreso:** un `Handler` consulta `currentPosition` cada 250 ms. Mientras se arrastra la barra no se actualiza, y al soltarla se llama a `seekTo()`.
- **Lista circular:** `(indice + paso + total) % total`.
- **Pista rota:** se usa `prepareAsync()` con `OnErrorListener`, y un `try/catch` por si falla `setDataSource()`. Si fallan todas las pistas, la reproducción se detiene.
- **Disco:** un `ObjectAnimator` que se pausa y se reanuda con la música.
- **Giro de pantalla:** índice, posición y estado se guardan en `onSaveInstanceState()`.
- **Ciclo de vida:** `MediaPlayer` se crea en `onStart()` y se libera en `onStop()`.

## Audios

En `app/src/main/res/raw/`: `pista1.mp3`, `pista2.mp3`, `pista3.mp3` y `pista_rota.mp3` (archivo dañado a propósito).

## Imagen

![Imagen ejercicio 2](Ej2.png)
