package one.zerosixteen.stackconnect.core.security

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Biometric.Fallback
import androidx.biometric.AuthenticationRequest.Biometric.Strength
import androidx.biometric.AuthenticationResult
import androidx.biometric.AuthenticationResultLauncher
import androidx.biometric.BiometricPrompt
import androidx.biometric.registerForAuthenticationResult
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.resolve

/** The prompt of the system, with the PIN, pattern or password as the way out. It needs an activity: see [attach]. */
class AndroidOwnerAuthenticator(private val context: Context, private val main: CoroutineDispatcher) : OwnerAuthenticator {
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private var launcher: AuthenticationResultLauncher? = null
    private var answer: CompletableDeferred<OwnerCheck>? = null

    override val isAvailable: Boolean get() = keyguard.isDeviceSecure

    /** Call in `onCreate`. A prompt that is open when the activity is made anew answers to the new one. */
    fun attach(activity: ComponentActivity) {
        val attached = activity.registerForAuthenticationResult { result -> answer?.complete(result.check) }
        launcher = attached
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    if (activity.isChangingConfigurations || launcher !== attached) return
                    launcher = null
                    answer?.complete(OwnerCheck.CANCELLED)
                }
            },
        )
    }

    override suspend fun authenticate(reason: UiText): OwnerCheck = withContext(main) {
        val prompt = launcher ?: return@withContext OwnerCheck.FAILED
        val title = reason.resolve()
        val waiting = CompletableDeferred<OwnerCheck>()
        answer = waiting
        prompt.launch(
            AuthenticationRequest.biometricRequest(title, Fallback.DeviceCredential) {
                // Android 9 and 10 do not take a strong biometry together with the PIN.
                setMinStrength(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Strength.Class3() else Strength.Class2)
                setIsConfirmationRequired(false)
            },
        )
        waiting.await().also { answer = null }
    }

    override fun openScreenLockSettings() {
        try {
            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (missing: ActivityNotFoundException) {
            StackLog.tag("AppLock").w(missing) { "The device has no security settings" }
        }
    }

    private val AuthenticationResult.check: OwnerCheck
        get() = when (error()?.errorCode) {
            null -> OwnerCheck.SUCCESS

            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
            BiometricPrompt.ERROR_CANCELED,
            -> OwnerCheck.CANCELLED

            else -> OwnerCheck.FAILED
        }
}
