package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.RatingWindowState
import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.ScheduleGap
import com.example.model.TaskRatingRecord
import com.example.model.currentLocalDateIso
import com.example.ui.theme.AnchorBrush
import com.example.ui.theme.AnchorGradientEnd
import com.example.ui.theme.AnchorGradientStart
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DynamicBrush
import com.example.ui.theme.DynamicGradientEnd
import com.example.ui.theme.DynamicGradientStart
import com.example.ui.theme.DynamicSubtleBrush
import com.example.ui.theme.ElasticBrush
import com.example.ui.theme.ElasticGradientEnd
import com.example.ui.theme.ElasticGradientStart
import com.example.ui.theme.FluidTwinBorderColor
import com.example.ui.theme.FluidTwinSubtleBrush
import com.example.ui.theme.HighPriorityBorderBrush
import com.example.ui.theme.HighPriorityBorderColor
import com.example.ui.theme.HighPrioritySubtleBrush
import com.example.ui.theme.OneUiBorder
import com.example.ui.theme.OneUiSurfaceElevated
import com.example.ui.theme.OneUiSurfaceHigh
import com.example.ui.theme.OverflowBrush
import com.example.ui.theme.OverflowSubtleBrush
import com.example.ui.theme.RoutineDomainPalette
import com.example.ui.theme.SleepBrush
import com.example.ui.theme.SleepGradientEnd
import com.example.ui.theme.SleepGradientStart
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.ZeroReminderBorderColor
import com.example.ui.theme.ZeroReminderSubtleBrush
import com.example.ui.theme.gradientBrushWithAlpha
import com.example.ui.theme.ratingPillBorderColor
import com.example.ui.theme.ratingPillBrush
import com.example.ui.theme.ratingPillTextColor

fun isTaskActiveAt(task: RoutineTask, currentMinute: Int, isToday: Boolean = true): Boolean {
  if (!isToday || currentMinute < 0) return false
  if (task.durationMinutes <= 0) return false
  val start = task.startTimeMinute
  val end = task.startTimeMinute + task.durationMinutes
  return if (end <= 1440) {
    currentMinute in start until end
  } else {
    currentMinute >= start || currentMinute < (end % 1440)
  }
}

fun isTaskCompletedAt(task: RoutineTask, currentMinute: Int, isToday: Boolean = true): Boolean {
  if (!isToday || currentMinute < 0) return false
  val start = task.startTimeMinute
  if (task.durationMinutes <= 0) {
    return currentMinute > start
  }
  val end = task.startTimeMinute + task.durationMinutes
  return if (end < 1440) {
    currentMinute >= end && currentMinute >= start
  } else {
    currentMinute >= (end % 1440) && currentMinute < start
  }
}

val taskRatingCache = mutableStateMapOf<String, Int>()

fun taskRatingCacheKey(taskId: String, dateKey: String): String = "${taskId}_${dateKey}"

