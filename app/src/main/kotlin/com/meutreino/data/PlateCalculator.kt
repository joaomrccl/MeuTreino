package com.meutreino.data

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class PlateBreakdown(
  val targetTotalKg: Float,
  val achievedTotalKg: Float,
  val barWeightKg: Float,
  val platesPerSide: List<Float>,
  val remainderKg: Float,
)

object PlateCalculator {
  val DEFAULT_PROFILE = GymProfile(
    id = "default_gym",
    name = "Academia Padrão",
    barWeightKg = 20f,
    availablePlatesKg = listOf(25f, 20f, 15f, 10f, 5f, 2.5f, 1.25f),
    machineIncrementKg = 5f,
  )

  fun calculateBarbell(
    targetTotalKg: Float,
    profile: GymProfile = DEFAULT_PROFILE,
  ): PlateBreakdown {
    val bar = profile.barWeightKg.coerceAtLeast(0f)
    if (targetTotalKg <= bar) {
      return PlateBreakdown(
        targetTotalKg = targetTotalKg.coerceAtLeast(0f),
        achievedTotalKg = bar,
        barWeightKg = bar,
        platesPerSide = emptyList(),
        remainderKg = (targetTotalKg - bar).coerceAtMost(0f),
      )
    }

    val sortedPlates = profile.availablePlatesKg
      .filter { it > 0f }
      .distinct()
      .sortedDescending()

    var remainingPerSide = (targetTotalKg - bar) / 2f
    val chosen = mutableListOf<Float>()

    for (plate in sortedPlates) {
      while (remainingPerSide + 0.001f >= plate && chosen.size < 16) {
        chosen.add(plate)
        remainingPerSide -= plate
      }
    }

    val achieved = bar + chosen.sum() * 2f
    val diff = targetTotalKg - achieved
    return PlateBreakdown(
      targetTotalKg = targetTotalKg,
      achievedTotalKg = achieved,
      barWeightKg = bar,
      platesPerSide = chosen,
      remainderKg = if (abs(diff) < 0.01f) 0f else diff,
    )
  }

  fun nearestMachineWeight(targetKg: Float, incrementKg: Float): Float {
    val inc = incrementKg.coerceAtLeast(0.5f)
    if (targetKg <= 0f) return 0f
    return (targetKg / inc).roundToInt() * inc
  }
}
