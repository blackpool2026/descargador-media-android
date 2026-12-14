package com.descargador.media

import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Obtiene la información de un enlace y arma la lista de calidades (de menor a mayor). */
object Analisis {
    private val REGEX_URL = Regex("""https?://[^\s<>"']+""")

    /** Del texto que llega al "Compartir" (a veces "Título https://...") saca solo el enlace. */
    fun extraerUrl(texto: String?): String? =
        texto?.let { REGEX_URL.find(it)?.value?.trimEnd('.', ',', ')', ']', '!') }

    suspend fun analizar(url: String): Result<InfoVideo> = withContext(Dispatchers.IO) {
        runCatching {
            Motor.listo.first { it }
            Motor.error?.let { throw IllegalStateException(it) }
            val req = YoutubeDLRequest(url)
            req.addOption("--dump-single-json")
            req.addOption("--no-playlist")
            req.addOption("--no-warnings")
            Motor.preparar(req, url)
            val salida = YoutubeDL.getInstance().execute(req).out
            val inicio = salida.indexOf('{')
            if (inicio < 0) throw IllegalStateException("No se pudo leer la información del video.")
            interpretar(url, JSONObject(salida.substring(inicio)))
        }
    }

    internal fun interpretar(url: String, json: JSONObject): InfoVideo {
        val duracion = json.optLong("duration", 0L)
        val formatos = json.optJSONArray("formats")

        data class F(val altura: Int, val soloVideo: Boolean, val peso: Long, val exacto: Boolean)

        val videos = mutableListOf<F>()
        var mejorAudio = 0L
        if (formatos != null) {
            for (i in 0 until formatos.length()) {
                val f = formatos.optJSONObject(i) ?: continue
                val vcodec = f.optString("vcodec", "unknown")
                val acodec = f.optString("acodec", "unknown")
                val altura = f.optInt("height", 0)
                var peso = f.optLong("filesize", 0L)
                var exacto = peso > 0
                if (peso <= 0) peso = f.optLong("filesize_approx", 0L)
                if (peso <= 0 && duracion > 0) {
                    val tbr = f.optDouble("tbr", 0.0)
                    if (tbr > 0) peso = (tbr * duracion * 125).toLong()   // kbit/s → bytes
                }
                val tieneVideo = vcodec != "none" && altura > 0
                val tieneAudio = acodec != "none"
                if (tieneVideo) videos += F(altura, !tieneAudio, peso, exacto)
                else if (tieneAudio && peso > mejorAudio) mejorAudio = peso
            }
        }
        val porAltura = videos.groupBy { it.altura }.toSortedMap()
        val opciones = porAltura.map { (altura, lista) ->
            val mejor = lista.maxByOrNull { it.peso }!!
            val total = if (mejor.peso > 0) mejor.peso + (if (mejor.soloVideo) mejorAudio else 0L) else 0L
            Opcion("${altura}p", esAudio = false, altura = altura, pesoBytes = total, aproximado = !(mejor.exacto && (!mejor.soloVideo || mejorAudio > 0)))
        }.ifEmpty { listOf(Opcion("Mejor calidad", esAudio = false, altura = 0)) }

        return InfoVideo(
            url = json.optString("webpage_url", url).ifBlank { url },
            titulo = json.optString("title", "Video"),
            autor = json.optString("uploader", json.optString("channel", "")),
            duracionSeg = duracion,
            miniatura = json.optString("thumbnail", ""),
            opcionesVideo = opciones,
        )
    }

    /** Calidades de audio (de menor a mayor). El peso se calcula con la duración. */
    fun opcionesAudio(duracionSeg: Long, formato: String): List<Opcion> =
        listOf(128, 192, 320).map { kbps ->
            Opcion("$kbps kbps · ${formato.uppercase()}", esAudio = true, kbps = kbps, pesoBytes = duracionSeg * kbps * 125L)
        }

    fun explicarError(mensaje: String?): String {
        val m = (mensaje ?: "").lowercase()
        return when {
            "unsupported url" in m -> "Este enlace no es de un video compatible."
            "not a bot" in m || "confirm you" in m || "sign in" in m ->
                "YouTube pide comprobar que no eres un robot. Ve a Ajustes → Cuenta de YouTube e inicia sesión (mejor con una cuenta secundaria)."
            "private" in m || "login" in m -> "El video es privado o pide iniciar sesión."
            "unavailable" in m || "removed" in m -> "El video no está disponible."
            "network" in m || "timed out" in m || "unable to download" in m || "resolve" in m -> "No se pudo conectar. Revisa tu internet."
            "ffmpeg" in m -> "Falló la conversión con ffmpeg."
            else -> "No se pudo completar: " + (mensaje ?: "error desconocido").lineSequence().lastOrNull { it.isNotBlank() }.orEmpty().take(160)
        }
    }
}
