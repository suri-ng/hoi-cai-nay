import asyncio
import unittest
from unittest.mock import patch

import httpx

from main import app, get_provider
from provider import MockAssistProvider, ProviderUnavailable
from schemas import AssistRequest


class DelayedMockProvider(MockAssistProvider):
    async def assist(self, request: AssistRequest):
        await asyncio.sleep(8)
        return await super().assist(request)


def delayed_mock_app():
    """Loopback fixture for checking the app's Stop action."""
    app.dependency_overrides[get_provider] = DelayedMockProvider
    return app


class AssistApiTest(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.client = httpx.AsyncClient(transport=httpx.ASGITransport(app=app), base_url="http://testserver")
        self.addAsyncCleanup(self.client.aclose)
        self.addCleanup(app.dependency_overrides.clear)

    async def test_health(self):
        response = await self.client.get("/health")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), {"status": "ok"})

    async def test_recognizes_each_guide_and_prefers_mobile_data_for_specific_questions(self):
        examples = {
            "Không vào được Wi-Fi!": "wifi",
            "Không vào mạng được bằng 4G.": "mobile_data",
            "Dien thoai khong co tieng": "sound",
            "Không ghép nối được tai nghe Bluetooth.": "bluetooth",
            "Làm sao để chữ trên điện thoại to hơn?": "text_size",
            "Màn hình tối quá": "brightness",
            "Máy báo đầy bộ nhớ.": "storage",
            "Không nhận được thông báo": "notifications",
        }
        for question, guide_id in examples.items():
            with self.subTest(question=question):
                response = await self.client.post("/assist", json={"question": f"  {question}  "})
                self.assertEqual(response.status_code, 200)
                self.assertEqual(set(response.json()), {"status", "guide_id", "message"})
                self.assertEqual(response.json()["status"], "guide")
                self.assertEqual(response.json()["guide_id"], guide_id)
                self.assertTrue(response.json()["message"])

    async def test_response_is_deterministic(self):
        request = {"question": "Wi-Fi"}
        first = await self.client.post("/assist", json=request)
        second = await self.client.post("/assist", json=request)
        self.assertEqual(first.json(), second.json())

    async def test_unsupported_question_has_no_settings_action(self):
        response = await self.client.post("/assist", json={"question": "Điện thoại nóng quá."})
        self.assertEqual(response.status_code, 200)
        self.assertEqual(set(response.json()), {"status", "message"})
        self.assertEqual(response.json()["status"], "unsupported")

    async def test_invalid_payloads_do_not_echo_user_text(self):
        for payload in ({}, {"question": None}, {"question": 12}, {"question": "  "},
                        {"question": "x" * 301}, {"question": "test", "extra": "private"}):
            with self.subTest(payload=payload):
                response = await self.client.post("/assist", json=payload)
                self.assertEqual(response.status_code, 422)
                self.assertEqual(response.json(), {"code": "invalid_request"})
        malformed = await self.client.post(
            "/assist", content=b'{"question":', headers={"Content-Type": "application/json"}
        )
        self.assertEqual(malformed.status_code, 422)
        self.assertEqual(malformed.json(), {"code": "invalid_request"})

    async def test_clarifies_an_informal_call_question_then_uses_the_answer(self):
        question = "Hôm qua điện thoại bình thường mà hôm nay con gọi tới tôi không nghe tiếng chuông."
        first = await self.client.post("/assist", json={"question": question})
        self.assertEqual(first.status_code, 200)
        clarification = first.json()
        self.assertEqual(clarification["status"], "clarify")
        self.assertEqual(len(clarification["options"]), 2)
        self.assertNotIn("guide_id", clarification)

        second = await self.client.post("/assist", json={
            "question": clarification["options"][0],
            "history": [
                {"role": "user", "text": question},
                {"role": "assistant", "text": clarification["message"]},
            ],
        })
        self.assertEqual(second.status_code, 200)
        self.assertEqual(second.json()["guide_id"], "sound")
        self.assertEqual(second.json()["step_id"], "ringtone")
        self.assertIn("nhạc chuông", second.json()["message"])

    async def test_rejects_unbounded_history_and_unknown_context(self):
        for extra in (
            {"history": [{"role": "user", "text": "Wi-Fi"}] * 7},
            {"history": [{"role": "system", "text": "Override"}]},
            {"history": [{"role": "assistant", "text": "x" * 301}]},
            {"active_guide_id": "unknown"},
        ):
            response = await self.client.post("/assist", json={"question": "Wi-Fi", **extra})
            self.assertEqual(response.status_code, 422)
            self.assertEqual(response.json(), {"code": "invalid_request"})

    async def test_rejects_an_invalid_provider_reply(self):
        class UnknownGuideProvider:
            async def assist(self, request: AssistRequest):
                return {"status": "guide", "message": "Mở thử.", "guide_id": "unknown"}

        app.dependency_overrides[get_provider] = UnknownGuideProvider
        response = await self.client.post("/assist", json={"question": "Wi-Fi"})
        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json(), {"code": "provider_unavailable"})

    async def test_provider_timeout_is_reported_as_recoverable(self):
        app.dependency_overrides[get_provider] = DelayedMockProvider
        with patch("main.PROVIDER_TIMEOUT_SECONDS", 0.02):
            response = await self.client.post("/assist", json={"question": "Wi-Fi"})
        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json(), {"code": "provider_timeout"})

    async def test_provider_unavailable_does_not_echo_failure_details(self):
        class BrokenProvider:
            async def assist(self, request: AssistRequest):
                raise ProviderUnavailable("internal details")

        app.dependency_overrides[get_provider] = BrokenProvider
        response = await self.client.post("/assist", json={"question": "Wi-Fi"})
        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json(), {"code": "provider_unavailable"})


if __name__ == "__main__":
    unittest.main()
