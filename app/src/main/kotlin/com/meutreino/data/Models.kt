package com.meutreino.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val OPENGYM_MEDIA_BASE =
  "https://raw.githubusercontent.com/DuarteSantos8/openGym/main/catalogue/media"

@Serializable
enum class ExerciseCategory(val labelPt: String) {
  STRENGTH("Força"),
  CARDIO("Cardio"),
  ISOMETRIC("Isométrico"),
  MOBILITY("Mobilidade"),
  ;

  companion object {
    fun fromCatalog(raw: String): ExerciseCategory = when (raw.trim().lowercase()) {
      "cardio" -> CARDIO
      "isometric", "stretching", "mobility" -> MOBILITY
      else -> STRENGTH
    }
  }
}

@Serializable
enum class TrackingMode {
  REPS,
  TIME,
}

@Serializable
enum class SetType(val badge: String, val labelPt: String) {
  NORMAL("", "Normal"),
  WARMUP("W", "Aquecimento"),
  DROP("D", "Drop set"),
  FAILURE("F", "Falha"),
  REST_PAUSE("RP", "Rest-Pause"),
  ;

  fun next(): SetType = when (this) {
    NORMAL -> WARMUP
    WARMUP -> DROP
    DROP -> FAILURE
    FAILURE -> REST_PAUSE
    REST_PAUSE -> NORMAL
  }
}

@Immutable
@Serializable
data class PlannedSet(
  val reps: Int? = null,
  val durationSec: Int? = null,
  val value: Float? = null, // Kg in REPS mode; Km / m / Kg in TIME mode
  val setType: SetType = SetType.NORMAL,
  val restSec: Int? = null, // Optional per-set rest override (0 = off)
  val rir: Int? = null,
)

@Immutable
@Serializable
data class ExerciseOverride(
  val exerciseId: String,
  val name: String,
  val category: ExerciseCategory = ExerciseCategory.STRENGTH,
  val primaryMuscles: List<String> = emptyList(), // AnatomicalMuscle.key values
)

enum class AnatomicalMuscle(
  val key: String,
  val labelPt: String,
  val regionPt: String,
  val bodySlugs: Set<String>,
) {
  UPPER_CHEST("upper_chest", "Peito Superior", "Peito", setOf("chest")),
  MID_LOWER_CHEST("mid_lower_chest", "Peito Médio/Inferior", "Peito", setOf("chest")),

  LOWER_BACK("lower_back", "Lombar", "Costas", setOf("lower-back")),
  MIDDLE_BACK("middle_back", "Costas Médias", "Costas", setOf("upper-back")),
  LATS("lats", "Dorsais", "Costas", setOf("lats")),
  UPPER_TRAPS("upper_traps", "Trapézio Superior", "Costas", setOf("trapezius")),

  REAR_DELTS("rear_delts", "Deltoide Posterior", "Ombros", setOf("rear-delts")),
  SIDE_DELTS("side_delts", "Deltoide Lateral", "Ombros", setOf("front-delts", "rear-delts")),
  FRONT_DELTS("front_delts", "Deltoide Anterior", "Ombros", setOf("front-delts")),
  ROTATOR_CUFFS("rotator_cuffs", "Manguito Rotador", "Ombros", setOf("rear-delts")),

  WRIST_EXTENSORS("wrist_extensors", "Extensores do Punho", "Antebraços", setOf("forearm")),
  WRIST_FLEXORS("wrist_flexors", "Flexores do Punho", "Antebraços", setOf("forearm")),

  GLUTES("glutes", "Glúteos", "Pernas", setOf("gluteal")),
  QUADS("quads", "Quadríceps", "Pernas", setOf("quadriceps")),
  HAMSTRINGS("hamstrings", "Posteriores", "Pernas", setOf("hamstring")),
  CALVES("calves", "Panturrilhas", "Pernas", setOf("calves", "tibialis")),
  ABDUCTORS("abductors", "Abdutores", "Pernas", setOf("gluteal", "hip-flexors")),
  ADDUCTORS("adductors", "Adutores", "Pernas", setOf("adductors")),
  HIP_FLEXORS("hip_flexors", "Flexores do Quadril", "Pernas", setOf("hip-flexors")),

  ABS("abs", "Abdômen", "Core", setOf("abs", "serratus")),
  OBLIQUES("obliques", "Oblíquos", "Core", setOf("obliques")),

  BICEPS("biceps", "Bíceps", "Bíceps", setOf("biceps")),
  TRICEPS("triceps", "Tríceps", "Tríceps", setOf("triceps")),
  NECK("neck", "Pescoço", "Pescoço", setOf("neck")),
  ;

  companion object {
    fun fromKey(key: String): AnatomicalMuscle? = entries.firstOrNull { it.key == key }

    fun fromRawMuscle(raw: String): AnatomicalMuscle? {
      val norm = raw.trim().lowercase()
      if (norm.isEmpty()) return null
      fromKey(norm)?.let { return it }
      return when (norm) {
        "upper chest" -> UPPER_CHEST
        "pectorals", "chest" -> MID_LOWER_CHEST
        "spine", "lower back" -> LOWER_BACK
        "upper back", "rhomboids", "back" -> MIDDLE_BACK
        "lats", "latissimus dorsi" -> LATS
        "traps", "trapezius", "levator scapulae" -> UPPER_TRAPS
        "rear delts" -> REAR_DELTS
        "side delts", "shoulders" -> SIDE_DELTS
        "front delts" -> FRONT_DELTS
        "rotator cuff" -> ROTATOR_CUFFS
        "wrist extensors" -> WRIST_EXTENSORS
        "wrist flexors", "forearms", "grip muscles", "wrists", "lower arms" -> WRIST_FLEXORS
        "glutes" -> GLUTES
        "quads", "quadriceps", "upper legs" -> QUADS
        "hamstrings" -> HAMSTRINGS
        "calves", "soleus", "shins", "lower legs" -> CALVES
        "abductors" -> ABDUCTORS
        "adductors", "inner thighs", "groin" -> ADDUCTORS
        "hip flexors" -> HIP_FLEXORS
        "abs", "abdominals", "lower abs", "core", "serratus anterior", "waist" -> ABS
        "obliques" -> OBLIQUES
        "biceps", "brachialis", "upper arms" -> BICEPS
        "triceps" -> TRICEPS
        "neck", "sternocleidomastoid" -> NECK
        else -> null
      }
    }

    fun regionsGrouped(): List<Pair<String, List<AnatomicalMuscle>>> {
      val order = listOf("Peito", "Costas", "Ombros", "Antebraços", "Pernas", "Core", "Bíceps", "Tríceps", "Pescoço")
      return order.map { region -> region to entries.filter { it.regionPt == region } }
    }
  }
}

