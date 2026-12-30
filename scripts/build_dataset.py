#!/usr/bin/env python3
"""
Builds the B-Pass 48H offline dataset from the verified 2025 600-question source:
- Overrides is_critical with the official 60 IDs (Công văn 2262/CSGT-P5, 01/06/2025): 47 Ch1 + 2 Ch2 + 11 Ch3.
- Classifies all 600 questions into pattern_id, pattern_name, quick_solve, hack_tip, framework_ref.
- Converts correct_option (1-based) -> correct_index (0-based).
- Optimizes all 318 WebP images into app/src/main/assets/images/q{id}.webp (< 5 MB total target).
- Generates 30 balanced fixed Hạng B exams (8 Ch1 + 1 Critical + 1 Ch2 + 1 Ch3 + 1 Ch4 + 9 Ch5 + 9 Ch6).
- Writes THIRD_PARTY_NOTICES.md preserving MIT/Apache-2.0 attribution.
"""

from __future__ import annotations

import json
import os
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

# Official 60 critical question IDs (Cục CSGT, Công văn 2262/CSGT-P5, áp dụng 01/06/2025)
OFFICIAL_CRITICAL_IDS = frozenset([
    # Chương 1: 47 câu
    19, 20, 21, 22, 23, 24, 25, 26, 27, 28,
    30, 32, 34, 35, 47, 48, 52, 53, 55, 58,
    63, 64, 65, 66, 67, 68, 70, 71, 72, 73,
    74, 85, 86, 87, 88, 89, 90, 91, 92, 93,
    97, 98, 102, 117, 163, 165, 167,
    # Chương 2: 2 câu
    197, 198,
    # Chương 3: 11 câu
    206, 215, 226, 234, 245, 246, 252, 253, 254, 255, 260,
])

assert len(OFFICIAL_CRITICAL_IDS) == 60
assert sum(1 for i in OFFICIAL_CRITICAL_IDS if i <= 180) == 47
assert sum(1 for i in OFFICIAL_CRITICAL_IDS if 181 <= i <= 205) == 2
assert sum(1 for i in OFFICIAL_CRITICAL_IDS if 206 <= i <= 263) == 11


def clean_text(s: str) -> str:
    s = s.replace("\r\n", "\n").strip()
    s = re.sub(r"\bphải\s+phải\b", "phải", s, flags=re.IGNORECASE)
    s = re.sub(r"\s+", " ", s)
    return s


def strip_explanation_prefix(exp: str) -> str:
    exp = exp.replace("\r\n", "\n").strip()
    exp = re.sub(r"^🚨\s*\[CÂU ĐIỂM LIỆT\]\s*", "", exp)
    exp = re.sub(r"^\[CÂU ĐIỂM LIỆT\]\s*", "", exp)
    return exp.strip()


def shorten_sentence(text: str, max_len: int = 190) -> str:
    # Collapse bullets/newlines into clean short summary
    lines = [ln.strip(" -•*\t") for ln in text.split("\n") if ln.strip()]
    joined = " ".join(lines)
    joined = re.sub(r"\s+", " ", joined)
    if len(joined) <= max_len:
        return joined
    # Prefer cutting at sentence boundary
    cut = joined[:max_len]
    for sep in [". ", "; ", " -> ", ", "]:
        idx = cut.rfind(sep)
        if idx >= max_len // 2:
            return cut[: idx + (1 if sep == ". " else 0)].strip() + ("…" if sep != ". " else "")
    return cut.rsplit(" ", 1)[0].strip() + "…"


