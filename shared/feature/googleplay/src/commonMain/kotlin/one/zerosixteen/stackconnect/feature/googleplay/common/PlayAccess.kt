package one.zerosixteen.stackconnect.feature.googleplay.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.errors.PlayErrors
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.providers.errors.PlayUsersCall
import one.zerosixteen.stackconnect.core.providers.errors.playErrorDetails
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayReleaseWrite
import one.zerosixteen.stackconnect.core.providers.googleplay.playReleaseWriteDenial
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_play_unknown_result
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.error
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.play.PlayAccountCaller

/** The account of a screen, which can change while it is open, and what it may do right now. */
class PlayAccess(val accounts: AccountRepository, val caller: PlayAccountCaller, private val flags: FeatureFlags) {
    /** Changes of releases the account may make on this app. Both are off while the feature is. */
    fun observeRights(accountId: String, packageName: String): Flow<ReleaseRights> =
        combine(accounts.observe(accountId), flags.changes) { account, flags ->
            if (account == null) {
                ReleaseRights()
            } else {
                ReleaseRights(
                    canEdit = playReleaseWriteDenial(PlayReleaseWrite.EDIT, account, packageName, flags) == null,
                    canAdd = playReleaseWriteDenial(PlayReleaseWrite.ADD, account, packageName, flags) == null,
                )
            }
        }

    /** @param call for the technical lines of a failure about the people of a developer account. */
    suspend fun explain(
        account: AccountModel?,
        error: AppError,
        operation: PlayOperation = PlayOperation.GENERAL,
        call: PlayUsersCall? = null,
    ): PlayFailure {
        val caller = account?.let { this.caller.of(it) } ?: PlayCaller.ServiceAccount
        val words = PlayErrors.text(error, operation, caller)
        return PlayFailure(
            text = words.title,
            detail = words.detail,
            report = playErrorDetails(error, operation, call),
            category = error.errorCategory,
            isUncertain = error is AppError.Refused && error.reason == AppError.Refused.Reason.RESULT_UNKNOWN,
        )
    }
}

/** An edit of what is on a track, and a new release on one. */
@Immutable
data class ReleaseRights(val canEdit: Boolean = false, val canAdd: Boolean = false) {
    val canAny: Boolean get() = canEdit || canAdd

    fun allows(action: GooglePlayReleaseAction): Boolean = if (action == GooglePlayReleaseAction.PROMOTE) canAdd else canEdit
}

/** What Google Play refused or could not do, in words that say what to do. */
@Immutable
data class PlayFailure(
    val text: UiText,
    val detail: String? = null,
    /** Technical lines to share. No secrets. */
    val report: List<UiText> = emptyList(),
    val category: AnalyticsErrorCategory = AnalyticsErrorCategory.UNKNOWN,
    /** It may have been done: it is not shown as a failure. */
    val isUncertain: Boolean = false,
) {
    fun toProblem(title: UiText = UiText.of(Res.string.error)) = Problem(
        text,
        detail,
        category,
        title = if (isUncertain) UiText.of(Res.string.android_play_unknown_result) else title,
        report = report,
    )
}

@Composable
internal fun PlayFailure.words(): String = listOfNotNull(text.asString(), detail).joinToString("\n\n")
