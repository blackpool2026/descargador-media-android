package com.descargador.media

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent

/**
 * Lo que se abre al pulsar "Compartir → Abyssal" en otra app: una ventana pequeña transparente con la hoja de calidad,
 * sin llevarte a la app. Al elegir, la descarga empieza y vuelves a lo que estabas viendo.
 */
class CompartirActivity : ComponentActivity() {
    private val vm: PrincipalVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            val directo = vm.recibirEnlace(intent?.getStringExtra(Intent.EXTRA_TEXT))
            if (directo) {
                // Descarga con un toque: empieza ya y vuelves a lo que estabas viendo, sin ventanas.
                Toast.makeText(this, "Abyssal: descargando ${Ajustes.textoFavorita}", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
        }
        setContent {
            TemaApp(conFondo = false) {
                val hoja by vm.hoja.collectAsStateWithLifecycle()
                val actual = hoja
                if (actual == null) {
                    LaunchedEffect(Unit) { finish() }
                } else {
                    HojaEnlace(
                        hoja = actual,
                        alCerrar = { vm.cerrarHoja(); finish() },
                        alDescargar = { info, op ->
                            vm.descargar(info, op)
                            Toast.makeText(this, "Descargando… mira el avance en Abyssal", Toast.LENGTH_SHORT).show()
                            finish()
                        },
                    )
                }
            }
        }
    }
}
