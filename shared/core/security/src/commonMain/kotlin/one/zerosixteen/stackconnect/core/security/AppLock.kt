package one.zerosixteen.stackconnect.core.security

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.turn_off_the_app_lock
import one.zerosixteen.stackconnect.core.resources.turn_on_the_app_lock
import one.zerosixteen.stackconnect.core.resources.unlock_stackconnect
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Time since the device started, its sleep included. Changing the clock of the device does not move it. */
fun interface ElapsedTime {
    fun now(): Duration
}

/** @param isLoaded `false` until the setting was read. The app counts as locked meanwhile, and shows nothing. */
data class AppLockStatus(
    val isLoaded: Boolean = false,
    val isEnabled: Boolean = false,
    val interval: AppLockInterval = AppLockInterval.IMMEDIATELY,
    val isLocked: Boolean = true,
)

/** What a screen that shows a stored secret gets. */
enum class SecretAccess {
    GRANTED,

    /** Cancelled or not recognized: the secret stays hidden. */
    DENIED,

    /** Secrets are never shown on a device without a screen lock: say why. */
    NO_SCREEN_LOCK,
}

/**
 * Keeps the app behind the owner of the device: from the start of every process, and again after enough time away.
 * One per process. Every prompt of the app goes through it, one at a time.
 */
