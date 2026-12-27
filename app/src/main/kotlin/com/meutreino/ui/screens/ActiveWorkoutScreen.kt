package com.meutreino.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meutreino.data.ActiveExerciseState
import com.meutreino.data.ActiveSetState
import com.meutreino.data.ActiveWorkoutState
import com.meutreino.data.AppPreferences
import com.meutreino.data.Exercise
import com.meutreino.data.ExerciseHistoryPoint
import com.meutreino.data.GymProfile
import com.meutreino.data.PlateCalculator
import com.meutreino.data.ProgressionEngine
import com.meutreino.data.ProgressionRule
import com.meutreino.data.ProgressionSuggestion
import com.meutreino.data.SetType
import com.meutreino.data.TrackingMode
import com.meutreino.data.WorkoutMath
import com.meutreino.data.WorkoutSession
import com.meutreino.timer.RestTimerUiState
import com.meutreino.ui.components.ExerciseDetailSheet
import com.meutreino.ui.components.ExerciseThumbnail
import com.meutreino.ui.theme.OgAccent
import com.meutreino.ui.theme.OgAnatomicalRed
import com.meutreino.ui.theme.OgAnatomicalRedSoft
import com.meutreino.ui.theme.OgBg
import com.meutreino.ui.theme.OgBgElevated
import com.meutreino.ui.theme.OgDanger
import com.meutreino.ui.theme.OgHairline
import com.meutreino.ui.theme.OgLabel
import com.meutreino.ui.theme.OgLabel2
import com.meutreino.ui.theme.OgLabel3
import com.meutreino.ui.theme.OgOnAccent
import com.meutreino.ui.theme.OgRaisedLine
import com.meutreino.ui.theme.OgSurface
import com.meutreino.ui.theme.OgSurface2
import com.meutreino.ui.theme.OgSurface3
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
  workout: ActiveWorkoutState,
  sessions: List<WorkoutSession>,
  timerState: RestTimerUiState,
  preferences: AppPreferences,
  gymProfiles: List<GymProfile>,
  hasRoutineChanges: Boolean,
  findExercise: (String) -> Exercise?,
  getExerciseHistory: (String) -> List<ExerciseHistoryPoint>,
  onUpdatePrimary: (Int, Int, String) -> Unit,
  onUpdateSecondary: (Int, Int, String) -> Unit,
  onUpdateSetEffort: (Int, Int, Int?, Float?) -> Unit,
  onApplyProgression: (Int, ProgressionSuggestion) -> Unit,
  onCycleSetType: (Int, Int) -> Unit,
  onToggleSet: (Int, Int) -> Unit,
  onAddSet: (Int) -> Unit,
  onDuplicateSet: (Int, Int) -> Unit,
  onRemoveSet: (Int, Int) -> Unit,
  onInsertSet: (Int, Int, ActiveSetState) -> Unit,
  onSwapWithBackup: (Int) -> Unit,
  onReplaceExercise: (Int) -> Unit,
  onOpenAddExercise: () -> Unit,
  onStartManualTimer: (Int) -> Unit,
  onAdjustTimer: (Int) -> Unit,
  onStopTimer: () -> Unit,
  onSetShowEffortColumn: (Boolean) -> Unit,
  onSetUseRpeScale: (Boolean) -> Unit,
  onSetRestVisualFlash: (Boolean) -> Unit,
  onSetKeepScreenOn: (Boolean) -> Unit,
  onSelectGymProfile: (String?) -> Unit,
  onMinimize: () -> Unit,
  onFinish: (updateRoutine: Boolean) -> Unit,
  onDiscard: () -> Unit,
) {
  val context = LocalContext.current
  val view = LocalView.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val keepScreenOn = preferences.keepScreenOn

  // Keep screen awake during active workout when enabled; always clear on dispose
  DisposableEffect(context, keepScreenOn) {
    val window = context.findActivity()?.window
    if (keepScreenOn) {
      window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  // Optional 3-pulse visual flash when rest timer reaches 0
  val flashAlpha = remember { Animatable(0f) }
  var lastFlashedEventId by remember { mutableStateOf(timerState.finishedEventId) }
  LaunchedEffect(timerState.finishedEventId, preferences.restVisualFlash) {
    val eventId = timerState.finishedEventId
    if (preferences.restVisualFlash && eventId > 0L && eventId != lastFlashedEventId) {
      lastFlashedEventId = eventId
      repeat(3) {
        flashAlpha.animateTo(0.45f, tween(140))
        flashAlpha.animateTo(0f, tween(180))
      }
    } else if (eventId != lastFlashedEventId) {
      lastFlashedEventId = eventId
    }
  }

  var elapsedSec by remember(workout.startedAt) {
    mutableIntStateOf(((System.currentTimeMillis() - workout.startedAt) / 1000L).toInt().coerceAtLeast(0))
  }
  LaunchedEffect(workout.startedAt) {
    while (true) {
      elapsedSec = ((System.currentTimeMillis() - workout.startedAt) / 1000L).toInt().coerceAtLeast(0)
      delay(1000L)
    }
  }

  val progressRatio by remember(workout) {
    derivedStateOf {
      val total = workout.totalSetsCount
      if (total > 0) workout.completedSetsCount.toFloat() / total.toFloat() else 0f
    }
  }
  val animatedProgress by animateFloatAsState(
    targetValue = progressRatio.coerceIn(0f, 1f),
    animationSpec = tween(220),
    label = "workout_progress",
  )

  var showDiscardDialog by remember { mutableStateOf(false) }
  var showFinishDialog by remember { mutableStateOf(false) }
  var detailExercise by remember { mutableStateOf<Exercise?>(null) }
  var swapSheetExerciseIndex by remember { mutableStateOf<Int?>(null) }
  var showToolsSheet by remember { mutableStateOf(false) }
  var effortTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }
  var progressionDialogTarget by remember { mutableStateOf<Pair<Int, ProgressionSuggestion>?>(null) }

  // Compute progression suggestions off Main Thread only for exercises that configured a rule
  val progressionByIndex by produceState<Map<Int, ProgressionSuggestion>>(
    initialValue = emptyMap(),
    key1 = workout.exercises.map { it.exerciseId to it.progressionRuleJson },
    key2 = sessions,
  ) {
    value = withContext(Dispatchers.Default) {
      buildMap {
        workout.exercises.forEachIndexed { idx, ex ->
          if (ex.progressionRuleJson.isNotBlank()) {
            val rule = ProgressionRule.decode(ex.progressionRuleJson)
            ProgressionEngine.evaluate(
              rule = rule,
              exerciseId = ex.exerciseId,
              sessions = sessions,
              trackingMode = ex.trackingMode,
              plannedSetsCount = ex.sets.size,
            )?.let { put(idx, it) }
          }
        }
      }
    }
  }

  Scaffold(
    containerColor = OgBg,
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.padding(bottom = if (timerState.isRunning) 84.dp else 0.dp),
      )
    },
    topBar = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(OgBg)
          .statusBarsPadding(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onMinimize) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Minimizar", tint = OgLabel)
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = workout.routineName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = OgLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (workout.isDeload) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(OgSurface2)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                  Text("DELOAD", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
                }
              }
            }
            Text(
              text = "${WorkoutMath.formatSeconds(elapsedSec)} · ${workout.completedSetsCount}/${workout.totalSetsCount} séries",
              style = MaterialTheme.typography.labelSmall,
              color = OgLabel2,
            )
          }
          IconButton(
            onClick = { showToolsSheet = true },
          ) {
            Icon(Icons.Default.Tune, contentDescription = "Ferramentas e anilhas", tint = OgLabel2)
          }
          IconButton(
            onClick = {
              view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              onStartManualTimer(90)
            },
          ) {
            Icon(Icons.Default.Timer, contentDescription = "Timer 90s", tint = OgLabel2)
          }
          Button(
            onClick = { showFinishDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("Concluir", style = MaterialTheme.typography.labelLarge)
          }
        }
        LinearProgressIndicator(
          progress = { animatedProgress },
          color = OgAccent,
          trackColor = OgSurface,
          modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp),
        )
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        itemsIndexed(workout.exercises, key = { idx, ex -> "${ex.exerciseId}_$idx" }) { exIdx, exState ->
          val exercise = findExercise(exState.exerciseId)
          val hasBackup = exState.backupExerciseId?.let { findExercise(it) != null } == true
          val suggestion = progressionByIndex[exIdx]
          ActiveExerciseCard(
            exercise = exercise,
            state = exState,
            hasBackup = hasBackup,
            progressionSuggestion = suggestion,
            showEffortColumn = preferences.showEffortColumn,
            useRpeScale = preferences.useRpeScale,
            onOpenDetail = { if (exercise != null) detailExercise = exercise },
            onOpenProgression = { if (suggestion != null) progressionDialogTarget = exIdx to suggestion },
            onReplaceExercise = {
              if (hasBackup) {
                swapSheetExerciseIndex = exIdx
              } else {
                onReplaceExercise(exIdx)
              }
            },
            onUpdatePrimary = { sIdx, v -> onUpdatePrimary(exIdx, sIdx, v) },
            onUpdateSecondary = { sIdx, v -> onUpdateSecondary(exIdx, sIdx, v) },
            onOpenEffortPicker = { sIdx -> effortTarget = exIdx to sIdx },
            onCycleSetType = { sIdx ->
              view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              onCycleSetType(exIdx, sIdx)
            },
            onToggleSet = { sIdx ->
              val wasCompleted = exState.sets.getOrNull(sIdx)?.completed == true
              view.performHapticFeedback(
                if (wasCompleted) HapticFeedbackConstants.CLOCK_TICK else HapticFeedbackConstants.CONFIRM
              )
              onToggleSet(exIdx, sIdx)
            },
            onAddSet = {
              view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              onAddSet(exIdx)
            },
            onDuplicateSet = { sIdx ->
              view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              onDuplicateSet(exIdx, sIdx)
            },
            onRemoveSet = { sIdx ->
              val removedSet = exState.sets.getOrNull(sIdx)
              view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
              onRemoveSet(exIdx, sIdx)
              if (removedSet != null) {
                scope.launch {
                  snackbarHostState.currentSnackbarData?.dismiss()
                  val res = snackbarHostState.showSnackbar(
                    message = "Série removida",
                    actionLabel = "Desfazer",
                    duration = SnackbarDuration.Short,
                  )
                  if (res == SnackbarResult.ActionPerformed) {
                    onInsertSet(exIdx, sIdx, removedSet)
                  }
                }
              }
            },
          )
        }

        item(key = "workout_actions") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              color = OgSurface,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenAddExercise),
            ) {
              Row(
                modifier = Modifier.padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = OgLabel, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Adicionar exercício", style = MaterialTheme.typography.labelLarge, color = OgLabel)
              }
            }
            Surface(
              color = Color(0xFF281818),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { showDiscardDialog = true },
            ) {
              Text(
                text = "Descartar",
                style = MaterialTheme.typography.labelLarge,
                color = OgDanger,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
              )
            }
          }
        }
      }

      // Floating bottom rest timer (within thumb reach, never shifts LazyColumn scroll)
      AnimatedVisibility(
        visible = timerState.isRunning,
        enter = slideInVertically(tween(200)) { it } + fadeIn(tween(180)),
        exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(150)),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(horizontal = 14.dp, vertical = 12.dp),
      ) {
        FloatingRestTimerBar(
          timerState = timerState,
          onAdjust = { delta ->
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onAdjustTimer(delta)
          },
          onStop = {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onStopTimer()
          },
        )
      }

      // Non-blocking visual flash overlay when rest finishes
      if (flashAlpha.value > 0.01f) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .border(6.dp, OgAccent.copy(alpha = flashAlpha.value))
            .background(OgAccent.copy(alpha = flashAlpha.value * 0.28f)),
        )
      }
    }
  }

  if (showToolsSheet) {
    val firstWeight = workout.exercises.firstOrNull()?.sets?.firstOrNull()?.secondaryText?.toFloatOrNull() ?: 60f
    WorkoutToolsSheet(
      initialWeightKg = firstWeight,
      preferences = preferences,
      gymProfiles = gymProfiles,
      onSetShowEffortColumn = onSetShowEffortColumn,
      onSetUseRpeScale = onSetUseRpeScale,
      onSetRestVisualFlash = onSetRestVisualFlash,
      onSetKeepScreenOn = onSetKeepScreenOn,
      onSelectGymProfile = onSelectGymProfile,
      onDismiss = { showToolsSheet = false },
    )
  }

  effortTarget?.let { (eIdx, sIdx) ->
    val targetSet = workout.exercises.getOrNull(eIdx)?.sets?.getOrNull(sIdx)
    if (targetSet != null) {
      EffortPickerSheet(
        useRpeScale = preferences.useRpeScale,
        currentRir = targetSet.rir,
        currentRpe = targetSet.rpe,
        onSelect = { rir, rpe ->
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
          onUpdateSetEffort(eIdx, sIdx, rir, rpe)
          effortTarget = null
        },
        onDismiss = { effortTarget = null },
      )
    } else {
      effortTarget = null
    }
  }

  progressionDialogTarget?.let { (eIdx, suggestion) ->
    AlertDialog(
      containerColor = OgSurface,
      onDismissRequest = { progressionDialogTarget = null },
      title = { Text(suggestion.headline, color = OgLabel) },
      text = { Text(suggestion.rationale, color = OgLabel2) },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
          onClick = {
            progressionDialogTarget = null
            onApplyProgression(eIdx, suggestion)
          },
        ) { Text("Aplicar nas séries") }
      },
      dismissButton = {
        TextButton(onClick = { progressionDialogTarget = null }) { Text("Fechar", color = OgLabel2) }
      },
    )
  }

  detailExercise?.let { ex ->
    ExerciseDetailSheet(
      exercise = ex,
      history = getExerciseHistory(ex.id),
      onDismiss = { detailExercise = null },
    )
  }

  swapSheetExerciseIndex?.let { exIdx ->
    val exState = workout.exercises.getOrNull(exIdx)
    val backupEx = exState?.backupExerciseId?.let { findExercise(it) }
    if (exState != null && backupEx != null) {
      ModalBottomSheet(
        onDismissRequest = { swapSheetExerciseIndex = null },
        containerColor = OgBgElevated,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Trocar exercício", style = MaterialTheme.typography.titleLarge, color = OgLabel)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(OgSurface),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                  swapSheetExerciseIndex = null
                  onSwapWithBackup(exIdx)
                }
                .padding(horizontal = 14.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ExerciseThumbnail(exercise = backupEx, size = 40.dp)
              Spacer(Modifier.width(12.dp))
              Column(Modifier.weight(1f)) {
                Text("EXERCÍCIO RESERVA · 1 TOQUE", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
                Text(backupEx.name, style = MaterialTheme.typography.titleMedium, color = OgLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = OgLabel)
            }
            HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 66.dp))
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  swapSheetExerciseIndex = null
                  onReplaceExercise(exIdx)
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Default.Search, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(20.dp))
              Spacer(Modifier.width(12.dp))
              Text("Escolher outro do catálogo", style = MaterialTheme.typography.titleMedium, color = OgLabel)
            }
          }
        }
      }
    } else {
      swapSheetExerciseIndex = null
    }
  }

  if (showDiscardDialog) {
    AlertDialog(
      containerColor = OgSurface,
      onDismissRequest = { showDiscardDialog = false },
      title = { Text("Descartar treino?", color = OgLabel) },
      text = { Text("As séries marcadas nesta sessão não serão salvas.", color = OgLabel2) },
      confirmButton = {
        TextButton(onClick = { showDiscardDialog = false; onDiscard() }) {
          Text("Descartar", color = OgDanger)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDiscardDialog = false }) { Text("Cancelar", color = OgLabel2) }
      },
    )
  }

  if (showFinishDialog) {
    AlertDialog(
      containerColor = OgSurface,
      onDismissRequest = { showFinishDialog = false },
      title = { Text("Concluir treino?", color = OgLabel) },
      text = {
        val base = "Salvar ${workout.completedSetsCount} de ${workout.totalSetsCount} séries (${WorkoutMath.formatSeconds(elapsedSec)})."
        val msg = if (hasRoutineChanges) {
          "$base\n\nVocê alterou cargas, séries ou exercícios nesta sessão. Deseja atualizar a rotina com essas mudanças?"
        } else {
          base
        }
        Text(msg, color = OgLabel2)
      },
      confirmButton = {
        if (hasRoutineChanges) {
          Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
              onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                showFinishDialog = false
                onFinish(true)
              },
              colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
            ) { Text("Salvar e atualizar rotina") }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              TextButton(onClick = { showFinishDialog = false }) { Text("Continuar", color = OgLabel2) }
              TextButton(
                onClick = {
                  view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                  showFinishDialog = false
                  onFinish(false)
                },
              ) { Text("Só salvar treino", color = OgLabel) }
            }
          }
        } else {
          Button(
            onClick = {
              view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
              showFinishDialog = false
              onFinish(false)
            },
            colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
          ) { Text("Salvar") }
        }
      },
      dismissButton = {
        if (!hasRoutineChanges) {
          TextButton(onClick = { showFinishDialog = false }) { Text("Continuar", color = OgLabel2) }
        }
      },
    )
  }
}

