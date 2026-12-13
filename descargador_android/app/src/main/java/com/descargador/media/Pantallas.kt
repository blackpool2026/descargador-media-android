@file:OptIn(ExperimentalMaterial3Api::class)

package com.descargador.media

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ======================================================================== pantalla principal

@Composable
fun PantallaPrincipal(vm: PrincipalVM, alElegirCarpeta: (Uri) -> Unit) {
    val ctx = LocalContext.current
    val tareas by Gestor.tareas.collectAsStateWithLifecycle()
    val hoja by vm.hoja.collectAsStateWithLifecycle()
    var enlace by remember { mutableStateOf("") }
    var verAjustes by remember { mutableStateOf(false) }
    val suave = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // Encabezado
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp, 8.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(Rojo), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Download, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Descargador", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Videos y música desde cualquier app", fontSize = 12.sp, color = suave)
            }
            IconButton(onClick = { verAjustes = true }) { Icon(Icons.Default.Settings, "Ajustes", modifier = Modifier.size(26.dp)) }
        }

        // Tarjeta principal: pegar un enlace
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp), shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Descargar un video o audio", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(2.dp))
                Text("Pega el enlace aquí. O, más fácil: en la otra app pulsa Compartir y elige Descargador.", fontSize = 13.sp, color = suave)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = enlace, onValueChange = { enlace = it }, singleLine = true, shape = RoundedCornerShape(16.dp),
                    placeholder = { Text("https://…") }, modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        TextButton(onClick = { enlace = leerPortapapeles(ctx) }) {
                            Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pegar")
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.recibirEnlace(enlace); enlace = "" }, enabled = enlace.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Rojo), shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) { Text("Analizar enlace", fontWeight = FontWeight.Bold) }
            }
        }

        // Cola
        Row(Modifier.padding(20.dp, 12.dp, 8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Cola de descargas", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                val activas = tareas.count { !it.estado.finalizado }
                Text("$activas activas · ${Ajustes.maxSimultaneas} a la vez (se cambia en Ajustes)", color = suave, fontSize = 12.sp)
            }
            if (tareas.any { it.estado.finalizado }) TextButton(onClick = { Gestor.limpiarFinalizadas() }) { Text("Limpiar") }
        }
        if (tareas.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(28.dp, 24.dp), horizontalAlignment = Alignment.Start) {
                Text("Aún no hay descargas", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                listOf(
                    "1. Abre el video en YouTube, TikTok, Instagram o tu navegador.",
                    "2. Pulsa Compartir y elige Descargador.",
                    "3. Elige Video o Audio y la calidad: Más baja o Más alta.",
                    "4. Lo verás aquí avanzando. Se guarda en Descargas.",
                ).forEach { Text(it, color = suave, fontSize = 14.sp, modifier = Modifier.padding(vertical = 3.dp)) }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 4.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) { items(tareas.reversed(), key = { it.id }) { TarjetaTarea(it) } }
        }
    }

    hoja?.let { HojaEnlace(it, alCerrar = { vm.cerrarHoja() }, alDescargar = { info, op -> vm.descargar(info, op) }) }
    if (verAjustes) DialogoAjustes(alCerrar = { verAjustes = false }, alElegirCarpeta = alElegirCarpeta)
}

private fun leerPortapapeles(ctx: Context): String {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()?.trim().orEmpty()
}

// ======================================================================== tarjeta de una descarga

