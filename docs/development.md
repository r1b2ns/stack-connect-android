# Development

What a build can contain beyond the basics of the [README](../README.md).

## Sign in with Google

Without it, Google Play and Firebase connect with a service account key. To offer the sign-in in your own build:

1. In a Google Cloud project, turn on the APIs the app calls with the login: Firebase Management, Firebase Remote Config, Firebase
   Cloud Messaging (and its Data API), Google Analytics Data, Google Play Android Developer, and Google Play Developer
   Reporting.
2. Under "Google Auth Platform", fill in the branding, the audience and the data access. The scopes are in `GoogleScopes.kt`.
   While the app is in testing, only the test users you list can sign in.
3. Create an OAuth client of type Android **for each pair of application id and signing certificate**: debug builds are
   `one.zerosixteen.stackconnect.debug` with your debug key; a release needs one for the upload key and one for the key of Play App
   Signing. `./gradlew :androidApp:signingReport` prints the SHA-1.
4. Put one of the client ids in `stackconnect.googleOAuthClientId` of `local.properties`. It only turns the option on.

Then it is behind the flags `googleSignIn` (Firebase) and `googlePlaySignIn`. Remote Config and Analytics need more access, which is
asked for behind `googleSensitiveScopes`: leave it off until Google has verified those scopes.

## Look inside a debug build

Debug builds contain [StackAudit](https://github.com/r1b2ns/stack-audit): the requests, the analytics events, the feature
flags and the preferences of the running app. Shake the device, or open Settings > Developer tools > "Open StackAudit". On an
emulator: `adb emu sensor set acceleration 40:40:10`, then `adb emu sensor set acceleration 0:9.8:0`.

- It does not run with invented data (`StackFakeData`), in tests, or in release builds, which contain no part of it.
- A flag changed there applies at once and is kept until "App" is chosen again. It wins over `--ez featureFlag.<name>`.
- Secrets are masked before they are stored. The secret store, the Authenticator and the push service are not in it.
- While the app is locked it does not open, and it closes when the app locks.

The code is in `androidApp/src/debug/.../inspector`, the only place that names the library. The shared modules know
`DebugInspector`, `HttpClientExtension` and `CoreExchangeObserver`.

## Make a release

1. Set `versionName` in `androidApp/build.gradle.kts`, raise `versionCode`, and describe the version in `CHANGELOG.md`.
2. Copy `signing.properties.example` to `signing.properties` and fill in your key. Without it the APK is not signed.
3. `./gradlew :androidApp:assembleRelease` writes `androidApp/build/outputs/apk/release/androidApp-release.apk`;
   `:androidApp:bundleRelease` makes the bundle for Google Play.
4. Install the APK on a device and try it before you publish it, with the tag `v<versionName>`.

"Sign in with Google" needs an OAuth client for the certificate of that key, as described above.
