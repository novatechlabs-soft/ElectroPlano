package com.example.drawing

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.Blueprint
import com.example.model.BlueprintComponent
import com.example.model.BlueprintRoom
import com.example.model.BlueprintWire
import com.example.model.CircuitType
import com.example.model.ElectricalCatalog
import com.example.model.SheetStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

data class SheetPalette(
    val background: Int,
    val gridMinor: Int,
    val gridMajor: Int,
    val border: Int,
    val roomFill: Int,
    val roomStroke: Int,
    val roomText: Int,
    val symbolStroke: Int,
    val symbolFill: Int,
    val labelText: Int,
    val dimensionText: Int
)

fun paletteForSheet(style: SheetStyle): SheetPalette = when (style) {
    SheetStyle.WHITE_CAD -> SheetPalette(
        background = Color.parseColor("#FFFFFF"),
        gridMinor = Color.parseColor("#E8EEF5"),
        gridMajor = Color.parseColor("#CBD5E1"),
        border = Color.parseColor("#0F172A"),
        roomFill = Color.parseColor("#F1F5F9"),
        roomStroke = Color.parseColor("#334155"),
        roomText = Color.parseColor("#1E293B"),
        symbolStroke = Color.parseColor("#0F172A"),
        symbolFill = Color.parseColor("#FFFFFF"),
        labelText = Color.parseColor("#0F172A"),
        dimensionText = Color.parseColor("#475569")
    )
    SheetStyle.BLUEPRINT -> SheetPalette(
        background = Color.parseColor("#0D2B4E"),
        gridMinor = Color.parseColor("#163D6B"),
        gridMajor = Color.parseColor("#24578F"),
        border = Color.parseColor("#E0F2FE"),
        roomFill = Color.parseColor("#12365E"),
        roomStroke = Color.parseColor("#7DD3FC"),
        roomText = Color.parseColor("#BAE6FD"),
        symbolStroke = Color.parseColor("#F8FAFC"),
        symbolFill = Color.parseColor("#0D2B4E"),
        labelText = Color.parseColor("#FDE68A"),
        dimensionText = Color.parseColor("#93C5FD")
    )
    SheetStyle.DARK_CAD -> SheetPalette(
        background = Color.parseColor("#0F172A"),
        gridMinor = Color.parseColor("#1E293B"),
        gridMajor = Color.parseColor("#334155"),
        border = Color.parseColor("#CBD5E1"),
        roomFill = Color.parseColor("#172033"),
        roomStroke = Color.parseColor("#64748B"),
        roomText = Color.parseColor("#CBD5E1"),
        symbolStroke = Color.parseColor("#F8FAFC"),
        symbolFill = Color.parseColor("#0F172A"),
        labelText = Color.parseColor("#FBBF24"),
        dimensionText = Color.parseColor("#94A3B8")
    )
}

/**
 * Shared pure-vector electrical schematic renderer used by BOTH the interactive Compose Canvas
 * and Android's native PdfDocument exporter so screen and exported PDF match 1:1.
 */
object SymbolRenderer {

    fun drawBlueprintScene(
        canvas: Canvas,
        blueprint: Blueprint,
        rooms: List<BlueprintRoom>,
        wires: List<BlueprintWire>,
        components: List<BlueprintComponent>,
        originX: Float,
        originY: Float,
        pxPerMeter: Float,
        sheetStyle: SheetStyle,
        showGrid: Boolean = true,
        selectedComponentId: String? = null,
        selectedRoomId: String? = null,
        selectedWireId: String? = null,
        wireSourceId: String? = null,
        previewRoomRect: RectF? = null
    ) {
        val pal = paletteForSheet(sheetStyle)
        val sheetW = blueprint.widthMeters.toFloat() * pxPerMeter
        val sheetH = blueprint.heightMeters.toFloat() * pxPerMeter

        // Sheet background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.background
            style = Paint.Style.FILL
        }
        canvas.drawRect(originX, originY, originX + sheetW, originY + sheetH, bgPaint)

