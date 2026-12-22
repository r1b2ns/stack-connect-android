package one.zerosixteen.stackconnect.core.database

import androidx.room3.Room
import kotlin.coroutines.CoroutineContext

fun createDesktopDatabase(path: String, queryContext: CoroutineContext): StackDatabase =
    Room.databaseBuilder<StackDatabase>(path).buildStackDatabase(queryContext)

/** Lost with the process: tests, and the desktop stub. */
fun createInMemoryDatabase(queryContext: CoroutineContext): StackDatabase =
    Room.inMemoryDatabaseBuilder<StackDatabase>().buildStackDatabase(queryContext)
