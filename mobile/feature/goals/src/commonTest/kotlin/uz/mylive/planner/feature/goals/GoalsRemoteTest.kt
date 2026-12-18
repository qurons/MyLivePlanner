package uz.mylive.planner.feature.goals

import uz.mylive.planner.core.network.LifeAreaDto
import uz.mylive.planner.core.network.LifeWheelScoreDto
import uz.mylive.planner.core.network.OdysseyPlanDto
import uz.mylive.planner.core.network.VisionDto
import kotlin.test.Test
import kotlin.test.assertEquals

class GoalsRemoteTest {

    @Test
    fun lifeMapUsesTheLatestScoreAndTheLongestVision() {
        val map = buildLifeMap(
            areas = listOf(LifeAreaDto("work", name = "Karyera", sortOrder = 2), LifeAreaDto("health", name = "Salomatlik", sortOrder = 1)),
            scores = listOf(
                LifeWheelScoreDto("health", 4, "2026-01-01T00:00:00Z"),
                LifeWheelScoreDto("health", 7, "2026-12-01T00:00:00Z"),
            ),
            visions = listOf(
                VisionDto("v1", "health", "Har kuni faol", 2030),
                VisionDto("v2", "health", "Marafon yugurish", 2046),
            ),
        )
        assertEquals(listOf(
            LifeAreaItem("Salomatlik", 7, "2046: Marafon yugurish"),
            LifeAreaItem("Karyera", null, null),
        ), map)
    }

    @Test
    fun odysseyPlansAreOrderedByVariant() {
        val items = buildOdyssey(listOf(
            OdysseyPlanDto("b", 2, "Startap", chosen = true),
            OdysseyPlanDto("a", 1, "Hozirgi yoʻl"),
        ))
        assertEquals(listOf(1, 2), items.map { it.variant })
        assertEquals(true, items[1].chosen)
    }
}
