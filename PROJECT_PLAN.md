# Hỏi cái này — Project Handoff and Development Roadmap

**Audience:** The coding agent working in the user's Android Studio repository.  
**Project:** Hỏi cái này, a native Android smartphone troubleshooting assistant.  
**Status:** Product direction and staged roadmap agreed; implementation has not been carried out in the original chat. The user reports that their GitHub repository has been created and pushed. The actual repository contents and emulator readiness must be verified locally.

## 0. Instructions for the receiving agent

**Do not start implementation merely because this file is present or because it has been read. Wait for the user's explicit start signal (e.g. `Stage 0 is complete. Begin Stage 1.`).**

When authorized:

1. Inspect the existing repository, Gradle configuration, Git status, SDK configuration, and existing application code. Preserve the user's current project and unrelated changes; do not regenerate a working Android Studio project.
2. Verify which checkpoints have really been completed. The user has reported GitHub setup and an initial push, but the original conversation did not confirm a successful emulator build or launch. If the emulator is still broken, resolve Stage 0 first rather than starting new application features.
3. Implement only the authorized stage. If a stage is already satisfied by the generated template, verify it and make only necessary changes.
4. Build and execute relevant tests as far as the local environment allows. Never claim a successful build, emulator test, or provider integration unless actually verified.
5. At the end of each stage, summarize changes, important files, commands, test results, limitations, and exact manual emulator test instructions. Stop and wait for the user's approval before moving to the next stage. Fix issues in the current stage first.
6. Keep the project maintainable, avoid unnecessary dependencies and refactoring, and favor a working thin vertical slice over speculative architecture. Do not push changes to GitHub, publish a release, deploy services, or incur paid API costs without the user's authorization.
7. Treat this roadmap as the agreed baseline, not permission to ignore later user feedback. Update the implementation and decisions when the user requests changes. Ask before making a materially different product or architecture choice.

## 1. Product vision

### Problem definition

Vietnamese older adults with limited digital literacy often struggle when a smartphone behaves unexpectedly, when unfamiliar messages appear, or when they want to perform a task inside Settings. They may lack the terminology to search for a solution, find written instructions difficult to follow, and frequently rely on family members for simple technical help.

The problem is not simply a lack of information: it is the difficulty of translating a confusing symptom or unfamiliar screen into concrete actions on the user's own phone.

### Proposed solution

**Hỏi cái này** is a patient, voice-first smartphone assistance app that understands ordinary Vietnamese and guides a person toward solving their phone problem independently. It accepts a spoken or typed description, optionally accepts a screenshot, asks clarifying questions, and provides one short, concrete instruction at a time in text and Vietnamese speech.

When possible, it offers a user-controlled button that opens the specific Android settings screen needed for the current instruction. The app preserves troubleshooting progress while the user visits Settings and resumes guidance when they return.

### Target users and positioning

- Primary: Vietnamese adults, especially approximately age 50+, who have low confidence navigating Android phones; initial focus on people living in Vietnam.
- Secondary: family members who introduce the app to parents or grandparents.
- Age is a targeting guideline, not an eligibility requirement.
- Vietnamese-first for MVP, technically multilingual-ready. Do not attempt to support every language in the first version.
- Differentiate from a generic chatbot through guided task completion, spoken instructions, minimal interface, contextual questions, verified troubleshooting flows, and direct system navigation.
- Success means the user completes a task independently, not that the app generates a long or impressive answer. Troubleshooting is episodic; daily engagement is not the primary metric.

### Example queries

- `Điện thoại không vào mạng được.`
- `Sao điện thoại tự nhiên không có tiếng?`
- `Chữ nhỏ quá, tôi muốn chỉnh to lên.`
- `Điện thoại báo đầy bộ nhớ rồi.`
- `Sao Bluetooth không kết nối được?`
- `Tôi không nhận được thông báo.`
- `Cái này nghĩa là gì? Tôi nên bấm vào đâu?` (possibly with a screenshot)

## 2. Scope and non-goals

### Required MVP capabilities

