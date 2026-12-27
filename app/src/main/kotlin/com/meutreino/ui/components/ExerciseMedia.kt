package com.meutreino.ui.components

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.runtime.Immutable
import com.meutreino.data.CustomMediaSanitizer
import com.meutreino.data.Exercise
import com.meutreino.data.ExerciseHistoryPoint
import com.meutreino.data.MuscleGroup
import com.meutreino.data.WorkoutMath
import com.meutreino.ui.theme.OgBgElevated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class OfflineMediaStats(
  val stillCount: Int = 0,
  val clipCount: Int = 0,
  val totalBytes: Long = 0L,
) {
  val totalMbLabel: String
    get() {
      if (totalBytes <= 0L) return "0 MB"
      val mb = totalBytes / (1024.0 * 1024.0)
      return String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}

object OfflineMediaManager {
  @Volatile
  private var cachedStillIds: Set<String> = emptySet()

  private fun rootDir(context: Context): File = File(context.filesDir, "offline_media")
  private fun stillsDir(context: Context): File = File(rootDir(context), "stills")
  private fun clipsDir(context: Context): File = File(rootDir(context), "clips")

  fun localStillIfIndexed(context: Context, exerciseId: String): File? {
    return if (exerciseId in cachedStillIds) File(stillsDir(context), "$exerciseId.webp") else null
  }

  internal fun existingOfflineClip(context: Context, exerciseId: String): File? {
    val file = File(clipsDir(context), "$exerciseId.mp4")
    return if (file.exists() && file.length() > 1024L) file else null
  }

  suspend fun refreshStats(context: Context): OfflineMediaStats = withContext(Dispatchers.IO) {
    val sDir = stillsDir(context)
    val cDir = clipsDir(context)
    val stills = sDir.listFiles()?.filter { it.isFile && it.name.endsWith(".webp") && it.length() > 256L }.orEmpty()
    val clips = cDir.listFiles()?.filter { it.isFile && it.name.endsWith(".mp4") && it.length() > 1024L }.orEmpty()
    cachedStillIds = stills.map { it.name.removeSuffix(".webp") }.toSet()
    val bytes = stills.sumOf { it.length() } + clips.sumOf { it.length() }
    OfflineMediaStats(stillCount = stills.size, clipCount = clips.size, totalBytes = bytes)
  }

  suspend fun downloadForExercises(
    context: Context,
    exercises: List<Exercise>,
    onProgress: (done: Int, total: Int) -> Unit,
  ): Pair<Int, OfflineMediaStats> = withContext(Dispatchers.IO) {
    val targets = exercises.filter { !it.isCustom && it.stillUrl != null }.distinctBy { it.id }
    val sDir = stillsDir(context).apply { mkdirs() }
    val cDir = clipsDir(context).apply { mkdirs() }
    val total = targets.size
    var okCount = 0

    targets.forEachIndexed { idx, ex ->
      if (!isActive) return@forEachIndexed
      val stillFile = File(sDir, "${ex.id}.webp")
      val clipFile = File(cDir, "${ex.id}.mp4")

      val stillOk = if (stillFile.exists() && stillFile.length() > 256L) {
        true
      } else {
        ex.stillUrl?.let { downloadToFile(it, stillFile, minBytes = 256L) } ?: false
      }

      val clipOk = if (clipFile.exists() && clipFile.length() > 1024L) {
        true
      } else {
        // Reuse cacheDir clip if already cached during browsing
        val cachedClip = File(File(context.cacheDir, "clips"), "${ex.id}.mp4")
        if (cachedClip.exists() && cachedClip.length() > 1024L) {
          runCatching { cachedClip.copyTo(clipFile, overwrite = true); true }.getOrDefault(false)
        } else {
          ex.clipUrl?.let { downloadToFile(it, clipFile, minBytes = 1024L) } ?: false
        }
      }

      if (stillOk || clipOk) okCount++
      onProgress(idx + 1, total)
    }

    okCount to refreshStats(context)
  }

  suspend fun clearAll(context: Context): OfflineMediaStats = withContext(Dispatchers.IO) {
    rootDir(context).deleteRecursively()
    cachedStillIds = emptySet()
    OfflineMediaStats()
  }

  internal fun downloadToFile(urlStr: String, target: File, minBytes: Long): Boolean {
    var conn: HttpURLConnection? = null
    return runCatching {
      val tmp = File(target.parentFile, "${target.name}.tmp")
      val opened = (URL(urlStr).openConnection() as HttpURLConnection).apply {
        connectTimeout = 6000
        readTimeout = 10000
      }
      conn = opened
      if (opened.responseCode == 200) {
        opened.inputStream.use { input ->
          tmp.outputStream().use { output -> input.copyTo(output) }
        }
        if (tmp.length() > minBytes) {
          tmp.renameTo(target)
          true
        } else {
          tmp.delete()
          false
        }
      } else {
        false
      }
    }.also {
      conn?.disconnect()
    }.getOrDefault(false)
  }
}

@Composable
fun ExerciseThumbnail(
  exercise: Exercise?,
  modifier: Modifier = Modifier,
  size: Dp = 48.dp,
) {
  val url = exercise?.stillUrl
  val exId = exercise?.id
  val customMediaUri = exercise?.mediaUri.orEmpty()
  val context = LocalContext.current
  val customThumbFile = remember(customMediaUri) {
    if (customMediaUri.isBlank()) null
    else if (customMediaUri.endsWith(".mp4", ignoreCase = true)) {
      CustomMediaSanitizer.posterFileForVideo(customMediaUri)
    } else {
      File(customMediaUri).takeIf { it.exists() }
    }
  }
  val localStill = remember(exId) { exId?.let { OfflineMediaManager.localStillIfIndexed(context, it) } }
  val dataSource: Any? = customThumbFile ?: localStill ?: url
  val request = remember(dataSource) {
    dataSource?.let {
      ImageRequest.Builder(context)
        .data(it)
        .size(160)
        .crossfade(false)
        .build()
    }
  }
  Box(
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(12.dp))
      .background(Color.White),
    contentAlignment = Alignment.Center,
  ) {
    if (request != null) {
      AsyncImage(
        model = request,
        contentDescription = exercise?.name,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().padding(3.dp),
      )
    } else {
      Icon(
        imageVector = Icons.Default.FitnessCenter,
        contentDescription = null,
        tint = Color(0xFF475569),
        modifier = Modifier.size(size * 0.48f),
      )
    }
  }
}

