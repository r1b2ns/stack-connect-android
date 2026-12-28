package one.zerosixteen.stackconnect.feature.appstoreteam.offercodes

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.providers.appstore.CustomCodeModel
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeEnvironment
import one.zerosixteen.stackconnect.core.providers.appstore.OneTimeCodeBatchModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.active
import one.zerosixteen.stackconnect.core.resources.android_offer_codes
import one.zerosixteen.stackconnect.core.resources.android_offer_codes_count
import one.zerosixteen.stackconnect.core.resources.android_offer_custom_codes
import one.zerosixteen.stackconnect.core.resources.android_offer_custom_codes_footer
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivate
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivate_batch_message
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivate_batch_title
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivate_code_message
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivate_code_title
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivate_offer
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivate_offer_message
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivate_offer_title
import one.zerosixteen.stackconnect.core.resources.android_offer_generate
import one.zerosixteen.stackconnect.core.resources.android_offer_inactive_notice
import one.zerosixteen.stackconnect.core.resources.android_offer_intro_offer
import one.zerosixteen.stackconnect.core.resources.android_offer_no_batches
import one.zerosixteen.stackconnect.core.resources.android_offer_no_custom_codes
import one.zerosixteen.stackconnect.core.resources.android_offer_one_time_codes
import one.zerosixteen.stackconnect.core.resources.android_offer_one_time_footer
import one.zerosixteen.stackconnect.core.resources.android_offer_redemptions
import one.zerosixteen.stackconnect.core.resources.android_offer_share_codes
import one.zerosixteen.stackconnect.core.resources.android_offer_share_text
import one.zerosixteen.stackconnect.core.resources.android_offer_who_can_redeem
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.core.resources.expires_3f79
import one.zerosixteen.stackconnect.core.resources.inactive
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.sandbox
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.status
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ActionRow
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate
import kotlin.time.Instant

