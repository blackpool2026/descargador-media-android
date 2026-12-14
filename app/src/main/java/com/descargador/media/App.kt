package com.descargador.media

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.flow.MutableStateFlow

/** Prepara el motor de descargas (yt-dlp + ffmpeg incluidos en la app). La primera vez tarda unos segundos. */
object Motor {
    val listo = MutableStateFlow(false)
    @Volatile var error: String? = null
    private lateinit var contexto: Application

    fun iniciar(app: Application) {
        contexto = app
        Thread {
            try {
                YoutubeDL.getInstance().init(app)
                FFmpeg.getInstance().init(app)
            } catch (e: Throwable) {
                error = e.message ?: "No se pudo iniciar el motor de descargas."
            }
            // El yt-dlp incluido en la app envejece: YouTube cambia seguido. Se actualiza solo una vez al día.
            try {
                val sp = app.getSharedPreferences("motor", Context.MODE_PRIVATE)
                val ahora = System.currentTimeMillis()
                if (error == null && ahora - sp.getLong("ultima_actualizacion", 0L) > 24L * 3600 * 1000) {
                    YoutubeDL.getInstance().updateYoutubeDL(app)
                    sp.edit().putLong("ultima_actualizacion", ahora).apply()
                }
            } catch (_: Throwable) {}
            listo.value = true
        }.start()
    }

    /** Opciones comunes a toda petición: sesión de YouTube (si hay) y clientes que no necesitan JavaScript. */
    fun preparar(req: YoutubeDLRequest, url: String) {
        if (url.contains("youtube.com", true) || url.contains("youtu.be", true)) {
            req.addOption("--extractor-args", "youtube:player_client=default,android_vr")
            val cookies = Cookies.archivo(contexto)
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
