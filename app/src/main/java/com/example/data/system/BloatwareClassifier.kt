package com.example.data.system

enum class SafetyLevel(
    val id: String,
    val labelVi: String,
    val descriptionVi: String
) {
    SAFE(
        id = "SAFE",
        labelVi = "An toàn để gỡ",
        descriptionVi = "Ứng dụng thừa, quảng cáo hệ thống hoặc ứng dụng đối tác cài sẵn không ảnh hưởng lõi Android."
    ),
    CAUTION(
        id = "CAUTION",
        labelVi = "Cẩn thận",
        descriptionVi = "Tính năng mở rộng của hãng sản xuất. Chỉ nên gỡ nếu bạn chắc chắn không sử dụng."
    ),
    USER(
        id = "USER",
        labelVi = "Ứng dụng cài thêm",
        descriptionVi = "Ứng dụng do người dùng cài đặt, có thể gỡ trực tiếp hoặc cài lại bất cứ lúc nào."
    ),
    CORE(
        id = "CORE",
        labelVi = "Cốt lõi hệ thống",
        descriptionVi = "Thành phần quan trọng của Android — đã khóa bảo vệ để tránh lỗi treo máy."
    )
}

data class BloatClassification(
    val safetyLevel: SafetyLevel,
    val reasonVi: String
)

object BloatwareClassifier {

    private val knownSafePackages: Map<String, String> = mapOf(
        "com.facebook.system" to "Dịch vụ cài đặt nền Facebook (tốn RAM/pin)",
        "com.facebook.appmanager" to "Trình quản lý cập nhật ngầm Facebook",
        "com.facebook.services" to "Dịch vụ chạy nền Facebook cài sẵn",
        "com.miui.analytics" to "Thu thập dữ liệu phân tích MIUI",
        "com.miui.msa.global" to "Quảng cáo hệ thống MIUI (MSA)",
        "com.miui.daemon" to "Tiến trình thống kê chạy nền Xiaomi",
        "com.miui.yellowpage" to "Danh bạ trang vàng cài sẵn",
        "com.xiaomi.mipicks" to "Kho ứng dụng phụ GetApps Xiaomi",
        "com.xiaomi.joyose" to "Dịch vụ tối ưu/quảng cáo game Xiaomi",
        "com.samsung.android.app.tips" to "Ứng dụng mẹo hướng dẫn Samsung",
        "com.samsung.android.ardrawing" to "Vẽ AR cài sẵn ít sử dụng",
        "com.samsung.android.arzone" to "Khu vực AR Zone cài sẵn",
        "com.samsung.android.game.gos" to "Dịch vụ giới hạn hiệu năng game Samsung (GOS)",
        "com.heytap.market" to "Kho ứng dụng phụ OPPO/Realme",
        "com.heytap.browser" to "Trình duyệt mặc định cài sẵn",
        "com.vivo.appstore" to "Kho ứng dụng phụ Vivo",
        "com.vivo.browser" to "Trình duyệt mặc định Vivo",
        "com.netflix.partner.activation" to "Dịch vụ kích hoạt đối tác Netflix",
        "com.google.android.apps.magazines" to "Google Tin tức cài sẵn",
        "com.google.android.videos" to "Google TV / Phim cài sẵn",
        "com.google.android.apps.books" to "Google Play Sách cài sẵn",
        "com.google.android.apps.podcasts" to "Google Podcasts (đã ngừng hỗ trợ)",
        "com.google.android.apps.tachyon" to "Google Meet / Duo cài sẵn",
        "com.google.android.music" to "Google Play Music cũ",
        "com.microsoft.appmanager" to "Trình liên kết Windows cài sẵn",
        "com.linkedin.android" to "Ứng dụng đối tác cài sẵn"
    )

    private val knownCautionPackages: Map<String, String> = mapOf(
        "com.samsung.android.bixby.agent" to "Trợ lý ảo Bixby (có thể tắt nếu không dùng)",
        "com.samsung.android.scloud" to "Sao lưu Samsung Cloud",
        "com.sec.android.app.sbrowser" to "Trình duyệt Samsung Internet",
        "com.google.android.apps.wellbeing" to "Sức khỏe kỹ thuật số (theo dõi thời gian dùng máy)",
        "com.google.android.projection.gearhead" to "Android Auto (chỉ cần nếu kết nối ô tô)",
        "com.google.android.marvin.talkback" to "Trợ năng đọc màn hình TalkBack",
        "com.google.android.apps.youtube.music" to "YouTube Music cài sẵn",
        "com.coloros.gamespace" to "Không gian trò chơi ColorOS"
    )

    private val corePrefixes = listOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server",
        "com.android.providers",
        "com.android.shell",
        "com.android.inputmethod",
        "com.android.vending",
        "com.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.webview",
        "com.google.android.packageinstaller",
        "com.google.android.permissioncontroller",
        "com.google.android.inputmethod"
    )

    fun classify(
        packageName: String,
        isSystemApp: Boolean,
        selfPackageName: String
    ): BloatClassification {
        if (packageName == selfPackageName) {
            return BloatClassification(
                SafetyLevel.CORE,
                "Ứng dụng Tối Ưu Máy đang hoạt động"
            )
        }

        if (!isSystemApp) {
            return BloatClassification(
                SafetyLevel.USER,
                "Ứng dụng người dùng cài đặt"
            )
        }

        knownSafePackages[packageName]?.let { reason ->
            return BloatClassification(SafetyLevel.SAFE, reason)
        }

        knownCautionPackages[packageName]?.let { reason ->
            return BloatClassification(SafetyLevel.CAUTION, reason)
        }

        val lower = packageName.lowercase()
        if (corePrefixes.any { lower == it || lower.startsWith("$it.") }) {
            return BloatClassification(
                SafetyLevel.CORE,
                "Thành phần lõi hệ điều hành Android — không nên gỡ bỏ"
            )
        }

        return when {
            lower.contains("analytics") ||
                lower.contains("telemetry") ||
                lower.contains("adservice") ||
                lower.contains("partner") ||
                lower.contains("demo") ||
                lower.contains("stub") ||
                lower.contains("bloat") ||
                lower.contains("tips") ||
                lower.contains("arzone") ||
                lower.contains("facebook") -> BloatClassification(
                SafetyLevel.SAFE,
                "Gói dịch vụ quảng cáo / đối tác / đo đạc nền có thể dọn an toàn"
            )

            lower.startsWith("com.android.") || lower.startsWith("com.qualcomm.") ||
                lower.startsWith("com.mediatek.") -> BloatClassification(
                SafetyLevel.CORE,
                "Dịch vụ phần cứng hoặc hệ thống nội bộ — nên giữ nguyên"
            )

            else -> BloatClassification(
                SafetyLevel.CAUTION,
                "Ứng dụng hệ thống của nhà sản xuất — kiểm tra kỹ trước khi tắt hoặc gỡ"
            )
        }
    }
}
