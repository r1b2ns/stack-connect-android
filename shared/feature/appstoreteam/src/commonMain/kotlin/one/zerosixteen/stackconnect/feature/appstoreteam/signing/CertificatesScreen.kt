package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.catalog.CertificateTypes
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.navigation.CertificateRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_revoke_certificate_text
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.certificate
import one.zerosixteen.stackconnect.core.resources.certificates
import one.zerosixteen.stackconnect.core.resources.expiration
import one.zerosixteen.stackconnect.core.resources.expired
import one.zerosixteen.stackconnect.core.resources.expires_3f79
import one.zerosixteen.stackconnect.core.resources.id
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.new_certificate
import one.zerosixteen.stackconnect.core.resources.no_certificates
import one.zerosixteen.stackconnect.core.resources.no_certificates_found_for_this_account
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.revoke
import one.zerosixteen.stackconnect.core.resources.revoke_this_certificate
import one.zerosixteen.stackconnect.core.resources.search_certificates
import one.zerosixteen.stackconnect.core.resources.serial_number
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.feature.appstoreteam.CreateCertificateRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Panes
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

@Composable
internal fun CertificatesPanes(accountId: String, navigator: Navigator) = Panes(
    navigator,
    route = { CertificateRoute(accountId, it) },
    list = { selectedId, onOpen -> Certificates(accountId, navigator, onOpen, selectedId) },
    detail = { id, onBack -> CertificateDetail(accountId, id, onBack) },
)

@Composable
private fun Certificates(accountId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String?) {
    val viewModel = koinViewModel<CertificatesViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val share = rememberTextSharer()
    FeatureScreen(viewModel, snackbar) {
        CertificatesScreen(
            state,
            SigningListActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onOpen = {
                    viewModel.tap(AnalyticsButton.CERTIFICATE)
                    onOpen(it.id)
                },
                onShareLink = { share(it, "") },
            ),
            onAdd = {
                viewModel.tap(AnalyticsButton.ADD)
                navigator.open(CreateCertificateRoute(accountId))
            },
            snackbar,
            selectedId = selectedId,
        )
    }
}

@Composable
internal fun CertificatesScreen(
    state: SigningListState<CertificateModel>,
    actions: SigningListActions<CertificateModel>,
    onAdd: () -> Unit,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    val types = state.items
        .map { it.certificateType }
        .distinct()
        .associateWith { CertificateTypes.name(it).asString() }
    SigningListScreen(
        SigningListTexts(
            Res.string.certificates,
            Res.string.search_certificates,
            Res.string.no_certificates,
            Res.string.no_certificates_found_for_this_account,
            StackIcons.ShieldLock,
        ),
        state,
        actions,
        snackbar,
        id = { it.id },
        groups = state.items
            .groupBy { types[it.certificateType] }
            .toList()
            .sortedByName { it.first.orEmpty() }
            .map { (type, items) -> type to items.sortedByName { it.displayName } },
        fields = { listOf(it.displayName, it.name, types[it.certificateType]) },
        addAction = { StackFab(stringResource(Res.string.new_certificate), StackIcons.Add, onAdd) },
        row = { CertificateItem(it, state.now, action, position) },
        modifier,
        selectedId,
    )
}

@Composable
private fun CertificateItem(certificate: CertificateModel, now: Instant, action: RowAction, position: RowPosition?) = StackRow(
    action = action,
    position = position,
    leading = { StackIcon(StackIcons.ShieldLock, contentDescription = null) },
    supporting = {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            // On one baseline: `ListItem` takes two for two lines, and gives the row the height of three.
            certificate.platform?.let { StackTag(Platforms.signingName(it).asString(), Modifier.alignByBaseline()) }
            Box(Modifier.alignByBaseline()) { Expiry(certificate.expirationDate, certificate.isExpired(now)) }
        }
    },
) { Text(certificate.displayName) }

/** When something ends, or that it did: in words, and not with the color alone. */
@Composable
internal fun Expiry(date: Instant?, isExpired: Boolean) = when {
    isExpired -> StackStatusLabel(stringResource(Res.string.expired), StatusTone.ERROR)
    date != null -> Text(stringResource(Res.string.expires_3f79, date.asDate()))
    else -> Unit
}

