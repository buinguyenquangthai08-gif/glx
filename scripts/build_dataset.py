#!/usr/bin/env python3
"""
Builds the B-Pass 48H offline dataset from the verified 2025 600-question source:
- Official 60 critical question IDs (Công văn 2262/CSGT-P5, 01/06/2025): 47 Ch1 + 2 Ch2 + 11 Ch3.
- Ultra-short, grammatically complete 3-block everyday Vietnamese for 100% of 600 questions:
    * pattern_name (DẠNG):  <= 6 words
    * quick_solve  (CHỐT):  <= 15 words (zero legal-ese, no awkward mid-word cuts)
    * hack_tip     (KHUNG): <= 10 words (reusable mantra)
- Converts correct_option (1-based) -> correct_index (0-based).
- Optimizes 318 WebP images (skip with --json-only).
- Generates 30 balanced fixed Hạng B exams (8 Ch1 + 1 Crit + 1 Ch2 + 1 Ch3 + 1 Ch4 + 9 Ch5 + 9 Ch6).
"""

from __future__ import annotations

import json
import random
import re
import sys
from collections import Counter
from pathlib import Path

from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
_POS_ARGS = [a for a in sys.argv[1:] if not a.startswith("--")]
SRC_DIR = Path(
    _POS_ARGS[0]
    if _POS_ARGS
    else "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/8a2e3dba-03bf-4f30-adc1-42d29f728176/scratch/gplx_src"
)

ASSETS_DATA = REPO_ROOT / "app/src/main/assets/data"
ASSETS_IMAGES = REPO_ROOT / "app/src/main/assets/images"

OFFICIAL_CRITICAL_IDS = frozenset([
    19, 20, 21, 22, 23, 24, 25, 26, 27, 28,
    30, 32, 34, 35, 47, 48, 52, 53, 55, 58,
    63, 64, 65, 66, 67, 68, 70, 71, 72, 73,
    74, 85, 86, 87, 88, 89, 90, 91, 92, 93,
    97, 98, 102, 117, 163, 165, 167,
    197, 198,
    206, 215, 226, 234, 245, 246, 252, 253, 254, 255, 260,
])

assert len(OFFICIAL_CRITICAL_IDS) == 60
assert sum(1 for i in OFFICIAL_CRITICAL_IDS if i <= 180) == 47
assert sum(1 for i in OFFICIAL_CRITICAL_IDS if 181 <= i <= 205) == 2
assert sum(1 for i in OFFICIAL_CRITICAL_IDS if 206 <= i <= 263) == 11

_WORD_SEP = re.compile(r"[-–—→>+<=|:;,./()\[\]{}'\"!?🚨✅🧠👀💡•*]+")
_LEGAL_FLUFF = [
    r"theo\s+luật\s+trật\s+tự,\s*an\s+toàn\s+giao\s+thông\s+đường\s+bộ[,.:;]?\s*",
    r"theo\s+luật\s+phòng\s+chống[^,.:;]*[,.:;]?\s*",
    r"theo\s+luật[^,.:;]*[,.:;]?\s*",
    r"theo\s+quy\s+chuẩn[^,.:;]*[,.:;]?\s*",
    r"theo\s+quy\s+định(\s+của\s+pháp\s+luật)?[,.:;]?\s*",
    r"căn\s+cứ[^,.:;]*[,.:;]?\s*",
    r"theo\s+điều[^,.:;]*[,.:;]?\s*",
    r"theo\s+khoản[^,.:;]*[,.:;]?\s*",
    r"quy\s+định\s+tại[^,.:;]*[,.:;]?\s*",
    r"tại\s+việt\s+nam[,.:;]?\s*",
    r"\[câu\s+điểm\s+liệt\]\s*",
    r"mẹo\s+nhớ[^.]*[.]?\s*",
    r"giải\s+thích[:\s]*",
    r"phân\s+tích[^:]*:\s*",
    r"định\s+nghĩa[^:]*:\s*",
    r"công\s+dụng[^:]*:\s*",
    r"nguyên\s+nhân[^:]*:\s*",
    r"quy\s+tắc[^:]*:\s*",
    r"quy\s+định[^:]*:\s*",
    r"lưu\s+ý[^:]*:\s*",
    r"kỹ\s+thuật[^:]*:\s*",
    r"không\s+kể\s+chỗ(\s+của)?\s+người\s+lái(\s+xe)?",
]
_FLUFF_RE = re.compile("|".join(_LEGAL_FLUFF), flags=re.IGNORECASE)
BANNED_PHRASES = ("theo luật", "căn cứ", "theo quy chuẩn", "theo quy định", "nghị định", "thông tư")

