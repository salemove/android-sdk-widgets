# Glia Widgets Android SDK

The Widgets SDK gives Android apps a ready UI for chat, audio and video calls, and secure conversations.
It runs on top of the Glia Core SDK and is published to Maven Central as `com.glia:android-widgets`.
To add it to your app, read the [Android developer docs](https://developer.glia.com/api-usage-refs/android-api).

## Development setup

1. Install [Android Studio](https://developer.android.com/studio) and open this project once.
   Studio installs the Android SDK and writes `sdk.dir` into `local.properties`.
   The SDK holds the build tools and Android platforms Gradle uses.
   Without `sdk.dir`, Gradle fails with "SDK location not found". You can set `ANDROID_HOME` instead.
2. Put `<sdk>/platform-tools` and `<sdk>/emulator` on your `PATH`, so `adb` and `emulator` work in a terminal.
   On macOS the default SDK location is `~/Library/Android/sdk`.
   `adb` installs the app and talks to phones and emulators. `emulator` runs a virtual phone (an AVD) on this computer.
3. Install a JDK 21 and set `JAVA_HOME` for `./gradlew` in a terminal. Java runs Gradle.
   The build uses a Java 21 toolchain, and Gradle does not download one. It finds a JDK 21 installed in a standard location.
   Gradle itself can run on the JDK inside Android Studio (`Android Studio.app/Contents/jbr/Contents/Home` on macOS).
   Recent Studio versions bundle a newer JDK than 21, so the toolchain still needs a separate JDK 21.
   On macOS, `/usr/libexec/java_home -v 21` shows whether one is installed.
   The published AAR targets Java 17, so integrators can still build with JDK 17.
4. Install the [Android CLI](https://developer.android.com/tools/agents/android-cli/download), then run `android init`.
   It installs the android-cli skill for AI agents. Run `android update` from time to time.
   The CLI lets an agent read and tap the screen with fewer tokens, and it runs apksim.
   apksim runs the app on this computer without an emulator. It is experimental and covers only app start, how a screen looks and a chat reaching the queue ([What apksim covers](.claude/skills/test-app/references/apksim.md#what-apksim-covers)).
5. Configure the test app in `app/`. It reads these keys from `local.properties` or from environment variables:
   - `GLIA_SITE_ID` and `GLIA_QUEUE_ID`: needed to start an engagement.
   - `GLIA_REGION`: `us`, `eu`, or a custom domain. It defaults to `beta`.
   - Optional: `GLIA_JWT`, for authentication and Secure Conversations.
   - Optional, for push tests: `FIREBASE_PROJECT_ID`, `FIREBASE_API_KEY`, and `FIREBASE_APP_ID_DEBUG` for the debug build or `FIREBASE_APP_ID` for the release build.
     The site needs push set up for the same Firebase project.

   A key in `local.properties` wins over the environment variable with the same name.
   `local.properties` is gitignored. Keep your values there and never commit them.
6. To build against a local Core SDK checkout, set `dependency.coreSdk.useDirect=true` in `local.properties`.
   Only the debug build uses it. See "Local Core SDK Substitution" in [docs/claude-reference.md](docs/claude-reference.md).

Check the setup:

```
.claude/skills/test-app/scripts/check-env.sh
./gradlew :app:assembleDebug
```

The script prints a checklist and exits 0 when every required tool is there. It also shows which config keys are set, without their values. Pass `tools`, `devices` or `config` to print only that section. The build ends with `BUILD SUCCESSFUL`.

## More

- [.claude/DEVELOPER_GUIDE.md](.claude/DEVELOPER_GUIDE.md): tools for AI agents, such as the GitHub CLI and the Android CLI
- [CONTRIBUTING.md](CONTRIBUTING.md): how we handle outside contributions
- [docs/](docs/): reference notes and the theming migration guide
