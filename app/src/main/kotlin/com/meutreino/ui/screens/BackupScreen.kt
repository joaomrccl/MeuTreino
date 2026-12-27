package com.meutreino.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.meutreino.data.AppPreferences
import com.meutreino.data.GymProfile
import com.meutreino.data.PlateCalculator
import com.meutreino.data.WorkoutMath
import com.meutreino.ui.components.OfflineMediaStats
import com.meutreino.ui.theme.OgAccent
import com.meutreino.ui.theme.OgBg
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupScreen(
  routinesCount: Int,
  sessionsCount: Int,
  routineUniqueExercisesCount: Int,
  preferences: AppPreferences,
  gymProfiles: List<GymProfile>,
  offlineMediaStats: OfflineMediaStats,
  mediaDownloadProgress: Pair<Int, Int>?,
  onSetKeepScreenOn: (Boolean) -> Unit,
  onSetRotationMode: (Boolean) -> Unit,
  onSetRestVisualFlash: (Boolean) -> Unit,
  onSetShowEffortColumn: (Boolean) -> Unit,
  onSetUseRpeScale: (Boolean) -> Unit,
  onSelectGymProfile: (String?) -> Unit,
  onSaveGymProfile: (GymProfile) -> Unit,
  onDeleteGymProfile: (String) -> Unit,
  onDownloadOfflineMedia: () -> Unit,
  onClearOfflineMedia: () -> Unit,
  onImportOpenGymPlan: (json: String, replaceExisting: Boolean) -> Unit,
  onExportOpenGymPlan: suspend () -> String,
  onExportFullBackup: suspend () -> String,
  onImportFullBackup: (json: String) -> Unit,
  onShowError: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var pendingOpenGymJson by remember { mutableStateOf<String?>(null) }
  var pendingBackupJson by remember { mutableStateOf<String?>(null) }
  var editingGymProfile by remember { mutableStateOf<GymProfile?>(null) }
  var showCreateGymProfile by remember { mutableStateOf(false) }

  val openGymImportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri ?: return@rememberLauncherForActivityResult
    scope.launch {
      runCatching {
        withContext(Dispatchers.IO) {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
      }.onSuccess { content ->
        if (!content.isNullOrBlank()) pendingOpenGymJson = content
        else onShowError("Arquivo selecionado está vazio.")
      }.onFailure { err ->
        onShowError("Erro ao ler arquivo: ${err.message}")
      }
    }
  }

  val openGymExportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    uri ?: return@rememberLauncherForActivityResult
    scope.launch {
      runCatching {
        val payload = onExportOpenGymPlan()
        withContext(Dispatchers.IO) {
          context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
        }
      }.onFailure { err ->
        onShowError("Erro ao exportar plano: ${err.message}")
      }
    }
  }

  val backupExportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    uri ?: return@rememberLauncherForActivityResult
    scope.launch {
      runCatching {
        val payload = onExportFullBackup()
        withContext(Dispatchers.IO) {
          context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
        }
      }.onFailure { err ->
        onShowError("Erro ao salvar backup: ${err.message}")
      }
    }
  }

  val backupImportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri ?: return@rememberLauncherForActivityResult
    scope.launch {
      runCatching {
        withContext(Dispatchers.IO) {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
      }.onSuccess { content ->
        if (!content.isNullOrBlank()) pendingBackupJson = content
        else onShowError("Arquivo de backup vazio.")
      }.onFailure { err ->
        onShowError("Erro ao ler backup: ${err.message}")
      }
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(OgBg)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text("Dados", style = MaterialTheme.typography.headlineLarge, color = OgLabel)
      Text(
        text = "$routinesCount rotinas · $sessionsCount treinos salvos localmente",
        style = MaterialTheme.typography.bodySmall,
        color = OgLabel2,
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "TREINO & ROTINA",
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel2,
        modifier = Modifier.padding(start = 4.dp),
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface),
      ) {
        SettingsToggleRow(
          title = "Manter tela acesa no treino",
          subtitle = "Impede bloqueio automático enquanto o player está aberto",
          checked = preferences.keepScreenOn,
          onCheckedChange = onSetKeepScreenOn,
        )
        HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 14.dp))
        SettingsToggleRow(
          title = "Rotação sequencial (A → B → C)",
          subtitle = "Sugere a próxima rotina da fila sem depender do dia da semana",
          checked = preferences.rotationMode,
          onCheckedChange = onSetRotationMode,
        )
        HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 14.dp))
        SettingsToggleRow(
          title = "Alerta visual ao fim do descanso",
          subtitle = "Pisca suavemente a tela quando o cronômetro chega a zero",
          checked = preferences.restVisualFlash,
          onCheckedChange = onSetRestVisualFlash,
        )
        HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 14.dp))
        SettingsToggleRow(
          title = "Coluna de esforço (RIR / RPE)",
          subtitle = "Opcional · desligada por padrão para manter o player enxuto",
          checked = preferences.showEffortColumn,
          onCheckedChange = onSetShowEffortColumn,
        )
        if (preferences.showEffortColumn) {
          HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 14.dp))
          SettingsToggleRow(
            title = "Usar escala RPE (6–10)",
            subtitle = "Desligado usa RIR (0–5 repetições na reserva)",
            checked = preferences.useRpeScale,
            onCheckedChange = onSetUseRpeScale,
          )
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "PERFIS DE ACADEMIA & ANILHAS",
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel2,
        modifier = Modifier.padding(start = 4.dp),
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface),
      ) {
        val allProfiles = remember(gymProfiles) { listOf(PlateCalculator.DEFAULT_PROFILE) + gymProfiles }
        val activeId = preferences.activeGymProfileId ?: PlateCalculator.DEFAULT_PROFILE.id
        allProfiles.forEachIndexed { idx, profile ->
          val isSelected = profile.id == activeId
          val isBuiltIn = profile.id == PlateCalculator.DEFAULT_PROFILE.id
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                onSelectGymProfile(if (isBuiltIn) null else profile.id)
              }
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (isSelected) Icons.Default.Check else Icons.Default.FitnessCenter,
              contentDescription = null,
              tint = if (isSelected) OgLabel else OgLabel3,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(profile.name, style = MaterialTheme.typography.titleSmall, color = OgLabel)
              Text(
                text = "Barra ${WorkoutMath.formatWeight(profile.barWeightKg)}kg · Máquina +${WorkoutMath.formatWeight(profile.machineIncrementKg)}kg · ${profile.availablePlatesKg.size} anilhas",
                style = MaterialTheme.typography.bodySmall,
                color = OgLabel2,
              )
            }
            if (!isBuiltIn) {
              TextButton(onClick = { editingGymProfile = profile }) {
                Text("Editar", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
              }
              IconButton(onClick = { onDeleteGymProfile(profile.id) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir perfil", tint = OgDanger, modifier = Modifier.size(18.dp))
              }
            }
          }
          if (idx < allProfiles.lastIndex) {
            HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 44.dp))
          }
        }
        HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 44.dp))
        SettingsActionRow(
          icon = Icons.Default.Add,
          title = "Novo perfil de academia",
          subtitle = "Configure barra, anilhas disponíveis e salto das máquinas",
          onClick = { showCreateGymProfile = true },
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "MÍDIAS OFFLINE DAS ROTINAS",
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel2,
        modifier = Modifier.padding(start = 4.dp),
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface),
      ) {
        val isDownloading = mediaDownloadProgress != null
        val mediaSubtitle = when {
          mediaDownloadProgress != null -> "Baixando ${mediaDownloadProgress.first}/${mediaDownloadProgress.second} exercícios..."
          offlineMediaStats.totalBytes > 0L -> "${offlineMediaStats.stillCount} imagens · ${offlineMediaStats.clipCount} vídeos (${offlineMediaStats.totalMbLabel})"
          routineUniqueExercisesCount > 0 -> "Baixar imagens e vídeos de $routineUniqueExercisesCount exercícios das suas rotinas"
          else -> "Adicione exercícios nas rotinas para baixar mídias offline"
        }
        SettingsActionRow(
          icon = Icons.Default.CloudDownload,
          title = if (isDownloading) "Baixando mídias offline..." else "Baixar mídias das minhas rotinas",
          subtitle = mediaSubtitle,
          onClick = { if (!isDownloading) onDownloadOfflineMedia() },
        )
        if (mediaDownloadProgress != null && mediaDownloadProgress.second > 0) {
          LinearProgressIndicator(
            progress = { (mediaDownloadProgress.first.toFloat() / mediaDownloadProgress.second.toFloat()).coerceIn(0f, 1f) },
            color = OgAccent,
            trackColor = OgSurface3,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp)
              .padding(bottom = 12.dp)
              .height(3.dp)
              .clip(RoundedCornerShape(2.dp)),
          )
        }
        if (offlineMediaStats.totalBytes > 0L && !isDownloading) {
          HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 48.dp))
          SettingsActionRow(
            icon = Icons.Default.DeleteOutline,
            title = "Limpar mídias offline",
            subtitle = "Libera ${offlineMediaStats.totalMbLabel} de armazenamento interno",
            titleColor = OgDanger,
            onClick = onClearOfflineMedia,
          )
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "PLANO OPENGYM (.JSON)",
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel2,
        modifier = Modifier.padding(start = 4.dp),
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface),
      ) {
        SettingsActionRow(
          icon = Icons.Default.Upload,
          title = "Importar plano openGym",
          subtitle = "Carrega rotinas e agenda semanal de um JSON",
          onClick = { openGymImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        )
        HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 48.dp))
        SettingsActionRow(
          icon = Icons.Default.Download,
          title = "Exportar plano openGym",
          subtitle = "Salva suas rotinas atuais no formato openGym",
          onClick = { openGymExportLauncher.launch("opengym-plan-${LocalDate.now()}.json") },
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "BACKUP COMPLETO",
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel2,
        modifier = Modifier.padding(start = 4.dp),
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(OgSurface),
      ) {
        SettingsActionRow(
          icon = Icons.Default.Download,
          title = "Exportar backup completo",
          subtitle = "Rotinas, exercícios customizados, categorias e histórico",
          onClick = { backupExportLauncher.launch("meutreino-backup-${LocalDate.now()}.json") },
        )
        HorizontalDivider(thickness = 0.5.dp, color = OgHairline, modifier = Modifier.padding(start = 48.dp))
        SettingsActionRow(
          icon = Icons.Default.Upload,
          title = "Restaurar backup completo",
          subtitle = "Substitui todos os dados locais pelo arquivo escolhido",
          onClick = { backupImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        )
      }
    }

    Spacer(Modifier.height(16.dp))
  }

  pendingOpenGymJson?.let { raw ->
    AlertDialog(
      containerColor = OgSurface,
      onDismissRequest = { pendingOpenGymJson = null },
      title = { Text("Importar plano openGym", color = OgLabel) },
      text = { Text("Deseja substituir suas rotinas atuais ou adicionar junto às existentes?", color = OgLabel2) },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
          onClick = {
            pendingOpenGymJson = null
            onImportOpenGymPlan(raw, true)
          },
        ) { Text("Substituir") }
      },
      dismissButton = {
        TextButton(onClick = {
          pendingOpenGymJson = null
          onImportOpenGymPlan(raw, false)
        }) { Text("Adicionar", color = OgLabel2) }
      },
    )
  }

  if (showCreateGymProfile || editingGymProfile != null) {
    val initial = editingGymProfile
    GymProfileEditorDialog(
      initial = initial,
      onDismiss = {
        showCreateGymProfile = false
        editingGymProfile = null
      },
      onSave = { saved ->
        showCreateGymProfile = false
        editingGymProfile = null
        onSaveGymProfile(saved)
        onSelectGymProfile(saved.id)
      },
    )
  }

  pendingBackupJson?.let { raw ->
    AlertDialog(
      containerColor = OgSurface,
      onDismissRequest = { pendingBackupJson = null },
      title = { Text("Restaurar backup?", color = OgLabel) },
      text = { Text("Isso substituirá todas as rotinas e todo o histórico atual.", color = OgLabel2) },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
          onClick = {
            pendingBackupJson = null
            onImportFullBackup(raw)
          },
        ) { Text("Restaurar") }
      },
      dismissButton = {
        TextButton(onClick = { pendingBackupJson = null }) { Text("Cancelar", color = OgLabel2) }
      },
    )
  }
}

