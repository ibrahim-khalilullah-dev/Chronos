package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CompletedTaskOccurrence
import com.example.model.RatingWindowState
import com.example.model.RoutineTask
import com.example.model.TaskRatingRecord
import com.example.model.TaskType
import com.example.model.localDateIsoFromMillis
import com.example.model.resolveRatingWindowState
import com.example.ui.theme.OneUiBorder
import com.example.ui.theme.OneUiSurfaceElevated
import com.example.ui.theme.RoutineDomainPalette
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun formatCatchUpTime(millis: Long): String {
  return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))
}

private fun formatCatchUpDateHeader(dateKey: String, nowMillis: Long): String {
  val todayKey = localDateIsoFromMillis(nowMillis)
  val yesterdayKey = localDateIsoFromMillis(nowMillis - 24L * 60L * 60L * 1000L)
  return when (dateKey) {
    todayKey -> "Today • $dateKey"
    yesterdayKey -> "Yesterday • $dateKey"
    else -> {
      val formatted = try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = parser.parse(dateKey)
        if (date != null) SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(date) else null
      } catch (_: Exception) {
        null
      }
      if (formatted != null) "$formatted • $dateKey" else dateKey
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RatingCatchUpBottomSheet(
  occurrences: List<CompletedTaskOccurrence>,
  taskRatingHistory: List<TaskRatingRecord>,
  onRateOccurrence: (CompletedTaskOccurrence, Int) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  nowMillis: Long = System.currentTimeMillis()
) {
  val haptic = LocalHapticFeedback.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var filterUnratedOnly by remember { mutableStateOf(false) }

  val ratingByKey = remember(taskRatingHistory) {
    taskRatingHistory.associateBy { "${it.taskId}_${it.dateKey}" }
  }

  val eligibleOccurrences = remember(occurrences, ratingByKey, nowMillis) {
    occurrences
      .filter { occ ->
        val existing = ratingByKey[occ.occurrenceKey]
        val state = resolveRatingWindowState(occ.taskEndMillis, existing, nowMillis)
        state != RatingWindowState.EXPIRED || existing != null
      }
      .sortedByDescending { it.taskEndMillis }
  }

  val unratedCount = remember(eligibleOccurrences, ratingByKey) {
    eligibleOccurrences.count { !ratingByKey.containsKey(it.occurrenceKey) }
  }

  val visibleOccurrences = remember(eligibleOccurrences, ratingByKey, filterUnratedOnly) {
    if (filterUnratedOnly) {
      eligibleOccurrences.filter { !ratingByKey.containsKey(it.occurrenceKey) }
    } else {
      eligibleOccurrences
    }
  }

  val groupedByDate = remember(visibleOccurrences) {
    visibleOccurrences.groupBy { it.dateKey }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    sheetGesturesEnabled = false,
    dragHandle = null,
    containerColor = Color(0xFF080A0F),
    contentColor = TextPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .heightIn(max = 680.dp)
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(top = 10.dp, bottom = 18.dp)
        .testTag("rating_catch_up_sheet")
    ) {
      // Static non-draggable visual handle
      Box(
        modifier = Modifier
          .padding(vertical = 8.dp)
          .size(width = 44.dp, height = 4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Color.White.copy(alpha = 0.25f))
          .align(Alignment.CenterHorizontally)
      )

      // Sheet Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0xFFFBBF24).copy(alpha = 0.16f))
              .border(BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.4f)), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Star,
              contentDescription = null,
              tint = Color(0xFFFBBF24),
              modifier = Modifier.size(20.dp)
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = "7-Day Focus Catch-Up",
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = TextPrimary
            )
            Text(
              text = if (unratedCount > 0) {
                "$unratedCount pending • 24h edit & 7d single-rate"
              } else {
                "All completed sessions caught up"
              },
              fontSize = 11.sp,
              color = if (unratedCount > 0) WarningAmber else Color(0xFF10B981),
              fontWeight = FontWeight.Medium
            )
          }
        }

        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDismiss()
          },
          modifier = Modifier
            .size(48.dp)
            .testTag("dismiss_rating_catch_up_button")
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Close 7-Day Catch-Up",
            tint = TextSecondary,
            modifier = Modifier.size(20.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Filter Chips Row: All | Unrated
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val allSelected = !filterUnratedOnly
        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            filterUnratedOnly = false
          },
          shape = RoundedCornerShape(12.dp),
          color = lerp(Color(0xFF0B0E14), Color(0xFF3B82F6), if (allSelected) 0.34f else 0.16f),
          border = BorderStroke(
            width = if (allSelected) 1.5.dp else 1.dp,
            color = Color(0xFF3B82F6).copy(alpha = if (allSelected) 0.9f else 0.42f)
          ),
          modifier = Modifier
            .weight(1f)
            .height(38.dp)
            .testTag("catchup_filter_all")
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "All (${eligibleOccurrences.size})",
              fontSize = 12.sp,
              fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
              color = lerp(Color(0xFF3B82F6), Color.White, if (allSelected) 0.52f else 0.36f)
            )
          }
        }

        val unratedSelected = filterUnratedOnly
        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            filterUnratedOnly = true
          },
          shape = RoundedCornerShape(12.dp),
          color = lerp(Color(0xFF0B0E14), Color(0xFFFBBF24), if (unratedSelected) 0.34f else 0.16f),
          border = BorderStroke(
            width = if (unratedSelected) 1.5.dp else 1.dp,
            color = Color(0xFFFBBF24).copy(alpha = if (unratedSelected) 0.9f else 0.42f)
          ),
          modifier = Modifier
            .weight(1f)
            .height(38.dp)
            .testTag("catchup_filter_unrated")
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "Unrated ($unratedCount)",
              fontSize = 12.sp,
              fontWeight = if (unratedSelected) FontWeight.Bold else FontWeight.Medium,
              color = lerp(Color(0xFFFBBF24), Color.White, if (unratedSelected) 0.52f else 0.36f)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))

      if (visibleOccurrences.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 16.dp)
            .testTag("catchup_empty_state"),
          contentAlignment = Alignment.Center
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
              modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color(0xFF3B82F6).copy(alpha = 0.14f))
                .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.35f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = Color(0xFF60A5FA),
                modifier = Modifier.size(26.dp)
              )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = if (filterUnratedOnly) "No Unrated Tasks in Last 7 Days" else "No Completed Tasks Yet",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
              textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = if (filterUnratedOnly) {
                "Every completed task in your rolling 7-day window has been rated."
              } else {
                "Completed tasks from today and the past 7 days appear here so you never miss logging a focus score."
              },
              fontSize = 12.sp,
              color = TextSecondary,
              textAlign = TextAlign.Center,
              lineHeight = 17.sp
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth(),
          contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          groupedByDate.forEach { (dateKey, dayOccurrences) ->
            item(key = "date_header_$dateKey") {
              Text(
                text = formatCatchUpDateHeader(dateKey, nowMillis),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF93C5FD),
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
              )
            }

            items(
              items = dayOccurrences,
              key = { it.occurrenceKey }
            ) { occ ->
              val existingRecord = ratingByKey[occ.occurrenceKey]
              val windowState = resolveRatingWindowState(occ.taskEndMillis, existingRecord, nowMillis)
              val syntheticTask = remember(occ) {
                val cal = Calendar.getInstance().apply { timeInMillis = occ.taskStartMillis }
                val startMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                RoutineTask(
                  id = occ.taskId,
                  title = occ.taskTitle,
                  type = when {
                    occ.slotNumber == 1 -> TaskType.ANCHOR_SLEEP
                    occ.slotNumber == 5 -> TaskType.ANCHOR_ELASTIC
                    occ.slotNumber != null -> TaskType.ANCHOR_STANDARD
                    else -> TaskType.DYNAMIC
                  },
                  slotNumber = occ.slotNumber,
                  startTimeMinute = startMin,
                  durationMinutes = occ.durationMinutes,
                  category = occ.category,
                  isFluidTwin = occ.isFluidTwin
                )
              }
              val domainStyle = remember(syntheticTask.category, syntheticTask.type, syntheticTask.slotNumber) {
                RoutineDomainPalette.forTask(syntheticTask)
              }

              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(20.dp))
                  .border(BorderStroke(1.dp, OneUiBorder), RoundedCornerShape(20.dp))
                  .testTag("catchup_occurrence_${occ.occurrenceKey}"),
                color = OneUiSurfaceElevated,
                shape = RoundedCornerShape(20.dp)
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = occ.taskTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Spacer(modifier = Modifier.height(3.dp))
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                      ) {
                        Icon(
                          imageVector = Icons.Default.Schedule,
                          contentDescription = null,
                          tint = TextTertiary,
                          modifier = Modifier.size(13.dp)
                        )
                        Text(
                          text = if (occ.durationMinutes <= 0) {
                            formatCatchUpTime(occ.taskStartMillis)
                          } else {
                            "${formatCatchUpTime(occ.taskStartMillis)} → ${formatCatchUpTime(occ.taskEndMillis)}"
                          },
                          fontSize = 11.sp,
                          color = TextSecondary
                        )
                        Box(
                          modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                              Brush.linearGradient(
                                listOf(
                                  Color(0xFF38BDF8).copy(alpha = 0.14f),
                                  Color(0xFF38BDF8).copy(alpha = 0.05f)
                                )
                              )
                            )
                            .border(BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.32f)), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = if (occ.durationMinutes <= 0) "Alert Only" else syntheticTask.formattedDuration,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFBAE6FD)
                          )
                        }
                        val statusLabel: String
                        val statusAccent: Color
                        when (windowState) {
                          RatingWindowState.EDITABLE_24H -> {
                            statusLabel = "Editable"
                            statusAccent = Color(0xFF10B981)
                          }
                          RatingWindowState.SINGLE_RATE_FINAL_7D -> {
                            statusLabel = "1x Final"
                            statusAccent = WarningAmber
                          }
                          RatingWindowState.LOCKED, RatingWindowState.EXPIRED -> {
                            statusLabel = "🔒 Locked"
                            statusAccent = Color(0xFF94A3B8)
                          }
                        }
                        Box(
                          modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                              Brush.linearGradient(
                                listOf(
                                  statusAccent.copy(alpha = 0.14f),
                                  statusAccent.copy(alpha = 0.05f)
                                )
                              )
                            )
                            .border(BorderStroke(1.dp, statusAccent.copy(alpha = 0.32f)), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = lerp(statusAccent, Color.White, 0.48f)
                          )
                        }
                      }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                      shape = CircleShape,
                      color = domainStyle.containerColor(false)
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
                  }

                  TaskCompletionRatingBar(
                    task = syntheticTask,
                    onRate = { pct -> onRateOccurrence(occ, pct) },
                    dateKey = occ.dateKey,
                    windowState = windowState,
                    existingRecord = existingRecord
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