@Composable
internal fun CertificateDetail(accountId: String, id: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<CertificateViewModel> { parametersOf(accountId, id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    SigningDetail(viewModel, state, onBack, snackbar) {
        CertificateScreen(
            state,
            isWriting,
            snackbar,
            onBack,
            viewModel::refresh,
            onFile = viewModel::download,
            onRevoke = { viewModel.askToDelete(AnalyticsButton.REVOKE) },
        )
        if (state.prompt != null) {
            ConfirmDialog(
                stringResource(Res.string.revoke_this_certificate),
                stringResource(Res.string.android_revoke_certificate_text),
                Res.string.revoke,
                viewModel::confirm,
                viewModel::closePrompt,
            )
        }
    }
}

@Composable
internal fun CertificateScreen(
    state: SigningDetailState<CertificateModel>,
    isWriting: Boolean,
    snackbar: StackSnackbarState,
    onBack: (() -> Unit)?,
    onRefresh: () -> Unit,
    onFile: (Boolean) -> Unit,
    onRevoke: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val certificate = state.item
    val isUsable = certificate?.isExpired(state.now) == false
    val copy = rememberCopy()
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.certificate),
                onBack = onBack,
                menu = detailMenu(onRefresh, Res.string.revoke, isUsable && state.canDelete && !isWriting, onRevoke),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing).takeIf { isWriting },
    ) { padding ->
        LoadedList(state.load, padding, onRefresh) {
            if (certificate == null) return@LoadedList
            item(key = "header") {
                SigningHeader(
                    StackIcons.ShieldLock,
                    certificate.displayName,
                    CertificateTypes.name(certificate.certificateType).asString(),
                    certificateStatus(certificate, state.now),
                )
            }
            if (isUsable) item(key = "file") { FileActions(state.isDownloading, enabled = !isWriting, onFile) }
            signingFacts(certificateFacts(certificate), copy)
        }
    }
}

internal fun certificateFacts(certificate: CertificateModel): List<SigningFact> = listOfNotNull(
    signingFact(Res.string.name, certificate.name.ifBlank { MISSING }),
    SigningFact(Res.string.type, CertificateTypes.name(certificate.certificateType)),
    certificate.platform?.let { SigningFact(Res.string.platform, Platforms.signingName(it)) },
    signingFact(Res.string.serial_number, certificate.serialNumber, isMonospaced = true, copies = true),
    signingFact(Res.string.expiration, certificate.expirationDate?.asDateTime()),
    signingFact(Res.string.id, certificate.id, isMonospaced = true, copies = true),
)

// Previews

internal val previewNow = Instant.parse("2026-12-20T10:00:00Z")

internal val previewCertificates = listOf(
    CertificateModel(
        "C1",
        "Northwind Labs",
        "Apple Distribution: Northwind Labs",
        "DISTRIBUTION",
        "UNIVERSAL",
        "4F2A9C",
        Instant.parse("2027-08-01T10:00:00Z"),
        isActivated = true,
    ),
    CertificateModel("C2", "Ana Souza", "", "IOS_DEVELOPMENT", "IOS", expirationDate = Instant.parse("2026-08-01T10:00:00Z")),
)

@StackScreenPreview
@Composable
private fun CertificatesPreview() = PreviewTheme {
    CertificatesScreen(
        SigningListState(LoadState(hasContent = true), previewCertificates, canAdd = true, now = previewNow),
        SigningListActions(),
        {},
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun AgreementPreview() = PreviewTheme {
    CertificatesScreen(
        SigningListState(LoadState(hasContent = true), needsAgreement = true),
        SigningListActions(),
        {},
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun CertificatePreview() = PreviewTheme {
    CertificateScreen(
        SigningDetailState(LoadState(hasContent = true), previewCertificates.first(), now = previewNow),
        isWriting = false,
        rememberStackSnackbarState(),
        {},
        {},
        {},
        {},
    )
}
