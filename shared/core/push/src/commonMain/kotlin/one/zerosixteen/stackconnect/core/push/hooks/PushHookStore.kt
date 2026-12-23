package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.PushDao
import one.zerosixteen.stackconnect.core.database.PushHookEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookKind

/** The hooks of the stores as this device knows them. */
class PushHookStore(private val dao: PushDao, private val accounts: AccountDao) {
    val hooks: Flow<List<PushHook>> = dao.observeHooks().map { rows -> rows.map(PushHookEntity::toModel) }

    fun observe(kind: PushHookKind): Flow<List<PushHook>> = hooks.map { all -> all.filter { it.kind == kind } }

    suspend fun of(kind: PushHookKind): List<PushHook> = observe(kind).first()

    suspend fun find(hookId: String): PushHook? = dao.hook(hookId)?.toModel()

    suspend fun save(hook: PushHook) {
        val _ = unlessAccountIsGone { dao.saveHook(hook.toEntity()) }
    }

    suspend fun remove(hookId: String) = dao.deleteHook(hookId)

    /** The new one is there before the old one goes, so that no message arrives in between without its app. */
    suspend fun replace(old: PushHook, new: PushHook) {
        save(new)
        if (old.hookId != new.hookId) remove(old.hookId)
    }

    suspend fun account(id: String): AccountModel? = accounts.find(id)?.toModel()
}
