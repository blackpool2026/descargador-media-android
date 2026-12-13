package com.descargador.media

import android.content.Context
import android.webkit.CookieManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/**
 * Sesión de YouTube. YouTube a veces pide "confirma que no eres un robot"; con una sesión iniciada
 * (cookies, igual que --cookies en la versión de PC) el problema desaparece casi siempre.
 * Recomendado: usar una cuenta secundaria, no la principal.
 */
object Cookies {
    var conectada by mutableStateOf(false); private set

    fun archivo(ctx: Context) = File(ctx.filesDir, "cookies.txt")

    fun refrescar(ctx: Context) { conectada = archivo(ctx).isFile }

    /** Copia las cookies del navegador interno al archivo que usa yt-dlp. false si aún no hay sesión. */
    fun guardarDesdeWebView(ctx: Context): Boolean {
        val gestor = CookieManager.getInstance()
        gestor.flush()
        val expira = System.currentTimeMillis() / 1000 + 365L * 24 * 3600
        val sb = StringBuilder("# Netscape HTTP Cookie File\n")
        var total = 0
        var haySesion = false
        for ((url, dominio) in listOf(
            "https://www.youtube.com" to ".youtube.com",
            "https://accounts.google.com" to "accounts.google.com",
            "https://www.google.com" to ".google.com",
        )) {
            val crudo = gestor.getCookie(url) ?: continue
            for (par in crudo.split(";")) {
                val i = par.indexOf('=')
                if (i <= 0) continue
                val nombre = par.substring(0, i).trim()
                val valor = par.substring(i + 1).trim()
                if (nombre == "SID" || nombre == "__Secure-3PSID") haySesion = true
                val subdominios = if (dominio.startsWith(".")) "TRUE" else "FALSE"
                sb.append("$dominio\t$subdominios\t/\tTRUE\t$expira\t$nombre\t$valor\n")
                total++
            }
        }
        if (total == 0 || !haySesion) return false
        archivo(ctx).writeText(sb.toString())
        refrescar(ctx)
        return true
    }

    fun borrar(ctx: Context) {
        archivo(ctx).delete()
        CookieManager.getInstance().removeAllCookies(null)
        refrescar(ctx)
    }
}
