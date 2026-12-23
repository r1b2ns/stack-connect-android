package one.zerosixteen.stackconnect.core.sync.data

import java.io.File
import java.io.Reader
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** @param day `null` when the report writes its dates in another way: [label] is what it says. */
data class ReportPoint(val label: String, val day: LocalDate?, val values: List<Double>) {
    val total: Double get() = values.sum()
}

/**
 * The numbers of a report over time.
 *
 * @param parts what each point is made of, such as impressions and page views, by name. Empty when it has no parts.
 * An empty name stands for all the others.
 */
data class ReportSeries(val points: List<ReportPoint>, val parts: List<String>)

/** CSV as RFC 4180 has it. A report can be large: neither reading nor writing holds all of it. */
internal object Csv {
    fun write(row: List<String>, out: Appendable) {
        row.forEachIndexed { index, value ->
            if (index > 0) out.append(',')
            if (value.any { it in ",\"\r\n" }) out.append('"').append(value.replace("\"", "\"\"")).append('"') else out.append(value)
        }
        out.append("\r\n")
    }

    /** The rows of [source], one at a time. */
    fun rows(source: Reader): Sequence<List<String>> = sequence {
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var isQuoted = false
        var next = source.read()
        while (next >= 0) {
            val char = next.toChar()
            next = source.read()
            when {
                isQuoted && char == '"' && next == '"'.code -> {
                    cell.append('"')
                    next = source.read()
                }

                char == '"' -> {
                    isQuoted = !isQuoted
                }

                isQuoted -> {
                    cell.append(char)
                }

                char == ',' -> {
                    row += cell.toString()
                    cell.clear()
                }

                char == '\n' -> {
                    row += cell.toString()
                    cell.clear()
                    yield(row.toList())
                    row.clear()
                }

                char != '\r' -> {
                    cell.append(char)
                }
            }
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) yield(row + cell.toString())
    }
}

/** Finds the numbers to draw in a report nobody described: each one has its own columns. */
internal object ReportTable {
    private val measures = listOf(
        "Counts",
        "Count",
        "Value",
        "Quantity",
        "Units",
        "Sessions",
        "Installs",
        "Installations",
        "Impressions",
        "Downloads",
        "Crashes",
        "Active Devices",
        "Opt-Ins",
    )

    /** Adding up impressions and page views says nothing: these columns tell them apart. */
    private val splits = listOf("Event", "Download Type", "Event Type", "Purchase Type", "State")

    /** The colors of a chart end after six. */
    private const val MAX_PARTS = 6

    /** `null` when no column has numbers. */
    fun read(file: File): ReportSeries? {
        val headers = file.rows { rows -> rows.firstOrNull() }.orEmpty().map { it.removePrefix("\uFEFF").trim() }
        val date = headers.indexOfFirst { it.contains("date", ignoreCase = true) }.coerceAtLeast(0)
        val measure =
            measures.firstNotNullOfOrNull { name -> headers.position(name) } ?: file.lastNumbers(headers.size, date) ?: return null
        val split = splits.firstNotNullOfOrNull { name -> headers.position(name) }
        val sums = LinkedHashMap<String, MutableMap<String, Double>>()
        file.rows { rows ->
            rows.drop(1).forEach { row ->
                val value = row.getOrNull(measure)?.toNumber() ?: return@forEach
                val day = row.getOrNull(date)?.trim().orEmpty()
                val part = split?.let { row.getOrNull(it) }.orEmpty().trim()
                val _ = sums.getOrPut(day) { mutableMapOf() }.merge(part, value, Double::plus)
            }
        }
        return series(sums)
    }

    private fun series(sums: Map<String, Map<String, Double>>): ReportSeries {
        val totals = mutableMapOf<String, Double>()
        sums.values.forEach { parts -> parts.forEach { (part, value) -> val _ = totals.merge(part, value, Double::plus) } }
        val ranked = totals.entries.sortedByDescending { it.value }.map { it.key }
        // In the order of their names: a part keeps its color from one day or period to another.
        val named = (if (ranked.size > MAX_PARTS) ranked.take(MAX_PARTS - 1) else ranked).sorted()
        val hasRest = ranked.size > named.size
        val points = sums.map { (label, parts) ->
            val values = named.map { parts[it] ?: 0.0 }
            ReportPoint(label, label.toDay(), if (hasRest) values + (parts.values.sum() - values.sum()) else values)
        }
        val days = points.mapNotNull { it.day }
        return ReportSeries(
            points = if (days.size == points.size) points.sortedBy { it.day } else points,
            parts = when {
                ranked.size < 2 -> emptyList()
                hasRest -> named + ""
                else -> named
            },
        )
    }

    private fun List<String>.position(name: String): Int? = indexOfFirst { it.equals(name, ignoreCase = true) }.takeIf { it >= 0 }

    /** The last column that only has numbers. */
    private fun File.lastNumbers(columns: Int, date: Int): Int? = rows { rows ->
        val candidates = (0..<columns).filter { it != date }.toMutableSet()
        var count = 0
        rows.drop(1).forEach { row ->
            count++
            candidates.removeAll { row.getOrNull(it)?.toNumber() == null }
        }
        candidates.maxOrNull().takeIf { count > 0 }
    }

    private fun <T> File.rows(read: (Sequence<List<String>>) -> T): T = bufferedReader().use { read(Csv.rows(it)) }

    private fun String.toNumber(): Double? = trim().replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() }

    private fun String.toDay(): LocalDate? = try {
        LocalDate.parse(this)
    } catch (_: DateTimeParseException) {
        null
    }
}
