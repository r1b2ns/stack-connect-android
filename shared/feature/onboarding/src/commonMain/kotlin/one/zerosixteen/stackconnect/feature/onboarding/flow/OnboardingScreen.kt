package one.zerosixteen.stackconnect.feature.onboarding.flow

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackPageDots
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepProgress
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_turn_on_app_lock
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.build_one_myself
import one.zerosixteen.stackconnect.core.resources.connect_an_account
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.couldnt_create_the_project_try_again
import one.zerosixteen.stackconnect.core.resources.create_a_project
import one.zerosixteen.stackconnect.core.resources.create_another_project
import one.zerosixteen.stackconnect.core.resources.create_project
import one.zerosixteen.stackconnect.core.resources.get_started
import one.zerosixteen.stackconnect.core.resources.go_to_home
import one.zerosixteen.stackconnect.core.resources.items
import one.zerosixteen.stackconnect.core.resources.maybe_later
import one.zerosixteen.stackconnect.core.resources.next
import one.zerosixteen.stackconnect.core.resources.next_928a
import one.zerosixteen.stackconnect.core.resources.not_now
import one.zerosixteen.stackconnect.core.resources.onboarding_project_items_done
import one.zerosixteen.stackconnect.core.resources.onboarding_welcome_restore_backup
import one.zerosixteen.stackconnect.core.resources.pick_at_least_one_item
import one.zerosixteen.stackconnect.core.resources.progress_step_of
import one.zerosixteen.stackconnect.core.resources.skip
import one.zerosixteen.stackconnect.core.resources.syncing_your_accounts
import one.zerosixteen.stackconnect.core.resources.your_accounts_are_still_syncing
import one.zerosixteen.stackconnect.core.sync.data.ProjectSuggestion
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal class OnboardingFields(
    val name: TextFieldState = TextFieldState(),
    val description: TextFieldState = TextFieldState(),
    val search: TextFieldState = TextFieldState(),
)

internal class OnboardingActions(
    val onPrimary: () -> Unit = {},
    val onSecondary: () -> Unit = {},
    val onSkip: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onSwipe: (page: Int) -> Unit = {},
    val onProfile: (OnboardingProfile) -> Unit = {},
    val onConnect: (ProviderType) -> Unit = {},
    val onRetry: (accountId: String) -> Unit = {},
    val onSuggestion: (ProjectSuggestion) -> Unit = {},
    val onNameChanged: () -> Unit = {},
    val onColor: (StackProjectColor) -> Unit = {},
    val onItem: (StackProjectItem) -> Unit = {},
    val onGroup: (ItemGroup) -> Unit = {},
    val onCompany: (Company, isOn: Boolean) -> Unit = { _, _ -> },
)

/** One screen whose content changes with the step: a slim bar, the step, and its buttons. */
@Composable
internal fun OnboardingScreen(state: OnboardingUiState, fields: OnboardingFields, actions: OnboardingActions) = Column(
    Modifier
        .fillMaxSize()
        .imePadding()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    OnboardingBar(state, actions)
    AnimatedContent(
        state.step,
        Modifier.weight(1f).widthIn(max = Sizes.maxContentWidth).fillMaxWidth(),
        // The welcome pages move in their pager.
        contentKey = { if (it is OnboardingStep.Welcome) "welcome" else it },
        transitionSpec = {
            val direction = if (initialState.order <= targetState.order) 1 else -1
            (fadeIn() + slideInHorizontally { it * direction / SLIDE }) togetherWith
                (fadeOut() + slideOutHorizontally { -it * direction / SLIDE })
        },
        label = "step",
    ) { step ->
        when (step) {
            is OnboardingStep.Welcome -> WelcomeStep(step.page, state, actions.onSwipe)

            OnboardingStep.Profile -> ProfileStep(state.profile, actions.onProfile)

            is OnboardingStep.Connect -> ConnectStep(step, state, actions)

            OnboardingStep.Projects -> ProjectsStep(state)

            OnboardingStep.Suggestions -> SuggestionsStep(state.suggestions, actions.onSuggestion)

            OnboardingStep.Name -> NameStep(state, fields.name, actions)

            OnboardingStep.Items -> ItemsStep(state, actions)

            is OnboardingStep.GroupItems -> GroupItemsStep(step.group, state, fields.search, actions)

            OnboardingStep.Review -> ReviewStep(state, fields, actions.onNameChanged)

            OnboardingStep.Created -> CreatedStep(state.createdProjects)

            OnboardingStep.AppLock -> AppLockStep(state)

            // Its pages have a screen of their own.
            OnboardingStep.Push -> Unit
        }
    }
    OnboardingButtons(state, actions)
}

private val OnboardingStep.order: Int
    get() = when (this) {
        is OnboardingStep.Welcome -> 0
        OnboardingStep.Profile -> 1
        is OnboardingStep.Connect -> 2 + OnboardingStep.categories.indexOf(category)
        OnboardingStep.Projects -> 10
        OnboardingStep.Suggestions -> 11
        OnboardingStep.Name -> 12
        OnboardingStep.Items -> 13
        is OnboardingStep.GroupItems -> 14
        OnboardingStep.Review -> 15
        OnboardingStep.Created -> 16
        OnboardingStep.Push -> 17
        OnboardingStep.AppLock -> 18
    }

