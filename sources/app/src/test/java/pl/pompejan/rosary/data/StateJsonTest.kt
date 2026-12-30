package pl.pompejan.rosary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StateJsonTest {

    private val start = LocalDate.of(2026, 11, 14)

    @Test
    fun `round trip keeps every field`() {
        val state = NovenaState(
            status = NovenaStatus.ACTIVE,
            startDate = start,
            forcedCompletedDays = setOf(1, 2, 53),
            checksByDay = mapOf(3 to setOf(1, 4, 23), 54 to setOf(20)),
            fontMode = FontMode.MANUAL,
            fontScale = 1.3f,
            lastOpened = start.plusDays(2)
        )
        assertEquals(state, StateJson.fromJson(StateJson.toJson(state)))
    }

    @Test
    fun `completed status round trips`() {
        val state = NovenaState(
            status = NovenaStatus.COMPLETED,
            startDate = start,
            forcedCompletedDays = (1..54).toSet(),
            fontMode = FontMode.AUTO,
            fontScale = 0.9f
        )
        assertEquals(state, StateJson.fromJson(StateJson.toJson(state)))
    }

    @Test
    fun `null or empty json yields defaults`() {
        assertEquals(NovenaState(), StateJson.fromJson(null))
        assertEquals(NovenaState(), StateJson.fromJson(""))
        assertEquals(NovenaState(), StateJson.fromJson("   "))
    }

    @Test
    fun `malformed json yields defaults without crashing`() {
        assertEquals(NovenaState(), StateJson.fromJson("not json at all"))
        assertEquals(NovenaState(), StateJson.fromJson("{\"schema\":1,"))
    }

    @Test
    fun `unknown schema yields defaults`() {
        val json = StateJson.toJson(NovenaState(status = NovenaStatus.ACTIVE, startDate = start))
            .replace("\"schema\":1", "\"schema\":999")
        assertEquals(NovenaState(), StateJson.fromJson(json))
    }

    @Test
    fun `invalid item ids are filtered and duplicates deduplicated`() {
        val json = """
            {"schema":1,"status":"ACTIVE","startDate":"2026-11-14",
             "forcedCompletedDays":[0,1,1,55,3],
             "checksByDay":{"2":[1,1,2,23,24,-1],"55":[1],"x":[1]},
             "fontMode":"AUTO","fontScale":1.0}
        """.trimIndent()
        val state = StateJson.fromJson(json)
        assertEquals(setOf(1, 3), state.forcedCompletedDays)
        assertEquals(setOf(1, 2, 23), state.checksByDay[2])
        assertNull(state.checksByDay[55])
    }

    @Test
    fun `active without start date downgrades to not started`() {
        val json = """{"schema":1,"status":"ACTIVE","fontMode":"MANUAL","fontScale":1.2}"""
        val state = StateJson.fromJson(json)
        assertEquals(NovenaStatus.NOT_STARTED, state.status)
        assertEquals(FontMode.MANUAL, state.fontMode)
        assertEquals(1.2f, state.fontScale)
    }

    @Test
    fun `font scale is clamped`() {
        val high = StateJson.fromJson("""{"schema":1,"status":"NOT_STARTED","fontScale":9.5}""")
        assertEquals(1.6f, high.fontScale)
        val low = StateJson.fromJson("""{"schema":1,"status":"NOT_STARTED","fontScale":0.1}""")
        assertEquals(0.8f, low.fontScale)
    }

    @Test
    fun `unknown enum values fall back to defaults`() {
        val state = StateJson.fromJson(
            """{"schema":1,"status":"BANANA","fontMode":"BANANA","fontScale":1.0}"""
        )
        assertEquals(NovenaStatus.NOT_STARTED, state.status)
        assertEquals(FontMode.AUTO, state.fontMode)
    }

    @Test
    fun `serialized payload is versioned and deterministic`() {
        val state = NovenaState(
            status = NovenaStatus.ACTIVE,
            startDate = start,
            forcedCompletedDays = setOf(3, 1),
            checksByDay = mapOf(2 to setOf(4, 1))
        )
        val json = StateJson.toJson(state)
        assertTrue(json.contains("\"schema\":1"))
        assertEquals(json, StateJson.toJson(StateJson.fromJson(json)))
    }
}
