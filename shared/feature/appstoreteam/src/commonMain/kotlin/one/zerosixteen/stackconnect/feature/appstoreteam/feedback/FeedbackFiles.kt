package one.zerosixteen.stackconnect.feature.appstoreteam.feedback

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileSaver
import one.zerosixteen.stackconnect.core.appstoreui.rememberFileSharing
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_feedback
import one.zerosixteen.stackconnect.core.resources.this_feedback_will_be_deleted_from_app
import org.jetbrains.compose.resources.stringResource

/** Gives each file that is ready to another app, or keeps it where the user says. */
@Composable
internal fun FeedbackFiles(exports: Flow<Export>, onSaved: (Boolean) -> Unit) {
    val share = ExportType.entries.associateWith { rememberFileSharing(it.mime) }
    val save = ExportType.entries.associateWith { rememberFileSaver(it.mime, onSaved) }
    val onReady by rememberUpdatedState { export: Export ->
        // A computer has no share sheet.
        val target = share[export.type]?.takeIf { !export.saves } ?: save.getValue(export.type)
        target(export.file)
    }
    LaunchedEffect(exports) { exports.collect { onReady(it) } }
}

@Composable
internal fun DeleteFeedbackDialog(work: FeedbackWork, onConfirm: () -> Unit, onClose: () -> Unit) {
    if (work.prompt == null) return
    StackConfirmDialog(
        stringResource(Res.string.delete_feedback),
        stringResource(Res.string.this_feedback_will_be_deleted_from_app),
        stringResource(Res.string.delete),
        onConfirm,
        onClose,
        isDestructive = true,
    )
}