@Composable
private fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = OgLabel)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OgLabel2)
    }
    Spacer(Modifier.width(12.dp))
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

@Composable
private fun SettingsActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  titleColor: androidx.compose.ui.graphics.Color = OgLabel,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = if (titleColor == OgDanger) OgDanger else OgLabel2, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = titleColor)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OgLabel2)
    }
    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = OgLabel3, modifier = Modifier.size(18.dp))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GymProfileEditorDialog(
  initial: GymProfile?,
  onDismiss: () -> Unit,
  onSave: (GymProfile) -> Unit,
) {
  val allPlateOptions = remember { listOf(25f, 20f, 15f, 10f, 5f, 2.5f, 2f, 1.25f, 1f, 0.5f) }
  var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
  var barWeightText by remember(initial) { mutableStateOf(WorkoutMath.formatWeight(initial?.barWeightKg ?: 20f)) }
  var machineIncText by remember(initial) { mutableStateOf(WorkoutMath.formatWeight(initial?.machineIncrementKg ?: 5f)) }
  var selectedPlates by remember(initial) {
    mutableStateOf((initial?.availablePlatesKg ?: PlateCalculator.DEFAULT_PROFILE.availablePlatesKg).toSet())
  }

  AlertDialog(
    containerColor = OgSurface,
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Novo perfil de academia" else "Editar perfil", color = OgLabel) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(OgSurface2)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          if (name.isEmpty()) Text("Nome (ex.: Smart Fit, Casa...)", style = MaterialTheme.typography.bodyMedium, color = OgLabel3)
          BasicTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            cursorBrush = SolidColor(OgLabel),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Barra (kg)", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(OgSurface2)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              BasicTextField(
                value = barWeightText,
                onValueChange = { barWeightText = it.replace(',', '.').filter { c -> c.isDigit() || c == '.' }.take(5) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(OgLabel),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Salto máquina (kg)", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(OgSurface2)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              BasicTextField(
                value = machineIncText,
                onValueChange = { machineIncText = it.replace(',', '.').filter { c -> c.isDigit() || c == '.' }.take(5) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(OgLabel),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = OgLabel),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
        Text("Anilhas disponíveis (por lado)", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          allPlateOptions.forEach { plate ->
            val sel = plate in selectedPlates
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (sel) OgAccent else OgSurface2)
                .clickable {
                  selectedPlates = if (sel) selectedPlates - plate else selectedPlates + plate
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = "${WorkoutMath.formatWeight(plate)}kg",
                style = MaterialTheme.typography.labelMedium,
                color = if (sel) OgOnAccent else OgLabel2,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank() && selectedPlates.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
        onClick = {
          onSave(
            GymProfile(
              id = initial?.id ?: "gym_${UUID.randomUUID().toString().take(8)}",
              name = name.trim(),
              barWeightKg = barWeightText.toFloatOrNull()?.coerceIn(0f, 50f) ?: 20f,
              availablePlatesKg = selectedPlates.sortedDescending(),
              machineIncrementKg = machineIncText.toFloatOrNull()?.coerceIn(0.5f, 25f) ?: 5f,
            )
          )
        },
      ) { Text("Salvar") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar", color = OgLabel2) }
    },
  )
}