@Composable
private fun FloatingRestTimerBar(
  timerState: RestTimerUiState,
  onAdjust: (Int) -> Unit,
  onStop: () -> Unit,
) {
  val progress = if (timerState.totalSec > 0) {
    (timerState.remainingSec.toFloat() / timerState.totalSec.toFloat()).coerceIn(0f, 1f)
  } else 0f

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(OgSurface2)
      .border(0.75.dp, OgRaisedLine, RoundedCornerShape(16.dp))
      .padding(horizontal = 14.dp, vertical = 10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(Icons.Default.Timer, contentDescription = null, tint = OgLabel, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Column(Modifier.weight(1f)) {
        Text(
          text = WorkoutMath.formatSeconds(timerState.remainingSec),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
          color = OgLabel,
        )
        if (timerState.exerciseName.isNotBlank()) {
          Text(
            text = timerState.exerciseName,
            style = MaterialTheme.typography.labelSmall,
            color = OgLabel2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(9.dp))
          .background(OgSurface3)
          .clickable { onAdjust(-15) }
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        Text("-15s", style = MaterialTheme.typography.labelMedium, color = OgLabel2)
      }
      Spacer(Modifier.width(6.dp))
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(9.dp))
          .background(OgSurface3)
          .clickable { onAdjust(15) }
          .padding(horizontal = 10.dp, vertical = 8.dp),
      ) {
        Text("+15s", style = MaterialTheme.typography.labelMedium, color = OgLabel)
      }
      Spacer(Modifier.width(6.dp))
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(9.dp))
          .background(OgAccent)
          .clickable(onClick = onStop)
          .padding(horizontal = 12.dp, vertical = 8.dp),
      ) {
        Text("Pular", style = MaterialTheme.typography.labelMedium, color = OgOnAccent)
      }
    }
    Spacer(Modifier.height(8.dp))
    LinearProgressIndicator(
      progress = { progress },
      color = OgAccent,
      trackColor = OgSurface3,
      modifier = Modifier
        .fillMaxWidth()
        .height(3.dp)
        .clip(RoundedCornerShape(2.dp)),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveExerciseCard(
  exercise: Exercise?,
  state: ActiveExerciseState,
  hasBackup: Boolean,
  progressionSuggestion: ProgressionSuggestion?,
  showEffortColumn: Boolean,
  useRpeScale: Boolean,
  onOpenDetail: () -> Unit,
  onOpenProgression: () -> Unit,
  onReplaceExercise: () -> Unit,
  onUpdatePrimary: (Int, String) -> Unit,
  onUpdateSecondary: (Int, String) -> Unit,
  onOpenEffortPicker: (Int) -> Unit,
  onCycleSetType: (Int) -> Unit,
  onToggleSet: (Int) -> Unit,
  onAddSet: () -> Unit,
  onDuplicateSet: (Int) -> Unit,
  onRemoveSet: (Int) -> Unit,
) {
  val isTime = state.trackingMode == TrackingMode.TIME
  val canSwipeDelete = state.sets.size > 1
  val hasSuperset = !state.supersetGroupId.isNullOrBlank()

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(OgSurface)
      .border(
        width = if (hasSuperset) 1.dp else 0.dp,
        color = if (hasSuperset) OgLabel2.copy(alpha = 0.45f) else Color.Transparent,
        shape = RoundedCornerShape(16.dp),
      )
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (hasSuperset) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(OgLabel))
        Text("SUPERSET ${state.supersetGroupId}", style = MaterialTheme.typography.labelSmall, color = OgLabel)
      }
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .weight(1f)
          .clickable(onClick = onOpenDetail),
      ) {
        ExerciseThumbnail(exercise = exercise, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
          Text(
            text = exercise?.name ?: "Exercício ${state.exerciseId}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = OgLabel,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          val extraFlags = listOfNotNull(
            if (state.isUnilateral) "Unilateral" else null,
            if (state.isBodyweightWeighted) "+Lastro" else null,
          ).joinToString(" · ")
          Text(
            text = listOfNotNull(
              state.targetSummary.takeIf { it.isNotBlank() },
              "Descanso ${WorkoutMath.formatRestLabel(state.restSec)}",
              extraFlags.takeIf { it.isNotBlank() },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = OgLabel2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (progressionSuggestion != null) {
            Text(
              text = "Meta: ${progressionSuggestion.headline}",
              style = MaterialTheme.typography.labelSmall,
              color = if (progressionSuggestion.isDeloadSuggestion) OgAnatomicalRed else OgLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier
                .padding(top = 2.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(OgSurface2)
                .clickable(onClick = onOpenProgression)
                .padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
      }
      IconButton(onClick = onReplaceExercise, modifier = Modifier.size(40.dp)) {
        Icon(
          Icons.Default.SwapHoriz,
          contentDescription = if (hasBackup) "Trocar (reserva pronto)" else "Trocar exercício",
          tint = if (hasBackup) OgLabel else OgLabel2,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    HorizontalDivider(thickness = 0.5.dp, color = OgHairline)

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("#", modifier = Modifier.width(36.dp), style = MaterialTheme.typography.labelSmall, color = OgLabel3, textAlign = TextAlign.Center)
      Text("ANTERIOR", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = OgLabel3)
      Text(
        text = if (state.isBodyweightWeighted && !isTime) "+${state.secondaryUnit.uppercase()}" else state.secondaryUnit.uppercase(),
        modifier = Modifier.width(if (showEffortColumn) 60.dp else 72.dp),
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel3,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = when {
          isTime -> "TEMPO"
          state.isUnilateral -> "REPS/L"
          else -> "REPS"
        },
        modifier = Modifier.width(if (showEffortColumn) 56.dp else 66.dp),
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel3,
        textAlign = TextAlign.Center,
      )
      if (showEffortColumn) {
        Spacer(Modifier.width(6.dp))
        Text(
          text = if (useRpeScale) "RPE" else "RIR",
          modifier = Modifier.width(38.dp),
          style = MaterialTheme.typography.labelSmall,
          color = OgLabel3,
          textAlign = TextAlign.Center,
        )
      }
      Spacer(Modifier.width(6.dp))
      Box(modifier = Modifier.width(40.dp))
    }

    state.sets.forEachIndexed { sIdx, set ->
      key(state.exerciseId, sIdx, state.sets.size) {
        val rowBg by animateColorAsState(
          targetValue = if (set.completed) OgSurface2.copy(alpha = 0.7f) else OgSurface,
          animationSpec = tween(140),
          label = "set_row_bg",
        )
        val rowContent: @Composable () -> Unit = {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(rowBg)
              .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            SetTypeBadge(
              index = sIdx + 1,
              setType = set.setType,
              onClick = { onCycleSetType(sIdx) },
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = set.previousLabel,
              modifier = Modifier.weight(1f),
              style = MaterialTheme.typography.bodySmall,
              color = OgLabel2,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            CompactNumberField(
              value = set.secondaryText,
              placeholder = "-",
              keyboardType = KeyboardType.Decimal,
              onValueChange = { onUpdateSecondary(sIdx, it) },
              modifier = Modifier.width(if (showEffortColumn) 60.dp else 72.dp),
            )
            Spacer(Modifier.width(6.dp))
            CompactNumberField(
              value = set.primaryText,
              placeholder = if (isTime) "01:00" else "12",
              keyboardType = if (isTime) KeyboardType.Text else KeyboardType.Number,
              onValueChange = { onUpdatePrimary(sIdx, it) },
              modifier = Modifier.width(if (showEffortColumn) 56.dp else 66.dp),
            )
            if (showEffortColumn) {
              Spacer(Modifier.width(6.dp))
              val effortLabel = if (useRpeScale) {
                set.rpe?.let { WorkoutMath.formatWeight(it) } ?: "-"
              } else {
                set.rir?.toString() ?: "-"
              }
              val hasEffort = effortLabel != "-"
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(width = 38.dp, height = 40.dp)
                  .clip(RoundedCornerShape(9.dp))
                  .background(if (hasEffort) OgSurface3 else Color(0xFF121214))
                  .clickable { onOpenEffortPicker(sIdx) },
              ) {
                Text(
                  text = effortLabel,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (hasEffort) OgLabel else OgLabel3,
                )
              }
            }
            Spacer(Modifier.width(6.dp))
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (set.completed) OgAccent else OgSurface2)
                .clickable { onToggleSet(sIdx) },
            ) {
              Icon(
                Icons.Default.Check,
                contentDescription = "Concluir série",
                tint = if (set.completed) OgOnAccent else OgLabel3,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }

        val dismissState = rememberSwipeToDismissBoxState()
        LaunchedEffect(dismissState.currentValue) {
          when (dismissState.currentValue) {
            SwipeToDismissBoxValue.EndToStart -> {
              if (canSwipeDelete) {
                onRemoveSet(sIdx)
              } else {
                dismissState.reset()
              }
            }
            SwipeToDismissBoxValue.StartToEnd -> {
              onDuplicateSet(sIdx)
              dismissState.reset()
            }
            SwipeToDismissBoxValue.Settled -> Unit
          }
        }
        SwipeToDismissBox(
          state = dismissState,
          enableDismissFromStartToEnd = true,
          enableDismissFromEndToStart = canSwipeDelete,
          backgroundContent = {
            val isDuplicate = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
              contentAlignment = if (isDuplicate) Alignment.CenterStart else Alignment.CenterEnd,
              modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isDuplicate) OgSurface2 else Color(0xFF281818))
                .padding(horizontal = 16.dp),
            ) {
              Icon(
                imageVector = if (isDuplicate) Icons.Default.ContentCopy else Icons.Default.Delete,
                contentDescription = if (isDuplicate) "Duplicar série" else "Remover série",
                tint = if (isDuplicate) OgLabel else OgDanger,
                modifier = Modifier.size(18.dp),
              )
            }
          },
        ) {
          rowContent()
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = if (canSwipeDelete) "W/D/F/RP · ← excluir · → duplicar" else "W/D/F/RP · → duplicar",
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel3,
      )
      TextButton(onClick = onAddSet) {
        Icon(Icons.Default.Add, contentDescription = null, tint = OgLabel, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Série", color = OgLabel, style = MaterialTheme.typography.labelMedium)
      }
    }
  }
}

@Composable
private fun SetTypeBadge(
  index: Int,
  setType: SetType,
  onClick: () -> Unit,
) {
  val bg = when (setType) {
    SetType.NORMAL -> OgSurface2
    SetType.WARMUP -> OgSurface3
    SetType.DROP -> OgSurface2
    SetType.FAILURE -> OgAnatomicalRedSoft
    SetType.REST_PAUSE -> OgSurface3
  }
  val textColor = when (setType) {
    SetType.NORMAL -> OgLabel2
    SetType.WARMUP -> OgLabel
    SetType.DROP -> OgLabel
    SetType.FAILURE -> OgAnatomicalRed
    SetType.REST_PAUSE -> OgLabel
  }
  val borderColor = when (setType) {
    SetType.DROP -> OgLabel2.copy(alpha = 0.55f)
    SetType.FAILURE -> OgAnatomicalRed.copy(alpha = 0.65f)
    SetType.REST_PAUSE -> OgLabel.copy(alpha = 0.7f)
    else -> Color.Transparent
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(width = 34.dp, height = 40.dp)
      .clip(RoundedCornerShape(9.dp))
      .background(bg)
      .border(0.75.dp, borderColor, RoundedCornerShape(9.dp))
      .clickable(onClick = onClick),
  ) {
    Text(
      text = setType.badge.ifEmpty { index.toString() },
      style = MaterialTheme.typography.labelLarge,
      color = textColor,
    )
  }
}

@Composable
private fun CompactNumberField(
  value: String,
  placeholder: String,
  keyboardType: KeyboardType,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BasicTextField(
    value = value,
    onValueChange = onValueChange,
    singleLine = true,
    cursorBrush = SolidColor(OgLabel),
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    textStyle = MaterialTheme.typography.bodyMedium.copy(
      color = OgLabel,
      textAlign = TextAlign.Center,
    ),
    modifier = modifier
      .height(40.dp)
      .clip(RoundedCornerShape(9.dp))
      .background(Color(0xFF121214)),
    decorationBox = { innerTextField ->
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        if (value.isEmpty()) {
          Text(
            text = placeholder,
            style = MaterialTheme.typography.bodyMedium,
            color = OgLabel3,
            textAlign = TextAlign.Center,
          )
        }
        innerTextField()
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WorkoutToolsSheet(
  initialWeightKg: Float,
  preferences: AppPreferences,
  gymProfiles: List<GymProfile>,
  onSetShowEffortColumn: (Boolean) -> Unit,
  onSetUseRpeScale: (Boolean) -> Unit,
  onSetRestVisualFlash: (Boolean) -> Unit,
  onSetKeepScreenOn: (Boolean) -> Unit,
  onSelectGymProfile: (String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val allProfiles = remember(gymProfiles) { listOf(PlateCalculator.DEFAULT_PROFILE) + gymProfiles }
  val activeProfile = remember(allProfiles, preferences.activeGymProfileId) {
    allProfiles.firstOrNull { it.id == preferences.activeGymProfileId } ?: PlateCalculator.DEFAULT_PROFILE
  }
  var weightInput by remember(initialWeightKg) {
    mutableStateOf(WorkoutMath.formatWeight(initialWeightKg.coerceAtLeast(20f)))
  }
  val targetKg = weightInput.toFloatOrNull() ?: 0f
  val breakdown = remember(targetKg, activeProfile) { PlateCalculator.calculateBarbell(targetKg, activeProfile) }
  val nearestMachine = remember(targetKg, activeProfile) {
    PlateCalculator.nearestMachineWeight(targetKg, activeProfile.machineIncrementKg)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = OgBgElevated,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Ferramentas do treino", style = MaterialTheme.typography.titleLarge, color = OgLabel)

      // Plate calculator card
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("CALCULADORA DE ANILHAS", style = MaterialTheme.typography.labelSmall, color = OgLabel2)

        if (allProfiles.size > 1) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            allProfiles.forEach { prof ->
              val sel = prof.id == activeProfile.id
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (sel) OgAccent else OgSurface2)
                  .clickable {
                    onSelectGymProfile(if (prof.id == PlateCalculator.DEFAULT_PROFILE.id) null else prof.id)
                  }
                  .padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Text(prof.name, style = MaterialTheme.typography.labelSmall, color = if (sel) OgOnAccent else OgLabel2)
              }
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Carga total (kg):", style = MaterialTheme.typography.bodyMedium, color = OgLabel2)
          CompactNumberField(
            value = weightInput,
            placeholder = "60",
            keyboardType = KeyboardType.Decimal,
            onValueChange = { weightInput = it.replace(',', '.').filter { c -> c.isDigit() || c == '.' }.take(6) },
            modifier = Modifier.width(86.dp),
          )
          Text(
            text = "Barra ${WorkoutMath.formatWeight(activeProfile.barWeightKg)}kg",
            style = MaterialTheme.typography.labelSmall,
            color = OgLabel3,
          )
        }

        if (breakdown.platesPerSide.isEmpty()) {
          Text(
            text = "Apenas a barra (${WorkoutMath.formatWeight(breakdown.barWeightKg)} kg)",
            style = MaterialTheme.typography.bodyMedium,
            color = OgLabel,
          )
        } else {
          Text(
            text = "Por lado: ${breakdown.platesPerSide.joinToString(" + ") { "${WorkoutMath.formatWeight(it)}kg" }}",
            style = MaterialTheme.typography.titleSmall,
            color = OgLabel,
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            breakdown.platesPerSide.forEach { plate ->
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(OgSurface2)
                  .border(0.75.dp, OgLabel2.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                  .padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Text("${WorkoutMath.formatWeight(plate)} kg", style = MaterialTheme.typography.labelMedium, color = OgLabel)
              }
            }
          }
        }

        Text(
          text = buildString {
            append("Total montado: ${WorkoutMath.formatWeight(breakdown.achievedTotalKg)} kg")
            if (breakdown.remainderKg > 0.01f) append(" (faltam ${WorkoutMath.formatWeight(breakdown.remainderKg)} kg)")
            append(" · Máquina (${WorkoutMath.formatWeight(activeProfile.machineIncrementKg)}kg): ${WorkoutMath.formatWeight(nearestMachine)} kg")
          },
          style = MaterialTheme.typography.labelSmall,
          color = OgLabel2,
        )
      }

      // Quick discrete player options
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface),
      ) {
        ToolSwitchRow("Coluna RIR / RPE", preferences.showEffortColumn, onSetShowEffortColumn)
        if (preferences.showEffortColumn) {
          HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 14.dp))
          ToolSwitchRow("Usar escala RPE (6–10)", preferences.useRpeScale, onSetUseRpeScale)
        }
        HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 14.dp))
        ToolSwitchRow("Alerta visual ao fim do descanso", preferences.restVisualFlash, onSetRestVisualFlash)
        HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 14.dp))
        ToolSwitchRow("Manter tela acesa", preferences.keepScreenOn, onSetKeepScreenOn)
      }
    }
  }
}

