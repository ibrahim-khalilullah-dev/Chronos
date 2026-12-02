package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.RoutineRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

@Immutable
data class ActiveAutomationState(
  val isRunning: Boolean = false,
  val taskId: String? = null,
  val taskTitle: String? = null,
  val voiceMessage: String? = null,
  val isDndActive: Boolean = false,
  val isSpeaking: Boolean = false,
  val isVoiceEnabled: Boolean = true,
  val notificationTitle: String? = null,
  val notificationBody: String? = null,
  val formattedEndTime: String? = null
)

class RoutineAutomationService : Service(), TextToSpeech.OnInitListener {

  companion object {
    const val CHANNEL_ID = "chronos_automation_silent_channel"
    private const val LEGACY_CHANNEL_ID = "chronos_automation_channel"
    const val NOTIFICATION_ID = 1001
    const val ACTION_STOP_AUTOMATION = "com.example.ACTION_STOP_AUTOMATION"
    private const val WAKELOCK_MAX_TIMEOUT_MS = 25_000L
    private const val TTS_SAFETY_TIMEOUT_MS = 20_000L
    private const val RINGTONE_MAX_TIMEOUT_MS = 10_000L

    private const val SCREEN_BUTTON_GUARD_MS = 200L
    private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
    private const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"
    private const val EXTRA_PREV_VOLUME_STREAM_VALUE = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE"
    private val WATCHED_VOLUME_STREAMS = intArrayOf(
      AudioManager.STREAM_ALARM,
      AudioManager.STREAM_MUSIC,
      AudioManager.STREAM_RING,
      AudioManager.STREAM_NOTIFICATION
    )

    private val _serviceState = MutableStateFlow(ActiveAutomationState())
    val serviceState: StateFlow<ActiveAutomationState> = _serviceState.asStateFlow()

    @Volatile
    private var activeInstance: RoutineAutomationService? = null

    fun onDndApplied(taskId: String?) {
      val current = _serviceState.value
      if (current.isRunning && (taskId == null || current.taskId == taskId)) {
        _serviceState.value = current.copy(isDndActive = true)
      }
      activeInstance?.let { instance ->
        if (taskId == null || instance.activeTaskId == taskId) {
          instance.currentDndApplied = true
        }
      }
    }

    private data class SpeechQueueItem(
      val text: String,
      val voiceVolume: Float,
      val taskId: String?,
      val isEndAnnouncement: Boolean
    )

    fun stopVoiceIfSpeaking(context: Context): Boolean {
      val instance = activeInstance
      val state = _serviceState.value
      if (instance != null && (state.isSpeaking || instance.hasActiveVoiceSession())) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
          instance.stopVoiceOnly()
        } else {
          Handler(Looper.getMainLooper()).post {
            instance.stopVoiceOnly()
          }
        }
        return true
      }
      if (state.isSpeaking) {
        _serviceState.value = state.copy(isSpeaking = false)
        return true
      }
      return false
    }

    fun requestStop(context: Context, taskId: String?) {
      val current = _serviceState.value
      if (!current.isRunning) return
      if (taskId != null && current.taskId != taskId) return
      val instance = activeInstance
      if (instance != null && (taskId == null || instance.activeTaskId == taskId)) {
        Handler(Looper.getMainLooper()).post {
          if (taskId == null || instance.activeTaskId == taskId) {
            instance.stopAutomation()
          }
        }
      } else {
        try {
          context.stopService(Intent(context, RoutineAutomationService::class.java))
        } catch (_: Exception) {}
      }
    }
  }

  private var tts: TextToSpeech? = null
  private var wakeLock: PowerManager.WakeLock? = null
  private var audioManager: AudioManager? = null
  private var audioFocusRequest: AudioFocusRequest? = null
  private var isTtsReady = false
  private var triedGoogleTtsFallback = false
  private var pendingSpeechText: String? = null
  private var activeTaskId: String? = null
  private var activeUtteranceId: String? = null
  private var currentDndApplied = false
  private var isDndConfiguredForTask = false
  private var dndHandler: Handler? = null
  private var dndRunnable: Runnable? = null
  private val mainHandler = Handler(Looper.getMainLooper())
  private var ttsDelayRunnable: Runnable? = null
  private var ttsRetryRunnable: Runnable? = null
  private var ttsSafetyTimeoutRunnable: Runnable? = null
  private var isVoiceEnabled = true
  private var voiceVolume = 1.0f
  private var activeRingtone: Ringtone? = null
  private var activeMediaPlayer: MediaPlayer? = null
  private var ringtoneTimeoutRunnable: Runnable? = null
  private var voiceSessionStartElapsedMs: Long = 0L
  private var hardwareStopReceiver: BroadcastReceiver? = null
  private var volumeSettingsObserver: ContentObserver? = null
  private var isHardwareStopRegistered = false
  private val initialStreamVolumes = mutableMapOf<Int, Int>()
  private val speechQueue = ArrayDeque<SpeechQueueItem>()
  private var activeSpeechItem: SpeechQueueItem? = null
  private var pendingStopAfterSpeech = false
  private var transientForegroundActive = false
  private var transientCleanupRunnable: Runnable? = null
  @Volatile
  private var isStopping = false

  override fun onCreate() {
    super.onCreate()
    isStopping = false
    activeInstance = this
    createNotificationChannel()
    audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  }

  private fun acquireWakeLock() {
    try {
      if (wakeLock == null) {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(
          PowerManager.PARTIAL_WAKE_LOCK,
          "chronos:routine_automation_wakelock"
        )?.apply {
          setReferenceCounted(false)
        }
      }
      if (wakeLock?.isHeld == false) {
        wakeLock?.acquire(WAKELOCK_MAX_TIMEOUT_MS)
      }
    } catch (_: Exception) {}
  }

  private fun releaseWakeLock() {
    try {
      if (wakeLock?.isHeld == true) {
        wakeLock?.release()
      }
    } catch (_: Exception) {}
  }

  private fun cancelTtsSafetyTimeout() {
    ttsSafetyTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
    ttsSafetyTimeoutRunnable = null
  }

  private fun scheduleTtsSafetyTimeout() {
    cancelTtsSafetyTimeout()
    val timeoutRunnable = Runnable {
      ttsSafetyTimeoutRunnable = null
      onSpeechItemFinished()
    }
    ttsSafetyTimeoutRunnable = timeoutRunnable
    mainHandler.postDelayed(timeoutRunnable, TTS_SAFETY_TIMEOUT_MS)
  }

  private fun hasActiveVoiceSession(): Boolean {
    return ttsDelayRunnable != null || tts != null || _serviceState.value.isSpeaking ||
      speechQueue.isNotEmpty() || activeSpeechItem != null
  }

  internal fun isHardwareStopRegisteredForTesting(): Boolean = isHardwareStopRegistered

  private fun registerVoiceStopHardwareListeners() {
    unregisterVoiceStopHardwareListeners()
    val am = audioManager
    if (am != null) {
      for (stream in WATCHED_VOLUME_STREAMS) {
        try {
          initialStreamVolumes[stream] = am.getStreamVolume(stream)
        } catch (_: Exception) {}
      }
    }

    val receiver = object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
          Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON -> {
            val elapsed = SystemClock.elapsedRealtime() - voiceSessionStartElapsedMs
            if (elapsed > SCREEN_BUTTON_GUARD_MS) {
              stopVoiceOnly()
            }
          }
          VOLUME_CHANGED_ACTION -> {
            val newVol = intent.getIntExtra(EXTRA_VOLUME_STREAM_VALUE, -1)
            val prevVol = intent.getIntExtra(EXTRA_PREV_VOLUME_STREAM_VALUE, -1)
            if (newVol >= 0 && prevVol >= 0 && newVol == prevVol) {
              return
            }
            stopVoiceOnly()
          }
        }
      }
    }
    try {
      val filter = IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(VOLUME_CHANGED_ACTION)
      }
      ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
      hardwareStopReceiver = receiver
      isHardwareStopRegistered = true
    } catch (_: Exception) {
      hardwareStopReceiver = null
      isHardwareStopRegistered = false
    }

    val observer = object : ContentObserver(mainHandler) {
      override fun onChange(selfChange: Boolean, uri: Uri?) {
        val lastSeg = uri?.lastPathSegment
        val currAm = audioManager
        if (currAm != null) {
          var streamChanged = false
          for (stream in WATCHED_VOLUME_STREAMS) {
            val currentVol = try {
              currAm.getStreamVolume(stream)
            } catch (_: Exception) {
              continue
            }
            val prevVol = initialStreamVolumes[stream]
            if (prevVol != null && currentVol != prevVol) {
              initialStreamVolumes[stream] = currentVol
              streamChanged = true
            }
          }
          if (streamChanged || (lastSeg != null && lastSeg.startsWith("volume_"))) {
            stopVoiceOnly()
          }
        } else if (lastSeg != null && lastSeg.startsWith("volume_")) {
          stopVoiceOnly()
        }
      }
    }
    try {
      contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
      volumeSettingsObserver = observer
    } catch (_: Exception) {
      volumeSettingsObserver = null
    }
  }

  private fun unregisterVoiceStopHardwareListeners() {
    hardwareStopReceiver?.let { receiver ->
      try {
        unregisterReceiver(receiver)
      } catch (_: Exception) {}
    }
    hardwareStopReceiver = null
    isHardwareStopRegistered = false

    volumeSettingsObserver?.let { observer ->
      try {
        contentResolver.unregisterContentObserver(observer)
      } catch (_: Exception) {}
    }
    volumeSettingsObserver = null
    initialStreamVolumes.clear()
  }

  private fun cancelTransientCleanup() {
    transientCleanupRunnable?.let { mainHandler.removeCallbacks(it) }
    transientCleanupRunnable = null
  }

  private fun finishTransientReminder() {
    cancelTransientCleanup()
    transientForegroundActive = false
    abandonTransientAudioFocus()
    releaseWakeLock()
    if (activeTaskId == null) {
      _serviceState.value = ActiveAutomationState(isRunning = false, isDndActive = false)
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          stopForeground(STOP_FOREGROUND_DETACH)
        } else {
          @Suppress("DEPRECATION")
          stopForeground(false)
        }
      } catch (_: Exception) {}
      stopSelf()
    }
  }

  private fun enqueueSpeech(item: SpeechQueueItem) {
    if (item.text.isBlank()) return
    if (activeSpeechItem == null && tts == null) {
      activeSpeechItem = item
      voiceVolume = item.voiceVolume.coerceIn(0.0f, 1.0f)
      voiceSessionStartElapsedMs = SystemClock.elapsedRealtime()
      registerVoiceStopHardwareListeners()
      scheduleTtsSafetyTimeout()
      _serviceState.value = _serviceState.value.copy(isSpeaking = true)
      triggerLazyTtsSpeech(item.text)
    } else {
      speechQueue.addLast(item)
      _serviceState.value = _serviceState.value.copy(isSpeaking = true)
    }
  }

  private fun onSpeechItemFinished() {
    cancelTtsSafetyTimeout()
    val next = if (speechQueue.isNotEmpty()) speechQueue.removeFirst() else null
    if (next != null) {
      activeSpeechItem = next
      voiceVolume = next.voiceVolume.coerceIn(0.0f, 1.0f)
      voiceSessionStartElapsedMs = SystemClock.elapsedRealtime()
      registerVoiceStopHardwareListeners()
      scheduleTtsSafetyTimeout()
      _serviceState.value = _serviceState.value.copy(isSpeaking = true)
      triggerLazyTtsSpeech(next.text)
    } else {
      activeSpeechItem = null
      _serviceState.value = _serviceState.value.copy(isSpeaking = ttsDelayRunnable != null)
      releaseTtsEngine()
      if (pendingStopAfterSpeech && activeTaskId == null) {
        pendingStopAfterSpeech = false
        stopAutomation()
      } else if (transientForegroundActive && activeTaskId == null && ttsDelayRunnable == null) {
        finishTransientReminder()
      }
    }
  }

  internal fun stopVoiceOnly() {
    ttsDelayRunnable?.let { mainHandler.removeCallbacks(it) }
    ttsDelayRunnable = null
    speechQueue.clear()
    activeSpeechItem = null
    stopActiveSoundAlert()
    releaseTtsEngine()
    val current = _serviceState.value
    if (current.isSpeaking) {
      _serviceState.value = current.copy(isSpeaking = false)
    }
    if (pendingStopAfterSpeech && activeTaskId == null) {
      pendingStopAfterSpeech = false
      stopAutomation()
    } else if (transientForegroundActive && activeTaskId == null) {
      finishTransientReminder()
    }
  }

  private fun releaseTtsEngine() {
    cancelTtsSafetyTimeout()
    ttsRetryRunnable?.let { mainHandler.removeCallbacks(it) }
    ttsRetryRunnable = null
    unregisterVoiceStopHardwareListeners()
    pendingSpeechText = null
    activeUtteranceId = null
    isTtsReady = false
    triedGoogleTtsFallback = false
    try {
      tts?.stop()
    } catch (_: Exception) {}
    try {
      tts?.shutdown()
    } catch (_: Exception) {}
    tts = null
    abandonTransientAudioFocus()
    if (activeRingtone == null && activeMediaPlayer == null) {
      releaseWakeLock()
    }
  }

  private fun cancelRingtoneTimeout() {
    ringtoneTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
    ringtoneTimeoutRunnable = null
  }

  private fun scheduleRingtoneTimeout() {
    cancelRingtoneTimeout()
    val timeoutRunnable = Runnable {
      ringtoneTimeoutRunnable = null
      stopActiveSoundAlert()
    }
    ringtoneTimeoutRunnable = timeoutRunnable
    mainHandler.postDelayed(timeoutRunnable, RINGTONE_MAX_TIMEOUT_MS)
  }

  private fun stopActiveSoundAlert() {
    cancelRingtoneTimeout()
    try {
      activeRingtone?.stop()
    } catch (_: Exception) {}
    activeRingtone = null
    try {
      activeMediaPlayer?.let { mp ->
        if (mp.isPlaying) {
          mp.stop()
        }
        mp.reset()
        mp.release()
      }
    } catch (_: Exception) {}
    activeMediaPlayer = null
    if (tts == null && !hasActiveVoiceSession()) {
      releaseWakeLock()
    }
  }

  private fun requestTransientAudioFocus(): Boolean {
    val am = audioManager ?: return false
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val playbackAttributes = AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ALARM)
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .build()

        val afr = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
          .setAudioAttributes(playbackAttributes)
          .setAcceptsDelayedFocusGain(false)
          .setOnAudioFocusChangeListener { /* No-op for transient ducking */ }
          .build()
        audioFocusRequest = afr
        am.requestAudioFocus(afr) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
      } else {
        @Suppress("DEPRECATION")
        am.requestAudioFocus(
          null,
          AudioManager.STREAM_ALARM,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
      }
    } catch (_: Exception) {
      false
    }
  }

  private fun abandonTransientAudioFocus() {
    val am = audioManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
      } else {
        @Suppress("DEPRECATION")
        am.abandonAudioFocus(null)
      }
    } catch (_: Exception) {}
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent == null) {
      releaseTtsEngine()
      stopSelf()
      return START_NOT_STICKY
    }

    if (intent.action == ACTION_STOP_AUTOMATION) {
      val targetTaskId = intent.getStringExtra(AutomationManager.EXTRA_TASK_ID)
      // Guard: Only stop if targetTaskId is null (manual user stop) or matches activeTaskId!
      if (targetTaskId == null || targetTaskId == activeTaskId) {
        speechQueue.clear()
        activeSpeechItem = null
        pendingStopAfterSpeech = false
        stopAutomation()
      }
      return START_NOT_STICKY
    }

    if (intent.action == AutomationManager.ACTION_END_TASK) {
      val targetTaskId = intent.getStringExtra(AutomationManager.EXTRA_TASK_ID)
      val endVoice = intent.getStringExtra(AutomationManager.EXTRA_END_VOICE_MESSAGE) ?: ""
      val endVoiceEnabled = intent.getBooleanExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, true)
      val endVoiceVolume = intent.getFloatExtra(AutomationManager.EXTRA_VOICE_VOLUME, 1.0f).coerceIn(0.0f, 1.0f)
      val shouldSpeakEndVoice = endVoiceEnabled && endVoice.isNotBlank()

      if (targetTaskId == null || targetTaskId == activeTaskId) {
        if (shouldSpeakEndVoice) {
          cancelTransientCleanup()
          transientForegroundActive = false
          dndRunnable?.let { dndHandler?.removeCallbacks(it) }
          dndRunnable = null
          dndHandler = null
          ttsDelayRunnable?.let { mainHandler.removeCallbacks(it) }
          ttsDelayRunnable = null
          stopActiveSoundAlert()

          val stoppedTaskId = activeTaskId
          val activeDndOwner = AutomationManager.getActiveDndTaskId(this)
          if ((currentDndApplied || isDndConfiguredForTask) &&
            (activeDndOwner == null || (stoppedTaskId != null && activeDndOwner == stoppedTaskId)) &&
            !AutomationManager.hasZeroDelayFollowUpDndTask(this, stoppedTaskId)
          ) {
            AutomationManager.setDndMode(this, false, stoppedTaskId)
          }
          currentDndApplied = false
          isDndConfiguredForTask = false
          activeTaskId = null
          pendingStopAfterSpeech = true
          acquireWakeLock()

          val endTitle = intent.getStringExtra(AutomationManager.EXTRA_TASK_TITLE)
            ?: _serviceState.value.taskTitle
            ?: "Routine Completed"
          val notif = buildNotification(
            title = endTitle,
            categoryEmoji = "✅",
            categoryName = "Task Completed",
            formattedDuration = "",
            formattedEndTime = "",
            voiceMessage = endVoice,
            isOngoing = false
          )
          try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
              startForeground(NOTIFICATION_ID, notif)
            }
          } catch (_: Exception) {}

          _serviceState.value = _serviceState.value.copy(
            isRunning = true,
            isDndActive = false,
            isSpeaking = true
          )
          enqueueSpeech(
            SpeechQueueItem(
              text = endVoice,
              voiceVolume = endVoiceVolume,
              taskId = targetTaskId,
              isEndAnnouncement = true
            )
          )
        } else {
          stopAutomation()
        }
      } else if (shouldSpeakEndVoice) {
        // Follow-up task is already active: preserve active task ID, DND, and notification, and queue end voice cleanly
        acquireWakeLock()
        enqueueSpeech(
          SpeechQueueItem(
            text = endVoice,
            voiceVolume = endVoiceVolume,
            taskId = targetTaskId,
            isEndAnnouncement = true
          )
        )
      }
      return START_NOT_STICKY
    }

    if (intent.action == AutomationManager.ACTION_APPLY_DND) {
      currentDndApplied = true
      _serviceState.value = _serviceState.value.copy(isDndActive = true)
      return START_NOT_STICKY
    }

    isStopping = false
    val taskId = intent.getStringExtra(AutomationManager.EXTRA_TASK_ID) ?: "task_${System.currentTimeMillis()}"
    val title = intent.getStringExtra(AutomationManager.EXTRA_TASK_TITLE) ?: "Scheduled Task"
    val voiceMessage = intent.getStringExtra(AutomationManager.EXTRA_VOICE_MESSAGE) ?: ""
    val enableDnd = intent.getBooleanExtra(AutomationManager.EXTRA_ENABLE_DND, false)
    val dndDelayMinutes = intent.getIntExtra(AutomationManager.EXTRA_DND_DELAY_MINUTES, 0).coerceIn(0, 25)
    val enableHaptic = intent.getBooleanExtra(AutomationManager.EXTRA_ENABLE_HAPTIC, true)
    val reqIsVoiceEnabled = intent.getBooleanExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, true)
    val reqVoiceVolume = intent.getFloatExtra(AutomationManager.EXTRA_VOICE_VOLUME, 1.0f).coerceIn(0.0f, 1.0f)

    val isSoundAlertEnabled = intent.getBooleanExtra(AutomationManager.EXTRA_IS_SOUND_ALERT_ENABLED, true)
    val ringtoneUriString = intent.getStringExtra(AutomationManager.EXTRA_CUSTOM_RINGTONE_URI)

    val notifTitle = intent.getStringExtra(AutomationManager.EXTRA_NOTIFICATION_TITLE) ?: title
    val notifBody = intent.getStringExtra(AutomationManager.EXTRA_NOTIFICATION_BODY) ?: voiceMessage
    val categoryEmoji = intent.getStringExtra(AutomationManager.EXTRA_CATEGORY_EMOJI) ?: "⏱️"
    val categoryName = intent.getStringExtra(AutomationManager.EXTRA_CATEGORY_NAME) ?: "Routine Focus"
    val formattedDuration = intent.getStringExtra(AutomationManager.EXTRA_FORMATTED_DURATION) ?: ""
    val formattedEndTime = intent.getStringExtra(AutomationManager.EXTRA_FORMATTED_END_TIME) ?: ""
    val formattedDndStartTime = intent.getStringExtra(AutomationManager.EXTRA_FORMATTED_DND_START_TIME) ?: ""
    val durationMinutes = intent.getIntExtra(AutomationManager.EXTRA_DURATION_MINUTES, -1)

    if (durationMinutes == 0) {
      val reminderNotification = buildNotification(
        title = notifTitle,
        categoryEmoji = categoryEmoji,
        categoryName = categoryName,
        formattedDuration = formattedDuration.ifBlank { "Fixed Reminder (0m)" },
        formattedEndTime = "",
        voiceMessage = voiceMessage,
        isOngoing = false
      )
      val reminderNotifId = 2000 + (taskId.hashCode() and 0x0FFF)
      val hasActiveTimedTask = _serviceState.value.isRunning && activeTaskId != null && !transientForegroundActive
      if (hasActiveTimedTask) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(reminderNotifId, reminderNotification)
      } else {
        transientForegroundActive = true
        try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(reminderNotifId, reminderNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
          } else {
            startForeground(reminderNotifId, reminderNotification)
          }
        } catch (_: Exception) {
          val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
          nm?.notify(reminderNotifId, reminderNotification)
        }
      }

      acquireWakeLock()
      if (enableHaptic) {
        AutomationManager.triggerHaptic(this)
      }
      stopActiveSoundAlert()
      if (isSoundAlertEnabled) {
        playTaskRingtone(ringtoneUriString)
      }

      val shouldSpeakReminder = reqIsVoiceEnabled && voiceMessage.isNotBlank()
      if (shouldSpeakReminder) {
        val speechItem = SpeechQueueItem(
          text = voiceMessage,
          voiceVolume = reqVoiceVolume,
          taskId = taskId,
          isEndAnnouncement = false
        )
        voiceSessionStartElapsedMs = SystemClock.elapsedRealtime()
        registerVoiceStopHardwareListeners()
        scheduleTtsSafetyTimeout()
        _serviceState.value = _serviceState.value.copy(isSpeaking = true)
        if (isSoundAlertEnabled) {
          ttsDelayRunnable?.let { mainHandler.removeCallbacks(it) }
          val delayRunnable = Runnable {
            ttsDelayRunnable = null
            enqueueSpeech(speechItem)
          }
          ttsDelayRunnable = delayRunnable
          mainHandler.postDelayed(delayRunnable, 1500L)
        } else {
          enqueueSpeech(speechItem)
        }
      } else if (!hasActiveTimedTask && activeSpeechItem == null && speechQueue.isEmpty()) {
        cancelTransientCleanup()
        val cleanupDelay = if (isSoundAlertEnabled) 3500L else 500L
        val cleanupRunnable = Runnable {
          transientCleanupRunnable = null
          finishTransientReminder()
        }
        transientCleanupRunnable = cleanupRunnable
        mainHandler.postDelayed(cleanupRunnable, cleanupDelay)
      }
      return START_NOT_STICKY
    }

    cancelTransientCleanup()
    transientForegroundActive = false
    pendingStopAfterSpeech = false
    isDndConfiguredForTask = enableDnd
    isVoiceEnabled = reqIsVoiceEnabled
    voiceVolume = reqVoiceVolume

    val previousTaskId = activeTaskId
    activeTaskId = taskId
    ttsDelayRunnable?.let { mainHandler.removeCallbacks(it) }
    ttsDelayRunnable = null

    acquireWakeLock()

    // Start as Foreground Service with clean routine notification
    val notification = buildNotification(
      title = notifTitle,
      categoryEmoji = categoryEmoji,
      categoryName = categoryName,
      formattedDuration = formattedDuration,
      formattedEndTime = formattedEndTime,
      voiceMessage = voiceMessage,
      isOngoing = true
    )
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
      } else {
        startForeground(NOTIFICATION_ID, notification)
      }
    } catch (e: Exception) {
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      nm?.notify(NOTIFICATION_ID, notification)
    }

    // Apply DND mode strictly guarded by permission check & task ownership:
    // If dndDelayMinutes <= 0 && enableDnd, engage DND immediately; if dndDelayMinutes > 0, AlarmManager fires ACTION_APPLY_DND
    val activeDndOwner = AutomationManager.getActiveDndTaskId(this)
    if (enableDnd && AutomationManager.isDndPermissionGranted(this)) {
      if (dndDelayMinutes <= 0) {
        currentDndApplied = AutomationManager.setDndMode(
          context = this,
          enabled = true,
          taskId = taskId,
          taskTitle = title,
          startTimeLabel = formattedDndStartTime.ifBlank { null },
          endTimeLabel = formattedEndTime.ifBlank { null }
        )
      } else {
        if (currentDndApplied && (activeDndOwner == null || activeDndOwner == previousTaskId || activeDndOwner == taskId)) {
          AutomationManager.setDndMode(this, false, activeDndOwner ?: taskId)
        }
        currentDndApplied = false
      }
    } else {
      if (currentDndApplied && (activeDndOwner == null || activeDndOwner == previousTaskId || activeDndOwner == taskId)) {
        AutomationManager.setDndMode(this, false, activeDndOwner ?: taskId)
      }
      currentDndApplied = false
    }

    // Decoupled Haptic Pulse (fires independently of sound alert toggle)
    if (enableHaptic) {
      AutomationManager.triggerHaptic(this)
    }

    // Decoupled Ringtone / Chime Sound Alert (silent notification channel ensures no double-chime)
    stopActiveSoundAlert()
    if (isSoundAlertEnabled) {
      playTaskRingtone(ringtoneUriString)
    }

    // Decoupled Lazy Voice Reminder via TTS (only speaks when enabled AND message is non-blank)
    val shouldSpeak = isVoiceEnabled && voiceMessage.isNotBlank()
    val hasPendingSpeech = activeSpeechItem != null || speechQueue.isNotEmpty()
    if (shouldSpeak) {
      val startItem = SpeechQueueItem(
        text = voiceMessage,
        voiceVolume = reqVoiceVolume,
        taskId = taskId,
        isEndAnnouncement = false
      )
      voiceSessionStartElapsedMs = SystemClock.elapsedRealtime()
      registerVoiceStopHardwareListeners()
      scheduleTtsSafetyTimeout()
      if (isSoundAlertEnabled) {
        val runnable = Runnable {
          ttsDelayRunnable = null
          if (activeTaskId == taskId) {
            enqueueSpeech(startItem)
          }
        }
        ttsDelayRunnable = runnable
        mainHandler.postDelayed(runnable, 1500L)
      } else {
        enqueueSpeech(startItem)
      }
    } else if (!hasPendingSpeech) {
      releaseTtsEngine()
    }

    _serviceState.value = ActiveAutomationState(
      isRunning = true,
      taskId = taskId,
      taskTitle = title,
      voiceMessage = voiceMessage,
      isDndActive = currentDndApplied,
      isSpeaking = shouldSpeak || hasPendingSpeech,
      isVoiceEnabled = isVoiceEnabled,
      notificationTitle = notifTitle,
      notificationBody = notifBody,
      formattedEndTime = formattedEndTime.ifBlank { null }
    )

    return START_NOT_STICKY
  }

  private fun playTaskRingtone(ringtoneUriString: String?) {
    val soundUri = try {
      if (!ringtoneUriString.isNullOrBlank()) {
        Uri.parse(ringtoneUriString)
      } else {
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
      }
    } catch (_: Exception) {
      RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    } ?: return

    val alarmAttrs = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_ALARM)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .build()

    var playedViaRingtone = false
    try {
      val ringtone = RingtoneManager.getRingtone(applicationContext, soundUri)
      if (ringtone != null) {
        ringtone.audioAttributes = alarmAttrs
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          ringtone.isLooping = false
        }
        activeRingtone = ringtone
        ringtone.play()
        scheduleRingtoneTimeout()
        playedViaRingtone = true
      }
    } catch (_: Exception) {
      activeRingtone = null
    }

    if (!playedViaRingtone) {
      try {
        val mp = MediaPlayer().apply {
          setAudioAttributes(alarmAttrs)
          setDataSource(applicationContext, soundUri)
          isLooping = false
          setOnCompletionListener {
            stopActiveSoundAlert()
          }
          setOnErrorListener { _, _, _ ->
            stopActiveSoundAlert()
            true
          }
          prepare()
          start()
        }
        activeMediaPlayer = mp
      } catch (_: Exception) {
        stopActiveSoundAlert()
      }
    }
  }

  private fun createTtsForConfiguredPreset(presetId: String): TextToSpeech {
    val preferredEngine = AutomationManager.parseSysVoiceId(presetId)?.first
    return if (!preferredEngine.isNullOrBlank()) {
      TextToSpeech(applicationContext, this, preferredEngine)
    } else {
      TextToSpeech(applicationContext, this)
    }
  }

  private fun triggerLazyTtsSpeech(text: String) {
    val shaped = AutomationManager.shapeProsodyText(text)
    if (activeSpeechItem == null || shaped.isBlank()) {
      onSpeechItemFinished()
      return
    }
    if (tts == null) {
      isTtsReady = false
      triedGoogleTtsFallback = false
      pendingSpeechText = shaped
      try {
        val presetId = RoutineRepository(applicationContext).getVoicePresetId()
        tts = createTtsForConfiguredPreset(presetId)
      } catch (_: Exception) {
        onSpeechItemFinished()
      }
    } else if (isTtsReady) {
      speakMessage(shaped)
    } else {
      pendingSpeechText = shaped
    }
  }

  override fun onInit(status: Int) {
    if (activeSpeechItem == null) {
      _serviceState.value = _serviceState.value.copy(isSpeaking = false)
      releaseTtsEngine()
      return
    }
    val repo = RoutineRepository(applicationContext)
    val presetId = repo.getVoicePresetId()
    val hasSysEngine = AutomationManager.parseSysVoiceId(presetId) != null
    if (status == TextToSpeech.SUCCESS) {
      try {
        val pending = pendingSpeechText
        if (pending != null &&
          !hasSysEngine &&
          AutomationManager.containsBengali(pending) &&
          !AutomationManager.isBengaliTtsAvailable(tts) &&
          !triedGoogleTtsFallback &&
          AutomationManager.hasGoogleTtsEngine(this)
        ) {
          triedGoogleTtsFallback = true
          isTtsReady = false
          try {
            tts?.shutdown()
          } catch (_: Exception) {}
          tts = TextToSpeech(applicationContext, this, "com.google.android.tts")
          return
        }

        AutomationManager.configureAlarmTtsAttributes(tts)
        AutomationManager.applyTtsLanguage(tts, pending ?: "", presetId)
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
          override fun onStart(utteranceId: String?) {
            _serviceState.value = _serviceState.value.copy(isSpeaking = true)
          }

          override fun onDone(utteranceId: String?) {
            if (utteranceId != null && utteranceId.contains("_seg_")) return
            mainHandler.post {
              onSpeechItemFinished()
            }
          }

          @Deprecated("Deprecated in Java")
          override fun onError(utteranceId: String?) {
            if (utteranceId != null && utteranceId.contains("_seg_")) return
            mainHandler.post {
              onSpeechItemFinished()
            }
          }

          override fun onError(utteranceId: String?, errorCode: Int) {
            if (utteranceId != null && utteranceId.contains("_seg_")) return
            mainHandler.post {
              onSpeechItemFinished()
            }
          }
        })
        isTtsReady = true
        if (activeSpeechItem != null) {
          pending?.let {
            speakMessage(it)
            pendingSpeechText = null
          } ?: onSpeechItemFinished()
        }
      } catch (_: Exception) {
        onSpeechItemFinished()
      }
    } else {
      if (!triedGoogleTtsFallback && AutomationManager.hasGoogleTtsEngine(this)) {
        triedGoogleTtsFallback = true
        isTtsReady = false
        try {
          tts?.shutdown()
        } catch (_: Exception) {}
        try {
          tts = TextToSpeech(applicationContext, this, "com.google.android.tts")
          return
        } catch (_: Exception) {}
      }
      onSpeechItemFinished()
    }
  }

  private fun speakMessage(text: String, allowRetry: Boolean = true) {
    val shaped = AutomationManager.shapeProsodyText(text)
    if (activeSpeechItem == null || tts == null || shaped.isBlank()) {
      onSpeechItemFinished()
      return
    }
    try {
      val repo = RoutineRepository(applicationContext)
      val presetId = repo.getVoicePresetId()
      val hasSysEngine = AutomationManager.parseSysVoiceId(presetId) != null
      if (!hasSysEngine &&
        AutomationManager.containsBengali(shaped) &&
        !AutomationManager.isBengaliTtsAvailable(tts) &&
        !triedGoogleTtsFallback &&
        AutomationManager.hasGoogleTtsEngine(this)
      ) {
        triedGoogleTtsFallback = true
        isTtsReady = false
        pendingSpeechText = shaped
        try {
          tts?.shutdown()
        } catch (_: Exception) {}
        tts = TextToSpeech(applicationContext, this, "com.google.android.tts")
        return
      }
      scheduleTtsSafetyTimeout()
      val effectiveVol = (activeSpeechItem?.voiceVolume ?: voiceVolume).coerceIn(0.0f, 1.0f)
      AutomationManager.configureAlarmTtsAttributes(tts)
      requestTransientAudioFocus()
      val params = AutomationManager.createTtsVolumeParams(effectiveVol)
      val uttId = "chronos_voice_${System.currentTimeMillis()}"
      activeUtteranceId = uttId
      val speakResult = AutomationManager.speakWithAutoDetect(
        tts = tts,
        text = shaped,
        presetId = presetId,
        volumeParams = params,
        utteranceId = uttId
      )
      if (speakResult == TextToSpeech.ERROR) {
        if (allowRetry) {
          ttsRetryRunnable?.let { mainHandler.removeCallbacks(it) }
          val retry = Runnable {
            ttsRetryRunnable = null
            if (activeSpeechItem != null && tts != null) {
              speakMessage(shaped, allowRetry = false)
            }
          }
          ttsRetryRunnable = retry
          mainHandler.postDelayed(retry, 180L)
        } else {
          onSpeechItemFinished()
        }
      }
    } catch (_: Exception) {
      onSpeechItemFinished()
    }
  }

  private fun stopAutomation() {
    if (isStopping) return
    isStopping = true
    try {
      cancelTransientCleanup()
      transientForegroundActive = false
      pendingStopAfterSpeech = false
      speechQueue.clear()
      activeSpeechItem = null
      dndRunnable?.let { dndHandler?.removeCallbacks(it) }
      dndRunnable = null
      dndHandler = null
      ttsDelayRunnable?.let { mainHandler.removeCallbacks(it) }
      ttsDelayRunnable = null
      stopActiveSoundAlert()
      val stoppedTaskId = activeTaskId
      val activeDndOwner = AutomationManager.getActiveDndTaskId(this)
      if ((currentDndApplied || isDndConfiguredForTask) &&
        (activeDndOwner == null || (stoppedTaskId != null && activeDndOwner == stoppedTaskId)) &&
        !AutomationManager.hasZeroDelayFollowUpDndTask(this, stoppedTaskId)
      ) {
        AutomationManager.setDndMode(this, false, stoppedTaskId)
      }
      currentDndApplied = false
      isDndConfiguredForTask = false
      releaseTtsEngine()
    } catch (_: Exception) {
    } finally {
      activeTaskId = null
      abandonTransientAudioFocus()
      releaseWakeLock()
      _serviceState.value = ActiveAutomationState(isRunning = false, isDndActive = false)
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
          @Suppress("DEPRECATION")
          stopForeground(true)
        }
      } catch (_: Exception) {}
      stopSelf()
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      try {
        nm.deleteNotificationChannel(LEGACY_CHANNEL_ID)
      } catch (_: Exception) {}
      val name = "Routine Automation"
      val descriptionText = "Lock-screen routine banners and DND automation"
      val importance = NotificationManager.IMPORTANCE_HIGH
      val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
        description = descriptionText
        setSound(null, null)
        enableVibration(false)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      }
      nm.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(
    title: String,
    categoryEmoji: String,
    categoryName: String,
    formattedDuration: String,
    formattedEndTime: String = "",
    voiceMessage: String,
    isOngoing: Boolean = true
  ): Notification {
    val openIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openPending = PendingIntent.getActivity(
      this, 0, openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    // Clean notification layout without prefixes like "Category:" or "Duration:".
    // Format: ${categoryEmoji} ${categoryName}  •  ${formattedDuration}  •  Ends at ${formattedEndTime}
    val parts = mutableListOf<String>()
    if (categoryName.isNotBlank()) parts.add("$categoryEmoji $categoryName")
    if (formattedDuration.isNotBlank()) parts.add(formattedDuration)
    if (formattedEndTime.isNotBlank()) parts.add("Ends at $formattedEndTime")
    val contentLine = if (parts.isNotEmpty()) parts.joinToString("  •  ") else "$categoryEmoji Routine"

    // Clean, bold task title ONLY (No "Name:" or "Title:" prefix)
    val cleanTitle = title.trim()

    val builder = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(cleanTitle)
      .setContentText(contentLine)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setShowWhen(true)
      .setContentIntent(openPending)
      .setOngoing(isOngoing)
      .setAutoCancel(!isOngoing)

    // Sub-text / Expanded Body: If custom voice/notification message exists, display it cleanly in BigTextStyle: “${voiceMessage}”
    val cleanVoice = voiceMessage.trim().removeSurrounding("“", "”").removeSurrounding("\"", "\"")
    val expandedText = if (cleanVoice.isNotBlank()) {
      "$contentLine\n\n“$cleanVoice”"
    } else {
      contentLine
    }
    builder.setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))

    return builder.build()
  }

  override fun onDestroy() {
    if (activeInstance === this) {
      activeInstance = null
    }
    try {
      if (!isStopping) {
        stopAutomation()
      } else {
        stopActiveSoundAlert()
        releaseTtsEngine()
      }
    } finally {
      super.onDestroy()
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null
}
