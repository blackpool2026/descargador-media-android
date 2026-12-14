@file:OptIn(ExperimentalMaterial3Api::class)

package com.descargador.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.math.abs

/** Ventana inferior para elegir Video/Audio y la calidad. La usan la app y la ventana pequeña de "Compartir". */
@Composable
fun HojaEnlace(hoja: Hoja, alCerrar: () -> Unit, alDescargar: (InfoVideo, Opcion) -> Unit) {
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = alCerrar, sheetState = estado, containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp, 0.dp, 20.dp, 20.dp)) {
            when (hoja) {
                is Hoja.Analizando -> {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 44.dp), horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.width(14.dp))
                        Text("Leyendo el enlace…")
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

/** La opción que más se parece a la última calidad que elegiste. */
private fun predeterminada(opciones: List<Opcion>, esAudio: Boolean): Opcion =
    if (esAudio) opciones.minByOrNull { abs(it.kbps - Ajustes.favKbps) } ?: opciones.last()
    else if (Ajustes.favAltura <= 0) opciones.last()
    else opciones.lastOrNull { it.altura in 1..Ajustes.favAltura } ?: opciones.first()

@Composable
private fun ContenidoFicha(info: InfoVideo, alDescargar: (InfoVideo, Opcion) -> Unit) {
    var audio by remember { mutableStateOf(Ajustes.favAudio) }
    val opciones = if (audio) Analisis.opcionesAudio(info.duracionSeg, Ajustes.formatoAudio) else info.opcionesVideo
    var elegida by remember(audio) { mutableStateOf(predeterminada(opciones, audio)) }
    val suave = MaterialTheme.colorScheme.onSurfaceVariant

    Row(verticalAlignment = Alignment.Top) {
        AsyncImage(
            model = info.miniatura.ifBlank { null }, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(104.dp, 60.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(info.titulo, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
            Text(
                listOf(info.autor, Formato.duracion(info.duracionSeg)).filter { it.isNotBlank() && it != "—" }.joinToString("  ·  "),
                color = suave, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val colores = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        )
        FilterChip(selected = !audio, onClick = { audio = false }, label = { Text("Video") }, colors = colores)
        FilterChip(selected = audio, onClick = { audio = true }, label = { Text("Audio · ${Ajustes.formatoAudio.uppercase()}") }, colors = colores)
    }
    Spacer(Modifier.height(6.dp))
    Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
        opciones.forEachIndexed { i, op ->
            val etiqueta = when {
                opciones.size < 2 -> ""
                i == 0 -> "Más baja"
                i == opciones.lastIndex -> "Más alta"
                else -> ""
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { elegida = op }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = elegida == op, onClick = { elegida = op },
                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.secondary),
                )
                Text(op.etiqueta, modifier = Modifier.weight(1f), fontWeight = if (elegida == op) FontWeight.SemiBold else FontWeight.Normal)
                if (etiqueta.isNotBlank()) {
                    Text(
                        etiqueta, fontSize = 10.sp, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                }
                Text(op.textoPeso, color = suave, fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp))
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = { alDescargar(info, elegida) }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
    ) { Text("Descargar  ·  ${elegida.etiqueta}", fontWeight = FontWeight.Bold) }
}
