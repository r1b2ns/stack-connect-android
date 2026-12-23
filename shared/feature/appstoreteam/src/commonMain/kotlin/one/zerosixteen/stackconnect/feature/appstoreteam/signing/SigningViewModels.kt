package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.appstoreui.shareFolder
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.catalog.Capabilities
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.BundleCapabilityModel
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_device_disabled
import one.zerosixteen.stackconnect.core.resources.android_device_enabled
import one.zerosixteen.stackconnect.core.resources.android_file_saved
import one.zerosixteen.stackconnect.core.resources.android_name_saved
import one.zerosixteen.stackconnect.core.resources.android_save_failed
import one.zerosixteen.stackconnect.core.resources.apple_rejected_this_change
import one.zerosixteen.stackconnect.core.resources.certificate_content_unavailable
import one.zerosixteen.stackconnect.core.resources.profile_content_unavailable
import one.zerosixteen.stackconnect.core.resources.the_resource_was_not_found_it_may_have
import one.zerosixteen.stackconnect.core.sync.data.AppStoreProvisioningRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Export
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportType
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.newExportFolder
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName
import org.jetbrains.compose.resources.StringResource
import java.io.File
import java.io.IOException
import kotlin.io.encoding.Base64
import kotlin.time.Clock
import kotlin.time.Instant

class SigningDependencies(
    val access: StoreAccess,
    val provisioning: AppStoreProvisioningRepository,
    val files: SignedFiles,
    val clock: Clock,
)

/** Writes certificates and profiles for other apps. They only have public parts. */
class SignedFiles(private val clock: Clock, private val root: File = shareFolder()) {
    /** @param content in Base64, `null` when Apple gave none. */
    internal suspend fun create(name: String, content: String): Outcome<File> = outcomeOf {
        withContext(Dispatchers.IO) {
            try {
                File(newExportFolder(root, clock.now()), name).apply { writeBytes(Base64.Mime.decode(content)) }
            } catch (error: IOException) {
                throw AppError.Storage(error)
            } catch (error: IllegalArgumentException) {
                throw AppError.InvalidResponse(cause = error)
            }
        }
    }

    internal companion object {
        /** A name for a file, whatever the thing is called. */
        fun name(name: String, fallback: String, ending: String): String {
            val safe = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "-").trim().trimStart('.')
            return "${safe.ifEmpty { fallback }}.$ending"
        }
    }
}

/** The file of one certificate or profile on its way out of the app. One at a time. */
class SigningExports(private val files: SignedFiles) {
    private val ready = Channel<Export>(Channel.BUFFERED)
    private val busy = MutableStateFlow(false)
    internal val exports: Flow<Export> = ready.receiveAsFlow()
    val isDownloading: StateFlow<Boolean> = busy.asStateFlow()

    /** @param read the content in Base64. `null` when another one is on its way. */
    internal suspend fun export(type: ExportType, name: String, saves: Boolean, read: suspend () -> Outcome<String?>): Outcome<File>? {
        if (!busy.compareAndSet(expect = false, update = true)) return null
        return try {
            read().prepare(files, name).onSuccess { ready.send(Export(it, type, saves)) }
        } finally {
            busy.value = false
        }
    }
}

/** A list of what a team signs with. */
@Immutable
data class SigningListState<T>(
    val load: LoadState = LoadState(),
    val items: List<T> = emptyList(),
    val canAdd: Boolean = false,
    /** The account holder has an agreement to accept before Apple gives anything. */
    val needsAgreement: Boolean = false,
    val now: Instant = Instant.DISTANT_PAST,
)

