package com.meutreino.data

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class MuscleMapMode(val labelPt: String) {
  VOLUME("Volume (7d)"),
  RECOVERY("Recuperação"),
  UNTRAINED("Não treinados"),
}

@Immutable
data class MuscleAnalyticsEntry(
  val muscle: AnatomicalMuscle,
  val weeklySets: Float,
  val hoursSinceLastTrained: Float?,
  val recoveryPct: Int,
  val isUntrained14d: Boolean,
)

@Immutable
data class AnnualHeatmapDay(
  val date: LocalDate,
  val sessionCount: Int,
  val totalSets: Int,
)

@Immutable
data class StructuralBalanceMetric(
  val titlePt: String,
  val actualRatioPct: Int,
  val targetRangePt: String,
  val statusPt: String,
  val detailPt: String,
)

@Immutable
data class RelativeStrengthMetric(
  val liftNamePt: String,
  val best1RmKg: Float,
  val bodyWeightRatio: Float,
)

@Immutable
data class AnalyticsSnapshot(
  val totalSessions: Int = 0,
  val totalSets: Int = 0,
  val totalTonnageKg: Double = 0.0,
  val activeDaysLast30: Int = 0,
  val muscleEntries: List<MuscleAnalyticsEntry> = emptyList(),
  val heatmapDays: List<AnnualHeatmapDay> = emptyList(),
  val structuralBalances: List<StructuralBalanceMetric> = emptyList(),
  val relativeStrength: List<RelativeStrengthMetric> = emptyList(),
)

object AnalyticsEngine {
  private const val HOUR_MS = 3_600_000L
  private const val DAY_MS = 86_400_000L

