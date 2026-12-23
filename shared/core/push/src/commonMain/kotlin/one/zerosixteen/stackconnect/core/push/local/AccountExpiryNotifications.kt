package one.zerosixteen.stackconnect.core.push.local

import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.notify.Notifier
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.PushNotification
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account_expired
import one.zerosixteen.stackconnect.core.resources.account_expiring_soon
import one.zerosixteen.stackconnect.core.resources.the_account_has_expired_re_import_its
import one.zerosixteen.stackconnect.core.resources.the_account_will_expire_on_request_a_new
import one.zerosixteen.stackconnect.core.resources.the_sign_in_for_expired_or_was_revoked
import one.zerosixteen.stackconnect.core.resources.today_sign_in_expired
import one.zerosixteen.stackconnect.core.sync.ExpiredSessions
import one.zerosixteen.stackconnect.core.sync.PostSyncPhase
import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import java.text.DateFormat
import java.util.Date
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * An account that stops working, told once while the app is closed: a shared one that ended or ends within a day, and one
 * whose sign-in expired. The app tells it too when it opens, where it can be solved.
 */
class AccountExpiryNotifications(
    private val accounts: AccountDao,
    private val sessions: ExpiredSessions,
    private val preferences: PreferenceStore,
    private val notifier: Notifier,
    private val clock: Clock,
) : PostSyncStep {
    override val phase = PostSyncPhase.PUSH

    override suspend fun run(mode: SyncMode, changes: SyncChange) {
        if (mode != SyncMode.LIGHTWEIGHT) return
        val due = accounts.all().map { it.toModel() }.flatMap { listOfNotNull(ending(it), signedOut(it)) }
        val told = preferences.get(PreferenceKeys.accountExpiryNotified)
        due.filter { it.mark !in told }.forEach { notifier.show(it.notification) }
        // Only what is still due: an account that got its new file may end again.
        val marks = due.map { it.mark }.toSet()
        if (marks != told) preferences.set(PreferenceKeys.accountExpiryNotified, marks)
    }

    private class Notice(val mark: String, val notification: PushNotification)

    private suspend fun signedOut(account: AccountModel): Notice? {
        if (!sessions.isExpired(account)) return null
        val notification = PushNotification(
            tag = "account-session.${account.id}",
            channel = PushChannel.ACCOUNTS,
            title = UiText.of(Res.string.today_sign_in_expired),
            lines = listOf(UiText.of(Res.string.the_sign_in_for_expired_or_was_revoked, account.name)),
            link = DeepLink.Home.url,
        )
        return Notice("${account.id}|session", notification)
    }

    private fun ending(account: AccountModel): Notice? {
        val date = account.expirationDate ?: return null
        val left = date - clock.now()
        if (left > SOON) return null
        val hasEnded = !left.isPositive()
        val day = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(date.toEpochMilliseconds()))
        val text = if (hasEnded) {
            UiText.of(Res.string.the_account_has_expired_re_import_its, account.name)
        } else {
            UiText.of(Res.string.the_account_will_expire_on_request_a_new, account.name, day)
        }
        val notification = PushNotification(
            tag = "account-expiry.${account.id}",
            channel = PushChannel.ACCOUNTS,
            title = UiText.of(if (hasEnded) Res.string.account_expired else Res.string.account_expiring_soon),
            lines = listOf(text),
            link = DeepLink.Reimport(account.id).url,
        )
        return Notice("${account.id}|${date.toEpochMilliseconds()}|$hasEnded", notification)
    }

    private companion object {
        val SOON = 24.hours
    }
}
