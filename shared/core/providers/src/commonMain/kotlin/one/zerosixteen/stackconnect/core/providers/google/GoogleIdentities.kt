package one.zerosixteen.stackconnect.core.providers.google

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.network.AuditTag
import one.zerosixteen.stackconnect.core.network.auditTag
import one.zerosixteen.stackconnect.core.network.httpOutcomeOf
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.sign_in_with_google

/** Who a token belongs to. */
fun interface GoogleIdentities {
    suspend fun of(accessToken: String): Outcome<GoogleIdentity>
}

/** Asks Google's own userinfo page: an authorization of Play services does not say whose it is. */
internal class HttpGoogleIdentities(private val client: HttpClient) : GoogleIdentities {
    override suspend fun of(accessToken: String): Outcome<GoogleIdentity> = httpOutcomeOf {
        val response = client.get(USER_INFO) {
            bearerAuth(accessToken)
            auditTag(AuditTag(UiText.of(Res.string.sign_in_with_google)))
        }
        when {
            response.status == HttpStatusCode.Unauthorized -> throw AppError.Unauthorized()
            !response.status.isSuccess() -> throw AppError.Server(response.status.value)
        }
        val user = try {
            StackJson.decodeFromString<UserInfo>(response.bodyAsText())
        } catch (_: SerializationException) {
            // Without the cause: it quotes the answer, which names the person.
            throw AppError.InvalidResponse()
        }
        GoogleIdentity(user.sub.ifBlank { throw AppError.InvalidResponse() }, user.email?.trim()?.ifEmpty { null })
    }

    @Serializable
    private class UserInfo(val sub: String = "", val email: String? = null)

    private companion object {
        const val USER_INFO = "https://www.googleapis.com/oauth2/v3/userinfo"
    }
}
