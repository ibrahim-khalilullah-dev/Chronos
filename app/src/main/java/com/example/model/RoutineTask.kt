package com.example.model

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LOCAL_DATE_ISO_FORMAT: ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US)
  }
}

fun localDateIsoFromMillis(millis: Long): String {
  val formatter = LOCAL_DATE_ISO_FORMAT.get() ?: SimpleDateFormat("yyyy-MM-dd", Locale.US)
  return formatter.format(Date(millis))
}

fun currentLocalDateIso(): String = localDateIsoFromMillis(System.currentTimeMillis())

enum class WorkloadTier {
  NO_WORK,
  LOW,
  MODERATE,
  HEAVY
}

enum class RoutineDay(val shortName: String, val fullName: String) {
  SATURDAY("Sat", "Saturday"),
  SUNDAY("Sun", "Sunday"),
  MONDAY("Mon", "Monday"),
  TUESDAY("Tue", "Tuesday"),
  WEDNESDAY("Wed", "Wednesday"),
  THURSDAY("Thu", "Thursday"),
  FRIDAY("Fri", "Friday");

  companion object {
    fun fromString(str: String): RoutineDay? {
      val trimmed = str.trim()
      return entries.firstOrNull {
        it.name.equals(trimmed, ignoreCase = true) ||
          it.shortName.equals(trimmed, ignoreCase = true) ||
          it.fullName.equals(trimmed, ignoreCase = true)
      }
    }

    fun allDays(): Set<RoutineDay> = entries.toSet()

    fun today(): RoutineDay {
      return when (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)) {
        java.util.Calendar.SATURDAY -> SATURDAY
        java.util.Calendar.SUNDAY -> SUNDAY
        java.util.Calendar.MONDAY -> MONDAY
        java.util.Calendar.TUESDAY -> TUESDAY
        java.util.Calendar.WEDNESDAY -> WEDNESDAY
        java.util.Calendar.THURSDAY -> THURSDAY
        java.util.Calendar.FRIDAY -> FRIDAY
        else -> SATURDAY
      }
    }
  }
}

enum class TaskType {
  ANCHOR_SLEEP,      // Slot 1: Reverse Sleep Tracker
  ANCHOR_STANDARD,   // Slots 2, 3, 4, 6, 7
  ANCHOR_ELASTIC,    // Slot 5: Rubber Buffer Slot
  DYNAMIC            // User-added flexible dynamic tasks
}

