package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.cancel
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActivityCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDiscardDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account_wizard_step_review
import one.zerosixteen.stackconnect.core.resources.add_account
import one.zerosixteen.stackconnect.core.resources.android_account_gone
import one.zerosixteen.stackconnect.core.resources.android_open_the_page
import one.zerosixteen.stackconnect.core.resources.api_key_details
import one.zerosixteen.stackconnect.core.resources.apps_89dd
import one.zerosixteen.stackconnect.core.resources.apps_this_account_can_access_in_play
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.backup_export_data_projects
import one.zerosixteen.stackconnect.core.resources.cancel
import one.zerosixteen.stackconnect.core.resources.cancel_anyway
import one.zerosixteen.stackconnect.core.resources.choose_one_you_can_add_another_one_later
import one.zerosixteen.stackconnect.core.resources.choose_teams
import one.zerosixteen.stackconnect.core.resources.choose_the_apps
import one.zerosixteen.stackconnect.core.resources.choose_the_projects
import one.zerosixteen.stackconnect.core.resources.choose_the_repositories_6402
import one.zerosixteen.stackconnect.core.resources.code
import one.zerosixteen.stackconnect.core.resources.code_write_wizard_caption
import one.zerosixteen.stackconnect.core.resources.connect_account_06f2
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.continue_with_google
import one.zerosixteen.stackconnect.core.resources.credentials
import one.zerosixteen.stackconnect.core.resources.do_this_once_in_google_cloud_and_play
import one.zerosixteen.stackconnect.core.resources.dont_have_a_key_at_hand
import one.zerosixteen.stackconnect.core.resources.enter_the_code_apple_sent_to_your
import one.zerosixteen.stackconnect.core.resources.expired_import_a_new_file_of_this
import one.zerosixteen.stackconnect.core.resources.file_and_password
import one.zerosixteen.stackconnect.core.resources.how_do_you_want_to_connect
import one.zerosixteen.stackconnect.core.resources.import_account
import one.zerosixteen.stackconnect.core.resources.import_again
import one.zerosixteen.stackconnect.core.resources.import_from_another_device
import one.zerosixteen.stackconnect.core.resources.in_app_store_connect_users_and_access
import one.zerosixteen.stackconnect.core.resources.in_app_store_connect_users_and_access_a47b
import one.zerosixteen.stackconnect.core.resources.in_the_firebase_console_settings_service
import one.zerosixteen.stackconnect.core.resources.method
import one.zerosixteen.stackconnect.core.resources.new_access_token
import one.zerosixteen.stackconnect.core.resources.paste_a_new_token_for_its_repositories
import one.zerosixteen.stackconnect.core.resources.personal_access_token
import one.zerosixteen.stackconnect.core.resources.projects_this_account_can_access
import one.zerosixteen.stackconnect.core.resources.reconnect_account
import one.zerosixteen.stackconnect.core.resources.repositories_1e32
import one.zerosixteen.stackconnect.core.resources.repositories_this_token_can_read
import one.zerosixteen.stackconnect.core.resources.review_and_name
import one.zerosixteen.stackconnect.core.resources.scexport_files_are_encrypted_with_the
import one.zerosixteen.stackconnect.core.resources.service_account_key
import one.zerosixteen.stackconnect.core.resources.sign_in
import one.zerosixteen.stackconnect.core.resources.sign_in_again
import one.zerosixteen.stackconnect.core.resources.sign_in_to_app_store_connect
import one.zerosixteen.stackconnect.core.resources.sign_in_with_your_app_store_connect
import one.zerosixteen.stackconnect.core.resources.sign_in_with_your_google_account
import one.zerosixteen.stackconnect.core.resources.step_of_2263
import one.zerosixteen.stackconnect.core.resources.teams
import one.zerosixteen.stackconnect.core.resources.the_name_only_appears_in_stackconnect_so
import one.zerosixteen.stackconnect.core.resources.the_next_steps_adjust_to_the_type_you
import one.zerosixteen.stackconnect.core.resources.the_session_of_expired_use_the_same
import one.zerosixteen.stackconnect.core.resources.the_sign_in_of_expired_sign_in_with_the
import one.zerosixteen.stackconnect.core.resources.this_apple_id_belongs_to_these_app_store
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.core.resources.use_email_and_password
import one.zerosixteen.stackconnect.core.resources.use_the_email_and_password_of_the_apple
import one.zerosixteen.stackconnect.core.resources.verification_code_3ee7
import one.zerosixteen.stackconnect.core.resources.verify
import one.zerosixteen.stackconnect.core.resources.what_account_do_you_want_to_connect
import one.zerosixteen.stackconnect.core.resources.you_sign_in_on_googles_page_and_come
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.accounts.guide.ConnectionGuide
import one.zerosixteen.stackconnect.feature.accounts.guide.GuideSubject
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberSystemActions
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The wizard: a bar, how far it is, the step and what goes on to the next one. */
@Composable
internal fun WizardScreen(viewModel: WizardViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.closed.collect { onClose() } }
    StackBackHandler(onBack = viewModel::back)
    if (state.step == WizardStep.CREDENTIALS || state.step == WizardStep.CODE) ProtectedWindow()
    TrackedScreen(state.step.analytics, viewModel.viewDetails) {
        key(state.step) {
            TrackErrorShown(
                state.problem?.text?.toString(),
                AnalyticsErrorPresentation.INLINE,
                state.problem?.category ?: UNKNOWN,
            )
        }
        WizardFrame(state, WizardFrameActions(viewModel::back, viewModel::cancel, viewModel::next)) { padding ->
            when {
                state.isLoading -> StackLoading(Modifier.padding(padding))
                state.isUnavailable -> StackErrorState(stringResource(Res.string.android_account_gone), Modifier.padding(padding))
                else -> StepContent(state, viewModel, padding)
            }
        }
        WizardDialogs(state, viewModel)
    }
    state.guideIsFirst?.let { isFirst ->
        ConnectionGuide(
            GuideSubject(checkNotNull(state.kind?.provider), listOfNotNull(state.method)),
            isFirst,
            onClose = viewModel::closeGuide,
            onCancel = viewModel::close,
        )
    }
}

