package one.zerosixteen.stackconnect.core.providers.appstore

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get

fun normalizeAppleId(appleId: String): String = appleId.trim().lowercase()

/** Which Apple IDs have to sign in again. Kept across launches: Apple says it only when a call fails. */
class AppleSessionStatus(private val preferences: PreferenceStore) {
    private val expiries = MutableSharedFlow<String>(extraBufferCapacity = 16)

    val expiredAppleIds: Flow<Set<String>> = preferences.observe(PreferenceKeys.expiredAppleIds)

    /** Each time a call meets an expired session, also when it was known. */
    val expired: SharedFlow<String> = expiries.asSharedFlow()

    suspend fun isExpired(appleId: String): Boolean = normalizeAppleId(appleId) in currentlyExpired()

    suspend fun currentlyExpired(): Set<String> = preferences.get(PreferenceKeys.expiredAppleIds)

    suspend fun markExpired(appleId: String) {
        val id = normalizeAppleId(appleId)
        if (!isExpired(id)) preferences.update(PreferenceKeys.expiredAppleIds) { it + id }
        expiries.emit(id)
    }

    suspend fun markValid(appleId: String) {
        val id = normalizeAppleId(appleId)
        if (isExpired(id)) preferences.update(PreferenceKeys.expiredAppleIds) { it - id }
    }
}

/** Learns from the answers of one connection whether its Apple ID is signed in. */
internal class AppleSessionWatch(private val appleId: String, private val status: AppleSessionStatus) {
    suspend fun onAnswer(error: AppError?) {
        when {
            error == null -> status.markValid(appleId)
            error is AppError.Refused && error.reason == AppError.Refused.Reason.APPLE_SESSION_EXPIRED -> status.markExpired(appleId)
        }
    }
}
