package com.rubp.whattoeat.server.feature.rating.domain

import kotlin.math.sqrt

fun wilsonLowerBound(helpful: Double, unhelpful: Double, zScore: Double): Double {
    if (helpful == 0.0) return 0.0

    val total = helpful + unhelpful
    val p = helpful / total
    val z2 = zScore * zScore
    val numerator = p + z2 / (2.0 * total) - zScore * sqrt((p * (1.0 - p) + z2 / (4.0 * total)) / total)
    val denominator = 1.0 + z2 / total
    return numerator / denominator
}

fun calculateHotScore(
    helpfulCount: Long,
    unhelpfulCount: Long,
    zScore: Double,
    priorHelpful: Double,
    priorUnhelpful: Double
): Double {
    if (helpfulCount == 0L && unhelpfulCount == 0L) return 0.0
    val adjusted = wilsonLowerBound(helpfulCount + priorHelpful, unhelpfulCount + priorUnhelpful, zScore)
    val baseline = wilsonLowerBound(priorHelpful, priorUnhelpful, zScore)
    return adjusted - baseline
}
