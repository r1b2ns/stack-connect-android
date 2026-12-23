package one.zerosixteen.stackconnect.core.analytics

import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class ScrubbedErrorTest {
    private val before = Thread.getDefaultUncaughtExceptionHandler()

    @AfterTest
    fun restore() = Thread.setDefaultUncaughtExceptionHandler(before)

    @Test
    fun aCrashReachesTheNextHandlerWithoutItsMessages() {
        var reported: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, error -> reported = error }
        scrubCrashes()
        val crash = IllegalStateException("https://example.com/dana", IllegalArgumentException("dana@example.com"))

        thread { throw crash }.join()

        val sent = assertNotNull(reported)
        assertFalse("dana" in sent.stackTraceToString())
        assertEquals("IllegalStateException", sent.message)
        assertContentEquals(crash.stackTrace, sent.stackTrace)
        assertEquals("IllegalArgumentException", sent.cause?.message)
        assertContentEquals(crash.cause?.stackTrace, sent.cause?.stackTrace)
    }

    @Test
    fun causesThatReferToEachOtherEnd() {
        val first = IllegalStateException("a")
        first.initCause(IllegalArgumentException("b", first))

        assertEquals(9, generateSequence(first.scrubbed()) { it.cause }.count())
    }
}
