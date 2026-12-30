package pl.pompejan.rosary.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Versioned JSON serialization. Parsing is defensive: any malformed or out-of-range value
 * degrades to a safe default instead of crashing.
 */
object StateJson {

    const val SCHEMA = 1

    fun toJson(state: NovenaState): String {
        val root = JSONObject()
        root.put("schema", SCHEMA)
        root.put("status", state.status.name)
        state.startDate?.let { root.put("startDate", it.toString()) }

        val forced = JSONArray()
        state.forcedCompletedDays
            .filter { it in 1..54 }
            .sorted()
            .forEach { forced.put(it) }
        root.put("forcedCompletedDays", forced)

        val checks = JSONObject()
        state.checksByDay.toSortedMap().forEach { (day, ids) ->
            if (day in 1..54) {
                val valid = ids.filter { it in 1..23 }.distinct().sorted()
                if (valid.isNotEmpty()) {
                    val array = JSONArray()
                    valid.forEach { array.put(it) }
                    checks.put(day.toString(), array)
                }
            }
        }
        root.put("checksByDay", checks)

        root.put("fontMode", state.fontMode.name)
        root.put("fontScale", state.fontScale.toDouble())
        state.lastOpened?.let { root.put("lastOpened", it.toString()) }

        return root.toString()
    }

    fun fromJson(json: String?): NovenaState {
        if (json.isNullOrBlank()) return NovenaState()
        return try {
            val root = JSONObject(json)
            if (root.optInt("schema", 0) != SCHEMA) return NovenaState()

            val fontMode = enumValueOrDefault(root.optString("fontMode", ""), FontMode.AUTO)
            val rawScale = root.optDouble("fontScale", 1.0)
            val fontScale = if (rawScale.isNaN()) 1.0f else rawScale.toFloat().coerceIn(0.8f, 1.6f)

            val status = enumValueOrDefault(root.optString("status", ""), NovenaStatus.NOT_STARTED)
            if (status == NovenaStatus.NOT_STARTED) {
                return NovenaState(
                    status = NovenaStatus.NOT_STARTED,
                    fontMode = fontMode,
                    fontScale = fontScale
                )
            }

            val startDate = parseDate(root.optString("startDate", null))
            if (status == NovenaStatus.ACTIVE && startDate == null) {
                return NovenaState(
                    status = NovenaStatus.NOT_STARTED,
                    fontMode = fontMode,
                    fontScale = fontScale
                )
            }

            val forced = mutableSetOf<Int>()
            val forcedArray = root.optJSONArray("forcedCompletedDays")
            if (forcedArray != null) {
                for (i in 0 until forcedArray.length()) {
                    val day = forcedArray.optInt(i, -1)
                    if (day in 1..54) forced.add(day)
                }
            }

            val checks = mutableMapOf<Int, Set<Int>>()
            val checksObject = root.optJSONObject("checksByDay")
            if (checksObject != null) {
                val keys = checksObject.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val day = key.toIntOrNull() ?: continue
                    if (day !in 1..54) continue
                    val array = checksObject.optJSONArray(key) ?: continue
                    val ids = mutableSetOf<Int>()
                    for (i in 0 until array.length()) {
                        val id = array.optInt(i, -1)
                        if (id in 1..23) ids.add(id)
                    }
                    if (ids.isNotEmpty()) checks[day] = ids
                }
            }

            NovenaState(
                schema = SCHEMA,
                status = status,
                startDate = startDate,
                forcedCompletedDays = forced,
                checksByDay = checks,
                fontMode = fontMode,
                fontScale = fontScale,
                lastOpened = parseDate(root.optString("lastOpened", null))
            )
        } catch (_: Exception) {
            NovenaState()
        }
    }

    private fun parseDate(value: String?): LocalDate? {
        if (value.isNullOrBlank() || value == "null") return null
        return try {
            LocalDate.parse(value)
        } catch (_: Exception) {
            null
        }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String, default: T): T =
        try {
            enumValueOf<T>(value)
        } catch (_: Exception) {
            default
        }
}
