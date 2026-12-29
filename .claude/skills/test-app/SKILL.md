---
name: test-app
description: Build, install, launch and test the Widgets test app (`app/`, the example app) on an emulator, a real device or apksim, with the Glia Hub as the operator side. Use this skill whenever the user wants to run, install or try the test app, check a Widgets or Core SDK change on a device, test chat, secure conversations, audio or video calls, authentication or the deep link, or test against beta, acceptance, a devspace, prod EU or prod US, even if they do not say "test app".
---

# Test the Widgets test app

The test app in `app/` is how we see the SDK working for real. Follow the steps in order. Start with the environment check below. Then ask everything you need before the build: Glia environment, config, Core SDK, the target when step 6 says to ask, Hub login, the GVA queue and any transfer target (step 10), the site's push setup for a push test (step 12), and when you drive the Hub, which browser (step 7) and the Hub tab warning. Then the run itself needs no answers.

Drive devices with the `android` CLI as `.claude/CLAUDE.md` ("Device work") describes. Read the screen with `android layout`, act by selector, and anchor `id=` selectors with a regex such as `id=/:id\/mute_button$/`, because selectors match substrings. That form is for the SDK's views. The test app's own ids have no package, so use them plain or anchor them as `id=/^main_chat_button$/`.

## Run each scenario in a subagent

Ask every question in the main conversation, before the build. Then hand each scenario to the `test-app-runner` agent (`.claude/agents/test-app-runner.md`), with the answers, the target and what to check. It runs on Sonnet and preloads this skill. If that agent is not available, use a general-purpose subagent and tell it to read this skill. A device run takes many tool calls and screen reads, and a subagent keeps them out of the main conversation.

- Build once, before you start any runner. Gradle locks the build, so runners only install and test.
- Runners may run in parallel when they use different targets and do not need the same Hub operator. Otherwise run them one after another.
- The runner follows this skill and asks nothing. It reports in the format of step 13, with no IDs, Hub URL, tokens or chat text.
- Live logs (step 8) stay in the main conversation, because the user acts during the run.

## Check the environment first

Before any other step, run `.claude/skills/test-app/scripts/check-env.sh` and show the user its table. It checks the Android SDK, java, a JDK 21, `adb`, `emulator` and the `android` CLI, and says in a few words what each one does. It also counts connected devices and AVDs. Its config rows show which config keys are set and where (step 2), and which Core SDK the build uses (step 3). It prints only ok, missing, set, empty, unset and counts, never paths, serials, AVD names or config values, because the output lands in chat. To print one section, pass `tools`, `devices` or `config`. Only no argument and `tools` set the exit code.

- If required rows are missing, list all of them at once. Guide each fix with `README.md`, "Development setup". Link the README and do not copy its steps.
- Never install anything yourself. Installs need sudo, Homebrew or the Studio installer, so the user runs them. Run a command for them only after they approve that exact command.
- Checkpoint: after each tool install, run `check-env.sh tools` and show the new table. Go to step 1 only when it exits 0.
- An `ok` row with a "not on PATH" note is fine. Call the tool by the path the note gives, and do not ask.
- The `emulator` row matters only when the target is an emulator.
- If the `android` CLI is missing, tell the user it is optional but helps. `android layout` prints a compact screen, and `android input tap` acts by selector. Without it, you read a raw XML dump and tap by coordinates, which costs more tokens and more retries. apksim needs the CLI. Ask once whether they want to install it (`README.md`, "Development setup", step 4).
- If they would rather not, fall back to `adb`: read the screen with `adb shell uiautomator dump /sdcard/ui.xml` and `adb pull`, then `adb shell input tap X Y` at the centre of the element's bounds. Never pull a dump while the Authenticate dialog or the Settings screen is open, because the dump holds the token or the IDs. apksim is out without the CLI.
- To confirm the Authenticate dialog without the CLI, do not press keys blindly. The dialog has a Clear button, and a wrong press wipes the token. Find the confirm button on the device instead, and print only its bounds:

```
adb shell 'uiautomator dump /data/local/tmp/ui.xml >/dev/null; grep -o "resource-id=\"create_authentication_alert_button\"[^>]*" /data/local/tmp/ui.xml | grep -o "bounds=\"[^\"]*\""; rm -f /data/local/tmp/ui.xml'
```

  The dump never leaves the device. The first `grep` keeps only the confirm button's node, because a node's attributes contain no `>`. The second keeps only its `bounds`. Then tap the centre: for `bounds="[x1,y1][x2,y2]"`, run `adb shell input tap <(x1+x2)/2> <(y1+y2)/2>`.

