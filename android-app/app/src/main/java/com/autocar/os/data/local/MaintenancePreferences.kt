package com.autocar.os.data.local

import android.content.Context
import com.autocar.os.domain.model.AccentColorPreset
import com.autocar.os.domain.model.DashboardThemeStyle
import com.autocar.os.domain.model.DockSide
import com.autocar.os.domain.model.MaintenanceState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class MaintenancePreferences(context: Context) {

    private val prefs = context.getSharedPreferences("autocar_settings", Context.MODE_PRIVATE)

    fun isAutoLaunchOnBoot(): Boolean = prefs.getBoolean(KEY_AUTO_LAUNCH_BOOT, false)

    fun setAutoLaunchOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_LAUNCH_BOOT, enabled).apply()
    }

    fun isFloatingOverlayEnabled(): Boolean = prefs.getBoolean(KEY_FLOATING_OVERLAY, true)

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_OVERLAY, enabled).apply()
    }

    fun isNightMode(): Boolean = prefs.getBoolean(KEY_NIGHT_MODE, true)

    fun setNightMode(night: Boolean) {
        prefs.edit().putBoolean(KEY_NIGHT_MODE, night).apply()
    }

    fun getDashboardTheme(): DashboardThemeStyle =
        DashboardThemeStyle.fromName(prefs.getString(KEY_DASHBOARD_THEME, null))

    fun setDashboardTheme(style: DashboardThemeStyle) {
        prefs.edit().putString(KEY_DASHBOARD_THEME, style.name).apply()
    }

    fun getAccentPreset(): AccentColorPreset =
        AccentColorPreset.fromName(prefs.getString(KEY_ACCENT_PRESET, null))

    fun setAccentPreset(preset: AccentColorPreset) {
        prefs.edit().putString(KEY_ACCENT_PRESET, preset.name).apply()
    }

    fun getDockSide(): DockSide =
        DockSide.fromName(prefs.getString(KEY_DOCK_SIDE, null))

    fun setDockSide(side: DockSide) {
        prefs.edit().putString(KEY_DOCK_SIDE, side.name).apply()
    }

    fun hasShownLauncherPrompt(): Boolean = prefs.getBoolean(KEY_LAUNCHER_PROMPT_SHOWN, false)

    fun setLauncherPromptShown() {
        prefs.edit().putBoolean(KEY_LAUNCHER_PROMPT_SHOWN, true).apply()
    }

    /**
     * Maintenance reminder is disabled by default (is_enabled = false).
     */
    fun getMaintenanceState(): MaintenanceState {
        val enabled = prefs.getBoolean(KEY_MAINT_ENABLED, false)
        val dueMs = prefs.getLong(KEY_MAINT_DUE_MS, 0L)
        val cycle = prefs.getInt(KEY_MAINT_CYCLE_MONTHS, 6)
        val note = prefs.getString(KEY_MAINT_NOTE, "") ?: ""

        if (!enabled || dueMs == 0L) {
            return MaintenanceState(
                isEnabled = enabled,
                nextDueEpochMs = dueMs,
                cycleMonths = cycle,
                note = note,
                daysRemaining = 0,
                isDueSoon = false
            )
        }

        val today = LocalDate.now()
        val dueDate = Instant.ofEpochMilli(dueMs).atZone(ZoneId.systemDefault()).toLocalDate()
        val daysRemaining = ChronoUnit.DAYS.between(today, dueDate).toInt()
        return MaintenanceState(
            isEnabled = true,
            nextDueEpochMs = dueMs,
            cycleMonths = cycle,
            note = note,
            daysRemaining = daysRemaining,
            isDueSoon = daysRemaining <= 5
        )
    }

    fun setMaintenanceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MAINT_ENABLED, enabled).apply()
    }

    fun scheduleMaintenanceByMonths(months: Int, note: String) {
        val nextDate = LocalDate.now().plusMonths(months.toLong())
        val epochMs = nextDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        prefs.edit()
            .putBoolean(KEY_MAINT_ENABLED, true)
            .putLong(KEY_MAINT_DUE_MS, epochMs)
            .putInt(KEY_MAINT_CYCLE_MONTHS, months)
            .putString(KEY_MAINT_NOTE, note)
            .apply()
    }

    fun scheduleMaintenanceCustomDate(epochMs: Long, note: String) {
        val currentCycle = prefs.getInt(KEY_MAINT_CYCLE_MONTHS, 6)
        prefs.edit()
            .putBoolean(KEY_MAINT_ENABLED, true)
            .putLong(KEY_MAINT_DUE_MS, epochMs)
            .putInt(KEY_MAINT_CYCLE_MONTHS, currentCycle)
            .putString(KEY_MAINT_NOTE, note)
            .apply()
    }

    /**
     * Marks maintenance as done and automatically rolls forward by the configured cycle.
     */
    fun markMaintenanceCompleted() {
        val cycle = prefs.getInt(KEY_MAINT_CYCLE_MONTHS, 6)
        val note = prefs.getString(KEY_MAINT_NOTE, "") ?: ""
        scheduleMaintenanceByMonths(cycle, note)
    }

    /**
     * Returns true if voice reminder should be spoken today (once per day when <= 5 days).
     */
    fun shouldSpeakMaintenanceToday(): Boolean {
        val state = getMaintenanceState()
        if (!state.isEnabled || !state.isDueSoon) return false
        val todayStr = LocalDate.now().toString()
        val lastSpoken = prefs.getString(KEY_MAINT_LAST_SPOKEN, null)
        return lastSpoken != todayStr
    }

    fun markMaintenanceSpokenToday() {
        prefs.edit().putString(KEY_MAINT_LAST_SPOKEN, LocalDate.now().toString()).apply()
    }

    companion object {
        private const val KEY_AUTO_LAUNCH_BOOT = "auto_launch_on_boot"
        private const val KEY_FLOATING_OVERLAY = "floating_overlay_enabled"
        private const val KEY_NIGHT_MODE = "night_mode"
        private const val KEY_MAINT_ENABLED = "maint_is_enabled"
        private const val KEY_MAINT_DUE_MS = "maint_due_epoch_ms"
        private const val KEY_MAINT_CYCLE_MONTHS = "maint_cycle_months"
        private const val KEY_MAINT_NOTE = "maint_note"
        private const val KEY_MAINT_LAST_SPOKEN = "maint_last_spoken_ymd"
        private const val KEY_DASHBOARD_THEME = "dashboard_theme_style"
        private const val KEY_ACCENT_PRESET = "accent_color_preset"
        private const val KEY_DOCK_SIDE = "dock_side"
        private const val KEY_LAUNCHER_PROMPT_SHOWN = "launcher_prompt_shown"
    }
}