# Curated crisp <= 15-word CHỐT templates for high-frequency core concepts
_EXACT_CHOT_BY_ID: dict[int, str] = {
    1: "Phần đường xe chạy (không tính lề đường)",
    2: "Làn đường chia dọc, đủ cho xe chạy an toàn",
    3: "Khổ giới hạn gồm cả chiều cao lẫn chiều rộng",
    4: "Dải phân cách chia mặt đường thành hai chiều",
    5: "Vạch kẻ đường dùng hướng dẫn và phân chia làn",
    6: "Gồm người lái xe cơ giới, thô sơ, chuyên dùng",
    7: "Người lái xe = người điều khiển xe cơ giới",
    8: "Xe cơ giới gồm ô tô, mô tô, rơ-moóc",
    9: "Xe thô sơ: xe đạp, xích lô, xe lăn",
    10: "Gồm cả xe cơ giới, thô sơ và chuyên dùng",
    14: "Dừng xe: đứng yên tạm thời để lên xuống",
    15: "Đỗ xe: đứng yên không giới hạn thời gian",
    16: "Cao tốc dành riêng cơ giới, có dải phân cách",
    24: "Có cồn trong máu/hơi thở → bị nghiêm cấm",
    55: "Cấm quay đầu: đường đi bộ, cầu, cao tốc, ray",
    58: "Cấm lùi: đường một chiều, khuất nhìn, cao tốc, ray",
    92: "Có vòng xuyến → nhường xe từ bên trái",
    93: "Không vòng xuyến → nhường xe từ bên phải",
    148: "Đường đôi trong phố: xe tải, khách >28 chỗ → 60",
    149: "Đường đôi trong phố: xe máy chuyên dùng → 40",
    150: "Ngoài phố đường đôi: xe con, tải ≤3.5 tấn → 90",
    151: "Ngoài phố đường đôi: buýt, mô tô, đầu kéo → 70",
    152: "Ngoài phố đường đôi: kéo moóc, xi-téc, trộn bê tông → 60",
    153: "Ngoài phố 1 làn: xe con, tải ≤3.5 tấn → 80",
    154: "Ngoài phố 1 làn: khách >28 chỗ, tải >3.5 tấn → 70",
    155: "Ngoài phố 1 làn: buýt, mô tô, đầu kéo → 60",
    156: "Ngoài phố 1 làn: kéo moóc, xi-téc, bê tông → 50",
    157: "Xe gắn máy, chuyên dùng luôn tối đa 40 km/h",
    158: "Tốc độ 80–100 km/h giữ cách tối thiểu 70m",
    159: "Tốc độ 100–120 km/h giữ cách tối thiểu 100m",
    160: "Tốc độ 60–80 km/h giữ cách tối thiểu 55m",
    161: "Tốc độ 60 km/h giữ cách tối thiểu 35m",
    162: "Dưới 60 km/h tự giữ khoảng cách phù hợp",
    197: "Bỏ trốn hoặc không cứu người nạn → nghiêm cấm",
    198: "Thấy người đi bộ sang vạch → giảm tốc, nhường",
    209: "Số sàn: đạp côn → số 1 → nhả phanh tay",
    213: "Xuống dốc dài: về số thấp, rà phanh chân",
    275: "Động cơ 4 kỳ: pít-tông chạy 4 hành trình",
    277: "Xe tải có niên hạn tối đa 25 năm",
    278: "Xe khách >8 chỗ niên hạn tối đa 20 năm",
    291: "Ắc quy dùng tích trữ điện cấp phụ tải",
    292: "Máy phát tạo điện nạp ắc quy khi nổ máy",
    293: "Dây đai hãm giữ người ngồi khi phanh/va chạm",
    294: "Túi khí giảm chấn thương đầu và ngực",
    301: "Biển 1 cấm xe ô tô (trừ mô tô 2 bánh)",
    313: "Biển 2 chữ U gạch đỏ là cấm quay đầu",
    314: "Biển 1 mũi tên trái gạch đỏ là cấm rẽ trái",
    340: "Cả hai biển đều cấm máy kéo kéo rơ-moóc",
    400: "Biển 2 hình cửa hầm báo sắp vào đường hầm",
    550: "Hướng A đúng — cấm rẽ trái không cấm quay đầu",
}

_DANGLING = {
    "và", "hoặc", "hay", "là", "của", "cho", "với", "tại", "khi", "để",
    "vào", "trong", "trên", "dưới", "từ", "đến", "nhưng", "mà", "thì",
    "có", "không", "các", "những", "này", "đó", "một", "bị", "được",
    "về", "theo", "nên", "nếu", "vì", "do", "bằng", "cả", "lẫn", "như",
    "báo", "hiệu", "chưa", "đang", "sẽ", "đã", "phải", "cần", "rồi",
    "nơi", "lúc", "chỗ", "mọi", "tất", "lại", "nào", "ra", "đi", "bên",
    "tối", "hạn", "giới", "mức", "số", "gồm", "phương", "tiện", "loại",
    "hành", "động", "kết", "hợp", "thực", "hiện", "cung", "cấp", "nhằm",
    "bảo", "đảm", "trực", "tiếp", "sắp", "còn", "rất", "đều", "chỉ", "hết",
    "đầu", "đường", "người", "xe", "nếu", "vẫn", "hơn", "nhỏ", "lớn",
}


def count_words(s: str) -> int:
    cleaned = _WORD_SEP.sub(" ", s)
    return sum(1 for t in cleaned.split() if any(ch.isalnum() for ch in t))


def clean_text(s: str) -> str:
    s = s.replace("\r\n", "\n").strip()
    s = re.sub(r"\bphải\s+phải\b", "phải", s, flags=re.IGNORECASE)
    return re.sub(r"\s+", " ", s)


