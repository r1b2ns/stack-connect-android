package one.zerosixteen.stackconnect.feature.accounts.deletion

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.designsystem.component.StepState
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_webhook_on_couldnt_be_removed_it_no
import one.zerosixteen.stackconnect.core.resources.a_webhook_on_couldnt_be_removed_to
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.accounts_deleted
import one.zerosixteen.stackconnect.core.resources.all_accounts_were_deleted
import one.zerosixteen.stackconnect.core.resources.all_accounts_were_deleted_with_something
import one.zerosixteen.stackconnect.core.resources.and_their_cached_summaries
import one.zerosixteen.stackconnect.core.resources.android_and_then
import one.zerosixteen.stackconnect.core.resources.apps_402a
import one.zerosixteen.stackconnect.core.resources.apps_and_repositories_removed
import one.zerosixteen.stackconnect.core.resources.apps_removed
import one.zerosixteen.stackconnect.core.resources.cached_data
import one.zerosixteen.stackconnect.core.resources.cleared
import one.zerosixteen.stackconnect.core.resources.clearing_cached_data
import one.zerosixteen.stackconnect.core.resources.clearing_data_settings_and_caches
import one.zerosixteen.stackconnect.core.resources.couldnt_delete
import one.zerosixteen.stackconnect.core.resources.couldnt_reset_stackconnect
import one.zerosixteen.stackconnect.core.resources.credentials
import one.zerosixteen.stackconnect.core.resources.deleted
import one.zerosixteen.stackconnect.core.resources.deleting_the_key_from_the_keychain
import one.zerosixteen.stackconnect.core.resources.deleting_the_token_from_the_keychain
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.failed_031a
import one.zerosixteen.stackconnect.core.resources.in_progress
import one.zerosixteen.stackconnect.core.resources.its_cached_data_was_cleared_but_the
import one.zerosixteen.stackconnect.core.resources.its_data_couldnt_be_read_so_nothing_was
import one.zerosixteen.stackconnect.core.resources.kept
import one.zerosixteen.stackconnect.core.resources.needs_attention
import one.zerosixteen.stackconnect.core.resources.no_other_account_uses_this_sign_in
import one.zerosixteen.stackconnect.core.resources.nothing_of_it_is_left_on_this_iphone
import one.zerosixteen.stackconnect.core.resources.of_e824
import one.zerosixteen.stackconnect.core.resources.open_on
import one.zerosixteen.stackconnect.core.resources.pending_reviews_viewed_files_and_today
import one.zerosixteen.stackconnect.core.resources.preparing
import one.zerosixteen.stackconnect.core.resources.project_links_removed
import one.zerosixteen.stackconnect.core.resources.projects_stay_with_their_other_items
import one.zerosixteen.stackconnect.core.resources.push_notifications_for_couldnt_be_turned
import one.zerosixteen.stackconnect.core.resources.push_webhooks_removed
import one.zerosixteen.stackconnect.core.resources.reading_what_belongs_to_this_account
import one.zerosixteen.stackconnect.core.resources.removing_apps
import one.zerosixteen.stackconnect.core.resources.removing_apps_and_versions
import one.zerosixteen.stackconnect.core.resources.removing_repositories
import one.zerosixteen.stackconnect.core.resources.removing_the_account
import one.zerosixteen.stackconnect.core.resources.repositories
import one.zerosixteen.stackconnect.core.resources.repositories_removed
import one.zerosixteen.stackconnect.core.resources.restarting_stackconnect
import one.zerosixteen.stackconnect.core.resources.reviews_builds_and_certificates
import one.zerosixteen.stackconnect.core.resources.signing_out_of_google
import one.zerosixteen.stackconnect.core.resources.signing_out_of_the_apple_id
import one.zerosixteen.stackconnect.core.resources.some_data_couldnt_be_deleted_from_this
import one.zerosixteen.stackconnect.core.resources.some_webhooks_couldnt_be_removed_on
import one.zerosixteen.stackconnect.core.resources.stackconnect_is_back_to_how_it_was_when
import one.zerosixteen.stackconnect.core.resources.still_here
import one.zerosixteen.stackconnect.core.resources.store_listings_tracks_reviews_and_users
import one.zerosixteen.stackconnect.core.resources.today_snapshots_and_saved_records
import one.zerosixteen.stackconnect.core.resources.turning_off_push_notifications
import one.zerosixteen.stackconnect.core.resources.unlinking_from_projects
import one.zerosixteen.stackconnect.core.resources.versions
import one.zerosixteen.stackconnect.core.resources.waiting
import one.zerosixteen.stackconnect.core.resources.was_deleted
import one.zerosixteen.stackconnect.core.resources.was_deleted_with_something_to_check
import one.zerosixteen.stackconnect.core.resources.webhooks_on_and_on_stackconnects_push
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionPlan
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionResult
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionStep
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionStepState
import one.zerosixteen.stackconnect.core.sync.deletion.AccountProgress
import one.zerosixteen.stackconnect.core.sync.deletion.Deletion
import one.zerosixteen.stackconnect.core.sync.deletion.leftovers
import org.jetbrains.compose.resources.StringResource

