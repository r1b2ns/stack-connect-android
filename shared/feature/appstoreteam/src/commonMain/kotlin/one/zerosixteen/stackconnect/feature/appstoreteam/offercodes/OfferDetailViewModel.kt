package one.zerosixteen.stackconnect.feature.appstoreteam.offercodes

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.appstore.CustomCodeModel
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeModel
import one.zerosixteen.stackconnect.core.providers.appstore.OneTimeCodeBatchModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_offer_batch_deactivated
import one.zerosixteen.stackconnect.core.resources.android_offer_code_created
import one.zerosixteen.stackconnect.core.resources.android_offer_code_deactivated
import one.zerosixteen.stackconnect.core.resources.android_offer_codes_generated
import one.zerosixteen.stackconnect.core.resources.android_offer_codes_not_ready
import one.zerosixteen.stackconnect.core.resources.android_offer_codes_saved
import one.zerosixteen.stackconnect.core.resources.android_offer_deactivated
import one.zerosixteen.stackconnect.core.resources.android_offer_not_found
import one.zerosixteen.stackconnect.core.resources.android_save_failed
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Export
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportType
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState

/** Which offer, of which subscription. */
data class OfferSource(val accountId: String, val appId: String, val subscriptionId: String, val offerId: String)

/** A custom code and the page that redeems it. */
@Immutable
data class CustomCodeRow(val code: CustomCodeModel, val url: String?)

/** What waits for a yes. Deactivation cannot be undone (decision D9). */
sealed interface Deactivation {
    data object Offer : Deactivation

    data class Custom(val code: CustomCodeModel) : Deactivation

    data class Batch(val batch: OneTimeCodeBatchModel) : Deactivation
}

enum class CodeForm { CUSTOM, BATCH }

@Immutable
data class OfferDetailState(
    val load: LoadState = LoadState(),
    val appName: String? = null,
    val offer: OfferCodeModel? = null,
    val customCodes: List<CustomCodeRow> = emptyList(),
    val batches: List<OneTimeCodeBatchModel> = emptyList(),
    val canEdit: Boolean = false,
    val prompt: Deactivation? = null,
    val busyId: String? = null,
    val form: CodeForm? = null,
    val isPreparing: Boolean = false,
) {
    /** Codes can be added to an offer that is still active, by who may edit the app. */
    val canAdd: Boolean get() = canEdit && offer != null && !offer.isInactive
}

