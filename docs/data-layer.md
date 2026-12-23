# The data layer for feature developers

Everything here has no UI. A feature gets it from Koin and never talks to a service, the database or the secrets itself.

| Module | What it gives |
|---|---|
| `shared/core/sync` | repositories, the sync, deleting an account or everything |
| `shared/core/providers` | connections to the services, what an account may do, error texts |
| `shared/core/backup` | `.scexport` (one account) and `.scbackup` (the whole app), as on iOS |
| `shared/core/network`, `shared/core/networkaudit` | HTTP for what the Rust core does not do, and the log of every request |
| `shared/core/fakedata` | the demo. Debug builds only |

## Show data

Stored data first: collect a `Flow` from a repository, then refresh. A refresh returns an `Outcome` and writes to the
database, and the flow brings the change.

```kotlin
val apps = playApps.observeApps(account.id)          // what is stored, at once
playApps.refreshApps(account).onFailure { error -> show(PlayErrors.text(error, …)) }
```

| Repository | Holds |
|---|---|
| `AccountRepository` | accounts, their credentials, release alerts, the result of the last sync |
| `AppStoreAppRepository` | apps, versions, builds, phased releases |
| `AppStoreMetadataRepository` | texts of a version and information of an app (stored); screenshots, categories, accessibility, review contact (read each time) |
| `AppStoreSubmissionRepository`, `AppStoreBuildRepository` | App Review submissions and builds, read each time |
| `AppStoreUserRepository` | users and invitations of a team, kept in memory only: they are personal data |
| `AppStoreTestFlightRepository` | beta groups, testers, builds, test information, kept in memory only |
| `AppStoreFeedbackRepository` | crashes and screenshots of testers, kept in memory only |
| `AppStoreProvisioningRepository` | certificates, identifiers, devices and profiles, kept in memory; a change also updates the signing snapshot in the cache |
| `AppStoreReportsRepository` | analytics reports: the request, the periods and the files kept on the device (`AnalyticsReportStore`), which an offline reader gets with their date |
| `AppRatingRepository` | the public rating of an App Store app, for a day |
| `ReplyTemplateRepository` | saved replies to reviews |
| `PlayAppRepository` | apps, details, listings, tracks, release summaries |
| `PlayUserRepository` | users and permissions |
| `CustomerReviewRepository` | reviews of both stores, replies |
| `CodeRepositoryRepository` | repositories of the code hosts, the last run and open pull requests of each row, what is imported, the snapshots Now shows |
| `CodeReviewRepository` | what the host does not know: the pending review, viewed files, the last visit to a conversation |
| `AppAnnotations` | favorite and archived. They are the user's and survive every sync |

`AppStoreVersionWriter` changes App Store versions: submit, withdraw, release, reject, delete, phased release, build. It reads
the state before it writes, so a double tap or a retry never writes twice, and what already happened is a success. Do not call
the connection for these.

`PlayReleaseWriter` changes releases, and only when the flag `GOOGLE_PLAY_RELEASE_WRITES` allows it.
`PlayUserWriter` invites, changes and removes people of the Play Console. Both read the flag and the rights again right before
they send, make one change per account at a time, and send it once. When no answer comes back they read the state: what happened
counts as done, and what cannot be told is `AppError.Refused` with the reason `RESULT_UNKNOWN`. Show that as unknown, never as
failed, and do not offer to send it again.

## Call a service directly

For what no repository stores, ask `AccountConnections` for the account's connection:

```kotlin
when (val connection = connections.appStore(account.id)) {
    is Outcome.Success -> connection.value.…
    is Outcome.Failure -> …                          // no credentials, or they cannot be read
}
```

- `appStore`, `play` and `firebase` give small interfaces. Take the smallest one as a parameter: tests get simple.
- Code hosts have their own `CodeHostConnections`, see below.
- To check credentials before they are stored, use `ConnectionFactory`.
- `ProviderType.capabilities` and the permissions of the account say what to show. Do not compare provider types.
- Texts come from `AppError.text`, `AppStoreErrors`, `PlayErrors` and `CodeHostErrors`. Never show the message of an error.
- `AppError.needsReconnection` tells an expired sign-in from a failure. `AppleAutoSignIn` renews Apple ID sessions; when
  Apple asks for a code, `challenge(appleId)` has the sign-in that waits for it.
- Never log a record of the core: its `toString()` can hold a secret.

### Code hosts

GitHub, GitLab and Azure DevOps have one interface, `CodeHostConnection`, with an area for each subject (`history`,
`pipelines`, `pullRequests`…). There is one connection for each account. It remembers what it read, so asking again is cheap:
do not close it, and ask `CodeHostConnections` each time instead of keeping it. New credentials open another one.

- Show a feature only when it is in `capabilities`. Never compare the host.
- `deniedWrites` has the changes the token was refused: explain it next to the button.
- `CodeHostErrors(host).text(error, operation)` has the texts. The operation matters: "not found" means something else when a
  webhook is created.
- `CodeHostRules` answers what the core knows without a request: stages of a run, version names, the state of the merge button.
- To check a new token: `connectionFactory.codeHost(credentials).use { it.currentUser() }`.
- The core reads what the user types: `CodeHostInput`. Store the organization of Azure DevOps with
  `canonicalOrganization(typed, currentUser().login)`: the paths of the repositories start with it.
- `Offline` means that the device has no connection. The core also says it for a server whose name does not resolve;
  `CodeHostSession` asks `Connectivity` and answers `Refused(HOST_NOT_FOUND)` or `Network` instead.
- Approvals: `deployments.pending` and `review` are of GitHub, `decide` and `playJob` of GitLab. `decidePipelineApproval` is of
  Azure DevOps and needs the ids of the event of the approval, so only a push can use it.