@Composable
private fun ToolSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, style = MaterialTheme.typography.bodyMedium, color = OgLabel, modifier = Modifier.weight(1f))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = OgOnAccent,
        checkedTrackColor = OgAccent,
        uncheckedThumbColor = OgLabel2,
        uncheckedTrackColor = OgSurface2,
        uncheckedBorderColor = OgSurface3,
      ),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EffortPickerSheet(
  useRpeScale: Boolean,
  currentRir: Int?,
  currentRpe: Float?,
  onSelect: (rir: Int?, rpe: Float?) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = OgBgElevated,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = if (useRpeScale) "Esforço percebido (RPE)" else "Repetições na reserva (RIR)",
          style = MaterialTheme.typography.titleLarge,
          color = OgLabel,
        )
        TextButton(onClick = { onSelect(null, null) }) {
          Text("Limpar", color = OgLabel2)
        }
      }

      if (useRpeScale) {
        val options = listOf(
          6.0f to "Leve (4+ RIR)",
          7.0f to "Moderado (3 RIR)",
          8.0f to "Forte (2 RIR)",
          8.5f to "Muito forte (1–2 RIR)",
          9.0f to "Quase falha (1 RIR)",
          9.5f to "Limite (0–1 RIR)",
          10.0f to "Falha máxima (0 RIR)",
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          options.forEach { (valRpe, desc) ->
            val sel = currentRpe == valRpe
            val ratio = ((valRpe - 5f) / 5f).coerceIn(0.15f, 1f)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (sel) OgAccent else OgSurface)
                .clickable { onSelect((10f - valRpe).toInt().coerceAtLeast(0), valRpe) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = WorkoutMath.formatWeight(valRpe),
                style = MaterialTheme.typography.titleMedium,
                color = if (sel) OgOnAccent else OgLabel,
                modifier = Modifier.width(42.dp),
              )
              Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = if (sel) OgOnAccent else OgLabel2,
                modifier = Modifier.weight(1f),
              )
              Box(
                modifier = Modifier
                  .width(64.dp)
                  .height(6.dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(if (sel) OgOnAccent.copy(alpha = 0.25f) else OgSurface2),
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (sel) OgOnAccent else OgLabel),
                )
              }
            }
          }
        }
      } else {
        val options = listOf(
          0 to "0 RIR · Falha muscular",
          1 to "1 RIR · 1 repetição na reserva",
          2 to "2 RIR · 2 repetições na reserva",
          3 to "3 RIR · 3 repetições na reserva",
          4 to "4 RIR · 4 repetições na reserva",
          5 to "5+ RIR · Aquecimento / fácil",
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          options.forEach { (valRir, desc) ->
            val sel = currentRir == valRir
            val ratio = ((6 - valRir) / 6f).coerceIn(0.15f, 1f)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (sel) OgAccent else OgSurface)
                .clickable { onSelect(valRir, (10 - valRir).toFloat().coerceIn(5f, 10f)) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = if (sel) OgOnAccent else OgLabel,
                modifier = Modifier.weight(1f),
              )
              Box(
                modifier = Modifier
                  .width(64.dp)
                  .height(6.dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(if (sel) OgOnAccent.copy(alpha = 0.25f) else OgSurface2),
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (sel) OgOnAccent else OgLabel),
                )
              }
            }
          }
        }
      }
    }
  }
}
