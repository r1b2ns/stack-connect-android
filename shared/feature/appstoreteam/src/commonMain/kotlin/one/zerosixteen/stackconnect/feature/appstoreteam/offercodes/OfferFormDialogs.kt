package one.zerosixteen.stackconnect.feature.appstoreteam.offercodes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.allCaps
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackDateDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeEnvironment
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCustomerEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.OfferDuration
import one.zerosixteen.stackconnect.core.providers.appstore.OfferIntroEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_offer_choose_one
import one.zerosixteen.stackconnect.core.resources.android_offer_code_hint
import one.zerosixteen.stackconnect.core.resources.android_offer_custom_code
import one.zerosixteen.stackconnect.core.resources.android_offer_environment
import one.zerosixteen.stackconnect.core.resources.android_offer_expiration_limit
import one.zerosixteen.stackconnect.core.resources.android_offer_expires_toggle
import one.zerosixteen.stackconnect.core.resources.android_offer_free_everywhere
import one.zerosixteen.stackconnect.core.resources.android_offer_free_period
import one.zerosixteen.stackconnect.core.resources.android_offer_generate
import one.zerosixteen.stackconnect.core.resources.android_offer_intro_offer
import one.zerosixteen.stackconnect.core.resources.android_offer_limit_range
import one.zerosixteen.stackconnect.core.resources.android_offer_new
import one.zerosixteen.stackconnect.core.resources.android_offer_number_of_codes
import one.zerosixteen.stackconnect.core.resources.android_offer_one_time_codes
import one.zerosixteen.stackconnect.core.resources.android_offer_one_time_footer
import one.zerosixteen.stackconnect.core.resources.android_offer_redemption_limit
import one.zerosixteen.stackconnect.core.resources.android_offer_reference_name
import one.zerosixteen.stackconnect.core.resources.android_offer_reference_name_hint
import one.zerosixteen.stackconnect.core.resources.android_offer_subscription
import one.zerosixteen.stackconnect.core.resources.android_offer_who_can_redeem
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.core.resources.expiration_date
import one.zerosixteen.stackconnect.core.resources.production
import one.zerosixteen.stackconnect.core.resources.sandbox
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate

// New offer

@Composable
internal fun NewOffer(accountId: String, subscriptions: List<SubscriptionModel>, onClose: (Boolean) -> Unit) {
    val viewModel = koinViewModel<NewOfferViewModel> { parametersOf(accountId, subscriptions) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose(true) }
    FeatureScreen(viewModel, snackbar) {
        NewOfferDialog(
            state,
            viewModel.subscriptions,
            viewModel.name,
            isSaving,
            NewOfferActions(viewModel::change, viewModel::toggle, viewModel::create) {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose(false)
            },
        )
    }
}