@Immutable
@Serializable
data class Exercise(
  val id: String,
  val name: String,
  val nameEn: String = "",
  val bodyPart: String = "",
  val equipment: String = "",
  val target: String = "",
  val secondaryMuscles: List<String> = emptyList(),
  val instructions: List<String> = emptyList(),
  val isCustom: Boolean = false,
  val category: ExerciseCategory = ExerciseCategory.STRENGTH,
  val primaryMusclesOverride: List<String> = emptyList(),
  val mediaUri: String = "",
) {
  val stillUrl: String?
    get() = if (isCustom) null else "$OPENGYM_MEDIA_BASE/still/$id.webp"

  val clipUrl: String?
    get() = if (isCustom) null else "$OPENGYM_MEDIA_BASE/clip/$id.mp4"

  val resolvedPrimaryMuscles: List<AnatomicalMuscle>
    get() {
      if (primaryMusclesOverride.isNotEmpty()) {
        return primaryMusclesOverride.mapNotNull { AnatomicalMuscle.fromKey(it) }.distinct()
      }
      return listOfNotNull(
        AnatomicalMuscle.fromRawMuscle(target) ?: AnatomicalMuscle.fromRawMuscle(bodyPart)
      )
    }

  val resolvedSecondaryMuscles: List<AnatomicalMuscle>
    get() {
      val primaries = resolvedPrimaryMuscles.toSet()
      return secondaryMuscles
        .mapNotNull { AnatomicalMuscle.fromRawMuscle(it) }
        .distinct()
        .filter { it !in primaries }
    }
}

@Serializable
data class ExerciseCatalogueFile(
  val exercises: List<Exercise> = emptyList(),
  val aliases: Map<String, String> = emptyMap(),
)

@Immutable
@Serializable
data class Routine(
  val id: String,
  val name: String,
  val emoji: String = "",
  val weekdays: List<Int> = emptyList(),
  val exercises: List<RoutineExercise> = emptyList(),
  val isDeload: Boolean = false,
  val rotationOrder: Int = 0,
)

