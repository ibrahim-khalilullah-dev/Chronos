package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.RoutineRepository
import com.example.service.AutomationManager
import com.example.service.RoutineAutomationService
import kotlinx.coroutines.launch

class RoutineAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val appContext = context.applicationContext ?: context
    when (action) {
      AutomationManager.ACTION_START_TASK -> {
        val serviceIntent = Intent(context, RoutineAutomationService::class.java).apply {
          this.action = AutomationManager.ACTION_START_TASK
          putExtras(intent)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          context.startForegroundService(serviceIntent)
        } else {
          context.startService(serviceIntent)
        }
        runAsyncWithWakeLock(goAsync()) {
          RoutineRepository(appContext).sweepExpiredAutoDeleteTasks()
          AutomationManager.rescheduleAllAlarms(appContext)
        }
      }
      AutomationManager.ACTION_APPLY_DND -> {
        val taskId = intent.getStringExtra(AutomationManager.EXTRA_TASK_ID)
        val taskEndMillis = intent.getLongExtra(AutomationManager.EXTRA_TASK_END_MILLIS, -1L)
        if (!taskId.isNullOrBlank()) {
          if (taskEndMillis > 0L && System.currentTimeMillis() >= taskEndMillis - 1000L) {
            runAsyncWithWakeLock(goAsync()) {
              RoutineRepository(appContext).sweepExpiredAutoDeleteTasks()
              AutomationManager.rescheduleAllAlarms(appContext)
            }
            return
          }
          val pendingResult: PendingResult? = goAsync()
          if (pendingResult != null) {
            AutomationManager.receiverScope.launch {
              try {
                RoutineRepository(appContext).sweepExpiredAutoDeleteTasks()
                handleApplyDnd(context, appContext, intent, taskId)
                AutomationManager.rescheduleAllAlarms(appContext)
              } finally {
                try {
                  pendingResult.finish()
                } catch (_: Exception) {}
              }
            }
          } else {
            handleApplyDnd(context, appContext, intent, taskId)
          }
        }
      }
      AutomationManager.ACTION_END_TASK -> {
        val taskId = intent.getStringExtra(AutomationManager.EXTRA_TASK_ID)
        val hasExplicitEnableDnd = intent.hasExtra(AutomationManager.EXTRA_ENABLE_DND)
        val enableDnd = intent.getBooleanExtra(AutomationManager.EXTRA_ENABLE_DND, false)

        val pendingResult: PendingResult? = goAsync()
        if (pendingResult != null) {
          AutomationManager.receiverScope.launch {
            try {
              RoutineRepository(appContext).sweepExpiredAutoDeleteTasks()
              handleEndTask(context, appContext, intent, taskId, hasExplicitEnableDnd, enableDnd)
              AutomationManager.rescheduleAllAlarms(appContext)
            } finally {
              try {
                pendingResult.finish()
              } catch (_: Exception) {}
            }
          }
        } else {
          handleEndTask(context, appContext, intent, taskId, hasExplicitEnableDnd, enableDnd)
        }
      }
    }
  }

  private fun handleApplyDnd(context: Context, appContext: Context, sourceIntent: Intent, taskId: String) {
    val repository = RoutineRepository(appContext)
    val targetTask = (repository.getAnchors() + repository.getDynamicTasks())
      .firstOrNull { it.id == taskId }
    if (targetTask != null && !targetTask.isDeleted && !targetTask.isCurrentlyPaused() && targetTask.enableDnd) {
      val isFridaySlot3 = targetTask.slotNumber == 3 && com.example.model.RoutineDay.today() == com.example.model.RoutineDay.FRIDAY
      val fallbackTitle = if (isFridaySlot3) targetTask.fridayTitle?.ifBlank { null } ?: targetTask.title else targetTask.title
      val fallbackStartMin = if (isFridaySlot3) targetTask.fridayStartTimeMinute ?: targetTask.startTimeMinute else targetTask.startTimeMinute
      val fallbackDur = if (isFridaySlot3) targetTask.fridayDurationMinutes ?: targetTask.durationMinutes else targetTask.durationMinutes
      val dndStartMin = ((fallbackStartMin + targetTask.dndDelayMinutes.coerceIn(0, 25)) % 1440 + 1440) % 1440
      val endMin = ((fallbackStartMin + fallbackDur) % 1440 + 1440) % 1440

      val title = sourceIntent.getStringExtra(AutomationManager.EXTRA_TASK_TITLE)?.takeIf { it.isNotBlank() } ?: fallbackTitle
      val startLabel = sourceIntent.getStringExtra(AutomationManager.EXTRA_FORMATTED_DND_START_TIME)?.takeIf { it.isNotBlank() }
        ?: com.example.model.RoutineTask.formatTime(dndStartMin)
      val endLabel = sourceIntent.getStringExtra(AutomationManager.EXTRA_FORMATTED_END_TIME)?.takeIf { it.isNotBlank() }
        ?: com.example.model.RoutineTask.formatTime(endMin)

      AutomationManager.setDndMode(
        context = context,
        enabled = true,
        taskId = taskId,
        taskTitle = title,
        startTimeLabel = startLabel,
        endTimeLabel = endLabel
      )
      RoutineAutomationService.onDndApplied(taskId)
    }
  }

  private fun handleEndTask(
    context: Context,
    appContext: Context,
    sourceIntent: Intent,
    taskId: String?,
    hasExplicitEnableDnd: Boolean,
    enableDnd: Boolean
  ) {
    val activeDndTaskId = AutomationManager.getActiveDndTaskId(context)
    val canReleaseByOwner = activeDndTaskId == null || (taskId != null && activeDndTaskId == taskId)
    val followUpTask = if (canReleaseByOwner) AutomationManager.findZeroDelayFollowUpDndTask(context, taskId) else null

    if (followUpTask != null) {
      val isFridaySlot3 = followUpTask.slotNumber == 3 && com.example.model.RoutineDay.today() == com.example.model.RoutineDay.FRIDAY
      val followTitle = if (isFridaySlot3) followUpTask.fridayTitle?.ifBlank { null } ?: followUpTask.title else followUpTask.title
      AutomationManager.setDndMode(
        context = context,
        enabled = true,
        taskId = followUpTask.id,
        taskTitle = followTitle,
        startTimeLabel = followUpTask.formattedStartTime,
        endTimeLabel = followUpTask.formattedEndTime
      )
    } else if (canReleaseByOwner) {
      if (activeDndTaskId != null || enableDnd || !hasExplicitEnableDnd) {
        AutomationManager.setDndMode(context, false, taskId)
      }
    }

    val endVoiceMsg = sourceIntent.getStringExtra(AutomationManager.EXTRA_END_VOICE_MESSAGE)
    val isVoiceEnabled = sourceIntent.getBooleanExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, true)
    var canSpeakEndVoice = isVoiceEnabled && !endVoiceMsg.isNullOrBlank()
    if (!taskId.isNullOrBlank()) {
      try {
        val repository = RoutineRepository(appContext)
        val matched = (repository.getAnchors() + repository.getDynamicTasks()).firstOrNull { it.id == taskId }
        if (matched != null && !matched.isDeleted && !matched.isCurrentlyPaused()) {
          val now = System.currentTimeMillis()
          val extraEndMillis = sourceIntent.getLongExtra(AutomationManager.EXTRA_TASK_END_MILLIS, -1L)
          val taskEndMillis = if (extraEndMillis > 0L) extraEndMillis else now
          val extraStartMillis = sourceIntent.getLongExtra(AutomationManager.EXTRA_TASK_START_MILLIS, -1L)
          val extraDuration = sourceIntent.getIntExtra(
            AutomationManager.EXTRA_DURATION_MINUTES,
            matched.durationMinutes
          ).coerceAtLeast(0)
          val taskStartMillis = if (extraStartMillis > 0L) {
            extraStartMillis
          } else {
            taskEndMillis - extraDuration * 60_000L
          }
          val extraTitle = sourceIntent.getStringExtra(AutomationManager.EXTRA_TASK_TITLE)
            ?.takeIf { it.isNotBlank() }
          repository.recordTaskOccurrenceCompleted(
            task = matched.copy(
              title = extraTitle ?: matched.title,
              durationMinutes = extraDuration
            ),
            taskStartMillis = taskStartMillis,
            taskEndMillis = taskEndMillis,
            nowMillis = now
          )
        }
        if (matched != null && (matched.isDeleted || matched.isCurrentlyPaused())) {
          canSpeakEndVoice = false
        }
      } catch (_: Exception) {}
    }

    if (canSpeakEndVoice) {
      val endServiceIntent = Intent(context, RoutineAutomationService::class.java).apply {
        action = AutomationManager.ACTION_END_TASK
        putExtras(sourceIntent)
      }
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          context.startForegroundService(endServiceIntent)
        } else {
          context.startService(endServiceIntent)
        }
      } catch (_: Exception) {
        try {
          context.startService(endServiceIntent)
        } catch (_: Exception) {}
      }
    } else {
      RoutineAutomationService.requestStop(context, taskId)
    }
  }

  private fun runAsyncWithWakeLock(
    pendingResult: PendingResult?,
    block: () -> Unit
  ) {
    if (pendingResult == null) return
    AutomationManager.receiverScope.launch {
      try {
        block()
      } finally {
        try {
          pendingResult.finish()
        } catch (_: Exception) {}
      }
    }
  }
}