@Composable
fun TaskCompletionRatingBar(
  task: RoutineTask,
  onRate: (Int) -> Unit,
  modifier: Modifier = Modifier,
  dateKey: String = currentLocalDateIso(),
  windowState: RatingWindowState = RatingWindowState.EDITABLE_24H,
  existingRecord: TaskRatingRecord? = null
) {
  val haptic = LocalHapticFeedback.current
  val cacheKey = taskRatingCacheKey(task.id, dateKey)
  val cachedRating = taskRatingCache[cacheKey]
  val activeRating = existingRecord?.ratingPct ?: cachedRating
  var isEditingRating by remember(task.id, dateKey) { mutableStateOf(false) }
  var pendingPct by remember(task.id, dateKey) { mutableStateOf<Int?>(null) }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .border(BorderStroke(1.dp, OneUiBorder), RoundedCornerShape(14.dp)),
    color = Color.Black.copy(alpha = 0.26f),
    shape = RoundedCornerShape(14.dp)
  ) {
    Column(
      modifier = Modifier
        .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
      if (windowState == RatingWindowState.EXPIRED && activeRating == null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Rating window expired (7d limit)",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = TextTertiary
          )
          Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Expired",
            tint = TextTertiary,
            modifier = Modifier.size(13.dp)
          )
        }
      } else if (activeRating != null && (!isEditingRating || windowState != RatingWindowState.EDITABLE_24H)) {
        // 5-Star Display State
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "Focus Rating:",
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              color = Color(0xFF94A3B8)
            )
            Spacer(modifier = Modifier.width(8.dp))
            val starCount = when {
              activeRating >= 100 -> 5
              activeRating >= 75 -> 4
              activeRating >= 50 -> 3
              activeRating >= 25 -> 1
              else -> 0
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
              for (i in 1..5) {
                Icon(
                  imageVector = if (i <= starCount) Icons.Default.Star else Icons.Default.StarBorder,
                  contentDescription = null,
                  tint = if (i <= starCount) Color(0xFFFBBF24) else Color(0xFF475569),
                  modifier = Modifier.size(16.dp)
                )
              }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "$activeRating%",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF10B981)
            )
          }

          if (windowState == RatingWindowState.EDITABLE_24H) {
            IconButton(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                pendingPct = null
                isEditingRating = true
              },
              modifier = Modifier.size(28.dp).testTag("re_rate_task_${task.id}")
            ) {
              Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Change Rating",
                tint = TextTertiary,
                modifier = Modifier.size(14.dp)
              )
            }
          } else {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = lerp(Color(0xFF0B0E14), Color(0xFF64748B), 0.30f),
              border = BorderStroke(1.dp, Color(0xFF94A3B8).copy(alpha = 0.55f)),
              modifier = Modifier.testTag("rating_locked_badge_${task.id}")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = "Locked Rating",
                  tint = Color(0xFFCBD5E1),
                  modifier = Modifier.size(11.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Locked",
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color(0xFFCBD5E1)
                )
              }
            }
          }
        }
      } else if (isEditingRating && windowState == RatingWindowState.EDITABLE_24H) {
        // 1-Tap Re-Rate Inside 24h Window (Cancel preserves existing rating)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Update Focus Rating (1-tap):",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF94A3B8)
          )
          IconButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              isEditingRating = false
            },
            modifier = Modifier.size(26.dp).testTag("cancel_re_rate_${task.id}")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Cancel Edit",
              tint = TextTertiary,
              modifier = Modifier.size(14.dp)
            )
          }
        }
        Spacer(modifier = Modifier.height(8.dp))

        val percentages = listOf(0, 25, 50, 75, 100)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          percentages.forEach { pct ->
            val isCurrent = activeRating == pct
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                taskRatingCache[cacheKey] = pct
                onRate(pct)
                isEditingRating = false
                pendingPct = null
              },
              shape = CircleShape,
              color = Color.Transparent,
              border = BorderStroke(
                width = if (isCurrent) 1.5.dp else 1.dp,
                color = ratingPillBorderColor(pct, isCurrent)
              ),
              modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .testTag("rate_pill_${task.id}_$pct")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .fillMaxSize()
                  .background(ratingPillBrush(pct, isCurrent))
              ) {
                Text(
                  text = "$pct%",
                  fontSize = 11.sp,
                  fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                  color = ratingPillTextColor(pct, isCurrent),
                  maxLines = 1,
                  softWrap = false
                )
              }
            }
          }
        }
      } else {
        // Initial Selection State (2-tap confirmation)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Rate Performance & Focus Level:",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF94A3B8)
          )
          if (windowState == RatingWindowState.SINGLE_RATE_FINAL_7D) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = lerp(Color(0xFF0B0E14), WarningAmber, 0.26f),
              border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.65f)),
              modifier = Modifier.testTag("single_rate_hint_${task.id}")
            ) {
              Text(
                text = "1x Final • Locks",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = lerp(WarningAmber, Color.White, 0.40f),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(8.dp))

        val percentages = listOf(0, 25, 50, 75, 100)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          percentages.forEach { pct ->
            val isPending = pendingPct == pct
            Surface(
              onClick = {
                if (isPending) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  taskRatingCache[cacheKey] = pct
                  onRate(pct)
                  pendingPct = null
                  isEditingRating = false
                } else {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  pendingPct = pct
                }
              },
              shape = CircleShape,
              color = Color.Transparent,
              border = BorderStroke(
                width = if (isPending) 1.5.dp else 1.dp,
                color = ratingPillBorderColor(pct, isPending)
              ),
              modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .testTag("rate_pill_${task.id}_$pct")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .fillMaxSize()
                  .background(ratingPillBrush(pct, isPending))
              ) {
                Text(
                  text = if (isPending) "Save ✓" else "$pct%",
                  fontSize = 11.sp,
                  fontWeight = if (isPending) FontWeight.ExtraBold else FontWeight.SemiBold,
                  color = ratingPillTextColor(pct, isPending),
                  maxLines = 1,
                  softWrap = false
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun AnchorSlotCard(
  task: RoutineTask,
  sleepDurationMinutes: Int = 420,
  currentMinute: Int = -1,
  isToday: Boolean = true,
  isCompleted: Boolean = isTaskCompletedAt(task, currentMinute, isToday),
  onQuickAdjust: (deltaMinutes: Int) -> Unit,
  onEditClick: () -> Unit,
  onRateTask: ((taskId: String, ratingPct: Int) -> Unit)? = null,
  modifier: Modifier = Modifier,
  todayDateKey: String = currentLocalDateIso(),
  taskRatingHistory: List<TaskRatingRecord> = emptyList()
) {
  val slotNum = task.slotNumber ?: 0
  val isSleepSlot = slotNum == 1
  val isElasticSlot = slotNum == 5
  val isStandardAnchor = !isSleepSlot && !isElasticSlot
  val isActive = isTaskActiveAt(task, currentMinute, isToday)

  val gradientBrush: Brush = when {
    isSleepSlot -> SleepBrush
    isElasticSlot -> ElasticBrush
    else -> AnchorBrush
  }

  val subtleGradientBrush: Brush = when {
    isSleepSlot -> gradientBrushWithAlpha(SleepGradientStart, SleepGradientEnd, 0.18f)
    isElasticSlot -> gradientBrushWithAlpha(ElasticGradientStart, ElasticGradientEnd, 0.18f)
    else -> gradientBrushWithAlpha(AnchorGradientStart, AnchorGradientEnd, 0.18f)
  }

  val haptic = LocalHapticFeedback.current
  var pendingDeltaMinutes by remember(task.startTimeMinute) { mutableIntStateOf(0) }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(26.dp))
      .border(
        BorderStroke(
          width = if (isActive) 2.dp else 1.dp,
          color = if (isActive) Color(0xFF10B981) else OneUiBorder
        ),
        RoundedCornerShape(26.dp)
      )
      .testTag("anchor_card_slot_$slotNum"),
    color = OneUiSurfaceElevated,
    shape = RoundedCornerShape(26.dp),
    tonalElevation = if (isActive) 8.dp else 4.dp
  ) {
    Column(
      modifier = Modifier
        .background(subtleGradientBrush)
        .padding(18.dp)
    ) {
      // Header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(gradientBrush),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (isSleepSlot) "🌙" else if (isElasticSlot) "🛡️" else "$slotNum",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = task.title,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              if (isSleepSlot || isElasticSlot) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = "Calculated Slot",
                  tint = WarningAmber,
                  modifier = Modifier.size(15.dp)
                )
              }
            }
            Text(
              text = when {
                isSleepSlot -> "Reverse Sleep Tracker • Linked to Slot 2"
                isElasticSlot -> "100% Protected Elastic Buffer"
                else -> "Immutable Anchor Slot $slotNum"
              },
              color = TextSecondary,
              fontSize = 12.sp
            )
          }
        }

        // Live badge or edit button
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (isActive) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF10B981).copy(alpha = 0.2f))
                .border(BorderStroke(1.dp, Color(0xFF10B981)), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Text(
                text = "LIVE NOW 🟢",
                color = Color(0xFF10B981),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
          }

          // In pending adjustment state: Replace edit pencil with [ ✓ ] and [ ✕ ]
          if (pendingDeltaMinutes != 0) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              // Clean Checkmark [ ✓ ]
              Surface(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onQuickAdjust(pendingDeltaMinutes)
                  pendingDeltaMinutes = 0
                },
                shape = CircleShape,
                color = Color(0xFF10B981).copy(alpha = 0.2f),
                border = BorderStroke(1.dp, Color(0xFF10B981)),
                modifier = Modifier.size(32.dp).testTag("save_quick_adjust_slot_$slotNum")
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  Icon(Icons.Default.Check, contentDescription = "Confirm", tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                }
              }

              // Clean Cross [ ✕ ]
              Surface(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  pendingDeltaMinutes = 0
                },
                shape = CircleShape,
                color = Color(0xFFEF4444).copy(alpha = 0.2f),
                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                modifier = Modifier.size(32.dp).testTag("cancel_quick_adjust_slot_$slotNum")
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                }
              }
            }
          } else {
            IconButton(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onEditClick()
              },
              modifier = Modifier.size(36.dp).testTag("edit_slot_$slotNum")
            ) {
              Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Edit Anchor",
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }
      }

      // Live progress timer if currently active, or task completion rating if completed on today
      val existingRatingRecord = remember(taskRatingHistory, task.id, todayDateKey) {
        taskRatingHistory.firstOrNull { it.taskId == task.id && it.dateKey == todayDateKey }
      }
      if (isActive && currentMinute >= 0) {
        Spacer(modifier = Modifier.height(10.dp))
        ActiveTaskLiveProgressBar(task = task, currentMinute = currentMinute, accentColor = Color(0xFF10B981))
      } else if (isToday && (isCompleted || existingRatingRecord != null || taskRatingCache.containsKey(taskRatingCacheKey(task.id, todayDateKey)))) {
        val windowState = if (existingRatingRecord?.isLocked == true) {
          RatingWindowState.LOCKED
        } else {
          RatingWindowState.EDITABLE_24H
        }
        Spacer(modifier = Modifier.height(10.dp))
        TaskCompletionRatingBar(
          task = task,
          onRate = { r -> onRateTask?.invoke(task.id, r) },
          dateKey = todayDateKey,
          windowState = windowState,
          existingRecord = existingRatingRecord
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Time Schedule Details
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = if (isSleepSlot) Icons.Default.Bedtime else Icons.Default.Schedule,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.8f),
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            val effectiveStart = (task.startTimeMinute + pendingDeltaMinutes + 1440) % 1440
            val effectiveEnd = (effectiveStart + task.durationMinutes) % 1440
            val isZeroAnchor = task.durationMinutes <= 0
            Text(
              text = when {
                isZeroAnchor && pendingDeltaMinutes != 0 -> RoutineTask.formatTime(effectiveStart)
                isZeroAnchor -> task.formattedStartTime
                pendingDeltaMinutes != 0 ->
                  "${RoutineTask.formatTime(effectiveStart)} → ${RoutineTask.formatTime(effectiveEnd)}"
                else -> "${task.formattedStartTime} → ${task.formattedEndTime}"
              },
              color = if (pendingDeltaMinutes != 0) WarningAmber else TextPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 19.sp,
              fontFamily = FontFamily.SansSerif
            )
          }

          Spacer(modifier = Modifier.height(4.dp))

          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                  if (task.durationMinutes <= 0) Color(0xFF06B6D4).copy(alpha = 0.16f)
                  else Color.White.copy(alpha = 0.12f)
                )
                .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
              Text(
                text = if (task.durationMinutes <= 0) "🔔 Alert Only" else task.formattedDuration,
                color = if (task.durationMinutes <= 0) Color(0xFF67E8F9) else TextPrimary,
                fontSize = 12.sp,
                fontWeight = if (task.durationMinutes <= 0) FontWeight.SemiBold else FontWeight.Medium
              )
            }

            if (pendingDeltaMinutes != 0) {
              Spacer(modifier = Modifier.width(6.dp))
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (pendingDeltaMinutes > 0) Color(0xFF10B981).copy(alpha = 0.25f) else WarningAmber.copy(alpha = 0.25f))
                  .border(1.dp, if (pendingDeltaMinutes > 0) Color(0xFF10B981) else WarningAmber, RoundedCornerShape(8.dp))
                  .padding(horizontal = 8.dp, vertical = 3.dp)
              ) {
                Text(
                  text = "${if (pendingDeltaMinutes > 0) "+$pendingDeltaMinutes" else "$pendingDeltaMinutes"} min",
                  color = if (pendingDeltaMinutes > 0) Color(0xFF10B981) else WarningAmber,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold
                )
              }
            }

            if (task.enableDnd) {
              Spacer(modifier = Modifier.width(6.dp))
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(Color(0xFF6366F1).copy(alpha = 0.25f))
                  .padding(horizontal = 6.dp, vertical = 3.dp)
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Default.DoNotDisturbOn,
                    contentDescription = "DND Active",
                    tint = Color(0xFFA5B4FC),
                    modifier = Modifier.size(12.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(text = "DND", color = Color(0xFFA5B4FC), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
            }

            if (task.enableHaptic) {
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.Default.Vibration,
                contentDescription = "Haptic Vibration",
                tint = TextTertiary,
                modifier = Modifier.size(14.dp)
              )
            }

            // Voice status icon
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = if (task.isVoiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.VolumeOff,
              contentDescription = if (task.isVoiceEnabled) "Voice On" else "Voice Muted",
              tint = if (task.isVoiceEnabled) Color(0xFF67E8F9) else TextTertiary,
              modifier = Modifier.size(14.dp)
            )
          }
        }

        // Quick Adjust +/- 5 min buttons for Standard Anchors with Accumulative Batch Save Protection
        if (isStandardAnchor) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // Minus 5m Button (accumulative: allows consecutive taps)
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                pendingDeltaMinutes -= 5
              },
              shape = RoundedCornerShape(12.dp),
              color = Color.White.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
              modifier = Modifier
                .height(34.dp)
                .testTag("quick_minus_slot_$slotNum")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp)
              ) {
                Icon(imageVector = Icons.Default.Remove, contentDescription = "Minus 5 min", tint = TextPrimary, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text(text = "5m", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
              }
            }

            // Plus 5m Button (accumulative: allows consecutive taps)
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                pendingDeltaMinutes += 5
              },
              shape = RoundedCornerShape(12.dp),
              color = Color.White.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
              modifier = Modifier
                .height(34.dp)
                .testTag("quick_plus_slot_$slotNum")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp)
              ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Plus 5 min", tint = TextPrimary, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text(text = "5m", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
              }
            }
          }
        } else if (isSleepSlot) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(Color.White.copy(alpha = 0.08f))
              .padding(horizontal = 10.dp, vertical = 6.dp)
          ) {
            Text(
              text = "Auto-Synced to Slot 2",
              color = Color(0xFFA5B4FC),
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        } else if (isElasticSlot) {
          val isPointAlert = task.durationMinutes <= 0 || task.originalDurationMinutes == 0
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(
                if (isPointAlert) Color(0xFF06B6D4).copy(alpha = 0.16f)
                else Color.White.copy(alpha = 0.08f)
              )
              .padding(horizontal = 10.dp, vertical = 6.dp)
          ) {
            Text(
              text = if (isPointAlert) "0m Point Alert" else "Auto-Spanned (Slot 4→6)",
              color = if (isPointAlert) Color(0xFF67E8F9) else WarningAmber,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }

      // Voice Reminder quote
      if (task.voiceMessage.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.2f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.VolumeUp,
              contentDescription = null,
              tint = TextTertiary,
              modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "“${task.voiceMessage}”",
              color = TextSecondary,
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  }
}

@Composable
fun DynamicTaskCard(
  task: RoutineTask,
  currentMinute: Int = -1,
  isToday: Boolean = true,
  isCompleted: Boolean = isTaskCompletedAt(task, currentMinute, isToday),
  isDragging: Boolean = false,
  isDragSourceGhost: Boolean = false,
  onEditClick: () -> Unit,
  onDeleteClick: ((RoutineTask) -> Unit)? = null,
  onRateTask: ((taskId: String, ratingPct: Int) -> Unit)? = null,
  modifier: Modifier = Modifier,
  todayDateKey: String = currentLocalDateIso(),
  taskRatingHistory: List<TaskRatingRecord> = emptyList()
) {
  val haptic = LocalHapticFeedback.current
  val isActive = isTaskActiveAt(task, currentMinute, isToday)
  val isZeroReminder = task.durationMinutes <= 0 && !task.isFluidTwin

  // Precedence: 0m Fixed Reminder > Fluid Twin > High Priority > Normal Dynamic
  val cardSubtleBrush = when {
    isZeroReminder -> ZeroReminderSubtleBrush
    task.isFluidTwin -> FluidTwinSubtleBrush
    task.isHighPriority -> HighPrioritySubtleBrush
    else -> DynamicSubtleBrush
  }
  val typeBorderColor = when {
    isZeroReminder -> ZeroReminderBorderColor
    task.isFluidTwin -> FluidTwinBorderColor
    task.isHighPriority -> HighPriorityBorderColor
    else -> OneUiBorder
  }

  val cardBorderBrush: Brush = when {
    isDragging -> SolidColor(CyanAccent)
    isActive -> SolidColor(DynamicGradientEnd)
    !isZeroReminder && !task.isFluidTwin && task.isHighPriority -> HighPriorityBorderBrush
    else -> SolidColor(typeBorderColor)
  }

  Box(modifier = modifier.fillMaxWidth()) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .graphicsLayer {
          alpha = if (isDragSourceGhost) 0.28f else 1f
        }
        .clip(RoundedCornerShape(24.dp))
        .then(
          if (isDragSourceGhost) {
            Modifier
          } else {
            Modifier.border(
              BorderStroke(
                width = if (isDragging || isActive) 2.dp else 1.dp,
                brush = cardBorderBrush
              ),
              RoundedCornerShape(24.dp)
            )
          }
        )
        .testTag("dynamic_task_card_${task.id}"),
      color = OneUiSurfaceElevated,
      shape = RoundedCornerShape(24.dp),
      tonalElevation = if (isDragging || isActive) 8.dp else 3.dp
    ) {
      Column(
        modifier = Modifier
          .background(cardSubtleBrush)
          .padding(16.dp)
      ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = task.title,
              color = TextPrimary,
              fontWeight = FontWeight.SemiBold,
              fontSize = 16.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false)
            )

            if (task.isHighPriority) {
              Spacer(modifier = Modifier.width(6.dp))
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color(0xFFEF4444).copy(alpha = 0.22f))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "Priority",
                  color = Color(0xFFFCA5A5),
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }

            if (task.isFluidTwin) {
              Spacer(modifier = Modifier.width(6.dp))
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color(0xFF8B5CF6).copy(alpha = 0.25f))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "Twin P${task.fluidTwinPart ?: 1}",
                  color = Color(0xFFC4B5FD),
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            } else if (task.isSplitPart) {
              Spacer(modifier = Modifier.width(6.dp))
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color(0xFF06B6D4).copy(alpha = 0.25f))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Default.CallSplit,
                    contentDescription = "Split Part",
                    tint = Color(0xFF67E8F9),
                    modifier = Modifier.size(11.dp)
                  )
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = task.splitPartLabel ?: "Split",
                    color = Color(0xFF67E8F9),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(4.dp))
          val domainStyle = remember(task.category, task.type, task.slotNumber) {
            RoutineDomainPalette.forTask(task)
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(domainStyle.containerColor(false))
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("dynamic_task_category_badge_${task.id}")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  imageVector = domainStyle.vectorIcon,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(11.dp)
                )
                Text(
                  text = domainStyle.title,
                  color = Color.White,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1
                )
              }
            }
            Text(
              text = when {
                task.isFluidTwin -> "Fluid Twin • ${task.fluidTotalPoolMinutes ?: task.durationMinutes}m Pool"
                task.durationMinutes <= 0 -> "Fixed Reminder (0m)"
                else -> "Dynamic Session"
              },
              color = if (task.durationMinutes <= 0) Color(0xFF67E8F9) else TextSecondary,
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          if (isActive) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(DynamicGradientEnd.copy(alpha = 0.2f))
                .border(BorderStroke(1.dp, DynamicGradientEnd), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Text(
                text = "LIVE NOW 🟢",
                color = DynamicGradientEnd,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
          }

          // Dedicated Edit Pencil Button (Requirement 4)
          IconButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onEditClick()
            },
            modifier = Modifier.size(36.dp).testTag("edit_task_${task.id}")
          ) {
            Icon(
              imageVector = Icons.Default.Edit,
              contentDescription = "Edit Task",
              tint = TextSecondary,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      // Live progress timer if currently active, or task completion rating if completed on today
      val existingRatingRecord = remember(taskRatingHistory, task.id, todayDateKey) {
        taskRatingHistory.firstOrNull { it.taskId == task.id && it.dateKey == todayDateKey }
      }
      if (isActive && currentMinute >= 0) {
        Spacer(modifier = Modifier.height(10.dp))
        ActiveTaskLiveProgressBar(task = task, currentMinute = currentMinute, accentColor = DynamicGradientEnd)
      } else if (isToday && (isCompleted || existingRatingRecord != null || taskRatingCache.containsKey(taskRatingCacheKey(task.id, todayDateKey)))) {
        val windowState = if (existingRatingRecord?.isLocked == true) {
          RatingWindowState.LOCKED
        } else {
          RatingWindowState.EDITABLE_24H
        }
        Spacer(modifier = Modifier.height(10.dp))
        TaskCompletionRatingBar(
          task = task,
          onRate = { r -> onRateTask?.invoke(task.id, r) },
          dateKey = todayDateKey,
          windowState = windowState,
          existingRecord = existingRatingRecord
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.Schedule,
            contentDescription = null,
            tint = TextPrimary.copy(alpha = 0.8f),
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (task.durationMinutes <= 0) {
              task.formattedStartTime
            } else {
              "${task.formattedStartTime} → ${task.formattedEndTime}"
            },
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            fontFamily = FontFamily.SansSerif
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(if (task.durationMinutes <= 0) Color(0xFF06B6D4).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.1f))
              .padding(horizontal = 8.dp, vertical = 2.dp)
          ) {
            Text(
              text = if (task.durationMinutes <= 0) "🔔 Alert Only" else task.formattedDuration,
              color = if (task.durationMinutes <= 0) Color(0xFF67E8F9) else TextPrimary,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold
            )
          }

          if (task.interTaskBufferMinutes > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF10B981).copy(alpha = 0.2f))
                .border(BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = "+${task.interTaskBufferMinutes}m rest",
                color = Color(0xFF6EE7B7),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }

          if (task.enableDnd) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Default.DoNotDisturbOn,
              contentDescription = "DND",
              tint = Color(0xFFA5B4FC),
              modifier = Modifier.size(14.dp)
            )
          }

          // Voice on/off indicator
          Spacer(modifier = Modifier.width(6.dp))
          Icon(
            imageVector = if (task.isVoiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.VolumeOff,
            contentDescription = if (task.isVoiceEnabled) "Voice Enabled" else "Voice Muted",
            tint = if (task.isVoiceEnabled) Color(0xFF67E8F9) else TextTertiary,
            modifier = Modifier.size(14.dp)
          )
        }
      }

      val birthDur = task.originalDurationMinutes ?: task.durationMinutes
      val isDurationFlexed = birthDur > task.durationMinutes && task.durationMinutes > 0
      val birthStart = task.originalStartTimeMinute ?: task.startTimeMinute
      val isRelocated = task.originalStartTimeMinute != null && birthStart != task.startTimeMinute
      val showAutoDeleteBadge = task.durationMinutes <= 0 && task.isAutoDeleteEnabled

      if (isDurationFlexed || isRelocated || showAutoDeleteBadge) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (isDurationFlexed) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF59E0B).copy(alpha = 0.16f))
                .border(BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)), RoundedCornerShape(8.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp)
                .testTag("flexed_duration_badge_${task.id}")
            ) {
              Text(
                text = "⚡ ${birthDur}m→${task.durationMinutes}m",
                color = Color(0xFFFCD34D),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
          if (isRelocated) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF38BDF8).copy(alpha = 0.14f))
                .border(BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)), RoundedCornerShape(8.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp)
                .testTag("relocated_task_badge_${task.id}")
            ) {
              Text(
                text = "↪ ${RoutineTask.formatTime(birthStart)}",
                color = Color(0xFF7DD3FC),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
          if (showAutoDeleteBadge) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF59E0B).copy(alpha = 0.16f))
                .border(BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)), RoundedCornerShape(8.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp)
                .testTag("auto_delete_badge_${task.id}")
            ) {
              Text(
                text = "⏳ Auto-Del ${task.autoDeleteDays}d",
                color = Color(0xFFFCD34D),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }

      // Custom notification / voice pill preview
      if (task.customNotificationTitle.isNotBlank() || task.voiceMessage.isNotBlank() || task.customRingtoneTitle != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.NotificationsActive,
              contentDescription = null,
              tint = Color(0xFF67E8F9),
              modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = task.notificationDisplayBody,
              color = TextSecondary.copy(alpha = 0.85f),
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          if (task.customRingtoneTitle != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "🔔 ${task.customRingtoneTitle}",
              color = Color(0xFFA5B4FC),
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }
    }
    }

    if (isDragSourceGhost) {
      Spacer(
        modifier = Modifier
          .matchParentSize()
          .drawWithCache {
            val radius = 24.dp.toPx()
            val stroke = Stroke(
              width = 1.5.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
            )
            onDrawBehind {
              drawRoundRect(
                color = CyanAccent.copy(alpha = 0.45f),
                cornerRadius = CornerRadius(radius, radius),
                style = stroke
              )
            }
          }
      )
    }
  }
}