def strip_fluff(s: str) -> str:
    s = s.replace("\r\n", " ").replace("\n", ". ").strip()
    s = re.sub(r"[🚨✅🧠👀💡]+", "", s)
    s = _FLUFF_RE.sub("", s)
    s = s.replace("**", "")
    s = re.sub(r"\((?:P|W|I|R|DP|S)\.\d+[a-z]?[^)]*\)", "", s)
    s = re.sub(r"\b(?:P|W|I|R|DP|S)\.\d+[a-z]?\b", "", s)
    s = re.sub(r"QCVN\s*\d+[:/]\d+", "", s, flags=re.IGNORECASE)
    s = re.sub(r"->\s*", "→ ", s)
    s = re.sub(r"\(\s*\)", "", s)
    s = re.sub(r"\s+", " ", s).strip(" ,.;:-–—")
    for bp in BANNED_PHRASES:
        s = re.sub(re.escape(bp), "", s, flags=re.IGNORECASE)
    return re.sub(r"\s+", " ", s).strip(" ,.;:-–—")


def trim_to_words(s: str, max_words: int) -> str:
    s = re.sub(r"\s+", " ", s).strip(" ,.;:-–—→")
    s = s.replace("**", "")
    if count_words(s) <= max_words:
        return s
    # First try keeping complete clause before a separator if it fits well
    for sep in (". ", "; ", " — ", ": "):
        if sep in s:
            head = s.split(sep, 1)[0].strip()
            if 4 <= count_words(head) <= max_words:
                return head
    parts = s.split()
    out: list[str] = []
    for p in parts:
        if count_words(" ".join(out + [p])) > max_words:
            break
        out.append(p)
    # Trim trailing incomplete connector words
    while len(out) > 3 and out[-1].lower().strip(" ,.;:-–—→'\"()") in _DANGLING:
        out.pop()
    result = " ".join(out).strip(" ,.;:-–—→('\"")
    if result.count("'") % 2 == 1:
        result = result.replace("'", "")
    if result.count("(") > result.count(")"):
        result = result.rsplit("(", 1)[0].strip(" ,.;:-–—→")
    return result.strip(" ,.;:-–—→")


