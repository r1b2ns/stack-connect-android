package one.zerosixteen.stackconnect.android.inspector

/** Shaped like the real ones, made up, and each one easy to find again. */
internal object MadeUpSecrets {
    const val GITHUB_TOKEN = "ghp_madeUpTokenOfNobody0000000000000001"
    const val GITLAB_TOKEN = "glpat-madeUpToken00002"
    const val GOOGLE_TOKEN = "ya29.madeUpAccessTokenOfNobody0003"
    const val JWT = "eyJtYWRlVXAiOiJqd3QifQ.eyJtYWRlVXAiOiJ0b2tlbiJ9.c2lnbmF0dXJlMDAwNA"
    const val PRIVATE_KEY = "-----BEGIN PRIVATE KEY-----\\nTUFERVVQS0VZMDAwNQ==\\n-----END PRIVATE KEY-----"
    const val KEY_CONTENT = "TUFERVVQS0VZMDAwNQ=="
    const val COOKIE = "madeUpSessionCookie0006"
    const val REFRESH_TOKEN = "1//madeUpRefreshTokenOfNobody0007"
    const val PASSWORD = "made-up-password-0008"
    const val WEBHOOK_SECRET = "madeUpWebhookSecret0009"
    const val ASSERTION = "madeUpDeviceProof0010"
    const val API_KEY = "madeUpGoogleApiKey0011"
    const val QUERY_TOKEN = "madeUpQueryToken0012"
    const val RELAY_HOST = "relay.example.com"
    const val RELAY_URL = "https://$RELAY_HOST"

    val all = listOf(
        GITHUB_TOKEN,
        GITLAB_TOKEN,
        GOOGLE_TOKEN,
        JWT,
        KEY_CONTENT,
        COOKIE,
        REFRESH_TOKEN,
        PASSWORD,
        WEBHOOK_SECRET,
        ASSERTION,
        API_KEY,
        QUERY_TOKEN,
        RELAY_HOST,
    )

    val headers = listOf(
        "Authorization" to "Bearer $GITHUB_TOKEN",
        "PRIVATE-TOKEN" to GITLAB_TOKEN,
        "Cookie" to "session=$COOKIE",
        "X-Goog-Api-Key" to API_KEY,
        "X-Attest-Assertion" to ASSERTION,
    )

    val json =
        """
        {
          "note": "stays readable",
          "access_token": "$GOOGLE_TOKEN",
          "refresh_token": "$REFRESH_TOKEN",
          "password": "$PASSWORD",
          "nested": [{"private_key": "$PRIVATE_KEY", "text": "signed with $JWT"}],
          "config": {"url": "$RELAY_URL/v1/hooks/made-up", "secret": "$WEBHOOK_SECRET"}
        }
        """.trimIndent()

    const val FORM = "grant_type=stays-readable&assertion=$JWT&password=$PASSWORD"

    /** What of these is in [text]. */
    fun foundIn(text: String): List<String> = all.filter { it.lowercase() in text.lowercase() }
}
