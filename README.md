# What I cut and why

- No checkout, delivery scheduling, accounts, backend, payment SDK, real recurring billing, remote photos or location permission: this assignment implements kitchen discovery and a simulated membership purchase only.
- No DI framework, domain-use-case hierarchy, database or extra application modules: constructor injection and two repositories are sufficient.
- No Tasks 2, 3 or 4. No claims of device testing or successful builds: the execution environment blocked Gradle startup (details below).
- Local Canvas thali illustrations replace photography. English copy and a single-column, scrollable layout keep scope focused.

# Tiffin

Offline Kotlin / Jetpack Compose / Material 3 application. Package and application ID remain `com.ayaan.myapplication`. Minimum SDK 24. Only `:app` is included; the original unused `lib` directory remains on disk but is not built.

## Build

Requirements: JDK 25 (the existing daemon toolchain), Android SDK platform 37 and compatible build tools, and access to Google Maven/Maven Central for dependencies. The existing wrapper uses Gradle 9.6.0 and Android Gradle Plugin 9.5.3. Set `sdk.dir` in local.properties to your Android SDK.

From the project root:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Expected APK after a successful build: `app/build/outputs/apk/debug/app-debug.apk`.
Unit-test HTML report: `app/build/reports/tests/testDebugUnitTest/index.html`.

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ayaan.myapplication/.MainActivity
adb logcat -s TiffinAnalytics
```

## Architecture and files

- `MainActivity.kt`: composition root, constructor injection, activity session token saved in the instance-state Bundle.
- `TiffinViewModel.kt`: immutable UI states exposed through StateFlow, coroutine work, initialization gate, retry, purchase guard, SavedStateHandle for paywall and analytics visibility state.
- `TiffinApp.kt`: Navigation Compose list/detail destinations, full-screen paywall overlay, reusable cards/buttons/tags, lifecycle-aware collection, inset handling and offline illustrations. Navigation retains the kitchen ID in its restored back stack.
- `data/KitchenRepository.kt`: asset I/O and JSON parsing on Dispatchers.IO, strict validation, errors propagated to retryable UI. Empty arrays produce a genuine empty state.
- `data/MembershipRepository.kt`: singleton Preferences DataStore delegate, transactional read/modify/write for launch, dismissal and purchase.
- `data/Models.kt`: immutable models and pure launch/billing rules.
- `Analytics.kt`: one interface and Logcat implementation with exactly four event types. Screen visibility keys survive rotation/restoration; returning to a screen after another screen is a new view. Purchase is logged after a successful durable write.
- `ui/theme/`: centralized black/green colors, typography and shapes.
- `assets/kitchens.json`: 12 fictional but realistic Bengaluru kitchens, each with seven distinct daily menus.
- `MembershipTest.kt`, `KitchenRepositoryTest.kt`: focused rules, concurrent DataStore writes/reopen, and JSON validation tests.

## Assumptions and behavior

A fresh session is creation of a new activity task without saved instance state. Rotation, ordinary foreground resumption and system restoration retain the session UUID. DataStore remembers the UUID and increments the count only when it changes. Force-stop/reopening normally creates a fresh task/session. The third fresh session creates a pending automatic offer; dismissal consumes it. Later sessions do not automatically show it again. Unpaid Subscribe taps always open the offer.

Membership is app-wide, not a paid meal order or kitchen-specific subscription. A purchased member sees a subscribed state for every kitchen. Meal prices are separate from the ₹1 / ₹249 membership simulation.

Purchase success atomically saves the paid flag, purchase timestamp and first renewal timestamp. Paid state is checked before presenting any restored or automatic paywall. Storage initialization errors block the UI with retry rather than assume unpaid status. A paid flag is permanent until app data is cleared/uninstalled; there is no subscription expiry simulation.

First renewal is exactly 24 elapsed hours after the purchase instant, including DST and year boundaries. Display uses the device time zone. The pre-purchase quote is calculated when the offer opens; copy explains that the exact date is set at purchase. The persisted date is shown on detail after purchase. Calendar-month calculation clamps short months using the original renewal anchor; no real billing scheduler runs.

Rapid purchase/dismiss clicks are guarded synchronously by busy state; repository purchase is also idempotent. List navigation checks the current destination/lifecycle and uses launchSingleTop. The paywall is an overlay so it cannot add duplicate navigation entries. No artificial loading delays exist.

Analytics delivery is best effort Logcat, not an exactly-once durable event queue: process termination immediately after commit can lose the purchase log without losing the membership.

## Actual verification status

The build was attempted with the existing wrapper. The first attempt failed writing the user Gradle cache lock due to filesystem restrictions. A project-local cache was prepared and the build retried with:

```sh
GRADLE_USER_HOME="$PWD/.gradle-local" ./gradlew :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon
```

That attempt, including a retry after the tool server restarted, failed before compilation:

```text
Could not create service of type FileLockContentionHandler
java.net.SocketException: Operation not permitted
```

Consequently compilation, unit tests, lint and emulator checks are **not verified**, and **no debug APK was generated**. The local cache is ignored. Run the normal build commands above in an unrestricted local terminal/Android Studio; dependency downloads may be necessary.

## Manual acceptance checklist (not executed)

1. Clear app data; open/force-stop/reopen three times. Only the third fresh launch automatically shows the paywall.
2. Rotate and background/resume on list, detail and paywall; launch count must not increase.
3. Background on a detail screen, kill the background process with `adb shell am kill com.ayaan.myapplication`, and restore via Recents. Verify kitchen, session and paywall restoration.
4. Dismiss the third-launch offer; reopen and verify no automatic fourth-launch offer. Subscribe should still open it.
5. Tap purchase rapidly; verify one purchase event and unchanged timestamps. Force-stop/reopen and verify no paywall.
6. Substitute `[]`, malformed JSON, or remove the asset in a development build; verify empty/error states and retry.
7. Check API 24 and a modern API device, large fonts, landscape and TalkBack.

DataStore and lifecycle-aware flow collection follow the [Android architecture guidance](https://developer.android.com/topic/libraries/architecture/datastore).
