package com.meutreino.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meutreino.data.CustomMediaSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import com.meutreino.data.Exercise
import com.meutreino.data.ExerciseHistoryPoint
import com.meutreino.data.MuscleGroup
import com.meutreino.ui.components.ExerciseDetailSheet
import com.meutreino.ui.components.ExerciseThumbnail
import com.meutreino.ui.theme.OgAccent
import com.meutreino.ui.theme.OgBg
import com.meutreino.ui.theme.OgHairline
import com.meutreino.ui.theme.OgLabel
import com.meutreino.ui.theme.OgLabel2
import com.meutreino.ui.theme.OgLabel3
import com.meutreino.ui.theme.OgOnAccent
import com.meutreino.ui.theme.OgSurface
import com.meutreino.ui.theme.OgSurface2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisesScreen(
  exercises: List<Exercise>,
  getExerciseHistory: (String) -> List<ExerciseHistoryPoint>,
  onCreateCustomExercise: (name: String, target: String, equipment: String, notes: String, mediaUri: String) -> Unit,
  pickerMode: Boolean = false,
  onPickExercise: ((Exercise) -> Unit)? = null,
  onClosePicker: (() -> Unit)? = null,
) {
  var query by remember { mutableStateOf("") }
  var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
  var detailExercise by remember { mutableStateOf<Exercise?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }

  val filtered by produceState(
    initialValue = remember(exercises) { exercises.take(150) },
    key1 = exercises,
    key2 = query,
    key3 = selectedMuscle,
  ) {
    value = withContext(Dispatchers.Default) {
      val q = query.trim().lowercase()
      val muscle = selectedMuscle
      exercises.asSequence()
        .filter { ex ->
          val matchesMuscle = muscle == null ||
            MuscleGroup.fromMuscleName(ex.target) == muscle ||
            MuscleGroup.fromMuscleName(ex.bodyPart) == muscle
          if (!matchesMuscle) return@filter false
          if (q.isEmpty()) return@filter true
          ex.name.lowercase().contains(q) ||
            ex.nameEn.lowercase().contains(q) ||
            ex.equipment.lowercase().contains(q) ||
            ex.id.contains(q)
        }
        .take(150)
        .toList()
    }
  }

  Scaffold(
    containerColor = OgBg,
    topBar = {
      if (pickerMode) {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = OgBg,
            titleContentColor = OgLabel,
            navigationIconContentColor = OgLabel,
          ),
          navigationIcon = {
            IconButton(onClick = { onClosePicker?.invoke() }) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
          },
          title = { Text("Escolher exercício", style = MaterialTheme.typography.titleLarge) },
        )
      }
    }
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
    ) {
      if (!pickerMode) {
        Spacer(Modifier.height(14.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Exercícios", style = MaterialTheme.typography.headlineLarge, color = OgLabel)
          Surface(
            shape = CircleShape,
            color = OgSurface,
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .clickable { showCreateDialog = true },
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.Add, contentDescription = "Novo exercício", tint = OgLabel, modifier = Modifier.size(20.dp))
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(OgSurface)
          .padding(horizontal = 12.dp, vertical = 11.dp),
      ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (query.isEmpty()) {
            Text("Buscar nome, equipamento ou ID...", style = MaterialTheme.typography.bodyMedium, color = OgLabel3)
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
        if (query.isNotEmpty()) {
          Icon(
            Icons.Default.Close,
            contentDescription = "Limpar",
            tint = OgLabel2,
            modifier = Modifier
              .size(18.dp)
              .clickable { query = "" },
          )
        }
      }

      Spacer(Modifier.height(10.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item(key = "all") {
          MonoChip(
            label = "Todos",
            selected = selectedMuscle == null,
            onClick = { selectedMuscle = null },
          )
        }
        items(MuscleGroup.entries, key = { it.name }) { mg ->
          MonoChip(
            label = mg.labelPt,
            selected = selectedMuscle == mg,
            onClick = { selectedMuscle = if (selectedMuscle == mg) null else mg },
          )
        }
      }

      Spacer(Modifier.height(10.dp))
      Text(
        text = "${filtered.size} de ${exercises.size} exercícios",
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel3,
        modifier = Modifier.padding(start = 4.dp),
      )
      Spacer(Modifier.height(6.dp))

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
      ) {
        itemsIndexed(filtered, key = { _, ex -> ex.id }) { idx, ex ->
          val shape = when {
            filtered.size == 1 -> RoundedCornerShape(14.dp)
            idx == 0 -> RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
            idx == filtered.lastIndex -> RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
            else -> RoundedCornerShape(0.dp)
          }
          Column {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(OgSurface)
                .clickable {
                  if (pickerMode) onPickExercise?.invoke(ex) else detailExercise = ex
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ExerciseThumbnail(exercise = ex, size = 44.dp)
              Spacer(Modifier.width(12.dp))
              Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = ex.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = OgLabel,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                val targetPt = MuscleGroup.fromMuscleName(ex.target)?.labelPt ?: ex.target
                Text(
                  text = listOfNotNull(
                    targetPt.takeIf { it.isNotBlank() },
                    ex.equipment.takeIf { it.isNotBlank() },
                    if (ex.isCustom) "Custom" else "#${ex.id}",
                  ).joinToString(" · "),
                  style = MaterialTheme.typography.bodySmall,
                  color = OgLabel2,
                )
              }
            }
            if (idx < filtered.lastIndex) {
              HorizontalDivider(
                thickness = 0.5.dp,
                color = OgHairline,
                modifier = Modifier.background(OgSurface).padding(start = 68.dp),
              )
            }
          }
        }
      }
    }
  }

  detailExercise?.let { ex ->
    ExerciseDetailSheet(
      exercise = ex,
      history = getExerciseHistory(ex.id),
      onDismiss = { detailExercise = null },
    )
  }

  if (showCreateDialog) {
    CreateExerciseDialog(
      onDismiss = { showCreateDialog = false },
      onConfirm = { name, target, eq, notes, mediaUri ->
        showCreateDialog = false
        onCreateCustomExercise(name, target, eq, notes, mediaUri)
      },
    )
  }
}

