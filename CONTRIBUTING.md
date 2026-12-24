# Contributing to StackConnect for Android

Thanks for helping. Bug reports, translations, documentation and code are all welcome.

By taking part you agree to follow the [Code of Conduct](CODE_OF_CONDUCT.md). Security issues should not be reported in public issues; see [SECURITY.md](SECURITY.md).

## Ways to help

- **Report a bug or ask for a feature** with one of the [issue forms](https://github.com/r1b2ns/stack-connect-android/issues/new/choose).
- **Pick up an issue.** The ones labeled [good first issue](https://github.com/r1b2ns/stack-connect-android/labels/good%20first%20issue) are small and well scoped. Leave a comment before you start, so work isn't duplicated.
- **Improve a translation.** The texts are converted from the iOS app: [tools/localization/README.md](tools/localization/README.md) says where each one lives.

## Getting the app running

Follow [Build from source](README.md#build-from-source). You need no account: the [demo mode](docs/demo-mode.md) runs on invented data, and it is the easiest way to work on most screens. [docs/development.md](docs/development.md) covers "Sign in with Google" and the inspector of the debug builds.

## Project layout

| Path | What lives there |
|---|---|
| `androidApp` | The Android app: entry point, manifest, build types |
| `desktopApp` | The same shell in a window, to keep the shared code portable |
| `shared/core` | Data, sync, secrets, providers, design system, flags, push |
| `shared/feature` | One module per area of the app |
| `build-logic` | The Gradle conventions every module uses |
| `tools` | Generators: icons, texts, analytics, licenses, screenshots |

[docs/data-layer.md](docs/data-layer.md) explains how a feature reads, syncs, changes and exports data. When in doubt, copy the structure of the module closest to what you are building.

## Tests and checks

```bash
./gradlew desktopTest testAndroidHostTest :androidApp:testDebugUnitTest
./gradlew ktlintCheck detekt :androidApp:lintDebug       # ktlintFormat fixes the style
./gradlew :shared:core:secrets:connectedAndroidDeviceTest   # Android Keystore, needs a device
```

Every change of a ViewModel or a service needs a test, and every bug fix a test that fails without it. To imitate a slow machine, give the test task the JVM argument `-XX:ActiveProcessorCount=1`.

## Generated files

| When you change | Run |
|---|---|
| An icon in `tools/icons/icons.txt` | `python3 tools/icons/sync.py` |
| A dependency | `python3 tools/licenses/generate.py` |
| A screenshot in `tools/readme-images` | `tools/readme-images/render.sh` (macOS with Google Chrome) |

## Pull requests

1. Fork the repository and create a branch from `master`.
2. Keep the change focused on one thing. Open an issue first for big changes, new providers or new dependencies.
3. Run the checks above.
4. Use [Conventional Commits](https://www.conventionalcommits.org/), as the history does: `feat(reviews): …`, `fix(accounts): …`.
5. Fill in the template, with screenshots for changes of the interface, in light and dark.

Use invented names and data only: no real apps, companies, people, keys or tokens in code, tests, commits or pictures.

## License

By contributing, you agree that your contributions are licensed under the [MIT License](LICENSE).
