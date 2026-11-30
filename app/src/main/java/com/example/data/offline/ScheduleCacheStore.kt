package com.example.data.offline

import android.content.Context
import com.example.data.model.Plant
import org.json.JSONArray
import org.json.JSONObject

data class CachedPlantSchedule(
    val id: String,
    val name: String,
    val zone: String,
    val barcode: String,
    val nextDueAtEpochMs: Long
)

class ScheduleCacheStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePlantSchedules(plants: List<Plant>) {
        val array = JSONArray()
        plants.forEach { plant ->
            if (plant.id.isNotBlank() && plant.nextDueAtEpochMs > 0L) {
                array.put(
                    JSONObject().apply {
                        put("id", plant.id)
                        put("name", plant.name)
                        put("zone", plant.zone)
                        put("barcode", plant.barcode)
                        put("nextDueAtEpochMs", plant.nextDueAtEpochMs)
                    }
                )
            }
        }
        prefs.edit().putString(KEY_SCHEDULES, array.toString()).apply()
    }

    fun getOverduePlants(nowMs: Long = System.currentTimeMillis()): List<CachedPlantSchedule> {
        val raw = prefs.getString(KEY_SCHEDULES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<CachedPlantSchedule>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val dueMs = obj.optLong("nextDueAtEpochMs", 0L)
                if (dueMs in 1L until nowMs) {
                    result.add(
                        CachedPlantSchedule(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            zone = obj.optString("zone"),
                            barcode = obj.optString("barcode"),
                            nextDueAtEpochMs = dueMs
                        )
                    )
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getAllSchedules(): List<CachedPlantSchedule> {
        val raw = prefs.getString(KEY_SCHEDULES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        CachedPlantSchedule(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            zone = obj.optString("zone"),
                            barcode = obj.optString("barcode"),
                            nextDueAtEpochMs = obj.optLong("nextDueAtEpochMs", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clear() {
        prefs.edit().remove(KEY_SCHEDULES).apply()
    }

    private companion object {
        const val PREFS_NAME = "floracek_schedule_cache"
        const val KEY_SCHEDULES = "plant_schedules_json"
    }
}
