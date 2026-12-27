package com.meutreino

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.data.Exercise
import com.meutreino.ui.MeuTreinoViewModel
import com.meutreino.ui.components.BodyGeometryCache
import com.meutreino.ui.screens.ActiveWorkoutScreen
import com.meutreino.ui.screens.AnalyticsScreen
import com.meutreino.ui.screens.BackupScreen
import com.meutreino.ui.screens.ExercisesScreen
import com.meutreino.ui.screens.HomeScreen
import com.meutreino.ui.screens.RoutineExerciseDetailScreen
import com.meutreino.ui.theme.MeuTreinoTheme
import com.meutreino.ui.theme.OgBg
import com.meutreino.ui.theme.OgBgElevated
import com.meutreino.ui.theme.OgHairline
import com.meutreino.ui.theme.OgLabel
import com.meutreino.ui.theme.OgLabel2

private enum class AppOverlay {
  MAIN,
  PICKER,
  EXERCISE_DETAIL,
  ACTIVE_WORKOUT,
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    setContent {
      MeuTreinoTheme {
        MeuTreinoApp()
      }
    }
  }
}

@Composable
fun MeuTreinoApp(vm: MeuTreinoViewModel = viewModel()) {
  val context = LocalContext.current
  val isLoaded by vm.isLoaded.collectAsState()
  val exercises by vm.exercises.collectAsState()
  val routines by vm.routines.collectAsState()
  val sessions by vm.sessions.collectAsState()
  val preferences by vm.preferences.collectAsState()
  val gymProfiles by vm.gymProfiles.collectAsState()
  val activeWorkout by vm.activeWorkout.collectAsState()
  val timerState by vm.timerState.collectAsState()
  val statusMessage by vm.statusMessage.collectAsState()
  val offlineMediaStats by vm.offlineMediaStats.collectAsState()
  val mediaDownloadProgress by vm.mediaDownloadProgress.collectAsState()

  var currentTab by remember { mutableIntStateOf(0) }
  var selectedRoutineId by remember { mutableStateOf<String?>(null) }
  var showWorkoutPlayer by remember { mutableStateOf(false) }
  var editingExerciseTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
  var exercisePickerCallback by remember { mutableStateOf<((Exercise) -> Unit)?>(null) }

  val snackbarHostState = remember { SnackbarHostState() }

  val notifPermLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) {}

  LaunchedEffect(Unit) {
    val granted = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
    if (!granted) {
      notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  // Preload anatomical SVG geometry on IO thread after initial catalog/UI load so startup stays instant
  LaunchedEffect(isLoaded) {
    if (isLoaded) {
      BodyGeometryCache.preload(context)
    }
  }

  LaunchedEffect(statusMessage) {
    statusMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      vm.clearMessage()
    }
  }

  if (!isLoaded) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(color = OgLabel)
    }
    return
  }

  val overlay = when {
    exercisePickerCallback != null -> AppOverlay.PICKER
    editingExerciseTarget != null -> AppOverlay.EXERCISE_DETAIL
    showWorkoutPlayer && activeWorkout != null -> AppOverlay.ACTIVE_WORKOUT
    else -> AppOverlay.MAIN
  }

  AnimatedContent(
    targetState = overlay,
    transitionSpec = {
      val forward = targetState.ordinal > initialState.ordinal
      val easing = FastOutSlowInEasing
      if (forward) {
        (slideInHorizontally(tween(190, easing = easing)) { it / 5 } + fadeIn(tween(170))) togetherWith
          fadeOut(tween(120))
      } else {
        fadeIn(tween(160)) togetherWith
          (slideOutHorizontally(tween(170, easing = easing)) { it / 5 } + fadeOut(tween(140)))
      }
    },
    label = "root_navigation",
  ) { screen ->
    when (screen) {
      AppOverlay.PICKER -> {
        BackHandler { exercisePickerCallback = null }
        val onPicked = exercisePickerCallback
        if (onPicked != null) {
          ExercisesScreen(
            exercises = exercises,
            getExerciseHistory = { vm.getExerciseHistory(it) },
            onCreateCustomExercise = { n, t, e, notes, media -> vm.createCustomExercise(n, t, e, notes, media) },
            pickerMode = true,
            onPickExercise = { ex ->
              onPicked(ex)
              exercisePickerCallback = null
            },
            onClosePicker = { exercisePickerCallback = null },
          )
        }
      }

      AppOverlay.EXERCISE_DETAIL -> {
        val target = editingExerciseTarget
        val routine = target?.let { (rid, _) -> routines.firstOrNull { it.id == rid } }
        val item = target?.let { (_, idx) -> routine?.exercises?.sortedBy { it.orderIndex }?.getOrNull(idx) }
        val ex = item?.let { vm.findExercise(it.exerciseId) }
        if (target != null && routine != null && item != null && ex != null) {
          RoutineExerciseDetailScreen(
            exercise = ex,
            routineExercise = item,
            allExercises = exercises,
            findExercise = { vm.findExercise(it) },
            onSave = { updatedItem, updatedOverride ->
              vm.updateExerciseInRoutine(target.first, target.second, updatedItem, updatedOverride)
              editingExerciseTarget = null
            },
            onDelete = {
              vm.removeExerciseFromRoutine(target.first, target.second)
              editingExerciseTarget = null
            },
            onBack = { editingExerciseTarget = null },
          )
        }
      }

      AppOverlay.ACTIVE_WORKOUT -> {
        BackHandler { showWorkoutPlayer = false }
        val active = activeWorkout
        if (active != null) {
          ActiveWorkoutScreen(
            workout = active,
            sessions = sessions,
            timerState = timerState,
            preferences = preferences,
            gymProfiles = gymProfiles,
            hasRoutineChanges = remember(active, routines) { vm.hasRoutineStructuralOrLoadChanges(active) },
            findExercise = { vm.findExercise(it) },
            getExerciseHistory = { vm.getExerciseHistory(it) },
            onUpdatePrimary = { eIdx, sIdx, v -> vm.updateSetPrimary(eIdx, sIdx, v) },
            onUpdateSecondary = { eIdx, sIdx, v -> vm.updateSetSecondary(eIdx, sIdx, v) },
            onUpdateSetEffort = { eIdx, sIdx, rir, rpe -> vm.updateSetEffort(eIdx, sIdx, rir, rpe) },
            onApplyProgression = { eIdx, suggestion -> vm.applyProgressionSuggestion(eIdx, suggestion) },
            onCycleSetType = { eIdx, sIdx -> vm.cycleSetType(eIdx, sIdx) },
            onToggleSet = { eIdx, sIdx -> vm.toggleSetComplete(context, eIdx, sIdx) },
            onAddSet = { eIdx -> vm.addSetToActiveExercise(eIdx) },
            onDuplicateSet = { eIdx, sIdx -> vm.duplicateSetInActiveExercise(eIdx, sIdx) },
            onRemoveSet = { eIdx, sIdx -> vm.removeSetFromActiveExercise(eIdx, sIdx) },
            onInsertSet = { eIdx, sIdx, set -> vm.insertSetInActiveExercise(eIdx, sIdx, set) },
            onSwapWithBackup = { eIdx -> vm.swapWithBackupExercise(eIdx) },
            onReplaceExercise = { eIdx ->
              exercisePickerCallback = { replacement -> vm.replaceExerciseInActiveWorkout(eIdx, replacement) }
            },
            onOpenAddExercise = {
              exercisePickerCallback = { ex -> vm.addExerciseToActiveWorkout(ex) }
            },
            onStartManualTimer = { sec -> vm.startManualTimer(context, sec) },
            onAdjustTimer = { delta -> vm.adjustTimer(context, delta) },
            onStopTimer = { vm.stopTimer(context) },
            onSetShowEffortColumn = { vm.setShowEffortColumn(it) },
            onSetUseRpeScale = { vm.setUseRpeScale(it) },
            onSetRestVisualFlash = { vm.setRestVisualFlash(it) },
            onSetKeepScreenOn = { vm.setKeepScreenOn(it) },
            onSelectGymProfile = { vm.setActiveGymProfile(it) },
            onMinimize = { showWorkoutPlayer = false },
            onFinish = { updateRoutine ->
              vm.finishWorkout(context, updateRoutine = updateRoutine) { showWorkoutPlayer = false }
            },
            onDiscard = {
              vm.discardWorkout(context)
              showWorkoutPlayer = false
            },
          )
        }
      }

      AppOverlay.MAIN -> {
        val navItemColors = NavigationBarItemDefaults.colors(
          selectedIconColor = OgLabel,
          selectedTextColor = OgLabel,
          unselectedIconColor = OgLabel2,
          unselectedTextColor = OgLabel2,
          indicatorColor = Color.Transparent,
        )

        Scaffold(
          containerColor = OgBg,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          bottomBar = {
            Column {
              HorizontalDivider(thickness = 0.5.dp, color = OgHairline)
              NavigationBar(
                containerColor = OgBgElevated,
                tonalElevation = 0.dp,
              ) {
                NavigationBarItem(
                  selected = currentTab == 0,
                  onClick = { currentTab = 0 },
                  colors = navItemColors,
                  icon = { Icon(Icons.Default.FitnessCenter, contentDescription = null) },
                  label = { Text("Treinos") },
                )
                NavigationBarItem(
                  selected = currentTab == 1,
                  onClick = { currentTab = 1 },
                  colors = navItemColors,
                  icon = { Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = null) },
                  label = { Text("Exercícios") },
                )
                NavigationBarItem(
                  selected = currentTab == 2,
                  onClick = { currentTab = 2 },
                  colors = navItemColors,
                  icon = { Icon(Icons.Default.Insights, contentDescription = null) },
                  label = { Text("Análises") },
                )
                NavigationBarItem(
                  selected = currentTab == 3,
                  onClick = { currentTab = 3 },
                  colors = navItemColors,
                  icon = { Icon(Icons.Default.Backup, contentDescription = null) },
                  label = { Text("Dados") },
                )
              }
            }
          }
        ) { innerPadding ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            when (currentTab) {
              0 -> HomeScreen(
                routines = routines,
                sessions = sessions,
                preferences = preferences,
                selectedRoutineId = selectedRoutineId,
                activeWorkout = activeWorkout,
                findExercise = { vm.findExercise(it) },
                onSelectRoutine = { selectedRoutineId = it },
                onSetRotationMode = { vm.setRotationMode(it) },
                onMoveSessionForDate = { dateIso, rid -> vm.moveSessionForDate(dateIso, rid) },
                onToggleRoutineDeload = { rid -> vm.toggleRoutineDeload(rid) },
                onApplyStarterTemplate = { tpl, replace -> vm.applyStarterTemplate(tpl, replace) },
                onCreateRoutine = { name ->
                  selectedRoutineId = vm.createRoutine(name)
                },
                onRenameRoutine = { id, newName -> vm.renameRoutine(id, newName) },
                onDeleteRoutine = { id ->
                  vm.deleteRoutine(id)
                  if (selectedRoutineId == id) selectedRoutineId = null
                },
                onAddExerciseToRoutine = { routineId ->
                  exercisePickerCallback = { picked -> vm.addExerciseToRoutine(routineId, picked) }
                },
                onOpenExerciseDetail = { routineId, exIdx ->
                  editingExerciseTarget = routineId to exIdx
                },
                onReorderExercises = { routineId, reordered ->
                  vm.reorderRoutineExercises(routineId, reordered)
                },
                onStartRoutine = { routine ->
                  vm.startWorkout(routine)
                  showWorkoutPlayer = true
                },
                onResumeWorkout = { showWorkoutPlayer = true },
                onImportOpenGymPlan = { rawJson -> vm.importOpenGymPlan(rawJson, replaceExisting = true) },
              )
              1 -> ExercisesScreen(
                exercises = exercises,
                getExerciseHistory = { vm.getExerciseHistory(it) },
                onCreateCustomExercise = { n, t, e, notes, media -> vm.createCustomExercise(n, t, e, notes, media) },
              )
              2 -> AnalyticsScreen(
                sessions = sessions,
                routines = routines,
                exercises = exercises,
                referenceBodyWeightKg = preferences.referenceBodyWeightKg,
                findExercise = { vm.findExercise(it) },
                onSetReferenceBodyWeight = { vm.setReferenceBodyWeight(it) },
                onUpdateSession = { vm.updateSessionRetroactively(it) },
                onLogManualSession = { vm.logManualSession(it) },
                onDeleteSession = { vm.deleteSession(it) },
              )
              3 -> {
                val uniqueRoutineExCount = remember(routines) {
                  routines.flatMap { r ->
                    r.exercises.flatMap { ex -> listOfNotNull(ex.exerciseId, ex.backupExerciseId) }
                  }.distinct().size
                }
                BackupScreen(
                  routinesCount = routines.size,
                  sessionsCount = sessions.size,
                  routineUniqueExercisesCount = uniqueRoutineExCount,
                  preferences = preferences,
                  gymProfiles = gymProfiles,
                  offlineMediaStats = offlineMediaStats,
                  mediaDownloadProgress = mediaDownloadProgress,
                  onSetKeepScreenOn = { vm.setKeepScreenOn(it) },
                  onSetRotationMode = { vm.setRotationMode(it) },
                  onSetRestVisualFlash = { vm.setRestVisualFlash(it) },
                  onSetShowEffortColumn = { vm.setShowEffortColumn(it) },
                  onSetUseRpeScale = { vm.setUseRpeScale(it) },
                  onSelectGymProfile = { vm.setActiveGymProfile(it) },
                  onSaveGymProfile = { vm.saveGymProfile(it) },
                  onDeleteGymProfile = { vm.deleteGymProfile(it) },
                  onDownloadOfflineMedia = { vm.downloadRoutinesOfflineMedia() },
                  onClearOfflineMedia = { vm.clearOfflineMedia() },
                  onImportOpenGymPlan = { json, replace -> vm.importOpenGymPlan(json, replace) },
                  onExportOpenGymPlan = { vm.exportOpenGymPlanJson() },
                  onExportFullBackup = { vm.exportFullBackupJson() },
                  onImportFullBackup = { json -> vm.importFullBackupJson(json) },
                  onShowError = { msg -> vm.showMessage(msg) },
                )
              }
            }
          }
        }
      }
    }
  }
}
