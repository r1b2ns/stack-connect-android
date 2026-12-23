package one.zerosixteen.stackconnect.core.sync.deletion

import kotlinx.coroutines.CancellationException
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.database.AccountCleanupDao
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.CodeRepositoryEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionReferences
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome

class AccountDeletionDependencies(
    val accounts: AccountDao,
    val cleanup: AccountCleanupDao,
    val secrets: SecretStore,
    val appleSessions: AppleSessionReferences,
    val googleSignOut: GoogleSignOut,
    val hooks: List<AccountHooks>,
)

/**
 * The only way to delete an account. Everything is read first, so a failed read deletes nothing. What belongs to the
 * account is removed as well as possible. If the account itself cannot be deleted its credentials are kept, so it still
 * works, and the whole deletion can be tried again.
 *
 * Run it in the application's scope: leaving the screen must not stop it.
 */
class AccountDeleter(private val dependencies: AccountDeletionDependencies) {
    private val log = StackLog.tag("AccountDeletion")

    suspend fun delete(account: AccountModel, progress: (AccountDeletionEvent) -> Unit = {}): Outcome<AccountDeletionResult> {
        val steps = Steps(progress)
        return try {
            storageOutcome { run(account, steps) }.also { if (it is Outcome.Failure) steps.fail() }
        } catch (error: CancellationException) {
            steps.fail()
            throw error
        }
    }

    private suspend fun run(account: AccountModel, steps: Steps): AccountDeletionResult = with(dependencies) {
        steps.begin(AccountDeletionStep.PREPARING)
        val belongings = read(account)
        steps.plan(belongings.plan)
        steps.end()

        steps.begin(AccountDeletionStep.REMOVING_ITEMS)
        val _ = bestEffort { cleanup.deleteItems(account.id) }
        steps.end()

        steps.begin(AccountDeletionStep.CLEARING_CACHE)
        val _ = bestEffort { cleanup.deleteCaches(account.id) }
        steps.end()

        steps.begin(AccountDeletionStep.UNLINKING_PROJECTS)
        val links = bestEffort { cleanup.unlinkFromProjects(account.id) }
        steps.end(hasWarning = links == null)

        // While the credentials are there: they remove the webhooks from the service.
        steps.begin(AccountDeletionStep.TURNING_OFF_PUSH)
        val removed = hooks
            .mapNotNull {
                bestEffort {
                    it.removeAll(
                        account,
                        belongings.repositories,
                    )
                }
            }.fold(RemovedHooks(), RemovedHooks::plus)
        steps.end(hasWarning = removed.leftovers.isNotEmpty())

        steps.begin(AccountDeletionStep.REMOVING_ACCOUNT)
        accounts.delete(account.id)
        steps.end()

        steps.begin(AccountDeletionStep.DELETING_CREDENTIALS)
        secrets.delete(SecretKeys.credentials(account.id))
        steps.end()

        steps.begin(AccountDeletionStep.SIGNING_OUT)
        val _ = bestEffort { signOut(belongings) }
        steps.end()

        AccountDeletionResult(belongings.plan.itemCount, belongings.plan.versionCount, links ?: 0, removed.total, removed.leftovers)
    }

    private suspend fun read(account: AccountModel): Belongings = with(dependencies) {
        val repositories = cleanup.repositories(account.id).map(CodeRepositoryEntity::toModel)
        val itemCount = when (account.providerType) {
            ProviderType.APPLE -> cleanup.appCount(account.id)
            ProviderType.GOOGLE_PLAY -> cleanup.playAppCount(account.id)
            ProviderType.FIREBASE -> 0
            else -> repositories.size
        }
        val versionCount = if (account.providerType == ProviderType.APPLE) cleanup.versionCount(account.id) else 0
        val googleLogin = if (account.providerType.usesGoogle) googleLoginId(account.id) else null
        val appleId = if (account.providerType == ProviderType.APPLE) appleSessions.appleId(account.id) else null
        val others = accounts.all().map { it.id } - account.id
        val signOut = when {
            googleLogin != null && googleLogin !in googleLoginIds(others) -> AccountDeletionPlan.SignOut.GOOGLE
            appleId != null && appleSessions.accountsUsing(appleId, others).isEmpty() -> AccountDeletionPlan.SignOut.APPLE_ID
            else -> null
        }
        val pushTargets = hooks.sumOf { bestEffort { it.count(account) } ?: 0 }
        val steps = AccountDeletionPlan.steps(account.providerType, pushTargets > 0, signOut)
        Belongings(AccountDeletionPlan(steps, itemCount, versionCount, pushTargets, signOut), repositories, googleLogin, appleId)
    }

    /** Asks again who uses the login: another account can have been added meanwhile. */
    private suspend fun signOut(belongings: Belongings) = with(dependencies) {
        val remaining = accounts.all().map { it.id }
        belongings.googleLoginId?.let { if (it !in googleLoginIds(remaining)) googleSignOut.signOut(it) }
        belongings.appleId?.let { appleSessions.releaseIfUnused(it, remaining) }
    }

    private suspend fun googleLoginIds(accountIds: List<String>): List<String> = accountIds.mapNotNull { googleLoginId(it) }

    // Firebase stores the same field.
    private suspend fun googleLoginId(accountId: String): String? =
        (
            dependencies.secrets.readObject<GooglePlayCredentials>(
                SecretKeys.credentials(accountId),
            ) as? SecretRead.Found
        )?.value?.googleLoginId

    private suspend fun <T> bestEffort(block: suspend () -> T): T? = storageOutcome(block)
        .also {
            if (it is Outcome.Failure) log.w { "A part was not removed: ${it.error::class.simpleName}" }
        }.getOrNull()

    private val ProviderType.usesGoogle: Boolean get() = this == ProviderType.GOOGLE_PLAY || this == ProviderType.FIREBASE

    private class Belongings(
        val plan: AccountDeletionPlan,
        val repositories: List<CodeRepository>,
        val googleLoginId: String?,
        val appleId: String?,
    )

    /** Tells only about the steps of the plan. */
    private class Steps(private val progress: (AccountDeletionEvent) -> Unit) {
        private var planned = setOf(AccountDeletionStep.PREPARING)
        private var current = AccountDeletionStep.PREPARING

        fun plan(plan: AccountDeletionPlan) {
            planned = plan.steps.toSet()
            progress(AccountDeletionEvent.Planned(plan))
        }

        fun begin(step: AccountDeletionStep) {
            current = step
            tell(AccountDeletionStepState.ACTIVE)
        }

        fun end(hasWarning: Boolean = false) =
            tell(if (hasWarning) AccountDeletionStepState.WARNING else AccountDeletionStepState.DONE)

        fun fail() = tell(AccountDeletionStepState.FAILED)

        private fun tell(state: AccountDeletionStepState) {
            if (current in planned) progress(AccountDeletionEvent.Step(current, state))
        }
    }
}