/** A line of what is done, with how it goes. */
@Immutable
internal data class DeletionStepRow(val title: UiText, val detail: UiText?, val state: StepState)

@Immutable
internal data class SummaryRow(val title: UiText, val value: UiText, val tone: StatusTone = StatusTone.NEUTRAL)

@Immutable
internal data class LeftoverCard(val text: UiText, val linkText: UiText?, val url: String?)

/** The texts of a deletion, whatever shows them. */
internal object DeletionTexts {
    fun steps(progress: AccountProgress, showsWaitingDetails: Boolean): List<DeletionStepRow> = progress.plan.steps.map { step ->
        val state = progress.states[step].toStepState()
        val detail = detail(step, progress, state).takeIf { showsWaitingDetails || state != StepState.PENDING }
        DeletionStepRow(title(step, progress), detail, state)
    }

    /** The two steps after the last account of "Delete All Accounts". */
    fun resetSteps(deletion: Deletion.All): List<DeletionStepRow> {
        val wipe = deletion.wipe.toStepState()
        return listOf(
            DeletionStepRow(UiText.of(Res.string.clearing_data_settings_and_caches), null, wipe),
            DeletionStepRow(
                UiText.of(Res.string.restarting_stackconnect),
                null,
                if (wipe == StepState.DONE) StepState.ACTIVE else StepState.PENDING,
            ),
        )
    }

    private fun AccountDeletionStepState?.toStepState(): StepState = when (this) {
        null -> StepState.PENDING
        AccountDeletionStepState.ACTIVE -> StepState.ACTIVE
        AccountDeletionStepState.DONE -> StepState.DONE
        AccountDeletionStepState.WARNING -> StepState.WARNING
        AccountDeletionStepState.FAILED -> StepState.FAILED
    }

    fun label(state: StepState): UiText = UiText.of(
        when (state) {
            StepState.PENDING -> Res.string.waiting
            StepState.ACTIVE -> Res.string.in_progress
            StepState.DONE -> Res.string.done
            StepState.WARNING -> Res.string.needs_attention
            StepState.FAILED -> Res.string.failed_031a
        },
    )

    private fun title(step: AccountDeletionStep, progress: AccountProgress): UiText {
        val provider = progress.account.providerType
        return UiText.of(
            when (step) {
                AccountDeletionStep.PREPARING -> {
                    Res.string.preparing
                }

                AccountDeletionStep.REMOVING_ITEMS -> {
                    when (provider) {
                        ProviderType.APPLE -> Res.string.removing_apps_and_versions
                        ProviderType.GOOGLE_PLAY -> Res.string.removing_apps
                        else -> Res.string.removing_repositories
                    }
                }

                AccountDeletionStep.CLEARING_CACHE -> {
                    Res.string.clearing_cached_data
                }

                AccountDeletionStep.UNLINKING_PROJECTS -> {
                    Res.string.unlinking_from_projects
                }

                AccountDeletionStep.TURNING_OFF_PUSH -> {
                    Res.string.turning_off_push_notifications
                }

                AccountDeletionStep.REMOVING_ACCOUNT -> {
                    Res.string.removing_the_account
                }

                AccountDeletionStep.DELETING_CREDENTIALS -> {
                    if (provider.codeHost == null) {
                        Res.string.deleting_the_key_from_the_keychain
                    } else {
                        Res.string.deleting_the_token_from_the_keychain
                    }
                }

                AccountDeletionStep.SIGNING_OUT -> {
                    if (progress.plan.signOut == AccountDeletionPlan.SignOut.GOOGLE) {
                        Res.string.signing_out_of_google
                    } else {
                        Res.string.signing_out_of_the_apple_id
                    }
                }
            },
        )
    }

