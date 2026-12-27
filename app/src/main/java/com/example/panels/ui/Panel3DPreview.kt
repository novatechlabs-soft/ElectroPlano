package com.example.panels.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.panels.model.ElectricalPanel
import com.example.panels.model.PanelComponent
import com.example.panels.model.PanelConnection
import kotlin.math.atan2
import kotlin.math.sqrt
import io.github.sceneview.SceneView
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size

/**
 * Procedural 3D cabinet preview.
 *
 * This first renderer uses dimensionally scaled primitives. Manufacturer GLB assets
 * will replace the component primitives as the catalog receives validated models.
 */
@Composable
fun Panel3DPreview(
    panel: ElectricalPanel,
    components: List<PanelComponent>,
    connections: List<PanelConnection> = emptyList(),
    viewMode: String,
    modifier: Modifier = Modifier
) {
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)

    val materials = remember(materialLoader) {
        listOf(
            materialLoader.createColorInstance(Color(0xFF465568).toArgb()), // CAD enclosure
            materialLoader.createColorInstance(Color(0xFFDCE5EE).toArgb()), // CAD backplate
            materialLoader.createColorInstance(Color(0xFF3275B8).toArgb()), // CAD devices
            materialLoader.createColorInstance(Color(0xFF77818A).toArgb(), 0.72f, 0.28f), // realistic enclosure
            materialLoader.createColorInstance(Color(0xFFB6B2A8).toArgb(), 0.18f, 0.62f), // realistic backplate
            materialLoader.createColorInstance(Color(0xFF252B31).toArgb(), 0.25f, 0.48f), // realistic protection
            materialLoader.createColorInstance(Color(0xFF315D86).toArgb(), 0.18f, 0.52f), // realistic control
            materialLoader.createColorInstance(Color(0xFFB1B7BB).toArgb(), 0.58f, 0.34f), // realistic distribution
            materialLoader.createColorInstance(Color(0xFFBFC7CE).toArgb(), 0.45f, 0.42f), // terminal hardware
            materialLoader.createColorInstance(Color(0xFF111827).toArgb(), 0.12f, 0.62f) // device details
        )
    }

    val cad = viewMode == "CAD"
    val enclosureMaterial = materials[if (cad) 0 else 3]
    val plateMaterial = materials[if (cad) 1 else 4]
    val defaultDeviceMaterial = materials[if (cad) 2 else 5]

    val width = (panel.enclosureWidthMm / 1000.0).toFloat().coerceIn(0.1f, 3f)
    val height = (panel.enclosureHeightMm / 1000.0).toFloat().coerceIn(0.1f, 3f)
    val depth = (panel.enclosureDepthMm / 1000.0).toFloat().coerceIn(0.05f, 1.5f)
    val frame = 0.025f
    val innerWidth = (width - frame * 2f).coerceAtLeast(0.05f)
    val innerHeight = (height - frame * 2f).coerceAtLeast(0.05f)

    SceneView(
        modifier = modifier,
        engine = engine,
        materialLoader = materialLoader
    ) {
        // Open-front enclosure: back, two sides, top and bottom.
        CubeNode(
            size = Size(x = innerWidth, y = innerHeight, z = 0.018f),
            position = Position(z = -depth / 2f + 0.012f),
            materialInstance = plateMaterial
        )
        CubeNode(
            size = Size(x = frame, y = height, z = depth),
            position = Position(x = -width / 2f + frame / 2f),
            materialInstance = enclosureMaterial
        )
        CubeNode(
            size = Size(x = frame, y = height, z = depth),
            position = Position(x = width / 2f - frame / 2f),
            materialInstance = enclosureMaterial
        )
        CubeNode(
            size = Size(x = width, y = frame, z = depth),
            position = Position(y = height / 2f - frame / 2f),
            materialInstance = enclosureMaterial
        )
        CubeNode(
            size = Size(x = width, y = frame, z = depth),
            position = Position(y = -height / 2f + frame / 2f),
            materialInstance = enclosureMaterial
        )

        // Three DIN rails as a useful first layout reference.
        val railYs = listOf(0.22f, 0.44f, 0.66f)
            .map { height / 2f - it }
            .filter { it < innerHeight / 2f && it > -innerHeight / 2f }
        railYs.forEach { y ->
            CubeNode(
                size = Size(x = innerWidth * 0.92f, y = 0.018f, z = 0.035f),
                position = Position(y = y, z = 0.025f),
                materialInstance = if (cad) enclosureMaterial else materials[7]
            )
        }


        // Conductors share the same geometry and electrical colors in CAD and realistic modes.
        val componentById = components.associateBy { it.id }
        connections.forEach { connection ->
            val from = componentById[connection.fromComponentId]
            val to = componentById[connection.toComponentId]
            if (from != null && to != null) {
                val start = terminalPoint(panel, from, connection.fromTerminalId)
                val end = terminalPoint(panel, to, connection.toTerminalId)
                val route = connection.routePoints.map { point ->
                    cabinetPoint(panel, point["x"] ?: 0.0, point["y"] ?: 0.0, point["z"] ?: 0.0)
                }
                val points = listOf(start) + route + listOf(end)
                val wireColor = runCatching {
                    Color(android.graphics.Color.parseColor(connection.conductorColor))
                }.getOrDefault(Color(0xFFD97706))
                val wireMaterial = materialLoader.createColorInstance(wireColor.toArgb())
                points.zipWithNext().forEach { (a, b) ->
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val dz = b.z - a.z
                    val length = sqrt(dx * dx + dy * dy + dz * dz)
                    if (length > 0.001f) {
                        val yaw = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        val pitch = -Math.toDegrees(
                            atan2(dz.toDouble(), sqrt(dx * dx + dy * dy).toDouble())
                        ).toFloat()
                        CubeNode(
                            size = Size(x = length, y = 0.0045f, z = 0.0045f),
                            position = Position(
                                x = (a.x + b.x) / 2f,
                                y = (a.y + b.y) / 2f,
                                z = (a.z + b.z) / 2f
                            ),
                            rotation = Rotation(y = pitch, z = yaw),
                            materialInstance = wireMaterial
                        )
                    }
                }
            }
        }

        components.forEach { component ->
            val componentWidth = (component.widthMm / 1000.0).toFloat().coerceIn(0.006f, innerWidth)
            val componentHeight = (component.heightMm / 1000.0).toFloat().coerceIn(0.012f, innerHeight)
            val componentDepth = (component.depthMm / 1000.0).toFloat().coerceIn(0.008f, depth * 0.8f)
            val x = (-width / 2.0 + component.xMm / 1000.0 + componentWidth / 2.0).toFloat()
            val y = (height / 2.0 - component.yMm / 1000.0 - componentHeight / 2.0).toFloat()
            val z = depth / 2f - componentDepth / 2f - 0.018f - (component.zMm / 1000.0).toFloat()
            val deviceMaterial = when {
                cad -> defaultDeviceMaterial
                component.category.contains("CONTROL", ignoreCase = true) -> materials[6]
                component.category.contains("DISTRIBUTION", ignoreCase = true) -> materials[7]
                else -> defaultDeviceMaterial
            }
            CubeNode(
                size = Size(x = componentWidth, y = componentHeight, z = componentDepth),
                position = Position(x = x, y = y, z = z),
                rotation = Rotation(
                    x = component.rotationXDeg.toFloat(),
                    y = component.rotationYDeg.toFloat(),
                    z = component.rotationZDeg.toFloat()
                ),
                materialInstance = deviceMaterial
            )

            // Indicative front details: these are visual envelopes, not manufacturer CAD geometry.
            val frontZ = z + componentDepth / 2f + 0.0025f
            val detailMaterial = if (cad) materials[2] else materials[9]
            val terminalMaterial = materials[8]
            val normalizedId = component.catalogId.lowercase()
            when {
                normalizedId.contains("a9f44310") || normalizedId.contains("mcb") -> {
                    val poleCount = if (component.widthMm >= 35.0) 3 else 1
                    val poleWidth = componentWidth / (poleCount * 1.65f)
                    repeat(poleCount) { pole ->
                        val poleX = x - componentWidth / 2f + componentWidth * (pole + 0.5f) / poleCount
                        CubeNode(
                            size = Size(x = poleWidth, y = componentHeight * 0.72f, z = 0.009f),
                            position = Position(x = poleX, y = y, z = frontZ),
                            materialInstance = detailMaterial
                        )
                        CubeNode(
                            size = Size(x = poleWidth * 0.55f, y = componentHeight * 0.12f, z = 0.012f),
                            position = Position(x = poleX, y = y + componentHeight * 0.12f, z = frontZ + 0.006f),
                            materialInstance = terminalMaterial
                        )
                    }
                }
                normalizedId.contains("gv2me14") || component.name.contains("guardamotor", true) -> {
                    CubeNode(
                        size = Size(x = componentWidth * 0.58f, y = componentHeight * 0.28f, z = 0.012f),
                        position = Position(x = x, y = y + componentHeight * 0.18f, z = frontZ + 0.006f),
                        materialInstance = detailMaterial
                    )
                    CubeNode(
                        size = Size(x = componentWidth * 0.22f, y = componentHeight * 0.16f, z = 0.018f),
                        position = Position(x = x, y = y - componentHeight * 0.2f, z = frontZ + 0.012f),
                        materialInstance = terminalMaterial
                    )
                }
                normalizedId.contains("lc1d09b7") || component.name.contains("contactor", true) -> {
                    repeat(3) { pole ->
                        val poleX = x - componentWidth * 0.32f + pole * componentWidth * 0.32f
                        CubeNode(
                            size = Size(x = componentWidth * 0.2f, y = componentHeight * 0.2f, z = 0.012f),
                            position = Position(x = poleX, y = y + componentHeight * 0.28f, z = frontZ + 0.006f),
                            materialInstance = terminalMaterial
                        )
                    }
                    CubeNode(
                        size = Size(x = componentWidth * 0.62f, y = componentHeight * 0.32f, z = 0.014f),
                        position = Position(x = x, y = y - componentHeight * 0.12f, z = frontZ + 0.008f),
                        materialInstance = detailMaterial
                    )
                    CubeNode(
                        size = Size(x = componentWidth * 0.24f, y = componentHeight * 0.1f, z = 0.012f),
                        position = Position(x = x, y = y - componentHeight * 0.34f, z = frontZ + 0.006f),
                        materialInstance = terminalMaterial
                    )
                }
                component.category.contains("CONTROL", ignoreCase = true) -> {
                    CubeNode(
                        size = Size(x = componentWidth * 0.56f, y = componentHeight * 0.42f, z = 0.01f),
                        position = Position(x = x, y = y, z = frontZ + 0.005f),
                        materialInstance = detailMaterial
                    )
                }
                else -> {
                    CubeNode(
                        size = Size(x = componentWidth * 0.72f, y = componentHeight * 0.12f, z = 0.01f),
                        position = Position(x = x, y = y + componentHeight * 0.28f, z = frontZ + 0.005f),
                        materialInstance = terminalMaterial
                    )
                }
            }
        }
    }
}


