<!-- deep-research: completed 2026-04-24 | v: deep-research/1.7 | scope: widgetssdk/src/main/java/com/glia/widgets/di -->
# DI Layer
> The wiring spine of the SDK — factories, lifecycle watchers, and the GliaCore testability seam

Parent: [CLAUDE.md](../../../../../../../../CLAUDE.md) | [docs/claude-reference.md](../../../../../../../../docs/claude-reference.md)

## Context Loading Order
1. `Dependencies.kt` — Kotlin `object`; orchestration entry point, initialization order, lifecycle watcher registration
2. `ControllerFactory.java` — retained controller semantics; central DI registry for every controller
3. `UseCaseFactory.java` — use case registration; moves in lockstep with `ControllerFactory`

## Where to Look
| Task | File |
|------|------|
| Wire a new Controller | `ControllerFactory.java` |
| Wire a new UseCase | `UseCaseFactory.java` |
| Wire a new Repository | `RepositoryFactory.java` |
| Substitute Core SDK in tests | `Dependencies.kt` — `gliaCore` has `@VisibleForTesting set` |
| Substitute factories in tests | `Dependencies.kt` — `controllerFactory`, `useCaseFactory`, `repositoryFactory`, `schedulers` all expose `@VisibleForTesting set` |
| Understand Activity-top access | `Dependencies.kt` `onAppCreate` — `registerActivityLifecycleCallbacks` calls |
| Add/change the Core SDK wrapper | `GliaCore.kt` (interface), `GliaCoreImpl.kt` (delegates to `Glia.*`) |

## Conventions

**`by lazy` vs `get()` in `Dependencies.kt`**:
- `by lazy` — initialized once on first access, cached for the process lifetime. Used for `activityLauncher`, `engagementLauncher`, `pushNotifications`, `liveObservation`, `secureConversations`. Safe only when the object is stateless or its dependencies are stable after `onAppCreate`.
- `get()` computed property — returns a **new instance on every access**. Used for `entryWidget` (`EntryWidgetImpl`). Caching it externally causes double-parent attachment issues.

**`@VisibleForTesting set`** is the sanctioned test injection seam. `gliaCore`, `controllerFactory`, `useCaseFactory`, `repositoryFactory`, `schedulers` all expose public setters guarded by `@VisibleForTesting`. Tests substitute via direct assignment — there is no DI framework, no `@Rule`, no helper.

**Retained controllers** — `retainedChatController` and `retainedCallController` in `ControllerFactory.java` are instance fields, null-checked and lazily constructed. They survive Activity recreation; no `ViewModel` exists because of them. `destroyChatController()` / `destroyCallController()` call `onDestroy(false)` and null the reference. `destroyControllers()` runs both plus `chatBubbleController` and `messagesNotSeenHandler`.

**The bubble is one controller** — `chatBubbleController` (`ChatBubbleController`, cached in a `private static` field) owns all chat-head business logic and publishes a single `BubbleUiModel` via `StateFlow`. Its hosts — `ChatHeadService`, `ChatHeadLayout`, `ActivityWatcherForChatHead` — are pure renderers that collect `uiState`; only the watcher reports screen lifecycle back, via `onContextEvent`. Never add a second bubble controller or let a host decide visibility for itself.

**`ChatHeadService`'s lifetime is not the overlay bubble's visibility** — the service runs whenever `DecideBubbleRenderTargetUseCase.isOverlayServiceNeeded` (screen-independent: overlay allowed and an engagement to return to, or the unread messages of one that ended with `EndAction.Retain`), and adds or removes its own window as the render target changes. This is why it starts while the app is still foregrounded: API 26+ refuses a background service start, so a service started at `ON_STOP` would be racing the restriction. `ChatBubbleController` re-asserts start/stop on every recompute rather than on a change edge, because `ChatHeadManager` clears `isServiceStarted` when the OS refuses a start — re-asking is the retry. Do not "optimize" that into an edge check.

**Java factories are intentional** — `ControllerFactory.java`, `UseCaseFactory.java`, `RepositoryFactory.java` are Java pseudo-singletons with static fields for selected cached instances (see the `private static` declarations near the top of `UseCaseFactory.java` — a small set of `get*` methods cache via those fields; most `get*` and all `create*` methods return fresh instances). Do not rewrite them to Kotlin objects without coordinating across active feature branches; these files are touched by most feature work.

