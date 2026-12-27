package com.meutreino.data

import android.content.Context
import com.meutreino.ui.components.OfflineMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID

object OpenGymPlanParser {
  val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
    encodeDefaults = true
  }

  fun parsePlan(
    rawJson: String,
    aliases: Map<String, String> = emptyMap(),
  ): Pair<List<Routine>, List<Exercise>> {
    val dto = json.decodeFromString<OpenGymPlanDto>(rawJson)
    val weekdaysByRoutine = mutableMapOf<String, MutableList<Int>>()
    for ((dayStr, routineIds) in dto.week) {
      val day = dayStr.toIntOrNull() ?: continue
      val normalized = if (day == 0) 7 else day.coerceIn(1, 7)
      for (rid in routineIds) {
        weekdaysByRoutine.getOrPut(rid) { mutableListOf() }.add(normalized)
      }
    }

    val customExercises = dto.customEx.map { cx ->
      Exercise(
        id = cx.id,
        name = cx.name,
        bodyPart = cx.bodyPart,
        equipment = cx.equipment,
        target = cx.target,
        secondaryMuscles = cx.secondaryMuscles,
        isCustom = true,
      )
    }

    val routines = dto.routines.map { r ->
      val rid = r.id.ifBlank { "r_${UUID.randomUUID().toString().take(8)}" }
      Routine(
        id = rid,
        name = r.name.ifBlank { "Rotina" },
        emoji = r.emoji.orEmpty(),
        weekdays = weekdaysByRoutine[r.id]?.distinct()?.sorted().orEmpty(),
        exercises = r.ex.mapIndexed { idx, ex ->
          val canonicalId = aliases[ex.id] ?: ex.id
          val safeSets = ex.sets.coerceAtLeast(1)
          val safeReps = ex.reps.coerceAtLeast(1)
          RoutineExercise(
            routineId = rid,
            exerciseId = canonicalId,
            orderIndex = idx,
            sets = safeSets,
            reps = safeReps,
            repsMin = ex.repsMin,
            repsMax = ex.repsMax,
            restSec = ex.restSec.coerceIn(0, 900),
            lastToFailure = ex.lastToFailure,
            note = ex.note.orEmpty(),
            trackingMode = TrackingMode.REPS,
            secondaryUnit = "Kg",
            plannedSets = List(safeSets) { setIdx ->
              PlannedSet(
                reps = safeReps,
                value = null,
                setType = if (ex.lastToFailure && setIdx == safeSets - 1) SetType.FAILURE else SetType.NORMAL,
              )
            },
          )
        },
      )
    }
    return routines to customExercises
  }

  fun toOpenGymPlanJson(routines: List<Routine>, customExercises: List<Exercise>): String {
    val week = mutableMapOf<String, MutableList<String>>()
    for (r in routines) {
      for (day in r.weekdays) {
        week.getOrPut(day.toString()) { mutableListOf() }.add(r.id)
      }
    }
    val dto = OpenGymPlanDto(
      version = 1,
      exported = LocalDate.now().toString(),
      name = "MeuTreino",
      unit = "kg",
      week = week.toSortedMap(),
      routines = routines.map { r ->
        OpenGymRoutineDto(
          id = r.id,
          name = r.name,
          emoji = r.emoji.ifBlank { null },
          ex = r.exercises.sortedBy { it.orderIndex }.map { item ->
            val planned = item.effectivePlannedSets
            val firstRep = planned.firstOrNull()?.reps ?: item.reps
            OpenGymRoutineExDto(
              id = item.exerciseId,
              sets = planned.size,
              reps = firstRep,
              repsMin = item.repsMin,
              repsMax = item.repsMax,
              restSec = item.restSec,
              lastToFailure = planned.lastOrNull()?.setType == SetType.FAILURE || item.lastToFailure,
              note = item.note.ifBlank { null },
            )
          },
        )
      },
      customEx = customExercises.map { cx ->
        OpenGymCustomExDto(
          id = cx.id,
          name = cx.name,
          bodyPart = cx.bodyPart,
          equipment = cx.equipment,
          target = cx.target,
          secondaryMuscles = cx.secondaryMuscles,
        )
      },
    )
    return json.encodeToString(dto)
  }
}

class WorkoutRepository(private val context: Context) {
  private val db = WorkoutDatabase(context)