@Composable
fun ActiveTaskLiveProgressBar(
  task: RoutineTask,
  currentMinute: Int,
  accentColor: Color
) {
  val start = task.startTimeMinute
  val duration = task.durationMinutes
  val elapsed = if (currentMinute >= start) {
    currentMinute - start
  } else {
    (1440 - start) + currentMinute
  }.coerceIn(0, duration)
  val remaining = (duration - elapsed).coerceAtLeast(0)
  val progress = if (duration > 0) (elapsed.toFloat() / duration).coerceIn(0f, 1f) else 0f
  val pct = (progress * 100).toInt()

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(Color.Black.copy(alpha = 0.35f))
      .padding(10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Elapsed: ${RoutineTask.formatLiveProgressDuration(elapsed)}",
        color = TextSecondary,
        fontSize = 11.sp
      )
      Text(
        text = "Remaining: ${RoutineTask.formatLiveProgressDuration(remaining)} ($pct%)",
        color = Color(0xFFF8FAFC),
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Progress bar track
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(6.dp)
        .clip(RoundedCornerShape(3.dp))
        .background(Color.White.copy(alpha = 0.12f))
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(fraction = progress.coerceIn(0.02f, 1f))
          .height(6.dp)
          .clip(RoundedCornerShape(3.dp))
          .background(
            Brush.horizontalGradient(
              listOf(accentColor.copy(alpha = 0.7f), accentColor)
            )
          )
      )
    }
  }
}

