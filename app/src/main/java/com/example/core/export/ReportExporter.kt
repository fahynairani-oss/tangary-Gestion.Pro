package com.example.core.export

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.date.TangaryDateUtil
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ReportTableSection(
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class ReportPayload(
    val reportTitle: String,
    val subtitle: String,
    val organizationScope: String,
    val summaryMetrics: List<Pair<String, String>>,
    val sections: List<ReportTableSection>,
    val generatedAtMillis: Long = System.currentTimeMillis()
)

object ReportExporter {

    private fun exportsDir(context: Context): File {
        return File(context.filesDir, "exports").apply { mkdirs() }
    }

    fun exportToPdf(context: Context, payload: ReportPayload, fileNameBase: String): File {
        val file = File(exportsDir(context), "${sanitizeFileName(fileNameBase)}.pdf")
        val document = PdfDocument()

        val pageWidth = 595 // A4 ~72dpi
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val midnightPaint = Paint().apply { color = Color.rgb(13, 27, 42) }
        val emeraldPaint = Paint().apply { color = Color.rgb(15, 139, 109) }
        val goldPaint = Paint().apply { color = Color.rgb(212, 175, 55) }
        val headerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = Paint().apply {
            color = Color.rgb(209, 250, 229)
            textSize = 9.5f
            isAntiAlias = true
        }
        val sectionTitlePaint = Paint().apply {
            color = Color.rgb(13, 27, 42)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint().apply {
            color = Color.rgb(13, 27, 42)
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
        }
        val zebraPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas

        fun drawHeader(c: Canvas) {
            c.drawRect(0f, 0f, pageWidth.toFloat(), 76f, midnightPaint)
            c.drawRect(0f, 76f, pageWidth.toFloat(), 79f, goldPaint)
            val emblem = BitmapFactory.decodeResource(context.resources, R.drawable.img_tangary_emblem)
            if (emblem != null) {
                val dst = Rect(margin.toInt(), 14, (margin + 48).toInt(), 62)
                c.drawBitmap(emblem, null, dst, null)
            }
            c.drawText("TANGARY GESTION.PRO", margin + 58f, 34f, headerTextPaint)
            c.drawText(
                "Observer. Organiser. Gérer. Évoluer.  •  ${payload.organizationScope}",
                margin + 58f,
                50f,
                subHeaderPaint
            )
            c.drawText(
                "Généré le ${TangaryDateUtil.formatTimestamp(payload.generatedAtMillis)}",
                margin + 58f,
                64f,
                subHeaderPaint
            )
        }

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(margin, pageHeight - 30f, pageWidth - margin, pageHeight - 30f, linePaint)
            c.drawText(
                "TANGARY GESTION.PRO — Document hors ligne confidentiel",
                margin,
                pageHeight - 16f,
                bodyPaint
            )
            c.drawText("Page $pNum", pageWidth - margin - 40f, pageHeight - 16f, bodyPaint)
        }

        fun nextPage(): Float {
            drawFooter(canvas, pageNumber)
            document.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            page = document.startPage(pageInfo)
            canvas = page.canvas
            drawHeader(canvas)
            return 98f
        }

        drawHeader(canvas)
        var y = 100f

        canvas.drawText(payload.reportTitle, margin, y, sectionTitlePaint.apply { textSize = 14f })
        y += 16f
        canvas.drawText(payload.subtitle, margin, y, bodyPaint)
        y += 18f

        // Summary metrics grid (2 per row)
        if (payload.summaryMetrics.isNotEmpty()) {
            val boxW = (contentWidth - 10f) / 2f
            payload.summaryMetrics.chunked(2).forEach { pair ->
                if (y + 40f > pageHeight - 45f) y = nextPage()
                pair.forEachIndexed { idx, (label, value) ->
                    val x = margin + idx * (boxW + 10f)
                    canvas.drawRect(x, y, x + boxW, y + 34f, zebraPaint)
                    canvas.drawRect(x, y, x + 3f, y + 34f, emeraldPaint)
                    canvas.drawText(label.take(40), x + 10f, y + 13f, bodyPaint)
                    canvas.drawText(value.take(36), x + 10f, y + 27f, boldBodyPaint)
                }
                y += 42f
            }
        }

        // Sections
        payload.sections.forEach { section ->
            if (y + 50f > pageHeight - 45f) y = nextPage()
            y += 6f
            canvas.drawText(section.title, margin, y, sectionTitlePaint.apply { textSize = 11.5f })
            y += 14f

            if (section.headers.isNotEmpty()) {
                val colCount = section.headers.size
                val colWidth = contentWidth / colCount
                canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 6f, midnightPaint)
                val whiteHeader = Paint(boldBodyPaint).apply { color = Color.WHITE; textSize = 8.5f }
                section.headers.forEachIndexed { colIdx, header ->
                    canvas.drawText(header.take(22), margin + colIdx * colWidth + 4f, y + 1f, whiteHeader)
                }
                y += 12f

                if (section.rows.isEmpty()) {
                    canvas.drawText("Aucune donnée enregistrée pour cette section.", margin + 4f, y + 4f, bodyPaint)
                    y += 16f
                } else {
                    section.rows.forEachIndexed { rowIdx, row ->
                        if (y + 18f > pageHeight - 45f) {
                            y = nextPage()
                        }
                        if (rowIdx % 2 == 1) {
                            canvas.drawRect(margin, y - 9f, pageWidth - margin, y + 5f, zebraPaint)
                        }
                        row.forEachIndexed { colIdx, cell ->
                            if (colIdx < colCount) {
                                val maxChars = (colWidth / 4.8f).toInt().coerceAtLeast(8)
                                canvas.drawText(cell.take(maxChars), margin + colIdx * colWidth + 4f, y + 1f, bodyPaint)
                            }
                        }
                        y += 15f
                    }
                }
            }
            y += 8f
        }

        drawFooter(canvas, pageNumber)
        document.finishPage(page)

        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
        return file
    }

    fun exportToCsv(context: Context, payload: ReportPayload, fileNameBase: String): File {
        val file = File(exportsDir(context), "${sanitizeFileName(fileNameBase)}.csv")
        val sb = StringBuilder()
        // BOM UTF-8 pour ouverture directe dans Excel avec accents français
        sb.append('\uFEFF')
        sb.appendLine("TANGARY GESTION.PRO;${escapeCsv(payload.reportTitle)}")
        sb.appendLine("Sous-titre;${escapeCsv(payload.subtitle)}")
        sb.appendLine("Périmètre;${escapeCsv(payload.organizationScope)}")
        sb.appendLine("Généré le;${escapeCsv(TangaryDateUtil.formatTimestamp(payload.generatedAtMillis))}")
        sb.appendLine()

        if (payload.summaryMetrics.isNotEmpty()) {
            sb.appendLine("Indicateur;Valeur")
            payload.summaryMetrics.forEach { (k, v) ->
                sb.appendLine("${escapeCsv(k)};${escapeCsv(v)}")
            }
            sb.appendLine()
        }

        payload.sections.forEach { section ->
            sb.appendLine(escapeCsv(section.title))
            if (section.headers.isNotEmpty()) {
                sb.appendLine(section.headers.joinToString(";") { escapeCsv(it) })
            }
            section.rows.forEach { row ->
                sb.appendLine(row.joinToString(";") { escapeCsv(it) })
            }
            sb.appendLine()
        }

        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    /**
     * Génère un véritable classeur Excel .xlsx (OpenXML ZIP) multi-feuilles 100 % hors ligne.
     */
    fun exportToXlsx(context: Context, payload: ReportPayload, fileNameBase: String): File {
        val file = File(exportsDir(context), "${sanitizeFileName(fileNameBase)}.xlsx")

        val sheets = mutableListOf<Pair<String, List<List<String>>>>()
        val summaryRows = mutableListOf<List<String>>()
        summaryRows.add(listOf("TANGARY GESTION.PRO", payload.reportTitle))
        summaryRows.add(listOf("Périmètre", payload.organizationScope))
        summaryRows.add(listOf("Sous-titre", payload.subtitle))
        summaryRows.add(listOf("Date de génération", TangaryDateUtil.formatTimestamp(payload.generatedAtMillis)))
        summaryRows.add(emptyList())
        summaryRows.add(listOf("Indicateur", "Valeur"))
        payload.summaryMetrics.forEach { (k, v) -> summaryRows.add(listOf(k, v)) }
        sheets.add("Synthèse" to summaryRows)

        payload.sections.forEachIndexed { index, sec ->
            val cleanName = sec.title.replace(Regex("[\\\\/?*\\[\\]:]"), " ")
                .trim()
                .take(26)
                .ifEmpty { "Feuille ${index + 1}" }
            val sheetRows = mutableListOf<List<String>>()
            if (sec.headers.isNotEmpty()) sheetRows.add(sec.headers)
            sheetRows.addAll(sec.rows)
            sheets.add("${index + 1}_$cleanName".take(31) to sheetRows)
        }

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(sheets.size))
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(sheets.map { it.first }))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
            sheets.forEachIndexed { idx, (_, rows) ->
                writeZipEntry(zip, "xl/worksheets/sheet${idx + 1}.xml", buildWorksheetXml(rows))
            }
        }
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Partager / Enregistrer ${file.name}")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\r", " ").replace("\n", " ")
        return "\"${cleaned.replace("\"", "\"\"")}\""
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifEmpty { "rapport_tangary" }
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(s: String): String {
        return s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun colLetters(indexZeroBased: Int): String {
        var idx = indexZeroBased
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A' + (idx % 26)))
            idx = (idx / 26) - 1
        }
        return sb.toString()
    }

    private fun buildWorksheetXml(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            sb.append("""<row r="$rNum">""")
            row.forEachIndexed { cIdx, cellVal ->
                val ref = "${colLetters(cIdx)}$rNum"
                val styleAttr = if (rIdx == 0) """ s="1"""" else ""
                sb.append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${escapeXml(cellVal)}</t></is></c>""")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun buildContentTypesXml(sheetCount: Int): String {
        val overrides = (1..sheetCount).joinToString("") {
            """<Override PartName="/xl/worksheets/sheet$it.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
$overrides
</Types>"""
    }

    private fun buildWorkbookXml(sheetNames: List<String>): String {
        val sheets = sheetNames.mapIndexed { idx, name ->
            """<sheet name="${escapeXml(name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets>$sheets</sheets>
</workbook>"""
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String {
        val sheetRels = (1..sheetCount).joinToString("") {
            """<Relationship Id="rId$it" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$it.xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$sheetRels
<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
    }

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font></fonts>
<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0D1B2A"/></patternFill></fill></fills>
<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0"/></cellXfs>
</styleSheet>"""
}
