package one.zerosixteen.stackconnect.feature.appstore.submit

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.catalog.ReleaseType
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_demo_account_is_required_but_not
import one.zerosixteen.stackconnect.core.resources.no_build_selected
import one.zerosixteen.stackconnect.core.resources.no_screenshots_uploaded
import one.zerosixteen.stackconnect.core.resources.whats_new_is_empty
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import org.jetbrains.compose.resources.StringResource

/** What App Review needs, and what the user should look at once more before sending a version. */
@Immutable
data class ReviewChecklist(
    val build: String? = null,
    /** The first version of a platform has nothing new to tell: App Store Connect does not even show the field. */
    val whatsNew: WhatsNew = WhatsNew.EMPTY,
    val version: String? = null,
    val demoAccount: DemoAccount = DemoAccount.NOT_REQUIRED,
    val hasScreenshots: Boolean = false,
    val releaseType: ReleaseType = ReleaseType.MANUAL,
    val isPhased: Boolean = false,
) {
    enum class WhatsNew { FILLED, EMPTY, NOT_REQUIRED }

    enum class DemoAccount { FILLED, EMPTY, NOT_REQUIRED }

    val missing: List<MissingPiece>
        get() = listOfNotNull(
            MissingPiece.BUILD.takeIf { build == null },
            MissingPiece.WHATS_NEW.takeIf { whatsNew == WhatsNew.EMPTY },
            MissingPiece.SCREENSHOTS.takeIf { !hasScreenshots },
            MissingPiece.DEMO_ACCOUNT.takeIf { demoAccount == DemoAccount.EMPTY },
        )

    companion object {
        /** Any language with a text or a screenshot is enough. */
        fun of(
            version: AppStoreVersionModel,
            build: BuildModel?,
            texts: List<AppStoreLocalizationModel>,
            contact: ReviewContactModel?,
            hasScreenshots: Boolean,
            phased: PhasedReleaseModel?,
            isFirstVersion: Boolean,
        ) = ReviewChecklist(
            build = build?.let { it.version ?: it.displayVersion },
            whatsNew = when {
                texts.any { !it.whatsNew.isNullOrBlank() } -> WhatsNew.FILLED
                isFirstVersion -> WhatsNew.NOT_REQUIRED
                else -> WhatsNew.EMPTY
            },
            version = version.versionString,
            demoAccount = when {
                contact?.isDemoAccountRequired != true -> DemoAccount.NOT_REQUIRED
                contact.demoAccountName.isNullOrBlank() || contact.demoAccountPassword.isNullOrBlank() -> DemoAccount.EMPTY
                else -> DemoAccount.FILLED
            },
            hasScreenshots = hasScreenshots,
            releaseType = ReleaseType.fromRaw(version.releaseType),
            isPhased = phased != null,
        )
    }
}

enum class MissingPiece(val text: StringResource) {
    BUILD(Res.string.no_build_selected),
    WHATS_NEW(Res.string.whats_new_is_empty),
    SCREENSHOTS(Res.string.no_screenshots_uploaded),
    DEMO_ACCOUNT(Res.string.a_demo_account_is_required_but_not),
}

/** Reads the pieces of the checklist. When one cannot be read the answer is that failure: unknown is not missing. */
class ReviewChecklistLoader(private val apps: AppStoreAppRepository, private val metadata: AppStoreMetadataRepository) {
    suspend fun load(accountId: String, version: AppStoreVersionModel): Outcome<ReviewChecklist> = outcomeOf {
        coroutineScope {
            val build = async { apps.refreshBuild(accountId, version.id).getOrThrow() }
            val contact = async { metadata.reviewContact(accountId, version.id).getOrThrow() }
            val phased = async { apps.refreshPhasedRelease(accountId, version.id).getOrThrow() }
            val texts = metadata.refreshLocalizations(accountId, version.id).getOrThrow()
            val hasScreenshots = texts.any { text ->
                metadata.screenshotSets(accountId, text.id).getOrThrow().any { it.screenshots.isNotEmpty() }
            }
            val others = apps.observeVersions(accountId, version.appId).first().filter { it.id != version.id }
            ReviewChecklist.of(
                version,
                build.await(),
                texts,
                contact.await(),
                hasScreenshots,
                phased.await(),
                isFirstVersion = others.none { it.platform == version.platform },
            )
        }
    }
}
