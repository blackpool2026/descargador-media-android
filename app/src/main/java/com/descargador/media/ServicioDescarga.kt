package com.descargador.media

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Mantiene las descargas vivas con la pantalla apagada y muestra una notificación con el avance. */
class ServicioDescarga : Service() {
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var bloqueo: PowerManager.WakeLock? = null
    private var observador: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(ID, notificacion("Preparando descargas…", 0, true), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (bloqueo == null) {
            bloqueo = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DescargadorMedia:descargas").apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
        }
        if (observador == null) observador = ambito.launch {
            Gestor.tareas.collect { lista ->
                val activas = lista.filter { it.estado.activo || it.estado == Estado.EN_COLA }
                if (activas.isEmpty()) {
                    stopSelf()
                } else {
                    val enCurso = activas.filter { it.estado.activo }
                    val media = if (enCurso.isEmpty()) 0 else (enCurso.sumOf { it.progreso.toDouble() } / enCurso.size).toInt()
                    val texto = "${enCurso.size} descargando · ${activas.size - enCurso.size} en cola"
                    getSystemService(NotificationManager::class.java).notify(ID, notificacion(texto, media, enCurso.isEmpty()))
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun notificacion(texto: String, progreso: Int, indeterminado: Boolean): Notification =
        NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Descargador")
            .setContentText(texto)
            .setProgress(100, progreso, indeterminado)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    override fun onDestroy() {
        ambito.cancel()
        bloqueo?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        const val CANAL = "descargas"
        private const val ID = 1

        fun asegurar(ctx: Context) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, ServicioDescarga::class.java))
            } catch (_: Throwable) {
                // Si el sistema no deja iniciar el servicio (app en segundo plano), las descargas siguen mientras la app viva.
            }
        }
    }
}
