<!-- deep-research: completed 2026-04-24 | v: deep-research/1.7 | generator: glia/deep-research -->
# GliaWidgets Android SDK
> Drop-in AAR (`com.glia:android-widgets`) providing chat, audio/video call, secure conversations, call visualizer, entry widget, and survey UI — layered on top of Glia Core SDK.

## Architecture

```
Integrator App
  -> GliaWidgets.init(GliaWidgetsConfig, OnComplete, OnError) -> Dependencies.onSdkInit()
  -> GliaWidgets.getEngagementLauncher(queueId)
EngagementLauncher -> ActivityLauncherImpl -> ChatActivity | CallActivity | MessageCenterActivity | ...
Activities inflate Views (ChatView, CallView, ...) which self-wire Controllers via Dependencies.controllerFactory
Controllers -> UseCases (operator fun invoke()) -> EngagementRepository (BehaviorProcessor<State>)
  -> GliaCore interface -> Glia.* (Core SDK — all networking, auth, data)
```

MVP pattern: View + Controller + Contract interfaces. `ChatController` and `CallController` are retained across Activity recreation via `ControllerFactory` (not ViewModel). DI is a single `Dependencies` Kotlin object — no Dagger/Hilt.

## Platform Services

> Read by Glia's engineering knowledge base and review bots. Update it when a
> dependency is added or removed.

This SDK reaches no Glia backend service directly — all networking, auth and
data flow through the Core SDK. The Glia libraries it embeds:

| Library | Role |
|---------|------|
| `android-sdk` | GliaCoreSDK — the only layer that talks to the platform |
| `android-telemetry` | GliaLogger / GliaTracer (see For AI Agents) |

## Context Loading Order

1. `.claude/CLAUDE.md` — authoritative rules: logging, PII, MVP cleanup, no singletons, theme mandate
2. `widgetssdk/src/main/java/com/glia/widgets/GliaWidgets.kt` — public API surface, init chain, engagement launcher
3. `widgetssdk/src/main/java/com/glia/widgets/di/Dependencies.kt` — full DI container, init order, mock seams
4. `widgetssdk/src/main/java/com/glia/widgets/InitializationProvider.kt` — ContentProvider auto-init; why integrators call nothing manually
5. `widgetssdk/src/main/java/com/glia/widgets/engagement/States.kt` — sealed state machine that is the single source of truth for all engagement state
6. `widgetssdk/src/main/java/com/glia/widgets/view/unifiedui/` — three-stage theme pipeline; required reading before any UI change
7. `gradle/libs.versions.toml` — version pins with rationale comments

## Where to Look

| Task | Location |
|------|----------|
| Public API changes | `GliaWidgets.kt`, `GliaWidgetsConfig.kt` |
| Add/change DI wiring | `di/Dependencies.kt` → see [di/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/di/CLAUDE.md) |
| Chat or secure conversations | `chat/` → see [chat/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/chat/CLAUDE.md) |
| Engagement state machine | `engagement/` → see [engagement/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/engagement/CLAUDE.md) |
| Theme / styling, theming a new view | `view/unifiedui/` → see [unifiedui/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/view/unifiedui/CLAUDE.md); attribute composition in `helper/GliaThemeOverlays.kt` |
| Snapshot (UI) tests | `widgetssdk/src/testSnapshot/` → see [testSnapshot/CLAUDE.md](widgetssdk/src/testSnapshot/CLAUDE.md) |
| Version, dependency pins | `gradle/libs.versions.toml`, root `build.gradle` |
| Integrator minimum requirements | `integrator-compat/`, `scripts/integrator-requirements.gradle` → see [integrator-requirements skill](.claude/skills/integrator-requirements/SKILL.md) |
| Push notifications | `fcm/`, `push/` |
| Custom lint rules | `lint_checker/` |
| Release / version scripts | `scripts/` |

## Gotchas

