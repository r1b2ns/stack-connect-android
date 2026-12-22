package one.zerosixteen.stackconnect.core.analytics

import one.zerosixteen.stackconnect.core.model.ProviderType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

class AnalyticsBucketsTest {
    @Test
    fun durations() = assertEquals(
        listOf("under_5s", "5_15s", "15_30s", "30_60s", "over_60s"),
        listOf(4.9, 5.0, 29.9, 30.0, 60.0).map { durationBucket(it.seconds).value },
    )

    @Test
    fun counts() {
        assertEquals(listOf("0", "1", "2_5", "6_20", "21_plus"), listOf(-1, 1, 5, 20, 21).map { countBucket(it).value })
        assertEquals(listOf("0", "2", "3+"), listOf(-1, 2, 9).map(::smallCountBucket))
    }

    @Test
    fun away() = assertEquals(
        listOf("under_1m", "1_10m", "10_60m", "over_1h"),
        listOf(59, 60, 600, 3_600).map { awayBucket(it.seconds).value },
    )

    @Test
    fun stepsAreCapped() = assertEquals(3_600, stepSeconds(5.hours))

    @Test
    fun accounts() = assertEquals(
        listOf("3+", "true", "false", "true"),
        accountUserProperties(listOf(ProviderType.APPLE, ProviderType.APPLE, ProviderType.GOOGLE_PLAY)).values.toList(),
    )
}
