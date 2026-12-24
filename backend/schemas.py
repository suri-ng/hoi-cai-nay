import base64
import binascii
from io import BytesIO
from typing import Annotated, Literal

from PIL import Image

from pydantic import BaseModel, ConfigDict, Field, StringConstraints, field_validator, model_validator


Question = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=300)]
ReplyText = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=300)]
ChoiceText = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=80)]
GuideId = Literal[
    "wifi", "mobile_data", "sound", "bluetooth", "text_size", "brightness", "storage", "notifications",
    "location", "language", "accessibility",
]


class ContextTurn(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    role: Literal["user", "assistant"]
    text: ReplyText


MAX_SCREENSHOT_BYTES = 1024 * 1024
MAX_SCREENSHOT_BASE64 = 4 * ((MAX_SCREENSHOT_BYTES + 2) // 3)
MAX_SCREENSHOT_EDGE = 1600


class Screenshot(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    mime_type: Literal["image/jpeg"]
    data: Annotated[str, Field(max_length=MAX_SCREENSHOT_BASE64, repr=False)]

    @field_validator("data")
    @classmethod
    def check_jpeg(cls, data: str) -> str:
        try:
            image_bytes = base64.b64decode(data, validate=True)
            if len(image_bytes) > MAX_SCREENSHOT_BYTES:
                raise ValueError
            with Image.open(BytesIO(image_bytes), formats=["JPEG"]) as image:
                if max(image.size) > MAX_SCREENSHOT_EDGE:
                    raise ValueError
                image.load()
        except (binascii.Error, OSError, ValueError, Image.DecompressionBombError):
            raise ValueError("Expected a readable JPEG within screenshot limits.") from None
        return data


class AssistRequest(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    question: Question
    history: list[ContextTurn] = Field(default_factory=list, max_length=6)
    active_guide_id: GuideId | None = None
    screenshot: Screenshot | None = Field(default=None, repr=False)


class GuideReply(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    status: Literal["guide"] = "guide"
    message: ReplyText
    guide_id: GuideId
    step_id: Literal["ringtone"] | None = None

    @model_validator(mode="after")
    def matching_step(self) -> "GuideReply":
        if self.step_id is not None and self.guide_id != "sound":
            raise ValueError("The ringtone step belongs to the sound guide")
        return self


class UnsupportedReply(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    status: Literal["unsupported"] = "unsupported"
    message: ReplyText


class ClarificationReply(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    status: Literal["clarify"] = "clarify"
    message: ReplyText
    options: Annotated[list[ChoiceText], Field(min_length=2, max_length=4)]

    @field_validator("options")
    @classmethod
    def distinct_options(cls, options: list[str]) -> list[str]:
        if len({option.casefold() for option in options}) != len(options):
            raise ValueError("Choices must be distinct")
        return options


class ScreenReply(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    status: Literal["screen"] = "screen"
    message: ReplyText
    steps: Annotated[list[ChoiceText], Field(min_length=1, max_length=2)]


AssistReply = Annotated[GuideReply | ClarificationReply | UnsupportedReply | ScreenReply, Field(discriminator="status")]


class HealthReply(BaseModel):
    status: Literal["ok"] = "ok"


class ApiError(BaseModel):
    code: Literal["invalid_request", "request_too_large", "provider_timeout", "provider_unavailable"]