def classify_pattern(q: dict, is_crit: bool) -> tuple[str, str, str, str]:
    """Return (pattern_id, pattern_name, hack_tip, framework_ref)."""
    qid = q["id"]
    ch = q["chapter"]
    qt = q["question"].lower()
    et = strip_explanation_prefix(q.get("explanation", "")).lower()
    ans = q["options"][q["correct_option"] - 1].lower()
    blob = f"{qt} {et}"

    # --- CRITICAL (60 official questions) ---
    if is_crit:
        if any(k in qt for k in ["rượu", "bia", "nồng độ cồn", "ma túy"]):
            return (
                "CRITICAL_ALCOHOL",
                "Điểm liệt — Cồn & ma túy",
                "Cồn & ma túy khi lái xe: luôn chọn **Bị nghiêm cấm** (mức 0 tuyệt đối).",
                "TAB1_CRITICAL",
            )
        if any(k in qt for k in ["cao tốc", "đường sắt", "đường ngang", "rào chắn"]):
            return (
                "CRITICAL_HIGHWAY_RAIL",
                "Điểm liệt — Cao tốc & đường sắt",
                "Cao tốc cấm lùi/quay đầu/vào làn khẩn cấp. Đường sắt: dừng trước vạch hoặc cách **5m**.",
                "TAB1_CRITICAL",
            )
        if any(k in qt for k in ["vượt xe", "được phép vượt", "không được vượt", "quay đầu", "lùi xe"]):
            return (
                "CRITICAL_OVERTAKE_TURN",
                "Điểm liệt — Vượt, quay đầu & lùi",
                "Cầu hẹp, cong khuất, đường sắt, cao tốc, ngã tư: chọn **Không được vượt / quay đầu / lùi**.",
                "TAB1_CRITICAL",
            )
        if ch == 3 or any(k in qt for k in ["xuống dốc", "trời mưa", "đường trơn", "đường vòng", "mở cửa", "tay ga", "điện thoại"]):
            return (
                "CRITICAL_TECH_SAFETY",
                "Điểm liệt — Kỹ thuật lái an toàn",
                "Tình huống nguy hiểm: **giảm tốc độ, về số thấp, quan sát kỹ trước–sau**, không tắt máy/buông lái.",
                "TAB1_CRITICAL",
            )
        if any(k in qt for k in ["nhường đường", "giảm tốc", "đi bộ", "xe buýt", "xe cứu thương", "cảnh sát giao thông", "đường nhánh", "vòng xuyến"]):
            return (
                "CRITICAL_YIELD_SAFE",
                "Điểm liệt — Giảm tốc & nhường đường",
                "Gặp nguy cơ/người đi bộ/xe ưu tiên: chọn **Giảm tốc độ, nhường đường, đi sát bên phải**.",
                "TAB1_CRITICAL",
            )
        return (
            "CRITICAL_BAN",
            "Điểm liệt — Hành vi bị nghiêm cấm",
            "Thấy hành vi gây nguy hiểm/phá hoại/đua xe/bỏ trốn: chốt ngay **Bị nghiêm cấm / Không được phép**.",
            "TAB1_CRITICAL",
        )

    # --- CHAPTER 1 (non-critical) ---
    if ch == 1:
        if qid in (158, 159, 160, 161, 162, 166) or "cự ly" in qt or "khoảng cách an toàn" in qt:
            return (
                "RULE_DISTANCE",
                "Khoảng cách an toàn tối thiểu",
                "Mẹo V − 30: **60→35m | 60–80→55m | 80–100→70m | 100–120→100m**.",
                "TAB1_SPEED",
            )
        if "tốc độ" in qt and ("khu vực đông dân cư" in qt or "trong khu vực" in qt):
            if "ngoài khu vực" in qt:
                return (
                    "RULE_SPEED_OUT_URBAN",
                    "Tốc độ ngoài khu dân cư",
                    "Ngoài phố: Đường đôi **90–80–70–60**, Không đôi **80–70–60–50** (xi-téc/bê tông thấp nhất).",
                    "TAB1_SPEED",
                )
            return (
                "RULE_SPEED_IN_URBAN",
                "Tốc độ trong khu dân cư",
                "Trong phố: **Đường đôi = 60 km/h | Đường không đôi = 50 km/h**.",
                "TAB1_SPEED",
            )
        if "tốc độ" in qt and ("ngoài khu vực" in qt or "xe máy chuyên dùng" in qt or "xe gắn máy" in qt or "40 km/h" in ans):
            return (
                "RULE_SPEED_OUT_URBAN",
                "Tốc độ ngoài khu dân cư",
                "Ngoài phố: xe con **90/80**, tải lớn **80/70**, buýt/mô tô **70/60**, xi-téc **60/50**, gắn máy **40**.",
                "TAB1_SPEED",
            )
        if any(k in qt for k in ["tuổi", "hạng ", "giấy phép lái xe", "gplx", "bằng lái", "niên hạn"]):
            return (
                "RULE_LICENSE_AGE",
                "Tuổi & Hạng GPLX (Luật 2025)",
                "B (mới 2025): **18 tuổi**, chở người **≤ 8 chỗ** (không kể lái), tải **≤ 3,5 tấn**. Nam 57 / Nữ 55 cho >28 chỗ.",
                "TAB1_KEYWORDS",
            )
        if any(k in qt for k in ["cao tốc", "đường sắt", "đường ngang", "rào chắn", "hầm đường bộ"]):
            return (
                "RULE_HIGHWAY_RAIL",
                "Quy tắc cao tốc & đường sắt",
                "Cao tốc: **bật xi-nhan, nhường xe đang chạy**; cấm lùi/quay đầu/vào làn khẩn cấp. Đường sắt: cách **5m**.",
                "TAB1_KEYWORDS",
            )
        if any(k in qt for k in ["cảnh sát giao thông", "người điều khiển giao thông", "hiệu lệnh", "vòng xuyến", "nhường đường", "đèn tín hiệu", "ưu tiên"]):
            return (
                "RULE_YIELD_TRAFFIC_COP",
                "Nhường đường & hiệu lệnh CSGT",
                "CSGT: **Giơ thẳng = tất cả dừng; Dang ngang = trước/sau dừng, trái/phải đi**. Vòng xuyến: có nhường TRÁI, không nhường PHẢI.",
                "TAB1_SAHINH",
            )
        if any(k in qt for k in ["vượt", "dừng xe", "đỗ xe", "quay đầu", "lùi xe", "chuyển làn", "chuyển hướng", "tránh xe", "mở cửa"]):
            return (
                "RULE_OVERTAKE_TURN",
                "Vượt, dừng, đỗ & quay đầu",
                "Dừng = tạm thời, Đỗ = không giới hạn thời gian. Đỗ cách lề **≤ 0,25m**, cách đường sắt **5m**.",
                "TAB1_KEYWORDS",
            )
        if any(k in qt for k in ["vận chuyển", "vận tải", "hành khách", "hàng hóa", "siêu trường", "động vật", "nguy hiểm", "trẻ em", "cứu hộ", "thời gian làm việc"]):
            return (
                "RULE_TRANSPORT",
                "Quy định vận tải & hàng hóa",
                "Kiểm tra điều kiện an toàn, giấy phép cơ quan có thẩm quyền; lái xe kinh doanh **≤ 10h/ngày, ≤ 48h/tuần**.",
                "TAB1_KEYWORDS",
            )
        return (
            "RULE_CONCEPT",
            "Khái niệm & Quy định chung",
            "Đọc kỹ từng vế định nghĩa (đặc biệt **phần đường xe chạy / làn đường / xe cơ giới / xe thô sơ**). Không chọn mù 'Cả ý 1 & 2'!",
            "TAB1_KEYWORDS",
        )

    # --- CHAPTER 2 ---
    if ch == 2:
        if any(k in qt for k in ["cháy", "khói", "nhiệt độ", "bỏng", "sơ cứu", "chảy máu", "tai nạn", "cứu hộ", "gãy xương", "ngạt", "điện giật"]):
            return (
                "CULTURE_FIRE_RESCUE",
                "PCCC & sơ cứu tai nạn",
                "Cháy xe: **tắt khóa điện, rời xe, dùng bình bột/bọt/CO2**. Bỏng: **dội nước mát sạch**, không bôi dầu mỡ.",
                "TAB1_KEYWORDS",
            )
        return (
            "CULTURE_ETHICS",
            "Văn hóa & đạo đức lái xe",
            "Ưu tiên **tôn trọng, nhường nhịn, giảm tốc, đi đúng làn, giúp đỡ người gặp nạn**.",
            "TAB1_KEYWORDS",
        )

    # --- CHAPTER 3 (non-critical) ---
    if ch == 3:
        if any(k in qt for k in ["dốc", "đèo", "hộp số", "số 1", "số tự động", "số cơ khí", "ly hợp", "côn", "phanh tay", "phanh đỗ"]):
            return (
                "TECH_SLOPE_GEAR",
                "Lên/xuống dốc & hộp số",
                "Lên/xuống dốc dài: **về số thấp** (phanh động cơ). Số tự động khởi hành: **đạp hết phanh rồi mới vào số**.",
                "TAB1_TECH",
            )
        if any(k in qt for k in ["mưa", "sương mù", "ban đêm", "trơn", "lầy", "ngập nước", "ô tô điện", "đường vòng", "chói đèn", "nổ lốp"]):
            return (
                "TECH_SAFETY_WEATHER",
                "Mưa, đêm, đường trơn & xe điện",
                "Mưa/sương mù/đêm gặp xe ngược: **giảm tốc, bật đèn chiếu gần (cốt)**, không phanh gấp/đánh lái đột ngột.",
                "TAB1_TECH",
            )
        return (
            "TECH_DRIVING",
            "Kỹ thuật lái xe cơ bản",
            "Luôn chọn thao tác **êm, chậm, đúng trình tự, quan sát trước–sau** và giữ vòng tua động cơ hợp lý.",
            "TAB1_TECH",
        )

    # --- CHAPTER 4 ---
    if ch == 4:
        if "bảng đồng hồ" in qt or "ký hiệu" in qt or "biểu tượng" in qt or "nút bấm" in qt or "thiết bị như hình" in qt:
            return (
                "STRUCT_DASHBOARD",
                "Đèn cảnh báo & nút trên xe",
                "Đèn **ĐỎ** = nguy hiểm dừng kiểm tra ngay; **VÀNG** = cảnh báo hệ thống cần kiểm tra sớm.",
                "TAB1_TECH",
            )
        if any(k in qt for k in ["niên hạn", "bảo dưỡng", "kiểm tra", "dầu bôi trơn", "không nổ", "diesel"]):
            return (
                "STRUCT_MAINTENANCE",
                "Niên hạn, kiểm tra & bảo dưỡng",
                "Niên hạn: **Xe tải 25 năm | Xe khách > 8 chỗ 20 năm**. Diesel không nổ: nhiên liệu lẫn khí/tắc lọc.",
                "TAB1_TECH",
            )
        return (
            "STRUCT_COMPONENT",
            "Cấu tạo & chức năng bộ phận",
            "Nối 1-1: **Ly hợp** = truyền/ngắt | **Hộp số** = lùi | **Lái** = đổi hướng | **Ắc quy** = tích điện | **Dây đai** = hãm giữ.",
            "TAB1_TECH",
        )

    # --- CHAPTER 5 (Biển báo 301–485) ---
    if ch == 5:
        if any(k in qt for k in ["rẽ trái", "rẽ phải", "quay đầu"]):
            return (
                "SIGN_TURN_UTURN",
                "Biển cấm rẽ & quay đầu",
                "Nhớ bẫy đỏ: **Cấm rẽ trái KHÔNG cấm quay đầu; Cấm quay đầu KHÔNG cấm rẽ trái** (trừ biển vẽ cả hai).",
                "TAB2_PAIRS",
            )
        if any(k in qt for k in ["dừng xe", "đỗ xe", "cấm dừng", "cấm đỗ"]):
            return (
                "SIGN_STOP_PARK",
                "Biển cấm dừng & cấm đỗ",
                "1 gạch chéo = **Cấm đỗ** (vẫn được dừng); dấu **X** = **Cấm cả dừng lẫn đỗ**.",
                "TAB2_PAIRS",
            )
        if any(k in qt for k in ["ưu tiên", "stop", "không ưu tiên"]):
            return (
                "SIGN_PRIORITY",
                "Nhóm biển ưu tiên",
                "**Hình thoi vàng** = Bắt đầu ưu tiên | **Tam giác ngược** = Nhường đường | **Mũi tên đậm cắt ngang** = Giao đường không ưu tiên.",
                "TAB2_PAIRS",
            )
        if any(k in qt for k in ["vượt", "tốc độ", "chiều ngang", "chiều cao", "trọng tải", "tải trọng", "cự ly", "chiều dài", "trục"]):
            return (
                "SIGN_OVERTAKE_SPEED_DIM",
                "Biển cấm vượt, tốc độ & khổ xe",
                "Mũi tên **dọc = Cao**, mũi tên **ngang = Rộng**. Biển xám gạch chéo = **Hết lệnh cấm/hạn chế**.",
                "TAB2_PAIRS",
            )
        if any(k in qt for k in ["cấm "]) and not any(k in qt for k in ["hết cấm", "biển chỉ dẫn", "biển báo hiệu", "vạch kẻ"]):
            if qid <= 355 or any(k in et for k in ["p.10", "p.11", "cấm nhỏ cấm lớn", "cấm ô tô"]):
                return (
                    "SIGN_PROHIBITION_VEHICLE",
                    "Biển cấm — Cấm nhỏ cấm lớn",
                    "Nấc xe: **Con → Tải → Máy kéo → Rơ-moóc** (cấm trước cấm luôn sau). **Gắn máy ≠ Mô tô**.",
                    "TAB2_HIERARCHY",
                )
            return (
                "SIGN_PROHIBITION_VEHICLE",
                "Nhóm biển cấm (tròn đỏ)",
                "Tròn viền đỏ nền trắng = **CẤM**. Xe ưu tiên không phải theo Đường cấm/Ngược chiều, nhưng phải theo STOP & khổ xe.",
                "TAB2_SHAPES",
            )
        if any(k in et for k in ["biển phụ", "vạch ", "s.50", "vạch kẻ"]) or any(k in qt for k in ["biển phụ", "vạch kẻ", "vạch "]):
            return (
                "SIGN_SUB_MARKING",
                "Biển phụ & vạch kẻ đường",
                "Chữ nhật trắng viền đen = **Biển phụ** bổ sung phạm vi/xe áp dụng. **Vạch đứt được đè, vạch liền cấm đè**.",
                "TAB2_SHAPES",
            )
        if any(k in et for k in ["chỉ dẫn", "i.4", "vuông", "chữ nhật nền xanh"]) or any(k in qt for k in ["chỉ dẫn", "đường một chiều", "khu vực", "cao tốc", "bãi đỗ", "quay xe", "cầu vượt"]):
            if "hướng đi phải theo" in qt or "vòng xuyến" in qt or "phải đi vòng" in qt:
                return (
                    "SIGN_MANDATORY",
                    "Biển hiệu lệnh (tròn xanh)",
                    "**Tròn nền xanh = HIỆU LỆNH** (bắt buộc làm theo). Phân biệt với **Vuông xanh = CHỈ DẪN**.",
                    "TAB2_SHAPES",
                )
            return (
                "SIGN_GUIDE",
                "Biển chỉ dẫn (vuông xanh)",
                "**Vuông/Chữ nhật xanh = CHỈ DẪN**. Khác với **Tròn xanh = HIỆU LỆNH** bắt buộc.",
                "TAB2_SHAPES",
            )
        if any(k in et for k in ["hiệu lệnh", "r.3", "r.4", "tròn nền xanh", "tròn xanh"]) or any(k in qt for k in ["hiệu lệnh", "phải theo", "tốc độ tối thiểu", "hướng đi phải"]):
            return (
                "SIGN_MANDATORY",
                "Biển hiệu lệnh (tròn xanh)",
                "**Tròn nền xanh = HIỆU LỆNH** bắt buộc theo. Đặt trước ngã tư → áp dụng ngã tư sau; đặt sau → áp dụng đoạn đường.",
                "TAB2_SHAPES",
            )
        if any(k in et for k in ["w.2", "nguy hiểm", "cảnh báo", "tam giác"]) or (356 <= qid <= 415):
            return (
                "SIGN_DANGER",
                "Biển nguy hiểm / cảnh báo",
                "**Tam giác vàng viền đỏ = NGUY HIỂM**. Thấy là cảnh báo trước (giảm tốc, quan sát).",
                "TAB2_SHAPES",
            )
        return (
            "SIGN_GUIDE",
            "Biển chỉ dẫn & nhận diện chung",
            "5 nhóm: **Tròn đỏ=Cấm | Tam giác vàng=Nguy hiểm | Tròn xanh=Hiệu lệnh | Vuông xanh=Chỉ dẫn | Trắng đen=Phụ**.",
            "TAB2_SHAPES",
        )

    # --- CHAPTER 6 (Sa hình 486–600) ---
    et_pos = (
        et.replace("không có xe ưu tiên", "")
        .replace("không có biển báo ưu tiên", "")
        .replace("không có biển báo", "")
        .replace("đường không ưu tiên", "")
    )
    if any(k in qt for k in ["vi phạm", "chấp hành đúng", "đúng quy tắc", "sai quy tắc", "phạm luật", "vượt đèn"]):
        if "xe nào đi trước" not in qt and "thứ tự" not in qt:
            return (
                "SAHINH_VIOLATION",
                "Sa hình — Xe đúng / vi phạm",
                "Soi lần lượt: **Đèn tín hiệu → Mũi tên làn đường → Biển cấm (xe khách ≠ tải ≠ con)**.",
                "TAB1_SAHINH",
            )
    if any(k in et_pos for k in ["cảnh sát giao thông", "csgt", "vòng xuyến", "tín hiệu đèn", "đèn xanh", "đèn đỏ"]):
        return (
            "SAHINH_STEP5_SPECIAL",
            "Sa hình B5 — CSGT, đèn & vòng xuyến",
            "CSGT giơ thẳng: **tất cả dừng**; dang ngang: **trước/sau dừng, trái/phải đi**. Có vòng xuyến nhường **TRÁI**.",
            "TAB1_SAHINH",
        )
    if any(k in et_pos for k in ["lọt vào giao lộ", "đã vào giao lộ", "nhất chớm", "nằm trong giao lộ"]):
        return (
            "SAHINH_STEP1_ENTERED",
            "Sa hình B1 — Nhất Chớm",
            "**Bước 1 — Nhất Chớm:** Xe nào bánh đã vượt vạch, lọt hẳn vào giao lộ → đi **TRƯỚC HẾT**.",
            "TAB1_SAHINH",
        )
    if any(k in et_pos for k in ["xe ưu tiên", "cứu hỏa", "chữa cháy", "quân sự", "công an", "cứu thương", "nhì ưu"]):
        return (
            "SAHINH_STEP2_PRIORITY_VEH",
            "Sa hình B2 — Nhì Ưu",
            "**Bước 2 — Nhì Ưu:** **Hỏa (Chữa cháy) → Quân (Quân sự) → Công (Công an) → Thương (Cứu thương)**.",
            "TAB1_SAHINH",
        )
    if any(k in et_pos for k in ["đường ưu tiên", "w.207", "w.208", "i.401", "tam giác ngược", "hình thoi", "tam đường", "biển báo ưu tiên"]):
        return (
            "SAHINH_STEP3_PRIORITY_ROAD",
            "Sa hình B3 — Tam Đường",
            "**Bước 3 — Tam Đường:** Soi biển **thoi vàng / mũi tên đậm** (ưu tiên) vs **tam giác ngược** (nhường đường).",
            "TAB1_SAHINH",
        )
    return (
        "SAHINH_STEP4_DIRECTION",
        "Sa hình B4 — Tứ Hướng",
        "**Bước 4 — Tứ Hướng:** Đường ngang cấp xét: **Bên phải trống → Rẽ phải → Đi thẳng → Rẽ trái**.",
        "TAB1_SAHINH",
    )


