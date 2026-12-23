package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.model.AccountModel

/** What to do with an account that is already here. [raw] goes to analytics. */
enum class ConflictChoice(val raw: String) {
    /** It takes what the file says and keeps its data here. */
    REPLACE("replace"),

    /** A second account, named "… (2)". */
    KEEP_BOTH("keep_both"),

    /** It stays as it is, and what the file has about it points at it. */
    SKIP("skip"),
}

/**
 * @param existing the account here with the same credentials, or the same name for a person who signed in
 * @param isUnusable its credentials in the file are damaged: it cannot be imported
 */
data class PreviewAccount(val entry: BackupAccountEntry, val existing: AccountModel?, val isUnusable: Boolean) {
    val fileId: String get() = entry.account.id
    val isAlreadyHere: Boolean get() = existing != null
}

/** What a file has, compared with this device. Nothing was written yet. */
class BackupPreview(
    val payload: BackupPayload,
    val accounts: List<PreviewAccount>,
    /** Accounts of services this build cannot add. They are counted, never named. */
    val hiddenAccountCount: Int,
) {
    val dataItems: List<BackupDataItem> = BackupDataItem.entries.filter { it.isIn(payload.sections) }
    val counts: BackupCounts = BackupCounts(payload.sections)
}

/** The numbers in the summaries of the preview. */
data class BackupCounts(
    val projects: Int,
    val projectGroups: Int,
    val projectPhotos: Int,
    val nowWidgets: Int,
    val homeWidgets: Int,
    val favorites: Int,
    val watchedRepositories: Int,
    val alertCategories: Int,
    val authenticatorCodes: Int,
    val replyTemplates: Int,
) {
    constructor(sections: BackupSections) : this(
        projects = sections.projects.sizeOf { projects },
        projectGroups = sections.projects.sizeOf { groups },
        projectPhotos = sections.projects.sizeOf { projects.filter { it.icon?.type == BackupProjectIcon.PHOTO && it.id in icons } },
        nowWidgets = sections.home.sizeOf { nowLayout?.widgets },
        homeWidgets = sections.home.sizeOf { widgetConfigurations },
        favorites = (sections.annotations?.markCount() ?: 0) + (sections.codeRepositories?.size ?: 0),
        watchedRepositories = sections.push.sizeOf { watchedRepositories },
        alertCategories = sections.push?.alertCategories?.size ?: 0,
        authenticatorCodes = sections.authenticator?.size ?: 0,
        replyTemplates = sections.preferences.sizeOf { replyTemplates },
    )
}

private inline fun <T> T?.sizeOf(list: T.() -> List<*>?): Int = this?.list()?.size ?: 0

/** An app marked both as a record and with the app counts once. */
private fun BackupAnnotations.markCount(): Int {
    val records = records.filter { it.isFavorite || it.isArchived }.map { it.recordId }
    return (records + appFlags.map { "${it.accountId}.${it.appId}" }).distinct().size
}

/** @param accountIds by their id in the file */
data class BackupImportSelection(
    val accountIds: Set<String> = emptySet(),
    val choices: Map<String, ConflictChoice> = emptyMap(),
    val dataItems: Set<BackupDataItem> = emptySet(),
) {
    fun choice(fileId: String): ConflictChoice = choices[fileId] ?: ConflictChoice.REPLACE
}
