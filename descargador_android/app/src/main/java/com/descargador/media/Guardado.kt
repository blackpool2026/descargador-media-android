package com.descargador.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File

/** Mueve el archivo terminado a su destino final: Descargas/DescargadorMedia o la carpeta elegida. */
object Guardado {
    fun mime(nombre: String): String = when (nombre.substringAfterLast('.', "").lowercase()) {
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "opus", "ogg" -> "audio/ogg"
        else -> "application/octet-stream"
    }

    /** Devuelve la dirección (uri) del archivo guardado. Lanza excepción si no se pudo. */
    fun guardar(ctx: Context, archivo: File, destino: String): String {
        val tipo = mime(archivo.name)
        if (destino.isNotBlank()) {
            val carpeta = DocumentFile.fromTreeUri(ctx, Uri.parse(destino))
            if (carpeta != null && carpeta.canWrite()) {
                val doc = carpeta.createFile(tipo, archivo.name)
                    ?: throw IllegalStateException("No se pudo crear el archivo en la carpeta elegida.")
                ctx.contentResolver.openOutputStream(doc.uri)?.use { salida -> archivo.inputStream().use { it.copyTo(salida) } }
                    ?: throw IllegalStateException("No se pudo escribir en la carpeta elegida.")
                return doc.uri.toString()
            }
            // Si la carpeta elegida ya no es accesible, se usa Descargas para no perder el archivo.
        }
        val valores = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, archivo.name)
            put(MediaStore.MediaColumns.MIME_TYPE, tipo)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DescargadorMedia")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores)
            ?: throw IllegalStateException("No se pudo crear el archivo en Descargas.")
        try {
            resolver.openOutputStream(uri)?.use { salida -> archivo.inputStream().use { it.copyTo(salida) } }
                ?: throw IllegalStateException("No se pudo escribir en Descargas.")
            val listo = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, listo, null, null)
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri.toString()
    }
}
