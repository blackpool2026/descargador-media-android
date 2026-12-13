package com.descargador.media

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.flow.MutableStateFlow

/** Prepara el motor de descargas (yt-dlp + ffmpeg incluidos en la app). La primera vez tarda unos segundos. */
object Motor {
    val listo = MutableStateFlow(false)
    @Volatile var error: String? = null

    fun iniciar(app: Application) {
        Thread {
            try {
                YoutubeDL.getInstance().init(app)
                FFmpeg.getInstance().init(app)
            } catch (e: Throwable) {
                error = e.message ?: "No se pudo iniciar el motor de descargas."
            }
            listo.value = true
        }.start()
    }
}

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Ajustes.iniciar(this)
        val canal = NotificationChannel(ServicioDescarga.CANAL, "Descargas", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        Gestor.iniciar(this)
        Motor.iniciar(this)
    }
}
