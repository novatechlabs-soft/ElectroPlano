package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.sqrt

enum class PhaseConfig(val code: String, val label: String, val isThreePhase: Boolean) {
    SINGLE_PHASE("1F+N+T", "Monofásico 1F+N+T", false),
    SPLIT_PHASE("2F+N+T", "Bifásico 2F+N+T", false),
    THREE_PHASE("3F+N+T", "Trifásico 3F+N+T", true);

    companion object {
        fun fromCode(raw: String): PhaseConfig =
            entries.firstOrNull { it.code == raw } ?: SINGLE_PHASE
    }
}

enum class SheetStyle(val code: String, val label: String) {
    WHITE_CAD("WHITE_CAD", "Papel Blanco CAD"),
    BLUEPRINT("BLUEPRINT", "Plano Azul Técnico"),
    DARK_CAD("DARK_CAD", "Grafito Oscuro");

    companion object {
        fun fromCode(raw: String): SheetStyle =
            entries.firstOrNull { it.code == raw } ?: WHITE_CAD
    }
}

@Keep
@IgnoreExtraProperties
data class Blueprint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val clientName: String = "",
    val location: String = "",
    val engineerName: String = "",
    val notes: String = "",
    val voltageV: Long = 127L,
    val phaseConfig: String = PhaseConfig.SINGLE_PHASE.code,
    val powerFactor: Double = 0.9,
    val scaleLabel: String = "1:50",
    val widthMeters: Double = 12.0,
    val heightMeters: Double = 9.0,
    val sheetStyle: String = SheetStyle.WHITE_CAD.code,
    val componentCount: Long = 0L,
    val wireCount: Long = 0L,
    val roomCount: Long = 0L,
    val totalWatts: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlueprintComponent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val typeKey: String = "LIGHT_LED_CEILING",
    val label: String = "",
    val circuitName: String = "C1",
    val xMeters: Double = 2.0,
    val yMeters: Double = 2.0,
    val rotationDeg: Long = 0L,
    val powerWatts: Double = 0.0,
    val breakerAmps: Long = 15L,
    val wireGauge: String = "#14 AWG (2.5 mm²)",
    val mountHeightM: Double = 1.2,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlueprintWire(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fromComponentId: String = "",
    val toComponentId: String = "",
    val circuitType: String = CircuitType.LIGHTING.name,
    val circuitName: String = "C1",
    val wireGauge: String = "#14 AWG (2.5 mm²)",
    val conduitSpec: String = "PVC 1/2\" (16mm)",
    val orthogonal: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlueprintRoom(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Estancia",
    val xMeters: Double = 1.0,
    val yMeters: Double = 1.0,
    val widthMeters: Double = 4.0,
    val heightMeters: Double = 3.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CircuitSummary(
    val circuitName: String,
    val itemCount: Int,
    val totalWatts: Double,
    val nominalAmps: Double,
    val designAmps: Double,
    val recommendedBreakerA: Int,
    val recommendedWireGauge: String
)

data class BomItem(
    val code: String,
    val name: String,
    val categoryName: String,
    val quantity: Int,
    val unitWatts: Double,
    val totalWatts: Double,
    val wireGauge: String
)

data class ProjectLoadReport(
    val totalWatts: Double,
    val totalKilowatts: Double,
    val nominalAmps: Double,
    val designAmps: Double,
    val recommendedMainBreakerA: Int,
    val recommendedMainGauge: String,
    val circuits: List<CircuitSummary>,
    val bom: List<BomItem>,
    val totalWireLengthMeters: Double
)

object ElectricalCalculations {
    private val commercialBreakers = listOf(15, 20, 25, 30, 40, 50, 63, 80, 100, 125, 150, 175, 200)

    fun computeCurrentAmps(watts: Double, voltageV: Int, phaseConfig: PhaseConfig, powerFactor: Double): Double {
        val safeVoltage = voltageV.coerceAtLeast(12).toDouble()
        val safePf = powerFactor.coerceIn(0.5, 1.0)
        return if (phaseConfig.isThreePhase) {
            watts / (sqrt(3.0) * safeVoltage * safePf)
        } else {
            watts / (safeVoltage * safePf)
        }
    }

    fun recommendBreaker(designAmps: Double): Int {
        if (designAmps <= 0.0) return 15
        return commercialBreakers.firstOrNull { it >= designAmps } ?: 200
    }

    fun recommendCopperGauge(amps: Double): String = when {
        amps <= 15.0 -> "#14 AWG (2.5 mm²)"
        amps <= 20.0 -> "#12 AWG (4 mm²)"
        amps <= 30.0 -> "#10 AWG (6 mm²)"
        amps <= 45.0 -> "#8 AWG (10 mm²)"
        amps <= 65.0 -> "#6 AWG (16 mm²)"
        amps <= 85.0 -> "#4 AWG (25 mm²)"
        amps <= 115.0 -> "#2 AWG (35 mm²)"
        else -> "#1/0 AWG (50 mm²)"
    }

    fun computeWireLengthMeters(
        wire: BlueprintWire,
        componentsById: Map<String, BlueprintComponent>
    ): Double {
        val a = componentsById[wire.fromComponentId] ?: return 0.0
        val b = componentsById[wire.toComponentId] ?: return 0.0
        return if (wire.orthogonal) {
            kotlin.math.abs(b.xMeters - a.xMeters) + kotlin.math.abs(b.yMeters - a.yMeters)
        } else {
            kotlin.math.hypot(b.xMeters - a.xMeters, b.yMeters - a.yMeters)
        }
    }

    fun buildReport(
        blueprint: Blueprint,
        components: List<BlueprintComponent>,
        wires: List<BlueprintWire>
    ): ProjectLoadReport {
        val phase = PhaseConfig.fromCode(blueprint.phaseConfig)
        val voltage = blueprint.voltageV.toInt().coerceAtLeast(12)
        val pf = blueprint.powerFactor.coerceIn(0.5, 1.0)
        val componentsById = components.associateBy { it.id }

        val totalWatts = components.sumOf { it.powerWatts.coerceAtLeast(0.0) }
        val totalAmps = computeCurrentAmps(totalWatts, voltage, phase, pf)
        val designAmps = totalAmps * 1.25
        val mainBreaker = recommendBreaker(designAmps)
        val mainGauge = recommendCopperGauge(mainBreaker.toDouble())

        val circuits = components
            .groupBy { it.circuitName.ifBlank { "GENERAL" }.uppercase() }
            .entries
            .sortedBy { it.key }
            .map { (circuitName, items) ->
                val cWatts = items.sumOf { it.powerWatts.coerceAtLeast(0.0) }
                val cAmps = computeCurrentAmps(cWatts, voltage, phase, pf)
                val cDesign = cAmps * 1.25
                val cBreaker = recommendBreaker(cDesign)
                val cGauge = recommendCopperGauge(cBreaker.toDouble())
                CircuitSummary(
                    circuitName = circuitName,
                    itemCount = items.size,
                    totalWatts = cWatts,
                    nominalAmps = cAmps,
                    designAmps = cDesign,
                    recommendedBreakerA = cBreaker,
                    recommendedWireGauge = cGauge
                )
            }

        val bom = components
            .groupBy { it.typeKey }
            .entries
            .map { (typeKey, items) ->
                val def = ElectricalCatalog.get(typeKey)
                val qty = items.size
                val tWatts = items.sumOf { it.powerWatts.coerceAtLeast(0.0) }
                BomItem(
                    code = def.code,
                    name = def.name,
                    categoryName = def.category.displayName,
                    quantity = qty,
                    unitWatts = if (qty > 0) tWatts / qty else def.defaultPowerWatts,
                    totalWatts = tWatts,
                    wireGauge = def.defaultWireGauge
                )
            }
            .sortedBy { it.code }

        val totalWireLength = wires.sumOf { computeWireLengthMeters(it, componentsById) }

        return ProjectLoadReport(
            totalWatts = totalWatts,
            totalKilowatts = totalWatts / 1000.0,
            nominalAmps = totalAmps,
            designAmps = designAmps,
            recommendedMainBreakerA = mainBreaker,
            recommendedMainGauge = mainGauge,
            circuits = circuits,
            bom = bom,
            totalWireLengthMeters = totalWireLength
        )
    }
}
