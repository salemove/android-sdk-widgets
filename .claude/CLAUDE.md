# GliaWidgets Android SDK

Android UI library (AAR) for customer engagement widgets - chat, audio/video calls, secure conversations. Consumes Glia Core SDK. Published to Maven Central as `com.glia:android-widgets`.

**iOS Counterpart**: [ios-sdk-widgets](https://github.com/salemove/ios-sdk-widgets) - Reference for cross-platform feature parity

**Language**: Kotlin preferred, Java legacy exists. No Jetpack Compose in the SDK - traditional View system only. Only the test app (`app/`) uses Compose.

**GitHub Operations**: Use `/gh` skill for PRs, issues, and CI status.
**Device work**: Drive phones and emulators with the `android` CLI. Before the first device command of a session, run `android --help` and `android <command> --help`. The CLI gains commands faster than the android-cli skill, which still shows `adb shell input`. Ignore that part. Read the screen with `android layout` and act by selector, not by coordinates: `android input tap "text=Send"`, `android input text "hello" "id=chat_input"`, `android input key back`. Selectors match substrings, so `id=mute_button` also matches `mute_button_label`. Anchor them with a regex: `id=/:id\/mute_button$/`. Use `android screen capture` only when the layout lacks the element. Use adb only for what the CLI lacks, such as `svc wifi|data`, `logcat` and `am start` with a deep link. To run or test the test app, use the `test-app` skill.
**Android skills**: Google publishes task skills for the `android` CLI. Install one only when a task needs it. Ask the user first and name the skill, because it adds files to their machine. Search with `android skills find <keyword>`, then install with `android skills add <id> --agent=claude-code`. Claude Code loads the new skill in the running session. Skills that fit this repo: `r8-analyzer`, `android-profiler`, `anr-audit-and-fix`, `android-intent-security` and `android-permissions-security`. Skip skills built for Jetpack Compose, because this SDK uses Views only. Do not pass `--project`, because it would add files to the repo's `.claude/skills`.
**Making commits & PRs**: Always use the skills — `/commit` for every commit, `/gh` for every PR — never invoke `git commit` / `gh pr create` by hand outside them, and never `/create-pr` (it ignores the PR template).
**PR body**: Every PR body must be `.github/PULL_REQUEST_TEMPLATE.md` filled in — never a freeform description. Keep the bold section labels (`**Jira issue:**`, `**What was solved?**`, `**Additional info:**`, `**Screenshots:**`) and the `Additional info` checklist verbatim and in order — they are not markdown headings, so do not convert them. Leave checklist boxes unchecked; they are the author's to confirm. Take the Jira key from the branch name (`MOB-1234-...` → `https://glia.atlassian.net/browse/MOB-1234`); if the branch has no key, leave the placeholder URL untouched rather than guessing. Fill `Screenshots:` for every user-visible change — before/after images or a recording — and leave it empty only for non-UI work. Pass the filled body via `--body`/`--body-file`; never `--template` (exits 1 outside a TTY). `--web` is the no-template fallback only — this repo has a template, so it never applies here.
**Commit & PR descriptions**: Keep them short and high-level — an imperative summary plus a sentence or two on *why*, not a restatement of the diff or deep implementation detail. Write like a terse human engineer: no LLM tells ("This PR aims to…", "In summary", "It's worth noting"), marketing adjectives, padded bullet lists, or emoji.

## Module Structure
```
widgetssdk/           # Main SDK (published)
├── src/main/java/com/glia/widgets/
│   ├── GliaWidgets.kt       # Entry point - init(), getEngagementLauncher()
│   ├── GliaWidgetsConfig.kt # Configuration
│   ├── di/Dependencies.kt   # DI container - all dependencies here
│   └── view/unifiedui/      # Theme system
├── src/test/           # Unit tests (JUnit, MockK, Robolectric)
└── src/testSnapshot/   # Paparazzi snapshot tests
app/                    # Demo app
```

## Key Architecture

**MVP Pattern**: Views + Controllers + Contracts
- Controllers contain business logic
- Contracts define interfaces between View and Controller
- **ALWAYS implement Controller cleanup**: Every Controller must have a cleanup/dispose method called when detached from view to prevent memory leaks

**Dependency Injection**: Centralized `Dependencies` object (not Dagger/Hilt)
- All SDK dependencies through `Dependencies.*`
- Lazy initialization with `by lazy`

**Theming**: two layers, applied in this order
- `GliaTheme` style: integrators override `glia*` attributes. Layouts use `?attr/glia*`, code reads them with the `gliaAttr*` helpers in `helper/GliaThemeOverlays.kt`
- Unified theme: remote JSON via `GliaWidgetsConfig.setUiJsonRemoteConfig()`, in `view/unifiedui/`, applied last

**Reactive**: RxJava 3 with RxAndroid
- `io.reactivex.rxjava3.*` namespace
- Always dispose subscriptions in lifecycle methods
- Always provide error handlers in `.subscribe()`
- One exception: `ChatBubbleController` publishes a `StateFlow` for the bubble hosts. Keep coroutines inside the bubble

## Interaction Vocabulary

Engagement kinds, phases and states follow the core vocabulary: android-sdk `.claude/CLAUDE.md`, section
"Interaction Vocabulary".

## Testing Commands
```bash
# Snapshot tests (UI validation)
./gradlew widgetssdk:recordSnapshots  # Generate/update snapshots
./gradlew widgetssdk:verifySnapshots  # Verify against existing

# Unit tests
./gradlew widgetssdk:test

# Lint
./gradlew lint
```

## Testing Requirements
- **ALWAYS add unit tests for changes**: Every code change must include corresponding unit tests
- **Add tests for touched layers**: If modifying code without tests, add tests for that layer/component
- **Update snapshot tests**: Any UI change requires updating Paparazzi snapshots

## Critical Rules

### Security & Logging
- **NEVER use Android Log** - Use `GliaLogger`/`GliaTracer` from telemetry SDK
- **NEVER log PII** - No user input, operator names, or chat content in logs
- **NEVER bypass Core SDK** - All networking and data storage through Core SDK
- **NEVER store sensitive data** - Delegate to Core SDK

### Code Standards
- **NEVER hardcode colors/dimensions** - Use theme system and resources
- **NEVER hardcode strings** - Use string resources
- **NEVER use `!!`** - Use safe calls (`?.`) and null handling
- **NEVER block main thread** - Use RxJava schedulers
- **ALWAYS implement Controller cleanup** - Dispose subscriptions when Controller detaches from view
- Document all `public` APIs with KDoc
- KDoc `[links]` must resolve — Dokka (`./gradlew dokkaGeneratePublicationHtml`) fails CI on any warning; use backticks, not `[links]`, for generated classes (`R.*`, `BuildConfig`) and nested platform classes (e.g. `Resources.Theme`)

## Kotlin Style
- **Explicit return types**: All functions must explicitly declare return types
- **Variable type declarations**: Class and file-level variables must explicitly declare types; local variables may use type inference

### UI Standards
- **NEVER skip snapshot tests for UI changes** - Run record/verify before commits
- **NEVER ignore Unified Theme** - All styling through theme configuration
- **NEVER skip accessibility** - Content descriptions required, TalkBack support mandatory
- Use `dp` for dimensions, `sp` for text sizes

### Architecture
- **NEVER create singletons** - Use `Dependencies` object
- **NEVER hold Activity/Fragment in static fields** - Memory leaks
- **NEVER modify public APIs without coordination** - Breaking changes need major version

## Custom Skills
- `/gh` - GitHub operations (PRs, issues, CI status) - see `.claude/skills/gh/`
- `/commit` - Git commits - mandatory for every commit
- `test-app` - Run and test the test app on an emulator, a device or apksim, with the Glia Hub - see `.claude/skills/test-app/`

See the PR and commit rules at the top of this file before using either.

## Resources
- [Developer Docs](https://developer.glia.com/api-usage-refs/android-api)
- [Kotlin Style Guide](https://developer.android.com/kotlin/style-guide)
- [Developer Guide](.claude/DEVELOPER_GUIDE.md) - Setup and workflows
- Version catalog: `gradle/libs.versions.toml`