internal class NewOfferActions(
    val onChange: ((NewOfferState) -> NewOfferState) -> Unit = {},
    val onToggle: (OfferCustomerEligibility, Boolean) -> Unit = { _, _ -> },
    val onCreate: () -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun NewOfferDialog(
    state: NewOfferState,
    subscriptions: List<SubscriptionModel>,
    name: DraftField,
    isSaving: Boolean,
    actions: NewOfferActions,
) = StackFormDialog(
    stringResource(Res.string.android_offer_new),
    actions.onClose,
    stringResource(Res.string.create),
    actions.onCreate,
    hasChanges = name.isChanged,
    isSaving = isSaving,
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        StackDropdownField(
            stringResource(Res.string.android_offer_subscription),
            subscriptions,
            subscriptions.firstOrNull { it.id == state.subscriptionId },
            { it.name ?: it.productId ?: MISSING },
            { subscription -> actions.onChange { it.copy(subscriptionId = subscription.id) } },
            Modifier.fillMaxWidth(),
            enabled = !isSaving,
        )
        StackTextField(
            name.state,
            stringResource(Res.string.android_offer_reference_name),
            Modifier.fillMaxWidth(),
            supportingText = stringResource(Res.string.android_offer_reference_name_hint),
            errorText = name.error?.asString(),
            enabled = !isSaving,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
        val durations = OfferDuration.choices.associateWith { duration -> duration.label?.let { stringResource(it) } ?: MISSING }
        StackDropdownField(
            stringResource(Res.string.android_offer_free_period),
            OfferDuration.choices,
            state.duration,
            { durations.getValue(it) },
            { duration -> actions.onChange { it.copy(duration = duration) } },
            Modifier.fillMaxWidth(),
            supportingText = stringResource(Res.string.android_offer_free_everywhere),
            enabled = !isSaving,
        )
        FormBlock(Res.string.android_offer_who_can_redeem) {
            customerChoices.forEachIndexed { index, customer ->
                StackCheckRow(
                    customer.label?.let { stringResource(it) } ?: MISSING,
                    customer in state.customers,
                    { isOn -> actions.onToggle(customer, isOn) },
                    enabled = !isSaving,
                    position = RowPosition(index, customerChoices.size),
                )
            }
            state.customersError?.let { FieldError(it) }
        }
        FormBlock(Res.string.android_offer_intro_offer) {
            val choices = listOf(OfferIntroEligibility.STACK_WITH_INTRO_OFFERS, OfferIntroEligibility.REPLACE_INTRO_OFFERS)
            Column(Modifier.selectableGroup()) {
                choices.forEachIndexed { index, intro ->
                    StackRadioRow(
                        intro.label?.let { stringResource(it) } ?: MISSING,
                        state.intro == intro,
                        { actions.onChange { it.copy(intro = intro) } },
                        enabled = !isSaving,
                        position = RowPosition(index, choices.size),
                    )
                }
            }
        }
    }
}

/** Rows of choices under a title, as wide as the fields. */
@Composable
private fun FormBlock(title: StringResource, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        Column {
            StackSectionHeader(stringResource(title))
            content()
        }
    }

@Composable
private fun FieldError(text: UiText) = Text(
    text.asString(),
    Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
    color = MaterialTheme.colorScheme.error,
    style = MaterialTheme.typography.bodySmall,
)

// New custom code

@Composable
internal fun NewCustomCode(accountId: String, offerId: String, onClose: (Boolean) -> Unit) {
    val viewModel = koinViewModel<NewCustomCodeViewModel> { parametersOf(accountId, offerId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose(true) }
    FeatureScreen(viewModel, snackbar) {
        NewCustomCodeDialog(
            state,
            viewModel.expirationDays,
            viewModel.code,
            viewModel.redemptionLimit,
            isSaving,
            NewCustomCodeActions(
                onExpires = viewModel::setExpires,
                onPick = viewModel::pick,
                onCreate = viewModel::create,
            ) {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose(false)
            },
        )
    }
}

internal class NewCustomCodeActions(
    val onExpires: (Boolean) -> Unit = {},
    val onPick: (LocalDate) -> Unit = {},
    val onCreate: () -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun NewCustomCodeDialog(
    state: NewCustomCodeState,
    expirationDays: ClosedRange<LocalDate>,
    code: DraftField,
    limit: DraftField,
    isSaving: Boolean,
    actions: NewCustomCodeActions,
) = StackFormDialog(
    stringResource(Res.string.android_offer_custom_code),
    actions.onClose,
    stringResource(Res.string.create),
    actions.onCreate,
    hasChanges = code.isChanged || limit.isChanged,
    isSaving = isSaving,
    isConfirmEnabled = limit.isIn(NewCustomCodeViewModel.REDEMPTIONS),
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        StackTextField(
            code.state,
            stringResource(Res.string.code),
            Modifier.fillMaxWidth(),
            supportingText = stringResource(Res.string.android_offer_code_hint),
            errorText = code.error?.asString(),
            enabled = !isSaving,
            isMonospaced = true,
            inputTransformation = upperCase,
            keyboardOptions = KeyboardOptions(
                KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
        )
        NumberField(limit, stringResource(Res.string.android_offer_redemption_limit), NewCustomCodeViewModel.REDEMPTIONS, isSaving)
        ExpirationRows(state.expirationDate, expirationDays, state.dateError, isSaving, actions.onPick, onExpires = actions.onExpires)
    }
}

/** A switch for a code that expires, and the day it does, one of [days]. Without [onExpires] the day is required. */
@Composable
private fun ExpirationRows(
    date: LocalDate?,
    days: ClosedRange<LocalDate>,
    error: UiText?,
    isSaving: Boolean,
    onPick: (LocalDate) -> Unit,
    onExpires: ((Boolean) -> Unit)? = null,
) = CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    Column {
        val count = if (onExpires == null) {
            1
        } else if (date == null) {
            1
        } else {
            2
        }
        if (onExpires != null) {
            StackToggleRow(
                stringResource(Res.string.android_offer_expires_toggle),
                date != null,
                onExpires,
                enabled = !isSaving,
                position = RowPosition(0, count),
            )
        }
        if (date != null) {
            StackListRow(
                stringResource(Res.string.expiration_date),
                value = date.asShownDate(),
                leading = { StackIcon(StackIcons.Event, contentDescription = null) },
                onClick = { isPicking = true },
                enabled = !isSaving,
                position = RowPosition(count - 1, count),
            )
        }
        if (error != null) {
            FieldError(error)
        } else if (date != null) {
            StackSectionFooter(stringResource(Res.string.android_offer_expiration_limit, OfferExpiration.MONTHS))
        }
    }
    if (isPicking && date != null) {
        StackDateDialog(
            date.toPickerMillis(),
            { millis ->
                onPick(pickerDay(millis))
                isPicking = false
            },
            { isPicking = false },
            selectableDates = remember(days) { PickerDays(days) },
        )
    }
}

// New batch of one-time codes

@Composable
internal fun NewBatch(accountId: String, offerId: String, onClose: (Boolean) -> Unit) {
    val viewModel = koinViewModel<NewBatchViewModel> { parametersOf(accountId, offerId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSaving by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose(true) }
    FeatureScreen(viewModel, snackbar) {
        NewBatchDialog(
            state,
            viewModel.expirationDays,
            viewModel.count,
            isSaving,
            NewBatchActions(viewModel::choose, viewModel::pick, viewModel::create) {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose(false)
            },
        )
    }
}

internal class NewBatchActions(
    val onEnvironment: (OfferCodeEnvironment) -> Unit = {},
    val onPick: (LocalDate) -> Unit = {},
    val onCreate: () -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun NewBatchDialog(
    state: NewBatchState,
    expirationDays: ClosedRange<LocalDate>,
    count: DraftField,
    isSaving: Boolean,
    actions: NewBatchActions,
) = StackFormDialog(
    stringResource(Res.string.android_offer_one_time_codes),
    actions.onClose,
    stringResource(Res.string.android_offer_generate),
    actions.onCreate,
    hasChanges = count.isChanged,
    isSaving = isSaving,
    isConfirmEnabled = count.isIn(state.environment.batchSizes),
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        FormBlock(Res.string.android_offer_environment) {
            val production = stringResource(Res.string.production)
            val sandbox = stringResource(Res.string.sandbox)
            StackSegmentedChoice(
                listOf(OfferCodeEnvironment.PRODUCTION, OfferCodeEnvironment.SANDBOX),
                state.environment,
                { if (it == OfferCodeEnvironment.SANDBOX) sandbox else production },
                actions.onEnvironment,
                Modifier.fillMaxWidth(),
                enabled = !isSaving,
            )
        }
        NumberField(count, stringResource(Res.string.android_offer_number_of_codes), state.environment.batchSizes, isSaving)
        ExpirationRows(state.expirationDate, expirationDays, state.dateError, isSaving, actions.onPick)
        StackSectionFooter(stringResource(Res.string.android_offer_one_time_footer))
    }
}

/** Custom codes show in capitals while they are typed, with the rules of English whatever the language of the device. */
private val upperCase = InputTransformation.allCaps(Locale("en"))

/** Whether the field holds a whole number inside [range]. */
internal fun DraftField.isIn(range: IntRange): Boolean = text.trim().toIntOrNull()?.let { it in range } == true

/** Only the days Apple takes for an expiration. */
private class PickerDays(private val days: ClosedRange<LocalDate>) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) = pickerDay(utcTimeMillis) in days

    override fun isSelectableYear(year: Int) = year in days.start.year..days.endInclusive.year
}

/**
 * A whole number typed as it is: outside [range] the field says which numbers it takes, and nothing moves it there. On
 * focus the whole number is selected, so that what is typed replaces it.
 */
@Composable
private fun NumberField(field: DraftField, label: String, range: IntRange, isSaving: Boolean) {
    val words = stringResource(Res.string.android_offer_limit_range, range.first.formatted(), range.last.formatted())
    val isValid = field.isIn(range)
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused) {
        if (!isFocused) return@LaunchedEffect
        // After the tap that focused it has placed the cursor.
        withFrameNanos { }
        field.state.edit { selection = TextRange(0, length) }
    }
    StackTextField(
        field.state,
        label,
        Modifier.fillMaxWidth().onFocusChanged { isFocused = it.hasFocus },
        supportingText = words.takeIf { isValid },
        errorText = words.takeIf { !isValid },
        enabled = !isSaving,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
    )
}

