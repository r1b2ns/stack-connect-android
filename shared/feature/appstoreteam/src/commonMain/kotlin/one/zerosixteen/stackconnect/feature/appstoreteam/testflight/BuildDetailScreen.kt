package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.catalog.BuildStates
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.BetaBuildLocalizationModel
import one.zerosixteen.stackconnect.core.model.BuildDetailModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.audience
import one.zerosixteen.stackconnect.core.resources.auto_notify_testers
import one.zerosixteen.stackconnect.core.resources.beta_groups_8ed7
import one.zerosixteen.stackconnect.core.resources.beta_review
import one.zerosixteen.stackconnect.core.resources.build_number
import one.zerosixteen.stackconnect.core.resources.empty
import one.zerosixteen.stackconnect.core.resources.expire_build
import one.zerosixteen.stackconnect.core.resources.expired
import one.zerosixteen.stackconnect.core.resources.expired_builds_cannot_be_installed_by
import one.zerosixteen.stackconnect.core.resources.expires
import one.zerosixteen.stackconnect.core.resources.expiring_a_build_immediately_prevents
import one.zerosixteen.stackconnect.core.resources.external
import one.zerosixteen.stackconnect.core.resources.external_state
import one.zerosixteen.stackconnect.core.resources.internal
import one.zerosixteen.stackconnect.core.resources.internal_state
import one.zerosixteen.stackconnect.core.resources.marketing_version
import one.zerosixteen.stackconnect.core.resources.min_macos
import one.zerosixteen.stackconnect.core.resources.min_os_version
import one.zerosixteen.stackconnect.core.resources.min_visionos
import one.zerosixteen.stackconnect.core.resources.no
import one.zerosixteen.stackconnect.core.resources.options
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.platform_compatibility
import one.zerosixteen.stackconnect.core.resources.processing
import one.zerosixteen.stackconnect.core.resources.state
import one.zerosixteen.stackconnect.core.resources.submitted
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.uploaded
import one.zerosixteen.stackconnect.core.resources.uses_non_exempt_encryption
import one.zerosixteen.stackconnect.core.resources.version
import one.zerosixteen.stackconnect.core.resources.what_to_test
import one.zerosixteen.stackconnect.core.resources.yes
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onBack `null` when the build is beside the list. */
@Composable
internal fun BuildDetail(accountId: String, appId: String, buildId: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<BuildDetailViewModel> { parametersOf(accountId, appId, buildId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        BuildDetailScreen(state, snackbar, onBack, viewModel::refresh, { state.detail?.build?.let(viewModel::askToExpire) })
        ExpiryDialog(viewModel, stringResource(Res.string.expired_builds_cannot_be_installed_by))
    }
}

@Composable
internal fun BuildDetailScreen(
    state: BuildDetailState,
    snackbar: StackSnackbarState,
    onBack: (() -> Unit)?,
    onRefresh: () -> Unit,
    onExpire: () -> Unit,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            state.detail
                ?.build
                ?.displayVersion
                .orEmpty(),
            onBack = onBack,
            menu = refreshMenu(onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.isExpiring || (state.load.isRefreshing && state.load.hasContent) },
) { padding ->
    LoadedList(state.load, padding, onRefresh) {
        val (build, groups, texts) = state.detail ?: return@LoadedList
        section(Res.string.version, versionFacts(build))
        section(Res.string.platform_compatibility, platformFacts(build))
        section(Res.string.beta_review, reviewFacts(build))
        section(Res.string.options, optionFacts(build))
        if (groups.isNotEmpty()) {
            item(key = "groups") { StackSectionHeader("${stringResource(Res.string.beta_groups_8ed7)} (${groups.size})") }
            stackGroup(groups, key = { it.id }) { group, position ->
                StackListRow(
                    group.name,
                    subtitle = stringResource(if (group.isInternalGroup) Res.string.internal else Res.string.external),
                    leading = { StackIcon(group.icon, contentDescription = null) },
                    position = position,
                )
            }
        }
        if (texts.isNotEmpty()) {
            item(key = "texts") { StackSectionHeader(stringResource(Res.string.what_to_test)) }
            stackGroup(texts, key = { it.id }) { text, position ->
                StackListRow(
                    text.whatsNew?.ifBlank { null } ?: stringResource(Res.string.empty),
                    overline = languageName(text.locale),
                    position = position,
                )
            }
        }
        if (state.canExpire) {
            item(key = "expire") {
                StackButton(
                    stringResource(Res.string.expire_build),
                    onExpire,
                    Modifier.fillMaxWidth().padding(horizontal = screenMargin()).padding(top = Spacing.xl),
                    emphasis = ButtonEmphasis.OUTLINED,
                    enabled = !state.isExpiring,
                )
                StackSectionFooter(stringResource(Res.string.expiring_a_build_immediately_prevents))
            }
        }
    }
}

/** A name and what is known about it. */
internal class Fact(val title: StringResource, val value: UiText, val tone: StatusTone? = null)

internal fun fact(title: StringResource, value: String?): Fact? = value?.let { Fact(title, UiText.Plain(it)) }

private fun fact(title: StringResource, label: StatusLabel) = Fact(title, label.text, label.tone)

private fun fact(title: StringResource, isOn: Boolean?): Fact? =
    isOn?.let { Fact(title, UiText.of(if (it) Res.string.yes else Res.string.no)) }

/** Facts one under the other, or nothing when there are none. */
internal fun LazyListScope.section(title: StringResource, facts: List<Fact>) {
    if (facts.isEmpty()) return
    item(key = title.key) { StackSectionHeader(stringResource(title)) }
    stackGroup(facts, key = { "${title.key}-${it.title.key}" }) { fact, position -> FactRow(fact, position) }
}

@Composable
internal fun FactRow(fact: Fact, position: RowPosition) = if (fact.tone == null) {
    StackListRow(stringResource(fact.title), value = fact.value.asString(), position = position)
} else {
    StackListRow(
        stringResource(fact.title),
        badge = { StackStatusLabel(fact.value.asString(), fact.tone) },
        position = position,
    )
}

private fun versionFacts(build: BuildModel) = listOfNotNull(
    fact(Res.string.marketing_version, build.marketingVersion ?: MISSING),
    fact(Res.string.build_number, build.version ?: MISSING),
    fact(Res.string.uploaded, build.uploadedDate?.asDateTime()),
    fact(Res.string.expires, build.expirationDate?.asDateTime()),
    if (build.isExpired) fact(Res.string.state, StatusLabel(UiText.of(Res.string.expired), StatusTone.NEUTRAL)) else null,
)

private fun platformFacts(build: BuildModel) = listOfNotNull(
    Fact(Res.string.platform, Platforms.name(build.platform)),
    fact(Res.string.min_os_version, build.minOsVersion),
    fact(Res.string.min_macos, build.computedMinMacOsVersion),
    fact(Res.string.min_visionos, build.computedMinVisionOsVersion),
)

private fun reviewFacts(build: BuildModel): List<Fact> {
    val external = build.externalBuildState?.takeIf { it != "NOT_APPLICABLE" }
    if (build.processingState == null && external == null && build.internalBuildState == null) return emptyList()
    return listOfNotNull(
        build.processingState?.let { fact(Res.string.processing, BuildStates.processing(it)) },
        external?.let { fact(Res.string.external_state, BuildStates.beta(it)) },
        build.internalBuildState?.let { fact(Res.string.internal_state, BuildStates.beta(it)) },
        build.betaReviewState?.let { fact(Res.string.beta_review, BuildStates.betaReview(it)) },
        fact(Res.string.submitted, build.submittedDate?.asDateTime()),
    )
}

private fun optionFacts(build: BuildModel) = listOfNotNull(
    build.buildAudienceType?.let { Fact(Res.string.audience, BuildStates.audience(it)) },
    fact(Res.string.auto_notify_testers, build.autoNotifyEnabled),
    fact(Res.string.uses_non_exempt_encryption, build.usesNonExemptEncryption),
)

@StackScreenPreview
@Composable
private fun BuildDetailPreview() = PreviewTheme {
    BuildDetailScreen(
        BuildDetailState(
            LoadState(hasContent = true),
            BuildDetailModel(
                previewBuilds[0].copy(
                    expirationDate = previewBuilds[0].uploadedDate,
                    minOsVersion = "17.0",
                    betaReviewState = "APPROVED",
                    usesNonExemptEncryption = false,
                    autoNotifyEnabled = true,
                    buildAudienceType = "APP_STORE_ELIGIBLE",
                ),
                previewGroups.take(2),
                listOf(BetaBuildLocalizationModel("1", "en-US", "Try the new map and tell us how it feels on a long hike.")),
            ),
            canExpire = true,
        ),
        rememberStackSnackbarState(),
        {},
        {},
        {},
    )
}