  fun compute(
    sessions: List<WorkoutSession>,
    exercises: List<Exercise>,
    referenceBodyWeightKg: Float? = null,
    nowMillis: Long = System.currentTimeMillis(),
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): AnalyticsSnapshot {
    val exerciseById = exercises.associateBy { it.id }

    var totalSets = 0
    var totalTonnage = 0.0
    val sevenDaysAgo = nowMillis - 7L * DAY_MS
    val fourteenDaysAgo = nowMillis - 14L * DAY_MS
    val thirtyDaysAgo = nowMillis - 30L * DAY_MS

    val weeklySetsByMuscle = mutableMapOf<AnatomicalMuscle, Float>()
    val lastTrainedMsByMuscle = mutableMapOf<AnatomicalMuscle, Long>()
    val lastSessionSetsByMuscle = mutableMapOf<AnatomicalMuscle, Float>()
    val trainedIn14d = mutableSetOf<AnatomicalMuscle>()
    val sessionsByDate = mutableMapOf<LocalDate, Pair<Int, Int>>() // count, sets
    val activeDays30Set = mutableSetOf<LocalDate>()

    // Best 1RM per canonical lift category for Structural Balance & %PC
    val best1RmByExerciseId = mutableMapOf<String, Float>()

    for (session in sessions) {
      val date = Instant.ofEpochMilli(session.startedAt).atZone(zoneId).toLocalDate()
      val workingSets = session.sets.filter { it.setType != SetType.WARMUP }
      val prevDay = sessionsByDate[date] ?: (0 to 0)
      sessionsByDate[date] = (prevDay.first + 1) to (prevDay.second + session.sets.size)
      if (session.startedAt >= thirtyDaysAgo) activeDays30Set.add(date)

      val sessionMuscleSets = mutableMapOf<AnatomicalMuscle, Float>()
      for (set in session.sets) {
        totalSets++
        if (set.weightKg > 0f && set.reps > 0) {
          totalTonnage += set.weightKg.toDouble() * set.reps.toDouble()
          val est1Rm = WorkoutMath.estimate1Rm(set.weightKg, set.reps)
          val prevBest = best1RmByExerciseId[set.exerciseId] ?: 0f
          if (est1Rm > prevBest) best1RmByExerciseId[set.exerciseId] = est1Rm
        }
      }

      for (set in workingSets) {
        val ex = exerciseById[set.exerciseId] ?: continue
        val primaries = ex.resolvedPrimaryMuscles
        val secondaries = ex.resolvedSecondaryMuscles
        for (m in primaries) {
          sessionMuscleSets[m] = (sessionMuscleSets[m] ?: 0f) + 1f
          if (session.startedAt >= sevenDaysAgo) {
            weeklySetsByMuscle[m] = (weeklySetsByMuscle[m] ?: 0f) + 1f
          }
          if (session.startedAt >= fourteenDaysAgo) trainedIn14d.add(m)
          val prevTs = lastTrainedMsByMuscle[m] ?: 0L
          if (session.finishedAt > prevTs) {
            lastTrainedMsByMuscle[m] = session.finishedAt
          }
        }
        for (m in secondaries) {
          sessionMuscleSets[m] = (sessionMuscleSets[m] ?: 0f) + 0.5f
          if (session.startedAt >= sevenDaysAgo) {
            weeklySetsByMuscle[m] = (weeklySetsByMuscle[m] ?: 0f) + 0.5f
          }
          if (session.startedAt >= fourteenDaysAgo) trainedIn14d.add(m)
          val prevTs = lastTrainedMsByMuscle[m] ?: 0L
          if (session.finishedAt > prevTs) {
            lastTrainedMsByMuscle[m] = session.finishedAt
          }
        }
      }

      for ((m, load) in sessionMuscleSets) {
        if (lastTrainedMsByMuscle[m] == session.finishedAt) {
          lastSessionSetsByMuscle[m] = load
        }
      }
    }

    val muscleEntries = AnatomicalMuscle.entries.map { m ->
      val lastTs = lastTrainedMsByMuscle[m]
      val hoursAgo = lastTs?.let { ((nowMillis - it).coerceAtLeast(0L)).toFloat() / HOUR_MS.toFloat() }
      val lastLoad = lastSessionSetsByMuscle[m] ?: 4f
      val recoveryWindowHours = (36f + (lastLoad * 4f)).coerceIn(40f, 84f)
      val recoveryPct = if (hoursAgo == null) {
        100
      } else {
        ((hoursAgo / recoveryWindowHours) * 100f).roundToInt().coerceIn(5, 100)
      }
      MuscleAnalyticsEntry(
        muscle = m,
        weeklySets = weeklySetsByMuscle[m] ?: 0f,
        hoursSinceLastTrained = hoursAgo,
        recoveryPct = recoveryPct,
        isUntrained14d = m !in trainedIn14d,
      )
    }

    // Annual consistency heatmap: 52 weeks (364 days ending today)
    val startDate = today.minusDays(363)
    val heatmapDays = (0 until 364).map { offset ->
      val d = startDate.plusDays(offset.toLong())
      val (count, sets) = sessionsByDate[d] ?: (0 to 0)
      AnnualHeatmapDay(date = d, sessionCount = count, totalSets = sets)
    }

    // Key lifts best 1RM lookup (for Structural Balance Poliquin/Thibaudeau/ATG + Relative Strength)
    fun best1RmMatching(keywords: List<String>): Float {
      var best = 0f
      for ((exId, oneRm) in best1RmByExerciseId) {
        val ex = exerciseById[exId] ?: continue
        val text = "${ex.name} ${ex.nameEn}".lowercase()
        if (keywords.any { it in text } && oneRm > best) {
          best = oneRm
        }
      }
      return best
    }

    val bench1Rm = best1RmMatching(listOf("barbell bench press", "supino reto com barra", "supino reto"))
    val incline1Rm = best1RmMatching(listOf("incline bench", "incline dumbbell press", "supino inclinado"))
    val ohp1Rm = best1RmMatching(listOf("military press", "overhead press", "desenvolvimento"))
    val row1Rm = best1RmMatching(listOf("bent over row", "barbell row", "remada curvada", "remada"))
    val squat1Rm = best1RmMatching(listOf("barbell full squat", "barbell squat", "back squat", "agachamento livre", "agachamento"))
    val deadlift1Rm = best1RmMatching(listOf("barbell deadlift", "romanian deadlift", "levantamento terra", "stiff"))

    val balances = mutableListOf<StructuralBalanceMetric>()
    fun addBalance(title: String, num: Float, den: Float, minPct: Int, maxPct: Int, labelNum: String, labelDen: String) {
      if (num <= 0f || den <= 0f) return
      val pct = ((num / den) * 100f).roundToInt()
      val status = when {
        pct < minPct -> "Abaixo"
        pct > maxPct -> "Acima"
        else -> "Equilibrado"
      }
      balances.add(
        StructuralBalanceMetric(
          titlePt = title,
          actualRatioPct = pct,
          targetRangePt = "$minPct–$maxPct%",
          statusPt = status,
          detailPt = "$labelNum (${WorkoutMath.formatWeight(num)}kg) / $labelDen (${WorkoutMath.formatWeight(den)}kg)",
        )
      )
    }

    // Poliquin / Thibaudeau / ATG structural balance benchmarks
    addBalance("Remada / Supino Reto (Puxar vs Empurrar)", row1Rm, bench1Rm, 85, 105, "Remada", "Supino")
    addBalance("Desenvolvimento / Supino Reto (Poliquin)", ohp1Rm, bench1Rm, 60, 72, "OHP", "Supino")
    addBalance("Supino Inclinado / Supino Reto", incline1Rm, bench1Rm, 78, 88, "Inclinado", "Supino")
    addBalance("Agachamento / Terra ou Stiff (ATG)", squat1Rm, deadlift1Rm, 75, 90, "Agachamento", "Terra/Stiff")
    addBalance("Supino Reto / Agachamento (Thibaudeau)", bench1Rm, squat1Rm, 68, 82, "Supino", "Agachamento")

    val relativeStrength = if (referenceBodyWeightKg != null && referenceBodyWeightKg > 20f) {
      listOf(
        "Agachamento" to squat1Rm,
        "Terra / Stiff" to deadlift1Rm,
        "Supino Reto" to bench1Rm,
        "Remada" to row1Rm,
        "Desenvolvimento" to ohp1Rm,
      ).filter { it.second > 0f }.map { (label, oneRm) ->
        RelativeStrengthMetric(
          liftNamePt = label,
          best1RmKg = oneRm,
          bodyWeightRatio = oneRm / referenceBodyWeightKg,
        )
      }
    } else {
      emptyList()
    }

    return AnalyticsSnapshot(
      totalSessions = sessions.size,
      totalSets = totalSets,
      totalTonnageKg = totalTonnage,
      activeDaysLast30 = activeDays30Set.size,
      muscleEntries = muscleEntries,
      heatmapDays = heatmapDays,
      structuralBalances = balances,
      relativeStrength = relativeStrength,
    )
  }
}