class AppLock(
    private val preferences: PreferenceStore,
    private val authenticator: OwnerAuthenticator,
    private val elapsed: ElapsedTime,
    private val scope: CoroutineScope,
    private val promptsAutomatically: Boolean = true,
) {
    private val log = StackLog.tag("AppLock")
    private val current = MutableStateFlow(AppLockStatus())
    private val away = MutableStateFlow(Away())

    /** @param leftAt when the app went to the background, `null` while it is in front. */
    private data class Away(
        val leftAt: Duration? = null,
        val hasLeftUnderPrompt: Boolean = false,
        val isPrompting: Boolean = false,
        val isUnderSystemScreen: Boolean = false,
        val hasPrompted: Boolean = false,
    )

    val status: StateFlow<AppLockStatus> = current.asStateFlow()
    val isLocked: StateFlow<Boolean> = current.map { it.isLocked }.stateIn(scope, SharingStarted.Eagerly, true)

    /** Whether the device has a screen lock, without which the lock cannot be turned on. */
    val isAvailable: Boolean get() = authenticator.isAvailable

    /** Whether the prompt of the system is open. */
    val isPrompting: Boolean get() = away.value.isPrompting

    init {
        scope.launch {
            combine(
                preferences.observe(PreferenceKeys.appLockEnabled),
                preferences.observe(PreferenceKeys.appLockInterval),
            ) { isEnabled, seconds -> isEnabled to AppLockInterval.fromSeconds(seconds) }
                .collect { (isEnabled, interval) ->
                    current.update {
                        // Turned on just now, by its owner: open until the app next leaves the screen.
                        val isLocked = isEnabled && (it.isLocked || !it.isLoaded)
                        AppLockStatus(isLoaded = true, isEnabled, interval, isLocked)
                    }
                }
        }
    }

    // What the platform tells

    fun onBackground() {
        val now = elapsed.now()
        away.update { it.copy(leftAt = now, hasLeftUnderPrompt = it.isPrompting) }
        if (away.value.run { !isPrompting && !isUnderSystemScreen }) lockIfAway(Duration.ZERO)
    }

    fun onForeground() {
        val before = away.value
        away.update { it.copy(leftAt = null, hasLeftUnderPrompt = false, isUnderSystemScreen = false) }
        val leftAt = before.leftAt ?: return
        // The prompt itself can cover the app and take it off the screen. One left open for long is no reason to stay open.
        val isExpected = before.hasLeftUnderPrompt || before.isUnderSystemScreen
        lockIfAway(elapsed.now() - leftAt, atLeast = if (isExpected) SYSTEM_SCREEN_GRACE else Duration.ZERO)
    }

    /**
     * Call before the app opens a file or photo picker, which takes it off the screen: choosing a file is not leaving.
     * A picker left open for longer than a few minutes locks all the same.
     */
    fun onSystemScreenOpened() = away.update { it.copy(isUnderSystemScreen = true) }

    /** Call with the result of the picker. Some never take the app off the screen. */
    fun onSystemScreenClosed() = away.update { it.copy(isUnderSystemScreen = false) }

    private fun lockIfAway(time: Duration, atLeast: Duration = Duration.ZERO) {
        val wasLocked = current.value.isLocked
        current.update { if (it.isEnabled && time >= maxOf(it.interval.duration, atLeast)) it.copy(isLocked = true) else it }
        if (!wasLocked && current.value.isLocked) {
            // A new lock asks once by itself.
            away.update { it.copy(hasPrompted = false) }
            log.i { "Locked" }
        }
    }

    // What the lock screen does

    /** Asks the owner and opens the app. It survives the lock screen being drawn anew. */
    fun requestUnlock() {
        scope.launch { unlock() }
    }

    /** The prompt that comes by itself, once for each lock: one that was cancelled does not come back. */
    fun requestUnlockOnce() {
        if (!promptsAutomatically || !current.value.isLocked || !authenticator.isAvailable) return
        if (away.value.run { hasPrompted || isPrompting }) return
        away.update { it.copy(hasPrompted = true) }
        requestUnlock()
    }

    suspend fun unlock(): OwnerCheck {
        if (!current.value.isLocked) return OwnerCheck.SUCCESS
        val check = askOwner(UiText.of(Res.string.unlock_stackconnect))
        if (check == OwnerCheck.SUCCESS) log.i { "Unlocked" }
        return check
    }

    fun openScreenLockSettings() = authenticator.openScreenLockSettings()

    // What the settings and the secrets use

    /** Changes the setting once the owner confirmed it. Without a screen lock it cannot be turned on. */
    suspend fun setEnabled(isEnabled: Boolean): OwnerCheck {
        val reason = if (isEnabled) Res.string.turn_on_the_app_lock else Res.string.turn_off_the_app_lock
        val check = askOwner(UiText.of(reason))
        if (check == OwnerCheck.SUCCESS) preferences.set(PreferenceKeys.appLockEnabled, isEnabled)
        return check
    }

    suspend fun setInterval(interval: AppLockInterval) = preferences.set(PreferenceKeys.appLockInterval, interval.seconds)

    /** Before a stored credential is shown or copied. */
    suspend fun requestSecretAccess(reason: UiText): SecretAccess = when {
        !authenticator.isAvailable -> SecretAccess.NO_SCREEN_LOCK
        askOwner(reason) == OwnerCheck.SUCCESS -> SecretAccess.GRANTED
        else -> SecretAccess.DENIED
    }

    private suspend fun askOwner(reason: UiText): OwnerCheck {
        if (!authenticator.isAvailable) return OwnerCheck.FAILED
        val before = away.value
        if (before.isPrompting || !away.compareAndSet(before, before.copy(isPrompting = true))) return OwnerCheck.CANCELLED
        var check = OwnerCheck.CANCELLED
        try {
            check = authenticator.authenticate(reason)
        } finally {
            withContext(NonCancellable) { onPromptEnded(check) }
        }
        return check
    }

    private fun onPromptEnded(check: OwnerCheck) {
        val isOwner = check == OwnerCheck.SUCCESS
        // The owner was here a moment ago: coming back from under the prompt is not a return.
        away.update { it.copy(isPrompting = false, leftAt = if (isOwner) null else it.leftAt) }
        // Also when the app locked under a prompt that was left open: its answer is as good as that of the lock screen.
        if (isOwner) current.update { it.copy(isLocked = false) }
        if (away.value.leftAt == null) return
        // Either the app is about to come back from under the prompt, or the user left it from there.
        scope.launch {
            delay(RETURN_TIME)
            val leftAt = away.value.leftAt ?: return@launch
            away.update { it.copy(hasLeftUnderPrompt = false) }
            lockIfAway(elapsed.now() - leftAt)
        }
    }

    private companion object {
        val SYSTEM_SCREEN_GRACE = 5.minutes
        val RETURN_TIME = 1.seconds
    }
}