// Previews

private val previewDays = LocalDate.of(2027, 1, 1)..LocalDate.of(2027, 6, 30)

private val previewSubscriptionList = listOf(
    SubscriptionModel("s1", "Trailhead Plus monthly", "plus.monthly", "ONE_MONTH", null),
    SubscriptionModel("s2", "Trailhead Plus yearly", "plus.yearly", "ONE_YEAR", null),
)

@StackScreenPreview
@Composable
private fun NewOfferPreview() = PreviewTheme {
    NewOfferDialog(
        NewOfferState(subscriptionId = "s1", customersError = UiText.of(Res.string.android_offer_choose_one)),
        previewSubscriptionList,
        DraftField("Friends and family"),
        isSaving = false,
        NewOfferActions(),
    )
}

@StackScreenPreview
@Composable
private fun NewCustomCodePreview() = PreviewTheme {
    NewCustomCodeDialog(
        NewCustomCodeState(expirationDate = LocalDate.of(2027, 3, 31)),
        previewDays,
        DraftField("HIKERS2027"),
        DraftField("0"),
        isSaving = false,
        NewCustomCodeActions(),
    )
}

@StackScreenPreview
@Composable
private fun NewBatchPreview() = PreviewTheme {
    NewBatchDialog(NewBatchState(LocalDate.of(2027, 3, 31)), previewDays, DraftField("500"), isSaving = false, NewBatchActions())
}
