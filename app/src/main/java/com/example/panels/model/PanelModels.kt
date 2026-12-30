package com.example.panels.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/** A panel is independent by default; linkedBlueprintId associates it with an existing 2D plan. */
enum class PanelKind(val code: String, val label: String) {
    GENERAL("GENERAL", "Tablero general"),
    MOTOR_SINGLE_PHASE("MOTOR_SINGLE_PHASE", "Arranque monofásico"),
    MOTOR_THREE_PHASE("MOTOR_THREE_PHASE", "Arranque trifásico"),
    STAR_DELTA("STAR_DELTA", "Arranque estrella-triángulo"),
    CUSTOM("CUSTOM", "Personalizado");

    companion object {
        fun fromCode(value: String): PanelKind = entries.firstOrNull { it.code == value } ?: CUSTOM
    }
}

enum class PanelViewMode(val code: String) {
    REALISTIC("REALISTIC"),
    CAD("CAD");

    companion object {
        fun fromCode(value: String): PanelViewMode = entries.firstOrNull { it.code == value } ?: CAD
    }
}

@Keep
@IgnoreExtraProperties
data class ElectricalPanel(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val kind: String = PanelKind.CUSTOM.code,
    val linkedBlueprintId: String = "",
    val enclosureWidthMm: Double = 600.0,
    val enclosureHeightMm: Double = 800.0,
    val enclosureDepthMm: Double = 250.0,
    val viewMode: String = PanelViewMode.CAD.code,
    val componentCount: Long = 0L,
    val connectionCount: Long = 0L,
    val schemaVersion: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PanelComponent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val catalogId: String = "",
    val category: String = "PROTECTION",
    val name: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val asset3d: String = "",
    val datasheetUrl: String = "",
    val dataVerified: Boolean = false,
    val xMm: Double = 0.0,
    val yMm: Double = 0.0,
    val zMm: Double = 0.0,
    val rotationXDeg: Double = 0.0,
    val rotationYDeg: Double = 0.0,
    val rotationZDeg: Double = 0.0,
    val widthMm: Double = 45.0,
    val heightMm: Double = 80.0,
    val depthMm: Double = 70.0,
    val terminalIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PanelConnection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fromComponentId: String = "",
    val fromTerminalId: String = "",
    val toComponentId: String = "",
    val toTerminalId: String = "",
    val circuitKind: String = "CONTROL",
    val conductorColor: String = "#D97706",
    val conductorSectionMm2: Double = 1.5,
    val routePoints: List<Map<String, Double>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