/** One offer: its custom codes first, then its batches of one-time codes (decision D8). */
class OfferDetailViewModel(
    private val source: OfferSource,
    private val dependencies: OfferCodeDependencies,
    tracker: AnalyticsTracker,
) : ListViewModel(tracker, AnalyticsScreen.OFFER_CODE_DETAIL) {
    private val content = MutableStateFlow<Content?>(null)
    private val work = MutableStateFlow(Work())
    private val files = Channel<Export>(Channel.BUFFERED)

    /** Files that are ready to leave the app. */
    internal val exports: Flow<Export> = files.receiveAsFlow()

    val state: StateFlow<OfferDetailState> = combine(
        loading,
        content,
        work,
        dependencies.access.account(source.accountId),
        dependencies.access.app(source.accountId, source.appId),
    ) { load, content, work, account, app ->
        OfferDetailState(
            load = load.copy(hasContent = content != null),
            appName = app?.name,
            offer = content?.offer,
            customCodes = content?.shownCustomCodes.orEmpty().map { CustomCodeRow(it, it.code?.let(::url)) },
            batches = content?.shownBatches.orEmpty(),
            canEdit = account?.canEdit(AccountRuleResource.APPS) == true,
            prompt = work.prompt,
            busyId = work.busyId,
            form = work.form,
            isPreparing = work.isPreparing,
        )
    }.stateIn(viewModelScope, whileShown, OfferDetailState())

    init {
        load()
    }

    override suspend fun read(): Outcome<*> = outcomeOf {
        val offerCodes = dependencies.offerCodes
        val read = coroutineScope {
            val offer = async {
                offerCodes
                    .offers(source.accountId, source.subscriptionId)
                    .getOrThrow()
                    .firstOrNull { it.id == source.offerId }
            }
            val custom = async { offerCodes.customCodes(source.accountId, source.offerId).getOrThrow() }
            val batches = async { offerCodes.batches(source.accountId, source.offerId).getOrThrow() }
            Content(offer.await() ?: throw AppError.NotFound(GONE), custom.await(), batches.await())
        }
        content.value = read
    }

    override suspend fun hasRows(): Boolean = content.value != null

    /** Everything this screen reads belongs to the offer: whatever is not found, the offer is gone. */
    override fun errorText(error: AppError): UiText =
        if (error is AppError.NotFound) UiText.of(Res.string.android_offer_not_found) else offerErrorText(error)

    private fun url(code: String): String? = runCatching { dependencies.offerCodes.redemptionUrl(source.appId, code) }.getOrNull()

    // Forms

    fun openForm(form: CodeForm) {
        tap(if (form == CodeForm.CUSTOM) AnalyticsButton.NEW_CUSTOM_CODE else AnalyticsButton.GENERATE_ONE_TIME_CODES)
        work.update { it.copy(form = form) }
    }

    fun closeForm(isCreated: Boolean) {
        val form = work.value.form
        work.update { it.copy(form = null) }
        if (!isCreated) return
        tell(if (form == CodeForm.CUSTOM) Res.string.android_offer_code_created else Res.string.android_offer_codes_generated)
        load()
    }

    // Deactivation

    fun askToDeactivate(what: Deactivation) {
        if (isWriting.value) return
        tap(AnalyticsButton.DEACTIVATE)
        work.update { it.copy(prompt = what) }
    }

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        work.update { it.copy(prompt = null) }
    }

    fun confirmDeactivation() {
        val what = work.value.prompt ?: return
        tap(AnalyticsButton.CONFIRM_DEACTIVATE)
        val (id, action, done) = when (what) {
            Deactivation.Offer -> {
                Triple(source.offerId, AnalyticsAction.DEACTIVATE_OFFER_CODE, Res.string.android_offer_deactivated)
            }

            is Deactivation.Custom -> {
                Triple(what.code.id, AnalyticsAction.DEACTIVATE_CUSTOM_OFFER_CODE, Res.string.android_offer_code_deactivated)
            }

            is Deactivation.Batch -> {
                Triple(what.batch.id, AnalyticsAction.DEACTIVATE_OFFER_CODE_BATCH, Res.string.android_offer_batch_deactivated)
            }
        }
        work.update { it.copy(prompt = null, busyId = id) }
        write(
            action,
            onFailure = { error ->
                work.update { it.copy(busyId = null) }
                show(error.toOfferProblem())
            },
            change = { dependencies.access.withAccount(source.accountId) { deactivate(it, what) } },
        ) {
            work.update { it.copy(busyId = null) }
            tell(done)
        }
    }

    private suspend fun deactivate(account: AccountModel, what: Deactivation): Outcome<Unit> {
        val offerCodes = dependencies.offerCodes
        return when (what) {
            Deactivation.Offer -> offerCodes.deactivateOffer(account, source.offerId).map { offer -> change { it.copy(offer = offer) } }

            is Deactivation.Custom -> offerCodes.deactivateCustomCode(account, what.code.id).map { code ->
                change { content -> content.copy(customCodes = content.customCodes.map { if (it.id == code.id) code else it }) }
            }

            is Deactivation.Batch -> offerCodes.deactivateBatch(account, what.batch.id).map { batch ->
                change { content -> content.copy(batches = content.batches.map { if (it.id == batch.id) batch else it }) }
            }
        }
    }

    private fun change(block: (Content) -> Content) = content.update { it?.let(block) }

    // Sharing

    /** The text itself goes through the share sheet of the screen. */
    fun tapShare() = tap(AnalyticsButton.SHARE_OFFER_CODE)

    /** The codes of [batch] as a CSV file for the share sheet. */
    fun shareBatch(batch: OneTimeCodeBatchModel) {
        tap(AnalyticsButton.SHARE_BATCH_CODES)
        val isInactive = batch.isInactive || content.value?.offer?.isInactive == true
        if (work.value.isPreparing || isInactive) return
        work.update { it.copy(isPreparing = true) }
        val _ = viewModelScope.launch {
            try {
                val outcome = outcomeOf {
                    val codes = dependencies.offerCodes.codeValues(source.accountId, batch.id).getOrThrow()
                    // Apple makes the codes of a new batch for a while: a file with only a header would mislead.
                    if (codes.isEmpty()) throw AppError.Validation(NOT_READY)
                    dependencies.exporter.create(batch.id, codes.map { it to url(it).orEmpty() }).getOrThrow()
                }
                track(AnalyticsAction.SHARE_OFFER_CODE_BATCH, outcome)
                when (outcome) {
                    is Outcome.Success -> files.send(Export(outcome.value, ExportType.CSV, saves = false))
                    is Outcome.Failure -> show(outcome.error.toShareProblem())
                }
            } finally {
                work.update { it.copy(isPreparing = false) }
            }
        }
    }

    private fun AppError.toShareProblem(): Problem = if (this is AppError.Validation && field == NOT_READY) {
        Problem(UiText.of(Res.string.android_offer_codes_not_ready))
    } else {
        toOfferProblem()
    }

    fun onSaved(isSaved: Boolean) = tell(if (isSaved) Res.string.android_offer_codes_saved else Res.string.android_save_failed)

    private data class Content(
        val offer: OfferCodeModel,
        val customCodes: List<CustomCodeModel>,
        val batches: List<OneTimeCodeBatchModel>,
    ) {
        // Apple can still call the codes of an inactive offer active: none of them can be redeemed.
        val shownCustomCodes: List<CustomCodeModel>
            get() = if (offer.isInactive) customCodes.map { it.copy(isActive = false) } else customCodes

        val shownBatches: List<OneTimeCodeBatchModel>
            get() = if (offer.isInactive) batches.map { it.copy(isActive = false) } else batches
    }

    private data class Work(
        val prompt: Deactivation? = null,
        val busyId: String? = null,
        val form: CodeForm? = null,
        val isPreparing: Boolean = false,
    )

    private companion object {
        const val GONE = "offer"
        const val NOT_READY = "codes"
    }
}
