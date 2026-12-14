package com.descargador.media

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

// Paleta: capas de grafito, texto "hueso" y un solo acento ámbar apagado. Los colores fuertes se reservan para estados.
val Hueso = Color(0xFFE8E4DA)
val Ambar = Color(0xFFC9A55C)
val VerdeApagado = Color(0xFF6FA88A)

private val Oscuro = darkColorScheme(
    primary = Hueso, onPrimary = Color(0xFF0B0B0C),
    secondary = Ambar, onSecondary = Color(0xFF0B0B0C),
    background = Color(0xFF0B0B0C), onBackground = Color(0xFFECECEE),
    surface = Color(0xFF131315), onSurface = Color(0xFFECECEE),
    surfaceVariant = Color(0xFF1E1E21), onSurfaceVariant = Color(0xFF8E8E96),
    outline = Color(0xFF2A2A2E), error = Color(0xFFD26A5E),
)

private val Claro = lightColorScheme(
    primary = Color(0xFF1A1A1D), onPrimary = Color(0xFFF4F3F0),
    secondary = Color(0xFF9A7B33), onSecondary = Color.White,
    background = Color(0xFFF4F3F0), onBackground = Color(0xFF18181B),
    surface = Color.White, onSurface = Color(0xFF18181B),
    surfaceVariant = Color(0xFFECEAE5), onSurfaceVariant = Color(0xFF6B6B72),
    outline = Color(0xFFDAD8D2), error = Color(0xFFB4483D),
)

/** conFondo = false para la ventana pequeña de "Compartir", que debe verse transparente alrededor. */
@Composable
fun TemaApp(conFondo: Boolean = true, contenido: @Composable () -> Unit) {
    val oscuro = when (Ajustes.tema) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (oscuro) Oscuro else Claro) {
        if (conFondo) {
            Surface(
                color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxSize(), content = contenido,
            )
        } else contenido()
    }
}