@Composable
private fun TarjetaTarea(t: Tarea) {
    val ctx = LocalContext.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                AsyncImage(
                    model = t.miniatura.ifBlank { null }, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(84.dp, 50.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Pastilla(t.estado)
                }
            }
            if (!t.estado.finalizado || t.estado == Estado.COMPLETADO) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (t.progreso / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = colorEstado(t.estado), trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
            val detalle = when {
                t.mensaje.isNotBlank() -> t.mensaje
                t.estado == Estado.DESCARGANDO -> "${t.progreso.toInt()} %  ·  ETA ${Formato.eta(t.etaSeg)}"
                t.estado == Estado.EN_COLA -> "Esperando su turno…"
                else -> ""
            }
            if (detalle.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(detalle, fontSize = 12.sp, color = if (t.estado == Estado.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                when (t.estado) {
                    Estado.EN_COLA, Estado.DESCARGANDO -> {
                        AccionTexto("Pausar", Icons.Default.Pause) { Gestor.pausar(t.id) }
                        AccionTexto("Cancelar", Icons.Default.Close) { Gestor.cancelar(t.id) }
                    }
                    Estado.PAUSADO -> {
                        AccionTexto("Reanudar", Icons.Default.PlayArrow) { Gestor.reanudar(t.id) }
                        AccionTexto("Cancelar", Icons.Default.Close) { Gestor.cancelar(t.id) }
                    }
                    Estado.ERROR, Estado.CANCELADO -> AccionTexto("Reintentar", Icons.Default.Refresh) { Gestor.reanudar(t.id) }
                    Estado.COMPLETADO -> if (t.uriFinal.isNotBlank()) AccionTexto("Abrir", Icons.Default.FolderOpen) { abrirArchivo(ctx, t) }
                    Estado.PROCESANDO -> {}
                }
            }
        }
    }
}

@Composable
private fun AccionTexto(texto: String, icono: androidx.compose.ui.graphics.vector.ImageVector, alPulsar: () -> Unit) {
    TextButton(onClick = alPulsar) {
        Icon(icono, null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(texto, fontSize = 13.sp)
    }
}

@Composable
private fun colorEstado(e: Estado) = when (e) {
    Estado.COMPLETADO -> androidx.compose.ui.graphics.Color(0xFF16A34A)
    Estado.ERROR -> MaterialTheme.colorScheme.error
    Estado.PAUSADO, Estado.CANCELADO -> androidx.compose.ui.graphics.Color(0xFFD97706)
    else -> Rojo
}

@Composable
private fun Pastilla(e: Estado) {
    val c = colorEstado(e)
    Text(
        e.texto, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.copy(alpha = 0.15f)).padding(8.dp, 3.dp),
    )
}

private fun abrirArchivo(ctx: Context, t: Tarea) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(t.uriFinal), Guardado.mime(t.archivo))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    } catch (_: Throwable) {}
}

// ======================================================================== hoja inferior (Compartir)

@Composable
private fun HojaEnlace(hoja: Hoja, alCerrar: () -> Unit, alDescargar: (InfoVideo, Opcion) -> Unit) {
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = alCerrar, sheetState = estado, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp, 0.dp, 20.dp, 20.dp)) {
            when (hoja) {
                is Hoja.Analizando -> {
                    Row(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = Rojo, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Analizando el video…")
                    }
                }
                is Hoja.Fallo -> {
                    Text(hoja.mensaje, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 24.dp))
                    OutlinedButton(onClick = alCerrar, modifier = Modifier.fillMaxWidth()) { Text("Cerrar") }
                }
                is Hoja.Lista -> ContenidoFicha(hoja.info, alDescargar)
            }
        }
    }
}

