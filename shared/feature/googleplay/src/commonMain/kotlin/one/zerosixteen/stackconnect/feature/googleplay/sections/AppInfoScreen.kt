package one.zerosixteen.stackconnect.feature.googleplay.sections

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ktor.client.request.header
import io.ktor.http.isSuccess
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.opens
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppDetailsModel
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_play_no_app_opens_it
import one.zerosixteen.stackconnect.core.resources.app_details
import one.zerosixteen.stackconnect.core.resources.contact_details
import one.zerosixteen.stackconnect.core.resources.default_language
import one.zerosixteen.stackconnect.core.resources.email
import one.zerosixteen.stackconnect.core.resources.google_play_couldnt_load_this
import one.zerosixteen.stackconnect.core.resources.not_set
import one.zerosixteen.stackconnect.core.resources.package_name
import one.zerosixteen.stackconnect.core.resources.phone
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.shown_to_users_on_your_google_play_store
import one.zerosixteen.stackconnect.core.resources.store
import one.zerosixteen.stackconnect.core.resources.syncing_app_details
import one.zerosixteen.stackconnect.core.resources.website
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view_this
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class AppInfoViewModel(
    accountId: String,
    packageName: String,
    private val apps: PlayAppRepository,
    access: PlayAccess,
    reads: EditReads,
    tracker: AnalyticsTracker,
) : SectionViewModel<GooglePlayAppDetailsModel>(accountId, packageName, access, reads, tracker, AnalyticsScreen.GOOGLE_PLAY_APP_INFO) {
    override val stored = apps.observeDetails(accountId, packageName)

    init {
        load()
    }

    override suspend fun read(account: AccountModel) = apps.refreshDetails(account, packageName)

    fun open(browser: UriHandler, address: String) {
        if (!browser.opens(address)) tell(Res.string.android_play_no_app_opens_it)
    }
}

@Composable
internal fun AppInfo(accountId: String, packageName: String, navigator: Navigator) {
    val viewModel = koinViewModel<AppInfoViewModel> { parametersOf(accountId, packageName) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    val copy = rememberCopy()
    FeatureScreen(viewModel, snackbar) {
        AppInfoScreen(
            packageName,
            state,
            snackbar,
            AppInfoActions(
                navigator::back,
                viewModel::refresh,
                {
                    viewModel.tap(AnalyticsButton.COPY)
                    copy(packageName)
                },
                { viewModel.open(browser, it) },
                viewModel::tap,
            ),
        )
    }
}

internal class AppInfoActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onCopyPackage: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
)

@Composable
internal fun AppInfoScreen(
    packageName: String,
    state: SectionState<GooglePlayAppDetailsModel>,
    snackbar: StackSnackbarState,
    actions: AppInfoActions,
) = StackScaffold(
    topBar = { behavior ->
        StackTopAppBar(
            stringResource(Res.string.app_details),
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            scrollBehavior = behavior,
        )
    },
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing_app_details).takeIf { state.isSyncing && state.content != null },
) { padding ->
    SectionContent(state, padding, actions.onRefresh, actions.onTap) { details, header ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
            header()
            item(key = "store") {
                StackSectionHeader(stringResource(Res.string.store))
                StackCopyableRow(
                    stringResource(Res.string.package_name),
                    packageName,
                    actions.onCopyPackage,
                    isMonospaced = true,
                    position = RowPosition(0, 2),
                )
                StackListRow(
                    stringResource(Res.string.default_language),
                    subtitle = details.defaultLanguage?.let { "${languageName(it)} ($it)" } ?: stringResource(Res.string.not_set),
                    position = RowPosition(1, 2),
                )
            }
            item(key = "contact") {
                StackSectionHeader(stringResource(Res.string.contact_details))
                val contacts = Contact.entries
                contacts.forEachIndexed { index, contact ->
                    ContactRow(contact, contact.value(details), RowPosition(index, contacts.size), actions.onOpen)
                }
                StackSectionFooter(stringResource(Res.string.shown_to_users_on_your_google_play_store))
            }
        }
    }
}

@Composable
private fun ContactRow(contact: Contact, value: String?, position: RowPosition, onOpen: (String) -> Unit) {
    val address = value?.let(contact::address)
    StackRow(
        action = address?.let { RowAction.Click { onOpen(it) } } ?: RowAction.None,
        position = position,
        leading = { StackIcon(contact.icon, contentDescription = null) },
        trailing = address?.let { { StackIcon(StackIcons.OpenInNew, contentDescription = null) } },
        supporting = {
            when {
                value == null -> Text(stringResource(Res.string.not_set))
                address == null -> SelectionContainer { Text(value) }
                else -> Text(value)
            }
        },
    ) { Text(stringResource(contact.title)) }
}

internal enum class Contact(val title: StringResource, val icon: DrawableResource) {
    EMAIL(Res.string.email, StackIcons.MailFilled),
    PHONE(Res.string.phone, StackIcons.Smartphone),
    WEBSITE(Res.string.website, StackIcons.Language),
    ;

    fun value(details: GooglePlayAppDetailsModel): String? = when (this) {
        EMAIL -> details.contactEmail
        PHONE -> details.contactPhone
        WEBSITE -> details.contactWebsite
    }?.trim()?.ifEmpty { null }

    /** What the system can open. `null` for a value that is no safe address: it only shows. */
    fun address(value: String): String? = when (this) {
        EMAIL -> "mailto:$value".takeIf { emailShape.matches(value) }
        PHONE -> value.filter { it.isDigit() || it == '+' }.takeIf { it.length >= SHORTEST_PHONE }?.let { "tel:$it" }
        WEBSITE -> value.takeIf(::isWebAddress)
    }

    private companion object {
        const val SHORTEST_PHONE = 3
        val emailShape = Regex("""[^\s@?&]+@[^\s@?&]+\.[^\s@?&]+""")
    }
}

internal fun isWebAddress(value: String): Boolean =
    (value.startsWith("https://", ignoreCase = true) || value.startsWith("http://", ignoreCase = true)) && value.none(Char::isWhitespace)

// Previews

private val previewDetails = GooglePlayAppDetailsModel(
    "com.northwind.trailhead",
    "en-US",
    "android-support@northwind.example",
    null,
    "https://trailhead.northwind.example",
)

@Composable
private fun PreviewInfo(state: SectionState<GooglePlayAppDetailsModel>) =
    PreviewTheme { AppInfoScreen("com.northwind.trailhead", state, rememberStackSnackbarState(), AppInfoActions()) }

@StackScreenPreview
@Composable
private fun AppInfoPreview() = PreviewInfo(SectionState(previewDetails, isLoading = false))

@StackScreenPreview
@Composable
private fun AppInfoDeniedPreview() =
    PreviewInfo(SectionState(denial = UiText.of(Res.string.you_dont_have_permission_to_view_this), isLoading = false))

@StackScreenPreview
@Composable
private fun AppInfoFailedPreview() =
    PreviewInfo(SectionState(isLoading = false, failure = PlayFailure(UiText.of(Res.string.google_play_couldnt_load_this))))
