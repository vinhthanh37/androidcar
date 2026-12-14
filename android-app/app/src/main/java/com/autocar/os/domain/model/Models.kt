package com.autocar.os.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SpeedCamera(
    val id: Long = 0,
    val lat: Double,
    val lon: Double,
    val speedLimit: Int,
    val bearing: Float = -1f, // -1 means omnidirectional
    val type: String = "speed_camera",
    val note: String = ""
)

data class TrafficAlert(
    val camera: SpeedCamera,
    val distanceMeters: Double,
    val isOverspeed: Boolean
)

enum class LicenseStatus {
    TRIAL,
    ACTIVE,
    LIFETIME_GIFT,
    EXPIRED
}

data class LicenseInfo(
    val status: LicenseStatus,
    val expiresAtEpochMs: Long,
    val daysRemaining: Int,
    val hardwareId: String,
    val isDemoMode: Boolean = false
)

@Serializable
data class VietQrResponse(
    val qrUrl: String,
    val orderCode: String,
    val amountVnd: Long,
    val months: Int,
    val bonusMonths: Int = 0
)

@Serializable
data class LicenseTokenResponse(
    val token: String,
    val status: String,
    val expiresAtEpochMs: Long
)

@Serializable
data class RemoteVersionInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String = "",
    val mandatory: Boolean = false
)

@Serializable
data class YouTubeAdBlockRules(
    val version: Int = 1,
    val blockedUrlPatterns: List<String> = DEFAULT_BLOCKED_PATTERNS,
    val adSelectors: List<String> = DEFAULT_AD_SELECTORS,
    val skipButtonSelectors: List<String> = DEFAULT_SKIP_SELECTORS
) {
    companion object {
        val DEFAULT_BLOCKED_PATTERNS = listOf(
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "adservice.google.",
            "youtube.com/api/stats/ads",
            "youtube.com/pagead/",
            "youtube.com/ptracking",
            "youtube.com/get_midroll_info",
            "googlevideo.com/initplayback?source=youtube&oad",
            "2mdn.net"
        )
        val DEFAULT_AD_SELECTORS = listOf(
            ".ad-showing",
            ".ad-interrupting",
            "ytd-ad-slot-renderer",
            "ytm-promoted-sparkles-web-renderer",
            ".ytp-ad-overlay-container"
        )
        val DEFAULT_SKIP_SELECTORS = listOf(
            ".ytp-ad-skip-button",
            ".ytp-ad-skip-button-modern",
            ".ytp-skip-ad-button",
            "button.ytp-ad-skip-button-modern"
        )
    }
}

data class MaintenanceState(
    val isEnabled: Boolean = false,
    val nextDueEpochMs: Long = 0L,
    val cycleMonths: Int = 6,
    val note: String = "",
    val daysRemaining: Int = 0,
    val isDueSoon: Boolean = false
)

data class TpmsTireData(
    val position: String, // FL, FR, RL, RR
    val pressurePsi: Float,
    val tempCelsius: Int,
    val isWarning: Boolean = false
)

data class WeatherInfo(
    val tempCelsius: Int = 29,
    val condition: String = "Nắng nhẹ",
    val city: String = "TP. HCM"
)

data class NavigationStep(
    val instruction: String = "Đi thẳng theo đường hiện tại",
    val distanceText: String = "450 m",
    val roadName: String = "Đại lộ Võ Văn Kiệt"
)

data class AppEntry(
    val label: String,
    val packageName: String
)

enum class EntertainmentTab {
    YOUTUBE,
    BLUETOOTH_MUSIC
}

enum class DockDestination {
    HOME,
    APPS,
    SETTINGS
}

enum class VehicleType(val code: Int, val label: String) {
    CAR(1, "Ô tô"),
    MOTORCYCLE(2, "Xe máy"),
    ELECTRIC_BIKE(3, "Xe máy điện");

    companion object {
        fun fromCode(code: Int): VehicleType = entries.firstOrNull { it.code == code } ?: CAR
    }
}

@Serializable
data class TrafficViolation(
    val id: String = "",
    @SerialName("hardware_id") val hardwareId: String = "",
    @SerialName("license_plate") val licensePlate: String = "",
    @SerialName("violation_hash") val violationHash: String = "",
    @SerialName("violation_time") val violationTime: String = "",
    val location: String = "",
    val behavior: String = "",
    val status: String = "CHƯA XỬ PHẠT",
    @SerialName("detection_unit") val detectionUnit: String = "",
    @SerialName("is_notified") val isNotified: Boolean = false,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CheckViolationsResponse(
    val ok: Boolean = true,
    @SerialName("checked_devices") val checkedDevices: Int = 0,
    @SerialName("new_violations_inserted") val newViolationsInserted: Int = 0,
    val violations: List<TrafficViolation> = emptyList()
)

enum class VoiceUiState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

@Serializable
data class AiChatMessage(
    val role: String,
    val text: String
)

@Serializable
data class AiCopilotAction(
    val type: String = "",
    val targetName: String? = null,
    val lat: Double? = null,
    val lon: Double? = null
)

@Serializable
data class AiCopilotResponse(
    val reply: String = "",
    val action: AiCopilotAction? = null,
    val error: String? = null
)

enum class DashboardThemeStyle(val label: String) {
    CARBON_3D("Carbon 3D"),
    COCKPIT_HORIZON("Cockpit 3D"),
    TITANIUM_3D("Titanium 3D"),
    AURORA_GLASS("Aurora Glass");

    companion object {
        fun fromName(name: String?): DashboardThemeStyle =
            entries.firstOrNull { it.name == name } ?: CARBON_3D
    }
}

enum class AccentColorPreset(val label: String, val argb: Long) {
    CYAN("Xanh Cyan", 0xFF00E5FF),
    GREEN("Xanh Lá", 0xFF34C759),
    ORANGE("Cam Thể Thao", 0xFFFF9500),
    RED("Đỏ Racing", 0xFFFF3B30),
    PURPLE("Tím Neon", 0xFFA855F7);

    companion object {
        fun fromName(name: String?): AccentColorPreset =
            entries.firstOrNull { it.name == name } ?: CYAN
    }
}

enum class DockSide(val label: String) {
    LEFT("Bên trái"),
    RIGHT("Bên phải");

    companion object {
        fun fromName(name: String?): DockSide =
            entries.firstOrNull { it.name == name } ?: LEFT
    }
}
