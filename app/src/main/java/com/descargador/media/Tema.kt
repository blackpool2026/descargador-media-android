package com.descargador.media

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Rojo = Color(0xFFE11D2E)

private val Oscuro = darkColorScheme(
    primary = Rojo, onPrimary = Color.White,
    background = Color(0xFF0E0E10), onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF18181B), onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF232327), onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF2E2E34), error = Color(0xFFF87171),
)

private val Claro = lightColorScheme(
    primary = Rojo, onPrimary = Color.White,
    background = Color(0xFFF2F2F4), onBackground = Color(0xFF18181B),
    surface = Color.White, onSurface = Color(0xFF18181B),
    surfaceVariant = Color(0xFFEDEDF0), onSurfaceVariant = Color(0xFF6B6B76),
    outline = Color(0xFFDADADF), error = Color(0xFFDC2626),
)

@Composable
fun TemaApp(contenido: @Composable () -> Unit) {
    val oscuro = when (Ajustes.tema) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (oscuro) Oscuro else Claro) {
        androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            content = contenido,
        )
    }
}
