package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.catalog.CertificateKind
import one.zerosixteen.stackconnect.core.catalog.CertificateTypes
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.files.rememberFilePicker
import one.zerosixteen.stackconnect.core.providers.appstore.CertificateRequest
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_csr_subject
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.available_only_on_developer_apple_com
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.certificate_created
import one.zerosixteen.stackconnect.core.resources.certificate_signing_request
import one.zerosixteen.stackconnect.core.resources.choose_csr_file
import one.zerosixteen.stackconnect.core.resources.create_certificate
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.generate_a_csr_with_keychain_access_on
import one.zerosixteen.stackconnect.core.resources.merchant_id
import one.zerosixteen.stackconnect.core.resources.new_certificate
import one.zerosixteen.stackconnect.core.resources.pass_type_id
import one.zerosixteen.stackconnect.core.resources.pick_a_certsigningrequest_from_files
import one.zerosixteen.stackconnect.core.resources.requires_a_merchant_id_and_accepted
import one.zerosixteen.stackconnect.core.resources.requires_a_pass_type_id
import one.zerosixteen.stackconnect.core.resources.resource_id_of_an_existing_merchant_id
import one.zerosixteen.stackconnect.core.resources.resource_id_of_an_existing_pass_type_id
import one.zerosixteen.stackconnect.core.resources.selected_type
import one.zerosixteen.stackconnect.core.resources.services
import one.zerosixteen.stackconnect.core.resources.software
import one.zerosixteen.stackconnect.core.resources.some_service_certificates_can_only_be
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.core.resources.upload_csr
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.common.WizardScaffold
import one.zerosixteen.stackconnect.feature.appstoreteam.common.WizardStep
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun CreateCertificate(accountId: String, onClose: () -> Unit) {
    val viewModel = koinViewModel<CreateCertificateViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isCreating by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val choose = rememberFilePicker(onChosen = viewModel::open)
    ExportFiles(viewModel.exports, viewModel::onSaved)
    FeatureScreen(viewModel, snackbar) {
        CreateCertificateScreen(
            state,
            viewModel.relation,
            isCreating,
            snackbar,
            CreateCertificateActions(
                onPick = viewModel::pick,
                onChooseFile = {
                    viewModel.tap(AnalyticsButton.IMPORT_FILE)
                    choose()
                },
                onCreate = viewModel::create,
                onBack = viewModel::back,
                onFile = viewModel::download,
                onClose = {
                    if (state.created != null) viewModel.tap(AnalyticsButton.DONE)
                    onClose()
                },
            ),
        )
    }
}

internal class CreateCertificateActions(
    val onPick: (CertificateKind) -> Unit = {},
    val onChooseFile: () -> Unit = {},
    val onCreate: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onFile: (Boolean) -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun CreateCertificateScreen(
    state: CreateCertificateState,
    relation: DraftField,
    isCreating: Boolean,
    snackbar: StackSnackbarState,
    actions: CreateCertificateActions,
) {
    val copy = rememberCopy()
    WizardScaffold(
        stringResource(Res.string.new_certificate),
        snackbar,
        step = when {
            state.created != null -> null
            state.kind != null -> WizardStep(2, 2, stringResource(Res.string.upload_csr))
            else -> WizardStep(1, 2, stringResource(Res.string.type))
        },
        onBack = actions.onBack,
        onClose = actions.onClose,
        bottomBar = {
            when {
                state.created != null -> StackFlowActions(stringResource(Res.string.done), actions.onClose)

                state.kind != null -> StackFlowActions(
                    stringResource(Res.string.create_certificate),
                    actions.onCreate,
                    isPrimaryBusy = isCreating,
                    isPrimaryEnabled = state.request != null,
                    secondaryText = stringResource(Res.string.back),
                    onSecondary = actions.onBack,
                )
            }
        },
    ) { padding ->
        when {
            state.created != null -> CreatedStep(
                Res.string.certificate_created,
                state.created.displayName,
                certificateFacts(state.created),
                state.isDownloading,
                actions.onFile,
                copy,
                padding,
            )

            state.kind != null -> RequestStep(state, state.kind, relation, isCreating, actions.onChooseFile, padding)

            else -> CertificateTypeStep(actions.onPick, padding)
        }
    }
}

@Composable
private fun CertificateTypeStep(onPick: (CertificateKind) -> Unit, padding: PaddingValues) =
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item(key = "software") { StackSectionHeader(stringResource(Res.string.software)) }
        kinds(CertificateTypes.software, onPick)
        item(key = "services") { StackSectionHeader(stringResource(Res.string.services)) }
        kinds(CertificateTypes.services, onPick)
        item(key = "note") { StackSectionFooter(stringResource(Res.string.some_service_certificates_can_only_be)) }
    }