## 1. Pick the environment

Ask which environment to use only when the user has not named one. Default to beta when they do not care. Beta is for Glia staff test sites. An outside contributor uses the region of their own site. So when `GLIA_REGION` is unset and the site may not be a Glia test site, ask which region it is on.

- **beta**: `GLIA_REGION=beta`, or leave it unset. `app/build.gradle` defaults it to `beta`.
- **prod EU** and **prod US**: `GLIA_REGION=eu` or `GLIA_REGION=us`. The app turns these into the predefined regions.
- **Internal environments** (acceptance, devspaces), Glia staff only: `GLIA_REGION` is the environment's custom domain. Skip them for anyone else.

Every value other than `us` and `eu` becomes `Region.Custom(value)` (`GliaConfiguration.region`).

- Glia staff only: internal environments need the company VPN. Ask the user to turn it on before anything else. Without it every request fails, and the failure looks like an SDK bug. Beta needs no VPN.
- For prod EU and prod US, get the user's explicit confirmation before you start any engagement. Prod data is real, and operators or reports may see it.

## 2. Check the config

All config lives in `local.properties` (gitignored) or in environment variables. The app reads it at build time (`app/build.gradle`, `initEnvProperty`). Use only these. It keeps setup the same for everyone, avoids hidden state, and keeps environment details out of this public repo.

A key in `local.properties` wins. The build reads the environment variable only when the key is missing from `local.properties`. So `GLIA_SITE_ID=... ./gradlew ...` changes nothing when `local.properties` has `GLIA_SITE_ID`.

- Always needed: `GLIA_SITE_ID`, `GLIA_QUEUE_ID`.
- `GLIA_REGION`: needed for every environment except beta.
- `GLIA_HUB_URL` is read by this skill, not by the app. It is the Hub the operator uses for the chosen environment. You need it only when you drive the Hub as operator (step 7).
- The `FIREBASE_*` keys are needed only for a push test (step 12).
- Read the config rows from `check-env.sh`. Each row shows whether a key is `set`, `empty` or `unset`, and its source, `local.properties` or `env`. `empty` means the key is in `local.properties` with no value. It still wins, so the build uses the empty value.
- If a key is missing, or the user says the values belong to another environment, ask the user to add or change them. Do not guess a site ID, queue ID or URL. Checkpoint: after a key is added or changed, run `check-env.sh config` and check its row.
- Changing a value needs a rebuild, because it becomes a string resource.

**Saved settings beat the build config.** When the region, site ID, queue ID or JWT differs from the built value, because someone changed it in Settings, in the token dialog or with the deep link, the app saves it, and the saved value wins over a rebuild (`ConfigurationRepository`). So after an environment change, clear the app data after installing, unless you know the app holds no such values. This also resets the other settings, the login and the permissions:

```
adb shell pm clear com.glia.exampleapp.debug
```

The app also has a deep link, `glia://widgets/secret?site_id=...&queue_id=...&base_domain=...`, parsed in `DeepLink.apply`. It saves the values and starts the SDK. Do not use it for config unless the user asks for it. Know these limits if they do:

- Only the `/secret` path configures the app. `glia://widgets/settings` opens the Settings screen. The app ignores any other path.
- The region is `base_domain`, or `environment` when `base_domain` is empty. Without both it falls back to the app's built-in acceptance domain (`DeepLink.ACCEPTANCE_DOMAIN`).
- The SDK starts once per process, so stop the app first. Otherwise the app only saves the values and asks for a restart. On the device shell, quote the URL so `&` does not split it.

## 3. Pick the Core SDK

Core changes are tested in this app too, so know which Core the build uses. By default Widgets builds against the released Core pin (`dependency.coreSdk.version` in `version.properties`). With `dependency.coreSdk.useDirect=true` in `local.properties`, or `CORE_SDK_USE_DIRECT=true` in the environment (only `true` turns it on), it builds against the local Core working tree instead (`../android-sdk`, or `dependency.coreSdk.path`). `local.properties` wins over the environment (`scripts/direct-core.gradle`). The "Core SDK" row of `check-env.sh` shows which one is configured, and whether the direct path exists. The Core SDK source is available only to Glia engineers. Without a Core checkout, use the released Core, and say that Core traces and forcing the engagement path (step 9) are not possible.

