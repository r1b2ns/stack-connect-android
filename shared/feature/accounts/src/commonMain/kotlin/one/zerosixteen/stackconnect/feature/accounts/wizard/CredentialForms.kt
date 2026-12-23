package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.GuideAction
import one.zerosixteen.stackconnect.core.designsystem.component.GuideBlock
import one.zerosixteen.stackconnect.core.designsystem.component.GuideStep
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackBulletRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackGuide
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackKeyFileField
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTrustCard
import one.zerosixteen.stackconnect.core.designsystem.component.TrustFact
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreKeyFormat
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostInput
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_not_granted
import one.zerosixteen.stackconnect.core.resources.accounts_added_with_sign_in_with_google
import one.zerosixteen.stackconnect.core.resources.android_open_on_target_device
import one.zerosixteen.stackconnect.core.resources.android_paste
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.as_in_dev_azure_com_organization
import one.zerosixteen.stackconnect.core.resources.change
import one.zerosixteen.stackconnect.core.resources.choose
import one.zerosixteen.stackconnect.core.resources.choose_file
import one.zerosixteen.stackconnect.core.resources.enter_the_password_used_to_encrypt_this
import one.zerosixteen.stackconnect.core.resources.file
import one.zerosixteen.stackconnect.core.resources.file_password
import one.zerosixteen.stackconnect.core.resources.gitlab_address
import one.zerosixteen.stackconnect.core.resources.go_to_settings_accounts_and_tap_import
import one.zerosixteen.stackconnect.core.resources.google_account
import one.zerosixteen.stackconnect.core.resources.googles_page_opens_in_a_secure_system
import one.zerosixteen.stackconnect.core.resources.grant_access
import one.zerosixteen.stackconnect.core.resources.how_it_works
import one.zerosixteen.stackconnect.core.resources.how_stackconnect_handles_your
import one.zerosixteen.stackconnect.core.resources.how_to_import
import one.zerosixteen.stackconnect.core.resources.how_to_import_an_account_into
import one.zerosixteen.stackconnect.core.resources.import_json_file
import one.zerosixteen.stackconnect.core.resources.import_p8_file
import one.zerosixteen.stackconnect.core.resources.in_settings_accounts_open_the_account
import one.zerosixteen.stackconnect.core.resources.issuer_id
import one.zerosixteen.stackconnect.core.resources.kept_only_in_this_devices_keychain
import one.zerosixteen.stackconnect.core.resources.leave_it_empty_for_gitlab_com_for_a_self
import one.zerosixteen.stackconnect.core.resources.no_computer_nearby_use_email_and
import one.zerosixteen.stackconnect.core.resources.no_file_chosen
import one.zerosixteen.stackconnect.core.resources.on_the_source_device
import one.zerosixteen.stackconnect.core.resources.on_the_target_device
import one.zerosixteen.stackconnect.core.resources.open_stackconnect_on_the_source_device
import one.zerosixteen.stackconnect.core.resources.organization
import one.zerosixteen.stackconnect.core.resources.paste_or_import_the_full_json_content_of
import one.zerosixteen.stackconnect.core.resources.paste_or_import_the_p8_file_and_enter
import one.zerosixteen.stackconnect.core.resources.paste_or_import_the_p8_file_and_enter_4480
import one.zerosixteen.stackconnect.core.resources.paste_or_import_the_service_accounts
import one.zerosixteen.stackconnect.core.resources.personal_access_token
import one.zerosixteen.stackconnect.core.resources.private_key_id
import one.zerosixteen.stackconnect.core.resources.private_key_p8
import one.zerosixteen.stackconnect.core.resources.select_the_scexport_file_and_enter_the
import one.zerosixteen.stackconnect.core.resources.service_account_key_json
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.share_the_generated_scexport_file
import one.zerosixteen.stackconnect.core.resources.sign_in_with_the_google_account_you_use
import one.zerosixteen.stackconnect.core.resources.sign_in_with_the_google_account_you_use_6df4
import one.zerosixteen.stackconnect.core.resources.signed_in_as
import one.zerosixteen.stackconnect.core.resources.stackconnect_never_sees_your_google
import one.zerosixteen.stackconnect.core.resources.these_stay_off_because_their_checkbox
import one.zerosixteen.stackconnect.core.resources.use_another_google_account
import one.zerosixteen.stackconnect.core.resources.what_the_token_needs
import one.zerosixteen.stackconnect.core.resources.you_approve_the_access_and_the_sign_in
import one.zerosixteen.stackconnect.core.resources.you_signed_in_again_as_accounts_already
import one.zerosixteen.stackconnect.feature.accounts.platform.FileKind
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberFilePicker
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberSystemActions
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The fields of the way that was chosen. */
@Composable
internal fun ColumnScope.Credentials(state: WizardState, viewModel: WizardViewModel) {
    when (val connector = viewModel.connector) {
        is AppStoreKeyConnector -> AppStoreKeyForm(state, connector, viewModel)
        is ServiceAccountConnector -> ServiceAccountForm(state, connector, viewModel)
        is GoogleConnector -> GoogleForm(state, connector, viewModel)
        is TokenConnector -> TokenForm(state, connector, viewModel)
        is FileConnector -> FileForm(state, connector, viewModel)
        is AppleIdConnector -> AppleIdForm(state, connector, viewModel)
        else -> Unit
    }
}