@Composable
private fun MonoChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(if (selected) OgAccent else OgSurface)
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 7.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = if (selected) OgOnAccent else OgLabel2,
      maxLines = 1,
    )
  }
}

@Composable
private fun CreateExerciseDialog(
  onDismiss: () -> Unit,
  onConfirm: (name: String, target: String, equipment: String, notes: String, mediaUri: String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var name by remember { mutableStateOf("") }
  var selectedMuscle by remember { mutableStateOf(MuscleGroup.PEITO) }
  var equipment by remember { mutableStateOf("halteres") }
  var notes by remember { mutableStateOf("") }
  var sanitizedMediaPath by remember { mutableStateOf("") }
  var mediaStatus by remember { mutableStateOf<String?>(null) }
  var isProcessingMedia by remember { mutableStateOf(false) }

  val mediaPicker = rememberLauncherForActivityResult(
    ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    uri ?: return@rememberLauncherForActivityResult
    isProcessingMedia = true
    mediaStatus = "Processando mídia (removendo metadados)..."
    scope.launch {
      val prefix = "media_${UUID.randomUUID().toString().take(8)}"
      val res = CustomMediaSanitizer.importSanitizedMedia(context, uri, prefix)
      isProcessingMedia = false
      res.onSuccess { path ->
        sanitizedMediaPath = path
        val kind = when {
          path.endsWith(".mp4") -> "Vídeo salvo sem metadados GPS"
          path.endsWith(".gif") -> "GIF salvo"
          else -> "Imagem salva sem EXIF/GPS"
        }
        mediaStatus = kind
      }.onFailure { err ->
        sanitizedMediaPath = ""
        mediaStatus = "Erro na mídia: ${err.message}"
      }
    }
  }

  AlertDialog(
    containerColor = OgSurface,
    onDismissRequest = onDismiss,
    title = { Text("Novo exercício", color = OgLabel) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DialogInputField(value = name, placeholder = "Nome do exercício", onValueChange = { name = it })
        Text("Grupo muscular", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(MuscleGroup.entries, key = { it.name }) { mg ->
            MonoChip(label = mg.labelPt, selected = selectedMuscle == mg, onClick = { selectedMuscle = mg })
          }
        }
        DialogInputField(value = equipment, placeholder = "Equipamento", onValueChange = { equipment = it })
        DialogInputField(value = notes, placeholder = "Notas de execução (opcional)", onValueChange = { notes = it })
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(OgSurface2)
            .clickable(enabled = !isProcessingMedia) {
              mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Default.PermMedia, contentDescription = null, tint = OgLabel2, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text = mediaStatus ?: "Anexar foto, GIF ou vídeo (opcional)",
            style = MaterialTheme.typography.bodySmall,
            color = if (sanitizedMediaPath.isNotBlank()) OgLabel else OgLabel2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (sanitizedMediaPath.isNotBlank()) {
            Icon(
              Icons.Default.Close,
              contentDescription = "Remover mídia",
              tint = OgLabel2,
              modifier = Modifier
                .size(16.dp)
                .clickable {
                  sanitizedMediaPath = ""
                  mediaStatus = null
                },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank() && !isProcessingMedia,
        colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
        onClick = { onConfirm(name, selectedMuscle.keywords.first(), equipment, notes, sanitizedMediaPath) },
      ) {
        Text("Criar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar", color = OgLabel2) }
    },
  )
}

@Composable
private fun DialogInputField(
  value: String,
  placeholder: String,
  onValueChange: (String) -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(OgSurface2)
      .padding(horizontal = 12.dp, vertical = 11.dp),
  ) {
    if (value.isEmpty()) {
      Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = OgLabel3)
    }
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      cursorBrush = SolidColor(OgLabel),
      textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}
