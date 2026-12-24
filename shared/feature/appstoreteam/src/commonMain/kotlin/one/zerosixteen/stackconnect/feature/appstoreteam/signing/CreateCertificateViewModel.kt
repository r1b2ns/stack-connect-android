package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.catalog.CertificateKind
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.files.ChosenFile
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.providers.appstore.CertificateRequest
import one.zerosixteen.stackconnect.core.providers.appstore.NewCertificate
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_csr_invalid
import one.zerosixteen.stackconnect.core.resources.android_csr_missing
import one.zerosixteen.stackconnect.core.resources.android_file_saved
import one.zerosixteen.stackconnect.core.resources.android_save_failed
import one.zerosixteen.stackconnect.core.resources.certificate_content_unavailable
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Export
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportType
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkFilled

/** A signing request the user chose. */
@Immutable
data class ChosenRequest(val fileName: String, val request: CertificateRequest)

@Immutable
data class CreateCertificateState(
    /** `null` on the first step. */
    val kind: CertificateKind? = null,
    val request: ChosenRequest? = null,
    val error: UiText? = null,
    /** Set on the last step. */
    val created: CertificateModel? = null,
    val isDownloading: Boolean = false,
)

/** A certificate for a request made elsewhere: the private key stays there. */
class CreateCertificateViewModel(
    private val accountId: String,
    private val dependencies: SigningDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.CREATE_CERTIFICATE) {
    /** The Pass Type ID or the Merchant ID, as Apple's API names it. */
    val relation = DraftField()
    private val current = MutableStateFlow(CreateCertificateState())
    private val signingExports = SigningExports(dependencies.files)
    internal val exports: Flow<Export> = signingExports.exports
    val state: StateFlow<CreateCertificateState> = combine(current, signingExports.isDownloading) { state, isDownloading ->
        state.copy(isDownloading = isDownloading)
    }.stateIn(viewModelScope, whileShown, CreateCertificateState())
    override val isFinished: Boolean get() = current.value.created != null

    /** What Apple answered with the new certificate, in Base64. */
    private var content: String? = null

    fun pick(kind: CertificateKind) {
        if (kind.raw == null) return
        tap(AnalyticsButton.SELECT)
        relation.discard()
        current.update { it.copy(kind = kind, error = null) }
    }

    fun back() {
        if (isWriting.value) return
        tap(AnalyticsButton.BACK)
        relation.discard()
        current.value = CreateCertificateState()
    }

    internal fun open(file: ChosenFile) {
        val _ = viewModelScope.launch {
            val name = file.name()
            val request = file.read(FILE_LIMIT)?.let { withContext(Dispatchers.Default) { CertificateRequest.parse(it) } }
            track(
                AnalyticsAction.IMPORT_CSR,
                if (request != null) Outcome.Success(Unit) else Outcome.Failure(AppError.Validation("csr")),
            )
            current.update { state ->
                if (request == null) {
                    state.copy(request = null, error = UiText.of(Res.string.android_csr_invalid))
                } else {
                    state.copy(request = ChosenRequest(name, request), error = null)
                }
            }
        }
    }

    fun create() {
        tap(AnalyticsButton.CREATE)
        val kind = current.value.kind ?: return
        val type = kind.raw ?: return
        val request = current.value.request
        if (request == null) {
            current.update { it.copy(error = UiText.of(Res.string.android_csr_missing)) }
            return
        }
        if (kind.needs != null && !relation.checkFilled()) return
        val relatedId = relation.text.trim()
        current.update { it.copy(error = null) }
        write(
            AnalyticsAction.CREATE_CERTIFICATE,
            mapOf(AnalyticsParameterKey.KIND to type.analytics),
            onFailure = { error ->
                val problem = error.toSigningProblem()
                if (problem.asksAdmin) show(problem) else current.update { it.copy(error = problem.text) }
            },
            change = {
                dependencies.access.withAccount(accountId) { account ->
                    dependencies.provisioning.createCertificate(
                        account,
                        NewCertificate(
                            request.request.content,
                            type,
                            passTypeId = relatedId.takeIf { kind.needs == CertificateKind.Requirement.PASS_TYPE_ID },
                            merchantId = relatedId.takeIf { kind.needs == CertificateKind.Requirement.MERCHANT_ID },
                        ),
                    )
                }
            },
        ) { made ->
            content = made.content
            current.update { it.copy(created = made.item) }
        }
    }

    fun download(saves: Boolean) {
        val certificate = current.value.created ?: return
        tap(AnalyticsButton.DOWNLOAD)
        val _ = viewModelScope.launch {
            val outcome = signingExports.export(ExportType.CERTIFICATE, certificate.fileName, saves) {
                content?.let { Outcome.Success(it) } ?: dependencies.provisioning.certificateFile(accountId, certificate.id)
            } ?: return@launch
            track(AnalyticsAction.DOWNLOAD_CERTIFICATE, outcome)
            outcome.errorOrNull()?.let { show(it.toSigningProblem(Res.string.certificate_content_unavailable)) }
        }
    }

    internal fun onSaved(isSaved: Boolean) = tell(if (isSaved) Res.string.android_file_saved else Res.string.android_save_failed)

    private companion object {
        /** A request is one or two thousand characters. */
        const val FILE_LIMIT = 100_000
    }
}