1. **Snapshot build type cannot use composite-build Core substitution.** Only the debug build uses `includeBuild` to substitute the local Core SDK. The release build always uses the released Core pin from `version.properties`. The `snapshot` build type cannot use `includeBuild`. Run `./gradlew widgetssdk:publishCoreSdkToLocalMaven` first, then snapshot tasks. Mixing these causes silent resolution failures.

2. **There is no manual app-create entry point.** `InitializationProvider` runs `Dependencies.onAppCreate()` before `Application.onCreate()`, so integrators call nothing at app startup — they only call `GliaWidgets.init(config, onComplete, onError)`. The deprecated `GliaWidgets.onAppCreate()` façade was removed in MOB-5542; do not reintroduce a public wrapper for it.

3. **`ChatController` and `CallController` are retained across Activity recreation by design.** `ControllerFactory` holds `retainedChatController` and `retainedCallController`. This is intentional — there is no ViewModel. The no-arg `onDestroy()` override throws `RuntimeException("no op")`; always call `onDestroy(retain: Boolean)` so the factory can decide whether to clear or keep the controller instance.

## For AI Agents

- Never use `android.util.Log` directly — route all logging through `helper/Logger.kt` and `GliaLogger` from the telemetry SDK. Public API entry points must log to both.
- Never log PII: no chat content, operator names, visitor names, or API keys at any severity level.
- Never bypass the `GliaCore` interface — all networking, auth, and data storage must flow through `GliaCoreImpl`, never through direct Glia SDK calls from feature code.
- Never use `!!` — use `?.`, `?:`, `requireNotNull("message")`, or early returns.
- Never block the main thread — use RxJava 3 schedulers (`io.reactivex.rxjava3.*`); always provide an error handler in `.subscribe()`.
- RxJava is the reactive library. The one exception is the chat bubble: `ChatBubbleController` publishes a `StateFlow` and its hosts collect it with coroutines. Its inputs stay RxJava. Do not add coroutines to other features without agreeing on it first.
- Never hardcode colors, dimensions, or strings — use the theme system and string resources (prefix `glia_`, wrap in `LocaleString`). Theming is two layered mechanisms: `?attr/glia*` in layouts (composed by `helper/GliaThemeOverlays.kt`) with the JSON Unified theme applied last. **Adding a View or widget: read "Theming a new View or widget" in [unifiedui/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/view/unifiedui/CLAUDE.md) first** — put the value in the layout unless one of the four listed reasons forces a code-side read.
- Never introduce a new singleton class — add dependencies to the `Dependencies` object.
- Never use Jetpack Compose in the SDK — traditional View system only. The test app (`app/`) is the exception: its own UI is Compose.
- The test app mirrors the iOS `GliaTestApp`: same screens, texts and element ids. Ids live in `app/src/main/java/com/glia/exampleapp/ui/TestTags.kt`; an id shared with iOS must not change on one platform only, because the acceptance tests use it. Prefix new app drawables with `app_`, because an app drawable silently replaces the SDK one with the same name.
- Never write new classes in Java — all new code must be Kotlin. When touching an existing Java file for a small, self-contained change, migrate it to Kotlin in the same PR if doing so fits the task's context; leave large/high-churn Java files (e.g., `ControllerFactory.java`, `UseCaseFactory.java`, `RepositoryFactory.java`) for coordinated migration.
- Always dispose `CompositeDisposable` in `onDestroy(retain = false)`, not in `onPause` or unconditional `onDestroy`.
- Always declare explicit return types on Kotlin functions and class/file-level variables; local variables may use inference.
- Always add or update unit tests for every changed layer; always run `recordSnapshots` + `verifySnapshots` for any UI change.
- Never write a KDoc `[link]` that Dokka cannot resolve — the API-docs CI step (`./gradlew dokkaGeneratePublicationHtml`) fails on any warning. Generated classes (`R.*`, `BuildConfig`) and nested platform classes (e.g. `Resources.Theme`) never resolve; write those in backticks instead.
- MockK and Mockito-Kotlin coexist in the test suite intentionally — do not migrate one to the other.
- After changing any dependency version (`gradle/libs.versions.toml`, Core or Telemetry in `version.properties`), run `./gradlew :widgetssdk:checkIntegratorRequirements` and report the result, then offer `integrator-compat/run.sh` and state in the final summary whether it ran (skill `integrator-requirements`). Never skip the check silently; CI runs both parts as well, but later. Never raise `integrator-compat/minimums.properties` without flagging it as a public requirement change.

