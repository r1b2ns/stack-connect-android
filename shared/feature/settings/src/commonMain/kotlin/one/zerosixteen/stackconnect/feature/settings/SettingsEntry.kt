package one.zerosixteen.stackconnect.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.theme.isDynamicColorAvailable
import one.zerosixteen.stackconnect.core.files.rememberLinkOpener
import one.zerosixteen.stackconnect.core.navigation.AccountsRoute
import one.zerosixteen.stackconnect.core.navigation.AuthenticatorSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.BackupImportRoute
import one.zerosixteen.stackconnect.core.navigation.BackupSource
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NetworkAuditRoute
import one.zerosixteen.stackconnect.core.navigation.PushSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.TipJarRoute
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.override
import one.zerosixteen.stackconnect.feature.settings.audit.AuditFilter
import one.zerosixteen.stackconnect.feature.settings.audit.AuditPane
import one.zerosixteen.stackconnect.feature.settings.audit.auditScreens
import one.zerosixteen.stackconnect.feature.settings.backup.BackupExportFlow
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportFlow
import one.zerosixteen.stackconnect.feature.settings.license.APP_LICENSE
import one.zerosixteen.stackconnect.feature.settings.license.LibraryLicenses
import one.zerosixteen.stackconnect.feature.settings.license.LicenseLinks
import one.zerosixteen.stackconnect.feature.settings.license.LicensePage
import one.zerosixteen.stackconnect.feature.settings.license.LicenseScreen
import one.zerosixteen.stackconnect.feature.settings.license.OpenSourceScreen
import one.zerosixteen.stackconnect.feature.settings.license.generated.openSourceLibraries
import one.zerosixteen.stackconnect.feature.settings.platform.rememberSystemPages
import one.zerosixteen.stackconnect.feature.settings.root.AnalyticsOptOut
import one.zerosixteen.stackconnect.feature.settings.root.SettingsActions
import one.zerosixteen.stackconnect.feature.settings.root.SettingsPlace
import one.zerosixteen.stackconnect.feature.settings.root.SettingsScreen
import one.zerosixteen.stackconnect.feature.settings.root.SettingsViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Serializable
internal data object LicenseRoute : Route

/** The libraries in the app and their licenses. */
@Serializable
internal data object OpenSourceRoute : Route

/** One library of [OpenSourceRoute]. */
@Serializable
internal data class LibraryLicenseRoute(val name: String, val license: String) : Route

/** Only what the app told Google Analytics. */
@Serializable
internal data object TelemetryAuditRoute : Route

@Serializable
internal data object BackupExportRoute : Route

/** The Settings tab and what belongs to no other feature: backups, the audit and the licenses. */
internal class SettingsEntry : FeatureEntry {
    override val roots: Map<TopLevelDestination, @Composable (Navigator) -> Unit> =
        mapOf(TopLevelDestination.SETTINGS to { SettingsRoot(it) })

    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<BackupExportRoute> { BackupExportFlow(navigator) }
        composable<BackupImportRoute> { BackupImportFlow(it.toRoute<BackupImportRoute>().source, navigator) }
        auditScreens(navigator)
        composable<TelemetryAuditRoute> { AuditPane(AuditFilter.TELEMETRY, navigator) }
        composable<LicenseRoute> {
            TrackedScreen(AnalyticsScreen.LICENSE) { LicenseScreen(APP_LICENSE, navigator::back) }
        }
        composable<OpenSourceRoute> {
            val open = { name: String, license: String -> navigator.open(LibraryLicenseRoute(name, license)) }
            OpenSourceScreen(openSourceLibraries, open, navigator::back)
        }
        composable<LibraryLicenseRoute> { LibraryLicense(it.toRoute<LibraryLicenseRoute>(), navigator) }
    }
}

@Composable
private fun LibraryLicense(route: LibraryLicenseRoute, navigator: Navigator) {
    val dispatchers = koinInject<AppDispatchers>()
    val page by produceState<LicensePage?>(null, route) {
        value = withContext(dispatchers.io) { LibraryLicenses.page(route.name, route.license) }
    }
    LicenseScreen(route.name, route.license, page?.texts, page?.links ?: LicenseLinks(), rememberLinkOpener(), navigator::back)
}

@Composable
private fun SettingsRoot(navigator: Navigator) {
    val viewModel = koinViewModel<SettingsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val openLink = rememberLinkOpener()
    var showsOptOut by rememberSaveable { mutableStateOf(false) }
    TrackedScreen(AnalyticsScreen.SETTINGS) {
        SettingsScreen(
            state,
            koinInject(),
            rememberSystemPages(),
            isDynamicColorAvailable,
            SettingsActions(
                onOpen = { place ->
                    place.button?.let(viewModel::tap)
                    if (place == SettingsPlace.GITHUB) openLink(PROJECT_URL) else navigator.open(place.route)
                },
                onAsksBeforeReview = viewModel::setAsksBeforeReview,
                onLock = viewModel::setLock,
                onLockInterval = viewModel::setLockInterval,
                onOpenScreenLock = viewModel::openScreenLockSettings,
                onShareAnalytics = { viewModel.setSharesAnalytics(true) },
                onStopAnalytics = { showsOptOut = true },
                onDynamicColor = viewModel::setUsesDynamicColor,
                onSystemPage = { viewModel.tap(AnalyticsButton.OPEN_SYSTEM_SETTINGS) },
                onAskDeleteAll = viewModel::askDeleteAll,
                onDeleteAll = viewModel::deleteAll,
                onCloseDialog = viewModel::closeDialog,
                onOpenInspector = viewModel::openInspector,
            ),
        )
    }
    if (showsOptOut) {
        OptOut(state.hasAudit, viewModel, onOpenAudit = { navigator.open(TelemetryAuditRoute) }, onClose = { showsOptOut = false })
    }
}

@Composable
private fun OptOut(hasAudit: Boolean, viewModel: SettingsViewModel, onOpenAudit: () -> Unit, onClose: () -> Unit) =
    TrackedScreen(AnalyticsScreen.ANALYTICS_OPT_OUT) {
        fun tap(button: AnalyticsButton) = viewModel.tap(button, AnalyticsScreen.ANALYTICS_OPT_OUT)

        AnalyticsOptOut(
            hasAudit,
            onNext = { tap(AnalyticsButton.NEXT) },
            onTurnOff = {
                // Counted before the analytics stop.
                tap(AnalyticsButton.TURN_OFF_ANALYTICS)
                onClose()
                viewModel.setSharesAnalytics(false)
            },
            onKeepOn = {
                tap(AnalyticsButton.KEEP_ANALYTICS_ON)
                onClose()
            },
            onOpenAudit = {
                tap(AnalyticsButton.NETWORK_AUDIT)
                onClose()
                onOpenAudit()
            },
        )
    }

private val SettingsPlace.route: Route
    get() = when (this) {
        SettingsPlace.ACCOUNTS -> AccountsRoute()
        SettingsPlace.PUSH -> PushSettingsRoute()
        SettingsPlace.AUTHENTICATOR -> AuthenticatorSettingsRoute
        SettingsPlace.AUDIT -> NetworkAuditRoute
        SettingsPlace.EXPORT_BACKUP -> BackupExportRoute
        SettingsPlace.IMPORT_BACKUP -> BackupImportRoute(BackupSource.SETTINGS)
        SettingsPlace.TIP_JAR -> TipJarRoute
        SettingsPlace.LICENSE, SettingsPlace.GITHUB -> LicenseRoute
        SettingsPlace.OPEN_SOURCE -> OpenSourceRoute
    }

private const val PROJECT_URL = "https://github.com/r1b2ns/stack-connect-android"
