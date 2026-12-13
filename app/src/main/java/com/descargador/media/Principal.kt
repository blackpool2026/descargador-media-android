package com.descargador.media

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Lo que muestra la hoja inferior cuando llega un enlace (por "Compartir" o pegado). */
sealed interface Hoja {
    data class Analizando(val url: String) : Hoja
    data class Lista(val info: InfoVideo) : Hoja
    data class Fallo(val mensaje: String) : Hoja
}

class PrincipalVM(app: Application) : AndroidViewModel(app) {
    private val _hoja = MutableStateFlow<Hoja?>(null)
    val hoja: StateFlow<Hoja?> = _hoja.asStateFlow()

    /** Recibe el texto compartido (puede traer título + enlace) y empieza a analizarlo. */
    fun recibirEnlace(texto: String?) {
        val url = Analisis.extraerUrl(texto)
        if (url == null) {
            _hoja.value = Hoja.Fallo("No encontré un enlace en lo que compartiste.")
            return
        }
        _hoja.value = Hoja.Analizando(url)
        viewModelScope.launch {
            Analisis.analizar(url)
                .onSuccess { _hoja.value = Hoja.Lista(it) }
                .onFailure { _hoja.value = Hoja.Fallo(Analisis.explicarError(it.message)) }
        }
    }

    fun cerrarHoja() { _hoja.value = null }

    fun descargar(info: InfoVideo, opcion: Opcion) {
        Gestor.agregar(info, opcion)
        _hoja.value = null
    }
}