@Composable
fun OverflowTaskCard(
  task: RoutineTask,
  onEditClick: () -> Unit,
  onDeleteClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .border(BorderStroke(1.dp, DangerRed.copy(alpha = 0.35f)), RoundedCornerShape(22.dp))
      .clickable {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onEditClick()
      }
      .testTag("overflow_task_${task.id}"),
    color = OneUiSurfaceElevated,
    shape = RoundedCornerShape(22.dp),
    tonalElevation = 2.dp
  ) {
    Column(
      modifier = Modifier
        .background(OverflowSubtleBrush)
        .padding(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "Pending Overflow",
            tint = WarningAmber,
            modifier = Modifier.size(20.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = task.title,
              color = TextPrimary,
              fontWeight = FontWeight.SemiBold,
              fontSize = 15.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "Duration: ${task.formattedDuration} • Pref: ${task.formattedStartTime}",
              color = TextSecondary,
              fontSize = 11.sp
            )
          }
        }

        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onEditClick()
          },
          modifier = Modifier.size(32.dp).testTag("edit_overflow_${task.id}")
        ) {
          Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = "Edit Overflow Task",
            tint = TextSecondary,
            modifier = Modifier.size(16.dp)
          )
        }
      }

      if (task.overflowReason != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = task.overflowReason,
          color = DangerRed.copy(alpha = 0.9f),
          fontSize = 11.sp,
          lineHeight = 14.sp
        )
      }
    }
  }
}
