package one.zerosixteen.stackconnect.core.testing

import kotlinx.coroutines.MainCoroutineDispatcher
import kotlinx.coroutines.Runnable
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext

/**
 * A main thread for tests which run on real threads. View models and text fields expect one: with
 * `Dispatchers.Unconfined` two threads edit a text field at the same time.
 */
class OneThread :
    MainCoroutineDispatcher(),
    AutoCloseable {
    private lateinit var thread: Thread
    private val executor = Executors.newSingleThreadExecutor { task -> Thread(task, "Test main").also { thread = it } }

    override val immediate: MainCoroutineDispatcher = object : MainCoroutineDispatcher() {
        override val immediate: MainCoroutineDispatcher get() = this

        override fun isDispatchNeeded(context: CoroutineContext) = Thread.currentThread() !== thread

        override fun dispatch(context: CoroutineContext, block: Runnable) = this@OneThread.dispatch(context, block)
    }

    init {
        executor.submit {}.get()
    }

    override fun dispatch(context: CoroutineContext, block: Runnable) = executor.execute(block)

    override fun close() {
        executor.shutdown()
    }
}
