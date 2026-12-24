# Stage 9 testing and limitations

The app is a single Compose module. Local Android tests use JUnit 4 and MockWebServer. Device tests use the Compose test APIs and Android's `UiAutomation` for Settings handoffs. The backend uses Python's `unittest`, an in-process ASGI client, and a fake Gemini HTTP transport. ViewModel recovery tests use an isolated preference store and a fake request function.

## Run the suites

From the project root in PowerShell, use the Gradle wrapper to build the debug APK and its test APK and run the local Android suite.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest
```

From `backend`, run the Python suite. Set the test variable to exercise the local prompt file, or omit it to use the prompt fixture.

```powershell
$env:HOICAINAY_TEST_PROMPT_FILE = 'system_prompt.local.md'
.\.venv\Scripts\python.exe -m unittest discover -v
```

For device tests, start the local mock server using the [backend instructions](../backend/README.md) and select the test emulator. This Gradle option keeps both APKs installed after the run. [Android Gradle Plugin option](https://android.googlesource.com/platform/tools/base/+/0b84276a23655c36c4fc915ee6de9f817e49b45e/build-system/gradle-core/src/main/java/com/android/build/gradle/options/BooleanOption.kt)

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest '-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true'
```


## What the tests cover

| Area | Coverage |
| --- | --- |
| Chat and bundled guides | Draft editing, unsupported questions, branching, retry, request cancellation, and activity recreation. |
| Session recovery | A failed screenshot keeps the previous guide when the question has no local match. Retry leaves the image out. A fresh ViewModel restores the guide step and reading speed without the draft, image, or conversation. |
| Speech and accessibility | Recognition error messages, the missing Vietnamese voice message, readable guidance when Settings is unavailable, and visible voice, attachment, and Send controls at 200% font scale in a narrow layout. |
| Network and API | Unavailable service, malformed replies, timeouts, strict guide routing, stale or invalid response fields, image validation, and provider cancellation on disconnect. |
| Screenshot consent | Closing a preview leaves it unsent. Removing the screenshot allows a text-only send. Upload requires explicit confirmation. |
| Settings navigation | Verified destinations and a separate device test for opening a system Settings page and returning to the app. |

## Verification on the Android 15 emulator

The debug APKs built successfully. All 22 backend tests and 30 Android unit tests passed. The device logs record 15 started and 15 finished tests with no failures, including the Settings open-and-return test that timed out in Stage 8. The Android Studio Gradle call timed out while collecting the suite result, so the device count comes from the per-test logs.

## Permissions and data handling

Microphone access is requested from the mic button, and the app checks the grant before starting recognition. The Photo Picker grants access to the selected screenshot without broad library permissions. The main manifest declares no location, contacts, or general media permission. The debug backend exception is scoped to the emulator host address. A configured release endpoint must use HTTPS.

The app persists the current guide, step, and reading speed in private preferences and excludes that file from backup and transfer. Chat drafts and screenshots remain in memory. A confirmed request can include the question, up to six recent text turns, and one resized image. The Gemini key comes from the backend environment, and the local prompt file is ignored by Git. The app and backend keep no intentional disk copies of chat text or uploaded images. Android speech services and the configured provider have their own data handling.

## Known limits

- The emulator stayed on its boot screen after the suite. A fresh microphone permission denial, an airplane-mode walkthrough, and a cold relaunch after a real process kill remain to be checked on a responsive device. The suite verifies the relevant error handling, offline guide fallback, and restoration from a fresh ViewModel.

- The mock verifies request and response handling, including prompt delivery. Gemini's live visual recognition and adherence to the prompt need a live evaluation.
- Recognition and narration depend on the Android services and Vietnamese voice data installed on the device. Missing voice data and recognition failures are covered with controlled error cases.
- System Settings labels and destinations vary across Android versions and device manufacturers. The automated launch checks use an Android 15 emulator. OEM validation belongs to the real-device pilot.
- Rotation keeps the current in-memory conversation when Android recreates the activity. After process death, only the guide step and reading speed are restored.
