package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.ReplyTemplateDao
import one.zerosixteen.stackconnect.core.database.ReplyTemplateEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.resources.copy
import kotlin.time.Clock
import kotlin.uuid.Uuid

/** The saved replies of an account. They never leave the device, except in a backup. */
class ReplyTemplateRepository(private val dao: ReplyTemplateDao, private val clock: Clock) {
    /** The newest first. Editing does not move a template. */
    fun observe(accountId: String): Flow<List<ReplyTemplateModel>> = dao.observe(accountId).map { rows ->
        rows
            .map(ReplyTemplateEntity::toModel)
            .sortedWith(compareByDescending<ReplyTemplateModel> { it.createdAt }.thenBy { it.id })
    }

    suspend fun create(accountId: String, title: String, body: String): Outcome<Unit> {
        val now = clock.now()
        return save(ReplyTemplateModel(Uuid.random().toString(), accountId, title.trim(), body.trim(), now, now))
    }

    suspend fun update(template: ReplyTemplateModel, title: String, body: String): Outcome<Unit> =
        save(template.copy(title = title.trim(), body = body.trim(), updatedAt = clock.now()))

    suspend fun delete(id: String): Outcome<Unit> = storageOutcome { dao.delete(id) }

    /** Also brings back what was just deleted. */
    suspend fun save(template: ReplyTemplateModel): Outcome<Unit> = storageOutcome { saveUnlessGone { dao.save(template.toEntity()) } }
}
