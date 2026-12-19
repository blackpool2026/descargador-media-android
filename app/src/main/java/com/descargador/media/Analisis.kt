package com.descargador.media

import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/** Obtiene la información de un enlace y arma la lista de calidades (de menor a mayor). */
object Analisis {
    private val REGEX_URL = Regex("""https?://[^\s<>"']+""")

    /** Del texto que llega al "Compartir" (a veces "Título https://...") saca solo el enlace. */
    fun extraerUrl(texto: String?): String? =
        texto?.let { REGEX_URL.find(it)?.value?.trimEnd('.', ',', ')', ']', '!') }

    // ------------------------------------------------------------------ lectura adelantada

    private class Entrada(val trabajo: Deferred<Result<InfoVideo>>, val creada: Long = System.currentTimeMillis())

    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<String, Entrada>()
    private const val VIGENCIA_MS = 20 * 60 * 1000L

    private val DOMINIOS = listOf(
        "youtube.com", "youtu.be", "facebook.com", "fb.watch", "tiktok.com", "instagram.com", "twitter.com", "x.com",
        "pornhub.com", "xnxx.com", "xvideos.com", "vimeo.com", "reddit.com", "dailymotion.com", "twitch.tv",
    )

    /** true si el enlace es de una página de videos conocida (solo esas se leen por adelantado). */
    fun pareceVideo(url: String): Boolean {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return false
        return DOMINIOS.any { host == it || host.endsWith(".$it") }
    }

    private fun vigente(url: String): Entrada? {
        val e = cache[url] ?: return null
        if (System.currentTimeMillis() - e.creada > VIGENCIA_MS) { cache.remove(url, e); return null }
        return e
    }

    /** Empieza a leer el enlace ya, sin esperar a que el usuario elija nada. Si se pide el mismo enlace, el resultado ya está. */
    fun precargar(url: String): Deferred<Result<InfoVideo>> {
        vigente(url)?.let { return it.trabajo }
        if (cache.size > 12) cache.entries.removeIf { it.value.trabajo.isCompleted }
        val trabajo = ambito.async { analizar(url) }
        val entrada = Entrada(trabajo)
        cache[url] = entrada
        ambito.launch { if (trabajo.await().isFailure) cache.remove(url, entrada) }   // un fallo no se guarda: se reintenta
        return trabajo
    }

    suspend fun obtener(url: String): Result<InfoVideo> = precargar(url).await()

    /** Para las descargas directas: usa la lectura adelantada si existe; si no, lee el enlace con el proceso de esa descarga. */
    suspend fun obtenerRapido(url: String, procesoId: String): Result<InfoVideo> =
        vigente(url)?.trabajo?.await() ?: analizar(url, procesoId)

    // ------------------------------------------------------------------ lectura

    suspend fun analizar(url: String, procesoId: String? = null): Result<InfoVideo> = withContext(Dispatchers.IO) {
        runCatching {
            Motor.listo.first { it }
            Motor.error?.let { throw IllegalStateException(it) }
            val req = YoutubeDLRequest(url)
            req.addOption("--dump-single-json")
            req.addOption("--no-playlist")
            req.addOption("--no-warnings")
            Motor.preparar(req, url)
            val salida = Motor.ocupado { YoutubeDL.getInstance().execute(request = req, processId = procesoId).out }
            val inicio = salida.indexOf('{')
            val fin = salida.lastIndexOf('}')
            if (inicio < 0 || fin <= inicio) throw IllegalStateException("No se pudo leer la información del video.")
            val texto = salida.substring(inicio, fin + 1)
            interpretar(url, JSONObject(texto)).copy(infoArchivo = guardarInfo(texto))
        }
    }

    /** Guarda lo leído para que la descarga lo reutilice (--load-info-json) y no repita la consulta a la página. */
    private fun guardarInfo(texto: String): String = try {
        val dir = File(Motor.contexto.filesDir, "info").apply { mkdirs() }
        val f = File(dir, UUID.randomUUID().toString() + ".json")
        f.writeText(texto)
        f.absolutePath
    } catch (_: Throwable) { "" }

    /** Escoge la calidad que más se parece a la favorita entre las que ofrece el video. */
    fun elegirOpcion(info: InfoVideo, audio: Boolean, altura: Int, kbps: Int, formatoAudio: String): Opcion {
        if (audio) {
            val ops = opcionesAudio(info.duracionSeg, formatoAudio)
            return ops.minByOrNull { abs(it.kbps - kbps) } ?: ops.last()
        }
        val ops = info.opcionesVideo
        if (altura <= 0) return ops.last()
        return ops.lastOrNull { it.altura in 1..altura } ?: ops.first()
    }

