package com.excelentry

import org.w3c.dom.Element
import java.io.InputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

const val MAX_ROW = 151
private val LABELS = listOf("Full Name", "Phone Number", "Email Address", "Aadhar Number", "Pan Number",
    "Qualification", "Full Address", "City", "State", "Pin Code", "Dob", "Gender", "Salary")
private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", java.util.Locale.US)

private fun Element.all(tag: String): List<Element> {
    val n = getElementsByTagNameNS("*", tag)
    return (0 until n.length).map { n.item(it) as Element }
}

private fun xml(bytes: ByteArray): Element = DocumentBuilderFactory.newInstance()
    .apply { isNamespaceAware = true }.newDocumentBuilder().parse(bytes.inputStream()).documentElement

// Text of a shared or inline string, ignoring phonetic hints.
private fun text(e: Element) = e.all("t")
    .filter { (it.parentNode as Element).localName != "rPh" }.joinToString("") { it.textContent }

private fun isDateFormat(id: Int, code: String?): Boolean =
    id in 14..22 || id in 45..47 || code != null &&
        code.replace(Regex("\"[^\"]*\"|\\[[^\\]]*]|\\\\."), "").any { it.lowercaseChar() in "dmyhs" }

/** Returns row number -> the 13 raw values of columns B..N from the active sheet. */
private fun readRows(input: InputStream): Map<Int, List<Any?>> {
    val files = HashMap<String, ByteArray>()
    ZipInputStream(input).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (entry.name.endsWith(".xml") || entry.name.endsWith(".rels")) files[entry.name] = zip.readBytes()
        }
    }
    val book = xml(files["xl/workbook.xml"] ?: error("This is not a valid .xlsx workbook."))
    val active = book.all("workbookView").firstOrNull()?.getAttribute("activeTab")?.toIntOrNull() ?: 0
    val sheets = book.all("sheet")
    val rid = (sheets.getOrNull(active) ?: sheets.first())
        .getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
    val target = xml(files.getValue("xl/_rels/workbook.xml.rels")).all("Relationship")
        .first { it.getAttribute("Id") == rid }.getAttribute("Target")
    val path = if (target.startsWith("/")) target.drop(1) else "xl/$target"

    val shared = files["xl/sharedStrings.xml"]?.let { b -> xml(b).all("si").map(::text) }.orEmpty()
    val dateStyles = files["xl/styles.xml"]?.let { b ->
        val root = xml(b)
        val codes = root.all("numFmt").associate { it.getAttribute("numFmtId") to it.getAttribute("formatCode") }
        root.all("cellXfs").firstOrNull()?.all("xf")?.map {
            val id = it.getAttribute("numFmtId")
            isDateFormat(id.toIntOrNull() ?: 0, codes[id])
        }
    }.orEmpty()
    val epoch = if (book.all("workbookPr").any { it.getAttribute("date1904") in listOf("1", "true") })
        LocalDate.of(1904, 1, 1) else LocalDate.of(1899, 12, 30)

    val rows = HashMap<Int, List<Any?>>()
    var rowNumber = 0
    for (row in xml(files.getValue(path)).all("row")) {
        rowNumber = row.getAttribute("r").toIntOrNull() ?: (rowNumber + 1)
        val values = MutableList<Any?>(LABELS.size) { null }
        var column = 0
        for (cell in row.all("c")) {
            val letters = cell.getAttribute("r").takeWhile { it.isLetter() }
            column = if (letters.isEmpty()) column + 1 else letters.fold(0) { n, ch -> n * 26 + (ch - 'A' + 1) }
            if (column !in 2..14) continue
            val type = cell.getAttribute("t")
            val v = cell.all("v").firstOrNull()?.textContent
            values[column - 2] = when {
                type == "inlineStr" -> text(cell)
                v == null -> null
                type == "s" -> shared[v.toInt()]
                type == "b" -> if (v == "1") "True" else "False"
                type == "d" -> LocalDate.parse(v.take(10))
                type == "str" || type == "e" -> v
                dateStyles.getOrElse(cell.getAttribute("s").toIntOrNull() ?: 0) { false } ->
                    epoch.plusDays(v.toDouble().toLong())
                else -> BigDecimal(v.toDouble().toString())
            }
        }
        rows[rowNumber] = values
    }
    return rows
}

private fun clean(v: Any?): String = when (v) {
    null -> ""
    is LocalDate -> v.format(DATE)
    is BigDecimal -> v.stripTrailingZeros().toPlainString()
    else -> v.toString().replace(Regex("[\\s\u00A0]+"), " ").trim()
}

// Indian digit grouping: 1,50,000
private fun salary(v: Any?): String {
    if (v !is BigDecimal) return clean(v)
    val whole = v.stripTrailingZeros().scale() <= 0
    val s = v.abs().setScale(if (whole) 0 else 2, RoundingMode.HALF_EVEN).toPlainString()
    var digits = s.substringBefore('.')
    if (digits.length > 3)
        digits = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + digits.takeLast(3)
    val fraction = if (whole) "" else "." + s.substringAfter('.')
    return "Rs. " + (if (v.signum() < 0) "-" else "") + digits + fraction
}

/** Returns the output text and the number of entries in it. */
fun generate(input: InputStream, start: Int): Pair<String, Int> {
    require(start in 2..MAX_ROW) { "The starting row must be between 2 and $MAX_ROW." }
    val rows = readRows(input)
    val bar = "═".repeat(56)
    val blocks = (start..MAX_ROW).mapNotNull { n ->
        val values = rows[n] ?: return@mapNotNull null
        if (values.all { it == null || it is String && it.isBlank() }) return@mapNotNull null
        val fields = LABELS.mapIndexed { i, label ->
            val t = when (label) {
                "Salary" -> salary(values[i])
                "Aadhar Number" -> clean(values[i]).let { v ->  // column E: 1234 5678 9112
                    val d = v.replace(" ", "")
                    if (d.isNotEmpty() && d.all { it.isDigit() }) d.chunked(4).joinToString(" ") else v
                }
                else -> clean(values[i])
            }
            label.padEnd(22) + if (t.isEmpty()) ":" else ": $t"
        }
        "╔$bar╗\n║" + "  ENTRY #${n - 1}".padEnd(56) + "║\n╚$bar╝\n\n" +
            fields.joinToString("\n") + "\n\n" + "─".repeat(58)
    }
    require(blocks.isNotEmpty()) { "No data was found from that starting row onward." }
    val output = blocks.joinToString("\n\n").lines()
        .joinToString("\n") { if (it.isBlank()) "" else "  $it" }
    return output + "\n" to blocks.size
}
