package one.zerosixteen.stackconnect.core.providers.errors

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.resources.UiText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ErrorTextTest {
    private fun plain(title: String, detail: String? = null) = ErrorText(UiText.Plain(title), detail)

    @Test
    fun appStoreConnectShowsTheTitleAndEveryDifferentDetail() {
        val body = """{"errors":[{"title":"Not valid","detail":"Bad name"},{"title":"Not valid","detail":"Bad locale"},
            {"title":"Not valid","detail":"Bad name"}]}"""
        assertEquals(plain("Not valid", "Bad name\nBad locale"), AppError.Server(409, detail = body).text)
        assertEquals("Not valid. Bad name\nBad locale", ServerErrorBody.read(body).readable)
    }

    @Test
    fun aDetailAloneLeads() {
        assertEquals(plain("One", "Two"), AppError.Server(409, detail = """{"errors":[{"detail":"One"},{"detail":"Two"}]}""").text)
        assertEquals(plain("Same"), AppError.Server(409, detail = """[{"title":"Same","detail":"Same"}]""").text)
    }

    @Test
    fun googleAndOAuthHaveTheirOwnForms() {
        val google = """HTTP 400: {"error":{"code":400,"message":"Bad request.",
            "errors":[{"message":"Bad request."},{"message":"Name"}]}}"""
        assertEquals(plain("Bad request.", "Name"), AppError.Server(400, detail = google).text)
        assertEquals(plain("Invalid grant"), AppError.Server(400, detail = """{"error":"invalid_grant"}""").text)
        assertEquals(
            plain("Token revoked"),
            AppError.Server(400, detail = """{"error":"invalid_grant","error_description":"Token revoked"}""").text,
        )
    }

    @Test
    fun nobodyReadsJsonOrWebPages() {
        for (body in listOf("", "  ", "<!DOCTYPE html><p>", "<html>", "{\"a\": 1}", "{broken", "HTTP 500: {\"a\": ", "[]")) {
            assertEquals(ServerErrorBody.Unreadable, ServerErrorBody.read(body), body)
            assertIs<UiText.Resource>(AppError.Server(500, detail = body).text.title)
        }
        val long = "a".repeat(700)
        assertEquals(601, ServerErrorBody.read(long).readable?.length)
    }

    @Test
    fun aLeadExplainsWhatTheServiceSaid() {
        val denied = AppError.Unauthorized("No permission in this project").text
        assertIs<UiText.Resource>(denied.title)
        assertEquals("No permission in this project", denied.detail)
        assertTrue(AppError.Unauthorized("x", isUnusable = true).text.title != denied.title)
    }

    @Test
    fun internalMessagesStayInside() {
        assertEquals(null, AppError.Unknown(IllegalStateException("secret")).text.detail)
        assertEquals(null, AppError.InvalidResponse("missing field at line 1").text.detail)
        assertEquals(null, AppError.Network(IllegalStateException("dns host")).text.detail)
    }

    @Test
    fun everyReasonHasAText() {
        for (reason in Reason.entries) assertIs<UiText.Resource>(AppError.Refused(reason).text.title, reason.name)
    }
}