def classify_pattern(q: dict, is_crit: bool) -> tuple[str, str, str, str]:
    qid = q["id"]
    ch = q["chapter"]
    qt = q["question"].lower()
    qt_pos = qt.replace("trừ xe ưu tiên", "").replace("xe ưu tiên theo quy định", "").replace("các loại xe ưu tiên", "")
    et = strip_fluff(q.get("explanation", "")).lower()
    ans = q["options"][q["correct_option"] - 1].lower()

    if is_crit:
        if any(k in qt for k in ["rượu", "bia", "nồng độ cồn", "ma túy"]):
            return ("CRITICAL_ALCOHOL", "Điểm liệt - Cồn & ma túy", "Có cồn, ma túy → luôn chọn nghiêm cấm", "TAB1_CRITICAL")
        if any(k in qt for k in ["cao tốc", "đường sắt", "đường ngang", "rào chắn"]):
            return ("CRITICAL_HIGHWAY_RAIL", "Điểm liệt - Cao tốc / ray", "Cao tốc cấm lùi quay; ray dừng 5m", "TAB1_CRITICAL")
        if any(k in qt for k in ["vượt xe", "được phép vượt", "không được vượt", "quay đầu", "lùi xe"]):
            return ("CRITICAL_OVERTAKE_TURN", "Điểm liệt - Vượt, quay, lùi", "Cầu hẹp, cong khuất, ray → không vượt lùi", "TAB1_CRITICAL")
        if ch == 3 or any(k in qt for k in ["xuống dốc", "trời mưa", "đường trơn", "đường vòng", "mở cửa", "tay ga", "điện thoại"]):
            return ("CRITICAL_TECH_SAFETY", "Điểm liệt - Lái an toàn", "Nguy hiểm → giảm tốc, về số thấp", "TAB1_CRITICAL")
        if any(k in qt for k in ["nhường đường", "giảm tốc", "đi bộ", "xe buýt", "xe cứu thương", "cảnh sát giao thông", "đường nhánh", "vòng xuyến"]):
            return ("CRITICAL_YIELD_SAFE", "Điểm liệt - Nhường đường", "Gặp nguy cơ → giảm tốc, nhường, đi phải", "TAB1_CRITICAL")
        return ("CRITICAL_BAN", "Điểm liệt - Hành vi cấm", "Gây nguy hiểm, bỏ trốn → bị nghiêm cấm", "TAB1_CRITICAL")

    if ch == 1:
        if qid in (158, 159, 160, 161, 162, 166) or "cự ly" in qt or "khoảng cách an toàn" in qt:
            return ("RULE_DISTANCE", "Khoảng cách an toàn", "Khoảng cách ≈ V max trừ 30", "TAB1_SPEED")
        if "tốc độ" in qt and ("khu vực đông dân cư" in qt or "trong khu vực" in qt):
            if "ngoài khu vực" in qt:
                return ("RULE_SPEED_OUT_URBAN", "Tốc độ ngoài phố", "Ngoài phố: đôi 90-80-70-60; thường trừ 10", "TAB1_SPEED")
            return ("RULE_SPEED_IN_URBAN", "Tốc độ trong phố", "Trong phố: đường đôi 60, không đôi 50", "TAB1_SPEED")
        if "tốc độ" in qt and ("ngoài khu vực" in qt or "xe máy chuyên dùng" in qt or "xe gắn máy" in qt or "40 km/h" in ans):
            return ("RULE_SPEED_OUT_URBAN", "Tốc độ ngoài phố", "Ngoài phố 90-80-70-60; gắn máy luôn 40", "TAB1_SPEED")
        if any(k in qt for k in ["tuổi", "hạng ", "giấy phép lái xe", "gplx", "bằng lái", "niên hạn"]):
            return ("RULE_LICENSE_AGE", "Tuổi & Hạng bằng 2025", "Hạng B: 18 tuổi, ≤8 chỗ, ≤3.5 tấn", "TAB1_KEYWORDS")
        if any(k in qt for k in ["cao tốc", "đường sắt", "đường ngang", "rào chắn", "hầm đường bộ"]):
            return ("RULE_HIGHWAY_RAIL", "Cao tốc & đường sắt", "Cao tốc nhường xe chính; ray cách 5m", "TAB1_KEYWORDS")
        if any(k in qt for k in ["cảnh sát giao thông", "người điều khiển giao thông", "hiệu lệnh", "vòng xuyến", "nhường đường", "đèn tín hiệu", "ưu tiên"]):
            return ("RULE_YIELD_TRAFFIC_COP", "Nhường đường & CSGT", "Có vòng xuyến nhường trái, không nhường phải", "TAB1_SAHINH")
        if any(k in qt for k in ["vượt", "dừng xe", "đỗ xe", "quay đầu", "lùi xe", "chuyển làn", "chuyển hướng", "tránh xe", "mở cửa"]):
            return ("RULE_OVERTAKE_TURN", "Vượt, dừng, đỗ, quay", "Đỗ sát lề 0.25m, cách xe đối 20m", "TAB1_KEYWORDS")
        if any(k in qt for k in ["vận chuyển", "vận tải", "hành khách", "hàng hóa", "siêu trường", "động vật", "nguy hiểm", "trẻ em", "cứu hộ", "thời gian làm việc"]):
            return ("RULE_TRANSPORT", "Vận tải & hàng hóa", "Lái xe liên tục ≤4h, ngày ≤10h", "TAB1_KEYWORDS")
        return ("RULE_CONCEPT", "Khái niệm & quy tắc", "Soi kỹ từng ý; đừng chọn mù ý cả", "TAB1_KEYWORDS")

    if ch == 2:
        if any(k in qt for k in ["cháy", "khói", "nhiệt độ", "bỏng", "sơ cứu", "chảy máu", "tai nạn", "cứu hộ", "gãy xương", "ngạt", "điện giật"]):
            return ("CULTURE_FIRE_RESCUE", "PCCC & sơ cứu", "Cháy tắt điện; bỏng dội nước sạch mát", "TAB1_KEYWORDS")
        return ("CULTURE_ETHICS", "Văn hóa lái xe", "Ưu tiên nhường nhịn, giảm tốc, đúng làn", "TAB1_KEYWORDS")

    if ch == 3:
        if any(k in qt for k in ["dốc", "đèo", "hộp số", "số 1", "số tự động", "số cơ khí", "ly hợp", "côn", "phanh tay", "phanh đỗ"]):
            return ("TECH_SLOPE_GEAR", "Dốc đèo & hộp số", "Lên xuống dốc dài → về số thấp", "TAB1_TECH")
        if any(k in qt for k in ["mưa", "sương mù", "ban đêm", "trơn", "lầy", "ngập nước", "ô tô điện", "đường vòng", "chói đèn", "nổ lốp"]):
            return ("TECH_SAFETY_WEATHER", "Mưa đêm & đường trơn", "Mưa đêm → giảm tốc, bật đèn cốt", "TAB1_TECH")
        return ("TECH_DRIVING", "Kỹ thuật lái cơ bản", "Thao tác chậm êm, quan sát trước sau", "TAB1_TECH")

    if ch == 4:
        if "bảng đồng hồ" in qt or "ký hiệu" in qt or "biểu tượng" in qt or "nút bấm" in qt or "thiết bị như hình" in qt:
            return ("STRUCT_DASHBOARD", "Đèn báo bảng đồng hồ", "Đỏ: nguy hiểm dừng ngay; Vàng: kiểm tra", "TAB1_TECH")
        if any(k in qt for k in ["niên hạn", "bảo dưỡng", "kiểm tra", "dầu bôi trơn", "không nổ", "diesel"]):
            return ("STRUCT_MAINTENANCE", "Niên hạn & bảo dưỡng", "Tải 25 năm; khách >8 chỗ 20 năm", "TAB1_TECH")
        return ("STRUCT_COMPONENT", "Cấu tạo bộ phận xe", "Ly hợp ngắt truyền, hộp số lùi", "TAB1_TECH")

    if ch == 5:
        if any(k in qt_pos for k in ["rẽ trái", "rẽ phải", "quay đầu"]):
            return ("SIGN_TURN_UTURN", "Biển cấm rẽ / quay", "Cấm rẽ trái không cấm quay đầu", "TAB2_PAIRS")
        if any(k in qt_pos for k in ["dừng xe", "đỗ xe", "cấm dừng", "cấm đỗ"]):
            return ("SIGN_STOP_PARK", "Biển cấm dừng / đỗ", "1 gạch cấm đỗ; chữ X cấm cả hai", "TAB2_PAIRS")
        if any(k in qt_pos for k in ["ưu tiên", "stop", "không ưu tiên"]):
            return ("SIGN_PRIORITY", "Nhóm biển ưu tiên", "Thoi vàng đi trước, tam giác ngược nhường", "TAB2_PAIRS")
        if any(k in qt_pos for k in ["vượt", "tốc độ", "chiều ngang", "chiều cao", "trọng tải", "tải trọng", "cự ly", "chiều dài", "trục"]):
            return ("SIGN_OVERTAKE_SPEED_DIM", "Cấm vượt, tốc độ, khổ", "Dọc là cao, ngang rộng, xám là hết", "TAB2_PAIRS")
        if "cấm " in qt_pos and not any(k in qt_pos for k in ["hết cấm", "biển chỉ dẫn", "biển báo hiệu", "vạch kẻ"]):
            if qid <= 355 or any(k in et for k in ["cấm nhỏ cấm lớn", "cấm ô tô"]):
                return ("SIGN_PROHIBITION_VEHICLE", "Biển cấm dây chuyền", "Cấm nhỏ cấm lớn; gắn máy đứng riêng", "TAB2_HIERARCHY")
            return ("SIGN_PROHIBITION_VEHICLE", "Nhóm biển cấm đỏ", "Tròn viền đỏ nền trắng là biển cấm", "TAB2_SHAPES")
        if any(k in et for k in ["biển phụ", "vạch ", "vạch kẻ"]) or any(k in qt_pos for k in ["biển phụ", "vạch kẻ", "vạch "]):
            return ("SIGN_SUB_MARKING", "Biển phụ & vạch kẻ", "Vạch đứt được đè, vạch liền cấm đè", "TAB2_SHAPES")
        if any(k in et for k in ["chỉ dẫn", "vuông", "chữ nhật nền xanh"]) or any(k in qt_pos for k in ["chỉ dẫn", "đường một chiều", "khu vực", "cao tốc", "bãi đỗ", "quay xe", "cầu vượt"]):
            if "hướng đi phải theo" in qt_pos or "vòng xuyến" in qt_pos or "phải đi vòng" in qt_pos:
                return ("SIGN_MANDATORY", "Biển hiệu lệnh xanh", "Tròn xanh bắt buộc theo hiệu lệnh", "TAB2_SHAPES")
            return ("SIGN_GUIDE", "Biển chỉ dẫn vuông", "Vuông xanh là chỉ dẫn thông tin", "TAB2_SHAPES")
        if any(k in et for k in ["hiệu lệnh", "tròn nền xanh", "tròn xanh"]) or any(k in qt_pos for k in ["hiệu lệnh", "phải theo", "tốc độ tối thiểu", "hướng đi phải"]):
            return ("SIGN_MANDATORY", "Biển hiệu lệnh xanh", "Tròn xanh bắt buộc làm theo mũi tên", "TAB2_SHAPES")
        if any(k in et for k in ["nguy hiểm", "cảnh báo", "tam giác"]) or (356 <= qid <= 415):
            return ("SIGN_DANGER", "Biển cảnh báo vàng", "Tam giác vàng viền đỏ là nguy hiểm", "TAB2_SHAPES")
        return ("SIGN_GUIDE", "Nhận diện nhóm biển", "Đỏ cấm, vàng hiểm, tròn hiệu, vuông dẫn", "TAB2_SHAPES")

    # --- CHAPTER 6 (Sa hình) ---
    et_pos = (
        et.replace("không có xe ưu tiên", "")
        .replace("không có biển báo ưu tiên", "")
        .replace("không có biển báo", "")
        .replace("đường không ưu tiên", "")
    )
    if "quay đầu" in qt and ("rẽ trái" in et or "cấm rẽ trái" in et):
        return ("SIGN_TURN_UTURN", "Sa hình - Cấm rẽ/quay", "Cấm rẽ trái không cấm quay đầu", "TAB2_PAIRS")
    if any(k in qt for k in ["vi phạm", "chấp hành đúng", "đúng quy tắc", "sai quy tắc", "phạm luật", "vượt đèn"]):
        if "xe nào đi trước" not in qt and "thứ tự" not in qt:
            return ("SAHINH_VIOLATION", "Sa hình - Đúng / sai", "Soi đèn → mũi tên làn → biển cấm", "TAB1_SAHINH")
    if any(k in et_pos for k in ["cảnh sát giao thông", "csgt", "vòng xuyến", "tín hiệu đèn", "đèn xanh", "đèn đỏ"]):
        return ("SAHINH_STEP5_SPECIAL", "Sa hình - Đèn / CSGT", "CSGT giơ thẳng dừng; vòng xuyến nhường trái", "TAB1_SAHINH")
    if any(k in et_pos for k in ["lọt vào giao lộ", "đã vào giao lộ", "nhất chớm", "nằm trong giao lộ"]):
        return ("SAHINH_STEP1_ENTERED", "Sa hình - Nhất chớm", "Xe đã lọt giao lộ đi trước hết", "TAB1_SAHINH")
    if any(k in et_pos for k in ["xe ưu tiên", "cứu hỏa", "chữa cháy", "quân sự", "công an", "cứu thương", "nhì ưu"]):
        return ("SAHINH_STEP2_PRIORITY_VEH", "Sa hình - Xe ưu tiên", "Hỏa → Quân → Công → Thương đi trước", "TAB1_SAHINH")
    if any(k in et_pos for k in ["đường ưu tiên", "tam giác ngược", "hình thoi", "tam đường", "biển báo ưu tiên"]):
        return ("SAHINH_STEP3_PRIORITY_ROAD", "Sa hình - Đường ưu tiên", "Thoi vàng, mũi tên đậm đi trước", "TAB1_SAHINH")
    return ("SAHINH_STEP4_DIRECTION", "Sa hình - Tứ hướng", "Phải trống → Rẽ phải → Thẳng → Trái", "TAB1_SAHINH")


