package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.BetaAppLocalizationModel
import one.zerosixteen.stackconnect.core.model.BetaBuildLocalizationModel
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BetaTesterModel
import one.zerosixteen.stackconnect.core.model.BuildDetailModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.TeamMemberModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.BetaGroupChange
import one.zerosixteen.stackconnect.core.providers.appstore.NewBetaGroup
import one.zerosixteen.stackconnect.core.sync.appstore.WriteLocks
import one.zerosixteen.stackconnect.core.sync.appstore.isAmbiguous
import one.zerosixteen.stackconnect.core.sync.appstore.require

/** What Apple asks for before people outside the team can test. */
data class TestInformation(val contact: ReviewContactModel?, val texts: BetaAppLocalizationModel?) {
    val isComplete: Boolean
        get() = contact != null && texts != null &&
            listOf(contact.firstName, contact.lastName, contact.email, contact.phone, texts.description, texts.feedbackEmail)
                .none { it.isNullOrBlank() } &&
            (
                contact.isDemoAccountRequired != true ||
                    !(contact.demoAccountName.isNullOrBlank() || contact.demoAccountPassword.isNullOrBlank())
            )

    // The contact has the password of a demo account.
    override fun toString(): String = "TestInformation(isComplete=$isComplete)"
}

/** The builds of an app, who tests them and what the testers see. Never stored: the states change on Apple's side. */
@Suppress("TooManyFunctions")
class AppStoreTestFlightRepository(private val connections: AccountConnections) {
    private val locks = WriteLocks()
    private val groups = LastAnswers<List<BetaGroupModel>>()
    private val builds = LastAnswers<List<BuildModel>>()
    private val groupBuilds = LastAnswers<List<BuildModel>>()
    private val testers = LastAnswers<List<BetaTesterModel>>()
    private val information = LastAnswers<TestInformation>()

    fun observeGroups(accountId: String, appId: String): Flow<List<BetaGroupModel>?> = groups.observe("$accountId/$appId")

    /** The newest of every platform. */
    fun observeBuilds(accountId: String, appId: String): Flow<List<BuildModel>?> = builds.observe("$accountId/$appId")

    fun observeBuildsOfGroup(groupId: String): Flow<List<BuildModel>?> = groupBuilds.observe(groupId)

    fun observeTesters(groupId: String): Flow<List<BetaTesterModel>?> = testers.observe(groupId)

    fun observeInformation(accountId: String, appId: String): Flow<TestInformation?> = information.observe("$accountId/$appId")

    // Groups and the builds of the app

    suspend fun refresh(accountId: String, appId: String): Outcome<Unit> = outcomeOf {
        coroutineScope {
            val newBuilds = async { connection(accountId).builds(appId, NEWEST_BUILDS) }
            readGroups(accountId, appId)
            builds.save("$accountId/$appId", newBuilds.await().getOrThrow())
        }
    }

    suspend fun refreshGroups(accountId: String, appId: String): Outcome<Unit> = outcomeOf { readGroups(accountId, appId) }

    private suspend fun readGroups(accountId: String, appId: String): List<BetaGroupModel> {
        val key = "$accountId/$appId"
        // Apple counts the testers apart: the last known number stays until the new one is there.
        val counts = groups.find(key).orEmpty().associate { it.id to it.testerCount }
        val read = connection(accountId).betaGroups(appId).getOrThrow().map { it.copy(testerCount = it.testerCount ?: counts[it.id]) }
        groups.save(key, read)
        return read
    }

    /** Without it a group is still right: a failure is no error of the screen. */
    suspend fun refreshTesterCounts(accountId: String, appId: String) {
        val connection = connections.appStore(accountId).getOrNull() ?: return
        groups.find("$accountId/$appId").orEmpty().forEach { group ->
            connection.testerCount(group.id).getOrNull()?.let { setCount(group.id, it) }
        }
    }

    private fun setCount(groupId: String, count: Int) = groups.changeAll { all ->
        all.map { if (it.id == groupId) it.copy(testerCount = count) else it }
    }

    /** A group that a lost answer had already made is found again instead of being made twice. */
    suspend fun createGroup(account: AccountModel, appId: String, group: NewBetaGroup): Outcome<BetaGroupModel> = outcomeOf {
        account.require(AccountModel::canAdd, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, appId, group.name) {
            val before = groups.find("${account.id}/$appId").orEmpty().map { it.id }
            val answer = connection(account.id).createBetaGroup(appId, group)
            val made = answer.recover { readGroups(account.id, appId).firstOrNull { it.name == group.name && it.id !in before } }
            groups.change("${account.id}/$appId") { all -> all.filter { it.id != made.id } + made.copy(testerCount = 0) }
            made
        }
    }