def build_quick_solve(q: dict, pattern_id: str) -> str:
    ans = clean_text(q["options"][q["correct_option"] - 1])
    raw_exp = strip_explanation_prefix(q.get("explanation", ""))
    # Trim full bureaucratic openings cleanly (including comma inside law title)
    cleaned_exp = re.sub(
        r"^(Theo\s+Luật\s+Trật tự,\s*an toàn giao thông đường bộ[^.:]*[:.]?\s*|Theo\s+Luật[^.:]+[,.:]\s*|Theo\s+Quy chuẩn[^.:]+[,.:]\s*|Theo\s+quy định[^.:]+[,.:]\s*|Căn cứ[^.:]+[,.:]\s*)",
        "",
        raw_exp,
        flags=re.IGNORECASE,
    ).strip()
    cleaned_exp = re.sub(r"^[,.;:\s]+", "", cleaned_exp).strip()
    # Clean stray lowercase start after prefix removal
    if cleaned_exp and cleaned_exp[0] == "'":
        pass
    elif cleaned_exp and cleaned_exp[0].islower():
        cleaned_exp = cleaned_exp[0].upper() + cleaned_exp[1:]
    cleaned_exp = re.sub(r"Mẹo nhớ[^.]*\.\s*", "", cleaned_exp).strip()
    short_ans = ans if len(ans) <= 72 else shorten_sentence(ans, 70)
    if not cleaned_exp:
        return f"Chốt đáp án: **{short_ans}**."
    summary = shorten_sentence(cleaned_exp, 210)
    if not summary:
        return f"Chốt thẳng: **{short_ans}**."
    # Bold answer phrase only at whole-word boundary to avoid mid-word bolding (e.g. "70 mét")
    bare_ans = ans.rstrip(".")
    if bare_ans and len(bare_ans) <= 60:
        pat = re.compile(r"(?<!\w)" + re.escape(bare_ans) + r"(?!\w)", re.IGNORECASE)
        if pat.search(summary):
            return pat.sub(lambda m: f"**{m.group(0)}**", summary, count=1)
    # Also handle single numeric speed/distance without unit suffix mismatch
    if re.match(r"^\d+\s*m$", bare_ans, flags=re.IGNORECASE):
        num = bare_ans.split()[0]
        pat = re.compile(r"(?<!\w)" + re.escape(num) + r"\s*(?:m|mét)(?!\w)", re.IGNORECASE)
        if pat.search(summary):
            return pat.sub(lambda m: f"**{m.group(0)}**", summary, count=1)
    return f"Chốt **{short_ans}** — {summary}"