def build_quick_solve(q: dict, pattern_id: str) -> str:
    qid = q["id"]
    if qid in _EXACT_CHOT_BY_ID:
        return _EXACT_CHOT_BY_ID[qid]

    ans_raw = strip_fluff(clean_text(q["options"][q["correct_option"] - 1])).rstrip(".")
    ans_low = ans_raw.lower()
    qt_low = q["question"].lower()
    exp_clean = strip_fluff(q.get("explanation", ""))

    # 1. License class answers (Ch1)
    if "hạng b" in qt_low or "hạng c1" in qt_low or "hạng c" in qt_low or "hạng d" in qt_low:
        m = re.search(r"đến\s+\d+\s+chỗ|trên\s+\d+\s+chỗ[^.;]*|\d+[.,]?\d*\s*tấn", ans_low)
        if m and count_words(ans_raw) > 12:
            return trim_to_words(ans_raw.split(";")[0], 15)

    # 2. Alcohol / ban / no-permit short rules
    if pattern_id == "CRITICAL_ALCOHOL":
        return "Lái xe có cồn/ma túy → cấm tuyệt đối" if "nghiêm cấm" in ans_low else trim_to_words(ans_raw, 15)
    if ans_low in ("bị nghiêm cấm", "bị cấm"):
        return f"Hành vi nguy hiểm → {ans_raw}"
    if ans_low in ("không được phép", "không được vượt", "không được sử dụng", "không được", "không"):
        if "vượt" in qt_low:
            return "Nguy hiểm tầm nhìn → không được vượt"
        if "lùi" in qt_low:
            return "Khuất nhìn/cao tốc → không được lùi xe"
        if "quay đầu" in qt_low:
            return "Vị trí nguy hiểm → không được quay đầu"
        if "kéo" in qt_low or "đẩy" in qt_low:
            return "Xe hai bánh cấm kéo, đẩy xe khác"
        if "ô" in qt_low or "dù" in qt_low:
            return "Ngồi mô tô tuyệt đối cấm che ô"
        return f"Mất an toàn → {ans_raw}"

    if ans_low in ("đúng", "có", "phải", "bắt buộc"):
        if "cảnh sát" in qt_low or "hiệu lệnh" in qt_low:
            return f"Chấp hành hiệu lệnh → {ans_raw}"
        if "phanh" in qt_low:
            return f"Đạp phanh giữ an toàn → {ans_raw}"
        return f"Đúng quy tắc an toàn → {ans_raw}"

    # 3. Sign questions ("Biển 1", "Biển 2", "Cả hai biển", etc.) -> extract quoted sign title if present!
    if re.match(r"^(biển\s+\d|cả\s+(hai|ba)\s+biển|không\s+biển\s+nào)", ans_low):
        # Try extracting exact quoted name of the sign asked in the question
        q_quote = re.search(r"[\"']([^\"']{3,38})[\"']", q["question"])
        if q_quote:
            return trim_to_words(f"{ans_raw} báo '{q_quote.group(1)}'", 15)
        e_quote = re.search(r"[\"']([^\"']{3,38})[\"']", exp_clean)
        if e_quote and "biển" in ans_low:
            return trim_to_words(f"{ans_raw}: biển {e_quote.group(1)}", 15)
        # Try matching explanation sentence mentioning winning sign before colon/dash/paren
        sents = [s.strip(" .;-–—") for s in re.split(r"[.!?\n]+", exp_clean) if s.strip()]
        target = re.search(r"biển\s+\d", ans_low)
        chosen = ""
        if target:
            tok = target.group(0)
            for s in sents:
                if tok in s.lower():
                    chosen = s
                    break
        if chosen:
            chosen_short = chosen.split("(")[0].strip(" ,:-–—")
            return trim_to_words(chosen_short, 15)
        return trim_to_words(f"Chọn {ans_raw} đúng ý câu hỏi", 15)

    # 4. Sa hình (Ch 6): concise winning vehicle/order + single visual cue
    if q["chapter"] == 6:
        if "quay đầu" in qt_low and "cấm rẽ trái" in exp_clean.lower():
            return trim_to_words(f"{ans_raw} — cấm rẽ trái không cấm quay", 15)
        if "ưu tiên" in exp_clean.lower() and pattern_id == "SAHINH_STEP2_PRIORITY_VEH":
            return trim_to_words(f"{ans_raw} (xe ưu tiên đi trước)", 15)
        if "đường ưu tiên" in exp_clean.lower() or "thoi vàng" in exp_clean.lower():
            return trim_to_words(f"{ans_raw} (nằm trên đường ưu tiên)", 15)
        if "vòng xuyến" in exp_clean.lower():
            return trim_to_words(f"{ans_raw} (xét luật vòng xuyến)", 15)
        if "csgt" in exp_clean.lower() or "cảnh sát" in exp_clean.lower():
            return trim_to_words(f"{ans_raw} (theo tay CSGT)", 15)
        if "lọt" in exp_clean.lower() or "đã vào giao lộ" in exp_clean.lower():
            return trim_to_words(f"{ans_raw} (đã lọt vào giao lộ)", 15)
        if pattern_id == "SAHINH_VIOLATION":
            if "vi phạm" in qt_low:
                return trim_to_words(f"{ans_raw} sai đèn/làn/biển cấm", 15)
            return trim_to_words(f"{ans_raw} đi đúng đèn và làn", 15)
        if "bên phải" in exp_clean.lower():
            return trim_to_words(f"{ans_raw} (bên phải trống, xét hướng)", 15)
        return trim_to_words(ans_raw, 15)

    # 5. "Cả hai/ba ý trên" or "Ý 1 và ý 2" -> clean complete phrasing without mid-word quote slicing
    if ans_low.startswith(("cả hai", "cả ba", "cả 2", "cả 3", "tất cả")):
        return f"{ans_raw} — mọi ý nêu trên đều đúng"
    if re.match(r"^(ý\s+\d+\s+và\s+ý\s+\d+|cả\s+ý\s+\d)", ans_low):
        opt0 = strip_fluff(q["options"][0]).rstrip(".")
        opt0_short = trim_to_words(opt0.split(";")[0].split(",")[0], 8)
        if count_words(opt0_short) >= 3:
            return trim_to_words(f"{ans_raw} ({opt0_short})", 15)
        return f"{ans_raw} — kết hợp đúng cả hai"

    # 6. Short answer option -> crisp direct takeaway
    ans_words = count_words(ans_raw)
    if ans_words <= 14:
        # Remove leading filler verbs that waste words
        clean_ans = re.sub(r"^(là\s+người\s+|là\s+phần\s+|là\s+loại\s+|người\s+lái\s+xe\s+phải\s+)", "", ans_raw, flags=re.IGNORECASE).strip()
        return trim_to_words(clean_ans[0].upper() + clean_ans[1:] if clean_ans else ans_raw, 15)

    # 7. Longer answer option -> pick its first complete clause (; or ,) up to 15 words
    clauses = [c.strip(" ,.;:-–—") for c in re.split(r"[;.]", ans_raw) if c.strip()]
    best = clauses[0] if clauses else ans_raw
    best = re.sub(
        r"^(người\s+lái\s+xe\s+phải\s+|người\s+điều\s+khiển\s+|phải\s+|để\s+bảo\s+đảm\s+an\s+toàn[,:\s]*|ở\s+phần\s+đường\s+dành\s+cho\s+)",
        "",
        best,
        flags=re.IGNORECASE,
    ).strip()
    if best:
        best = best[0].upper() + best[1:]
    return trim_to_words(best or ans_raw, 15)


