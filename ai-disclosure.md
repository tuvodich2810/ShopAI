# Khai báo minh bạch về việc sử dụng công cụ AI (AI Disclosure)

Tài liệu này mô tả minh bạch việc sử dụng các công cụ trí tuệ nhân tạo (AI) trong quá trình phát triển ứng dụng **ShopAI**, đáp ứng đủ 4 mục yêu cầu của học phần **Phát triển ứng dụng di động (Mobile App) tích hợp AI — VLSC**.

## 1. Công cụ AI đã sử dụng
- **Công cụ hỗ trợ lập trình:** Trợ lý lập trình AI (Antigravity / Gemini) hỗ trợ thiết kế cấu trúc MVVM, tối ưu giao diện Material 3 + Dark Mode, tích hợp CameraX + ML Kit và viết Unit Test.
- **Công cụ AI tích hợp bên trong ứng dụng:**
  - **On-device AI (Google ML Kit):** Text Recognition v2 (`16.0.1` bản bundled, chạy offline) và Object Detection & Tracking (`17.0.2`, `STREAM_MODE`).
  - **Cloud AI (Google Gemini API — `gemini-3.5-flash-lite`):** Phân tích nhanh sản phẩm, trò chuyện tư vấn mua sắm theo ngữ cảnh, và phân loại chi tiết ảnh vật thể đã cắt theo `boundingBox` (kiến trúc lai Hybrid AI).

## 2. Các phần mã nguồn / prompt được AI hỗ trợ
- Khởi tạo khung kiến trúc MVVM (`ShopAiApp`, `Repository`, `ViewModel`, `StateFlow`), tầng mạng Retrofit/DTO (`GeminiRequest`, `ProductResponse`) và Room Database (`AppDatabase`, `CartDao`, `FavoriteDao`, `ChatDao`).
- Hỗ trợ xây dựng pipeline CameraX + ML Kit (`OcrAnalyzer`, `OcrViewModel`, `ObjectAnalyzer`, `OverlayView`, `ObjectCropUtils`) và tối ưu giao diện XML (`ConstraintLayout`, `ViewBinding`, `values-night/colors.xml`).
- Thiết kế các prompt tiếng Việt có cấu trúc (phân tích sản phẩm 3 ý ngắn, tư vấn theo danh sách sản phẩm không bịa đặt, trích xuất `KEYWORD:`/`SUMMARY:` từ ảnh cắt vật thể).

## 3. Xác nhận kiểm chứng của nhóm sinh viên
- Toàn bộ mã nguồn do AI hỗ trợ đều được nhóm đọc hiểu, rà soát quy chuẩn đặt tên, Null Safety (không dùng `!!`), kiểm tra bảo mật khóa API (`local.properties` nằm trong `.gitignore`, truyền qua `x-goog-api-key`, ẩn log bằng `redactHeader`).
- Nhóm đã kiểm tra kỹ 3 quy tắc quản lý tài nguyên CameraX & ML Kit: gọi `imageProxy.close()` trong `addOnCompleteListener`, giải phóng `clearAnalyzer()` → `unbindAll()` → `detector.close()`/`recognizer.close()` → `executor.shutdown()`, và gọi `Bitmap.recycle()` trong `finally` sau khi nén JPEG.
- Đã viết và kiểm chứng các Unit Test tại `ShopAiUnitTest.kt` (tính giá giảm, mapping DTO/Room, ổn định 3 khung OCR, cắt khung `clampCropRect`, phân tích phản hồi Gemini Vision).

## 4. Các giới hạn đã biết (Known Limitations)
- **Phân loại thô của ML Kit Object Detection (On-device):** Mô hình mặc định chỉ nhận diện tối đa 5 vật thể nổi bật thuộc 5 nhóm thô (*Fashion good, Food, Home good, Place, Plant*) và `trackingId` có thể đổi khi vật thể bị che khuất hoặc ánh sáng yếu. Ứng dụng khắc phục bằng nút **Phân tích bằng ShopAI** (cắt vùng vật thể gửi Gemini phân loại chi tiết).
- **Nhận diện dấu tiếng Việt của ML Kit OCR:** Bản Latin OCR có thể nhầm một số dấu tiếng Việt chồng phức tạp; ứng dụng giảm nhấp nháy bằng cơ chế chốt 3 khung ổn định (`STABLE_FRAMES_REQUIRED = 3`) và throttle 1000ms.
- **Bảo mật API Key phía client:** Dù khóa được tách khỏi mã nguồn qua `local.properties` + `BuildConfig`, với môi trường production thực tế cần đặt khóa tại backend proxy thay vì nạp trực tiếp vào APK.
- **Dữ liệu cửa hàng & Thanh toán:** Dữ liệu sản phẩm lấy từ DummyJSON (tên sản phẩm tiếng Anh) và chức năng đặt hàng hiện ở mức mô phỏng xác nhận đơn (chưa kết nối cổng thanh toán thật).
