package one.zerosixteen.stackconnect.feature.push

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.push.common.PushTarget

/** Everything of a provider, or only the items of a project. */
@Serializable
internal data class ProviderPushRoute(val provider: String, val projectId: String? = null) : Route {
    val target: PushTarget get() = PushTarget(provider, projectId = projectId)
}

/** The kinds of alerts of a code host, on a screen without room beside its repositories. */
@Serializable
internal data class CodeKindsRoute(val provider: String) : Route

@Serializable
internal data class ProjectPushRoute(val projectId: String) : Route

/** Takes back every webhook. Opening it starts that. */
@Serializable
internal data object WebhookRemovalRoute : Route