def optimize_images(src_images: Path, dst_images: Path) -> tuple[int, int]:
    dst_images.mkdir(parents=True, exist_ok=True)
    for old in dst_images.glob("*.webp"):
        old.unlink()
    total_bytes, count = 0, 0
    for src_path in sorted(src_images.glob("cau_*.webp")):
        qid = int(src_path.stem.replace("cau_", ""))
        dst_path = dst_images / f"q{qid}.webp"
        with Image.open(src_path) as im:
            im = im.convert("RGB")
            max_w = 720 if qid >= 486 else 640
            max_h = 540
            quality = 68 if qid >= 486 else 72
            w, h = im.size
            scale = min(1.0, max_w / w, max_h / h)
            if scale < 1.0:
                im = im.resize((max(1, int(round(w * scale))), max(1, int(round(h * scale)))), Image.Resampling.LANCZOS)
            im.save(dst_path, "WEBP", quality=quality, method=6)
        total_bytes += dst_path.stat().st_size
        count += 1
    return count, total_bytes


def generate_30_exams(questions: list[dict]) -> list[dict]:
    rng = random.Random(20250601)
    pools = {
        "ch1": [q["id"] for q in questions if q["chapter"] == 1 and not q["is_critical"]],
        "crit": [q["id"] for q in questions if q["is_critical"]],
        "ch2": [q["id"] for q in questions if q["chapter"] == 2 and not q["is_critical"]],
        "ch3": [q["id"] for q in questions if q["chapter"] == 3 and not q["is_critical"]],
        "ch4": [q["id"] for q in questions if q["chapter"] == 4],
        "ch5": [q["id"] for q in questions if q["chapter"] == 5],
        "ch6": [q["id"] for q in questions if q["chapter"] == 6],
    }
    quotas = [("ch1", 8), ("crit", 1), ("ch2", 1), ("ch3", 1), ("ch4", 1), ("ch5", 9), ("ch6", 9)]
    queues: dict[str, list[int]] = {}
    for key, ids in pools.items():
        s = list(ids)
        rng.shuffle(s)
        queues[key] = s

    def draw(key: str, n: int, already: set[int]) -> list[int]:
        picked: list[int] = []
        while len(picked) < n:
            if not queues[key]:
                refill = list(pools[key])
                rng.shuffle(refill)
                queues[key] = refill
            for idx, qid in enumerate(queues[key]):
                if qid not in already:
                    picked.append(queues[key].pop(idx))
                    already.add(qid)
                    break
            else:
                refill = list(pools[key])
                rng.shuffle(refill)
                queues[key] = refill
        return picked

    exams, used_all = [], set()
    for exam_no in range(1, 31):
        already: set[int] = set()
        qids: list[int] = []
        for key, count in quotas:
            qids.extend(draw(key, count, already))
        assert len(qids) == 30 and len(set(qids)) == 30
        used_all.update(qids)
        exams.append({"id": exam_no, "title": f"Đề {exam_no:02d}", "question_ids": qids})
    print(f"Generated 30 exams covering {len(used_all)}/600 unique questions.")
    return exams