  @Volatile
  private var builtInExercises: List<Exercise> = emptyList()

  @Volatile
  private var aliases: Map<String, String> = emptyMap()

  @Volatile
  private var exerciseMap: Map<String, Exercise> = emptyMap()

  private val _isLoaded = MutableStateFlow(false)
  val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

  private val _exercises = MutableStateFlow<List<Exercise>>(emptyList())
  val exercises: StateFlow<List<Exercise>> = _exercises.asStateFlow()

  private val _routines = MutableStateFlow<List<Routine>>(emptyList())
  val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

  private val _sessions = MutableStateFlow<List<WorkoutSession>>(emptyList())
  val sessions: StateFlow<List<WorkoutSession>> = _sessions.asStateFlow()

  private val _preferences = MutableStateFlow(AppPreferences())
  val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

  private val _gymProfiles = MutableStateFlow<List<GymProfile>>(emptyList())
  val gymProfiles: StateFlow<List<GymProfile>> = _gymProfiles.asStateFlow()

  suspend fun initialize(): ActiveWorkoutState? = withContext(Dispatchers.IO) {
    if (!_isLoaded.value) {
      val catalogueJson = context.assets.open("exercises_catalogue.json").bufferedReader().use { it.readText() }
      val catalogue = OpenGymPlanParser.json.decodeFromString<ExerciseCatalogueFile>(catalogueJson)
      builtInExercises = catalogue.exercises
      aliases = catalogue.aliases
      refreshAllLocked()
      OfflineMediaManager.refreshStats(context)
      _isLoaded.value = true
    }
    loadActiveDraftLocked()
  }

  private fun loadActiveDraftLocked(): ActiveWorkoutState? {
    val raw = db.loadActiveDraft() ?: return null
    return runCatching {
      OpenGymPlanParser.json.decodeFromString<ActiveWorkoutState>(raw)
    }.onFailure {
      db.clearActiveDraft()
    }.getOrNull()
  }

  suspend fun saveActiveDraft(state: ActiveWorkoutState) = withContext(Dispatchers.IO) {
    runCatching {
      val encoded = OpenGymPlanParser.json.encodeToString(state)
      db.saveActiveDraft(encoded)
    }
  }

  suspend fun clearActiveDraft() = withContext(Dispatchers.IO) {
    runCatching { db.clearActiveDraft() }
  }

  private fun refreshAllLocked() {
    val overrides = db.getAllExerciseOverrides().associateBy { it.exerciseId }
    val custom = db.getAllCustomExercises()
    val merged = (custom + builtInExercises).map { ex ->
      val ov = overrides[ex.id]
      if (ov != null) {
        ex.copy(
          name = ov.name.ifBlank { ex.name },
          category = ov.category,
          primaryMusclesOverride = ov.primaryMuscles,
        )
      } else {
        ex
      }
    }
    exerciseMap = merged.associateBy { it.id }
    _exercises.value = merged
    _routines.value = db.getAllRoutines()
    _sessions.value = db.getAllSessions()
    _preferences.value = db.loadPreferences()
    _gymProfiles.value = db.getAllGymProfiles()
  }

  suspend fun savePreferences(prefs: AppPreferences) = withContext(Dispatchers.IO) {
    db.savePreferences(prefs)
    _preferences.value = prefs
  }

  suspend fun saveGymProfile(profile: GymProfile) = withContext(Dispatchers.IO) {
    db.upsertGymProfile(profile)
    _gymProfiles.value = db.getAllGymProfiles()
  }

  suspend fun deleteGymProfile(profileId: String) = withContext(Dispatchers.IO) {
    db.deleteGymProfile(profileId)
    _gymProfiles.value = db.getAllGymProfiles()
  }

  fun findExercise(rawId: String): Exercise? {
    val id = aliases[rawId] ?: rawId
    return exerciseMap[id]
  }

  fun resolveId(rawId: String): String = aliases[rawId] ?: rawId

  fun getLastSetsForExercise(exerciseId: String): List<LoggedSet> {
    val canonical = resolveId(exerciseId)
    for (session in _sessions.value) {
      val matches = session.sets.filter { resolveId(it.exerciseId) == canonical }
      if (matches.isNotEmpty()) return matches.sortedBy { it.setIndex }
    }
    return emptyList()
  }

