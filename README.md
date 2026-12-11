# VP Android Optimizer

Ứng dụng Android mã nguồn mở (**MIT License**) hỗ trợ tiếng Việt giúp tối ưu hóa thiết bị, gỡ bỏ ứng dụng thừa (debloat), khôi phục ứng dụng đã gỡ, giám sát nhiệt độ phần cứng thời gian thực và tinh chỉnh hiệu năng CPU/GPU/Đồ họa.

## Tính năng chính
- **Debloat & Debloat Tự Động**: Quét ứng dụng hệ thống, ứng dụng ít dùng (qua `UsageStatsManager`), phân loại an toàn (An toàn / Cẩn thận / Cốt lõi), hỗ trợ gỡ tự động hàng loạt và xuất script ADB.
- **Danh sách đã Debloat & Khôi phục**: Lưu lịch sử cục bộ bằng Room Database, kiểm tra trạng thái thực tế của gói ứng dụng và hỗ trợ khôi phục từng ứng dụng hoặc khôi phục tất cả.
- **ADB, Shell & Gỡ lỗi Wi-Fi**: Tích hợp trình khách ADB TCP không dây (pure-Kotlin), cửa sổ lệnh Shell tương tác (Root / ADB Wi-Fi / Local sh) và cấp quyền nâng cao 1 chạm.
- **Tối ưu & Dọn RAM / Bộ nhớ**: Đọc thông số RAM & bộ nhớ thực tế, dọn tiến trình nền và bộ đệm ứng dụng.
- **Tăng tốc CPU/GPU & Ép xung**: Đọc xung nhịp từng nhân CPU, hỗ trợ các hồ sơ hiệu năng (Tiết kiệm pin, Cân bằng, Tăng tốc, Ép xung) và chế độ `SustainedPerformanceMode`.
- **Tự động chọn đồ họa Render (OpenGL ES / Vulkan)**: Phân tích phần cứng GPU & phiên bản Vulkan thực tế để đề xuất và chuyển đổi SkiaVK / SkiaGL.
- **Theo dõi nhiệt độ phần cứng thời gian thực**: Biểu đồ nhiệt độ trực tiếp từ `BatteryManager`, `/sys/class/thermal` và `PowerManager`, có cơ chế tự hạ xung bảo vệ khi quá nhiệt.

## Tải file APK tự động từ GitHub Actions
1. Vào tab **Actions** trên kho lưu trữ GitHub này.
2. Chọn lần chạy **Build VP Android Optimizer APK** mới nhất (dấu tích xanh).
3. Tải về tệp **`VP-Android-Optimizer-APK`** ở mục **Artifacts**, giải nén để lấy file `VP-Android-Optimizer-debug.apk` và cài đặt trên Android.

## Giấy phép
Phát hành theo giấy phép mã nguồn mở [MIT License](LICENSE).