        // Meter grid (0.5m minor, 1.0m major)
        if (showGrid) {
            val minorPaint = Paint().apply {
                color = pal.gridMinor
                strokeWidth = 1f.coerceAtLeast(pxPerMeter * 0.012f)
            }
            val majorPaint = Paint().apply {
                color = pal.gridMajor
                strokeWidth = 1.4f.coerceAtLeast(pxPerMeter * 0.02f)
            }
            var m = 0.0
            while (m <= blueprint.widthMeters + 0.001) {
                val x = originX + m.toFloat() * pxPerMeter
                val isMajor = kotlin.math.abs(m - kotlin.math.round(m)) < 0.01
                canvas.drawLine(x, originY, x, originY + sheetH, if (isMajor) majorPaint else minorPaint)
                m += 0.5
            }
            m = 0.0
            while (m <= blueprint.heightMeters + 0.001) {
                val y = originY + m.toFloat() * pxPerMeter
                val isMajor = kotlin.math.abs(m - kotlin.math.round(m)) < 0.01
                canvas.drawLine(originX, y, originX + sheetW, y, if (isMajor) majorPaint else minorPaint)
                m += 0.5
            }

            // Outer border & meter ticks
            val dimText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pal.dimensionText
                textSize = (pxPerMeter * 0.22f).coerceIn(8f, 18f)
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
            }
            for (xm in 0..blueprint.widthMeters.toInt() step 2) {
                val x = originX + xm * pxPerMeter
                canvas.drawText("${xm}m", x, originY - dimText.textSize * 0.35f, dimText)
            }
            dimText.textAlign = Paint.Align.RIGHT
            for (ym in 0..blueprint.heightMeters.toInt() step 2) {
                val y = originY + ym * pxPerMeter + dimText.textSize * 0.35f
                canvas.drawText("${ym}m", originX - dimText.textSize * 0.35f, y, dimText)
            }
        }

        // Architectural Rooms / Walls
        val roomFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.roomFill
            style = Paint.Style.FILL
            alpha = if (sheetStyle == SheetStyle.WHITE_CAD) 160 else 110
        }
        val roomStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.roomStroke
            style = Paint.Style.STROKE
            strokeWidth = (pxPerMeter * 0.08f).coerceIn(2f, 8f)
        }
        val roomTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.roomText
            textSize = (pxPerMeter * 0.30f).coerceIn(10f, 22f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val roomDimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.dimensionText
            textSize = (pxPerMeter * 0.20f).coerceIn(8f, 15f)
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }

        rooms.forEach { room ->
            val left = originX + room.xMeters.toFloat() * pxPerMeter
            val top = originY + room.yMeters.toFloat() * pxPerMeter
            val right = left + room.widthMeters.toFloat() * pxPerMeter
            val bottom = top + room.heightMeters.toFloat() * pxPerMeter
            canvas.drawRect(left, top, right, bottom, roomFillPaint)
            if (room.id == selectedRoomId) {
                val sel = Paint(roomStrokePaint).apply {
                    color = Color.parseColor("#F59E0B")
                    strokeWidth = roomStrokePaint.strokeWidth * 1.4f
                }
                canvas.drawRect(left, top, right, bottom, sel)
            } else {
                canvas.drawRect(left, top, right, bottom, roomStrokePaint)
            }
            val cx = (left + right) / 2f
            val cy = (top + bottom) / 2f
            canvas.drawText(room.name.uppercase(Locale.getDefault()), cx, cy, roomTextPaint)
            val dims = String.format(Locale.US, "%.1f × %.1f m", room.widthMeters, room.heightMeters)
            canvas.drawText(dims, cx, cy + roomDimPaint.textSize * 1.3f, roomDimPaint)
        }

        // Live preview room while dragging
        previewRoomRect?.let { rect ->
            val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38BDF8")
                alpha = 45
                style = Paint.Style.FILL
            }
            val pStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0284C7")
                style = Paint.Style.STROKE
                strokeWidth = 3f
                pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
            }
            val r = RectF(
                originX + rect.left * pxPerMeter,
                originY + rect.top * pxPerMeter,
                originX + rect.right * pxPerMeter,
                originY + rect.bottom * pxPerMeter
            )
            canvas.drawRect(r, pFill)
            canvas.drawRect(r, pStroke)
        }

        // Electrical Wires / Conduits
        val compMap = components.associateBy { it.id }
        wires.forEach { wire ->
            val from = compMap[wire.fromComponentId] ?: return@forEach
            val to = compMap[wire.toComponentId] ?: return@forEach
            val x1 = originX + from.xMeters.toFloat() * pxPerMeter
            val y1 = originY + from.yMeters.toFloat() * pxPerMeter
            val x2 = originX + to.xMeters.toFloat() * pxPerMeter
            val y2 = originY + to.yMeters.toFloat() * pxPerMeter

            val cType = CircuitType.entries.firstOrNull { it.name == wire.circuitType } ?: CircuitType.OUTLETS
            val isSelected = wire.id == selectedWireId
            val wirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSelected) Color.parseColor("#F59E0B") else cType.colorHex
                style = Paint.Style.STROKE
                strokeWidth = (if (isSelected) 0.085f else 0.055f) * pxPerMeter
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                if (cType == CircuitType.GROUND) {
                    pathEffect = DashPathEffect(floatArrayOf(pxPerMeter * 0.2f, pxPerMeter * 0.1f), 0f)
                } else if (cType == CircuitType.DATA) {
                    pathEffect = DashPathEffect(floatArrayOf(pxPerMeter * 0.12f, pxPerMeter * 0.09f), 0f)
                }
            }
            val path = Path().apply {
                moveTo(x1, y1)
                if (wire.orthogonal) {
                    val midX = (x1 + x2) / 2f
                    lineTo(midX, y1)
                    lineTo(midX, y2)
                    lineTo(x2, y2)
                } else {
                    lineTo(x2, y2)
                }
            }
            canvas.drawPath(path, wirePaint)

            // Circuit tag at midpoint
            val tx = (x1 + x2) / 2f
            val ty = if (wire.orthogonal) (y1 + y2) / 2f else (y1 + y2) / 2f - pxPerMeter * 0.10f
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cType.colorHex
                textSize = (pxPerMeter * 0.17f).coerceIn(7f, 13f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(wire.circuitName, tx, ty - 2f, tagPaint)
        }

        // Electrical Components
        val symbolRadius = (pxPerMeter * 0.34f).coerceIn(10f, 34f)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.labelText
            textSize = (pxPerMeter * 0.21f).coerceIn(8f, 15f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.dimensionText
            textSize = (pxPerMeter * 0.15f).coerceIn(6f, 11f)
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }

        components.forEach { comp ->
            val cx = originX + comp.xMeters.toFloat() * pxPerMeter
            val cy = originY + comp.yMeters.toFloat() * pxPerMeter
            val isSelected = comp.id == selectedComponentId || comp.id == wireSourceId

            if (isSelected) {
                val hlColor = if (comp.id == wireSourceId) Color.parseColor("#2563EB") else Color.parseColor("#F59E0B")
                val hlFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = hlColor
                    alpha = 45
                    style = Paint.Style.FILL
                }
                val hlStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = hlColor
                    style = Paint.Style.STROKE
                    strokeWidth = 2.6f
                    pathEffect = DashPathEffect(floatArrayOf(8f, 5f), 0f)
                }
                canvas.drawCircle(cx, cy, symbolRadius * 1.45f, hlFill)
                canvas.drawCircle(cx, cy, symbolRadius * 1.45f, hlStroke)
            }

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(comp.rotationDeg.toFloat())
            val def = ElectricalCatalog.get(comp.typeKey)
            drawComponentSymbol(
                canvas = canvas,
                typeKey = comp.typeKey,
                radius = symbolRadius,
                strokeColor = pal.symbolStroke,
                fillColor = pal.symbolFill,
                accentColor = def.defaultCircuitType.colorHex
            )
            canvas.restore()

            val displayLabel = comp.label.ifBlank { def.prefixTag }
            canvas.drawText(displayLabel, cx, cy + symbolRadius + labelPaint.textSize * 1.05f, labelPaint)
            if (comp.powerWatts > 0) {
                val wText = "${comp.powerWatts.toInt()}W"
                canvas.drawText(wText, cx, cy + symbolRadius + labelPaint.textSize * 1.05f + subPaint.textSize * 1.15f, subPaint)
            }
        }

        // Crisp sheet border frame
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.border
            style = Paint.Style.STROKE
            strokeWidth = (pxPerMeter * 0.06f).coerceIn(2f, 5f)
        }
        canvas.drawRect(originX, originY, originX + sheetW, originY + sheetH, borderPaint)
    }

    /**
     * Draws an IEC 60617 / architectural electrical symbol centered at (0,0) inside [-radius, +radius].
     */
    fun drawComponentSymbol(
        canvas: Canvas,
        typeKey: String,
        radius: Float,
        strokeColor: Int,
        fillColor: Int,
        accentColor: Int
    ) {
        val sw = (radius * 0.13f).coerceIn(1.4f, 4.2f)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeWidth = sw
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val accentStroke = Paint(stroke).apply { color = accentColor }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        val accentFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            textSize = radius * 0.62f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val accentTxt = Paint(txt).apply { color = accentColor }

        when (typeKey) {
            // === ILUMINACIÓN ===
            "LIGHT_LED_CEILING" -> {
                canvas.drawCircle(0f, 0f, radius * 0.72f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.72f, accentStroke)
                val d = radius * 0.51f
                canvas.drawLine(-d, -d, d, d, accentStroke)
                canvas.drawLine(-d, d, d, -d, accentStroke)
                for (angle in 0 until 360 step 45) {
                    val rad = Math.toRadians(angle.toDouble())
                    canvas.drawLine(
                        (cos(rad) * radius * 0.78f).toFloat(),
                        (sin(rad) * radius * 0.78f).toFloat(),
                        (cos(rad) * radius * 1.0f).toFloat(),
                        (sin(rad) * radius * 1.0f).toFloat(),
                        accentStroke
                    )
                }
            }
            "LIGHT_BULB" -> {
                canvas.drawCircle(0f, 0f, radius * 0.72f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.72f, stroke)
                val d = radius * 0.50f
                canvas.drawLine(-d, -d, d, d, stroke)
                canvas.drawLine(-d, d, d, -d, stroke)
            }
            "LIGHT_WALL_SCONCE" -> {
                canvas.drawLine(-radius * 0.85f, -radius * 0.55f, radius * 0.85f, -radius * 0.55f, stroke)
                canvas.drawLine(0f, -radius * 0.55f, 0f, -radius * 0.1f, stroke)
                canvas.drawCircle(0f, radius * 0.35f, radius * 0.48f, fill)
                canvas.drawCircle(0f, radius * 0.35f, radius * 0.48f, accentStroke)
                val d = radius * 0.33f
                canvas.drawLine(-d, radius * 0.35f - d, d, radius * 0.35f + d, accentStroke)
                canvas.drawLine(-d, radius * 0.35f + d, d, radius * 0.35f - d, accentStroke)
            }
            "LIGHT_FLUORESCENT" -> {
                val rect = RectF(-radius * 0.98f, -radius * 0.34f, radius * 0.98f, radius * 0.34f)
                canvas.drawRect(rect, fill)
                canvas.drawRect(rect, accentStroke)
                canvas.drawLine(-radius * 0.98f, 0f, radius * 0.98f, 0f, stroke)
            }
            "LIGHT_SPOT" -> {
                canvas.drawCircle(0f, 0f, radius * 0.56f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.56f, accentStroke)
                canvas.drawCircle(0f, 0f, radius * 0.22f, accentFill)
            }
            "LIGHT_EXTERIOR_FLOOD" -> {
                val p = Path().apply {
                    moveTo(-radius * 0.5f, radius * 0.6f)
                    lineTo(radius * 0.5f, radius * 0.6f)
                    lineTo(radius * 0.85f, -radius * 0.4f)
                    lineTo(-radius * 0.85f, -radius * 0.4f)
                    close()
                }
                canvas.drawPath(p, fill)
                canvas.drawPath(p, accentStroke)
                canvas.drawLine(-radius * 0.4f, -radius * 0.65f, -radius * 0.5f, -radius * 0.92f, accentStroke)
                canvas.drawLine(0f, -radius * 0.65f, 0f, -radius * 0.95f, accentStroke)
                canvas.drawLine(radius * 0.4f, -radius * 0.65f, radius * 0.5f, -radius * 0.92f, accentStroke)
            }
            "LIGHT_EMERGENCY" -> {
                val rect = RectF(-radius * 0.88f, -radius * 0.48f, radius * 0.88f, radius * 0.48f)
                canvas.drawRect(rect, fill)
                canvas.drawRect(rect, accentStroke)
                canvas.drawText("EM", 0f, txt.textSize * 0.34f, accentTxt)
            }
            "LIGHT_CEILING_FAN" -> {
                canvas.drawCircle(0f, 0f, radius * 0.32f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.32f, accentStroke)
                for (a in listOf(0, 120, 240)) {
                    canvas.save()
                    canvas.rotate(a.toFloat())
                    val blade = RectF(radius * 0.26f, -radius * 0.16f, radius * 0.96f, radius * 0.16f)
                    canvas.drawOval(blade, fill)
                    canvas.drawOval(blade, stroke)
                    canvas.restore()
                }
            }

            // === INTERRUPTORES ===
            "SWITCH_SINGLE", "SWITCH_DOUBLE", "SWITCH_TRIPLE", "SWITCH_3WAY", "SWITCH_4WAY", "SWITCH_DIMMER" -> {
                canvas.drawCircle(0f, radius * 0.22f, radius * 0.46f, fill)
                canvas.drawCircle(0f, radius * 0.22f, radius * 0.46f, stroke)
                val tag = when (typeKey) {
                    "SWITCH_SINGLE" -> "S"
                    "SWITCH_DOUBLE" -> "S2"
                    "SWITCH_TRIPLE" -> "S3"
                    "SWITCH_3WAY" -> "3V"
                    "SWITCH_4WAY" -> "4V"
                    else -> "D"
                }
                canvas.drawLine(radius * 0.30f, -radius * 0.12f, radius * 0.82f, -radius * 0.82f, accentStroke)
                canvas.drawLine(radius * 0.82f, -radius * 0.82f, radius * 0.56f, -radius * 0.86f, accentStroke)
                val st = Paint(txt).apply { textSize = radius * 0.46f }
                canvas.drawText(tag, 0f, radius * 0.22f + st.textSize * 0.36f, st)
            }
            "SWITCH_MOTION" -> {
                val rect = RectF(-radius * 0.7f, -radius * 0.55f, radius * 0.7f, radius * 0.55f)
                canvas.drawRoundRect(rect, radius * 0.2f, radius * 0.2f, fill)
                canvas.drawRoundRect(rect, radius * 0.2f, radius * 0.2f, accentStroke)
                canvas.drawText("PIR", 0f, radius * 0.18f, Paint(accentTxt).apply { textSize = radius * 0.44f })
            }
            "SWITCH_BELL_PUSH" -> {
                canvas.drawCircle(0f, 0f, radius * 0.65f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.65f, stroke)
                canvas.drawCircle(0f, 0f, radius * 0.26f, accentFill)
            }
            "SWITCH_TIMER" -> {
                canvas.drawCircle(0f, 0f, radius * 0.72f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.72f, accentStroke)
                canvas.drawLine(0f, 0f, 0f, -radius * 0.45f, stroke)
                canvas.drawLine(0f, 0f, radius * 0.38f, radius * 0.15f, stroke)
            }

            // === TOMACORRIENTES ===
            "OUTLET_DUPLEX", "OUTLET_SINGLE", "OUTLET_GFCI", "OUTLET_220V", "OUTLET_WEATHERPROOF", "OUTLET_USB", "OUTLET_FLOOR" -> {
                if (typeKey == "OUTLET_FLOOR") {
                    val r = RectF(-radius * 0.8f, -radius * 0.8f, radius * 0.8f, radius * 0.8f)
                    canvas.drawRect(r, fill)
                    canvas.drawRect(r, stroke)
                }
                canvas.drawCircle(0f, 0f, radius * 0.66f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.66f, accentStroke)
                // Classic dual/single prongs lines
                canvas.drawLine(-radius * 0.24f, -radius * 0.62f, -radius * 0.24f, radius * 0.62f, stroke)
                if (typeKey != "OUTLET_SINGLE") {
                    canvas.drawLine(radius * 0.24f, -radius * 0.62f, radius * 0.24f, radius * 0.62f, stroke)
                }
                when (typeKey) {
                    "OUTLET_GFCI" -> canvas.drawText("GF", 0f, -radius * 0.76f, Paint(accentTxt).apply { textSize = radius * 0.38f })
                    "OUTLET_220V" -> canvas.drawText("220", 0f, -radius * 0.76f, Paint(accentTxt).apply { textSize = radius * 0.36f })
                    "OUTLET_WEATHERPROOF" -> canvas.drawText("IP65", 0f, -radius * 0.76f, Paint(accentTxt).apply { textSize = radius * 0.34f })
                    "OUTLET_USB" -> canvas.drawText("USB", 0f, -radius * 0.76f, Paint(accentTxt).apply { textSize = radius * 0.34f })
                }
            }

            // === TABLEROS Y PROTECCIÓN ===
            "PANEL_MAIN" -> {
                val rect = RectF(-radius * 0.95f, -radius * 0.62f, radius * 0.95f, radius * 0.62f)
                canvas.drawRect(rect, fill)
                canvas.drawRect(rect, accentStroke)
                val tri = Path().apply {
                    moveTo(-radius * 0.95f, radius * 0.62f)
                    lineTo(radius * 0.95f, -radius * 0.62f)
                    lineTo(radius * 0.95f, radius * 0.62f)
                    close()
                }
                canvas.drawPath(tri, accentFill)
            }
            "PANEL_SUB" -> {
                val rect = RectF(-radius * 0.88f, -radius * 0.56f, radius * 0.88f, radius * 0.56f)
                canvas.drawRect(rect, fill)
                canvas.drawRect(rect, accentStroke)
                canvas.drawLine(-radius * 0.88f, radius * 0.56f, radius * 0.88f, -radius * 0.56f, accentStroke)
            }
            "METER_KWH" -> {
                canvas.drawCircle(0f, 0f, radius * 0.78f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.78f, accentStroke)
                canvas.drawText("kWh", 0f, radius * 0.16f, Paint(accentTxt).apply { textSize = radius * 0.44f })
            }
            "BREAKER_TM" -> {
                val rect = RectF(-radius * 0.78f, -radius * 0.56f, radius * 0.78f, radius * 0.56f)
                canvas.drawRect(rect, fill)
                canvas.drawRect(rect, stroke)
                canvas.drawText("IT", 0f, radius * 0.22f, accentTxt)
            }
            "BREAKER_RCD" -> {
                val rect = RectF(-radius * 0.78f, -radius * 0.56f, radius * 0.78f, radius * 0.56f)
                canvas.drawRect(rect, fill)
                canvas.drawRect(rect, accentStroke)
                canvas.drawText("ID", 0f, radius * 0.22f, accentTxt)
            }
            "SURGE_DPS" -> {
                val rect = RectF(-radius * 0.72f, -radius * 0.62f, radius * 0.72f, radius * 0.62f)
                canvas.drawRect(rect, fill)
                canvas.drawRect(rect, accentStroke)
                val bolt = Path().apply {
                    moveTo(radius * 0.15f, -radius * 0.42f)
                    lineTo(-radius * 0.20f, 0f)
                    lineTo(radius * 0.08f, 0f)
                    lineTo(-radius * 0.15f, radius * 0.42f)
                }
                canvas.drawPath(bolt, accentStroke)
            }
            "EARTH_GROUND" -> {
                canvas.drawLine(0f, -radius * 0.85f, 0f, radius * 0.05f, accentStroke)
                canvas.drawLine(-radius * 0.78f, radius * 0.05f, radius * 0.78f, radius * 0.05f, accentStroke)
                canvas.drawLine(-radius * 0.52f, radius * 0.36f, radius * 0.52f, radius * 0.36f, accentStroke)
                canvas.drawLine(-radius * 0.26f, radius * 0.67f, radius * 0.26f, radius * 0.67f, accentStroke)
            }
            "FUSE_CUTOUT" -> {
                val rect = RectF(-radius * 0.82f, -radius * 0.34f, radius * 0.82f, radius * 0.34f)
                canvas.drawRect(rect, fill)
                canvas.drawRect(rect, stroke)
                canvas.drawLine(-radius * 0.95f, 0f, radius * 0.95f, 0f, accentStroke)
            }

            // === EQUIPOS Y CARGAS ===
            "APP_AC", "APP_FRIDGE", "APP_STOVE", "APP_MICROWAVE", "APP_HEATER", "APP_PUMP", "APP_WASHER", "APP_GATE" -> {
                val rect = RectF(-radius * 0.85f, -radius * 0.68f, radius * 0.85f, radius * 0.68f)
                canvas.drawRoundRect(rect, radius * 0.14f, radius * 0.14f, fill)
                canvas.drawRoundRect(rect, radius * 0.14f, radius * 0.14f, accentStroke)
                val badge = when (typeKey) {
                    "APP_AC" -> "AC"
                    "APP_FRIDGE" -> "REF"
                    "APP_STOVE" -> "EST"
                    "APP_MICROWAVE" -> "MW"
                    "APP_HEATER" -> "CAL"
                    "APP_PUMP" -> "M"
                    "APP_WASHER" -> "LAV"
                    else -> "PG"
                }
                canvas.drawText(badge, 0f, radius * 0.20f, Paint(accentTxt).apply { textSize = radius * 0.46f })
            }

            // === DATOS Y SEGURIDAD ===
            "DATA_RJ45", "DATA_TV", "DATA_INTERCOM", "DATA_CCTV", "DATA_BELL", "DATA_SMOKE", "DATA_ROUTER" -> {
                val p = Path().apply {
                    moveTo(0f, -radius * 0.78f)
                    lineTo(radius * 0.82f, 0f)
                    lineTo(0f, radius * 0.78f)
                    lineTo(-radius * 0.82f, 0f)
                    close()
                }
                canvas.drawPath(p, fill)
                canvas.drawPath(p, accentStroke)
                val badge = when (typeKey) {
                    "DATA_RJ45" -> "RJ"
                    "DATA_TV" -> "TV"
                    "DATA_INTERCOM" -> "IT"
                    "DATA_CCTV" -> "CAM"
                    "DATA_BELL" -> "TB"
                    "DATA_SMOKE" -> "DH"
                    else -> "RT"
                }
                canvas.drawText(badge, 0f, radius * 0.16f, Paint(accentTxt).apply { textSize = radius * 0.36f })
            }

            // === CANALIZACIÓN ===
            "JUNCTION_BOX" -> {
                val r = radius * 0.65f
                val path = Path()
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0 + 22.5)
                    val px = (cos(ang) * r).toFloat()
                    val py = (sin(ang) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, fill)
                canvas.drawPath(path, stroke)
            }
            "SERVICE_DROP" -> {
                val p = Path().apply {
                    moveTo(0f, -radius * 0.85f)
                    lineTo(radius * 0.78f, radius * 0.65f)
                    lineTo(-radius * 0.78f, radius * 0.65f)
                    close()
                }
                canvas.drawPath(p, accentFill)
                canvas.drawPath(p, stroke)
            }
            else -> { // CONDUIT_RISER
                canvas.drawCircle(0f, 0f, radius * 0.65f, fill)
                canvas.drawCircle(0f, 0f, radius * 0.65f, accentStroke)
                canvas.drawLine(0f, radius * 0.38f, 0f, -radius * 0.38f, stroke)
                canvas.drawLine(-radius * 0.25f, -radius * 0.12f, 0f, -radius * 0.38f, stroke)
                canvas.drawLine(radius * 0.25f, -radius * 0.12f, 0f, -radius * 0.38f, stroke)
            }
        }
    }
}
