package com.example.ui.screens

import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.drawing.SymbolRenderer
import com.example.model.BlueprintComponent
import com.example.model.BlueprintRoom
import com.example.model.CircuitType
import com.example.model.ElectricalCatalog
import com.example.model.SheetStyle
import com.example.panels.ui.Blueprint3DPreview
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.EditorTool
import com.example.viewmodel.EditorViewModel
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    userDisplayName: String,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val dataState by viewModel.dataState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPalette by remember { mutableStateOf(false) }
    var showSchedule by remember { mutableStateOf(false) }
    var showMetadataDialog by remember { mutableStateOf(false) }
    var showInspector by remember { mutableStateOf(false) }
    var showRoomInspector by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var is3dView by remember(blueprint?.id) { mutableStateOf(false) }
    var pendingRoomBounds by remember { mutableStateOf<RectF?>(null) }
    var roomNameInput by remember { mutableStateOf("Sala") }

    // Camera pan/zoom state (meters -> screen px)
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var draggingComponentId by remember { mutableStateOf<String?>(null) }
    var dragPreviewMeters by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var roomDragStart by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var roomDragPreview by remember { mutableStateOf<RectF?>(null) }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatus()
        }
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatus()
        }
    }

    val blueprint = dataState.blueprint
    val selectedComponent = dataState.components.firstOrNull { it.id == uiState.selectedComponentId }
    val selectedRoom = dataState.rooms.firstOrNull { it.id == uiState.selectedRoomId }
    val report = dataState.loadReport

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BlueprintNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = blueprint?.title ?: "Cargando plano...",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (blueprint != null && report != null) {
                            Text(
                                text = "${blueprint.voltageV}V · ${String.format(Locale.US, "%.2f", report.totalKilowatts)} kW · ${String.format(Locale.US, "%.1f", report.nominalAmps)} A",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricAmber
                            )
                        }
                    }
                },
                actions = {
                    TextButton(onClick = { is3dView = !is3dView }) {
                        Text(if (is3dView) "2D" else "3D", color = ElectricAmber, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = { showSchedule = true },
                        modifier = Modifier.testTag("open_schedule_button")
                    ) {
                        Icon(Icons.Filled.Calculate, contentDescription = "Cuadro de cargas")
                    }
                    IconButton(
                        onClick = { viewModel.exportPdf(context) },
                        enabled = !uiState.isExportingPdf && blueprint != null,
                        modifier = Modifier.testTag("export_pdf_button")
                    ) {
                        if (uiState.isExportingPdf) {
                            CircularProgressIndicator(
                                color = ElectricAmber,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = "Exportar PDF", tint = ElectricAmber)
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Filled.Tune, contentDescription = "Más opciones")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Datos del proyecto") },
                                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showMetadataDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Cambiar estilo de hoja") },
                                leadingIcon = { Icon(Icons.Filled.ColorLens, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.cycleSheetStyle()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (uiState.showGrid) "Ocultar cuadrícula" else "Mostrar cuadrícula") },
                                leadingIcon = { Icon(Icons.Filled.GridOn, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.toggleGrid()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Ajuste de rejilla: ${uiState.snapGridMeters} m") },
                                leadingIcon = { Icon(Icons.Filled.MyLocation, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.cycleSnapStep()
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            EditorBottomBar(
                activeTool = uiState.activeTool,
                activeComponentShortName = uiState.activeComponentDef.shortName,
                activeWireType = uiState.activeWireType,
                onSelectTool = { tool ->
                    if (tool == EditorTool.PLACE) {
                        showPalette = true
                    } else {
                        viewModel.setTool(tool)
                    }
                },
                onOpenPalette = { showPalette = true },
                onSelectWireType = { wt ->
                    viewModel.setWireSettings(
                        type = wt,
                        gauge = uiState.activeWireGauge,
                        conduit = uiState.activeConduit,
                        orthogonal = uiState.activeWireOrthogonal
                    )
                },
                onToggleWireOrtho = {
                    viewModel.setWireSettings(
                        type = uiState.activeWireType,
                        gauge = uiState.activeWireGauge,
                        conduit = uiState.activeConduit,
                        orthogonal = !uiState.activeWireOrthogonal
                    )
                },
                wireOrthogonal = uiState.activeWireOrthogonal
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFCBD5E1))
        ) {
            if (dataState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (blueprint == null) {
                Text(
                    text = dataState.error ?: "No se encontró el plano.",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                val sheetStyle = SheetStyle.fromCode(blueprint.sheetStyle)
                val renderedComponents = remember(dataState.components, draggingComponentId, dragPreviewMeters) {
                    val did = draggingComponentId
                    val prev = dragPreviewMeters
                    if (did != null && prev != null) {
                        dataState.components.map {
                            if (it.id == did) it.copy(xMeters = prev.first, yMeters = prev.second) else it
                        }
                    } else dataState.components
                }

                // Compute base fit scale dynamically inside Canvas box
                var viewW by remember { mutableFloatStateOf(1f) }
                var viewH by remember { mutableFloatStateOf(1f) }
                val basePxPerMeter = min(
                    (viewW * 0.90f) / blueprint.widthMeters.toFloat().coerceAtLeast(1f),
                    (viewH * 0.90f) / blueprint.heightMeters.toFloat().coerceAtLeast(1f)
                ).coerceAtLeast(8f)
                val pxPerMeter = basePxPerMeter * zoom
                val originX = (viewW - blueprint.widthMeters.toFloat() * pxPerMeter) / 2f + pan.x
                val originY = (viewH - blueprint.heightMeters.toFloat() * pxPerMeter) / 2f + pan.y

                val curPxPerMeter by rememberUpdatedState(pxPerMeter)
                val curOriginX by rememberUpdatedState(originX)
                val curOriginY by rememberUpdatedState(originY)
                val curComponents by rememberUpdatedState(dataState.components)
                val curRooms by rememberUpdatedState(dataState.rooms)
                val curWires by rememberUpdatedState(dataState.wires)

                fun screenToMeters(offset: Offset): Pair<Double, Double> =
                    ((offset.x - curOriginX) / curPxPerMeter).toDouble() to ((offset.y - curOriginY) / curPxPerMeter).toDouble()

                fun hitComponent(mX: Double, mY: Double): BlueprintComponent? {
                    val tol = (30f / curPxPerMeter).coerceAtLeast(0.45f).toDouble()
                    return curComponents.minByOrNull { hypot(it.xMeters - mX, it.yMeters - mY) }
                        ?.takeIf { hypot(it.xMeters - mX, it.yMeters - mY) <= tol }
                }

                fun hitRoom(mX: Double, mY: Double): BlueprintRoom? =
                    curRooms.lastOrNull { r ->
                        mX in r.xMeters..(r.xMeters + r.widthMeters) &&
                            mY in r.yMeters..(r.yMeters + r.heightMeters)
                    }

                fun hitWireId(mX: Double, mY: Double): String? {
                    val compMap = curComponents.associateBy { it.id }
                    val tol = (18f / curPxPerMeter).coerceAtLeast(0.28f).toDouble()
                    return curWires.firstOrNull { w ->
                        val a = compMap[w.fromComponentId] ?: return@firstOrNull false
                        val b = compMap[w.toComponentId] ?: return@firstOrNull false
                        if (w.orthogonal) {
                            val midX = (a.xMeters + b.xMeters) / 2.0
                            distToSeg(mX, mY, a.xMeters, a.yMeters, midX, a.yMeters) <= tol ||
                                distToSeg(mX, mY, midX, a.yMeters, midX, b.yMeters) <= tol ||
                                distToSeg(mX, mY, midX, b.yMeters, b.xMeters, b.yMeters) <= tol
                        } else {
                            distToSeg(mX, mY, a.xMeters, a.yMeters, b.xMeters, b.yMeters) <= tol
                        }
                    }?.id
                }

                val canvasBg = when (sheetStyle) {
                    SheetStyle.WHITE_CAD -> Color(0xFFDCE3EC)
                    SheetStyle.BLUEPRINT -> Color(0xFF071A30)
                    SheetStyle.DARK_CAD -> Color(0xFF020617)
                }

                if (is3dView) {
                    Blueprint3DPreview(
                        blueprint = blueprint,
                        rooms = dataState.rooms,
                        components = dataState.components,
                        wires = dataState.wires,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(canvasBg)
                        .pointerInput(uiState.activeTool, blueprint.id, pxPerMeter, originX, originY, dataState.components, dataState.rooms, dataState.wires) {
                            detectTapGestures { offset ->
                                val (mx, my) = screenToMeters(offset)
                                when (uiState.activeTool) {
                                    EditorTool.PLACE -> {
                                        viewModel.placeComponentAt(mx, my)
                                    }
                                    EditorTool.WIRE -> {
                                        val hit = hitComponent(mx, my)
                                        if (hit != null) viewModel.handleWireTap(hit.id)
                                        else viewModel.clearSelection()
                                    }
                                    EditorTool.ERASE -> {
                                        val comp = hitComponent(mx, my)
                                        if (comp != null) {
                                            viewModel.deleteComponent(comp)
                                        } else {
                                            val wid = hitWireId(mx, my)
                                            if (wid != null) {
                                                dataState.wires.firstOrNull { it.id == wid }?.let { viewModel.deleteWire(it) }
                                            } else {
                                                hitRoom(mx, my)?.let { viewModel.deleteRoom(it) }
                                            }
                                        }
                                    }
                                    EditorTool.SELECT -> {
                                        val comp = hitComponent(mx, my)
                                        if (comp != null) {
                                            viewModel.selectElement(componentId = comp.id)
                                        } else {
                                            val wid = hitWireId(mx, my)
                                            if (wid != null) {
                                                viewModel.selectElement(wireId = wid)
                                            } else {
                                                val room = hitRoom(mx, my)
                                                if (room != null) viewModel.selectElement(roomId = room.id)
                                                else viewModel.clearSelection()
                                            }
                                        }
                                    }
                                    EditorTool.ROOM -> { /* handled by drag */ }
                                }
                            }
                        }
                        .pointerInput(uiState.activeTool, blueprint.id, dataState.components, dataState.rooms) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downMeters = screenToMeters(down.position)
                                val hitComp = if (uiState.activeTool == EditorTool.SELECT) {
                                    hitComponent(downMeters.first, downMeters.second)
                                } else null

                                var moved = false
                                var activeDragComp: BlueprintComponent? = null
                                var lastDragPos: Pair<Double, Double>? = null
                                val roomStart = if (uiState.activeTool == EditorTool.ROOM) {
                                    viewModel.snap(downMeters.first) to viewModel.snap(downMeters.second)
                                } else null

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedChanges = event.changes.filter { it.pressed }
                                    if (pressedChanges.isEmpty()) break

                                    if (pressedChanges.size >= 2) {
                                        // Two-finger pinch zoom & pan always works cleanly
                                        activeDragComp = null
                                        draggingComponentId = null
                                        dragPreviewMeters = null
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || panChange != Offset.Zero) {
                                            zoom = (zoom * zoomChange).coerceIn(0.6f, 4.5f)
                                            pan += panChange
                                            pressedChanges.forEach { it.consume() }
                                        }
                                    } else {
                                        val change = pressedChanges.first()
                                        val dist = hypot(
                                            (change.position.x - down.position.x).toDouble(),
                                            (change.position.y - down.position.y).toDouble()
                                        )
                                        if (dist > 8.0) moved = true
                                        if (moved) {
                                            val curMeters = screenToMeters(change.position)
                                            when (uiState.activeTool) {
                                                EditorTool.SELECT -> {
                                                    if (hitComp != null) {
                                                        activeDragComp = hitComp
                                                        draggingComponentId = hitComp.id
                                                        val snapped = viewModel.snap(curMeters.first) to viewModel.snap(curMeters.second)
                                                        dragPreviewMeters = snapped
                                                        lastDragPos = snapped
                                                        viewModel.selectElement(componentId = hitComp.id)
                                                        change.consume()
                                                    } else {
                                                        val panDelta = change.position - change.previousPosition
                                                        pan += panDelta
                                                        change.consume()
                                                    }
                                                }
                                                EditorTool.ROOM -> {
                                                    val st = roomStart
                                                    if (st != null) {
                                                        roomDragStart = st
                                                        roomDragPreview = RectF(
                                                            minOf(st.first, curMeters.first).toFloat(),
                                                            minOf(st.second, curMeters.second).toFloat(),
                                                            maxOf(st.first, curMeters.first).toFloat(),
                                                            maxOf(st.second, curMeters.second).toFloat()
                                                        )
                                                        change.consume()
                                                    }
                                                }
                                                else -> {
                                                    val panDelta = change.position - change.previousPosition
                                                    pan += panDelta
                                                    change.consume()
                                                }
                                            }
                                        }
                                    }
                                }

                                // Gesture finished — commit drag or room
                                val dragComp = activeDragComp
                                val dragPos = lastDragPos
                                if (dragComp != null && dragPos != null) {
                                    viewModel.moveComponent(dragComp, dragPos.first, dragPos.second)
                                }
                                draggingComponentId = null
                                dragPreviewMeters = null

                                val rect = roomDragPreview
                                if (rect != null && rect.width() >= 0.5f && rect.height() >= 0.5f) {
                                    pendingRoomBounds = rect
                                    roomNameInput = "Estancia ${dataState.rooms.size + 1}"
                                }
                                roomDragStart = null
                                roomDragPreview = null
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        viewW = size.width
                        viewH = size.height
                        drawIntoCanvas { c ->
                            SymbolRenderer.drawBlueprintScene(
                                canvas = c.nativeCanvas,
                                blueprint = blueprint,
                                rooms = dataState.rooms,
                                wires = dataState.wires,
                                components = renderedComponents,
                                originX = originX,
                                originY = originY,
                                pxPerMeter = pxPerMeter,
                                sheetStyle = sheetStyle,
                                showGrid = uiState.showGrid,
                                selectedComponentId = uiState.selectedComponentId,
                                selectedRoomId = uiState.selectedRoomId,
                                selectedWireId = uiState.selectedWireId,
                                wireSourceId = uiState.wireSourceComponentId,
                                previewRoomRect = roomDragPreview
                            )
                        }
                    }

                    // Active mode helper pill at top
                    Surface(
                        color = BlueprintNavy.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                    ) {
                        val hint = when (uiState.activeTool) {
                            EditorTool.SELECT -> "Pellizca para zoom · Arrastra un símbolo para moverlo"
                            EditorTool.PLACE -> "Toca el plano para colocar: ${uiState.activeComponentDef.shortName}"
                            EditorTool.WIRE -> if (uiState.wireSourceComponentId == null)
                                "Toca el componente de inicio (${uiState.activeWireType.displayName})"
                            else "Ahora toca el destino para cablear"
                            EditorTool.ROOM -> "Arrastra en diagonal para dibujar una estancia"
                            EditorTool.ERASE -> "Toca un símbolo, cable o estancia para borrarlo"
                        }
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }

                    // Reset zoom button
                    if (zoom != 1f || pan != Offset.Zero) {
                        Surface(
                            shape = CircleShape,
                            color = BlueprintNavy.copy(alpha = 0.9f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp, end = 10.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    zoom = 1f
                                    pan = Offset.Zero
                                }
                        ) {
                            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.MyLocation,
                                    contentDescription = "Centrar plano",
                                    tint = ElectricAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Saving bar
                    if (uiState.isSaving) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            color = ElectricAmber
                        )
                    }

                    // Contextual selection chip bar at bottom of canvas
                    AnimatedVisibility(
                        visible = selectedComponent != null || selectedRoom != null || uiState.selectedWireId != null,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp, start = 12.dp, end = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = BlueprintNavy.copy(alpha = 0.95f),
                            tonalElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when {
                                    selectedComponent != null -> {
                                        val def = ElectricalCatalog.get(selectedComponent.typeKey)
                                        Text(
                                            text = "${selectedComponent.label} · ${def.shortName} (${selectedComponent.powerWatts.toInt()}W)",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.weight(1f, fill = false),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(onClick = { viewModel.rotateComponent90(selectedComponent) }) {
                                            Icon(Icons.Filled.Bolt, contentDescription = "Girar", tint = ElectricAmber)
                                        }
                                        IconButton(onClick = { showInspector = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Propiedades", tint = Color.White)
                                        }
                                        IconButton(onClick = { viewModel.deleteComponent(selectedComponent) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar", tint = Color(0xFFF87171))
                                        }
                                    }
                                    selectedRoom != null -> {
                                        Text(
                                            text = "${selectedRoom.name} (${String.format(Locale.US, "%.1f×%.1f m", selectedRoom.widthMeters, selectedRoom.heightMeters)})",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        IconButton(onClick = { showRoomInspector = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Editar estancia", tint = Color.White)
                                        }
                                        IconButton(onClick = { viewModel.deleteRoom(selectedRoom) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar estancia", tint = Color(0xFFF87171))
                                        }
                                    }
                                    uiState.selectedWireId != null -> {
                                        val wire = dataState.wires.firstOrNull { it.id == uiState.selectedWireId }
                                        Text(
                                            text = "Tramo ${wire?.circuitName ?: ""}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        IconButton(onClick = { wire?.let { viewModel.deleteWire(it) } }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar tramo", tint = Color(0xFFF87171))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    // Room naming dialog after drag
    pendingRoomBounds?.let { rect ->
        AlertDialog(
            onDismissRequest = { pendingRoomBounds = null },
            title = { Text("Nombrar estancia") },
            text = {
                OutlinedTextField(
                    value = roomNameInput,
                    onValueChange = { roomNameInput = it },
                    label = { Text("Nombre (ej. Sala, Cocina, Baño)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createRoom(
                        name = roomNameInput,
                        x1 = rect.left.toDouble(),
                        y1 = rect.top.toDouble(),
                        x2 = rect.right.toDouble(),
                        y2 = rect.bottom.toDouble()
                    )
                    pendingRoomBounds = null
                }) { Text("Crear estancia") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRoomBounds = null }) { Text("Cancelar") }
            }
        )
    }

    if (showPalette) {
        ComponentPaletteSheet(
            selectedTypeKey = uiState.activeComponentDef.typeKey,
            onSelect = { viewModel.selectPaletteComponent(it) },
            onDismiss = { showPalette = false }
        )
    }

    if (showInspector && selectedComponent != null) {
        ComponentInspectorSheet(
            component = selectedComponent,
            onSave = { viewModel.updateComponentProperties(it) },
            onRotate = { viewModel.rotateComponent90(selectedComponent) },
            onDuplicate = { viewModel.duplicateComponent(selectedComponent) },
            onDelete = { viewModel.deleteComponent(selectedComponent) },
            onDismiss = { showInspector = false }
        )
    }

    if (showRoomInspector && selectedRoom != null) {
        RoomInspectorSheet(
            room = selectedRoom,
            onSave = { viewModel.updateRoom(it) },
            onDelete = { viewModel.deleteRoom(selectedRoom) },
            onDismiss = { showRoomInspector = false }
        )
    }

    if (showSchedule && blueprint != null && report != null) {
        LoadScheduleSheet(
            blueprint = blueprint,
            report = report,
            onExportPdf = { viewModel.exportPdf(context) },
            onDismiss = { showSchedule = false }
        )
    }

    if (showMetadataDialog && blueprint != null) {
        BlueprintMetadataDialog(
            dialogTitle = "Datos del proyecto",
            confirmLabel = "Guardar",
            initial = blueprint,
            defaultEngineer = userDisplayName,
            onDismiss = { showMetadataDialog = false },
            onConfirm = { form ->
                viewModel.updateMetadata(
                    title = form.title,
                    clientName = form.clientName,
                    location = form.location,
                    engineerName = form.engineerName,
                    notes = form.notes,
                    voltageV = form.voltageV,
                    phaseConfig = form.phaseConfig,
                    powerFactor = form.powerFactor,
                    scaleLabel = form.scaleLabel,
                    widthMeters = form.widthMeters,
                    heightMeters = form.heightMeters,
                    sheetStyle = form.sheetStyle
                )
                showMetadataDialog = false
            }
        )
    }

    val pdfFile = uiState.exportedPdfFile
    if (pdfFile != null && blueprint != null && report != null) {
        PdfExportSheet(
            pdfFile = pdfFile,
            blueprint = blueprint,
            componentCount = dataState.components.size,
            wireCount = dataState.wires.size,
            report = report,
            onDismiss = { viewModel.dismissPdfSheet() }
        )
    }
}

@Composable
private fun EditorBottomBar(
    activeTool: EditorTool,
    activeComponentShortName: String,
    activeWireType: CircuitType,
    wireOrthogonal: Boolean,
    onSelectTool: (EditorTool) -> Unit,
    onOpenPalette: () -> Unit,
    onSelectWireType: (CircuitType) -> Unit,
    onToggleWireOrtho: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Wire type quick picker when wiring
            AnimatedVisibility(visible = activeTool == EditorTool.WIRE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = wireOrthogonal,
                        onClick = onToggleWireOrtho,
                        label = { Text(if (wireOrthogonal) "90° Orto" else "Directo") }
                    )
                    CircuitType.entries.forEach { ct ->
                        FilterChip(
                            selected = activeWireType == ct,
                            onClick = { onSelectWireType(ct) },
                            label = { Text(ct.displayName) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolButton(
                    icon = Icons.Filled.OpenWith,
                    label = "Mover",
                    selected = activeTool == EditorTool.SELECT,
                    onClick = { onSelectTool(EditorTool.SELECT) },
                    testTag = "tool_select"
                )
                ToolButton(
                    icon = Icons.Filled.AddBox,
                    label = if (activeTool == EditorTool.PLACE) activeComponentShortName.take(8) else "Símbolo",
                    selected = activeTool == EditorTool.PLACE,
                    onClick = onOpenPalette,
                    testTag = "tool_place"
                )
                ToolButton(
                    icon = Icons.Filled.Route,
                    label = "Cablear",
                    selected = activeTool == EditorTool.WIRE,
                    onClick = { onSelectTool(EditorTool.WIRE) },
                    testTag = "tool_wire"
                )
                ToolButton(
                    icon = Icons.Filled.CropSquare,
                    label = "Estancia",
                    selected = activeTool == EditorTool.ROOM,
                    onClick = { onSelectTool(EditorTool.ROOM) },
                    testTag = "tool_room"
                )
                ToolButton(
                    icon = Icons.Filled.DeleteOutline,
                    label = "Borrar",
                    selected = activeTool == EditorTool.ERASE,
                    onClick = { onSelectTool(EditorTool.ERASE) },
                    testTag = "tool_erase"
                )
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

private fun distToSeg(px: Double, py: Double, x1: Double, y1: Double, x2: Double, y2: Double): Double {
    val dx = x2 - x1
    val dy = y2 - y1
    val lenSq = dx * dx + dy * dy
    if (lenSq == 0.0) return hypot(px - x1, py - y1)
    val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0.0, 1.0)
    return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
}
