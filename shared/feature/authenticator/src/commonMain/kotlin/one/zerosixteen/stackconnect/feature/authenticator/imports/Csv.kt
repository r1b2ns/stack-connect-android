package one.zerosixteen.stackconnect.feature.authenticator.imports

/** RFC 4180: a quoted field can hold commas, line breaks and doubled quotes. Empty lines are left out. */
internal fun csvRows(text: String): List<List<String>> = CsvReader(text).rows()

private class CsvReader(private val text: String) {
    private val rows = mutableListOf<List<String>>()
    private var row = mutableListOf<String>()
    private val field = StringBuilder()
    private var index = 0

    fun rows(): List<List<String>> {
        while (index < text.length) {
            when (val char = text[index++]) {
                '"' if field.isEmpty() -> readQuoted()
                ',' -> endField()
                '\n' -> endRow()
                '\r' -> endRow().also { skip('\n') }
                else -> field.append(char)
            }
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    private fun readQuoted() {
        while (index < text.length) {
            val char = text[index++]
            // Two of them stand for one. One alone ends the field.
            if (char == '"' && !skip('"')) return
            field.append(char)
        }
    }

    private fun skip(char: Char): Boolean = (text.getOrNull(index) == char).also { if (it) index++ }

    private fun endField() {
        row += field.toString()
        field.clear()
    }

    private fun endRow() {
        endField()
        if (row.size > 1 || row[0].isNotEmpty()) rows += row
        row = mutableListOf()
    }
}