/** Puts what is in the clipboard into a field, without what cannot be seen. */
@Composable
private fun rememberPaste(normalize: (String) -> String = String::trim): (TextFieldState) -> Unit {
    val system = rememberSystemActions()
    val scope = rememberCoroutineScope()
    return { field -> scope.launch { system.pasted()?.let { field.setTextAndPlaceCursorAtEnd(normalize(it)) } } }
}

@Composable
private fun ColumnScope.AppStoreKeyForm(state: WizardState, connector: AppStoreKeyConnector, viewModel: WizardViewModel) {
    val isTeam = state.method == WizardMethod.TEAM_KEY
    val pick = rememberFilePicker(FileKind.ANY, viewModel::importKey)
    val paste = rememberPaste(AppStoreKeyFormat::normalizedId)
    val pasteKey = rememberPaste()
    if (state.canSwitchToAppleId) {
        StackListRow(
            stringResource(Res.string.no_computer_nearby_use_email_and),
            leading = { StackIcon(StackIcons.MailFilled, contentDescription = null) },
            onClick = viewModel::switchToAppleId,
        )
    }
    if (isTeam) {
        IdField(connector.issuerId, Res.string.issuer_id, state.errorOf(WizardField.ISSUER_ID), KeyboardCapitalization.None, paste)
    }
    IdField(connector.keyId, Res.string.private_key_id, state.errorOf(WizardField.KEY_ID), KeyboardCapitalization.Characters, paste)
    StackKeyFileField(
        connector.privateKey,
        stringResource(Res.string.private_key_p8),
        stringResource(Res.string.import_p8_file),
        onImport = pick,
        onPaste = { pasteKey(connector.privateKey) },
        supportingText = state.keyHint?.asString() ?: stringResource(
            if (isTeam) Res.string.paste_or_import_the_p8_file_and_enter else Res.string.paste_or_import_the_p8_file_and_enter_4480,
        ),
        errorText = state.errorOf(WizardField.PRIVATE_KEY)?.asString(),
    )
    CollapsibleTutorial(if (isTeam) Tutorials.teamKey else Tutorials.individualKey, viewModel::tap) { pick() }
    GuideRow(state, viewModel::openGuide)
}

@Composable
private fun IdField(
    field: TextFieldState,
    label: StringResource,
    error: UiText?,
    capitalization: KeyboardCapitalization,
    onPaste: (TextFieldState) -> Unit,
) = StackTextField(
    field,
    stringResource(label),
    errorText = error?.asString(),
    isMonospaced = true,
    trailing = { StackIconButton(StackIcons.ContentPaste, stringResource(Res.string.android_paste), { onPaste(field) }) },
    keyboardOptions = KeyboardOptions(capitalization, autoCorrectEnabled = false, KeyboardType.Ascii, ImeAction.Next),
)

