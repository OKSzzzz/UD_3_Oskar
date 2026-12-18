# E4 · Grabadora de notas de voz

Grabadora en Kotlin, con vistas XML, `MediaRecorder` y `MediaPlayer`.

## Funciones

- **Nivel 1:** permiso `RECORD_AUDIO` pedido al pulsar Grabar, con una explicación si se denegó antes. Si se deniega, la app muestra un mensaje y sigue funcionando.
- **Nivel 2:** graba en `nota_AAAAMMDD_HHMMSS.m4a` (MPEG_4 + AAC), muestra nombre y tamaño en KB, y reproduce la última nota.
- **Reto:** cronómetro, medidor de nivel cada 100 ms, notas de menos de 1 segundo descartadas y parada al pasar a segundo plano.

## Ruta del archivo en el Device Explorer

Ruta vista:

```
PENDIENTE: pegar aquí la ruta copiada del Device Explorer
```

Las notas se guardan en `filesDir/notas`, el almacenamiento interno de la app. Es una carpeta privada: no necesita permiso de almacenamiento, otras apps no pueden leerla y se borra al desinstalar.

## Cómo funciona

- **Permiso:** `shouldShowRequestPermissionRationale()` indica si ya se denegó antes. En ese caso se muestra la explicación y después se vuelve a pedir.
- **Grabación:** `MediaRecorder` exige este orden: fuente, formato, codificador, archivo, `prepare()` y `start()`.
- **Medidor:** `maxAmplitude` da el valor máximo desde la última lectura (0 a 32767). Se convierte a decibelios, porque el oído percibe el volumen de forma logarítmica.
- **Notas cortas:** si duran menos de 1 segundo se borra el archivo. `stop()` puede lanzar `RuntimeException` si no hay audio válido, así que se captura.
- **Segundo plano:** en `onStop()` se detiene la grabación, y se guarda si dura 1 segundo o más.
- **Giro de pantalla:** con `configChanges` la actividad no se recrea, y la grabación no se corta.

## Documentación consultada

- MediaRecorder: https://developer.android.com/media/platform/mediarecorder
- Permisos: https://developer.android.com/training/permissions/requesting

## Imagen

![Ejercicio 4](Ej4.png)