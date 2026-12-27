package com.example.panels.model

/**
 * Starter catalog for the panel editor.
 *
 * Entries marked dataVerified use dimensions and terminal designations checked against
 * the manufacturer's product documentation. Other entries remain indicative placeholders;
 * they must not be treated as manufacturer-specific equipment.
 */
data class PanelCatalogItem(
    val id: String,
    val category: String,
    val name: String,
    val widthMm: Double,
    val heightMm: Double,
    val depthMm: Double,
    val terminals: List<String>,
    val manufacturer: String = "",
    val model: String = "",
    val asset3d: String = "",
    val sourceUrl: String = "",
    val dataVerified: Boolean = false
) {
    fun createComponent(
        xMm: Double = 20.0,
        yMm: Double = 20.0,
        zMm: Double = 0.0
    ): PanelComponent = PanelComponent(
        catalogId = id,
        category = category,
        name = name,
        manufacturer = manufacturer,
        model = model,
        asset3d = asset3d,
        datasheetUrl = sourceUrl,
        dataVerified = dataVerified,
        xMm = xMm,
        yMm = yMm,
        zMm = zMm,
        widthMm = widthMm,
        heightMm = heightMm,
        depthMm = depthMm,
        terminalIds = terminals
    )
}

object PanelCatalog {
    val items: List<PanelCatalogItem> = listOf(
        PanelCatalogItem(
            id = "protection.mcb.1p",
            category = "PROTECTION",
            name = "Interruptor termomagnético 1P",
            widthMm = 18.0, heightMm = 82.0, depthMm = 70.0,
            terminals = listOf("1", "2")
        ),
        PanelCatalogItem(
            id = "protection.mcb.3p",
            category = "PROTECTION",
            name = "Interruptor termomagnético 3P",
            widthMm = 54.0, heightMm = 82.0, depthMm = 70.0,
            terminals = listOf("1", "2", "3", "4", "5", "6")
        ),
        PanelCatalogItem(
            id = "protection.motor_guard",
            category = "PROTECTION",
            name = "Guardamotor",
            widthMm = 45.0, heightMm = 100.0, depthMm = 90.0,
            terminals = listOf("1L1", "3L2", "5L3", "2T1", "4T2", "6T3")
        ),
        PanelCatalogItem(
            id = "control.contactor.9a",
            category = "MOTOR_CONTROL",
            name = "Contactor 9 A",
            widthMm = 45.0, heightMm = 85.0, depthMm = 95.0,
            terminals = listOf("1L1", "3L2", "5L3", "2T1", "4T2", "6T3", "A1", "A2")
        ),
        PanelCatalogItem(
            id = "control.thermal_relay",
            category = "PROTECTION",
            name = "Relé térmico",
            widthMm = 45.0, heightMm = 75.0, depthMm = 75.0,
            terminals = listOf("1L1", "3L2", "5L3", "2T1", "4T2", "6T3", "95", "96", "97", "98")
        ),
        PanelCatalogItem(
            id = "control.timer",
            category = "CONTROL",
            name = "Temporizador",
            widthMm = 18.0, heightMm = 90.0, depthMm = 65.0,
            terminals = listOf("A1", "A2", "15", "16", "18")
        ),
        PanelCatalogItem(
            id = "control.pushbutton.start",
            category = "CONTROL",
            name = "Pulsador marcha",
            widthMm = 22.0, heightMm = 35.0, depthMm = 45.0,
            terminals = listOf("13", "14")
        ),
        PanelCatalogItem(
            id = "control.pushbutton.stop",
            category = "CONTROL",
            name = "Pulsador parada",
            widthMm = 22.0, heightMm = 35.0, depthMm = 45.0,
            terminals = listOf("11", "12")
        ),
        PanelCatalogItem(
            id = "control.selector",
            category = "CONTROL",
            name = "Selector 2 posiciones",
            widthMm = 22.0, heightMm = 35.0, depthMm = 45.0,
            terminals = listOf("13", "14", "21", "22")
        ),
        PanelCatalogItem(
            id = "distribution.terminal",
            category = "DISTRIBUTION",
            name = "Bornera de paso",
            widthMm = 6.0, heightMm = 45.0, depthMm = 42.0,
            terminals = listOf("1", "2")
        ),
        // Manufacturer-verified reference devices. Values are dimensional envelopes
        // (width x height x depth) taken from the linked Schneider Electric product pages.
        PanelCatalogItem(
            id = "schneider.acti9.a9f44310",
            category = "PROTECTION",
            name = "Interruptor iC60N 3P 10 A curva C",
            widthMm = 54.0, heightMm = 85.0, depthMm = 78.5,
            terminals = listOf("1", "3", "5", "2", "4", "6"),
            manufacturer = "Schneider Electric",
            model = "A9F44310",
            sourceUrl = "https://www.se.com/uk/en/product/A9F44310/acti9-ic60n-3p-10a-c-miniature-circuit-breaker/",
            dataVerified = true
        ),
        PanelCatalogItem(
            id = "schneider.tesys.gv2me14",
            category = "PROTECTION",
            name = "Guardamotor TeSys GV2ME14 6–10 A",
            widthMm = 45.0, heightMm = 89.0, depthMm = 78.5,
            terminals = listOf("1L1", "3L2", "5L3", "2T1", "4T2", "6T3"),
            manufacturer = "Schneider Electric",
            model = "GV2ME14",
            sourceUrl = "https://www.se.com/uk/en/product/GV2ME14/motor-circuit-breaker-tesys-gv2-3p-610-a-thermal-magnetic-screw-clamp-terminals/",
            dataVerified = true
        ),
        PanelCatalogItem(
            id = "schneider.tesys.lc1d09b7",
            category = "MOTOR_CONTROL",
            name = "Contactor TeSys D 9 A bobina 24 V CA",
            widthMm = 45.0, heightMm = 77.0, depthMm = 86.0,
            terminals = listOf("1L1", "3L2", "5L3", "2T1", "4T2", "6T3", "A1", "A2", "13", "14", "21", "22"),
            manufacturer = "Schneider Electric",
            model = "LC1D09B7",
            sourceUrl = "https://www.se.com/uk/en/product/LC1D09B7/tesys-d-contactor-3p3-no-ac3-440-v-9-a-24-v-ac-coil/",
            dataVerified = true
        ),
        PanelCatalogItem(
            id = "distribution.power_supply",
            category = "DISTRIBUTION",
            name = "Fuente 24 V CC",
            widthMm = 55.0, heightMm = 90.0, depthMm = 65.0,
            terminals = listOf("L", "N", "PE", "+", "-")
        )
    )

    fun categories(): List<String> = items.map { it.category }.distinct()

    fun byCategory(category: String): List<PanelCatalogItem> =
        items.filter { it.category == category }
}
