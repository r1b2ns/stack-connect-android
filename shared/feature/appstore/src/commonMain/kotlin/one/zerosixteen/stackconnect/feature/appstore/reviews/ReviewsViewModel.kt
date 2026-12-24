package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.providers.errors.ErrorText
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviews
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviewsProvider
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.reply_deleted
import one.zerosixteen.stackconnect.core.resources.reply_sent
import one.zerosixteen.stackconnect.core.resources.reply_updated
import one.zerosixteen.stackconnect.core.resources.this_app_isnt_included_in_the_apps
import one.zerosixteen.stackconnect.core.resources.you_dont_have_permission_to_view_ratings
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.CustomerReviewRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository

/** An app of either store. [ref] is its App Store id or its package. */
@Immutable
data class ReviewApp(
    val accountId: String,
    val ref: String,
    val name: String,
    val iconUrl: String?,
    val isPlay: Boolean,
    /** Only of the App Store, where the public rating is found with it. */
    val bundleId: String? = null,
)

/** The apps of both stores that can have reviews. */
class ReviewApps(private val appStore: AppStoreAppRepository, private val play: PlayAppRepository) {
    fun observe(accountId: String, ref: String): Flow<ReviewApp?> =
        combine(appStore.observeApp(accountId, ref), play.observeApps(accountId)) { app, playApps ->
            app?.toReviewApp() ?: playApps.firstOrNull { it.packageName == ref }?.toReviewApp(accountId)
        }

    /** Without those the user hid. */
    fun observeShown(): Flow<List<ReviewApp>> = combine(appStore.observeApps(), play.observeApps()) { apps, playApps ->
        apps.filter { !it.isArchived }.map { it.toReviewApp() } +
            playApps.filter { !it.item.isArchived }.map { it.item.toReviewApp(it.accountId) }
    }

    private fun AppModel.toReviewApp() = ReviewApp(accountId, id, name, iconUrl, isPlay = false, bundleId)

    private fun GooglePlayAppItem.toReviewApp(accountId: String) =
        ReviewApp(accountId, packageName, title ?: packageName, iconUrl, isPlay = true)
}

class ReviewDependencies(
    val accounts: AccountRepository,
    val apps: ReviewApps,
    val reviews: CustomerReviewRepository,
    val provider: CustomerReviewsProvider,
)

/** What the account can do with the reviews of an app. */
@Immutable
data class ReviewAccess(
    val app: ReviewApp? = null,
    val isPlay: Boolean = false,
    val canReply: Boolean = false,
    val canDelete: Boolean = false,
    /** What the store has and does not have. `null` until the account answers. */
    val traits: CustomerReviews.Traits? = null,
)

/** Answers reviews: from the list and from the review itself. */
abstract class ReviewsViewModel(
    protected val accountId: String,
    protected val appRef: String,
    protected val dependencies: ReviewDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FeatureViewModel(tracker, screen) {
    /** What was answered, as the screen showed it when the user sent it. */
    private data class SentReply(val reviewId: String, val before: String?, val text: String)

    private val failedReply = MutableStateFlow<UiText?>(null)
    private var asked: SentReply? = null
    private var sent: SentReply? = null

    /** The same reply twice is a second tap while the composer closes. */
    override val isFinished: Boolean get() = asked != null && asked == sent

    /** What the composer shows. The text the user wrote stays. */
    val replyFailure: StateFlow<UiText?> = failedReply.asStateFlow()

    protected val access: Flow<ReviewAccess> = combine(
        dependencies.accounts.observe(accountId),
        dependencies.apps.observe(accountId, appRef),
    ) { account, app ->
        val traits = account?.let { dependencies.provider.of(it).getOrNull() }?.traits
        ReviewAccess(
            app,
            account?.providerType == ProviderType.GOOGLE_PLAY,
            canReply = account?.canEdit(AccountRuleResource.REVIEW) == true,
            canDelete = traits?.canDeleteReplies == true && account.canDelete(AccountRuleResource.REVIEW),
            traits,
        )
    }

    /** Why nothing can be shown, before asking the service. */
    protected suspend fun denial(account: AccountModel): UiText? = when {
        !account.allowsApp(
            dependencies.apps
                .observe(accountId, appRef)
                .first()
                ?.bundleId ?: appRef,
        ) -> UiText.of(Res.string.this_app_isnt_included_in_the_apps)

        !account.canView(AccountRuleResource.REVIEW) -> UiText.of(Res.string.you_dont_have_permission_to_view_ratings)

        else -> null
    }

    protected suspend fun words(error: AppError, operation: CustomerReviews.Operation): ErrorText {
        val source = dependencies.accounts
            .find(accountId)
            ?.let { dependencies.provider.of(it) }
            ?.getOrNull()
        return source?.text(error, operation) ?: ErrorText(AppStoreErrors.text(error))
    }

    fun startReply() {
        sent = null
        failedReply.value = null
    }

    /** Sending again replaces what a first try may have left, so it is never published twice. */
    fun reply(review: CustomerReviewModel, text: String, onSent: () -> Unit) {
        val isEdit = review.responseBody != null
        val reply = SentReply(review.id, review.responseBody, text.trim())
        failedReply.value = null
        asked = reply
        write(
            if (isEdit) AnalyticsAction.UPDATE_REVIEW_REPLY else AnalyticsAction.REPLY_TO_REVIEW,
            onFailure = { error ->
                viewModelScope.launch {
                    failedReply.value = words(error, CustomerReviews.Operation.REPLY).asText()
                    if (error is AppError.Forbidden && !isPlayAccount()) show(error.toProblem())
                }
            },
            change = { withAccount { dependencies.reviews.reply(it, review, reply.text) } },
        ) {
            sent = reply
            onSent()
            tell(if (isEdit) Res.string.reply_updated else Res.string.reply_sent)
        }
    }

    /** The user confirmed. */
    fun deleteReply(review: CustomerReviewModel) {
        tap(AnalyticsButton.CONFIRM_DELETE)
        // What was sent before is gone after it: the same text can be sent again.
        asked = null
        write(
            AnalyticsAction.DELETE_REVIEW_RESPONSE,
            onFailure = { error ->
                viewModelScope.launch {
                    val words = words(error, CustomerReviews.Operation.DELETE_REPLY)
                    show(error.toProblem().copy(title = words.title))
                }
            },
            change = { withAccount { dependencies.reviews.deleteReply(it, review) } },
        ) {
            sent = null
            tell(Res.string.reply_deleted)
        }
    }

    private fun ErrorText.asText(): UiText = detail?.let(UiText::Plain) ?: title

    private suspend fun isPlayAccount() = dependencies.accounts.find(accountId)?.providerType == ProviderType.GOOGLE_PLAY

    private suspend fun <T> withAccount(change: suspend (AccountModel) -> Outcome<T>): Outcome<T> =
        dependencies.accounts.find(accountId)?.let { change(it) }
            ?: Outcome.Failure(AppError.Refused(AppError.Refused.Reason.MISSING_CREDENTIALS))
}
