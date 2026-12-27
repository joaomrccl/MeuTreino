package com.meutreino.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.meutreino.data.ActiveExerciseState
import com.meutreino.data.ActiveSetState
import com.meutreino.data.ActiveWorkoutState
import com.meutreino.data.AppPreferences
import com.meutreino.data.Exercise
import com.meutreino.data.ExerciseHistoryPoint
import com.meutreino.data.ExerciseOverride
import com.meutreino.data.GymProfile
import com.meutreino.data.LoggedSet
import com.meutreino.data.PlannedSet
import com.meutreino.data.ProgressionSuggestion
import com.meutreino.data.Routine
import com.meutreino.data.RoutineExercise
import com.meutreino.data.SetType
import com.meutreino.data.StarterTemplate
import com.meutreino.data.TrackingMode
import com.meutreino.data.WorkoutMath
import com.meutreino.data.WorkoutRepository
import com.meutreino.data.WorkoutSession
import com.meutreino.timer.RestTimerController
import com.meutreino.timer.RestTimerUiState
import com.meutreino.ui.components.OfflineMediaManager
import com.meutreino.ui.components.OfflineMediaStats
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class MeuTreinoViewModel(application: Application) : AndroidViewModel(application) {
  private val repo = WorkoutRepository(application.applicationContext)

  val isLoaded: StateFlow<Boolean> = repo.isLoaded
  val exercises: StateFlow<List<Exercise>> = repo.exercises
  val routines: StateFlow<List<Routine>> = repo.routines
  val sessions: StateFlow<List<WorkoutSession>> = repo.sessions
  val preferences: StateFlow<AppPreferences> = repo.preferences
  val gymProfiles: StateFlow<List<GymProfile>> = repo.gymProfiles
  val timerState: StateFlow<RestTimerUiState> = RestTimerController.state

  private val _activeWorkout = MutableStateFlow<ActiveWorkoutState?>(null)
  val activeWorkout: StateFlow<ActiveWorkoutState?> = _activeWorkout.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _offlineMediaStats = MutableStateFlow(OfflineMediaStats())
  val offlineMediaStats: StateFlow<OfflineMediaStats> = _offlineMediaStats.asStateFlow()

  private val _mediaDownloadProgress = MutableStateFlow<Pair<Int, Int>?>(null)
  val mediaDownloadProgress: StateFlow<Pair<Int, Int>?> = _mediaDownloadProgress.asStateFlow()

  private var draftSaveJob: Job? = null
  private var mediaDownloadJob: Job? = null

  init {
    viewModelScope.launch {
      val restoredDraft = repo.initialize()
      if (restoredDraft != null && _activeWorkout.value == null) {
        _activeWorkout.value = restoredDraft
      }
      _offlineMediaStats.value = OfflineMediaManager.refreshStats(getApplication())
    }
  }

  fun setRotationMode(enabled: Boolean) {
    val updated = preferences.value.copy(rotationMode = enabled)
    viewModelScope.launch { repo.savePreferences(updated) }
  }

  fun setKeepScreenOn(enabled: Boolean) {
    val updated = preferences.value.copy(keepScreenOn = enabled)
    viewModelScope.launch { repo.savePreferences(updated) }
  }

  fun setRestVisualFlash(enabled: Boolean) {
    val updated = preferences.value.copy(restVisualFlash = enabled)
    viewModelScope.launch { repo.savePreferences(updated) }
  }

  fun setShowEffortColumn(enabled: Boolean) {
    val updated = preferences.value.copy(showEffortColumn = enabled)
    viewModelScope.launch { repo.savePreferences(updated) }
  }

  fun setUseRpeScale(enabled: Boolean) {
    val updated = preferences.value.copy(useRpeScale = enabled)
    viewModelScope.launch { repo.savePreferences(updated) }
  }

  fun setActiveGymProfile(profileId: String?) {
    val updated = preferences.value.copy(activeGymProfileId = profileId)
    viewModelScope.launch { repo.savePreferences(updated) }
  }

  fun setReferenceBodyWeight(weightKg: Float?) {
    val updated = preferences.value.copy(referenceBodyWeightKg = weightKg?.takeIf { it in 25f..300f })
    viewModelScope.launch { repo.savePreferences(updated) }
  }

  fun updateSessionRetroactively(session: WorkoutSession) {
    viewModelScope.launch {
      repo.updateSession(session)
      _statusMessage.value = "Sessão atualizada e PRs recalculados."
    }
  }

  fun logManualSession(session: WorkoutSession) {
    viewModelScope.launch {
      repo.insertManualSession(session)
      _statusMessage.value = "Treino manual registrado."
    }
  }

  fun deleteSession(sessionId: Long) {
    viewModelScope.launch {
      repo.deleteSession(sessionId)
      _statusMessage.value = "Sessão removida do histórico."
    }
  }

  fun applyProgressionSuggestion(exerciseIndex: Int, suggestion: ProgressionSuggestion) {
    _activeWorkout.update { state ->
      state ?: return@update null
      if (exerciseIndex !in state.exercises.indices) return@update state
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex) ex
          else {
            val weightText = suggestion.suggestedWeightKg?.let { WorkoutMath.formatWeight(it) }
            val primaryText = when {
              suggestion.suggestedDurationSec != null -> WorkoutMath.formatSeconds(suggestion.suggestedDurationSec)
              suggestion.suggestedReps != null -> suggestion.suggestedReps.toString()
              else -> null
            }
            var updatedSets = ex.sets.map { s ->
              if (s.setType == SetType.WARMUP || s.completed) s
              else s.copy(
                secondaryText = weightText ?: s.secondaryText,
                primaryText = primaryText ?: s.primaryText,
              )
            }
            val desiredSets = suggestion.suggestedSets
            if (desiredSets != null && desiredSets > updatedSets.size && desiredSets <= 10) {
              val template = updatedSets.lastOrNull()
              val extra = (updatedSets.size until desiredSets).map { idx ->
                ActiveSetState(
                  setIndex = idx,
                  primaryText = primaryText ?: template?.primaryText ?: "10",
                  secondaryText = weightText ?: template?.secondaryText.orEmpty(),
                  previousLabel = "—",
                )
              }
              updatedSets = updatedSets + extra
            }
            ex.copy(sets = updatedSets)
          }
        }
      )
    }
    persistDraft(immediate = true)
    _statusMessage.value = "Meta aplicada ao exercício."
  }

  fun saveGymProfile(profile: GymProfile) {
    viewModelScope.launch {
      repo.saveGymProfile(profile)
      _statusMessage.value = "Perfil '${profile.name}' salvo."
    }
  }

  fun deleteGymProfile(profileId: String) {
    viewModelScope.launch {
      repo.deleteGymProfile(profileId)
      if (preferences.value.activeGymProfileId == profileId) {
        repo.savePreferences(preferences.value.copy(activeGymProfileId = null))
      }
      _statusMessage.value = "Perfil removido."
    }
  }

  fun moveSessionForDate(dateIso: String, routineId: String?) {
    val nextMap = preferences.value.movedSessions.toMutableMap()
    if (routineId == null) nextMap.remove(dateIso) else nextMap[dateIso] = routineId
    val updated = preferences.value.copy(movedSessions = nextMap)
    viewModelScope.launch {
      repo.savePreferences(updated)
      _statusMessage.value = if (routineId != null) "Treino reagendado." else "Reagendamento removido."
    }
  }

  fun downloadRoutinesOfflineMedia() {
    if (mediaDownloadJob?.isActive == true) return
    val ids = routines.value.flatMap { r ->
      r.exercises.flatMap { ex -> listOfNotNull(ex.exerciseId, ex.backupExerciseId) }
    }.distinct()
    val targets = ids.mapNotNull { repo.findExercise(it) }.filter { !it.isCustom }
    if (targets.isEmpty()) {
      _statusMessage.value = "Nenhum exercício de catálogo nas suas rotinas."
      return
    }
    mediaDownloadJob = viewModelScope.launch {
      _mediaDownloadProgress.value = 0 to targets.size
      val (okCount, stats) = OfflineMediaManager.downloadForExercises(
        context = getApplication(),
        exercises = targets,
        onProgress = { done, total -> _mediaDownloadProgress.value = done to total },
      )
      _offlineMediaStats.value = stats
      _mediaDownloadProgress.value = null
      _statusMessage.value = "Mídias offline atualizadas: $okCount/${targets.size} exercícios (${stats.totalMbLabel})."
    }
  }

  fun clearOfflineMedia() {
    mediaDownloadJob?.cancel()
    mediaDownloadJob = null
    _mediaDownloadProgress.value = null
    viewModelScope.launch {
      _offlineMediaStats.value = OfflineMediaManager.clearAll(getApplication())
      _statusMessage.value = "Mídias offline removidas."
    }
  }

  private fun persistDraft(immediate: Boolean = true) {
    val snapshot = _activeWorkout.value
    draftSaveJob?.cancel()
    draftSaveJob = viewModelScope.launch {
      if (!immediate) delay(250L)
      if (snapshot != null) {
        repo.saveActiveDraft(snapshot)
      } else {
        repo.clearActiveDraft()
      }
    }
  }

  fun clearMessage() {
    _statusMessage.value = null
  }

  fun showMessage(msg: String) {
    _statusMessage.value = msg
  }

  fun findExercise(id: String): Exercise? = repo.findExercise(id)

  fun startWorkout(routine: Routine) {
    val activeExercises = routine.exercises.sortedBy { it.orderIndex }.map { item ->
      val lastSets = repo.getLastSetsForExercise(item.exerciseId)
      val planned = item.effectivePlannedSets
      val sets = planned.mapIndexed { idx, ps ->
        val prev = lastSets.getOrNull(idx) ?: lastSets.lastOrNull()
        val prevLabel = if (prev != null) {
          if (item.trackingMode == TrackingMode.TIME) {
            "${WorkoutMath.formatSeconds(prev.reps)} · ${WorkoutMath.formatWeight(prev.weightKg)}"
          } else {
            "${WorkoutMath.formatWeight(prev.weightKg)}kg × ${prev.reps}"
          }
        } else {
          "—"
        }
        val initialPrimary = if (item.trackingMode == TrackingMode.TIME) {
          ps.durationSec?.let { WorkoutMath.formatSeconds(it) } ?: "01:00"
        } else {
          (ps.reps ?: prev?.reps ?: item.reps).toString()
        }
        val initialSecondary = ps.value?.let { WorkoutMath.formatWeight(it) }
          ?: prev?.let { WorkoutMath.formatWeight(it.weightKg) }
          ?: ""

        ActiveSetState(
          setIndex = idx,
          primaryText = initialPrimary,
          secondaryText = initialSecondary,
          previousLabel = prevLabel,
          completed = false,
          setType = ps.setType,
          restSecOverride = ps.restSec,
          rir = ps.rir,
        )
      }
      ActiveExerciseState(
        exerciseId = item.exerciseId,
        trackingMode = item.trackingMode,
        secondaryUnit = item.secondaryUnit.ifBlank { if (item.trackingMode == TrackingMode.TIME) "Km" else "Kg" },
        targetSummary = item.cardFooterMetricLabel,
        restSec = item.restSec,
        note = item.note,
        sets = sets,
        backupExerciseId = item.backupExerciseId,
        supersetGroupId = item.supersetGroupId,
        isUnilateral = item.isUnilateral,
        isBodyweightWeighted = item.isBodyweightWeighted,
        progressionRuleJson = item.progressionRuleJson,
      )
    }

    _activeWorkout.value = ActiveWorkoutState(
      routineId = routine.id,
      routineName = routine.name,
      startedAt = System.currentTimeMillis(),
      exercises = activeExercises,
      isDeload = routine.isDeload,
    )
    persistDraft(immediate = true)
  }

  fun updateSetSecondary(exerciseIndex: Int, setIndex: Int, text: String) {
    val filtered = text.replace(',', '.').filter { it.isDigit() || it == '.' }.take(6)
    _activeWorkout.update { state ->
      state ?: return@update null
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex) ex
          else ex.copy(
            sets = ex.sets.mapIndexed { sIdx, set ->
              if (sIdx != setIndex) set else set.copy(secondaryText = filtered)
            }
          )
        }
      )
    }
    persistDraft(immediate = false)
  }

  fun updateSetPrimary(exerciseIndex: Int, setIndex: Int, text: String) {
    _activeWorkout.update { state ->
      state ?: return@update null
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex) ex
          else {
            val filtered = if (ex.trackingMode == TrackingMode.TIME) {
              text.filter { it.isDigit() || it == ':' }.take(5)
            } else {
              text.filter { it.isDigit() }.take(4)
            }
            ex.copy(
              sets = ex.sets.mapIndexed { sIdx, set ->
                if (sIdx != setIndex) set else set.copy(primaryText = filtered)
              }
            )
          }
        }
      )
    }
    persistDraft(immediate = false)
  }

  fun updateSetEffort(exerciseIndex: Int, setIndex: Int, rir: Int?, rpe: Float?) {
    _activeWorkout.update { state ->
      state ?: return@update null
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex) ex
          else ex.copy(
            sets = ex.sets.mapIndexed { sIdx, set ->
              if (sIdx != setIndex) set else set.copy(rir = rir, rpe = rpe)
            }
          )
        }
      )
    }
    persistDraft(immediate = true)
  }

  fun cycleSetType(exerciseIndex: Int, setIndex: Int) {
    _activeWorkout.update { state ->
      state ?: return@update null
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex) ex
          else ex.copy(
            sets = ex.sets.mapIndexed { sIdx, set ->
              if (sIdx != setIndex) set else set.copy(setType = set.setType.next())
            }
          )
        }
      )
    }
    persistDraft(immediate = true)
  }

  fun toggleSetComplete(context: Context, exerciseIndex: Int, setIndex: Int) {
    var shouldStartTimerSec: Int? = null
    var exerciseLabel = ""

    _activeWorkout.update { state ->
      state ?: return@update null
      val updatedExercises = state.exercises.mapIndexed { eIdx, ex ->
        if (eIdx != exerciseIndex) ex
        else ex.copy(
          sets = ex.sets.mapIndexed { sIdx, set ->
            if (sIdx != setIndex) set
            else {
              val nowCompleted = !set.completed
              if (nowCompleted) {
                val targetRest = set.restSecOverride ?: ex.restSec
                if (targetRest > 0) {
                  shouldStartTimerSec = targetRest
                  exerciseLabel = repo.findExercise(ex.exerciseId)?.name ?: ex.exerciseId
                }
              }
              set.copy(completed = nowCompleted)
            }
          }
        )
      }
      state.copy(exercises = updatedExercises)
    }
    persistDraft(immediate = true)

    shouldStartTimerSec?.let { sec ->
      RestTimerController.start(context, sec, exerciseLabel)
    }
  }

  fun addSetToActiveExercise(exerciseIndex: Int) {
    _activeWorkout.update { state ->
      state ?: return@update null
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex) ex
          else {
            val last = ex.sets.lastOrNull()
            val newSet = ActiveSetState(
              setIndex = ex.sets.size,
              primaryText = last?.primaryText ?: if (ex.trackingMode == TrackingMode.TIME) "01:00" else "12",
              secondaryText = last?.secondaryText.orEmpty(),
              previousLabel = "—",
              completed = false,
              setType = SetType.NORMAL,
            )
            ex.copy(sets = ex.sets + newSet)
          }
        }
      )
    }
    persistDraft(immediate = true)
  }

  fun duplicateSetInActiveExercise(exerciseIndex: Int, setIndex: Int) {
    _activeWorkout.update { state ->
      state ?: return@update null
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex || setIndex !in ex.sets.indices) ex
          else {
            val source = ex.sets[setIndex]
            val copySet = source.copy(completed = false)
            val updated = ex.sets.toMutableList().apply { add(setIndex + 1, copySet) }
              .mapIndexed { i, s -> s.copy(setIndex = i) }
            ex.copy(sets = updated)
          }
        }
      )
    }
    persistDraft(immediate = true)
  }

  fun insertSetInActiveExercise(exerciseIndex: Int, setIndex: Int, set: ActiveSetState) {
    _activeWorkout.update { state ->
      state ?: return@update null
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex) ex
          else {
            val targetIdx = setIndex.coerceIn(0, ex.sets.size)
            val updated = ex.sets.toMutableList().apply { add(targetIdx, set) }
              .mapIndexed { i, s -> s.copy(setIndex = i) }
            ex.copy(sets = updated)
          }
        }
      )
    }
    persistDraft(immediate = true)
  }

  fun swapWithBackupExercise(exerciseIndex: Int) {
    val active = _activeWorkout.value ?: return
    val current = active.exercises.getOrNull(exerciseIndex) ?: return
    val backupId = current.backupExerciseId ?: return
    val backup = repo.findExercise(backupId) ?: return
    _activeWorkout.update { state ->
      state ?: return@update null
      if (exerciseIndex !in state.exercises.indices) return@update state
      val old = state.exercises[exerciseIndex]
      val lastSets = repo.getLastSetsForExercise(backup.id)
      val count = old.sets.size.coerceAtLeast(1)
      val sets = (0 until count).map { idx ->
        val prev = lastSets.getOrNull(idx) ?: lastSets.lastOrNull()
        val oldSet = old.sets[idx]
        ActiveSetState(
          setIndex = idx,
          primaryText = prev?.reps?.toString() ?: oldSet.primaryText,
          secondaryText = prev?.let { WorkoutMath.formatWeight(it.weightKg) } ?: "",
          previousLabel = prev?.let { "${WorkoutMath.formatWeight(it.weightKg)}kg × ${it.reps}" } ?: "—",
          completed = false,
          setType = oldSet.setType,
        )
      }
      state.copy(
        exercises = state.exercises.mapIndexed { idx, ex ->
          if (idx != exerciseIndex) ex
          else ex.copy(
            exerciseId = backup.id,
            backupExerciseId = old.exerciseId, // allows 1-tap swap back
            sets = sets,
          )
        }
      )
    }
    persistDraft(immediate = true)
  }

  fun removeSetFromActiveExercise(exerciseIndex: Int, setIndex: Int) {
    _activeWorkout.update { state ->
      state ?: return@update null
      state.copy(
        exercises = state.exercises.mapIndexed { eIdx, ex ->
          if (eIdx != exerciseIndex || ex.sets.size <= 1 || setIndex !in ex.sets.indices) ex
          else {
            val remaining = ex.sets.filterIndexed { i, _ -> i != setIndex }
              .mapIndexed { i, s -> s.copy(setIndex = i) }
            ex.copy(sets = remaining)
          }
        }
      )
    }
    persistDraft(immediate = true)
  }

  fun removeLastSetFromActiveExercise(exerciseIndex: Int) {
    val size = _activeWorkout.value?.exercises?.getOrNull(exerciseIndex)?.sets?.size ?: return
    if (size > 1) removeSetFromActiveExercise(exerciseIndex, size - 1)
  }

  fun addExerciseToActiveWorkout(exercise: Exercise) {
    _activeWorkout.update { state ->
      state ?: return@update null
      val lastSets = repo.getLastSetsForExercise(exercise.id)
      val sets = (0 until 3).map { idx ->
        val prev = lastSets.getOrNull(idx) ?: lastSets.lastOrNull()
        ActiveSetState(
          setIndex = idx,
          primaryText = prev?.reps?.toString() ?: "12",
          secondaryText = prev?.let { WorkoutMath.formatWeight(it.weightKg) } ?: "",
          previousLabel = prev?.let { "${WorkoutMath.formatWeight(it.weightKg)}kg × ${it.reps}" } ?: "—",
        )
      }
      state.copy(
        exercises = state.exercises + ActiveExerciseState(
          exerciseId = exercise.id,
          trackingMode = TrackingMode.REPS,
          secondaryUnit = "Kg",
          targetSummary = "12 reps",
          restSec = 90,
          note = "",
          sets = sets,
        )
      )
    }
    persistDraft(immediate = true)
  }

  fun replaceExerciseInActiveWorkout(exerciseIndex: Int, replacement: Exercise) {
    _activeWorkout.update { state ->
      state ?: return@update null
      if (exerciseIndex !in state.exercises.indices) return@update state
      val old = state.exercises[exerciseIndex]
      val lastSets = repo.getLastSetsForExercise(replacement.id)
      val count = old.sets.size.coerceAtLeast(1)
      val sets = (0 until count).map { idx ->
        val prev = lastSets.getOrNull(idx) ?: lastSets.lastOrNull()
        val oldSet = old.sets[idx]
        ActiveSetState(
          setIndex = idx,
          primaryText = prev?.reps?.toString() ?: oldSet.primaryText,
          secondaryText = prev?.let { WorkoutMath.formatWeight(it.weightKg) } ?: "",
          previousLabel = prev?.let { "${WorkoutMath.formatWeight(it.weightKg)}kg × ${it.reps}" } ?: "—",
          completed = false,
          setType = oldSet.setType,
        )
      }
      state.copy(
        exercises = state.exercises.mapIndexed { idx, ex ->
          if (idx != exerciseIndex) ex
          else ex.copy(exerciseId = replacement.id, sets = sets)
        }
      )
    }
    persistDraft(immediate = true)
  }

  fun hasRoutineStructuralOrLoadChanges(active: ActiveWorkoutState): Boolean {
    val routine = routines.value.firstOrNull { it.id == active.routineId } ?: return false
    val planned = routine.exercises.sortedBy { it.orderIndex }
    if (planned.size != active.exercises.size) return true
    for (i in planned.indices) {
      val p = planned[i]
      val a = active.exercises[i]
      if (p.exerciseId != a.exerciseId) return true
      val pSets = p.effectivePlannedSets
      if (pSets.size != a.sets.size) return true
      for (j in pSets.indices) {
        val ps = pSets[j]
        val aset = a.sets[j]
        if (ps.setType != aset.setType) return true
        val newVal = aset.secondaryText.toFloatOrNull()
        if (newVal != null && ps.value != newVal) return true
        if (a.trackingMode == TrackingMode.TIME) {
          val newDur = WorkoutMath.parseDurationInput(aset.primaryText)
          if (newDur != null && ps.durationSec != newDur) return true
        } else {
          val newReps = aset.primaryText.toIntOrNull()
          if (newReps != null && ps.reps != newReps) return true
        }
      }
    }
    return false
  }

  fun finishWorkout(context: Context, updateRoutine: Boolean = false, onFinished: () -> Unit = {}) {
    val active = _activeWorkout.value ?: return
    val now = System.currentTimeMillis()
    val loggedSets = mutableListOf<LoggedSet>()
    for (ex in active.exercises) {
      ex.sets.forEachIndexed { idx, set ->
        if (set.completed) {
          val weight = set.secondaryText.toFloatOrNull() ?: 0f
          val primaryVal = if (ex.trackingMode == TrackingMode.TIME) {
            WorkoutMath.parseDurationInput(set.primaryText) ?: 0
          } else {
            set.primaryText.toIntOrNull() ?: 0
          }
          if (primaryVal > 0) {
            loggedSets.add(
              LoggedSet(
                exerciseId = ex.exerciseId,
                setIndex = idx,
                weightKg = weight,
                reps = primaryVal,
                toFailure = set.setType == SetType.FAILURE,
                setType = set.setType,
                completedAt = now,
                rir = set.rir,
                rpe = set.rpe,
                isUnilateral = ex.isUnilateral,
                extraWeightKg = if (ex.isBodyweightWeighted) weight else null,
              )
            )
          }
        }
      }
    }

    RestTimerController.stop(context)
    draftSaveJob?.cancel()

    if (loggedSets.isEmpty()) {
      _activeWorkout.value = null
      viewModelScope.launch { repo.clearActiveDraft() }
      _statusMessage.value = "Treino descartado (nenhuma série marcada)."
      onFinished()
      return
    }

    viewModelScope.launch {
      if (updateRoutine) {
        val routine = routines.value.firstOrNull { it.id == active.routineId }
        if (routine != null) {
          val updatedExercises = active.exercises.mapIndexed { idx, aEx ->
            val plannedSets = aEx.sets.map { s ->
              if (aEx.trackingMode == TrackingMode.TIME) {
                PlannedSet(
                  reps = null,
                  durationSec = WorkoutMath.parseDurationInput(s.primaryText),
                  value = s.secondaryText.toFloatOrNull(),
                  setType = s.setType,
                  restSec = s.restSecOverride,
                  rir = s.rir,
                )
              } else {
                PlannedSet(
                  reps = s.primaryText.toIntOrNull()?.coerceAtLeast(1),
                  durationSec = null,
                  value = s.secondaryText.toFloatOrNull(),
                  setType = s.setType,
                  restSec = s.restSecOverride,
                  rir = s.rir,
                )
              }
            }
            val prevRoutineEx = routine.exercises.sortedBy { it.orderIndex }.getOrNull(idx)
            RoutineExercise(
              routineId = routine.id,
              exerciseId = aEx.exerciseId,
              orderIndex = idx,
              sets = plannedSets.size,
              reps = plannedSets.firstOrNull()?.reps ?: 12,
              restSec = aEx.restSec,
              lastToFailure = plannedSets.lastOrNull()?.setType == SetType.FAILURE,
              note = aEx.note,
              trackingMode = aEx.trackingMode,
              secondaryUnit = aEx.secondaryUnit,
              plannedSets = plannedSets,
              backupExerciseId = aEx.backupExerciseId,
              supersetGroupId = aEx.supersetGroupId,
              isUnilateral = aEx.isUnilateral,
              isBodyweightWeighted = aEx.isBodyweightWeighted,
              progressionRuleJson = prevRoutineEx?.progressionRuleJson.orEmpty(),
            )
          }
          repo.saveRoutine(routine.copy(exercises = updatedExercises))
        }
      }

      repo.saveCompletedSession(
        WorkoutSession(
          routineId = active.routineId,
          routineName = active.routineName,
          startedAt = active.startedAt,
          finishedAt = now,
          sets = loggedSets,
        )
      )
      _activeWorkout.value = null
      _statusMessage.value = if (updateRoutine) {
        "Treino salvo (${loggedSets.size} séries) e rotina atualizada."
      } else {
        "Treino salvo (${loggedSets.size} séries)."
      }
      onFinished()
    }
  }

  fun discardWorkout(context: Context) {
    RestTimerController.stop(context)
    draftSaveJob?.cancel()
    _activeWorkout.value = null
    viewModelScope.launch { repo.clearActiveDraft() }
    _statusMessage.value = "Treino descartado."
  }

  fun createRoutine(name: String): String {
    val id = "r_${UUID.randomUUID().toString().take(8)}"
    val clean = name.trim().ifBlank { "Nova rotina" }
    viewModelScope.launch {
      repo.saveRoutine(Routine(id = id, name = clean))
      _statusMessage.value = "Rotina '$clean' criada."
    }
    return id
  }

  fun renameRoutine(routineId: String, newName: String) {
    val current = routines.value.firstOrNull { it.id == routineId } ?: return
    val clean = newName.trim().ifBlank { return }
    viewModelScope.launch {
      repo.saveRoutine(current.copy(name = clean))
      _statusMessage.value = "Rotina renomeada."
    }
  }

  fun deleteRoutine(routineId: String) {
    viewModelScope.launch {
      repo.deleteRoutine(routineId)
      _statusMessage.value = "Rotina removida."
    }
  }

  fun addExerciseToRoutine(routineId: String, exercise: Exercise) {
    val current = routines.value.firstOrNull { it.id == routineId } ?: return
    val newItem = RoutineExercise(
      routineId = routineId,
      exerciseId = exercise.id,
      orderIndex = current.exercises.size,
      sets = 3,
      reps = 12,
      restSec = 90,
      trackingMode = TrackingMode.REPS,
      secondaryUnit = "Kg",
      plannedSets = List(3) { PlannedSet(reps = 12) },
    )
    viewModelScope.launch {
      repo.saveRoutine(current.copy(exercises = current.exercises + newItem))
    }
  }

  fun updateExerciseInRoutine(
    routineId: String,
    exerciseIndex: Int,
    updatedItem: RoutineExercise,
    override: ExerciseOverride,
  ) {
    val current = routines.value.firstOrNull { it.id == routineId } ?: return
    val sorted = current.exercises.sortedBy { it.orderIndex }
    if (exerciseIndex !in sorted.indices) return
    val updatedList = sorted.mapIndexed { idx, old ->
      if (idx == exerciseIndex) updatedItem.copy(routineId = routineId, orderIndex = idx) else old.copy(orderIndex = idx)
    }
    viewModelScope.launch {
      repo.saveExerciseOverride(override)
      repo.saveRoutine(current.copy(exercises = updatedList))
      _statusMessage.value = "Exercício salvo."
    }
  }

  fun removeExerciseFromRoutine(routineId: String, exerciseIndex: Int) {
    val current = routines.value.firstOrNull { it.id == routineId } ?: return
    val sorted = current.exercises.sortedBy { it.orderIndex }
    if (exerciseIndex !in sorted.indices) return
    val updatedList = sorted.filterIndexed { idx, _ -> idx != exerciseIndex }
      .mapIndexed { idx, item -> item.copy(orderIndex = idx) }
    viewModelScope.launch {
      repo.saveRoutine(current.copy(exercises = updatedList))
      _statusMessage.value = "Exercício removido da rotina."
    }
  }

  fun reorderRoutineExercises(routineId: String, reordered: List<RoutineExercise>) {
    val current = routines.value.firstOrNull { it.id == routineId } ?: return
    val reindexed = reordered.mapIndexed { idx, item -> item.copy(orderIndex = idx) }
    viewModelScope.launch {
      repo.saveRoutine(current.copy(exercises = reindexed))
    }
  }

  fun toggleRoutineDeload(routineId: String) {
    val current = routines.value.firstOrNull { it.id == routineId } ?: return
    val nextDeload = !current.isDeload
    viewModelScope.launch {
      repo.saveRoutine(current.copy(isDeload = nextDeload))
      _statusMessage.value = if (nextDeload) "Rotina marcada como Deload." else "Marcação de Deload removida."
    }
  }

  fun applyStarterTemplate(template: StarterTemplate, replaceExisting: Boolean) {
    viewModelScope.launch {
      val generated = template.buildRoutines(exercises.value)
      if (generated.isEmpty()) {
        _statusMessage.value = "Não foi possível gerar o template."
        return@launch
      }
      repo.applyStarterRoutines(generated, replaceExisting)
      _statusMessage.value = "Template '${template.titlePt}' aplicado (${generated.size} rotinas)."
    }
  }

  fun createCustomExercise(name: String, target: String, equipment: String, notes: String, mediaUri: String = "") {
    viewModelScope.launch {
      repo.createCustomExercise(name, target, equipment, notes, mediaUri)
      _statusMessage.value = "Exercício '$name' criado."
    }
  }

  fun importOpenGymPlan(json: String, replaceExisting: Boolean) {
    viewModelScope.launch {
      val result = repo.importOpenGymPlan(json, replaceExisting)
      _statusMessage.value = result.fold(
        onSuccess = { count -> "$count rotinas importadas do openGym!" },
        onFailure = { err -> "Erro ao importar: ${err.message}" },
      )
    }
  }

  suspend fun exportOpenGymPlanJson(): String = repo.exportOpenGymPlanJson()

  suspend fun exportFullBackupJson(): String = repo.exportFullBackupJson()

  fun importFullBackupJson(json: String) {
    viewModelScope.launch {
      val result = repo.importFullBackupJson(json)
      _statusMessage.value = result.fold(
        onSuccess = { msg -> "Backup restaurado: $msg." },
        onFailure = { err -> "Erro ao restaurar backup: ${err.message}" },
      )
    }
  }

  fun getExerciseHistory(exerciseId: String): List<ExerciseHistoryPoint> {
    return WorkoutMath.computeExerciseHistory(exerciseId, sessions.value)
  }

  fun startManualTimer(context: Context, seconds: Int) {
    RestTimerController.start(context, seconds, "Descanso manual")
  }

  fun adjustTimer(context: Context, deltaSec: Int) {
    RestTimerController.adjust(context, deltaSec)
  }

  fun stopTimer(context: Context) {
    RestTimerController.stop(context)
  }
}
