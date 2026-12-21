package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlueprintRepository
import com.example.data.BlueprintSummaryUpdate
import com.example.model.Blueprint
import com.example.model.BlueprintComponent
import com.example.model.BlueprintRoom
import com.example.model.BlueprintWire
import com.example.model.CircuitType
import com.example.model.ElectricalCalculations
import com.example.model.ElectricalCatalog
import com.example.model.ElectricalComponentDef
import com.example.model.PhaseConfig
import com.example.model.ProjectLoadReport
import com.example.model.SheetStyle
import com.example.pdf.PdfExporter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.round

enum class EditorTool(val label: String) {
    SELECT("Mover"),
    PLACE("Colocar"),
    WIRE("Cablear"),
    ROOM("Estancia"),
    ERASE("Borrar")
}

data class EditorDataState(
    val blueprint: Blueprint? = null,
    val components: List<BlueprintComponent> = emptyList(),
    val wires: List<BlueprintWire> = emptyList(),
    val rooms: List<BlueprintRoom> = emptyList(),
    val loadReport: ProjectLoadReport? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

data class EditorUiState(
    val activeTool: EditorTool = EditorTool.SELECT,
    val activeComponentDef: ElectricalComponentDef = ElectricalCatalog.all.first(),
    val activeWireType: CircuitType = CircuitType.LIGHTING,
    val activeWireGauge: String = "#14 AWG (2.5 mm²)",
    val activeConduit: String = "PVC 1/2\" (16mm)",
    val activeWireOrthogonal: Boolean = true,
    val snapGridMeters: Double = 0.5,
    val showGrid: Boolean = true,
    val selectedComponentId: String? = null,
    val selectedWireId: String? = null,
    val selectedRoomId: String? = null,
    val wireSourceComponentId: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val isExportingPdf: Boolean = false,
    val exportedPdfFile: File? = null
)

class EditorViewModel(
    private val repository: BlueprintRepository,
    private val currentUserId: String,
    private val blueprintId: String
) : ViewModel() {

    val dataState: StateFlow<EditorDataState> = combine(
        repository.observeBlueprint(currentUserId, blueprintId),
        repository.observeComponents(currentUserId, blueprintId),
        repository.observeWires(currentUserId, blueprintId),
        repository.observeRooms(currentUserId, blueprintId)
    ) { bp, comps, wires, rooms ->
        EditorDataState(
            blueprint = bp,
            components = comps,
            wires = wires,
            rooms = rooms,
            loadReport = bp?.let { ElectricalCalculations.buildReport(it, comps, wires) },
            isLoading = false,
            error = if (bp == null) "Este plano ya no existe." else null
        )
    }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing editor streams", root)
            emit(EditorDataState(isLoading = false, error = root.localizedMessage ?: "Error al sincronizar el plano."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = EditorDataState(isLoading = true)
        )

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    fun setTool(tool: EditorTool) {
        _uiState.value = _uiState.value.copy(
            activeTool = tool,
            wireSourceComponentId = if (tool == EditorTool.WIRE) _uiState.value.wireSourceComponentId else null,
            selectedComponentId = if (tool == EditorTool.SELECT) _uiState.value.selectedComponentId else null,
            selectedRoomId = if (tool == EditorTool.SELECT) _uiState.value.selectedRoomId else null,
            selectedWireId = if (tool == EditorTool.SELECT) _uiState.value.selectedWireId else null
        )
    }

    fun selectPaletteComponent(def: ElectricalComponentDef) {
        _uiState.value = _uiState.value.copy(
            activeComponentDef = def,
            activeTool = EditorTool.PLACE,
            activeWireType = def.defaultCircuitType,
            activeWireGauge = def.defaultWireGauge.takeIf { it.isNotBlank() && it != "-" } ?: "#14 AWG (2.5 mm²)",
            statusMessage = "Toca el plano para colocar: ${def.shortName}"
        )
    }

    fun setWireSettings(type: CircuitType, gauge: String, conduit: String, orthogonal: Boolean) {
        _uiState.value = _uiState.value.copy(
            activeWireType = type,
            activeWireGauge = gauge,
            activeConduit = conduit,
            activeWireOrthogonal = orthogonal
        )
    }

    fun toggleGrid() {
        _uiState.value = _uiState.value.copy(showGrid = !_uiState.value.showGrid)
    }

    fun cycleSnapStep() {
        val next = when (_uiState.value.snapGridMeters) {
            0.5 -> 0.25
            0.25 -> 1.0
            else -> 0.5
        }
        _uiState.value = _uiState.value.copy(
            snapGridMeters = next,
            statusMessage = "Ajuste de cuadrícula: ${next} m"
        )
    }

    fun cycleSheetStyle() {
        val bp = dataState.value.blueprint ?: return
        val next = when (SheetStyle.fromCode(bp.sheetStyle)) {
            SheetStyle.WHITE_CAD -> SheetStyle.BLUEPRINT
            SheetStyle.BLUEPRINT -> SheetStyle.DARK_CAD
            SheetStyle.DARK_CAD -> SheetStyle.WHITE_CAD
        }
        viewModelScope.launch {
            repository.updateSheetStyle(blueprintId, next).onFailure { err ->
                _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
            }
        }
    }

    fun selectElement(componentId: String? = null, wireId: String? = null, roomId: String? = null) {
        _uiState.value = _uiState.value.copy(
            selectedComponentId = componentId,
            selectedWireId = wireId,
            selectedRoomId = roomId
        )
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedComponentId = null,
            selectedWireId = null,
            selectedRoomId = null,
            wireSourceComponentId = null
        )
    }

    fun snap(value: Double): Double {
        val step = _uiState.value.snapGridMeters
        return round(value / step) * step
    }

    fun placeComponentAt(xMeters: Double, yMeters: Double) {
        val bp = dataState.value.blueprint ?: return
        val def = _uiState.value.activeComponentDef
        val existing = dataState.value.components
        val nextIdx = existing.count { it.typeKey == def.typeKey } + 1
        val sx = snap(xMeters).coerceIn(0.25, bp.widthMeters - 0.25)
        val sy = snap(yMeters).coerceIn(0.25, bp.heightMeters - 0.25)

        val newComp = BlueprintComponent(
            userId = currentUserId,
            typeKey = def.typeKey,
            label = "${def.prefixTag}$nextIdx",
            circuitName = def.defaultCircuitType.defaultCircuitName,
            xMeters = sx,
            yMeters = sy,
            rotationDeg = 0L,
            powerWatts = def.defaultPowerWatts,
            breakerAmps = def.defaultBreakerAmps.toLong(),
            wireGauge = def.defaultWireGauge,
            mountHeightM = def.defaultMountHeightM
        )
        val summary = BlueprintSummaryUpdate(
            componentCount = existing.size + 1,
            wireCount = dataState.value.wires.size,
            roomCount = dataState.value.rooms.size,
            totalWatts = existing.sumOf { it.powerWatts } + newComp.powerWatts
        )
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            repository.saveComponent(blueprintId, newComp, summary).fold(
                onSuccess = { newId ->
                    _uiState.value = _uiState.value.copy(isSaving = false, selectedComponentId = newId)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        errorMessage = err.localizedMessage ?: "No se pudo colocar el componente."
                    )
                }
            )
        }
    }

    fun moveComponent(component: BlueprintComponent, newX: Double, newY: Double) {
        val bp = dataState.value.blueprint ?: return
        val sx = snap(newX).coerceIn(0.25, bp.widthMeters - 0.25)
        val sy = snap(newY).coerceIn(0.25, bp.heightMeters - 0.25)
        if (sx == component.xMeters && sy == component.yMeters) return
        val updated = component.copy(xMeters = sx, yMeters = sy)
        val comps = dataState.value.components
        val summary = BlueprintSummaryUpdate(
            componentCount = comps.size,
            wireCount = dataState.value.wires.size,
            roomCount = dataState.value.rooms.size,
            totalWatts = comps.sumOf { if (it.id == component.id) updated.powerWatts else it.powerWatts }
        )
        viewModelScope.launch {
            repository.saveComponent(blueprintId, updated, summary).onFailure { err ->
                _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
            }
        }
    }

    fun updateComponentProperties(updated: BlueprintComponent) {
        val comps = dataState.value.components
        val summary = BlueprintSummaryUpdate(
            componentCount = comps.size,
            wireCount = dataState.value.wires.size,
            roomCount = dataState.value.rooms.size,
            totalWatts = comps.sumOf { if (it.id == updated.id) updated.powerWatts else it.powerWatts }
        )
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            repository.saveComponent(blueprintId, updated, summary).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isSaving = false, statusMessage = "Cambios guardados.")
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(isSaving = false, errorMessage = err.localizedMessage)
                }
            )
        }
    }

    fun rotateComponent90(component: BlueprintComponent) {
        val nextDeg = ((component.rotationDeg + 90L) % 360L)
        updateComponentProperties(component.copy(rotationDeg = nextDeg))
    }

    fun duplicateComponent(component: BlueprintComponent) {
        val bp = dataState.value.blueprint ?: return
        val comps = dataState.value.components
        val def = ElectricalCatalog.get(component.typeKey)
        val nextIdx = comps.count { it.typeKey == component.typeKey } + 1
        val dup = component.copy(
            id = "",
            label = "${def.prefixTag}$nextIdx",
            xMeters = (component.xMeters + 0.5).coerceAtMost(bp.widthMeters - 0.5),
            yMeters = (component.yMeters + 0.5).coerceAtMost(bp.heightMeters - 0.5)
        )
        val summary = BlueprintSummaryUpdate(
            componentCount = comps.size + 1,
            wireCount = dataState.value.wires.size,
            roomCount = dataState.value.rooms.size,
            totalWatts = comps.sumOf { it.powerWatts } + dup.powerWatts
        )
        viewModelScope.launch {
            repository.saveComponent(blueprintId, dup, summary).fold(
                onSuccess = { id ->
                    _uiState.value = _uiState.value.copy(selectedComponentId = id, statusMessage = "Elemento duplicado.")
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
                }
            )
        }
    }

    fun deleteComponent(component: BlueprintComponent) {
        val comps = dataState.value.components
        val wires = dataState.value.wires
        val attached = wires.filter { it.fromComponentId == component.id || it.toComponentId == component.id }.map { it.id }
        val summary = BlueprintSummaryUpdate(
            componentCount = (comps.size - 1).coerceAtLeast(0),
            wireCount = (wires.size - attached.size).coerceAtLeast(0),
            roomCount = dataState.value.rooms.size,
            totalWatts = comps.filterNot { it.id == component.id }.sumOf { it.powerWatts }
        )
        viewModelScope.launch {
            repository.deleteComponentAndAttachedWires(blueprintId, component.id, attached, summary).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        selectedComponentId = null,
                        wireSourceComponentId = null,
                        statusMessage = "Componente eliminado."
                    )
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
                }
            )
        }
    }

    fun handleWireTap(componentId: String) {
        val sourceId = _uiState.value.wireSourceComponentId
        if (sourceId == null) {
            _uiState.value = _uiState.value.copy(
                wireSourceComponentId = componentId,
                statusMessage = "Ahora toca el componente destino para cablear."
            )
            return
        }
        if (sourceId == componentId) {
            _uiState.value = _uiState.value.copy(wireSourceComponentId = null)
            return
        }
        val state = dataState.value
        val existingWire = state.wires.any {
            (it.fromComponentId == sourceId && it.toComponentId == componentId) ||
                (it.fromComponentId == componentId && it.toComponentId == sourceId)
        }
        if (existingWire) {
            _uiState.value = _uiState.value.copy(
                wireSourceComponentId = null,
                statusMessage = "Estos dos componentes ya están conectados."
            )
            return
        }
        val ui = _uiState.value
        val wire = BlueprintWire(
            userId = currentUserId,
            fromComponentId = sourceId,
            toComponentId = componentId,
            circuitType = ui.activeWireType.name,
            circuitName = ui.activeWireType.defaultCircuitName,
            wireGauge = ui.activeWireGauge,
            conduitSpec = ui.activeConduit,
            orthogonal = ui.activeWireOrthogonal
        )
        val summary = BlueprintSummaryUpdate(
            componentCount = state.components.size,
            wireCount = state.wires.size + 1,
            roomCount = state.rooms.size,
            totalWatts = state.components.sumOf { it.powerWatts }
        )
        viewModelScope.launch {
            repository.saveWire(blueprintId, wire, summary).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        wireSourceComponentId = componentId, // chain wiring easily!
                        statusMessage = "Cableado creado (${wire.circuitName}). Toca otro punto o cambia herramienta."
                    )
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
                }
            )
        }
    }

    fun deleteWire(wire: BlueprintWire) {
        val state = dataState.value
        val summary = BlueprintSummaryUpdate(
            componentCount = state.components.size,
            wireCount = (state.wires.size - 1).coerceAtLeast(0),
            roomCount = state.rooms.size,
            totalWatts = state.components.sumOf { it.powerWatts }
        )
        viewModelScope.launch {
            repository.deleteWire(blueprintId, wire.id, summary).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(selectedWireId = null, statusMessage = "Tramo eliminado.")
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
                }
            )
        }
    }

    fun createRoom(name: String, x1: Double, y1: Double, x2: Double, y2: Double) {
        val bp = dataState.value.blueprint ?: return
        val left = snap(minOf(x1, x2)).coerceIn(0.0, bp.widthMeters - 0.5)
        val top = snap(minOf(y1, y2)).coerceIn(0.0, bp.heightMeters - 0.5)
        val width = snap(kotlin.math.abs(x2 - x1)).coerceIn(0.5, bp.widthMeters - left)
        val height = snap(kotlin.math.abs(y2 - y1)).coerceIn(0.5, bp.heightMeters - top)
        val state = dataState.value
        val room = BlueprintRoom(
            userId = currentUserId,
            name = name.ifBlank { "Estancia ${state.rooms.size + 1}" },
            xMeters = left,
            yMeters = top,
            widthMeters = width,
            heightMeters = height
        )
        val summary = BlueprintSummaryUpdate(
            componentCount = state.components.size,
            wireCount = state.wires.size,
            roomCount = state.rooms.size + 1,
            totalWatts = state.components.sumOf { it.powerWatts }
        )
        viewModelScope.launch {
            repository.saveRoom(blueprintId, room, summary).fold(
                onSuccess = { id ->
                    _uiState.value = _uiState.value.copy(selectedRoomId = id, statusMessage = "Estancia \"${room.name}\" creada.")
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
                }
            )
        }
    }

    fun updateRoom(room: BlueprintRoom) {
        val state = dataState.value
        val summary = BlueprintSummaryUpdate(
            componentCount = state.components.size,
            wireCount = state.wires.size,
            roomCount = state.rooms.size,
            totalWatts = state.components.sumOf { it.powerWatts }
        )
        viewModelScope.launch {
            repository.saveRoom(blueprintId, room, summary).onFailure { err ->
                _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
            }
        }
    }

    fun deleteRoom(room: BlueprintRoom) {
        val state = dataState.value
        val summary = BlueprintSummaryUpdate(
            componentCount = state.components.size,
            wireCount = state.wires.size,
            roomCount = (state.rooms.size - 1).coerceAtLeast(0),
            totalWatts = state.components.sumOf { it.powerWatts }
        )
        viewModelScope.launch {
            repository.deleteRoom(blueprintId, room.id, summary).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(selectedRoomId = null, statusMessage = "Estancia eliminada.")
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage)
                }
            )
        }
    }

    fun updateMetadata(
        title: String,
        clientName: String,
        location: String,
        engineerName: String,
        notes: String,
        voltageV: Int,
        phaseConfig: PhaseConfig,
        powerFactor: Double,
        scaleLabel: String,
        widthMeters: Double,
        heightMeters: Double,
        sheetStyle: SheetStyle
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            repository.updateBlueprintMetadata(
                blueprintId = blueprintId,
                title = title,
                clientName = clientName,
                location = location,
                engineerName = engineerName,
                notes = notes,
                voltageV = voltageV,
                phaseConfig = phaseConfig,
                powerFactor = powerFactor,
                scaleLabel = scaleLabel,
                widthMeters = widthMeters,
                heightMeters = heightMeters,
                sheetStyle = sheetStyle
            ).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isSaving = false, statusMessage = "Datos del plano actualizados.")
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(isSaving = false, errorMessage = err.localizedMessage)
                }
            )
        }
    }

    fun exportPdf(context: Context) {
        val state = dataState.value
        val bp = state.blueprint ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isExportingPdf = true, errorMessage = null)
            try {
                val file = withContext(Dispatchers.IO) {
                    PdfExporter.generateBlueprintPdf(
                        context = context.applicationContext,
                        blueprint = bp,
                        rooms = state.rooms,
                        wires = state.wires,
                        components = state.components
                    )
                }
                _uiState.value = _uiState.value.copy(isExportingPdf = false, exportedPdfFile = file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generating PDF", e)
                _uiState.value = _uiState.value.copy(
                    isExportingPdf = false,
                    errorMessage = e.localizedMessage ?: "No se pudo generar el PDF."
                )
            }
        }
    }

    fun dismissPdfSheet() {
        _uiState.value = _uiState.value.copy(exportedPdfFile = null)
    }

    fun clearStatus() {
        _uiState.value = _uiState.value.copy(statusMessage = null, errorMessage = null)
    }

    private companion object {
        const val TAG = "EditorVM"
    }
}
