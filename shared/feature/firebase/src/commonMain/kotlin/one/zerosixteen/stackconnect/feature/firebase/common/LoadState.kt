package one.zerosixteen.stackconnect.feature.firebase.common

import androidx.compose.runtime.Immutable

/**
 * The reading of a screen. What was read before stays on screen while [isSyncing], and also when it failed.
 *
 * @param failure why the last try failed
 */
@Immutable
data class LoadState(val isSyncing: Boolean = true, val failure: FirebaseFailure? = null) {
    /** What to show in place of the content: the login always comes first, the rest only when there is nothing else. */
    fun blocking(hasContent: Boolean): FirebaseFailure? = failure?.takeIf { !hasContent || it is FirebaseFailure.SignIn }
}
