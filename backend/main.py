import asyncio
from contextlib import asynccontextmanager
import os
from typing import Annotated

import httpx

from fastapi import Depends, FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import TypeAdapter, ValidationError

from gemini import GeminiAssistProvider, GeminiConfig
from provider import AssistProvider, MockAssistProvider, ProviderUnavailable
from schemas import ApiError, AssistReply, AssistRequest, HealthReply


mock_provider = MockAssistProvider()
PROVIDER_TIMEOUT_SECONDS = 10.0
reply_validator = TypeAdapter(AssistReply)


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


app = FastAPI(title="Hỏi cái này", version="1.1.0", lifespan=lifespan)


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
    responses={422: {"model": ApiError}, 503: {"model": ApiError}},
)
async def assist(
    request: AssistRequest,
    selected_provider: Annotated[AssistProvider, Depends(get_provider)],
) -> AssistReply | JSONResponse:
    try:
        reply = await asyncio.wait_for(selected_provider.assist(request), timeout=PROVIDER_TIMEOUT_SECONDS)
        return reply_validator.validate_python(reply, strict=True)
    except TimeoutError:
        return JSONResponse(status_code=503, content=ApiError(code="provider_timeout").model_dump())
    except (ProviderUnavailable, ValidationError):
        return JSONResponse(status_code=503, content=ApiError(code="provider_unavailable").model_dump())