@Immutable
@Serializable
data class RoutineExercise(
  val id: Long = 0L,
  val routineId: String,
  val exerciseId: String,
  val orderIndex: Int,
  val sets: Int = 3,
  val reps: Int = 12,
  val repsMin: Int? = null,
  val repsMax: Int? = null,
  val restSec: Int = 90,
  val lastToFailure: Boolean = false,
  val note: String = "",
  val trackingMode: TrackingMode = TrackingMode.REPS,
  val secondaryUnit: String = "Kg",
  val plannedSets: List<PlannedSet> = emptyList(),
  val backupExerciseId: String? = null,
  val supersetGroupId: String? = null,
  val isUnilateral: Boolean = false,
  val isBodyweightWeighted: Boolean = false,
  val progressionRuleJson: String = "",
) {
  val effectivePlannedSets: List<PlannedSet>
    get() = if (plannedSets.isNotEmpty()) {
      plannedSets
    } else {
      val count = sets.coerceAtLeast(1)
      List(count) { idx ->
        val type = if (lastToFailure && idx == count - 1) SetType.FAILURE else SetType.NORMAL
        if (trackingMode == TrackingMode.TIME) {
          PlannedSet(durationSec = 60, value = null, setType = type)
        } else {
          PlannedSet(reps = reps.coerceAtLeast(1), value = null, setType = type)
        }
      }
    }

  val repsLabel: String
    get() = if (repsMin != null && repsMax != null) "$repsMin–$repsMax" else reps.toString()

  val setsCount: Int
    get() = effectivePlannedSets.size

  val cardFooterMetricLabel: String
    get() {
      val list = effectivePlannedSets
      return if (trackingMode == TrackingMode.TIME) {
        val durations = list.mapNotNull { it.durationSec }.distinct()
        when {
          durations.isEmpty() -> "Tempo"
          durations.size == 1 -> WorkoutMath.formatSeconds(durations.first())
          else -> "${WorkoutMath.formatSeconds(durations.min())}–${WorkoutMath.formatSeconds(durations.max())}"
        }
      } else {
        val repVals = list.mapNotNull { it.reps }.distinct()
        when {
          repVals.isEmpty() -> "$repsLabel reps"
          repVals.size == 1 -> "${repVals.first()} reps"
          else -> "${repVals.first()}–${repVals.last()} reps"
        }
      }
    }
}

@Immutable
@Serializable
data class WorkoutSession(
  val id: Long = 0L,
  val routineId: String,
  val routineName: String,
  val startedAt: Long,
  val finishedAt: Long,
  val sets: List<LoggedSet> = emptyList(),
) {
  val totalVolumeKg: Float
    get() = sets.sumOf { (it.weightKg * it.reps).toDouble() }.toFloat()

  val durationMin: Int
    get() = (((finishedAt - startedAt).coerceAtLeast(0L)) / 60_000L).toInt().coerceAtLeast(1)
}

@Immutable
@Serializable
data class LoggedSet(
  val id: Long = 0L,
  val sessionId: Long = 0L,
  val exerciseId: String,
  val setIndex: Int,
  val weightKg: Float,
  val reps: Int,
  val toFailure: Boolean = false,
  val setType: SetType = if (toFailure) SetType.FAILURE else SetType.NORMAL,
  val completedAt: Long = System.currentTimeMillis(),
  val rir: Int? = null,
  val rpe: Float? = null,
  val isUnilateral: Boolean = false,
  val extraWeightKg: Float? = null,
)

@Immutable
@Serializable
data class ActiveSetState(
  val setIndex: Int,
  val primaryText: String, // reps or mm:ss
  val secondaryText: String, // kg or km/m/kg
  val previousLabel: String,
  val completed: Boolean = false,
  val setType: SetType = SetType.NORMAL,
  val restSecOverride: Int? = null,
  val rir: Int? = null,
  val rpe: Float? = null,
)

@Immutable
@Serializable
data class ActiveExerciseState(
  val exerciseId: String,
  val trackingMode: TrackingMode = TrackingMode.REPS,
  val secondaryUnit: String = "Kg",
  val targetSummary: String = "",
  val restSec: Int = 90,
  val note: String = "",
  val sets: List<ActiveSetState> = emptyList(),
  val backupExerciseId: String? = null,
  val supersetGroupId: String? = null,
  val isUnilateral: Boolean = false,
  val isBodyweightWeighted: Boolean = false,
  val progressionRuleJson: String = "",
)

