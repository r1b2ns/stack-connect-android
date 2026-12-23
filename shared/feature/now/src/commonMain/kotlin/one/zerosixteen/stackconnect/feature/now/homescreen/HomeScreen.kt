package one.zerosixteen.stackconnect.feature.now.homescreen

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.sync.PostSyncPhase
import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep

/** What the app keeps on the home screen of the device. A desktop has none: nothing is bound there. */
interface HomeScreen {
    /** The Firebase projects its widgets follow, so that the app reads their numbers too. */
    val followedProjects: Flow<Set<NowWidgetTarget.FirebaseProject>>

    /** A value when the user changed the language or the size of the text. */
    val lookChanges: Flow<Unit>

    /** Loads the icons the widgets need: they cannot do it themselves. */
    suspend fun loadIcons()

    suspend fun update()

    /** For the place where the user chooses a widget. */
    suspend fun publishPreviews()

    /** The widgets stay where they are, but forget what they were set to. */
    suspend fun clear()
}

/**
 * Keeps the home screen like the app: after each sync, and while the user changes things in the app, from hiding an app
 * to removing an account.
 */
class HomeScreenKeeper internal constructor(
    private val cards: HomeScreenCards,
    private val home: HomeScreen?,
    private val scope: CoroutineScope,
) {
    fun start(isAppActive: Flow<Boolean>) {
        val home = home ?: return
        scope.launch {
            // A last time when the app leaves: what just changed may not have been drawn yet.
            isAppActive.distinctUntilChanged().collectLatest { isActive ->
                if (isActive) cards.changes.conflate().collect { attempt(home::update) } else attempt(home::update)
            }
        }
        scope.launch { home.lookChanges.collectLatest { attempt(home::update) } }
        scope.launch { home.lookChanges.onStart { emit(Unit) }.collectLatest { attempt(home::publishPreviews) } }
    }

    // What the launcher does with a widget is out of our hands, and the app must not close because of it.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun attempt(work: suspend () -> Unit) = try {
        work()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        StackLog.tag("Widgets").w { "The home screen was not updated: ${error::class.simpleName}" }
    }
}

/** The icons first: the widgets are drawn with those that are on the device. */
internal class HomeScreenIconStep(private val home: HomeScreen?) : PostSyncStep {
    override val phase = PostSyncPhase.WIDGET_ICONS

    override suspend fun run(mode: SyncMode, changes: SyncChange) {
        home?.loadIcons()
    }
}

internal class HomeScreenStep(private val home: HomeScreen?) : PostSyncStep {
    override val phase = PostSyncPhase.WIDGETS

    override suspend fun run(mode: SyncMode, changes: SyncChange) {
        home?.update()
    }
}

internal class HomeScreenReset(private val home: HomeScreen?) : ResetStep {
    override val phase = ResetStep.Phase.LOCAL

    override suspend fun run() {
        home?.clear()
        home?.update()
    }
}