- Decide from the context, without asking. The task names a Core change, a Core branch or the Core repo, or you are working in the Core repo: use direct. The task is about a released version: use released. Nothing points either way: keep whatever is configured and say which one it is.
- Ask only when the context conflicts with the configuration and the choice changes the result.
- The user says "my change", but the Widgets branch has no code changes: ask whether the change is in Widgets or Core. This is the one case where asking is right. Both repos branch from `development`, unless the user names another base. Compare against the fetched base, because the local `master` is often stale and lists unrelated files. Changes only in `*.md` files do not count, because they do not change what runs. Run `git fetch origin development`, then `git diff --stat $(git merge-base HEAD origin/development) -- widgetssdk app ':!*.md' | tail -1` and `git status --short -- widgetssdk app ':!*.md'`. For Core, run the same in `../android-sdk` with only `':!*.md'` as the path filter.
- Direct Core reaches only the debug build. The release build of the test app uses the SDK SNAPSHOT from mavenLocal, and that SNAPSHOT is built against the released Core pin (`widgetssdk/build.gradle`, `releaseImplementation`). Use debug for Core changes.
- With direct Core, the build takes whatever the checkout holds, uncommitted changes included. Record its branch and commit: `git -C ../android-sdk rev-parse --abbrev-ref HEAD` and `git -C ../android-sdk rev-parse --short HEAD`.

## 4. Authentication (only when a step needs it)

Check for a JWT only when the scenario authenticates. Secure Conversations always needs authentication.

1. Check the `GLIA_JWT` config row from `check-env.sh`.
2. If it is missing, ask the user to add it to `local.properties` or the environment, then rebuild. Do not ask for a pasted token.
3. The Authenticate dialog is prefilled with the saved token or the built `GLIA_JWT` (`MainViewModel.showTokenDialog`), so only confirm it. `android layout` prints every text field, so reading the layout while the dialog is open puts the token in your output. Do not read it then. Tap the confirm button by id, and discard what the tap prints: `android input tap "id=create_authentication_alert_button" >/dev/null; echo $?`. `android input tap` prints the matched node as JSON. Do the same for every tap while the dialog is open, and keep only the exit code. The dialog is `AuthenticationDialog.kt`, and its confirm button is "Create Authentication".

`pm clear` also drops a saved token, so the built `GLIA_JWT` applies again. Never print the token or decode its claims into your output, and never write it into repo files, logs, shared screenshots or reports. It is a credential.

The app's Settings screen shows the site ID, queue ID and region (`SettingsScreen.kt`). Do not read it with `android layout`, and do not share screenshots of it.

For Secure Conversations, the queue must have secure messaging turned on. Otherwise the app says messaging is unavailable, which looks like an SDK bug. In the test app, "Secure" (`main_secure_messaging_button`) opens the welcome screen when there is no pending conversation and no unread message. Otherwise it opens the conversation itself, so skip the "Check Messages" step. Send from there: type into `message_edit_text` and tap `btn_send_message`. To open the conversation, tap "Check Messages": `btn_check_messages` on the welcome screen, or `btn_check_messages_confirmation_screen` on the confirmation screen after a send. Anchor these ids, because `btn_check_messages` also matches the longer one. For an attachment test, first put a harmless file on the device, the app's own launcher icon: `adb push app/src/main/res/mipmap-xxxhdpi/ic_launcher.png /sdcard/Download/`. Then pick it through Browse in the attachment picker. The `android` CLI cannot push files.

## 5. Build, install and launch

| Build | Package | Notes |
|---|---|---|
| debug | `com.glia.exampleapp.debug` | Uses `:widgetssdk` directly, and direct Core when it is on. Use it for daily checks. |
| release | `com.glia.exampleapp` | Strict R8 with no app keep rules, like an integrator's app. The build first publishes the SDK as a SNAPSHOT to mavenLocal. Always uses the released Core. |

```
./gradlew :app:assembleDebug > "$TMPDIR/app-build.log" 2>&1; echo $?
adb devices -l
android run --device=<serial> --apks=app/build/outputs/apk/debug/app-debug.apk
```

