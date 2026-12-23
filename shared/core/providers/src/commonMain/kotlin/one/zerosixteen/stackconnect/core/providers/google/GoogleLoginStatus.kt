package one.zerosixteen.stackconnect.core.providers.google

import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get

/** Which Google logins have to sign in again. Their accounts show it, with a way to reconnect. */
class GoogleLoginStatus(private val preferences: PreferenceStore) {
    suspend fun isExpired(loginId: String): Boolean = loginId in preferences.get(PreferenceKeys.expiredGoogleLoginIds)

    suspend fun markExpired(loginId: String) {
        if (isExpired(loginId)) return
        StackLog.tag("GoogleSignIn").w { "A Google login has to sign in again" }
        preferences.update(PreferenceKeys.expiredGoogleLoginIds) { it + loginId }
    }

    suspend fun markValid(loginId: String) {
        if (isExpired(loginId)) preferences.update(PreferenceKeys.expiredGoogleLoginIds) { it - loginId }
    }
}