    private fun detail(step: AccountDeletionStep, progress: AccountProgress, state: StepState): UiText? {
        val provider = progress.account.providerType
        return when (step) {
            AccountDeletionStep.PREPARING -> UiText.of(Res.string.reading_what_belongs_to_this_account)
            AccountDeletionStep.REMOVING_ITEMS -> items(progress.plan, provider)
            AccountDeletionStep.CLEARING_CACHE -> UiText.of(cache(provider))
            AccountDeletionStep.UNLINKING_PROJECTS -> UiText.of(Res.string.projects_stay_with_their_other_items)
            AccountDeletionStep.TURNING_OFF_PUSH -> webhooks(provider, state)
            AccountDeletionStep.REMOVING_ACCOUNT, AccountDeletionStep.DELETING_CREDENTIALS -> null
            AccountDeletionStep.SIGNING_OUT -> UiText.of(Res.string.no_other_account_uses_this_sign_in)
        }
    }

    private fun items(plan: AccountDeletionPlan, provider: ProviderType): UiText? = when {
        // Not counted yet.
        plan.itemCount == 0 && plan.versionCount == 0 -> null

        provider == ProviderType.APPLE -> UiText.of(
            Res.string.android_and_then,
            UiText.of(Res.plurals.apps_402a, plan.itemCount),
            UiText.of(Res.plurals.versions, plan.versionCount),
        )

        provider == ProviderType.GOOGLE_PLAY -> UiText.of(Res.plurals.apps_402a, plan.itemCount)

        else -> UiText.of(Res.string.and_their_cached_summaries, UiText.of(Res.plurals.repositories, plan.itemCount))
    }

    private fun cache(provider: ProviderType): StringResource = when (provider) {
        ProviderType.APPLE -> Res.string.reviews_builds_and_certificates
        ProviderType.GOOGLE_PLAY -> Res.string.store_listings_tracks_reviews_and_users
        ProviderType.FIREBASE -> Res.string.today_snapshots_and_saved_records
        else -> Res.string.pending_reviews_viewed_files_and_today
    }

    private fun webhooks(provider: ProviderType, state: StepState): UiText = UiText.of(
        if (state ==
            StepState.WARNING
        ) {
            Res.string.some_webhooks_couldnt_be_removed_on
        } else {
            Res.string.webhooks_on_and_on_stackconnects_push
        },
        provider.webhookHost,
    )

    /** Google Play sends its notifications through a project of the user. */
    private val ProviderType.webhookHost: String get() = if (this == ProviderType.GOOGLE_PLAY) "Google Cloud" else style.name

    fun resultTitle(deletion: Deletion, outcome: Deletion.Outcome): UiText = when (deletion) {
        is Deletion.One -> {
            val name = deletion.account.account.name
            when (outcome) {
                Deletion.Outcome.DELETED -> UiText.of(Res.string.was_deleted, name)
                Deletion.Outcome.DELETED_WITH_LEFTOVERS -> UiText.of(Res.string.was_deleted_with_something_to_check, name)
                else -> UiText.of(Res.string.couldnt_delete, name)
            }
        }

        is Deletion.All -> {
            UiText.of(
                when (outcome) {
                    Deletion.Outcome.DELETED -> Res.string.all_accounts_were_deleted
                    Deletion.Outcome.DELETED_WITH_LEFTOVERS -> Res.string.all_accounts_were_deleted_with_something
                    else -> Res.string.couldnt_reset_stackconnect
                },
            )
        }
    }

