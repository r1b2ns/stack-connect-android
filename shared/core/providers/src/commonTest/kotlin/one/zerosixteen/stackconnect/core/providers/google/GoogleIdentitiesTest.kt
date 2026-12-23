package one.zerosixteen.stackconnect.core.providers.google

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.network.HttpClientFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GoogleIdentitiesTest {
    private suspend fun ask(body: String, status: HttpStatusCode = HttpStatusCode.OK): Pair<Outcome<GoogleIdentity>, MockEngine> {
        val engine = MockEngine { respond(body, status) }
        return HttpGoogleIdentities(HttpClientFactory({ null }, engine).create()).of("token-1") to engine
    }

    @Test
    fun theTokenTellsWhoSignedIn() = runTest {
        val (answer, engine) = ask("""{"sub":"1234567890","email":"ana@northwind.example","email_verified":true}""")
        assertEquals(Outcome.Success(GoogleIdentity("1234567890", "ana@northwind.example")), answer)
        val request = engine.requestHistory.single()
        assertEquals("Bearer token-1", request.headers[HttpHeaders.Authorization])
        assertFalse("token-1" in request.url.toString())
    }

    @Test
    fun anAnswerWithoutAPersonIsNotOne() = runTest {
        assertIs<AppError.InvalidResponse>(ask("{}").first.errorOrNull())
        assertIs<AppError.InvalidResponse>(ask("<html>").first.errorOrNull())
        assertIs<AppError.Unauthorized>(ask("{}", HttpStatusCode.Unauthorized).first.errorOrNull())
        assertIs<AppError.Server>(ask("{}", HttpStatusCode.ServiceUnavailable).first.errorOrNull())
    }

    @Test
    fun onlyAClientOfGoogleCounts() {
        assertTrue(GoogleOAuthClient.isValid("000000000000-example.apps.googleusercontent.com"))
        listOf(null, "", " ", ".apps.googleusercontent.com", "example").forEach { assertFalse(GoogleOAuthClient.isValid(it)) }
    }
}
