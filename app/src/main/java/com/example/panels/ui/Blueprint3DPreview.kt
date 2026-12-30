package com.example.panels.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.Blueprint
import com.example.model.BlueprintComponent
import com.example.model.BlueprintRoom
import com.example.model.BlueprintWire
import com.example.model.ElectricalCatalog
import kotlin.math.atan2
import kotlin.math.sqrt
import io.github.sceneview.SceneView
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size

/**
 * First integrated 3D representation of the existing electrical floor plan.
 * Geometry is derived from the same Firestore-backed rooms, components and wires
 * used by the 2D editor. Dimensions and symbol envelopes are visual references.
 */
@Composable
fun Blueprint3DPreview(
    blueprint: Blueprint,
    rooms: List<BlueprintRoom>,
    components: List<BlueprintComponent>,
    wires: List<BlueprintWire>,
    modifier: Modifier = Modifier
) {
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val materials = remember(materialLoader) {
        listOf(
            materialLoader.createColorInstance(Color(0xFF64748B).toArgb()),
            materialLoader.createColorInstance(Color(0xFFE2E8F0).toArgb()),
            materialLoader.createColorInstance(Color(0xFF2563EB).toArgb()),
            materialLoader.createColorInstance(Color(0xFFF59E0B).toArgb()),
            materialLoader.createColorInstance(Color(0xFF16A34A).toArgb()),
            materialLoader.createColorInstance(Color(0xFFDC2626).toArgb())
        )
    }

    val width = blueprint.widthMeters.toFloat().coerceIn(2f, 60f)
    val depth = blueprint.heightMeters.toFloat().coerceIn(2f, 60f)
    val wallHeight = 2.7f
    val wallThickness = 0.10f

    SceneView(
        modifier = modifier,
        engine = engine,
        materialLoader = materialLoader
    ) {
        // Floor slab and four perimeter walls.
        CubeNode(
            size = Size(x = width, y = 0.08f, z = depth),
            position = Position(y = -0.04f),
            materialInstance = materials[1]
        )
        CubeNode(
            size = Size(x = width, y = wallHeight, z = wallThickness),
            position = Position(y = wallHeight / 2f, z = -depth / 2f),
            materialInstance = materials[0]
        )
        CubeNode(
            size = Size(x = width, y = wallHeight, z = wallThickness),
            position = Position(y = wallHeight / 2f, z = depth / 2f),
            materialInstance = materials[0]
        )
        CubeNode(
            size = Size(x = wallThickness, y = wallHeight, z = depth),
            position = Position(x = -width / 2f, y = wallHeight / 2f),
            materialInstance = materials[0]
        )
        CubeNode(
            size = Size(x = wallThickness, y = wallHeight, z = depth),
            position = Position(x = width / 2f, y = wallHeight / 2f),
            materialInstance = materials[0]
        )

        // Room dividers: four low-opacity-looking neutral wall runs per room.
        rooms.forEach { room ->
            val x = (-width / 2f + room.xMeters + room.widthMeters / 2f).toFloat()
            val z = (-depth / 2f + room.yMeters + room.heightMeters / 2f).toFloat()
            val rw = room.widthMeters.toFloat().coerceAtLeast(0.2f)
            val rd = room.heightMeters.toFloat().coerceAtLeast(0.2f)
            val h = 1.05f
            CubeNode(size = Size(x = rw, y = h, z = 0.055f),
                position = Position(x = x, y = h / 2f, z = z - rd / 2f),
                materialInstance = materials[0])
            CubeNode(size = Size(x = rw, y = h, z = 0.055f),
                position = Position(x = x, y = h / 2f, z = z + rd / 2f),
                materialInstance = materials[0])
            CubeNode(size = Size(x = 0.055f, y = h, z = rd),
                position = Position(x = x - rw / 2f, y = h / 2f, z = z),
                materialInstance = materials[0])
            CubeNode(size = Size(x = 0.055f, y = h, z = rd),
                position = Position(x = x + rw / 2f, y = h / 2f, z = z),
                materialInstance = materials[0])
        }

        val byId = components.associateBy { it.id }
        // Conductors follow the real 2D component coordinates and mount heights.
        wires.forEach { wire ->
            val a = byId[wire.fromComponentId]
            val b = byId[wire.toComponentId]
            if (a != null && b != null) {
                val ax = (-width / 2f + a.xMeters).toFloat()
                val az = (-depth / 2f + a.yMeters).toFloat()
                val bx = (-width / 2f + b.xMeters).toFloat()
                val bz = (-depth / 2f + b.yMeters).toFloat()
                val ay = a.mountHeightM.toFloat().coerceIn(0.12f, wallHeight - 0.12f)
                val by = b.mountHeightM.toFloat().coerceIn(0.12f, wallHeight - 0.12f)
                val dx = bx - ax
                val dz = bz - az
                val horizontal = sqrt(dx * dx + dz * dz)
                if (horizontal > 0.01f) {
                    val angle = Math.toDegrees(atan2(dz.toDouble(), dx.toDouble())).toFloat()
                    CubeNode(
                        size = Size(x = horizontal, y = 0.018f, z = 0.018f),
                        position = Position(x = (ax + bx) / 2f, y = (ay + by) / 2f, z = (az + bz) / 2f),
                        rotation = Rotation(y = angle),
                        materialInstance = when (wire.circuitType.uppercase()) {
                            "LIGHTING" -> materials[3]
                            "OUTLETS" -> materials[2]
                            "GROUND" -> materials[4]
                            else -> materials[5]
                        }
                    )
                }
            }
        }

        // Electrical symbols become compact 3D devices at their configured heights.
        components.forEach { component ->
            val def = ElectricalCatalog.get(component.typeKey)
            val x = (-width / 2f + component.xMeters).toFloat()
            val z = (-depth / 2f + component.yMeters).toFloat()
            val y = component.mountHeightM.toFloat().coerceIn(0.12f, wallHeight - 0.12f)
            val colorIndex = when {
                component.typeKey.contains("LIGHT", true) -> 3
                component.typeKey.contains("OUTLET", true) || component.typeKey.contains("TOMA", true) -> 2
                component.typeKey.contains("SWITCH", true) -> 4
                else -> 5
            }
            val symbolWidth = if (component.typeKey.contains("LIGHT", true)) 0.16f else 0.12f
            CubeNode(
                size = Size(x = symbolWidth, y = 0.07f, z = 0.07f),
                position = Position(x = x, y = y, z = z),
                rotation = Rotation(y = component.rotationDeg.toFloat()),
                materialInstance = materials[colorIndex]
            )
        }
    }
}