@Composable
internal fun OfferDetail(source: OfferSource, onBack: () -> Unit) {
    val viewModel = koinViewModel<OfferDetailViewModel> { parametersOf(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val share = rememberTextSharer()
    val copy = rememberCopy()
    val subject = stringResource(Res.string.android_offer_codes)
    val shareText = stringResource(Res.string.android_offer_share_text)
    FeatureScreen(viewModel, snackbar) {
        OfferDetailScreen(
            state,
            OfferDetailActions(
                onBack = onBack,
                onRefresh = viewModel::refresh,
                onForm = viewModel::openForm,
                onDeactivate = viewModel::askToDeactivate,
                onShareCode = { row ->
                    viewModel.tapShare()
                    val code = row.code.code ?: return@OfferDetailActions
                    share(shareText.format(state.appName ?: MISSING, code, row.url.orEmpty()).trim(), subject)
                },
                onCopyCode = { row -> row.code.code?.let(copy) },
                onShareBatch = viewModel::shareBatch,
            ),
            snackbar,
        )
        ExportFiles(viewModel.exports, viewModel::onSaved)
        state.prompt?.let { DeactivationDialog(it, viewModel::confirmDeactivation, viewModel::closePrompt) }
        when (state.form) {
            CodeForm.CUSTOM -> ScreenScope { NewCustomCode(source.accountId, source.offerId, viewModel::closeForm) }
            CodeForm.BATCH -> ScreenScope { NewBatch(source.accountId, source.offerId, viewModel::closeForm) }
            null -> Unit
        }
    }
}

/** Every deactivation is for good: the dialog says so. */
@Composable
private fun DeactivationDialog(what: Deactivation, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val (title, message) = when (what) {
        Deactivation.Offer -> stringResource(Res.string.android_offer_deactivate_offer_title) to
            stringResource(Res.string.android_offer_deactivate_offer_message)

        is Deactivation.Custom -> stringResource(Res.string.android_offer_deactivate_code_title, what.code.code ?: MISSING) to
            stringResource(Res.string.android_offer_deactivate_code_message)

        is Deactivation.Batch -> stringResource(Res.string.android_offer_deactivate_batch_title) to
            stringResource(Res.string.android_offer_deactivate_batch_message)
    }
    StackConfirmDialog(
        title = title,
        message = message,
        confirmText = stringResource(Res.string.android_offer_deactivate),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        isDestructive = true,
    )
}

internal class OfferDetailActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onForm: (CodeForm) -> Unit = {},
    val onDeactivate: (Deactivation) -> Unit = {},
    val onShareCode: (CustomCodeRow) -> Unit = {},
    val onCopyCode: (CustomCodeRow) -> Unit = {},
    val onShareBatch: (OneTimeCodeBatchModel) -> Unit = {},
)

@Composable
internal fun OfferDetailScreen(
    state: OfferDetailState,
    actions: OfferDetailActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            state.offer?.name ?: stringResource(Res.string.android_offer_codes),
            subtitle = state.appName,
            onBack = actions.onBack,
            menu = listOfNotNull(
                listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh)),
                listOf(
                    StackAction(stringResource(Res.string.android_offer_deactivate_offer), StackIcons.Block, isDestructive = true) {
                        actions.onDeactivate(Deactivation.Offer)
                    },
                ).takeIf { state.canEdit && state.offer?.isInactive == false && state.busyId == null },
            ),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    LoadedList(state.load, padding, actions.onRefresh) {
        item(key = "summary") { Summary(state) }
        item(key = "custom-header") {
            SectionWithButton(Res.string.android_offer_custom_codes, Res.string.create, state.canAdd) {
                actions.onForm(CodeForm.CUSTOM)
            }
        }
        if (state.customCodes.isEmpty()) {
            item(key = "custom-none") { StackPlaceholderRow(stringResource(Res.string.android_offer_no_custom_codes)) }
        }
        stackGroup(state.customCodes, key = { "custom-${it.code.id}" }) { row, position -> CustomCodeItem(row, position, state, actions) }
        item(key = "custom-footer") { StackSectionFooter(stringResource(Res.string.android_offer_custom_codes_footer)) }
        item(key = "batch-header") {
            SectionWithButton(Res.string.android_offer_one_time_codes, Res.string.android_offer_generate, state.canAdd) {
                actions.onForm(CodeForm.BATCH)
            }
        }
        if (state.batches.isEmpty()) {
            item(key = "batch-none") { StackPlaceholderRow(stringResource(Res.string.android_offer_no_batches)) }
        }
        stackGroup(state.batches, key = { "batch-${it.id}" }) { batch, position -> BatchItem(batch, position, state, actions) }
        item(key = "batch-footer") { StackSectionFooter(stringResource(Res.string.android_offer_one_time_footer)) }
    }
}

@Composable
private fun Summary(state: OfferDetailState) = Column {
    val offer = state.offer ?: return@Column
    if (offer.isInactive) StackNoticeRow(stringResource(Res.string.android_offer_inactive_notice))
    val status = stringResource(if (offer.isInactive) Res.string.inactive else Res.string.active)
    val rows = listOfNotNull(
        stringResource(Res.string.status) to listOfNotNull(status, offer.benefit?.asString()).joinToString(" · "),
        stringResource(Res.string.android_offer_who_can_redeem) to
            offer.customers
                .map { it.asString() }
                .joinToString(", ")
                .ifEmpty { MISSING },
        offer.introEligibility?.label?.let { stringResource(Res.string.android_offer_intro_offer) to stringResource(it) },
        offer.codeCount?.let { stringResource(Res.string.android_offer_codes) to it.asString() },
    )
    rows.forEachIndexed { index, (title, value) ->
        StackListRow(title, subtitle = value, position = RowPosition(index, rows.size))
    }
}

@Composable
private fun SectionWithButton(title: StringResource, button: StringResource, isShown: Boolean, onClick: () -> Unit) =
    StackSectionHeader(stringResource(title)) {
        if (isShown) StackButton(stringResource(button), onClick, emphasis = ButtonEmphasis.TEXT, icon = StackIcons.Add)
    }

