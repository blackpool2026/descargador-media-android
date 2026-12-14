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

    /** Enlace de video que el usuario acaba de copiar (se ofrece descargarlo con un toque). */
    private val _portapapeles = MutableStateFlow<String?>(null)
    val portapapeles: StateFlow<String?> = _portapapeles.asStateFlow()
    private var ultimoCopiado = ""

    /**
     * Recibe el texto compartido (puede traer título + enlace).
     * Con "descarga con un toque" activado la descarga empieza ya y devuelve true; si no, abre la ventana de calidad.
     */
    fun recibirEnlace(texto: String?): Boolean {
        val url = Analisis.extraerUrl(texto)
        if (url == null) {
            _hoja.value = Hoja.Fallo("No encontré un enlace en lo que compartiste.")
            return false
        }
        _portapapeles.value = null
        if (Ajustes.unToque) {
            Gestor.agregarDirecto(url)
            return true
        }
        _hoja.value = Hoja.Analizando(url)
        viewModelScope.launch {
            Analisis.obtener(url)
                .onSuccess { _hoja.value = Hoja.Lista(it) }
                .onFailure { _hoja.value = Hoja.Fallo(Analisis.explicarError(it.message)) }
        }
        return false
    }

    /** Se llama al volver a la app: si lo copiado es un enlace de video, se empieza a leer ya para que luego sea instantáneo. */
    fun portapapelesCambio(texto: String) {
        val url = Analisis.extraerUrl(texto)
        if (url == null || !Analisis.pareceVideo(url)) return
        if (url == ultimoCopiado) return
        ultimoCopiado = url
        _portapapeles.value = url
        Analisis.precargar(url)
    }

    fun descartarPortapapeles() { _portapapeles.value = null }

    fun cerrarHoja() { _hoja.value = null }

    fun descargar(info: InfoVideo, opcion: Opcion) {
        Ajustes.recordarCalidad(opcion)
        Gestor.agregar(info, opcion)
        _hoja.value = null
    }
}