private val UNKNOWN = AnalyticsErrorCategory.UNKNOWN

@Composable
private fun WizardDialogs(state: WizardState, viewModel: WizardViewModel) {
    if (state.asksRescue) {
        StackConfirmDialog(
            title = stringResource(Res.string.dont_have_a_key_at_hand),
            message = stringResource(Res.string.sign_in_with_your_app_store_connect),
            confirmText = stringResource(Res.string.use_email_and_password),
            onConfirm = viewModel::acceptRescue,
            onDismiss = viewModel::declineRescue,
            dismissText = stringResource(Res.string.cancel_anyway),
        )
    }
    if (state.asksDiscard) StackDiscardDialog(onDiscard = viewModel::close, onKeepEditing = viewModel::onDialogClosed)
}

internal class WizardFrameActions(val onBack: () -> Unit = {}, val onCancel: () -> Unit = {}, val onNext: () -> Unit = {})

@Composable
internal fun WizardFrame(state: WizardState, actions: WizardFrameActions, content: @Composable (PaddingValues) -> Unit) {
    val nextText = nextText(state)
    StackScaffold(
        // Its columns are narrower than a list.
        fillsWidth = true,
        topBar = { behavior ->
            // The bar is the same in every step. Without this it stays as the content of the last one left it.
            LaunchedEffect(state.step) { behavior.state.contentOffset = 0f }
            StackTopAppBar(
                title(state),
                onBack = actions.onBack.takeIf { state.step != WizardStep.DONE },
                // Back only leaves the step here: a new key can be hard to get, so there is a way out with an offer.
                actions = listOfNotNull(
                    StackAction(stringResource(Res.string.cancel), onClick = actions.onCancel).takeIf {
                        state.canSwitchToAppleId &&
                            !state.isWorking
                    },
                ),
                scrollBehavior = behavior,
            )
        },
        bottomBar = {
            if (nextText != null && !state.isLoading && !state.isUnavailable) {
                StackFlowActions(
                    nextText,
                    actions.onNext,
                    Modifier.background(MaterialTheme.colorScheme.surface).imePadding(),
                    isPrimaryBusy = state.isWorking,
                )
            }
        },
        content = content,
    )
}

@Composable
private fun title(state: WizardState): String = when {
    state.isReconnect -> {
        stringResource(Res.string.reconnect_account)
    }

    state.kind == null || state.step == WizardStep.KIND -> {
        stringResource(Res.string.add_account)
    }

    state.kind == WizardKind.IMPORT -> {
        stringResource(Res.string.import_from_another_device)
    }

    else -> {
        state.kind.provider
            ?.style
            ?.name
            .orEmpty()
    }
}

