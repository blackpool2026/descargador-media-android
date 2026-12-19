@file:OptIn(ExperimentalMaterial3Api::class)

package com.descargador.media

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ======================================================================== estructura: 3 pestañas

@Composable
fun PantallaPrincipal(vm: PrincipalVM, alElegirCarpeta: (Uri) -> Unit) {
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    val hoja by vm.hoja.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Box(Modifier.weight(1f)) {
            when (pestana) {
                0 -> PestanaDescargar(vm)
                1 -> PestanaBiblioteca()
                else -> PestanaAjustes(alElegirCarpeta)
            }
        }
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            val colores = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary, selectedTextColor = MaterialTheme.colorScheme.onSurface,
                indicatorColor = MaterialTheme.colorScheme.primary,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(
                Triple("Descargar", Icons.Default.Download, 0),
                Triple("Biblioteca", Icons.Default.VideoLibrary, 1),
                Triple("Ajustes", Icons.Default.Settings, 2),
            ).forEach { (texto, icono, i) ->
                NavigationBarItem(
                    selected = pestana == i, onClick = { pestana = i }, icon = { Icon(icono, texto) },
                    label = { Text(texto, fontSize = 12.sp) }, colors = colores,
                )
            }
        }
    }
    hoja?.let { HojaEnlace(it, alCerrar = { vm.cerrarHoja() }, alDescargar = { info, op -> vm.descargar(info, op) }) }
}

// ======================================================================== pestaña Descargar

