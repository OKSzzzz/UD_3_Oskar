# E5 · Editor de fotos

Editor en Kotlin, con vistas XML.

## Funciones

- **Nivel 1:** selector de fotos del sistema, carga reducida (lado mayor menor de 1080 px) e interruptor de escala de grises.
- **Nivel 2:** `SeekBar` de brillo y de contraste, y botón para rotar 90°.
- **Reto:** comparación de KB y ms de JPEG, PNG y WebP según la calidad, y guardado en `Pictures/UD3` con `MediaStore`.

## Tabla de tamaños

Foto usada: PENDIENTE (medidas que muestra la app)

| Formato | Calidad | KB | ms |
|---|---|---|---|
| JPEG | 50 | PENDIENTE | PENDIENTE |
| WebP | 50 | PENDIENTE | PENDIENTE |
| JPEG | 80 | PENDIENTE | PENDIENTE |
| WebP | 80 | PENDIENTE | PENDIENTE |
| JPEG | 100 | PENDIENTE | PENDIENTE |
| WebP | 100 | PENDIENTE | PENDIENTE |
| PNG | - | PENDIENTE | PENDIENTE |

PNG no depende de la calidad, porque comprime sin pérdida.

## ¿Qué formato usaría?

- **Para una galería de fotos: WebP con pérdida, calidad 80.** Suele ocupar menos que JPEG con una calidad visual parecida, aunque tarda más en comprimir. Si las fotos se van a abrir en programas antiguos, usaría JPEG por compatibilidad. PNG no conviene: en fotos ocupa mucho más.
- **Para un icono con transparencia: PNG.** Conserva la transparencia y los bordes nítidos, y ocupa poco con colores planos. WebP sin pérdida también sirve y suele ocupar menos. JPEG no vale, porque no admite transparencia. En una app Android, un icono sencillo es mejor como `VectorDrawable`, que se ve nítido a cualquier tamaño.

## Cómo funciona

- **Carga reducida:** primero se leen solo las medidas con `inJustDecodeBounds` y después se decodifica con `inSampleSize`, una potencia de 2. Una foto de 4000×3000 usa `inSampleSize=4` y queda en 1000×750: 16 veces menos memoria.
- **Filtros:** una `ColorMatrix` combina grises, contraste y brillo. En pantalla se aplica al `ImageView`, y a los píxeles solo al comparar o guardar.
- **Orientación:** se leen los datos EXIF para que las fotos de la cámara no salgan tumbadas.
- **Permisos:** no hace falta ninguno. El selector solo da acceso a la foto elegida y, desde API 29, `MediaStore` permite guardar imágenes propias.
- **Giro de pantalla:** la foto se conserva en un `ViewModel`.

## Documentación consultada

- Selector de fotos: https://developer.android.com/training/data-storage/shared/photopicker
- Cargar imágenes grandes: https://developer.android.com/topic/performance/graphics/load-bitmap
- MediaStore: https://developer.android.com/training/data-storage/shared/media

## Imagen

![Ejercicio 5](Ej5.png)