package com.descargador.media

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity

/** Navegador interno para iniciar sesión en un sitio (YouTube, Facebook, Instagram…) y guardar la sesión para las descargas. */
class LoginYoutubeActivity : ComponentActivity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sitio = Cookies.sitio(intent?.getStringExtra("sitio")) ?: Cookies.SITIOS.first()
        val raiz = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#0E0E10")) }
        val barra = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(24, 64, 24, 16); setBackgroundColor(Color.parseColor("#18181B"))
        }
        val ayuda = TextView(this).apply {
            text = "1) Inicia sesión en ${sitio.nombre} (mejor con una cuenta secundaria).\n2) Cuando veas tu cuenta, pulsa «Guardar sesión»."
            setTextColor(Color.WHITE); textSize = 13f
        }
        val boton = Button(this).apply { text = "Guardar sesión"; setBackgroundColor(Color.parseColor("#E8E4DA")); setTextColor(Color.parseColor("#0B0B0C")) }
        barra.addView(ayuda)
        barra.addView(boton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 12; gravity = Gravity.CENTER })

        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webViewClient = WebViewClient()
        web.loadUrl(sitio.loginUrl)

        boton.setOnClickListener {
            if (Cookies.guardarDesdeWebView(this, sitio)) {
                Toast.makeText(this, "Sesión guardada.", Toast.LENGTH_LONG).show()
                finish()
            } else {
                Toast.makeText(this, "Aún no se detecta una sesión iniciada.", Toast.LENGTH_LONG).show()
            }
        }
        raiz.addView(barra)
        raiz.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(raiz)
    }
}
