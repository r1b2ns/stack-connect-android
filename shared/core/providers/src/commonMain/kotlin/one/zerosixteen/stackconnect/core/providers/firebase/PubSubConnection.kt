package one.zerosixteen.stackconnect.core.providers.firebase

import io.github.r1b2ns.stackcore.GooglePubSub
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.providers.CoreSession

/**
 * The Pub/Sub topic Google Play sends the purchases of an app to, and the subscription that brings them to the push
 * service. Only with a service account.
 */
interface PubSubConnection : AutoCloseable {
    /** `false` when the topic was there already. */
    suspend fun createTopic(projectId: String, topicId: String): Outcome<Boolean>

    /** Lets Google Play publish to the topic. */
    suspend fun allowGooglePlay(projectId: String, topicId: String): Outcome<Unit>

    /** The address is private: it never goes to a log or to the screen. */
    suspend fun savePushSubscription(projectId: String, subscriptionId: String, topicId: String, endpoint: String): Outcome<Unit>

    suspend fun deleteSubscription(projectId: String, subscriptionId: String): Outcome<Unit>
}

internal class CorePubSubConnection(private val session: CoreSession<GooglePubSub>) : PubSubConnection {
    override suspend fun createTopic(projectId: String, topicId: String) = session.write { it.createTopic(projectId, topicId) }

    override suspend fun allowGooglePlay(projectId: String, topicId: String) =
        session.write { it.grantPlayPublisher(projectId, topicId) }

    override suspend fun savePushSubscription(projectId: String, subscriptionId: String, topicId: String, endpoint: String) =
        session.write { it.upsertPushSubscription(projectId, subscriptionId, topicId, endpoint) }

    override suspend fun deleteSubscription(projectId: String, subscriptionId: String) =
        session.write { it.deleteSubscription(projectId, subscriptionId) }

    override fun close() = session.close()
}
