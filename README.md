# ShopAI – Ứng dụng Android hỗ trợ mua sắm thông minh tích hợp AI

## 1. Giới thiệu
**ShopAI** là ứng dụng Android Native viết bằng **Kotlin** theo kiến trúc **MVVM**, kết hợp **On-device AI (Google ML Kit)** và **Cloud AI (Google Gemini API)** theo mô hình **Hybrid AI**:
- Duyệt/tìm kiếm sản phẩm từ RESTful API, lưu giỏ hàng, yêu thích và lịch sử trò chuyện ngoại tuyến với **Room Database**.
- Quét nhãn sản phẩm theo thời gian thực bằng **CameraX + ML Kit Text Recognition v2 (OCR)** và nhận diện/khoanh vùng vật thể bằng **ML Kit Object Detection & Tracking**, kết hợp **Gemini API** để phân loại chi tiết và tư vấn mua sắm.

## 2. Kiến trúc hệ thống (MVVM + Hybrid AI)

```mermaid
flowchart LR
    UI["UI Layer (XML + ViewBinding + Material 3)"] --> VM["ViewModel + StateFlow"]
    VM --> PR["ProductRepository (Retrofit + DummyJSON)"]
    VM --> CR["CartRepository (Room: Cart & Favorites)"]
    VM --> AR["AiRepository (Retrofit + Gemini API + ChatDao)"]
    CAM["CameraX (Preview + ImageAnalysis)"] --> OCR["OcrAnalyzer -> OcrRepository (ML Kit OCR Offline)"]
    CAM --> OBJ["ObjectAnalyzer -> OverlayView (ML Kit Object Detection)"]
    OCR -->|"Chuỗi chữ (Hybrid)"| AR
    OBJ -->|"Crop Bitmap JPEG -> recycle()"| AR
```

