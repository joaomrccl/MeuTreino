package com.meutreino.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meutreino.data.AnalyticsEngine
import com.meutreino.data.AnalyticsSnapshot
import com.meutreino.data.AnnualHeatmapDay
import com.meutreino.data.Exercise
import com.meutreino.data.LoggedSet
import com.meutreino.data.MuscleMapMode
import com.meutreino.data.Routine
import com.meutreino.data.SetType
import com.meutreino.data.WorkoutMath
import com.meutreino.data.WorkoutSession
import com.meutreino.ui.components.AnatomicalHeatmapBodyMap
import com.meutreino.ui.components.ExerciseThumbnail
import com.meutreino.ui.theme.OgAccent
import com.meutreino.ui.theme.OgAnatomicalRed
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
  sessions: List<WorkoutSession>,
  routines: List<Routine>,
  exercises: List<Exercise>,
  referenceBodyWeightKg: Float?,
  findExercise: (String) -> Exercise?,
  onSetReferenceBodyWeight: (Float?) -> Unit,
  onUpdateSession: (WorkoutSession) -> Unit,
  onLogManualSession: (WorkoutSession) -> Unit,
  onDeleteSession: (Long) -> Unit,
) {
  var mapMode by remember { mutableStateOf(MuscleMapMode.VOLUME) }
  var editingSession by remember { mutableStateOf<WorkoutSession?>(null) }
  var showManualLogSheet by remember { mutableStateOf(false) }
  var showBodyWeightDialog by remember { mutableStateOf(false) }

  // All heavy analytics run off Main Thread on Dispatchers.Default
  val snapshot by produceState(
    initialValue = AnalyticsSnapshot(),
    key1 = sessions,
    key2 = exercises,
    key3 = referenceBodyWeightKg,
  ) {
    value = withContext(Dispatchers.Default) {
      AnalyticsEngine.compute(
        sessions = sessions,
        exercises = exercises,
        referenceBodyWeightKg = referenceBodyWeightKg,
      )
    }
  }

  val slugColors = remember(snapshot.muscleEntries, mapMode) {
    val map = mutableMapOf<String, Color>()
    val neutral = Color(0xFF4A4A4F)
    val recoveredLight = Color(0xFFD4D4D8)
    when (mapMode) {
      MuscleMapMode.VOLUME -> {
        val maxSets = snapshot.muscleEntries.maxOfOrNull { it.weeklySets }?.coerceAtLeast(10f) ?: 10f
        for (entry in snapshot.muscleEntries) {
          if (entry.weeklySets <= 0f) continue
          val intensity = (entry.weeklySets / maxSets).coerceIn(0.2f, 1f)
          val color = lerp(Color(0xFF6B3E3C), OgAnatomicalRed, intensity)
          for (slug in entry.muscle.bodySlugs) {
            map[slug] = color
          }
        }
      }

      MuscleMapMode.RECOVERY -> {
        for (entry in snapshot.muscleEntries) {
          val color = when {
            entry.hoursSinceLastTrained == null -> recoveredLight
            entry.recoveryPct >= 85 -> recoveredLight
            entry.recoveryPct >= 50 -> lerp(OgAnatomicalRed, recoveredLight, (entry.recoveryPct - 50f) / 35f)
            else -> OgAnatomicalRed
          }
          for (slug in entry.muscle.bodySlugs) {
            val existing = map[slug]
            if (existing == null || entry.recoveryPct < 85) {
              map[slug] = color
            }
          }
        }
      }

      MuscleMapMode.UNTRAINED -> {
        for (entry in snapshot.muscleEntries) {
          val color = if (entry.isUntrained14d) OgAnatomicalRed else neutral
          for (slug in entry.muscle.bodySlugs) {
            if (entry.isUntrained14d) {
              map[slug] = color
            } else if (slug !in map) {
              map[slug] = neutral
            }
          }
        }
      }
    }
    map
  }

  val dateFmt = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(OgBg),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item(key = "header") {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Análises", style = MaterialTheme.typography.headlineLarge, color = OgLabel)
        Text(
          text = "Mapa muscular, consistência anual, balanço e histórico",
          style = MaterialTheme.typography.bodySmall,
          color = OgLabel2,
        )
      }
    }

    // KPI summary row (Tonnage + Sessions + Sets + Active days)
    item(key = "kpis") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val tonnageLabel = if (snapshot.totalTonnageKg >= 1000.0) {
          String.format(Locale.US, "%.1ft", snapshot.totalTonnageKg / 1000.0)
        } else {
          "${snapshot.totalTonnageKg.toInt()}kg"
        }
        StatMiniCard("Tonelagem", tonnageLabel, Modifier.weight(1f))
        StatMiniCard("Treinos", snapshot.totalSessions.toString(), Modifier.weight(1f))
        StatMiniCard("Séries", snapshot.totalSets.toString(), Modifier.weight(1f))
        StatMiniCard("30 dias", "${snapshot.activeDaysLast30}d", Modifier.weight(1f))
      }
    }

    // 3-Mode Muscle Map Card
    item(key = "muscle_map") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(OgSurface)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("MAPA MUSCULAR", style = MaterialTheme.typography.labelSmall, color = OgLabel2)

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF121214))
            .padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          MuscleMapMode.entries.forEach { mode ->
            val sel = mode == mapMode
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(if (sel) OgAccent else Color.Transparent)
                .clickable { mapMode = mode }
                .padding(vertical = 8.dp),
            ) {
              Text(
                text = mode.labelPt,
                style = MaterialTheme.typography.labelSmall,
                color = if (sel) OgOnAccent else OgLabel2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        AnatomicalHeatmapBodyMap(
          slugColors = slugColors,
          modifier = Modifier.fillMaxWidth(),
        )

        // Compact legend & top items for selected mode
        when (mapMode) {
          MuscleMapMode.VOLUME -> {
            val top = remember(snapshot.muscleEntries) {
              snapshot.muscleEntries.filter { it.weeklySets > 0f }.sortedByDescending { it.weeklySets }.take(6)
            }
            if (top.isEmpty()) {
              Text("Sem séries registradas nos últimos 7 dias.", style = MaterialTheme.typography.bodySmall, color = OgLabel3)
            } else {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                top.forEach { entry ->
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(9.dp))
                      .background(OgSurface2)
                      .padding(horizontal = 10.dp, vertical = 5.dp),
                  ) {
                    Text(
                      text = "${entry.muscle.labelPt}: ${WorkoutMath.formatWeight(entry.weeklySets)}s",
                      style = MaterialTheme.typography.labelSmall,
                      color = OgLabel,
                    )
                  }
                }
              }
            }
          }

          MuscleMapMode.RECOVERY -> {
            val fatigued = remember(snapshot.muscleEntries) {
              snapshot.muscleEntries.filter { it.hoursSinceLastTrained != null && it.recoveryPct < 95 }
                .sortedBy { it.recoveryPct }
                .take(6)
            }
            if (fatigued.isEmpty()) {
              Text("Todos os grupos musculares recuperados (100%).", style = MaterialTheme.typography.bodySmall, color = OgLabel2)
            } else {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                fatigued.forEach { entry ->
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(9.dp))
                      .background(OgSurface2)
                      .padding(horizontal = 10.dp, vertical = 5.dp),
                  ) {
                    Text(
                      text = "${entry.muscle.labelPt}: ${entry.recoveryPct}%",
                      style = MaterialTheme.typography.labelSmall,
                      color = if (entry.recoveryPct < 60) OgAnatomicalRed else OgLabel,
                    )
                  }
                }
              }
            }
          }

          MuscleMapMode.UNTRAINED -> {
            val untrained = remember(snapshot.muscleEntries) {
              snapshot.muscleEntries.filter { it.isUntrained14d }
            }
            Text(
              text = if (untrained.isEmpty()) {
                "Todos os músculos foram estimulados nos últimos 14 dias."
              } else {
                "Sem estímulo nos últimos 14 dias (${untrained.size}): ${untrained.take(8).joinToString(", ") { it.muscle.labelPt }}${if (untrained.size > 8) "..." else ""}"
              },
              style = MaterialTheme.typography.bodySmall,
              color = OgLabel2,
            )
          }
        }
      }
    }

    // Annual Consistency Heatmap (52 weeks x 7 days in pure Canvas)
    item(key = "heatmap") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(OgSurface)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("CONSISTÊNCIA ANUAL (52 SEMANAS)", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
          val trainedDaysYear = remember(snapshot.heatmapDays) { snapshot.heatmapDays.count { it.sessionCount > 0 } }
          Text("$trainedDaysYear dias", style = MaterialTheme.typography.labelSmall, color = OgLabel)
        }
        AnnualHeatmapCanvas(
          days = snapshot.heatmapDays,
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp),
        )
      }
    }

    // Structural Balance & Relative Strength (%BW)
    item(key = "balance") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(OgSurface)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("BALANÇO ESTRUTURAL & %PC", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(OgSurface2)
              .clickable { showBodyWeightDialog = true }
              .padding(horizontal = 9.dp, vertical = 5.dp),
          ) {
            Text(
              text = referenceBodyWeightKg?.let { "Ref: ${WorkoutMath.formatWeight(it)}kg" } ?: "Definir peso ref.",
              style = MaterialTheme.typography.labelSmall,
              color = OgLabel,
            )
          }
        }

        if (snapshot.structuralBalances.isEmpty()) {
          Text(
            text = "Registre compostos principais (Supino, Remada, Desenvolvimento, Agachamento, Terra/Stiff) para calcular proporções Poliquin/Thibaudeau/ATG.",
            style = MaterialTheme.typography.bodySmall,
            color = OgLabel3,
          )
        } else {
          snapshot.structuralBalances.forEachIndexed { idx, m ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(m.titlePt, style = MaterialTheme.typography.bodySmall, color = OgLabel)
                Text("${m.detailPt} · Alvo ${m.targetRangePt}", style = MaterialTheme.typography.labelSmall, color = OgLabel3)
              }
              Spacer(Modifier.width(8.dp))
              Column(horizontalAlignment = Alignment.End) {
                Text("${m.actualRatioPct}%", style = MaterialTheme.typography.titleSmall, color = OgLabel)
                Text(
                  text = m.statusPt,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (m.statusPt == "Equilibrado") OgLabel else OgLabel2,
                )
              }
            }
            if (idx < snapshot.structuralBalances.lastIndex) {
              HorizontalDivider(thickness = 0.5.dp, color = OgHairline)
            }
          }
        }

        if (snapshot.relativeStrength.isNotEmpty()) {
          HorizontalDivider(thickness = 0.5.dp, color = OgHairline)
          Text("FORÇA RELATIVA (1RM / PESO CORPORAL)", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            snapshot.relativeStrength.forEach { rel ->
              Column(
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(OgSurface2)
                  .padding(horizontal = 10.dp, vertical = 7.dp),
              ) {
                Text(rel.liftNamePt, style = MaterialTheme.typography.labelSmall, color = OgLabel2)
                Text(
                  text = String.format(Locale.US, "%.2f× PC (%skg)", rel.bodyWeightRatio, WorkoutMath.formatWeight(rel.best1RmKg)),
                  style = MaterialTheme.typography.labelMedium,
                  color = OgLabel,
                )
              }
            }
          }
        }
      }
    }

    // History + Retroactive Editing + Manual Session Entry
    item(key = "history_header") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("HISTÓRICO & EDIÇÃO RETROATIVA", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(OgAccent)
            .clickable { showManualLogSheet = true }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, tint = OgOnAccent, modifier = Modifier.size(14.dp))
            Text("Treino manual", style = MaterialTheme.typography.labelSmall, color = OgOnAccent)
          }
        }
      }
    }

    if (sessions.isEmpty()) {
      item(key = "history_empty") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OgSurface)
            .padding(20.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text("Nenhum treino salvo ainda.", style = MaterialTheme.typography.bodySmall, color = OgLabel3)
        }
      }
    } else {
      items(sessions.take(30), key = { it.id }) { session ->
        val dateStr = remember(session.startedAt) {
          Instant.ofEpochMilli(session.startedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OgSurface)
            .clickable { editingSession = session }
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(session.routineName, style = MaterialTheme.typography.titleSmall, color = OgLabel)
            Text(
              text = "$dateStr · ${session.sets.size} séries · ${WorkoutMath.formatWeight(session.totalVolumeKg)} kg",
              style = MaterialTheme.typography.bodySmall,
              color = OgLabel2,
            )
          }
          Icon(Icons.Default.Edit, contentDescription = "Editar sessão", tint = OgLabel2, modifier = Modifier.size(18.dp))
        }
      }
    }

    item(key = "bottom_pad") { Spacer(Modifier.height(24.dp)) }
  }

  if (showBodyWeightDialog) {
    var bwInput by remember(referenceBodyWeightKg) {
      mutableStateOf(referenceBodyWeightKg?.let { WorkoutMath.formatWeight(it) }.orEmpty())
    }
    AlertDialog(
      containerColor = OgSurface,
      onDismissRequest = { showBodyWeightDialog = false },
      title = { Text("Peso de referência (%PC)", color = OgLabel) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Usado apenas para calcular força relativa (1RM / peso corporal) nas análises.", style = MaterialTheme.typography.bodySmall, color = OgLabel2)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(OgSurface2)
              .padding(horizontal = 12.dp, vertical = 11.dp),
          ) {
            if (bwInput.isEmpty()) Text("Ex.: 78.5", style = MaterialTheme.typography.bodyMedium, color = OgLabel3)
            BasicTextField(
              value = bwInput,
              onValueChange = { bwInput = it.replace(',', '.').filter { c -> c.isDigit() || c == '.' }.take(5) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              cursorBrush = SolidColor(OgLabel),
              textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
          onClick = {
            onSetReferenceBodyWeight(bwInput.toFloatOrNull())
            showBodyWeightDialog = false
          },
        ) { Text("Salvar") }
      },
      dismissButton = {
        TextButton(onClick = {
          onSetReferenceBodyWeight(null)
          showBodyWeightDialog = false
        }) { Text("Limpar", color = OgLabel2) }
      },
    )
  }

  editingSession?.let { session ->
    SessionEditorSheet(
      initialSession = session,
      routines = routines,
      allExercises = exercises,
      findExercise = findExercise,
      onDismiss = { editingSession = null },
      onSave = { updated ->
        editingSession = null
        onUpdateSession(updated)
      },
      onDelete = {
        editingSession = null
        onDeleteSession(session.id)
      },
    )
  }

  if (showManualLogSheet) {
    SessionEditorSheet(
      initialSession = null,
      routines = routines,
      allExercises = exercises,
      findExercise = findExercise,
      onDismiss = { showManualLogSheet = false },
      onSave = { created ->
        showManualLogSheet = false
        onLogManualSession(created)
      },
      onDelete = null,
    )
  }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(OgSurface)
      .padding(horizontal = 10.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = OgLabel2, maxLines = 1)
    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = OgLabel, maxLines = 1)
  }
}