@Immutable
data class RoutineTask(
  val id: String,
  val title: String,
  val type: TaskType,
  val slotNumber: Int? = null, // 1 through 7 for anchors
  val startTimeMinute: Int,    // 0..1439 (minutes from 00:00)
  val durationMinutes: Int,
  val voiceMessage: String = "",
  val enableDnd: Boolean = false,
  val enableHaptic: Boolean = true,
  val allowSplitting: Boolean = false,
  val isHighPriority: Boolean = false,
  val customFlexibilityMinutes: Int = 0,
  val selectedDays: Set<RoutineDay> = RoutineDay.allDays(),
  val isSplitPart: Boolean = false,
  val splitPartLabel: String? = null, // e.g. "Part 1/2 (45m)"
  val parentTaskId: String? = null,
  val isOverflow: Boolean = false,
  val overflowReason: String? = null,
  val isDeleted: Boolean = false,
  val deletedTimestamp: Long? = null,
  val isVoiceEnabled: Boolean = true,
  val customNotificationTitle: String = "",
  val customNotificationBody: String = "",
  val isFluidTwin: Boolean = false,
  val fluidTwinId: String? = null,
  val fluidTwinPart: Int? = null,
  val fluidTotalPoolMinutes: Int? = null,
  val fluidSafetyFloorMinutes: Int = 0,
  val customRingtoneUri: String? = null,
  val customRingtoneTitle: String? = null,
  val isSoundAlertEnabled: Boolean = true,
  val toleranceMinutes: Int = 0, // Schedule Flexibility (0 to 15m, default 0)
  val interTaskBufferMinutes: Int = 0, // Inter-task Rest Buffer (0 to 30m, default 0)
  val category: String? = null,
  val fridayTitle: String? = null,
  val fridayStartTimeMinute: Int? = null,
  val fridayDurationMinutes: Int? = null,
  val fridayVoiceMessage: String? = null,
  val voiceVolume: Float = 1.0f,
  val isPausedIndefinitely: Boolean = false,
  val pausedUntilDateMillis: Long? = null,
  val isPausedTodayOnly: Boolean = false,
  val dndDelayMinutes: Int = 0, // Auto-engage DND delay in minutes (0 to 25m, default 0)
  val originalStartTimeMinute: Int? = null, // Birth start time in minutes (preserved across scheduling shifts)
  val manualPlacementOrder: Long = 0L, // Monotonic priority tie-breaker from manual drag-and-drop placement
  val originalDurationMinutes: Int? = null, // Birth duration in minutes (preserved across elastic auto-flexing)
  val endVoiceMessage: String = "",
  val fridayEndVoiceMessage: String? = null,
  val isAutoDeleteEnabled: Boolean = false,
  val autoDeleteDays: Int = 7,
  val autoDeleteExpiresAtMillis: Long? = null,
  val createdAtMillis: Long = 0L
) {
  fun isAutoDeleteExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (type != TaskType.DYNAMIC || durationMinutes > 0 || !isAutoDeleteEnabled) return false
    val expiresAt = autoDeleteExpiresAtMillis ?: return false
    return nowMillis >= expiresAt
  }

  fun isCurrentlyPaused(currentDateMillis: Long = System.currentTimeMillis()): Boolean {
    if (isPausedIndefinitely) return true
    if (pausedUntilDateMillis != null) {
      return currentDateMillis < pausedUntilDateMillis
    }
    if (isPausedTodayOnly) {
      return localDateIsoFromMillis(currentDateMillis) == currentLocalDateIso()
    }
    return false
  }
  val endTimeMinute: Int
    get() = (startTimeMinute + durationMinutes) % 1440

  val formattedStartTime: String
    get() = formatTime(startTimeMinute)

  val formattedEndTime: String
    get() = formatTime(startTimeMinute + durationMinutes)

  val formattedDuration: String
    get() {
      val h = durationMinutes / 60
      val m = durationMinutes % 60
      return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
      }
    }

  val notificationDisplayTitle: String
    get() = customNotificationTitle.ifBlank { title }

  val notificationDisplayBody: String
    get() = customNotificationBody.ifBlank {
      voiceMessage.ifBlank { "$title starting now." }
    }

  val daysRemainingInTrash: Int
    get() {
      val ts = deletedTimestamp ?: return 30
      val elapsedMillis = System.currentTimeMillis() - ts
      val elapsedDays = (elapsedMillis / (1000L * 60 * 60 * 24)).toInt()
      return (30 - elapsedDays).coerceAtLeast(0)
    }

  companion object {
    fun formatTime(totalMinutes: Int): String {
      val normalized = ((totalMinutes % 1440) + 1440) % 1440
      val hours = normalized / 60
      val mins = normalized % 60
      val amPm = if (hours < 12) "AM" else "PM"
      val displayHour = when (val h = hours % 12) {
        0 -> 12
        else -> h
      }
      return String.format("%02d:%02d %s", displayHour, mins, amPm)
    }

    fun formatTime24(totalMinutes: Int): String {
      val normalized = ((totalMinutes % 1440) + 1440) % 1440
      val hours = normalized / 60
      val mins = normalized % 60
      return String.format("%02d:%02d", hours, mins)
    }

    fun parseTime24(input: String): Int? {
      val trimmed = input.trim()
      val isPm = trimmed.endsWith("PM", ignoreCase = true)
      val isAm = trimmed.endsWith("AM", ignoreCase = true)
      val cleanTime = trimmed
        .replace("AM", "", ignoreCase = true)
        .replace("PM", "", ignoreCase = true)
        .trim()

      val parts = cleanTime.split(":")
      if (parts.size != 2) return null
      var hours = parts[0].toIntOrNull() ?: return null
      val mins = parts[1].toIntOrNull() ?: return null

      if (mins !in 0..59) return null

      if (isAm || isPm) {
        if (hours !in 1..12) return null
        if (isAm && hours == 12) hours = 0
        else if (isPm && hours < 12) hours += 12
      } else {
        if (hours !in 0..23) return null
      }

      return hours * 60 + mins
    }

    fun formatLiveProgressDuration(minutes: Int): String {
      val clamped = minutes.coerceAtLeast(0)
      return if (clamped >= 60) {
        "${clamped / 60}h ${clamped % 60}m"
      } else {
        "${clamped}m"
      }
    }

    fun computeAutoDeleteExpiryMillis(
      days: Int,
      fromMillis: Long = System.currentTimeMillis()
    ): Long {
      return fromMillis + days.coerceIn(1, 365) * 24L * 60L * 60L * 1000L
    }
  }
}

