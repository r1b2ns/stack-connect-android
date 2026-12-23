package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filter
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackOptionCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTagFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_stackconnect_export_file_scexport_from
import one.zerosixteen.stackconnect.core.resources.about_1_minute_no_computer_needed
import one.zerosixteen.stackconnect.core.resources.account_connected
import one.zerosixteen.stackconnect.core.resources.account_name
import one.zerosixteen.stackconnect.core.resources.account_reconnected
import one.zerosixteen.stackconnect.core.resources.accounts_connected
import one.zerosixteen.stackconnect.core.resources.add_a_service_accounts_json_key_file
import one.zerosixteen.stackconnect.core.resources.add_another_account
import one.zerosixteen.stackconnect.core.resources.already_added
import one.zerosixteen.stackconnect.core.resources.android_and_then
import one.zerosixteen.stackconnect.core.resources.android_or
import one.zerosixteen.stackconnect.core.resources.api_key
import one.zerosixteen.stackconnect.core.resources.apps_builds_testflight_and_reviews
import one.zerosixteen.stackconnect.core.resources.apps_releases_reviews_and_users
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.choose_a_name_for_this_account
import one.zerosixteen.stackconnect.core.resources.code
import one.zerosixteen.stackconnect.core.resources.developer_id
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.each_project_is_added_as_its_own_account
import one.zerosixteen.stackconnect.core.resources.each_team_is_added_as_its_own_account
import one.zerosixteen.stackconnect.core.resources.email_and_password_5b29
import one.zerosixteen.stackconnect.core.resources.for_admins_access_for_the_whole_team
import one.zerosixteen.stackconnect.core.resources.for_any_team_member_uses_your_own_access
import one.zerosixteen.stackconnect.core.resources.google_account_7da2
import one.zerosixteen.stackconnect.core.resources.import_from_another_device
import one.zerosixteen.stackconnect.core.resources.individual_api_key
import one.zerosixteen.stackconnect.core.resources.individual_api_key_9cdc
import one.zerosixteen.stackconnect.core.resources.it_syncs_again_now
import one.zerosixteen.stackconnect.core.resources.its_already_in_the_group_of_your
import one.zerosixteen.stackconnect.core.resources.its_ready_to_use_tap_ok_to_continue_the
import one.zerosixteen.stackconnect.core.resources.keys_keep_working_in_the_background_and
import one.zerosixteen.stackconnect.core.resources.needed_only_to_manage_users_its_the
import one.zerosixteen.stackconnect.core.resources.ok
import one.zerosixteen.stackconnect.core.resources.one_account_is_added_for_this_google
import one.zerosixteen.stackconnect.core.resources.optional
import one.zerosixteen.stackconnect.core.resources.other_ways
import one.zerosixteen.stackconnect.core.resources.personal_access_token_a6d0
import one.zerosixteen.stackconnect.core.resources.private_text
import one.zerosixteen.stackconnect.core.resources.projects_pipelines_and_merge_requests
import one.zerosixteen.stackconnect.core.resources.projects_remote_config_and_messaging
import one.zerosixteen.stackconnect.core.resources.repositories_actions_runs_and_pull
import one.zerosixteen.stackconnect.core.resources.repositories_builds_and_pull_requests
import one.zerosixteen.stackconnect.core.resources.role
import one.zerosixteen.stackconnect.core.resources.scexport_file
import one.zerosixteen.stackconnect.core.resources.select_all
import one.zerosixteen.stackconnect.core.resources.select_none
import one.zerosixteen.stackconnect.core.resources.service_account
import one.zerosixteen.stackconnect.core.resources.sign_in_on_googles_page_with_the_account
import one.zerosixteen.stackconnect.core.resources.sign_in_with_email_and_password
import one.zerosixteen.stackconnect.core.resources.sign_in_with_google
import one.zerosixteen.stackconnect.core.resources.sign_in_with_your_app_store_connect_0bc0
import one.zerosixteen.stackconnect.core.resources.team_api_key
import one.zerosixteen.stackconnect.core.resources.team_api_key_14e1
import one.zerosixteen.stackconnect.core.resources.teams_already_added_with_this_apple_id
import one.zerosixteen.stackconnect.core.resources.theyre_already_in_the_group_of_your
import one.zerosixteen.stackconnect.core.resources.theyre_ready_to_use_tap_ok_to_continue
import one.zerosixteen.stackconnect.core.resources.this_token_doesnt_reach_any_repository_3b17
import one.zerosixteen.stackconnect.core.resources.use_a_service_account_key
import one.zerosixteen.stackconnect.core.resources.view_in_list
import one.zerosixteen.stackconnect.core.resources.with_every_repository_selected
import one.zerosixteen.stackconnect.feature.accounts.ui.title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// The steps that ask for no secret.