abstract class SigningListViewModel<T>(
    private val accountId: String,
    protected val dependencies: SigningDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
    private val items: Flow<List<T>?>,
) : ListViewModel(tracker, screen) {
    private val needsAgreement = MutableStateFlow(false)

    val state: StateFlow<SigningListState<T>> = combine(
        loading,
        items,
        needsAgreement,
        dependencies.access.account(accountId),
    ) { load, items, needsAgreement, account ->
        SigningListState(
            load = if (needsAgreement) LoadState(load.isRefreshing, hasContent = true) else load.copy(hasContent = items != null),
            items = items.orEmpty(),
            canAdd = !needsAgreement && account?.canAdd(AccountRuleResource.PROVISIONING) == true,
            needsAgreement = needsAgreement,
            now = dependencies.clock.now(),
        )
    }.stateIn(viewModelScope, whileShown, SigningListState())

    protected abstract suspend fun refreshList(): Outcome<Unit>

    final override suspend fun read(): Outcome<*> = refreshList().also { outcome ->
        needsAgreement.value = outcome.errorOrNull()?.let(AppStoreErrors::isPendingAgreement) == true
    }

    final override suspend fun hasRows(): Boolean = items.first() != null
}

class CertificatesViewModel(private val accountId: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningListViewModel<CertificateModel>(
        accountId,
        dependencies,
        tracker,
        AnalyticsScreen.CERTIFICATES_LIST,
        dependencies.provisioning.observeCertificates(accountId),
    ) {
    init {
        load()
    }

    override suspend fun refreshList() = dependencies.provisioning.refreshCertificates(accountId)
}

class IdentifiersViewModel(private val accountId: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningListViewModel<BundleIdentifierModel>(
        accountId,
        dependencies,
        tracker,
        AnalyticsScreen.IDENTIFIERS_LIST,
        dependencies.provisioning.observeIdentifiers(accountId),
    ) {
    init {
        load()
    }

    override suspend fun refreshList() = dependencies.provisioning.refreshIdentifiers(accountId)
}

class DevicesViewModel(private val accountId: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningListViewModel<DeviceModel>(
        accountId,
        dependencies,
        tracker,
        AnalyticsScreen.DEVICES_LIST,
        dependencies.provisioning.observeDevices(accountId),
    ) {
    init {
        load()
    }

    override suspend fun refreshList() = dependencies.provisioning.refreshDevices(accountId)
}

class ProfilesViewModel(private val accountId: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningListViewModel<ProvisioningProfileModel>(
        accountId,
        dependencies,
        tracker,
        AnalyticsScreen.PROFILES_LIST,
        dependencies.provisioning.observeProfiles(accountId),
    ) {
    init {
        load()
    }

    override suspend fun refreshList() = dependencies.provisioning.refreshProfiles(accountId)
}

/** What asks for a yes above a detail. */
@Immutable
sealed interface SigningPrompt {
    data object Delete : SigningPrompt

    data object Rename : SigningPrompt

    data object DisableDevice : SigningPrompt

    data class DisableCapability(val capability: BundleCapabilityModel) : SigningPrompt
}

@Immutable
data class SigningDetailState<T>(
    val load: LoadState = LoadState(),
    val item: T? = null,
    val account: AccountModel? = null,
    val prompt: SigningPrompt? = null,
    val isDownloading: Boolean = false,
    /** It was deleted from here: the screen has to go. */
    val isDeleted: Boolean = false,
    val now: Instant = Instant.DISTANT_PAST,
) {
    val canEdit: Boolean get() = account?.canEdit(AccountRuleResource.PROVISIONING) == true
    val canDelete: Boolean get() = account?.canDelete(AccountRuleResource.PROVISIONING) == true
}

/** One thing of a list. The list has it already, unless the app was closed in between. */
abstract class SigningDetailViewModel<T : Any>(
    protected val accountId: String,
    protected val dependencies: SigningDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
    private val item: Flow<T?>,
) : ListViewModel(tracker, screen) {
    private val content = MutableStateFlow(Content())
    private val signingExports = SigningExports(dependencies.files)

    /** Files that are ready to leave the app. */
    internal val exports: Flow<Export> = signingExports.exports

    val state: StateFlow<SigningDetailState<T>> = combine(
        loading,
        item,
        content,
        dependencies.access.account(accountId),
        signingExports.isDownloading,
    ) { load, item, content, account, isDownloading ->
        val gone = UiText.of(Res.string.the_resource_was_not_found_it_may_have).takeIf { content.wasRead && !load.isRefreshing }
        SigningDetailState(
            load.copy(hasContent = item != null, error = load.error ?: gone),
            item,
            account,
            content.prompt,
            isDownloading,
            content.isDeleted,
            dependencies.clock.now(),
        )
    }.stateIn(viewModelScope, whileShown, SigningDetailState())

    protected abstract suspend fun refreshList(): Outcome<Unit>

    override suspend fun read(): Outcome<*> {
        val outcome = if (item.first() == null || content.value.wasRead) refreshList() else Outcome.Success(Unit)
        content.update { it.copy(wasRead = true) }
        return outcome
    }

    final override suspend fun hasRows(): Boolean = item.first() != null

    protected fun ask(prompt: SigningPrompt, button: AnalyticsButton) {
        if (isWriting.value) return
        tap(button)
        content.update { it.copy(prompt = prompt) }
    }

    fun askToDelete(button: AnalyticsButton = AnalyticsButton.DELETE) = ask(SigningPrompt.Delete, button)

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        content.update { it.copy(prompt = null) }
    }

    /** The prompt that was answered with a yes. */
    protected fun takePrompt(): SigningPrompt? = content.value.prompt.also { content.update { it.copy(prompt = null) } }

    protected fun <R> change(
        action: AnalyticsAction,
        details: Map<String, AnalyticsValue> = emptyMap(),
        change: suspend (AccountModel) -> Outcome<R>,
        onSuccess: suspend (R) -> Unit,
    ) = write(
        action,
        details,
        onFailure = { show(it.toSigningProblem()) },
        change = { dependencies.access.withAccount(accountId, change) },
        onSuccess = onSuccess,
    )

    protected fun delete(action: AnalyticsAction, delete: suspend (AccountModel) -> Outcome<Unit>) =
        change(action, change = delete) { content.update { it.copy(isDeleted = true) } }

    /** @param read the content in Base64. @param missing what to say when Apple gives none. */
    internal fun export(
        action: AnalyticsAction,
        type: ExportType,
        name: String,
        saves: Boolean,
        missing: StringResource,
        read: suspend () -> Outcome<String?>,
    ) {
        tap(AnalyticsButton.DOWNLOAD)
        val _ = viewModelScope.launch {
            val outcome = signingExports.export(type, name, saves, read) ?: return@launch
            track(action, outcome)
            outcome.errorOrNull()?.let { show(it.toSigningProblem(missing)) }
        }
    }

    internal fun onSaved(isSaved: Boolean) = tell(if (isSaved) Res.string.android_file_saved else Res.string.android_save_failed)

    private data class Content(
        val prompt: SigningPrompt? = null,
        val isDeleted: Boolean = false,
        val wasRead: Boolean = false,
    )
}

private const val NO_CONTENT = "content"

internal suspend fun Outcome<String?>.prepare(files: SignedFiles, name: String): Outcome<File> = when (this) {
    is Outcome.Failure -> this
    is Outcome.Success -> value?.ifBlank { null }?.let { files.create(name, it) } ?: Outcome.Failure(AppError.Validation(NO_CONTENT))
}

/** Apple's words get the title of iOS. What never reached Apple is not a refusal. */
internal fun AppError.toSigningProblem(missing: StringResource? = null): Problem {
    if (missing != null && this is AppError.Validation && field == NO_CONTENT) return Problem(UiText.of(missing), category = errorCategory)
    val isRefusal = this is AppError.Server || this is AppError.Forbidden || this is AppError.NotFound
    val problem = Problem(AppStoreErrors.text(this), category = errorCategory, asksAdmin = toProblem().asksAdmin)
    return if (isRefusal) problem.copy(title = UiText.of(Res.string.apple_rejected_this_change)) else problem
}

class CertificateViewModel(accountId: String, private val id: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningDetailViewModel<CertificateModel>(
        accountId,
        dependencies,
        tracker,
        AnalyticsScreen.CERTIFICATE_DETAIL,
        dependencies.provisioning.observeCertificates(accountId).map { all -> all?.firstOrNull { it.id == id } },
    ) {
    init {
        load()
    }

    override suspend fun refreshList() = dependencies.provisioning.refreshCertificates(accountId)

    fun download(saves: Boolean) {
        val certificate = state.value.item ?: return
        export(
            AnalyticsAction.DOWNLOAD_CERTIFICATE,
            ExportType.CERTIFICATE,
            certificate.fileName,
            saves,
            Res.string.certificate_content_unavailable,
        ) { dependencies.provisioning.certificateFile(accountId, id) }
    }

    fun confirm() {
        if (takePrompt() == null) return
        tap(AnalyticsButton.CONFIRM_REVOKE)
        delete(AnalyticsAction.REVOKE_CERTIFICATE) { dependencies.provisioning.revokeCertificate(it, id) }
    }
}

internal val CertificateModel.fileName: String get() = SignedFiles.name(displayName, "certificate", "cer")

/** A Mac takes its profiles with another ending. */
internal val ProvisioningProfileModel.fileName: String
    get() = SignedFiles.name(name, "profile", if (profileType.startsWith("MAC_")) "provisionprofile" else "mobileprovision")

class ProfileViewModel(accountId: String, private val id: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningDetailViewModel<ProvisioningProfileModel>(
        accountId,
        dependencies,
        tracker,
        AnalyticsScreen.PROFILE_DETAIL,
        dependencies.provisioning.observeProfiles(accountId).map { all -> all?.firstOrNull { it.id == id } },
    ) {
    init {
        load()
    }

    override suspend fun refreshList() = dependencies.provisioning.refreshProfiles(accountId)

    fun download(saves: Boolean) {
        val profile = state.value.item ?: return
        export(
            AnalyticsAction.DOWNLOAD_PROFILE,
            ExportType.PROFILE,
            profile.fileName,
            saves,
            Res.string.profile_content_unavailable,
        ) { dependencies.provisioning.profileFile(accountId, id) }
    }

    fun confirm() {
        if (takePrompt() == null) return
        tap(AnalyticsButton.CONFIRM_DELETE)
        delete(AnalyticsAction.DELETE_PROFILE) { dependencies.provisioning.deleteProfile(it, id) }
    }
}

class DeviceViewModel(accountId: String, private val id: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningDetailViewModel<DeviceModel>(
        accountId,
        dependencies,
        tracker,
        AnalyticsScreen.DEVICE_DETAIL,
        dependencies.provisioning.observeDevices(accountId).map { all -> all?.firstOrNull { it.id == id } },
    ) {
    init {
        load()
    }

    override suspend fun refreshList() = dependencies.provisioning.refreshDevices(accountId)

    fun askToRename() = ask(SigningPrompt.Rename, AnalyticsButton.EDIT)

    fun rename(name: String) {
        takePrompt()
        tap(AnalyticsButton.SAVE)
        if (name.isBlank() || name.trim() == state.value.item?.name) return
        change(
            AnalyticsAction.RENAME_DEVICE,
            change = { dependencies.provisioning.renameDevice(it, id, name.trim()) },
        ) { tell(Res.string.android_name_saved) }
    }

    /** Turning one off asks first: it leaves the profiles that are made from then on. */
    fun toggle(isEnabled: Boolean) {
        if (isEnabled) {
            tap(AnalyticsButton.TOGGLE_STATUS)
            setEnabled(true)
        } else {
            ask(SigningPrompt.DisableDevice, AnalyticsButton.TOGGLE_STATUS)
        }
    }

    fun confirm() {
        if (takePrompt() != null) setEnabled(false)
    }

    private fun setEnabled(isEnabled: Boolean) = change(
        AnalyticsAction.TOGGLE_DEVICE_STATUS,
        mapOf(AnalyticsParameterKey.ENABLED to isEnabled.analytics),
        change = { dependencies.provisioning.setDeviceEnabled(it, id, isEnabled) },
    ) { tell(if (isEnabled) Res.string.android_device_enabled else Res.string.android_device_disabled) }
}

@Immutable
data class CapabilityRow(val type: String, val name: String, val enabled: BundleCapabilityModel?)

@Immutable
data class CapabilitiesState(
    val rows: List<CapabilityRow> = emptyList(),
    val isLoading: Boolean = true,
    val error: UiText? = null,
    /** The one that is changing. */
    val busyType: String? = null,
)

class IdentifierViewModel(accountId: String, private val id: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningDetailViewModel<BundleIdentifierModel>(
        accountId,
        dependencies,
        tracker,
        AnalyticsScreen.IDENTIFIER_DETAIL,
        dependencies.provisioning.observeIdentifiers(accountId).map { all -> all?.firstOrNull { it.id == id } },
    ) {
    private val capabilityLoad = MutableStateFlow(CapabilitiesState())

    val capabilities: StateFlow<CapabilitiesState> =
        combine(capabilityLoad, dependencies.provisioning.observeCapabilities(id)) { load, enabled ->
            load.copy(rows = enabled?.let(::rows).orEmpty(), isLoading = enabled == null && load.error == null)
        }.stateIn(viewModelScope, whileShown, CapabilitiesState())

    init {
        load()
    }

    override suspend fun refreshList() = dependencies.provisioning.refreshIdentifiers(accountId)

    override suspend fun read(): Outcome<*> {
        val _ = viewModelScope.launch { readCapabilities() }
        return super.read()
    }

    fun loadCapabilities() {
        val _ = viewModelScope.launch { readCapabilities() }
    }

    private suspend fun readCapabilities() {
        capabilityLoad.update { it.copy(error = null) }
        val outcome = dependencies.provisioning.refreshCapabilities(accountId, id)
        capabilityLoad.update { it.copy(error = outcome.errorOrNull()?.let(AppStoreErrors::text)) }
    }

    /** What the app can turn on, and what is on already. */
    private fun rows(enabled: List<BundleCapabilityModel>): List<CapabilityRow> {
        val byType = enabled.associateBy { it.capabilityType }
        return (Capabilities.addable + byType.keys)
            .distinct()
            .map { CapabilityRow(it, Capabilities.name(it), byType[it]) }
            .sortedByName { it.name }
    }

    fun toggle(row: CapabilityRow) {
        if (isWriting.value) return
        if (row.enabled != null) {
            ask(SigningPrompt.DisableCapability(row.enabled), AnalyticsButton.REMOVE_CAPABILITY)
        } else {
            tap(AnalyticsButton.ADD_CAPABILITY)
            changeCapability(AnalyticsAction.ENABLE_CAPABILITY, row.type) { dependencies.provisioning.enableCapability(it, id, row.type) }
        }
    }

    private fun changeCapability(action: AnalyticsAction, type: String, change: suspend (AccountModel) -> Outcome<Unit>) {
        capabilityLoad.update { it.copy(busyType = type) }
        write(
            action,
            mapOf(AnalyticsParameterKey.KIND to type.analytics),
            onFailure = { error ->
                capabilityLoad.update { it.copy(busyType = null) }
                show(error.toSigningProblem())
            },
            change = { dependencies.access.withAccount(accountId, change) },
        ) { capabilityLoad.update { it.copy(busyType = null) } }
    }

    fun askToRename() = ask(SigningPrompt.Rename, AnalyticsButton.EDIT)

    fun rename(name: String) {
        takePrompt()
        tap(AnalyticsButton.SAVE)
        if (name.isBlank() || name.trim() == state.value.item?.name) return
        change(
            AnalyticsAction.RENAME_BUNDLE_ID,
            change = { dependencies.provisioning.renameIdentifier(it, id, name.trim()) },
        ) { tell(Res.string.android_name_saved) }
    }

    fun confirm() {
        when (val prompt = takePrompt()) {
            SigningPrompt.Delete -> {
                tap(AnalyticsButton.CONFIRM_DELETE)
                delete(AnalyticsAction.DELETE_BUNDLE_ID) { dependencies.provisioning.deleteIdentifier(it, id) }
            }

            is SigningPrompt.DisableCapability -> {
                changeCapability(
                    AnalyticsAction.DISABLE_CAPABILITY,
                    prompt.capability.capabilityType,
                ) { dependencies.provisioning.disableCapability(it, id, prompt.capability.id) }
            }

            else -> {}
        }
    }
}
