package one.zerosixteen.stackconnect.core.designsystem.chart

import kotlin.test.Test
import kotlin.test.assertEquals

class ChartScaleTest {
    @Test
    fun theTopOfAChartIsARoundNumber() {
        val expected =
            mapOf(0.0 to 1.0, 0.7 to 1.0, 1.0 to 1.0, 7.0 to 10.0, 10.0 to 10.0, 12.0 to 20.0, 230.0 to 250.0, 4_100.0 to 5_000.0)
        expected.forEach { (max, top) -> assertEquals(top, niceCeiling(max), "for $max") }
    }
}
