package com.descargador.media

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.atomic.AtomicInteger

/** Prepara el motor de descargas (yt-dlp + ffmpeg incluidos en la app). La primera vez tarda unos segundos. */
object Motor {
    val listo = MutableStateFlow(false)
    @Volatile var error: String? = null
    lateinit var contexto: Application; private set
    private val ocupados = AtomicInteger(0)

    /** Marca que hay trabajo del motor en curso (para no actualizar yt-dlp justo en medio de una descarga). */
    fun <T> ocupado(bloque: () -> T): T {
        ocupados.incrementAndGet()
        try { return bloque() } finally { ocupados.decrementAndGet() }
    }

    fun iniciar(app: Application) {
        contexto = app
        Thread {
            try {
                YoutubeDL.getInstance().init(app)
                FFmpeg.getInstance().init(app)
            } catch (e: Throwable) {
                error = e.message ?: "No se pudo iniciar el motor de descargas."
            }
            // El motor ya está listo: las descargas no esperan a la actualización.
            listo.value = true
            // El yt-dlp incluido en la app envejece (YouTube cambia seguido): se actualiza solo, una vez al día,
            // en segundo plano y cuando no hay nada descargándose.
            try {
                val sp = app.getSharedPreferences("motor", Context.MODE_PRIVATE)
                if (error == null && System.currentTimeMillis() - sp.getLong("ultima_actualizacion", 0L) > 24L * 3600 * 1000) {
                    Thread.sleep(15_000)
                    var esperas = 0
                    while (ocupados.get() > 0 && esperas < 180) { Thread.sleep(1000); esperas++ }
                    if (ocupados.get() == 0) {
                        YoutubeDL.getInstance().updateYoutubeDL(app)
                        sp.edit().putLong("ultima_actualizacion", System.currentTimeMillis()).apply()
                    }
                }
            } catch (_: Throwable) {}
        }.start()
    }

    /** Opciones comunes a toda petición: sesión de YouTube (si hay) y clientes que no necesitan JavaScript. */
    fun preparar(req: YoutubeDLRequest, url: String) {
        if (url.contains("youtube.com", true) || url.contains("youtu.be", true)) {
            req.addOption("--extractor-args", "youtube:player_client=default,android_vr")
        }
        // Si hay una sesión guardada para el sitio del enlace (YouTube, Facebook, Instagram…), se usa.
        Cookies.sitioDe(url)?.let { sitio ->
            val cookies = Cookies.archivo(contexto, sitio)
            if (cookies.isFile) req.addOption("--cookies", cookies.absolutePath)
        }
    }
}

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Ajustes.iniciar(this)
        Cookies.refrescar(this)
        val canal = NotificationChannel(ServicioDescarga.CANAL, "Descargas de Abyssal", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        Gestor.iniciar(this)
        Motor.iniciar(this)
    }
}