@Immutable
@Serializable
data class ActiveWorkoutState(
  val routineId: String,
  val routineName: String,
  val startedAt: Long,
  val exercises: List<ActiveExerciseState> = emptyList(),
  val isDeload: Boolean = false,
) {
  val completedSetsCount: Int
    get() = exercises.sumOf { ex -> ex.sets.count { it.completed } }

  val totalSetsCount: Int
    get() = exercises.sumOf { it.sets.size }
}

@Immutable
data class ExerciseHistoryPoint(
  val sessionId: Long,
  val dateMillis: Long,
  val maxWeightKg: Float,
  val estimated1Rm: Float,
  val totalVolumeKg: Float,
  val bestSetSummary: String,
)

enum class MuscleGroup(
  val labelPt: String,
  val keywords: Set<String>,
) {
  PEITO("Peito", setOf("pectorals", "chest", "upper chest")),
  OMBROS("Ombros", setOf("front delts", "side delts", "rear delts", "shoulders", "rotator cuff")),
  TRAPEZIO("Trapézio", setOf("traps", "trapezius", "levator scapulae", "neck", "sternocleidomastoid")),
  COSTAS("Costas", setOf("lats", "latissimus dorsi", "upper back", "rhomboids", "back")),
  LOMBAR("Lombar", setOf("spine", "lower back")),
  BICEPS("Bíceps", setOf("biceps", "brachialis")),
  TRICEPS("Tríceps", setOf("triceps")),
  ANTEBRACO("Antebraço", setOf("forearms", "grip muscles", "wrist flexors", "wrist extensors", "wrists")),
  ABDOMEN("Abdômen", setOf("abs", "abdominals", "lower abs", "obliques", "core", "serratus anterior", "waist")),
  QUADRICEPS("Quadríceps", setOf("quads", "quadriceps", "hip flexors")),
  POSTERIOR("Posterior", setOf("hamstrings")),
  GLUTEOS("Glúteos", setOf("glutes", "abductors")),
  ADUTORES("Adutores", setOf("adductors", "inner thighs", "groin")),
  PANTURRILHA("Panturrilha", setOf("calves", "soleus", "shins")),
  ;

  companion object {
    fun fromMuscleName(raw: String): MuscleGroup? {
      val norm = raw.trim().lowercase()
      if (norm.isEmpty()) return null
      return entries.firstOrNull { norm in it.keywords }
    }
  }
}

// --- OpenGym Plan JSON DTOs ---

@Serializable
data class OpenGymPlanDto(
  @SerialName("opengym_plan") val version: Int = 1,
  val exported: String? = null,
  val name: String = "Plano de Treino",
  val unit: String = "kg",
  val week: Map<String, List<String>> = emptyMap(),
  val routines: List<OpenGymRoutineDto> = emptyList(),
  val customEx: List<OpenGymCustomExDto> = emptyList(),
)

@Serializable
data class OpenGymRoutineDto(
  val id: String,
  val name: String,
  val emoji: String? = null,
  val ex: List<OpenGymRoutineExDto> = emptyList(),
)

@Serializable
data class OpenGymRoutineExDto(
  val id: String,
  val sets: Int = 3,
  val reps: Int = 12,
  val repsMin: Int? = null,
  val repsMax: Int? = null,
  val restSec: Int = 90,
  val lastToFailure: Boolean = false,
  val note: String? = null,
)

@Serializable
data class OpenGymCustomExDto(
  val id: String,
  val name: String,
  val bodyPart: String = "",
  val equipment: String = "",
  val target: String = "",
  val secondaryMuscles: List<String> = emptyList(),
)

@Immutable
@Serializable
data class GymProfile(
  val id: String,
  val name: String,
  val barWeightKg: Float = 20f,
  val availablePlatesKg: List<Float> = listOf(25f, 20f, 15f, 10f, 5f, 2.5f, 1.25f),
  val machineIncrementKg: Float = 5f,
)

@Immutable
@Serializable
data class AppPreferences(
  val rotationMode: Boolean = false,
  val keepScreenOn: Boolean = true,
  val restVisualFlash: Boolean = false,
  val showEffortColumn: Boolean = false,
  val useRpeScale: Boolean = false,
  val activeGymProfileId: String? = null,
  val movedSessions: Map<String, String> = emptyMap(), // ISO date YYYY-MM-DD -> routineId
  val referenceBodyWeightKg: Float? = null, // Optional reference for %BW analytics (no weight tracker)
)

// --- Full App Backup DTO ---

