package com.descargador.media

import java.util.Locale

/** Estados de una descarga. */
enum class Estado(val texto: String) {
    EN_COLA("En cola"),
    DESCARGANDO("Descargando"),
    PROCESANDO("Procesando"),
    PAUSADO("Pausado"),
    COMPLETADO("Completado"),
    ERROR("Error"),
    CANCELADO("Cancelado");

    val activo get() = this == DESCARGANDO || this == PROCESANDO
    val finalizado get() = this == COMPLETADO || this == CANCELADO
}

/** Una calidad que el usuario puede elegir. altura = 0 significa "la mejor disponible". */
data class Opcion(
    val etiqueta: String,
    val esAudio: Boolean,
    val altura: Int = 0,
    val kbps: Int = 0,
    val pesoBytes: Long = 0L,
    val aproximado: Boolean = true,
    /** Formato exacto de la página que corresponde a esta calidad (así se descarga justo lo que se eligió). */
    val formatoId: String = "",
    /** true si ese formato ya trae el audio incluido (no hay que unirle otro). */
    val conAudio: Boolean = false,
) {
    val textoPeso get() = if (pesoBytes <= 0) "peso desconocido" else (if (aproximado) "≈ " else "") + Formato.peso(pesoBytes)
}

data class InfoVideo(
    val url: String,
    val titulo: String,
    val autor: String,
    val duracionSeg: Long,
    val miniatura: String,
    val opcionesVideo: List<Opcion>,
    /** Archivo con la información ya leída; así la descarga no tiene que volver a pedirla a la página. */
    val infoArchivo: String = "",
)

data class Tarea(
    val id: String,
    val url: String,
    val titulo: String,
    val miniatura: String,
    val esAudio: Boolean,
    val altura: Int,
    val kbps: Int,
    val formatoAudio: String,
    val estado: Estado = Estado.EN_COLA,
    val progreso: Float = 0f,
    val etaSeg: Long = 0L,
    val mensaje: String = "",
    val archivo: String = "",
    val uriFinal: String = "",
    val infoArchivo: String = "",
    val formatoId: String = "",
    val conAudio: Boolean = false,
)

object Formato {
    fun peso(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val unidades = arrayOf("B", "KB", "MB", "GB", "TB")
        var valor = bytes.toDouble()
        var i = 0
        while (valor >= 1024 && i < unidades.size - 1) { valor /= 1024; i++ }
        return if (i == 0) "${bytes} B" else String.format(Locale.US, if (valor >= 100) "%.0f %s" else "%.1f %s", valor, unidades[i])
    }

    fun duracion(seg: Long): String {
        if (seg <= 0) return "—"
        val h = seg / 3600; val m = (seg % 3600) / 60; val s = seg % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun eta(seg: Long): String = when {
        seg <= 0 -> "—"
        seg < 60 -> "$seg s"
        seg < 3600 -> "${seg / 60} min ${seg % 60} s"
        else -> "${seg / 3600} h ${(seg % 3600) / 60} min"
    }
}