/** `null` where a tap on a row goes on. */
@Composable
private fun nextText(state: WizardState): String? = when (state.step) {
    WizardStep.KIND, WizardStep.METHOD, WizardStep.DONE -> null

    WizardStep.CODE -> stringResource(Res.string.verify)

    WizardStep.ITEMS -> stringResource(Res.string.continue_text)

    WizardStep.REVIEW -> stringResource(if (state.kind == WizardKind.IMPORT) Res.string.import_account else Res.string.connect_account_06f2)

    WizardStep.CREDENTIALS -> stringResource(
        when {
            state.isReconnect && state.method == WizardMethod.EXPORT_FILE -> Res.string.import_again
            state.isGoogleReady -> Res.string.continue_text
            state.isReconnect && state.method != WizardMethod.ACCESS_TOKEN -> Res.string.sign_in_again
            state.method == WizardMethod.GOOGLE -> Res.string.continue_with_google
            else -> Res.string.continue_text
        },
    )
}

@Composable
private fun StepContent(state: WizardState, viewModel: WizardViewModel, padding: PaddingValues) {
    AnimatedContent(state.step, contentKey = { it }) { step ->
        when (step) {
            WizardStep.KIND -> KindStep(state, viewModel::choose, padding)

            WizardStep.METHOD -> MethodStep(state, viewModel::choose, padding)

            WizardStep.CREDENTIALS -> StepForm(state, padding) { Credentials(state, viewModel) }

            WizardStep.CODE -> StepForm(state, padding) { CodeStep(state, viewModel) }

            WizardStep.ITEMS -> ItemsStep(
                state,
                showsRenewal = (viewModel.connector as? AppleIdConnector)?.renewsOthers == true,
                viewModel::toggle,
                viewModel::toggleAll,
                padding,
            )

            WizardStep.REVIEW -> StepForm(state, padding) { ReviewStep(state, viewModel) }

            WizardStep.DONE -> state.done?.let { DoneStep(it, viewModel::finish, viewModel::addAnother, padding) }
        }
    }
}

/** How far it is, and what the step asks. */
@Composable
internal fun StepHeader(state: WizardState, modifier: Modifier = Modifier) {
    val (title, caption) = stepTexts(state)
    Column(modifier.padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        StackStepProgress(
            state.index + 1,
            state.steps.size,
            stringResource(Res.string.step_of_2263, state.index + 1, state.steps.size, shortName(state)),
        )
        StackStepHeader(stringResource(title), message = caption.asString())
    }
}

@Composable
private fun shortName(state: WizardState): String = stringResource(
    when (state.step) {
        WizardStep.KIND -> Res.string.type
        WizardStep.METHOD -> Res.string.method
        WizardStep.CREDENTIALS -> if (state.method == WizardMethod.GOOGLE) Res.string.sign_in else Res.string.credentials
        WizardStep.CODE -> Res.string.code
        WizardStep.ITEMS -> itemsTitle(state)
        WizardStep.REVIEW, WizardStep.DONE -> Res.string.account_wizard_step_review
    },
)

internal fun itemsTitle(state: WizardState): StringResource = when {
    state.method == WizardMethod.APPLE_ID -> Res.string.teams
    state.kind == WizardKind.GOOGLE_PLAY -> Res.string.apps_89dd
    state.kind == WizardKind.FIREBASE -> Res.string.backup_export_data_projects
    else -> Res.string.repositories_1e32
}

private fun stepTexts(state: WizardState): Pair<StringResource, UiText> = when (state.step) {
    WizardStep.KIND -> {
        Res.string.what_account_do_you_want_to_connect to UiText.of(Res.string.the_next_steps_adjust_to_the_type_you)
    }

    WizardStep.METHOD -> {
        Res.string.how_do_you_want_to_connect to UiText.of(Res.string.choose_one_you_can_add_another_one_later)
    }

    WizardStep.CREDENTIALS -> {
        state.reconnecting?.let { reconnectTexts(state, it.name) } ?: credentialTexts(state)
    }

    WizardStep.CODE -> {
        Res.string.verification_code_3ee7 to UiText.of(Res.string.enter_the_code_apple_sent_to_your)
    }

    WizardStep.ITEMS -> {
        when {
            state.method == WizardMethod.APPLE_ID -> {
                Res.string.choose_teams to UiText.of(Res.string.this_apple_id_belongs_to_these_app_store)
            }

            state.kind == WizardKind.GOOGLE_PLAY -> {
                Res.string.choose_the_apps to UiText.of(Res.string.apps_this_account_can_access_in_play)
            }

            state.kind == WizardKind.FIREBASE -> {
                Res.string.choose_the_projects to UiText.of(Res.string.projects_this_account_can_access)
            }

            else -> {
                Res.string.choose_the_repositories_6402 to UiText.of(Res.string.repositories_this_token_can_read)
            }
        }
    }

    WizardStep.REVIEW, WizardStep.DONE -> {
        Res.string.review_and_name to UiText.of(Res.string.the_name_only_appears_in_stackconnect_so)
    }
}

