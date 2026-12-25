package com.example.panels.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Blueprint
import com.example.panels.data.PanelRepository
import com.example.panels.model.ElectricalPanel
import com.example.panels.model.PanelKind
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.catch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelScreen(
    repository: PanelRepository,
    blueprints: List<Blueprint>,
    onBack: () -> Unit,
    onOpenPanel: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var panels by remember { mutableStateOf<List<ElectricalPanel>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(repository) {
        repository.observePanels()
            .catch { error ->
                loadError = error.localizedMessage ?: "No se pudieron cargar los tableros."
                loading = false
            }
            .collect { result ->
                panels = result
                loading = false
                loadError = null
            }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Tableros eléctricos") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Nuevo tablero")
                    }
                }
            )
        },
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Nuevo tablero") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
        ) {
            Text(
                "Diseña tableros independientes o vinculados a tus planos.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)
            )
            when {
                loading -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                loadError != null -> Text(loadError!!, color = MaterialTheme.colorScheme.error)
                panels.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.ElectricalServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Todavía no tienes tableros", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Crea uno para comenzar con un arranque monofásico, trifásico o estrella-triángulo.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { showCreateDialog = true }) { Text("Crear primer tablero") }
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(panels, key = { it.id }) { panel ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenPanel(panel.id) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(panel.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    PanelKind.fromCode(panel.kind).label,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "${panel.enclosureWidthMm.toInt()} × ${panel.enclosureHeightMm.toInt()} × ${panel.enclosureDepthMm.toInt()} mm",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    if (panel.linkedBlueprintId.isBlank()) "Tablero independiente" else "Vinculado a un plano",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "${panel.componentCount} componentes · ${panel.connectionCount} conexiones · Vista ${panel.viewMode}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var selectedKind by remember { mutableStateOf(PanelKind.MOTOR_THREE_PHASE) }
        var linkedBlueprintId by remember { mutableStateOf("") }
        var saving by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!saving) showCreateDialog = false },
            title = { Text("Crear tablero eléctrico") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nombre del tablero") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Descripción (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Tipo de tablero", fontWeight = FontWeight.SemiBold)
                    PanelKind.entries.forEach { kind ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedKind = kind },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedKind == kind, onClick = { selectedKind = kind })
                            Text(kind.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Asociar a un plano", fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { linkedBlueprintId = "" },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = linkedBlueprintId.isBlank(), onClick = { linkedBlueprintId = "" })
                        Text("Independiente")
                    }
                    blueprints.forEach { blueprint ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { linkedBlueprintId = blueprint.id },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = linkedBlueprintId == blueprint.id,
                                onClick = { linkedBlueprintId = blueprint.id }
                            )
                            Text(blueprint.title, maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            repository.createPanel(
                                name = name,
                                description = description,
                                kind = selectedKind.code,
                                linkedBlueprintId = linkedBlueprintId
                            ).fold(
                                onSuccess = {
                                    showCreateDialog = false
                                    snackbar.showSnackbar("Tablero creado y guardado.")
                                },
                                onFailure = { error ->
                                    saving = false
                                    snackbar.showSnackbar(error.localizedMessage ?: "No se pudo crear el tablero.")
                                }
                            )
                        }
                    }
                ) { Text(if (saving) "Guardando…" else "Crear tablero") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }, enabled = !saving) { Text("Cancelar") }
            }
        )
    }
}