private data class PanelPoint3D(val x: Float, val y: Float, val z: Float)

private fun cabinetPoint(
    panel: ElectricalPanel,
    xMm: Double,
    yMm: Double,
    zMm: Double
): PanelPoint3D = PanelPoint3D(
    x = (-panel.enclosureWidthMm / 2000.0 + xMm / 1000.0).toFloat(),
    y = (panel.enclosureHeightMm / 2000.0 - yMm / 1000.0).toFloat(),
    z = (panel.enclosureDepthMm / 2000.0 - zMm / 1000.0 - 0.018).toFloat()
)

/** Terminal placement for the starter catalog, anchored to each device envelope. */
private fun terminalPoint(
    panel: ElectricalPanel,
    component: PanelComponent,
    terminalId: String
): PanelPoint3D {
    val terminals = component.terminalIds
    val index = terminals.indexOf(terminalId).coerceAtLeast(0)
    val upper = setOf("1", "1L1", "3L2", "5L3", "L", "N", "PE")
    val lower = setOf("2", "2T1", "4T2", "6T3", "+", "-", "13", "11", "15")
    val leftSide = setOf("A1", "95", "97", "16", "18")
    val rightSide = setOf("A2", "96", "98", "14", "12")
    val normalized = when {
        terminalId in upper -> Pair((index % 3 + 1) / 4.0, 0.0)
        terminalId in lower -> Pair((index % 3 + 1) / 4.0, 1.0)
        terminalId in leftSide -> Pair(0.0, 0.35 + (index % 2) * 0.3)
        terminalId in rightSide -> Pair(1.0, 0.35 + (index % 2) * 0.3)
        else -> {
            val fraction = (index + 1.0) / (terminals.size + 1.0)
            if (index % 2 == 0) Pair(fraction, 0.0) else Pair(fraction, 1.0)
        }
    }
    // Rotate the terminal anchor around the device center so cable endpoints
    // follow the component when the user changes its orientation.
    val x = (normalized.first - 0.5) * component.widthMm
    val y = (0.5 - normalized.second) * component.heightMm
    val z = component.depthMm / 2.0
    val rx = Math.toRadians(component.rotationXDeg)
    val ry = Math.toRadians(component.rotationYDeg)
    val rz = Math.toRadians(component.rotationZDeg)

    val y1 = y * kotlin.math.cos(rx) - z * kotlin.math.sin(rx)
    val z1 = y * kotlin.math.sin(rx) + z * kotlin.math.cos(rx)
    val x2 = x * kotlin.math.cos(ry) + z1 * kotlin.math.sin(ry)
    val z2 = -x * kotlin.math.sin(ry) + z1 * kotlin.math.cos(ry)
    val x3 = x2 * kotlin.math.cos(rz) - y1 * kotlin.math.sin(rz)
    val y3 = x2 * kotlin.math.sin(rz) + y1 * kotlin.math.cos(rz)

    val centerX = component.xMm + component.widthMm / 2.0
    val centerY = component.yMm + component.heightMm / 2.0
    val centerZ = component.zMm + component.depthMm / 2.0
    return cabinetPoint(
        panel,
        centerX + x3,
        centerY - y3,
        centerZ - z2
    )
}
