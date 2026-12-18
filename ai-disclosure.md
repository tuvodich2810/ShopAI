# Khai báo minh bạch về việc sử dụng công cụ AI (AI Disclosure)

Tài liệu này mô tả minh bạch các công cụ trí tuệ nhân tạo (AI) đã được sử dụng trong quá trình phát triển ứng dụng **ShopAI**, phục vụ đúng yêu cầu của học phần **Phát triển ứng dụng di động (Mobile App) tích hợp AI**.

## 1. Công cụ AI sử dụng để hỗ trợ lập trình
- **Trợ lý lập trình AI (Antigravity / Gemini):** Hỗ trợ khởi tạo cấu trúc project MVVM, viết mã nguồn khung cho tầng mạng (Retrofit, DTO), cơ sở dữ liệu cục bộ (Room Entity/DAO), giao diện XML (`ConstraintLayout`, `ViewBinding`), xử lý luồng bất đồng bộ (`Coroutines`, `StateFlow`) và rà soát Null Safety.

## 2. Công cụ AI tích hợp bên trong ứng dụng
- **Google Gemini API (`gemini-2.5-flash`):** Được tích hợp trực tiếp qua Retrofit để phục vụ 2 tính năng trong ứng dụng:
  1. Phân tích ưu/nhược điểm và tư vấn nhanh tại màn hình **Chi tiết sản phẩm**.
  2. Trò chuyện tư vấn mua sắm theo ngữ cảnh danh sách sản phẩm tại màn hình **Trợ lý AI**.

## 3. Trách nhiệm kiểm chứng của nhóm sinh viên
- Toàn bộ mã nguồn do AI gợi ý đều được nhóm đọc hiểu, chỉnh sửa theo quy chuẩn đặt tên, rà soát Null Safety (không dùng `!!`), kiểm tra xử lý lỗi mạng (bao gồm lỗi 429, 401/403, mất kết nối) và kiểm thử thực tế trước khi đưa vào sản phẩm cuối cùng.