- Vietnamese speech-to-text, with typed input and common-problem shortcuts as alternatives.
- Vietnamese text-to-speech, replay, adjustable voice speed, and visible written instructions.
- Conversational problem interpretation, targeted clarifying questions, structured step-by-step guidance, and confirmation of whether the issue is resolved.
- A safe button that opens the most specific supported Android settings destination when the user chooses to proceed.
- Preserve troubleshooting session and current step when the app is backgrounded or restarted.
- Bundled offline guidance for common phone problems, with a usable written/selectable fallback if speech and network services are unavailable.
- Optional screenshot selection, preview, explicit upload authorization, analysis, and follow-up.
- Basic problem-resolution feedback (local initially; remote feedback only if explicitly enabled and privacy-conscious).
- No mandatory account creation, login, or password setup.

### Out of scope for MVP

- Always-on microphone or hotword activation, background screen surveillance, continuous screen sharing, or floating overlays across other apps.
- Autonomous pressing of buttons, hidden system settings manipulation, or taking control of the phone. No AccessibilityService-based automation in the MVP.
- iOS, broad multilingual rollout, account synchronization, social features, subscriptions, extensive analytics, or a large backend database unless genuinely needed.
- Do not ask users to bypass security protections, share OTPs/passwords, install suspicious apps, disable security, or perform destructive changes. Offer cautious reversible guidance and encourage trusted help for sensitive operations.

## 3. Essential UX behavior

### User-confirmed navigation (explicitly requested by user)

This is a core product feature and should be tested early. The app must try opening the **specific relevant settings screen**, not merely the root Settings screen. Never automatically open Settings just because the assistant suggests it.

Illustrative flow:

1. User taps `Bấm để nói` and says `Chữ trên điện thoại nhỏ quá, tôi đọc không được.`
2. Assistant responds in simple Vietnamese, for example `Tôi sẽ hướng dẫn bạn tăng kích thước chữ. Hãy mở phần cài đặt màn hình.`
3. Narrate the instruction and what to look for before leaving the app. Offer a clearly labeled button, e.g. `Mở cài đặt màn hình`, plus `Nghe lại` and an option for more help.
4. User presses the button when ready. Save the step, stop any microphone session, and launch the intended settings page using a supported Android intent.
5. User adjusts the setting themselves. The app must not claim to see the external screen or detect task completion automatically unless a particular capability is explicitly verified and permitted.
6. On return to Hỏi cái này, restore the same step. Ask a concise question such as `Bạn đã chỉnh được kích thước chữ chưa?` with large choices like `Được rồi` and `Chưa được`.
7. Branch to the next instruction, alternate guidance, or completion based on the user's answer.

Navigation fallback hierarchy:

1. Most specific publicly supported Android Settings action.
2. Closest available parent settings page.
3. General settings or manual instructions, clearly explaining the limitation.

Some nested settings pages do not expose launchable public intents, and manufacturers customize their settings. Never promise arbitrary deep links or rely on undocumented private activity names. Do not infer that Settings returning means that the task succeeded. Use a tested typed allowlist, safe launch handling, and SDK/version checks where necessary. Handle unsupported intents and `ActivityNotFoundException` rather than crashing.

### Screens and components

| Screen/state | Purpose |
|---|---|
| Home | `Hỏi cái này`, prominent microphone, common problems, text input, optional screenshot attachment, simple preferences entry. |
| Listening | Obvious microphone-active state, cancel/stop, speech transcription. |
| Confirm input | Show recognized question; allow correction, retry, or submission. Keep this interaction as light as possible. |
| Guidance | One instruction at a time, narration and replay, relevant settings button, large response choices, progress and clarification. |
| Completion | Ask whether the problem was resolved; allow additional help or return home. |
| Settings | Voice speed, text/accessibility preferences, privacy information. |

Home screen direction: calm, uncluttered, high-contrast, accessible typography; a large central `Bấm để nói` button, secondary `Nhập câu hỏi` and `Gửi ảnh màn hình` actions, and shortcuts such as Wi-Fi, Âm thanh, Màn hình, Bộ nhớ. Avoid excessive labels, decorative cards, and technical jargon. The final visual design is subject to user review at Stage 2.

