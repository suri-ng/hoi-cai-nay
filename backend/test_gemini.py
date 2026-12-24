import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import httpx

from gemini import APP_CONTRACT, DEFAULT_MODEL, GeminiAssistProvider, GeminiConfig, INTERACTIONS_URL
from main import app
from provider import ProviderUnavailable
from schemas import AssistRequest, ContextTurn


class GeminiAdapterTest(unittest.IsolatedAsyncioTestCase):
    def provider(self, handler):
        client = httpx.AsyncClient(transport=httpx.MockTransport(handler), trust_env=False)
        self.addAsyncCleanup(client.aclose)
        return GeminiAssistProvider(GeminiConfig("fixture-key", DEFAULT_MODEL, "User-authored prompt fixture."), client)

    async def test_sends_a_stateless_structured_interaction_and_validates_the_reply(self):
        def handle(request):
            self.assertEqual(str(request.url), INTERACTIONS_URL)
            self.assertEqual(request.headers["x-goog-api-key"], "fixture-key")
            self.assertEqual(request.headers["Api-Revision"], "2026-05-20")
            body = json.loads(request.content)
            self.assertEqual(body["model"], DEFAULT_MODEL)
            self.assertFalse(body["store"])
            self.assertTrue(body["system_instruction"].startswith("User-authored prompt fixture."))
            self.assertEqual(body["response_format"]["mime_type"], "application/json")
            self.assertNotIn("tools", body)
            self.assertEqual(json.loads(body["input"]), {
                "question": "Chỉ cuộc gọi.",
                "history": [{"role": "assistant", "text": "Bạn mất tiếng lúc nào?"}],
                "active_guide_id": "sound",
            })
            return self.reply({"status": "guide", "guide_id": "sound", "message": "Ta kiểm tra nhạc chuông nhé."})

        result = await self.provider(handle).assist(AssistRequest(
            question="Chỉ cuộc gọi.",
            history=[ContextTurn(role="assistant", text="Bạn mất tiếng lúc nào?")],
            active_guide_id="sound",
        ))
        self.assertEqual(result.status, "guide")
        self.assertEqual(result.guide_id, "sound")

    async def test_assist_loads_prompt_at_startup_and_forwards_it_to_gemini(self):
        question = "Tôi bực quá, điện thoại lại không kêu khi con gọi."
        reply = {
            "status": "clarify",
            "message": "Bỏ lỡ cuộc gọi dễ làm mình bực. Điện thoại có rung khi con gọi không?",
            "options": ["Có rung", "Không rung"],
        }

        with tempfile.TemporaryDirectory() as folder:
            local_prompt = os.environ.get("HOICAINAY_TEST_PROMPT_FILE")
            prompt_file = Path(local_prompt) if local_prompt else Path(folder) / "prompt.md"
            if local_prompt is None:
                prompt_file.write_text("Trả lời bằng tiếng Việt. Ghi nhận sự bực bội.", encoding="utf-8")
            prompt = prompt_file.read_text(encoding="utf-8-sig").strip()
            self.assertTrue(prompt)

            def handle(request):
                self.assertEqual(str(request.url), INTERACTIONS_URL)
                self.assertEqual(request.headers["x-goog-api-key"], "fixture-key")
                body = json.loads(request.content)
                self.assertEqual(body["system_instruction"], f"{prompt}\n\n{APP_CONTRACT}")
                self.assertEqual(json.loads(body["input"]), {"question": question})
                return self.reply(reply)

            fake_gemini = httpx.AsyncClient(transport=httpx.MockTransport(handle))
            async with httpx.AsyncClient(
                transport=httpx.ASGITransport(app=app), base_url="http://testserver"
            ) as api:
                with patch.dict(os.environ, {
                    "HOICAINAY_ASSIST_PROVIDER": "gemini",
                    "HOICAINAY_SYSTEM_PROMPT_FILE": str(prompt_file),
                    "GEMINI_API_KEY": "fixture-key",
                }, clear=True), patch("main.httpx.AsyncClient", return_value=fake_gemini):
                    async with app.router.lifespan_context(app):
                        response = await api.post("/assist", json={"question": question})

            self.assertEqual(response.status_code, 200)
            self.assertEqual(response.json(), reply)

    async def test_accepts_clarification_with_distinct_choices(self):
        provider = self.provider(lambda _: self.reply({
            "status": "clarify",
            "message": "Bạn mất tiếng lúc nào?",
            "options": ["Khi có cuộc gọi", "Khi phát video"],
        }))
        result = await provider.assist(AssistRequest(question="Tôi bị mất tiếng."))
        self.assertEqual(result.status, "clarify")
        self.assertEqual(result.options, ["Khi có cuộc gọi", "Khi phát video"])

    async def test_rejects_bad_output_instead_of_forwarding_it(self):
        request = AssistRequest(question="Wi-Fi")
        for response in (
            self.reply({"status": "guide", "guide_id": "android.settings.WIFI_SETTINGS", "message": "Mở thử."}),
            self.reply({"status": "clarify", "message": "Bạn nghe được gì?", "options": ["Có", "có"]}),
            self.reply({"status": "guide", "guide_id": "wifi", "message": "Mở thử.", "step_id": "ringtone"}),
            httpx.Response(200, json={"status": "completed", "steps": []}),
            httpx.Response(200, json={"status": "failed", "steps": []}),
            httpx.Response(429, json={"internal": "rate limited"}),
        ):
            with self.subTest(status=response.status_code):
                with self.assertRaises(ProviderUnavailable):
                    await self.provider(lambda _: response).assist(request)

    async def test_timeout_surfaces_as_a_provider_timeout(self):
        def timeout(request):
            raise httpx.ReadTimeout("fixture", request=request)

        with self.assertRaises(TimeoutError):
            await self.provider(timeout).assist(AssistRequest(question="Wi-Fi"))

    def test_requires_an_explicit_key_and_a_nonempty_prompt_file(self):
        with tempfile.TemporaryDirectory() as folder:
            prompt = Path(folder) / "prompt.md"
            prompt.write_text(" ", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "GEMINI_API_KEY"):
                GeminiConfig.from_environment({"HOICAINAY_SYSTEM_PROMPT_FILE": str(prompt)})
            env = {"GEMINI_API_KEY": "fixture-key", "HOICAINAY_SYSTEM_PROMPT_FILE": str(prompt)}
            with self.assertRaisesRegex(ValueError, "Fill in"):
                GeminiConfig.from_environment(env)
            prompt.write_text("Trả lời bằng tiếng Việt.", encoding="utf-8-sig")
            config = GeminiConfig.from_environment(env)
            self.assertEqual(config.system_prompt, "Trả lời bằng tiếng Việt.")
            self.assertEqual(config.model, DEFAULT_MODEL)

    @staticmethod
    def reply(payload):
        return httpx.Response(200, json={
            "status": "completed",
            "steps": [{"type": "thought"}, {
                "type": "model_output",
                "content": [{"type": "text", "text": json.dumps(payload, ensure_ascii=False)}],
            }],
        })
