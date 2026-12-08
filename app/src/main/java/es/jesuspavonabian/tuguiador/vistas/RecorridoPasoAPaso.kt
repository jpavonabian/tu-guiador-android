// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Jesús Pavón Abián

package es.jesuspavonabian.tuguiador.vistas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import es.jesuspavonabian.tuguiador.R

// Va dentro de la columna desplazable de RecorridoDetalles.
@Composable
fun RecorridoPasoAPaso(
    pasos: List<String>,
    pasoActual: Int,
    onCambiarPaso: (Int) -> Unit,
) {
    if (pasos.isEmpty()) {
        Text(
            text = stringResource(R.string.recorrido_sin_pasos),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(16.dp),
        )
        return
    }
    // Evita salirse de los pasos si el recorrido cambia y tiene menos pasos.
    val indice = pasoActual.coerceIn(0, pasos.lastIndex)
    val posicion = stringResource(R.string.paso_de_total, indice + 1, pasos.size)
    val estiloPosicion = MaterialTheme.typography.titleMedium.toSpanStyle()

    // Posición y paso en un solo texto con región activa: el foco se queda en el botón pulsado
    // y TalkBack anuncia el paso nuevo.
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontSize = estiloPosicion.fontSize, fontWeight = estiloPosicion.fontWeight)) {
                append(posicion)
            }
            append("\n")
            append(pasos[indice])
        },
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Button(
            onClick = { onCambiarPaso(indice - 1) },
            enabled = indice > 0,
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.anterior))
        }
        Button(
            onClick = { onCambiarPaso(indice + 1) },
            enabled = indice < pasos.lastIndex,
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.siguiente))
        }
    }
}
