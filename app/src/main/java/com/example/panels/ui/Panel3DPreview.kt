package com.example.panels.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.panels.model.ElectricalPanel
import com.example.panels.model.PanelComponent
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
            materialLoader.createColorInstance(Color(0xFFB1B7BB).toArgb(), 0.58f, 0.34f) // realistic distribution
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

        components.forEach { component ->
            val componentWidth = (component.widthMm / 1000.0).toFloat().coerceIn(0.006f, innerWidth)
            val componentHeight = (component.heightMm / 1000.0).toFloat().coerceIn(0.012f, innerHeight)
            val componentDepth = (component.depthMm / 1000.0).toFloat().coerceIn(0.008f, depth * 0.8f)
            val x = (-width / 2.0 + component.xMm / 1000.0 + componentWidth / 2.0).toFloat()
            val y = (height / 2.0 - component.yMm / 1000.0 - componentHeight / 2.0).toFloat()
            val z = depth / 2f - componentDepth / 2f - 0.018f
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
        }
    }
}