Capture the Gradle exit code as shown, because piping into `tail` hides a failure. `android run` installs and launches in one step. When the app is already installed, run `pm clear` (step 2) and then a single `android run`. On a first install, `pm clear` needs the installed app, so run `android run`, then `pm clear`, then `android run` again. When more than one device is connected, pass `--device=<serial>` to every `android` command and `-s <serial>` to `adb`. The CLI has no command that lists connected devices, so take the serial from `adb devices -l`. Use the release build when the question is about shrinking or obfuscation. A crash there that debug does not show points to a missing SDK consumer rule, not to `app/proguard-rules.pro`.

The app's UI is Compose, and its ids are plain names without a package, such as `main_chat_button`. All of them are in `TestTags.kt`, and most are the same in the iOS test app.

On the main screen, the SDK starts when you tap the play button (`main_configure_sdk_button`). Chat, Audio, Video, Secure and Authenticate also start it first, because "Auto-configure Before Engagement" is on by default. The entry widget and the visitor code do not. So the order is: configure, then Authenticate (`main_toggle_authenticate_button`) if the scenario needs it, then start the flow. "The app starts" means the play button turns into a green check (content description "SDK configured"). The alert "Configuration Failed" or a crash is a failure. After the SDK starts, a settings change that `init` reads needs a restart, and the app asks for it.

The first chat start after `pm clear` shows the dialog "Screen Overlay Permissions Required". Its Ok button opens the system Settings. There, tap the app, then "Allow display over other apps". Come back with `android input key back` twice. Faster: run `adb -s <serial> shell appops set com.glia.exampleapp.debug SYSTEM_ALERT_WINDOW allow` after the install and after every `pm clear`. On an Android 17 emulator this kept the dialog from showing.

To end a chat from the app, tap `end_button` and confirm "End Engagement?" with `accept_button`. The site may then show a survey. Dismiss it with `btn_cancel`.

## 6. Pick where to run

| Target | Good for | Not for |
|---|---|---|
| apksim (experimental) | Only the scenarios in "What apksim covers" (`references/apksim.md`): app start and SDK init, a screen's look, a chat reaching the queue. A warm start takes under 0.5 s. | Push, calls, the chat bubble, network switching, background behavior |
| Emulator | UI, chat, secure conversations, push on a Google Play image (step 12), most flows | Calls where the operator must hear the visitor |
| Real device | Calls with audio and video, final checks | Quick checks, because it is slower to set up |

Pick the target in this order. Ask only where a step says so:

1. Run `check-env.sh devices`, and run it again after the user plugs in a phone. Take serials from `adb devices -l`. Name a phone by the `model:` field there. Name an emulator by its AVD name from `adb -s <serial> emu avd name`, which prints the name and then `OK`. An emulator's `model:` is a system image name such as `sdk_gphone16k_arm64`.
2. A call where the operator must hear the visitor needs a real device. If none is connected, ask the user to connect one. Push, network switching and background behavior rule out apksim.
3. One device or emulator connected: use it, and name it in the report as item 1 says.
4. Several connected: ask which one, by name, for example "Pixel 8" or "emulator Pixel_6". Keep serials out of the report. A running apksim shows twice, as `127.0.0.1:5585` and `emulator-5584`, so count it once.
5. None connected but an AVD exists: list them with `android emulator list`. With one, boot it with `android emulator start <name>`. With several, ask which one. The command returns when the emulator is ready, and gives up after 5 minutes. Then stop and tell the user. At the end, stop an emulator you started with `android emulator stop <name>`. Without the CLI, list with `emulator -list-avds` and boot with `emulator -avd <name>` in the background. Then run `adb wait-for-device` and poll `adb shell getprop sys.boot_completed` every few seconds until it prints `1`, for at most 5 minutes. Stop it with `adb -s <serial> emu kill`.
6. No device and no AVD: for a quick check that apksim covers, use apksim if it works. It works when `ANDROID_CLI_APKSIM=1 android --no-metrics apksim -- --help` succeeds and the host is an Apple Silicon Mac or Linux x86_64. Otherwise ask the user to create an AVD in Android Studio's Device Manager. apksim is never required, so do not offer it when it does not work.

A connected device or emulator wins, because it is already running and the user most likely wants it. An AVD comes before apksim, because apksim is experimental.

Whenever you pick apksim, send the user this message before the build. Send it word for word. Replace only the bracketed line with the "Covered" list from "What apksim covers" in `references/apksim.md`, because the user must see it:

> No device or emulator is available, so I will use apksim. apksim is experimental and not yet stable. It runs the app on this computer without an emulator.
> It has only been checked for these scenarios:
> [paste the "Covered" list from references/apksim.md here]
>
> It does not cover push, calls, the chat bubble, network switching or background behavior. For those, connect a phone or create an AVD.

