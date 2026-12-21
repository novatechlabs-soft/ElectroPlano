package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Blueprint
import com.example.model.ElectricalCatalog
import com.example.model.PhaseConfig
import com.example.model.SheetStyle

data class BlueprintFormData(
    val title: String,
    val clientName: String,
    val location: String,
    val engineerName: String,
    val notes: String,
    val voltageV: Int,
    val phaseConfig: PhaseConfig,
    val powerFactor: Double,
    val scaleLabel: String,
    val widthMeters: Double,
    val heightMeters: Double,
    val sheetStyle: SheetStyle
)

@Composable
fun BlueprintMetadataDialog(
    dialogTitle: String,
    confirmLabel: String,
    initial: Blueprint?,
    defaultEngineer: String,
    onDismiss: () -> Unit,
    onConfirm: (BlueprintFormData) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var clientName by remember { mutableStateOf(initial?.clientName ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var engineerName by remember { mutableStateOf(initial?.engineerName ?: defaultEngineer) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var voltageV by remember { mutableStateOf(initial?.voltageV?.toInt() ?: 127) }
    var phaseConfig by remember { mutableStateOf(initial?.let { PhaseConfig.fromCode(it.phaseConfig) } ?: PhaseConfig.SINGLE_PHASE) }
    var powerFactorText by remember { mutableStateOf((initial?.powerFactor ?: 0.90).toString()) }
    var scaleLabel by remember { mutableStateOf(initial?.scaleLabel ?: "1:50") }
    var widthText by remember { mutableStateOf((initial?.widthMeters ?: 12.0).toString()) }
    var heightText by remember { mutableStateOf((initial?.heightMeters ?: 9.0).toString()) }
    var sheetStyle by remember { mutableStateOf(initial?.let { SheetStyle.fromCode(it.sheetStyle) } ?: SheetStyle.WHITE_CAD) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text(dialogTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) showError = false
                    },
                    label = { Text("Nombre del proyecto *") },
                    isError = showError,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blueprint_title_input")
                )
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Cliente / Propietario") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Dirección / Ubicación") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = engineerName,
                    onValueChange = { engineerName = it },
                    label = { Text("Técnico / Ingeniero responsable") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(2.dp))
                Text("Voltaje nominal", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ElectricalCatalog.availableVoltages.forEach { v ->
                        FilterChip(
                            selected = voltageV == v,
                            onClick = { voltageV = v },
                            label = { Text("${v}V") }
                        )
                    }
                }

                Text("Sistema de fases", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PhaseConfig.entries.forEach { p ->
                        FilterChip(
                            selected = phaseConfig == p,
                            onClick = { phaseConfig = p },
                            label = { Text(p.code) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { widthText = it },
                        label = { Text("Ancho (m)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it },
                        label = { Text("Largo (m)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = powerFactorText,
                    onValueChange = { powerFactorText = it },
                    label = { Text("Factor de potencia (cos φ)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Escala de dibujo", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ElectricalCatalog.availableScales.forEach { sc ->
                        FilterChip(
                            selected = scaleLabel == sc,
                            onClick = { scaleLabel = sc },
                            label = { Text(sc) }
                        )
                    }
                }

                Text("Estilo de hoja en editor", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SheetStyle.entries.forEach { st ->
                        FilterChip(
                            selected = sheetStyle == st,
                            onClick = { sheetStyle = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas técnicas (opcional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        showError = true
                        return@Button
                    }
                    onConfirm(
                        BlueprintFormData(
                            title = title,
                            clientName = clientName,
                            location = location,
                            engineerName = engineerName,
                            notes = notes,
                            voltageV = voltageV,
                            phaseConfig = phaseConfig,
                            powerFactor = powerFactorText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.5, 1.0) ?: 0.9,
                            scaleLabel = scaleLabel,
                            widthMeters = widthText.replace(",", ".").toDoubleOrNull()?.coerceIn(3.0, 200.0) ?: 12.0,
                            heightMeters = heightText.replace(",", ".").toDoubleOrNull()?.coerceIn(3.0, 200.0) ?: 9.0,
                            sheetStyle = sheetStyle
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_blueprint_dialog_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
