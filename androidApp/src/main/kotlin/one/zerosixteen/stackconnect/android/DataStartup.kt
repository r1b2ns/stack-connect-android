package one.zerosixteen.stackconnect.android

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.StackLog
import java.io.IOException
import kotlin.time.Duration.Companion.days

/** Keeps the data of the app fresh: each time the app comes to the front, once a day, and in the background. */
class DataStartup(private val scope: CoroutineScope, private val isAppActive: Flow<Boolean>, private val work: Work) {
    interface Work {
        fun onStart()

        /** Must return at once: the next time the app comes to the front waits for it. */
        fun onForeground()

        suspend fun daily()
    }

    fun start() {
        work.onStart()
        scope.launch { isAppActive.distinctUntilChanged().filter { it }.collect { work.onForeground() } }
        scope.launch {
            while (true) {
                try {
                    work.daily()
                } catch (error: IOException) {
                    StackLog.tag("App").w(error) { "The daily clean-up failed" }
                }
                delay(1.days)
            }
        }
    }
}
