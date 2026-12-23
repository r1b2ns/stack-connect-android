package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.StatusLabelView
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.ProfileKind
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.bundle_id
import one.zerosixteen.stackconnect.core.resources.created
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_this_profile
import one.zerosixteen.stackconnect.core.resources.expiration
import one.zerosixteen.stackconnect.core.resources.expired_or_invalid_profiles_can_only_be
import one.zerosixteen.stackconnect.core.resources.id
import one.zerosixteen.stackconnect.core.resources.new_profile
import one.zerosixteen.stackconnect.core.resources.no_profiles
import one.zerosixteen.stackconnect.core.resources.no_provisioning_profiles_found_for_this
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.profile
import one.zerosixteen.stackconnect.core.resources.profiles
import one.zerosixteen.stackconnect.core.resources.search_profiles
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.this_action_cannot_be_undone
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.core.resources.uuid
import one.zerosixteen.stackconnect.feature.appstoreteam.CreateProfileRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.ProfileRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Panes
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

@Composable
internal fun ProfilesPanes(accountId: String, navigator: Navigator) = Panes(
    navigator,
    route = { ProfileRoute(accountId, it) },
    list = { selectedId, onOpen -> Profiles(accountId, navigator, onOpen, selectedId) },
    detail = { id, onBack -> ProfileDetail(accountId, id, onBack) },
)

@Composable
private fun Profiles(accountId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String?) {
    val viewModel = koinViewModel<ProfilesViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val share = rememberTextSharer()
    FeatureScreen(viewModel, snackbar) {
        ProfilesScreen(
            state,
            SigningListActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onOpen = {
                    viewModel.tap(AnalyticsButton.PROFILE)
                    onOpen(it.id)
                },
                onShareLink = { share(it, "") },
            ),
            onAdd = {
                viewModel.tap(AnalyticsButton.ADD)
                navigator.open(CreateProfileRoute(accountId))
            },
            snackbar,
            selectedId = selectedId,
        )
    }
}

@Composable
internal fun ProfilesScreen(
    state: SigningListState<ProvisioningProfileModel>,
    actions: SigningListActions<ProvisioningProfileModel>,
    onAdd: () -> Unit,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    val types = state.items
        .map { it.profileType }
        .distinct()
        .associateWith { ProfileKind.name(it).asString() }
    SigningListScreen(
        SigningListTexts(
            Res.string.profiles,
            Res.string.search_profiles,
            Res.string.no_profiles,
            Res.string.no_provisioning_profiles_found_for_this,
            StackIcons.VerifiedUser,
        ),
        state,
        actions,
        snackbar,
        id = { it.id },
        groups = state.items
            .groupBy { types[it.profileType] }
            .toList()
            .sortedByName { it.first.orEmpty() }
            .map { (type, items) -> type to items.sortedByName { it.name } },
        fields = { listOf(it.name, types[it.profileType], it.bundleId) },
        addAction = { StackFab(stringResource(Res.string.new_profile), StackIcons.Add, onAdd) },
        row = { ProfileItem(it, state.now, action, position) },
        modifier,
        selectedId,
    )
}

@Composable
private fun ProfileItem(profile: ProvisioningProfileModel, now: Instant, action: RowAction, position: RowPosition?) = StackRow(
    action = action,
    position = position,
    leading = { StackIcon(StackIcons.VerifiedUser, contentDescription = null) },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            profile.bundleId?.let { Text(it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), itemVerticalAlignment = Alignment.CenterVertically) {
                StatusLabelView(profile.label(now))
                // One word is enough for one that ended.
                if (!profile.isExpired(now)) Expiry(profile.expirationDate, isExpired = false)
            }
        }
    },
) { Text(profile.name) }

@Composable
internal fun ProfileDetail(accountId: String, id: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<ProfileViewModel> { parametersOf(accountId, id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    SigningDetail(viewModel, state, onBack, snackbar) {
        ProfileScreen(
            state,
            isWriting,
            snackbar,
            onBack,
            viewModel::refresh,
            onFile = viewModel::download,
            onDelete = { viewModel.askToDelete() },
        )
        if (state.prompt != null) {
            ConfirmDialog(
                stringResource(Res.string.delete_this_profile),
                stringResource(Res.string.this_action_cannot_be_undone),
                Res.string.delete,
                viewModel::confirm,
                viewModel::closePrompt,
            )
        }
    }
}

@Composable
internal fun ProfileScreen(
    state: SigningDetailState<ProvisioningProfileModel>,
    isWriting: Boolean,
    snackbar: StackSnackbarState,
    onBack: (() -> Unit)?,
    onRefresh: () -> Unit,
    onFile: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = state.item
    val copy = rememberCopy()
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.profile),
                onBack = onBack,
                menu = detailMenu(onRefresh, Res.string.delete, profile != null && state.canDelete && !isWriting, onDelete),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing).takeIf { isWriting },
    ) { padding ->
        LoadedList(state.load, padding, onRefresh) {
            if (profile == null) return@LoadedList
            val isUsable = profile.profileState == "ACTIVE" && !profile.isExpired(state.now)
            item(key = "header") {
                SigningHeader(
                    StackIcons.VerifiedUser,
                    profile.name,
                    ProfileKind.name(profile.profileType).asString(),
                    profile.label(state.now),
                )
            }
            item(key = "file") {
                if (isUsable) {
                    FileActions(state.isDownloading, enabled = !isWriting, onFile)
                } else {
                    StackSectionFooter(stringResource(Res.string.expired_or_invalid_profiles_can_only_be))
                }
            }
            signingFacts(profileFacts(profile), copy)
        }
    }
}

internal fun profileFacts(profile: ProvisioningProfileModel): List<SigningFact> = listOfNotNull(
    SigningFact(Res.string.type, ProfileKind.name(profile.profileType)),
    profile.platform?.let { SigningFact(Res.string.platform, Platforms.signingName(it)) },
    signingFact(Res.string.bundle_id, profile.bundleId, copies = true),
    signingFact(Res.string.uuid, profile.uuid, isMonospaced = true, copies = true),
    signingFact(Res.string.created, profile.createdDate?.asDateTime()),
    signingFact(Res.string.expiration, profile.expirationDate?.asDateTime()),
    signingFact(Res.string.id, profile.id, isMonospaced = true, copies = true),
)

// Previews

internal val previewProfiles = listOf(
    ProvisioningProfileModel(
        "P1",
        "Trailhead App Store",
        "IOS_APP_STORE",
        "ACTIVE",
        "IOS",
        "8f14e45f-ceea-467f-a0e6-000000000001",
        "com.northwind.trailhead",
        Instant.parse("2026-08-01T10:00:00Z"),
        Instant.parse("2027-08-01T10:00:00Z"),
    ),
    ProvisioningProfileModel("P2", "Trailhead Development", "IOS_APP_DEVELOPMENT", "INVALID", "IOS", bundleId = "com.northwind.trailhead"),
)

@StackScreenPreview
@Composable
private fun ProfilesPreview() = PreviewTheme {
    ProfilesScreen(
        SigningListState(LoadState(hasContent = true), previewProfiles, canAdd = true, now = previewNow),
        SigningListActions(),
        {},
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun ProfilePreview() = PreviewTheme {
    ProfileScreen(
        SigningDetailState(LoadState(hasContent = true), previewProfiles.first(), now = previewNow),
        isWriting = false,
        rememberStackSnackbarState(),
        {},
        {},
        {},
        {},
    )
}