@Composable
private fun AnnualHeatmapCanvas(
  days: List<AnnualHeatmapDay>,
  modifier: Modifier = Modifier,
) {
  val emptyColor = Color(0xFF1E1E22)
  val level1 = Color(0xFF52525B)
  val level2 = Color(0xFFA1A1AA)
  val level3 = Color(0xFFFFFFFF)

  Canvas(modifier = modifier) {
    if (days.isEmpty()) return@Canvas
    val cols = 52
    val rows = 7
    val gap = 2.dp.toPx()
    val cellW = ((size.width - gap * (cols - 1)) / cols).coerceAtLeast(2f)
    val cellH = ((size.height - gap * (rows - 1)) / rows).coerceAtLeast(2f)
    val cell = minOf(cellW, cellH)
    val totalW = cols * cell + (cols - 1) * gap
    val startX = ((size.width - totalW) / 2f).coerceAtLeast(0f)
    val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())

    days.forEachIndexed { idx, day ->
      val col = idx / rows
      val row = idx % rows
      if (col >= cols) return@forEachIndexed
      val color = when {
        day.sessionCount == 0 -> emptyColor
        day.totalSets >= 18 -> level3
        day.totalSets >= 10 -> level2
        else -> level1
      }
      drawRoundRect(
        color = color,
        topLeft = Offset(startX + col * (cell + gap), row * (cell + gap)),
        size = Size(cell, cell),
        cornerRadius = corner,
      )
    }
  }
}

