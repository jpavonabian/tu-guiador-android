// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Jesús Pavón Abián

package es.jesuspavonabian.tuguiador.vistas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.jesuspavonabian.tuguiador.Controlador
import es.jesuspavonabian.tuguiador.R

@Composable
fun RecorridoDetalles(
    controlador: Controlador,
    id: Int,
    onAtras: () -> Unit,
) {
    val recorridos by controlador.recorridos.collectAsStateWithLifecycle()
    val cargado by controlador.cargado.collectAsStateWithLifecycle()
    val recorrido = recorridos.firstOrNull { it.id == id }
    val contexto = LocalContext.current
    // El paso actual se guarda aquí para que no se pierda al cambiar de pestaña.
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    var pasoActual by rememberSaveable { mutableIntStateOf(0) }

    // Si el recorrido ya no existe, se vuelve a la lista. Antes de que termine la carga
    // del archivo no se sabe, así que no se hace nada.
    LaunchedEffect(cargado, recorrido == null) {
        if (cargado && recorrido == null) onAtras()
    }
    if (recorrido == null) return

    Scaffold(modifier = Modifier.fillMaxSize()) { margen ->
        // Todo dentro del scroll: con fuente grande o en horizontal, un botón fijo abajo
        // dejaría casi sin sitio al contenido. El orden de lectura no cambia.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(margen)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                onClick = onAtras,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Text(stringResource(R.string.atras))
            }
            Text(
                text = recorrido.nombre,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .semantics { heading() },
            )
            PrimaryTabRow(selectedTabIndex = pestana) {
                listOf(R.string.recorrido_completo, R.string.paso_a_paso).forEachIndexed { indice, titulo ->
                    Tab(
                        selected = pestana == indice,
                        onClick = { pestana = indice },
                        text = { Text(stringResource(titulo)) },
                    )
                }
            }
            if (pestana == 0) {
                Text(
                    text = recorrido.descripcion,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                recorrido.pasos.forEach { paso ->
                    Text(
                        text = paso,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Button(
                    onClick = { compartirRecorrido(contexto, controlador.obtenerJSONRecorrido(recorrido)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text(stringResource(R.string.compartir))
                }
            } else {
                RecorridoPasoAPaso(
                    pasos = recorrido.pasos,
                    pasoActual = pasoActual,
                    onCambiarPaso = { pasoActual = it },
                )
            }
        }
    }
}
