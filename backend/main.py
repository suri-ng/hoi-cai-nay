import asyncio
from contextlib import asynccontextmanager
import os
from typing import Annotated

import httpx

from fastapi import Depends, FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse, Response
from starlette.requests import ClientDisconnect
from starlette.types import ASGIApp, Receive, Scope, Send
from pydantic import TypeAdapter, ValidationError

from gemini import GeminiAssistProvider, GeminiConfig
from provider import AssistProvider, MockAssistProvider, ProviderUnavailable
from schemas import MAX_SCREENSHOT_BASE64, ApiError, AssistReply, AssistRequest, HealthReply, ScreenReply


mock_provider = MockAssistProvider()
PROVIDER_TIMEOUT_SECONDS = 10.0
reply_validator = TypeAdapter(AssistReply)
MAX_ASSIST_BODY_BYTES = MAX_SCREENSHOT_BASE64 + 24 * 1024


class AssistBodyLimit:
    """Cap the JSON body before FastAPI buffers or validates it."""

    def __init__(self, app: ASGIApp):
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send):
        if scope["type"] != "http" or scope["method"] != "POST" or scope["path"] != "/assist":
            await self.app(scope, receive, send)
            return

        buffer = bytearray()
        try:
            async for chunk in Request(scope, receive).stream():
                if len(buffer) + len(chunk) > MAX_ASSIST_BODY_BYTES:
                    response = JSONResponse(status_code=413, content={"code": "request_too_large"})
                    await response(scope, receive, send)
                    return
                buffer.extend(chunk)
        except ClientDisconnect:
            return

        body = bytes(buffer)
        buffer.clear()

        async def receive_body():
            nonlocal body
            if body is None:
                return await receive()
            message = {"type": "http.request", "body": body, "more_body": False}
            body = None
            return message

        await self.app(scope, receive_body, send)


@asynccontextmanager
async def lifespan(application: FastAPI):
    selected = os.environ.get("HOICAINAY_ASSIST_PROVIDER", "mock").strip().lower()
    if selected == "mock":
        yield
        return
    if selected != "gemini":
        raise ValueError("HOICAINAY_ASSIST_PROVIDER must be mock or gemini.")

    config = GeminiConfig.from_environment(os.environ)
    async with httpx.AsyncClient(timeout=httpx.Timeout(9.0, connect=3.0), trust_env=False) as client:
        application.state.assist_provider = GeminiAssistProvider(config, client)
        try:
            yield
        finally:
            del application.state.assist_provider


app = FastAPI(title="Hỏi cái này", version="1.2.0", lifespan=lifespan)
app.add_middleware(AssistBodyLimit)


def get_provider(request: Request) -> AssistProvider:
    return getattr(request.app.state, "assist_provider", mock_provider)


@app.exception_handler(RequestValidationError)
async def invalid_request(_request: Request, _error: RequestValidationError) -> JSONResponse:
    return JSONResponse(status_code=422, content=ApiError(code="invalid_request").model_dump())


@app.get("/health")
async def health() -> HealthReply:
    return HealthReply()


@app.post(
    "/assist", response_model=AssistReply, response_model_exclude_none=True,
    responses={413: {"model": ApiError}, 422: {"model": ApiError}, 503: {"model": ApiError}},
)
async def assist(
    request: AssistRequest,
    http_request: Request,
    selected_provider: Annotated[AssistProvider, Depends(get_provider)],
) -> AssistReply | Response:
    try:
        if request.screenshot is None:
            reply = await asyncio.wait_for(selected_provider.assist(request), timeout=PROVIDER_TIMEOUT_SECONDS)
        else:
            reply = await assist_with_disconnect(request, http_request, selected_provider)
            if reply is None:
                return Response(status_code=499)
        validated = reply_validator.validate_python(reply, strict=True)
        if isinstance(validated, ScreenReply) and request.screenshot is None:
            raise ProviderUnavailable
        return validated
    except TimeoutError:
        return JSONResponse(status_code=503, content=ApiError(code="provider_timeout").model_dump())
    except (ProviderUnavailable, ValidationError):
        return JSONResponse(status_code=503, content=ApiError(code="provider_unavailable").model_dump())


async def assist_with_disconnect(request: AssistRequest, http_request: Request, provider: AssistProvider):
    work = asyncio.create_task(asyncio.wait_for(provider.assist(request), timeout=PROVIDER_TIMEOUT_SECONDS))
    disconnect = asyncio.create_task(http_request.receive())
    try:
        done, _ = await asyncio.wait((work, disconnect), return_when=asyncio.FIRST_COMPLETED)
        if disconnect in done and disconnect.result()["type"] == "http.disconnect":
            return None
        return await work
    finally:
        work.cancel()
        disconnect.cancel()
        await asyncio.gather(work, disconnect, return_exceptions=True)
