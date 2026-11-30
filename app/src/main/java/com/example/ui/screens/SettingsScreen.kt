package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ScheduleImpactItem
import com.example.engine.SchedulerEngine
import com.example.model.CompletedTaskOccurrence
import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskRatingRecord
import com.example.model.TaskType
import com.example.model.currentLocalDateIso
import com.example.service.AutomationManager
import com.example.ui.RangeAnalyticsSummary
import com.example.ui.components.RatingCatchUpBottomSheet
import com.example.ui.components.taskRatingCache
import com.example.ui.components.taskRatingCacheKey
import com.example.ui.computeAnalyticsSummaries
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DomainStyle
import com.example.ui.theme.OneUiBackground
import com.example.ui.theme.OneUiBorder
import com.example.ui.theme.OneUiSurfaceElevated
import com.example.ui.theme.OneUiSurfaceHigh
import com.example.ui.theme.RoutineDomainPalette
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Analytics Category definition for 24-Hour Donut and Progress Bars.
 */
data class AnalyticsCategory(
  val id: String,
  val icon: String,
  val name: String,
  val color: Color,
  val vectorIcon: ImageVector = Icons.Filled.Bolt
)

private fun DomainStyle.toAnalyticsCategory(): AnalyticsCategory =
  AnalyticsCategory(id = id, icon = icon, name = analyticsName, color = accentColor, vectorIcon = vectorIcon)

val ANALYTICS_CATEGORIES: Map<String, AnalyticsCategory> =
  (RoutineDomainPalette.domains + RoutineDomainPalette.anchorElastic + RoutineDomainPalette.anchorStandard)
    .associate { it.id to it.toAnalyticsCategory() }

fun resolveTaskCategory(task: RoutineTask): AnalyticsCategory {
  if (task.type == TaskType.ANCHOR_SLEEP || task.slotNumber == 1) {
    return ANALYTICS_CATEGORIES["sleep"]!!
  }
  if (task.type == TaskType.ANCHOR_ELASTIC || task.slotNumber == 5) {
    return ANALYTICS_CATEGORIES["anchor_elastic"]!!
  }
  val catId = task.category?.trim()?.lowercase()?.ifBlank { null }
  if (catId != null && ANALYTICS_CATEGORIES.containsKey(catId)) {
    return ANALYTICS_CATEGORIES[catId]!!
  }
  val titleLower = task.title.lowercase()
  return when {
    titleLower.contains("sleep") || titleLower.contains("bed") || titleLower.contains("nap") ->
      ANALYTICS_CATEGORIES["sleep"]!!
    titleLower.contains("work") || titleLower.contains("code") || titleLower.contains("job") ->
      ANALYTICS_CATEGORIES["work"]!!
    titleLower.contains("study") || titleLower.contains("learn") || titleLower.contains("exam") ->
      ANALYTICS_CATEGORIES["studying"]!!
    titleLower.contains("break") || titleLower.contains("coffee") || titleLower.contains("tea") ->
      ANALYTICS_CATEGORIES["break"]!!
    titleLower.contains("train") || titleLower.contains("gym") || titleLower.contains("run") || titleLower.contains("workout") ->
      ANALYTICS_CATEGORIES["training"]!!
    titleLower.contains("eat") || titleLower.contains("lunch") || titleLower.contains("dinner") || titleLower.contains("breakfast") || titleLower.contains("meal") ->
      ANALYTICS_CATEGORIES["eating"]!!
    titleLower.contains("read") || titleLower.contains("book") ->
      ANALYTICS_CATEGORIES["reading"]!!
    titleLower.contains("goal") ->
      ANALYTICS_CATEGORIES["goals"]!!
    titleLower.contains("family") || titleLower.contains("home") ->
      ANALYTICS_CATEGORIES["family"]!!
    task.type == TaskType.ANCHOR_STANDARD ->
      ANALYTICS_CATEGORIES["anchor_standard"]!!
    else ->
      ANALYTICS_CATEGORIES["general"]!!
  }
}

fun resolveRecordCategory(record: TaskRatingRecord): AnalyticsCategory {
  val catId = record.category.trim().lowercase()
  if (catId == "rest buffer") {
    return ANALYTICS_CATEGORIES["anchor_elastic"]!!
  }
  if (catId == "anchor") {
    return ANALYTICS_CATEGORIES["anchor_standard"]!!
  }
  if (ANALYTICS_CATEGORIES.containsKey(catId)) {
    return ANALYTICS_CATEGORIES[catId]!!
  }
  val titleLower = record.taskTitle.lowercase()
  return when {
    titleLower.contains("sleep") || titleLower.contains("bed") || titleLower.contains("nap") ->
      ANALYTICS_CATEGORIES["sleep"]!!
    titleLower.contains("work") || titleLower.contains("code") || titleLower.contains("job") ->
      ANALYTICS_CATEGORIES["work"]!!
    titleLower.contains("study") || titleLower.contains("learn") || titleLower.contains("exam") ->
      ANALYTICS_CATEGORIES["studying"]!!
    titleLower.contains("break") || titleLower.contains("coffee") || titleLower.contains("tea") ->
      ANALYTICS_CATEGORIES["break"]!!
    titleLower.contains("train") || titleLower.contains("gym") || titleLower.contains("run") || titleLower.contains("workout") ->
      ANALYTICS_CATEGORIES["training"]!!
    titleLower.contains("eat") || titleLower.contains("lunch") || titleLower.contains("dinner") || titleLower.contains("breakfast") || titleLower.contains("meal") ->
      ANALYTICS_CATEGORIES["eating"]!!
    titleLower.contains("read") || titleLower.contains("book") ->
      ANALYTICS_CATEGORIES["reading"]!!
    titleLower.contains("goal") ->
      ANALYTICS_CATEGORIES["goals"]!!
    titleLower.contains("family") || titleLower.contains("home") ->
      ANALYTICS_CATEGORIES["family"]!!
    record.category.contains("ANCHOR", ignoreCase = true) ->
      ANALYTICS_CATEGORIES["anchor_standard"]!!
    else ->
      ANALYTICS_CATEGORIES["general"]!!
  }
}

fun resolveOccurrenceCategory(occurrence: CompletedTaskOccurrence): AnalyticsCategory {
  if (occurrence.slotNumber == 1) {
    return ANALYTICS_CATEGORIES["sleep"]!!
  }
  if (occurrence.slotNumber == 5) {
    return ANALYTICS_CATEGORIES["anchor_elastic"]!!
  }
  val catId = occurrence.category.trim().lowercase()
  if (catId == "rest buffer" || catId == "anchor_elastic") {
    return ANALYTICS_CATEGORIES["anchor_elastic"]!!
  }
  if (catId == "anchor" || catId == "anchor_standard") {
    return ANALYTICS_CATEGORIES["anchor_standard"]!!
  }
  if (ANALYTICS_CATEGORIES.containsKey(catId)) {
    return ANALYTICS_CATEGORIES[catId]!!
  }
  val titleLower = occurrence.taskTitle.lowercase()
  return when {
    titleLower.contains("sleep") || titleLower.contains("bed") || titleLower.contains("nap") ->
      ANALYTICS_CATEGORIES["sleep"]!!
    titleLower.contains("work") || titleLower.contains("code") || titleLower.contains("job") ->
      ANALYTICS_CATEGORIES["work"]!!
    titleLower.contains("study") || titleLower.contains("learn") || titleLower.contains("exam") ->
      ANALYTICS_CATEGORIES["studying"]!!
    titleLower.contains("break") || titleLower.contains("coffee") || titleLower.contains("tea") ->
      ANALYTICS_CATEGORIES["break"]!!
    titleLower.contains("train") || titleLower.contains("gym") || titleLower.contains("run") || titleLower.contains("workout") ->
      ANALYTICS_CATEGORIES["training"]!!
    titleLower.contains("eat") || titleLower.contains("lunch") || titleLower.contains("dinner") || titleLower.contains("breakfast") || titleLower.contains("meal") ->
      ANALYTICS_CATEGORIES["eating"]!!
    titleLower.contains("read") || titleLower.contains("book") ->
      ANALYTICS_CATEGORIES["reading"]!!
    titleLower.contains("goal") ->
      ANALYTICS_CATEGORIES["goals"]!!
    titleLower.contains("family") || titleLower.contains("home") ->
      ANALYTICS_CATEGORIES["family"]!!
    occurrence.slotNumber != null || occurrence.category.contains("ANCHOR", ignoreCase = true) ->
      ANALYTICS_CATEGORIES["anchor_standard"]!!
    else ->
      ANALYTICS_CATEGORIES["general"]!!
  }
}

enum class AnalyticsTimeRange(val label: String, val headerLabel: String) {
  DAY("Day", "TODAY 24H"),
  WEEK("Week", "WEEK TOTAL"),
  MONTH("Month", "MONTH TOTAL"),
  THREE_MONTHS("3 Months", "3-MO TOTAL")
}

enum class PauseOption {
  TODAY_ONLY,
  N_DAYS,
  INDEFINITELY
}

enum class AnalyticsViewMode {
  DONUT_CHART,
  PROGRESS_BARS
}

data class CategoryAggregate(
  val category: AnalyticsCategory,
  val totalMinutes: Int,
  val percentage: Float,
  val taskCount: Int,
  val avgRating: Int?
)

