package com.descargador.media

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Ajustes guardados en el teléfono. Las propiedades son "estado": la pantalla se actualiza sola. */
object Ajustes {
    val LIMITES = listOf(1, 2, 3, 5)

    private lateinit var sp: SharedPreferences

    var maxSimultaneas by mutableIntStateOf(1); private set
    var formatoAudio by mutableStateOf("mp3"); private set
    var tema by mutableStateOf("dark"); private set
    /** "" = carpeta Descargas/DescargadorMedia; si no, la dirección (uri) de la carpeta elegida. */
    var destino by mutableStateOf(""); private set

    /** Compartir y listo: la descarga empieza sola con la calidad favorita, sin preguntar. */
    var unToque by mutableStateOf(false); private set
    /** Descarga por partes en paralelo (más rápido en las páginas que lo permiten). */
    var turbo by mutableStateOf(true); private set

    /** Calidad favorita. Se actualiza sola con cada elección en la ventana de calidad. altura 0 = la mejor disponible. */
    var favAudio by mutableStateOf(false); private set
    var favAltura by mutableIntStateOf(720); private set
    var favKbps by mutableIntStateOf(192); private set

    val textoFavorita: String
        get() = if (favAudio) "Audio · $favKbps kbps" else "Video · " + (if (favAltura > 0) "${favAltura}p" else "la mejor")

    fun iniciar(ctx: Context) {
        sp = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        maxSimultaneas = sp.getInt("max", 1).let { if (it in LIMITES) it else 1 }
        formatoAudio = sp.getString("audio", "mp3") ?: "mp3"
        tema = sp.getString("tema", "dark") ?: "dark"
        destino = sp.getString("destino", "") ?: ""
        unToque = sp.getBoolean("un_toque", false)
        turbo = sp.getBoolean("turbo", true)
        favAudio = sp.getBoolean("fav_audio", false)
        favAltura = sp.getInt("fav_altura", 720)
        favKbps = sp.getInt("fav_kbps", 192)
    }

    fun ponerSimultaneas(n: Int) { maxSimultaneas = if (n in LIMITES) n else 1; sp.edit().putInt("max", maxSimultaneas).apply() }
    fun ponerFormatoAudio(f: String) { formatoAudio = f; sp.edit().putString("audio", f).apply() }
    fun ponerTema(t: String) { tema = t; sp.edit().putString("tema", t).apply() }
    fun ponerDestino(d: String) { destino = d; sp.edit().putString("destino", d).apply() }
    fun ponerUnToque(v: Boolean) { unToque = v; sp.edit().putBoolean("un_toque", v).apply() }
    fun ponerTurbo(v: Boolean) { turbo = v; sp.edit().putBoolean("turbo", v).apply() }

    fun ponerFavorita(audio: Boolean, altura: Int, kbps: Int) {
        favAudio = audio; favAltura = altura; favKbps = kbps
        sp.edit().putBoolean("fav_audio", audio).putInt("fav_altura", altura).putInt("fav_kbps", kbps).apply()
    }

    /** Recuerda lo último que el usuario eligió en la ventana de calidad. */
    fun recordarCalidad(op: Opcion) {
        if (op.esAudio) ponerFavorita(true, favAltura, op.kbps) else ponerFavorita(false, op.altura, favKbps)
    }
}