private suspend fun getOrDownloadClip(context: Context, exerciseId: String, clipUrl: String): File? =
  withContext(Dispatchers.IO) {
    OfflineMediaManager.existingOfflineClip(context, exerciseId)?.let { return@withContext it }
    val dir = File(context.cacheDir, "clips").apply { mkdirs() }
    val target = File(dir, "$exerciseId.mp4")
    if (target.exists() && target.length() > 1024L) return@withContext target
    if (OfflineMediaManager.downloadToFile(clipUrl, target, minBytes = 1024L)) target else null
  }

/**
 * Flicker-free exercise animation:
 * 1) Renders cached .webp still immediately (zero black box flash).
 * 2) Downloads/caches .mp4 locally on IO thread and fades in a TextureView MediaPlayer once ready.
 */
@Composable
fun ExerciseAnimationBox(
  exercise: Exercise,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val customVideoFile = remember(exercise.mediaUri) {
    if (exercise.mediaUri.endsWith(".mp4", ignoreCase = true)) {
      File(exercise.mediaUri).takeIf { it.exists() }
    } else null
  }
  val customImageFile = remember(exercise.mediaUri) {
    when {
      exercise.mediaUri.isBlank() -> null
      exercise.mediaUri.endsWith(".mp4", ignoreCase = true) -> CustomMediaSanitizer.posterFileForVideo(exercise.mediaUri)
      else -> File(exercise.mediaUri).takeIf { it.exists() }
    }
  }
  val localStill = remember(exercise.id) { OfflineMediaManager.localStillIfIndexed(context, exercise.id) }
  val stillData: Any? = customImageFile ?: localStill ?: exercise.stillUrl
  val stillRequest = remember(stillData) {
    stillData?.let {
      ImageRequest.Builder(context)
        .data(it)
        .crossfade(false)
        .build()
    }
  }
  var localClipFile by remember(exercise.id, customVideoFile) { mutableStateOf<File?>(customVideoFile) }
  var videoReady by remember(exercise.id, customVideoFile) { mutableStateOf(false) }

  LaunchedEffect(exercise.id, exercise.clipUrl, customVideoFile) {
    if (customVideoFile != null) {
      localClipFile = customVideoFile
      return@LaunchedEffect
    }
    val url = exercise.clipUrl ?: return@LaunchedEffect
    localClipFile = getOrDownloadClip(context, exercise.id, url)
  }

  val videoAlpha by animateFloatAsState(
    targetValue = if (videoReady) 1f else 0f,
    animationSpec = tween(160),
    label = "video_fade",
  )

  Box(
    modifier = modifier.background(Color.White),
    contentAlignment = Alignment.Center,
  ) {
    // Always visible underneath: instant cached WebP still (prevents black box)
    if (stillRequest != null) {
      AsyncImage(
        model = stillRequest,
        contentDescription = exercise.name,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().padding(4.dp),
      )
    } else {
      Icon(
        imageVector = Icons.Default.FitnessCenter,
        contentDescription = null,
        tint = Color(0xFF52525B),
        modifier = Modifier.size(64.dp),
      )
    }

    // Smooth TextureView playback from local disk cache (no SurfaceView z-order jank)
    val clipFile = localClipFile
    if (clipFile != null) {
      val mediaPlayerHolder = remember(clipFile.absolutePath) { arrayOfNulls<MediaPlayer>(1) }
      val surfaceHolder = remember(clipFile.absolutePath) { arrayOfNulls<Surface>(1) }
      var isDisposed by remember(clipFile.absolutePath) { mutableStateOf(false) }

      DisposableEffect(clipFile.absolutePath) {
        onDispose {
          isDisposed = true
          mediaPlayerHolder[0]?.runCatching {
            if (isPlaying) stop()
            release()
          }
          mediaPlayerHolder[0] = null
          surfaceHolder[0]?.runCatching { release() }
          surfaceHolder[0] = null
        }
      }
      AndroidView(
        factory = { ctx ->
          TextureView(ctx).apply {
            isOpaque = false
            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
              override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                if (isDisposed) return
                runCatching {
                  val surface = Surface(st)
                  surfaceHolder[0] = surface
                  val mp = MediaPlayer().apply {
                    setDataSource(clipFile.absolutePath)
                    setSurface(surface)
                    isLooping = true
                    setVolume(0f, 0f)
                    setOnVideoSizeChangedListener { _, vw, vh ->
                      if (vw > 0 && vh > 0 && width > 0 && height > 0) {
                        val scaleX = vw.toFloat() / width.toFloat()
                        val scaleY = vh.toFloat() / height.toFloat()
                        val fit = maxOf(scaleX, scaleY)
                        val m = android.graphics.Matrix()
                        val sx = scaleX / fit
                        val sy = scaleY / fit
                        m.setScale(sx, sy, width / 2f, height / 2f)
                        setTransform(m)
                      }
                    }
                    setOnPreparedListener {
                      if (isDisposed) {
                        runCatching { release() }
                      } else {
                        start()
                        videoReady = true
                      }
                    }
                    setOnErrorListener { _, _, _ -> true }
                    prepareAsync()
                  }
                  mediaPlayerHolder[0] = mp
                }
              }

              override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit
              override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                mediaPlayerHolder[0]?.runCatching {
                  if (isPlaying) stop()
                  release()
                }
                mediaPlayerHolder[0] = null
                surfaceHolder[0]?.runCatching { release() }
                surfaceHolder[0] = null
                return true
              }

              override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
            }
          }
        },
        modifier = Modifier.fillMaxSize().alpha(videoAlpha),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseDetailSheet(
  exercise: Exercise,
  history: List<ExerciseHistoryPoint>,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = OgBgElevated,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = exercise.name,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      if (exercise.nameEn.isNotBlank() && exercise.nameEn != exercise.name) {
        Text(
          text = exercise.nameEn,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      ExerciseAnimationBox(
        exercise = exercise,
        modifier = Modifier
          .fillMaxWidth()
          .height(210.dp)
          .clip(RoundedCornerShape(16.dp)),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        val targetLabel = MuscleGroup.fromMuscleName(exercise.target)?.labelPt ?: exercise.target
        if (targetLabel.isNotBlank()) {
          AssistChip(onClick = {}, label = { Text("Alvo: $targetLabel") })
        }
        if (exercise.equipment.isNotBlank()) {
          AssistChip(onClick = {}, label = { Text(exercise.equipment) })
        }
        exercise.secondaryMuscles
          .mapNotNull { MuscleGroup.fromMuscleName(it)?.labelPt }
          .distinct()
          .take(3)
          .forEach { sec ->
            AssistChip(onClick = {}, label = { Text("Sec: $sec") })
          }
      }

      if (history.isNotEmpty()) {
        val bestWeight = history.maxOf { it.maxWeightKg }
        val best1Rm = history.maxOf { it.estimated1Rm }
        val last = history.last()
        HorizontalDivider()
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text("Recorde (PR)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${WorkoutMath.formatWeight(bestWeight)} kg", fontWeight = FontWeight.Bold)
          }
          Column {
            Text("1RM Estimado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${WorkoutMath.formatWeight(best1Rm)} kg", fontWeight = FontWeight.Bold)
          }
          Column {
            Text("Última sessão", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(last.bestSetSummary, fontWeight = FontWeight.Bold)
          }
        }
      }

      if (exercise.instructions.isNotEmpty()) {
        HorizontalDivider()
        Text("Execução", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        exercise.instructions.forEachIndexed { idx, step ->
          Text(
            text = "${idx + 1}. $step",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}
