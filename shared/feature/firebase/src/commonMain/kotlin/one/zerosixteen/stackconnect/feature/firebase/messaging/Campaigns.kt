package one.zerosixteen.stackconnect.feature.firebase.messaging

import io.github.r1b2ns.stackcore.CloudMessage
import io.github.r1b2ns.stackcore.CloudMessageTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.database.CampaignDao
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.CampaignRecord
import one.zerosixteen.stackconnect.core.model.CampaignStatus
import one.zerosixteen.stackconnect.core.model.CampaignTarget
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.sync.data.isUncertain
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Who gets a push. */
sealed interface Audience {
    data class Topic(val topic: String) : Audience

    data class Condition(val condition: String) : Audience

    /** One message for each app, to the topic named after it. */
    data class Apps(val apps: List<FirebaseAppModel>) : Audience
}

/** What is sent. */
data class PushText(
    val title: String,
    val body: String,
    val imageUrl: String? = null,
    val label: String? = null,
    val data: Map<String, String> = emptyMap(),
)

/** One message of a campaign. The [name] tells it from the others. */
data class PushTarget(val name: String, val target: CloudMessageTarget)

/** @param failures why, for each message that Google refused */
data class SendResult(
    val sent: Set<String> = emptySet(),
    val unknown: Set<String> = emptySet(),
    val failures: Map<String, AppError> = emptyMap(),
) {
    /** Those that must not be sent once more. */
    val settled: Set<String> get() = sent + unknown

    val status: CampaignStatus
        get() = when {
            unknown.isNotEmpty() -> CampaignStatus.UNKNOWN
            failures.isEmpty() -> CampaignStatus.SENT
            sent.isEmpty() -> CampaignStatus.FAILED
            else -> CampaignStatus.PARTIALLY_FAILED
        }
}

val Audience.targets: List<PushTarget>
    get() = when (this) {
        is Audience.Topic -> listOf(PushTarget(topic, CloudMessageTarget.Topic(topic)))
        is Audience.Condition -> listOf(PushTarget(condition, CloudMessageTarget.Condition(condition)))
        is Audience.Apps -> apps.map { it.topic }.distinct().map { PushTarget(it, CloudMessageTarget.Topic(it)) }
    }

internal val Audience.type: CampaignTarget
    get() = when (this) {
        is Audience.Topic -> CampaignTarget.TOPIC
        is Audience.Condition -> CampaignTarget.CONDITION
        is Audience.Apps -> CampaignTarget.USER_SEGMENT
    }

/** The topic an app subscribes to: its identifier, with the characters a topic takes. */
internal val FirebaseAppModel.topic: String get() = identifier.orEmpty().replace(notInTopic, "_")

private val notInTopic = Regex("[^A-Za-z0-9\\-_.~%]")

/** The pushes that were sent from this device. Google keeps no list of them. */
class Campaigns(private val connections: AccountConnections, private val history: CampaignDao, private val clock: Clock) {
    fun observe(projectId: String): Flow<List<CampaignRecord>> = history.observe(projectId).map { all -> all.map { it.toModel() } }

    @OptIn(ExperimentalUuidApi::class)
    fun newId(): String = Uuid.random().toString()

    /**
     * Sends one message for each target, one after the other. A target that was sent [before], or perhaps sent, never gets it
     * again. The campaign is stored as unknown until the last answer: if the app ends halfway, that is the truth.
     */
    suspend fun send(
        accountId: String,
        projectId: String,
        id: String,
        text: PushText,
        audience: Audience,
        before: SendResult = SendResult(),
    ): Outcome<SendResult> = storageOutcome {
        val connection = connections.firebase(accountId).getOrThrow()
        val record = CampaignRecord(
            id = id,
            title = text.title,
            body = text.body,
            imageUrl = text.imageUrl,
            targetType = audience.type,
            targetValue = audience.targets.joinToString(",") { it.name },
            analyticsLabel = text.label,
            sentAt = clock.now(),
            status = CampaignStatus.UNKNOWN,
            sentCount = before.sent.size,
            failedCount = 0,
        )
        history.save(record.toEntity(projectId))
        val messageIds = mutableListOf<String>()
        var result = before.copy(failures = emptyMap())
        audience.targets.filter { it.name !in before.settled }.forEach { target ->
            val message = CloudMessage(target.target, text.title, text.body, text.imageUrl, text.data, text.label)
            val answer = connection.send(projectId, message).onSuccess { messageIds += it }
            result = result.with(target.name, answer.errorOrNull())
        }
        val done = record.copy(
            messageIds = messageIds,
            status = result.status,
            sentCount = result.sent.size,
            failedCount = result.failures.size,
        )
        history.save(done.toEntity(projectId))
        result
    }

    private fun SendResult.with(target: String, error: AppError?) = when {
        error == null -> copy(sent = sent + target)
        error.isUncertain -> copy(unknown = unknown + target)
        else -> copy(failures = failures + (target to error))
    }

    /** Only from this list: a push cannot be recalled. */
    suspend fun delete(campaign: CampaignRecord) = history.delete(campaign.id)

    suspend fun restore(projectId: String, campaign: CampaignRecord) = history.save(campaign.toEntity(projectId))
}
