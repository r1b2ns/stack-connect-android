# StackConnect for Android

Manage App Store Connect, Google Play, Firebase, GitHub, GitLab and Azure DevOps from one app. This is the Android
version of [StackConnect](https://github.com/r1b2ns/stack-connect), built with Kotlin Multiplatform and Compose
Multiplatform, so Windows and Linux can follow from the same code.

**Status:** not released yet. The features of the iOS app are built for Android: store apps and releases, reviews, analytics,
Remote Config, code hosts and their pipelines, projects, the authenticator, push notifications, widgets and backup. They are
tested with invented data; tests with real accounts and devices have just begun. The desktop app only shows that the shared
code runs there: Windows and Linux are not developed yet.

## Build

You need:

- JDK 21
- the Android SDK with `platforms;android-37.1` and `build-tools;36.0.0`. The build downloads no SDK packages
- the Rust core, see below

```bash
cp local.properties.example local.properties   # then set sdk.dir
./gradlew :androidApp:assembleDebug
./gradlew :desktopApp:run                      # the same shell in a window
```

Everything in `local.properties` but `sdk.dir` is optional, and so is `androidApp/google-services.json`. Without them
the features that need them are unavailable: push, "Sign in with Google", analytics and remote flags.

### Rust core

The services are reached through [stack-connect-core](https://github.com/r1b2ns/stack-connect-core), which is not
published to a public Maven repository yet. Clone it next to this repository and build its Kotlin bindings:

```bash
git clone https://github.com/r1b2ns/stack-connect-core ../stack-connect-core
cd ../stack-connect-core && just publish-kotlin
```

Its README lists what that needs (Rust, `cargo-ndk`, the NDK). Another location is given with
`-Pstackconnect.coreMaven=<path>/build/maven`. Without the core the build stops with a message that says so. On CI
the workflow builds it from source first.

### Sign in with Google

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

## Try it without accounts

Debug builds can run on invented data, kept apart from yours:

```bash
adb shell am start -S -n one.zerosixteen.stackconnect.debug/one.zerosixteen.stackconnect.android.MainActivity \
  --es StackFakeData YES
```

| Extra | Effect |
|---|---|
| `--es StackFakeDataReset YES` | forgets what earlier demo sessions changed |
| `--es StackFakeDataEmpty YES` | no accounts |
| `--es StackFakeCodeHosts github,gitlab` | only these code hosts |
| `--es StackFakeExtraAccounts 20` | more accounts |
| `--es StackFakeAppleIdSession YES` | the personal account uses an Apple ID session |
| `--es StackFakePlayDeveloperId <id>` | another Google Play developer id; an empty one (`'""'`) removes it |
| `--es StackFakePlayQuota YES` | the quota of the Google Play API is used up |
| `--es StackFakeFirebaseAnalyticsDenied YES` | the Firebase account may not read Google Analytics |
| `--es StackFakeProjectIcons YES` | a second project, with a symbol icon |
| `--es StackFakeShowOnboarding YES` | the onboarding, with or without accounts |
| `--es StackFakeSupportSheet tipJar` | this support sheet: `openSource`, `gitHubStar`, `appStoreRating`, `pushPlan` or `tipJar` |
| `--es StackFakeAccountExpiry expired` | the first account came from a file that ended, or ends `soon` |
| `--es StackFakeAppleIdExpired YES` | the Apple ID session ended |
| `--es StackFakeGoogleLogin YES` | the Google Play and Firebase accounts use one Google login instead of keys |
| `--es StackFakeGoogleExpired YES` | that login has to sign in again |
| `--es StackFakeGoogleSignIn partial` | the first page of "Sign in with Google" answers `partial` or `denied` (checkboxes left empty), `cancelled` or `offline` |
| `--es StackFakePushSubscription none` | the subscription to push: `yearly` (as without the extra), `monthly`, `canceled`, `grace`, `onHold`, `paused`, `lapsed` or `none`; `notConfigured`: a build without the push service |
| `--es StackFakeStore pending` | how Google Play behaves: `noTrial`, `pending` (paid after 12 seconds), `canceled`, `error`, `offline`, `notAllowed`, `notForSale` (no products set up), `serviceAway` (paid, and the push service is away for 12 seconds) or `owned` (with the subscription `none`: "Restore purchases" finds one) |
| `--es StackFakeTipCard YES` | the card on Now that asks for a tip |
| `--es StackFakeAppLock YES` | the app lock is on, `available`: off; its check always passes |
| `--ez featureFlag.<name> true` | forces a feature flag for this launch, with or without fake data |

`-S` matters: the options are read once per process.

In the demo a push message can "arrive". A run or a review sends its messages one after the other, `pause` seconds apart:

```bash
adb shell am broadcast -a one.zerosixteen.stackconnect.FAKE_PUSH --es message ci_run --es pause 4 one.zerosixteen.stackconnect.debug
```

The messages are `review_requested`, `pr_approved`, `pr_comment`, `ci_failed`, `release`, `star`, `approval`, `on_hold`,
`version_status`, `build_failed`, `revenue`, `play_revenue`, `sync`, and live: `ci_run`, `ci_run_waiting`, `ci_run_failed`,
`app_review`, `app_review_started`, `app_review_rejected`.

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

## Tests and checks

```bash
./gradlew desktopTest testAndroidHostTest :androidApp:testDebugUnitTest
./gradlew ktlintCheck detekt :androidApp:lintDebug       # ktlintFormat fixes the style
./gradlew :shared:core:secrets:connectedAndroidDeviceTest   # Android Keystore, needs a device
```

## Develop

Issues and pull requests are welcome. Run the checks above first, and use invented names and data only.

[docs/data-layer.md](docs/data-layer.md) explains how a feature reads, syncs, changes and exports data.

## License

See [LICENSE](LICENSE). The icons come from [Material Symbols](https://github.com/google/material-design-icons)
(Apache License 2.0), except the ones in `tools/icons/own`. Add an icon with its name in `tools/icons/icons.txt` and
`python3 tools/icons/sync.py`.
