package com.meutreino.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meutreino.data.ActiveWorkoutState
import com.meutreino.data.AppPreferences
import com.meutreino.data.Exercise
import com.meutreino.data.Routine
import com.meutreino.data.RoutineExercise
import com.meutreino.data.StarterTemplate
import com.meutreino.data.WorkoutMath
import com.meutreino.data.WorkoutSession
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.meutreino.ui.components.ExerciseThumbnail
import com.meutreino.ui.theme.OgAccent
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  routines: List<Routine>,
  sessions: List<WorkoutSession>,
  preferences: AppPreferences,
  selectedRoutineId: String?,
  activeWorkout: ActiveWorkoutState?,
  findExercise: (String) -> Exercise?,
  onSelectRoutine: (String) -> Unit,
  onSetRotationMode: (Boolean) -> Unit,
  onMoveSessionForDate: (dateIso: String, routineId: String?) -> Unit,
  onToggleRoutineDeload: (String) -> Unit,
  onApplyStarterTemplate: (StarterTemplate, replaceExisting: Boolean) -> Unit,
  onCreateRoutine: (String) -> Unit,
  onRenameRoutine: (String, String) -> Unit,
  onDeleteRoutine: (String) -> Unit,
  onAddExerciseToRoutine: (String) -> Unit,
  onOpenExerciseDetail: (routineId: String, exerciseIndex: Int) -> Unit,
  onReorderExercises: (routineId: String, reordered: List<RoutineExercise>) -> Unit,
  onStartRoutine: (Routine) -> Unit,
  onResumeWorkout: () -> Unit,
  onImportOpenGymPlan: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var showCreateDialog by remember { mutableStateOf(false) }
  var showOptionsSheet by remember { mutableStateOf(false) }
  var showRenameDialog by remember { mutableStateOf(false) }
  var showReorderSheet by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var showScheduleSheet by remember { mutableStateOf(false) }
  var showTemplatesSheet by remember { mutableStateOf(false) }

  val quickImportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri ?: return@rememberLauncherForActivityResult
    scope.launch {
      runCatching {
        withContext(Dispatchers.IO) {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
      }.onSuccess { content ->
        if (!content.isNullOrBlank()) onImportOpenGymPlan(content)
      }
    }
  }

  // Clean empty state when app has no routines
  if (routines.isEmpty()) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(OgBg)
        .padding(horizontal = 24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text("MeuTreino", style = MaterialTheme.typography.headlineLarge, color = OgLabel)
      Spacer(Modifier.height(8.dp))
      Text(
        text = "Nenhuma rotina cadastrada ainda.\nImporte um plano JSON do openGym ou monte sua primeira rotina.",
        style = MaterialTheme.typography.bodyMedium,
        color = OgLabel2,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(24.dp))
      Button(
        onClick = { quickImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Importar JSON do openGym", style = MaterialTheme.typography.labelLarge)
      }
      Spacer(Modifier.height(10.dp))
      Surface(
        color = OgSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable { showTemplatesSheet = true },
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(Icons.Default.Repeat, contentDescription = null, tint = OgLabel, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Usar template pronto (PPL, Upper/Lower, 5×5)", style = MaterialTheme.typography.labelLarge, color = OgLabel)
        }
      }
      Spacer(Modifier.height(10.dp))
      Surface(
        color = OgSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable { showCreateDialog = true },
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(Icons.Default.Add, contentDescription = null, tint = OgLabel, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Nova rotina em branco", style = MaterialTheme.typography.labelLarge, color = OgLabel)
        }
      }
    }

    if (showTemplatesSheet) {
      StarterTemplateSheet(
        hasExistingRoutines = false,
        onDismiss = { showTemplatesSheet = false },
        onApply = { tpl, replace ->
          showTemplatesSheet = false
          onApplyStarterTemplate(tpl, replace)
        },
      )
    }

    if (showCreateDialog) {
      RoutineNameDialog(
        title = "Nova rotina",
        initialName = "",
        confirmLabel = "Criar",
        onDismiss = { showCreateDialog = false },
        onConfirm = { name ->
          showCreateDialog = false
          onCreateRoutine(name)
        },
      )
    }
    return
  }

  val initialPage = remember(routines, selectedRoutineId) {
    routines.indexOfFirst { it.id == selectedRoutineId }.coerceAtLeast(0)
  }
  val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { routines.size })
  val tabListState = rememberLazyListState()

  // Sync external routine selection (e.g. newly created routine) -> pager
  LaunchedEffect(selectedRoutineId, routines.size) {
    val targetIdx = routines.indexOfFirst { it.id == selectedRoutineId }
    if (targetIdx in routines.indices && targetIdx != pagerState.currentPage) {
      pagerState.animateScrollToPage(targetIdx)
    }
  }

  // Sync pager swipe -> selectedRoutineId & top tab scroll
  LaunchedEffect(pagerState.currentPage, routines) {
    val active = routines.getOrNull(pagerState.currentPage)
    if (active != null) {
      if (active.id != selectedRoutineId) onSelectRoutine(active.id)
      tabListState.animateScrollToItem(pagerState.currentPage)
    }
  }

  val routine by remember(routines, pagerState) {
    derivedStateOf { routines.getOrNull(pagerState.currentPage) ?: routines.first() }
  }
  val sortedExercises by remember(routine) {
    derivedStateOf { routine.exercises.sortedBy { it.orderIndex } }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(OgBg),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top bar: Plan header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("MeuTreino", style = MaterialTheme.typography.headlineSmall, color = OgLabel)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (routine.isDeload) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(OgSurface2)
                .border(0.75.dp, OgLabel2.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
              Text("DELOAD", style = MaterialTheme.typography.labelSmall, color = OgLabel)
            }
          }
          Text(
            text = "${sortedExercises.size} exercícios",
            style = MaterialTheme.typography.bodySmall,
            color = OgLabel2,
          )
        }
      }

      if (activeWorkout != null) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(OgSurface2)
            .border(0.5.dp, OgRaisedLine, RoundedCornerShape(12.dp))
            .clickable(onClick = onResumeWorkout)
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f)) {
            Text("EM ANDAMENTO · ${activeWorkout.routineName}", style = MaterialTheme.typography.labelMedium, color = OgLabel)
            Text(
              text = "${activeWorkout.completedSetsCount}/${activeWorkout.totalSetsCount} séries",
              style = MaterialTheme.typography.labelSmall,
              color = OgLabel2,
            )
          }
          Text("Continuar", style = MaterialTheme.typography.labelLarge, color = OgLabel)
        }
      } else if (routines.size > 1) {
        val today = remember { LocalDate.now() }
        val (suggestedRoutine, scheduleTag) = remember(routines, sessions, preferences, today) {
          WorkoutMath.resolveScheduledRoutineForDate(today, routines, sessions, preferences)
        }
        if (suggestedRoutine != null) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp)
              .padding(bottom = 10.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(OgSurface)
              .clickable {
                val targetIdx = routines.indexOfFirst { it.id == suggestedRoutine.id }
                if (targetIdx in routines.indices) {
                  scope.launch { pagerState.animateScrollToPage(targetIdx) }
                }
              }
              .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (preferences.rotationMode) Icons.Default.Repeat else Icons.Default.CalendarToday,
              contentDescription = null,
              tint = OgLabel2,
              modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "$scheduleTag · ${suggestedRoutine.name}",
              style = MaterialTheme.typography.labelMedium,
              color = OgLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(OgSurface2)
                .clickable { showScheduleSheet = true }
                .padding(horizontal = 9.dp, vertical = 5.dp),
            ) {
              Text("Agenda", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            }
          }
        }
      }

      // Horizontal routine tabs + pinned "Nova rotina" button
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 16.dp, end = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LazyRow(
          state = tabListState,
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          itemsIndexed(routines, key = { _, r -> r.id }) { idx, r ->
            val selected = idx == pagerState.currentPage
            Box(
              modifier = Modifier
                .widthIn(max = 145.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) OgSurface2 else Color.Transparent)
                .clickable {
                  scope.launch { pagerState.animateScrollToPage(idx) }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
              Text(
                text = r.name,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) OgLabel else OgLabel2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
        Spacer(Modifier.width(8.dp))
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(OgAccent)
            .clickable { showCreateDialog = true }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
          Text(
            text = "Nova rotina",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = OgOnAccent,
            maxLines = 1,
            softWrap = false,
          )
        }
      }

      // Swipeable HorizontalPager across routines (preloads adjacent page for silky 120fps swipe)
      HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        pageSpacing = 12.dp,
        modifier = Modifier.fillMaxSize(),
      ) { pageIdx ->
        val pageRoutine = routines[pageIdx]
        val pageExercises = remember(pageRoutine.exercises) { pageRoutine.exercises.sortedBy { it.orderIndex } }
        if (pageExercises.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "Rotina vazia. Toque em + abaixo para adicionar exercícios.",
              style = MaterialTheme.typography.bodyMedium,
              color = OgLabel2,
              textAlign = TextAlign.Center,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            itemsIndexed(pageExercises, key = { idx, item -> "${pageRoutine.id}_${item.exerciseId}_$idx" }) { idx, item ->
              val ex = findExercise(item.exerciseId)
              RoutineExerciseRichCard(
                exercise = ex,
                item = item,
                onClick = { onOpenExerciseDetail(pageRoutine.id, idx) },
              )
            }
          }
        }
      }
    }

    // Floating monochrome pill bar at bottom (Print 112256: + | Play | ...)
    Row(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 16.dp)
        .clip(RoundedCornerShape(28.dp))
        .background(OgAccent)
        .padding(horizontal = 14.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(26.dp),
    ) {
      IconButton(onClick = { onAddExerciseToRoutine(routine.id) }) {
        Icon(Icons.Default.AddCircleOutline, contentDescription = "Adicionar exercício", tint = OgOnAccent, modifier = Modifier.size(24.dp))
      }
      IconButton(
        enabled = sortedExercises.isNotEmpty(),
        onClick = { onStartRoutine(routine) },
      ) {
        Icon(Icons.Default.PlayArrow, contentDescription = "Iniciar treino", tint = OgOnAccent, modifier = Modifier.size(30.dp))
      }
      IconButton(onClick = { showOptionsSheet = true }) {
        Icon(Icons.Default.MoreHoriz, contentDescription = "Opções da rotina", tint = OgOnAccent, modifier = Modifier.size(24.dp))
      }
    }
  }

  // Create new routine dialog
  if (showCreateDialog) {
    RoutineNameDialog(
      title = "Nova rotina",
      initialName = "",
      confirmLabel = "Criar",
      onDismiss = { showCreateDialog = false },
      onConfirm = { name ->
        showCreateDialog = false
        onCreateRoutine(name)
      },
    )
  }

  // Rename current routine dialog
  if (showRenameDialog) {
    RoutineNameDialog(
      title = "Renomear rotina",
      initialName = routine.name,
      confirmLabel = "Salvar",
      onDismiss = { showRenameDialog = false },
      onConfirm = { newName ->
        showRenameDialog = false
        onRenameRoutine(routine.id, newName)
      },
    )
  }

  // Routine options bottom sheet (...)
  if (showOptionsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showOptionsSheet = false },
      containerColor = OgBgElevated,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(routine.name, style = MaterialTheme.typography.titleLarge, color = OgLabel)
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
                showOptionsSheet = false
                showRenameDialog = true
              }
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.Edit, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("Renomear rotina", style = MaterialTheme.typography.titleMedium, color = OgLabel)
          }
          HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 48.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                showOptionsSheet = false
                showReorderSheet = true
              }
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("Reordenar exercícios", style = MaterialTheme.typography.titleMedium, color = OgLabel)
          }
          HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 48.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                showOptionsSheet = false
                onToggleRoutineDeload(routine.id)
              }
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.Repeat, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
              text = if (routine.isDeload) "Remover marcação de Deload" else "Marcar rotina como Deload",
              style = MaterialTheme.typography.titleMedium,
              color = OgLabel,
            )
          }
          HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 48.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                showOptionsSheet = false
                showTemplatesSheet = true
              }
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("Aplicar template (PPL, Upper/Lower, 5×5)", style = MaterialTheme.typography.titleMedium, color = OgLabel)
          }
          HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 48.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                showOptionsSheet = false
                showDeleteConfirm = true
              }
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = OgDanger, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("Excluir rotina", style = MaterialTheme.typography.titleMedium, color = OgDanger)
          }
        }
      }
    }
  }

  // Reorder exercises sheet with native drag-and-drop
  if (showReorderSheet) {
    ReorderExercisesSheet(
      initialExercises = sortedExercises,
      findExercise = findExercise,
      onDismiss = { showReorderSheet = false },
      onSaveOrder = { reordered ->
        onReorderExercises(routine.id, reordered)
        showReorderSheet = false
      },
    )
  }

  if (showScheduleSheet) {
    ScheduleModeSheet(
      routines = routines,
      preferences = preferences,
      onDismiss = { showScheduleSheet = false },
      onSetRotationMode = onSetRotationMode,
      onMoveSessionForDate = onMoveSessionForDate,
    )
  }

  if (showTemplatesSheet) {
    StarterTemplateSheet(
      hasExistingRoutines = routines.isNotEmpty(),
      onDismiss = { showTemplatesSheet = false },
      onApply = { tpl, replace ->
        showTemplatesSheet = false
        onApplyStarterTemplate(tpl, replace)
      },
    )
  }

  if (showDeleteConfirm) {
    AlertDialog(
      containerColor = OgSurface,
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text("Excluir rotina?", color = OgLabel) },
      text = { Text("Remover '${routine.name}'? O histórico de cargas salvas será mantido.", color = OgLabel2) },
      confirmButton = {
        TextButton(onClick = { showDeleteConfirm = false; onDeleteRoutine(routine.id) }) {
          Text("Excluir", color = OgDanger)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar", color = OgLabel2) }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineExerciseRichCard(
  exercise: Exercise?,
  item: RoutineExercise,
  onClick: () -> Unit,
) {
  val primaries = remember(exercise) { exercise?.resolvedPrimaryMuscles.orEmpty() }
  val secondaries = remember(exercise) { exercise?.resolvedSecondaryMuscles.orEmpty().take(3) }

  val hasSuperset = !item.supersetGroupId.isNullOrBlank()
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
      .clickable(onClick = onClick),
  ) {
    if (hasSuperset) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(OgSurface2)
          .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(OgLabel))
        Text(
          text = "SUPERSET ${item.supersetGroupId}",
          style = MaterialTheme.typography.labelSmall,
          color = OgLabel,
        )
      }
    }
    // Upper section: thumbnail + title + muscle chips + rest
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.Top,
    ) {
      ExerciseThumbnail(exercise = exercise, size = 70.dp)
      Spacer(Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = exercise?.name ?: "Exercício ${item.exerciseId}",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = OgLabel,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        if (primaries.isNotEmpty() || secondaries.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            primaries.forEach { m ->
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .background(OgSurface2)
                  .border(0.75.dp, OgLabel2.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                  .padding(horizontal = 9.dp, vertical = 3.dp),
              ) {
                Text(m.labelPt, style = MaterialTheme.typography.labelSmall, color = OgLabel)
              }
            }
            secondaries.forEach { m ->
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .border(0.5.dp, OgSurface3, RoundedCornerShape(12.dp))
                  .padding(horizontal = 9.dp, vertical = 3.dp),
              ) {
                Text(m.labelPt, style = MaterialTheme.typography.labelSmall, color = OgLabel2)
              }
            }
          }
        }

        Text(
          text = "Descanso · ${WorkoutMath.formatRestLabel(item.restSec)}",
          style = MaterialTheme.typography.bodySmall,
          color = OgLabel2,
        )
      }
    }

    // Lower summary strip (Print 112256 style)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(Color(0xFF121214))
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(OgLabel2))
        Text(
          text = "${item.setsCount} séries",
          style = MaterialTheme.typography.titleSmall,
          color = OgLabel,
        )
      }
      Text(
        text = item.cardFooterMetricLabel,
        style = MaterialTheme.typography.titleSmall,
        color = OgLabel2,
      )
      if (item.isUnilateral || item.isBodyweightWeighted) {
        Spacer(Modifier.weight(1f))
        Text(
          text = listOfNotNull(
            if (item.isUnilateral) "UNILAT." else null,
            if (item.isBodyweightWeighted) "+LASTRO" else null,
          ).joinToString(" · "),
          style = MaterialTheme.typography.labelSmall,
          color = OgLabel3,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReorderExercisesSheet(
  initialExercises: List<RoutineExercise>,
  findExercise: (String) -> Exercise?,
  onDismiss: () -> Unit,
  onSaveOrder: (List<RoutineExercise>) -> Unit,
) {
  val view = LocalView.current
  var list by remember(initialExercises) { mutableStateOf(initialExercises) }
  var draggingIndex by remember { mutableIntStateOf(-1) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  var rowHeightPx by remember { mutableIntStateOf(140) }

  ModalBottomSheet(
    onDismissRequest = { onSaveOrder(list) },
    containerColor = OgBgElevated,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text("Reordenar exercícios", style = MaterialTheme.typography.titleLarge, color = OgLabel)
          Text("Segure e arraste pelo ícone à direita", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
        }
        TextButton(onClick = { onSaveOrder(list) }) {
          Text("Pronto", style = MaterialTheme.typography.labelLarge, color = OgLabel)
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        list.forEachIndexed { idx, item ->
          val isDragging = idx == draggingIndex
          val name = findExercise(item.exerciseId)?.name ?: item.exerciseId
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .zIndex(if (isDragging) 1f else 0f)
              .onSizeChanged { if (it.height > 0) rowHeightPx = it.height }
              .graphicsLayer {
                translationY = if (isDragging) dragOffsetY else 0f
                scaleX = if (isDragging) 1.02f else 1f
                scaleY = if (isDragging) 1.02f else 1f
              }
              .clip(RoundedCornerShape(12.dp))
              .background(if (isDragging) OgSurface2 else OgSurface)
              .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${idx + 1}. $name",
              style = MaterialTheme.typography.bodyMedium,
              color = OgLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              enabled = idx > 0,
              onClick = {
                if (idx > 0) {
                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                  val m = list.toMutableList()
                  val moved = m.removeAt(idx)
                  m.add(idx - 1, moved)
                  list = m
                }
              },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(Icons.Default.ArrowUpward, contentDescription = "Subir", tint = if (idx > 0) OgLabel2 else OgLabel3.copy(alpha = 0.25f), modifier = Modifier.size(16.dp))
            }
            IconButton(
              enabled = idx < list.lastIndex,
              onClick = {
                if (idx < list.lastIndex) {
                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                  val m = list.toMutableList()
                  val moved = m.removeAt(idx)
                  m.add(idx + 1, moved)
                  list = m
                }
              },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(Icons.Default.ArrowDownward, contentDescription = "Descer", tint = if (idx < list.lastIndex) OgLabel2 else OgLabel3.copy(alpha = 0.25f), modifier = Modifier.size(16.dp))
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(38.dp)
                .pointerInput(list.size, idx) {
                  detectDragGestures(
                    onDragStart = {
                      draggingIndex = idx
                      dragOffsetY = 0f
                      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    },
                    onDragEnd = {
                      draggingIndex = -1
                      dragOffsetY = 0f
                    },
                    onDragCancel = {
                      draggingIndex = -1
                      dragOffsetY = 0f
                    },
                    onDrag = { change, dragAmount ->
                      change.consume()
                      dragOffsetY += dragAmount.y
                      val cur = draggingIndex
                      if (cur !in list.indices) return@detectDragGestures
                      val step = (rowHeightPx + 12).toFloat()
                      if (dragOffsetY > step * 0.6f && cur < list.lastIndex) {
                        val m = list.toMutableList()
                        val moved = m.removeAt(cur)
                        m.add(cur + 1, moved)
                        list = m
                        draggingIndex = cur + 1
                        dragOffsetY -= step
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                      } else if (dragOffsetY < -step * 0.6f && cur > 0) {
                        val m = list.toMutableList()
                        val moved = m.removeAt(cur)
                        m.add(cur - 1, moved)
                        list = m
                        draggingIndex = cur - 1
                        dragOffsetY += step
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                      }
                    },
                  )
                },
            ) {
              Icon(Icons.Default.DragHandle, contentDescription = "Arrastar", tint = OgLabel2, modifier = Modifier.size(20.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RoutineNameDialog(
  title: String,
  initialName: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var text by remember(initialName) { mutableStateOf(initialName) }
  AlertDialog(
    containerColor = OgSurface,
    onDismissRequest = onDismiss,
    title = { Text(title, color = OgLabel) },
    text = {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(OgSurface2)
          .padding(horizontal = 12.dp, vertical = 12.dp),
      ) {
        if (text.isEmpty()) {
          Text("Ex.: Lower, Push, Pull...", style = MaterialTheme.typography.bodyMedium, color = OgLabel3)
        }
        BasicTextField(
          value = text,
          onValueChange = { text = it },
          singleLine = true,
          cursorBrush = SolidColor(OgLabel),
          textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        enabled = text.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
        onClick = { onConfirm(text.trim()) },
      ) { Text(confirmLabel) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar", color = OgLabel2) }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScheduleModeSheet(
  routines: List<Routine>,
  preferences: AppPreferences,
  onDismiss: () -> Unit,
  onSetRotationMode: (Boolean) -> Unit,
  onMoveSessionForDate: (dateIso: String, routineId: String?) -> Unit,
) {
  val today = remember { LocalDate.now() }
  val days = remember(today) { (0L..6L).map { today.plusDays(it) } }
  val dayFormatter = remember { DateTimeFormatter.ofPattern("EEE dd/MM", Locale.forLanguageTag("pt-BR")) }
  var selectedDate by remember { mutableStateOf(today) }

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
      Text("Agenda & Rotação", style = MaterialTheme.typography.titleLarge, color = OgLabel)

      // Mode selector: Sequential A->B->C vs Fixed Weekdays
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(OgSurface)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(9.dp))
            .background(if (preferences.rotationMode) OgAccent else Color.Transparent)
            .clickable { onSetRotationMode(true) }
            .padding(vertical = 10.dp),
        ) {
          Text(
            text = "Fila A → B → C",
            style = MaterialTheme.typography.labelLarge,
            color = if (preferences.rotationMode) OgOnAccent else OgLabel2,
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(9.dp))
            .background(if (!preferences.rotationMode) OgAccent else Color.Transparent)
            .clickable { onSetRotationMode(false) }
            .padding(vertical = 10.dp),
        ) {
          Text(
            text = "Dias da semana",
            style = MaterialTheme.typography.labelLarge,
            color = if (!preferences.rotationMode) OgOnAccent else OgLabel2,
          )
        }
      }

      Text(
        text = if (preferences.rotationMode) {
          "Avança automaticamente para a próxima rotina após cada treino concluído, sem depender do dia da semana."
        } else {
          "Usa os dias configurados nas rotinas e cai na sequência A → B → C nos dias livres."
        },
        style = MaterialTheme.typography.bodySmall,
        color = OgLabel2,
      )

      HorizontalDivider(thickness = 0.5.dp, color = OgHairline)

      Text("MOVER SESSÃO PARA OUTRO DIA", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(days, key = { _, d -> d.toString() }) { idx, date ->
          val isSelected = date == selectedDate
          val hasOverride = preferences.movedSessions.containsKey(date.toString())
          val label = when (idx) {
            0 -> "Hoje"
            1 -> "Amanhã"
            else -> date.format(dayFormatter).replaceFirstChar { it.uppercase() }
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(if (isSelected) OgAccent else OgSurface)
              .border(
                width = if (hasOverride && !isSelected) 0.75.dp else 0.dp,
                color = if (hasOverride && !isSelected) OgLabel2 else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
              )
              .clickable { selectedDate = date }
              .padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelMedium,
              color = if (isSelected) OgOnAccent else OgLabel,
            )
          }
        }
      }

      val currentOverrideId = preferences.movedSessions[selectedDate.toString()]
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        routines.forEach { r ->
          val isPicked = currentOverrideId == r.id
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(if (isPicked) OgAccent else OgSurface)
              .clickable {
                onMoveSessionForDate(selectedDate.toString(), if (isPicked) null else r.id)
              }
              .padding(horizontal = 14.dp, vertical = 9.dp),
          ) {
            Text(
              text = r.name,
              style = MaterialTheme.typography.labelLarge,
              color = if (isPicked) OgOnAccent else OgLabel,
            )
          }
        }
        if (currentOverrideId != null) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(OgSurface2)
              .clickable { onMoveSessionForDate(selectedDate.toString(), null) }
              .padding(horizontal = 12.dp, vertical = 9.dp),
          ) {
            Text("Limpar dia", style = MaterialTheme.typography.labelMedium, color = OgLabel2)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StarterTemplateSheet(
  hasExistingRoutines: Boolean,
  onDismiss: () -> Unit,
  onApply: (StarterTemplate, replaceExisting: Boolean) -> Unit,
) {
  var pendingTemplate by remember { mutableStateOf<StarterTemplate?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = OgBgElevated,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Templates prontos", style = MaterialTheme.typography.titleLarge, color = OgLabel)
      Text(
        text = "Todos os exercícios, séries e descansos ficam 100% editáveis depois.",
        style = MaterialTheme.typography.bodySmall,
        color = OgLabel2,
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface),
      ) {
        StarterTemplate.entries.forEachIndexed { idx, tpl ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                if (hasExistingRoutines) {
                  pendingTemplate = tpl
                } else {
                  onApply(tpl, false)
                }
              }
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(tpl.titlePt, style = MaterialTheme.typography.titleSmall, color = OgLabel)
              Text(tpl.subtitlePt, style = MaterialTheme.typography.bodySmall, color = OgLabel2)
            }
            Icon(Icons.Default.Add, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(18.dp))
          }
          if (idx < StarterTemplate.entries.lastIndex) {
            HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 16.dp))
          }
        }
      }
    }
  }

  pendingTemplate?.let { tpl ->
    AlertDialog(
      containerColor = OgSurface,
      onDismissRequest = { pendingTemplate = null },
      title = { Text("Aplicar ${tpl.titlePt}", color = OgLabel) },
      text = { Text("Deseja adicionar as rotinas junto às existentes ou substituir seu plano atual?", color = OgLabel2) },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
          onClick = {
            pendingTemplate = null
            onApply(tpl, false)
          },
        ) { Text("Adicionar") }
      },
      dismissButton = {
        TextButton(onClick = {
          pendingTemplate = null
          onApply(tpl, true)
        }) { Text("Substituir", color = OgDanger) }
      },
    )
  }
}
