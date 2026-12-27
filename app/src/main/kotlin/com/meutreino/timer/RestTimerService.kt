package com.meutreino.timer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import com.meutreino.MainActivity
import com.meutreino.data.WorkoutMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class RestTimerUiState(
  val isRunning: Boolean = false,
  val remainingSec: Int = 0,
  val totalSec: Int = 0,
  val exerciseName: String = "",
  val finishedEventId: Long = 0L,
)

object RestTimerController {
  private val _state = MutableStateFlow(RestTimerUiState())
  val state: StateFlow<RestTimerUiState> = _state.asStateFlow()

  internal fun update(state: RestTimerUiState) {
    _state.value = state
  }

  fun start(context: Context, seconds: Int, exerciseName: String) {
    val intent = Intent(context, RestTimerService::class.java).apply {
      action = RestTimerService.ACTION_START
      putExtra(RestTimerService.EXTRA_SECONDS, seconds.coerceAtLeast(5))
      putExtra(RestTimerService.EXTRA_EXERCISE, exerciseName)
    }
    runCatching { context.startForegroundService(intent) }
  }

  fun adjust(context: Context, deltaSeconds: Int) {
    val intent = Intent(context, RestTimerService::class.java).apply {
      action = RestTimerService.ACTION_ADJUST
      putExtra(RestTimerService.EXTRA_SECONDS, deltaSeconds)
    }
    runCatching { context.startService(intent) }
  }

  fun stop(context: Context) {
    val intent = Intent(context, RestTimerService::class.java).apply {
      action = RestTimerService.ACTION_STOP
    }
    runCatching { context.startService(intent) }
  }
}