@Composable
private fun OnboardingBar(state: OnboardingUiState, actions: OnboardingActions) = Row(
    Modifier.fillMaxWidth().heightIn(min = BAR).padding(horizontal = Spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    if (state.previous != null) {
        StackIconButton(StackIcons.ArrowBack, stringResource(Res.string.back), actions.onBack)
    } else {
        Spacer(Modifier.width(Sizes.minTarget))
    }
    val progress = state.progress
    if (progress == null) {
        Spacer(Modifier.weight(1f))
    } else {
        val total = state.progressSteps.size
        StackStepProgress(progress + 1, total, stringResource(Res.string.progress_step_of, progress + 1, total), Modifier.weight(1f))
    }
    if (state.step == OnboardingStep.Created) {
        Spacer(Modifier.width(Sizes.minTarget))
    } else {
        StackButton(stringResource(Res.string.skip), actions.onSkip, emphasis = ButtonEmphasis.TEXT, enabled = state.canSkip)
    }
}

@Composable
private fun OnboardingButtons(state: OnboardingUiState, actions: OnboardingActions) {
    val secondary = state.secondaryText
    val step = state.step
    val isSkipping = step is OnboardingStep.Connect && state.accountsOf(step.category).isEmpty()
    StackFlowActions(
        state.primaryText,
        actions.onPrimary,
        isPrimaryBusy = state.isLoadingItems || state.isCreating || state.isAskingOwner || state.isEnding,
        isPrimaryEnabled = state.isPrimaryEnabled,
        secondaryText = secondary,
        onSecondary = actions.onSecondary.takeIf { secondary != null && state.isSecondaryEnabled },
        primaryEmphasis = if (isSkipping) ButtonEmphasis.OUTLINED else ButtonEmphasis.FILLED,
        accessory = accessory(state),
    )
}

@Composable
private fun accessory(state: OnboardingUiState): (@Composable () -> Unit)? {
    val step = state.step
    return when {
        step is OnboardingStep.Welcome -> {
            { StackPageDots(step.page - 1, OnboardingStep.WELCOME_PAGES) }
        }

        state.isLocked -> {
            {
                val text = stringResource(Res.string.your_accounts_are_still_syncing)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StackProgress(text, size = Sizes.iconSmall)
                    Text(
                        text,
                        Modifier.clearAndSetSemantics { },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        state.hasFailedToCreate -> {
            { StackInlineError(stringResource(Res.string.couldnt_create_the_project_try_again)) }
        }

        else -> {
            null
        }
    }
}

private val OnboardingUiState.primaryText: String
    @Composable
    get() = when (step) {
        is OnboardingStep.Welcome -> {
            stringResource(if (step.page == OnboardingStep.WELCOME_PAGES) Res.string.get_started else Res.string.next)
        }

        OnboardingStep.Profile, OnboardingStep.Push -> {
            stringResource(Res.string.continue_text)
        }

        is OnboardingStep.Connect -> {
            stringResource(if (accountsOf(step.category).isEmpty()) Res.string.not_now else Res.string.continue_text)
        }

        OnboardingStep.Projects -> {
            when {
                restoredProjects.isNotEmpty() -> stringResource(Res.string.continue_text)
                accounts.isEmpty() -> stringResource(Res.string.go_to_home)
                isSyncingNewAccount -> stringResource(Res.string.syncing_your_accounts)
                else -> stringResource(Res.string.create_a_project)
            }
        }

        OnboardingStep.Suggestions -> {
            stringResource(Res.string.build_one_myself)
        }

        OnboardingStep.Name -> {
            stringResource(Res.string.next)
        }

        OnboardingStep.Items -> {
            if (draft.items.isEmpty()) {
                stringResource(Res.string.pick_at_least_one_item)
            } else {
                stringResource(Res.string.next_928a, itemCount(draft.items.size))
            }
        }

        is OnboardingStep.GroupItems -> {
            stringResource(Res.string.onboarding_project_items_done)
        }

        OnboardingStep.Review -> {
            stringResource(Res.string.create_project)
        }

        OnboardingStep.Created -> {
            stringResource(Res.string.go_to_home)
        }

        OnboardingStep.AppLock -> {
            stringResource(Res.string.android_turn_on_app_lock)
        }
    }

private val OnboardingUiState.secondaryText: String?
    @Composable
    get() = when (step) {
        OnboardingStep.Welcome(1) -> {
            stringResource(Res.string.onboarding_welcome_restore_backup).takeIf { offersRestore }
        }

        OnboardingStep.Projects -> {
            when {
                restoredProjects.isNotEmpty() -> stringResource(Res.string.create_another_project)
                accounts.isEmpty() -> stringResource(Res.string.connect_an_account)
                else -> stringResource(Res.string.maybe_later)
            }
        }

        OnboardingStep.Created -> {
            stringResource(Res.string.create_another_project)
        }

        OnboardingStep.AppLock -> {
            stringResource(Res.string.not_now)
        }

        else -> {
            null
        }
    }

@Composable
internal fun itemCount(count: Int): String = pluralStringResource(Res.plurals.items, count, count)

private val BAR = 56.dp

/** How much of its width a step moves. */
private const val SLIDE = 10
