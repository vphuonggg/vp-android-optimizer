package com.example.data.system

enum class SafetyLevel(
    val id: String,
    val labelVi: String,
    val descriptionVi: String
) {
    SAFE(
        id = "SAFE",
        labelVi = "Rác cài sẵn (Nên gỡ)",
        descriptionVi = "Quảng cáo hệ thống, thu thập dữ liệu ngầm hoặc ứng dụng đối tác cài sẵn không cần thiết cho ROM nhẹ."
    ),
    CAUTION(
        id = "CAUTION",
        labelVi = "Dịch vụ hãng tùy chọn",
        descriptionVi = "Tính năng phụ của nhà sản xuất (trợ lý ảo, kho ứng dụng phụ, Android Auto...). Chỉ gỡ nếu bạn không dùng."
    ),
    USER(
        id = "USER",
        labelVi = "Ứng dụng người dùng",
        descriptionVi = "Ứng dụng do bạn tự cài đặt, có thể dọn nếu lâu không mở hoặc cài lại bất cứ lúc nào."
    ),
    CORE(
        id = "CORE",
        labelVi = "Hệ thống & ROM thiết yếu",
        descriptionVi = "Thành phần lõi Android hoặc ứng dụng cơ bản (Nghe gọi, Tin nhắn, Camera, Bàn phím, Cài đặt...) — tự động ẩn và khóa bảo vệ."
    )
}

data class BloatClassification(
    val safetyLevel: SafetyLevel,
    val reasonVi: String
)

/**
 * Lite-ROM Debloat Classifier:
 * Follows a strict "clean custom ROM" philosophy — protects all core Android OS components
 * AND everyday essential system apps (Phone, SMS, Contacts, Camera, Gallery, Clock, Keyboard,
 * Launcher, Files, Connectivity, Play Services) while surfacing ONLY genuine bloatware,
 * telemetry/ad daemons, partner stubs, and unused user apps.
 */
object BloatwareClassifier {

    private val knownSafePackages: Map<String, String> = mapOf(
        // Facebook / Meta preinstalled stubs
        "com.facebook.system" to "Dịch vụ cài đặt ngầm Facebook (tốn RAM & pin nền)",
        "com.facebook.appmanager" to "Trình cập nhật ngầm Facebook cài sẵn",
        "com.facebook.services" to "Tiến trình chạy nền Facebook cài sẵn",
        // Xiaomi / MIUI / HyperOS bloat & ads
        "com.miui.analytics" to "Thu thập dữ liệu phân tích MIUI",
        "com.miui.msa.global" to "Dịch vụ quảng cáo hệ thống MIUI (MSA)",
        "com.miui.daemon" to "Tiến trình thống kê chạy nền Xiaomi",
        "com.miui.yellowpage" to "Danh bạ trang vàng cài sẵn ít dùng",
        "com.miui.miservice" to "Dịch vụ phản hồi & quảng bá Xiaomi",
        "com.miui.hybrid" to "Quick Apps / Ứng dụng nhanh chạy nền",
        "com.miui.bugreport" to "Công cụ gửi báo cáo lỗi cài sẵn",
        "com.miui.videoplayer" to "Trình xem video có quảng cáo Xiaomi",
        "com.xiaomi.mipicks" to "Kho ứng dụng phụ GetApps Xiaomi",
        "com.xiaomi.joyose" to "Dịch vụ quảng cáo/giới hạn game Xiaomi",
        "com.xiaomi.glgm" to "Trung tâm trò chơi cài sẵn Xiaomi",
        "com.xiaomi.payment" to "Dịch vụ thanh toán phụ Xiaomi",
        // Samsung bloatware
        "com.samsung.android.app.tips" to "Ứng dụng mẹo hướng dẫn Samsung",
        "com.samsung.android.ardrawing" to "Vẽ AR cài sẵn ít sử dụng",
        "com.samsung.android.arzone" to "Khu vực AR Zone cài sẵn",
        "com.samsung.android.aremoji" to "AR Emoji cài sẵn chiếm dung lượng",
        "com.samsung.android.game.gos" to "Dịch vụ giới hạn hiệu năng game Samsung (GOS)",
        "com.samsung.android.game.gametools" to "Công cụ trò chơi chạy nền Samsung",
        "com.samsung.android.kidsinstaller" to "Trình cài đặt Samsung Kids cài sẵn",
        "com.samsung.android.app.spage" to "Bảng tin Samsung Free chạy nền",
        "com.samsung.sree" to "Samsung Global Goals cài sẵn",
        "com.samsung.android.rubin.app" to "Dịch vụ tùy biến/phân tích hành vi Samsung",
        // OPPO / Realme / OnePlus bloat
        "com.heytap.market" to "Kho ứng dụng phụ App Market (OPPO/Realme)",
        "com.heytap.pictorial" to "Màn hình khóa tạp chí chạy nền",
        "com.heytap.music" to "Trình nghe nhạc cài sẵn có đề xuất",
        "com.finshell.fin" to "Ứng dụng tài chính FinShell cài sẵn",
        "com.oppo.quicksearchbox" to "Hộp tìm kiếm quảng cáo cài sẵn",
        // Vivo bloat
        "com.vivo.appstore" to "Kho ứng dụng phụ V-Appstore",
        "com.vivo.easyshare" to "Ứng dụng truyền tệp cài sẵn ít dùng",
        "com.vivo.website" to "Trang chủ thương hiệu Vivo cài sẵn",
        // Partner / Carrier / Unused Google preloads
        "com.netflix.partner.activation" to "Dịch vụ kích hoạt đối tác Netflix",
        "com.microsoft.appmanager" to "Liên kết Windows cài sẵn",
        "com.linkedin.android" to "Ứng dụng đối tác LinkedIn cài sẵn",
        "com.amazon.mShop.android.shopping" to "Ứng dụng mua sắm Amazon cài sẵn",
        "com.amazon.appmanager" to "Dịch vụ quản lý đối tác Amazon",
        "com.google.android.apps.magazines" to "Google Tin tức cài sẵn",
        "com.google.android.videos" to "Google TV / Phim cài sẵn",
        "com.google.android.apps.books" to "Google Play Sách cài sẵn",
        "com.google.android.apps.podcasts" to "Google Podcasts (đã ngừng hỗ trợ)",
        "com.google.android.apps.tachyon" to "Google Meet / Duo cài sẵn",
        "com.google.android.music" to "Google Play Music cũ",
        "com.google.android.feedback" to "Gửi phản hồi lỗi ngầm Google",
        "com.google.android.apps.turbo" to "Dịch vụ đo đạc trạng thái thiết bị (Device Health)"
    )

