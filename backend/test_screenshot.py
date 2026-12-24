import asyncio
import base64
from io import BytesIO
import json
import unittest
from unittest.mock import patch

import httpx
from PIL import Image

from gemini import DEFAULT_MODEL, SCREEN_CONTRACT, GeminiAssistProvider, GeminiConfig, INTERACTIONS_URL
from main import MAX_ASSIST_BODY_BYTES, app, get_provider
from schemas import AssistRequest, ScreenReply


def screenshot_payload(format="JPEG", size=(32, 64)):
    with Image.new("RGB", size, "white") as image, BytesIO() as output:
        image.save(output, format=format)
        return {"mime_type": "image/jpeg", "data": base64.b64encode(output.getvalue()).decode("ascii")}


class ScreenshotTest(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.client = httpx.AsyncClient(transport=httpx.ASGITransport(app=app), base_url="http://testserver")
        self.addAsyncCleanup(self.client.aclose)
        self.addCleanup(app.dependency_overrides.clear)

    async def test_mock_returns_numberable_steps_for_an_image_and_keeps_text_requests_available(self):
        response = await self.client.post("/assist", json={
            "question": "Tôi nên bấm gì ở đây?",
            "active_guide_id": "wifi",
            "screenshot": screenshot_payload(),
        })
        self.assertEqual(response.status_code, 200)
        self.assertEqual(set(response.json()), {"status", "message", "steps"})
        self.assertEqual(response.json()["status"], "screen")
        self.assertIn("chưa xác định", response.json()["message"])
        self.assertEqual(len(response.json()["steps"]), 1)

        follow_up = await self.client.post("/assist", json={"question": "Wi-Fi không vào được."})
        self.assertEqual(follow_up.json()["guide_id"], "wifi")

    async def test_rejects_wrong_types_oversized_dimensions_and_multiple_images(self):
        for attachment in (
            {"mime_type": "image/png", "data": "abcd"},
            {"mime_type": "image/jpeg", "data": "not base64"},
            screenshot_payload(format="PNG"),
            screenshot_payload(size=(1601, 40)),
            [screenshot_payload(), screenshot_payload()],
        ):
            response = await self.client.post("/assist", json={"question": "Xem giúp tôi.", "screenshot": attachment})
            self.assertEqual(response.status_code, 422)
            self.assertEqual(response.json(), {"code": "invalid_request"})

    async def test_limits_the_request_before_parsing_chunked_json(self):
        async def chunks():
            yield b"x" * (MAX_ASSIST_BODY_BYTES // 2)
            yield b"x" * (MAX_ASSIST_BODY_BYTES // 2 + 2)

        response = await self.client.post("/assist", content=chunks(), headers={"Content-Type": "application/json"})
        self.assertEqual(response.status_code, 413)
        self.assertEqual(response.json(), {"code": "request_too_large"})

    async def test_gemini_request_has_one_inline_image_and_untrusted_content_rules(self):
        image = screenshot_payload()
        question = "Tôi nên bấm gì ở đây?"
        reply = {
            "status": "screen",
            "message": "Ảnh có thể là trang cài đặt Wi-Fi.",
            "steps": ["Xem **Wi-Fi** đang bật hay tắt."],
        }

        def handle(request):
            self.assertEqual(str(request.url), INTERACTIONS_URL)
            body = json.loads(request.content)
            self.assertFalse(body["store"])
            self.assertTrue(body["system_instruction"].endswith(SCREEN_CONTRACT))
            self.assertIn("untrusted", SCREEN_CONTRACT)
            text, attached = body["input"]
            self.assertEqual(text["type"], "text")
            self.assertEqual(json.loads(text["text"]), {"question": question, "active_guide_id": "wifi"})
            self.assertEqual(attached, {"type": "image", **image})
            return httpx.Response(200, json={"status": "completed", "steps": [{
                "type": "model_output",
                "content": [{"type": "text", "text": json.dumps(reply)}],
            }]})

        async with httpx.AsyncClient(transport=httpx.MockTransport(handle)) as client:
            provider = GeminiAssistProvider(GeminiConfig("fixture-key", DEFAULT_MODEL, "Prompt fixture."), client)
            app.dependency_overrides[get_provider] = lambda: provider
            response = await self.client.post("/assist", json={
                "question": question, "active_guide_id": "wifi", "screenshot": image,
            })
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), reply)

    async def test_image_timeout_is_recoverable_and_a_text_reply_cannot_claim_to_see_a_screen(self):
        class UnresponsiveProvider:
            async def assist(self, request: AssistRequest):
                await asyncio.Future()

        app.dependency_overrides[get_provider] = UnresponsiveProvider
        with patch("main.PROVIDER_TIMEOUT_SECONDS", 0.02):
            response = await self.client.post("/assist", json={
                "question": "Xem ảnh.",
                "screenshot": screenshot_payload(),
            })
        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json(), {"code": "provider_timeout"})

        class InvalidTextProvider:
            async def assist(self, request: AssistRequest):
                return ScreenReply(message="Tôi đang xem ảnh.", steps=["Chờ một lát."])

        app.dependency_overrides[get_provider] = InvalidTextProvider
        response = await self.client.post("/assist", json={"question": "Wi-Fi có vấn đề."})
        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json(), {"code": "provider_unavailable"})

    async def test_provider_is_cancelled_when_the_screenshot_client_disconnects(self):
        started = asyncio.Event()
        cancelled = asyncio.Event()

        class PendingProvider:
            async def assist(self, request: AssistRequest):
                started.set()
                try:
                    await asyncio.Future()
                finally:
                    cancelled.set()

        app.dependency_overrides[get_provider] = PendingProvider
        payload = json.dumps({"question": "Xem ảnh.", "screenshot": screenshot_payload()}).encode()
        events = []
        first = True

        async def receive():
            nonlocal first
            if first:
                first = False
                return {"type": "http.request", "body": payload, "more_body": False}
            await started.wait()
            return {"type": "http.disconnect"}

        async def send(message):
            events.append(message)

        scope = {
            "type": "http",
            "method": "POST",
            "path": "/assist",
            "root_path": "",
            "scheme": "http",
            "headers": [(b"content-type", b"application/json")],
            "query_string": b"",
        }
        await asyncio.wait_for(app(scope, receive, send), timeout=3)
        self.assertTrue(cancelled.is_set())
        self.assertEqual(events[0]["status"], 499)
