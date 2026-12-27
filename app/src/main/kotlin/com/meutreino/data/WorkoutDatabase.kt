package com.meutreino.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import kotlinx.serialization.encodeToString

class WorkoutDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

  override fun onConfigure(db: SQLiteDatabase) {
    super.onConfigure(db)
    db.setForeignKeyConstraintsEnabled(true)
  }

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL(
      """
      CREATE TABLE custom_exercises (
        id TEXT PRIMARY KEY,
        name TEXT NOT NULL,
        body_part TEXT NOT NULL,
        equipment TEXT NOT NULL,
        target TEXT NOT NULL,
        secondary_muscles TEXT NOT NULL,
        instructions TEXT NOT NULL,
        media_uri TEXT NOT NULL DEFAULT ''
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE exercise_overrides (
        exercise_id TEXT PRIMARY KEY,
        name TEXT NOT NULL,
        category TEXT NOT NULL,
        primary_muscles TEXT NOT NULL
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE routines (
        id TEXT PRIMARY KEY,
        name TEXT NOT NULL,
        emoji TEXT NOT NULL,
        weekdays TEXT NOT NULL,
        sort_order INTEGER NOT NULL DEFAULT 0,
        is_deload INTEGER NOT NULL DEFAULT 0,
        rotation_order INTEGER NOT NULL DEFAULT 0
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE routine_exercises (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        routine_id TEXT NOT NULL REFERENCES routines(id) ON DELETE CASCADE,
        exercise_id TEXT NOT NULL,
        order_index INTEGER NOT NULL,
        sets INTEGER NOT NULL,
        reps INTEGER NOT NULL,
        reps_min INTEGER,
        reps_max INTEGER,
        rest_sec INTEGER NOT NULL,
        last_to_failure INTEGER NOT NULL DEFAULT 0,
        note TEXT NOT NULL DEFAULT '',
        tracking_mode TEXT NOT NULL DEFAULT 'REPS',
        secondary_unit TEXT NOT NULL DEFAULT 'Kg',
        planned_sets_json TEXT NOT NULL DEFAULT '',
        backup_exercise_id TEXT,
        superset_group_id TEXT,
        is_unilateral INTEGER NOT NULL DEFAULT 0,
        is_bodyweight_weighted INTEGER NOT NULL DEFAULT 0,
        progression_rule_json TEXT NOT NULL DEFAULT ''
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE workout_sessions (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        routine_id TEXT NOT NULL,
        routine_name TEXT NOT NULL,
        started_at INTEGER NOT NULL,
        finished_at INTEGER NOT NULL
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE logged_sets (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        session_id INTEGER NOT NULL REFERENCES workout_sessions(id) ON DELETE CASCADE,
        exercise_id TEXT NOT NULL,
        set_index INTEGER NOT NULL,
        weight_kg REAL NOT NULL,
        reps INTEGER NOT NULL,
        to_failure INTEGER NOT NULL DEFAULT 0,
        set_type TEXT NOT NULL DEFAULT 'NORMAL',
        completed_at INTEGER NOT NULL,
        rir INTEGER,
        rpe REAL,
        is_unilateral INTEGER NOT NULL DEFAULT 0,
        extra_weight_kg REAL
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE active_draft (
        id INTEGER PRIMARY KEY CHECK (id = 1),
        payload_json TEXT NOT NULL,
        updated_at INTEGER NOT NULL
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE app_prefs (
        key TEXT PRIMARY KEY,
        value TEXT NOT NULL
      )
      """.trimIndent()
    )

    db.execSQL(
      """
      CREATE TABLE gym_profiles (
        id TEXT PRIMARY KEY,
        payload_json TEXT NOT NULL
      )
      """.trimIndent()
    )

    db.execSQL("CREATE INDEX idx_re_routine ON routine_exercises(routine_id, order_index)")
    db.execSQL("CREATE INDEX idx_ls_session ON logged_sets(session_id)")
    db.execSQL("CREATE INDEX idx_ls_exercise ON logged_sets(exercise_id, completed_at)")
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    if (oldVersion < 2) {
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS exercise_overrides (
          exercise_id TEXT PRIMARY KEY,
          name TEXT NOT NULL,
          category TEXT NOT NULL,
          primary_muscles TEXT NOT NULL
        )
        """.trimIndent()
      )
      addColumnIfMissing(db, "routine_exercises", "tracking_mode", "TEXT NOT NULL DEFAULT 'REPS'")
      addColumnIfMissing(db, "routine_exercises", "secondary_unit", "TEXT NOT NULL DEFAULT 'Kg'")
      addColumnIfMissing(db, "routine_exercises", "planned_sets_json", "TEXT NOT NULL DEFAULT ''")
    }
    if (oldVersion < 3) {
      addColumnIfMissing(db, "logged_sets", "set_type", "TEXT NOT NULL DEFAULT 'NORMAL'")
      db.execSQL("UPDATE logged_sets SET set_type = 'FAILURE' WHERE to_failure = 1 AND set_type = 'NORMAL'")
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS active_draft (
          id INTEGER PRIMARY KEY CHECK (id = 1),
          payload_json TEXT NOT NULL,
          updated_at INTEGER NOT NULL
        )
        """.trimIndent()
      )
    }
    if (oldVersion < 4) {
      addColumnIfMissing(db, "custom_exercises", "media_uri", "TEXT NOT NULL DEFAULT ''")
      addColumnIfMissing(db, "routines", "is_deload", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing(db, "routines", "rotation_order", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing(db, "routine_exercises", "backup_exercise_id", "TEXT")
      addColumnIfMissing(db, "routine_exercises", "superset_group_id", "TEXT")
      addColumnIfMissing(db, "routine_exercises", "is_unilateral", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing(db, "routine_exercises", "is_bodyweight_weighted", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing(db, "routine_exercises", "progression_rule_json", "TEXT NOT NULL DEFAULT ''")
      addColumnIfMissing(db, "logged_sets", "rir", "INTEGER")
      addColumnIfMissing(db, "logged_sets", "rpe", "REAL")
      addColumnIfMissing(db, "logged_sets", "is_unilateral", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing(db, "logged_sets", "extra_weight_kg", "REAL")
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS app_prefs (
          key TEXT PRIMARY KEY,
          value TEXT NOT NULL
        )
        """.trimIndent()
      )
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS gym_profiles (
          id TEXT PRIMARY KEY,
          payload_json TEXT NOT NULL
        )
        """.trimIndent()
      )
    }
  }

  private fun addColumnIfMissing(db: SQLiteDatabase, table: String, column: String, definition: String) {
    val exists = db.rawQuery("PRAGMA table_info($table)", null).use { c ->
      var found = false
      while (c.moveToNext()) {
        if (c.getString(1) == column) {
          found = true
          break
        }
      }
      found
    }
    if (!exists) {
      db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
    }
  }

  // --- Active Workout Draft (crash/process-death safe) ---

  fun saveActiveDraft(payloadJson: String) {
    val cv = ContentValues().apply {
      put("id", 1)
      put("payload_json", payloadJson)
      put("updated_at", System.currentTimeMillis())
    }
    writableDatabase.insertWithOnConflict("active_draft", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  fun loadActiveDraft(): String? {
    return readableDatabase.rawQuery("SELECT payload_json FROM active_draft WHERE id = 1", null).use { c ->
      if (c.moveToFirst()) c.getString(0) else null
    }
  }

  fun clearActiveDraft() {
    writableDatabase.delete("active_draft", "id = 1", null)
  }

  // --- Preferences & Gym Profiles ---

  fun loadPreferences(): AppPreferences {
    val raw = readableDatabase.rawQuery("SELECT value FROM app_prefs WHERE key = ?", arrayOf(PREFS_KEY)).use { c ->
      if (c.moveToFirst()) c.getString(0) else null
    } ?: return AppPreferences()
    return runCatching { OpenGymPlanParser.json.decodeFromString<AppPreferences>(raw) }
      .getOrDefault(AppPreferences())
  }

  fun savePreferences(prefs: AppPreferences) {
    val cv = ContentValues().apply {
      put("key", PREFS_KEY)
      put("value", OpenGymPlanParser.json.encodeToString(prefs))
    }
    writableDatabase.insertWithOnConflict("app_prefs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  fun getAllGymProfiles(): List<GymProfile> {
    val list = mutableListOf<GymProfile>()
    readableDatabase.rawQuery("SELECT payload_json FROM gym_profiles ORDER BY id ASC", null).use { c ->
      while (c.moveToNext()) {
        runCatching { OpenGymPlanParser.json.decodeFromString<GymProfile>(c.getString(0)) }
          .getOrNull()
          ?.let { list.add(it) }
      }
    }
    return list
  }

  fun upsertGymProfile(profile: GymProfile) {
    val cv = ContentValues().apply {
      put("id", profile.id)
      put("payload_json", OpenGymPlanParser.json.encodeToString(profile))
    }
    writableDatabase.insertWithOnConflict("gym_profiles", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  fun deleteGymProfile(profileId: String) {
    writableDatabase.delete("gym_profiles", "id = ?", arrayOf(profileId))
  }

  // --- Custom Exercises & Overrides ---

  fun getAllCustomExercises(): List<Exercise> {
    val list = mutableListOf<Exercise>()
    readableDatabase.rawQuery(
      "SELECT id, name, body_part, equipment, target, secondary_muscles, instructions, media_uri FROM custom_exercises ORDER BY name ASC",
      null
    ).use { c ->
      while (c.moveToNext()) {
        list.add(
          Exercise(
            id = c.getString(0),
            name = c.getString(1),
            bodyPart = c.getString(2),
            equipment = c.getString(3),
            target = c.getString(4),
            secondaryMuscles = c.getString(5).split("|").filter { it.isNotBlank() },
            instructions = c.getString(6).split("\n").filter { it.isNotBlank() },
            isCustom = true,
            mediaUri = c.getString(7).orEmpty(),
          )
        )
      }
    }
    return list
  }

  fun upsertCustomExercise(ex: Exercise) {
    val cv = ContentValues().apply {
      put("id", ex.id)
      put("name", ex.name)
      put("body_part", ex.bodyPart)
      put("equipment", ex.equipment)
      put("target", ex.target)
      put("secondary_muscles", ex.secondaryMuscles.joinToString("|"))
      put("instructions", ex.instructions.joinToString("\n"))
      put("media_uri", ex.mediaUri)
    }
    writableDatabase.insertWithOnConflict("custom_exercises", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  fun getAllExerciseOverrides(): List<ExerciseOverride> {
    val list = mutableListOf<ExerciseOverride>()
    readableDatabase.rawQuery(
      "SELECT exercise_id, name, category, primary_muscles FROM exercise_overrides",
      null
    ).use { c ->
      while (c.moveToNext()) {
        val cat = runCatching { ExerciseCategory.valueOf(c.getString(2)) }.getOrDefault(ExerciseCategory.STRENGTH)
        val muscles = c.getString(3).split(",").filter { it.isNotBlank() }
        list.add(
          ExerciseOverride(
            exerciseId = c.getString(0),
            name = c.getString(1),
            category = cat,
            primaryMuscles = muscles,
          )
        )
      }
    }
    return list
  }

  fun upsertExerciseOverride(override: ExerciseOverride) {
    val cv = ContentValues().apply {
      put("exercise_id", override.exerciseId)
      put("name", override.name)
      put("category", override.category.name)
      put("primary_muscles", override.primaryMuscles.distinct().joinToString(","))
    }
    writableDatabase.insertWithOnConflict("exercise_overrides", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  // --- Routines ---

  fun getAllRoutines(): List<Routine> {
    val routines = mutableListOf<Routine>()
    val exercisesByRoutine = mutableMapOf<String, MutableList<RoutineExercise>>()

    readableDatabase.rawQuery(
      """
      SELECT id, routine_id, exercise_id, order_index, sets, reps, reps_min, reps_max,
             rest_sec, last_to_failure, note, tracking_mode, secondary_unit, planned_sets_json,
             backup_exercise_id, superset_group_id, is_unilateral, is_bodyweight_weighted, progression_rule_json
      FROM routine_exercises
      ORDER BY routine_id ASC, order_index ASC
      """.trimIndent(),
      null
    ).use { c ->
      while (c.moveToNext()) {
        val routineId = c.getString(1)
        val mode = runCatching { TrackingMode.valueOf(c.getString(11)) }.getOrDefault(TrackingMode.REPS)
        val unit = c.getString(12).ifBlank { if (mode == TrackingMode.TIME) "Km" else "Kg" }
        val plannedRaw = c.getString(13)
        val planned = if (plannedRaw.isNotBlank()) {
          runCatching { OpenGymPlanParser.json.decodeFromString<List<PlannedSet>>(plannedRaw) }.getOrDefault(emptyList())
        } else {
          emptyList()
        }
        exercisesByRoutine.getOrPut(routineId) { mutableListOf() }.add(
          RoutineExercise(
            id = c.getLong(0),
            routineId = routineId,
            exerciseId = c.getString(2),
            orderIndex = c.getInt(3),
            sets = c.getInt(4),
            reps = c.getInt(5),
            repsMin = if (c.isNull(6)) null else c.getInt(6),
            repsMax = if (c.isNull(7)) null else c.getInt(7),
            restSec = c.getInt(8),
            lastToFailure = c.getInt(9) == 1,
            note = c.getString(10),
            trackingMode = mode,
            secondaryUnit = unit,
            plannedSets = planned,
            backupExerciseId = if (c.isNull(14)) null else c.getString(14)?.ifBlank { null },
            supersetGroupId = if (c.isNull(15)) null else c.getString(15)?.ifBlank { null },
            isUnilateral = c.getInt(16) == 1,
            isBodyweightWeighted = c.getInt(17) == 1,
            progressionRuleJson = c.getString(18).orEmpty(),
          )
        )
      }
    }

    readableDatabase.rawQuery(
      "SELECT id, name, emoji, weekdays, is_deload, rotation_order FROM routines ORDER BY sort_order ASC, id ASC",
      null
    ).use { c ->
      while (c.moveToNext()) {
        val id = c.getString(0)
        val weekdays = c.getString(3).split(",").mapNotNull { it.trim().toIntOrNull() }.sorted()
        routines.add(
          Routine(
            id = id,
            name = c.getString(1),
            emoji = c.getString(2),
            weekdays = weekdays,
            exercises = exercisesByRoutine[id].orEmpty(),
            isDeload = c.getInt(4) == 1,
            rotationOrder = c.getInt(5),
          )
        )
      }
    }
    return routines
  }

  private fun insertRoutineExerciseRow(db: SQLiteDatabase, routineId: String, index: Int, item: RoutineExercise) {
    val plannedJson = if (item.plannedSets.isNotEmpty()) {
      OpenGymPlanParser.json.encodeToString(item.plannedSets)
    } else {
      ""
    }
    val ecv = ContentValues().apply {
      put("routine_id", routineId)
      put("exercise_id", item.exerciseId)
      put("order_index", index)
      put("sets", item.setsCount)
      put("reps", item.reps)
      if (item.repsMin != null) put("reps_min", item.repsMin) else putNull("reps_min")
      if (item.repsMax != null) put("reps_max", item.repsMax) else putNull("reps_max")
      put("rest_sec", item.restSec.coerceIn(0, 900))
      put("last_to_failure", if (item.lastToFailure) 1 else 0)
      put("note", item.note)
      put("tracking_mode", item.trackingMode.name)
      put("secondary_unit", item.secondaryUnit)
      put("planned_sets_json", plannedJson)
      if (!item.backupExerciseId.isNullOrBlank()) put("backup_exercise_id", item.backupExerciseId) else putNull("backup_exercise_id")
      if (!item.supersetGroupId.isNullOrBlank()) put("superset_group_id", item.supersetGroupId) else putNull("superset_group_id")
      put("is_unilateral", if (item.isUnilateral) 1 else 0)
      put("is_bodyweight_weighted", if (item.isBodyweightWeighted) 1 else 0)
      put("progression_rule_json", item.progressionRuleJson)
    }
    db.insert("routine_exercises", null, ecv)
  }

  fun saveRoutine(routine: Routine, sortOrder: Int? = null) {
    writableDatabase.transaction {
      val order = sortOrder ?: run {
        var existing = -1
        rawQuery("SELECT sort_order FROM routines WHERE id = ?", arrayOf(routine.id)).use { c ->
          if (c.moveToFirst()) existing = c.getInt(0)
        }
        if (existing >= 0) existing else {
          rawQuery("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM routines", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
          }
        }
      }

      val cv = ContentValues().apply {
        put("id", routine.id)
        put("name", routine.name)
        put("emoji", routine.emoji)
        put("weekdays", routine.weekdays.distinct().sorted().joinToString(","))
        put("sort_order", order)
        put("is_deload", if (routine.isDeload) 1 else 0)
        put("rotation_order", routine.rotationOrder)
      }
      insertWithOnConflict("routines", null, cv, SQLiteDatabase.CONFLICT_REPLACE)

      delete("routine_exercises", "routine_id = ?", arrayOf(routine.id))
      routine.exercises.forEachIndexed { index, item ->
        insertRoutineExerciseRow(this, routine.id, index, item)
      }
    }
  }

  fun replaceAllRoutines(routines: List<Routine>) {
    writableDatabase.transaction {
      delete("routines", null, null)
      routines.forEachIndexed { idx, r ->
        val cv = ContentValues().apply {
          put("id", r.id)
          put("name", r.name)
          put("emoji", r.emoji)
          put("weekdays", r.weekdays.distinct().sorted().joinToString(","))
          put("sort_order", idx)
          put("is_deload", if (r.isDeload) 1 else 0)
          put("rotation_order", if (r.rotationOrder > 0) r.rotationOrder else idx)
        }
        insert("routines", null, cv)
        r.exercises.forEachIndexed { eIdx, item ->
          insertRoutineExerciseRow(this, r.id, eIdx, item)
        }
      }
    }
  }

  fun deleteRoutine(routineId: String) {
    writableDatabase.delete("routines", "id = ?", arrayOf(routineId))
  }

  // --- Sessions ---

  fun insertSession(session: WorkoutSession): Long {
    var sessionId = 0L
    writableDatabase.transaction {
      val scv = ContentValues().apply {
        put("routine_id", session.routineId)
        put("routine_name", session.routineName)
        put("started_at", session.startedAt)
        put("finished_at", session.finishedAt)
      }
      sessionId = insert("workout_sessions", null, scv)
      for (set in session.sets) {
        val lcv = ContentValues().apply {
          put("session_id", sessionId)
          put("exercise_id", set.exerciseId)
          put("set_index", set.setIndex)
          put("weight_kg", set.weightKg)
          put("reps", set.reps)
          put("to_failure", if (set.setType == SetType.FAILURE || set.toFailure) 1 else 0)
          put("set_type", set.setType.name)
          put("completed_at", set.completedAt)
          if (set.rir != null) put("rir", set.rir) else putNull("rir")
          if (set.rpe != null) put("rpe", set.rpe) else putNull("rpe")
          put("is_unilateral", if (set.isUnilateral) 1 else 0)
          if (set.extraWeightKg != null) put("extra_weight_kg", set.extraWeightKg) else putNull("extra_weight_kg")
        }
        insert("logged_sets", null, lcv)
      }
    }
    return sessionId
  }

  fun updateSession(session: WorkoutSession) {
    writableDatabase.transaction {
      val scv = ContentValues().apply {
        put("routine_id", session.routineId)
        put("routine_name", session.routineName)
        put("started_at", session.startedAt)
        put("finished_at", session.finishedAt)
      }
      update("workout_sessions", scv, "id = ?", arrayOf(session.id.toString()))
      delete("logged_sets", "session_id = ?", arrayOf(session.id.toString()))
      for (set in session.sets) {
        val lcv = ContentValues().apply {
          put("session_id", session.id)
          put("exercise_id", set.exerciseId)
          put("set_index", set.setIndex)
          put("weight_kg", set.weightKg)
          put("reps", set.reps)
          put("to_failure", if (set.setType == SetType.FAILURE || set.toFailure) 1 else 0)
          put("set_type", set.setType.name)
          put("completed_at", set.completedAt)
          if (set.rir != null) put("rir", set.rir) else putNull("rir")
          if (set.rpe != null) put("rpe", set.rpe) else putNull("rpe")
          put("is_unilateral", if (set.isUnilateral) 1 else 0)
          if (set.extraWeightKg != null) put("extra_weight_kg", set.extraWeightKg) else putNull("extra_weight_kg")
        }
        insert("logged_sets", null, lcv)
      }
    }
  }

  fun deleteSession(sessionId: Long) {
    writableDatabase.delete("workout_sessions", "id = ?", arrayOf(sessionId.toString()))
  }

  fun getAllSessions(): List<WorkoutSession> {
    val setsBySession = mutableMapOf<Long, MutableList<LoggedSet>>()
    readableDatabase.rawQuery(
      """
      SELECT id, session_id, exercise_id, set_index, weight_kg, reps, to_failure, set_type, completed_at,
             rir, rpe, is_unilateral, extra_weight_kg
      FROM logged_sets
      ORDER BY session_id DESC, id ASC
      """.trimIndent(),
      null
    ).use { c ->
      while (c.moveToNext()) {
        val sessionId = c.getLong(1)
        val toFailure = c.getInt(6) == 1
        val setType = runCatching { SetType.valueOf(c.getString(7)) }
          .getOrDefault(if (toFailure) SetType.FAILURE else SetType.NORMAL)
        setsBySession.getOrPut(sessionId) { mutableListOf() }.add(
          LoggedSet(
            id = c.getLong(0),
            sessionId = sessionId,
            exerciseId = c.getString(2),
            setIndex = c.getInt(3),
            weightKg = c.getFloat(4),
            reps = c.getInt(5),
            toFailure = toFailure || setType == SetType.FAILURE,
            setType = setType,
            completedAt = c.getLong(8),
            rir = if (c.isNull(9)) null else c.getInt(9),
            rpe = if (c.isNull(10)) null else c.getFloat(10),
            isUnilateral = c.getInt(11) == 1,
            extraWeightKg = if (c.isNull(12)) null else c.getFloat(12),
          )
        )
      }
    }

    val sessions = mutableListOf<WorkoutSession>()
    readableDatabase.rawQuery(
      "SELECT id, routine_id, routine_name, started_at, finished_at FROM workout_sessions ORDER BY started_at DESC",
      null
    ).use { c ->
      while (c.moveToNext()) {
        val id = c.getLong(0)
        sessions.add(
          WorkoutSession(
            id = id,
            routineId = c.getString(1),
            routineName = c.getString(2),
            startedAt = c.getLong(3),
            finishedAt = c.getLong(4),
            sets = setsBySession[id].orEmpty(),
          )
        )
      }
    }
    return sessions
  }

  fun restoreFullBackup(backup: AppBackupDto) {
    writableDatabase.transaction {
      delete("logged_sets", null, null)
      delete("workout_sessions", null, null)
      delete("routine_exercises", null, null)
      delete("routines", null, null)
      delete("custom_exercises", null, null)
      delete("exercise_overrides", null, null)
      delete("active_draft", null, null)
      delete("gym_profiles", null, null)

      val prefCv = ContentValues().apply {
        put("key", PREFS_KEY)
        put("value", OpenGymPlanParser.json.encodeToString(backup.preferences))
      }
      insertWithOnConflict("app_prefs", null, prefCv, SQLiteDatabase.CONFLICT_REPLACE)

      for (profile in backup.gymProfiles) {
        val gcv = ContentValues().apply {
          put("id", profile.id)
          put("payload_json", OpenGymPlanParser.json.encodeToString(profile))
        }
        insertWithOnConflict("gym_profiles", null, gcv, SQLiteDatabase.CONFLICT_REPLACE)
      }

      for (ex in backup.customExercises) {
        val cv = ContentValues().apply {
          put("id", ex.id)
          put("name", ex.name)
          put("body_part", ex.bodyPart)
          put("equipment", ex.equipment)
          put("target", ex.target)
          put("secondary_muscles", ex.secondaryMuscles.joinToString("|"))
          put("instructions", ex.instructions.joinToString("\n"))
          put("media_uri", ex.mediaUri)
        }
        insert("custom_exercises", null, cv)
      }

      for (ov in backup.exerciseOverrides) {
        val cv = ContentValues().apply {
          put("exercise_id", ov.exerciseId)
          put("name", ov.name)
          put("category", ov.category.name)
          put("primary_muscles", ov.primaryMuscles.distinct().joinToString(","))
        }
        insert("exercise_overrides", null, cv)
      }

      backup.routines.forEachIndexed { idx, r ->
        val cv = ContentValues().apply {
          put("id", r.id)
          put("name", r.name)
          put("emoji", r.emoji)
          put("weekdays", r.weekdays.distinct().sorted().joinToString(","))
          put("sort_order", idx)
          put("is_deload", if (r.isDeload) 1 else 0)
          put("rotation_order", if (r.rotationOrder > 0) r.rotationOrder else idx)
        }
        insert("routines", null, cv)
        r.exercises.forEachIndexed { eIdx, item ->
          insertRoutineExerciseRow(this, r.id, eIdx, item)
        }
      }

      for (session in backup.sessions) {
        val scv = ContentValues().apply {
          put("routine_id", session.routineId)
          put("routine_name", session.routineName)
          put("started_at", session.startedAt)
          put("finished_at", session.finishedAt)
        }
        val newId = insert("workout_sessions", null, scv)
        for (set in session.sets) {
          val lcv = ContentValues().apply {
            put("session_id", newId)
            put("exercise_id", set.exerciseId)
            put("set_index", set.setIndex)
            put("weight_kg", set.weightKg)
            put("reps", set.reps)
            put("to_failure", if (set.setType == SetType.FAILURE || set.toFailure) 1 else 0)
            put("set_type", set.setType.name)
            put("completed_at", set.completedAt)
            if (set.rir != null) put("rir", set.rir) else putNull("rir")
            if (set.rpe != null) put("rpe", set.rpe) else putNull("rpe")
            put("is_unilateral", if (set.isUnilateral) 1 else 0)
            if (set.extraWeightKg != null) put("extra_weight_kg", set.extraWeightKg) else putNull("extra_weight_kg")
          }
          insert("logged_sets", null, lcv)
        }
      }
    }
  }

  companion object {
    private const val DB_NAME = "meutreino.db"
    private const val DB_VERSION = 4
    private const val PREFS_KEY = "app_preferences"
  }
}
