# Demo mode

Run the app without any account, on invented data.

## Start it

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

## Push messages

In the demo a push message can "arrive". A run or a review sends its messages one after the other, `pause` seconds apart:

```bash
adb shell am broadcast -a one.zerosixteen.stackconnect.FAKE_PUSH --es message ci_run --es pause 4 one.zerosixteen.stackconnect.debug
```

The messages are `review_requested`, `pr_approved`, `pr_comment`, `ci_failed`, `release`, `star`, `approval`, `on_hold`,
`version_status`, `build_failed`, `revenue`, `play_revenue`, `sync`, and live: `ci_run`, `ci_run_waiting`, `ci_run_failed`,
`app_review`, `app_review_started`, `app_review_rejected`.
