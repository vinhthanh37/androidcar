package com.autocar.os.data.local

import android.content.Context
import com.autocar.os.domain.model.TrafficViolation
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Local storage for vehicle license plate settings, cached violation history,
 * and 2nd-layer `notified_hashes` guard to guarantee at-most-once alerts even offline.
 */
class ViolationPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("autocar_violations", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun getLicensePlate(): String = prefs.getString(KEY_LICENSE_PLATE, "") ?: ""

    fun setLicensePlate(rawPlate: String) {
        prefs.edit().putString(KEY_LICENSE_PLATE, normalizePlate(rawPlate)).apply()
    }

    fun getVehicleType(): Int = prefs.getInt(KEY_VEHICLE_TYPE, 1)

    fun setVehicleType(type: Int) {
        prefs.edit().putInt(KEY_VEHICLE_TYPE, type).apply()
    }

    fun isAutoCheckEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_CHECK, true)

    fun setAutoCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK, enabled).apply()
    }

    fun getNotifiedHashes(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED_HASHES, emptySet())?.toSet() ?: emptySet()

    fun addNotifiedHashes(hashes: Collection<String>) {
        if (hashes.isEmpty()) return
        val updated = getNotifiedHashes().toMutableSet().apply { addAll(hashes) }
        prefs.edit().putStringSet(KEY_NOTIFIED_HASHES, updated).apply()

        // Also update cached history isNotified flag
        val updatedHistory = getCachedViolations().map { v ->
            if (v.violationHash in updated) v.copy(isNotified = true) else v
        }
        saveCachedViolations(updatedHistory)
    }

    fun getCachedViolations(): List<TrafficViolation> {
        val raw = prefs.getString(KEY_CACHED_VIOLATIONS, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(TrafficViolation.serializer()), raw)
        }.getOrElse { emptyList() }
    }

    fun saveCachedViolations(list: List<TrafficViolation>) {
        val hashes = getNotifiedHashes()
        val merged = list.map { v ->
            if (v.violationHash in hashes) v.copy(isNotified = true) else v
        }
        val encoded = json.encodeToString(ListSerializer(TrafficViolation.serializer()), merged)
        prefs.edit().putString(KEY_CACHED_VIOLATIONS, encoded).apply()
    }

    companion object {
        private const val KEY_LICENSE_PLATE = "license_plate"
        private const val KEY_VEHICLE_TYPE = "vehicle_type"
        private const val KEY_AUTO_CHECK = "auto_check_violation"
        private const val KEY_NOTIFIED_HASHES = "notified_hashes"
        private const val KEY_CACHED_VIOLATIONS = "cached_violations"

        fun normalizePlate(plate: String): String =
            plate.replace(Regex("[-.\\s]"), "").uppercase().trim()
    }
}
