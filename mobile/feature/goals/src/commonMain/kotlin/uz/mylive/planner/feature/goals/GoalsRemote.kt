package uz.mylive.planner.feature.goals

import uz.mylive.planner.core.network.LifeAreaDto
import uz.mylive.planner.core.network.LifeWheelScoreDto
import uz.mylive.planner.core.network.OdysseyPlanDto
import uz.mylive.planner.core.network.VisionDto

data class OdysseyItem(
    val variant: Int,
    val title: String,
    val resources: Int,
    val likeability: Int,
    val confidence: Int,
    val coherence: Int,
    val chosen: Boolean,
)

/**
 * One row per life area: its latest wheel score (1–10) and its longest-horizon vision.
 * Scores may arrive in any order, so the latest is picked by assessedAt (ISO strings sort by time).
 */
fun buildLifeMap(
    areas: List<LifeAreaDto>,
    scores: List<LifeWheelScoreDto>,
    visions: List<VisionDto>,
): List<LifeAreaItem> {
    val latest = scores.groupBy { it.areaId }
        .mapValues { (_, list) -> list.maxByOrNull { it.assessedAt.orEmpty() }!!.score }
    val visionByArea = visions.filter { it.areaId != null }
        .groupBy { it.areaId!! }
        .mapValues { (_, list) -> list.maxBy { it.horizonYear } }
    return areas.sortedBy { it.sortOrder }.map { area ->
        LifeAreaItem(
            name = area.name,
            score = latest[area.id],
            horizon = visionByArea[area.id]?.let { "${it.horizonYear}: ${it.statement}" },
        )
    }
}

fun buildOdyssey(plans: List<OdysseyPlanDto>): List<OdysseyItem> =
    plans.sortedBy { it.variant }.map {
        OdysseyItem(it.variant, it.title, it.resources, it.likeability, it.confidence, it.coherence, it.chosen)
    }