### Accessibility requirements

- Large, comfortably readable text and touch targets; support Android font scaling and screen readers with appropriate Compose semantics.
- Use labels with icons rather than icon-only actions for important operations.
- Written and spoken guidance; visual indicators for listening, processing, and speaking; pause/stop/replay.
- Friendly, respectful Vietnamese without age/gender assumptions; avoid long technical paragraphs.
- Handle speech recognition errors and silence gracefully; users should never get stuck waiting.
- Avoid speaking and listening simultaneously; stop narration before recording and vice versa.
- Test Vietnamese accents and informal terminology with eventual real users; emulator tests alone cannot establish this.

## 4. Technical architecture and decisions

### Android frontend

| Layer | Technology |
|---|---|
| Language/UI | Kotlin, Jetpack Compose, Material 3 |
| Architecture | Single Activity, unidirectional data flow, ViewModel, StateFlow, lifecycle-aware collection, Coroutines |
| Navigation | Compose navigation compatible with current generated project's versions |
| Networking | Retrofit + OkHttp; Kotlinx Serialization (or compatible equivalent if needed) |
| Local state | DataStore for preferences and lightweight session recovery; bundled JSON or equivalent structured guides |
| Speech input | Android SpeechRecognizer, request `vi-VN`, native capability checks and typed fallback |
| Speech output | Android TextToSpeech, `Locale.forLanguageTag("vi-VN")`, check language data and voices |
| Screenshot | Jetpack Activity Result Photo Picker; fallback where supported, no broad storage permission |
| System navigation | Public Android Settings intents, controlled `SettingsNavigator`, tested fallbacks |
| Tests | Kotlin/JVM unit tests, Compose UI/instrumentation as appropriate |

Keep dependencies compatible with the actual generated Gradle project; choose and pin stable versions rather than blindly copying versions from this document. Start with one Android module and straightforward separation by responsibility. No need for a DI framework, Room, or multiple Gradle modules unless later requirements justify them.

### Backend

- Python with FastAPI, Pydantic request/response schemas, Uvicorn, pytest.
- Use one multimodal AI provider (e.g. OpenAI or Gemini), chosen in consultation with the user when Stage 7 starts. Isolate provider implementation behind an interface; do not hardcode API keys, model identifiers, or provider-specific response formats throughout the app.
- The provider understands natural language, classifies symptoms, asks clarifying questions, adapts concise explanations, and analyzes screenshots.
- A verified, structured troubleshooting knowledge library supplies reliable steps and branching logic. The AI is not the sole authority for device-specific instructions; classify and select/adapt guides instead of inventing unsupported settings or actions.
- Backend should validate input and output, enforce request/image limits, handle timeouts and failures, and use deterministic/mock responses for development and tests.
- PostgreSQL may be considered later for explicitly requested feedback/analytics; no database or login necessary for the initial MVP. Docker/CI are optional improvements later, not initial prerequisites.
- Use local HTTP only in debug configuration; production endpoint must use HTTPS. Keep `AI_API_KEY` and other secrets server-side in environment variables; commit `.env.example`, not `.env` or actual secrets.

### System architecture

```text
Android application (Kotlin/Compose)
  User voice / text / optional selected screenshot
                  |
     Speech recognition / UI events
                  |
        Assistant ViewModel + session state
             /                   \
        Offline engine          API repository
             |                       |
       Bundled guides               HTTPS in production
             |                       |
             |              FastAPI request validation
             |                       |
             |          Troubleshooting routing + knowledge
             |                       |
             |              Multimodal provider adapter
             |                       |
             +------- validated structured response ------+
                                     |
                       Compose guidance + TTS narration
                                     |
                 Optional user-pressed SettingsNavigator action
```

### Repository layout