- Azure DevOps sends some events for a whole project: split them with `CodeHostRules.webhookProjectEvents` and
  `webhookRepositoryEvents`, and ask `webhooks.canDeleteForProject` before `ensureForProject`.
- After a merge call `CodeRepositoryRepository.recordMerge`, after a rename `repositoryChanged`.
- Bind `CodeRepositoryHooks` to remove what a feature made on the host when a repository is no longer imported.

## Sync

`SyncService.state` drives progress. `sync()` starts a run or joins the one in progress. `syncAgain()` is for after a
change the current run may have missed, such as a new account. Android also syncs when the app comes to the front,
at most once every five minutes (`syncOnForeground`), and with WorkManager (`SyncWorker`) while it is not visible. The
desktop has no background sync.

Bind these in the Koin module of a feature to take part:

| Bind | To |
|---|---|
| `AccountSync` | sync another kind of account |
| `PostSyncStep` | work after a sync, in the order of `PostSyncPhase` |
| `SyncNotifications` | tell the user about status changes and new reviews. Replaces `NoSyncNotifications` |
| `AccountHooks` | remove webhooks when an account is deleted |
| `ResetStep` | clear what a feature keeps when everything is deleted |

Each kind of account has its own part. For a code host it reads the favorite repositories and the five most recent ones: runs,
open pull requests, tags, comments and activity. What fails for one repository keeps what was stored. When the host asks to
slow down, the account waits until the time the host gave. Firebase accounts have nothing to sync, by decision D1.

`getAll()` finds the first, second, fourth and fifth, so bind each with its own implementation type:
`single { MySync(get()) } bind AccountSync::class`.

## Google logins

Google Play and Firebase connect with a service account, or with a Google login (`GooglePlayCredentials` and
`FirebaseCredentials` with a `googleLoginId`). One login serves many accounts.

- `GoogleAuthorizer` is the platform: `PlayServicesAuthorizer` on Android (`AuthorizationClient` of Google Identity Services),
  `GoogleAuthorizerNotConfigured` on the desktop and `FakeGoogleAuthorizer` in the demo. A sign-in in a browser (PKCE) would be
  another one: `Granted.refreshToken` and `Granted.lifetime` are there for it.
- `GoogleLogins` is everything else, for all platforms. It is the `GoogleAccountSignIn` of the screens and the
  `GoogleAccessTokens` of the core. Secure storage keeps who signed in and the scopes; access tokens are in memory only.
- A token is renewed five minutes before it ends, once for everyone who waits. When a service answers 401 the token is dropped
  and the call runs again, once.
- When Google wants to show its page again, the login goes to `PreferenceKeys.expiredGoogleLoginIds`: its accounts show "needs
  attention" and the background sync leaves them alone until the user signs in again.
- The sign-in asks for `GoogleScopes.signIn`. `GoogleSensitiveAccess` lists the scopes of Remote Config and Analytics: their screens
  ask with `requestAccess`, and only while the flag `googleSensitiveScopes` is on.
- `GoogleSignOut` forgets a login and revokes it at Google: with its last account, with "delete everything", and when the wizard
  closes without using it.
- An export has no login. The account is "disconnected" after an import, until someone signs in.

## Delete

Screens ask and then call `DeletionRunner`: it runs in the scope of the app, and `feature/accounts` covers the app with its progress.
The app finishes a deletion that the system killed at the next launch (`InterruptedDeletion`).

- `AccountDeleter.delete(account) { event -> … }` starts with the plan and reports each step. Webhooks that could not be
  removed are in the result, with the page to remove them on.
- `FactoryReset.run { event -> … }` deletes everything, remote parts first.

A table with an `accountId` foreign key is cleaned by the database. Anything else needs a step.

## Projects, deliveries and revenue

- Projects: `ProjectRepository` stores projects, groups and their order. `ProjectInventory` lists what an account offers and
  resolves the links of a project; a link whose item is gone stays and resolves to a missing one. Rules without storage are in
  `ProjectRules` and `ProjectSuggestions`.
- Deliveries (`core/deliveries`): `DeliverySource.deliveries(now)` joins a CI run with the build it brought to a store.
  `DeliveryCorrelator` is plain code: change the matching there, with a test.
- Revenue: push calls `RevenueRecorder.record` before it shows a notification, because the push service keeps no copy.
  Read with `RevenueRepository.observe` and add up with `RevenueSummary`.

## Export and import

- One account: `AccountExporter.export(AccountExportRequest)` and `AccountImporter.import(bytes, password, options)`.
- The app: `BackupExporter.export`, `BackupReader.open` (gives a preview and the conflicts), `BackupRestorer.restore`.

These work with bytes. The screen picks and writes the file, and sets `backup.lastExportAt` after it wrote it. Call
`SyncService.syncAgain()` after an import. Never log a decrypted backup.

## Demo and tests

With fake data on, only `CoreConnector` and `AppStoreRatings` are replaced: the connections, the repositories and the sync are
the real ones. A new call to the core needs an answer in `FakeCoreConnector`.

The demo has the three code hosts, and changes stay in memory until the app closes. Any token opens them, except `fake-invalid`
(refused) and `fake-read-only` (every change is refused). A run that was started ends after 45 seconds.

SQLite and the core load on the desktop JVM only, so tests that need them go to `desktopTest`.

## Not there yet

- CI runs are not reported to the push service, and no `CodeRepositoryHooks` is bound: both belong to push.
- Push, notifications and widgets: only the extension points above. Push settings of an imported backup
  wait in `CacheTypes.backupPendingPush`.
