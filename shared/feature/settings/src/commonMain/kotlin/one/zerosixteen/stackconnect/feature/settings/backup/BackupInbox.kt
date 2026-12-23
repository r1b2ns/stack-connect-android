package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.files.ChosenFile
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.BackupImportRoute
import one.zerosixteen.stackconnect.core.navigation.BackupSource
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.backup_import_unavailable_message
import one.zerosixteen.stackconnect.core.resources.backup_import_unavailable_title
import one.zerosixteen.stackconnect.core.resources.file
import one.zerosixteen.stackconnect.core.resources.override
import org.jetbrains.compose.resources.stringResource

/** A backup that another app gave. It waits here until the app is unlocked, then the import takes it. */
class BackupInbox {
    private val current = MutableStateFlow<ChosenFile?>(null)
    val waiting: StateFlow<ChosenFile?> = current.asStateFlow()

    /** An import is on screen: it takes the file itself. */
    internal var isImporting = false

    /** Only the last one: nobody imports two at once. */
    fun put(file: ChosenFile) {
        current.value = file
    }

    /** Gives the file once. */
    fun take(): ChosenFile? = current.getAndUpdate { null }
}

/** Opens the import for a file of another app, or says that this version has no backups. */
internal class BackupFileOpener(private val inbox: BackupInbox, private val flags: FeatureFlags) : AppOverlay {
    @Composable
    override fun Content(navigator: Navigator) {
        val waiting by inbox.waiting.collectAsStateWithLifecycle()
        var isRefused by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(waiting) {
            when {
                waiting == null || inbox.isImporting -> {}

                flags.isEnabled(FeatureFlag.FULL_BACKUP) -> {
                    navigator.open(BackupImportRoute(BackupSource.OPEN_FILE))
                }

                else -> {
                    inbox.take()
                    isRefused = true
                }
            }
        }
        if (isRefused) {
            StackErrorDialog(
                stringResource(Res.string.backup_import_unavailable_title),
                stringResource(Res.string.backup_import_unavailable_message),
                { isRefused = false },
            )
        }
    }
}
