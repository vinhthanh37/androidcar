package com.autocar.os.core.config

/**
 * Centralized configuration for AutoCar OS.
 * Replace PLACEHOLDER_* values with your production credentials before building release APK.
 */
object AppConfig {
    // Supabase Project URL & Anon Key
    const val SUPABASE_URL: String = "https://ramhejnxxyadxixdunay.supabase.co"
    const val SUPABASE_ANON_KEY: String = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InJhbWhlam54eHlhZHhpeGR1bmF5Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTcxNjY0MTEsImV4cCI6MjExMjc0MjQxMX0.hED_k6XXNiVLRrnHWqwtRjMQH_AsOfIbi0btmCMpRa8"

    // RS256 Public Key (Base64 PEM body without BEGIN/END headers) used to verify offline License JWT
    const val RS256_PUBLIC_KEY: String = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAxzQPtjs+Vrne5kmkJF/Ts4kCOmom3u3YcgTjJqwTVrt9rAruHRxqzAxlo7tq3YyplL1d5KqYalWgzY4YxowM0aJUWmOUwe+LgVJKJL/p6/NUS4Dsb6uQOsK4wR6OvAXzaVbhpbj12MxVkKUPacnkYH9rtOe4Q5GzUKPAMVht4HVczCwy7nL3gG3GC2d1Ivf9er/RL6FQRCqTzhvTwCgYvGoFozQDWm/6lHp4gJmmm6qK52Iaa5Bog0XfuuplSdCYGrLhUiYNC/56DWwvQbujBPu14sxNVzgw5NLJeBqCdA75u9ItMd35DqzzMuyCzz3JrMZQeVIosbGDMyIURZou1wIDAQAB"

    // MapLibre / Mapbox Vector Style URL (Dark automotive style)
    const val MAP_STYLE_URL: String = "https://tiles.openfreemap.org/styles/dark"

    // Remote static JSON configs (GitHub Raw / Cloudflare Pages / CDN)
    const val REMOTE_VERSION_URL: String = "https://raw.githubusercontent.com/vinhthanh37/androidcar/refs/heads/main/version.json"
    const val REMOTE_ADBLOCK_RULES_URL: String = "https://raw.githubusercontent.com/vinhthanh37/androidcar/refs/heads/main/youtube_adblock_rules.json"

    // Optional OpenWeatherMap API key for live weather widget
    const val WEATHER_API_KEY: String = "PLACEHOLDER_WEATHER_API_KEY"

    // Automatically runs in Demo/Mock mode when placeholders are still present
    val isDemoMode: Boolean
        get() = SUPABASE_URL.startsWith("PLACEHOLDER_") ||
            SUPABASE_ANON_KEY.startsWith("PLACEHOLDER_") ||
            RS256_PUBLIC_KEY.startsWith("PLACEHOLDER_")

    // Fallback MapLibre demo style if MAP_STYLE_URL is a placeholder
    val effectiveMapStyleUrl: String
        get() = if (MAP_STYLE_URL.startsWith("PLACEHOLDER_")) {
            "https://demotiles.maplibre.org/style.json"
        } else {
            MAP_STYLE_URL
        }
}
