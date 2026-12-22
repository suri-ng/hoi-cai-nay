# Hỏi cái này

A Vietnamese-first Android app for help with common smartphone problems. The bundled guides work offline and can open the relevant Android Settings page.

## Run on the Android Emulator

1. Open this repository in Android Studio and sync Gradle. Use a JDK 25 installation for the project’s Gradle daemon and install Android SDK Platform 37 with the SDK Manager.
2. In Device Manager, start an Android 15 (API 35) phone emulator, such as `HoiCaiNay_Test`. The app supports Android 10 (API 29) and later.
3. Select the `app` run configuration and the emulator, then click **Run**.
4. Type `Làm sao để chữ trên điện thoại to hơn?` or choose **Cỡ chữ**. Open **Mở cài đặt Màn hình**, then use Android Back to return to your step. Choose **Chưa được** to continue or **Được rồi** to finish.
5. Turn off internet access and try the **Wi-Fi** guide. Choose **Chưa được** twice and answer whether another device on the same network can get online. Close and reopen the app while a step is active to verify that it resumes there.

The red mic uses Android’s Vietnamese speech recognizer. You can review its draft before sending. In the emulator, turn on **Enable Host Microphone Access** under **Extended controls → Microphone**. The device’s voice services determine whether dictation and narration are available offline.

Choose **Cài đặt** from the top-right gear to change the reading speed. The app saves that preference and the active guide step on the device. Chat text and drafts are kept in the open session.

## Local assistance API

The debug app can talk to the local FastAPI service. See the [backend setup and Stage 6 checkpoint](backend/README.md) for the Python commands, API contract, emulator URL, and offline fallback check.

## Build and test from PowerShell

Run from the repository root with the Android SDK configured and JDK 25 available.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

The connected tests require a running emulator. See the [Settings navigation matrix](docs/settings-navigation.md) and the [project roadmap](PROJECT_PLAN.md).
