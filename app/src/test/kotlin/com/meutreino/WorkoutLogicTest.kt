package com.meutreino

import com.meutreino.data.ActiveExerciseState
import com.meutreino.data.ActiveSetState
import com.meutreino.data.ActiveWorkoutState
import com.meutreino.data.AnalyticsEngine
import com.meutreino.data.AnatomicalMuscle
import com.meutreino.data.AppBackupDto
import com.meutreino.data.AppPreferences
import com.meutreino.data.CustomMediaSanitizer
import com.meutreino.data.Exercise
import com.meutreino.data.ExerciseCategory
import com.meutreino.data.ExerciseOverride
import com.meutreino.data.GymProfile
import com.meutreino.data.LoggedSet
import com.meutreino.data.OpenGymPlanParser
import com.meutreino.data.PlannedSet
import com.meutreino.data.PlateCalculator
import com.meutreino.data.ProgressionEngine
import com.meutreino.data.ProgressionRule
import com.meutreino.data.ProgressionRuleType
import com.meutreino.data.Routine
import com.meutreino.data.RoutineExercise
import com.meutreino.data.SetType
import com.meutreino.data.StarterTemplate
import com.meutreino.data.TrackingMode
import com.meutreino.data.WorkoutMath
import com.meutreino.data.WorkoutSession
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WorkoutLogicTest {

  @Test
  fun parseOpenGymPlan_mapsWeekdaysAliasesAndPlannedSets() {
    val sampleJson = """
      {
        "opengym_plan": 1,
        "name": "Plano de Treino",
        "unit": "kg",
        "week": { "1": ["r1"], "4": ["r4"] },
        "routines": [
          {
            "id": "r1",
            "name": "Lower",
            "ex": [
              { "id": "alias_1", "sets": 4, "reps": 15, "lastToFailure": true, "restSec": 60 }
            ]
          },
          {
            "id": "r4",
            "name": "Quad",
            "ex": [
              { "id": "0743", "sets": 4, "reps": 8, "repsMin": 6, "repsMax": 10, "restSec": 150 }
            ]
          }
        ],
        "customEx": []
      }
    """.trimIndent()

    val (routines, custom) = OpenGymPlanParser.parsePlan(sampleJson, aliases = mapOf("alias_1" to "0594"))
    assertEquals(2, routines.size)
    assertTrue(custom.isEmpty())

    val r1 = routines[0]
    assertEquals("0594", r1.exercises[0].exerciseId)
    assertEquals(4, r1.exercises[0].effectivePlannedSets.size)
    assertEquals(SetType.NORMAL, r1.exercises[0].effectivePlannedSets[0].setType)
    assertEquals(SetType.FAILURE, r1.exercises[0].effectivePlannedSets[3].setType)
    assertEquals("15 reps", r1.exercises[0].cardFooterMetricLabel)
  }

  @Test
  fun setTypeCycle_andActiveDraftRoundTrip() {
    assertEquals(SetType.WARMUP, SetType.NORMAL.next())
    assertEquals(SetType.DROP, SetType.WARMUP.next())
    assertEquals(SetType.FAILURE, SetType.DROP.next())
    assertEquals(SetType.REST_PAUSE, SetType.FAILURE.next())
    assertEquals(SetType.NORMAL, SetType.REST_PAUSE.next())

    val draft = ActiveWorkoutState(
      routineId = "r1",
      routineName = "Push",
      startedAt = 1_700_000_000L,
      exercises = listOf(
        ActiveExerciseState(
          exerciseId = "0314",
          trackingMode = TrackingMode.REPS,
          secondaryUnit = "Kg",
          restSec = 90,
          sets = listOf(
            ActiveSetState(0, "12", "40", "35kg × 12", completed = true, setType = SetType.WARMUP),
            ActiveSetState(1, "10", "60", "60kg × 10", completed = true, setType = SetType.NORMAL),
            ActiveSetState(2, "8", "50", "—", completed = false, setType = SetType.DROP),
          ),
        )
      ),
    )

    val encoded = OpenGymPlanParser.json.encodeToString(draft)
    val decoded = OpenGymPlanParser.json.decodeFromString<ActiveWorkoutState>(encoded)
    assertEquals(draft, decoded)
    assertEquals(2, decoded.completedSetsCount)
    assertEquals(3, decoded.totalSetsCount)
    assertEquals(SetType.WARMUP, decoded.exercises[0].sets[0].setType)
    assertEquals(SetType.DROP, decoded.exercises[0].sets[2].setType)
  }

  @Test
  fun pyramidAndTimeTracking_formatsAndParsesCorrectly() {
    val pyramid = RoutineExercise(
      routineId = "r1",
      exerciseId = "0314",
      orderIndex = 0,
      trackingMode = TrackingMode.REPS,
      plannedSets = listOf(
        PlannedSet(reps = 12, value = 40f),
        PlannedSet(reps = 10, value = 50f),
        PlannedSet(reps = 8, value = 60f),
      ),
    )
    assertEquals(3, pyramid.setsCount)
    assertEquals("12–8 reps", pyramid.cardFooterMetricLabel)

    val timed = RoutineExercise(
      routineId = "r1",
      exerciseId = "0500",
      orderIndex = 1,
      trackingMode = TrackingMode.TIME,
      secondaryUnit = "Km",
      plannedSets = listOf(
        PlannedSet(durationSec = 45, value = 0.5f),
        PlannedSet(durationSec = 60, value = 0.8f),
      ),
    )
    assertEquals("00:45–01:00", timed.cardFooterMetricLabel)
    assertEquals(90, WorkoutMath.parseDurationInput("01:30"))
    assertEquals(45, WorkoutMath.parseDurationInput("45"))
  }

  @Test
  fun anatomicalMuscleMapping_andBackupRoundTrip() {
    assertEquals(AnatomicalMuscle.GLUTES, AnatomicalMuscle.fromRawMuscle("glutes"))
    assertEquals(AnatomicalMuscle.ABDUCTORS, AnatomicalMuscle.fromRawMuscle("abductors"))
    assertEquals(AnatomicalMuscle.UPPER_CHEST, AnatomicalMuscle.fromRawMuscle("upper chest"))
    assertTrue("gluteal" in AnatomicalMuscle.GLUTES.bodySlugs)

    val backup = AppBackupDto(
      exportedAt = 123456L,
      customExercises = listOf(Exercise(id = "c1", name = "Meu Ex", target = "biceps", isCustom = true)),
      exerciseOverrides = listOf(
        ExerciseOverride(
          exerciseId = "0597",
          name = "Abdução",
          category = ExerciseCategory.ISOMETRIC,
          primaryMuscles = listOf("glutes", "abductors"),
        )
      ),
      routines = emptyList(),
      sessions = listOf(
        WorkoutSession(
          id = 1,
          routineId = "r1",
          routineName = "Push",
          startedAt = 100L,
          finishedAt = 200L,
          sets = listOf(LoggedSet(exerciseId = "c1", setIndex = 0, weightKg = 20f, reps = 12, setType = SetType.DROP)),
        )
      ),
    )
    val encoded = OpenGymPlanParser.json.encodeToString(backup)
    val decoded = OpenGymPlanParser.json.decodeFromString<AppBackupDto>(encoded)
    assertEquals("meutreino_backup", decoded.format)
    assertEquals(1, decoded.exerciseOverrides.size)
    assertEquals(ExerciseCategory.ISOMETRIC, decoded.exerciseOverrides[0].category)
    assertEquals(SetType.DROP, decoded.sessions[0].sets[0].setType)
  }

  @Test
  fun backupV3BackwardCompatibility_andV4RoundTrip() {
    val legacyV3Json = """
      {
        "format": "meutreino_backup",
        "version": 3,
        "exportedAt": 1700000000,
        "customExercises": [],
        "exerciseOverrides": [],
        "routines": [
          {
            "id": "r1",
            "name": "Push",
            "weekdays": [1],
            "exercises": [
              { "routineId": "r1", "exerciseId": "0314", "orderIndex": 0, "sets": 3, "reps": 10, "restSec": 90 }
            ]
          }
        ],
        "sessions": []
      }
    """.trimIndent()
    val decodedLegacy = OpenGymPlanParser.json.decodeFromString<AppBackupDto>(legacyV3Json)
    assertEquals(3, decodedLegacy.version)
    assertEquals(1, decodedLegacy.routines.size)
    assertEquals(null, decodedLegacy.routines[0].exercises[0].backupExerciseId)
    assertTrue(decodedLegacy.preferences.keepScreenOn)

    val v4 = AppBackupDto(
      version = 4,
      routines = listOf(
        Routine(
          id = "r1",
          name = "Upper",
          exercises = listOf(
            RoutineExercise(
              routineId = "r1",
              exerciseId = "0314",
              orderIndex = 0,
              restSec = 0,
              backupExerciseId = "0315",
            )
          ),
        )
      ),
      preferences = AppPreferences(rotationMode = true, keepScreenOn = false),
      gymProfiles = listOf(GymProfile(id = "g1", name = "Academia Casa", barWeightKg = 10f)),
    )
    val decodedV4 = OpenGymPlanParser.json.decodeFromString<AppBackupDto>(OpenGymPlanParser.json.encodeToString(v4))
    assertEquals("0315", decodedV4.routines[0].exercises[0].backupExerciseId)
    assertEquals(0, decodedV4.routines[0].exercises[0].restSec)
    assertTrue(decodedV4.preferences.rotationMode)
    assertEquals("Academia Casa", decodedV4.gymProfiles.single().name)
  }

  @Test
  fun sequentialRotation_movedSession_andRestFormatting() {
    assertEquals("Sem timer", WorkoutMath.formatRestLabel(0))
    assertEquals("15:00", WorkoutMath.formatRestLabel(900))

    val rA = Routine(id = "a", name = "Treino A", weekdays = listOf(1))
    val rB = Routine(id = "b", name = "Treino B", weekdays = listOf(3))
    val rC = Routine(id = "c", name = "Treino C", weekdays = listOf(5))
    val routines = listOf(rA, rB, rC)

    assertEquals("a", WorkoutMath.computeNextRotationRoutine(routines, emptyList())?.id)

    val sessionsAfterA = listOf(
      WorkoutSession(id = 1, routineId = "a", routineName = "Treino A", startedAt = 1000L, finishedAt = 2000L)
    )
    assertEquals("b", WorkoutMath.computeNextRotationRoutine(routines, sessionsAfterA)?.id)

    val sessionsAfterC = sessionsAfterA + WorkoutSession(
      id = 2, routineId = "c", routineName = "Treino C", startedAt = 5000L, finishedAt = 6000L
    )
    assertEquals("a", WorkoutMath.computeNextRotationRoutine(routines, sessionsAfterC)?.id)

    val wednesday = LocalDate.of(2026, 11, 25) // Wednesday = 3
    val (rotRoutine, rotTag) = WorkoutMath.resolveScheduledRoutineForDate(
      wednesday, routines, sessionsAfterA, AppPreferences(rotationMode = true)
    )
    assertEquals("b", rotRoutine?.id)
    assertEquals("Fila A→B→C", rotTag)

    val (movedRoutine, movedTag) = WorkoutMath.resolveScheduledRoutineForDate(
      wednesday,
      routines,
      sessionsAfterA,
      AppPreferences(rotationMode = true, movedSessions = mapOf(wednesday.toString() to "c")),
    )
    assertEquals("c", movedRoutine?.id)
    assertEquals("Reagendado", movedTag)
  }

  @Test
  fun starterTemplates_buildValidRoutines_andGifCommentStripping() {
    val miniCatalog = listOf(
      Exercise(id = "0001", name = "Supino reto", nameEn = "Barbell Bench Press", target = "pectorals"),
      Exercise(id = "0002", name = "Agachamento livre", nameEn = "Barbell Full Squat", target = "quads"),
      Exercise(id = "0003", name = "Remada curvada", nameEn = "Barbell Bent Over Row", target = "upper back"),
      Exercise(id = "0004", name = "Elevação lateral", nameEn = "Dumbbell Lateral Raise", target = "shoulders"),
      Exercise(id = "0005", name = "Tríceps corda", nameEn = "Cable Pushdown", target = "triceps"),
    )
    val ppl = StarterTemplate.PPL.buildRoutines(miniCatalog)
    assertEquals(3, ppl.size)
    assertTrue(ppl.all { it.exercises.isNotEmpty() })
    assertEquals("A", ppl[0].exercises.last().supersetGroupId)

    val fiveByFive = StarterTemplate.STRONGLIFTS_5X5.buildRoutines(miniCatalog)
    assertEquals(2, fiveByFive.size)
    assertEquals(5, fiveByFive[0].exercises[0].sets)
    assertEquals(5, fiveByFive[0].exercises[0].reps)

    // Minimal valid GIF header (13 bytes, no GCT) + comment block (0x21 0xFE 0x03 'A' 'B' 'C' 0x00) + trailer 0x3B
    val gifWithComment = byteArrayOf(
      'G'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), '8'.code.toByte(), '9'.code.toByte(), 'a'.code.toByte(),
      1, 0, 1, 0, 0, 0, 0,
      0x21, 0xFE.toByte(), 3, 'G'.code.toByte(), 'P'.code.toByte(), 'S'.code.toByte(), 0,
      0x3B,
    )
    val cleaned = CustomMediaSanitizer.stripGifComments(gifWithComment)
    assertEquals(14, cleaned.size)
    assertEquals(0x3B.toByte(), cleaned.last())
  }

  @Test
  fun plateCalculator_computesBarbellAndMachineWeights() {
    val res100 = PlateCalculator.calculateBarbell(100f)
    assertEquals(100f, res100.achievedTotalKg, 0.01f)
    assertEquals(listOf(25f, 15f), res100.platesPerSide)
    assertEquals(0f, res100.remainderKg, 0.01f)

    val homeGym = GymProfile(
      id = "home",
      name = "Casa",
      barWeightKg = 10f,
      availablePlatesKg = listOf(10f, 5f, 2.5f),
      machineIncrementKg = 2.5f,
    )
    val res45 = PlateCalculator.calculateBarbell(45f, homeGym)
    assertEquals(45f, res45.achievedTotalKg, 0.01f)
    assertEquals(listOf(10f, 5f, 2.5f), res45.platesPerSide)

    assertEquals(47.5f, PlateCalculator.nearestMachineWeight(47f, 2.5f), 0.01f)
    assertEquals(50f, PlateCalculator.nearestMachineWeight(48f, 5f), 0.01f)
  }

  @Test
  fun progressionEngine_evaluatesLinearDoubleTripleGreyskullAndDeload() {
    val baseSession = WorkoutSession(
      id = 1,
      routineId = "r1",
      routineName = "Push",
      startedAt = 1000L,
      finishedAt = 2000L,
      sets = listOf(
        LoggedSet(exerciseId = "0001", setIndex = 0, weightKg = 60f, reps = 12),
        LoggedSet(exerciseId = "0001", setIndex = 1, weightKg = 60f, reps = 12),
        LoggedSet(exerciseId = "0001", setIndex = 2, weightKg = 60f, reps = 12),
      ),
    )

    // Double progression hits top of 8-12 -> +2.5kg and reset to 8 reps
    val doubleRes = ProgressionEngine.evaluate(
      rule = ProgressionRule(type = ProgressionRuleType.DOUBLE_PROGRESSION, stepKg = 2.5f, repsMin = 8, repsMax = 12),
      exerciseId = "0001",
      sessions = listOf(baseSession),
    )
    assertEquals(62.5f, doubleRes?.suggestedWeightKg)
    assertEquals(8, doubleRes?.suggestedReps)

    // Triple progression at 3 sets < setsMax(4) -> adds a 4th set before increasing load
    val tripleRes = ProgressionEngine.evaluate(
      rule = ProgressionRule(type = ProgressionRuleType.TRIPLE_PROGRESSION, stepKg = 2.5f, repsMin = 8, repsMax = 12, setsMin = 3, setsMax = 4),
      exerciseId = "0001",
      sessions = listOf(baseSession),
      plannedSetsCount = 3,
    )
    assertEquals(4, tripleRes?.suggestedSets)
    assertEquals(60f, tripleRes?.suggestedWeightKg)

    // Greyskull LP AMRAP >= repsMax -> double step (+5kg)
    val greyskullRes = ProgressionEngine.evaluate(
      rule = ProgressionRule(type = ProgressionRuleType.GREYSKULL_LP, stepKg = 2.5f, repsMin = 5, repsMax = 10),
      exerciseId = "0001",
      sessions = listOf(baseSession),
    )
    assertEquals(65f, greyskullRes?.suggestedWeightKg)

    // Stagnation across 3 consecutive identical sessions -> suggests -10% deload (54kg)
    val stagnantSessions = listOf(
      baseSession.copy(id = 1, startedAt = 1000L),
      baseSession.copy(id = 2, startedAt = 2000L),
      baseSession.copy(id = 3, startedAt = 3000L),
    )
    val deloadRes = ProgressionEngine.evaluate(
      rule = ProgressionRule(type = ProgressionRuleType.LINEAR, stepKg = 2.5f, repsMin = 8, stagnationSessions = 3),
      exerciseId = "0001",
      sessions = stagnantSessions,
    )
    assertTrue(deloadRes?.isDeloadSuggestion == true)
    assertEquals(54f, deloadRes?.suggestedWeightKg)
  }

  @Test
  fun analyticsEngine_computesMuscleMapHeatmapStructuralBalanceAndRelativeStrength() {
    val now = 1_750_000_000_000L
    val bench = Exercise(id = "bench", name = "Supino reto com barra", nameEn = "Barbell Bench Press", target = "pectorals", secondaryMuscles = listOf("triceps"))
    val row = Exercise(id = "row", name = "Remada curvada com barra", nameEn = "Barbell Bent Over Row", target = "upper back", secondaryMuscles = listOf("biceps"))
    val session = WorkoutSession(
      id = 1,
      routineId = "r1",
      routineName = "Upper",
      startedAt = now - 3_600_000L,
      finishedAt = now - 1_800_000L,
      sets = listOf(
        LoggedSet(exerciseId = "bench", setIndex = 0, weightKg = 100f, reps = 1, completedAt = now - 1_800_000L),
        LoggedSet(exerciseId = "row", setIndex = 0, weightKg = 95f, reps = 1, completedAt = now - 1_800_000L),
      ),
    )

    val snap = AnalyticsEngine.compute(
      sessions = listOf(session),
      exercises = listOf(bench, row),
      referenceBodyWeightKg = 80f,
      nowMillis = now,
      today = LocalDate.of(2026, 11, 28),
    )
    assertEquals(1, snap.totalSessions)
    assertEquals(2, snap.totalSets)
    assertEquals(195.0, snap.totalTonnageKg, 0.01)
    assertEquals(364, snap.heatmapDays.size)

    val chestEntry = snap.muscleEntries.first { it.muscle == AnatomicalMuscle.MID_LOWER_CHEST }
    assertEquals(1f, chestEntry.weeklySets, 0.01f)
    assertTrue(chestEntry.recoveryPct < 50)
    assertTrue(!chestEntry.isUntrained14d)

    val quadEntry = snap.muscleEntries.first { it.muscle == AnatomicalMuscle.QUADS }
    assertTrue(quadEntry.isUntrained14d)

    assertTrue(snap.structuralBalances.any { it.actualRatioPct == 95 && it.statusPt == "Equilibrado" })
    assertTrue(snap.relativeStrength.any { it.liftNamePt == "Supino Reto" && it.bodyWeightRatio == 1.25f })
  }
}
