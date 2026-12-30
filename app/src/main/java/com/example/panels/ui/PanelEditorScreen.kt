package com.example.panels.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.panels.data.PanelRepository
import com.example.panels.model.ElectricalPanel
import com.example.panels.model.PanelCatalog
import com.example.panels.model.PanelComponent
import com.example.panels.model.PanelConnection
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
    var connections by remember { mutableStateOf<List<PanelConnection>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showCatalog by remember { mutableStateOf(false) }
    var editingComponent by remember { mutableStateOf<PanelComponent?>(null) }
    var editingRouteConnection by remember { mutableStateOf<PanelConnection?>(null) }
    var savingEnclosure by remember { mutableStateOf(false) }
    var showConnectionDialog by remember { mutableStateOf(false) }
    var fromComponentId by remember { mutableStateOf("") }
    var toComponentId by remember { mutableStateOf("") }
    var fromTerminalId by remember { mutableStateOf("") }
    var toTerminalId by remember { mutableStateOf("") }
    var fromMenuExpanded by remember { mutableStateOf(false) }
    var toMenuExpanded by remember { mutableStateOf(false) }
    var fromTerminalExpanded by remember { mutableStateOf(false) }
    var toTerminalExpanded by remember { mutableStateOf(false) }
    var connectionKind by remember { mutableStateOf("CONTROL") }
    var conductorSection by remember { mutableStateOf("1.5") }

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

    LaunchedEffect(panelId, repository) {
        repository.observeConnections(panelId)
            .catch {
                error = it.localizedMessage ?: "No se pudieron cargar las conexiones."
            }
            .collect { connections = it }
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
                                    connections = connections,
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
                                    "Vista frontal sincronizada con las posiciones guardadas y el visor 3D.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                CabinetFrontPreview(
                                    currentPanel,
                                    components,
                                    onMoveComponent = { moved ->
                                        scope.launch {
                                            repository.saveComponent(panelId, moved).fold(
                                                onSuccess = { snackbar.showSnackbar("${moved.name}: nueva posición guardada.") },
                                                onFailure = { snackbar.showSnackbar(it.localizedMessage ?: "No se pudo mover el componente.") }
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(260.dp)
                                )
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Conexiones eléctricas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${connections.size}", color = MaterialTheme.colorScheme.primary)
                                }
                                Text(
                                    "Los conductores guardados se representan en el visor 3D y se conservan al cambiar entre CAD y realista.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                connections.forEach { connection ->
                                    val fromName = components.firstOrNull { it.id == connection.fromComponentId }?.name ?: "Equipo"
                                    val toName = components.firstOrNull { it.id == connection.toComponentId }?.name ?: "Equipo"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${connection.fromTerminalId} · $fromName  →  ${connection.toTerminalId} · $toName",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Text(
                                                "${connection.circuitKind} · ${connection.conductorSectionMm2} mm²",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(onClick = { editingRouteConnection = connection }) {
                                                Icon(Icons.Filled.Edit, contentDescription = null)
                                                Text(if (connection.routePoints.isEmpty()) "Trazar recorrido" else "Editar recorrido (${connection.routePoints.size} puntos)")
                                            }
                                        }
                                        IconButton(onClick = {
                                            scope.launch {
                                                repository.deleteConnection(panelId, connection.id).fold(
                                                    onSuccess = { snackbar.showSnackbar("Conexión eliminada.") },
                                                    onFailure = { snackbar.showSnackbar(it.localizedMessage ?: "No se pudo eliminar la conexión.") }
                                                )
                                            }
                                        }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar conexión")
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (components.size < 2) {
                                            scope.launch { snackbar.showSnackbar("Agrega al menos dos componentes para conectarlos.") }
                                        } else {
                                            fromComponentId = components.first().id
                                            toComponentId = components.getOrNull(1)?.id.orEmpty()
                                            fromTerminalId = components.first().terminalIds.firstOrNull().orEmpty()
                                            toTerminalId = components.getOrNull(1)?.terminalIds?.firstOrNull().orEmpty()
                                            showConnectionDialog = true
                                        }
                                    },
                                    enabled = components.size >= 2
                                ) { Text("Nueva conexión") }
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
                                    TextButton(onClick = { editingComponent = component }) {
                                        Icon(Icons.Filled.Edit, contentDescription = null)
                                        Text("Editar posición y giro")
                                    }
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

    editingComponent?.let { component ->
        var xText by remember(component.id) { mutableStateOf(component.xMm.toString()) }
        var yText by remember(component.id) { mutableStateOf(component.yMm.toString()) }
        var zText by remember(component.id) { mutableStateOf(component.zMm.toString()) }
        var rxText by remember(component.id) { mutableStateOf(component.rotationXDeg.toString()) }
        var ryText by remember(component.id) { mutableStateOf(component.rotationYDeg.toString()) }
        var rzText by remember(component.id) { mutableStateOf(component.rotationZDeg.toString()) }
        var saving by remember(component.id) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!saving) editingComponent = null },
            title = { Text("Ubicación y orientación") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(component.name, style = MaterialTheme.typography.titleSmall)
                    Text("Posición en milímetros", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = xText, onValueChange = { xText = it.take(12) },
                            label = { Text("X") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = yText, onValueChange = { yText = it.take(12) },
                            label = { Text("Y") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = zText, onValueChange = { zText = it.take(12) },
                            label = { Text("Z") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                    Text("Rotación en grados", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = rxText, onValueChange = { rxText = it.take(12) },
                            label = { Text("X°") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = ryText, onValueChange = { ryText = it.take(12) },
                            label = { Text("Y°") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = rzText, onValueChange = { rzText = it.take(12) },
                            label = { Text("Z°") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                    Text(
                        "La posición X/Y se mide desde la esquina superior izquierda de la placa. Z representa la profundidad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        val x = xText.toDoubleOrNull()
                        val y = yText.toDoubleOrNull()
                        val z = zText.toDoubleOrNull()
                        val rx = rxText.toDoubleOrNull()
                        val ry = ryText.toDoubleOrNull()
                        val rz = rzText.toDoubleOrNull()
                        val current = panel
                        val valid = x != null && y != null && z != null &&
                            rx != null && ry != null && rz != null &&
                            x.isFinite() && y.isFinite() && z.isFinite() &&
                            rx.isFinite() && ry.isFinite() && rz.isFinite() &&
                            x >= 0.0 && y >= 0.0 && z >= 0.0 &&
                            current != null &&
                            x + component.widthMm <= current.enclosureWidthMm &&
                            y + component.heightMm <= current.enclosureHeightMm &&
                            z + component.depthMm <= current.enclosureDepthMm
                        if (!valid) {
                            scope.launch {
                                snackbar.showSnackbar("Revisa los valores: el componente debe quedar dentro del gabinete.")
                            }
                        } else {
                            saving = true
                            val updated = component.copy(
                                xMm = x!!, yMm = y!!, zMm = z!!,
                                rotationXDeg = rx!!, rotationYDeg = ry!!, rotationZDeg = rz!!
                            )
                            scope.launch {
                                repository.saveComponent(panelId, updated).fold(
                                    onSuccess = {
                                        editingComponent = null
                                        snackbar.showSnackbar("Posición y orientación guardadas.")
                                    },
                                    onFailure = {
                                        snackbar.showSnackbar(it.localizedMessage ?: "No se pudieron guardar los cambios.")
                                    }
                                )
                                saving = false
                            }
                        }
                    }
                ) { Text(if (saving) "Guardando…" else "Guardar") }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { editingComponent = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    editingRouteConnection?.let { connection ->
        var routePoints by remember(connection.id) { mutableStateOf(connection.routePoints) }
        var xText by remember(connection.id) { mutableStateOf("") }
        var yText by remember(connection.id) { mutableStateOf("") }
        var zText by remember(connection.id) { mutableStateOf("0") }
        var savingRoute by remember(connection.id) { mutableStateOf(false) }
        val currentPanel = panel

        AlertDialog(
            onDismissRequest = { if (!savingRoute) editingRouteConnection = null },
            title = { Text("Trazado del conductor") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Agrega puntos intermedios en milímetros, medidos desde la esquina superior izquierda y el fondo del gabinete.")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = xText, onValueChange = { xText = it.take(12) },
                            label = { Text("X mm") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = yText, onValueChange = { yText = it.take(12) },
                            label = { Text("Y mm") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = zText, onValueChange = { zText = it.take(12) },
                            label = { Text("Z mm") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                    Button(
                        enabled = routePoints.size < 200 && currentPanel != null,
                        onClick = {
                            val x = xText.replace(',', '.').toDoubleOrNull()
                            val y = yText.replace(',', '.').toDoubleOrNull()
                            val z = zText.replace(',', '.').toDoubleOrNull()
                            val valid = x != null && y != null && z != null &&
                                x.isFinite() && y.isFinite() && z.isFinite() &&
                                currentPanel != null &&
                                x in 0.0..currentPanel.enclosureWidthMm &&
                                y in 0.0..currentPanel.enclosureHeightMm &&
                                z in 0.0..currentPanel.enclosureDepthMm
                            if (!valid) {
                                scope.launch { snackbar.showSnackbar("El punto debe estar dentro de las dimensiones del gabinete.") }
                            } else {
                                routePoints = routePoints + mapOf("x" to x!!, "y" to y!!, "z" to z!!)
                                xText = ""
                                yText = ""
                                zText = "0"
                            }
                        }
                    ) { Text("Agregar punto intermedio") }
                    if (routePoints.isEmpty()) {
                        Text("Sin puntos intermedios: el conductor irá directamente entre los bornes.")
                    } else {
                        Text("Puntos del recorrido (${routePoints.size})", style = MaterialTheme.typography.labelLarge)
                        routePoints.forEachIndexed { index, point ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${index + 1}. X ${point["x"] ?: 0.0} · Y ${point["y"] ?: 0.0} · Z ${point["z"] ?: 0.0} mm",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                TextButton(onClick = {
                                    routePoints = routePoints.filterIndexed { pointIndex, _ -> pointIndex != index }
                                }) { Text("Quitar") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !savingRoute,
                    onClick = {
                        savingRoute = true
                        scope.launch {
                            repository.saveConnection(panelId, connection.copy(routePoints = routePoints)).fold(
                                onSuccess = {
                                    editingRouteConnection = null
                                    snackbar.showSnackbar("Recorrido guardado y actualizado en el visor 3D.")
                                },
                                onFailure = {
                                    snackbar.showSnackbar(it.localizedMessage ?: "No se pudo guardar el recorrido.")
                                }
                            )
                            savingRoute = false
                        }
                    }
                ) { Text(if (savingRoute) "Guardando…" else "Guardar recorrido") }
            },
            dismissButton = {
                TextButton(enabled = !savingRoute, onClick = { editingRouteConnection = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showConnectionDialog) {
        val source = components.firstOrNull { it.id == fromComponentId }
        val target = components.firstOrNull { it.id == toComponentId }
        AlertDialog(
            onDismissRequest = { showConnectionDialog = false },
            title = { Text("Nueva conexión eléctrica") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Equipo de origen", style = MaterialTheme.typography.labelMedium)
                    androidx.compose.foundation.layout.Box {
                        TextButton(onClick = { fromMenuExpanded = true }) {
                            Text(source?.name ?: "Seleccionar componente")
                        }
                        DropdownMenu(expanded = fromMenuExpanded, onDismissRequest = { fromMenuExpanded = false }) {
                            components.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.name) },
                                    onClick = {
                                        fromComponentId = item.id
                                        fromTerminalId = item.terminalIds.firstOrNull().orEmpty()
                                        fromMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Text("Borne de origen", style = MaterialTheme.typography.labelMedium)
                    androidx.compose.foundation.layout.Box {
                        TextButton(onClick = { fromTerminalExpanded = true }, enabled = source?.terminalIds?.isNotEmpty() == true) {
                            Text(fromTerminalId.ifBlank { "Seleccionar borne" })
                        }
                        DropdownMenu(expanded = fromTerminalExpanded, onDismissRequest = { fromTerminalExpanded = false }) {
                            source?.terminalIds?.forEach { terminal ->
                                DropdownMenuItem(text = { Text(terminal) }, onClick = {
                                    fromTerminalId = terminal
                                    fromTerminalExpanded = false
                                })
                            }
                        }
                    }
                    Text("Equipo de destino", style = MaterialTheme.typography.labelMedium)
                    androidx.compose.foundation.layout.Box {
                        TextButton(onClick = { toMenuExpanded = true }) {
                            Text(target?.name ?: "Seleccionar componente")
                        }
                        DropdownMenu(expanded = toMenuExpanded, onDismissRequest = { toMenuExpanded = false }) {
                            components.filter { it.id != fromComponentId }.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.name) },
                                    onClick = {
                                        toComponentId = item.id
                                        toTerminalId = item.terminalIds.firstOrNull().orEmpty()
                                        toMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Text("Borne de destino", style = MaterialTheme.typography.labelMedium)
                    androidx.compose.foundation.layout.Box {
                        TextButton(onClick = { toTerminalExpanded = true }, enabled = target?.terminalIds?.isNotEmpty() == true) {
                            Text(toTerminalId.ifBlank { "Seleccionar borne" })
                        }
                        DropdownMenu(expanded = toTerminalExpanded, onDismissRequest = { toTerminalExpanded = false }) {
                            target?.terminalIds?.forEach { terminal ->
                                DropdownMenuItem(text = { Text(terminal) }, onClick = {
                                    toTerminalId = terminal
                                    toTerminalExpanded = false
                                })
                            }
                        }
                    }
                    Text("Tipo de circuito", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("POWER", "CONTROL", "GROUND").forEach { kind ->
                            FilterChip(
                                selected = connectionKind == kind,
                                onClick = { connectionKind = kind },
                                label = { Text(when (kind) { "POWER" -> "Potencia"; "GROUND" -> "Tierra"; else -> "Mando" }) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = conductorSection,
                        onValueChange = { conductorSection = it.take(8) },
                        label = { Text("Sección (mm²)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val color = when (connectionKind) {
                        "POWER" -> "#DC2626"
                        "GROUND" -> "#16A34A"
                        else -> "#D97706"
                    }
                    val section = conductorSection.replace(',', '.').toDoubleOrNull()
                    if (source == null || target == null || fromTerminalId.isBlank() || toTerminalId.isBlank() ||
                        source.id == target.id && fromTerminalId == toTerminalId || section == null ||
                        !section.isFinite() || section <= 0.0
                    ) {
                        scope.launch { snackbar.showSnackbar("Revisa los equipos, bornes y sección del conductor.") }
                    } else {
                        scope.launch {
                            repository.saveConnection(
                                panelId,
                                PanelConnection(
                                    fromComponentId = source.id,
                                    fromTerminalId = fromTerminalId,
                                    toComponentId = target.id,
                                    toTerminalId = toTerminalId,
                                    circuitKind = connectionKind,
                                    conductorColor = color,
                                    conductorSectionMm2 = section
                                )
                            ).fold(
                                onSuccess = {
                                    showConnectionDialog = false
                                    snackbar.showSnackbar("Conexión guardada y añadida al visor 3D.")
                                },
                                onFailure = { snackbar.showSnackbar(it.localizedMessage ?: "No se pudo guardar la conexión.") }
                            )
                        }
                    }
                }) { Text("Guardar conexión") }
            },
            dismissButton = {
                TextButton(onClick = { showConnectionDialog = false }) { Text("Cancelar") }
            }
        )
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
                                if (item.manufacturer.isNotBlank() || item.model.isNotBlank()) {
                                    Text(
                                        listOf(item.manufacturer, item.model).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text(
                                    if (item.dataVerified) "Dimensiones contrastadas con documentación del fabricante"
                                    else "Medidas orientativas · modelo de referencia sin validar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.dataVerified) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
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

private data class ComponentDragState(
    val component: PanelComponent,
    val xMm: Double,
    val yMm: Double
)

@Composable
private fun CabinetFrontPreview(
    panel: ElectricalPanel,
    components: List<PanelComponent>,
    onMoveComponent: (PanelComponent) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeDrag by remember(panel.id) { mutableStateOf<ComponentDragState?>(null) }

    Canvas(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
            .padding(12.dp)
            .pointerInput(panel.id, components) {
                fun scaleForCanvas(): Float = min(
                    size.width / panel.enclosureWidthMm.toFloat(),
                    size.height / panel.enclosureHeightMm.toFloat()
                ).coerceAtLeast(0.001f)

                detectDragGestures(
                    onDragStart = { touch ->
                        val scale = scaleForCanvas()
                        val left = (size.width - panel.enclosureWidthMm.toFloat() * scale) / 2f
                        val top = (size.height - panel.enclosureHeightMm.toFloat() * scale) / 2f
                        activeDrag = components.asReversed().firstNotNullOfOrNull { component ->
                            val x = left + component.xMm.toFloat() * scale
                            val y = top + component.yMm.toFloat() * scale
                            val w = component.widthMm.toFloat() * scale
                            val h = component.heightMm.toFloat() * scale
                            if (touch.x in x..(x + w) && touch.y in y..(y + h)) {
                                ComponentDragState(component, component.xMm, component.yMm)
                            } else null
                        }
                    },
                    onDragEnd = {
                        activeDrag?.let { drag ->
                            val x = drag.xMm.coerceIn(0.0, panel.enclosureWidthMm)
                            val y = drag.yMm.coerceIn(0.0, panel.enclosureHeightMm)
                            if (x + drag.component.widthMm <= panel.enclosureWidthMm &&
                                y + drag.component.heightMm <= panel.enclosureHeightMm &&
                                (x != drag.component.xMm || y != drag.component.yMm)
                            ) onMoveComponent(drag.component.copy(xMm = x, yMm = y))
                        }
                        activeDrag = null
                    },
                    onDragCancel = { activeDrag = null }
                ) { change, dragAmount ->
                    change.consume()
                    activeDrag?.let { drag ->
                        val scale = scaleForCanvas()
                        activeDrag = drag.copy(
                            xMm = (drag.xMm + dragAmount.x / scale).coerceIn(0.0, panel.enclosureWidthMm),
                            yMm = (drag.yMm + dragAmount.y / scale).coerceIn(0.0, panel.enclosureHeightMm)
                        )
                    }
                }
            }
    ) {
        val scale = min(
            size.width / panel.enclosureWidthMm.toFloat(),
            size.height / panel.enclosureHeightMm.toFloat()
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
            val drag = activeDrag?.takeIf { it.component.id == component.id }
            val xMm = drag?.xMm ?: component.xMm
            val yMm = drag?.yMm ?: component.yMm
            val x = left + xMm.toFloat() * scale
            val y = top + yMm.toFloat() * scale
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
                color = if (drag != null) Color(0xFFFFD54F) else Color.White,
                topLeft = Offset(x, y),
                size = Size(w.coerceAtMost(cabinetWidth), h.coerceAtMost(cabinetHeight)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (drag != null) 3f else 1.5f)
            )
        }
    }
}
