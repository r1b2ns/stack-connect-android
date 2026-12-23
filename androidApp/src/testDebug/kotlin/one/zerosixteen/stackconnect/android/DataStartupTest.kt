package one.zerosixteen.stackconnect.android

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DataStartupTest {
    private val isActive = MutableStateFlow(false)
    private val work = RecordedWork()

    @Test
    fun aProcessStartedByAWorkerDoesNotSyncByItself() = runTest {
        start()

        assertEquals(1, work.starts)
        assertEquals(0, work.foregrounds)
    }

    @Test
    fun eachTimeTheAppComesToTheFrontItRefreshes() = runTest {
        start()

        listOf(true, false, true).forEach {
            isActive.value = it
            runCurrent()
        }

        assertEquals(2, work.foregrounds)
    }

    @Test
    fun aFailedCleanUpIsTriedAgainTheNextDay() = runTest {
        work.failure = IOException("full")
        start()
        assertEquals(1, work.days)

        advanceTimeBy(1.days + 1.seconds)

        assertEquals(2, work.days)
    }

    private fun TestScope.start() {
        DataStartup(backgroundScope, isActive, work).start()
        runCurrent()
    }

    private class RecordedWork : DataStartup.Work {
        var starts = 0
        var foregrounds = 0
        var days = 0
        var failure: IOException? = null

        override fun onStart() {
            starts++
        }

        override fun onForeground() {
            foregrounds++
        }

        override suspend fun daily() {
            days++
            failure?.let { throw it }
        }
    }
}
