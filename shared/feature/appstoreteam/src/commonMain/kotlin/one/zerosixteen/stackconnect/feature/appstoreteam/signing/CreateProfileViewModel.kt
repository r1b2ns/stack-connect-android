package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.catalog.ProfileKind
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.providers.appstore.NewProfile
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_file_saved
import one.zerosixteen.stackconnect.core.resources.android_save_failed
import one.zerosixteen.stackconnect.core.resources.bundle_id
import one.zerosixteen.stackconnect.core.resources.certificates
import one.zerosixteen.stackconnect.core.resources.devices
import one.zerosixteen.stackconnect.core.resources.missing_required_fields
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.profile_content_unavailable
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Export
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportType
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkFilled
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName
import org.jetbrains.compose.resources.StringResource

enum class ProfileStep(internal val title: StringResource) {
    TYPE(Res.string.type),
    IDENTIFIER(Res.string.bundle_id),
    CERTIFICATES(Res.string.certificates),
    DEVICES(Res.string.devices),
    NAME(Res.string.name),
}

/** What the account has to put in a profile. */
@Immutable
data class ProfileParts(
    val identifiers: List<BundleIdentifierModel> = emptyList(),
    /** Without the expired ones: Apple refuses them. */
    val certificates: List<CertificateModel> = emptyList(),
    /** Only those that are on. */
    val devices: List<DeviceModel> = emptyList(),
)

@Immutable
data class CreateProfileState(
    val step: ProfileStep = ProfileStep.TYPE,
    val kind: ProfileKind? = null,
    val identifierId: String? = null,
    val certificateIds: Set<String> = emptySet(),
    val deviceIds: Set<String> = emptySet(),
    /** The steps that show also what does not fit the type. */
    val showsAll: Set<ProfileStep> = emptySet(),
    val parts: ProfileParts = ProfileParts(),
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    val error: UiText? = null,
    val created: ProvisioningProfileModel? = null,
    val isDownloading: Boolean = false,
) {
    val steps: List<ProfileStep>
        get() = if (kind?.needsDevices == false) ProfileStep.entries - ProfileStep.DEVICES else ProfileStep.entries

    val identifiers: List<BundleIdentifierModel>
        get() = parts.identifiers.filter { fits(ProfileStep.IDENTIFIER) { kind -> kind.accepts(it) } }
    val certificates: List<CertificateModel>
        get() = parts.certificates.filter { fits(ProfileStep.CERTIFICATES) { kind -> kind.accepts(it) } }
    val devices: List<DeviceModel>
        get() = parts.devices.filter { fits(ProfileStep.DEVICES) { kind -> kind.accepts(it) } }
    val identifier: BundleIdentifierModel? get() = parts.identifiers.firstOrNull { it.id == identifierId }

    private fun fits(step: ProfileStep, accepts: (ProfileKind) -> Boolean) = step in showsAll || kind?.let(accepts) != false
}

class CreateProfileViewModel(private val accountId: String, private val dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.CREATE_PROFILE) {
    val name = DraftField()
    private val current = MutableStateFlow(CreateProfileState())
    private val signingExports = SigningExports(dependencies.files)
    internal val exports: Flow<Export> = signingExports.exports
    val state: StateFlow<CreateProfileState> = combine(current, signingExports.isDownloading) { state, isDownloading ->
        state.copy(isDownloading = isDownloading)
    }.stateIn(viewModelScope, whileShown, CreateProfileState())
    override val isFinished: Boolean get() = current.value.created != null
    private var content: String? = null

    init {
        load()
    }

    /** All three at once, while the user picks a type. */
    fun load() {
        current.update { it.copy(isLoading = true, loadError = null) }
        val _ = viewModelScope.launch {
            val provisioning = dependencies.provisioning
            val outcomes = coroutineScope {
                listOf(
                    async { provisioning.refreshIdentifiers(accountId) },
                    async { provisioning.refreshCertificates(accountId) },
                    async { provisioning.refreshDevices(accountId) },
                ).awaitAll()
            }
            val now = dependencies.clock.now()
            val parts = ProfileParts(
                provisioning
                    .observeIdentifiers(accountId)
                    .first()
                    .orEmpty()
                    .sortedByName { it.name },
                provisioning
                    .observeCertificates(accountId)
                    .first()
                    .orEmpty()
                    .filter { !it.isExpired(now) }
                    .sortedByName { it.displayName },
                provisioning
                    .observeDevices(accountId)
                    .first()
                    .orEmpty()
                    .filter { it.isEnabled }
                    .sortedByName { it.name },
            )
            val error = outcomes.firstNotNullOfOrNull { it.errorOrNull() }
            current.update { it.copy(parts = parts, isLoading = false, loadError = error?.let(AppStoreErrors::text)) }
        }
    }

