package ir.abfa.kurdistan.eventlogger

import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Minimal, dependency-free writer for real .xlsx files (Office Open XML / SpreadsheetML).
 *
 * Apache POI is deliberately not used: it is heavy on Android and needs extra desugaring.
 * The produced package was verified with openpyxl, pandas and LibreOffice Calc.
 *
 * Numbers are written as true numeric cells with the built-in "0.00" format,
 * text is written as inline strings (UTF-8, so Persian text is safe).
 */
object XlsxWriter {

    /** A cell holds a decimal number, a whole number or text. */
    sealed class Cell {
        data class Num(val value: Double) : Cell()
        data class Whole(val value: Long) : Cell()
        data class Text(val value: String) : Cell()
    }

    fun write(target: File, sheetName: String, headers: List<String>, rows: List<List<Cell>>) {
        target.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(target)).use { zip ->
            zip.putEntry("[Content_Types].xml", contentTypes())
            zip.putEntry("_rels/.rels", rootRels())
            zip.putEntry("xl/workbook.xml", workbook(sheetName))
            zip.putEntry("xl/_rels/workbook.xml.rels", workbookRels())
            zip.putEntry("xl/styles.xml", styles())
            zip.putEntry("xl/worksheets/sheet1.xml", sheet(headers, rows))
        }
    }

    private fun ZipOutputStream.putEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    // ---------------------------------------------------------------- parts

    private fun contentTypes(): String = XML_DECL +
        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
        "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
        "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
        "</Types>"

    private fun rootRels(): String = XML_DECL +
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
        "</Relationships>"

    private fun workbook(sheetName: String): String = XML_DECL +
        "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
        "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
        "<sheets><sheet name=\"" + escape(safeSheetName(sheetName)) + "\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
        "</workbook>"

    private fun workbookRels(): String = XML_DECL +
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
        "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
        "</Relationships>"

    /**
     * style 0 = normal text, style 1 = header,
     * style 2 = number with 2 decimals, style 3 = whole number
     */
    private fun styles(): String = XML_DECL +
        "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
        "<fonts count=\"2\">" +
        "<font><sz val=\"11\"/><color theme=\"1\"/><name val=\"Calibri\"/><family val=\"2\"/></font>" +
        "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/><family val=\"2\"/></font>" +
        "</fonts>" +
        "<fills count=\"3\">" +
        "<fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill>" +
        "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF1565C0\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
        "</fills>" +
        "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
        "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
        "<cellXfs count=\"4\">" +
        "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
        "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyAlignment=\"1\">" +
        "<alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
        "<xf numFmtId=\"2\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\" applyAlignment=\"1\">" +
        "<alignment horizontal=\"center\"/></xf>" +
        "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\">" +
        "<alignment horizontal=\"center\"/></xf>" +
        "</cellXfs>" +
        "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
        "</styleSheet>"

    private fun sheet(headers: List<String>, rows: List<List<Cell>>): String {
        val lastColumn = columnName(maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0))
        val sb = StringBuilder(2048)
        sb.append(XML_DECL)
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<dimension ref=\"A1:").append(lastColumn).append(rows.size + 1).append("\"/>")
        sb.append("<sheetViews><sheetView rightToLeft=\"1\" tabSelected=\"1\" workbookViewId=\"0\">")
        sb.append("<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>")
        sb.append("</sheetView></sheetViews>")
        sb.append("<sheetFormatPr defaultRowHeight=\"18\"/>")
        sb.append("<cols><col min=\"1\" max=\"2\" width=\"18\" customWidth=\"1\"/>")
        sb.append("<col min=\"3\" max=\"5\" width=\"22\" customWidth=\"1\"/></cols>")
        sb.append("<sheetData>")

        sb.append("<row r=\"1\" ht=\"26\" customHeight=\"1\">")
        headers.forEachIndexed { index, header ->
            sb.append("<c r=\"").append(columnName(index + 1)).append("1\" s=\"1\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                .append(escape(header)).append("</t></is></c>")
        }
        sb.append("</row>")

        rows.forEachIndexed { rowIndex, row ->
            val rowNumber = rowIndex + 2
            sb.append("<row r=\"").append(rowNumber).append("\">")
            row.forEachIndexed { colIndex, cell ->
                val ref = columnName(colIndex + 1) + rowNumber
                when (cell) {
                    is Cell.Num -> sb.append("<c r=\"").append(ref).append("\" s=\"2\"><v>")
                        .append(String.format(Locale.US, "%.2f", cell.value)).append("</v></c>")

                    is Cell.Whole -> sb.append("<c r=\"").append(ref).append("\" s=\"3\"><v>")
                        .append(cell.value).append("</v></c>")

                    is Cell.Text -> sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                        .append(escape(cell.value)).append("</t></is></c>")
                }
            }
            sb.append("</row>")
        }

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    // ---------------------------------------------------------------- helpers

    /** 1 -> A, 2 -> B, ... 27 -> AA */
    private fun columnName(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i > 0) {
            val rem = (i - 1) % 26
            sb.insert(0, ('A' + rem))
            i = (i - 1) / 26
        }
        return if (sb.isEmpty()) "A" else sb.toString()
    }

    private fun escape(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch == '\'' -> sb.append("&apos;")
                ch.code < 0x20 && ch != '\t' && ch != '\n' && ch != '\r' -> Unit // drop control chars
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Excel sheet names: max 31 chars and no  : \ / ? * [ ] */
    private fun safeSheetName(name: String): String {
        val cleaned = name.filter { it !in charArrayOf(':', '\\', '/', '?', '*', '[', ']') }
        val trimmed = if (cleaned.length > 31) cleaned.substring(0, 31) else cleaned
        return trimmed.ifBlank { "Sheet1" }
    }

    private const val XML_DECL = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
}