@Composable
private fun ContenidoFicha(info: InfoVideo, alDescargar: (InfoVideo, Opcion) -> Unit) {
    var audio by remember { mutableStateOf(false) }
    var mostrarOtras by remember { mutableStateOf(false) }
    var elegida by remember { mutableStateOf<Opcion?>(null) }
    val opciones = if (audio) Analisis.opcionesAudio(info.duracionSeg, Ajustes.formatoAudio) else info.opcionesVideo
    val masBaja = opciones.first()
    val masAlta = opciones.last()

    Column(Modifier.verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.Top) {
            AsyncImage(
                model = info.miniatura.ifBlank { null }, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(120.dp, 68.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(info.titulo, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (info.autor.isNotBlank()) Text(info.autor, color = Rojo, fontSize = 13.sp, maxLines = 1)
                Text(Formato.duracion(info.duracionSeg), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !audio, onClick = { audio = false; elegida = null }, label = { Text("Video") })
            FilterChip(selected = audio, onClick = { audio = true; elegida = null }, label = { Text("Audio · ${Ajustes.formatoAudio.uppercase()}") })
        }
        Spacer(Modifier.height(12.dp))
        Text("¿Qué calidad prefieres?", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonCalidad("Más baja", masBaja, Modifier.weight(1f), principal = false) { alDescargar(info, masBaja) }
            BotonCalidad("Más alta", masAlta, Modifier.weight(1f), principal = true) { alDescargar(info, masAlta) }
        }
        if (opciones.size > 2) {
            TextButton(onClick = { mostrarOtras = !mostrarOtras }) { Text(if (mostrarOtras) "Ocultar otras calidades" else "Elegir otra calidad") }
            if (mostrarOtras) {
                opciones.forEach { op ->
                    Row(
                        Modifier.fillMaxWidth().clickable { elegida = op }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = elegida == op, onClick = { elegida = op })
                        Text(op.etiqueta, modifier = Modifier.weight(1f))
                        Text(op.textoPeso, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = { elegida?.let { alDescargar(info, it) } }, enabled = elegida != null,
                    colors = ButtonDefaults.buttonColors(containerColor = Rojo), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) { Text("Descargar la elegida") }
            }
        }
    }
}

@Composable
private fun BotonCalidad(titulo: String, op: Opcion, modificador: Modifier, principal: Boolean, alPulsar: () -> Unit) {
    val contenido: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(titulo, fontWeight = FontWeight.Bold)
            Text("${op.etiqueta} · ${op.textoPeso}", fontSize = 11.sp)
        }
    }
    if (principal) Button(onClick = alPulsar, modifier = modificador.height(64.dp), colors = ButtonDefaults.buttonColors(containerColor = Rojo), content = { contenido() })
    else OutlinedButton(onClick = alPulsar, modifier = modificador.height(64.dp), content = { contenido() })
}

// ======================================================================== ajustes

@Composable
private fun DialogoAjustes(alCerrar: () -> Unit, alElegirCarpeta: (Uri) -> Unit) {
    val ctx = LocalContext.current
    val ambito = rememberCoroutineScope()
    var estadoMotor by remember { mutableStateOf("") }
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) alElegirCarpeta(uri) }

    AlertDialog(
        onDismissRequest = alCerrar,
        confirmButton = { TextButton(onClick = alCerrar) { Text("Listo") } },
        title = { Text("Ajustes") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Carpeta de descargas", fontWeight = FontWeight.SemiBold)
                Text(
                    if (Ajustes.destino.isBlank()) "Descargas / DescargadorMedia" else Uri.parse(Ajustes.destino).lastPathSegment.orEmpty(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { selector.launch(null) }) { Text("Elegir carpeta") }
                    OutlinedButton(onClick = { Ajustes.ponerDestino("") }) { Text("Descargas") }
                }
                Spacer(Modifier.height(14.dp))
                Text("Descargas al mismo tiempo", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ajustes.LIMITES.forEach { n ->
                        FilterChip(selected = Ajustes.maxSimultaneas == n, onClick = { Ajustes.ponerSimultaneas(n); Gestor.limiteCambiado() }, label = { Text("$n") })
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Formato de audio", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("mp3", "m4a").forEach { f ->
                        FilterChip(selected = Ajustes.formatoAudio == f, onClick = { Ajustes.ponerFormatoAudio(f) }, label = { Text(f.uppercase()) })
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Tema", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("dark" to "Oscuro", "light" to "Claro", "system" to "Sistema").forEach { (valor, nombre) ->
                        FilterChip(selected = Ajustes.tema == valor, onClick = { Ajustes.ponerTema(valor) }, label = { Text(nombre) })
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Cuenta de YouTube", fontWeight = FontWeight.SemiBold)
                Text(
                    if (Cookies.conectada) "Sesión guardada ✓" else "Si YouTube dice que debes iniciar sesión o confirmar que no eres un robot, inicia sesión aquí (mejor con una cuenta secundaria).",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { ctx.startActivity(Intent(ctx, LoginYoutubeActivity::class.java)) }) {
                        Text(if (Cookies.conectada) "Cambiar cuenta" else "Iniciar sesión")
                    }
                    if (Cookies.conectada) OutlinedButton(onClick = { Cookies.borrar(ctx) }) { Text("Quitar") }
                }
                Spacer(Modifier.height(14.dp))
                Text("Motor de descargas", fontWeight = FontWeight.SemiBold)
                Text("Se actualiza solo una vez al día. Si un sitio deja de funcionar, actualízalo aquí.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                OutlinedButton(onClick = {
                    estadoMotor = "Actualizando…"
                    ambito.launch {
                        estadoMotor = withContext(Dispatchers.IO) {
                            try {
                                YoutubeDL.getInstance().updateYoutubeDL(ctx)
                                "Motor actualizado."
                            } catch (e: Throwable) {
                                "No se pudo actualizar: " + (e.message ?: "sin conexión")
                            }
                        }
                    }
                }) { Text("Actualizar yt-dlp") }
                if (estadoMotor.isNotBlank()) Text(estadoMotor, fontSize = 12.sp)
            }
        },
    )
}