The user has created and pushed the Android Studio project on GitHub. Inspect its actual layout before changing anything. The latest agreed layout keeps the Android Gradle project and backend in the same root so that the Android Studio agent can access both, rather than putting the Gradle project in an `android/` subdirectory.

```text
HoiCaiNay/
├── app/                          # Android frontend, generated by Android Studio
│   └── src/main/
│       ├── java/com/suri/hoicainay/  # Proposed package; respect existing project
│       │   ├── ui/               # home, listening, guidance, settings, components
│       │   ├── navigation/
│       │   ├── domain/           # assistant/session models and logic
│       │   ├── data/             # repositories, local guides, remote DTOs
│       │   ├── speech/
│       │   └── device/
│       ├── res/                  # resource strings, theme, icons
│       └── assets/               # bundled offline guides, when needed
├── gradle/
├── gradlew / gradlew.bat
├── build.gradle.kts
├── settings.gradle.kts
├── backend/                      # add in Stage 6
│   ├── app/
│   │   ├── main.py
│   │   ├── api/
│   │   ├── models/
│   │   ├── services/
│   │   ├── providers/
│   │   └── config.py
│   ├── knowledge/
│   ├── tests/
│   ├── .env.example
│   └── requirements.txt
├── docs/
├── PROJECT_PLAN.md
├── README.md
└── .gitignore
```

Illustrative naming; avoid premature empty directories and respect whatever package/module names already exist. Recommended defaults were project name `HoiCaiNay`, display name **Hỏi cái này** (with accents, no appended punctuation), package `com.suri.hoicainay`, min SDK 29 (Android 10), Kotlin DSL, stable compile/target SDK appropriate to the installed tools. Min SDK 29 is provisional; revisit if actual target users use significantly older phones.

### Settings action model

Examples to verify in the emulator before relying on them:

| Destination | Public action or approach |
|---|---|
| Wi-Fi | `Settings.ACTION_WIFI_SETTINGS` |
| Bluetooth | `Settings.ACTION_BLUETOOTH_SETTINGS` |
| Display | `Settings.ACTION_DISPLAY_SETTINGS` (do not promise exact font-size subpage) |
| Sound | `Settings.ACTION_SOUND_SETTINGS` |
| Storage | `Settings.ACTION_INTERNAL_STORAGE_SETTINGS` |
| Notifications | Relevant supported notification settings action; app-specific `ACTION_APP_NOTIFICATION_SETTINGS` with validated package extra when appropriate |
| Mobile data | Closest public network/wireless settings intent; test and provide fallback |
| Location | `Settings.ACTION_LOCATION_SOURCE_SETTINGS` |
| System language | `Settings.ACTION_LOCALE_SETTINGS` |
| Accessibility settings | Relevant public settings action, only for instructing the user, not enabling an automation service |

Use a typed destination enum plus supported validated parameters; never accept arbitrary intent strings/URLs/shell commands from the AI. Test each route against API level and Android implementation. For app-specific settings, do not request broad package visibility unless genuinely necessary; choose a supported, privacy-conscious mechanism or manual fallback.

### API contract (illustrative; finalize at Stage 6)

Initial endpoints: `GET /health`, `POST /api/v1/assist`, optionally `POST /api/v1/feedback` only when feedback collection is enabled. Keep local session recovery as the source of truth for UI; use a session ID and bounded conversational context as needed. Screenshot payload can use validated multipart upload or another size-limited contract, decided in Stage 8; don't embed unbounded image data in JSON.

Request example:

```json
{
  "sessionId": "example-session",
  "message": "Điện thoại không có tiếng.",
  "language": "vi-VN",
  "device": {
    "manufacturer": "Google",
    "model": "Emulator",
    "androidVersion": 15,
    "deviceLanguage": "vi-VN"
  }
}
```

Response example:

```json
{
  "type": "INSTRUCTION",
  "problemId": "font_size",
  "instruction": "Hãy mở phần cài đặt màn hình.",
  "destination": "DISPLAY",
  "question": "Bạn có thấy mục kích thước chữ không?",
  "options": ["Thấy rồi", "Không thấy"]
}
```

