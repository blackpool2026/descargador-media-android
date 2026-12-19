package com.descargador.media

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Cola de descargas. Lo mismo que GestorDescargas de la versión de Windows:
 *  - descarga 1, 2, 3 o 5 a la vez (Ajustes.maxSimultaneas, cambia en vivo),
 *  - Pausar conserva lo descargado; Reanudar vuelve a pedir la página del video (enlace nuevo) y continúa,
 *  - reintenta solo hasta 3 veces en errores temporales (403/410, cortes de red),
 *  - la cola se guarda y se restaura al abrir la app.
 */
object Gestor {
    private const val MAX_REINTENTOS = 3
    private const val VIGENCIA_INFO_MS = 5 * 3600 * 1000L

    private lateinit var app: Context
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val trabajos = mutableMapOf<String, Job>()
    private val pausando = mutableSetOf<String>()
    private val cancelando = mutableSetOf<String>()

    private val _tareas = MutableStateFlow<List<Tarea>>(emptyList())
    val tareas: StateFlow<List<Tarea>> = _tareas.asStateFlow()

    fun iniciar(ctx: Context) {
        app = ctx.applicationContext
        restaurar()
        limpiarInfos()
    }

    // ------------------------------------------------------------------ acciones

    fun agregar(info: InfoVideo, opcion: Opcion) {
        val tarea = Tarea(
            id = UUID.randomUUID().toString(), url = info.url, titulo = info.titulo, miniatura = info.miniatura,
            esAudio = opcion.esAudio, altura = opcion.altura, kbps = opcion.kbps, formatoAudio = Ajustes.formatoAudio,
            infoArchivo = info.infoArchivo, formatoId = opcion.formatoId, conAudio = opcion.conAudio,
        )
        _tareas.update { it + tarea }
        guardarCola()
        bombear()
    }

    /**
     * "Descarga con un toque": se crea la descarga al instante con la calidad favorita y es el propio gestor quien
     * lee el enlace y descarga, sin ventana ni espera. El título aparece en cuanto se lee la página.
     */
    fun agregarDirecto(url: String) {
        val tarea = Tarea(
            id = UUID.randomUUID().toString(), url = url, titulo = "", miniatura = "",
            esAudio = Ajustes.favAudio, altura = if (Ajustes.favAudio) 0 else Ajustes.favAltura,
            kbps = if (Ajustes.favAudio) Ajustes.favKbps else 0, formatoAudio = Ajustes.formatoAudio,
        )
        _tareas.update { it + tarea }
        guardarCola()
        bombear()
    }

    fun pausar(id: String) {
        val t = buscar(id) ?: return
        when (t.estado) {
            Estado.EN_COLA -> cambiar(id) { it.copy(estado = Estado.PAUSADO, mensaje = "En pausa.") }
            Estado.DESCARGANDO -> synchronized(lock) { pausando += id; destruirProceso(id) }
            else -> {}
        }
    }

    fun reanudar(id: String) {
        val t = buscar(id) ?: return
        if (t.estado == Estado.PAUSADO || t.estado == Estado.ERROR || t.estado == Estado.CANCELADO) {
            cambiar(id) { it.copy(estado = Estado.EN_COLA, mensaje = "", etaSeg = 0) }
            bombear()
        }
    }

    fun cancelar(id: String) {
        val t = buscar(id) ?: return
        if (t.estado.finalizado) return
        if (t.estado == Estado.DESCARGANDO) {
            synchronized(lock) { cancelando += id; destruirProceso(id) }
        } else if (t.estado != Estado.PROCESANDO) {
            carpetaDe(id).deleteRecursively()
            borrarInfo(t.infoArchivo)
            cambiar(id) { it.copy(estado = Estado.CANCELADO, mensaje = "Descarga cancelada.", progreso = 0f, infoArchivo = "") }
        }
    }

    /** Quita una descarga de la lista (no borra el archivo guardado). */
    fun quitar(id: String) {
        buscar(id)?.let { if (it.estado.finalizado) borrarInfo(it.infoArchivo) }
        _tareas.update { lista -> lista.filter { it.id != id || !it.estado.finalizado } }
        guardarCola()
    }

    fun limpiarFinalizadas() {
        _tareas.update { lista -> lista.filter { !it.estado.finalizado } }
        guardarCola()
    }

    /** Se llama cuando cambia el límite en Ajustes: si subió, arranca más descargas. */
    fun limiteCambiado() = bombear()

