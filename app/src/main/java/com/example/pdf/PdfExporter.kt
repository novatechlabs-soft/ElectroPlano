package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.drawing.SymbolRenderer
import com.example.model.Blueprint
import com.example.model.BlueprintComponent
import com.example.model.BlueprintRoom
import com.example.model.BlueprintWire
import com.example.model.CircuitType
import com.example.model.ElectricalCalculations
import com.example.model.ElectricalCatalog
import com.example.model.ProjectLoadReport
import com.example.model.SheetStyle
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * Generates a real, multi-page A3 Landscape vector PDF blueprint with:
 *  - Page 1: Full-scale electrical floorplan drawing, architectural border, used-symbol legend, and official title block (cajetín).
 *  - Page 2: Real calculated Circuit Load Schedule (Cuadro de Cargas) and Bill of Materials (Lista de Materiales).
 */
object PdfExporter {
    // A3 Landscape at 72 dpi = 1191 x 842 pts
    private const val PAGE_W = 1191
    private const val PAGE_H = 842

    fun generateBlueprintPdf(
        context: Context,
        blueprint: Blueprint,
        rooms: List<BlueprintRoom>,
        wires: List<BlueprintWire>,
        components: List<BlueprintComponent>
    ): File {
        val report = ElectricalCalculations.buildReport(blueprint, components, wires)
        val document = PdfDocument()

        try {
            // === PAGE 1: DRAWING + LEGEND + TITLE BLOCK ===
            val page1Info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
            val page1 = document.startPage(page1Info)
            drawPage1Blueprint(page1.canvas, blueprint, rooms, wires, components, report)
            document.finishPage(page1)

            // === PAGE 2: LOAD SCHEDULE + BILL OF MATERIALS ===
            val page2Info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 2).create()
            val page2 = document.startPage(page2Info)
            drawPage2Schedules(page2.canvas, blueprint, report, components.size, wires.size)
            document.finishPage(page2)

            val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
            val safeName = blueprint.title
                .replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_-]+"), "_")
                .trim('_')
                .ifBlank { "plano_electrico" }
                .take(40)
            val file = File(pdfDir, "ElectroPlano_${safeName}.pdf")
            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
            return file
        } finally {
            document.close()
        }
    }

    private fun drawPage1Blueprint(
        canvas: android.graphics.Canvas,
        blueprint: Blueprint,
        rooms: List<BlueprintRoom>,
        wires: List<BlueprintWire>,
        components: List<BlueprintComponent>,
        report: ProjectLoadReport
    ) {
        canvas.drawColor(Color.WHITE)

        val borderOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F38")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val borderInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F38")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRect(24f, 24f, PAGE_W - 24f, PAGE_H - 24f, borderOuter)
        canvas.drawRect(30f, 30f, PAGE_W - 30f, PAGE_H - 30f, borderInner)

        // Left drawing zone, right legend strip, bottom title block
        val rightColX = PAGE_W - 260f
        val titleBlockTop = PAGE_H - 134f

        val drawLeft = 56f
        val drawTop = 64f
        val drawW = rightColX - drawLeft - 24f
        val drawH = titleBlockTop - drawTop - 22f

        // Header label above drawing
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F38")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("PLANTA ELÉCTRICA — ${blueprint.title.uppercase(Locale.getDefault())}", drawLeft, 48f, headerPaint)
        val metaSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "DIM: ${fmt(blueprint.widthMeters)}×${fmt(blueprint.heightMeters)}m  |  ESC: ${blueprint.scaleLabel}  |  ${blueprint.voltageV}V ${blueprint.phaseConfig}",
            rightColX - 24f,
            48f,
            metaSmall
        )

        // Fit blueprint cleanly inside drawing zone
        val pxPerMeter = min(
            drawW / blueprint.widthMeters.toFloat().coerceAtLeast(1f),
            drawH / blueprint.heightMeters.toFloat().coerceAtLeast(1f)
        )
        val realW = blueprint.widthMeters.toFloat() * pxPerMeter
        val realH = blueprint.heightMeters.toFloat() * pxPerMeter
        val originX = drawLeft + (drawW - realW) / 2f
        val originY = drawTop + (drawH - realH) / 2f

        SymbolRenderer.drawBlueprintScene(
            canvas = canvas,
            blueprint = blueprint,
            rooms = rooms,
            wires = wires,
            components = components,
            originX = originX,
            originY = originY,
            pxPerMeter = pxPerMeter,
            sheetStyle = SheetStyle.WHITE_CAD,
            showGrid = true
        )

        // Right column: Legend of symbols used
        canvas.drawLine(rightColX, 30f, rightColX, titleBlockTop, borderInner)
        val legendHeaderBg = Paint().apply {
            color = Color.parseColor("#0F1F38")
            style = Paint.Style.FILL
        }
        canvas.drawRect(rightColX, 30f, PAGE_W - 30f, 54f, legendHeaderBg)
        val lhText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("LEYENDA DE SIMBOLOGÍA", (rightColX + PAGE_W - 30f) / 2f, 46f, lhText)

        val usedTypes = components.map { it.typeKey }.distinct().sortedBy { ElectricalCatalog.get(it).code }
        val symNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.2f
            typeface = Typeface.SANS_SERIF
        }
        val symCountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }

        var ly = 72f
        val maxItems = 20
        usedTypes.take(maxItems).forEach { typeKey ->
            val def = ElectricalCatalog.get(typeKey)
            val qty = components.count { it.typeKey == typeKey }
            canvas.save()
            canvas.translate(rightColX + 18f, ly)
            SymbolRenderer.drawComponentSymbol(
                canvas = canvas,
                typeKey = typeKey,
                radius = 9f,
                strokeColor = Color.parseColor("#0F172A"),
                fillColor = Color.WHITE,
                accentColor = def.defaultCircuitType.colorHex
            )
            canvas.restore()
            canvas.drawText("${def.code} ${def.shortName}", rightColX + 34f, ly + 3f, symNamePaint)
            canvas.drawText("x$qty", PAGE_W - 40f, ly + 3f, symCountPaint)
            ly += 24f
        }
        if (usedTypes.isEmpty()) {
            canvas.drawText("Sin símbolos colocados", rightColX + 14f, ly + 6f, symNamePaint)
        } else if (usedTypes.size > maxItems) {
            canvas.drawText("+${usedTypes.size - maxItems} más en hoja 2", rightColX + 14f, ly + 6f, symNamePaint)
        }

        // Circuit color key at bottom of right column
        var cy = titleBlockTop - 102f
        canvas.drawLine(rightColX, cy - 12f, PAGE_W - 30f, cy - 12f, borderInner)
        canvas.drawText("CÓDIGO DE CIRCUITOS", rightColX + 12f, cy, Paint(symNamePaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        cy += 14f
        CircuitType.entries.forEach { ct ->
            val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ct.colorHex
                strokeWidth = 3f
            }
            canvas.drawLine(rightColX + 12f, cy - 3f, rightColX + 36f, cy - 3f, lineP)
            canvas.drawText(ct.displayName, rightColX + 44f, cy, symNamePaint)
            cy += 13f
        }

        // Bottom Title Block (Cajetín oficial)
        drawTitleBlock(canvas, blueprint, report, titleBlockTop, pageLabel = "HOJA 1 / 2")
    }

    private fun drawPage2Schedules(
        canvas: android.graphics.Canvas,
        blueprint: Blueprint,
        report: ProjectLoadReport,
        componentCount: Int,
        wireCount: Int
    ) {
        canvas.drawColor(Color.WHITE)

        val borderOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F38")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val borderInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F38")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRect(24f, 24f, PAGE_W - 24f, PAGE_H - 24f, borderOuter)
        canvas.drawRect(30f, 30f, PAGE_W - 30f, PAGE_H - 30f, borderInner)

        val titleBlockTop = PAGE_H - 134f
        val left = 48f
        val right = PAGE_W - 48f

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F38")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val thBg = Paint().apply { color = Color.parseColor("#0F1F38") }
        val altBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val thText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tdText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.6f
            typeface = Typeface.MONOSPACE
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        // KPI Summary Bar
        val kpiBg = Paint().apply { color = Color.parseColor("#EFF6FF") }
        canvas.drawRect(left, 44f, right, 90f, kpiBg)
        canvas.drawRect(left, 44f, right, 90f, borderInner)
        val kpis = listOf(
            "CARGA INSTALADA" to "${String.format(Locale.US, "%.2f", report.totalKilowatts)} kW (${report.totalWatts.toInt()} W)",
            "CORRIENTE NOMINAL" to "${String.format(Locale.US, "%.2f", report.nominalAmps)} A",
            "CORRIENTE DISEÑO (125%)" to "${String.format(Locale.US, "%.2f", report.designAmps)} A",
            "PROTECCIÓN PRINCIPAL" to "${report.recommendedMainBreakerA} A | ${report.recommendedMainGauge}",
            "ELEMENTOS / CABLEADO" to "$componentCount elem. | $wireCount tramos (${String.format(Locale.US, "%.1f", report.totalWireLengthMeters)} m)"
        )
        val kpiW = (right - left) / kpis.size
        kpis.forEachIndexed { idx, (k, v) ->
            val kx = left + idx * kpiW + 10f
            canvas.drawText(k, kx, 61f, Paint(tdText).apply {
                color = Color.parseColor("#1565C0")
                textSize = 7.4f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            })
            canvas.drawText(v, kx, 79f, Paint(tdText).apply {
                textSize = 9.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            if (idx > 0) canvas.drawLine(left + idx * kpiW, 44f, left + idx * kpiW, 90f, linePaint)
        }

        // Table 1: CUADRO DE CARGAS POR CIRCUITO
        var y = 114f
        canvas.drawText("1. CUADRO DE CARGAS POR CIRCUITO", left, y, sectionPaint)
        y += 10f
        val col1 = floatArrayOf(left, left + 165f, left + 260f, left + 380f, left + 505f, left + 635f, left + 775f, right)
        val h1 = listOf("CIRCUITO", "PUNTOS", "POTENCIA (W)", "I. NOMINAL (A)", "I. DISEÑO 125% (A)", "BREAKER REC.", "CONDUCTOR COBRE REC.")
        canvas.drawRect(left, y, right, y + 22f, thBg)
        h1.forEachIndexed { i, title -> canvas.drawText(title, col1[i] + 8f, y + 14.5f, thText) }
        y += 22f

        report.circuits.take(12).forEachIndexed { idx, c ->
            if (idx % 2 == 1) canvas.drawRect(left, y, right, y + 20f, altBg)
            canvas.drawText(c.circuitName, col1[0] + 8f, y + 13.5f, tdText)
            canvas.drawText("${c.itemCount}", col1[1] + 8f, y + 13.5f, tdText)
            canvas.drawText(String.format(Locale.US, "%.0f W", c.totalWatts), col1[2] + 8f, y + 13.5f, tdText)
            canvas.drawText(String.format(Locale.US, "%.2f A", c.nominalAmps), col1[3] + 8f, y + 13.5f, tdText)
            canvas.drawText(String.format(Locale.US, "%.2f A", c.designAmps), col1[4] + 8f, y + 13.5f, tdText)
            canvas.drawText("${c.recommendedBreakerA} A", col1[5] + 8f, y + 13.5f, tdText)
            canvas.drawText(c.recommendedWireGauge, col1[6] + 8f, y + 13.5f, tdText)
            y += 20f
            canvas.drawLine(left, y, right, y, linePaint)
        }
        if (report.circuits.isEmpty()) {
            canvas.drawText("No hay circuitos registrados todavía.", left + 8f, y + 16f, tdText)
            y += 24f
        }

        // Table 2: LISTA DE MATERIALES (BOM)
        y += 28f
        canvas.drawText("2. LISTA DE MATERIALES Y EQUIPOS (BOM)", left, y, sectionPaint)
        y += 10f
        val col2 = floatArrayOf(left, left + 95f, left + 405f, left + 565f, left + 650f, left + 775f, left + 905f, right)
        val h2 = listOf("CÓDIGO", "DESCRIPCIÓN DEL COMPONENTE", "CATEGORÍA", "CANT.", "POT. UNIT.", "POT. TOTAL", "CALIBRE BASE")
        canvas.drawRect(left, y, right, y + 22f, thBg)
        h2.forEachIndexed { i, title -> canvas.drawText(title, col2[i] + 8f, y + 14.5f, thText) }
        y += 22f

        val maxBomRows = ((titleBlockTop - y - 24f) / 19f).toInt().coerceAtLeast(1)
        report.bom.take(maxBomRows).forEachIndexed { idx, item ->
            if (idx % 2 == 1) canvas.drawRect(left, y, right, y + 19f, altBg)
            canvas.drawText(item.code, col2[0] + 8f, y + 13f, tdText)
            canvas.drawText(item.name.take(40), col2[1] + 8f, y + 13f, tdText)
            canvas.drawText(item.categoryName.take(20), col2[2] + 8f, y + 13f, tdText)
            canvas.drawText("${item.quantity}", col2[3] + 8f, y + 13f, tdText)
            canvas.drawText(String.format(Locale.US, "%.0f W", item.unitWatts), col2[4] + 8f, y + 13f, tdText)
            canvas.drawText(String.format(Locale.US, "%.0f W", item.totalWatts), col2[5] + 8f, y + 13f, tdText)
            canvas.drawText(item.wireGauge.take(22), col2[6] + 8f, y + 13f, tdText)
            y += 19f
            canvas.drawLine(left, y, right, y, linePaint)
        }
        if (report.bom.isEmpty()) {
            canvas.drawText("No hay materiales registrados todavía.", left + 8f, y + 16f, tdText)
        }

        if (blueprint.notes.isNotBlank()) {
            val noteY = (titleBlockTop - 22f).coerceAtLeast(y + 20f)
            canvas.drawText("NOTAS TÉCNICAS: ${blueprint.notes.take(160)}", left, noteY, Paint(tdText).apply {
                textSize = 8.4f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            })
        }

        drawTitleBlock(canvas, blueprint, report, titleBlockTop, pageLabel = "HOJA 2 / 2")
    }

    private fun drawTitleBlock(
        canvas: android.graphics.Canvas,
        blueprint: Blueprint,
        report: ProjectLoadReport,
        top: Float,
        pageLabel: String
    ) {
        val left = 30f
        val right = PAGE_W - 30f
        val bottom = PAGE_H - 30f

        val bg = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F38")
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 7.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val value = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1F38")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val monoVal = Paint(value).apply {
            typeface = Typeface.MONOSPACE
            textSize = 9.8f
        }

        canvas.drawRect(left, top, right, bottom, bg)
        canvas.drawRect(left, top, right, bottom, stroke)

        val midY = top + (bottom - top) / 2f
        val c1 = left + 260f
        val c2 = left + 540f
        val c3 = left + 790f
        val c4 = right - 140f

        canvas.drawLine(left, midY, right, midY, stroke)
        listOf(c1, c2, c3, c4).forEach { cx -> canvas.drawLine(cx, top, cx, bottom, stroke) }

        // Row 1
        canvas.drawText("PROYECTO", left + 10f, top + 14f, label)
        canvas.drawText(blueprint.title.take(32), left + 10f, top + 34f, value)

        canvas.drawText("CLIENTE / PROPIETARIO", c1 + 10f, top + 14f, label)
        canvas.drawText(blueprint.clientName.ifBlank { "No especificado" }.take(32), c1 + 10f, top + 34f, value)

        canvas.drawText("UBICACIÓN DE LA OBRA", c2 + 10f, top + 14f, label)
        canvas.drawText(blueprint.location.ifBlank { "No especificada" }.take(32), c2 + 10f, top + 34f, value)

        canvas.drawText("SISTEMA ELÉCTRICO", c3 + 10f, top + 14f, label)
        canvas.drawText("${blueprint.voltageV}V | ${blueprint.phaseConfig} | cosφ=${String.format(Locale.US, "%.2f", blueprint.powerFactor)}", c3 + 10f, top + 34f, monoVal)

        canvas.drawText("PLANO", c4 + 10f, top + 14f, label)
        canvas.drawText(pageLabel, c4 + 10f, top + 34f, monoVal)

        // Row 2
        val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
        canvas.drawText("RESPONSABLE TÉCNICO", left + 10f, midY + 14f, label)
        canvas.drawText(blueprint.engineerName.ifBlank { "ElectroPlano" }.take(32), left + 10f, midY + 34f, value)

        canvas.drawText("CARGA TOTAL / CORRIENTE", c1 + 10f, midY + 14f, label)
        canvas.drawText("${String.format(Locale.US, "%.2f", report.totalKilowatts)} kW  |  ${String.format(Locale.US, "%.1f", report.nominalAmps)} A", c1 + 10f, midY + 34f, monoVal)

        canvas.drawText("BREAKER / ALIMENTADOR REC.", c2 + 10f, midY + 14f, label)
        canvas.drawText("${report.recommendedMainBreakerA} A  |  ${report.recommendedMainGauge}", c2 + 10f, midY + 34f, monoVal)

        canvas.drawText("ESCALA / FECHA", c3 + 10f, midY + 14f, label)
        canvas.drawText("${blueprint.scaleLabel}  |  $dateStr", c3 + 10f, midY + 34f, monoVal)

        canvas.drawText("GENERADO CON", c4 + 10f, midY + 14f, label)
        canvas.drawText("ElectroPlano", c4 + 10f, midY + 34f, Paint(value).apply { color = Color.parseColor("#1565C0") })
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%.1f", v)

    fun uriForPdf(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareViaWhatsApp(context: Context, file: File, blueprint: Blueprint, report: ProjectLoadReport): Boolean {
        val uri = uriForPdf(context, file)
        val summary = buildShareMessage(blueprint, report)
        val pm = context.packageManager
        val pkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { candidate ->
            try {
                pm.getPackageInfo(candidate, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
        return if (pkg != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage(pkg)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, summary)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } else {
            shareViaSystem(context, file, blueprint, report)
            false
        }
    }

    fun shareViaEmail(context: Context, file: File, blueprint: Blueprint, report: ProjectLoadReport): Boolean {
        val uri = uriForPdf(context, file)
        val subject = "Plano Eléctrico: ${blueprint.title} (${String.format(Locale.US, "%.2f", report.totalKilowatts)} kW)"
        val body = buildShareMessage(blueprint, report)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, "Enviar plano por correo"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareViaSystem(context: Context, file: File, blueprint: Blueprint, report: ProjectLoadReport) {
        val uri = uriForPdf(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Plano Eléctrico - ${blueprint.title}")
            putExtra(Intent.EXTRA_TEXT, buildShareMessage(blueprint, report))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir plano eléctrico PDF"))
    }

    fun openPdfViewer(context: Context, file: File): Boolean {
        val uri = uriForPdf(context, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, "Abrir PDF"))
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun buildShareMessage(blueprint: Blueprint, report: ProjectLoadReport): String = buildString {
        appendLine("Plano eléctrico: ${blueprint.title}")
        if (blueprint.clientName.isNotBlank()) appendLine("Cliente: ${blueprint.clientName}")
        if (blueprint.location.isNotBlank()) appendLine("Ubicación: ${blueprint.location}")
        appendLine("Sistema: ${blueprint.voltageV} V | ${blueprint.phaseConfig} | Escala ${blueprint.scaleLabel}")
        appendLine("Carga total: ${String.format(Locale.US, "%.2f", report.totalKilowatts)} kW (${String.format(Locale.US, "%.2f", report.nominalAmps)} A)")
        appendLine("Protección sugerida: ${report.recommendedMainBreakerA} A (${report.recommendedMainGauge})")
        append("Adjunto plano eléctrico completo en PDF con simbología, cuadro de cargas y lista de materiales.")
    }
}