private fun LazyListScope.kinds(kinds: List<CertificateKind>, onPick: (CertificateKind) -> Unit) = stackGroup(kinds) { kind, position ->
    StackListRow(
        kind.name.asString(),
        subtitle = when {
            kind.raw == null -> stringResource(Res.string.available_only_on_developer_apple_com)
            kind.needs == CertificateKind.Requirement.PASS_TYPE_ID -> stringResource(Res.string.requires_a_pass_type_id)
            kind.needs == CertificateKind.Requirement.MERCHANT_ID -> stringResource(Res.string.requires_a_merchant_id_and_accepted)
            else -> null
        },
        onClick = { onPick(kind) },
        enabled = kind.raw != null,
        position = position,
    )
}

@Composable
private fun RequestStep(
    state: CreateCertificateState,
    kind: CertificateKind,
    relation: DraftField,
    isCreating: Boolean,
    onChooseFile: () -> Unit,
    padding: PaddingValues,
) = StackFormColumn(padding) {
    state.error?.let { StackInlineError(it.asString()) }
    StackStepHeader(
        kind.name.asString(),
        eyebrow = stringResource(Res.string.selected_type),
        message = stringResource(Res.string.generate_a_csr_with_keychain_access_on),
    )
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        StackListRow(
            state.request?.fileName ?: stringResource(Res.string.choose_csr_file),
            subtitle = state.request?.request?.summary() ?: stringResource(Res.string.pick_a_certsigningrequest_from_files),
            overline = stringResource(Res.string.certificate_signing_request),
            leading = { StackIcon(StackIcons.UploadFile, contentDescription = null) },
            onClick = onChooseFile,
            enabled = !isCreating,
            position = RowPosition(0, 1),
        )
    }
    if (kind.needs != null) {
        val isPass = kind.needs == CertificateKind.Requirement.PASS_TYPE_ID
        StackTextField(
            relation.state,
            stringResource(if (isPass) Res.string.pass_type_id else Res.string.merchant_id),
            Modifier.fillMaxWidth(),
            supportingText = stringResource(
                if (isPass) Res.string.resource_id_of_an_existing_pass_type_id else Res.string.resource_id_of_an_existing_merchant_id,
            ),
            errorText = relation.error?.asString(),
            enabled = !isCreating,
            isMonospaced = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
        )
    }
}

/** Who asks and how strong the key is, so that the wrong file is noticed. */
@Composable
private fun CertificateRequest.summary(): String {
    val name = subject ?: stringResource(Res.string.certificate_signing_request)
    return keyBits?.let { stringResource(Res.string.android_csr_subject, name, it) } ?: name
}

// Previews

private val previewRequest = ChosenRequest("Northwind.certSigningRequest", CertificateRequest("", "Ana Souza", 2048))

@StackScreenPreview
@Composable
private fun CertificateTypePreview() = PreviewTheme {
    CreateCertificateScreen(
        CreateCertificateState(),
        DraftField(),
        isCreating = false,
        rememberStackSnackbarState(),
        CreateCertificateActions(),
    )
}

@StackScreenPreview
@Composable
private fun CertificateRequestPreview() = PreviewTheme {
    CreateCertificateScreen(
        CreateCertificateState(CertificateTypes.services[2], previewRequest),
        DraftField(),
        isCreating = false,
        rememberStackSnackbarState(),
        CreateCertificateActions(),
    )
}

@StackScreenPreview
@Composable
private fun CertificateCreatedPreview() = PreviewTheme {
    CreateCertificateScreen(
        CreateCertificateState(CertificateTypes.software[1], previewRequest, created = previewCertificates.first()),
        DraftField(),
        isCreating = false,
        rememberStackSnackbarState(),
        CreateCertificateActions(),
    )
}