    fun hayActivas(): Boolean = _tareas.value.any { it.estado.activo || it.estado == Estado.EN_COLA }

    // ------------------------------------------------------------------ planificador

    private fun bombear() {
        synchronized(lock) {
            var activas = trabajos.size
            for (t in _tareas.value) {
                if (activas >= Ajustes.maxSimultaneas) break
                if (t.estado == Estado.EN_COLA && !trabajos.containsKey(t.id)) {
                    trabajos[t.id] = ambito.launch { ejecutar(t.id) }
                    activas++
                }
            }
            if (activas > 0) ServicioDescarga.asegurar(app)
        }
    }

    private fun destruirProceso(id: String) {
        try { YoutubeDL.getInstance().destroyProcessById(id) } catch (_: Throwable) {}
    }

    private suspend fun ejecutar(id: String) {
        try {
            Motor.listo.first { it }
            var intentos = 0
            var sinInfo = false
            val dir = carpetaDe(id).apply { mkdirs() }

            // Descarga directa: primero se lee el enlace (título, miniatura y calidad más parecida a la favorita).
            val inicial = buscar(id) ?: return
            if (inicial.titulo.isBlank()) {
                cambiar(id) { it.copy(estado = Estado.DESCARGANDO, mensaje = "Leyendo el enlace…", etaSeg = 0) }
                val lectura = try { Analisis.obtenerRapido(inicial.url, id) } catch (e: Throwable) { Result.failure<InfoVideo>(e) }
                if (interrumpida(id, dir)) return
                val info = lectura.getOrElse { e ->
                    cambiar(id) { it.copy(estado = Estado.ERROR, mensaje = Analisis.explicarError(e.message), etaSeg = 0) }
                    return
                }
                val op = Analisis.elegirOpcion(info, inicial.esAudio, inicial.altura, inicial.kbps, inicial.formatoAudio)
                cambiar(id) {
                    it.copy(
                        titulo = info.titulo.ifBlank { "Video" }, miniatura = info.miniatura, altura = op.altura, kbps = op.kbps,
                        infoArchivo = info.infoArchivo, formatoId = op.formatoId, conAudio = op.conAudio, mensaje = "",
                    )
                }
            }

            while (true) {
                if (interrumpida(id, dir)) return
                val t = buscar(id) ?: return
                val archivoInfo = File(t.infoArchivo)
                val usarInfo = t.infoArchivo.isNotBlank() && archivoInfo.isFile &&
                    System.currentTimeMillis() - archivoInfo.lastModified() < VIGENCIA_INFO_MS
                cambiar(id) { it.copy(estado = Estado.DESCARGANDO, etaSeg = 0) }
                var ultimaActualizacion = 0L
                try {
                    Motor.error?.let { throw IllegalStateException(it) }
                    val peticion = construir(t, dir, usarInfo)
                    Motor.ocupado {
                        YoutubeDL.getInstance().execute(request = peticion, processId = id, callback = { prog, eta, linea ->
                            val ahora = System.currentTimeMillis()
                            val procesando = linea.contains("[Merger]") || linea.contains("[ExtractAudio]") || linea.contains("[EmbedThumbnail]")
                            if (procesando) {
                                cambiar(id) { it.copy(estado = Estado.PROCESANDO, mensaje = "Uniendo y preparando el archivo…", progreso = 100f) }
                            } else if (prog >= 0 && ahora - ultimaActualizacion > 400) {
                                ultimaActualizacion = ahora
                                cambiar(id, guardar = false) { it.copy(progreso = prog, etaSeg = eta, mensaje = "") }
                            }
                        })
                    }
                    if (interrumpida(id, dir)) return
                    terminar(id, dir)
                    return
                } catch (e: Throwable) {
                    if (interrumpida(id, dir)) return
                    // Si falló usando la información guardada, se descarta y se vuelve a intentar leyendo la página.
                    if (usarInfo && !sinInfo) {
                        sinInfo = true
                        borrarInfo(t.infoArchivo)
                        cambiar(id) { it.copy(infoArchivo = "") }
                        continue
                    }
                    val texto = e.message ?: ""
                    // Si ese formato exacto ya no existe al volver a leer la página, se elige por calidad.
                    if (t.formatoId.isNotBlank() && "format is not available" in texto.lowercase()) {
                        cambiar(id) { it.copy(formatoId = "", conAudio = false) }
                        continue
                    }
                    if (esTemporal(texto) && intentos < MAX_REINTENTOS) {
                        intentos++
                        cambiar(id) { it.copy(mensaje = "Reintentando con un enlace nuevo ($intentos/$MAX_REINTENTOS)…", etaSeg = 0) }
                        delay(2000L * intentos)
                        continue
                    }
                    val hayParciales = dir.listFiles()?.any { it.isFile } == true
                    val extra = if (hayParciales) " Pulsa Reanudar para continuar donde quedó." else ""
                    cambiar(id) { it.copy(estado = Estado.ERROR, mensaje = Analisis.explicarError(texto) + extra, etaSeg = 0) }
                    return
                }
            }
        } finally {
            synchronized(lock) { trabajos.remove(id); pausando.remove(id); cancelando.remove(id) }
            bombear()
        }
    }

