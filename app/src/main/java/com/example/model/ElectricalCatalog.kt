package com.example.model

enum class ComponentCategory(val displayName: String, val shortLabel: String) {
    LIGHTING("Iluminación", "Luces"),
    SWITCHES("Interruptores y Control", "Control"),
    OUTLETS("Tomacorrientes", "Tomas"),
    PANELS("Tableros y Protección", "Tableros"),
    APPLIANCES("Equipos y Cargas", "Equipos"),
    DATA("Datos y Seguridad", "Datos"),
    CONDUIT("Canalización y Notas", "Red")
}

enum class CircuitType(val displayName: String, val colorHex: Int, val defaultCircuitName: String) {
    LIGHTING("Iluminación", 0xFFD97706.toInt(), "C1-ILUM"),
    OUTLETS("Tomacorrientes", 0xFF2563EB.toInt(), "C2-TOMA"),
    POWER("Fuerza / Alta potencia", 0xFFDC2626.toInt(), "C3-FUERZA"),
    MAIN_FEED("Acometida principal", 0xFF7C3AED.toInt(), "ACOM"),
    GROUND("Puesta a tierra", 0xFF16A34A.toInt(), "PAT"),
    DATA("Datos / Telecom", 0xFF0891B2.toInt(), "DATOS")
}

data class ElectricalComponentDef(
    val typeKey: String,
    val code: String,
    val name: String,
    val shortName: String,
    val prefixTag: String,
    val category: ComponentCategory,
    val defaultCircuitType: CircuitType,
    val defaultPowerWatts: Double,
    val defaultBreakerAmps: Int,
    val defaultWireGauge: String,
    val defaultMountHeightM: Double,
    val description: String
)

