package one.zerosixteen.stackconnect.feature.onboarding.expiry

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** [value] goes to analytics. */
enum class ExpiryKind(val value: String) { EXPIRED("expired"), EXPIRING_SOON("expiringSoon") }

/** A shared account that ended, or is about to. */
@Immutable
data class ExpiringAccount(val id: String, val name: String, val kind: ExpiryKind, val date: Instant)

/**
 * The shared account to tell the user about: at most one in each launch. An expired one comes back at every launch until
 * its new file is here; one that is about to expire is told once for each date.
 */
class AccountExpiry(
    private val accounts: AccountRepository,
    private val preferences: PreferenceStore,
    private val clock: Clock,
) {
    @Volatile
    private var hasShown = false

    val changes: Flow<Unit> = accounts.accounts
        .map { all -> all.map { it.id to it.expirationDate } }
        .distinctUntilChanged()
        .map { }

    suspend fun next(): ExpiringAccount? {
        if (hasShown) return null
        val warned = preferences.get(PreferenceKeys.accountExpiryWarnedExpiringSoon)
        return nextExpiring(accounts.all(), warned, clock.now())
    }

    suspend fun markShown(account: ExpiringAccount) {
        hasShown = true
        if (account.kind != ExpiryKind.EXPIRING_SOON) return
        val known = accounts.all().map { it.id }
        preferences.update(PreferenceKeys.accountExpiryWarnedExpiringSoon) { warned ->
            // One date for each account, and none of an account that is gone.
            val others = warned.filter { mark -> mark.substringBefore(SEPARATOR).let { it in known && it != account.id } }
            others.toSet() + account.mark
        }
    }
}

/** Expired ones first, then the earliest date, then the name. */
internal fun nextExpiring(accounts: List<AccountModel>, warned: Set<String>, now: Instant): ExpiringAccount? = accounts
    .mapNotNull { account ->
        val date = account.expirationDate ?: return@mapNotNull null
        val kind = when {
            date <= now -> ExpiryKind.EXPIRED
            date - now <= SOON -> ExpiryKind.EXPIRING_SOON
            else -> return@mapNotNull null
        }
        ExpiringAccount(account.id, account.name, kind, date)
    }.filter { it.kind == ExpiryKind.EXPIRED || it.mark !in warned }
    .minWithOrNull(compareBy<ExpiringAccount> { it.kind }.thenBy { it.date }.thenBy { it.name.lowercase() })

private val ExpiringAccount.mark: String get() = "$id$SEPARATOR${date.toEpochMilliseconds()}"

private const val SEPARATOR = "|"
private val SOON = 24.hours