private data class EditableLoggedSetRow(
  val exerciseId: String,
  val weightText: String,
  val repsText: String,
  val setType: SetType,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SessionEditorSheet(
  initialSession: WorkoutSession?,
  routines: List<Routine>,
  allExercises: List<Exercise>,
  findExercise: (String) -> Exercise?,
  onDismiss: () -> Unit,
  onSave: (WorkoutSession) -> Unit,
  onDelete: (() -> Unit)?,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val zone = remember { ZoneId.systemDefault() }
  val initialDate = remember(initialSession) {
    if (initialSession != null) {
      Instant.ofEpochMilli(initialSession.startedAt).atZone(zone).toLocalDate()
    } else {
      LocalDate.now()
    }
  }

  var sessionName by remember(initialSession) { mutableStateOf(initialSession?.routineName ?: "Treino manual") }
  var routineId by remember(initialSession) { mutableStateOf(initialSession?.routineId ?: "manual") }
  var dateText by remember(initialDate) { mutableStateOf(initialDate.toString()) }
  var rows by remember(initialSession) {
    mutableStateOf(
      initialSession?.sets?.map { s ->
        EditableLoggedSetRow(
          exerciseId = s.exerciseId,
          weightText = WorkoutMath.formatWeight(s.weightKg),
          repsText = s.reps.toString(),
          setType = s.setType,
        )
      }.orEmpty()
    )
  }
  var showAddExercisePicker by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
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
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = if (initialSession == null) "Registrar treino manual" else "Editar sessão",
          style = MaterialTheme.typography.titleLarge,
          color = OgLabel,
        )
        if (onDelete != null) {
          IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Excluir sessão", tint = OgDanger)
          }
        }
      }

      if (initialSession == null && routines.isNotEmpty()) {
        Text("PREENCHER A PARTIR DE UMA ROTINA", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          routines.forEach { r ->
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(if (routineId == r.id) OgAccent else OgSurface)
                .clickable {
                  routineId = r.id
                  sessionName = r.name
                  rows = r.exercises.sortedBy { it.orderIndex }.flatMap { ex ->
                    ex.effectivePlannedSets.map { ps ->
                      EditableLoggedSetRow(
                        exerciseId = ex.exerciseId,
                        weightText = ps.value?.let { WorkoutMath.formatWeight(it) } ?: "0",
                        repsText = (ps.reps ?: ps.durationSec ?: ex.reps).toString(),
                        setType = ps.setType,
                      )
                    }
                  }
                }
                .padding(horizontal = 11.dp, vertical = 7.dp),
            ) {
              Text(r.name, style = MaterialTheme.typography.labelMedium, color = if (routineId == r.id) OgOnAccent else OgLabel)
            }
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Nome", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(OgSurface)
              .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            BasicTextField(
              value = sessionName,
              onValueChange = { sessionName = it },
              singleLine = true,
              cursorBrush = SolidColor(OgLabel),
              textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Data (AAAA-MM-DD)", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(OgSurface)
              .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            BasicTextField(
              value = dateText,
              onValueChange = { dateText = it.filter { c -> c.isDigit() || c == '-' }.take(10) },
              singleLine = true,
              cursorBrush = SolidColor(OgLabel),
              textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      Text("SÉRIES (${rows.size})", style = MaterialTheme.typography.labelSmall, color = OgLabel2)

      rows.forEachIndexed { idx, row ->
        val exName = findExercise(row.exerciseId)?.name ?: row.exerciseId
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(OgSurface)
            .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Column(Modifier.weight(1f)) {
            Text(exName, style = MaterialTheme.typography.labelMedium, color = OgLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              text = row.setType.labelPt,
              style = MaterialTheme.typography.labelSmall,
              color = OgLabel3,
              modifier = Modifier.clickable {
                rows = rows.mapIndexed { i, old -> if (i == idx) old.copy(setType = old.setType.next()) else old }
              },
            )
          }
          MiniEditBox(
            value = row.weightText,
            placeholder = "kg",
            keyboardType = KeyboardType.Decimal,
            onValueChange = { v ->
              val clean = v.replace(',', '.').filter { it.isDigit() || it == '.' }.take(6)
              rows = rows.mapIndexed { i, old -> if (i == idx) old.copy(weightText = clean) else old }
            },
            modifier = Modifier.width(62.dp),
          )
          MiniEditBox(
            value = row.repsText,
            placeholder = "reps",
            keyboardType = KeyboardType.Number,
            onValueChange = { v ->
              val clean = v.filter { it.isDigit() }.take(4)
              rows = rows.mapIndexed { i, old -> if (i == idx) old.copy(repsText = clean) else old }
            },
            modifier = Modifier.width(54.dp),
          )
          IconButton(
            onClick = { rows = rows.filterIndexed { i, _ -> i != idx } },
            modifier = Modifier.size(28.dp),
          ) {
            Icon(Icons.Default.Close, contentDescription = "Remover", tint = OgLabel2, modifier = Modifier.size(16.dp))
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .border(1.dp, OgSurface3, RoundedCornerShape(10.dp))
          .clickable { showAddExercisePicker = true }
          .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Default.Add, contentDescription = null, tint = OgLabel, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Adicionar série de exercício", style = MaterialTheme.typography.labelLarge, color = OgLabel)
      }

      Button(
        enabled = rows.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
        onClick = {
          val parsedDate = runCatching { LocalDate.parse(dateText.trim()) }.getOrDefault(initialDate)
          val startedAt = parsedDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
          val finishedAt = if (initialSession != null) {
            val dur = (initialSession.finishedAt - initialSession.startedAt).coerceIn(60_000L, 4 * 3_600_000L)
            startedAt + dur
          } else {
            startedAt + 45 * 60_000L
          }
          val logged = rows.mapIndexedNotNull { idx, r ->
            val reps = r.repsText.toIntOrNull() ?: return@mapIndexedNotNull null
            if (reps <= 0) return@mapIndexedNotNull null
            LoggedSet(
              sessionId = initialSession?.id ?: 0L,
              exerciseId = r.exerciseId,
              setIndex = idx,
              weightKg = r.weightText.toFloatOrNull() ?: 0f,
              reps = reps,
              toFailure = r.setType == SetType.FAILURE,
              setType = r.setType,
              completedAt = finishedAt,
            )
          }
          if (logged.isNotEmpty()) {
            onSave(
              WorkoutSession(
                id = initialSession?.id ?: 0L,
                routineId = routineId,
                routineName = sessionName.trim().ifBlank { "Treino" },
                startedAt = startedAt,
                finishedAt = finishedAt,
                sets = logged,
              )
            )
          }
        },
      ) {
        Text("Salvar alterações (recalcula PRs)")
      }
    }
  }

  if (showAddExercisePicker) {
    var query by remember { mutableStateOf("") }
    val filtered by produceState(initialValue = emptyList<Exercise>(), allExercises, query) {
      value = withContext(Dispatchers.Default) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allExercises.take(60)
        else allExercises.filter { it.name.lowercase().contains(q) || it.nameEn.lowercase().contains(q) }.take(60)
      }
    }
    AlertDialog(
      containerColor = OgBgElevated,
      onDismissRequest = { showAddExercisePicker = false },
      title = { Text("Adicionar exercício", color = OgLabel) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(OgSurface)
              .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
              value = query,
              onValueChange = { query = it },
              singleLine = true,
              cursorBrush = SolidColor(OgLabel),
              textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
              modifier = Modifier.fillMaxWidth(),
            )
          }
          LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(filtered, key = { it.id }) { ex ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(9.dp))
                  .background(OgSurface)
                  .clickable {
                    rows = rows + EditableLoggedSetRow(ex.id, "20", "10", SetType.NORMAL)
                    showAddExercisePicker = false
                  }
                  .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                ExerciseThumbnail(exercise = ex, size = 32.dp)
                Spacer(Modifier.width(8.dp))
                Text(ex.name, style = MaterialTheme.typography.bodySmall, color = OgLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showAddExercisePicker = false }) { Text("Fechar", color = OgLabel2) }
      },
    )
  }
}

@Composable
private fun MiniEditBox(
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
    textStyle = MaterialTheme.typography.bodySmall.copy(color = OgLabel, textAlign = TextAlign.Center),
    modifier = modifier
      .height(34.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(OgSurface2),
    decorationBox = { inner ->
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.labelSmall, color = OgLabel3)
        inner()
      }
    },
  )
}