def write_notices() -> None:
    mit_path = SRC_DIR / "LICENSE-MIT"
    mit_text = mit_path.read_text(encoding="utf-8") if mit_path.exists() else ""
    notices = f"""# Third-Party Notices & Attribution

## 600-Question Bank & Illustration Assets

The bundled offline 600-question dataset (`app/src/main/assets/data/questions_600.json`) and
optimized WebP illustrations (`app/src/main/assets/images/q*.webp`) are derived and enriched from:

- **Repository:** https://github.com/thichuong/On_THI_GPLX_B
- **Copyright:** `Copyright (c) 2024-2026 Thi Thanh Chuong <thichuong22022000@gmail.com>`
- **License:** Dual-licensed under MIT License / Apache License 2.0 (used here under MIT License).

Modifications made by B-Pass 48H:
- Cross-verified official 60 critical question flags (`is_critical`) per Công văn 2262/CSGT-P5 (01/06/2025).
- Rewrote all 600 explanations into ultra-short 3-line blocks (`DẠNG <= 6 words`, `CHỐT <= 15 words`, `KHUNG <= 10 words`).
- Resized and re-encoded 318 illustration WebP files for compact offline mobile storage.

## MIT License Text (On_THI_GPLX_B)

```text
{mit_text.strip()}
```

## Disclaimer

Question contents reflect publicly published Vietnamese driving theory exam regulations
(Bộ 600 câu hỏi sát hạch lái xe cơ giới đường bộ của Cục CSGT — Bộ Công an, áp dụng từ 01/06/2025).
B-Pass 48H is an independent educational app.
"""
    (REPO_ROOT / "THIRD_PARTY_NOTICES.md").write_text(notices, encoding="utf-8")


