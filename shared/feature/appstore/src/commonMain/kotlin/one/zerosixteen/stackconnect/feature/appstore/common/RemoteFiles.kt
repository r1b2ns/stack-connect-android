package one.zerosixteen.stackconnect.feature.appstore.common

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.network.AuditTag
import one.zerosixteen.stackconnect.core.network.auditTag
import one.zerosixteen.stackconnect.core.network.httpOutcomeOf
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.download_the_screenshots_to_share_them
import one.zerosixteen.stackconnect.core.resources.screenshots_0673

/** Files the stores serve without a sign-in, such as screenshots. */
fun interface RemoteFiles {
    suspend fun read(url: String): Outcome<ByteArray>
}

class HttpRemoteFiles(private val client: HttpClient) : RemoteFiles {
    override suspend fun read(url: String): Outcome<ByteArray> = httpOutcomeOf {
        val response = client.get(url) {
            auditTag(AuditTag(UiText.of(Res.string.screenshots_0673), UiText.of(Res.string.download_the_screenshots_to_share_them)))
        }
        if (!response.status.isSuccess()) throw AppError.Network()
        response.bodyAsBytes()
    }
}
