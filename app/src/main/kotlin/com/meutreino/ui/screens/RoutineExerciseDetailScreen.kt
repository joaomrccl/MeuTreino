package com.meutreino.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.meutreino.data.AnatomicalMuscle
import com.meutreino.data.Exercise
import com.meutreino.data.ExerciseCategory
import com.meutreino.data.ExerciseOverride
import com.meutreino.data.PlannedSet
import com.meutreino.data.ProgressionRule
import com.meutreino.data.ProgressionRuleType
import com.meutreino.data.RoutineExercise
import com.meutreino.data.SetType
import com.meutreino.data.TrackingMode
import com.meutreino.data.WorkoutMath
import com.meutreino.ui.components.ExerciseAnimationBox
import com.meutreino.ui.components.ExerciseThumbnail
import com.meutreino.ui.components.MusclePickerBottomSheet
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
import com.meutreino.ui.theme.OgSurface
import com.meutreino.ui.theme.OgSurface2
import com.meutreino.ui.theme.OgSurface3

private data class EditableSetRow(
  val primaryText: String,
  val secondaryText: String,
  val setType: SetType = SetType.NORMAL,
  val restSecOverride: Int? = null,
  val rir: Int? = null,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineExerciseDetailScreen(
  exercise: Exercise,
  routineExercise: RoutineExercise,
  allExercises: List<Exercise>,
  findExercise: (String) -> Exercise?,
  onSave: (updatedItem: RoutineExercise, updatedOverride: ExerciseOverride) -> Unit,
  onDelete: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val view = LocalView.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var detailsExpanded by remember { mutableStateOf(false) }
  var exerciseName by remember(exercise.id) { mutableStateOf(exercise.name) }
  var category by remember(exercise.id) { mutableStateOf(exercise.category) }
  var primaryMuscles by remember(exercise.id) { mutableStateOf(exercise.resolvedPrimaryMuscles) }
  var backupExerciseId by remember(routineExercise) { mutableStateOf(routineExercise.backupExerciseId) }
  var supersetGroupId by remember(routineExercise) { mutableStateOf(routineExercise.supersetGroupId) }
  var isUnilateral by remember(routineExercise) { mutableStateOf(routineExercise.isUnilateral) }
  var isBodyweightWeighted by remember(routineExercise) { mutableStateOf(routineExercise.isBodyweightWeighted) }
  var progressionRule by remember(routineExercise) {
    mutableStateOf(ProgressionRule.decode(routineExercise.progressionRuleJson))
  }

  var trackingMode by remember(routineExercise) { mutableStateOf(routineExercise.trackingMode) }
  var repsUnit by remember(routineExercise) {
    mutableStateOf(
      if (routineExercise.trackingMode == TrackingMode.REPS) routineExercise.secondaryUnit.ifBlank { "Kg" } else "Kg"
    )
  }
  var timeUnit by remember(routineExercise) {
    mutableStateOf(
      if (routineExercise.trackingMode == TrackingMode.TIME) routineExercise.secondaryUnit.ifBlank { "Km" } else "Km"
    )
  }
  var restSec by remember(routineExercise) { mutableIntStateOf(routineExercise.restSec) }

  // Independent lists for Reps and Time: the inactive mode starts empty (0 rows)
  var repsRows by remember(routineExercise) {
    mutableStateOf<List<EditableSetRow>>(
      if (routineExercise.trackingMode == TrackingMode.REPS) {
        routineExercise.effectivePlannedSets.map { ps ->
          EditableSetRow(
            primaryText = ps.reps?.toString().orEmpty(),
            secondaryText = ps.value?.let { WorkoutMath.formatWeight(it) }.orEmpty(),
            setType = ps.setType,
            restSecOverride = ps.restSec,
            rir = ps.rir,
          )
        }
      } else {
        emptyList()
      }
    )
  }
  var timeRows by remember(routineExercise) {
    mutableStateOf<List<EditableSetRow>>(
      if (routineExercise.trackingMode == TrackingMode.TIME) {
        routineExercise.effectivePlannedSets.map { ps ->
          EditableSetRow(
            primaryText = ps.durationSec?.let { WorkoutMath.formatSeconds(it) }.orEmpty(),
            secondaryText = ps.value?.let { WorkoutMath.formatWeight(it) }.orEmpty(),
            setType = ps.setType,
            restSecOverride = ps.restSec,
            rir = ps.rir,
          )
        }
      } else {
        emptyList()
      }
    )
  }

  val activeRows = if (trackingMode == TrackingMode.REPS) repsRows else timeRows
  val secondaryUnit = if (trackingMode == TrackingMode.REPS) repsUnit else timeUnit
  fun updateActiveRows(next: List<EditableSetRow>) {
    if (trackingMode == TrackingMode.REPS) repsRows = next else timeRows = next
  }

  var showCategorySheet by remember { mutableStateOf(false) }
  var showMuscleSheet by remember { mutableStateOf(false) }
  var showRestSheet by remember { mutableStateOf(false) }
  var restPickerSetIndex by remember { mutableStateOf<Int?>(null) }
  var showPerSetRest by remember(routineExercise) {
    mutableStateOf(routineExercise.plannedSets.any { it.restSec != null })
  }
  var showBackupPicker by remember { mutableStateOf(false) }
  var showProgressionSheet by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = OgBg,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(OgBg)
          .statusBarsPadding()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = OgLabel)
        }
        Spacer(Modifier.weight(1f))
        Surface(
          color = Color(0xFF281818),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onDelete),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = OgDanger, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Excluir", style = MaterialTheme.typography.labelLarge, color = OgDanger)
          }
        }
        Spacer(Modifier.width(10.dp))
        Button(
          onClick = {
            // If user opened the other mode and left it empty, preserve the non-empty mode
            val effectiveMode = when {
              activeRows.isNotEmpty() -> trackingMode
              trackingMode == TrackingMode.TIME && repsRows.isNotEmpty() -> TrackingMode.REPS
              trackingMode == TrackingMode.REPS && timeRows.isNotEmpty() -> TrackingMode.TIME
              else -> trackingMode
            }
            val chosenRows = if (effectiveMode == TrackingMode.REPS) repsRows else timeRows
            val chosenUnit = if (effectiveMode == TrackingMode.REPS) repsUnit else timeUnit

            val planned = chosenRows.map { row ->
              if (effectiveMode == TrackingMode.TIME) {
                PlannedSet(
                  reps = null,
                  durationSec = WorkoutMath.parseDurationInput(row.primaryText),
                  value = row.secondaryText.replace(',', '.').toFloatOrNull(),
                  setType = row.setType,
                  restSec = row.restSecOverride,
                  rir = row.rir,
                )
              } else {
                PlannedSet(
                  reps = row.primaryText.toIntOrNull()?.coerceAtLeast(1),
                  durationSec = null,
                  value = row.secondaryText.replace(',', '.').toFloatOrNull(),
                  setType = row.setType,
                  restSec = row.restSecOverride,
                  rir = row.rir,
                )
              }
            }

            val firstReps = planned.firstOrNull()?.reps ?: routineExercise.reps
            val updatedItem = routineExercise.copy(
              sets = planned.size.coerceAtLeast(1),
              reps = firstReps,
              repsMin = null,
              repsMax = null,
              restSec = restSec.coerceIn(0, 900),
              lastToFailure = planned.lastOrNull()?.setType == SetType.FAILURE,
              trackingMode = effectiveMode,
              secondaryUnit = chosenUnit,
              plannedSets = planned,
              backupExerciseId = backupExerciseId,
              supersetGroupId = supersetGroupId,
              isUnilateral = isUnilateral,
              isBodyweightWeighted = isBodyweightWeighted,
              progressionRuleJson = progressionRule.encode(),
            )
            val override = ExerciseOverride(
              exerciseId = exercise.id,
              name = exerciseName.trim().ifBlank { exercise.name },
              category = category,
              primaryMuscles = primaryMuscles.map { it.key },
            )
            onSave(updatedItem, override)
          },
          colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
        ) {
          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Concluir", style = MaterialTheme.typography.labelLarge)
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 14.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Smoothly animated collapsible top card
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
      ) {
        AnimatedContent(
          targetState = detailsExpanded,
          transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
          label = "exercise_header_toggle",
        ) { expanded ->
          if (!expanded) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                  Text(
                    text = exerciseName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0A0A0C),
                  )
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = category.labelPt.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF71717A),
                  )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFE4E4E7))
                    .clickable { detailsExpanded = true },
                ) {
                  Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "Expandir detalhes",
                    tint = Color(0xFF18181B),
                    modifier = Modifier.size(22.dp),
                  )
                }
              }

              // Instant WebP + cached TextureView MP4 (zero black flash)
              ExerciseAnimationBox(
                exercise = exercise,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(185.dp),
              )

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                val chips = primaryMuscles.ifEmpty { listOfNotNull(AnatomicalMuscle.fromRawMuscle(exercise.target)) }
                chips.forEach { m ->
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(14.dp))
                      .background(Color(0xFF1C1C1E))
                      .clickable { showMuscleSheet = true }
                      .padding(horizontal = 12.dp, vertical = 5.dp),
                  ) {
                    Text(
                      text = m.labelPt,
                      style = MaterialTheme.typography.labelMedium,
                      color = Color.White,
                    )
                  }
                }
              }
            }
          } else {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(OgSurface)
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Detalhes do exercício",
                  style = MaterialTheme.typography.titleMedium,
                  color = OgLabel2,
                )
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(OgSurface2)
                    .clickable { detailsExpanded = false },
                ) {
                  Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = "Recolher detalhes",
                    tint = OgLabel,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }

              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color(0xFF121214))
                  .padding(horizontal = 14.dp, vertical = 14.dp),
              ) {
                BasicTextField(
                  value = exerciseName,
                  onValueChange = { exerciseName = it },
                  singleLine = true,
                  cursorBrush = SolidColor(OgLabel),
                  textStyle = MaterialTheme.typography.titleMedium.copy(color = OgLabel),
                  modifier = Modifier.fillMaxWidth(),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                ExerciseThumbnail(exercise = exercise, size = 82.dp)

                Row(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF121214))
                    .clickable { showCategorySheet = true }
                    .padding(horizontal = 14.dp, vertical = 16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = categoryIcon(category),
                    contentDescription = null,
                    tint = OgLabel,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(Modifier.width(10.dp))
                  Column(Modifier.weight(1f)) {
                    Text("Categoria", style = MaterialTheme.typography.labelSmall, color = OgLabel3)
                    Text(category.labelPt, style = MaterialTheme.typography.titleMedium, color = OgLabel)
                  }
                  Icon(Icons.Default.ChevronRight, contentDescription = null, tint = OgLabel2)
                }
              }

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color(0xFF121214))
                  .clickable { showMuscleSheet = true }
                  .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(OgAnatomicalRed))
                    Text("PRIMÁRIOS", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
                  }
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    if (primaryMuscles.isEmpty()) {
                      Text("Toque para selecionar", style = MaterialTheme.typography.bodySmall, color = OgLabel3)
                    } else {
                      primaryMuscles.forEach { m ->
                        Box(
                          modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(OgSurface2)
                            .border(0.75.dp, OgSurface3, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                          Text(m.labelPt, style = MaterialTheme.typography.labelMedium, color = OgLabel)
                        }
                      }
                    }
                  }
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = OgLabel2)
              }

              // Reserve / backup exercise selector (1-tap swap during active workout)
              val backupEx = remember(backupExerciseId) { backupExerciseId?.let { findExercise(it) } }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color(0xFF121214))
                  .clickable { showBackupPicker = true }
                  .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                  Text("EXERCÍCIO RESERVA", style = MaterialTheme.typography.labelSmall, color = OgLabel3)
                  Text(
                    text = backupEx?.name ?: "Nenhum (opcional · troca em 1 toque)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (backupEx != null) OgLabel else OgLabel2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (backupEx != null) {
                  IconButton(
                    onClick = { backupExerciseId = null },
                    modifier = Modifier.size(30.dp),
                  ) {
                    Icon(Icons.Default.Close, contentDescription = "Remover reserva", tint = OgLabel2, modifier = Modifier.size(16.dp))
                  }
                } else {
                  Icon(Icons.Default.ChevronRight, contentDescription = null, tint = OgLabel2)
                }
              }

              // Superset group selector (compact monochrome pills)
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color(0xFF121214))
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text("SUPERSET (AGRUPAR EXERCÍCIOS)", style = MaterialTheme.typography.labelSmall, color = OgLabel3)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  val groups = listOf(null, "A", "B", "C", "D")
                  groups.forEach { g ->
                    val sel = supersetGroupId == g
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) OgAccent else OgSurface2)
                        .clickable { supersetGroupId = g }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                      Text(
                        text = g ?: "Nenhum",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (sel) OgOnAccent else OgLabel2,
                      )
                    }
                  }
                }
              }

              // Unilateral & Bodyweight + extra load toggles
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isUnilateral) OgAccent else Color(0xFF121214))
                    .clickable { isUnilateral = !isUnilateral }
                    .padding(vertical = 11.dp, horizontal = 8.dp),
                ) {
                  Text(
                    text = "Unilateral (por lado)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isUnilateral) OgOnAccent else OgLabel2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isBodyweightWeighted) OgAccent else Color(0xFF121214))
                    .clickable { isBodyweightWeighted = !isBodyweightWeighted }
                    .padding(vertical = 11.dp, horizontal = 8.dp),
                ) {
                  Text(
                    text = "Corporal + lastro",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBodyweightWeighted) OgOnAccent else OgLabel2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              // Progression rule selector (optional, collapsed inside Details)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color(0xFF121214))
                  .clickable { showProgressionSheet = true }
                  .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(Modifier.weight(1f)) {
                  Text("PROGRESSÃO AUTOMÁTICA", style = MaterialTheme.typography.labelSmall, color = OgLabel3)
                  Text(
                    text = progressionRule.shortLabel(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (progressionRule.type != ProgressionRuleType.NONE) OgLabel else OgLabel2,
                  )
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = OgLabel2)
              }
            }
          }
        }
      }

      // Sets table card
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(OgSurface)
          .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFF121214))
              .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(width = 34.dp, height = 28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (trackingMode == TrackingMode.REPS) OgAccent else Color.Transparent)
                .clickable { trackingMode = TrackingMode.REPS },
            ) {
              Icon(
                Icons.Default.FitnessCenter,
                contentDescription = "Repetições",
                tint = if (trackingMode == TrackingMode.REPS) OgOnAccent else OgLabel2,
                modifier = Modifier.size(16.dp),
              )
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(width = 34.dp, height = 28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (trackingMode == TrackingMode.TIME) OgAccent else Color.Transparent)
                .clickable { trackingMode = TrackingMode.TIME },
            ) {
              Icon(
                Icons.Default.Timer,
                contentDescription = "Tempo",
                tint = if (trackingMode == TrackingMode.TIME) OgOnAccent else OgLabel2,
                modifier = Modifier.size(16.dp),
              )
            }
          }

          Text(
            text = if (trackingMode == TrackingMode.REPS) "Reps" else "Tempo",
            style = MaterialTheme.typography.titleSmall,
            color = OgLabel2,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .clickable {
                if (trackingMode == TrackingMode.REPS) {
                  repsUnit = if (repsUnit == "Kg") "Lb" else "Kg"
                } else {
                  timeUnit = when (timeUnit) {
                    "Km" -> "m"
                    "m" -> "Kg"
                    else -> "Km"
                  }
                }
              }
              .padding(vertical = 4.dp),
          ) {
            Text(secondaryUnit, style = MaterialTheme.typography.titleSmall, color = OgLabel2)
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(16.dp))
          }
        }

        if (activeRows.isEmpty()) {
          Text(
            text = if (trackingMode == TrackingMode.TIME) {
              "Nenhuma série por tempo. Toque em \"Adicionar série\" abaixo."
            } else {
              "Nenhuma série adicionada. Toque em \"Adicionar série\" abaixo."
            },
            style = MaterialTheme.typography.bodySmall,
            color = OgLabel3,
            textAlign = TextAlign.Center,
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 12.dp),
          )
        }

        activeRows.forEachIndexed { idx, row ->
          key(trackingMode, idx, activeRows.size) {
            val dismissState = rememberSwipeToDismissBoxState()
            LaunchedEffect(dismissState.currentValue) {
              when (dismissState.currentValue) {
                SwipeToDismissBoxValue.EndToStart -> {
                  view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                  val removedRow = row
                  val removedMode = trackingMode
                  updateActiveRows(activeRows.filterIndexed { i, _ -> i != idx })
                  scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val res = snackbarHostState.showSnackbar(
                      message = "Série removida",
                      actionLabel = "Desfazer",
                      duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                      if (removedMode == TrackingMode.REPS) {
                        val next = repsRows.toMutableList()
                        next.add(idx.coerceIn(0, next.size), removedRow)
                        repsRows = next
                      } else {
                        val next = timeRows.toMutableList()
                        next.add(idx.coerceIn(0, next.size), removedRow)
                        timeRows = next
                      }
                    }
                  }
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                  val next = activeRows.toMutableList().apply { add(idx + 1, row.copy()) }
                  updateActiveRows(next)
                  dismissState.reset()
                }
                SwipeToDismissBoxValue.Settled -> Unit
              }
            }
            SwipeToDismissBox(
              state = dismissState,
              enableDismissFromStartToEnd = true,
              enableDismissFromEndToStart = true,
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
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(OgSurface),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                val badgeBg = when (row.setType) {
                  SetType.NORMAL -> OgSurface2
                  SetType.WARMUP -> OgSurface3
                  SetType.DROP -> OgSurface2
                  SetType.FAILURE -> OgAnatomicalRedSoft
                  SetType.REST_PAUSE -> OgSurface3
                }
                val badgeText = when (row.setType) {
                  SetType.NORMAL -> OgLabel
                  SetType.WARMUP -> OgLabel
                  SetType.DROP -> OgLabel
                  SetType.FAILURE -> OgAnatomicalRed
                  SetType.REST_PAUSE -> OgLabel
                }
                val badgeBorder = when (row.setType) {
                  SetType.DROP -> OgLabel2.copy(alpha = 0.55f)
                  SetType.FAILURE -> OgAnatomicalRed.copy(alpha = 0.65f)
                  SetType.REST_PAUSE -> OgLabel.copy(alpha = 0.7f)
                  else -> Color.Transparent
                }
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(width = 42.dp, height = 42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeBg)
                    .border(0.75.dp, badgeBorder, RoundedCornerShape(10.dp))
                    .clickable {
                      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                      updateActiveRows(
                        activeRows.mapIndexed { i, old ->
                          if (i == idx) old.copy(setType = old.setType.next()) else old
                        }
                      )
                    },
                ) {
                  Text(
                    text = row.setType.badge.ifEmpty { "${idx + 1}" },
                    style = MaterialTheme.typography.titleSmall,
                    color = badgeText,
                  )
                }

                SetCellInput(
                  value = row.primaryText,
                  placeholder = if (trackingMode == TrackingMode.REPS) "12" else "-",
                  keyboardType = if (trackingMode == TrackingMode.REPS) KeyboardType.Number else KeyboardType.Text,
                  onValueChange = { v ->
                    val clean = if (trackingMode == TrackingMode.REPS) {
                      v.filter { it.isDigit() }.take(4)
                    } else {
                      v.filter { it.isDigit() || it == ':' }.take(5)
                    }
                    updateActiveRows(activeRows.mapIndexed { i, old -> if (i == idx) old.copy(primaryText = clean) else old })
                  },
                  modifier = Modifier.weight(1f),
                )

                SetCellInput(
                  value = row.secondaryText,
                  placeholder = "-",
                  keyboardType = KeyboardType.Decimal,
                  onValueChange = { v ->
                    val clean = v.replace(',', '.').filter { it.isDigit() || it == '.' }.take(6)
                    updateActiveRows(activeRows.mapIndexed { i, old -> if (i == idx) old.copy(secondaryText = clean) else old })
                  },
                  modifier = Modifier.weight(1f),
                )

                if (showPerSetRest) {
                  val effectiveRowRest = row.restSecOverride ?: restSec
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .clip(RoundedCornerShape(9.dp))
                      .background(if (row.restSecOverride != null) OgSurface3 else Color(0xFF121214))
                      .clickable {
                        restPickerSetIndex = idx
                        showRestSheet = true
                      }
                      .padding(horizontal = 8.dp, vertical = 11.dp),
                  ) {
                    Text(
                      text = if (effectiveRowRest <= 0) "Off" else WorkoutMath.formatSeconds(effectiveRowRest),
                      style = MaterialTheme.typography.labelSmall,
                      color = if (row.restSecOverride != null) OgLabel else OgLabel2,
                    )
                  }
                }
              }
            }
          }
        }

        if (activeRows.isNotEmpty()) {
          Text(
            text = "Toque no nº (W/D/F/RP) · ← excluir · → duplicar",
            style = MaterialTheme.typography.labelSmall,
            color = OgLabel3,
          )
        }

        Spacer(Modifier.height(2.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .border(1.dp, OgSurface3, RoundedCornerShape(12.dp))
              .clickable {
                val last = activeRows.lastOrNull()
                updateActiveRows(
                  activeRows + EditableSetRow(
                    primaryText = last?.primaryText.orEmpty(),
                    secondaryText = last?.secondaryText.orEmpty(),
                  )
                )
              }
              .padding(vertical = 12.dp),
          ) {
            Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = OgLabel, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Adicionar série", style = MaterialTheme.typography.labelLarge, color = OgLabel, maxLines = 1)
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(OgSurface2)
              .clickable {
                restPickerSetIndex = null
                showRestSheet = true
              }
              .padding(horizontal = 12.dp, vertical = 12.dp),
          ) {
            Icon(Icons.Default.Timer, contentDescription = null, tint = OgLabel, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Descanso: ${WorkoutMath.formatRestLabel(restSec)}",
              style = MaterialTheme.typography.labelMedium,
              color = OgLabel,
              maxLines = 1,
            )
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(16.dp))
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }

  if (showCategorySheet) {
    ModalBottomSheet(
      onDismissRequest = { showCategorySheet = false },
      containerColor = OgBgElevated,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Categoria do exercício", style = MaterialTheme.typography.titleLarge, color = OgLabel)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OgSurface),
        ) {
          ExerciseCategory.entries.forEachIndexed { idx, cat ->
            val selected = cat == category
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  category = cat
                  showCategorySheet = false
                }
                .padding(horizontal = 16.dp, vertical = 15.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = categoryIcon(cat),
                contentDescription = null,
                tint = if (selected) OgLabel else OgLabel2,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(14.dp))
              Text(
                text = cat.labelPt,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) OgLabel else OgLabel2,
                modifier = Modifier.weight(1f),
              )
              if (selected) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(OgAccent),
                ) {
                  Icon(Icons.Default.Check, contentDescription = null, tint = OgOnAccent, modifier = Modifier.size(14.dp))
                }
              }
            }
            if (idx < ExerciseCategory.entries.lastIndex) {
              HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 50.dp))
            }
          }
        }
      }
    }
  }

  if (showMuscleSheet) {
    MusclePickerBottomSheet(
      initialSelected = primaryMuscles,
      onDismiss = { showMuscleSheet = false },
      onApply = { picked ->
        primaryMuscles = picked
        showMuscleSheet = false
      },
    )
  }

  if (showBackupPicker) {
    BackupExercisePickerSheet(
      exercises = allExercises,
      excludeId = exercise.id,
      onDismiss = { showBackupPicker = false },
      onPick = { picked ->
        backupExerciseId = picked.id
        showBackupPicker = false
      },
    )
  }

  if (showProgressionSheet) {
    ProgressionRuleSheet(
      initial = progressionRule,
      onDismiss = { showProgressionSheet = false },
      onSave = { updated ->
        progressionRule = updated
        showProgressionSheet = false
      },
    )
  }

  if (showRestSheet) {
    val presets = listOf(0, 30, 45, 60, 90, 120, 180, 240, 300, 600, 900)
    val targetIdx = restPickerSetIndex
    val currentRestVal = if (targetIdx != null && targetIdx in activeRows.indices) {
      activeRows[targetIdx].restSecOverride ?: restSec
    } else {
      restSec
    }
    fun applyRestVal(nextSec: Int) {
      val clamped = nextSec.coerceIn(0, 900)
      if (targetIdx != null && targetIdx in activeRows.indices) {
        updateActiveRows(activeRows.mapIndexed { i, old -> if (i == targetIdx) old.copy(restSecOverride = clamped) else old })
      } else {
        restSec = clamped
      }
    }
    ModalBottomSheet(
      onDismissRequest = {
        showRestSheet = false
        restPickerSetIndex = null
      },
      containerColor = OgBgElevated,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = if (targetIdx != null) "Descanso · Série ${targetIdx + 1}" else "Tempo de descanso",
            style = MaterialTheme.typography.titleLarge,
            color = OgLabel,
          )
          if (targetIdx == null) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (showPerSetRest) OgAccent else OgSurface2)
                .clickable { showPerSetRest = !showPerSetRest }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = if (showPerSetRest) "Por série: ON" else "Por série",
                style = MaterialTheme.typography.labelSmall,
                color = if (showPerSetRest) OgOnAccent else OgLabel2,
              )
            }
          }
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OgSurface)
            .padding(horizontal = 14.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(OgSurface2)
                .clickable { applyRestVal(currentRestVal - 60) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
              Text("-1m", style = MaterialTheme.typography.labelMedium, color = OgLabel2)
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(OgSurface2)
                .clickable { applyRestVal(currentRestVal - 15) },
            ) {
              Icon(Icons.Default.Remove, contentDescription = "-15s", tint = OgLabel)
            }
          }
          Text(
            text = WorkoutMath.formatRestLabel(currentRestVal),
            style = MaterialTheme.typography.headlineSmall,
            color = OgLabel,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(OgSurface2)
                .clickable { applyRestVal(currentRestVal + 15) },
            ) {
              Icon(Icons.Default.Add, contentDescription = "+15s", tint = OgLabel)
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(OgSurface2)
                .clickable { applyRestVal(currentRestVal + 60) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
              Text("+1m", style = MaterialTheme.typography.labelMedium, color = OgLabel2)
            }
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          presets.forEach { sec ->
            val sel = sec == currentRestVal
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (sel) OgAccent else OgSurface)
                .clickable {
                  applyRestVal(sec)
                  showRestSheet = false
                  restPickerSetIndex = null
                }
                .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
              Text(
                text = WorkoutMath.formatRestLabel(sec),
                style = MaterialTheme.typography.labelLarge,
                color = if (sel) OgOnAccent else OgLabel,
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupExercisePickerSheet(
  exercises: List<Exercise>,
  excludeId: String,
  onDismiss: () -> Unit,
  onPick: (Exercise) -> Unit,
) {
  var query by remember { mutableStateOf("") }
  val filtered by produceState(initialValue = emptyList<Exercise>(), exercises, query, excludeId) {
    value = withContext(Dispatchers.Default) {
      val q = query.trim().lowercase()
      val base = exercises.asSequence().filter { it.id != excludeId }
      val matched = if (q.isEmpty()) {
        base.take(80)
      } else {
        base.filter {
          it.name.lowercase().contains(q) ||
            it.nameEn.lowercase().contains(q) ||
            it.target.lowercase().contains(q)
        }.take(80)
      }
      matched.toList()
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = OgBgElevated,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Escolher exercício reserva", style = MaterialTheme.typography.titleLarge, color = OgLabel)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(OgSurface)
          .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
          if (query.isEmpty()) {
            Text("Buscar exercício substituto...", style = MaterialTheme.typography.bodyMedium, color = OgLabel3)
          }
          BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            cursorBrush = SolidColor(OgLabel),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .height(340.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(filtered, key = { it.id }) { ex ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(OgSurface)
              .clickable { onPick(ex) }
              .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ExerciseThumbnail(exercise = ex, size = 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
              Text(ex.name, style = MaterialTheme.typography.bodyMedium, color = OgLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
              if (ex.equipment.isNotBlank()) {
                Text(ex.equipment, style = MaterialTheme.typography.labelSmall, color = OgLabel2, maxLines = 1)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SetCellInput(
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
    textStyle = MaterialTheme.typography.titleMedium.copy(
      color = OgLabel,
      textAlign = TextAlign.Center,
    ),
    modifier = modifier
      .height(42.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(Color(0xFF121214)),
    decorationBox = { innerTextField ->
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        if (value.isEmpty()) {
          Text(
            text = placeholder,
            style = MaterialTheme.typography.titleMedium,
            color = OgLabel3,
            textAlign = TextAlign.Center,
          )
        }
        innerTextField()
      }
    },
  )
}

private fun categoryIcon(category: ExerciseCategory): ImageVector = when (category) {
  ExerciseCategory.STRENGTH -> Icons.Default.FitnessCenter
  ExerciseCategory.CARDIO -> Icons.Default.FavoriteBorder
  ExerciseCategory.ISOMETRIC -> Icons.Default.Timer
  ExerciseCategory.MOBILITY -> Icons.Default.SelfImprovement
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgressionRuleSheet(
  initial: ProgressionRule,
  onDismiss: () -> Unit,
  onSave: (ProgressionRule) -> Unit,
) {
  var selectedType by remember(initial) { mutableStateOf(initial.type) }
  var stepText by remember(initial) { mutableStateOf(WorkoutMath.formatWeight(initial.stepKg)) }
  var repsMinText by remember(initial) { mutableStateOf(initial.repsMin.toString()) }
  var repsMaxText by remember(initial) { mutableStateOf(initial.repsMax.toString()) }
  var setsMinText by remember(initial) { mutableStateOf(initial.setsMin.toString()) }
  var setsMaxText by remember(initial) { mutableStateOf(initial.setsMax.toString()) }
  var timeStepText by remember(initial) { mutableStateOf(initial.timeStepSec.toString()) }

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
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Progressão automática", style = MaterialTheme.typography.titleLarge, color = OgLabel)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface),
      ) {
        ProgressionRuleType.entries.forEachIndexed { idx, type ->
          val sel = type == selectedType
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { selectedType = type }
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(type.labelPt, style = MaterialTheme.typography.titleSmall, color = OgLabel)
              Text(type.descriptionPt, style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            }
            if (sel) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(22.dp)
                  .clip(CircleShape)
                  .background(OgAccent),
              ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = OgOnAccent, modifier = Modifier.size(14.dp))
              }
            }
          }
          if (idx < ProgressionRuleType.entries.lastIndex) {
            HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 14.dp))
          }
        }
      }

      if (selectedType != ProgressionRuleType.NONE && selectedType != ProgressionRuleType.TIME_PROGRESSION) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Incremento (kg)", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            SetCellInput(
              value = stepText,
              placeholder = "2.5",
              keyboardType = KeyboardType.Decimal,
              onValueChange = { stepText = it.replace(',', '.').filter { c -> c.isDigit() || c == '.' }.take(5) },
            )
          }
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Reps mín.", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            SetCellInput(
              value = repsMinText,
              placeholder = "8",
              keyboardType = KeyboardType.Number,
              onValueChange = { repsMinText = it.filter { c -> c.isDigit() }.take(3) },
            )
          }
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Reps máx.", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            SetCellInput(
              value = repsMaxText,
              placeholder = "12",
              keyboardType = KeyboardType.Number,
              onValueChange = { repsMaxText = it.filter { c -> c.isDigit() }.take(3) },
            )
          }
        }
      }

      if (selectedType == ProgressionRuleType.TRIPLE_PROGRESSION) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Séries mín.", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            SetCellInput(
              value = setsMinText,
              placeholder = "3",
              keyboardType = KeyboardType.Number,
              onValueChange = { setsMinText = it.filter { c -> c.isDigit() }.take(2) },
            )
          }
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Séries máx.", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            SetCellInput(
              value = setsMaxText,
              placeholder = "5",
              keyboardType = KeyboardType.Number,
              onValueChange = { setsMaxText = it.filter { c -> c.isDigit() }.take(2) },
            )
          }
        }
      }

      if (selectedType == ProgressionRuleType.TIME_PROGRESSION) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Incremento de tempo (segundos)", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
          SetCellInput(
            value = timeStepText,
            placeholder = "10",
            keyboardType = KeyboardType.Number,
            onValueChange = { timeStepText = it.filter { c -> c.isDigit() }.take(3) },
          )
        }
      }

      Button(
        onClick = {
          val rMin = (repsMinText.toIntOrNull() ?: 8).coerceIn(1, 100)
          val rMax = (repsMaxText.toIntOrNull() ?: 12).coerceIn(rMin, 150)
          val sMin = (setsMinText.toIntOrNull() ?: 3).coerceIn(1, 10)
          val sMax = (setsMaxText.toIntOrNull() ?: 5).coerceIn(sMin, 12)
          onSave(
            ProgressionRule(
              type = selectedType,
              stepKg = (stepText.toFloatOrNull() ?: 2.5f).coerceIn(0.5f, 20f),
              repsMin = rMin,
              repsMax = rMax,
              setsMin = sMin,
              setsMax = sMax,
              timeStepSec = (timeStepText.toIntOrNull() ?: 10).coerceIn(5, 300),
            )
          )
        },
        colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Aplicar regra")
      }
    }
  }
}
