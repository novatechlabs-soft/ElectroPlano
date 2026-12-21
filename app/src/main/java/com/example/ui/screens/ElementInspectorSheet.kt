package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.BlueprintComponent
import com.example.model.BlueprintRoom
import com.example.model.ElectricalCatalog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComponentInspectorSheet(
    component: BlueprintComponent,
    onSave: (BlueprintComponent) -> Unit,
    onRotate: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val def = remember(component.typeKey) { ElectricalCatalog.get(component.typeKey) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var label by remember(component.id) { mutableStateOf(component.label) }
    var circuit by remember(component.id) { mutableStateOf(component.circuitName) }
    var powerText by remember(component.id) { mutableStateOf(component.powerWatts.toInt().toString()) }
    var breakerAmps by remember(component.id) { mutableIntStateOf(component.breakerAmps.toInt()) }
    var wireGauge by remember(component.id) { mutableStateOf(component.wireGauge) }
    var mountHeightText by remember(component.id) { mutableStateOf(component.mountHeightM.toString()) }
    var notes by remember(component.id) { mutableStateOf(component.notes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(def.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${def.code} · ${def.description}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Cerrar")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onRotate, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.RotateRight, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Girar")
                }
                OutlinedButton(onClick = onDuplicate, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Duplicar")
                }
                OutlinedButton(
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Etiqueta") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = circuit,
                    onValueChange = { circuit = it },
                    label = { Text("Circuito") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = powerText,
                    onValueChange = { powerText = it },
                    label = { Text("Potencia (W)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = mountHeightText,
                    onValueChange = { mountHeightText = it },
                    label = { Text("Altura montaje (m)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Breaker asignado (A)", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ElectricalCatalog.availableBreakerRatings.forEach { amps ->
                    FilterChip(
                        selected = breakerAmps == amps,
                        onClick = { breakerAmps = amps },
                        label = { Text(if (amps == 0) "N/A" else "${amps}A") }
                    )
                }
            }

            Text("Calibre de conductor", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ElectricalCatalog.availableWireGauges.forEach { g ->
                    FilterChip(
                        selected = wireGauge == g,
                        onClick = { wireGauge = g },
                        label = { Text(g) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Nota técnica (opcional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        component.copy(
                            label = label.trim().take(40),
                            circuitName = circuit.trim().ifBlank { "C1" }.take(30),
                            powerWatts = powerText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 500000.0) ?: component.powerWatts,
                            breakerAmps = breakerAmps.toLong(),
                            wireGauge = wireGauge,
                            mountHeightM = mountHeightText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: component.mountHeightM,
                            notes = notes.trim().take(300)
                        )
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Guardar propiedades", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomInspectorSheet(
    room: BlueprintRoom,
    onSave: (BlueprintRoom) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(room.id) { mutableStateOf(room.name) }
    var wText by remember(room.id) { mutableStateOf(room.widthMeters.toString()) }
    var hText by remember(room.id) { mutableStateOf(room.heightMeters.toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Editar estancia", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = {
                    onDelete()
                    onDismiss()
                }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar estancia", tint = MaterialTheme.colorScheme.error)
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre (ej. Sala, Cocina, Baño)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = wText,
                    onValueChange = { wText = it },
                    label = { Text("Ancho (m)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = hText,
                    onValueChange = { hText = it },
                    label = { Text("Largo (m)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    onSave(
                        room.copy(
                            name = name.trim().ifBlank { "Estancia" }.take(60),
                            widthMeters = wText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.5, 200.0) ?: room.widthMeters,
                            heightMeters = hText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.5, 200.0) ?: room.heightMeters
                        )
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Guardar estancia", fontWeight = FontWeight.Bold)
            }
        }
    }
}
