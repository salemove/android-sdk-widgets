## Agentic Development Tools

This repository is configured with **Claude Code custom commands** to streamline development workflows.


### GitHub Integration

Claude has direct access to GitHub repositories via GitHub CLI (`gh`):

**Setup:**
- **Pre-configured:** `gh` CLI commands are pre-approved in [.claude/settings.json](.claude/settings.json)
- **Uses GitHub CLI:** Direct `gh` command execution (no MCP server needed)
- **Token-efficient:** Direct CLI is more efficient than MCP for GitHub operations

**Authentication (One-time per machine):**

1. **Install GitHub CLI** (if not already installed):
   ```bash
   brew install gh  # macOS
   # Or download from: https://cli.github.com/
   ```

2. **Authenticate with GitHub** (browser-based OAuth):
   ```bash
   gh auth login
   ```
  - Select: **GitHub.com**
  - Select: **HTTPS**
  - Authenticate Git: **Yes**
  - How to authenticate: **Login with a web browser**
  - Copy the one-time code → press Enter → browser opens → paste code → authorize

**Using the `/gh` Skill:**

The repository includes a custom `/gh` skill for GitHub operations:

```
/gh create a pull request for my changes
/gh show me all open PRs
/gh check the CI status for PR #123
/gh create an issue for the memory leak
```

**Common Operations:**
- **Create PR**: "create a pull request" or "make a PR for these changes"
- **View PRs**: "show me open PRs" or "list my PRs"
- **Check CI**: "check CI status for PR 123" or "are the tests passing?"
- **Issues**: "create an issue" or "view issue 456"
- **Search**: "search the repo for GliaWidgets"

**Manual `gh` Commands:**

You can also ask Claude to run `gh` commands directly:
- "Run gh pr view 123"
- "Show me gh pr status"
- "Use gh to list recent commits"

**Benefits:**
- ✅ Browser-based OAuth (no manual token creation)
- ✅ No tokens stored in files (uses `gh` credentials)
- ✅ Automatic token refresh handled by `gh`
- ✅ Same authentication used for git operations
- ✅ Direct CLI execution (more token-efficient)
- ✅ Repository-specific PR templates and conventions
- ✅ Easy team onboarding


### Android Emulator Integration

Claude drives phones and emulators with the [Android CLI](https://developer.android.com/tools/agents) (`android`).

**Setup:** Install the CLI, then run `android init`. It installs the android-cli skill for Claude Code. Run `android update` from time to time to update the CLI and that skill together. Do not also install the Android CLI plugin for Claude Code. It holds the same skill and nothing else, so Claude would load the skill twice. The full environment setup is in [README.md](../README.md), "Development setup".

**Commands:**
- `android emulator list|start|stop`: manage emulators
- `android install` and `android run`: install and launch an app
- `android layout`: read the UI elements on screen
- `android input tap|text|key|scroll|swipe`: act on an element found by selector, such as `text=Send`
- `android screen capture`: take a screenshot
- `android analyze <file>`: check the AAR or the test app APK for size, permissions and R8 results
- `android profiler`: record a system trace, or take a heap dump or run LeakCanary (both API 29 or later)
- `android device hub`: mirror a device in a Mac window to watch or control it by hand. Agents do not need it.

Run `android --help` for the full list. The CLI changes often.

**Usage Examples:**
- "Take a screenshot of the current emulator screen"
- "List the Android emulators"
- "Install the debug APK on the emulator"
- "Tap the Send button"

**Running and testing the test app:** the `test-app` skill (`.claude/skills/test-app/`) covers environments, config, the Glia Hub, emulator and device pitfalls, apksim and the deep link.

## Parallel Execution Best Practices

Claude Code performs better when you request multiple independent operations in parallel. This reduces context switching and speeds up analysis.

### Recommended Patterns

**File Exploration** - Request multiple file reads together:
```
Read these files to understand the engagement system:
- widgetssdk/src/main/java/com/glia/widgets/GliaWidgets.kt
- widgetssdk/src/main/java/com/glia/widgets/launcher/EngagementLauncher.kt
- widgetssdk/src/main/java/com/glia/widgets/di/Dependencies.kt
```

**Codebase Search** - Parallel grep for related patterns:
```
Find all usages of: GliaWidgets, UiTheme, ChatActivity, EngagementLauncher
```

**Build Validation** - Run checks concurrently:
```
In parallel: Run lint, build the SDK, and execute unit tests
```

### Benefits
- **Faster responses**: Multiple tool calls in single message
- **Lower token usage**: Less context switching overhead
- **Better workflow**: Complete analysis before making changes