## 3. Công nghệ sử dụng
- **Ngôn ngữ & Giao diện:** Kotlin, XML (`ConstraintLayout`, `ViewBinding`, `Material 3`, hỗ trợ **Dark Mode** & **Edge-to-Edge**), `RecyclerView` (`ListAdapter` + `DiffUtil`), `SwipeRefreshLayout`, `Navigation Component` + `Safe Args`, `Explicit Intent` & `Implicit Intent` (`ACTION_SEND`).
- **Kiến trúc & Bất đồng bộ:** MVVM (`ViewModel`, `StateFlow`, `Repository`), `Kotlin Coroutines` (`viewModelScope`, `Dispatchers.IO`).
- **Lưu trữ cục bộ:** Room Database (`CartItemEntity`, `FavoriteEntity`, `ChatHistoryEntity`) với KSP.
- **Mạng & Ảnh:** Retrofit 2, Gson, OkHttp `HttpLoggingInterceptor` (chỉ bật ở bản Debug và ẩn header `x-goog-api-key`), Glide.
- **On-device AI & Camera:** CameraX `1.4.2` (`Preview` + `ImageAnalysis` với `STRATEGY_KEEP_ONLY_LATEST`), ML Kit Text Recognition `16.0.1` (bundled), ML Kit Object Detection `17.0.2` (`STREAM_MODE` + phân loại + `trackingId` + `OverlayView`).
- **Dữ liệu & Cloud AI:**
  - Sản phẩm: [DummyJSON Products API](https://dummyjson.com/)
  - Trợ lý & Phân tích ảnh AI: Google Gemini API (`gemini-3.5-flash-lite`) gọi qua Retrofit với header `x-goog-api-key`.

## 4. Tính năng chính
1. **Trang chủ & Tìm kiếm đa phương thức:**
   - Lưới sản phẩm 2 cột, kéo để làm mới (`SwipeRefreshLayout`), phân trang cuộn vô hạn (`limit`/`skip`), tìm kiếm debounce 400ms, lọc danh mục giữ nguyên vị trí cuộn ngang, xử lý trạng thái Loading/Empty/Lỗi mạng + báo lỗi khi tải thêm trang.
   - **Quét nhãn chữ (ML Kit OCR):** Chạy offline thời gian thực, chốt sau 3 khung ổn định (`STABLE_FRAMES_REQUIRED = 3`), throttle 1000ms, hỗ trợ Tạm dừng / Quét 1 lần và chuyển văn bản sang tìm kiếm hoặc hỏi ShopAI (Hybrid AI).
   - **Nhận diện & khoanh vùng vật thể (ML Kit Object Detection + Gemini):** Khoanh vùng trực tiếp trên `OverlayView` (chuẩn tọa độ upright + `FILL_CENTER`, kèm `#trackingId` & `%`), hỗ trợ cắt đúng `boundingBox` upright → nén JPEG → `Bitmap.recycle()` → gửi Gemini phân loại chi tiết và tìm sản phẩm tương tự.
2. **Chi tiết sản phẩm, Chia sẻ & Nhận xét AI:**
   - Slider ảnh `ViewPager2` kèm chỉ báo trang `1/N`, khóa nút **Thêm vào giỏ** khi hết hàng, nút **Chia sẻ sản phẩm** (`Implicit Intent ACTION_SEND`), **Yêu thích**, và **Hỏi ShopAI về món này**.
3. **Trợ lý mua sắm ShopAI:**
   - Hiển thị tin nhắn người dùng ngay lập tức khi gửi, tư vấn theo ngữ cảnh danh sách sản phẩm trong cửa hàng, hỗ trợ gửi lại khi lỗi mạng mà không nhân đôi tin nhắn, lưu lịch sử hội thoại trong Room để xem lại khi mất mạng.
4. **Giỏ hàng & Yêu thích:**
   - Tách 2 tab, hiển thị Badge tổng số lượng trên thanh điều hướng dưới (`BottomNavigationView`), giữ đúng `% giảm giá` khi chuyển từ Yêu thích sang Giỏ hàng, và Dialog xác nhận đặt hàng.

## 5. Ảnh chụp màn hình thực tế (Screenshots)

| Trang chủ & Danh mục | Chi tiết & Nhận xét ShopAI | Trợ lý AI (Gemini) | Giỏ hàng & Badge (Room) |
| :---: | :---: | :---: | :---: |
| ![Trang chủ](screenshots/01_home.png) | ![Chi tiết & ShopAI](screenshots/02_detail_ai.png) | ![Trợ lý AI](screenshots/03_ai_chat.png) | ![Giỏ hàng](screenshots/04_cart.png) |

## 6. Phân công công việc nhóm

| Thành viên | Vai trò & Nhánh | Phạm vi phụ trách |
| :--- | :--- | :--- |
| **Tuấn** | Nhóm trưởng (`tuan`) | Hạ tầng Git/Gradle, MVVM (`ShopAiApp`), Trợ lý AI (`AiRepository`, `AiChatFragment`), CameraX + ML Kit OCR & Object Detection lai Gemini, Review PR & Tài liệu (`README.md`, `ai-disclosure.md`). |
| **Thuận** | Thành viên (`thuan`) | Luồng Trang chủ & Chi tiết sản phẩm (`HomeFragment`, `HomeViewModel`, `DetailFragment`, `DetailViewModel`, `ProductRepository`), phân trang `limit/skip`, tìm kiếm debounce 400ms, Safe Args & Chia sẻ sản phẩm. |
| **Lộc** | Thành viên (`loc`) | Lưu trữ Offline Room (`AppDatabase`, `CartDao`, `FavoriteDao`), Giỏ hàng & Yêu thích (`CartFragment`, `CartViewModel`, giữ đúng `% giảm giá`, Dialog đặt hàng, Badge số lượng trên BottomNavigationView). |

## 7. Hướng dẫn cài đặt và chạy ứng dụng
1. Cài **Android Studio** (hỗ trợ Android Gradle Plugin 8.7+, minSdk 24). Vào **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** chọn **JDK 17** hoặc **JDK 21**.
2. Clone repository về máy và mở thư mục `ShopAI` trong Android Studio.
3. Lấy Gemini API Key tại [Google AI Studio](https://aistudio.google.com/).
4. Tạo hoặc mở file `local.properties` ở thư mục gốc của project (tham khảo `local.properties.example`) và thêm dòng:
   ```properties
   GEMINI_API_KEY=your_actual_api_key_here
   ```
5. Nhấn **Sync Project with Gradle Files** và chạy ứng dụng trên thiết bị Android thật (khuyên dùng để test Camera OCR & Object Detection) hoặc máy ảo (API 24+, cấu hình Back Camera sang `Webcam0` hoặc `VirtualScene`).
6. Chạy kiểm thử đơn vị (8/8 unit tests):
   ```bash
   ./gradlew testDebugUnitTest
   ```

> **Lưu ý bảo mật & tối ưu bộ nhớ:**
> - `local.properties` và `build/` đã nằm trong `.gitignore`, tuyệt đối không commit lên GitHub; khóa đọc qua `BuildConfig.GEMINI_API_KEY` và truyền qua header `x-goog-api-key` (đã `redactHeader` trên Logcat).
> - Quản lý tài nguyên CameraX/ML Kit chặt chẽ: `imageProxy.close()` luôn gọi trong `addOnCompleteListener`, giải phóng `clearAnalyzer()` → `unbindAll()` → `close()` → `shutdown()` trong `onDestroy()`, và gọi `Bitmap.recycle()` trong `finally` sau khi nén JPEG.

## 8. Gỡ lỗi (Debug với Logcat)
- Lọc Logcat theo tag **`ShopAI_DEBUG`** hoặc **`ObjectAnalyzer`** để theo dõi luồng gọi API, OCR, Object Detection và thao tác Room.
- Lọc theo tag **`OkHttp`** (chỉ bật ở bản Debug) để xem HTTP request/response (header `x-goog-api-key` được ẩn tự động).
