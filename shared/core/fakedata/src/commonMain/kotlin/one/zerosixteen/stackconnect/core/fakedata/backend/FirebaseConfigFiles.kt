package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.FirebaseAppConfigFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import one.zerosixteen.stackconnect.core.fakedata.FakeFirebaseApp
import one.zerosixteen.stackconnect.core.fakedata.FakeFirebaseProject

private val pretty = Json { prettyPrint = true }

/** The file an app bundles to reach Firebase, with values that reach nothing. */
internal class FirebaseConfigFiles(private val project: FakeFirebaseProject, private val app: FakeFirebaseApp) {
    private val key = "AIzaFAKE-${project.projectId}-${app.appId.takeLast(6)}"
    private val bucket = "${project.projectId}.appspot.example"
    private val database = "https://${project.projectId}-default-rtdb.database.example"
    private val client = "${project.projectNumber}-${app.appId.takeLast(16)}"

    fun file() = when (app.platform) {
        FakeFirebaseApp.Platform.IOS -> FirebaseAppConfigFile("GoogleService-Info.plist", propertyList())
        FakeFirebaseApp.Platform.ANDROID -> FirebaseAppConfigFile("google-services.json", pretty.encodeToString(services()))
        FakeFirebaseApp.Platform.WEB -> FirebaseAppConfigFile("firebase-config.json", pretty.encodeToString(webConfig()))
    }

    private fun propertyList(): String {
        val texts = listOf(
            "CLIENT_ID" to "$client.apps.googleusercontent.example",
            "REVERSED_CLIENT_ID" to "example.googleusercontent.apps.$client",
            "API_KEY" to key,
            "GCM_SENDER_ID" to project.projectNumber,
            "PLIST_VERSION" to "1",
            "BUNDLE_ID" to app.identifier.orEmpty(),
            "PROJECT_ID" to project.projectId,
            "STORAGE_BUCKET" to bucket,
            "GOOGLE_APP_ID" to app.appId,
            "DATABASE_URL" to database,
        ).map { (name, value) -> "\t<key>$name</key>\n\t<string>$value</string>" }
        val switches = listOf("ADS" to false, "ANALYTICS" to true, "APPINVITE" to true, "GCM" to true, "SIGNIN" to true)
            .map { (name, value) -> "\t<key>IS_${name}_ENABLED</key>\n\t<$value/>" }
        val header = listOf(
            """<?xml version="1.0" encoding="UTF-8"?>""",
            """<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">""",
            """<plist version="1.0">""",
            "<dict>",
        )
        return (header + texts + switches + listOf("</dict>", "</plist>")).joinToString("\n")
    }

    private fun services(): JsonObject = buildJsonObject {
        putJsonObject("project_info") {
            put("project_number", project.projectNumber)
            put("firebase_url", database)
            put("project_id", project.projectId)
            put("storage_bucket", bucket)
        }
        putJsonArray("client") {
            addJsonObject {
                putJsonObject("client_info") {
                    put("mobilesdk_app_id", app.appId)
                    putJsonObject("android_client_info") { put("package_name", app.identifier.orEmpty()) }
                }
                putJsonArray("oauth_client") {
                    addJsonObject {
                        put("client_id", "$client.apps.googleusercontent.example")
                        put("client_type", 3)
                    }
                }
                putJsonArray("api_key") { add(buildJsonObject { put("current_key", key) }) }
                putJsonObject("services") { putJsonObject("appinvite_service") { putJsonArray("other_platform_oauth_client") {} } }
            }
        }
        put("configuration_version", "1")
    }

    private fun webConfig(): JsonObject = buildJsonObject {
        put("projectId", project.projectId)
        put("appId", app.appId)
        put("apiKey", key)
        put("authDomain", "${project.projectId}.auth.example")
        put("databaseURL", database)
        put("storageBucket", bucket)
        put("messagingSenderId", project.projectNumber)
        put("measurementId", "G-${project.analyticsPropertyId.takeLast(6)}")
    }
}