    /** Si el usuario pidió pausar o cancelar, lo aplica. Devuelve true cuando hay que dejar de trabajar. */
    private fun interrumpida(id: String, dir: File): Boolean {
        val (cancelar, pausar) = synchronized(lock) {
            val c = cancelando.remove(id)
            Pair(c, !c && pausando.remove(id))
        }
        if (cancelar) {
            dir.deleteRecursively()
            buscar(id)?.let { borrarInfo(it.infoArchivo) }
            cambiar(id) { it.copy(estado = Estado.CANCELADO, mensaje = "Descarga cancelada.", progreso = 0f, etaSeg = 0, infoArchivo = "") }
            return true
        }
        if (pausar) {
            cambiar(id) { it.copy(estado = Estado.PAUSADO, mensaje = "En pausa. Pulsa Reanudar para continuar donde quedó.", etaSeg = 0) }
            return true
        }
        return false
    }

    private fun terminar(id: String, dir: File) {
        cambiar(id) { it.copy(estado = Estado.PROCESANDO, mensaje = "Guardando en el teléfono…", progreso = 100f) }
        val archivo = dir.listFiles()
            ?.filter { it.isFile && !esResto(it.name) }
            ?.maxByOrNull { it.length() }
            ?: throw IllegalStateException("No se encontró el archivo descargado.")
        val uri = Guardado.guardar(app, archivo, Ajustes.destino)
        dir.deleteRecursively()
        buscar(id)?.let { borrarInfo(it.infoArchivo) }
        cambiar(id) {
            it.copy(
                estado = Estado.COMPLETADO, mensaje = "Guardado: ${archivo.name}", archivo = archivo.name, uriFinal = uri,
                progreso = 100f, etaSeg = 0, infoArchivo = "",
            )
        }
    }

    // ------------------------------------------------------------------ yt-dlp

    private fun construir(t: Tarea, dir: File, usarInfo: Boolean): YoutubeDLRequest {
        val r = YoutubeDLRequest(t.url)
        Motor.preparar(r, t.url)
        // Con la información ya leída no se vuelve a consultar la página (ahorra varios segundos).
        // Si esos enlaces ya no sirven, yt-dlp vuelve solo a la página del video.
        if (usarInfo) r.addOption("--load-info-json", t.infoArchivo)
        if (Ajustes.turbo) r.addOption("-N", "8")                 // varias partes del archivo a la vez
        r.addOption("--throttled-rate", "100K")                   // si el sitio frena la descarga, pide un enlace nuevo
        r.addOption("--no-playlist")
        r.addOption("--no-mtime")
        r.addOption("--windows-filenames")
        r.addOption("--continue")
        r.addOption("--retries", "5")
        r.addOption("--fragment-retries", "5")
        r.addOption("-o", dir.absolutePath + "/%(title).120B.%(ext)s")
        if (t.esAudio) {
            r.addOption("-f", "bestaudio/best")
            r.addOption("-x")
            r.addOption("--audio-format", t.formatoAudio)
            r.addOption("--audio-quality", "${t.kbps}K")
            r.addOption("--embed-metadata")
            r.addOption("--convert-thumbnails", "jpg")
            r.addOption("--embed-thumbnail")
        } else {
            val h = t.altura
            val formato = when {
                // El formato exacto que se eligió en la lista (funciona igual en videos verticales y en páginas sin altura).
                t.formatoId.isNotBlank() && t.conAudio -> "${t.formatoId}/b"
                t.formatoId.isNotBlank() -> "${t.formatoId}+ba[ext=m4a]/${t.formatoId}+ba/${t.formatoId}/b"
                h > 0 -> "bv*[height<=$h][vcodec^=avc]+ba[ext=m4a]/bv*[height<=$h]+ba/bv*[width<=$h]+ba/b[height<=$h]/b[width<=$h]/b"
                else -> "bv*[vcodec^=avc]+ba[ext=m4a]/bv*+ba/b"
            }
            r.addOption("-f", formato)
            r.addOption("--merge-output-format", "mp4")
        }
        return r
    }

