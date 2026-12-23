package one.zerosixteen.stackconnect.core.fakedata

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.AppleWebSessionReference
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.google.GoogleScopes
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.secrets.writeObject
import kotlin.io.encoding.Base64
import kotlin.time.Instant

/** Credentials that look right and open nothing. The fake providers never send them. */
internal suspend fun writeFakeCredentials(secrets: SecretStore, accounts: List<AccountModel>) = accounts.forEach { account ->
    val key = SecretKeys.credentials(account.id)
    val slug = slug(account.id)
    if (account.authMethod == AccountAuthMethod.GOOGLE_SIGN_IN) return@forEach secrets.writeFakeGoogleLogin(account)
    when (account.providerType) {
        ProviderType.APPLE -> {
            secrets.writeObject(key, appleCredentials(account, slug))
        }

        ProviderType.GOOGLE_PLAY -> {
            val isDemo = account.id == FakeAccountIds.GOOGLE_PLAY
            val project = if (isDemo) PlayCatalog.PROJECT_ID else slug
            val email = if (isDemo) PlayCatalog.CLIENT_EMAIL else "play@$slug.iam.example"
            secrets.writeObject(key, GooglePlayCredentials(serviceAccountJson(project, email)))
        }

        ProviderType.FIREBASE -> {
            val isDemo = account.id == FakeAccountIds.FIREBASE
            val project = if (isDemo) FirebaseCatalog.trailhead.projectId else slug
            val email = if (isDemo) FirebaseCatalog.CLIENT_EMAIL else "firebase-adminsdk@$slug.iam.example"
            secrets.writeObject(key, FirebaseCredentials(serviceAccountJson(project, email)))
        }

        ProviderType.GITHUB -> {
            secrets.writeObject(key, CodeHostCredentials(CodeHostKind.GITHUB, PLACEHOLDER_TOKEN))
        }

        ProviderType.GITLAB -> {
            secrets.writeObject(key, CodeHostCredentials(CodeHostKind.GITLAB, PLACEHOLDER_TOKEN, instanceUrl = GITLAB_WEB))
        }

        ProviderType.AZURE_DEV_OPS -> {
            secrets.writeObject(key, CodeHostCredentials(CodeHostKind.AZURE_DEV_OPS, PLACEHOLDER_TOKEN, organization = AZURE_ORGANIZATION))
        }

        ProviderType.UNKNOWN -> {
            // The demo has none.
        }
    }
}

/** With what the sign-in asks for: Remote Config and Analytics still have to ask. */
private suspend fun SecretStore.writeFakeGoogleLogin(account: AccountModel) {
    val key = SecretKeys.credentials(account.id)
    if (account.providerType == ProviderType.FIREBASE) {
        writeObject(key, FirebaseCredentials("", FAKE_GOOGLE_LOGIN_ID))
    } else {
        writeObject(key, GooglePlayCredentials("", FAKE_GOOGLE_LOGIN_ID))
    }
    val grant = GoogleLoginGrant(
        FAKE_GOOGLE_LOGIN_ID,
        FAKE_GOOGLE_EMAIL,
        grantedScopes = GoogleScopes.signIn.sorted(),
        updatedAt = Instant.fromEpochSeconds(0),
    )
    writeObject(SecretKeys.googleLogin(FAKE_GOOGLE_LOGIN_ID), grant)
}

private fun appleCredentials(account: AccountModel, slug: String): AppleCredentials {
    if (account.authMethod == AccountAuthMethod.APPLE_ID_SIGN_IN) {
        val session = AppleWebSessionReference(FAKE_APPLE_ID, teamId = 1, teamName = account.name)
        return AppleCredentials(issuerId = "", privateKeyId = "", privateKey = "", webSession = session)
    }
    val (issuer, keyId) = when (account.id) {
        FakeAccountIds.APP_STORE -> NORTHWIND_ISSUER_ID to "NWL4B5K3Y7"
        FakeAccountIds.PERSONAL_APP_STORE -> PERSONAL_ISSUER_ID to "JAV8R2T6Q4"
        else -> "$slug-issuer" to stableHash(account.id).toString(36).uppercase().take(10)
    }
    return AppleCredentials(issuer, keyId, placeholderPem())
}

private fun serviceAccountJson(projectId: String, email: String) = buildJsonObject {
    put("type", "service_account")
    put("project_id", projectId)
    put("private_key_id", "fake0${stableHash(email) % 1_000_000_000}")
    put("private_key", placeholderPem())
    put("client_email", email)
    put("client_id", (stableHash(projectId) % 1_000_000_000_000).toString())
    put("auth_uri", "https://oauth.fakedata.example/auth")
    put("token_uri", "https://oauth.fakedata.example/token")
}.toString()

private fun placeholderPem(): String {
    val label = "PRIVATE KEY"
    val body = Base64.encode("FAKE DATA MODE - NOT A REAL KEY".encodeToByteArray())
    return "-----BEGIN $label-----\n$body\n-----END $label-----"
}