private fun credentialTexts(state: WizardState): Pair<StringResource, UiText> = when (state.method) {
    WizardMethod.APPLE_ID -> {
        Res.string.sign_in_to_app_store_connect to UiText.of(Res.string.use_the_email_and_password_of_the_apple)
    }

    WizardMethod.INDIVIDUAL_KEY -> {
        Res.string.api_key_details to UiText.of(Res.string.in_app_store_connect_users_and_access_a47b)
    }

    WizardMethod.GOOGLE -> {
        Res.string.sign_in_with_your_google_account to UiText.of(Res.string.you_sign_in_on_googles_page_and_come)
    }

    WizardMethod.SERVICE_ACCOUNT -> {
        Res.string.service_account_key to UiText.of(
            if (state.kind == WizardKind.FIREBASE) {
                Res.string.in_the_firebase_console_settings_service
            } else {
                Res.string.do_this_once_in_google_cloud_and_play
            },
        )
    }

    WizardMethod.EXPORT_FILE -> {
        Res.string.file_and_password to UiText.of(Res.string.scexport_files_are_encrypted_with_the)
    }

    WizardMethod.ACCESS_TOKEN -> {
        Res.string.personal_access_token to UiText.of(Res.string.code_write_wizard_caption)
    }

    WizardMethod.TEAM_KEY, null -> {
        Res.string.api_key_details to UiText.of(Res.string.in_app_store_connect_users_and_access)
    }
}

private fun reconnectTexts(state: WizardState, name: String): Pair<StringResource, UiText> = when (state.method) {
    WizardMethod.ACCESS_TOKEN -> {
        Res.string.new_access_token to UiText.of(Res.string.paste_a_new_token_for_its_repositories, name)
    }

    WizardMethod.EXPORT_FILE -> {
        Res.string.import_again to UiText.of(Res.string.expired_import_a_new_file_of_this, name)
    }

    WizardMethod.GOOGLE -> {
        Res.string.sign_in_again to UiText.of(Res.string.the_sign_in_of_expired_sign_in_with_the, name)
    }

    else -> {
        Res.string.sign_in_again to UiText.of(Res.string.the_session_of_expired_use_the_same, name)
    }
}

/** A step to fill in. What is wrong and belongs to no field goes to the end. */
@Composable
internal fun StepForm(state: WizardState, padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    val direction = LocalLayoutDirection.current
    // The form ends above the button. Behind it, what the form scrolls to would count as visible.
    val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
    StackFormColumn(
        PaddingValues(padding.calculateStartPadding(direction), padding.calculateTopPadding(), padding.calculateEndPadding(direction)),
        Modifier.padding(bottom).consumeWindowInsets(bottom),
    ) {
        StepHeader(state)
        content()
        state.activity?.let { StackActivityCard(it.asString()) }
        state.problem?.takeIf { it.field == null }?.let { ProblemCard(it) }
    }
}

@Composable
private fun ProblemCard(problem: WizardProblem) {
    val system = rememberSystemActions()
    // It is after the instructions, which are often longer than the screen.
    val position = remember { BringIntoViewRequester() }
    LaunchedEffect(problem) {
        // The form is only as long as the card makes it after the next frame.
        withFrameNanos { }
        position.bringIntoView()
    }
    StackMessageCard(
        problem.text.asString(),
        Modifier.bringIntoViewRequester(position),
        tone = StatusTone.ERROR,
        actions = problem.link?.let { link ->
            { StackExternalLink(stringResource(Res.string.android_open_the_page), { system.openLink(link) }) }
        },
    )
}

/** While the wizard works its fields are off, and lose the focus. It goes back to the one to correct. */
@Composable
internal fun Modifier.focusedWhenRefused(state: WizardState, field: WizardField): Modifier {
    val focus = remember { FocusRequester() }
    val isRefused = !state.isWorking && state.problem?.field == field
    LaunchedEffect(isRefused, state.problem) { if (isRefused) focus.requestFocus() }
    return focusRequester(focus)
}

internal fun WizardState.errorOf(vararg fields: WizardField): UiText? = problem?.takeIf { it.field in fields }?.text