The user may say no and connect a phone instead. Then go back to item 3.

The usual `android layout`, `android input` and `android screen capture` commands fail on apksim. Read `references/apksim.md` before you use it.

Emulator pitfalls:

- The host microphone is not reliable in an emulator call. On macOS it can hang the emulator, or go silent about one minute into a call with no SDK event. Use a real device whenever the operator must hear the visitor.
- With `hw.audioInput=no` in the AVD's `config.ini`, calls still connect, but the visitor sends silence.
- `adb emu network speed <profile>` (for example `gsm`) shapes only the cellular link. Turn Wi-Fi off first with `adb shell svc wifi disable`. `adb emu network delay` had no measurable effect.
- To reproduce call reconnect races (a REINVITE or a duplicate INVITE), turn Wi-Fi and mobile data back on together: `adb shell 'svc wifi enable; svc data enable'`. Wi-Fi then validates twice within about 600 ms.

## 7. Operator side: the Glia Hub

Any scenario with an operator (chat replies, calls, ending from the operator side) needs the Hub at `GLIA_HUB_URL` (step 2). Read the value from `local.properties` or the environment and open it. The browser tool needs the literal URL, so it lands in your own tool calls. That is fine, but never put it in your reply or report.

**The user can be the operator.** When the user drives the test (live logs, step 8) or says they will answer as operator, they accept the engagement in their own Hub tab. Then you need no `GLIA_HUB_URL` and open no Hub tab. This holds for calls too: a call test then needs no Claude in Chrome.

**When you drive the Hub, pick the browser by the scenario.** Ask before the build, because a change of browser can need a restart.

- No audio or video (chat, GVA transfer, Live Observation, Call Visualizer without video): in the Claude desktop app, use its built-in browser. The CLI has no built-in browser, so it uses Claude in Chrome.
- Audio or video: use Claude in Chrome. The built-in browser cannot grant camera and microphone permissions. In the desktop app, the user turns Claude in Chrome on under Connectors in the + menu of the message box. Turning it on in a running session can need a restart of the desktop app. If it stays off, say so and offer a chat-only test.
- Before a call, ask the user to allow camera and microphone for the Hub site in Chrome. The extension may not be able to click that prompt, because it belongs to the browser, not to the page.

1. Ask the user to log in to the Hub by hand and leave it open. Never type Hub credentials yourself.
2. Built-in browser: use it with that login.
3. Claude in Chrome: you can only use tabs that you open. A new Hub tab shares the user's login, but it takes over their operator session, and their own tab stops getting engagements. Tell the user this before you open it.
4. In the Hub, set the operator to available. The availability buttons are Video, Audio and Chat. Chat is enough for a chat or Secure Conversations test. The operator may already be available when the Hub loads. The red button sets the operator unavailable and opens a menu of reasons. Pick any neutral one.
5. Accept the incoming engagement when the visitor queues. The incoming card shows only a visitor number or name and the queue, not the device. So before you accept, check that exactly one engagement appeared right after the app queued. After you accept, check that the Device field in the visitor panel matches the test device. If it does not, end the engagement at once. On prod, use a queue that real visitors do not reach. If another visitor queues, do not accept it. Set the operator back to unavailable and stop.
6. A secure message reaches the operator only while the operator is available for chat. It arrives as an incoming chat engagement, not as a follow-up. Accept it in the Live view.
7. When the run ends, close the Hub tab you opened, so the user's own tab gets engagements again. Tell them to reload it.

## 8. Observe: temporary traces and live logs

Decide from the goal whether you need this, without asking. Use it when the answer depends on something the screen cannot show, such as timings, counts or background behavior. For example: "does Core leave a socket open after the app goes to background?" For a plain flow check such as "does the chat work", add no traces.

Write temporary traces with plain `android.util.Log.d("TEMP_TRACE", ...)` or `println("TEMP_TRACE ...")`. Every trace line contains the text `TEMP_TRACE`. Do not use the SDK loggers, for three reasons:

1. One filter then shows Widgets and Core lines together in time order. The SDK loggers change the tag, for example the Widgets `Logger` adds the prefix "Glia Widgets: ".
2. The SDK loggers also pass lines to their other logging adapters. A temporary trace should stay on the device.
3. The repo rule against `android.util.Log` covers committed code, and these lines are never committed.

