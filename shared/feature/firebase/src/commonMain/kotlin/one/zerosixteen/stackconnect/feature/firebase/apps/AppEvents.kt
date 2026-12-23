package one.zerosixteen.stackconnect.feature.firebase.apps

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.resources.UiText

/** What a screen over the list of apps did. The list tells it, because the other screen is gone by then. */
class AppEvents {
    /** @param problem what the user has to read instead of a snackbar. */
    class Event(val projectId: String, val text: UiText? = null, val problem: Problem? = null, val changesList: Boolean = false)

    private val queue = MutableSharedFlow<Event>(extraBufferCapacity = 8)

    fun of(projectId: String): Flow<Event> = queue.filter { it.projectId == projectId }

    fun send(event: Event) {
        val _ = queue.tryEmit(event)
    }
}
