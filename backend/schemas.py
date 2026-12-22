from typing import Annotated, Literal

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


class AssistRequest(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    question: Question
    history: list[ContextTurn] = Field(default_factory=list, max_length=6)
    active_guide_id: GuideId | None = None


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


AssistReply = Annotated[GuideReply | ClarificationReply | UnsupportedReply, Field(discriminator="status")]


class HealthReply(BaseModel):
    status: Literal["ok"] = "ok"


class ApiError(BaseModel):
    code: Literal["invalid_request", "provider_timeout", "provider_unavailable"]