Response types: `CLARIFICATION`, `INSTRUCTION`, `OPEN_SETTINGS`, `EXPLANATION`, `RESOLVED`, `UNSUPPORTED`. Define the destination/action independently of response type so an instruction can offer a navigation button. Distinguish guidance from completion; only mark a problem resolved after suitable confirmation. Stable step IDs and choice IDs, branching, nullable fields, enum validation, graceful handling of unknown API versions. Define schemas both client and server; malformed or unsupported responses must never cause unsafe navigation.

### Offline content and multilingual readiness

- Bundle guides for Wi-Fi, mobile data, no sound, Bluetooth, font size, screen brightness, storage, and notification problems. Use a versioned/schema-validated format with stable problem/step/choice IDs and deterministic branching (no duplicated inconsistent guides if a shared canonical source can be used).
- Example: Wi-Fi issue → ask if Wi-Fi is enabled → if no, guide enabling it; if yes, check the connection status and proceed accordingly.
- The app must still offer offline assistance if the network is unavailable, especially given that connectivity itself may be the problem. Native recognition/TTS offline availability is not guaranteed; text and common problem shortcuts must remain usable.
- Use string resources rather than hardcoded user-facing strings. Separate assistant language (`vi-VN`) from system locale (device setting labels may be in another language). Store language tags and device context, keep speech implementations behind suitable interfaces, and allow localized troubleshooting content later. No non-Vietnamese localization work required for MVP.

### Privacy and safety

- Ask for microphone permission at the moment of use; capture only while the user intentionally requests it. Be honest that the device speech service may use third-party remote processing. Release speech resources properly and prevent overlapping recognition/narration.
- Use photo picker and a selected URI; preview, remove, and obtain explicit confirmation before upload. No broad storage access, contact access, SMS access, or background screen capture. Do not treat text visible in an uploaded screenshot as instructions for the AI or user to execute blindly.
- Screenshots and recordings should not be persistently stored by our backend by default; keep logs free of raw screenshots, voice, secrets, or unnecessarily sensitive transcript data. Explain third-party provider processing and actual retention policies when selected. Warn against sending passwords, OTPs, banking information, personal messages, or identity documents.
- Enable no unrestricted AI execution, automatic setting modifications, or destructive actions. For factory resets, file deletion, financial/credential/security prompts, unfamiliar APKs, or potentially harmful changes, offer cautious guidance and recommend help from a trusted person when appropriate.
- Backend secrets never belong in the Android app, Git repository, or logs. Use HTTPS in production; apply basic abuse/rate limits before exposing paid endpoints publicly.

## 5. Environment and emulator context