@Serializable
data class AppBackupDto(
  val format: String = "meutreino_backup",
  val version: Int = 4,
  val exportedAt: Long = System.currentTimeMillis(),
  val customExercises: List<Exercise> = emptyList(),
  val exerciseOverrides: List<ExerciseOverride> = emptyList(),
  val routines: List<Routine> = emptyList(),
  val sessions: List<WorkoutSession> = emptyList(),
  val preferences: AppPreferences = AppPreferences(),
  val gymProfiles: List<GymProfile> = emptyList(),
)

object WorkoutMath {
  fun estimate1Rm(weightKg: Float, reps: Int): Float {
    if (weightKg <= 0f || reps <= 0) return 0f
    if (reps == 1) return weightKg
    return weightKg * (1f + reps / 30f)
  }

  fun computeExerciseHistory(
    exerciseId: String,
    sessions: List<WorkoutSession>,
  ): List<ExerciseHistoryPoint> {
    return sessions
      .sortedBy { it.startedAt }
      .mapNotNull { session ->
        val exSets = session.sets.filter { it.exerciseId == exerciseId }
        if (exSets.isEmpty()) return@mapNotNull null
        val maxWeight = exSets.maxOf { it.weightKg }
        val best1RmSet = exSets.maxBy { estimate1Rm(it.weightKg, it.reps) }
        val est1Rm = estimate1Rm(best1RmSet.weightKg, best1RmSet.reps)
        val volume = exSets.sumOf { (it.weightKg * it.reps).toDouble() }.toFloat()
        val weightStr = formatWeight(best1RmSet.weightKg)
        ExerciseHistoryPoint(
          sessionId = session.id,
          dateMillis = session.startedAt,
          maxWeightKg = maxWeight,
          estimated1Rm = est1Rm,
          totalVolumeKg = volume,
          bestSetSummary = "${weightStr}kg × ${best1RmSet.reps}",
        )
      }
  }

  fun formatWeight(weight: Float): String {
    return if (weight % 1f == 0f) weight.toInt().toString() else String.format(java.util.Locale.US, "%.1f", weight)
  }

  fun formatSeconds(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val mins = s / 60
    val secs = s % 60
    return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
  }

  fun formatRestLabel(restSec: Int): String {
    return if (restSec <= 0) "Sem timer" else formatSeconds(restSec)
  }

  fun computeNextRotationRoutine(
    routines: List<Routine>,
    sessions: List<WorkoutSession>,
  ): Routine? {
    if (routines.isEmpty()) return null
    val ordered = routines.withIndex()
      .sortedWith(compareBy<IndexedValue<Routine>> { it.value.rotationOrder }.thenBy { it.index })
      .map { it.value }
    val validIds = ordered.map { it.id }.toSet()
    val lastSession = sessions
      .filter { it.routineId in validIds }
      .maxByOrNull { it.startedAt }
      ?: return ordered.first()
    val lastIdx = ordered.indexOfFirst { it.id == lastSession.routineId }
    if (lastIdx < 0) return ordered.first()
    return ordered[(lastIdx + 1) % ordered.size]
  }

  fun resolveScheduledRoutineForDate(
    date: java.time.LocalDate,
    routines: List<Routine>,
    sessions: List<WorkoutSession>,
    prefs: AppPreferences,
  ): Pair<Routine?, String> {
    if (routines.isEmpty()) return null to ""
    val movedId = prefs.movedSessions[date.toString()]
    if (movedId != null) {
      val moved = routines.firstOrNull { it.id == movedId }
      if (moved != null) return moved to "Reagendado"
    }
    if (prefs.rotationMode) {
      return computeNextRotationRoutine(routines, sessions) to "Fila A→B→C"
    }
    val dayOfWeek = date.dayOfWeek.value // 1=Mon .. 7=Sun
    val scheduled = routines.firstOrNull { dayOfWeek in it.weekdays }
    return if (scheduled != null) {
      scheduled to "Agenda de hoje"
    } else {
      computeNextRotationRoutine(routines, sessions) to "Sugestão"
    }
  }

  fun parseDurationInput(raw: String): Int? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (':' in trimmed) {
      val parts = trimmed.split(':')
      if (parts.size == 2) {
        val m = parts[0].toIntOrNull() ?: return null
        val s = parts[1].toIntOrNull() ?: return null
        return (m * 60 + s).coerceAtLeast(1)
      }
    }
    return trimmed.toIntOrNull()?.coerceAtLeast(1)
  }
}