object ElectricalCatalog {
    val all: List<ElectricalComponentDef> = listOf(
        // 1. ILUMINACIÓN (8)
        ElectricalComponentDef(
            typeKey = "LIGHT_LED_CEILING", code = "LUM-01", name = "Luminaria LED de techo",
            shortName = "LED Techo", prefixTag = "L", category = ComponentCategory.LIGHTING,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 18.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 2.60,
            description = "Panel o plafón LED empotrado o sobrepuesto en techo."
        ),
        ElectricalComponentDef(
            typeKey = "LIGHT_BULB", code = "LUM-02", name = "Punto de luz / Foco",
            shortName = "Foco", prefixTag = "F", category = ComponentCategory.LIGHTING,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 12.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 2.60,
            description = "Portalámpara estándar en techo para bombillo LED."
        ),
        ElectricalComponentDef(
            typeKey = "LIGHT_WALL_SCONCE", code = "LUM-03", name = "Aplique / Lámpara de pared",
            shortName = "Aplique", prefixTag = "AP", category = ComponentCategory.LIGHTING,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 12.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 2.00,
            description = "Luminaria mural interior o de pasillo."
        ),
        ElectricalComponentDef(
            typeKey = "LIGHT_FLUORESCENT", code = "LUM-04", name = "Luminaria lineal / Tubo LED",
            shortName = "Tubo LED", prefixTag = "TL", category = ComponentCategory.LIGHTING,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 36.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 2.70,
            description = "Tubo o regleta lineal para cocina, garaje o local."
        ),
        ElectricalComponentDef(
            typeKey = "LIGHT_SPOT", code = "LUM-05", name = "Ojo de buey / Spot empotrable",
            shortName = "Spot", prefixTag = "SP", category = ComponentCategory.LIGHTING,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 9.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 2.60,
            description = "Foco direccional empotrado en cielo raso."
        ),
        ElectricalComponentDef(
            typeKey = "LIGHT_EXTERIOR_FLOOD", code = "LUM-06", name = "Reflector exterior IP65",
            shortName = "Reflector", prefixTag = "RF", category = ComponentCategory.LIGHTING,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 50.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 3.00,
            description = "Proyector exterior hermético para patio o fachada."
        ),
        ElectricalComponentDef(
            typeKey = "LIGHT_EMERGENCY", code = "LUM-07", name = "Luminaria de emergencia",
            shortName = "Emergencia", prefixTag = "EM", category = ComponentCategory.LIGHTING,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 8.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 2.30,
            description = "Equipo autónomo con batería de respaldo para evacuación."
        ),
        ElectricalComponentDef(
            typeKey = "LIGHT_CEILING_FAN", code = "LUM-08", name = "Ventilador de techo con luz",
            shortName = "Ventilador", prefixTag = "VT", category = ComponentCategory.LIGHTING,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 75.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 2.50,
            description = "Abanico de techo con kit de iluminación integrado."
        ),

        // 2. INTERRUPTORES Y CONTROL (9)
        ElectricalComponentDef(
            typeKey = "SWITCH_SINGLE", code = "INT-01", name = "Interruptor sencillo (1 vía)",
            shortName = "Sencillo", prefixTag = "S", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 1.20,
            description = "Interruptor unipolar para control de un circuito de luz."
        ),
        ElectricalComponentDef(
            typeKey = "SWITCH_DOUBLE", code = "INT-02", name = "Interruptor doble",
            shortName = "Doble", prefixTag = "S2", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 1.20,
            description = "Dos teclas independientes para dos grupos de iluminación."
        ),
        ElectricalComponentDef(
            typeKey = "SWITCH_TRIPLE", code = "INT-03", name = "Interruptor triple",
            shortName = "Triple", prefixTag = "S3", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 1.20,
            description = "Tres teclas independientes en una misma caja."
        ),
        ElectricalComponentDef(
            typeKey = "SWITCH_3WAY", code = "INT-04", name = "Conmutador / Escalera (3 vías)",
            shortName = "3 Vías", prefixTag = "SC", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 1.20,
            description = "Controla una luminaria desde dos puntos diferentes."
        ),
        ElectricalComponentDef(
            typeKey = "SWITCH_4WAY", code = "INT-05", name = "Interruptor de cruce (4 vías)",
            shortName = "4 Vías", prefixTag = "SX", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 1.20,
            description = "Permite controlar iluminación desde 3 o más ubicaciones."
        ),
        ElectricalComponentDef(
            typeKey = "SWITCH_DIMMER", code = "INT-06", name = "Atenuador / Dimmer",
            shortName = "Dimmer", prefixTag = "DM", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 1.20,
            description = "Regulador electrónico de intensidad lumínica."
        ),
        ElectricalComponentDef(
            typeKey = "SWITCH_MOTION", code = "INT-07", name = "Sensor de movimiento PIR",
            shortName = "Sensor PIR", prefixTag = "SM", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 2.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 2.20,
            description = "Encendido automático por presencia para pasillos o baños."
        ),
        ElectricalComponentDef(
            typeKey = "SWITCH_BELL_PUSH", code = "INT-08", name = "Pulsador de timbre",
            shortName = "Pulsador", prefixTag = "PT", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.DATA, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#16 AWG (1.5 mm²)", defaultMountHeightM = 1.20,
            description = "Botón pulsador momentáneo para timbre o portero."
        ),
        ElectricalComponentDef(
            typeKey = "SWITCH_TIMER", code = "INT-09", name = "Temporizador horario",
            shortName = "Timer", prefixTag = "TM", category = ComponentCategory.SWITCHES,
            defaultCircuitType = CircuitType.LIGHTING, defaultPowerWatts = 3.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#14 AWG (2.5 mm²)", defaultMountHeightM = 1.40,
            description = "Control automático programable para exteriores o bombas."
        ),

        // 3. TOMACORRIENTES (7)
        ElectricalComponentDef(
            typeKey = "OUTLET_DUPLEX", code = "TOM-01", name = "Toma doble polarizado con tierra",
            shortName = "Toma Doble", prefixTag = "TC", category = ComponentCategory.OUTLETS,
            defaultCircuitType = CircuitType.OUTLETS, defaultPowerWatts = 180.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 0.40,
            description = "Tomacorriente estándar duplex con puesta a tierra."
        ),
        ElectricalComponentDef(
            typeKey = "OUTLET_SINGLE", code = "TOM-02", name = "Toma sencillo polarizado",
            shortName = "Toma Senc.", prefixTag = "TS", category = ComponentCategory.OUTLETS,
            defaultCircuitType = CircuitType.OUTLETS, defaultPowerWatts = 150.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 0.40,
            description = "Salida eléctrica individual de uso general."
        ),
        ElectricalComponentDef(
            typeKey = "OUTLET_GFCI", code = "TOM-03", name = "Toma GFCI (falla a tierra)",
            shortName = "Toma GFCI", prefixTag = "GF", category = ComponentCategory.OUTLETS,
            defaultCircuitType = CircuitType.OUTLETS, defaultPowerWatts = 180.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 1.10,
            description = "Obligatorio en zonas húmedas: baños, cocinas y lavandería."
        ),
        ElectricalComponentDef(
            typeKey = "OUTLET_220V", code = "TOM-04", name = "Toma especial 220V / Alta potencia",
            shortName = "Toma 220V", prefixTag = "T220", category = ComponentCategory.OUTLETS,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 1500.0,
            defaultBreakerAmps = 30, defaultWireGauge = "#10 AWG (6 mm²)", defaultMountHeightM = 0.60,
            description = "Salida dedicada bifásica para estufa, secadora o AC."
        ),
        ElectricalComponentDef(
            typeKey = "OUTLET_WEATHERPROOF", code = "TOM-05", name = "Toma exterior hermético IP65",
            shortName = "Toma IP65", prefixTag = "TE", category = ComponentCategory.OUTLETS,
            defaultCircuitType = CircuitType.OUTLETS, defaultPowerWatts = 180.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 0.50,
            description = "Tomacorriente con tapa impermeable para intemperie."
        ),
        ElectricalComponentDef(
            typeKey = "OUTLET_USB", code = "TOM-06", name = "Toma doble con puertos USB",
            shortName = "Toma USB", prefixTag = "TU", category = ComponentCategory.OUTLETS,
            defaultCircuitType = CircuitType.OUTLETS, defaultPowerWatts = 180.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 0.40,
            description = "Tomacorriente con cargadores USB-A/USB-C integrados."
        ),
        ElectricalComponentDef(
            typeKey = "OUTLET_FLOOR", code = "TOM-07", name = "Toma de piso empotrado",
            shortName = "Toma Piso", prefixTag = "TP", category = ComponentCategory.OUTLETS,
            defaultCircuitType = CircuitType.OUTLETS, defaultPowerWatts = 180.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 0.00,
            description = "Caja de piso con tapa abatible para oficinas o salas."
        ),

        // 4. TABLEROS Y PROTECCIÓN (8)
        ElectricalComponentDef(
            typeKey = "PANEL_MAIN", code = "TAB-01", name = "Tablero general de distribución",
            shortName = "Tab. Gral", prefixTag = "TG", category = ComponentCategory.PANELS,
            defaultCircuitType = CircuitType.MAIN_FEED, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 63, defaultWireGauge = "#6 AWG (16 mm²)", defaultMountHeightM = 1.60,
            description = "Centro de carga principal con barras de fase, neutro y tierra."
        ),
        ElectricalComponentDef(
            typeKey = "PANEL_SUB", code = "TAB-02", name = "Subtablero secundario",
            shortName = "Subtablero", prefixTag = "ST", category = ComponentCategory.PANELS,
            defaultCircuitType = CircuitType.MAIN_FEED, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 40, defaultWireGauge = "#8 AWG (10 mm²)", defaultMountHeightM = 1.60,
            description = "Tablero derivado para segundo nivel, anexo o área técnica."
        ),
        ElectricalComponentDef(
            typeKey = "METER_KWH", code = "TAB-03", name = "Medidor de energía (kWh)",
            shortName = "Medidor", prefixTag = "M", category = ComponentCategory.PANELS,
            defaultCircuitType = CircuitType.MAIN_FEED, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 100, defaultWireGauge = "#4 AWG (25 mm²)", defaultMountHeightM = 1.70,
            description = "Equipo de medición de consumo eléctrico de la compañía."
        ),
        ElectricalComponentDef(
            typeKey = "BREAKER_TM", code = "PRO-01", name = "Interruptor termomagnético (Breaker)",
            shortName = "Breaker", prefixTag = "IT", category = ComponentCategory.PANELS,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 1.60,
            description = "Protección contra sobrecarga y cortocircuito."
        ),
        ElectricalComponentDef(
            typeKey = "BREAKER_RCD", code = "PRO-02", name = "Interruptor diferencial (RCD / ID)",
            shortName = "Diferencial", prefixTag = "ID", category = ComponentCategory.PANELS,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 40, defaultWireGauge = "#8 AWG (10 mm²)", defaultMountHeightM = 1.60,
            description = "Protección diferencial de 30mA contra choque eléctrico."
        ),
        ElectricalComponentDef(
            typeKey = "SURGE_DPS", code = "PRO-03", name = "Supresor de picos / DPS",
            shortName = "DPS", prefixTag = "DPS", category = ComponentCategory.PANELS,
            defaultCircuitType = CircuitType.GROUND, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 40, defaultWireGauge = "#10 AWG (6 mm²)", defaultMountHeightM = 1.60,
            description = "Descargador de sobretensiones transitorias."
        ),
        ElectricalComponentDef(
            typeKey = "EARTH_GROUND", code = "PRO-04", name = "Puesta a tierra / Varilla",
            shortName = "Tierra", prefixTag = "PAT", category = ComponentCategory.PANELS,
            defaultCircuitType = CircuitType.GROUND, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 0, defaultWireGauge = "#6 AWG (16 mm²)", defaultMountHeightM = 0.00,
            description = "Electrodo Copperweld y registro de inspección a tierra."
        ),
        ElectricalComponentDef(
            typeKey = "FUSE_CUTOUT", code = "PRO-05", name = "Fusible / Cortacircuitos",
            shortName = "Fusible", prefixTag = "FU", category = ComponentCategory.PANELS,
            defaultCircuitType = CircuitType.MAIN_FEED, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 30, defaultWireGauge = "#10 AWG (6 mm²)", defaultMountHeightM = 1.60,
            description = "Protección fusible de desconexión rápida."
        ),

        // 5. EQUIPOS Y CARGAS (8)
        ElectricalComponentDef(
            typeKey = "APP_AC", code = "CAR-01", name = "Aire acondicionado (Minisplit)",
            shortName = "A/C", prefixTag = "AC", category = ComponentCategory.APPLIANCES,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 1800.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#10 AWG (6 mm²)", defaultMountHeightM = 2.20,
            description = "Unidad de climatización en circuito independiente."
        ),
        ElectricalComponentDef(
            typeKey = "APP_FRIDGE", code = "CAR-02", name = "Refrigerador / Nevera",
            shortName = "Nevera", prefixTag = "REF", category = ComponentCategory.APPLIANCES,
            defaultCircuitType = CircuitType.OUTLETS, defaultPowerWatts = 350.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 0.60,
            description = "Salida dedicada para refrigeración doméstica."
        ),
        ElectricalComponentDef(
            typeKey = "APP_STOVE", code = "CAR-03", name = "Estufa / Horno eléctrico",
            shortName = "Estufa", prefixTag = "EST", category = ComponentCategory.APPLIANCES,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 3500.0,
            defaultBreakerAmps = 40, defaultWireGauge = "#8 AWG (10 mm²)", defaultMountHeightM = 0.50,
            description = "Carga térmica de alta potencia en cocina."
        ),
        ElectricalComponentDef(
            typeKey = "APP_MICROWAVE", code = "CAR-04", name = "Horno microondas",
            shortName = "Microondas", prefixTag = "MW", category = ComponentCategory.APPLIANCES,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 1200.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 1.20,
            description = "Salida independiente recomendada para cocina."
        ),
        ElectricalComponentDef(
            typeKey = "APP_HEATER", code = "CAR-05", name = "Calentador de agua / Boiler",
            shortName = "Calentador", prefixTag = "CAL", category = ComponentCategory.APPLIANCES,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 2500.0,
            defaultBreakerAmps = 25, defaultWireGauge = "#10 AWG (6 mm²)", defaultMountHeightM = 1.50,
            description = "Termo eléctrico o ducha rápida."
        ),
        ElectricalComponentDef(
            typeKey = "APP_PUMP", code = "CAR-06", name = "Bomba de agua / Motor",
            shortName = "Bomba", prefixTag = "BM", category = ComponentCategory.APPLIANCES,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 750.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 0.50,
            description = "Motor eléctrico monofásico o trifásico (1 HP aprox.)."
        ),
        ElectricalComponentDef(
            typeKey = "APP_WASHER", code = "CAR-07", name = "Lavadora / Secadora",
            shortName = "Lavadora", prefixTag = "LAV", category = ComponentCategory.APPLIANCES,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 1500.0,
            defaultBreakerAmps = 20, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 1.10,
            description = "Punto de fuerza en área de lavado."
        ),
        ElectricalComponentDef(
            typeKey = "APP_GATE", code = "CAR-08", name = "Motor de portón eléctrico",
            shortName = "Portón", prefixTag = "PG", category = ComponentCategory.APPLIANCES,
            defaultCircuitType = CircuitType.POWER, defaultPowerWatts = 500.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#12 AWG (4 mm²)", defaultMountHeightM = 0.60,
            description = "Automatismo de acceso vehicular."
        ),

        // 6. DATOS Y SEGURIDAD (7)
        ElectricalComponentDef(
            typeKey = "DATA_RJ45", code = "DAT-01", name = "Punto de red RJ45 (Ethernet)",
            shortName = "RJ45", prefixTag = "LAN", category = ComponentCategory.DATA,
            defaultCircuitType = CircuitType.DATA, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 0, defaultWireGauge = "UTP Cat 6", defaultMountHeightM = 0.40,
            description = "Roseta de red estructurada para internet cableado."
        ),
        ElectricalComponentDef(
            typeKey = "DATA_TV", code = "DAT-02", name = "Toma TV / Coaxial",
            shortName = "TV Coax", prefixTag = "TV", category = ComponentCategory.DATA,
            defaultCircuitType = CircuitType.DATA, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 0, defaultWireGauge = "Coaxial RG-6", defaultMountHeightM = 1.10,
            description = "Salida de señal de antena o televisión por cable."
        ),
        ElectricalComponentDef(
            typeKey = "DATA_INTERCOM", code = "DAT-03", name = "Intercomunicador / Citófono",
            shortName = "Citófono", prefixTag = "INT", category = ComponentCategory.DATA,
            defaultCircuitType = CircuitType.DATA, defaultPowerWatts = 10.0,
            defaultBreakerAmps = 15, defaultWireGauge = "UTP 4 pares", defaultMountHeightM = 1.40,
            description = "Estación interior de audio o videoportero."
        ),
        ElectricalComponentDef(
            typeKey = "DATA_CCTV", code = "DAT-04", name = "Cámara de seguridad CCTV",
            shortName = "CCTV", prefixTag = "CAM", category = ComponentCategory.DATA,
            defaultCircuitType = CircuitType.DATA, defaultPowerWatts = 12.0,
            defaultBreakerAmps = 15, defaultWireGauge = "UTP Cat 6 PoE", defaultMountHeightM = 2.70,
            description = "Cámara IP o analógica de videovigilancia."
        ),
        ElectricalComponentDef(
            typeKey = "DATA_BELL", code = "DAT-05", name = "Timbre / Chicharra",
            shortName = "Timbre", prefixTag = "TB", category = ComponentCategory.DATA,
            defaultCircuitType = CircuitType.DATA, defaultPowerWatts = 8.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#16 AWG (1.5 mm²)", defaultMountHeightM = 2.10,
            description = "Señalización acústica interior."
        ),
        ElectricalComponentDef(
            typeKey = "DATA_SMOKE", code = "DAT-06", name = "Detector de humo",
            shortName = "Humo", prefixTag = "DH", category = ComponentCategory.DATA,
            defaultCircuitType = CircuitType.DATA, defaultPowerWatts = 3.0,
            defaultBreakerAmps = 15, defaultWireGauge = "#16 AWG (1.5 mm²)", defaultMountHeightM = 2.60,
            description = "Sensor fotoeléctrico de alarma contra incendio."
        ),
        ElectricalComponentDef(
            typeKey = "DATA_ROUTER", code = "DAT-07", name = "Rack / Router Wi-Fi",
            shortName = "Router", prefixTag = "RTR", category = ComponentCategory.DATA,
            defaultCircuitType = CircuitType.DATA, defaultPowerWatts = 25.0,
            defaultBreakerAmps = 15, defaultWireGauge = "UTP Cat 6", defaultMountHeightM = 1.80,
            description = "Nodo central de telecomunicaciones y distribución de red."
        ),

        // 7. CANALIZACIÓN Y REFERENCIAS (3)
        ElectricalComponentDef(
            typeKey = "JUNCTION_BOX", code = "CAN-01", name = "Caja de registro / Paso octogonal",
            shortName = "Caja Paso", prefixTag = "CR", category = ComponentCategory.CONDUIT,
            defaultCircuitType = CircuitType.OUTLETS, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 0, defaultWireGauge = "-", defaultMountHeightM = 2.60,
            description = "Caja de empalme, derivación o registro de tubería."
        ),
        ElectricalComponentDef(
            typeKey = "SERVICE_DROP", code = "CAN-02", name = "Acometida principal",
            shortName = "Acometida", prefixTag = "ACOM", category = ComponentCategory.CONDUIT,
            defaultCircuitType = CircuitType.MAIN_FEED, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 100, defaultWireGauge = "#4 AWG (25 mm²)", defaultMountHeightM = 3.50,
            description = "Punto de llegada de la red pública de suministro."
        ),
        ElectricalComponentDef(
            typeKey = "CONDUIT_RISER", code = "CAN-03", name = "Subida / Bajante de tubería",
            shortName = "Bajante", prefixTag = "BJ", category = ComponentCategory.CONDUIT,
            defaultCircuitType = CircuitType.MAIN_FEED, defaultPowerWatts = 0.0,
            defaultBreakerAmps = 0, defaultWireGauge = "-", defaultMountHeightM = 0.00,
            description = "Indica paso vertical de canalización entre pisos o losas."
        )
    )

