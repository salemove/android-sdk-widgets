# GliaWidgets Android SDK — Deep Reference

## Contents

- [Module Dependencies](#module-dependencies)
- [Conventions](#conventions)
- [Anti-Patterns](#anti-patterns)
- [Gotchas](#gotchas)
- [Stack Constraints](#stack-constraints)
- [Workflows and Commands](#workflows-and-commands)
- [Git Intelligence](#git-intelligence)

---

## Module Dependencies

**`ControllerFactory.java` ↔ `UseCaseFactory.java` ↔ `RepositoryFactory.java`**

These three Java files form the manual DI registry. They must change in lockstep whenever a new screen, use case, or repository is introduced. All three remain Java and are annotated `@hide` to exclude from Dokka-generated Javadoc. Evidence: `widgetssdk/src/main/java/com/glia/widgets/di/ControllerFactory.java`, `widgetssdk/src/main/java/com/glia/widgets/di/UseCaseFactory.java`, `widgetssdk/src/main/java/com/glia/widgets/di/RepositoryFactory.java`

**`ControllerFactory` ↔ Activity lifecycle (retained slots)**

`ControllerFactory` holds `retainedChatController` and `retainedCallController` as instance fields. These survive Activity recreation (config changes, screen rotations), which is why no `ViewModel` exists in the project. Other controllers are recreated per screen. Do not introduce `ViewModel` without understanding what the retained slots already provide.

**`Dependencies.onAppCreate` ↔ ActivityLifecycleCallbacks watchers**

Watchers extend one of two bases. `ActivityWatcherForChatHead`, `ActivityWatcherForLiveObservation` and `ActivityWatcherForPermissionsRequest` extend `BaseActivityStackWatcher`, which tracks the whole resumed stack and exposes `topActivityObserver: Observable<Activity>`. `CallVisualizerActivityWatcher`, `EngagementCompletionActivityWatcher`, `OperatorRequestActivityWatcher` and `UiComponentsActivityWatcher` extend `BaseSingleActivityWatcher` and expose `resumedActivity: Flowable<WeakReference<Activity>>` backed by a `PublishProcessor`. Together they are the implicit UI coordination bus — anything needing "top activity" reads from it. Moving watcher registration between `onAppCreate` and `onSdkInit` causes watchers to miss early app lifecycle events or run without config. Evidence: `widgetssdk/src/main/java/com/glia/widgets/base/BaseActivityWatcher.kt`

**Views ↔ `Dependencies.gliaThemeManager.theme`**

Views read the active `UnifiedTheme` directly from `Dependencies.gliaThemeManager.theme?.<screenTheme>`. Theme is a View-layer concern — it never flows through MVP contracts or controllers. Evidence: `widgetssdk/src/main/java/com/glia/widgets/chat/ChatView.kt`

**`DefaultTheme` ↔ `RemoteConfiguration`**

Adding a theme property requires edits to both `DefaultTheme` (the top-level function at `widgetssdk/src/main/java/com/glia/widgets/view/unifiedui/theme/defaulttheme/Base.kt`) AND the corresponding `RemoteConfiguration` data class and its `toUnifiedTheme()` conversion. The `Mergeable<T>` merge semantics — remote wins when non-null, default is fallback — mean that omitting either side yields `null` for that property in all theme configurations. Evidence: `widgetssdk/src/main/java/com/glia/widgets/view/unifiedui/Merge.kt`

**`EngagementRepository.engagementState` ↔ every controller**

`EngagementRepositoryImpl` owns a `BehaviorProcessor<State>` fed by `Glia.on(OmnicoreEvent, …)` callbacks from Core. Every controller and use case subscribes to `engagementState: Flowable<State>`. State hierarchy or naming changes cascade to all subscribers simultaneously.

**`PushNotificationsImpl` ↔ Core SDK events**

`PushNotificationsImpl` intercepts `SECURE_MESSAGING_TYPE` push payloads before Core ever sees them. Core has zero visibility into secure messaging push. Treat this as a hidden interception layer when debugging PN behavior.

**`version.properties` ↔ version bump workflows**

Version is read from `version.properties`, NOT `gradle.properties`. `increment-project-version.yml` bumps it with `saveWidgetsVersion` and opens a bot PR that changes only that file. The timestamp field was deliberately removed from `version.properties` to eliminate a recurring source of conflicts.

**`app/build.gradle` release variant ↔ locally-published SNAPSHOT**

The demo app's release variant does NOT reference `project(':widgetssdk')`. Instead, `preReleaseBuild.dependsOn ':widgetssdk:publishSnapshotPublicationToMavenLocal'` publishes a SNAPSHOT to `~/.m2` and the release variant consumes it. Debug uses the project dependency directly. Release also runs strict R8 with no app keep rules, so the acceptance tests run against a shrunk app like an integrator's. A shrinking crash there points to a missing SDK consumer rule. Do not fix it in `app/proguard-rules.pro`. Evidence: `app/build.gradle`

**`InitializationProvider` ↔ Core SDK's `InitializationProvider`**

`widgetssdk/src/main/AndroidManifest.xml` removes Core's `InitializationProvider` via `tools:node="remove"` and registers Widgets' own provider under the same authority. Widgets' provider EXTENDS Core's (a `@hide` class). `super.onCreate()` runs Core init, then `Dependencies.onAppCreate(application)` + `GliaWidgets.setupRxErrorHandler()`. Both must execute — removing either breaks initialization silently.

---

## Conventions

### Kotlin Style

- All new classes must be written in Kotlin, not Java. Java legacy exists but is not a pattern to copy.
- When modifying an existing Java file for a small, self-contained change, convert it to Kotlin in the same PR if the scope stays manageable. Skip the migration for high-churn Java files (`ControllerFactory.java`, `UseCaseFactory.java`, `RepositoryFactory.java`) — those need coordinated rewrites because feature branches touch them constantly.
- Explicit return types on all functions. Explicit types on class/file-level variables; local variables may use inference.
- `ktlint_official` code style, `import-ordering` disabled, 150-character line max. Evidence: `.editorconfig`
- No detekt. Custom lint rules in `lint_checker/` enforce `UndocumentedApiIssue` at `Severity.ERROR` for undocumented public APIs.
- Suppressed lint rules (project-wide, in `widgetssdk/build.gradle`): `WrongLayoutName`, `LayoutFileNameMatchesClass`, `MatchingViewId`, `RawDimen`, `WrongAnnotationOrder`, `ColorCasing`, `WrongViewIdFormat`, `HardcodedText`.
- No `!!` operator — use safe calls (`?.`) and explicit null handling throughout.

### MVP Pattern

- `BaseController.onDestroy()` (no-arg) is DELIBERATELY unusable for `ChatController` and `CallController` — the override throws `RuntimeException("no op")`. Always call `onDestroy(retain: Boolean)`. `retain=true` detaches view and stops timers but preserves the main `CompositeDisposable`; `retain=false` clears everything. Evidence: `widgetssdk/src/main/java/com/glia/widgets/chat/controller/ChatController.kt`, `widgetssdk/src/main/java/com/glia/widgets/call/CallController.kt`
- Views self-register controllers in their own `setupControllers()` method — Activities do not inject controllers. Pattern: `setController(Dependencies.controllerFactory.chatController); controller.setView(this)`. Evidence: `widgetssdk/src/main/java/com/glia/widgets/chat/ChatView.kt`
- `GliaActivity<T>` is an INTERFACE (not an abstract class) with `val gliaView: T`. Activities both extend `FadeTransitionActivity()` AND implement `GliaActivity<ViewType>`. Evidence: `widgetssdk/src/main/java/com/glia/widgets/base/GliaActivity.kt`, `widgetssdk/src/main/java/com/glia/widgets/chat/ChatActivity.kt`

### Dependency Injection

- `Dependencies` is an `internal object` (Kotlin singleton) with `@JvmStatic` for Java interop. Evidence: `widgetssdk/src/main/java/com/glia/widgets/di/Dependencies.kt`
- Use `by lazy` for properties not instantiated until `onSdkInit` (e.g., `activityLauncher`, `engagementLauncher`, `pushNotifications`, `liveObservation`, `secureConversations`).
- `entryWidget` is a computed `get()` property — NOT `by lazy` — returning a fresh `EntryWidgetImpl` on every call. Caching it externally causes double-parent attachment issues.
- `@VisibleForTesting set` on `gliaCore`, `controllerFactory`, `useCaseFactory`, `repositoryFactory`, and `schedulers` is the ONLY supported test injection seam — no DI framework, no test rule, no setup utility.
- `ControllerFactory`, `UseCaseFactory`, `RepositoryFactory` remain Java with `@hide` Javadoc to exclude them from the public API surface.

### UseCase Conventions

- Either a plain Kotlin class (no interface) or an `interface` + `Impl` pair. The `Impl` suffix is used only when an interface exists for testability.
- All use cases expose `operator fun invoke(...)`, callable like functions. Evidence: `widgetssdk/src/main/java/com/glia/widgets/engagement/domain/EndEngagementUseCase.kt`

### RxJava 3

- Controllers use SEGREGATED `CompositeDisposable`s: `disposable` (main, long-lived), `mediaUpgradeDisposable` (cleared on pause), `connectionDisposable` (cleared on pause). Evidence: `widgetssdk/src/main/java/com/glia/widgets/call/CallController.kt`, `widgetssdk/src/main/java/com/glia/widgets/chat/controller/ChatController.kt`
- Subscriptions added via `disposable.add(...)` or `.also(disposable::add)` — both styles coexist, no enforced preference.
- Tests that use `AndroidSchedulers.mainThread()` must set both `RxAndroidPlugins.setInitMainThreadSchedulerHandler { Schedulers.trampoline() }` and `RxAndroidPlugins.setMainThreadSchedulerHandler { Schedulers.trampoline() }` in `@Before`, and call `RxAndroidPlugins.reset()` in `@After`. No shared rule. Evidence: `widgetssdk/src/test/java/com/glia/widgets/chat/ChatManagerTest.kt`
- The init handler alone is not enough. Robolectric reuses one sandbox across test classes in a Gradle worker. If an earlier test (such as `CallActivityTest`) already loaded `AndroidSchedulers`, the init handler does nothing and streams run on the real main looper. The symptom is a latch timeout or "wanted but not invoked" that fails only in a full-suite run.
- Always provide error handlers in `.subscribe()` — bare lambda subscriptions that swallow errors are forbidden.
- The chat bubble is the only coroutine user: `ChatBubbleController` publishes one `StateFlow<BubbleUiModel>`, and `ChatHeadService`, `ChatHeadLayout` and `ActivityWatcherForChatHead` collect it. Its inputs are still RxJava streams. Other features stay on RxJava. Evidence: `widgetssdk/src/main/java/com/glia/widgets/internal/chathead/ChatBubbleController.kt`

### Dual Logging Channels

Both channels are required when logging on public API paths:

- `Logger` (internal, `widgetssdk/src/main/java/com/glia/widgets/helper/Logger.kt`): operational debug/info/warn/error. Debug builds route to `android.util.Log` and return early to avoid double-logging through `LoggingAdapter`. Release dispatches to Core-injected `ClientLoggerAdapter`.
- `GliaLogger` (telemetry_lib): structured product analytics using typed `LogEvents.*` constants. Exposes `logMethodUse`, `logDeprecatedApiUse`.
- TAG convention: `internal val Any.TAG: String get() = javaClass.simpleName` extension property. Java classes define `TAG` manually as a constant. Evidence: `widgetssdk/src/main/java/com/glia/widgets/helper/Logger.kt`

### Theme System

- `Mergeable<T>` with `infix fun merge`: `defaultTheme merge remoteTheme` — the `other` (remote) operand always wins when non-null. Evidence: `widgetssdk/src/main/java/com/glia/widgets/view/unifiedui/Merge.kt`
- `DefaultTheme` in `defaulttheme/` is a TOP-LEVEL FUNCTION (not a class or companion object), annotated with `@file:Suppress("FunctionName")` because its name starts with a capital letter. Evidence: `widgetssdk/src/main/java/com/glia/widgets/view/unifiedui/theme/defaulttheme/Base.kt`
- Views apply theme via extension functions in `UnifiedUiExtensions.kt` (`applyColorTheme`, `applyLayerTheme`, `applyButtonTheme`, `applyTextTheme`). Theme access goes directly through `Dependencies.gliaThemeManager` — not through contracts.
- All hardcoded colors and dimensions are forbidden — use theme system and resources.

### Locale and Strings

- All UI strings are wrapped in `LocaleString(@StringRes stringKey: Int, vararg values: StringKeyPair)`. `LocaleProvider` resolves at runtime and emits on locale change.
- View extension functions (`TextView.setLocaleText`, `setLocaleHint`, `View.setLocaleContentDescription`, `setAccessibilityHint`) register LIVE listeners — they update automatically on locale change.
- All SDK string resource names are prefixed `glia_`. `new_strings.xml` provides backward-compatible aliases mapping old public-facing names to current `glia_*` names. Evidence: `widgetssdk/src/main/res/values/new_strings.xml`

### Testing

- Mockito-Kotlin (`org.mockito.kotlin.mock`, `whenever`, `verify`, `argumentCaptor`) is used in older controller tests. MockK (`io.mockk`, `@MockK`, `every {}`) is used in newer Kotlin-first tests. Both coexist intentionally.
- Test function names use backticks.
- Assertions use `junit.framework.TestCase.assert*` — not AssertJ or Hamcrest.
- Snapshot tests extend `SnapshotTest` (open base class), implement `Snapshot*` interfaces. Paparazzi rule name uses underscore prefix: `_paparazzi`. Defaults: `PIXEL_4A`, `"ThemeOverlay_Glia_Chat_Material"`, max pixel diff `0.001`. Evidence: `widgetssdk/src/testSnapshot/java/com/glia/widgets/SnapshotTest.kt`

### Package Organization

- Feature-based top-level packages: `chat/`, `call/`, `engagement/`, `entrywidget/`, etc.
- Sub-layers within each feature: `domain/` (use cases), `data/` (repositories, sources), `model/` (data types), `controller/` (when multiple controllers exist), `adapter/` (RecyclerView adapters).
- Cross-cutting concerns live in `internal/`.
- `com.glia.widgets.internal.*` uses Kotlin `internal` visibility — invisible at the language level to integrators. No ProGuard keep rules needed.

### Thread Safety

- `@Volatile` for state fields accessed from multiple threads (e.g., `isChatViewPaused`, `chatState`, `callState`). Evidence: `widgetssdk/src/main/java/com/glia/widgets/chat/controller/ChatController.kt`
- View detach uses `synchronized(this) { view = null }` (bare `synchronized` block, NOT `@Synchronized` annotation).

### Accessibility

- Content descriptions are mandatory on all interactive and meaningful views. TalkBack support is required — not optional polish.
- Use `View.setLocaleContentDescription` and `setAccessibilityHint` (live listener variants) — not one-shot assignments. Evidence: `widgetssdk/src/main/java/com/glia/widgets/helper/ViewExtensions.kt`

---

## Anti-Patterns

1. **Never add a singleton class.** Use the `Dependencies` object. `GliaWidgets` and `Dependencies` are the only sanctioned Kotlin `object` singletons. Java `*Factory` static fields are grandfathered.

2. **Never add a public app-create entry point to `GliaWidgets`.** `InitializationProvider` already invokes the initialization path before `Application.onCreate()`; a second public entry re-runs setup and risks double-init side effects. The deprecated `GliaWidgets.onAppCreate()` was removed in MOB-5542 for exactly this reason. Evidence: `widgetssdk/src/main/java/com/glia/widgets/InitializationProvider.kt`

3. **Never store Activity, Fragment, or View in static fields outside `ControllerFactory`'s retained slots.** Memory leaks. Use the `resumedActivity: Flowable<WeakReference<Activity>>` surface exposed by the registered `ActivityLifecycleCallbacks` watchers.

4. **Never run the `dokkaHtml` Gradle task.** Dokka V2 is used in this project; the task `dokkaGeneratePublicationJavadoc` is what Maven publishing is wired to. Evidence: `widgetssdk/build.gradle`

5. **Never add a theme property to only one of `DefaultTheme` or `RemoteConfiguration`.** The `Mergeable<T>` merge requires both sides. Missing either yields `null` for that property at runtime with no error.

6. **Never reference `project(':widgetssdk')` in the demo app's release variant.** The release variant consumes a locally-published SNAPSHOT via `preReleaseBuild.dependsOn ':widgetssdk:publishSnapshotPublicationToMavenLocal'`. Evidence: `app/build.gradle`

7. **Never add Paparazzi to the default `buildTypes` block.** It is scoped to the `snapshot` build type specifically to isolate Kotlin classpath injection. Evidence: `widgetssdk/build.gradle`

8. **Never put version numbers in `gradle.properties`.** `version.properties` is the single source of truth. The GitHub Actions workflows read it from that file and bump it with the `saveWidgetsVersion` Gradle task.

9. **Never commit Paparazzi snapshot PNGs without Git LFS.** `.gitattributes` routes `widgetssdk/src/test/snapshots/**/*.png` through LFS. Always verify LFS is initialized (`git lfs install`) before working on snapshot tests.

10. **Never assume Firebase Messaging is transitively available to integrators.** The SDK declares `implementation` on `firebase-messaging`, but the published POM strips this dependency via `excludeOptionalDependencies`. Integrators must declare their own Firebase Messaging dependency and proxy push payloads through `PushNotifications.onNewMessage()`.

11. **Never systematically migrate all Mockito tests to MockK.** Both coexist intentionally. Opportunistic migration during feature work is fine; a dedicated migration sweep is not planned.

12. **Never introduce `ViewModel`.** Retained controller slots in `ControllerFactory` already handle config-change survival for `ChatController` and `CallController`.

13. **Never call the no-arg `onDestroy()` on `ChatController` or `CallController`.** The override throws `RuntimeException("no op")` intentionally. Call `onDestroy(retain: Boolean)`. Evidence: `widgetssdk/src/main/java/com/glia/widgets/chat/controller/ChatController.kt`

14. **Never define a TAG constant in a Kotlin companion object.** The `internal val Any.TAG` extension property is the convention. Evidence: `widgetssdk/src/main/java/com/glia/widgets/helper/Logger.kt`

15. **Never use the `snapshot` build type with `includeBuild` composite for local Core SDK.** Composite build does not support custom build types. Run `./gradlew widgetssdk:publishCoreSdkToLocalMaven` first, then run snapshot tasks.

16. **Never upgrade `jackson-core` beyond the force-pinned version.** `com.fasterxml.jackson.core:jackson-core` is forced to `2.15.3` project-wide via `resolutionStrategy { force ... }` in root `build.gradle` to work around a Dokka CVE. Upgrading to "fix" a Snyk alert breaks Dokka generation. Evidence: `build.gradle` (root)

17. **Never use `android.util.Log` directly.** Use the internal `Logger` object for operational logging. Evidence: `widgetssdk/src/main/java/com/glia/widgets/helper/Logger.kt`

18. **Never log PII.** No user input, operator names, message content, or any personally identifiable data may appear in any log channel.

19. **Never add a value to the public `GliaWidgetsException.Cause` enum when Core adds a new `GliaException.Cause`.** The public enum is an API commitment. Map the new cause to the closest existing one and put the detail in the message, as `ALREADY_AUTHENTICATED` maps to `INVALID_INPUT`. Evidence: `widgetssdk/src/main/java/com/glia/widgets/GliaWidgetsException.kt`, `widgetssdk/src/main/java/com/glia/widgets/di/GliaCoreImpl.kt` (`toInitializationError`)

20. **Never recreate a type that Core removed.** Adapt Widgets to the new Core API instead. When Core removed `SendMessagePayload`, Widgets moved to the per-type `Chat` and `SecureConversations` send methods (commit `02932664`). The internal `OutgoingMessage` serves that new flow and is not a copy of the old payload. Evidence: `widgetssdk/src/main/java/com/glia/widgets/chat/model/OutgoingMessage.kt`

---

## Gotchas

**ContentProvider auto-init ordering is rigid.** `InitializationProvider.onCreate` has already registered lifecycle watchers before the integrator calls `GliaWidgets.init()`. Moving initialization work between `Dependencies.onAppCreate` (called from the provider) and `Dependencies.onSdkInit` (called from `init()`) causes watchers to miss early app lifecycle events or to run without applied configuration.

**Retained controllers survive Activity recreation with full state.** `ChatController` and `CallController` state — timers, subscriptions, chat history position, media upgrade state — must remain valid after `onDestroy(retain=true)`. Clearing too aggressively during `retain=true` loses in-progress state across rotation; not clearing on `retain=false` leaks memory.

**`destroyControllers()` does NOT reset repositories.** `SecureConversationsRepository`, `QueueRepository`, and `FileAttachmentRepository` are process-global static singletons in `RepositoryFactory`. They persist across controller teardown. Stale repository state can resurface on the next engagement session.

**Snapshot build type cannot use `includeBuild` composite for local Core SDK.** When iterating against an unreleased local Core SDK, run `./gradlew widgetssdk:publishCoreSdkToLocalMaven` first, then run any snapshot tasks.

**`EntryWidget.getView(context)` returns a fresh instance every call.** `Dependencies.entryWidget` is a computed `get()` property, not `by lazy`. Caching the returned view externally causes double-parent attachment exceptions.

**Snapshot-variant test tasks only exist when `testBuildType=snapshot`.** AGP 9 registers unit-test components solely for `android.testBuildType` (default `debug`), so `testSnapshotUnitTest`/`verifyPaparazziSnapshot` are absent on a plain checkout. Use `./gradlew widgetssdk:test` for unit tests and the `./gradlew widgetssdk:verifySnapshots` / `recordSnapshots` wrappers for snapshot tests — they run a nested build with `-PtestBuildType=snapshot`. Unit tests stay out of the snapshot variant via `test.java.srcDirs = []` **and** `test.kotlin.srcDirs = []` (clearing only `java` is a no-op under AGP 9 built-in Kotlin), with sources re-added only to `testDebug`/`testRelease`.

**Secure Conversations ↔ Live engagement transitions are a known regression area.** The bidirectional transition (GVA→SC and an SC becoming real-time) has produced multiple regressions: SC banner lingering after an SC becoming real-time, pre-engagement hint persisting after an SC becoming real-time. Regression-test both directions on any change touching `SecureConversationsRepository`, `EngagementRepository` state transitions, or the SC ↔ live chat path.

**Auth + engagement-end lifecycle boundary is fragile.** A fix for "engagement end during de-authentication" was deliberately reverted (commit `bdcf1895`). A flag was added separately to suppress the push notification permission dialog during authentication flow. Any change touching auth state, engagement end, or push notification permission timing in the same commit should be treated with heightened caution.

**Gradle sync auto-installs Git hooks and requires local tooling.** `scripts/setup-git-hooks.sh` runs on every Gradle sync. It requires `gitleaks`, `trufflehog`, and `git-lfs`. Set `ANDROID_WIDGETS_SDK_SKIP_GIT_HOOKS=true` to bypass. Auto-bypassed on CI, where `CI=true`.

**`LocaleString` view extensions register live listeners, not one-shot setters.** Calling `setLocaleText(R.string.glia_foo)` on a `TextView` registers a listener that re-resolves on every locale change. Directly assigning `text = getString(R.string.glia_foo)` does not update on locale change.

**`new_strings.xml` is a backward-compat alias layer, not a file of new strings.** The file name is misleading. It maps old public string resource names to current `glia_`-prefixed names. New strings go in `strings.xml`. Evidence: `widgetssdk/src/main/res/values/new_strings.xml`

**`Logger` routes to `android.util.Log` ONLY when `BuildConfig.DEBUG` is true.** In a release SDK loaded inside a non-debug integrator app, logs go through `LoggingAdapter` (Core-injected `ClientLoggerAdapter`).

**`GliaActivity<T>` is an interface, not an abstract class.** Activities simultaneously extend `FadeTransitionActivity` AND implement `GliaActivity<ViewType>`. Do not refactor to a base class hierarchy — conflicts with single-inheritance and `FadeTransitionActivity`'s transition logic.

**`PushNotificationsImpl` intercepts `SECURE_MESSAGING_TYPE` before Core sees it.** When debugging why Core does not process a particular push payload, check `PushNotificationsImpl` first.

**Telemetry is initialized inside Core SDK via `InitializationProvider`.** There is no `TelemetryHelper.init` call in Widgets — removed as redundant after telemetry init moved to Core.

**The SDK has no API key (MOB-5625).** `SiteApiKey` and `AuthorizationMethod` were removed. Core creates the visitor from the site ID and signs site requests with the visitor token, so `GliaWidgetsConfig` needs only site ID, region and context. Do not reintroduce a key/secret.

**The `use_overlay` bubble flag is deprecated and was reverted once.** The "display inside app" bubble behavior using `use_overlay` was reverted. Current flags: `enableBubbleOutsideApp` and `enableBubbleInsideApp`. Never propose reinstating `use_overlay`.

**Rebasing a branch without re-recording Paparazzi snapshots is a recurring mistake.** After any rebase that touches layout, theme, or resource files, run `./gradlew widgetssdk:recordSnapshots` before pushing.

**`@Parcelize` silently no-ops if the kotlin-parcelize compiler artifact is missing from `kotlinCompilerPluginClasspath`.** Under AGP 9 built-in Kotlin, the standalone `org.jetbrains.kotlin.plugin.parcelize` Gradle plugin alone is not enough — the Kotlin compiler classpath stays empty and `@Parcelize`-annotated classes fail with "Class is not abstract and does not implement abstract members" at compile time. The fix is to declare both the runtime (`implementation libs.kotlin.parcelize.runtime`) and the compiler (`kotlinCompilerPluginClasspath "org.jetbrains.kotlin:kotlin-parcelize-compiler:<kotlinVersion>"`) explicitly in `widgetssdk/build.gradle`.

**The chat bubble position is a shared fraction, mapped to pixels only where bounds are known.** `ChatBubbleController.bubblePosition` stores a `BubblePosition` as fractions of the host's draggable range, and each host writes it on drag release. Only `ChatHeadLayout.onSizeChanged` and `ChatHeadService.addWindowIfAbsent` (just before `WindowManager.addView`) map it to pixels, so never position the bubble from a lifecycle callback or at construction. Fractions survive rotation, so the bubble needs no save/restore or orientation guard. Evidence: `widgetssdk/src/main/java/com/glia/widgets/internal/chathead/BubblePosition.kt`

**Moving from a Core `RequestCallback` to `onSuccess`/`onFailure` lambdas can drop code.** The old callback ran some code for both results. That code must now run in both lambdas, so put it in a named private method and call it from each. Example: `AuthenticationManager.authenticate` calls `reportAuthenticationAttempt()` (which calls `pushClickHandlerController.onAuthenticationAttempt()`) on success and on failure. Evidence: `widgetssdk/src/main/java/com/glia/widgets/internal/authentication/AuthenticationManager.kt`

---

## Stack Constraints

### Version Pins With Rationale

All of the following pins have WHY comments in `gradle/libs.versions.toml` and must not be changed without resolving the underlying issue:

- `core-ktx 1.18.0` — version 1.19.0 hard-requires `compileSdk 37`, which the SDK module (`compileSdk 36`) does not use.
- `lifecycle-process 2.10.0` — 2.11.0 itself needs only `compileSdk 34`, but lifecycle artifacts align to one version: pinning 2.11.0 moves a Compose integrator's `lifecycle-runtime-compose` / `lifecycle-viewmodel-compose` to 2.11.0, which need `compileSdk 37` and AGP 9.1.0. Core SDK 4.0.6 pins 2.10.0 for the same reason.
- `dokka 2.2.0` — Kotlin and Dokka must share the same minor version (project is on Kotlin 2.2.21).
- `paparazzi 2.0.0-alpha05` — older-than-alpha04 versions reference `BaseExtension`, which AGP 9 removed; alpha05 is still built against its own bundled Kotlin compiler (unrelated to the project's Kotlin pin) and only raises its internal Gradle requirement to 9.3.1. Keep the HTML-test-reports workaround in `widgetssdk/build.gradle` regardless of Paparazzi version.
- `coil 3.3.0` — 3.4.0 pulls `kotlin-stdlib` 2.3.10, raising the integrator's minimum Kotlin to 2.2.0; 3.5.0 ships Kotlin 2.4.0 metadata, unreadable by the project's Kotlin 2.2.21 compiler.
- `leakcanary 3.0-alpha-8` — 3.0-alpha-9 ships an `<adaptive-icon>` resource requiring `sdk 26`, which breaks AAPT resource linking at this project's `minSdk 24`.

Prove a version change with a real build, not release notes. Run, for example, `./gradlew :app:assembleDebug` and `./gradlew :widgetssdk:checkDebugAarMetadata --rerun-tasks`. Capture the exit code with `cmd > log 2>&1; echo $?`, because piping into `tail` hides a failure.

### Forced Resolution Rules

- `com.fasterxml.jackson.core:jackson-core:2.15.3` is forced project-wide via `resolutionStrategy` in root `build.gradle`. Reason: Dokka CVE workaround. Do not remove or change this pin to address Snyk alerts — it will break `dokkaGeneratePublicationJavadoc`.
- `lint-api` version must equal AGP version plus the 23.0.0 offset (AGP 9.3.0 → lint-api 32.3.0). The custom `lint_checker/` module breaks silently on version mismatch.

### Packaging Quirks

- MockK introduces duplicate `META-INF/LICENSE` files. An explicit `merges` rule in the `packaging` block resolves this — do not remove it. (The DSL name is `packaging`, not the deprecated `packagingOptions`, after AGP 9 migration.)
- Unit tests require `org.json:json` to fill gaps in Robolectric's stub coverage of Android JSON APIs.

### Build Type and Variant Behavior

- Core SDK is declared per build type as `implementation` (not `api`) — `releaseImplementation`, `debugImplementation`, `snapshotImplementation` — so it stays off the integrator's compile classpath while remaining a transitive runtime dependency (MOB-4245). The `snapshot` build type cannot use `includeBuild` composite for local Core SDK substitution.
- Firebase BOM and `firebase-messaging` are declared as `implementation` in the SDK module but stripped from the published POM via `excludeOptionalDependencies`.
- Demo app targets `compileSdk 37`; SDK module targets `compileSdk 36`.
- Paparazzi is applied only inside the `snapshot buildTypes` block — non-standard placement, intentional.
- AGP 9 uses **built-in Kotlin** (no `org.jetbrains.kotlin.android` plugin applied anywhere). The parcelize Gradle plugin alone does not register the compiler plugin under built-in Kotlin, so `widgetssdk/build.gradle` adds `kotlinCompilerPluginClasspath "org.jetbrains.kotlin:kotlin-parcelize-compiler:<kotlinVersion>"` and an `implementation` on `kotlin-parcelize-runtime` explicitly. Removing either makes `@Parcelize` silently stop generating Parcelable implementations.
- Paparazzi is incompatible with Gradle 9's HTML test reports (cashapp/paparazzi#2111). `widgetssdk/build.gradle` disables `reports.html.required` on every `Test` task as the documented workaround. Do not remove it until a higher Paparazzi release fixes the upstream bug.
- AGP 9.3.0 hard-requires Gradle 9.5.0+; the wrapper is pinned to 9.6.1.
- Gradle parallel execution is disabled. Modules are not guaranteed to be fully decoupled.
- `resolutionStrategy.cacheChangingModulesFor 0, 'seconds'` forces a remote re-fetch of every `-SNAPSHOT` dependency on each build. Do not "optimize" this away.

### JVM Configuration

- Java 17 toolchain (Gradle toolchain API).
- JVM unit test heap: `-Xmx4g`.
- `android.enableBuildConfigAsBytecode=true`.

---

## Workflows and Commands

### Common Gradle Tasks

```
./gradlew widgetssdk:test                                       # Unit tests (testDebug + testRelease)
./gradlew widgetssdk:recordSnapshots                            # Record/update Paparazzi snapshots
./gradlew widgetssdk:verifySnapshots                            # Verify against stored snapshots
./gradlew widgetssdk:lintDebug                                  # Lint SDK (includes custom lint_checker rules)
./gradlew ktlintCheck                                           # KtLint check
./gradlew ktlintFormat                                          # KtLint format + auto-fix
./gradlew dokkaGeneratePublicationJavadoc                       # Dokka V2 Javadoc JAR (wired into Maven publishing)
./gradlew -q printCurrentVersionName                            # Print current version string
./gradlew saveWidgetsVersion --type=patch|minor|major           # Bump version in version.properties
./gradlew saveCoreSdkVersion --sdkVersion=X.Y.Z                 # Update Core SDK version reference
./gradlew widgetssdk:publishSnapshotPublicationToMavenLocal     # Publish SNAPSHOT to ~/.m2
./gradlew widgetssdk:publishCoreSdkToLocalMaven                 # Publish local Core SDK to ~/.m2 (required before snapshot tasks with direct Core)
./gradlew clean widgetssdk:publishMavenPublicationToMavenCentralRepository  # Release publish (CI only)
```

### Local Core SDK Substitution

When iterating against an unreleased local Core SDK:

1. Add `dependency.coreSdk.useDirect=true` to `local.properties` (overrides `CORE_SDK_USE_DIRECT` environment variable).
2. Optionally set `dependency.coreSdk.path=<absolute path>` (defaults to `../android-sdk`).
3. Only the debug build uses the local Core. Gradle swaps it in through a composite build (`includeBuild` in `settings.gradle`). The release build always uses the released Core pin (`dependency.coreSdk.version` in `version.properties`). The test app's release build uses the same pin, because it takes the SDK SNAPSHOT from mavenLocal, which is the SDK's release variant.
4. For snapshot build type (Paparazzi tests): run `./gradlew widgetssdk:publishCoreSdkToLocalMaven` FIRST, then any snapshot tasks. The snapshot build type does not support `includeBuild`.

With `useDirect=true`, Widgets compiles against the Core working tree (`../android-sdk` by default), so it follows whatever branch that checkout is on. To see what a released Core version really exposes, inspect its cached AAR under `~/.gradle/caches/modules-2/files-2.1/com.glia/android-sdk/<version>/`. Unzip `classes.jar` from it and run `javap` on the class.

### Demo App Environment Variables

Set in `local.properties` or as environment variables:

- Required: `GLIA_REGION` (default: `beta`), `GLIA_SITE_ID`, `GLIA_QUEUE_ID`
- `GLIA_REGION`: `us` and `eu` pick the predefined regions. Any other value, such as `beta` or a custom domain, becomes `Region.Custom(value)`.
- `GLIA_HUB_URL`: read by the `test-app` skill, not by the app.
- Saved app settings win over these values, so clear the app data after changing them. See the `test-app` skill.
- Optional: `GLIA_JWT`, `FIREBASE_PROJECT_ID`, `FIREBASE_API_KEY`, `FIREBASE_APP_ID`, `FIREBASE_APP_ID_DEBUG`

### Git Hooks

Hooks live in `.git-hooks/` and are installed on every Gradle sync via `scripts/setup-git-hooks.sh`:

- `pre-commit` — runs `gitleaks` and `trufflehog` for secret scanning. Delegates to `$HOME/.git-hooks/pre-commit` if present.
- `pre-push` — enforces `git-lfs`.
- Bypass: set `ANDROID_WIDGETS_SDK_SKIP_GIT_HOOKS=true`. Auto-bypassed on CI, where `CI=true`.
- Install required tools: `brew install gitleaks trufflehog git-lfs`

### Branch Strategy

- `master` — release branch. Tagged on each release.
- `development` — integration branch. All PRs target `development`.
- Snyk bot opens PRs against `master`; a GitHub Actions workflow silently retargets them to `development`.

### CI Pipeline

CI and releases run on GitHub Actions. The workflows replaced the Bitrise ones in November 2026 (commit 59dfb94c).

- `ci.yml` runs on every PR and every push to `development`. It runs lint, Dokka, unit tests, `verifySnapshots` and the integrator requirements scan. It builds the `integrator-compat` template app on dependency changes, on PRs to `master` or `release/**`, and on every push to `development` (see the [integrator-requirements skill](../.claude/skills/integrator-requirements/SKILL.md)). On a push to `development` it also uploads the release test app to BrowserStack and keeps its APK and R8 mapping for 14 days.
- `deployment.yml` publishes a release to Maven Central. Start it by hand on `master`. It waits for approval in the `release` environment, then tags, creates the GitHub release and bumps the patch version.
- `increment-project-version.yml` opens a PR that bumps `version.properties`.
- `set-core-sdk-version.yml` and `set-telemetry-version.yml` open dependency PRs. The Core SDK and Telemetry repos start them after each release.
- `post-release.yml` asks the Cortex banking app and the Flutter, Ionic and React Native wrappers to bump the Widgets SDK. Start it by hand once the release is on Maven Central.
- `gitleaks-scan.yml` scans for secrets. `auto-set-snyk-bot-pr-target.yml` retargets Snyk PRs.

Maven Central signing: `deployment.yml` sets `ORG_GRADLE_PROJECT_signAllPublications=true` in its publish step. It is not in any Gradle file.

### Reading test app crashes from BrowserStack

R8 shrinks and obfuscates the release test app, and BrowserStack cannot decode its stack traces. Decode them by hand:

1. The acceptance tests run the latest BrowserStack upload with custom id `WidgetsSdkAndroidTestApp`. The `test-app` job in `.github/workflows/ci.yml` builds and uploads it on every push to `development`.
2. The release `versionName` is `1.0-<first 8 characters of the commit SHA>`. BrowserStack should show it as `app_version` in the session details (`GET /app-automate/sessions/<id>.json`). Check that field, because this is not confirmed yet.
3. Find the CI run: `gh run list --workflow ci.yml --commit $(git rev-parse <sha>)`. The `--commit` filter needs the full SHA and returns nothing for the short one.
4. Download the mapping: `gh run download <run-id> -n widgets-test-app-release-mapping`. CI keeps it for 14 days.
5. Decode the trace: `$ANDROID_HOME/cmdline-tools/latest/bin/retrace mapping.txt stacktrace.txt`.
6. A crash caused by shrinking means the SDK is missing a consumer rule. Fix `widgetssdk/consumer-rules.pro` after review (see `widgetssdk/CLAUDE.md`), not `app/proguard-rules.pro`.

---

## Git Intelligence

### Hotspot Files

- `widgetssdk/src/main/java/com/glia/widgets/di/ControllerFactory.java` — manual DI registry for every controller in the SDK. Touched by every new screen, controller, or major use case change. Still Java and not being migrated soon. Expect merge conflicts on feature branches that add screens.

- `widgetssdk/src/main/java/com/glia/widgets/di/UseCaseFactory.java` — moves in lockstep with `ControllerFactory.java`. Every new use case registration lands here. Same Java-retention caveat.

- `widgetssdk/src/main/java/com/glia/widgets/chat/controller/ChatController.kt` — convergence point for SC ↔ live chat transitions, media upgrade logic, read tracking, and telemetry. Java→Kotlin migration history; accumulates targeted fixes for chat-related edge cases.

### Recurring Fix Patterns

- **Accessibility sweeps follow feature work.** Features ship, then a follow-up commit adds TalkBack hints, content descriptions, and accessibility roles. Most recent wave covered chat bubble, dialog buttons, survey titles, attachment popup. Treat accessibility as a mandatory second pass for every UI change.

- **Push notification layers accumulate regressions.** PN functionality was built incrementally (initial → transcript-from-PN → secure-messaging PN → visitor ID in auth → permissions → dialog simplification). Each layer introduced regressions. The auth/engagement/PN triangle is the highest-risk area.

- **Snapshot updates after rebase are a recurring commit pattern.** Before pushing any rebase, run `./gradlew widgetssdk:recordSnapshots` and include resulting PNG changes.

### Architectural Decisions — Never Revert

- **`use_overlay` flag deprecation** — the "display bubble inside app" behavior was reverted once. Replacement flags are `enableBubbleOutsideApp` and `enableBubbleInsideApp`. Never propose reinstating `use_overlay`.

- **"Fix engagement end during de-authentication" revert** — the auth/engagement lifecycle interaction at de-authentication is genuinely fragile. Any proposed fix requires careful isolation and regression testing of both auth and engagement-end paths simultaneously.

- **Telemetry initialization moved to Core SDK** — `TelemetryHelper.init` was removed from Widgets as a no-op after Core SDK took over telemetry initialization in `InitializationProvider`. Do not add it back.

- **Service Credential API key removed (MOB-5625)** — `SiteApiKey` and `AuthorizationMethod` are gone; do not add a key/secret back.

- **`version.properties` timestamp field removal** — removed specifically to prevent bot-authored version-bump PRs from conflicting with developer PRs. Do not add any auto-generated or timestamp-based field back.

- **`resolutionStrategy.cacheChangingModulesFor 0, 'seconds'`** — forces SNAPSHOT re-fetch on every build. Do not add a caching duration to "optimize" CI build times.

- **Snapshot PNGs routed through Git LFS** — binary PNG blobs committed to the regular object store caused a repo repair commit. The `.gitattributes` LFS routing for `widgetssdk/src/test/snapshots/**/*.png` is mandatory.