  suspend fun saveRoutine(routine: Routine) = withContext(Dispatchers.IO) {
    db.saveRoutine(routine)
    refreshAllLocked()
  }

  suspend fun deleteRoutine(routineId: String) = withContext(Dispatchers.IO) {
    db.deleteRoutine(routineId)
    refreshAllLocked()
  }

  suspend fun saveExerciseOverride(override: ExerciseOverride) = withContext(Dispatchers.IO) {
    db.upsertExerciseOverride(override)
    refreshAllLocked()
  }

  suspend fun createCustomExercise(
    name: String,
    target: String,
    equipment: String,
    notes: String,
    mediaUri: String = "",
  ): Exercise = withContext(Dispatchers.IO) {
    val ex = Exercise(
      id = "custom_${UUID.randomUUID().toString().take(8)}",
      name = name.trim(),
      bodyPart = target,
      equipment = equipment.trim().ifBlank { "livre" },
      target = target,
      instructions = if (notes.isBlank()) emptyList() else listOf(notes.trim()),
      isCustom = true,
      mediaUri = mediaUri,
    )
    db.upsertCustomExercise(ex)
    refreshAllLocked()
    ex
  }

  suspend fun applyStarterRoutines(newRoutines: List<Routine>, replaceExisting: Boolean) = withContext(Dispatchers.IO) {
    if (replaceExisting) {
      db.replaceAllRoutines(newRoutines)
    } else {
      newRoutines.forEach { db.saveRoutine(it) }
    }
    refreshAllLocked()
  }

  suspend fun saveCompletedSession(session: WorkoutSession): Long = withContext(Dispatchers.IO) {
    val id = db.insertSession(session)
    db.clearActiveDraft()
    refreshAllLocked()
    id
  }

  suspend fun insertManualSession(session: WorkoutSession): Long = withContext(Dispatchers.IO) {
    val id = db.insertSession(session)
    refreshAllLocked()
    id
  }

  suspend fun updateSession(session: WorkoutSession) = withContext(Dispatchers.IO) {
    db.updateSession(session)
    refreshAllLocked()
  }

  suspend fun deleteSession(sessionId: Long) = withContext(Dispatchers.IO) {
    db.deleteSession(sessionId)
    refreshAllLocked()
  }

  suspend fun importOpenGymPlan(rawJson: String, replaceExisting: Boolean): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        val (parsedRoutines, customEx) = OpenGymPlanParser.parsePlan(rawJson, aliases)
        require(parsedRoutines.isNotEmpty()) { "Nenhuma rotina encontrada no JSON." }
        customEx.forEach { db.upsertCustomExercise(it) }
        if (replaceExisting) {
          db.replaceAllRoutines(parsedRoutines)
        } else {
          val existingIds = db.getAllRoutines().map { it.id }.toMutableSet()
          for (r in parsedRoutines) {
            val safeId = if (r.id in existingIds) "${r.id}_${UUID.randomUUID().toString().take(4)}" else r.id
            existingIds.add(safeId)
            db.saveRoutine(r.copy(id = safeId, exercises = r.exercises.map { it.copy(routineId = safeId) }))
          }
        }
        refreshAllLocked()
        parsedRoutines.size
      }
    }

  suspend fun exportOpenGymPlanJson(): String = withContext(Dispatchers.IO) {
    OpenGymPlanParser.toOpenGymPlanJson(_routines.value, db.getAllCustomExercises())
  }

  suspend fun exportFullBackupJson(): String = withContext(Dispatchers.IO) {
    val dto = AppBackupDto(
      version = 4,
      exportedAt = System.currentTimeMillis(),
      customExercises = db.getAllCustomExercises(),
      exerciseOverrides = db.getAllExerciseOverrides(),
      routines = _routines.value,
      sessions = _sessions.value,
      preferences = _preferences.value,
      gymProfiles = _gymProfiles.value,
    )
    OpenGymPlanParser.json.encodeToString(dto)
  }

  suspend fun importFullBackupJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val backup = OpenGymPlanParser.json.decodeFromString<AppBackupDto>(rawJson)
      require(backup.format == "meutreino_backup") { "Arquivo não é um backup válido do MeuTreino." }
      db.restoreFullBackup(backup)
      refreshAllLocked()
      "${backup.routines.size} rotinas e ${backup.sessions.size} treinos restaurados"
    }
  }
}