    fun pick(kind: ProfileKind) {
        tap(AnalyticsButton.SELECT)
        // What was chosen for another type may not fit this one.
        current.update {
            it.copy(
                step = ProfileStep.IDENTIFIER,
                kind = kind,
                identifierId = null,
                certificateIds = emptySet(),
                deviceIds = emptySet(),
                showsAll = emptySet(),
                error = null,
            )
        }
    }

    fun pick(identifier: BundleIdentifierModel) {
        tap(AnalyticsButton.SELECT)
        current.update { it.copy(identifierId = identifier.id, step = ProfileStep.CERTIFICATES, error = null) }
    }

    /** What is hidden again is not sent either. */
    fun showAll(isOn: Boolean) = current.update { state ->
        val shown = state.copy(showsAll = if (isOn) state.showsAll + state.step else state.showsAll - state.step)
        shown.copy(
            certificateIds = shown.certificateIds.intersect(shown.certificates.mapTo(mutableSetOf()) { it.id }),
            deviceIds = shown.deviceIds.intersect(shown.devices.mapTo(mutableSetOf()) { it.id }),
        )
    }

    fun select(certificate: CertificateModel, isSelected: Boolean) {
        tap(AnalyticsButton.SELECT)
        current.update { it.copy(certificateIds = it.certificateIds.with(certificate.id, isSelected)) }
    }

    fun select(device: DeviceModel, isSelected: Boolean) {
        tap(AnalyticsButton.SELECT)
        current.update { it.copy(deviceIds = it.deviceIds.with(device.id, isSelected)) }
    }

    private fun Set<String>.with(id: String, isIn: Boolean) = if (isIn) this + id else this - id

    fun selectAllDevices(areSelected: Boolean) {
        tap(if (areSelected) AnalyticsButton.SELECT_ALL else AnalyticsButton.SELECT_NONE)
        current.update { it.copy(deviceIds = if (areSelected) it.devices.mapTo(mutableSetOf()) { device -> device.id } else emptySet()) }
    }

    fun next() {
        tap(AnalyticsButton.CONTINUE)
        move(1)
    }

    fun back() {
        if (isWriting.value) return
        tap(AnalyticsButton.BACK)
        move(-1)
    }

    private fun move(by: Int) = current.update { state ->
        state.steps.getOrNull(state.steps.indexOf(state.step) + by)?.let { state.copy(step = it, error = null) } ?: state
    }

    fun create() {
        tap(AnalyticsButton.CREATE)
        if (!name.checkFilled()) return
        val request = request(current.value)
        if (request == null) {
            current.update { it.copy(error = UiText.of(Res.string.missing_required_fields)) }
            return
        }
        current.update { it.copy(error = null) }
        write(
            AnalyticsAction.CREATE_PROFILE,
            mapOf(AnalyticsParameterKey.KIND to request.profileType.analytics),
            onFailure = { error ->
                val problem = error.toSigningProblem()
                if (problem.asksAdmin) show(problem) else current.update { it.copy(error = problem.text) }
            },
            change = {
                dependencies.access.withAccount(accountId) { dependencies.provisioning.createProfile(it, request) }
            },
        ) { made ->
            content = made.content
            current.update { it.copy(created = made.item) }
        }
    }

    private fun request(state: CreateProfileState): NewProfile? {
        val kind = state.kind ?: return null
        val identifierId = state.identifierId ?: return null
        val hasDevices = !kind.needsDevices || state.deviceIds.isNotEmpty()
        return NewProfile(
            name.text.trim(),
            kind.raw,
            identifierId,
            state.certificateIds.toList(),
            if (kind.needsDevices) state.deviceIds.toList() else emptyList(),
        ).takeIf { state.certificateIds.isNotEmpty() && hasDevices }
    }

    fun download(saves: Boolean) {
        val profile = current.value.created ?: return
        tap(AnalyticsButton.DOWNLOAD)
        val _ = viewModelScope.launch {
            val outcome = signingExports.export(ExportType.PROFILE, profile.fileName, saves) {
                content?.let { Outcome.Success(it) } ?: dependencies.provisioning.profileFile(accountId, profile.id)
            } ?: return@launch
            track(AnalyticsAction.DOWNLOAD_PROFILE, outcome)
            outcome.errorOrNull()?.let { show(it.toSigningProblem(Res.string.profile_content_unavailable)) }
        }
    }

    internal fun onSaved(isSaved: Boolean) = tell(if (isSaved) Res.string.android_file_saved else Res.string.android_save_failed)
}
