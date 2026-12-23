package one.zerosixteen.stackconnect.core.push

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import one.zerosixteen.stackconnect.core.common.StackLog
import kotlin.coroutines.resume

/** Without a `google-services.json` the build has no Firebase, and asking for a token would crash. */
internal fun firebasePushTokens(context: Context): PushTokens =
    if (FirebaseApp.getApps(context).isEmpty()) NoPushTokens else FirebasePushTokens

private object FirebasePushTokens : PushTokens {
    override val isAvailable: Boolean = true

    /** The push service sends to a token; the ids that replace tokens in this version of Firebase are another address. */
    @Suppress("DEPRECATION")
    override suspend fun current(): String? = FirebaseMessaging.getInstance().token.await().getOrElse { error ->
        StackLog.tag("Push").w { "No token from Firebase: ${error::class.simpleName}" }
        null
    }
}

internal suspend fun <T> Task<T>.await(): Result<T> = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        continuation.resume(
            when {
                error != null -> Result.failure(error)
                task.isCanceled -> Result.failure(IllegalStateException("canceled"))
                else -> Result.success(task.result)
            },
        )
    }
}
