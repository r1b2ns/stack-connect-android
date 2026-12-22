package one.zerosixteen.stackconnect.core.database

import android.content.Context
import androidx.room3.Room
import kotlin.coroutines.CoroutineContext

/** Create one per process. The file opens on first use, off the main thread. */
fun createAndroidDatabase(context: Context, queryContext: CoroutineContext, name: String = DATABASE_FILE_NAME): StackDatabase =
    Room.databaseBuilder<StackDatabase>(context, context.getDatabasePath(name).absolutePath).buildStackDatabase(queryContext)
