# B-Pass 48H — Ôn thi lý thuyết Bằng B (600 câu BCA 2025)

Ứng dụng Android Native offline (Kotlin • XML ViewBinding • Material 3 • SQLite thuần) giúp người chưa học gì nắm trọn **bộ 600 câu lý thuyết lái xe Hạng B (Bộ Công an, áp dụng từ 01/06/2025)** qua Khung Tư Duy, Giải Mã Biển Báo Vector và 30 Đề Thi Thử kèm Mẹo Chốt Nhanh.

## Kiến trúc kỹ thuật
- **Kotlin**, Min SDK 26, Target SDK 35, `abiFilters = ["arm64-v8a"]`, R8 minification & resource shrinking.
- **UI siêu nhẹ:** XML ViewBinding + Material 3 (Dark Mode mặc định + Light Mode), RecyclerView + DiffUtil, **không** Jetpack Compose, **không** NDK/Rust.
- **Offline Storage:** `SQLiteOpenHelper` (`exam_attempts`, `wrong_questions`, `critical_progress`).
- **Đồ họa Biển báo:** 39 VectorDrawable chuẩn QCVN sắc nét + 318 ảnh WebP tối ưu (~3.1 MB).
- **CI/CD:** `.github/workflows/build-apk.yml` tự động chạy unit test, build và upload `app-release.apk` (đã ký bằng debug keystore hợp lệ, cài trực tiếp không lỗi "App not installed") và `app-debug.apk`.

## 4 Tab chính
1. **Khung 600 Câu:** Lộ trình cấp tốc 48H + 5 Thẻ Tư Duy tương tác (Điểm liệt, Từ khóa & Hạng B 2025, Bảng tốc độ & khoảng cách duy nhất, Kỹ thuật lái & cấu tạo xe, Sa hình 5 bước) kèm nút *Test nhanh 5 câu dạng này*.
2. **Giải Mã Biển Báo:** 5 quy tắc hình & màu, sơ đồ tương tác *Cấm nhỏ cấm luôn lớn*, cảnh báo đỏ *Cấm rẽ trái không cấm quay đầu*, 15 cặp biển dễ nhầm song song và mini-game *Phản xạ biển báo 30 giây*.
3. **30 Đề Thi Thử:** 30 đề cố định phủ đều theo đúng cơ cấu `8 QT + 1 Liệt + 1 VH + 1 KT + 1 CT + 9 Biển + 9 Sa hình` + Đề ngẫu nhiên. Hỗ trợ chuyển nhanh *Thi Thật* / *Luyện Nhanh*, phóng to ảnh sa hình, bản đồ lỗ hổng theo `pattern_id` và chữa bài 3 tầng (*Dạng câu → Cách chốt → Mẹo 3 giây*).
4. **Cày Điểm Liệt & Câu Sai:** 60 câu điểm liệt chính thức (Công văn 2262/CSGT-P5: 47 Ch.1 + 2 Ch.2 + 11 Ch.3), sổ tay câu sai gom theo dạng, ôn theo 6 chương, Dark/Light mode, nhập gói `questions_600.json` / `.zip` có kiểm tra schema ngay trên máy.

## Chạy kiểm thử & Build APK
```bash
# Chạy lại script tạo dataset & tối ưu ảnh (tùy chọn)
python3 scripts/build_dataset.py --json-only

# Unit tests + Debug & Signed Release APK
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

## Nguồn dữ liệu & Bản quyền
Xem chi tiết tại [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Dữ liệu 600 câu và hình minh họa dẫn xuất theo giấy phép MIT từ:
- `Copyright (c) 2024-2026 Thi Thanh Chuong` — https://github.com/thichuong/On_THI_GPLX_B
- Cờ 60 câu điểm liệt được đối chiếu chuẩn hóa theo Công văn 2262/CSGT-P5 (áp dụng 01/06/2025).