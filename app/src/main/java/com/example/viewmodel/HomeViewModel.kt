package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlueprintRepository
import com.example.model.Blueprint
import com.example.model.PhaseConfig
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class HomeActionState(
    val isWorking: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val createdBlueprintId: String? = null,
    val exportedPdf: ExportedPdfBundle? = null
)

data class ExportedPdfBundle(
    val file: File,
    val blueprint: Blueprint,
    val componentsCount: Int,
    val wiresCount: Int,
    val report: com.example.model.ProjectLoadReport
)

class HomeViewModel(
    private val repository: BlueprintRepository,
    private val currentUserId: String
) : ViewModel() {

    val blueprintsState: StateFlow<UiState<List<Blueprint>>> = repository.observeBlueprints(currentUserId)
        .map<List<Blueprint>, UiState<List<Blueprint>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing blueprints", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar tus planos."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _actionState = MutableStateFlow(HomeActionState())
    val actionState: StateFlow<HomeActionState> = _actionState.asStateFlow()

    fun createBlueprint(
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
        if (title.isBlank()) {
            _actionState.value = _actionState.value.copy(error = "Escribe un nombre para el plano.")
            return
        }
        viewModelScope.launch {
            _actionState.value = HomeActionState(isWorking = true)
            val result = repository.createBlueprint(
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
            )
            result.fold(
                onSuccess = { newId ->
                    _actionState.value = HomeActionState(createdBlueprintId = newId)
                },
                onFailure = { err ->
                    _actionState.value = HomeActionState(error = err.localizedMessage ?: "No se pudo crear el plano.")
                }
            )
        }
    }

    fun deleteBlueprint(blueprint: Blueprint) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(isWorking = true, error = null)
            repository.deleteBlueprint(blueprint.id).fold(
                onSuccess = {
                    _actionState.value = HomeActionState(message = "Plano \"${blueprint.title}\" eliminado.")
                },
                onFailure = { err ->
                    _actionState.value = HomeActionState(error = err.localizedMessage ?: "No se pudo eliminar el plano.")
                }
            )
        }
    }

    fun exportBlueprintPdf(context: Context, blueprint: Blueprint) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(isWorking = true, error = null)
            try {
                val components = repository.observeComponents(currentUserId, blueprint.id).first()
                val wires = repository.observeWires(currentUserId, blueprint.id).first()
                val rooms = repository.observeRooms(currentUserId, blueprint.id).first()
                val report = com.example.model.ElectricalCalculations.buildReport(blueprint, components, wires)
                val file = withContext(Dispatchers.IO) {
                    PdfExporter.generateBlueprintPdf(context.applicationContext, blueprint, rooms, wires, components)
                }
                _actionState.value = HomeActionState(
                    exportedPdf = ExportedPdfBundle(file, blueprint, components.size, wires.size, report)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error exporting PDF from home", e)
                _actionState.value = HomeActionState(error = e.localizedMessage ?: "Error al generar el PDF.")
            }
        }
    }

    fun consumeCreatedBlueprint() {
        _actionState.value = _actionState.value.copy(createdBlueprintId = null)
    }

    fun dismissPdfExport() {
        _actionState.value = _actionState.value.copy(exportedPdf = null)
    }

    fun clearMessages() {
        _actionState.value = _actionState.value.copy(message = null, error = null)
    }

    private companion object {
        const val TAG = "HomeVM"
    }
}