/** Opens the pages about what happens with the credentials. */
@Composable
private fun GuideRow(state: WizardState, onOpen: () -> Unit) {
    if (!state.offersGuide || state.isReconnect) return
    StackListRow(
        stringResource(Res.string.how_it_works),
        subtitle = stringResource(Res.string.how_stackconnect_handles_your),
        leading = { StackIcon(StackIcons.ShieldFilled, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        onClick = onOpen,
    )
}

@Composable
private fun ColumnScope.ServiceAccountForm(state: WizardState, connector: ServiceAccountConnector, viewModel: WizardViewModel) {
    val isFirebase = state.kind == WizardKind.FIREBASE
    val pick = rememberFilePicker(FileKind.JSON, viewModel::importServiceAccount)
    val paste = rememberPaste()
    StackKeyFileField(
        connector.json,
        stringResource(Res.string.service_account_key_json),
        stringResource(Res.string.import_json_file),
        onImport = pick,
        onPaste = { paste(connector.json) },
        supportingText = stringResource(
            if (isFirebase) Res.string.paste_or_import_the_full_json_content_of else Res.string.paste_or_import_the_service_accounts,
        ),
        errorText = state.errorOf(WizardField.SERVICE_ACCOUNT)?.asString(),
    )
    CollapsibleTutorial(if (isFirebase) Tutorials.firebase else Tutorials.googlePlay, viewModel::tap) { pick() }
    GuideRow(state, viewModel::openGuide)
}

@Composable
private fun ColumnScope.GoogleForm(state: WizardState, connector: GoogleConnector, viewModel: WizardViewModel) {
    val google by connector.state.collectAsStateWithLifecycle()
    StackTrustCard(
        listOf(
            TrustFact(StackIcons.Language, stringResource(Res.string.googles_page_opens_in_a_secure_system)),
            TrustFact(StackIcons.VisibilityOff, stringResource(Res.string.stackconnect_never_sees_your_google)),
            TrustFact(StackIcons.LockFilled, stringResource(Res.string.you_approve_the_access_and_the_sign_in)),
        ),
    )
    StackSectionFooter(
        stringResource(
            if (state.kind == WizardKind.FIREBASE) {
                Res.string.sign_in_with_the_google_account_you_use_6df4
            } else {
                Res.string.sign_in_with_the_google_account_you_use
            },
        ),
    )
    if (google.isSignedIn) {
        StackCard(title = stringResource(Res.string.signed_in_as), subtitle = google.email ?: stringResource(Res.string.google_account)) {
            StackButton(
                stringResource(Res.string.use_another_google_account),
                { viewModel.googleSignIn(choosesAccount = true) },
                emphasis = ButtonEmphasis.TEXT,
                enabled = !state.isWorking,
            )
        }
    }
    if (google.revivesAccounts) {
        val name = google.email ?: stringResource(Res.string.google_account)
        StackNoticeRow(
            stringResource(Res.string.you_signed_in_again_as_accounts_already, name),
            icon = StackIcons.CheckCircleFilled,
            tone = StatusTone.SUCCESS,
        )
    }
    if (google.missingFeatures.isNotEmpty()) {
        // With large text it starts below the screen, where nobody would see why the step stays.
        val position = remember { BringIntoViewRequester() }
        LaunchedEffect(google.missingFeatures) {
            // The form is only as long as the card makes it after the next frame.
            withFrameNanos { }
            position.bringIntoView()
        }
        StackCard(Modifier.bringIntoViewRequester(position), title = stringResource(Res.string.access_not_granted)) {
            google.missingFeatures.forEach { StackNoticeRow(it.asString(), icon = StackIcons.WarningFilled, tone = StatusTone.WARNING) }
            StackSectionFooter(stringResource(Res.string.these_stay_off_because_their_checkbox))
            StackButton(
                stringResource(Res.string.grant_access),
                viewModel::grantGoogleAccess,
                emphasis = ButtonEmphasis.TONAL,
                enabled = !state.isWorking,
            )
        }
    }
    GuideRow(state, viewModel::openGuide)
}

@Composable
private fun ColumnScope.TokenForm(state: WizardState, connector: TokenConnector, viewModel: WizardViewModel) {
    val host = state.kind?.provider?.codeHost ?: CodeHostKind.UNKNOWN
    val paste = rememberPaste()
    // A new token is for the same address.
    if (!state.isReconnect) AddressField(host, connector.address, state)
    StackSecretField(
        connector.token,
        stringResource(Res.string.personal_access_token),
        Modifier.focusedWhenRefused(state, WizardField.TOKEN),
        supportingText = stringResource(Res.string.kept_only_in_this_devices_keychain),
        errorText = state.errorOf(WizardField.TOKEN)?.asString(),
        enabled = !state.isWorking,
        imeAction = ImeAction.Go,
        onPaste = {
            viewModel.tap(AnalyticsButton.PASTE_TOKEN)
            paste(connector.token)
        },
        onToggleReveal = { viewModel.tap(AnalyticsButton.REVEAL_TOKEN) },
        onImeAction = viewModel::next,
    )
    StackCard(title = stringResource(Res.string.what_the_token_needs)) {
        Tutorials.tokenNeeds(host, state.showsFeedPermission).forEach { StackBulletRow(stringResource(it)) }
    }
    val tutorial = Tutorials.token(host, connector.address.text.toString())
    StackCard(title = stringResource(tutorial.title)) {
        TutorialSteps(tutorial, viewModel::tap) {
            viewModel.tap(AnalyticsButton.TUTORIAL_PASTE_TOKEN)
            paste(connector.token)
        }
    }
}

@Composable
private fun AddressField(host: CodeHostKind, field: TextFieldState, state: WizardState) {
    val isGitLab = host == CodeHostKind.GITLAB
    if (!isGitLab && host != CodeHostKind.AZURE_DEV_OPS) return
    StackTextField(
        field,
        stringResource(if (isGitLab) Res.string.gitlab_address else Res.string.organization),
        Modifier.focusedWhenRefused(state, WizardField.ADDRESS),
        supportingText = stringResource(
            if (isGitLab) Res.string.leave_it_empty_for_gitlab_com_for_a_self else Res.string.as_in_dev_azure_com_organization,
        ),
        errorText = state.errorOf(WizardField.ADDRESS)?.asString(),
        placeholder = if (isGitLab) CodeHostInput.GITLAB else null,
        enabled = !state.isWorking,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, KeyboardType.Uri, ImeAction.Next),
    )
}

@Composable
private fun ColumnScope.FileForm(state: WizardState, connector: FileConnector, viewModel: WizardViewModel) {
    val name by connector.fileName.collectAsStateWithLifecycle()
    val pick = rememberFilePicker(FileKind.ANY, viewModel::chooseExport)
    var showsHelp by rememberSaveable { mutableStateOf(false) }
    val error = state.errorOf(WizardField.FILE)?.asString()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        StackListRow(
            stringResource(Res.string.file),
            subtitle = name ?: stringResource(Res.string.no_file_chosen),
            badge = {
                StackButton(
                    stringResource(if (name == null) Res.string.choose else Res.string.change),
                    pick,
                    emphasis = ButtonEmphasis.TONAL,
                    enabled = !state.isWorking,
                )
            },
        )
        if (error != null) StackInlineError(error)
    }
    StackSecretField(
        connector.password,
        stringResource(Res.string.file_password),
        Modifier.focusedWhenRefused(state, WizardField.FILE_PASSWORD),
        supportingText = stringResource(Res.string.enter_the_password_used_to_encrypt_this),
        errorText = state.errorOf(WizardField.FILE_PASSWORD)?.asString(),
        enabled = !state.isWorking,
        imeAction = ImeAction.Go,
        onImeAction = viewModel::next,
    )
    StackButton(
        stringResource(Res.string.how_to_import),
        onClick = {
            viewModel.tap(AnalyticsButton.HOW_TO_IMPORT)
            showsHelp = true
        },
        emphasis = ButtonEmphasis.TEXT,
        icon = StackIcons.Help,
    )
    if (showsHelp) {
        ImportHelp(
            onDismiss = { showsHelp = false },
            onChoose = {
                viewModel.tap(AnalyticsButton.IMPORT_TUTORIAL_CHOOSE_FILE)
                showsHelp = false
                pick()
            },
        )
    }
}