@Immutable
data class ScheduleGap(
  val startMinute: Int,
  val endMinute: Int,
  val durationMinutes: Int = endMinute - startMinute
)

const val RATING_EDIT_WINDOW_MILLIS = 24L * 60L * 60L * 1000L
const val RATING_CATCHUP_WINDOW_MILLIS = 7L * 24L * 60L * 60L * 1000L

@Immutable
data class TaskRatingRecord(
  val taskId: String,
  val taskTitle: String,
  val category: String,
  val durationMinutes: Int,
  val ratingPct: Int,
  val timestamp: Long = System.currentTimeMillis(),
  val dateKey: String = currentLocalDateIso(),
  val taskEndMillis: Long = timestamp,
  val ratedAtMillis: Long = System.currentTimeMillis(),
  val isLocked: Boolean = false
)

@Immutable
data class CompletedTaskOccurrence(
  val taskId: String,
  val taskTitle: String,
  val category: String,
  val durationMinutes: Int,
  val dateKey: String,
  val taskStartMillis: Long,
  val taskEndMillis: Long,
  val slotNumber: Int? = null,
  val isFluidTwin: Boolean = false
) {
  val occurrenceKey: String
    get() = "${taskId}_${dateKey}"
}

enum class RatingWindowState {
  EDITABLE_24H,
  SINGLE_RATE_FINAL_7D,
  LOCKED,
  EXPIRED
}

fun resolveRatingWindowState(
  taskEndMillis: Long,
  existingRecord: TaskRatingRecord?,
  nowMillis: Long = System.currentTimeMillis()
): RatingWindowState {
  val elapsed = nowMillis - taskEndMillis
  if (elapsed < 0L || elapsed >= RATING_CATCHUP_WINDOW_MILLIS) {
    return RatingWindowState.EXPIRED
  }
  if (existingRecord?.isLocked == true) {
    return RatingWindowState.LOCKED
  }
  return if (elapsed < RATING_EDIT_WINDOW_MILLIS) {
    RatingWindowState.EDITABLE_24H
  } else {
    if (existingRecord != null) {
      RatingWindowState.LOCKED
    } else {
      RatingWindowState.SINGLE_RATE_FINAL_7D
    }
  }
}

fun computeCompletedTaskEndMillis(
  task: RoutineTask,
  nowMillis: Long = System.currentTimeMillis()
): Long {
  val cal = java.util.Calendar.getInstance().apply {
    timeInMillis = nowMillis
    set(java.util.Calendar.HOUR_OF_DAY, 0)
    set(java.util.Calendar.MINUTE, 0)
    set(java.util.Calendar.SECOND, 0)
    set(java.util.Calendar.MILLISECOND, 0)
  }
  val todayMidnightMillis = cal.timeInMillis
  val dur = task.durationMinutes.coerceAtLeast(0)
  val rawEndMin = task.startTimeMinute + dur
  val endMinToday = rawEndMin % 1440
  var candidateEndMillis = todayMidnightMillis + endMinToday * 60_000L
  if (rawEndMin >= 1440 && candidateEndMillis > nowMillis) {
    candidateEndMillis -= 24L * 60L * 60L * 1000L
  }
  return candidateEndMillis
}

fun formatAnalyticsDuration(minutes: Int): String {
  val safe = minutes.coerceAtLeast(0)
  if (safe < 60) return "${safe}m"
  val h = safe / 60
  val rem = safe % 60
  return if (rem == 0) "${h}h" else "${h}h ${rem}m"
}