class RestTimerService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var tickerJob: Job? = null
  private var endElapsedMs: Long = 0L
  private var totalSec: Int = 0
  private var exerciseName: String = ""
  private var lastPublishedSec: Int = -1

  private val notificationManager: NotificationManager
    get() = getSystemService(NotificationManager::class.java)

  override fun onCreate() {
    super.onCreate()
    ensureChannels()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_START -> {
        val sec = intent.getIntExtra(EXTRA_SECONDS, 60).coerceAtLeast(5)
        exerciseName = intent.getStringExtra(EXTRA_EXERCISE).orEmpty()
        totalSec = sec
        endElapsedMs = SystemClock.elapsedRealtime() + sec * 1000L
        lastPublishedSec = sec
        startForegroundWithNotification(sec)
        startTicker()
      }
      ACTION_ADJUST -> {
        if (endElapsedMs > 0L) {
          val delta = intent.getIntExtra(EXTRA_SECONDS, 15)
          endElapsedMs = (endElapsedMs + delta * 1000L).coerceAtLeast(SystemClock.elapsedRealtime() + 1000L)
          val rem = remainingSeconds()
          if (rem > totalSec) totalSec = rem
          lastPublishedSec = rem
          publishTick(rem)
        }
      }
      ACTION_STOP -> {
        stopTimer()
      }
    }
    return START_NOT_STICKY
  }

  private fun remainingSeconds(): Int {
    val diffMs = endElapsedMs - SystemClock.elapsedRealtime()
    return ((diffMs + 999L) / 1000L).toInt().coerceAtLeast(0)
  }

  private fun startTicker() {
    tickerJob?.cancel()
    tickerJob = serviceScope.launch {
      while (true) {
        val now = SystemClock.elapsedRealtime()
        val diffMs = endElapsedMs - now
        if (diffMs <= 0L) {
          onTimerFinished()
          break
        }
        val rem = ((diffMs + 999L) / 1000L).toInt().coerceAtLeast(0)
        if (rem != lastPublishedSec) {
          lastPublishedSec = rem
          publishTick(rem)
        }
        // Sleep exactly until the next second boundary (+10ms) to minimize wakeups & battery draw
        val remainderMs = diffMs % 1000L
        val sleepMs = if (remainderMs == 0L) 1000L else remainderMs + 10L
        delay(sleepMs.coerceIn(50L, 1010L))
      }
    }
  }

  private fun publishTick(rem: Int) {
    RestTimerController.update(
      RestTimerUiState(
        isRunning = true,
        remainingSec = rem,
        totalSec = totalSec.coerceAtLeast(rem),
        exerciseName = exerciseName,
        finishedEventId = RestTimerController.state.value.finishedEventId,
      )
    )
    runCatching {
      notificationManager.notify(NOTIF_ONGOING_ID, buildOngoingNotification(rem))
    }
  }

  private fun onTimerFinished() {
    RestTimerController.update(
      RestTimerUiState(
        isRunning = false,
        finishedEventId = SystemClock.elapsedRealtime(),
      )
    )
    endElapsedMs = 0L
    lastPublishedSec = -1
    vibrateFinished()
    showFinishedNotification()
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun stopTimer() {
    tickerJob?.cancel()
    endElapsedMs = 0L
    lastPublishedSec = -1
    RestTimerController.update(
      RestTimerUiState(finishedEventId = RestTimerController.state.value.finishedEventId)
    )
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun startForegroundWithNotification(rem: Int) {
    RestTimerController.update(
      RestTimerUiState(
        isRunning = true,
        remainingSec = rem,
        totalSec = totalSec,
        exerciseName = exerciseName,
        finishedEventId = RestTimerController.state.value.finishedEventId,
      )
    )
    runCatching {
      startForeground(
        NOTIF_ONGOING_ID,
        buildOngoingNotification(rem),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    }
  }

  private fun buildOngoingNotification(rem: Int) = NotificationCompat.Builder(this, CHANNEL_ONGOING)
    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
    .setContentTitle("Descanso: ${WorkoutMath.formatSeconds(rem)}")
    .setContentText(exerciseName.ifBlank { "Próxima série em breve" })
    .setOngoing(true)
    .setOnlyAlertOnce(true)
    .setSilent(true)
    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
    .setProgress(totalSec.coerceAtLeast(1), (totalSec - rem).coerceIn(0, totalSec.coerceAtLeast(1)), false)
    .setContentIntent(openAppPendingIntent())
    .addAction(0, "+15s", serviceActionIntent(ACTION_ADJUST, 15, 101))
    .addAction(0, "Pular", serviceActionIntent(ACTION_STOP, 0, 102))
    .build()

  private fun showFinishedNotification() {
    val notif = NotificationCompat.Builder(this, CHANNEL_ALERT)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle("Descanso finalizado!")
      .setContentText(if (exerciseName.isNotBlank()) "Hora da próxima série de $exerciseName" else "Hora da próxima série")
      .setAutoCancel(true)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
      .setContentIntent(openAppPendingIntent())
      .build()
    runCatching {
      notificationManager.notify(NOTIF_DONE_ID, notif)
    }
  }

  private fun vibrateFinished() {
    runCatching {
      val vm = getSystemService(VibratorManager::class.java)
      vm.defaultVibrator.vibrate(
        VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250, 150, 400), -1)
      )
    }
  }

  private fun openAppPendingIntent(): PendingIntent {
    val intent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(this, 100, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  }

  private fun serviceActionIntent(action: String, seconds: Int, reqCode: Int): PendingIntent {
    val intent = Intent(this, RestTimerService::class.java).apply {
      this.action = action
      putExtra(EXTRA_SECONDS, seconds)
    }
    return PendingIntent.getService(this, reqCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  }

  private fun ensureChannels() {
    val ongoing = NotificationChannel(
      CHANNEL_ONGOING,
      "Timer de descanso",
      NotificationManager.IMPORTANCE_LOW,
    ).apply {
      description = "Contagem regressiva de descanso durante o treino"
      setShowBadge(false)
    }

    val alert = NotificationChannel(
      CHANNEL_ALERT,
      "Fim do descanso",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "Aviso sonoro e vibração quando o descanso termina"
      enableVibration(true)
    }

    notificationManager.createNotificationChannel(ongoing)
    notificationManager.createNotificationChannel(alert)
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    // Keep foreground timer active even if user swipes the app away from recents
    super.onTaskRemoved(rootIntent)
  }

  override fun onDestroy() {
    tickerJob?.cancel()
    serviceScope.cancel()
    if (RestTimerController.state.value.isRunning) {
      RestTimerController.update(RestTimerUiState())
    }
    super.onDestroy()
  }

  companion object {
    const val ACTION_START = "com.meutreino.timer.START"
    const val ACTION_ADJUST = "com.meutreino.timer.ADJUST"
    const val ACTION_STOP = "com.meutreino.timer.STOP"
    const val EXTRA_SECONDS = "extra_seconds"
    const val EXTRA_EXERCISE = "extra_exercise"

    private const val CHANNEL_ONGOING = "rest_timer_ongoing"
    private const val CHANNEL_ALERT = "rest_timer_done"
    private const val NOTIF_ONGOING_ID = 7001
    private const val NOTIF_DONE_ID = 7002
  }
}