    private val knownCautionPackages: Map<String, String> = mapOf(
        "com.samsung.android.bixby.agent" to "Trợ lý ảo Bixby (tắt nếu bạn không dùng giọng nói Bixby)",
        "com.samsung.android.bixby.wakeup" to "Lệnh đánh thức Bixby chạy nền",
        "com.samsung.android.scloud" to "Đồng bộ đám mây Samsung Cloud",
        "com.sec.android.app.sbrowser" to "Trình duyệt Samsung Internet cài sẵn",
        "com.heytap.browser" to "Trình duyệt mặc định của OPPO/Realme",
        "com.vivo.browser" to "Trình duyệt mặc định của Vivo",
        "com.android.browser" to "Trình duyệt mặc định của hãng",
        "com.google.android.apps.wellbeing" to "Sức khỏe kỹ thuật số (theo dõi thời gian dùng máy)",
        "com.google.android.projection.gearhead" to "Android Auto (chỉ cần khi kết nối ô tô)",
        "com.google.android.marvin.talkback" to "Trợ năng đọc màn hình TalkBack",
        "com.google.android.apps.youtube.music" to "YouTube Music cài sẵn",
        "com.coloros.gamespace" to "Không gian trò chơi ColorOS",
        "com.google.android.googlequicksearchbox" to "Ứng dụng Google Search / Trợ lý (cân nhắc trước khi tắt)"
    )

    // Strict Lite-ROM essential keywords: ALWAYS protected as CORE and hidden by default
    private val essentialRomMarkers = listOf(
        "systemui",
        "settings",
        "launcher",
        "trebuchet",
        "miui.home",
        "inputmethod",
        "gboard",
        "honeyboard",
        "keyboard",
        "dialer",
        "telecom",
        "telephony",
        "incallui",
        "phone",
        "contacts",
        "messaging",
        "mms",
        "camera",
        "gallery",
        "photos",
        "deskclock",
        "clock",
        "calendar",
        "calculator",
        "documentsui",
        "filemanager",
        "files",
        "bluetooth",
        "wifi",
        "nfc",
        "biometric",
        "fingerprint",
        "keychain",
        "webview",
        "permissioncontroller",
        "packageinstaller",
        "providers",
        "vending",
        "google.android.gms",
        "google.android.gsf",
        "vpndialogs",
        "emergency",
        "cellbroadcast",
        "soundrecorder",
        "recorder",
        "chrome",
        "android.shell"
    )

    private val bloatKeywords = listOf(
        "analytics",
        "telemetry",
        "adservice",
        "msa.global",
        "partner",
        "demo",
        "stub",
        "bloat",
        "arzone",
        "ardrawing",
        "aremoji",
        "yellowpage",
        "tips"
    )

    fun classify(
        packageName: String,
        isSystemApp: Boolean,
        selfPackageName: String
    ): BloatClassification {
        if (packageName == selfPackageName) {
            return BloatClassification(
                SafetyLevel.CORE,
                "Ứng dụng VP Android Optimizer đang hoạt động"
            )
        }

        if (!isSystemApp) {
            return BloatClassification(
                SafetyLevel.USER,
                "Ứng dụng người dùng cài đặt"
            )
        }

        // 1. Exact curated Safe Bloatware match
        knownSafePackages[packageName]?.let { reason ->
            return BloatClassification(SafetyLevel.SAFE, reason)
        }

        // 2. Exact curated Optional OEM Caution match
        knownCautionPackages[packageName]?.let { reason ->
            return BloatClassification(SafetyLevel.CAUTION, reason)
        }

        val lower = packageName.lowercase()

        // 3. Protect Android core & essential daily-driver Lite-ROM apps
        if (lower == "android" || essentialRomMarkers.any { lower.contains(it) }) {
            return BloatClassification(
                SafetyLevel.CORE,
                "Thành phần thiết yếu của hệ điều hành / ROM nhẹ — tự động bảo vệ"
            )
        }

        // 4. Known bloat/ad/telemetry heuristic patterns on non-essential system packages
        if (bloatKeywords.any { lower.contains(it) } ||
            (lower.startsWith("com.facebook.") && isSystemApp)
        ) {
            return BloatClassification(
                SafetyLevel.SAFE,
                "Gói quảng cáo / đo đạc nền / đối tác cài sẵn không cần thiết cho ROM nhẹ"
            )
        }

        // 5. Lite-ROM safe default: keep unknown system/hardware packages protected as CORE
        // so the app NEVER blindly suggests debloating essential OS components.
        return BloatClassification(
            SafetyLevel.CORE,
            "Thành phần hệ thống mặc định — giữ nguyên để đảm bảo ROM nhẹ ổn định tuyệt đối"
        )
    }
}