@Composable
private fun ImportHelp(
    onDismiss: () -> Unit,
    onChoose: () -> Unit,
) = StackBottomSheet(onDismiss, title = stringResource(Res.string.how_to_import)) {
    val system = rememberSystemActions()
    val blocks = importHelp(onChoose)
    val title = stringResource(Res.string.how_to_import_an_account_into)
    StackGuide(blocks, Modifier.padding(horizontal = screenMargin()))
    StackButton(
        stringResource(Res.string.share),
        { system.share(shareText(title, blocks)) },
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
        ButtonEmphasis.OUTLINED,
        icon = StackIcons.Share,
    )
}

/** The steps as a text, for the person at the other device. */
internal fun shareText(title: String, blocks: List<GuideBlock>): String = (
    listOf(title) + blocks.map { block ->
        val steps = block.steps.mapIndexed { index, step -> "${index + 1}. " + listOfNotNull(step.text, step.detail).joinToString(" — ") }
        block.title + "\n\n" + steps.joinToString("\n")
    }
).joinToString("\n\n")

@Composable
private fun importHelp(onChoose: () -> Unit): List<GuideBlock> = listOf(
    GuideBlock(
        stringResource(Res.string.on_the_source_device),
        StackIcons.UploadFile,
        listOf(
            GuideStep(stringResource(Res.string.open_stackconnect_on_the_source_device)),
            GuideStep(
                stringResource(Res.string.in_settings_accounts_open_the_account),
                stringResource(Res.string.accounts_added_with_sign_in_with_google),
            ),
            GuideStep(stringResource(Res.string.share_the_generated_scexport_file)),
        ),
    ),
    GuideBlock(
        stringResource(Res.string.on_the_target_device),
        StackIcons.Download,
        listOf(
            GuideStep(stringResource(Res.string.android_open_on_target_device)),
            GuideStep(stringResource(Res.string.go_to_settings_accounts_and_tap_import)),
            GuideStep(
                stringResource(Res.string.select_the_scexport_file_and_enter_the),
                action = GuideAction(stringResource(Res.string.choose_file), isExternal = false, onChoose),
            ),
        ),
    ),
)