def optimize_images(src_images: Path, dst_images: Path) -> tuple[int, int]:
    dst_images.mkdir(parents=True, exist_ok=True)
    # Clean stale images
    for old in dst_images.glob("*.webp"):
        old.unlink()
    total_bytes = 0
    count = 0
    for src_path in sorted(src_images.glob("cau_*.webp")):
        qid = int(src_path.stem.replace("cau_", ""))
        dst_path = dst_images / f"q{qid}.webp"
        with Image.open(src_path) as im:
            im = im.convert("RGB")
            # Keep sa hình readable on zoom, road signs razor sharp, stay well under 15 MB APK
            max_w = 720 if qid >= 486 else 640
            max_h = 540
            quality = 68 if qid >= 486 else 72
            w, h = im.size
            scale = min(1.0, max_w / w, max_h / h)
            if scale < 1.0:
                nw, nh = max(1, int(round(w * scale))), max(1, int(round(h * scale)))
                im = im.resize((nw, nh), Image.Resampling.LANCZOS)
            im.save(dst_path, "WEBP", quality=quality, method=6)
        total_bytes += dst_path.stat().st_size
        count += 1
    return count, total_bytes


def generate_30_exams(questions: list[dict]) -> list[dict]:
    """
    Exact Hạng B structure (01/06/2025):
      8 Ch1 non-critical + 1 Critical + 1 Ch2 non-critical + 1 Ch3 non-critical
      + 1 Ch4 + 9 Ch5 + 9 Ch6 = 30 questions.
    Round-robin shuffled queues maximize unique coverage across all 30 exams.
    """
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
    quotas = [
        ("ch1", 8),
        ("crit", 1),
        ("ch2", 1),
        ("ch3", 1),
        ("ch4", 1),
        ("ch5", 9),
        ("ch6", 9),
    ]

    queues: dict[str, list[int]] = {}
    for key, ids in pools.items():
        shuffled = list(ids)
        rng.shuffle(shuffled)
        queues[key] = shuffled

    def draw(key: str, n: int, already: set[int]) -> list[int]:
        picked: list[int] = []
        while len(picked) < n:
            if not queues[key]:
                refill = list(pools[key])
                rng.shuffle(refill)
                queues[key] = refill
            # Avoid duplicates within same exam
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

    exams = []
    used_all = set()
    for exam_no in range(1, 31):
        already: set[int] = set()
        qids: list[int] = []
        for key, count in quotas:
            qids.extend(draw(key, count, already))
        # Sort by chapter order matching official exam flow (Ch1->crit->Ch2->Ch3->Ch4->Ch5->Ch6)
        assert len(qids) == 30
        assert len(set(qids)) == 30
        used_all.update(qids)
        exams.append({
            "id": exam_no,
            "title": f"Đề {exam_no:02d}",
            "question_ids": qids,
        })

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
- Cross-verified and updated the exact official 60 critical question flags (`is_critical`) per
  Cục Cảnh sát giao thông Công văn 2262/CSGT-P5 (effective 01/06/2025): 47 Ch1 + 2 Ch2 + 11 Ch3.
