package one.zerosixteen.stackconnect.core.sync.play

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.database.PlayAppDao
import one.zerosixteen.stackconnect.core.database.PlayAppEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.sync.mapAtMost

/** The apps of a Google Play account: those Google lists and those the user added by hand, with their icons. */
class PlayAppList(private val dao: PlayAppDao) {
    /** Reads the list and saves it. A failure leaves the stored one alone. */
    suspend fun refresh(account: AccountModel, source: PlaySource): Outcome<List<GooglePlayAppItem>> {
        val listed = when (val answer = source.apps()) {
            is Outcome.Success -> answer.value.filter { account.allowsApp(it.packageName) }
            is Outcome.Failure -> return answer
        }
        val stored = dao.apps(account.id).map(PlayAppEntity::toModel)
        val merged = mergePlayApps(listed, stored.filter { account.allowsApp(it.packageName) })
        val apps = merged.mapAtMost(ICONS_AT_ONCE) { app ->
            app.copy(iconUrl = app.iconUrl ?: source.iconUrl(app.packageName).getOrNull())
        }
        unlessAccountIsGone { dao.save(apps.map { it.toEntity(account.id) }) }
        val kept = apps.map { it.packageName }.toSet()
        stored.filter { it.packageName !in kept }.forEach { dao.delete(account.id, it.packageName) }
        return Outcome.Success(apps)
    }

    private companion object {
        const val ICONS_AT_ONCE = 4
    }
}

internal fun mergePlayApps(listed: List<GooglePlayAppItem>, stored: List<GooglePlayAppItem>): List<GooglePlayAppItem> {
    val icons = stored.associate { it.packageName to it.iconUrl }
    val fresh = listed.map { app ->
        app.copy(title = app.title?.ifEmpty { null }, iconUrl = icons[app.packageName], isManuallyAdded = false)
    }
    return (fresh + stored.filter { it.isManuallyAdded })
        .distinctBy { it.packageName }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
}
