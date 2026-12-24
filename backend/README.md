# Local assistance API

Run these commands from the `backend` directory in PowerShell. They use Python 3.14 and an isolated environment.

```powershell
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install --only-binary=:all: -r requirements-dev.txt
.\.venv\Scripts\python.exe -m unittest discover -v
.\.venv\Scripts\python.exe -m uvicorn main:app --host 127.0.0.1 --port 8000
```

In a second terminal on the host, check both endpoints.

```powershell
Invoke-RestMethod http://127.0.0.1:8000/health
Invoke-RestMethod http://127.0.0.1:8000/assist -Method Post `
  -ContentType 'application/json; charset=utf-8' `
  -Body (@{question = 'Làm sao để chữ trên điện thoại to hơn?'} | ConvertTo-Json)
```

## API contract

| Endpoint | Result |
| --- | --- |
| `GET /health` | `200` with `{"status":"ok"}` |
| `POST /assist` | Accepts `{"question":"…"}` as JSON. The trimmed question must contain 1–300 characters. Optional `history` holds up to six `{role, text}` messages. Optional `active_guide_id` identifies the current bundled guide. |
| Guide reply | `200` with `{"status":"guide","guide_id":"text_size","message":"Ta cùng chỉnh chữ to hơn cho dễ đọc nhé."}` |
| Clarification | `200` with `{"status":"clarify","message":"Bạn mất tiếng lúc nào?","options":["Khi gọi","Khi phát video"]}` |
| Unsupported reply | `200` with `{"status":"unsupported","message":"…"}` |
| Screenshot reply | `200` with `{"status":"screen","message":"…","steps":["…"]}`. Android numbers the one or two steps and reads them aloud. |
| Request exceeds the body limit | `413` with `{"code":"request_too_large"}` |
| Invalid JSON or fields | `422` with `{"code":"invalid_request"}` |
| Provider timeout or unavailability | `503` with `{"code":"provider_timeout"}` or `{"code":"provider_unavailable"}` |

Guide IDs are `wifi`, `mobile_data`, `sound`, `bluetooth`, `text_size`, `brightness`, `storage`, `notifications`, `location`, `language`, and `accessibility`. For the sound guide, an optional `step_id` of `ringtone` opens the verified incoming-call step directly. The Android app validates replies and uses its bundled catalog for text, choices, and Settings buttons.

The API processes the submitted question and recent context in memory. The provider has a ten-second deadline. Android allows up to twelve seconds for the request and offers bundled guidance if the service fails or returns an invalid reply. Stop cancels the pending reply on the phone. Retry sends the same question again.

## Gemini and your system prompt

The backend starts with the deterministic mock provider. Gemini runs only when you set `HOICAINAY_ASSIST_PROVIDER=gemini` in the backend environment. It uses the stable Gemini 3.5 Flash-Lite model by default. You can override the model with `HOICAINAY_GEMINI_MODEL`. [Model capabilities and pricing](https://aistudio.google.com/docs/models/gemini-3.5-flash-lite)

Write your tone, wording, and reply rules in `backend/system_prompt.local.md`. This file is ignored by Git. Set `HOICAINAY_SYSTEM_PROMPT_FILE` to use a different UTF-8 file. The adapter supplies the response schema and the IDs Android can open.

To activate Gemini later, set `GEMINI_API_KEY` in the backend process environment, fill in the prompt file, select the Gemini provider, and restart Uvicorn. API keys stay on the backend. The adapter sends the latest question and bounded context with `store: false`, and each request has an output-token limit. [Gemini interaction storage settings](https://aistudio.google.com/docs/interactions-overview#data-storage-retention)

The automated tests use the mock provider or a fake HTTP transport. For a screenshot request, Android submits one optional `screenshot` object with `mime_type: "image/jpeg"` and base64 `data`. Both sides enforce a 1 MiB JPEG limit and a 1,600-pixel maximum edge. The backend caps the JSON body before parsing it and validates the image bytes before forwarding. Gemini receives the image inline with the question and text history. The app and server keep the attachment in memory for the request and exclude it from chat history and retries. A disconnected image request cancels the backend's pending provider call.

## Stage 7 Android checkpoint

Build and run the debug app from the repository root.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

The Android Emulator reaches the host service at `http://10.0.2.2:8000/`. Send `Làm sao để chữ trên điện thoại to hơn?` and look for `Ta cùng chỉnh chữ to hơn cho dễ đọc nhé.` above the text-size instructions. Stop Uvicorn with Ctrl+C and send the question again. The app should show the connection fallback and keep the text-size guide available. Shortcut tiles work without the service.

With the mock backend running, send `Hôm qua điện thoại bình thường mà hôm nay con gọi tới tôi không nghe tiếng chuông.` Select **Không nghe chuông cuộc gọi**. The app should show the ringtone guide and a button for Android Sound settings.

To test **Dừng trả lời** and **Thử lại** with an eight-second mock delay, stop the regular server and run this from `backend` in PowerShell.

```powershell
$env:HOICAINAY_ASSIST_PROVIDER = 'mock'
.\.venv\Scripts\python.exe -m uvicorn test_main:delayed_mock_app --factory --host 127.0.0.1 --port 8000
```

## Stage 8 Android checkpoint

With the mock backend running, tap **Đính kèm ảnh** to choose a PNG or JPEG screenshot. You can tap **Xem ảnh** to preview it or **Bỏ ảnh** to remove it. Enter a question and tap Send, then confirm **Gửi ảnh và câu hỏi**. The mock acknowledges the upload and asks for the heading it could not verify. If you were following a bundled guide, **Tiếp tục hướng dẫn trước** returns to its current step. For the delayed mock, **Dừng gửi yêu cầu** stops waiting and **Thử lại chỉ bằng chữ** leaves the image out of the next request.

Release builds use bundled guides by default. Set `-PhoiCaiNayReleaseApiUrl=https://example.com/` at build time to configure a release endpoint. That URL is public configuration. Keep any future provider credentials in server-side environment variables.