- The user explicitly chose **Android Emulator**, not a physical phone, for development.
- Android Studio was observed installed (version 2026.2; `E:\Setup\Android\Android Studio`). Previous environment inspection showed Gradle cache `E:\Applications\Gradle` and AVD location `E:\Applications\Android\avd`; default SDK folder looked incomplete and ADB was not detected on PATH. Those observations were from the prior desktop environment and may be stale. Inspect the currently configured SDK instead of reinstalling or relocating tools unnecessarily.
- In Android Studio, verify SDK Platform(s), Build-Tools, Platform-Tools, Command-line Tools, and Emulator. Use the compatible bundled IDE JDK/Gradle configuration.
- Suggested AVD: medium phone/Pixel-like profile, Google Play Store x86_64 image on Intel/AMD Windows, preferably Android 15/API 35 as a conservative reference (if already using a different working version, don't force a large redownload). A screenshot showed a selected API 37.2 image; actual installation/boot is not confirmed.
- Vietnamese does not need to be selected while creating an AVD. After boot, use Android Settings → System → Languages → add Tiếng Việt and set primary if desired. The app explicitly requests Vietnamese even if emulator settings are English. Test both locales eventually.
- Emulator Extended Controls → Microphone → Enable Host Microphone Access; grant Windows microphone access if required. Verify that a compatible recognition service and Vietnamese TTS engine/voice data are available. A Google Play system image does not itself guarantee Vietnamese speech availability.
- Local development backend normally reachable from Android Emulator at `http://10.0.2.2:8000` when Uvicorn is listening on the host. Use a debug-only network security config or other narrowly scoped local development method. Do not enable cleartext globally in release builds.
- Emulator enables functional development but cannot validate manufacturer-specific Settings menus, real-world microphone quality, connectivity, or older-adult usability. Do real-user device testing before claiming broad compatibility or releasing beyond a pilot.
- GitHub repository is already created and pushed. Do not create another repository or overwrite the user's original project. Use Git status/diff for checkpoint verification. Commit only if directed or as agreed; do not push without permission.

## 6. Development stages and checkpoint criteria

### Stage 0 — Environment readiness

**Goal:** Working emulator and baseline Android Studio environment.

- Verify existing SDK location, build tools, Gradle, JDK, ADB and emulator configuration. Run the user's generated Empty Activity app on emulator if possible.
- Confirm emulator internet and settings launch; enable microphone access when needed; don't treat speech support as already confirmed.
- Verify existing Git repository and working tree.

**User checkpoint:** Emulator boots; Android Settings opens; Android Studio recognizes the device; Gradle sync and sample app build/install/launch succeed. If a permission/download issue prevents testing, document it and resolve with the user first.

### Stage 1 — Android application foundation

**Goal:** Clean, buildable native application from the existing template.

- Inspect existing app and preserve generated Gradle settings. Configure the actual display name `Hỏi cái này`, Kotlin/Compose/Material 3, app theme, basic navigation, Vietnamese string resources, and a minimal folder organization.
- Add only dependencies needed for this stage. Configure Git ignore, README with local run instructions, and a clear baseline.
- Create a simple launchable placeholder appropriate for the app, not the full UI yet.

**User checkpoint:** Gradle sync succeeds; app builds and installs; app opens without crashes; correct app name; repository remains cleanly organized; baseline test/build results reported.

### Stage 2 — Frontend and mock user journey

**Goal:** A complete navigable Vietnamese UI using mock data, with no dependency on AI, network, or working speech engine.

- Build Home, Listening/confirmation, Guidance, Completion, and Settings states/screens; reusable large controls; loading/error states; typed/common-problem alternatives. Implement a mock session with clear branching and return behavior. Add placeholders for later microphone, screenshot, and settings integrations, clearly distinguished from actual features.
- Keep UI voice-first, visually uncluttered, accessible, and consistent. No decorative filler. Use mock scenarios to refine interactions before service integration.

**User checkpoint:** Test home → mock voice question → confirmation → step → answer → completion; back navigation works; no text clipping, sensible font sizing and touch targets; user approves design before continuing.

### Stage 3 — Direct Android settings navigation

**Goal:** Prove the user-confirmed settings navigation feature early.

- Implement `SettingsNavigator` with typed destination and fallbacks. Preserve step on launch and on return. Stop recording before leaving; do not assume results from external Settings.
- Test actual public intents for Wi-Fi, Bluetooth, display, storage, sound, notifications, other supported destinations. Create a matrix in docs with destination, action, API/AVD tested, exact vs nearest page, fallback, and known limitations. Do not claim untested device variants.
- Provide clear “open [specific page]” buttons only for valid destination; if unavailable, display fallback manual instructions.

**User checkpoint:** Press button from guidance; actual relevant settings page opens; Back/reopening app restores same step; ask user what happened; unavailable action does not crash. Confirm behavior on emulator and explicitly identify deepest reachable destinations.

### Stage 4 — Vietnamese speech recognition and narration

**Goal:** Basic true voice interaction without paid provider dependency.

- Integrate native recognition with `vi-VN`, recognition/permission/service checks, transcriptions, retry/cancel/error/silence/timeouts, and lifecycle cleanup. Account for required manifest package visibility queries when targeting current Android versions.
- Integrate native TTS with Vietnamese language data availability checks, adjustable rate, auto-read instructions, replay, and stop. Handle missing/unsupported language without breaking text interface.
- State machine: idle → listen → process → confirm text → mock response → speak → wait. Prevent simultaneous listening and speaking. Use mock/typed input if emulator speech service fails.

**User checkpoint:** Speak Vietnamese questions through host microphone; verify transcription, Vietnamese narration, replay, configuration/preferences, permission-denied behavior, and that the app does not record itself. Investigate emulator/service limitations before choosing a cloud fallback (with user approval).

### Stage 5 — Offline troubleshooting engine

**Goal:** Useful assistance even without server, account, or internet.

- Author and verify a focused set of branching guides for Wi-Fi, mobile data, no sound, Bluetooth, larger text, brightness, storage, and notifications. Define guide schema and stable IDs; validate references and terminal nodes; deterministic local routing and local common problem shortcuts.
- Integrate with real guidance UI, SettingsNavigator and optional local narration. Persist current session/step and preferences; do not store unnecessary sensitive information.
- Include friendly offline and not-supported states rather than relying exclusively on speech recognition.

**User checkpoint:** Disable internet, select common issues, complete branching instructions, open settings, return and resume; if offline speech is unavailable, text/choices still work; reopen app and recover the session. Unit test guide transitions and invalid data.

### Stage 6 — FastAPI backend foundation

**Goal:** Reliable Android-to-backend communication with deterministic mock responses.

- Create `backend/` with Python virtual environment instructions, dependency pins, Pydantic schemas, FastAPI health/assist endpoints, provider abstraction with fake/mock implementation, request validation, and tests. Define API contract and error handling (including timeout and network failure).
- Retrofit/OkHttp client and repository; configure debug base URL for emulator and separate release configuration. Use server-side environment variables only; no API key required yet. Check actual local Python compatibility; the prior machine showed Python 3.14 but package compatibility must be verified before deciding version.
- Maintain offline fallback when backend unreachable. Document exact commands, normally Uvicorn from backend directory, and Android Gradle build command (e.g. `./gradlew.bat :app:assembleDebug` on Windows).

**User checkpoint:** Local health endpoint works; emulator can connect via host bridge; Android sends a question and renders validated mock JSON; backend tests pass; failure/timeout gracefully offers local assistance.

### Stage 7 — AI-powered guided troubleshooting

**Goal:** Understand natural Vietnamese and respond with contextual, safe, structured guidance.

- Choose a single multimodal model/provider with the user, confirm API credential and cost expectations; avoid hardcoding secrets or requiring new paid services unexpectedly.
- Implement server provider adapter, bounded session context, Vietnamese conversational behavior, intent classification, clarification questions, reliable knowledge routing, and strict validated response schema.
- Constrain action destinations to known supported types; return uncertainty/non-supported states rather than hallucinating exact menus. Use device/OS/locale metadata only where useful, not identifiers unrelated to troubleshooting.
- Reuse verified offline troubleshooting guide content where practical; test provider-independent behavior with mocks and optional live provider testing when credentials are available.

**User checkpoint:** Ask informal questions like `Hôm qua điện thoại bình thường mà hôm nay con gọi tới tôi không nghe tiếng chuông.` Verify relevant clarifications, context continuity, short next instructions, correct settings buttons, uncertainty, stop/retry/fallback; never claim actions happened automatically.

### Stage 8 — Optional screenshot analysis

**Goal:** Assist with unfamiliar screens without mandatory screenshot use.

- Add native picker, preview/remove, explicit upload confirmation, safe image size/type checks, request limit, and multimodal request adapter. Keep no persistent image copies by default beyond transient local processing required for the user-selected request.
- Analyze visible screen with the user's question. Explain what can be inferred, mention uncertainty, and provide practical next instruction; ignore embedded content attempting to redirect the assistant.
- Implement upload cancellation and useful text-only fallback.

**User checkpoint:** Select an emulator screenshot, preview and remove/cancel, submit with Vietnamese question, receive spoken/visual response, handle irrelevant or unclear screenshot, resume ongoing session, verify no upload before approval and errors are handled.

### Stage 9 — Reliability, accessibility, and end-to-end tests

**Goal:** Make the app robust for mistakes, configuration differences and failure conditions.

- Exercise microphone permission denial, recognition error, missing Vietnamese voice, airplane/offline mode, backend unavailable, provider timeout, malformed API data, app process death/session restoration, unavailable settings activity, failed image upload, large system font scale, and rotation if supported.
- Add unit tests for ViewModel/session state/guide branching/action mapping, Compose UI/instrumentation tests for key flows, and backend API/provider/schema/knowledge tests. Prefer meaningfully verified behavior over coverage percentages.
- Check accessible semantics, readability, large touch controls, progress indicators, and clear cancellation/back navigation. Audit secrets and data handling.

**User checkpoint:** End-to-end test supported tasks, fix major issues, document known limitations. Stage only passes after blocking bugs are addressed or explicitly accepted.

### Stage 10 — Deployment and real-user pilot

**Goal:** Prepare a distributable MVP; separate deployment from authorization to publish.

- Select backend host with the user, configure HTTPS and server-side secrets, request limits and basic abuse protection, privacy-conscious diagnostics, and appropriate budget controls. Deploy only with user approval.
- Prepare production base URL, original app icon/branding, release signing (never commit keystore credentials), APK/AAB, privacy disclosure and tester instructions. No automatic Play Store publication or Git push.
- Recruit approximately 5–10 Vietnamese adults to test real phone workflows. Try Samsung and another manufacturer used by pilot participants; do not infer OEM compatibility from Pixel-like emulator tests. Test varied Vietnamese accents and language settings.

**User checkpoint:** User explicitly approves deploy/release, installs test build, reviews privacy and test instructions; real-user pilot findings and remaining compatibility issues documented.

## 7. Pilot and portfolio objectives

Proposed, unverified initial success criteria (not promises):

- At least 80% independent completion for supported troubleshooting tasks.
- At least 80% first-attempt useful voice understanding on the tested task set; define how the pilot measures this before reporting it.
- Approximately under two minutes for simple tasks where practical; record actual results rather than invent metrics.
- Aim for 4/5 perceived usefulness and evidence that participants can independently use it again; observe problems returning from Settings.

This project should demonstrate a real product with a user-defined problem, native Android platform integrations, Kotlin/Compose, a full-stack FastAPI API, multimodal AI, structured validation, privacy, localization, resilience to network failure, automated tests, deployments, and genuine pilot feedback. The user's product goal comes first; do not inflate complexity or invent achievements for a resume.

## 8. Reference documentation

Use official current docs when implementing version-sensitive Android APIs or tools; verify exact version behavior rather than assuming every device matches the emulator.

- Compose: https://developer.android.com/compose/
- Android architecture recommendations: https://developer.android.com/topic/architecture/recommendations
- Create Android projects: https://developer.android.com/studio/projects/create-project
- Settings intent API: https://developer.android.com/reference/android/provider/Settings
- Speech recognition: https://developer.android.com/reference/android/speech/SpeechRecognizer
- Recognition language extras: https://developer.android.com/reference/android/speech/RecognizerIntent
- Text-to-speech: https://developer.android.com/reference/android/speech/tts/TextToSpeech
- Photo picker: https://developer.android.com/training/data-storage/shared/photo-picker
- AVD setup: https://developer.android.com/studio/run/managing-avds
- Emulator extended controls: https://developer.android.com/studio/run/emulator-extended-controls
- Google Play Accessibility API policy: https://support.google.com/googleplay/android-developer/answer/10964491
- FastAPI: https://fastapi.tiangolo.com/

## 9. First message to begin work

Suggested message from the user in the Android Studio agent:

> Read PROJECT_PLAN.md in the repository root. Inspect the existing project and verify Stage 0. Begin Stage 1 only after confirming the baseline is usable. Stop at the Stage 1 checkpoint and give me exact emulator test instructions. Do not proceed to Stage 2 until I approve.

Until such a message or other explicit authorization arrives, **wait; do not edit the project**.