/**
 * PHASE 5B / 6C / PART 2: 24-Hour Circular Donut & Dual-Mode Analytics Chart Engine in SettingsScreen.
 * Pure real-rating driven historical metrics & categorized overview list with task length counts.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  sleepDurationMinutes: Int = 420,
  bufferMinutes: Int,
  slot1Task: RoutineTask? = null,
  slot2Task: RoutineTask? = null,
  deletedCount: Int = 0,
  scheduledTasks: List<RoutineTask> = emptyList(),
  allTasks: List<RoutineTask> = emptyList(),
  taskRatingHistory: List<TaskRatingRecord> = emptyList(),
  onUpdateSleepDuration: (Float) -> Unit = {},
  onUpdateBufferMinutes: (Int) -> Unit,
  onOpenTrashBin: () -> Unit = {},
  onPauseTask: (taskId: String, isAnchor: Boolean, slotNumber: Int?, days: Int?, todayOnly: Boolean, indefinitely: Boolean) -> Unit = { _, _, _, _, _, _ -> },
  onResumeTask: (taskId: String, isAnchor: Boolean, slotNumber: Int?) -> Unit = { _, _, _ -> },
  selectedVoicePresetId: String = "natural_female",
  onSelectVoicePreset: (String) -> Unit = {},
  anchors: List<RoutineTask> = emptyList(),
  dynamicTasks: List<RoutineTask> = emptyList(),
  onEditTask: ((RoutineTask) -> Unit)? = null,
  todayDateKey: String = currentLocalDateIso(),
  completedOccurrences7d: List<CompletedTaskOccurrence> = emptyList(),
  pendingCatchUpCount: Int = 0,
  onRateOccurrence: ((CompletedTaskOccurrence, Int) -> Unit)? = null,
  hasPendingEdits: Boolean = false,
  pendingImpactDiff: List<ScheduleImpactItem> = emptyList(),
  hasSmartAutoPlaceCandidate: Boolean = false,
  onSmartAutoPlace: ((onNoChanges: () -> Unit) -> Unit)? = null,
  onCommitPendingEdits: (() -> Unit)? = null,
  onDiscardPendingEdits: (() -> Unit)? = null,
  analyticsSummaries: Map<AnalyticsTimeRange, RangeAnalyticsSummary> = emptyMap(),
  onDeleteBackup: (clearCacheAndLocalData: Boolean) -> Unit = {},
  modifier: Modifier = Modifier
) {
  // Expanded category in PROGRESS_BARS view
  var expandedCategoryId by remember { mutableStateOf<String?>(null) }
  var showRatingCatchUpSheet by remember { mutableStateOf(false) }
  var showImpactDialog by remember { mutableStateOf(false) }
  var showDeleteBackupDialog by remember { mutableStateOf(false) }

  // Analytics State
  var selectedRange by remember { mutableStateOf(AnalyticsTimeRange.DAY) }
  var viewMode by remember { mutableStateOf(AnalyticsViewMode.DONUT_CHART) }
  var inspectedTaskId by remember { mutableStateOf<String?>(null) }
  var inspectedCategoryId by remember { mutableStateOf<String?>(null) }
  val categoryListScrollState = rememberScrollState()
  val overviewListScrollState = rememberScrollState()

  // Effective tasks to visualize
  val effectiveTasks = remember(scheduledTasks, slot1Task, slot2Task) {
    if (scheduledTasks.isNotEmpty()) {
      scheduledTasks.filter { !it.isDeleted }
    } else {
      listOfNotNull(slot1Task, slot2Task)
    }
  }

  // Calculate day metrics
  val totalScheduledDayMinutes = remember(effectiveTasks) {
    effectiveTasks.sumOf { it.durationMinutes }.coerceAtMost(1440)
  }

  // Historical data filtered by selected range (90-day threshold auto-purged)
  val rangeFilteredHistory = remember(taskRatingHistory, selectedRange) {
    val now = System.currentTimeMillis()
    when (selectedRange) {
      AnalyticsTimeRange.DAY -> emptyList()
      AnalyticsTimeRange.WEEK -> taskRatingHistory.filter { it.timestamp >= now - 7L * 86400000L }
      AnalyticsTimeRange.MONTH -> taskRatingHistory.filter { it.timestamp >= now - 30L * 86400000L }
      AnalyticsTimeRange.THREE_MONTHS -> taskRatingHistory.filter { it.timestamp >= now - 90L * 86400000L }
    }
  }

  val effectiveAnalyticsSummaries = remember(analyticsSummaries, taskRatingHistory, completedOccurrences7d) {
    if (analyticsSummaries.isNotEmpty()) {
      analyticsSummaries
    } else {
      val now = System.currentTimeMillis()
      computeAnalyticsSummaries(
        ratingHistory = taskRatingHistory,
        occurrences90d = completedOccurrences7d,
        baselineMillis = now - 7L * 86_400_000L,
        nowMillis = now
      )
    }
  }
  val activeHistoricalSummary = effectiveAnalyticsSummaries[selectedRange]

  // Check if historical data exists for non-DAY modes
  val hasHistoricalData = remember(activeHistoricalSummary, rangeFilteredHistory, selectedRange) {
    if (selectedRange == AnalyticsTimeRange.DAY) {
      true
    } else {
      (activeHistoricalSummary?.totalSessionsCount ?: 0) > 0 || rangeFilteredHistory.isNotEmpty()
    }
  }

  // Aggregated Categories (90d occurrence + rating summaries for historical modes; scheduled routine for Day mode)
  val categoryAggregates = remember(effectiveTasks, selectedRange, activeHistoricalSummary, rangeFilteredHistory, todayDateKey) {
    if (selectedRange == AnalyticsTimeRange.DAY) {
      val totalTimePool = 1440
      val grouped = effectiveTasks.groupBy { resolveTaskCategory(it) }
      grouped.map { (category, tasks) ->
        val totalMins = tasks.sumOf { it.durationMinutes }
        val pct = if (totalTimePool > 0) (totalMins.toFloat() / totalTimePool.toFloat()) * 100f else 0f
        val ratings = tasks.mapNotNull { taskRatingCache[taskRatingCacheKey(it.id, todayDateKey)] }
        val avgRating = if (ratings.isNotEmpty()) ratings.average().toInt() else null
        CategoryAggregate(
          category = category,
          totalMinutes = totalMins,
          percentage = pct,
          taskCount = tasks.size,
          avgRating = avgRating
        )
      }.sortedByDescending { it.totalMinutes }
    } else {
      val summaryItems = activeHistoricalSummary?.categoryItems
      if (!summaryItems.isNullOrEmpty()) {
        summaryItems.map { item ->
          CategoryAggregate(
            category = item.category,
            totalMinutes = item.totalMinutes,
            percentage = item.percentage,
            taskCount = item.sessionsCount,
            avgRating = item.avgRating
          )
        }
      } else {
        val totalTimePool = rangeFilteredHistory.sumOf { it.durationMinutes }
        val grouped = rangeFilteredHistory.groupBy { resolveRecordCategory(it) }
        grouped.map { (category, records) ->
          val totalMins = records.sumOf { it.durationMinutes }
          val pct = if (totalTimePool > 0) (totalMins.toFloat() / totalTimePool.toFloat()) * 100f else 0f
          val ratings = records.map { it.ratingPct }
          val avgRating = if (ratings.isNotEmpty()) ratings.average().toInt() else null
          CategoryAggregate(
            category = category,
            totalMinutes = totalMins,
            percentage = pct,
            taskCount = records.size,
            avgRating = avgRating
          )
        }.sortedByDescending { it.totalMinutes }
      }
    }
  }

  // Overall Focus Rating average from all tasks with ratings
  val overallAvgRating = remember(selectedRange, effectiveTasks, activeHistoricalSummary, rangeFilteredHistory, todayDateKey) {
    if (selectedRange == AnalyticsTimeRange.DAY) {
      val ratings = effectiveTasks.mapNotNull { taskRatingCache[taskRatingCacheKey(it.id, todayDateKey)] }
      if (ratings.isNotEmpty()) ratings.average().toInt() else null
    } else {
      activeHistoricalSummary?.avgFocusRating
        ?: if (rangeFilteredHistory.isNotEmpty()) rangeFilteredHistory.map { it.ratingPct }.average().toInt() else null
    }
  }

  // Source tasks for Overview list (including paused tasks)
  val overviewSourceTasks = remember(allTasks, effectiveTasks) {
    if (allTasks.isNotEmpty()) allTasks else effectiveTasks
  }

  // Deep Overview Filters: Day-of-Week (default null = "All Days") + Single Type Filter Bar
  var selectedOverviewDay by remember { mutableStateOf<RoutineDay?>(null) }
  var overviewDayDropdownExpanded by remember { mutableStateOf(false) }
  var selectedOverviewType by remember { mutableStateOf("all") } // "all", "anchors", "dynamic", "reminders", "twins", "paused"

  val dayEvalMillis = remember(selectedOverviewDay) {
    val targetDay = selectedOverviewDay ?: return@remember System.currentTimeMillis()
    val cal = java.util.Calendar.getInstance()
    val todayCalDay = cal.get(java.util.Calendar.DAY_OF_WEEK)
    val targetCalDay = when (targetDay) {
      RoutineDay.SUNDAY -> java.util.Calendar.SUNDAY
      RoutineDay.MONDAY -> java.util.Calendar.MONDAY
      RoutineDay.TUESDAY -> java.util.Calendar.TUESDAY
      RoutineDay.WEDNESDAY -> java.util.Calendar.WEDNESDAY
      RoutineDay.THURSDAY -> java.util.Calendar.THURSDAY
      RoutineDay.FRIDAY -> java.util.Calendar.FRIDAY
      RoutineDay.SATURDAY -> java.util.Calendar.SATURDAY
    }
    val diff = (targetCalDay - todayCalDay + 7) % 7
    if (diff == 0) {
      System.currentTimeMillis()
    } else {
      cal.add(java.util.Calendar.DAY_OF_YEAR, diff)
      cal.set(java.util.Calendar.HOUR_OF_DAY, 12)
      cal.set(java.util.Calendar.MINUTE, 0)
      cal.timeInMillis
    }
  }

  val dayResolvedOverviewTasks = remember(
    selectedOverviewDay,
    anchors,
    dynamicTasks,
    overviewSourceTasks,
    dayEvalMillis
  ) {
    if (anchors.isEmpty() && dynamicTasks.isEmpty()) {
      overviewSourceTasks
    } else if (selectedOverviewDay == null) {
      (anchors.filter { !it.isDeleted } + dynamicTasks.filter { !it.isDeleted })
        .distinctBy { it.id }
        .sortedBy { it.startTimeMinute }
    } else {
      val day = selectedOverviewDay!!
      val res = SchedulerEngine.scheduleDay(
        anchors = anchors,
        dynamicTasks = dynamicTasks,
        activeDay = day,
        evaluationMillis = dayEvalMillis
      )
      val pausedForDay = (
        anchors.filter { it.isCurrentlyPaused(dayEvalMillis) && it.slotNumber != 1 } +
          dynamicTasks.filter { !it.isDeleted && it.isCurrentlyPaused(dayEvalMillis) && it.selectedDays.contains(day) }
        )
      (res.scheduledTasks + res.overflowTasks + pausedForDay)
        .distinctBy { it.id }
        .sortedBy { it.startTimeMinute }
    }
  }

  val anchorsCount = remember(dayResolvedOverviewTasks) {
    dayResolvedOverviewTasks.count { it.type != TaskType.DYNAMIC }
  }
  val dynamicCount = remember(dayResolvedOverviewTasks) {
    dayResolvedOverviewTasks.count { it.type == TaskType.DYNAMIC }
  }
  val remindersCount = remember(dayResolvedOverviewTasks) {
    dayResolvedOverviewTasks.count { it.type == TaskType.DYNAMIC && it.durationMinutes <= 0 }
  }
  val overviewTwinsCount = remember(dayResolvedOverviewTasks) {
    dayResolvedOverviewTasks.count { it.isFluidTwin }
  }
  val overviewPausedCount = remember(dayResolvedOverviewTasks, dayEvalMillis) {
    dayResolvedOverviewTasks.count { it.isCurrentlyPaused(dayEvalMillis) }
  }

  LaunchedEffect(anchorsCount, dynamicCount, remindersCount, overviewTwinsCount, overviewPausedCount) {
    val activeFilterCount = when (selectedOverviewType) {
      "anchors" -> anchorsCount
      "dynamic" -> dynamicCount
      "reminders" -> remindersCount
      "twins" -> overviewTwinsCount
      "paused" -> overviewPausedCount
      else -> 1
    }
    if (activeFilterCount == 0) {
      selectedOverviewType = "all"
    }
  }

  val filteredOverviewTasks = remember(dayResolvedOverviewTasks, selectedOverviewType, dayEvalMillis) {
    dayResolvedOverviewTasks.filter { task ->
      when (selectedOverviewType) {
        "anchors" -> task.type != TaskType.DYNAMIC
        "dynamic" -> task.type == TaskType.DYNAMIC
        "reminders" -> task.type == TaskType.DYNAMIC && task.durationMinutes <= 0
        "twins" -> task.isFluidTwin
        "paused" -> task.isCurrentlyPaused(dayEvalMillis)
        else -> true
      }
    }
  }

  // Task Pause & Vacation State
  var taskToPause by remember { mutableStateOf<RoutineTask?>(null) }
  var pauseMode by remember { mutableStateOf(PauseOption.TODAY_ONLY) }
  var pauseDaysInput by remember { mutableStateOf("3") }

  // Currently inspected task
  val inspectedTask = remember(inspectedTaskId, effectiveTasks) {
    effectiveTasks.firstOrNull { it.id == inspectedTaskId }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color.Transparent)
      .statusBarsPadding()
  ) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // ==============================================================
    // 1. HEADER
    // ==============================================================
    Column {
      Text(
        text = "Engine Analytics & Routine Insights",
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "24-hour circadian visualizer, category balance & engine buffers",
        fontSize = 12.sp,
        color = TextSecondary
      )
    }

    // ==============================================================
    // 2. 24-HOUR CIRCULAR DONUT & DUAL-MODE ANALYTICS CARD
    // ==============================================================
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .border(BorderStroke(1.dp, Color(0xFF1F2637)), RoundedCornerShape(22.dp))
        .testTag("analytics_engine_card"),
      color = Color(0xFF121620)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp)
      ) {
        // Card Top Bar: Title & View Mode Toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF3B82F6).copy(alpha = 0.15f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.Timelapse,
                contentDescription = null,
                tint = Color(0xFF60A5FA),
                modifier = Modifier.size(20.dp)
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Circadian Distribution",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF8FAFC)
              )
              Text(
                text = if (viewMode == AnalyticsViewMode.DONUT_CHART) "24h Donut Clock" else "Category Progress",
                fontSize = 11.sp,
                color = TextSecondary
              )
            }
          }

          // Dual-View Mode Segmented Toggle Buttons
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0xFF1A2232))
              .border(1.dp, Color(0xFF1F2637), RoundedCornerShape(12.dp))
              .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            // View 1: Donut Chart
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                  if (viewMode == AnalyticsViewMode.DONUT_CHART) Color(0xFF3B82F6) else Color.Transparent
                )
                .clickable { viewMode = AnalyticsViewMode.DONUT_CHART }
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("view_mode_donut_button")
            ) {
              Icon(
                imageVector = Icons.Default.Timelapse,
                contentDescription = "Donut View",
                tint = if (viewMode == AnalyticsViewMode.DONUT_CHART) Color.White else TextSecondary,
                modifier = Modifier.size(16.dp)
              )
            }

            // View 2: Horizontal Progress Bars
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                  if (viewMode == AnalyticsViewMode.PROGRESS_BARS) Color(0xFF3B82F6) else Color.Transparent
                )
                .clickable { viewMode = AnalyticsViewMode.PROGRESS_BARS }
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("view_mode_progress_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDescription = "List View",
                tint = if (viewMode == AnalyticsViewMode.PROGRESS_BARS) Color.White else TextSecondary,
                modifier = Modifier.size(16.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 7-Day Rating Catch-Up Trigger Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (pendingCatchUpCount > 0) {
              "$pendingCatchUpCount unrated completed tasks in 7d window"
            } else {
              "Review 24h & 7-day focus ratings"
            },
            fontSize = 11.sp,
            color = if (pendingCatchUpCount > 0) WarningAmber else TextTertiary,
            modifier = Modifier.weight(1f)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Surface(
            onClick = { showRatingCatchUpSheet = true },
            shape = RoundedCornerShape(12.dp),
            color = if (pendingCatchUpCount > 0) {
              Color(0xFFFBBF24).copy(alpha = 0.16f)
            } else {
              lerp(Color(0xFF0B0E14), Color(0xFF38BDF8), 0.18f)
            },
            border = BorderStroke(
              1.dp,
              if (pendingCatchUpCount > 0) {
                Color(0xFFFBBF24).copy(alpha = 0.55f)
              } else {
                Color(0xFF38BDF8).copy(alpha = 0.45f)
              }
            ),
            modifier = Modifier.testTag("settings_rating_catch_up_pill")
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
              Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(13.dp)
              )
              Text(
                text = if (pendingCatchUpCount > 0) "7d Ratings ($pendingCatchUpCount)" else "7d Ratings",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (pendingCatchUpCount > 0) Color(0xFFFDE68A) else Color(0xFFBAE6FD)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Time Range Filter Chips: [ Day ] | [ Week ] | [ Month ] | [ Year ]
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          AnalyticsTimeRange.entries.forEach { range ->
            val isSelected = selectedRange == range
            val chipBg by animateColorAsState(
              targetValue = if (isSelected) Color(0xFF3B82F6).copy(alpha = 0.2f) else Color(0xFF161B26),
              label = "chip_bg"
            )
            val chipBorder by animateColorAsState(
              targetValue = if (isSelected) Color(0xFF3B82F6) else Color(0xFF1F2637),
              label = "chip_border"
            )
            val chipText by animateColorAsState(
              targetValue = if (isSelected) Color(0xFF93C5FD) else TextSecondary,
              label = "chip_text"
            )

            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(chipBg)
                .border(1.dp, chipBorder, RoundedCornerShape(12.dp))
                .clickable {
                  selectedRange = range
                  inspectedTaskId = null
                  inspectedCategoryId = null
                }
                .padding(vertical = 8.dp)
                .testTag("filter_range_${range.name.lowercase()}"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = range.label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = chipText
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (selectedRange != AnalyticsTimeRange.DAY && !hasHistoricalData) {
          // Sleek Samsung One UI Empty State for Historical Analytics (Fresh Install)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .border(BorderStroke(1.dp, Color(0xFF1F2637)), RoundedCornerShape(20.dp))
              .testTag("analytics_empty_history_card"),
            color = Color(0xFF161B26)
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              Box(
                modifier = Modifier
                  .size(54.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF3B82F6).copy(alpha = 0.15f))
                  .border(BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.35f)), CircleShape),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Default.Timeline,
                  contentDescription = "Analytics Timeline",
                  tint = Color(0xFF60A5FA),
                  modifier = Modifier.size(28.dp)
                )
              }

              Spacer(modifier = Modifier.height(14.dp))

              Text(
                text = "No Completion History Yet",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF8FAFC),
                textAlign = TextAlign.Center
              )

              Spacer(modifier = Modifier.height(6.dp))

              Text(
                text = "Historical focus trends update as you complete routine tasks and log focus ratings.",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8),
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
              )
            }
          }
        } else {
          // ==========================================================
          // VIEW 1: 24-HOUR CIRCULAR DONUT CHART CANVAS
          // ==========================================================
          if (viewMode == AnalyticsViewMode.DONUT_CHART) {
            val inspectedCategoryAgg = remember(inspectedCategoryId, categoryAggregates, selectedRange) {
              if (selectedRange == AnalyticsTimeRange.DAY) null
              else categoryAggregates.firstOrNull { it.category.id == inspectedCategoryId }
            }
            val categoryPainters = ANALYTICS_CATEGORIES.mapValues { (_, cat) ->
              rememberVectorPainter(image = cat.vectorIcon)
            }
            val fallbackPainter = rememberVectorPainter(image = Icons.Filled.Bolt)

            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(290.dp),
              contentAlignment = Alignment.Center
            ) {
            Canvas(
              modifier = Modifier
                .size(276.dp)
                .pointerInput(effectiveTasks, selectedRange, categoryAggregates) {
                  detectTapGestures { tapOffset ->
                    val centerX = size.width / 2f
                    val centerY = size.height / 2f
                    val dx = tapOffset.x - centerX
                    val dy = tapOffset.y - centerY
                    val dist = sqrt(dx * dx + dy * dy)
                    val chartDiameterPx = size.width - 48.dp.toPx()
                    val strokePx = 42.dp.toPx()
                    val outerR = (chartDiameterPx / 2f) + (strokePx / 2f)
                    val innerR = (chartDiameterPx / 2f) - (strokePx / 2f)

                    if (dist in (innerR - 10f)..(outerR + 10f)) {
                      val rawAngle = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0 + 360.0) % 360.0
                      if (selectedRange == AnalyticsTimeRange.DAY) {
                        val tapMinute = ((rawAngle / 360.0) * 1440.0).toInt() % 1440
                        val matched = effectiveTasks.firstOrNull { t ->
                          val start = t.startTimeMinute
                          val end = (start + t.durationMinutes)
                          if (end <= 1440) {
                            tapMinute in start until end
                          } else {
                            tapMinute >= start || tapMinute < (end % 1440)
                          }
                        }
                        inspectedTaskId = if (inspectedTaskId == matched?.id) null else matched?.id
                      } else {
                        var accumDeg = 0.0
                        var matchedCatId: String? = null
                        val totalPct = categoryAggregates.sumOf { it.percentage.toDouble() }.coerceAtLeast(1.0)
                        for (agg in categoryAggregates) {
                          val sweep = ((agg.percentage.toDouble() / totalPct) * 360.0).coerceAtLeast(1.0)
                          if (rawAngle >= accumDeg && rawAngle < accumDeg + sweep) {
                            matchedCatId = agg.category.id
                            break
                          }
                          accumDeg += sweep
                        }
                        inspectedCategoryId = if (inspectedCategoryId == matchedCatId) null else matchedCatId
                      }
                    } else {
                      inspectedTaskId = null
                      inspectedCategoryId = null
                    }
                  }
                }
                .testTag("circular_donut_canvas")
            ) {
              val strokeWidthPx = 42.dp.toPx()
              val paddingPx = 24.dp.toPx()
              val chartDiameter = size.minDimension - paddingPx * 2
              val midRadius = chartDiameter / 2f
              val iconSizePx = 19.dp.toPx()
              val topLeft = Offset(
                x = (size.width - chartDiameter) / 2f,
                y = (size.height - chartDiameter) / 2f
              )
              val arcSize = Size(chartDiameter, chartDiameter)

              // 1. Draw 360-degree subtle background track
              drawArc(
                color = Color(0xFF161C28),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidthPx)
              )

              // 2. Draw 24-hour dial hour markers (00h, 06h, 12h, 18h)
              val center = Offset(size.width / 2f, size.height / 2f)
              val markerRadiusOuter = (chartDiameter / 2f) + (strokeWidthPx / 2f) + 3.dp.toPx()
              val markerRadiusInner = markerRadiusOuter - 5.dp.toPx()

              for (hour in listOf(0, 6, 12, 18)) {
                val hourAngle = Math.toRadians((hour * 15.0 - 90.0))
                val p1 = Offset(
                  x = center.x + (markerRadiusInner * cos(hourAngle)).toFloat(),
                  y = center.y + (markerRadiusInner * sin(hourAngle)).toFloat()
                )
                val p2 = Offset(
                  x = center.x + (markerRadiusOuter * cos(hourAngle)).toFloat(),
                  y = center.y + (markerRadiusOuter * sin(hourAngle)).toFloat()
                )
                drawLine(
                  color = Color(0xFF475569),
                  start = p1,
                  end = p2,
                  strokeWidth = 2.dp.toPx()
                )
              }

              // 3. Draw active task segments or historical category slices
              if (selectedRange == AnalyticsTimeRange.DAY) {
                effectiveTasks.forEach { task ->
                  if (task.durationMinutes <= 0) return@forEach
                  val isSelected = task.id == inspectedTaskId
                  val category = resolveTaskCategory(task)
                  val startAngle = ((task.startTimeMinute / 1440f) * 360f) - 90f
                  val sweepAngle = ((task.durationMinutes / 1440f) * 360f).coerceAtLeast(1f)
                  val drawStart = if (sweepAngle > 3f) startAngle + 0.6f else startAngle
                  val drawSweep = if (sweepAngle > 3f) sweepAngle - 1.2f else sweepAngle

                  val effectiveStroke = if (isSelected) strokeWidthPx + 4.dp.toPx() else strokeWidthPx
                  val effectiveColor = if (inspectedTaskId == null || isSelected) {
                    category.color
                  } else {
                    category.color.copy(alpha = 0.35f)
                  }

                  drawArc(
                    color = effectiveColor,
                    startAngle = drawStart,
                    sweepAngle = drawSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(
                      width = effectiveStroke,
                      cap = StrokeCap.Butt
                    )
                  )

                  if (isSelected) {
                    val outerArcRadius = midRadius + effectiveStroke / 2f - 1.dp.toPx()
                    val innerArcRadius = midRadius - effectiveStroke / 2f + 1.dp.toPx()
                    listOf(outerArcRadius, innerArcRadius).forEach { r ->
                      drawArc(
                        color = Color.White,
                        startAngle = drawStart,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt)
                      )
                    }
                  }

                  if (drawSweep >= 18f) {
                    val midDeg = drawStart + drawSweep / 2f
                    val rad = Math.toRadians(midDeg.toDouble())
                    val iconCenterX = center.x + (midRadius * cos(rad)).toFloat()
                    val iconCenterY = center.y + (midRadius * sin(rad)).toFloat()
                    val painter = categoryPainters[category.id] ?: fallbackPainter
                    val iconAlpha = if (inspectedTaskId == null || isSelected) 1f else 0.45f
                    translate(left = iconCenterX - iconSizePx / 2f, top = iconCenterY - iconSizePx / 2f) {
                      with(painter) {
                        draw(
                          size = Size(iconSizePx, iconSizePx),
                          alpha = iconAlpha,
                          colorFilter = ColorFilter.tint(Color.White)
                        )
                      }
                    }
                  }
                }
              } else {
                var currentAngle = -90f
                val sliceGapDeg = if (categoryAggregates.size > 1) 2.5f else 0f
                val totalPct = categoryAggregates.sumOf { it.percentage.toDouble() }.toFloat().coerceAtLeast(1f)
                categoryAggregates.forEach { agg ->
                  val rawSweep = ((agg.percentage / totalPct) * 360f).coerceAtLeast(1.2f)
                  val drawSweep = (rawSweep - sliceGapDeg).coerceAtLeast(1.2f)
                  val isSelected = agg.category.id == inspectedCategoryId
                  val effectiveStroke = if (isSelected) strokeWidthPx + 4.dp.toPx() else strokeWidthPx
                  val effectiveColor = if (inspectedCategoryId == null || isSelected) {
                    agg.category.color
                  } else {
                    agg.category.color.copy(alpha = 0.35f)
                  }

                  drawArc(
                    color = effectiveColor,
                    startAngle = currentAngle,
                    sweepAngle = drawSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(
                      width = effectiveStroke,
                      cap = StrokeCap.Butt
                    )
                  )

                  if (isSelected) {
                    val outerArcRadius = midRadius + effectiveStroke / 2f - 1.dp.toPx()
                    val innerArcRadius = midRadius - effectiveStroke / 2f + 1.dp.toPx()
                    listOf(outerArcRadius, innerArcRadius).forEach { r ->
                      drawArc(
                        color = Color.White,
                        startAngle = currentAngle,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt)
                      )
                    }
                  }

                  if (drawSweep >= 18f) {
                    val midDeg = currentAngle + drawSweep / 2f
                    val rad = Math.toRadians(midDeg.toDouble())
                    val iconCenterX = center.x + (midRadius * cos(rad)).toFloat()
                    val iconCenterY = center.y + (midRadius * sin(rad)).toFloat()
                    val painter = categoryPainters[agg.category.id] ?: fallbackPainter
                    val iconAlpha = if (inspectedCategoryId == null || isSelected) 1f else 0.45f
                    translate(left = iconCenterX - iconSizePx / 2f, top = iconCenterY - iconSizePx / 2f) {
                      with(painter) {
                        draw(
                          size = Size(iconSizePx, iconSizePx),
                          alpha = iconAlpha,
                          colorFilter = ColorFilter.tint(Color.White)
                        )
                      }
                    }
                  }
                  currentAngle += rawSweep
                }
              }
            }

            // Central Hole Readout
            Column(
              modifier = Modifier
                .size(140.dp)
                .clip(CircleShape)
                .background(Color(0xFF0C1017))
                .border(1.dp, Color(0xFF1F2637), CircleShape)
                .padding(10.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              if (inspectedTask != null && selectedRange == AnalyticsTimeRange.DAY) {
                val cat = resolveTaskCategory(inspectedTask)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    imageVector = cat.vectorIcon,
                    contentDescription = null,
                    tint = cat.color,
                    modifier = Modifier.size(13.dp)
                  )
                  Text(
                    text = cat.name,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = cat.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Spacer(modifier = Modifier.height(2.dp))
                val h = inspectedTask.durationMinutes / 60
                val m = inspectedTask.durationMinutes % 60
                Text(
                  text = if (h > 0 && m > 0) "${h}h ${m}m" else if (h > 0) "${h}h" else "${m}m",
                  fontSize = 19.sp,
                  fontWeight = FontWeight.Black,
                  color = Color.White
                )
                val share = ((inspectedTask.durationMinutes.toFloat() / 1440f) * 100f).toInt()
                Text(
                  text = "${inspectedTask.formattedStartTime} • $share%",
                  fontSize = 10.sp,
                  color = Color(0xFF94A3B8)
                )
              } else if (inspectedCategoryAgg != null && selectedRange != AnalyticsTimeRange.DAY) {
                val cat = inspectedCategoryAgg.category
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    imageVector = cat.vectorIcon,
                    contentDescription = null,
                    tint = cat.color,
                    modifier = Modifier.size(13.dp)
                  )
                  Text(
                    text = cat.name,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = cat.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Spacer(modifier = Modifier.height(2.dp))
                val h = inspectedCategoryAgg.totalMinutes / 60
                val m = inspectedCategoryAgg.totalMinutes % 60
                Text(
                  text = if (h > 0 && m > 0) "${h}h ${m}m" else if (h > 0) "${h}h" else "${m}m",
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Black,
                  color = Color.White
                )
                val ratingSuffix = inspectedCategoryAgg.avgRating?.let { " • ★$it%" } ?: ""
                Text(
                  text = "${inspectedCategoryAgg.taskCount} Logged • ${inspectedCategoryAgg.percentage.roundToInt()}%$ratingSuffix",
                  fontSize = 9.5.sp,
                  color = Color(0xFF94A3B8),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              } else {
                Text(
                  text = selectedRange.headerLabel,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.sp,
                  color = Color(0xFF94A3B8)
                )
                Spacer(modifier = Modifier.height(2.dp))
                val isHistorical = selectedRange != AnalyticsTimeRange.DAY
                val displayMinutes = if (isHistorical) {
                  activeHistoricalSummary?.totalLoggedMinutes ?: rangeFilteredHistory.sumOf { it.durationMinutes }
                } else {
                  totalScheduledDayMinutes
                }
                val totalH = displayMinutes / 60
                val totalM = displayMinutes % 60
                Text(
                  text = "${totalH}h ${totalM}m",
                  fontSize = 19.sp,
                  fontWeight = FontWeight.Black,
                  color = Color.White
                )
                if (isHistorical) {
                  val completedCount = activeHistoricalSummary?.totalSessionsCount ?: rangeFilteredHistory.size
                  val avgLabel = overallAvgRating?.let { " • ★$it%" } ?: ""
                  Text(
                    text = "${completedCount} Logged$avgLabel",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF10B981),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  val delta = activeHistoricalSummary?.trendDeltaPct
                  if (delta != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    val deltaColor = when {
                      delta > 0 -> Color(0xFF10B981)
                      delta < 0 -> DangerRed
                      else -> Color(0xFF94A3B8)
                    }
                    val deltaText = if (delta > 0) "▲ +$delta%" else if (delta < 0) "▼ $delta%" else "0% vs prev"
                    Text(
                      text = deltaText,
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold,
                      color = deltaColor
                    )
                  }
                } else {
                  val activePct = ((totalScheduledDayMinutes.toFloat() / 1440f) * 100f).toInt()
                  Text(
                    text = if (totalScheduledDayMinutes > 0) "$activePct% Scheduled" else "0% Pristine",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF10B981)
                  )
                }
              }
            }
          }

          // Inline Floating Inspection Badge below Donut
          AnimatedVisibility(visible = inspectedTask != null) {
            inspectedTask?.let { task ->
              val cat = resolveTaskCategory(task)
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .border(1.5.dp, cat.color.copy(alpha = 0.8f), RoundedCornerShape(14.dp)),
                color = Color(0xFF161C28)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Box(
                      modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(cat.color),
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(
                        imageVector = cat.vectorIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                      )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                      Text(
                        text = task.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Text(
                        text = "${task.formattedStartTime} → ${task.formattedEndTime} • ${task.formattedDuration}",
                        fontSize = 11.sp,
                        color = cat.color
                      )
                    }
                  }

                  IconButton(
                    onClick = { inspectedTaskId = null },
                    modifier = Modifier.size(28.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.Close,
                      contentDescription = "Clear Inspection",
                      tint = TextSecondary,
                      modifier = Modifier.size(16.dp)
                    )
                  }
                }
              }
            }
          }

          AnimatedVisibility(visible = inspectedCategoryAgg != null) {
            inspectedCategoryAgg?.let { agg ->
              val cat = agg.category
              val h = agg.totalMinutes / 60
              val m = agg.totalMinutes % 60
              val durStr = if (h > 0 && m > 0) "${h}h ${m}m" else if (h > 0) "${h}h" else "${m}m"
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .border(1.5.dp, cat.color.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
                  .testTag("inspected_category_card"),
                color = Color(0xFF161C28)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Box(
                      modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(cat.color),
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(
                        imageVector = cat.vectorIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                      )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                      Text(
                        text = cat.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      val ratingText = agg.avgRating?.let { " • ★ $it%" } ?: ""
                      Text(
                        text = "$durStr • ${agg.taskCount} sessions • ${String.format("%.1f", agg.percentage)}%$ratingText",
                        fontSize = 11.sp,
                        color = cat.color
                      )
                    }
                  }

                  IconButton(
                    onClick = { inspectedCategoryId = null },
                    modifier = Modifier.size(28.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.Close,
                      contentDescription = "Clear Category Inspection",
                      tint = TextSecondary,
                      modifier = Modifier.size(16.dp)
                    )
                  }
                }
              }
            }
          }

          if (inspectedTask == null && inspectedCategoryAgg == null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = if (selectedRange == AnalyticsTimeRange.DAY) {
                "Tap on any circular dial segment to inspect duration and time"
              } else {
                "Tap any category slice to inspect logged time & focus score"
              },
              fontSize = 11.sp,
              color = Color(0xFF64748B),
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }

        // ==========================================================
        // VIEW 2: HORIZONTAL CATEGORY PROGRESS BARS
        // ==========================================================
        if (viewMode == AnalyticsViewMode.PROGRESS_BARS) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (categoryAggregates.isEmpty()) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = "No scheduled tasks in pristine schedule",
                  color = TextTertiary,
                  fontSize = 13.sp
                )
              }
            } else {
              NestedScrollListBox(
                scrollState = categoryListScrollState,
                maxHeight = 460.dp,
                isExpanded = false,
                scrimColor = Color(0xFF121620),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  categoryAggregates.forEach { item ->
                val isExpanded = expandedCategoryId == item.category.id
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF161B26))
                    .border(
                      BorderStroke(
                        1.dp,
                        if (isExpanded) item.category.color.copy(alpha = 0.7f) else Color(0xFF1F2637)
                      ),
                      RoundedCornerShape(12.dp)
                    )
                    .clickable {
                      expandedCategoryId = if (isExpanded) null else item.category.id
                    }
                    .padding(12.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Box(
                        modifier = Modifier
                          .size(28.dp)
                          .clip(CircleShape)
                          .background(item.category.color),
                        contentAlignment = Alignment.Center
                      ) {
                        Icon(
                          imageVector = item.category.vectorIcon,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(15.dp)
                        )
                      }
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = item.category.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                      )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                      val h = item.totalMinutes / 60
                      val m = item.totalMinutes % 60
                      val durStr = if (h > 0 && m > 0) "${h}h ${m}m" else if (h > 0) "${h}h" else "${m}m"
                      Text(
                        text = "$durStr • ${String.format("%.1f", item.percentage)}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = item.category.color
                      )

                      if (item.avgRating != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                          modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF10B981).copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = "★ ${item.avgRating}%",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981)
                          )
                        }
                      }
                    }
                  }

                  Spacer(modifier = Modifier.height(8.dp))

                  // Linear Progress Bar
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(7.dp)
                      .clip(RoundedCornerShape(4.dp))
                      .background(Color(0xFF222B3D))
                  ) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth(fraction = (item.percentage / 100f).coerceIn(0.02f, 1f))
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(item.category.color)
                    )
                  }

                  // Expandable Accordion: Task details & historical completion logs
                  AnimatedVisibility(visible = isExpanded) {
                    Column(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                    ) {
                      HorizontalDivider(color = Color(0xFF1F2637), thickness = 1.dp)
                      Spacer(modifier = Modifier.height(8.dp))

                      if (selectedRange == AnalyticsTimeRange.DAY) {
                        val matchingTasks = effectiveTasks.filter { resolveTaskCategory(it).id == item.category.id }
                        if (matchingTasks.isEmpty()) {
                          Text(
                            text = "No scheduled tasks in this category",
                            fontSize = 11.sp,
                            color = TextTertiary,
                            modifier = Modifier.padding(vertical = 4.dp)
                          )
                        } else {
                          matchingTasks.forEach { t ->
                            val rating = taskRatingCache[taskRatingCacheKey(t.id, todayDateKey)]
                            Row(
                              modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                              horizontalArrangement = Arrangement.SpaceBetween,
                              verticalAlignment = Alignment.CenterVertically
                            ) {
                              Column(modifier = Modifier.weight(1f)) {
                                Text(
                                  text = t.title,
                                  fontSize = 12.sp,
                                  fontWeight = FontWeight.SemiBold,
                                  color = Color.White,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                  text = "${t.formattedStartTime} → ${t.formattedEndTime} • ${t.formattedDuration}",
                                  fontSize = 10.sp,
                                  color = Color(0xFF94A3B8)
                                )
                              }
                              if (rating != null) {
                                Surface(
                                  shape = RoundedCornerShape(6.dp),
                                  color = Color(0xFF10B981).copy(alpha = 0.2f)
                                ) {
                                  Text(
                                    text = "★ $rating%",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF10B981),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                  )
                                }
                              }
                            }
                          }
                        }
                      } else {
                        // Historical completion records for this category
                        val matchingRecords = rangeFilteredHistory.filter { resolveRecordCategory(it).id == item.category.id }
                        val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                        if (matchingRecords.isEmpty()) {
                          Text(
                            text = "No completed task records in this category",
                            fontSize = 11.sp,
                            color = TextTertiary,
                            modifier = Modifier.padding(vertical = 4.dp)
                          )
                        } else {
                          matchingRecords.forEach { record ->
                            Row(
                              modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                              horizontalArrangement = Arrangement.SpaceBetween,
                              verticalAlignment = Alignment.CenterVertically
                            ) {
                              Column(modifier = Modifier.weight(1f)) {
                                Text(
                                  text = record.taskTitle,
                                  fontSize = 12.sp,
                                  fontWeight = FontWeight.SemiBold,
                                  color = Color.White,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                  text = "${record.durationMinutes}m • ${dateFormat.format(Date(record.timestamp))}",
                                  fontSize = 10.sp,
                                  color = Color(0xFF94A3B8)
                                )
                              }
                              Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f))
                              ) {
                                Text(
                                  text = "★ ${record.ratingPct}%",
                                  fontSize = 10.sp,
                                  fontWeight = FontWeight.Bold,
                                  color = Color(0xFF10B981),
                                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
              }
              }

              // Free Unscheduled Gap Bar (DAY mode only)
              if (selectedRange == AnalyticsTimeRange.DAY) {
                val freeMinutes = (1440 - totalScheduledDayMinutes).coerceAtLeast(0)
                val freePct = (freeMinutes.toFloat() / 1440f) * 100f
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF161B26).copy(alpha = 0.6f))
                    .border(1.dp, Color(0xFF1F2637), RoundedCornerShape(12.dp))
                    .padding(12.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Box(
                        modifier = Modifier
                          .size(28.dp)
                          .clip(CircleShape)
                          .background(Color(0xFF334155)),
                        contentAlignment = Alignment.Center
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Bolt,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(15.dp)
                        )
                      }
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = "Free Inter-Task Buffer",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                      )
                    }

                    val freeH = freeMinutes / 60
                    val freeM = freeMinutes % 60
                    Text(
                      text = "${freeH}h ${freeM}m • ${String.format("%.1f", freePct)}%",
                      fontSize = 12.sp,
                      color = Color(0xFF64748B)
                    )
                  }

                  Spacer(modifier = Modifier.height(8.dp))

                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(6.dp)
                      .clip(RoundedCornerShape(4.dp))
                      .background(Color(0xFF222B3D))
                  ) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth(fraction = (freePct / 100f).coerceIn(0.01f, 1f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF475569))
                    )
                  }
                }
              }
            }
          }
        }
      }

        // ==========================================================
        // PRO HISTORICAL METRICS GRID + 3-MONTH TRAJECTORY + HIGHLIGHTS
        // ==========================================================
        if (selectedRange != AnalyticsTimeRange.DAY && hasHistoricalData) {
          Spacer(modifier = Modifier.height(14.dp))
          val loggedMins = activeHistoricalSummary?.totalLoggedMinutes ?: rangeFilteredHistory.sumOf { it.durationMinutes }
          val totalSess = activeHistoricalSummary?.totalSessionsCount ?: rangeFilteredHistory.size
          val ratedSess = activeHistoricalSummary?.ratedSessionsCount ?: rangeFilteredHistory.size
          val consistency = activeHistoricalSummary?.consistencyPct ?: 0
          val trendDelta = activeHistoricalSummary?.trendDeltaPct
          val loggedH = loggedMins / 60
          val loggedM = loggedMins % 60
          val loggedStr = if (loggedH > 0 && loggedM > 0) "${loggedH}h ${loggedM}m" else if (loggedH > 0) "${loggedH}h" else "${loggedM}m"

          // Row 1 of 2x2 Pro Grid
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("pro_analytics_metrics_grid"),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // Card 1: FOCUS SCORE
            Surface(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF1F2637), RoundedCornerShape(14.dp)),
              color = Color(0xFF161B26)
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text(
                  text = "FOCUS SCORE",
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextTertiary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Text(
                    text = if (overallAvgRating != null) "★ $overallAvgRating%" else "Unrated",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (overallAvgRating != null) Color(0xFFF59E0B) else TextSecondary
                  )
                  if (trendDelta != null) {
                    val deltaColor = when {
                      trendDelta > 0 -> Color(0xFF10B981)
                      trendDelta < 0 -> DangerRed
                      else -> TextTertiary
                    }
                    Text(
                      text = if (trendDelta > 0) "+$trendDelta%" else "$trendDelta%",
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = deltaColor
                    )
                  }
                }
              }
            }

            // Card 2: LOGGED TIME
            Surface(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF1F2637), RoundedCornerShape(14.dp)),
              color = Color(0xFF161B26)
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text(
                  text = "LOGGED TIME",
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextTertiary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = loggedStr,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF38BDF8)
                )
                Text(
                  text = "$totalSess sessions",
                  fontSize = 10.sp,
                  color = TextSecondary
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Row 2 of 2x2 Pro Grid
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // Card 3: RATED SESSIONS
            Surface(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF1F2637), RoundedCornerShape(14.dp)),
              color = Color(0xFF161B26)
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text(
                  text = "RATED SESSIONS",
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextTertiary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "$ratedSess / $totalSess",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFFA5B4FC)
                )
                val cov = if (totalSess > 0) ((ratedSess * 100f) / totalSess).toInt().coerceIn(0, 100) else 0
                Text(
                  text = "$cov% rated",
                  fontSize = 10.sp,
                  color = TextSecondary
                )
              }
            }

            // Card 4: CONSISTENCY
            Surface(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF1F2637), RoundedCornerShape(14.dp)),
              color = Color(0xFF161B26)
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text(
                  text = "CONSISTENCY",
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextTertiary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "$consistency%",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF10B981)
                )
                Text(
                  text = "active days",
                  fontSize = 10.sp,
                  color = TextSecondary
                )
              }
            }
          }

          // 3-Month Trajectory Strip (THREE_MONTHS mode only)
          val trajectory = activeHistoricalSummary?.monthlyTrajectory.orEmpty()
          if (selectedRange == AnalyticsTimeRange.THREE_MONTHS && trajectory.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            val maxMonthMins = trajectory.maxOfOrNull { it.totalMinutes }?.coerceAtLeast(1) ?: 1
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF1F2637), RoundedCornerShape(14.dp))
                .testTag("three_month_trajectory_strip"),
              color = Color(0xFF161B26)
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text(
                  text = "3-MONTH TRAJECTORY",
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextTertiary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  trajectory.forEach { pt ->
                    val mh = pt.totalMinutes / 60
                    val mm = pt.totalMinutes % 60
                    val mDur = if (mh > 0) "${mh}h ${mm}m" else "${mm}m"
                    val fillFrac = if (pt.totalMinutes > 0) (pt.totalMinutes.toFloat() / maxMonthMins.toFloat()).coerceIn(0.12f, 1f) else 0.04f
                    Column(
                      modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E131D))
                        .padding(8.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Text(
                          text = pt.label,
                          fontSize = 10.sp,
                          fontWeight = FontWeight.Bold,
                          color = Color.White
                        )
                        if (pt.avgRating != null) {
                          Text(
                            text = "★${pt.avgRating}%",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF59E0B)
                          )
                        }
                      }
                      Box(
                        modifier = Modifier
                          .fillMaxWidth()
                          .height(5.dp)
                          .clip(RoundedCornerShape(3.dp))
                          .background(Color(0xFF1E293B))
                      ) {
                        Box(
                          modifier = Modifier
                            .fillMaxWidth(fillFrac)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF06B6D4))
                        )
                      }
                      Text(
                        text = "$mDur • ${pt.sessionsCount}",
                        fontSize = 9.5.sp,
                        color = Color(0xFF94A3B8)
                      )
                    }
                  }
                }
              }
            }
          }

          // Category Highlights Pill
          val topCat = activeHistoricalSummary?.topCategory
          val focusCat = activeHistoricalSummary?.focusNeededCategory
          if (topCat != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                .testTag("category_highlights_pill"),
              color = Color(0xFF101624)
            ) {
              FlowRow(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Text(
                    text = "Top:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFBBF24)
                  )
                  Box(
                    modifier = Modifier
                      .size(16.dp)
                      .clip(CircleShape)
                      .background(topCat.category.color),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = topCat.category.vectorIcon,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(10.dp)
                    )
                  }
                  Text(
                    text = "${topCat.category.name}${topCat.avgRating?.let { " ($it%)" } ?: ""}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFCBD5E1)
                  )
                }
                if (focusCat != null) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Text(
                      text = "• Focus:",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFF38BDF8)
                    )
                    Box(
                      modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(focusCat.category.color),
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(
                        imageVector = focusCat.category.vectorIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                      )
                    }
                    Text(
                      text = "${focusCat.category.name}${focusCat.avgRating?.let { " ($it%)" } ?: ""}",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = Color(0xFFCBD5E1)
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // ==============================================================
    // 2B. VOICE PERSONA STUDIO (COLLAPSIBLE 12-PERSONA BN & EN DROPDOWN)
    // ==============================================================
    val settingsContext = LocalContext.current
    val appContext = settingsContext.applicationContext ?: settingsContext
    val settingsAudioManager = remember(appContext) {
      appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    var personaAudioFocusRequest by remember { mutableStateOf<AudioFocusRequest?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var personaTts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isPersonaTtsReady by remember { mutableStateOf(false) }
    var triedPersonaGoogleFallback by remember { mutableStateOf(false) }
    var playingPresetId by remember { mutableStateOf<String?>(null) }
    var pendingPreviewPresetId by remember { mutableStateOf<String?>(null) }
    var isVoiceDropdownExpanded by remember { mutableStateOf(false) }
    var personaTtsRequested by remember { mutableStateOf(false) }
    var customTestText by remember { mutableStateOf("") }
    var pendingConfirmPreset by remember { mutableStateOf<AutomationManager.VoicePreset?>(null) }
    val voiceListScrollState = rememberScrollState()

    val activePreset = remember(selectedVoicePresetId) {
      AutomationManager.getVoicePreset(selectedVoicePresetId)
    }

    val stopPersonaPreview: () -> Unit = {
      try {
        personaTts?.stop()
      } catch (_: Exception) {}
      AutomationManager.abandonTransientAlarmAudioFocus(settingsAudioManager, personaAudioFocusRequest)
      personaAudioFocusRequest = null
      playingPresetId = null
    }

    DisposableEffect(playingPresetId) {
      if (playingPresetId != null) {
        AutomationManager.registerActivePreviewStop(stopPersonaPreview)
      }
      onDispose {
        AutomationManager.clearActivePreviewStop(stopPersonaPreview)
      }
    }

    fun speakVoicePresetSample(ttsEngine: TextToSpeech?, preset: AutomationManager.VoicePreset) {
      if (ttsEngine == null) return
      val textToSpeak = customTestText.trim().ifBlank { preset.defaultSampleText }
      AutomationManager.configureAlarmTtsAttributes(ttsEngine)
      AutomationManager.applyTtsLanguage(ttsEngine, textToSpeak, preset.id)
      AutomationManager.abandonTransientAlarmAudioFocus(settingsAudioManager, personaAudioFocusRequest)
      personaAudioFocusRequest = AutomationManager.requestTransientAlarmAudioFocus(settingsAudioManager)
      playingPresetId = preset.id
      ttsEngine.speak(
        textToSpeak,
        TextToSpeech.QUEUE_FLUSH,
        AutomationManager.createTtsVolumeParams(1.0f),
        "voice_persona_preview_${preset.id}"
      )
    }

    fun attachPersonaTtsListener(engine: TextToSpeech?) {
      engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}
        override fun onDone(utteranceId: String?) {
          mainHandler.post {
            playingPresetId = null
            AutomationManager.abandonTransientAlarmAudioFocus(settingsAudioManager, personaAudioFocusRequest)
            personaAudioFocusRequest = null
          }
        }
        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
          mainHandler.post {
            playingPresetId = null
            AutomationManager.abandonTransientAlarmAudioFocus(settingsAudioManager, personaAudioFocusRequest)
            personaAudioFocusRequest = null
          }
        }
        override fun onError(utteranceId: String?, errorCode: Int) {
          mainHandler.post {
            playingPresetId = null
            AutomationManager.abandonTransientAlarmAudioFocus(settingsAudioManager, personaAudioFocusRequest)
            personaAudioFocusRequest = null
          }
        }
      })
    }

    DisposableEffect(appContext, personaTtsRequested, isVoiceDropdownExpanded) {
      if (!personaTtsRequested || !isVoiceDropdownExpanded) {
        onDispose {
          AutomationManager.clearActivePreviewStop(stopPersonaPreview)
          AutomationManager.abandonTransientAlarmAudioFocus(settingsAudioManager, personaAudioFocusRequest)
          personaAudioFocusRequest = null
        }
      } else {
        var engine: TextToSpeech? = null
        var disposed = false
        try {
          engine = TextToSpeech(appContext) { status ->
            if (disposed) {
              try {
                engine?.shutdown()
              } catch (_: Exception) {}
              return@TextToSpeech
            }
            if (status == TextToSpeech.SUCCESS) {
              isPersonaTtsReady = true
              AutomationManager.configureAlarmTtsAttributes(engine)
              attachPersonaTtsListener(engine)
              val queued = pendingPreviewPresetId
              if (queued != null) {
                pendingPreviewPresetId = null
                speakVoicePresetSample(engine, AutomationManager.getVoicePreset(queued))
              }
            } else if (!triedPersonaGoogleFallback && AutomationManager.hasGoogleTtsEngine(appContext)) {
              triedPersonaGoogleFallback = true
              try {
                engine?.shutdown()
              } catch (_: Exception) {}
              try {
                var googleEngine: TextToSpeech? = null
                googleEngine = TextToSpeech(appContext, { gStatus ->
                  if (disposed) {
                    try {
                      googleEngine?.shutdown()
                    } catch (_: Exception) {}
                    return@TextToSpeech
                  }
                  if (gStatus == TextToSpeech.SUCCESS) {
                    isPersonaTtsReady = true
                    personaTts = googleEngine
                    AutomationManager.configureAlarmTtsAttributes(googleEngine)
                    attachPersonaTtsListener(googleEngine)
                    val queued = pendingPreviewPresetId
                    if (queued != null) {
                      pendingPreviewPresetId = null
                      speakVoicePresetSample(googleEngine, AutomationManager.getVoicePreset(queued))
                    }
                  }
                }, "com.google.android.tts")
                personaTts = googleEngine
              } catch (_: Exception) {}
            }
          }
          personaTts = engine
        } catch (_: Exception) {
          isPersonaTtsReady = false
        }
        onDispose {
          disposed = true
          isPersonaTtsReady = false
          playingPresetId = null
          pendingPreviewPresetId = null
          AutomationManager.clearActivePreviewStop(stopPersonaPreview)
          AutomationManager.abandonTransientAlarmAudioFocus(settingsAudioManager, personaAudioFocusRequest)
          personaAudioFocusRequest = null
          try {
            personaTts?.stop()
            personaTts?.shutdown()
          } catch (_: Exception) {}
          personaTts = null
        }
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(
          Brush.verticalGradient(
            listOf(Color(0xFF101727), Color(0xFF0A0E18))
          )
        )
        .border(BorderStroke(1.dp, Color(0xFF1E2B42)), RoundedCornerShape(22.dp))
        .testTag("voice_persona_card")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Collapsible Dropdown Trigger Row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { isVoiceDropdownExpanded = !isVoiceDropdownExpanded }
            .padding(vertical = 2.dp)
            .testTag("voice_dropdown_trigger"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF38BDF8).copy(alpha = 0.14f))
                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = "Voice Persona Studio",
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(20.dp)
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Voice Persona Studio",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "${activePreset.label} • Active",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF38BDF8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(Color(0xFF070B13))
              .border(1.dp, Color(0xFF1E2B42), CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (isVoiceDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
              contentDescription = if (isVoiceDropdownExpanded) "Collapse voice studio" else "Expand voice studio",
              tint = Color(0xFF94A3B8),
              modifier = Modifier.size(18.dp)
            )
          }
        }

        AnimatedVisibility(visible = isVoiceDropdownExpanded) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 1. Custom Test Input Field + Install Natural Voices Pill
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color(0xFF070B13))
                  .border(1.dp, Color(0xFF1E2B42), RoundedCornerShape(14.dp))
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(modifier = Modifier.weight(1f)) {
                  if (customTestText.isEmpty()) {
                    Text(
                      text = "Type বাংলা or English to test any voice...",
                      fontSize = 12.5.sp,
                      color = Color(0xFF64748B)
                    )
                  }
                  BasicTextField(
                    value = customTestText,
                    onValueChange = { customTestText = it },
                    textStyle = TextStyle(
                      color = Color(0xFFF8FAFC),
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF38BDF8)),
                    singleLine = true,
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("voice_persona_test_input")
                  )
                }
                if (customTestText.isNotEmpty()) {
                  Spacer(modifier = Modifier.width(6.dp))
                  Box(
                    modifier = Modifier
                      .size(24.dp)
                      .clip(CircleShape)
                      .background(Color(0xFF162236))
                      .clickable { customTestText = "" },
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = Icons.Default.Close,
                      contentDescription = "Clear test text",
                      tint = Color(0xFF94A3B8),
                      modifier = Modifier.size(14.dp)
                    )
                  }
                }
              }
              Text(
                text = "Auto-detects বাংলা & English • Uses ready-made text if empty",
                fontSize = 10.5.sp,
                color = TextTertiary,
                modifier = Modifier.padding(horizontal = 4.dp)
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
              ) {
                Surface(
                  shape = CircleShape,
                  color = Color(0xFF0E1B2E),
                  border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
                  modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                      try {
                        appContext.startActivity(
                          Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                          }
                        )
                      } catch (_: Exception) {
                        try {
                          appContext.startActivity(
                            Intent("com.android.settings.TTS_SETTINGS").apply {
                              flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                          )
                        } catch (_: Exception) {}
                      }
                    }
                    .testTag("install_natural_voices_pill")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Download,
                      contentDescription = null,
                      tint = Color(0xFF38BDF8),
                      modifier = Modifier.size(14.dp)
                    )
                    Text(
                      text = "Install Natural Voices",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = Color(0xFF7DD3FC)
                    )
                  }
                }
              }
            }

            // 2. Bounded Scrollable Voice Preset List (No Filter Pills, No Expand All)
            NestedScrollListBox(
              scrollState = voiceListScrollState,
              maxHeight = 310.dp,
              isExpanded = false,
              scrimColor = Color(0xFF0A0E18),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AutomationManager.VOICE_PRESETS.forEach { preset ->
                  val isSelected = selectedVoicePresetId == preset.id
                  val isPlaying = playingPresetId == preset.id
                  val (presetIcon, presetAccent) = voicePresetVectorMeta(preset.id)
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(16.dp))
                      .background(if (isSelected) Color(0xFF132035) else Color(0xFF070B13))
                      .border(
                        width = 1.dp,
                        color = if (isSelected) Color(0xFF38BDF8).copy(alpha = 0.7f) else Color(0xFF1A2538),
                        shape = RoundedCornerShape(16.dp)
                      )
                      .clickable {
                        if (preset.id != selectedVoicePresetId) {
                          pendingConfirmPreset = preset
                        }
                      }
                      .padding(horizontal = 12.dp, vertical = 10.dp)
                      .testTag("voice_preset_${preset.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Row(
                      modifier = Modifier.weight(1f),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Box(
                        modifier = Modifier
                          .size(36.dp)
                          .clip(CircleShape)
                          .background(
                            presetAccent.copy(alpha = if (isSelected) 0.22f else 0.12f)
                          )
                          .border(
                            width = 1.dp,
                            color = presetAccent.copy(alpha = if (isSelected) 0.55f else 0.28f),
                            shape = CircleShape
                          ),
                        contentAlignment = Alignment.Center
                      ) {
                        Icon(
                          imageVector = presetIcon,
                          contentDescription = null,
                          tint = presetAccent,
                          modifier = Modifier.size(18.dp)
                        )
                      }
                      Spacer(modifier = Modifier.width(10.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                          Text(
                            text = preset.label,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color(0xFFF8FAFC) else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                          )
                          if (isSelected) {
                            Row(
                              modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF38BDF8).copy(alpha = 0.18f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                              Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(11.dp)
                              )
                              Text(
                                text = "ACTIVE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF38BDF8)
                              )
                            }
                          }
                        }
                        Text(
                          text = preset.description,
                          fontSize = 11.sp,
                          color = TextSecondary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                      modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                          if (isPlaying) Color(0xFFEF4444).copy(alpha = 0.2f)
                          else Color(0xFF162236)
                        )
                        .border(
                          1.dp,
                          if (isPlaying) Color(0xFFEF4444).copy(alpha = 0.7f) else Color(0xFF283A57),
                          CircleShape
                        )
                        .clickable {
                          if (isPlaying) {
                            stopPersonaPreview()
                          } else if (!personaTtsRequested || personaTts == null || !isPersonaTtsReady) {
                            pendingPreviewPresetId = preset.id
                            personaTtsRequested = true
                          } else {
                            val textToSpeak = customTestText.trim().ifBlank { preset.defaultSampleText }
                            val needsBengali = AutomationManager.containsBengali(textToSpeak)
                            if (needsBengali &&
                              !AutomationManager.isBengaliTtsAvailable(personaTts) &&
                              !triedPersonaGoogleFallback &&
                              AutomationManager.hasGoogleTtsEngine(appContext)
                            ) {
                              triedPersonaGoogleFallback = true
                              pendingPreviewPresetId = preset.id
                              try {
                                personaTts?.shutdown()
                              } catch (_: Exception) {}
                              try {
                                var googleEngine: TextToSpeech? = null
                                googleEngine = TextToSpeech(appContext, { gStatus ->
                                  if (gStatus == TextToSpeech.SUCCESS) {
                                    isPersonaTtsReady = true
                                    personaTts = googleEngine
                                    AutomationManager.configureAlarmTtsAttributes(googleEngine)
                                    attachPersonaTtsListener(googleEngine)
                                    val queued = pendingPreviewPresetId
                                    if (queued != null) {
                                      pendingPreviewPresetId = null
                                      speakVoicePresetSample(googleEngine, AutomationManager.getVoicePreset(queued))
                                    }
                                  }
                                }, "com.google.android.tts")
                                personaTts = googleEngine
                              } catch (_: Exception) {}
                            } else {
                              speakVoicePresetSample(personaTts, preset)
                            }
                          }
                        }
                        .testTag("voice_preset_preview_${preset.id}"),
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(
                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Stop preview" else "Preview ${preset.label}",
                        tint = if (isPlaying) Color(0xFFFCA5A5) else Color(0xFF38BDF8),
                        modifier = Modifier.size(18.dp)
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

    pendingConfirmPreset?.let { presetToConfirm ->
      AlertDialog(
        onDismissRequest = { pendingConfirmPreset = null },
        modifier = Modifier.testTag("voice_confirm_dialog"),
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color(0xFFF8FAFC),
        textContentColor = Color(0xFFCBD5E1),
        title = {
          Text(
            text = "Confirm Voice Persona?",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp
          )
        },
        text = {
          Text(
            text = "Set “${presetToConfirm.label}” as the active voice for all routine alerts and previews (Bengali & English)?",
            fontSize = 13.5.sp,
            lineHeight = 19.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              onSelectVoicePreset(presetToConfirm.id)
              pendingConfirmPreset = null
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = Color(0xFF06B6D4),
              contentColor = Color(0xFF030712)
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("voice_confirm_apply_button")
          ) {
            Text(
              text = "Confirm & Apply",
              fontWeight = FontWeight.Bold
            )
          }
        },
        dismissButton = {
          TextButton(
            onClick = { pendingConfirmPreset = null },
            modifier = Modifier.testTag("voice_confirm_cancel_button")
          ) {
            Text(
              text = "Cancel",
              color = Color(0xFF94A3B8),
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      )
    }

    // ==============================================================
    // 3. PRESERVED TRASH BIN NAVIGATION CARD
    // ==============================================================
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .border(BorderStroke(1.dp, Color(0xFF1F2637)), RoundedCornerShape(22.dp))
        .clickable { onOpenTrashBin() }
        .testTag("settings_trash_bin_card"),
      color = Color(0xFF121620)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(DangerRed.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Delete,
              contentDescription = null,
              tint = DangerRed,
              modifier = Modifier.size(22.dp)
            )
          }
          Spacer(modifier = Modifier.width(14.dp))
          Column {
            Text(
              text = "Trash Bin & Recovery",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextPrimary
            )
            Text(
              text = if (deletedCount > 0) "$deletedCount deleted task(s) • Auto-purged after 30d" else "No deleted tasks • Auto-purges after 30d",
              fontSize = 11.sp,
              color = if (deletedCount > 0) WarningAmber else TextSecondary
            )
          }
        }

        Icon(
          imageVector = Icons.Default.ChevronRight,
          contentDescription = null,
          tint = TextSecondary
        )
      }
    }

    Spacer(modifier = Modifier.height(20.dp))

    // ==============================================================
    // 5. ROUTINE TASKS OVERVIEW (Deep Day/Type/Category Filter List)
    // ==============================================================
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("routine_tasks_overview_section")
    ) {
      LaunchedEffect(selectedOverviewDay, selectedOverviewType) {
        overviewListScrollState.scrollTo(0)
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 4.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Routine Tasks Overview",
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.8.sp,
          color = Color(0xFFA5B4FC),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp)
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
        Box {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF161B26),
            border = BorderStroke(1.dp, Color(0xFF283548)),
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .clickable { overviewDayDropdownExpanded = true }
              .testTag("overview_day_filter_button")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = selectedOverviewDay?.shortName ?: "All Days",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF7DD3FC)
              )
              Spacer(modifier = Modifier.width(2.dp))
              Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select Day",
                tint = Color(0xFF7DD3FC),
                modifier = Modifier.size(15.dp)
              )
            }
          }

          DropdownMenu(
            expanded = overviewDayDropdownExpanded,
            onDismissRequest = { overviewDayDropdownExpanded = false },
            modifier = Modifier.background(Color(0xFF121620))
          ) {
            DropdownMenuItem(
              text = {
                Text(
                  text = "All Days",
                  color = if (selectedOverviewDay == null) Color(0xFF38BDF8) else TextPrimary,
                  fontWeight = if (selectedOverviewDay == null) FontWeight.Bold else FontWeight.Normal,
                  fontSize = 13.sp
                )
              },
              onClick = {
                selectedOverviewDay = null
                overviewDayDropdownExpanded = false
              }
            )
            RoutineDay.entries.forEach { day ->
              DropdownMenuItem(
                text = {
                  Text(
                    text = day.fullName,
                    color = if (day == selectedOverviewDay) Color(0xFF38BDF8) else TextPrimary,
                    fontWeight = if (day == selectedOverviewDay) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 13.sp
                  )
                },
                onClick = {
                  selectedOverviewDay = day
                  overviewDayDropdownExpanded = false
                }
              )
            }
          }
        }
        }
      }

      // Single Clean Horizontal Filter Bar (only render categories with count > 0)
      if (dayResolvedOverviewTasks.isNotEmpty()) {
        val typeFilterItems = buildList {
          add("all" to "All (${dayResolvedOverviewTasks.size})")
          if (anchorsCount > 0) add("anchors" to "Anchors ($anchorsCount)")
          if (dynamicCount > 0) add("dynamic" to "Dynamic ($dynamicCount)")
          if (remindersCount > 0) add("reminders" to "🔔 Reminders ($remindersCount)")
          if (overviewTwinsCount > 0) add("twins" to "Twins ($overviewTwinsCount)")
          if (overviewPausedCount > 0) add("paused" to "Paused ($overviewPausedCount)")
        }
        LazyRow(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .testTag("overview_type_filter_row"),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(typeFilterItems, key = { it.first }) { (typeId, label) ->
            val isTypeSel = selectedOverviewType == typeId
            Surface(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .border(
                  BorderStroke(1.dp, if (isTypeSel) Color(0xFF6366F1) else Color(0xFF1F2637)),
                  RoundedCornerShape(12.dp)
                )
                .clickable { selectedOverviewType = typeId }
                .testTag("overview_type_$typeId"),
              color = if (isTypeSel) Color(0xFF6366F1).copy(alpha = 0.2f) else Color(0xFF161B26),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (isTypeSel) FontWeight.Bold else FontWeight.Medium,
                color = if (isTypeSel) Color(0xFFA5B4FC) else Color(0xFF94A3B8),
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
              )
            }
          }
        }
      }

      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .border(BorderStroke(1.dp, Color(0xFF1F2637)), RoundedCornerShape(22.dp))
          .testTag("routine_tasks_overview_card"),
        color = Color(0xFF121620)
      ) {
        if (dayResolvedOverviewTasks.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (selectedOverviewDay == null) {
                "No active routine tasks in your routine"
              } else {
                "No active routine tasks scheduled for ${selectedOverviewDay!!.fullName}"
              },
              fontSize = 13.sp,
              color = TextTertiary
            )
          }
        } else if (filteredOverviewTasks.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "No tasks found in this filter.",
              fontSize = 13.sp,
              color = TextTertiary
            )
          }
        } else {
          NestedScrollListBox(
            scrollState = overviewListScrollState,
            maxHeight = 600.dp,
            isExpanded = false,
            scrimColor = Color(0xFF121620),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              filteredOverviewTasks.forEachIndexed { index, task ->
              key("${task.id}_$index") {
                val domainStyle = RoutineDomainPalette.forTask(task)
                val isPaused = task.isCurrentlyPaused(dayEvalMillis)
                val isSlot1 = task.slotNumber == 1
                val isAnchorTask = task.slotNumber != null ||
                  task.type == TaskType.ANCHOR_STANDARD ||
                  task.type == TaskType.ANCHOR_ELASTIC
                val overviewDurationText = when {
                  task.durationMinutes <= 0 -> "0m Reminder"
                  task.durationMinutes >= 60 -> RoutineTask.formatLiveProgressDuration(task.durationMinutes)
                  else -> task.formattedDuration
                }
                val showFriBadge = selectedOverviewDay == null &&
                  task.slotNumber == 3 &&
                  task.fridayStartTimeMinute != null
                val showAutoDelBadge = task.durationMinutes <= 0 && task.isAutoDeleteEnabled

                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("overview_task_row_${task.id}")
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                  verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                  // Line 1: Tabular cyan start time + full-width title + compact Edit & Pause/Resume buttons
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = task.formattedStartTime,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFF67E8F9),
                      style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                      text = task.title,
                      fontSize = 14.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFFF8FAFC),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f)
                    )

                    if (onEditTask != null) {
                      Spacer(modifier = Modifier.width(8.dp))
                      Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B).copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier
                          .size(32.dp)
                          .clickable { onEditTask(task) }
                          .testTag("overview_task_edit_${task.id}")
                      ) {
                        Box(
                          modifier = Modifier.fillMaxSize(),
                          contentAlignment = Alignment.Center
                        ) {
                          Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit ${task.title}",
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(16.dp)
                          )
                        }
                      }
                    }

                    if (!isSlot1) {
                      Spacer(modifier = Modifier.width(6.dp))
                      if (isPaused) {
                        Surface(
                          shape = RoundedCornerShape(10.dp),
                          color = Color(0xFFF59E0B).copy(alpha = 0.18f),
                          border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
                          modifier = Modifier
                            .height(32.dp)
                            .testTag("overview_task_resume_${task.id}")
                            .clickable {
                              onResumeTask(task.id, isAnchorTask, task.slotNumber)
                            }
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                          ) {
                            Icon(
                              imageVector = Icons.Default.Pause,
                              contentDescription = null,
                              tint = Color(0xFFFBBF24),
                              modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                              text = "Resume",
                              fontSize = 11.sp,
                              fontWeight = FontWeight.Bold,
                              color = Color(0xFFFBBF24)
                            )
                          }
                        }
                      } else {
                        Surface(
                          shape = RoundedCornerShape(10.dp),
                          color = Color(0xFF1E293B).copy(alpha = 0.7f),
                          border = BorderStroke(1.dp, Color(0xFF334155)),
                          modifier = Modifier
                            .size(32.dp)
                            .testTag("overview_task_pause_${task.id}")
                            .clickable {
                              taskToPause = task
                              pauseMode = PauseOption.TODAY_ONLY
                              pauseDaysInput = "3"
                            }
                        ) {
                          Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                          ) {
                            Icon(
                              imageVector = Icons.Default.Pause,
                              contentDescription = "Pause ${task.title}",
                              tint = Color(0xFFFBBF24),
                              modifier = Modifier.size(16.dp)
                            )
                          }
                        }
                      }
                    }
                  }

                  // Line 2: Duration + compact role/category pill + optional Fri / Auto-Del / Paused status pills
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Text(
                      text = overviewDurationText,
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = if (task.durationMinutes <= 0) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                    )

                    Surface(
                      shape = CircleShape,
                      color = domainStyle.containerColor(false)
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Icon(
                          imageVector = domainStyle.vectorIcon,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                          text = domainStyle.analyticsName,
                          fontSize = 10.5.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = Color.White,
                          maxLines = 1
                        )
                      }
                    }

                    if (showFriBadge) {
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF06B6D4).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.35f))
                      ) {
                        Text(
                          text = "Fri: ${RoutineTask.formatTime(task.fridayStartTimeMinute!!)}",
                          fontSize = 10.5.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = Color(0xFF67E8F9),
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                      }
                    }

                    if (showAutoDelBadge) {
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f))
                      ) {
                        Text(
                          text = "⏳ Auto-Del ${task.autoDeleteDays}d",
                          fontSize = 10.5.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = Color(0xFFFCD34D),
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                      }
                    }

                    if (isPaused) {
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f))
                      ) {
                        Text(
                          text = "Paused",
                          fontSize = 10.5.sp,
                          fontWeight = FontWeight.Bold,
                          color = Color(0xFFFBBF24),
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                      }
                    }
                  }
                }

                if (index < filteredOverviewTasks.lastIndex) {
                  HorizontalDivider(
                    color = Color(0xFF1F2637),
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                  )
                }
              }
            }
            }
          }
        }
      }
    }

    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .border(BorderStroke(1.dp, DangerRed.copy(alpha = 0.24f)), RoundedCornerShape(22.dp))
        .testTag("delete_backup_card"),
      color = Color(0xFF121620),
      shape = RoundedCornerShape(22.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(DangerRed.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = null,
            tint = DangerRed,
            modifier = Modifier.size(20.dp)
          )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Delete Backup",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
          )
          Text(
            text = "Removes stored backup only • Keeps routines",
            fontSize = 11.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Surface(
          onClick = { showDeleteBackupDialog = true },
          shape = CircleShape,
          color = DangerRed.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f)),
          modifier = Modifier
            .heightIn(min = 36.dp)
            .testTag("delete_backup_button")
        ) {
          Text(
            text = "Delete",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFCA5A5),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
          )
        }
      }
    }
  }

  // Task Pause Configuration Bottom Sheet
  if (taskToPause != null) {
    val currentTask = taskToPause!!
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { taskToPause = null },
      sheetState = sheetState,
      sheetGesturesEnabled = false,
      dragHandle = null,
      containerColor = Color(0xFF121620),
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 20.dp)
          .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
              text = "Pause Task",
              fontSize = 18.sp,
              fontWeight = FontWeight.Black,
              color = Color.White
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = currentTask.title,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              color = Color(0xFFA5B4FC),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          IconButton(
            onClick = { taskToPause = null },
            modifier = Modifier.size(32.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Close",
              tint = Color(0xFF94A3B8)
            )
          }
        }

        HorizontalDivider(color = Color(0xFF1F2637), thickness = 1.dp)

        // Option 1: Pause for Today Only
        val isToday = pauseMode == PauseOption.TODAY_ONLY
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
              BorderStroke(1.dp, if (isToday) Color(0xFFF59E0B) else Color(0xFF1F2637)),
              RoundedCornerShape(14.dp)
            )
            .clickable { pauseMode = PauseOption.TODAY_ONLY },
          color = if (isToday) Color(0xFFF59E0B).copy(alpha = 0.12f) else Color(0xFF161B26),
          shape = RoundedCornerShape(14.dp)
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            RadioButton(
              selected = isToday,
              onClick = { pauseMode = PauseOption.TODAY_ONLY },
              colors = RadioButtonDefaults.colors(
                selectedColor = Color(0xFFF59E0B),
                unselectedColor = Color(0xFF64748B)
              )
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Pause for Today Only",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
              Text(
                text = "Resumes automatically tomorrow at 00:00",
                fontSize = 11.sp,
                color = Color(0xFF94A3B8)
              )
            }
          }
        }

        // Option 2: Pause for N Days
        val isNDays = pauseMode == PauseOption.N_DAYS
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
              BorderStroke(1.dp, if (isNDays) Color(0xFFF59E0B) else Color(0xFF1F2637)),
              RoundedCornerShape(14.dp)
            )
            .clickable { pauseMode = PauseOption.N_DAYS },
          color = if (isNDays) Color(0xFFF59E0B).copy(alpha = 0.12f) else Color(0xFF161B26),
          shape = RoundedCornerShape(14.dp)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically
            ) {
              RadioButton(
                selected = isNDays,
                onClick = { pauseMode = PauseOption.N_DAYS },
                colors = RadioButtonDefaults.colors(
                  selectedColor = Color(0xFFF59E0B),
                  unselectedColor = Color(0xFF64748B)
                )
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "Pause for N Days",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White
                )
                Text(
                  text = "Put on vacation hold for custom number of days",
                  fontSize = 11.sp,
                  color = Color(0xFF94A3B8)
                )
              }
            }
            if (isNDays) {
              Spacer(modifier = Modifier.height(10.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 36.dp)
              ) {
                Text(
                  text = "Days to pause:",
                  fontSize = 12.sp,
                  color = Color(0xFFCBD5E1)
                )
                Spacer(modifier = Modifier.width(10.dp))
                BasicTextField(
                  value = pauseDaysInput,
                  onValueChange = { newVal ->
                    val filtered = newVal.filter { it.isDigit() }
                    if (filtered.length <= 2) {
                      pauseDaysInput = filtered
                    }
                  },
                  textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                  ),
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  singleLine = true,
                  modifier = Modifier
                    .width(60.dp)
                    .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                )
              }
            }
          }
        }

        // Option 3: Pause Indefinitely
        val isIndefinite = pauseMode == PauseOption.INDEFINITELY
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
              BorderStroke(1.dp, if (isIndefinite) Color(0xFFF59E0B) else Color(0xFF1F2637)),
              RoundedCornerShape(14.dp)
            )
            .clickable { pauseMode = PauseOption.INDEFINITELY },
          color = if (isIndefinite) Color(0xFFF59E0B).copy(alpha = 0.12f) else Color(0xFF161B26),
          shape = RoundedCornerShape(14.dp)
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            RadioButton(
              selected = isIndefinite,
              onClick = { pauseMode = PauseOption.INDEFINITELY },
              colors = RadioButtonDefaults.colors(
                selectedColor = Color(0xFFF59E0B),
                unselectedColor = Color(0xFF64748B)
              )
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Pause Indefinitely",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
              Text(
                text = "Remains paused until you manually resume it",
                fontSize = 11.sp,
                color = Color(0xFF94A3B8)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Action Buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          OutlinedButton(
            onClick = { taskToPause = null },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0xFF334155))
          ) {
            Text("Cancel", color = Color(0xFF94A3B8))
          }
          Button(
            onClick = {
              val days = if (pauseMode == PauseOption.N_DAYS) {
                pauseDaysInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
              } else null
              val isAnchorTask = currentTask.slotNumber != null || currentTask.type == TaskType.ANCHOR_STANDARD || currentTask.type == TaskType.ANCHOR_ELASTIC
              onPauseTask(
                currentTask.id,
                isAnchorTask,
                currentTask.slotNumber,
                days,
                pauseMode == PauseOption.TODAY_ONLY,
                pauseMode == PauseOption.INDEFINITELY
              )
              taskToPause = null
            },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
          ) {
            Text("Pause Task", color = Color(0xFF0F172A), fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }

  if (showRatingCatchUpSheet) {
    RatingCatchUpBottomSheet(
      occurrences = completedOccurrences7d,
      taskRatingHistory = taskRatingHistory,
      onRateOccurrence = { occ, pct ->
        onRateOccurrence?.invoke(occ, pct)
      },
      onDismiss = { showRatingCatchUpSheet = false }
    )
  }

  if (hasPendingEdits) {
    Box(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(top = 10.dp, end = 20.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.92f),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.35f)),
        shadowElevation = 8.dp,
        modifier = Modifier.testTag("pending_edits_header_controls")
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(0.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
          if (hasSmartAutoPlaceCandidate && onSmartAutoPlace != null) {
            IconButton(
              onClick = { onSmartAutoPlace {} },
              modifier = Modifier
                .size(48.dp)
                .testTag("pending_smart_auto_place_button")
            ) {
              Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "Smart Auto-Place Alternative",
                tint = WarningAmber
              )
            }
          }
          IconButton(
            onClick = { showImpactDialog = true },
            modifier = Modifier
              .size(48.dp)
              .testTag("pending_impact_history_button")
          ) {
            Icon(
              imageVector = Icons.Default.History,
              contentDescription = "Review Schedule Impact",
              tint = CyanAccent
            )
          }
          IconButton(
            onClick = { onCommitPendingEdits?.invoke() },
            modifier = Modifier
              .size(48.dp)
              .testTag("pending_commit_button")
          ) {
            Icon(
              imageVector = Icons.Default.Check,
              contentDescription = "Commit Schedule Edits",
              tint = SuccessGreen
            )
          }
          IconButton(
            onClick = { onDiscardPendingEdits?.invoke() },
            modifier = Modifier
              .size(48.dp)
              .testTag("pending_discard_button")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Discard Schedule Edits",
              tint = DangerRed
            )
          }
        }
      }
    }
  }
  } // End root Box

  if (showImpactDialog) {
    AlertDialog(
      onDismissRequest = { showImpactDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.History,
            contentDescription = null,
            tint = CyanAccent,
            modifier = Modifier.size(22.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Schedule Impact Preview",
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            fontSize = 18.sp
          )
        }
      },
      text = {
        if (pendingImpactDiff.isEmpty()) {
          Text(
            text = "No cascading timeline shifts detected.",
            color = TextSecondary,
            fontSize = 13.sp
          )
        } else {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 320.dp)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            for (impact in pendingImpactDiff) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(1.dp, OneUiBorder)
              ) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                  Text(
                    text = impact.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  val impactStatusColor = when {
                    impact.statusChange.startsWith("Deleted") -> DangerRed
                    impact.statusChange.startsWith("Moved Day:") ||
                      impact.statusChange.startsWith("Absorbed Twin") -> Color(0xFF38BDF8)
                    impact.newStartMinute == null -> WarningAmber
                    else -> CyanAccent
                  }
                  Text(
                    text = impact.statusChange,
                    color = impactStatusColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showImpactDialog = false
            onCommitPendingEdits?.invoke()
          },
          colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.Black),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("impact_dialog_apply_button")
        ) {
          Text("Apply", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showImpactDialog = false },
          modifier = Modifier.testTag("impact_dialog_close_button")
        ) {
          Text("Close", color = TextSecondary)
        }
      },
      containerColor = OneUiSurfaceElevated,
      shape = RoundedCornerShape(24.dp),
      modifier = Modifier.testTag("schedule_impact_dialog")
    )
  }

  if (showDeleteBackupDialog) {
    var remainingSeconds by remember { mutableIntStateOf(5) }
    var clearCacheAndData by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
      while (remainingSeconds > 0) {
        kotlinx.coroutines.delay(1000L)
        remainingSeconds -= 1
      }
    }

    AlertDialog(
      onDismissRequest = { showDeleteBackupDialog = false },
      modifier = Modifier.testTag("delete_backup_confirm_dialog"),
      containerColor = OneUiSurfaceElevated,
      shape = RoundedCornerShape(24.dp),
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = null,
            tint = DangerRed,
            modifier = Modifier.size(22.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Delete Backup?",
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            fontSize = 18.sp
          )
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "Removes your saved Documents backup file, private vault mirror, and folder link. Chronos will not auto-rebackup unless you choose a folder again.",
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0xFF0F172A))
              .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
              .clickable { clearCacheAndData = !clearCacheAndData }
              .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Checkbox(
              checked = clearCacheAndData,
              onCheckedChange = { clearCacheAndData = it },
              colors = CheckboxDefaults.colors(
                checkedColor = DangerRed,
                uncheckedColor = TextSecondary,
                checkmarkColor = Color.White
              ),
              modifier = Modifier.testTag("delete_backup_clear_cache_checkbox")
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Also clear app cache & local data",
              color = TextPrimary,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteBackupDialog = false
            onDeleteBackup(clearCacheAndData)
          },
          enabled = remainingSeconds == 0,
          colors = ButtonDefaults.buttonColors(
            containerColor = DangerRed,
            contentColor = Color.White,
            disabledContainerColor = Color(0xFF334155),
            disabledContentColor = Color(0xFF94A3B8)
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("delete_backup_confirm_button")
        ) {
          Text(
            text = if (remainingSeconds > 0) "Delete (${remainingSeconds}s)" else "Confirm Delete",
            fontWeight = FontWeight.Bold
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showDeleteBackupDialog = false },
          modifier = Modifier.testTag("delete_backup_close_button")
        ) {
          Text("Close", color = TextSecondary)
        }
      }
    )
  }
}

private fun voicePresetVectorMeta(presetId: String): Pair<ImageVector, Color> = when (presetId) {
  "natural_female" -> Icons.Filled.RecordVoiceOver to Color(0xFF38BDF8)
  "calm_female" -> Icons.Filled.Bedtime to Color(0xFF818CF8)
  "sweet_melodic_female" -> Icons.Filled.AutoAwesome to Color(0xFFF472B6)
  "executive_female" -> Icons.Filled.WorkOutline to Color(0xFF2DD4BF)
  "night_sanctuary_female" -> Icons.Filled.NightsStay to Color(0xFFA78BFA)
  "teen_girl" -> Icons.Filled.GraphicEq to Color(0xFFEC4899)
  "cheerful_kid_girl" -> Icons.Filled.Favorite to Color(0xFFFB7185)
  "teen_boy" -> Icons.Filled.Bolt to Color(0xFF22D3EE)
  "deep_male" -> Icons.Filled.Mic to Color(0xFF60A5FA)
  "crisp_male" -> Icons.Filled.SupportAgent to Color(0xFF34D399)
  "mentor_male" -> Icons.AutoMirrored.Filled.MenuBook to Color(0xFFFBBF24)
  else -> Icons.Filled.Headset to Color(0xFF94A3B8)
}

@Composable
private fun NestedScrollListBox(
  scrollState: ScrollState,
  maxHeight: Dp,
  isExpanded: Boolean,
  scrimColor: Color,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit
) {
  Box(
    modifier = modifier.let {
      if (!isExpanded) it.heightIn(max = maxHeight) else it
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .let { if (!isExpanded) it.verticalScroll(scrollState) else it }
        .padding(end = if (!isExpanded && scrollState.maxValue > 0) 6.dp else 0.dp),
      content = content
    )

    if (!isExpanded && scrollState.canScrollBackward) {
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .fillMaxWidth()
          .height(14.dp)
          .background(Brush.verticalGradient(listOf(scrimColor, Color.Transparent)))
      )
    }
    if (!isExpanded && scrollState.canScrollForward) {
      Box(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .height(14.dp)
          .background(Brush.verticalGradient(listOf(Color.Transparent, scrimColor)))
      )
    }
    if (!isExpanded && scrollState.maxValue > 0) {
      Canvas(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .width(2.dp)
          .fillMaxHeight()
          .padding(vertical = 6.dp)
      ) {
        val trackHeight = size.height
        if (trackHeight > 0f) {
          val maxScroll = scrollState.maxValue.toFloat().coerceAtLeast(1f)
          val ratio = (trackHeight / (trackHeight + maxScroll)).coerceIn(0.18f, 0.85f)
          val thumbHeight = (trackHeight * ratio).coerceAtLeast(18f)
          val scrollFraction = (scrollState.value.toFloat() / maxScroll).coerceIn(0f, 1f)
          val thumbTop = (trackHeight - thumbHeight) * scrollFraction
          drawRoundRect(
            color = Color(0xFF94A3B8).copy(alpha = 0.26f),
            topLeft = Offset(0f, thumbTop),
            size = Size(size.width, thumbHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
          )
        }
      }
    }
  }
}