    suspend fun updateGroup(account: AccountModel, group: BetaGroupModel, change: BetaGroupChange): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, group.id) {
            val saved = connection(account.id).updateBetaGroup(group.id, change).getOrThrow()
            groups.changeAll { all -> all.map { if (it.id == group.id) saved.copy(testerCount = it.testerCount) else it } }
        }
    }

    suspend fun deleteGroup(account: AccountModel, groupId: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, groupId) {
            connection(account.id).deleteBetaGroup(groupId).orGone()
            groups.changeAll { all -> all.filter { it.id != groupId } }
        }
    }

    // Builds

    /** Newest first. Any platform and any state without [platform]. */
    suspend fun page(accountId: String, appId: String, platform: String?, pageToken: String?): Outcome<Page<BuildModel>> = outcomeOf {
        connection(accountId).buildsPage(appId, platform, pageToken = pageToken).getOrThrow()
    }

    suspend fun build(accountId: String, buildId: String): Outcome<BuildDetailModel> = outcomeOf {
        connection(accountId).buildDetail(buildId).getOrThrow().also { detail -> changeBuild(buildId) { detail.build } }
    }

    /** It cannot be undone. One that already expired counts as done. */
    suspend fun expire(account: AccountModel, buildId: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, buildId) {
            val connection = connection(account.id)
            connection.expireBuild(buildId).recover {
                Unit.takeIf {
                    connection
                        .buildDetail(buildId)
                        .getOrNull()
                        ?.build
                        ?.isExpired == true
                }
            }
            changeBuild(buildId) { it.copy(isExpired = true) }
        }
    }

    private fun changeBuild(buildId: String, change: (BuildModel) -> BuildModel) = listOf(builds, groupBuilds).forEach { lists ->
        lists.changeAll { all -> all.map { if (it.id == buildId) change(it) else it } }
    }

    suspend fun refreshBuildsOfGroup(accountId: String, groupId: String): Outcome<Unit> = outcomeOf {
        groupBuilds.save(groupId, connection(accountId).buildsOfGroup(groupId).getOrThrow().sortedByDescending { it.uploadedDate })
    }

    suspend fun addBuild(account: AccountModel, groupId: String, build: BuildModel): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, groupId) {
            val connection = connection(account.id)
            connection.addBuildToGroups(build.id, listOf(groupId)).recover {
                Unit.takeIf {
                    connection
                        .buildsOfGroup(groupId)
                        .getOrNull()
                        .orEmpty()
                        .any { it.id == build.id }
                }
            }
            groupBuilds.change(groupId) { all ->
                (all.filter { it.id != build.id } + build).sortedByDescending { it.uploadedDate }
            }
        }
    }

    suspend fun removeBuild(account: AccountModel, groupId: String, buildId: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, groupId) {
            connection(account.id).removeBuildFromGroup(buildId, groupId).orGone()
            groupBuilds.change(groupId) { all -> all.filter { it.id != buildId } }
        }
    }

    /** What the testers of a build read in the language the app edits: English, or the first there is. */
    suspend fun whatToTest(accountId: String, buildId: String): Outcome<BetaBuildLocalizationModel?> = outcomeOf {
        connection(accountId).buildLocalizations(buildId).getOrThrow().preferred { it.locale }
    }

    /** Saves the text and sends the build. The text stays saved when the build is refused. */
    suspend fun submit(account: AccountModel, buildId: String, texts: BetaBuildLocalizationModel?, whatToTest: String): Outcome<Unit> =
        outcomeOf {
            account.require(AccountModel::canEdit, AccountRuleResource.TEST_FLIGHT)
            locks.withLock(account.id, buildId) {
                val connection = connection(account.id)
                // The text of the last try is there already.
                val saved = connection.buildLocalizations(buildId).getOrThrow()
                val existing = saved.firstOrNull { it.locale == (texts?.locale ?: DEFAULT_LOCALE) }
                when {
                    existing == null -> {
                        connection
                            .createBuildLocalization(
                                buildId,
                                texts?.locale ?: DEFAULT_LOCALE,
                                whatToTest,
                            ).getOrThrow()
                    }

                    existing.whatsNew != whatToTest -> {
                        connection.updateBuildLocalization(existing.id, whatToTest).getOrThrow()
                    }
                }
                connection.submitBuildForBetaReview(buildId).recover {
                    val state = connection
                        .buildDetail(buildId)
                        .getOrNull()
                        ?.build
                        ?.externalBuildState
                    Unit.takeIf { state != null && state != READY_TO_SUBMIT }
                }
                changeBuild(buildId) { it.copy(externalBuildState = "WAITING_FOR_BETA_REVIEW") }
            }
        }

    // Testers

    suspend fun refreshTesters(accountId: String, groupId: String): Outcome<Unit> = outcomeOf {
        val read = connection(accountId).testers(groupId).getOrThrow()
        testers.save(groupId, read)
    }

    suspend fun teamMembers(accountId: String): Outcome<List<TeamMemberModel>> = outcomeOf {
        connection(accountId).teamMembers().getOrThrow()
    }

    /** Somebody who is already in the group stays as they are. */
    suspend fun addTester(
        account: AccountModel,
        groupId: String,
        email: String,
        firstName: String?,
        lastName: String?,
    ): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canAdd, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, groupId, email.lowercase()) {
            val connection = connection(account.id)
            val added = connection
                .addTester(groupId, email, firstName?.ifBlank { null }, lastName?.ifBlank { null })
                .recover { connection.testers(groupId).getOrNull()?.firstOrNull { it.email.equals(email, ignoreCase = true) } }
            testers.change(groupId) { all -> all.filter { it.id != added.id } + added }
            testers.find(groupId)?.let { setCount(groupId, it.size) }
        }
    }

    /** Out of this group only: the person can be in others. */
    suspend fun removeTester(account: AccountModel, groupId: String, testerId: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, groupId, testerId) {
            connection(account.id).removeTester(groupId, testerId).orGone()
            testers.change(groupId) { all -> all.filter { it.id != testerId } }
            testers.find(groupId)?.let { setCount(groupId, it.size) }
        }
    }

    suspend fun resendInvite(account: AccountModel, appId: String, testerId: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.TEST_FLIGHT)
        connection(account.id).resendInvite(testerId, appId).getOrThrow()
    }

    // Test information

    suspend fun refreshInformation(accountId: String, appId: String): Outcome<TestInformation> = outcomeOf {
        coroutineScope {
            val connection = connection(accountId)
            val contact = async { connection.betaReviewContact(appId) }
            val texts = connection.betaAppLocalizations(appId).getOrThrow().preferred { it.locale }
            val answer = contact.await()
            // An app that never had testers outside the team has none.
            val found = if (answer.errorOrNull() is AppError.NotFound) null else answer.getOrThrow()
            TestInformation(found, texts).also { information.save("$accountId/$appId", it) }
        }
    }

    /** The contact is only changed, never made: Apple makes it. */
    suspend fun saveInformation(
        account: AccountModel,
        appId: String,
        contact: ReviewContactModel?,
        feedbackEmail: String,
        description: String,
    ): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, appId, "information") {
            val connection = connection(account.id)
            if (contact != null) connection.updateBetaReviewContact(contact).getOrThrow()
            val existing = connection.betaAppLocalizations(appId).getOrThrow().preferred { it.locale }
            val texts = if (existing == null) {
                connection.createBetaAppLocalization(appId, DEFAULT_LOCALE, feedbackEmail, description)
            } else {
                connection.updateBetaAppLocalization(existing.id, feedbackEmail, description)
            }
            information.save("${account.id}/$appId", TestInformation(contact, texts.getOrThrow()))
        }
    }

    private suspend fun connection(accountId: String): AppStoreConnection = connections.appStore(accountId).getOrThrow()

    private fun <T> List<T>.preferred(locale: (T) -> String): T? = firstOrNull { locale(it) == DEFAULT_LOCALE } ?: firstOrNull()

    companion object {
        const val DEFAULT_LOCALE: String = "en-US"
        const val READY_TO_SUBMIT: String = "READY_FOR_BETA_SUBMISSION"
        private const val NEWEST_BUILDS = 20
    }
}

/** The value of an answer that was lost on its way, or the error when the change was not made. */
internal suspend fun <T : Any> Outcome<T>.recover(find: suspend () -> T?): T {
    val error = errorOrNull() ?: return getOrThrow()
    return (if (error.isAmbiguous) find() else null) ?: throw error
}

/** What is already deleted counts as deleted. */
internal fun Outcome<Unit>.orGone() {
    errorOrNull()?.takeIf { it !is AppError.NotFound }?.let { throw it }
}
