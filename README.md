<h1 align="center">StackConnect for Android</h1>

<p align="center">
  An open-source <b>Android app for App Store Connect and Google Play Console</b>, with <b>Firebase</b> and your code on <b>GitHub</b>, <b>GitLab</b> and <b>Azure DevOps</b>.<br />
  Ship releases, reply to reviews, review pull requests, follow CI/CD pipelines and get your 2FA codes, all in one app.
</p>

<p align="center">
  <a href="https://github.com/r1b2ns/stack-connect-android/actions/workflows/ci.yml"><img src="https://github.com/r1b2ns/stack-connect-android/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <a href="https://github.com/r1b2ns/stack-connect-android/releases/latest"><img src="https://img.shields.io/github/v/release/r1b2ns/stack-connect-android" alt="Latest release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84" alt="Android 8.0 or later" />
  <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF" alt="Kotlin Multiplatform" />
  <img src="https://img.shields.io/badge/Compose-Material%203-4285F4" alt="Compose and Material 3" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-green" alt="MIT license" /></a>
</p>

<p align="center">
  <b><a href="https://github.com/r1b2ns/stack-connect-android/releases/latest">Download the APK</a></b> · Coming soon to Google Play<br />
  <a href="https://stackconnect.016.one/">Website</a> · <a href="https://stackconnect.016.one/pt/">Site em português</a> · <a href="https://github.com/r1b2ns/stack-connect">iPhone and iPad app</a>
</p>

<p align="center">
  <img src=".github/assets/social-preview.png" alt="StackConnect: open-source Android app for App Store Connect, Google Play and Firebase, with a built-in authenticator and live CI/CD pipelines" />
</p>

## Screenshots

| | | | |
|---|---|---|---|
| <img src=".github/assets/screens/en/1.jpg" alt="Apps in review on App Store Connect and Google Play, on Android" /> | <img src=".github/assets/screens/en/2.jpg" alt="App Store Connect app list on Android, with the status of every version" /> | <img src=".github/assets/screens/en/3.jpg" alt="Two-factor codes in the StackConnect authenticator" /> | <img src=".github/assets/screens/en/4.jpg" alt="Live CI/CD pipelines from GitHub Actions and Azure Pipelines" /> |
| <img src=".github/assets/screens/en/5.jpg" alt="An App Store version in review, with the button to cancel it" /> | <img src=".github/assets/screens/en/6.jpg" alt="A phased release of the App Store on Android" /> | <img src=".github/assets/screens/en/7.jpg" alt="An approved App Store version, ready to release" /> | <img src=".github/assets/screens/en/8.jpg" alt="Replying to an App Store review from an Android phone" /> |

<p align="center">
  <img src=".github/assets/demo.gif" width="300" alt="StackConnect on Android: from the Now tab to an App Store phased release, and the Authenticator tab with two-factor codes" />
</p>

Every picture shows invented data, from the [demo mode](docs/demo-mode.md) you can run yourself.

## Why StackConnect

There is no official App Store Connect app for Android, and the release work of one product is spread over many websites. StackConnect brings it to one Android app: both stores, Firebase, your repositories, pull requests and CI/CD pipelines, and the two-factor codes you need to sign in.

Because it holds keys that can ship your builds, it is made to be verifiable:

- **Direct connections.** The app talks to the official APIs of Apple, Google, GitHub, GitLab and Azure DevOps. Your credentials never go through a StackConnect server. The only service of ours is the optional one that delivers push alerts, and it gets no credentials.
- **Encrypted on the device.** Keys, tokens and two-factor secrets are encrypted with a key from the Android Keystore. An account shared with a teammate is a file encrypted with a password.
- **Network Audit.** *Settings › Audit* lists the requests the app makes, with secrets masked.
- **Open source, MIT-licensed.** Read the code, build it yourself, or send a fix.

## Features

**App Store Connect on Android**
- Versions on iOS, macOS, tvOS and visionOS: metadata, localizations, screenshots, builds and phased release
- Submit for App Review with a checklist; cancel, release or reject a version
- Customer reviews, with replies and reusable templates
- TestFlight: groups, testers, builds and beta review information
- Certificates, provisioning profiles, identifiers, devices, users and roles
- Analytics, reports and revenue
- Offer codes of subscriptions: free offers, custom codes and one-time codes

**Google Play Console**
- Apps, release tracks and staged rollouts, read-only for now: changing a release is still behind a flag
- Reviews and replies
- Users and permissions, and store listings

**Firebase**
- Projects and apps
- Remote Config: parameters, conditions and version history
- Cloud Messaging campaigns, with their reports
- Google Analytics: realtime and active users, and stability

**GitHub, GitLab and Azure DevOps**
- Repositories, branches, tags, commits, files, issues and releases
- Pull requests: diffs, comments, approve, request changes and merge
- GitHub Actions, GitLab CI/CD and Azure Pipelines: follow a run live, restart or cancel it, start a workflow, approve a deployment

