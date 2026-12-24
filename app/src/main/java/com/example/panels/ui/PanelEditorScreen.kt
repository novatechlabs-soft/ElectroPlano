package com.example.panels.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.panels.data.PanelRepository
import com.example.panels.model.ElectricalPanel
import com.example.panels.model.PanelCatalog
import com.example.panels.model.PanelComponent
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelEditorScreen(
    panelId: String,
    repository: PanelRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var panel by remember { mutableStateOf<ElectricalPanel?>(null) }
    var components by remember { mutableStateOf<List<PanelComponent>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showCatalog by remember { mutableStateOf(false) }
    var savingEnclosure by remember { mutableStateOf(false) }

    LaunchedEffect(panelId, repository) {
        repository.observePanel(panelId)
            .catch {
                error = it.localizedMessage ?: "No se pudo cargar el tablero."
                loading = false
            }
            .collect {
                panel = it
                loading = false
            }
    }
    LaunchedEffect(panelId, repository) {
        repository.observeComponents(panelId)
            .catch {
                error = it.localizedMessage ?: "No se pudieron cargar los componentes."
                loading = false
            }
            .collect { components = it }
    }

    var widthText by remember(panel?.enclosureWidthMm) {
        mutableStateOf(panel?.enclosureWidthMm?.toInt()?.toString().orEmpty())
    }
    var heightText by remember(panel?.enclosureHeightMm) {
        mutableStateOf(panel?.enclosureHeightMm?.toInt()?.toString().orEmpty())
    }
    var depthText by remember(panel?.enclosureDepthMm) {
        mutableStateOf(panel?.enclosureDepthMm?.toInt()?.toString().orEmpty())
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(panel?.name ?: "Editor de tablero") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showCatalog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Agregar componente")
                    }
                }
            )
        },
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { showCatalog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Componentes") }
            )
        }
    ) { padding ->
        when {
            loading -> CircularProgressIndicator(Modifier.padding(padding).padding(24.dp))
            panel == null -> Text(
                error ?: "No se encontró el tablero.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(padding).padding(20.dp)
            )
            else -> {
                val currentPanel = panel!!
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            currentPanel.kind.replace('_', ' '),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Gabinete", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = widthText,
                                        onValueChange = { widthText = it.filter(Char::isDigit).take(4) },
                                        label = { Text("Ancho mm") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = heightText,
                                        onValueChange = { heightText = it.filter(Char::isDigit).take(4) },
                                        label = { Text("Alto mm") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = depthText,
                                        onValueChange = { depthText = it.filter(Char::isDigit).take(4) },
                                        label = { Text("Prof. mm") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                                Button(
                                    enabled = !savingEnclosure,
                                    onClick = {
                                        val width = widthText.toDoubleOrNull()
                                        val height = heightText.toDoubleOrNull()
                                        val depth = depthText.toDoubleOrNull()
                                        if (width == null || height == null || depth == null) {
                                            scope.launch { snackbar.showSnackbar("Ingresa las tres dimensiones.") }
                                        } else {
                                            savingEnclosure = true
                                            scope.launch {
                                                repository.updateEnclosure(panelId, width, height, depth).fold(
                                                    onSuccess = { snackbar.showSnackbar("Dimensiones guardadas.") },
                                                    onFailure = { snackbar.showSnackbar(it.localizedMessage ?: "No se pudieron guardar las dimensiones.") }
                                                )
                                                savingEnclosure = false
                                            }
                                        }
                                    }
                                ) { Text(if (savingEnclosure) "Guardando…" else "Guardar dimensiones") }
                            }
                        }
                    }
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Visor 3D del gabinete", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Arrastra para girar y usa dos dedos para acercar o alejar. Los equipos se muestran inicialmente como volúmenes 3D a escala.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = currentPanel.viewMode == "CAD",
                                        onClick = {
                                            scope.launch {
                                                repository.updateViewMode(panelId, "CAD").fold(
                                                    onSuccess = { snackbar.showSnackbar("Vista CAD seleccionada.") },
                                                    onFailure = { snackbar.showSnackbar(it.localizedMessage ?: "No se pudo cambiar la vista.") }
                                                )
                                            }
                                        },
                                        label = { Text("CAD técnico") }
                                    )
                                    FilterChip(
                                        selected = currentPanel.viewMode == "REALISTIC",
                                        onClick = {
                                            scope.launch {
                                                repository.updateViewMode(panelId, "REALISTIC").fold(
                                                    onSuccess = { snackbar.showSnackbar("Vista realista seleccionada.") },
                                                    onFailure = { snackbar.showSnackbar(it.localizedMessage ?: "No se pudo cambiar la vista.") }
                                                )
                                            }
                                        },
                                        label = { Text("Realista") }
                                    )
                                }
                                Panel3DPreview(
                                    panel = currentPanel,
                                    components = components,
                                    viewMode = currentPanel.viewMode,
                                    modifier = Modifier.fillMaxWidth().height(320.dp)
                                )
                            }
                        }
                    }
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text("Distribución frontal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Vista técnica 2D de ubicación. El visor 3D interactivo se integrará en la siguiente etapa.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                CabinetFrontPreview(currentPanel, components, Modifier.fillMaxWidth().height(260.dp))
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Componentes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${components.size}", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (components.isEmpty()) {
                        item {
                            Text(
                                "El gabinete está vacío. Agrega protecciones, contactores, relés y borneras desde la biblioteca.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(components, key = { it.id }) { component ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(component.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${component.widthMm.toInt()} × ${component.heightMm.toInt()} × ${component.depthMm.toInt()} mm · X ${component.xMm.toInt()} / Y ${component.yMm.toInt()} mm",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Bornes: ${component.terminalIds.joinToString()}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        repository.deleteComponent(panelId, component.id).fold(
                                            onSuccess = { snackbar.showSnackbar("Componente eliminado.") },
                                            onFailure = { snackbar.showSnackbar(it.localizedMessage ?: "No se pudo eliminar.") }
                                        )
                                    }
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Eliminar componente")
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showCatalog) {
        AlertDialog(
            onDismissRequest = { showCatalog = false },
            title = { Text("Biblioteca de componentes") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PanelCatalog.items, key = { it.id }) { item ->
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val current = panel
                                if (current == null) return@TextButton
                                val index = components.size
                                val columns = (current.enclosureWidthMm / 75.0).toInt().coerceAtLeast(1)
                                val x = (20.0 + (index % columns) * 75.0)
                                    .coerceAtMost((current.enclosureWidthMm - item.widthMm).coerceAtLeast(0.0))
                                val y = (20.0 + (index / columns) * 110.0)
                                    .coerceAtMost((current.enclosureHeightMm - item.heightMm).coerceAtLeast(0.0))
                                scope.launch {
                                    repository.saveComponent(panelId, item.createComponent(xMm = x, yMm = y)).fold(
                                        onSuccess = {
                                            showCatalog = false
                                            snackbar.showSnackbar("${item.name} agregado al tablero.")
                                        },
                                        onFailure = { snackbar.showSnackbar(it.localizedMessage ?: "No se pudo agregar el componente.") }
                                    )
                                }
                            }
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(item.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${item.widthMm.toInt()} × ${item.heightMm.toInt()} × ${item.depthMm.toInt()} mm · ${item.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCatalog = false }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun CabinetFrontPreview(
    panel: ElectricalPanel,
    components: List<PanelComponent>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        val usableWidth = size.width
        val usableHeight = size.height
        val scale = min(
            usableWidth / panel.enclosureWidthMm.toFloat(),
            usableHeight / panel.enclosureHeightMm.toFloat()
        )
        val cabinetWidth = panel.enclosureWidthMm.toFloat() * scale
        val cabinetHeight = panel.enclosureHeightMm.toFloat() * scale
        val left = (size.width - cabinetWidth) / 2f
        val top = (size.height - cabinetHeight) / 2f
        drawRect(
            color = Color(0xFF64748B),
            topLeft = Offset(left, top),
            size = Size(cabinetWidth, cabinetHeight),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
        )
        drawRect(
            color = Color(0x2264748B),
            topLeft = Offset(left + 5f, top + 5f),
            size = Size((cabinetWidth - 10f).coerceAtLeast(0f), (cabinetHeight - 10f).coerceAtLeast(0f))
        )
        components.forEachIndexed { index, component ->
            val x = left + component.xMm.toFloat() * scale
            val y = top + component.yMm.toFloat() * scale
            val w = (component.widthMm.toFloat() * scale).coerceAtLeast(5f)
            val h = (component.heightMm.toFloat() * scale).coerceAtLeast(8f)
            val palette = listOf(
                Color(0xFF2563EB), Color(0xFF0F766E), Color(0xFFB45309),
                Color(0xFF7C3AED), Color(0xFF475569)
            )
            drawRect(
                color = palette[index % palette.size],
                topLeft = Offset(x, y),
                size = Size(w.coerceAtMost(cabinetWidth), h.coerceAtMost(cabinetHeight))
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(x, y),
                size = Size(w.coerceAtMost(cabinetWidth), h.coerceAtMost(cabinetHeight)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
            )
        }
    }
}