@Composable
private fun CustomCodeItem(row: CustomCodeRow, position: RowPosition, state: OfferDetailState, actions: OfferDetailActions) {
    val code = row.code
    val isBusy = code.id == state.busyId
    val share = StackAction(stringResource(Res.string.share), StackIcons.Share) { actions.onShareCode(row) }
    val copy = StackAction(stringResource(Res.string.copy), StackIcons.ContentCopy) { actions.onCopyCode(row) }
    val deactivate = StackAction(stringResource(Res.string.android_offer_deactivate), StackIcons.Block, isDestructive = true) {
        actions.onDeactivate(Deactivation.Custom(code))
    }
    val available = when {
        isBusy -> emptyList()
        code.isInactive -> listOf(copy)
        state.canEdit -> listOf(share, copy, deactivate)
        else -> listOf(share, copy)
    }
    ActionRow(
        actions = available,
        swipe = share,
        action = RowAction.Click { if (code.isInactive) actions.onCopyCode(row) else actions.onShareCode(row) },
        position = position,
        name = code.code ?: MISSING,
        isBusy = isBusy,
        supporting = {
            Text(
                listOfNotNull(
                    code.redemptionLimit?.let { stringResource(Res.string.android_offer_redemptions, it.formatted()) },
                    code.expirationDate?.let { stringResource(Res.string.expires_3f79, it.asShownDate()) },
                    stringResource(Res.string.inactive).takeIf { code.isInactive },
                ).joinToString(" · ").ifEmpty { MISSING },
            )
        },
    ) { Text(code.code ?: MISSING) }
}

@Composable
private fun BatchItem(batch: OneTimeCodeBatchModel, position: RowPosition, state: OfferDetailState, actions: OfferDetailActions) {
    val isBusy = batch.id == state.busyId
    val share = StackAction(stringResource(Res.string.android_offer_share_codes), StackIcons.Share, isEnabled = !state.isPreparing) {
        actions.onShareBatch(batch)
    }
    val deactivate = StackAction(stringResource(Res.string.android_offer_deactivate), StackIcons.Block, isDestructive = true) {
        actions.onDeactivate(Deactivation.Batch(batch))
    }
    val available = when {
        isBusy -> emptyList()
        batch.isInactive -> emptyList()
        state.canEdit -> listOf(share, deactivate)
        else -> listOf(share)
    }
    val title = batch.count?.let { stringResource(Res.string.android_offer_codes_count, it.formatted()) } ?: MISSING
    ActionRow(
        actions = available,
        swipe = share,
        action = if (batch.isInactive) RowAction.None else RowAction.Click { actions.onShareBatch(batch) },
        position = position,
        name = title,
        isBusy = isBusy,
        supporting = {
            Text(
                listOfNotNull(
                    batch.createdDate?.asDate(),
                    batch.expirationDate?.let { stringResource(Res.string.expires_3f79, it.asShownDate()) },
                    stringResource(Res.string.sandbox).takeIf { batch.environment == OfferCodeEnvironment.SANDBOX },
                    stringResource(Res.string.inactive).takeIf { batch.isInactive },
                ).joinToString(" · ").ifEmpty { MISSING },
            )
        },
    ) { Text(title) }
}

@StackScreenPreview
@Composable
private fun OfferDetailPreview() = PreviewTheme {
    val now = Instant.fromEpochSeconds(1_798_761_600)
    OfferDetailScreen(
        OfferDetailState(
            LoadState(hasContent = true),
            "Trailhead",
            previewOffers.first(),
            customCodes = listOf(
                CustomCodeRow(CustomCodeModel("c1", "HIKERS2027", 25, now, LocalDate.of(2027, 3, 31), isActive = true), null),
                CustomCodeRow(CustomCodeModel("c2", "SUMMIT", 5, now, null, isActive = false), null),
            ),
            batches = listOf(
                OneTimeCodeBatchModel("b1", 500, now, LocalDate.of(2027, 2, 28), isActive = true, OfferCodeEnvironment.PRODUCTION),
            ),
            canEdit = true,
        ),
        OfferDetailActions(),
        rememberStackSnackbarState(),
    )
}
