package one.zerosixteen.stackconnect.feature.googleplay.writes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.ProblemDialog
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.WaitDialog
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_play_publishing
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.couldnt_change_the_release
import one.zerosixteen.stackconnect.core.resources.halt
import one.zerosixteen.stackconnect.core.resources.halt_rollout_5f5e
import one.zerosixteen.stackconnect.core.resources.new_users_on_stop_getting_users_who
import one.zerosixteen.stackconnect.core.resources.resume
import one.zerosixteen.stackconnect.core.resources.this_opens_a_play_edit_and_commits_it
import one.zerosixteen.stackconnect.core.resources.this_opens_a_play_edit_and_commits_it_bbbc
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The change a screen has open. It comes back when the system closed the app meanwhile. */
@Stable
internal class ReleaseWriteHost(initial: WriteRequest? = null) {
    var request: WriteRequest? by mutableStateOf(initial)
        private set

    fun open(request: WriteRequest) {
        this.request = request
    }

    fun close() {
        request = null
    }
}

@Composable
internal fun rememberReleaseWriteHost(): ReleaseWriteHost = rememberSaveable(
    saver = Saver(
        save = { host -> host.request?.let { Json.encodeToString(it) }.orEmpty() },
        restore = { json -> ReleaseWriteHost(json.ifEmpty { null }?.let { Json.decodeFromString<WriteRequest>(it) }) },
    ),
) { ReleaseWriteHost() }

/** What was typed, asked for when the app is about to be closed. */
private class Draft(val saved: String? = null) {
    var read: () -> String? = { null }
}

/**
 * The forms, questions and checklist of the change [host] has open, over the screen that asked for it. Nothing shows without
 * one.
 *
 * @param onDone it is made: the snackbar text.
 */
@Composable
internal fun ReleaseWrites(accountId: String, packageName: String, host: ReleaseWriteHost, onDone: (UiText) -> Unit) {
    val request = host.request ?: return
    key(request) {
        ScreenScope {
            val draft = rememberSaveable(saver = Saver({ it.read() }, { Draft(it) })) { Draft() }
            val viewModel = koinViewModel<ReleaseWriteViewModel> { parametersOf(WriteTask(accountId, packageName, request, draft.saved)) }
            draft.read = viewModel::save
            val state by viewModel.state.collectAsStateWithLifecycle()
            val isSending by viewModel.isWriting.collectAsStateWithLifecycle()
            LaunchedEffect(state.done) {
                state.done?.let {
                    host.close()
                    onDone(it)
                }
            }
            if (state.isReady && state.done == null) WriteSteps(request, state, viewModel, host)
            if (isSending) WaitDialog(stringResource(Res.string.android_play_publishing))
        }
    }
}

@Composable
private fun WriteSteps(request: WriteRequest, state: ReleaseWriteState, viewModel: ReleaseWriteViewModel, host: ReleaseWriteHost) {
    val cancel = {
        viewModel.tap(AnalyticsButton.CANCEL)
        host.close()
    }
    when (request) {
        is WriteRequest.Halt, is WriteRequest.Resume -> {
            ReleaseQuestion(state, isHalt = request is WriteRequest.Halt, viewModel::publish, host::close, viewModel::tap)
            return
        }

        is WriteRequest.Rollout -> {
            if (state.step == WriteStep.FORM) {
                TrackedScreen(viewModel.screen) {
                    RolloutSheet(
                        state,
                        RolloutActions(
                            viewModel::setRollout,
                            viewModel::reviewRollout,
                            onHalt = {
                                viewModel.tap(AnalyticsButton.HALT_ROLLOUT)
                                host.open(WriteRequest.Halt(request.track, request.versionCodes))
                            },
                            onResume = {
                                viewModel.tap(AnalyticsButton.RESUME_ROLLOUT)
                                host.open(WriteRequest.Resume(request.track, request.versionCodes))
                            },
                        ),
                        cancel,
                    )
                }
            }
        }

        is WriteRequest.NewRelease, is WriteRequest.Promote -> {
            TrackedScreen(viewModel.screen) {
                val actions = ReleaseFormActions(
                    viewModel::selectTrack,
                    viewModel::setForm,
                    viewModel::openBundles,
                    viewModel::reviewForm,
                    cancel,
                )
                ReleaseFormDialog(state, viewModel.name, isPromotion = request is WriteRequest.Promote, viewModel.hasChanges(), actions)
            }
        }

        is WriteRequest.SetRollout, is WriteRequest.Complete, is WriteRequest.Metadata -> {}
    }
    val back = { if (!viewModel.back()) cancel() }
    when (state.step) {
        WriteStep.FORM -> {}

        WriteStep.BUNDLES -> {
            TrackedScreen(AnalyticsScreen.GOOGLE_PLAY_BUNDLE_PICKER) {
                BundlePicker(
                    state.bundles,
                    state.form.versionCodes.singleOrNull(),
                    viewModel::pickBundle,
                    {
                        viewModel.tap(AnalyticsButton.TRY_AGAIN, AnalyticsScreen.GOOGLE_PLAY_BUNDLE_PICKER)
                        viewModel.loadBundles()
                    },
                    back,
                )
            }
        }

        WriteStep.CHECKLIST -> {
            TrackedScreen(AnalyticsScreen.GOOGLE_PLAY_REVIEW_CHECKLIST) {
                ReviewChecklist(
                    state,
                    isNested = request.hasForm,
                    viewModel::setOptions,
                    onPublish = {
                        viewModel.tap(AnalyticsButton.PUBLISH, AnalyticsScreen.GOOGLE_PLAY_REVIEW_CHECKLIST)
                        viewModel.publish()
                    },
                    onTap = { viewModel.tap(it, AnalyticsScreen.GOOGLE_PLAY_REVIEW_CHECKLIST) },
                    onClose = back,
                )
            }
        }
    }
}

/** Halts or resumes. What happens to people who have the release is in the question. */
@Composable
private fun ReleaseQuestion(
    state: ReleaseWriteState,
    isHalt: Boolean,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
    onTap: (AnalyticsButton) -> Unit,
) {
    val failure = state.failure
    if (failure != null) {
        ProblemDialog(failure.toProblem(UiText.of(Res.string.couldnt_change_the_release)), onClose, onTap)
        return
    }
    val warning = if (state.isGoogleLogin) {
        Res.string.this_opens_a_play_edit_and_commits_it
    } else {
        Res.string.this_opens_a_play_edit_and_commits_it_bbbc
    }
    StackConfirmDialog(
        title = state.question?.asString().orEmpty(),
        message = "${state.summary?.asString().orEmpty()}\n\n${stringResource(warning)}",
        confirmText = stringResource(if (isHalt) Res.string.halt else Res.string.resume),
        onConfirm = onConfirm,
        onDismiss = onClose,
        isDestructive = isHalt,
    )
}

@StackScreenPreview
@Composable
private fun HaltPreview() = PreviewTheme {
    ReleaseQuestion(
        ReleaseWriteState(
            question = UiText.of(Res.string.halt_rollout_5f5e),
            summary = UiText.of(Res.string.new_users_on_stop_getting_users_who, "Production", "4.2.0"),
        ),
        isHalt = true,
        {},
        {},
        {},
    )
}