    private val byKey: Map<String, ElectricalComponentDef> = all.associateBy { it.typeKey }

    fun get(typeKey: String): ElectricalComponentDef =
        byKey[typeKey] ?: all.first()

    fun byCategory(category: ComponentCategory): List<ElectricalComponentDef> =
        all.filter { it.category == category }

    val availableWireGauges = listOf(
        "#16 AWG (1.5 mm²)",
        "#14 AWG (2.5 mm²)",
        "#12 AWG (4 mm²)",
        "#10 AWG (6 mm²)",
        "#8 AWG (10 mm²)",
        "#6 AWG (16 mm²)",
        "#4 AWG (25 mm²)",
        "#2 AWG (35 mm²)",
        "UTP Cat 6",
        "Coaxial RG-6"
    )

    val availableConduits = listOf(
        "PVC 1/2\" (16mm)",
        "PVC 3/4\" (20mm)",
        "PVC 1\" (25mm)",
        "EMT 1/2\"",
        "EMT 3/4\"",
        "EMT 1\"",
        "Corrugado 1/2\"",
        "Corrugado 3/4\""
    )

    val availableBreakerRatings = listOf(0, 10, 15, 20, 25, 30, 32, 40, 50, 63, 80, 100, 125)
    val availableVoltages = listOf(120, 127, 220, 230, 240, 380, 440)
    val availableScales = listOf("1:25", "1:50", "1:75", "1:100", "1:200")
}