    internal fun interpretar(url: String, json: JSONObject): InfoVideo {
        val duracion = json.optLong("duration", 0L)
        val formatos = json.optJSONArray("formats")

        data class F(
            val lado: Int, val etiqueta: String, val id: String, val soloVideo: Boolean, val peso: Long, val exacto: Boolean, val avc: Boolean,
        )

        val videos = mutableListOf<F>()
        var mejorAudio = 0L
        if (formatos != null) {
            for (i in 0 until formatos.length()) {
                val f = formatos.optJSONObject(i) ?: continue
                val vcodec = f.optString("vcodec", "unknown")
                val acodec = f.optString("acodec", "unknown")
                val id = f.optString("format_id", "")
                val alto = f.optInt("height", 0)
                val ancho = f.optInt("width", 0)
                // La calidad ("720p") es el lado corto: en un video vertical (reels, TikTok) la altura real es mucho mayor.
                var lado = if (alto > 0 && ancho > 0) minOf(alto, ancho) else alto
                var etiqueta = ""
                if (lado <= 0 && vcodec != "none") {
                    // Facebook y otras páginas a veces no dicen la altura: se deduce de la nota ("720p") o del nombre (hd/sd).
                    val nota = f.optString("format_note", "") + " " + f.optString("resolution", "") + " " + f.optString("format", "")
                    val m = Regex("""(\d{3,4})p""").find(nota)
                    val x = Regex("""(\d{3,4})x(\d{3,4})""").find(nota)
                    when {
                        m != null -> lado = m.groupValues[1].toInt()
                        x != null -> lado = minOf(x.groupValues[1].toInt(), x.groupValues[2].toInt())
                        id.contains("hd", true) || nota.contains("hd", true) -> { lado = 720; etiqueta = "HD" }
                        id.contains("sd", true) || nota.contains("sd", true) -> { lado = 360; etiqueta = "SD" }
                    }
                }
                var peso = f.optLong("filesize", 0L)
                val exacto = peso > 0
                if (peso <= 0) peso = f.optLong("filesize_approx", 0L)
                if (peso <= 0 && duracion > 0) {
                    val tbr = f.optDouble("tbr", 0.0)
                    if (tbr > 0) peso = (tbr * duracion * 125).toLong()   // kbit/s → bytes
                }
                val tieneVideo = vcodec != "none" && lado > 0
                val tieneAudio = acodec != "none"
                if (tieneVideo) videos += F(lado, etiqueta, id, !tieneAudio, peso, exacto, vcodec.startsWith("avc"))
                else if (vcodec == "none" && tieneAudio && peso > mejorAudio) mejorAudio = peso
            }
        }
        val porLado = videos.groupBy { it.lado }.toSortedMap()
        val opciones = porLado.map { (lado, lista) ->
            // Dentro de cada calidad: se prefiere H.264 (suena y se ve en todos los teléfonos) y, si no, el más pesado.
            val mejor = lista.sortedWith(compareBy<F>({ !it.avc }, { -it.peso })).first()
            val total = if (mejor.peso > 0) mejor.peso + (if (mejor.soloVideo) mejorAudio else 0L) else 0L
            Opcion(
                mejor.etiqueta.ifBlank { "${lado}p" }, esAudio = false, altura = lado, pesoBytes = total,
                aproximado = !(mejor.exacto && (!mejor.soloVideo || mejorAudio > 0)), formatoId = mejor.id, conAudio = !mejor.soloVideo,
            )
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
            ("cookies" in m || "login required" in m || "registered users" in m || "log in" in m || "rate-limit" in m ||
                "empty media response" in m || "restricted" in m) && "youtube" !in m ->
                "Este video pide iniciar sesión. Ve a Ajustes → Cuenta, inicia sesión en el sitio (Facebook, Instagram…) y vuelve a intentarlo."
            "not a bot" in m || "confirm you" in m || "sign in" in m ->
                "YouTube pide comprobar que no eres un robot. Ve a Ajustes → Cuenta, inicia sesión en YouTube (mejor con una cuenta secundaria)."
            "private" in m || "login" in m -> "El video es privado o pide iniciar sesión."
            "unavailable" in m || "removed" in m -> "El video no está disponible."
            "network" in m || "timed out" in m || "unable to download" in m || "resolve" in m -> "No se pudo conectar. Revisa tu internet."
            "ffmpeg" in m -> "Falló la conversión con ffmpeg."
            else -> "No se pudo completar: " + (mensaje ?: "error desconocido").lineSequence().lastOrNull { it.isNotBlank() }.orEmpty().take(160)
        }
    }
}