    fun resultMessage(deletion: Deletion, outcome: Deletion.Outcome): UiText = when (outcome) {
        Deletion.Outcome.ACCOUNT_KEPT -> UiText.of(Res.string.its_cached_data_was_cleared_but_the)

        Deletion.Outcome.NOTHING_DELETED -> UiText.of(Res.string.its_data_couldnt_be_read_so_nothing_was)

        Deletion.Outcome.RESET_FAILED -> UiText.of(Res.string.some_data_couldnt_be_deleted_from_this)

        Deletion.Outcome.DELETED, Deletion.Outcome.DELETED_WITH_LEFTOVERS -> when (deletion) {
            is Deletion.One -> {
                UiText.of(Res.string.nothing_of_it_is_left_on_this_iphone, deletion.account.account.providerType.style.name)
            }

            is Deletion.All -> {
                UiText.of(Res.string.stackconnect_is_back_to_how_it_was_when)
            }
        }
    }

    fun summary(deletion: Deletion, outcome: Deletion.Outcome): List<SummaryRow> = when {
        outcome == Deletion.Outcome.ACCOUNT_KEPT -> listOf(
            SummaryRow(UiText.of(Res.string.cached_data), UiText.of(Res.string.cleared), StatusTone.SUCCESS),
            SummaryRow(UiText.of(Res.string.account), UiText.of(Res.string.still_here), StatusTone.ERROR),
            SummaryRow(UiText.of(Res.string.credentials), UiText.of(Res.string.kept)),
        )

        outcome.isFailure -> emptyList()

        deletion is Deletion.One -> ofOne(deletion.account)

        else -> ofAll(deletion.accounts)
    }

    private fun ofOne(progress: AccountProgress): List<SummaryRow> {
        val result = progress.result ?: return emptyList()
        val provider = progress.account.providerType
        return listOfNotNull(
            count(if (provider.codeHost == null) Res.string.apps_removed else Res.string.repositories_removed, result.itemCount)
                .takeIf { provider != ProviderType.FIREBASE },
            count(Res.string.project_links_removed, result.projectLinksRemoved),
            webhooks(listOf(result)),
            SummaryRow(UiText.of(Res.string.credentials), UiText.of(Res.string.deleted)),
        )
    }

    private fun ofAll(accounts: List<AccountProgress>): List<SummaryRow> {
        val results = accounts.mapNotNull { it.result }
        return listOfNotNull(
            count(Res.string.accounts_deleted, accounts.size),
            count(Res.string.apps_and_repositories_removed, results.sumOf { it.itemCount }),
            webhooks(results),
            SummaryRow(UiText.of(Res.string.credentials), UiText.of(Res.string.deleted)),
        )
    }

    private fun count(title: StringResource, count: Int) = SummaryRow(UiText.of(title), UiText.Plain(count.toString()))

    /** Only when there were any. */
    private fun webhooks(results: List<AccountDeletionResult>): SummaryRow? {
        val total = results.sumOf { it.webhookCount }
        val removed = results.sumOf { it.webhooksRemoved }
        return when {
            total == 0 -> null

            removed == total -> count(Res.string.push_webhooks_removed, total)

            else -> SummaryRow(
                UiText.of(Res.string.push_webhooks_removed),
                UiText.of(Res.string.of_e824, removed, total.toString()),
                StatusTone.WARNING,
            )
        }
    }

    fun leftovers(deletion: Deletion): List<LeftoverCard> = deletion.leftovers.map { (account, leftover) ->
        val host = account.providerType.webhookHost
        val text = when {
            account.providerType.codeHost == null -> UiText.of(Res.string.push_notifications_for_couldnt_be_turned, leftover.name, host)
            leftover.isDisconnected -> UiText.of(Res.string.a_webhook_on_couldnt_be_removed_it_no, host, leftover.name)
            else -> UiText.of(Res.string.a_webhook_on_couldnt_be_removed_to, host, leftover.name)
        }
        LeftoverCard(text, leftover.settingsUrl?.let { UiText.of(Res.string.open_on, leftover.name, host) }, leftover.settingsUrl)
    }
}
