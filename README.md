# ShopAI – Ứng dụng Android hỗ trợ mua sắm thông minh tích hợp AI

## 1. Giới thiệu
**ShopAI** là ứng dụng Android Native viết bằng **Kotlin** theo kiến trúc **MVVM**, hỗ trợ người dùng duyệt/tìm kiếm sản phẩm từ RESTful API, lưu giỏ hàng và danh sách yêu thích ngoại tuyến với **Room Database**, đồng thời tích hợp **Google Gemini API** để tư vấn mua sắm thông minh và đánh giá nhanh sản phẩm.

## 2. Công nghệ sử dụng
- **Ngôn ngữ & Giao diện:** Kotlin, XML (`ConstraintLayout`, `ViewBinding`, `Material 3`), `RecyclerView`, `Navigation Component` + `Safe Args`.
- **Kiến trúc & Bất đồng bộ:** MVVM (`ViewModel`, `StateFlow`, `Repository`), `Kotlin Coroutines` (`viewModelScope`, `Dispatchers.IO`).
- **Lưu trữ cục bộ:** Room Database (`CartItemEntity`, `FavoriteEntity`, `ChatHistoryEntity`) với KSP.
- **Mạng & Ảnh:** Retrofit 2, Gson, OkHttp `HttpLoggingInterceptor`, Glide.
- **Dữ liệu & AI:**
  - Sản phẩm: [DummyJSON Products API](https://dummyjson.com/)
  - Trợ lý AI: Google Gemini API (`gemini-2.5-flash`) gọi qua Retrofit.

## 3. Tính năng chính
1. **Trang chủ & Tìm kiếm:** Lưới sản phẩm 2 cột, phân trang cuộn vô hạn (`limit`/`skip`), tìm kiếm (debounce 400ms), lọc danh mục, xử lý loading/empty/lỗi mạng.
2. **Chi tiết sản phẩm & Nhận xét AI:** Slider ảnh (`ViewPager2`), đánh giá khách hàng, nút **Thêm vào giỏ**, **Yêu thích**, và nút **Hỏi ShopAI về món này** (phân tích ưu/nhược điểm và gợi ý có nên mua không).
3. **Trợ lý mua sắm ShopAI:** Hỏi đáp theo ngữ cảnh tìm kiếm sản phẩm trong cửa hàng, gợi ý theo nhu cầu, lưu lịch sử hội thoại trong Room để xem lại khi mất mạng.
4. **Giỏ hàng & Yêu thích:** Tách 2 tab, tăng/giảm/xóa số lượng, tự động tính tổng tiền sau giảm giá, chuyển sản phẩm từ Yêu thích sang Giỏ hàng.

## 4. Hướng dẫn cài đặt và chạy ứng dụng
1. Cài **Android Studio** (bản ổn định hỗ trợ JDK 17, Android Gradle Plugin 8.7+, minSdk 24).
2. Clone repository về máy và mở thư mục `ShopAI` trong Android Studio.
3. Lấy Gemini API Key miễn phí tại [Google AI Studio](https://aistudio.google.com/).
4. Tạo hoặc mở file `local.properties` ở thư mục gốc của project (tham khảo `local.properties.example`) và thêm dòng:
   ```properties
   GEMINI_API_KEY=your_actual_api_key_here
   ```
5. Nhấn **Sync Project with Gradle Files** và chạy ứng dụng trên máy ảo (API 24+) hoặc thiết bị Android thật.

> **Lưu ý bảo mật:** File `local.properties` đã được đưa vào `.gitignore` để không đẩy API Key lên GitHub công khai. Tuy nhiên với ứng dụng client-side, giá trị nạp qua `BuildConfig` vẫn có thể bị trích xuất từ APK khi reverse engineer; đây là giải pháp phù hợp trong phạm vi đồ án môn học (với môi trường production cần đặt key ở backend proxy).

## 5. Gỡ lỗi (Debug với Logcat)
- Lọc Logcat theo tag **`ShopAI_DEBUG`** để theo dõi toàn bộ luồng gọi API (`ProductRepository`, `AiRepository`, `safeApiCall`) và thao tác Room (`CartRepository`).
- Lọc theo tag **`OkHttp`** để xem chi tiết HTTP request/response (header `x-goog-api-key` đã được cấu hình `redactHeader` để không lộ key trên log).