Read them with `adb -s <serial> logcat -v time | grep --line-buffered TEMP_TRACE`. `println` lines arrive under the tag `System.out`, which is why the filter is on the text, not the tag.

- Traces in Core need direct Core and the debug build (step 3). The released Core artifact cannot take traces. Say so and offer to switch.
- Core traces go into the code under test. Ask only when the request does not make the case clear.
  - The user tests their own Core change: add the traces in their checkout. A worktree holds only committed code and would miss the change.
  - The user checks existing behavior, and the checkout holds unrelated work (another branch or uncommitted changes): add a Core worktree next to it, for example `../android-sdk-trace`. By default, base it on the tag of the pin (`dependency.coreSdk.version` in `version.properties`), because that is the Core the app ships with. Base it on `origin/development` after a fetch only when the question is about upcoming Core behavior. Core `development` can be ahead of the pin and may not compile against the Widgets branch.
  - Link a worktree with `dependency.coreSdk.useDirect=true` and `dependency.coreSdk.path=<worktree>` in `local.properties`. The first build from a fresh worktree compiles all of Core and is slow. At the end, remove those two lines and the worktree.
- No personal data in a trace. Log object ids or hash codes, states, counts and times only. No chat text, names, tokens, hostnames or URLs.
- Traces stay in the working tree or a worktree. Never commit them. Before any commit, `git grep -n TEMP_TRACE` must find nothing, in both repos. At the end, remove them, or list each file and line that still has one.

Live logs while the user tests on a real device: clear the buffer with `adb -s <serial> logcat -c`. Then stream to a file in `$TMPDIR` in the background, filtered to `TEMP_TRACE` or to the tags the question needs. Never stream the Core tag `Glia:PhoenixChannelsClient` (`SOCKET_LOGGER_TAG` in Core). A debug build of Core (direct Core) logs whole socket frames under it, chat text included. The user drives the app. This is the one case where the user acts during the run. When they say they are done, stop the stream and report counts and timings, for example: sockets opened 3, closed 3, last close 1.2 s after background. Keep raw lines out of the report unless they are needed and contain no personal data.

For background behavior, also read what Android does to the app process. Android 12 and later log it in the events buffer when they freeze, unfreeze or kill a process: `adb -s <serial> logcat -b events | grep -E 'am_freeze|am_unfreeze|am_proc_died'`. A socket that closes right after `am_freeze` points to the OS, not to Core closing it.

## 9. Live Observation and the engagement path

Live Observation lets the operator watch the visitor's app in the Hub. During an ongoing engagement, Core sends the app's own windows to the operator. It runs only during an engagement, so start a chat first.

- The site must have Live Observation turned on. With the observation indication setting also on, the app shows the visitor a snackbar when it starts (`LiveObservationPopupUseCase`).
- Pause and resume: the test app menu (`main_actions_menu`) has `lo_pause` and `lo_resume`, which call `GliaWidgets.getLiveObservation()`. The menu shows one of them, and only during an engagement. The "Show Sensitive Data" screen (`main_sensitiveData_button`) pauses it while it is open. Then check in the Hub that the operator's view stops and comes back.
- Core also pauses it while the app is in the background. Bring the app back with `adb -s <serial> shell monkey -p com.glia.exampleapp.debug -c android.intent.category.LAUNCHER 1`. The integrator's pause wins over coming back to the foreground.

Core runs an engagement on the interactions path or the legacy path. `FeatureFlagManager.isConnectorsEnabled()` picks it: interactions only when two server flags are both on. The app has no setting for it, and released Core follows the server.

To force a path, hardcode it in Core:

1. Add a Core worktree on the pin's tag and link it as direct Core. Use the debug build (step 3) and link with `useDirect` and `path` (step 8). Do not edit the user's own checkout when it holds other work. When `dependency.coreSdk.path` does not exist, `scripts/direct-core.gradle` prints a red warning and the build uses the released Core instead. So before the device run, read the build log: the "Core SDK path:" line must name the worktree, and the line "The project is configured to use the Core SDK directly, but the provided path does not exist!" must be absent.
2. Make `isConnectorsEnabled()` print `println("TEMP_TRACE connectors forced=false")` and return `false` for legacy, or `true` for interactions.
3. Confirm the path on the device. Do not assume the hardcode took effect: `adb -s <serial> logcat -v time | grep --line-buffered -E 'TEMP_TRACE|Interaction API gate'`. Core logs `Interaction API gate (connectors flag)=false` (tag `LiveInteractionRepository`) on the legacy path, and `=true` on the interactions path. On released Core, this line alone tells which path the server picked.

