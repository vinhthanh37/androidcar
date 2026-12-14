package com.autocar.os.data.local

import android.content.Context
import com.autocar.os.core.security.NativeBridge
import com.autocar.os.domain.model.SpeedCamera
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.io.FileOutputStream

/**
 * Queries offline speed cameras from SQLCipher-encrypted SQLite database (assets/cameras_encrypted.db).
 * Encryption key is retrieved from Native C++ JNI (libautocar_native.so).
 */
class CameraDatabaseHelper(private val context: Context) {

    private var db: SQLiteDatabase? = null

    @Synchronized
    fun openIfNeeded(): SQLiteDatabase? {
        if (db?.isOpen == true) return db
        return try {
            System.loadLibrary("sqlcipher")
            val dbFile = File(context.filesDir, DB_NAME)
            if (!dbFile.exists() || dbFile.length() == 0L) {
                copyAssetDatabase(dbFile)
            }
            if (!dbFile.exists()) return null
            val key = NativeBridge.getSqlCipherKey()
            db = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                key,
                null,
                SQLiteDatabase.OPEN_READONLY,
                null
            )
            db
        } catch (_: Throwable) {
            null
        }
    }

    private fun copyAssetDatabase(dest: File) {
        try {
            context.assets.open(DB_NAME).use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
        } catch (_: Exception) {
            // Asset may not exist in an unpopulated dev tree
        }
    }

    /**
     * Bounding-Box query for cameras within ~deltaDeg (e.g. 0.01 deg ~ 1.1km) of current GPS.
     */
    fun queryBoundingBox(
        lat: Double,
        lon: Double,
        deltaDeg: Double = 0.012
    ): List<SpeedCamera> {
        val database = openIfNeeded() ?: return emptyList()
        val minLat = lat - deltaDeg
        val maxLat = lat + deltaDeg
        val minLon = lon - deltaDeg
        val maxLon = lon + deltaDeg

        val result = mutableListOf<SpeedCamera>()
        val sql = """
            SELECT id, lat, lon, speed_limit, bearing, type, note
            FROM cameras
            WHERE lat BETWEEN ? AND ?
              AND lon BETWEEN ? AND ?
        """.trimIndent()

        database.rawQuery(
            sql,
            arrayOf(minLat.toString(), maxLat.toString(), minLon.toString(), maxLon.toString())
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow("id")
            val latIdx = cursor.getColumnIndexOrThrow("lat")
            val lonIdx = cursor.getColumnIndexOrThrow("lon")
            val speedIdx = cursor.getColumnIndexOrThrow("speed_limit")
            val bearingIdx = cursor.getColumnIndexOrThrow("bearing")
            val typeIdx = cursor.getColumnIndexOrThrow("type")
            val noteIdx = cursor.getColumnIndexOrThrow("note")

            while (cursor.moveToNext()) {
                result.add(
                    SpeedCamera(
                        id = cursor.getLong(idIdx),
                        lat = cursor.getDouble(latIdx),
                        lon = cursor.getDouble(lonIdx),
                        speedLimit = cursor.getInt(speedIdx),
                        bearing = cursor.getFloat(bearingIdx),
                        type = cursor.getString(typeIdx) ?: "speed_camera",
                        note = cursor.getString(noteIdx) ?: ""
                    )
                )
            }
        }
        return result
    }

    fun close() {
        db?.close()
        db = null
    }

    companion object {
        const val DB_NAME = "cameras_encrypted.db"
    }
}