**Authenticator (2FA)**
- Two-factor codes for any account, next to the accounts that use them
- Add a code with its QR code or setup key, or import from Google Authenticator and Bitwarden

**Android**
- Material 3 with dynamic color, light and dark, on phones, tablets and foldables
- Six home screen widgets, launcher shortcuts and an app lock
- Push alerts and live notifications for CI runs and App Review, as Live Updates on Android 16
- Offline first, with an encrypted backup of all your accounts
- 16 languages

## Status

Version 0.0.2 is on [GitHub Releases](https://github.com/r1b2ns/stack-connect-android/releases); [CHANGELOG.md](CHANGELOG.md) says what is in it. The features above are covered by automated tests with invented data, and their use with real accounts and devices is recent: please [report what does not work](https://github.com/r1b2ns/stack-connect-android/issues/new/choose). Push alerts, live sales and tips wait for Google Play. The code is Kotlin Multiplatform, so Windows and Linux can follow; the desktop app only shows that the shared code runs there.

## Build from source

You need JDK 21, the Android SDK with `platforms;android-37.1` and `build-tools;36.0.0` (the build downloads no SDK packages), and the Rust core.

### 1. Rust core

The services are reached through [stack-connect-core](https://github.com/r1b2ns/stack-connect-core), which is not
published to a public Maven repository yet. Clone it next to this repository and build its Kotlin bindings:

```bash
git clone https://github.com/r1b2ns/stack-connect-core ../stack-connect-core
cd ../stack-connect-core && just publish-kotlin
```

Its README lists what that needs (Rust, `cargo-ndk`, the NDK). Another location is given with
`-Pstackconnect.coreMaven=<path>/build/maven`. Without the core the build stops with a message that says so. On CI
the workflow builds it from source first.

### 2. App

```bash
git clone https://github.com/r1b2ns/stack-connect-android.git
cd stack-connect-android
cp local.properties.example local.properties   # then set sdk.dir
./gradlew :androidApp:installDebug
```

Everything in `local.properties` but `sdk.dir` is optional, and so is `androidApp/google-services.json`. Without them
the features that need them are unavailable: push, "Sign in with Google", analytics and remote flags. How to turn them on is in
[docs/development.md](docs/development.md).

### Try it without an account

Debug builds can run on invented data, kept apart from yours:

```bash
adb shell am start -S -n one.zerosixteen.stackconnect.debug/one.zerosixteen.stackconnect.android.MainActivity \
  --es StackFakeData YES
```

[docs/demo-mode.md](docs/demo-mode.md) lists every option: empty accounts, expired sessions, purchases, push messages and more.

## Architecture

- **Kotlin Multiplatform and Compose Multiplatform**, Material 3. Android is the first target; the shared modules also compile for the desktop.
- **Modules by feature** in `shared/feature`, on top of `shared/core` (data, sync, secrets, design system). Koin wires them.
- **Offline first:** Room keeps what was read, and secrets are encrypted with the Android Keystore. [docs/data-layer.md](docs/data-layer.md) explains how a feature reads, syncs and changes data.
- **Rust core:** [stack-connect-core](https://github.com/r1b2ns/stack-connect-core) speaks to the services, shared with the iOS app and called through UniFFI.

## Develop

Issues and pull requests are welcome, from a better translation to a new screen. [CONTRIBUTING.md](CONTRIBUTING.md) explains the setup, the checks and what a pull request needs. The issues labeled [good first issue](https://github.com/r1b2ns/stack-connect-android/labels/good%20first%20issue) are a good start.

```bash
./gradlew desktopTest testAndroidHostTest :androidApp:testDebugUnitTest
./gradlew ktlintCheck detekt :androidApp:lintDebug
```

Please follow the [Code of Conduct](CODE_OF_CONDUCT.md), and report security issues privately as described in [SECURITY.md](SECURITY.md).

## Related projects

- [stack-connect](https://github.com/r1b2ns/stack-connect): the iPhone and iPad app, in SwiftUI
- [stack-connect-core](https://github.com/r1b2ns/stack-connect-core): the Rust core both apps share

## License

StackConnect is released under the MIT License. See [LICENSE](LICENSE). The icons come from
[Material Symbols](https://github.com/google/material-design-icons) (Apache License 2.0), except the ones in `tools/icons/own`.

StackConnect is an independent project and is not affiliated with, endorsed by or sponsored by Apple Inc., Google LLC, GitHub, Inc., GitLab Inc. or Microsoft Corporation. App Store Connect and TestFlight are trademarks of Apple Inc. Android, Google Play and Firebase are trademarks of Google LLC. GitHub is a trademark of GitHub, Inc., GitLab is a trademark of GitLab Inc., and Azure DevOps is a trademark of Microsoft Corporation.
