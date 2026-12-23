package one.zerosixteen.stackconnect.core.now.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.database.NowCardDao
import one.zerosixteen.stackconnect.core.now.NowReadState
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import kotlin.time.Clock
import kotlin.time.Instant

/** What the user did with the cards of the feed. */
class NowReadStates(private val dao: NowCardDao, private val preferences: PreferenceStore, private val clock: Clock) {
    private val lock = Mutex()
    private var opening: Opening? = null
    private var isOpened = false

    private class Opening(val previous: Instant?)

    val state: Flow<NowReadState> = flow {
        val previous = previousOpening()
        emitAll(
            combine(dao.observeAll(), flowOf(previous)) { cards, opened ->
                NowReadState(
                    seenCardIds = cards.filter { it.seenAt != null }.mapTo(mutableSetOf()) { it.cardId },
                    dismissedCardIds = cards.filter { it.dismissedAt != null }.mapTo(mutableSetOf()) { it.cardId },
                    previousOpening = opened,
                )
            }.distinctUntilChanged(),
        )
    }

    /** Now is on screen. Once for each start of the app: what is new stays new while the user walks around. */
    suspend fun opened() {
        val _ = previousOpening()
        lock.withLock {
            if (isOpened) return
            isOpened = true
            preferences.set(PreferenceKeys.nowLastOpenedAt, clock.now().toEpochMilliseconds())
        }
    }

    private suspend fun previousOpening(): Instant? = lock.withLock {
        val known = opening ?: Opening(
            preferences.get(PreferenceKeys.nowLastOpenedAt).takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds),
        ).also { opening = it }
        known.previous
    }

    suspend fun markSeen(cardId: String) = dao.markSeen(cardId, clock.now().toEpochMilliseconds())

    suspend fun dismiss(cardId: String) = dao.dismiss(cardId, clock.now().toEpochMilliseconds())

    suspend fun restore(cardId: String) = dao.restore(cardId)
}