Name the path in the report's first line. At the end, remove the worktree with `git worktree remove --force`, because it holds the uncommitted hardcode, then remove the two `local.properties` lines, then check that `git grep -n TEMP_TRACE` finds nothing in both repos. The installed app keeps the forced path until the next build. So after removing the worktree, rebuild and reinstall without the hardcode, or uninstall the app.

## 10. GVA and transfers

A GVA (Glia Virtual Assistant) is a bot that answers the chat. The SDK picks how to draw each GVA reply from the message metadata (`MapGvaUseCase`).

- The app must start the chat on the GVA's queue. Before the build, ask whether `GLIA_QUEUE_ID` is the GVA queue. If it is not, ask the user to put the GVA queue ID into `GLIA_QUEUE_ID`. Never guess an ID. A new value needs a rebuild and `pm clear` (steps 2 and 5).
- If the user mentions a transfer, ask at once, with the other questions before the build, for the target: the queue name or the operator name. The operator who takes over must be available on that queue. A transfer to a live operator brings in the Hub and its questions (step 7).
- Without a transfer, a GVA test needs no Hub and no Claude in Chrome.

| Reply type | View | Check |
|---|---|---|
| `plainText` | An operator bubble | The text shows. |
| `quickReplies` | A bubble, plus chips in `gva_quick_replies_layout` above the input | Chips show only while it is the last message. A tap hides them. |
| `persistentButtons` | A bubble with `message` and buttons in `buttons_recycler_view` | The buttons stay in the chat after a tap. |
| `galleryCards` | Cards in `card_recycler_view`, each with `image`, `title`, `subtitle` and buttons | The row scrolls horizontally and snaps to a card. |

Buttons and chips have no fixed id, so tap them by text. The button decides what a tap does, not the reply type (`DetermineGvaButtonTypeUseCase`). Without a URL, the tap sends the button text as the visitor's reply. Check that it shows as a visitor message and the GVA answers. An `http` or `https` URL opens outside the app, so come back with the monkey command from step 9. `tel:` opens the dialer and `mailto:` the email app. A broadcast event only shows the toast "This action is not currently supported on mobile."

After a transfer, the chat shows "Transferring", then the operator's "has joined the conversation" message. Check that the GVA messages above stay in the chat and that the operator's messages arrive.

## 11. Call Visualizer

Call Visualizer lets an operator join a visitor from a visitor code, for example while they talk on the phone. No setting in the app, the SDK config or this skill turns it on, so do not ask whether it is enabled.

- The engagement starts without a queue and without a chat. Do not start a chat first, because a chat is a different engagement.
- Configure the SDK, then scroll to "Call Visualizer". "Show Sheet" (`main_visitor_code_alert_button`) shows the code in a dialog, and "Embedded View" (`main_visitor_code_embedded_view_button`) in a view on the main screen.
- The code is short-lived and refreshes itself. Read it right before the operator enters it in the Hub: it is the one-character texts inside `codeView`, in order. Never put it in the report.
- When the operator sends the request, the code dialog closes. The dialog "Before We Continue" then asks to let the operator view the app screen. Tap "Allow". The site can turn this dialog off. A request nobody answers ends with the snackbar "The engagement request is timed out."
- The engagement then starts. The app shows the "Event: EngagementStarted" toast, the icon next to the green check becomes `menu_engagement_ongoing`, and the operator watches the app screen (Live Observation, step 9).
- The operator can offer video. Accept the dialog and the call screen opens. The app asks for the camera only for two-way video, and for the microphone only for two-way audio. Video from a Hub you drive needs Claude in Chrome (step 7).
- To end it, tap "End Engagement" (`main_end_engagement_button`) in the menu or let the operator end it in the Hub. It ends quietly, with no survey and no end dialog. The icon then becomes `menu_no_engagement`.

## 12. Push notifications (optional)

A push test checks that a Glia push reaches the device, shows a notification, and opens the right screen on a tap. Run it only when the user asks for it. Check these before the build:

