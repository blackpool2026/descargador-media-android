package com.descargador.media

import android.content.Context
import android.webkit.CookieManager
import androidx.compose.runtime.mutableStateMapOf
import java.io.File
import java.net.URI

/** Un sitio donde se puede iniciar sesión para que yt-dlp use tus cookies (igual que --cookies en la versión de PC). */
class Sitio(
    val id: String,
    val nombre: String,
    val loginUrl: String,
    /** Dominios de los enlaces de videos que usan esta sesión. */
    val hosts: List<String>,
    /** Dirección que se consulta en el navegador interno → dominio con el que se guarda la cookie. */
    val urlsCookies: List<Pair<String, String>>,
    /** Si alguna de estas cookies existe, la sesión está realmente iniciada. */
    val cookiesSesion: Set<String>,
)

/**
 * Sesiones guardadas. Algunos videos (YouTube con "confirma que no eres un robot", Facebook, Instagram…) solo se
 * descargan con una sesión iniciada. Recomendado: usar una cuenta secundaria, no la principal.
 */
object Cookies {
    val SITIOS = listOf(
        Sitio(
            "youtube", "YouTube", "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F",
            listOf("youtube.com", "youtu.be"),
            listOf("https://www.youtube.com" to ".youtube.com", "https://accounts.google.com" to "accounts.google.com", "https://www.google.com" to ".google.com"),
            setOf("SID", "__Secure-3PSID"),
        ),
        Sitio(
            "facebook", "Facebook", "https://m.facebook.com/login/",
            listOf("facebook.com", "fb.watch", "fb.com"),
            listOf("https://www.facebook.com" to ".facebook.com", "https://m.facebook.com" to ".facebook.com"),
            setOf("c_user", "xs"),
        ),
        Sitio(
            "instagram", "Instagram", "https://www.instagram.com/accounts/login/",
            listOf("instagram.com"),
            listOf("https://www.instagram.com" to ".instagram.com"),
            setOf("sessionid"),
        ),
        Sitio(
            "tiktok", "TikTok", "https://www.tiktok.com/login",
            listOf("tiktok.com"),
            listOf("https://www.tiktok.com" to ".tiktok.com"),
            setOf("sessionid", "sid_tt"),
        ),
        Sitio(
            "x", "X (Twitter)", "https://x.com/i/flow/login",
            listOf("x.com", "twitter.com"),
            listOf("https://x.com" to ".x.com", "https://twitter.com" to ".twitter.com"),
            setOf("auth_token"),
        ),
    )

    private val estado = mutableStateMapOf<String, Boolean>()

    fun conectada(id: String) = estado[id] == true

    fun sitio(id: String?) = SITIOS.firstOrNull { it.id == id }

    /** El sitio al que pertenece un enlace de video (o null si no hay sesión posible para él). */
    fun sitioDe(url: String): Sitio? {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return null
        return SITIOS.firstOrNull { s -> s.hosts.any { host == it || host.endsWith(".$it") } }
    }

    // YouTube conserva el nombre de archivo de versiones anteriores, así no se pierde la sesión ya guardada.
    fun archivo(ctx: Context, s: Sitio) = File(ctx.filesDir, if (s.id == "youtube") "cookies.txt" else "cookies_${s.id}.txt")

    fun refrescar(ctx: Context) { SITIOS.forEach { estado[it.id] = archivo(ctx, it).isFile } }

    /** Copia las cookies del navegador interno al archivo que usa yt-dlp. false si aún no hay sesión iniciada. */
    fun guardarDesdeWebView(ctx: Context, s: Sitio): Boolean {
        val gestor = CookieManager.getInstance()
        gestor.flush()
        val expira = System.currentTimeMillis() / 1000 + 365L * 24 * 3600
        val sb = StringBuilder("# Netscape HTTP Cookie File\n")
        val vistas = HashSet<String>()
        var haySesion = false
        for ((url, dominio) in s.urlsCookies) {
            val crudo = gestor.getCookie(url) ?: continue
            for (par in crudo.split(";")) {
                val i = par.indexOf('=')
                if (i <= 0) continue
                val nombre = par.substring(0, i).trim()
                val valor = par.substring(i + 1).trim()
                if (!vistas.add("$dominio|$nombre")) continue
                if (nombre in s.cookiesSesion) haySesion = true
                val subdominios = if (dominio.startsWith(".")) "TRUE" else "FALSE"
                sb.append("$dominio\t$subdominios\t/\tTRUE\t$expira\t$nombre\t$valor\n")
            }
        }
        if (vistas.isEmpty() || !haySesion) return false
        archivo(ctx, s).writeText(sb.toString())
        refrescar(ctx)
        return true
    }

    fun borrar(ctx: Context, s: Sitio) {
        archivo(ctx, s).delete()
        CookieManager.getInstance().removeAllCookies(null)
        refrescar(ctx)
    }
}
