package com.example.editorfotos

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val TAG = "E5Editor"
private const val LADO_MAXIMO = 1080

enum class Formato(val nombre: String, val extension: String, val mime: String) {
    JPEG("JPEG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WebP", "webp", "image/webp");

    @Suppress("DEPRECATION")
    fun compresor(): Bitmap.CompressFormat = when (this) {
        JPEG -> Bitmap.CompressFormat.JPEG
        PNG -> Bitmap.CompressFormat.PNG
        WEBP ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
    }
}

data class Resultado(val formato: Formato, val calidad: Int, val kb: Double, val ms: Double)

// ---------- Carga ----------

/** Potencia de 2 con la que el lado mayor queda por debajo de 1080 px. */
fun calcularInSampleSize(ancho: Int, alto: Int): Int {
    val mayor = maxOf(ancho, alto)
    var muestra = 1
    // Se redondea hacia arriba para no pasarse por un píxel
    while ((mayor + muestra - 1) / muestra >= LADO_MAXIMO) muestra *= 2
    return muestra
}

fun cargarReducida(resolver: ContentResolver, uri: Uri): Bitmap {
    // 1ª lectura: solo las medidas, sin reservar memoria para los píxeles
    val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    abrir(resolver, uri).use { BitmapFactory.decodeStream(it, null, opciones) }
    val ancho = opciones.outWidth
    val alto = opciones.outHeight
    if (ancho <= 0 || alto <= 0) throw IOException("No es una imagen válida")

    // 2ª lectura: la imagen ya reducida
    opciones.inJustDecodeBounds = false
    opciones.inSampleSize = calcularInSampleSize(ancho, alto)
    val bitmap = abrir(resolver, uri).use { BitmapFactory.decodeStream(it, null, opciones) }
        ?: throw IOException("No se ha podido decodificar")

    Log.d(
        TAG,
        "Original ${ancho}x$alto, inSampleSize=${opciones.inSampleSize}, " +
            "cargada ${bitmap.width}x${bitmap.height}"
    )

    // Muchas cámaras guardan la foto tumbada y anotan el giro en los datos EXIF
    val giro = abrir(resolver, uri).use { ExifInterface(it).rotationDegrees }
    return rotar(bitmap, giro)
}

private fun abrir(resolver: ContentResolver, uri: Uri) =
    resolver.openInputStream(uri) ?: throw IOException("No se puede abrir $uri")

// ---------- Edición ----------

fun rotar(bitmap: Bitmap, grados: Int): Bitmap {
    if (grados == 0) return bitmap
    val matriz = Matrix().apply { postRotate(grados.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matriz, true)
}

/** brillo: -100..100 (0 = igual). contraste: 0..2 (1 = igual). */
fun crearFiltro(grises: Boolean, brillo: Float, contraste: Float): ColorMatrixColorFilter {
    val matriz = ColorMatrix()
    if (grises) matriz.setSaturation(0f)

    // El contraste multiplica alrededor del gris medio (127,5) y el brillo suma
    val t = (1 - contraste) * 127.5f + brillo
    matriz.postConcat(
        ColorMatrix(
            floatArrayOf(
                contraste, 0f, 0f, 0f, t,
                0f, contraste, 0f, 0f, t,
                0f, 0f, contraste, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    return ColorMatrixColorFilter(matriz)
}

/** Aplica el filtro a los píxeles. En pantalla solo se aplica al ImageView. */
fun aplicarFiltro(original: Bitmap, filtro: ColorMatrixColorFilter): Bitmap {
    val copia = Bitmap.createBitmap(original.width, original.height, Bitmap.Config.ARGB_8888)
    copia.setHasAlpha(original.hasAlpha())
    Canvas(copia).drawBitmap(original, 0f, 0f, Paint().apply { colorFilter = filtro })
    return copia
}

// ---------- Compresión ----------

fun comprimir(bitmap: Bitmap, formato: Formato, calidad: Int): ByteArray {
    // JPEG no admite transparencia: sin este fondo blanco saldría negro
    val origen = if (formato == Formato.JPEG && bitmap.hasAlpha()) sobreBlanco(bitmap) else bitmap
    val salida = ByteArrayOutputStream()
    // PNG no pierde calidad, así que ignora el valor de calidad
    if (!origen.compress(formato.compresor(), calidad, salida)) {
        throw IOException("No se ha podido comprimir")
    }
    return salida.toByteArray()
}

private fun sobreBlanco(bitmap: Bitmap): Bitmap {
    val copia = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
    Canvas(copia).apply {
        drawColor(Color.WHITE)
        drawBitmap(bitmap, 0f, 0f, null)
    }
    return copia
}

fun medir(bitmap: Bitmap, formato: Formato, calidad: Int): Resultado {
    val inicio = System.nanoTime()
    val bytes = comprimir(bitmap, formato, calidad)
    val ms = (System.nanoTime() - inicio) / 1_000_000.0
    return Resultado(formato, calidad, bytes.size / 1024.0, ms)
}

// ---------- Galería ----------

/** Guarda en Pictures/UD3 y devuelve el nombre del archivo. */
fun guardarEnGaleria(
    resolver: ContentResolver,
    bitmap: Bitmap,
    formato: Formato,
    calidad: Int
): String {
    val bytes = comprimir(bitmap, formato, calidad)
    val fecha = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val nombre = "foto_$fecha.${formato.extension}"

    val valores = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, nombre)
        put(MediaStore.Images.Media.MIME_TYPE, formato.mime)
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/UD3")
        // Oculta para otras apps hasta que termine de escribirse
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val coleccion = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val uri = resolver.insert(coleccion, valores) ?: throw IOException("MediaStore no responde")

    try {
        val salida = resolver.openOutputStream(uri) ?: throw IOException("No se puede escribir")
        salida.use { it.write(bytes) }
        valores.clear()
        valores.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, valores, null, null)
    } catch (e: Exception) {
        resolver.delete(uri, null, null) // No deja un archivo a medias
        throw e
    }
    return nombre
}
