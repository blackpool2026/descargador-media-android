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

    fun iniciar(ctx: Context) {
        sp = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        maxSimultaneas = sp.getInt("max", 1).let { if (it in LIMITES) it else 1 }
        formatoAudio = sp.getString("audio", "mp3") ?: "mp3"
        tema = sp.getString("tema", "dark") ?: "dark"
        destino = sp.getString("destino", "") ?: ""
    }

    fun ponerSimultaneas(n: Int) { maxSimultaneas = if (n in LIMITES) n else 1; sp.edit().putInt("max", maxSimultaneas).apply() }
    fun ponerFormatoAudio(f: String) { formatoAudio = f; sp.edit().putString("audio", f).apply() }
    fun ponerTema(t: String) { tema = t; sp.edit().putString("tema", t).apply() }
    fun ponerDestino(d: String) { destino = d; sp.edit().putString("destino", d).apply() }
}