- Enriched each question with `pattern_id`, `pattern_name`, concise `quick_solve`, `hack_tip`,
  and `framework_ref` metadata for cognitive-framework learning.
- Resized and re-encoded the 318 illustration WebP files for compact offline mobile storage.

## MIT License Text (On_THI_GPLX_B)

```text
{mit_text.strip()}
```

## Disclaimer

Question contents reflect publicly published Vietnamese driving theory exam regulations
(Luật Trật tự, an toàn giao thông đường bộ & Bộ 600 câu hỏi sát hạch lái xe cơ giới đường bộ
của Cục Cảnh sát giao thông — Bộ Công an, áp dụng từ 01/06/2025). B-Pass 48H is an independent
educational app and is not affiliated with any government agency.
"""
    (REPO_ROOT / "THIRD_PARTY_NOTICES.md").write_text(notices, encoding="utf-8")


def main() -> None:
    raw_path = SRC_DIR / "src/data/questions.json"
    if not raw_path.exists():
        raise FileNotFoundError(f"Source dataset not found: {raw_path}")

    raw_qs = json.loads(raw_path.read_text(encoding="utf-8"))
    assert len(raw_qs) == 600, f"Expected 600 questions, got {len(raw_qs)}"

    if "--json-only" in sys.argv:
        img_count = len(list(ASSETS_IMAGES.glob("q*.webp")))
        img_bytes = sum(p.stat().st_size for p in ASSETS_IMAGES.glob("q*.webp"))
        print(f"Reusing {img_count} existing optimized images ({img_bytes / 1024 / 1024:.2f} MB)")
    else:
        print("Optimizing 318 WebP images...")
        img_count, img_bytes = optimize_images(SRC_DIR / "public/images", ASSETS_IMAGES)
        print(f"Optimized {img_count} images -> {img_bytes / 1024 / 1024:.2f} MB total")

    out_qs = []
    pattern_counter = Counter()
    for q in raw_qs:
        qid = int(q["id"])
        ch = int(q["chapter"])
        is_crit = qid in OFFICIAL_CRITICAL_IDS
        options = [clean_text(opt) for opt in q["options"]]
        correct_index = int(q["correct_option"]) - 1
        assert 0 <= correct_index < len(options), f"Bad correct_index for q{qid}"

        image_name = None
        if q.get("image"):
            candidate = f"q{qid}.webp"
            assert (ASSETS_IMAGES / candidate).exists(), f"Missing image {candidate}"
            image_name = candidate

        pattern_id, pattern_name, hack_tip, framework_ref = classify_pattern(q, is_crit)
        quick_solve = build_quick_solve(q, pattern_id)
        pattern_counter[pattern_id] += 1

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

    # Strict assertions
    assert len(out_qs) == 600
    assert sum(1 for q in out_qs if q["is_critical"]) == 60
    assert sum(1 for q in out_qs if q["chapter"] == 1) == 180
    assert sum(1 for q in out_qs if q["chapter"] == 2) == 25
    assert sum(1 for q in out_qs if q["chapter"] == 3) == 58
    assert sum(1 for q in out_qs if q["chapter"] == 4) == 37
    assert sum(1 for q in out_qs if q["chapter"] == 5) == 185
    assert sum(1 for q in out_qs if q["chapter"] == 6) == 115
    assert sum(1 for q in out_qs if q["image"] is not None) == 318
    for q in out_qs:
        assert q["question"] and q["quick_solve"] and q["hack_tip"] and q["pattern_id"] and q["framework_ref"]

    ASSETS_DATA.mkdir(parents=True, exist_ok=True)
    qs_out_path = ASSETS_DATA / "questions_600.json"
    qs_out_path.write_text(json.dumps(out_qs, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    exams = generate_30_exams(out_qs)
    exams_out_path = ASSETS_DATA / "exams_30.json"
    exams_out_path.write_text(json.dumps(exams, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    write_notices()

    print(f"Wrote {qs_out_path} ({qs_out_path.stat().st_size / 1024:.1f} KB)")
    print(f"Wrote {exams_out_path} ({exams_out_path.stat().st_size / 1024:.1f} KB)")
    print("Pattern distribution:")
    for pid, cnt in sorted(pattern_counter.items()):
        print(f"  {pid:28s}: {cnt}")


if __name__ == "__main__":
    main()
