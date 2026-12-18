package uz.mylive.planner.feature.planner

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import uz.mylive.planner.core.database.WeeklyReviewEntity
import kotlin.test.Test
import kotlin.test.assertEquals

class WeeklyReviewPayloadTest {
    @Test
    fun payloadCarriesTheWeekAndEveryField() {
        val json = Json.parseToJsonElement(
            weeklyReviewPayload(WeeklyReviewEntity("2026-12-14", "r1", "dars", "qadam", physical = true, social = true, updatedAt = 1))
        ).jsonObject
        assertEquals("r1", json["id"]!!.jsonPrimitive.content)
        assertEquals("2026-12-14", json["weekStart"]!!.jsonPrimitive.content)
        assertEquals("dars", json["lesson"]!!.jsonPrimitive.content)
        assertEquals("qadam", json["influenceStep"]!!.jsonPrimitive.content)
        assertEquals(true, json["physical"]!!.jsonPrimitive.boolean)
        assertEquals(false, json["mental"]!!.jsonPrimitive.boolean)
        assertEquals(true, json["social"]!!.jsonPrimitive.boolean)
        assertEquals(false, json["spiritual"]!!.jsonPrimitive.boolean)
    }
}
