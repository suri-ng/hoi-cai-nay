import re
import unicodedata
from typing import Protocol

from schemas import AssistReply, AssistRequest, ClarificationReply, GuideId, GuideReply, ScreenReply, UnsupportedReply


class AssistProvider(Protocol):
    async def assist(self, request: AssistRequest) -> AssistReply: ...


class ProviderUnavailable(Exception):
    pass


# Specific connection types take precedence over generic internet phrases.
ROUTES: tuple[tuple[GuideId, tuple[str, ...], str], ...] = (
    ("mobile_data", ("du lieu di dong", "mang di dong", "4g", "5g"),
     "Ta cùng kiểm tra dữ liệu di động và SIM đang dùng nhé."),
    ("wifi", ("wi fi", "wifi", "internet", "vao mang", "mat mang", "ket noi mang"),
     "Ta cùng kiểm tra kết nối Wi-Fi nhé."),
    ("bluetooth", ("bluetooth", "ghep noi", "tai nghe khong day"),
     "Ta cùng kiểm tra kết nối với thiết bị Bluetooth nhé."),
    ("notifications", ("thong bao", "khong bao tin nhan"),
     "Ta cùng kiểm tra thông báo của ứng dụng bạn đang chờ nhé."),
    ("sound", ("am thanh", "khong co tieng", "mat tieng", "tieng nho", "loa", "chuong", "am luong", "khong nghe"),
     "Ta cùng kiểm tra âm lượng và nơi phát âm thanh nhé."),
    ("brightness", ("do sang", "man hinh toi", "man hinh sang qua", "man hinh qua sang", "man hinh mo"),
     "Ta cùng chỉnh cho màn hình dễ nhìn hơn nhé."),
    ("text_size", ("co chu", "chu nho", "chu to", "chu tren dien thoai", "kich thuoc chu", "tang chu", "doc khong ro"),
     "Ta cùng chỉnh chữ to hơn cho dễ đọc nhé."),
    ("storage", ("bo nho", "dung luong", "day may", "het cho"),
     "Ta cùng xem mục nào đang chiếm nhiều bộ nhớ nhé."),
)


CALL_QUESTION = "Khi có cuộc gọi, điện thoại im lặng hay bạn chỉ không nghe thấy người bên kia?"
CALL_OPTIONS = ("Không nghe chuông cuộc gọi", "Không nghe người bên kia")


def normalized_words(text: str) -> str:
    decomposed = unicodedata.normalize("NFD", text.lower()).replace("đ", "d")
    unaccented = "".join(char for char in decomposed if not unicodedata.combining(char))
    return " " + re.sub(r"[^a-z0-9]+", " ", unaccented).strip() + " "


class MockAssistProvider:
    async def assist(self, request: AssistRequest) -> AssistReply:
        if request.screenshot is not None:
            return ScreenReply(
                message="Máy chủ thử nghiệm đã nhận ảnh. Tôi chưa xác định được nội dung trong ảnh.",
                steps=["Cho tôi biết dòng chữ ở đầu màn hình để cùng tìm bước tiếp theo."],
            )
        words = normalized_words(request.question)
        last = request.history[-1] if request.history else None
        if last and last.role == "assistant" and last.text == CALL_QUESTION:
            if " chuong " in words or words == " im lang ":
                return GuideReply(
                    guide_id="sound", step_id="ringtone",
                    message="Ta kiểm tra âm lượng nhạc chuông và chế độ im lặng nhé.",
                )
            if " nguoi ben kia " in words or " trong cuoc goi " in words:
                return GuideReply(guide_id="sound", message="Trong lúc gọi, thử bấm nút tăng âm lượng một lần nhé.")

        if " goi " in words and " khong nghe tieng chuong " in words:
            return ClarificationReply(message=CALL_QUESTION, options=list(CALL_OPTIONS))

        for guide_id, phrases, message in ROUTES:
            if any(f" {phrase} " in words for phrase in phrases):
                return GuideReply(guide_id=guide_id, message=message)
        return UnsupportedReply(message="Tôi chưa có hướng dẫn cho vấn đề này. Bạn có thể chọn một gợi ý bên dưới hoặc nhập lại câu hỏi ngắn hơn.")