@Composable
private fun PestanaDescargar(vm: PrincipalVM) {
    val ctx = LocalContext.current
    val tareas by Gestor.tareas.collectAsStateWithLifecycle()
    var enlace by remember { mutableStateOf("") }
    val suave = MaterialTheme.colorScheme.onSurfaceVariant
    val cola = tareas.filter { it.estado != Estado.COMPLETADO }
    val copiado by vm.portapapeles.collectAsStateWithLifecycle()

    fun ir() { if (enlace.isNotBlank()) { vm.recibirEnlace(enlace); enlace = "" } }

    Column(Modifier.fillMaxSize()) {
        // Cabecera con marca
        Row(Modifier.fillMaxWidth().padding(20.dp, 16.dp, 20.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_baja), null, Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)))
            Spacer(Modifier.width(14.dp))
            Column {
                Text("ABYSSAL", fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                Text("Videos y música de cualquier app", fontSize = 12.sp, color = suave)
            }
        }

        // Barra grande: pegar / ir
        Row(
            Modifier.fillMaxWidth().padding(20.dp, 14.dp).clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(32.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Download, null, tint = suave, modifier = Modifier.padding(start = 18.dp))
            TextField(
                value = enlace, onValueChange = { enlace = it }, singleLine = true, modifier = Modifier.weight(1f),
                placeholder = { Text("Pega un enlace", color = suave) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { ir() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            Box(
                Modifier.padding(6.dp).size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable {
                    if (enlace.isBlank()) enlace = leerPortapapeles(ctx) else ir()
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (enlace.isBlank()) Icons.Default.ContentPaste else Icons.Default.ArrowForward,
                    if (enlace.isBlank()) "Pegar" else "Analizar", tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }

        copiado?.let { url ->
            Row(
                Modifier.fillMaxWidth().padding(20.dp, 0.dp, 20.dp, 6.dp).clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.ContentPaste, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Enlace copiado", fontSize = 12.sp, color = suave)
                    Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                }
                TextButton(onClick = { vm.recibirEnlace(url) }) { Text("Descargar", fontWeight = FontWeight.Bold) }
                IconButton(onClick = { vm.descartarPortapapeles() }) { Icon(Icons.Default.Close, "Descartar", tint = suave) }
            }
        }

        Row(Modifier.padding(24.dp, 8.dp, 12.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("En curso", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("${cola.count { !it.estado.finalizado }} activas · ${Ajustes.maxSimultaneas} a la vez", color = suave, fontSize = 12.sp)
            }
            if (cola.any { it.estado == Estado.CANCELADO }) TextButton(onClick = { Gestor.limpiarFinalizadas() }) { Text("Limpiar") }
        }

        if (cola.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(28.dp, 20.dp)) {
                Text("Nada en la cola", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                listOf(
                    "Abre un video en YouTube, TikTok, Instagram o Facebook.",
                    "Pulsa Compartir y elige Abyssal.",
                    "Elige Video o Audio y la calidad. Listo.",
                ).forEachIndexed { i, t ->
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        Text("${i + 1}", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                        Text(t, color = suave, fontSize = 14.sp)
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) { items(cola.reversed(), key = { it.id }) { TarjetaTarea(it) } }
        }
    }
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
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                AsyncImage(
                    model = t.miniatura.ifBlank { null }, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(88.dp, 52.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.titulo.ifBlank { "Leyendo el enlace…" }, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pastilla(t.estado)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (t.esAudio) "${t.formatoAudio.uppercase()} · ${t.kbps} kbps" else if (t.altura > 0) "${t.altura}p" else "Mejor calidad",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (t.progreso / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = colorEstado(t.estado), trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            val detalle = when {
                t.mensaje.isNotBlank() -> t.mensaje
                t.estado == Estado.DESCARGANDO -> "${t.progreso.toInt()} %  ·  quedan ${Formato.eta(t.etaSeg)}"
                t.estado == Estado.EN_COLA -> "Esperando su turno…"
                else -> ""
            }
            if (detalle.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    detalle, fontSize = 12.sp,
                    color = if (t.estado == Estado.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                    Estado.ERROR, Estado.CANCELADO -> {
                        AccionTexto("Reintentar", Icons.Default.Refresh) { Gestor.reanudar(t.id) }
                        AccionTexto("Quitar", Icons.Default.Delete) { Gestor.quitar(t.id) }
                    }
                    Estado.COMPLETADO -> if (t.uriFinal.isNotBlank()) AccionTexto("Abrir", Icons.Default.FolderOpen) { abrirArchivo(ctx, t) }
                    Estado.PROCESANDO -> {}
                }
            }
        }
    }
}

@Composable
private fun AccionTexto(texto: String, icono: ImageVector, alPulsar: () -> Unit) {
    TextButton(onClick = alPulsar) {
        Icon(icono, null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(texto, fontSize = 13.sp)
    }
}

@Composable
private fun colorEstado(e: Estado): Color = when (e) {
    Estado.COMPLETADO -> VerdeApagado
    Estado.ERROR -> MaterialTheme.colorScheme.error
    Estado.PAUSADO, Estado.CANCELADO -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.secondary
}

@Composable
private fun Pastilla(e: Estado) {
    val c = colorEstado(e)
    Text(
        e.texto, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.copy(alpha = 0.14f)).padding(8.dp, 3.dp),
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

// ======================================================================== pestaña Biblioteca

@Composable
private fun PestanaBiblioteca() {
    val ctx = LocalContext.current
    val tareas by Gestor.tareas.collectAsStateWithLifecycle()
    val listas = tareas.filter { it.estado == Estado.COMPLETADO }.reversed()
    val suave = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxSize()) {
        Text("Biblioteca", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(24.dp, 20.dp, 24.dp, 4.dp))
        Text("${listas.size} descargados", color = suave, fontSize = 12.sp, modifier = Modifier.padding(24.dp, 0.dp, 24.dp, 8.dp))
        if (listas.isEmpty()) {
            Text("Aquí aparecerá lo que descargues.", color = suave, modifier = Modifier.padding(24.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 0.dp, 12.dp, 24.dp)) {
                items(listas, key = { it.id }) { t ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { abrirArchivo(ctx, t) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = t.miniatura.ifBlank { null }, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(96.dp, 56.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (t.esAudio) Icons.Default.MusicNote else Icons.Default.Movie, null, tint = suave, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (t.esAudio) "${t.formatoAudio.uppercase()} · ${t.kbps} kbps" else if (t.altura > 0) "${t.altura}p" else "Video",
                                    color = suave, fontSize = 12.sp,
                                )
                            }
                        }
                        IconButton(onClick = { Gestor.quitar(t.id) }) { Icon(Icons.Default.Delete, "Quitar de la lista", tint = suave) }
                    }
                }
            }
        }
    }
}

// ======================================================================== pestaña Ajustes

@Composable
private fun PestanaAjustes(alElegirCarpeta: (Uri) -> Unit) {
    val ctx = LocalContext.current
    val ambito = rememberCoroutineScope()
    var estadoMotor by remember { mutableStateOf("") }
    var dialogo by remember { mutableStateOf("") }
    val selector = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> if (uri != null) alElegirCarpeta(uri) }

    val nombreTema = mapOf("dark" to "Oscuro", "light" to "Claro", "system" to "Sistema")[Ajustes.tema] ?: "Oscuro"
    val carpeta = if (Ajustes.destino.isBlank()) "Descargas / DescargadorMedia" else Uri.parse(Ajustes.destino).lastPathSegment.orEmpty()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Text("Ajustes", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(24.dp, 20.dp, 24.dp, 8.dp))

        Seccion("Descarga")
        Fila("Carpeta de descargas", carpeta, Icons.Default.Folder) { dialogo = "carpeta" }
        Fila("Descargas a la vez", "${Ajustes.maxSimultaneas}", Icons.Default.Tune) { dialogo = "simultaneas" }
        Fila("Formato de audio", Ajustes.formatoAudio.uppercase(), Icons.Default.MusicNote) { dialogo = "audio" }

        Seccion("Velocidad")
        FilaInterruptor(
            "Descarga con un toque", "Al compartir, empieza sola con tu calidad favorita, sin preguntar",
            Ajustes.unToque, Icons.Default.FlashOn,
        ) { Ajustes.ponerUnToque(it) }
        Fila("Calidad favorita", Ajustes.textoFavorita, Icons.Default.HighQuality) { dialogo = "favorita" }
        FilaInterruptor(
            "Descarga acelerada", "Baja varias partes a la vez cuando la página lo permite",
            Ajustes.turbo, Icons.Default.Speed,
        ) { Ajustes.ponerTurbo(it) }

        Seccion("Apariencia")
        Fila("Tema", nombreTema, Icons.Default.DarkMode) { dialogo = "tema" }

        Seccion("Cuenta")
        Cookies.SITIOS.forEach { sitio ->
            Fila(
                "Cuenta de ${sitio.nombre}", if (Cookies.conectada(sitio.id)) "Sesión guardada" else "No conectada", Icons.Default.AccountCircle,
            ) {
                if (Cookies.conectada(sitio.id)) dialogo = "cuenta:${sitio.id}"
                else ctx.startActivity(Intent(ctx, LoginYoutubeActivity::class.java).putExtra("sitio", sitio.id))
            }
        }
        Text(
            "Si un video dice que debes iniciar sesión (YouTube, Facebook, Instagram…), entra aquí con tu cuenta (mejor una secundaria) y vuelve a intentarlo.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp, 0.dp, 24.dp, 4.dp),
        )

        Seccion("Motor")
        Fila("Actualizar motor (yt-dlp)", estadoMotor, Icons.Default.SystemUpdate) {
            estadoMotor = "Actualizando…"
            ambito.launch {
                estadoMotor = withContext(Dispatchers.IO) {
                    try {
                        YoutubeDL.getInstance().updateYoutubeDL(ctx)
                        "Actualizado"
                    } catch (e: Throwable) {
                        "Sin conexión"
                    }
                }
            }
        }

        Seccion("Información")
        Fila("Abyssal", "v0.6", Icons.Default.Info) {}
    }

    when (dialogo) {
        "carpeta" -> DialogoOpciones(
            "Carpeta de descargas", listOf("descargas" to "Descargas / DescargadorMedia", "otra" to "Elegir otra carpeta…"),
            if (Ajustes.destino.isBlank()) "descargas" else "otra", { dialogo = "" },
        ) { if (it == "descargas") Ajustes.ponerDestino("") else selector.launch(null) }
        "simultaneas" -> DialogoOpciones(
            "Descargas a la vez", Ajustes.LIMITES.map { "$it" to "$it" }, "${Ajustes.maxSimultaneas}", { dialogo = "" },
        ) { Ajustes.ponerSimultaneas(it.toInt()); Gestor.limiteCambiado() }
        "audio" -> DialogoOpciones(
            "Formato de audio", listOf("mp3" to "MP3", "m4a" to "M4A"), Ajustes.formatoAudio, { dialogo = "" },
        ) { Ajustes.ponerFormatoAudio(it) }
        "favorita" -> DialogoOpciones(
            "Calidad favorita",
            listOf(
                "v360" to "Video · 360p", "v480" to "Video · 480p", "v720" to "Video · 720p", "v1080" to "Video · 1080p",
                "v0" to "Video · la mejor disponible", "a128" to "Audio · 128 kbps", "a192" to "Audio · 192 kbps", "a320" to "Audio · 320 kbps",
            ),
            if (Ajustes.favAudio) "a${Ajustes.favKbps}" else "v${Ajustes.favAltura}", { dialogo = "" },
        ) { v ->
            val n = v.drop(1).toInt()
            if (v.startsWith("a")) Ajustes.ponerFavorita(true, Ajustes.favAltura, n) else Ajustes.ponerFavorita(false, n, Ajustes.favKbps)
        }
        "tema" -> DialogoOpciones(
            "Tema", listOf("dark" to "Oscuro", "light" to "Claro", "system" to "Sistema"), Ajustes.tema, { dialogo = "" },
        ) { Ajustes.ponerTema(it) }
        else -> if (dialogo.startsWith("cuenta:")) {
            val sitio = Cookies.sitio(dialogo.removePrefix("cuenta:"))
            if (sitio != null) DialogoOpciones(
                "Cuenta de ${sitio.nombre}", listOf("renovar" to "Volver a iniciar sesión", "quitar" to "Quitar sesión"), "", { dialogo = "" },
            ) { v ->
                if (v == "renovar") ctx.startActivity(Intent(ctx, LoginYoutubeActivity::class.java).putExtra("sitio", sitio.id))
                else Cookies.borrar(ctx, sitio)
            }
        }
    }
}

@Composable
private fun Seccion(titulo: String) {
    Text(
        titulo, fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(24.dp, 18.dp, 24.dp, 4.dp),
    )
}

@Composable
private fun Fila(titulo: String, valor: String, icono: ImageVector, alPulsar: () -> Unit) {
    val suave = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clickable(onClick = alPulsar).padding(24.dp, 14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icono, null, tint = suave, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Text(titulo, modifier = Modifier.weight(1f), fontSize = 15.sp)
        if (valor.isNotBlank()) Text(valor, color = suave, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp).width(130.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        Icon(Icons.Default.ChevronRight, null, tint = suave, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun FilaInterruptor(titulo: String, detalle: String, valor: Boolean, icono: ImageVector, alCambiar: (Boolean) -> Unit) {
    val suave = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clickable { alCambiar(!valor) }.padding(24.dp, 12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icono, null, tint = suave, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 15.sp)
            Text(detalle, fontSize = 12.sp, color = suave)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = valor, onCheckedChange = alCambiar,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = MaterialTheme.colorScheme.secondary,
            ),
        )
    }
}

@Composable
private fun DialogoOpciones(
    titulo: String, opciones: List<Pair<String, String>>, actual: String, alCerrar: () -> Unit, alElegir: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = alCerrar, title = { Text(titulo) },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } },
        text = {
            Column {
                opciones.forEach { (valor, nombre) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { alElegir(valor); alCerrar() }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = valor == actual, onClick = { alElegir(valor); alCerrar() },
                            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.secondary),
                        )
                        Text(nombre)
                    }
                }
            }
        },
    )
}