**Activity watchers share a coordination bus** — every watcher registered in `Dependencies.onAppCreate` extends one of two bases in `base/BaseActivityWatcher.kt`, and which one decides what "current activity" means:
- `BaseActivityStackWatcher` keeps the whole resumed stack and exposes `topActivityObserver: Observable<Activity>`. Used by `ActivityWatcherForChatHead`, `ActivityWatcherForLiveObservation`, `ActivityWatcherForPermissionsRequest`. Note its stack is newest-first, so `topActivityObserver` emits the *oldest* resumed activity — which is what keeps the translucent `CallActivity` sitting over another screen resolving to the screen underneath. It emits nothing when the stack empties, so the bubble learns about the background only from the process `ON_STOP` (`BubbleContextEvent.AppBackgrounded`).
- `BaseSingleActivityWatcher(gliaActivityManager)` tracks only the resumed activity and exposes `resumedActivity: Flowable<WeakReference<Activity>>`, emitting a `WeakReference(null)` on pause so a watcher can react to there being no Glia screen at all. Used by `CallVisualizerActivityWatcher`, `EngagementCompletionActivityWatcher`, `OperatorRequestActivityWatcher`, `UiComponentsActivityWatcher`. It also owns dialog hosting (`showAlertDialogWithStyledContext`) and activity finishing.

Route "top activity" access through one of these — never a static field.

**Initialization is two-phase** — `onAppCreate(application)` must run first (registers watchers, creates factories). `onSdkInit(...)` runs later via `GliaWidgets.init(...)` and has two overloads that are pure wiring: `onSdkInit(config, onComplete, onError)` calls `gliaCore.init` asynchronously and wires `controllerFactory.init()`, `repositoryFactory.initialize()`, `configurationManager.applyConfiguration(config)`, and `localeProvider.setCompanyName(...)` into the success callback (failures are routed to `onError`, never thrown); the deprecated `onSdkInit(config)` calls the synchronous `gliaCore.init(config)` — the SDK counts as initialized as soon as it returns — runs the same wiring inline, and throws `GliaWidgetsException` on failure. `gliaThemeManager.applyJsonConfig(...)` and logging metadata are applied in both paths. Config-to-Core conversion, error-cause mapping, and failure logging live in `GliaCoreImpl.init`, not in `Dependencies`. Properties guarded by `lateinit` (e.g., `controllerFactory`, `useCaseFactory`) throw `UninitializedPropertyAccessException` if accessed before `onAppCreate`.

**`RepositoryFactory` static fields** — `secureConversationsRepository`, `queueRepository`, `fileAttachmentRepository` etc. are `static` in `RepositoryFactory.java`. They survive `destroyControllers()` — repositories are process-global state, controllers are not.

## Anti-Patterns

- **Adding a `by lazy` property to `Dependencies.kt` that depends on `useCaseFactory` or `controllerFactory`** before confirming both `lateinit` fields are initialized — `by lazy` executes on first access, which may be before `onAppCreate`. Move such initialization inside `onAppCreate` or guard access.
- **Adding a retained controller without a matching `destroy*Controller()` method and a call from `destroyControllers()`** — the retention pattern leaks memory without explicit cleanup.
- **Mixing `create*` and `get*` semantics in `UseCaseFactory.java`** — the convention is that a handful of `get*` methods cache via the `private static` fields declared at the top of the class; other `get*` and all `create*` return fresh instances. Caching a stateful new use case accidentally silently shares mutable state across controllers.

## For AI Agents
- Never call `Dependencies.controllerFactory`, `Dependencies.useCaseFactory`, or `Dependencies.repositoryFactory` before `onAppCreate` has been called — they are `lateinit` and will throw `UninitializedPropertyAccessException`.
- Never call `Glia.*` statics directly outside `GliaCoreImpl.kt` — they bypass the `GliaCore` testability seam and break tests that substitute `Dependencies.gliaCore`.
- Never access the current Activity via a static field — route through a registered `ActivityLifecycleCallbacks` watcher.
- When adding to `UseCaseFactory.java`, name new methods with `create*` if they return a fresh instance and `get*` only if you intentionally cache via a new `private static` field — mixing the convention hides shared state.
