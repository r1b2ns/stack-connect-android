package one.zerosixteen.stackconnect.feature.now.homescreen

import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.now.NowData
import kotlin.time.Instant

/** An app the launcher offers, on its icon and in its search. */
internal data class AppShortcut(val app: HomeScreenApp, val name: String) {
    val id: String get() = "app/${app.accountId}/${app.appId}"
    val link: DeepLink get() = DeepLink.App(app.accountId, app.appId)
}

/** The favorites, then those that changed last. An app that two accounts have is there once. */
internal fun appShortcuts(data: NowData, limit: Int = MAX_SHORTCUTS): List<AppShortcut> = shortcutCandidates(data)
    .sortedWith(
        compareByDescending(Candidate::isFavorite)
            .thenByDescending { it.changedAt ?: Instant.DISTANT_PAST }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.shortcut.name },
    ).map { it.shortcut }
    .distinctBy { it.app.appId }
    .take(limit)

/** Every app a shortcut may still lead to: the user may have pinned one that is no longer offered. */
internal fun knownShortcuts(data: NowData): Set<String> = shortcutCandidates(data).mapTo(mutableSetOf()) { it.shortcut.id }

private class Candidate(val shortcut: AppShortcut, val isFavorite: Boolean, val changedAt: Instant?)

private fun shortcutCandidates(data: NowData): List<Candidate> {
    val appStore = data.apps
        .filter { data.accounts[it.accountId]?.allowsApp(it.bundleId) == true }
        .map { Candidate(AppShortcut(HomeScreenApp(it.accountId, it.id, it.iconUrl), it.name), it.isFavorite, it.lastModifiedDate) }
    val play = data.playApps
        .filter { data.accounts[it.accountId]?.allowsApp(it.app.packageName) == true }
        .map { (accountId, app) ->
            Candidate(
                AppShortcut(HomeScreenApp(accountId, app.packageName, app.iconUrl), app.displayName),
                app.isFavorite,
                changedAt = null,
            )
        }
    return appStore + play
}

/** Launchers show four or five, the two of the app itself among them. */
private const val MAX_SHORTCUTS = 4
