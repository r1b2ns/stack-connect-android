package one.zerosixteen.stackconnect.feature.shell.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_no_screen_lock_message
import one.zerosixteen.stackconnect.core.resources.open_settings
import one.zerosixteen.stackconnect.core.resources.stackconnect_is_locked
import one.zerosixteen.stackconnect.core.resources.unlock
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.AppLockStatus
import one.zerosixteen.stackconnect.core.security.rememberSendToBackground
import org.jetbrains.compose.resources.stringResource

/**
 * The app, or the lock screen over it. A process that starts locked does not build [content] at all until it is
 * unlocked. Later the content stays as it is under the lock, open sheets included.
 */
@Composable
internal fun AppLockGate(lock: AppLock, content: @Composable () -> Unit) {
    val status by lock.status.collectAsStateWithLifecycle()
    val screen = @Composable {
        LockScreen(
            isScreenLockSet = { lock.isAvailable },
            onUnlockOnce = lock::requestUnlockOnce,
            onUnlock = lock::requestUnlock,
            onOpenSettings = lock::openScreenLockSettings,
        )
    }
    AppLockGate(status, { lock.isPrompting }, screen, content)
}

/** @param isPrompting whether the prompt of the system lies over the app at the moment. */
@Composable
internal fun AppLockGate(
    status: AppLockStatus,
    isPrompting: () -> Boolean,
    lockScreen: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    var wasOpen by remember { mutableStateOf(!status.isLocked) }
    SideEffect { if (!status.isLocked) wasOpen = true }
    if (wasOpen || !status.isLocked) {
        // The window below is not drawn either: a dialog takes a frame to appear.
        Box(Modifier.drawWithContent { if (!status.isLocked) drawContent() }) { content() }
    } else {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            if (status.isLoaded) TrackedScreen(AnalyticsScreen.APP_LOCK) { lockScreen() }
        }
    }
    if (wasOpen && status.isLocked) TrackedScreen(AnalyticsScreen.APP_LOCK) { LockCover(isPrompting, lockScreen) }
}

/** A window of its own, because the dialogs and the sheets of the app are windows too: the last one opened is on top. */
@Composable
private fun LockCover(isPrompting: () -> Boolean, lockScreen: @Composable () -> Unit) {
    val sendToBackground = rememberSendToBackground()
    val keyboard = LocalSoftwareKeyboardController.current
    var generation by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { keyboard?.hide() }
    key(generation) {
        StackCover(onBack = { sendToBackground?.invoke() }, title = stringResource(Res.string.stackconnect_is_locked)) {
            val window = LocalWindowInfo.current
            // A dialog that opens while the app is locked would lie above: open again, over it.
            LaunchedEffect(window) {
                var hadFocus = false
                snapshotFlow { window.isWindowFocused }.collect { isFocused ->
                    if (hadFocus && !isFocused && !isPrompting()) generation++
                    hadFocus = isFocused
                }
            }
            lockScreen()
        }
    }
}

@Composable
internal fun LockScreen(isScreenLockSet: () -> Boolean, onUnlockOnce: () -> Unit, onUnlock: () -> Unit, onOpenSettings: () -> Unit) {
    var hasScreenLock by remember { mutableStateOf(isScreenLockSet()) }
    // Also when the user comes back from setting one.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasScreenLock = isScreenLockSet()
        onUnlockOnce()
    }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(screenMargin()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                StackIconTile(StackIcons.Smartphone, MaterialTheme.colorScheme.primary, size = 88.dp)
                Text(APP_NAME, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(Res.string.stackconnect_is_locked),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                if (!hasScreenLock) {
                    Text(
                        stringResource(Res.string.android_no_screen_lock_message),
                        Modifier.widthIn(max = 400.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            val button = Modifier.padding(top = Spacing.xl).widthIn(max = 320.dp).fillMaxWidth()
            if (hasScreenLock) {
                StackButton(stringResource(Res.string.unlock), onUnlock, button, size = ButtonSize.MEDIUM, icon = StackIcons.Fingerprint)
            } else {
                StackButton(stringResource(Res.string.open_settings), onOpenSettings, button, size = ButtonSize.MEDIUM)
            }
        }
    }
}

private const val APP_NAME = "StackConnect"

@StackScreenPreview
@Composable
private fun LockScreenPreview() = PreviewTheme { LockScreen({ true }, {}, {}, {}) }

@StackScreenPreview
@Composable
private fun LockScreenWithoutScreenLockPreview() = PreviewTheme { LockScreen({ false }, {}, {}, {}) }