    private fun esTemporal(texto: String): Boolean {
        val m = texto.lowercase()
        return listOf("403", "410", "forbidden", "timed out", "timeout", "connection reset", "temporarily", "http error 5", "unable to download", "incomplete")
            .any { it in m }
    }

    private fun esResto(nombre: String): Boolean {
        val n = nombre.lowercase()
        return n.endsWith(".part") || n.endsWith(".ytdl") || n.endsWith(".temp") || ".part-" in n || n.endsWith(".jpg") || n.endsWith(".webp") || n.endsWith(".json")
    }

    private fun carpetaDe(id: String) = File(app.filesDir, "parciales/$id")

    private fun borrarInfo(ruta: String) {
        if (ruta.isNotBlank()) try { File(ruta).delete() } catch (_: Throwable) {}
    }

    /** Al abrir la app: borra las informaciones guardadas que ya no usa ninguna descarga o que ya caducaron. */
    private fun limpiarInfos() {
        try {
            val enUso = _tareas.value.map { it.infoArchivo }.filter { it.isNotBlank() }.toSet()
            File(app.filesDir, "info").listFiles()?.forEach {
                if (it.absolutePath !in enUso || System.currentTimeMillis() - it.lastModified() > VIGENCIA_INFO_MS) it.delete()
            }
        } catch (_: Throwable) {}
    }

    // ------------------------------------------------------------------ estado y persistencia

    private fun buscar(id: String) = _tareas.value.firstOrNull { it.id == id }

    private fun cambiar(id: String, guardar: Boolean = true, f: (Tarea) -> Tarea) {
        _tareas.update { lista -> lista.map { if (it.id == id) f(it) else it } }
        if (guardar) guardarCola()
    }

    private val archivoCola get() = File(app.filesDir, "cola.json")

    @Synchronized
    private fun guardarCola() {
        try {
            val arr = JSONArray()
            for (t in _tareas.value) arr.put(JSONObject().apply {
                put("id", t.id); put("url", t.url); put("titulo", t.titulo); put("miniatura", t.miniatura)
                put("esAudio", t.esAudio); put("altura", t.altura); put("kbps", t.kbps); put("formatoAudio", t.formatoAudio)
                put("estado", t.estado.name); put("progreso", t.progreso.toDouble()); put("mensaje", t.mensaje)
                put("archivo", t.archivo); put("uriFinal", t.uriFinal); put("infoArchivo", t.infoArchivo); put("formatoId", t.formatoId); put("conAudio", t.conAudio)
            })
            val tmp = File(app.filesDir, "cola.json.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(archivoCola)
        } catch (_: Throwable) {}
    }

    private fun restaurar() {
        try {
            if (!archivoCola.isFile) return
            val arr = JSONArray(archivoCola.readText())
            val lista = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                var estado = runCatching { Estado.valueOf(o.getString("estado")) }.getOrDefault(Estado.ERROR)
                var mensaje = o.optString("mensaje")
                if (estado == Estado.EN_COLA || estado.activo) {
                    estado = Estado.PAUSADO
                    mensaje = "Quedó pendiente de la sesión anterior. Pulsa Reanudar para continuar."
                }
                Tarea(
                    id = o.getString("id"), url = o.getString("url"), titulo = o.optString("titulo"), miniatura = o.optString("miniatura"),
                    esAudio = o.optBoolean("esAudio"), altura = o.optInt("altura"), kbps = o.optInt("kbps"),
                    formatoAudio = o.optString("formatoAudio", "mp3"), estado = estado, progreso = o.optDouble("progreso", 0.0).toFloat(),
                    mensaje = mensaje, archivo = o.optString("archivo"), uriFinal = o.optString("uriFinal"),
                    infoArchivo = o.optString("infoArchivo"), formatoId = o.optString("formatoId"), conAudio = o.optBoolean("conAudio"),
                )
            }
            _tareas.value = lista
        } catch (_: Throwable) {}
    }
}