1. Firebase keys, from the config rows. The debug build needs `FIREBASE_PROJECT_ID`, `FIREBASE_API_KEY` and `FIREBASE_APP_ID_DEBUG`. The release build reads `FIREBASE_APP_ID` instead of `FIREBASE_APP_ID_DEBUG`. The app starts Firebase from these keys (`Application.initFirebase`), not from a `google-services.json`. Ask the user to add a missing key, as in step 2.
2. The site must have push set up for the same Firebase project as `FIREBASE_PROJECT_ID`. This skill cannot check that, so ask the user to confirm it.
3. A target with Google Play services: a real device, or an emulator with a Google Play system image. Never apksim. Run `adb -s <serial> shell pm list packages com.google.android.gms`. It must print the line `package:com.google.android.gms`. The filter matches substrings, so look for that exact line. Without it, ask the user for another device or AVD.
4. The notification permission, on Android 13 and later. Grant it after the install and after every `pm clear`, because clearing the app data can reset it: `adb -s <serial> shell pm grant com.glia.exampleapp.debug android.permission.POST_NOTIFICATIONS`. The menu (`main_actions_menu`) then shows "Push Permission Granted". Without the permission the same item is "Request Push Permission" and asks for it in the app.

No notification shows while the app is in the foreground. That is by design. So send the app to the background with `android input key home` before the push. Do not force-stop it or swipe it away, because Android delivers no push to a force-stopped app. Have the operator send a fixed, harmless text such as `push check 1`. A live chat notification shows that text. A Secure Conversations notification always shows the fixed text "New message" from the push, not the operator's text. So you can tap either one by a known text, without reading the screen.

| Push | Trigger | A tap opens |
|---|---|---|
| Live chat message | During a chat, background the app. The operator sends the text in the Hub. | The ongoing chat |
| Secure Conversations message | Authenticate (step 4) and send one message, so a conversation exists. Background the app. The operator accepts it in the Hub (step 7) and replies. | The conversation, when the visitor is authenticated and is the one the push is for |

Check that the notification is there without reading its text:

```
adb -s <serial> shell cmd notification list | grep -F '|com.glia.exampleapp.debug|'
```

Each line is a notification key, `user|package|id|tag|uid`, with no title or text. The SDK draws the Secure Conversations notification with id 3. Then open the shade with `adb -s <serial> shell cmd statusbar expand-notifications` and tap it by its known text: `android input tap "text=New message"` for Secure Conversations, or `android input tap "text=push check 1"` for a live chat. The chat screen must open (`chat_recycler_view` in `android layout`). If the tap fails, report the notification as shown and the tap as not checked.

- Never run `dumpsys notification --noredact`, because it prints the notification text.
- On a real device, do not run `android layout` or take a screenshot while the shade is open. The shade shows the user's other notifications.
- Put no notification text in the report, because it carries chat content.

When no notification arrives within a minute, check in this order:

1. The app was in the foreground.
2. Firebase: `adb -s <serial> logcat -d | grep -E 'Failed to find Firebase credentials|FCM registration token failed|Registering with FCM failed'`. The first line means the build has no Firebase keys. The others mean the device could not register with Firebase, for example without Google Play services or with wrong keys.
3. The menu shows "Request Push Permission", so the permission is not granted.
4. Google Play services are missing on the target.
5. None of the above: the site's push setup or a Firebase project mismatch. Ask the user to check the site. Do not report it as an SDK bug.

## 13. How to behave during a device test

A device test should finish without the user watching it. Act like a careful real user:

- Accept every consent and permission dialog. They are part of the normal flow. Examples: "Before We Continue" for Live Observation, and the Android notification permission (`permission_allow_button`) right after it.
- Retry a failed step up to three times, like a person would. Log each failed try with its error. The server can return short runs of 5xx errors.
- Stop only on a real blocker: a crash, a login form you have no credentials for, or the VPN being down. Then report what you saw.
- Never wait idle for an answer in the middle of a run. Everything you need was asked before the build. Live logs (step 8) are the only exception.

Start the report with one line: environment, build, device by model (write `apksim (experimental)` for apksim), Core (`released <version>` or `direct <branch>@<commit>`), and the engagement path when the test forced or checked one (step 9). Then list each scenario with its result. On apksim, a scenario outside "What apksim covers" gets "not covered on apksim", never "passed". Add screenshots or log excerpts for failures. Leave out device serials, site IDs, queue IDs, the Hub URL, visitor codes, notification text, tokens and token claims. List any `TEMP_TRACE` lines still in place, with file and line.

After a prod run, tell the user which prod keys are still in `local.properties`, by name only, and ask whether to restore the previous values. Do not restore them yourself, because the user may want to keep them.
