# Security review (DESIGN 12, M7)

Reviewed 2026-10-18 against DESIGN 12.1 to 12.4 on the code merged through M6 plus the M7 branch. Each control lists
what enforces it and how it was checked. Items marked **Owner** need a console setting only the owner can make;
they are listed at the end with exact steps.

## 12.1 Threats

| Threat | Mitigation | Checked |
| --- | --- | --- |
| Outsiders read or change household data | Rules require membership on every household path; deny by default | 61 rules tests at sign-off, 81 after v1, 116 since 2026-11-08, 122 since 2026-11-09 (`firebase/test/rules.test.js`; since 2026-11-08 one checks that clients can neither read nor write the reminder job's `jobs/state`), "non-members" and "signed out" groups |
| A guessed or leaked invite code | 50-bit codes, readable only by exact `get`; a code only lets someone ask to join; the owner approves, and can rotate it (Pause joining was removed after v1, 2026-11-13: approval already guards joining); since 2026-11-25 (S5) removing a member rotates it in the same batch, as the removed person knows it | Rules tests "join requests"; `InviteCodes` uses `SecureRandom`; `HouseholdViewModelTest`, `HouseholdFlowTest` and the web's `household.spec.ts` (the removed member's code stops working, 2026-11-25) |
| A removed member keeps access | Rules re-check membership on every request; the app's membership watcher returns them to the gate and clears the cache; after v1 the reminder job (Admin SDK, outside the rules) sends a digest only to members and clears a removed member's household pointer | `HouseholdFlowTest` (removed member back at the gate within 5 s), rules tests; `backend/reminder/test/integration/job.test.ts` (a removed member gets nothing, pointer cleared; 2026-11-01) |
| A lost or shared phone | Sign-out and account deletion clear the local copy (`terminate()` then `clearPersistence()`) and remove the phone's device record; after v1 the phone also deletes its push token while nobody is signed in, and (2026-11-08) clearing local data also clears the sync log on both apps and the built-in browser's cookies, storage and cache and the photo caches on Android; the web app deletes its push token when a user leaves the phone, again at the next start if it could not; the owner can remove a lost phone's member. Since 2026-11-25 (S5) a locked Android phone that hides sensitive notifications shows a digest as "Contents hidden" (`visibility: private`), and a locked iPhone shows the web app's as "Notification" by default (Show Previews) | `FirestoreProvider.clearLocalData`, `SessionManager.signOut`; after v1 (2026-11-01) `SettingsAccountUiTest` and `DeviceSyncTest`; (2026-11-08) `SettingsAccountUiTest` (sync log, cookie and photo caches gone after sign-out), web `session.test.ts` with a fake push identity, `notifications.test.ts`, `delta-sync.test.ts`, `household.spec.ts`; `job.test.ts` (the digest's visibility, 2026-11-25) |
| Leaked secrets | No secrets in the app or repository; since 2026-11-30 there are no service account keys at all (S6; before that they were GitHub secrets): since 2026-11-26 each job signs in with GitHub's OIDC token for the run, accepted only for this repository's `main`, as its own service account (the export's read-only), with a token that lasts an hour at most; gitleaks scans every push and the full history weekly; after v1 the jobs never print an error object (a code only), and RUNBOOK says to rotate the key at once if it ever shows in a log. The keys are repository secrets (since 2026-11-22 the `production` environment holds none, DECISIONS 2026-11-22): only the owner can push branches or start workflows, and workflows run for pull requests from forks get none. Since 2026-11-10, within a job only the step that runs it holds them: packages install and build earlier, without secrets and without install scripts. Since 2026-11-22 a fine-grained GitHub token (this repository, Actions: read and write) is kept as a script property of the owner's Apps Script trigger that starts the reminder job on time (DESIGN 10.4); it cannot read secrets, change settings or approve deployments, and the restore waits for the owner's approval in the `restore` environment | History sweep 2026-10-18: only the Firebase configuration's public API keys; `.gitleaks.toml` (since 2026-11-25 it allows only those keys, not the files: checked with planted fake secrets on a throwaway branch, and the whole history is clean); `credentials.test.ts` |
| A backup restored into the wrong household, or from a broken archive | Since 2026-11-22 every restore run waits for the owner's approval (`restore` environment). Since 2026-11-11 the restore refuses a target household whose owner is not the export's unless **different owner** is ticked, and checks that in the dry run; the export and restore workflows run with `shell: bash` (`pipefail`), so any failed command in a pipe fails the step. Since 2026-11-25 (S5) the restore, which skips the rules, writes only documents whose ID and fields have a shape the rules accept, skipping and counting the rest (a hand-edited Settings > Export file can't put a field or value on the phones that no app could write) | `backend/reminder/test/integration/backup.test.ts`, `logs.test.ts`; `shapes.test.ts` (the field lists against `firestore.rules`) and `backup.test.ts` (wrong shapes, IDs that leave their collection; 2026-11-25) |
| Abuse of the free quota | Rules limit sizes and shapes of writes (since 2026-11-08 every household collection accepts only the fields the apps write, with DESIGN 8.1's sizes; recipe ingredients and steps are limited in number, the 1 MiB document limit bounding their text); the reminder job caps what it reads per run (DESIGN 10.1); API keys restricted to the app (**Owner**); App Check not adopted (see control 10) | Quota simulation: about 4,700 reads per household per day at sign-off; after v1 (2026-11-08, counting activity events, the daily prune's reads and its deletes) about 2,040 reads, 94 writes and 57 deletes, about 17 households under 70% (docs/RUNBOOK.md) |
| Malicious recipe pages | Hardened web view; imported text sanitized and capped (DESIGN 11.6); the rules accept recipe links and photos only as http or https (2026-11-08), and Android drops any other stored value when it reads a recipe (the web app when it shows one); since 2026-11-12 a page's JSON-LD is read only up to 32 blocks, 1 Mi characters each and 3 Mi in all, in the browser's script and again in the app, a browser result over 16 Mi characters is left unread, and parsing runs off the main thread | Control 12; rules tests "allowed fields and sizes"; `RecipeReadTest`; `JsonLdLimitsTest` (many blocks, an oversized block before a recipe, the total, an oversized result, a fetched page); `LiveImportTest` against the 10 sites |
| A member's app writing for someone else, or removing shared data for good | Since 2026-11-08: `createdBy`, `checkedBy` and an event's `actorUid` must be the writer, and the apps name authors from the member list; members delete only by tombstone (outright deletes are the owner's, or a list's items with the list); Insights counts move by one per write; an ownership transfer must demote the old owner, so there is one owner; the nightly export can restore a household (DESIGN 13.4) | Rules tests "who wrote it", "deletes and counts", "membership and ownership"; `ActivityFeedTest`, web `models.test.ts` |
| Very long text from another client | The rules limit sizes (above); both apps cut names to DESIGN 8.1's lengths when they read them (2026-11-08) | `PantryReadTest`, `GroceryReadTest`, `HouseholdReadTest`, `ActivityReadTest`, web `reads.test.ts` |

## 12.2 Controls

| # | Control | Status | Evidence |
| --- | --- | --- | --- |
| 1 | Rules enforce all authorization, deny by default | ✅ | No rule allows unconditionally; every `match` lists explicit conditions; 61 rules tests (81 after v1, 116 since 2026-11-08, 122 since 2026-11-09). The jobs skip the rules (Admin SDK): the reminder job checks membership itself (5), and since 2026-11-25 (S5) the restore checks each document's shape (`shapes.ts`, compared with the rules by `shapes.test.ts`) |
| 2 | Email and password, minimum 8 characters; email enumeration protection on | ✅ | `AccountValidation` requires 8; the server password policy (8, enforced) and email enumeration protection are on in both projects (owner, 2026-10-18). Since 2026-11-25 (S5) Firebase Auth's exported `GenericIdpActivity` and `RecaptchaActivity`, which only phone and federated sign-in open, are removed from the merged manifest; `ExportedComponentsTest` checks that only `MainActivity` is exported without a permission |
| 3 | Membership on every household path; owner-only actions check the role | ✅ | `isMember` / `isOwner` in `firestore.rules`; rules tests for owner-only delete, transfer, approve; since 2026-11-08 a transfer must demote the old owner in the same batch, and outright deletes of shared data are the owner's; after v1, Clear household data is owner-only in the app, needs the owner's password again (`verifyPassword`), and its batch fails for a member (rules test "clear household data"); the web app (W6a) offers it to the owner only and checks the password the same way (`settings.spec.ts`) |
| 4 | Invite codes: 10 characters (50 bits), secure generator, `get` only, rotate (pause until 2026-11-13) | ✅ | `InviteCodes.kt` (`SecureRandom`); rules `allow list: if false`; Household settings rotate (New code), and since 2026-11-25 (S5) Remove member rotates too; join requests need the owner's approval |
| 5 | Removed members lose access at once; cache cleared | ✅ | Rules; `SessionManager` membership watcher; `HouseholdFlowTest`. After v1 (2026-11-01) the reminder job checks each due user's member document before reading the household and clears a stale pointer as the app would (`job.ts`, `job.test.ts`) |
| 6 | `terminate()` then `clearPersistence()` on sign-out or account switch | ✅ | `FirestoreProvider.clearLocalData`, called by `SessionManager.signOut` and `deleteAccount` and on leaving a household. After v1 (2026-11-01) sign-out and account deletion run in `SessionManager`'s application scope, so they finish when Settings closes (`SessionManagerTest` cancels the caller); `SettingsAccountUiTest` signs out through Settings and checks that the household and profile are gone from the cache (`Source.CACHE` fails) and the device document from the server, and deletes an account through Settings and checks that the profile, devices, membership and sign-in are gone; web app (after v1): `FirebaseSdk.clearLocalData` (`terminate`, `clearIndexedDbPersistence`, a new instance), called by its `SessionManager` port, tested in `session.test.ts`. After v1 (2026-11-08) both apps' local-data clear also forgets the sync log (`SyncLog.clear`), and Android's clears the built-in browser's cookies, site storage, saved HTTP sign-ins and cache and Coil's caches (`AndroidDeviceCaches`); the web app deletes its push token after a sign-out or account deletion and keeps `spoilnot.push.tokenToDelete` until FCM confirms (`DeviceSync`); both household gates offer Delete account (`deleteAccountFromTheGate`, `household.spec.ts`) |
| 7 | TLS only | ✅ | `usesCleartextTraffic="false"` and a cleartext-free network config; only dev debug and benchmark builds allow the local emulator hosts. The prod APK was checked: no emulator host, no local-network permission, not debuggable |
| 8 | No secrets; `.gitignore`; secret scanning and push protection | ✅ | `.gitignore` covers `*.jks`, `keystore.properties`, `local.properties`, `service-account*.json`, `.env*`. `secret-scan.yml` runs gitleaks on every push, pull request and weekly over the whole history; since 2026-11-25 it pins gitleaks 8.30.1, and `.gitleaks.toml` allows only the Google API key in `google-services.json`, so another secret pasted there is caught (planted-key check, DECISIONS 2026-11-25). The repository is public, so GitHub's own secret scanning and push protection are available too; they are repository settings (RUNBOOK, Secret scanning). The reminder, export and restore jobs' keys are repository secrets; the `production` environment they declare holds none since 2026-11-22 (DECISIONS 2026-11-22). Since 2026-11-10 installs and builds run in steps without secrets and with `--ignore-scripts` (RUNBOOK, How the jobs get their keys). Since 2026-11-22 the restore declares a `restore` environment with the owner as required reviewer, so it waits for approval however it was started, also by the on-time trigger's token (RUNBOOK, On-time reminders). Since 2026-11-25 (S6) each job has its own service account (`reminder-job` in each project, the read-only `export-job`, `restore-job`) and signs in with Workload Identity Federation when its repository variables are set: a pool in `spoilnot-prod` accepts GitHub's tokens only for this repository's numeric ID, its owner's and `main`, and each account only its workflow's runs. Until then each job uses a key on one line, its own when stored, and a job set up for workload identity gets none; install steps can't ask for an OIDC token. `credentials.test.ts` runs the whole exchange through the Admin SDK and Firestore against a local stand-in for GitHub and Google, and checks the three workflows. **Owner:** the console steps (Owner actions 5) |
| 9 | Dependency automation; Actions pinned | ✅ | `.github/dependabot.yml` (Gradle, the npm projects, Actions; weekly, grouped; since 2026-11-10 also `tools/themes`). Since 2026-11-10 every action is pinned to a full commit SHA with its version in a comment, which Dependabot updates (28 references to 8 actions); since 2026-11-22 the repository requires full-length SHA pins and allows only GitHub's own actions plus `gradle/actions/setup-gradle` and `gitleaks/gitleaks-action` (Settings → Actions → General; checked by re-running main's CI and secret-scan, RUNBOOK, Dependency updates); Guava, which comes through Firestore, is held at the catalog's version or later by a constraint; CI and the jobs install npm packages with `--ignore-scripts`, and since 2026-11-25 so do `scripts/emulators.sh` and `scripts/deploy-web.sh` (and npm on the owner's Mac, Owner actions 6). Gradle dependency verification is not used (DECISIONS 2026-11-10); the wrapper is checked by its checksum. Since 2026-11-14 npm `overrides` raise the transitive packages whose advisories no parent release fixes, each listed in DECISIONS with when to remove it, and `npm audit` is clean in all four npm projects (the web app's since 2026-11-25, when the audit stopped listing the low-severity deepmerge entry in its service-worker build; DECISIONS 2026-11-25; `firebase/` again since 2026-12-22, when Firebase CLI 16 brought `tar` 8) |
| 10 | SHOULD: App Check with Play Integrity | ⏸ Not adopted | Play Integrity needs the app added in a Google Play Console account (one-time fee); DESIGN 12.2 says to skip it then. The owner chose to skip (docs/DECISIONS.md). Revisit if the app goes on Google Play |
| 11 | Privacy: minimal data, no analytics or ads, delete account, export, optional crash reports, `PRIVACY.md` | ✅ | `docs/PRIVACY.md`, rewritten on 2026-11-12 from an inventory of every write in both apps, the reminder job and the backups (with the Firebase installation ID and what is left after Delete account); Settings > Data > Export (the household, one's own profile and the activity log); Settings > Delete account; crash reports switch (on by default; never from debug or emulator builds). Since 2026-11-12: Firebase Sessions is off in prod (`app/src/prod/AndroidManifest.xml`; checked in the merged prod manifest), so crash reports are the only Crashlytics traffic; release builds drop `Log.v`, `Log.d` and `Log.i` calls, libraries' included (`proguard-rules.pro`; checked in R8's merged configuration and the dev benchmark APK's code); the invite code is copied marked sensitive with the label "Invite code" (`SensitiveClipTest`). Other libraries (OkHttp, Jsoup, Coil, AboutLibraries) send nothing on their own |
| 12a | Web app (after v1, DESIGN 18): Firebase only in `web/src/data`, no HTML from data | ✅ W0 | ESLint forbids Firebase imports outside `src/data`; React escapes text; the only raw markup is the icon SVG generated at build time from the icon package (`Icon.tsx`). Recipe links and photos are used only when http(s) (`SourceUrl.isWebUrl`), links open with `noopener noreferrer` (W4, tested in `recipes.spec.ts`). Web push (W6b): the service worker opens only same-site paths from a push (`safeRoute`; after v1, 2026-11-08, it reads the route as a URL on the app's origin and keeps only the path and query when the origin is unchanged, so tabs or line breaks the URL parser drops cannot lead elsewhere) and the app acts only on the digest's two routes (`DeepLinks.parse`), both unit tested; the rules accept `platform: web` devices and nothing else new (rules test "a device is an Android phone or the web app"). Hosting (W7) sends a strict Content Security Policy (scripts, styles and fonts from the site only, no frames, connections only to the site and, since 2026-11-25 (S5), the five Firebase hosts the app calls: Firestore, Identity Toolkit, Secure Token, Firebase Installations and FCM registrations, before that all of `*.googleapis.com`), `nosniff`, `Referrer-Policy: same-origin`, a `Permissions-Policy` and `Cross-Origin-Opener-Policy` (`firebase/firebase.json`); CI runs the built app under them with no violations (`tests/preview/hosting.spec.ts`; since 2026-11-25 also `csp.spec.ts`: the build names no Google API host outside the list, WebKit blocks other hosts, and the Auth and Firestore flows run under the policy). After v1 (2026-11-09) the browser tests' hook that refuses listeners (`window.spoilnotTest`) exists only in development builds: the release bundle's JavaScript was searched and has neither it nor its code |
| 12 | Web view: http(s) only, no file or content access, no JavaScript interface | ✅ | `RecipeWebView`: other schemes blocked in `shouldOverrideUrlLoading`, `allowFileAccess` and `allowContentAccess` false, no `addJavascriptInterface` (searched), results read with `evaluateJavascript` |

## 12.3 and 12.4 Rules and test matrix

`firebase/firestore.rules` follows the 12.3 draft with the deviations in docs/DECISIONS.md (pending joins, the
default list, own activity events). The 61 tests in `firebase/test/rules.test.js` cover the 12.4 matrix: signed out,
non-members, join requests, members, owner-only actions, grocery lists, recipes and activity. They run in CI on
every change.

**After v1:** `stats/{month}` (Insights, 2026-10-18) allows members to read and to write stamped, whole, non-negative
counts with known fields and `yyyy-MM` ids; only the owner deletes (with the household). 5 tests ("insights stats").
Re-reviewed against 12.1: the documents hold numbers only, readable only by members.

**After v1:** tombstones (2026-10-18): products, stock, items and recipes accept `deletedAt` only as the write's time
(or unchanged on a later merge); members may query `updatedAt` ranges. 4 tests ("tombstones and change queries"),
70 in total.

**After v1:** recipe names (2026-10-19): products accept `aliases` only as a list of at most 30; grocery items accept
`aliasOf` only as null or a string of 1 to 80 characters. 1 test ("recipe names taught to products"), 71 in total.

**After v1:** opened batches (2026-10-19): stock accepts `openedOn` only as null or a `YYYY-MM-DD` string, products
`openedShelfLifeDays` only as null or a whole number from 1 to 365. 1 test ("opened batches"), 72 in total.

**After v1:** store order (2026-10-19): a grocery list's update may also change `aisleOrder`, a list of at most 30.
1 test ("store order"), 73 in total.

**After v1:** allowed fields, authors, deletes and counts (2026-11-08, DESIGN 8.1 and 8.5). Every household
collection, profiles and devices accept only the fields the apps write, with DESIGN 8.1's and 11.6's sizes (lists of
names also in total characters, through `join`), finite numbers and http or https recipe links. `createdBy` is the
writer on create (or when Undo brings a tombstone back) and fixed after; `checkedBy` is the writer, null or
unchanged; an event has the writer as `actorUid`, a known type, a name of 1 to 40 characters and small `params`.
Members delete products, batches, items, recipes and meals only by tombstone; outright deletes are the owner's, and a
grocery item's once its list is gone. Insights counts move by at most one per field per write and one day per write.
An ownership transfer must set the old owner's role to member in the same batch. Not checked by the rules: an event's
stored `actorName` against the member list (the apps name authors by `actorUid` instead), how many devices a user
registers (the reminder job reads only the 10 newest), and the text inside recipe ingredients and steps (the document
limit applies). 35 tests ("more of the matrix": the matrix pairs the earlier tests left out, membership and ownership,
who wrote it, deletes and counts, allowed fields and sizes), 116 in total; 6 earlier tests now expect the tombstone
or a step of one.

**After v1:** one phone wins (2026-11-09, DESIGN 8.5 invariant 10). A grocery item's update may keep or remove a
stored `deletedAt` but not write a new one, a meal's `cookedAt` is set only where it is null, and an item is created
only under a list that exists after the batch (one `existsAfter`). These decide which of two phones' writes lands
when both finish the same thing; the other phone's whole batch is refused. Re-reviewed against 12.1: no new data or
access; the extra lookup is one read per batch that creates items. 6 tests ("one phone wins"), 122 in total.

**After v1:** edits and Undo keep someone else's change (2026-11-10, DESIGN 8.5 invariant 1, 8.6, 9.4). A batch's
`quantity` may be below 0 (down to −10⁹), because −1 and edited quantities are increments and two phones can take the
last unit at once; every reader treats it as 0. Undo merges a field delete of `deletedAt` only. Re-reviewed against
12.1: no new data or access; a member could already set any quantity from 0 up, and a negative one only hides the
purchase, as 0 does. 5 tests ("edits and Undo keep what someone else changed"), 129 in total with 2026-11-10's join request tests.

**After v1:** custom storage locations, meal week templates and rescued counts (2026-12-18, DESIGN 5.2, 5.7, 5.9, 8.2).
`households/{hid}` accepts `customLocations` (list of up to 6 non-empty strings, 1–40 chars each); `products.defaultLocation`
and `stock.location` accept any 1–40 char string (matching `shapes.ts`); `products.rescuedCount` is a non-negative integer
(0..100,000); `households/{hid}/mealTemplates/{id}` allows household members to read/write/delete templates with a 1–80 char
name and 1–40 meals. Re-reviewed against 12.1: membership is enforced on every path, sizes are bounded, and restore validation
in `backend/reminder/src/shapes.ts` matches `firestore.rules`. 140 rules tests in total.

**After v1:** store names and who is at a store (2026-12-23, DESIGN 20.15, 20.16). A list's `storeLocation` accepts a `name`
of up to 60 characters. A member's document accepts `atStore`, written only by that member (not by the owner either) and
alone, so a visit can't carry a change of name or role. It is null or exactly `listId` and `since`: other keys are
refused, `since` must be the time of the write, and the list must exist in the household, so text such as a position isn't
accepted in place of its ID. (Someone who bypasses the apps could first create a list whose ID is that text; they could as
well type it into a list's name. The apps' list IDs are random.) A member can't be created with one. Reading it needs membership, like the rest of the document; people waiting to
join and removed members are refused. Sign-out clears it, and no export contains it. Re-reviewed against 12.1: the
household learns which of its lists' stores someone is at, which is the feature; no position leaves the phone in it. Not
checked by the rules: whether the person really is there, and how often they write. 13 tests ("who is at a store", store
names, and the writes of 1.7.0-beta.1, which all still pass), 154 in total.

**After v1:** store mode by location (2026-12-23, DESIGN 20.15, 20.16). No rule changed. The apps now write `atStore` and show
it. Checked: positions are compared on the phone and are in no write, log or crash report; Android asks for no background
location; a visit is cleared on leaving, on switching off and on sign-out, and hidden after 2 hours when a phone never
reports leaving; store and member names are shown as text. The web's `Permissions-Policy` went from `geolocation=()` to
`geolocation=(self)`: the site may ask, frames from other sites may not, and the browser still asks the person.

Rules are deployed to both projects (spoilnot-dev since M3, spoilnot-prod on 2026-10-18). Rule changes after v1 are
deployed with the release that needs them (`scripts/release-beta.sh` asks when `firestore.rules` changed). The
2026-11-08 rules refuse two things the released builds (Android 1.0.0-beta.9, web 55edcc5) do, so they are deployed
only after the fixed Android and web releases (docs/RUNBOOK.md, Firestore rules).

## Operations

| Area | Status |
| --- | --- |
| Service account | One per job since 2026-11-25 (S6): `reminder-job` in each project (Cloud Datastore User and Firebase Cloud Messaging API Admin), `export-job` (Cloud Datastore Viewer) and `restore-job` (Cloud Datastore User) in prod. They sign in with workload identity once the owner has set it up; until then with keys in repository secrets (`FIREBASE_SERVICE_ACCOUNT_JSON`, `…_DEV`, and `…_EXPORT` and `…_RESTORE` if stored; since 2026-11-22 the `production` environment holds none). A key or account for the wrong project fails the run. The old dev key was deleted 2026-10-18 |
| Backups | Nightly export kept 14 days as an artifact, authenticated-encrypted with `EXPORT_ENCRYPTION_KEY` (AES-256-GCM, PBKDF2-SHA256 600,000 iterations, AAD-authenticated `SNENC1` header via `backend/reminder/src/crypto.ts`) because the repository is public (the job refuses to upload plain files); restore by workflow (with automatic fallback for legacy OpenSSL CBC archives), dry run first; restores never touch members (docs/RUNBOOK.md) |
| Release signing | Upload keystore outside the repository; the owner keeps a backup |
| Logs | Public with the repository: counts, dates and the first four characters of household IDs only; no user IDs, no digest contents, no household contents (after v1; job.test.ts checks the dry run, which since the meal planner logs item and meal counts instead of the title, as a one-item title named the product). Since 2026-11-01 errors too: failed bulk writes are counted (`bulk.ts`), and every entry point prints one line with the error's code, also for errors nothing handled (`errors.ts`); `errors.test.ts` and `logs.test.ts` check that a failing prune and restore, signed in with a throwaway key, print neither the key nor a full household ID. The 72 run logs then on GitHub (reminders, nightly export, restore) were searched for key material and full household IDs: none. Since 2026-11-08 the reminder job counts a failed household or user and logs it as `<step> failed: <code>`; `job.test.ts` checks that the line holds neither the user's ID nor the error's message |
| Public repository | Checked before going public (2026-10-20): no keys, keystores, service accounts, tester emails or production data in any commit; the two Firebase Android API keys are public by design and restricted to the apps; old export artifacts and run logs with IDs deleted; Actions on pull requests from forks get no secrets |

## Owner actions

Status on 2026-10-18: all done. 1 ✅ (sign-in checked on the beta), 2 ✅, 3 ✅ (both projects), 4 ✅.

1. **Restrict the Android API keys** (Google Cloud console → the project → APIs & Services → Credentials → the
   "Android key (auto created by Firebase)" → Application restrictions: **Android apps**):
   - `spoilnot-prod`: package `com.parcha.spoilnot`, SHA-1 `92:6C:BD:51:0C:4F:95:79:F5:5F:76:AA:1F:FB:D0:F1:F3:9C:48:68`
   - `spoilnot-dev`: package `com.parcha.spoilnot.dev`, SHA-1 `92:6C:BD:51:0C:4F:95:79:F5:5F:76:AA:1F:FB:D0:F1:F3:9C:48:68`
     and `3F:DE:E9:DF:E3:C5:6B:38:3A:05:58:18:5E:14:3A:E0:93:3A:ED:3C` (debug key)
   Then open the app once to confirm sign-in still works.
2. **Password policy**: Firebase console → Authentication → Settings → Password policy → require at least 8
   characters, **Enforce**. (Both projects.)
3. **Email enumeration protection**: Firebase console → Authentication → Settings → User actions → check that
   "Email enumeration protection" is on. (Both projects.)
4. **GitHub account**: two-factor authentication on (github.com/settings/security).

Added 2026-11-25 (review batch S6), in this order:

5. **Workload identity** (RUNBOOK, How the jobs get their keys, "Set up workload identity"): the APIs, the pool and
   provider, `export-job` and `restore-job`, the Workload Identity User grants, the repository variables, a dry run
   of each job, then deleting the JSON keys and the two key secrets. If Google asks for a billing account, stop and
   use one key per job instead (the next section there). Done: set up 2026-11-26, the keys and their secrets
   deleted 2026-11-30.
6. **npm on the Mac**: `npm config set ignore-scripts true` (RUNBOOK, npm on the owner's Mac). Done 2026-11-26.
7. **Sign-up limit per IP**: not possible. The console lowers it only temporarily, for up to 7 days, so it stays at
   Firebase's 100 an hour (DECISIONS 2026-11-26).


## Sign-off

| | Name | Date |
| --- | --- | --- |
| Reviewed by | Claude Code | 2026-10-18 |
| Owner actions done and accepted by | The owner | 2026-10-18 |

**Microphone on the web (2026-12-23).** The web's `Permissions-Policy` went from `microphone=()` to `microphone=(self)`
for voice input: only the app's own pages may ask, and the browser still asks the person. The app uses the browser's
speech recognition and never handles the sound. Spoken, typed and pasted text is cut to 2,000 characters and 25 to 40
items, each name to the length the rules allow, and is shown as text only.
