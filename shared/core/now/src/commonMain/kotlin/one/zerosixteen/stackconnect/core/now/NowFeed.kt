package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import java.time.ZoneId
import kotlin.time.Instant

/** What the user already did with the cards, on this device only. */
data class NowReadState(
    val seenCardIds: Set<String> = emptySet(),
    val dismissedCardIds: Set<String> = emptySet(),
    /** The opening before this one; `null` on the first. What came after it is new. */
    val previousOpening: Instant? = null,
)

data class NowAccount(val account: AccountModel, val state: State, val isMissing: Boolean = false) {
    enum class State {
        SIGN_IN_REQUIRED,

        /** Nothing of it is stored yet. */
        FIRST_LOAD,

        /** What was read before is still there. */
        FAILED,
        READY,
    }
}

/** How the sync goes, for the state of the accounts. */
data class NowSyncState(
    val isSyncing: Boolean = false,
    /** Synced once, whatever the result. */
    val syncedAccountIds: Set<String> = emptySet(),
    /** Whose last sync failed. */
    val failedAccountIds: Set<String> = emptySet(),
)

/** The cards of every account, in order. Built from stored data only. */
data class NowFeed(
    /** In the order they were added. */
    val accounts: List<NowAccount> = emptyList(),
    private val sections: Map<NowSection, List<NowCard>> = emptyMap(),
    val newCardIds: Set<String> = emptySet(),
) {
    val isEmpty: Boolean get() = sections.values.all { it.isEmpty() }

    /** Those that came since the last opening and were not seen, of the ones the board shows. */
    val newCount: Int get() = sections.entries.sumOf { (section, cards) -> cards.take(section.limit).count { it.id in newCardIds } }

    /** All of them; the board shows the first ones. */
    fun cards(section: NowSection): List<NowCard> = sections[section].orEmpty()

    companion object {
        fun of(data: NowData, readState: NowReadState, sync: NowSyncState, zone: ZoneId): NowFeed {
            val cards = FirebaseCards.withCrashHints(
                SignInCards.of(data) + CodeCards.of(data) + StoreCards.of(data, zone) + FirebaseCards.of(data),
            )
            // What a card stands for stays away also when that card was dismissed.
            val superseded = cards.flatMapTo(mutableSetOf()) { it.supersedes }
            val shown = cards
                .filter { it.dedupeKey !in superseded && it.id !in readState.dismissedCardIds }
                .distinctEvents()
                .distinctBy { it.id }
                .sortedWith(cardOrder)
            return NowFeed(
                accounts = data.accounts.values.map { NowAccount(it, state(it, data, sync), data.isMissing(it)) },
                sections = shown.groupBy { it.section },
                newCardIds = shown.filter { it.isNew(readState) }.mapTo(mutableSetOf()) { it.id },
            )
        }

        private val cardOrder =
            compareBy<NowCard> { it.section }.thenByDescending { it.priority }.thenByDescending { it.date }.thenBy { it.id }

        /** The same event stays in its strongest section. */
        private fun List<NowCard>.distinctEvents(): List<NowCard> {
            val (keyed, others) = partition { it.dedupeKey != null }
            return keyed
                .sortedWith(compareBy<NowCard> { it.section.rank }.then(cardOrder))
                .distinctBy { it.dedupeKey } + others
        }

        private fun NowCard.isNew(readState: NowReadState): Boolean {
            val opened = readState.previousOpening ?: return false
            return section != NowSection.NUMBERS && date > opened && id !in readState.seenCardIds
        }

        private fun state(account: AccountModel, data: NowData, sync: NowSyncState): NowAccount.State = when {
            account.login != null && data.issues[account.id].needsSignIn -> NowAccount.State.SIGN_IN_REQUIRED

            sync.isSyncing && account.id !in sync.syncedAccountIds -> NowAccount.State.FIRST_LOAD

            // Its password is being used again: the banner says so.
            account.login != null && data.issues[account.id] == AccountIssue.RECONNECTING -> NowAccount.State.READY

            !sync.isSyncing && account.id in sync.failedAccountIds -> NowAccount.State.FAILED

            else -> NowAccount.State.READY
        }

        private fun NowData.isMissing(account: AccountModel) =
            issues[account.id] == AccountIssue.MISSING_CREDENTIALS
    }
}