@Composable
internal fun KindStep(state: WizardState, onChoose: (WizardKind) -> Unit, padding: PaddingValues) {
    val (stores, others) = state.kinds.filter { it != WizardKind.IMPORT }.partition { !it.isCodeHost }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "header") { Centered { StepHeader(state, Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.l)) } }
        kinds(stores, state, onChoose)
        item(key = "code") { Centered { StackSectionHeader(stringResource(Res.string.code)) } }
        kinds(others, state, onChoose)
        item(key = "other") { Centered { StackSectionHeader(stringResource(Res.string.other_ways)) } }
        kinds(listOf(WizardKind.IMPORT), state, onChoose)
    }
}

private fun LazyListScope.kinds(kinds: List<WizardKind>, state: WizardState, onChoose: (WizardKind) -> Unit) =
    stackGroup(kinds, key = { it.name }) { kind, position ->
        Centered {
            StackRow(
                action = RowAction.Click { onChoose(kind) },
                position = position,
                leading = { KindTile(kind) },
                supporting = {
                    Column {
                        Text(stringResource(kind.subtitle))
                        if (kind !=
                            WizardKind.IMPORT
                        ) {
                            Text(methodNames(state.methodsOf[kind].orEmpty()), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
            ) { Text(kind.provider?.style?.name ?: stringResource(Res.string.import_from_another_device)) }
        }
    }

@Composable
private fun Centered(content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    Box(Modifier.widthIn(max = Sizes.maxContentWidth)) { content() }
}

@Composable
private fun KindTile(kind: WizardKind) {
    val provider = kind.provider
    if (provider == null) {
        StackIconTile(StackIcons.Download, TileColors.gray, size = TILE)
    } else {
        StackProviderTile(provider, size = TILE)
    }
}

private val TILE = 40.dp

private val WizardKind.subtitle: StringResource
    get() = when (this) {
        WizardKind.APP_STORE_CONNECT -> Res.string.apps_builds_testflight_and_reviews
        WizardKind.GOOGLE_PLAY -> Res.string.apps_releases_reviews_and_users
        WizardKind.FIREBASE -> Res.string.projects_remote_config_and_messaging
        WizardKind.GITHUB -> Res.string.repositories_actions_runs_and_pull
        WizardKind.GITLAB -> Res.string.projects_pipelines_and_merge_requests
        WizardKind.AZURE_DEV_OPS -> Res.string.repositories_builds_and_pull_requests
        WizardKind.IMPORT -> Res.string.a_stackconnect_export_file_scexport_from
    }

@Composable
private fun methodNames(methods: List<WizardMethod>): String {
    val names = methods.map { stringResource(it.shortName) }
    if (names.size < 2) return names.firstOrNull().orEmpty()
    val first = names.dropLast(1).reduce { all, name -> stringResource(Res.string.android_and_then, all, name) }
    return stringResource(Res.string.android_or, first, names.last())
}

private val WizardMethod.shortName: StringResource
    get() = when (this) {
        WizardMethod.APPLE_ID -> Res.string.email_and_password_5b29
        WizardMethod.TEAM_KEY -> Res.string.team_api_key_14e1
        WizardMethod.INDIVIDUAL_KEY -> Res.string.individual_api_key_9cdc
        WizardMethod.SERVICE_ACCOUNT -> Res.string.service_account
        WizardMethod.GOOGLE -> Res.string.google_account_7da2
        WizardMethod.ACCESS_TOKEN -> Res.string.personal_access_token_a6d0
        WizardMethod.EXPORT_FILE -> Res.string.scexport_file
    }

@Composable
internal fun MethodStep(state: WizardState, onChoose: (WizardMethod) -> Unit, padding: PaddingValues) = StackFormColumn(padding) {
    StepHeader(state)
    val hasBoth = WizardMethod.APPLE_ID in state.methods
    state.methods.forEach { method ->
        if (hasBoth && method == WizardMethod.TEAM_KEY) StackSectionHeader(stringResource(Res.string.api_key))
        val provider = state.kind
            ?.provider
            ?.style
            ?.name
            .orEmpty()
        StackOptionCard(
            stringResource(method.cardTitle),
            onClick = { onChoose(method) },
            message = stringResource(method.cardMessage, provider),
            fact = stringResource(Res.string.about_1_minute_no_computer_needed).takeIf { method == WizardMethod.APPLE_ID },
            isSelected = method == state.method,
            leading = {
                StackIconTile(
                    method.icon,
                    state.kind
                        ?.provider
                        ?.style
                        ?.color ?: TileColors.gray,
                    size = TILE,
                )
            },
        )
    }
    if (hasBoth) StackSectionFooter(stringResource(Res.string.keys_keep_working_in_the_background_and))
}

private val WizardMethod.icon: DrawableResource
    get() = when (this) {
        WizardMethod.APPLE_ID -> StackIcons.MailFilled
        WizardMethod.GOOGLE -> StackIcons.AccountCircle
        WizardMethod.INDIVIDUAL_KEY -> StackIcons.PersonFilled
        else -> StackIcons.Key
    }

private val WizardMethod.cardTitle: StringResource
    get() = when (this) {
        WizardMethod.APPLE_ID -> Res.string.sign_in_with_email_and_password
        WizardMethod.INDIVIDUAL_KEY -> Res.string.individual_api_key
        WizardMethod.SERVICE_ACCOUNT -> Res.string.use_a_service_account_key
        WizardMethod.GOOGLE -> Res.string.sign_in_with_google
        else -> Res.string.team_api_key
    }

private val WizardMethod.cardMessage: StringResource
    get() = when (this) {
        WizardMethod.APPLE_ID -> Res.string.sign_in_with_your_app_store_connect_0bc0
        WizardMethod.INDIVIDUAL_KEY -> Res.string.for_any_team_member_uses_your_own_access
        WizardMethod.SERVICE_ACCOUNT -> Res.string.add_a_service_accounts_json_key_file
        WizardMethod.GOOGLE -> Res.string.sign_in_on_googles_page_with_the_account
        else -> Res.string.for_admins_access_for_the_whole_team
    }

@Composable
internal fun ItemsStep(
    state: WizardState,
    showsRenewal: Boolean,
    onToggle: (WizardItem) -> Unit,
    onToggleAll: () -> Unit,
    padding: PaddingValues,
) {
    val list = rememberLazyListState()
    // The problem is below the last item.
    LaunchedEffect(state.problem) { if (state.problem != null) list.animateScrollToItem(list.layoutInfo.totalItemsCount - 1) }
    LazyColumn(Modifier.fillMaxSize(), list, contentPadding = padding) {
        item(key = "header") { Centered { StepHeader(state, Modifier.padding(horizontal = screenMargin())) } }
        if (showsRenewal) {
            item(key = "renewal") {
                Centered {
                    StackMessageCard(
                        stringResource(Res.string.teams_already_added_with_this_apple_id),
                        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                    )
                }
            }
        }
        item(key = "title") {
            Centered {
                StackSectionHeader(
                    stringResource(itemsTitle(state)),
                    action = if (state.selectable.size > 1) ({ SelectAll(state.isEverythingSelected, onToggleAll) }) else null,
                )
            }
        }
        if (state.items.isEmpty()) {
            item(key = "none") { Centered { StackPlaceholderRow(stringResource(Res.string.this_token_doesnt_reach_any_repository_3b17)) } }
        }
        stackGroup(state.items, key = { it.id }) { item, position ->
            Centered { ItemRow(item, item.id in state.selected, { onToggle(item) }, position) }
        }
        item(key = "footer") {
            Centered {
                Column(Modifier.padding(horizontal = screenMargin()), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    CompositionLocalProvider(LocalGroupMargin provides 0.dp) { StackSectionFooter(stringResource(itemsFooter(state))) }
                    state.problem?.let { StackMessageCard(it.text.asString(), tone = StatusTone.ERROR) }
                }
            }
        }
    }
}

@Composable
private fun SelectAll(isEverythingSelected: Boolean, onToggleAll: () -> Unit) = StackButton(
    stringResource(if (isEverythingSelected) Res.string.select_none else Res.string.select_all),
    onToggleAll,
    emphasis = ButtonEmphasis.TEXT,
)

@Composable
private fun ItemRow(item: WizardItem, isSelected: Boolean, onToggle: () -> Unit, position: RowPosition) = StackCheckRow(
    item.title,
    isSelected || item.isAlreadyAdded,
    onChange = { onToggle() },
    subtitle = item.subtitle,
    note = stringResource(Res.string.already_added).takeIf { item.isAlreadyAdded },
    trailing = if (item.isPrivate) {
        { StackIcon(StackIcons.Lock, stringResource(Res.string.private_text), size = Sizes.iconSmall) }
    } else {
        null
    },
    enabled = !item.isAlreadyAdded,
    position = position,
)

private fun itemsFooter(state: WizardState): StringResource = when {
    state.method == WizardMethod.APPLE_ID -> Res.string.each_team_is_added_as_its_own_account
    state.kind == WizardKind.GOOGLE_PLAY -> Res.string.one_account_is_added_for_this_google
    state.kind == WizardKind.FIREBASE -> Res.string.each_project_is_added_as_its_own_account
    else -> Res.string.with_every_repository_selected
}

@Composable
internal fun ColumnScope.ReviewStep(state: WizardState, viewModel: WizardViewModel) =
    ReviewContent(state, viewModel.name, viewModel.developerId, viewModel::onNameTyped, viewModel::setRole, viewModel::next)

@Suppress("LongParameterList")
@Composable
internal fun ColumnScope.ReviewContent(
    state: WizardState,
    name: TextFieldState,
    developerId: TextFieldState,
    onNameTyped: () -> Unit,
    onRole: (AccountRole) -> Unit,
    onDone: () -> Unit,
) {
    if (state.asksName) {
        val suggested = remember { name.text.toString() }
        val hasTyped = name.text.toString() != suggested
        LaunchedEffect(hasTyped) { if (hasTyped) onNameTyped() }
        StackTextField(
            name,
            stringResource(Res.string.account_name),
            supportingText = stringResource(Res.string.choose_a_name_for_this_account),
            errorText = state.errorOf(WizardField.NAME)?.asString(),
            keyboardOptions = KeyboardOptions(
                KeyboardCapitalization.Words,
                imeAction = if (state.asksDeveloperId) ImeAction.Next else ImeAction.Done,
            ),
            onImeAction = onDone.takeIf { !state.asksDeveloperId },
        )
    }
    if (state.asksRole) {
        val names = AccountRole.entries.associateWith { it.title.asString() }
        StackDropdownField(stringResource(Res.string.role), AccountRole.entries, state.role, names::getValue, onRole)
    }
    if (state.asksDeveloperId) {
        StackTextField(
            developerId,
            stringResource(Res.string.developer_id),
            supportingText = stringResource(Res.string.needed_only_to_manage_users_its_the),
            errorText = state.errorOf(WizardField.DEVELOPER_ID)?.asString(),
            placeholder = stringResource(Res.string.optional),
            // Not a number pad: the whole address of the Play Console can be pasted and corrected.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            onImeAction = onDone,
        )
    }
    Column {
        state.review.forEachIndexed { index, row ->
            StackListRow(row.title.asString(), value = row.value.asString(), position = RowPosition(index, state.review.size))
        }
    }
}

@Composable
internal fun DoneStep(done: WizardDone, onClose: () -> Unit, onAddAnother: () -> Unit, padding: PaddingValues) {
    val group = done.group
        ?.title
        ?.asString()
        .orEmpty()
    val isOne = done.names.size == 1
    val addsMore = !done.isReconnect && !done.isOnboarding
    Column(Modifier.padding(padding).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier
                .weight(1f)
                .widthIn(max = Sizes.maxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(screenMargin()),
            Arrangement.spacedBy(Spacing.l, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            StackIcon(
                StackIcons.CheckCircleFilled,
                contentDescription = null,
                size = Sizes.iconHero,
                tint = StatusTone.SUCCESS.colors.color,
            )
            Text(
                when {
                    done.isReconnect -> stringResource(Res.string.account_reconnected)
                    isOne -> stringResource(Res.string.account_connected)
                    else -> pluralStringResource(Res.plurals.accounts_connected, done.names.size, done.names.size)
                },
                Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            if (done.names.size > DONE_LINES) {
                StackTagFlow(done.names, maxLines = DONE_LINES)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) { done.names.forEach { StackTag(it) } }
            }
            Text(
                when {
                    done.isReconnect -> stringResource(Res.string.it_syncs_again_now)
                    done.isOnboarding && isOne -> stringResource(Res.string.its_ready_to_use_tap_ok_to_continue_the)
                    done.isOnboarding -> stringResource(Res.string.theyre_ready_to_use_tap_ok_to_continue)
                    isOne -> stringResource(Res.string.its_already_in_the_group_of_your, group)
                    else -> stringResource(Res.string.theyre_already_in_the_group_of_your, group)
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        StackFlowActions(
            stringResource(
                when {
                    done.isReconnect -> Res.string.done
                    done.isOnboarding -> Res.string.ok
                    else -> Res.string.view_in_list
                },
            ),
            onClose,
            secondaryText = stringResource(Res.string.add_another_account).takeIf { addsMore },
            onSecondary = onAddAnother.takeIf { addsMore },
        )
    }
}

private const val DONE_LINES = 6