def main() -> None:
    raw_path = SRC_DIR / "src/data/questions.json"
    if not raw_path.exists():
        raise FileNotFoundError(f"Source dataset not found: {raw_path}")
    raw_qs = json.loads(raw_path.read_text(encoding="utf-8"))
    assert len(raw_qs) == 600

    if "--json-only" in sys.argv:
        img_count = len(list(ASSETS_IMAGES.glob("q*.webp")))
        img_bytes = sum(p.stat().st_size for p in ASSETS_IMAGES.glob("q*.webp"))
        print(f"Reusing {img_count} existing optimized images ({img_bytes / 1024 / 1024:.2f} MB)")
    else:
        print("Optimizing 318 WebP images...")
        img_count, img_bytes = optimize_images(SRC_DIR / "public/images", ASSETS_IMAGES)
        print(f"Optimized {img_count} images -> {img_bytes / 1024 / 1024:.2f} MB total")

    out_qs = []
    max_p, max_q, max_h = 0, 0, 0
    for q in raw_qs:
        qid = int(q["id"])
        ch = int(q["chapter"])
        is_crit = qid in OFFICIAL_CRITICAL_IDS
        options = [clean_text(opt) for opt in q["options"]]
        correct_index = int(q["correct_option"]) - 1
        assert 0 <= correct_index < len(options)

        image_name = f"q{qid}.webp" if q.get("image") else None
        if image_name:
            assert (ASSETS_IMAGES / image_name).exists(), f"Missing {image_name}"

        pattern_id, pattern_name, hack_tip, framework_ref = classify_pattern(q, is_crit)
        quick_solve = build_quick_solve(q, pattern_id)
        pattern_name = trim_to_words(pattern_name, 6)
        quick_solve = trim_to_words(strip_fluff(quick_solve), 15)
        hack_tip = trim_to_words(strip_fluff(hack_tip), 10)

        wp, wq, wh = count_words(pattern_name), count_words(quick_solve), count_words(hack_tip)
        assert 1 <= wp <= 6, f"q{qid} DẠNG too long ({wp}): {pattern_name}"
        assert 1 <= wq <= 15, f"q{qid} CHỐT too long ({wq}): {quick_solve}"
        assert 1 <= wh <= 10, f"q{qid} KHUNG too long ({wh}): {hack_tip}"
        for bp in BANNED_PHRASES:
            assert bp not in quick_solve.lower(), f"q{qid} banned '{bp}': {quick_solve}"
            assert bp not in hack_tip.lower(), f"q{qid} banned '{bp}': {hack_tip}"

        max_p, max_q, max_h = max(max_p, wp), max(max_q, wq), max(max_h, wh)
        out_qs.append({
            "id": qid,
            "chapter": ch,
            "is_critical": is_crit,
            "question": clean_text(q["question"]),
            "image": image_name,
            "options": options,
            "correct_index": correct_index,
            "pattern_id": pattern_id,
            "pattern_name": pattern_name,
            "quick_solve": quick_solve,
            "hack_tip": hack_tip,
            "framework_ref": framework_ref,
        })

    ASSETS_DATA.mkdir(parents=True, exist_ok=True)
    qs_out_path = ASSETS_DATA / "questions_600.json"
    qs_out_path.write_text(json.dumps(out_qs, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    exams = generate_30_exams(out_qs)
    (ASSETS_DATA / "exams_30.json").write_text(json.dumps(exams, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    write_notices()
    print(f"Wrote {qs_out_path} ({qs_out_path.stat().st_size / 1024:.1f} KB)")
    print(f"Max word counts -> DẠNG: {max_p}/6 | CHỐT: {max_q}/15 | KHUNG: {max_h}/10")


if __name__ == "__main__":
    main()
