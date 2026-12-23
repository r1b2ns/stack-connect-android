package one.zerosixteen.stackconnect.core.sync.data

import java.io.File
import java.io.StringReader
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportTableTest {
    private val file = File.createTempFile("report", ".csv")

    @AfterTest
    fun clean() {
        val _ = file.delete()
    }

    private fun read(text: String): ReportSeries? {
        file.writeText(text)
        return ReportTable.read(file)
    }

    @Test
    fun whatIsWrittenIsReadTheSame() {
        val rows = listOf(listOf("Date", "Name"), listOf("2026-12-01", "Maps, \"new\"\nand old"), listOf("", ""))
        val text = buildString { rows.forEach { Csv.write(it, this) } }
        assertEquals(rows, Csv.rows(StringReader(text)).toList())
        assertEquals(listOf(listOf("a", "b"), listOf("c", "")), Csv.rows(StringReader("a,b\nc,")).toList())
    }

    @Test
    fun theRowsOfADayAreAddedUpInOrder() {
        val series = assertNotNull(read("Date,Territory,Counts\n2026-12-02,US,5\n2026-12-01,US,1\n2026-12-02,BR,2.5\n"))
        assertEquals(listOf("2026-12-01" to 1.0, "2026-12-02" to 7.5), series.points.map { it.label to it.total })
        assertTrue(series.parts.isEmpty())
    }

    @Test
    fun differentEventsStayApart() {
        val series = assertNotNull(read("Date,Event,Counts\n2026-12-01,Tap,5\n2026-12-01,Impression,90\n2026-12-02,Tap,1\n"))
        assertEquals(listOf("Impression", "Tap"), series.parts)
        assertEquals(listOf(listOf(90.0, 5.0), listOf(0.0, 1.0)), series.points.map { it.values })
    }

    @Test
    fun theSmallestPartsAreOne() {
        val rows = (1..8).joinToString("\n") { "2026-12-01,Event $it,${it * 10}" }
        val series = assertNotNull(read("Date,Event,Counts\n$rows"))
        assertEquals(listOf("Event 8", "Event 7", "Event 6", "Event 5", "Event 4", ""), series.parts)
        assertEquals(
            60.0,
            series.points
                .single()
                .values
                .last(),
        )
    }

    @Test
    fun withoutAKnownColumnTheLastNumbersCount() {
        val series = assertNotNull(read("Event Date,First,Second,Note\nWeek 1,1,10,a\nWeek 2,2,20,b\n"))
        assertEquals(listOf(10.0, 20.0), series.points.map { it.total })
        assertNull(series.points.first().day)
        assertNull(read("Date,Note\n2026-12-01,a\n"))
        assertNull(read(""))
    }
}