## Directory Map

```
widgetssdk/             # Published AAR → see widgetssdk/CLAUDE.md
├── src/main/java/com/glia/widgets/
│   ├── di/             # DI container + ControllerFactory → see di/CLAUDE.md
│   ├── chat/           # Chat + secure conversations → see chat/CLAUDE.md
│   ├── engagement/     # State machine, single source of truth → see engagement/CLAUDE.md
│   ├── view/unifiedui/ # Three-stage theme pipeline → see view/unifiedui/CLAUDE.md
│   ├── call/, callvisualizer/, survey/, messagecenter/, entrywidget/, webbrowser/
│   ├── fcm/, push/     # Firebase push (integrator-owned FCM proxy pattern)
│   ├── internal/       # Kotlin-internal implementation detail
│   └── helper/, view/  # Shared helpers, legacy UI base classes
├── src/test/           # Unit tests (MockK + Mockito-Kotlin, JUnit 4, Robolectric)
└── src/testSnapshot/   # Paparazzi snapshot tests (custom build type) → see testSnapshot/CLAUDE.md
app/                    # Test app, Jetpack Compose, mirrors the iOS GliaTestApp (compileSdk 37; release consumes locally-published SNAPSHOT)
lint_checker/           # Custom lint: UndocumentedApiIssue at ERROR severity
scripts/                # version-updater.gradle, direct-core.gradle, changelog, git-hooks setup
.git-hooks/             # pre-commit (gitleaks + trufflehog), pre-push (git-lfs)
```

## References

### [docs/claude-reference.md](docs/claude-reference.md)
- [Module Dependencies](docs/claude-reference.md#module-dependencies)
- [Conventions](docs/claude-reference.md#conventions)
- [Anti-Patterns](docs/claude-reference.md#anti-patterns)
- [Gotchas](docs/claude-reference.md#gotchas)
- [Stack Constraints](docs/claude-reference.md#stack-constraints)
- [Workflows and Commands](docs/claude-reference.md#workflows-and-commands)
- [Reading test app crashes from BrowserStack](docs/claude-reference.md#reading-test-app-crashes-from-browserstack)
- [Git Intelligence](docs/claude-reference.md#git-intelligence)

### Subdirectory Guides
| File | Description |
|------|-------------|
| [widgetssdk/CLAUDE.md](widgetssdk/CLAUDE.md) | SDK module build config, publishing, AAR internals |
| [di/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/di/CLAUDE.md) | DI wiring, ControllerFactory retention, mock seams |
| [chat/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/chat/CLAUDE.md) | Chat + secure conversations patterns |
| [engagement/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/engagement/CLAUDE.md) | State machine, EndAction, EngagementRepository |
| [view/unifiedui/CLAUDE.md](widgetssdk/src/main/java/com/glia/widgets/view/unifiedui/CLAUDE.md) | Theme pipeline stages, LocaleString, remote JSON config |
| [testSnapshot/CLAUDE.md](widgetssdk/src/testSnapshot/CLAUDE.md) | Paparazzi setup, snapshot build type, record/verify workflow |

### External
- [Theming migration guide](docs/theming-migration.md) — legacy `gliaChatStyle` chain → `GliaTheme`, precedence, removed APIs
- [README](README.md): development setup (Android SDK, JDK, PATH, test app config)
- [Developer Guide](.claude/DEVELOPER_GUIDE.md) — local setup, composite build, git hooks
- [Developer Docs](https://developer.glia.com/api-usage-refs/android-api) — public API reference
- [iOS counterpart](https://github.com/salemove/ios-sdk-widgets) — cross-platform parity reference
