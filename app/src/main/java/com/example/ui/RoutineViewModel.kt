package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupConflictState
import com.example.data.BackupSyncState
import com.example.data.BackupVaultStatus
import com.example.data.RoutineRepository
import com.example.engine.CompactionOutcome
import com.example.engine.ScheduleImpactItem
import com.example.engine.ScheduleResult
import com.example.engine.SchedulerEngine
import com.example.engine.SmartAutoPlaceProposal
import com.example.engine.VerticalDropTarget
import com.example.model.CompletedTaskOccurrence
import com.example.model.RATING_CATCHUP_WINDOW_MILLIS
import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskRatingRecord
import com.example.model.TaskType
import com.example.model.WorkloadTier
import com.example.model.computeCompletedTaskEndMillis
import com.example.model.currentLocalDateIso
import com.example.model.localDateIsoFromMillis
import com.example.service.ActiveAutomationState
import com.example.service.AutomationManager
import com.example.service.RoutineAutomationService
import com.example.ui.components.FluidTwinSaveRequest
import com.example.ui.components.taskRatingCacheKey
import com.example.ui.screens.AnalyticsCategory
import com.example.ui.screens.AnalyticsTimeRange
import com.example.ui.screens.resolveOccurrenceCategory
import com.example.ui.screens.resolveRecordCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@androidx.compose.runtime.Immutable
data class AnalyticsSessionEntry(
  val taskId: String,
  val taskTitle: String,
  val dateKey: String,
  val taskStartMillis: Long,
  val taskEndMillis: Long,
  val scheduledMinutes: Int,
  val earnedMinutesExact: Double,
  val ratingPct: Int?
)

@androidx.compose.runtime.Immutable
data class AnalyticsTaskSummary(
  val taskId: String,
  val taskTitle: String,
  val totalScheduledMinutes: Int,
  val totalEarnedMinutesExact: Double,
  val avgRatingPct: Int?,
  val sessionsCount: Int,
  val isDeletedTask: Boolean,
  val dateRecords: List<AnalyticsSessionEntry>
)

@androidx.compose.runtime.Immutable
data class CategoryAnalyticsItem(
  val category: AnalyticsCategory,
  val totalMinutes: Int,
  val percentage: Float,
  val sessionsCount: Int,
  val ratedCount: Int,
  val avgRating: Int?,
  val scheduledMinutes: Int = totalMinutes,
  val earnedMinutesExact: Double = totalMinutes.toDouble(),
  val sessions: List<AnalyticsSessionEntry> = emptyList(),
  val taskSummaries: List<AnalyticsTaskSummary> = emptyList()
)

@androidx.compose.runtime.Immutable
data class MonthlyProgressPoint(
  val label: String,
  val totalMinutes: Int,
  val sessionsCount: Int,
  val avgRating: Int?,
  val scheduledMinutes: Int = totalMinutes,
  val earnedMinutesExact: Double = totalMinutes.toDouble()
)

@androidx.compose.runtime.Immutable
data class RangeAnalyticsSummary(
  val range: AnalyticsTimeRange,
  val totalLoggedMinutes: Int = 0,
  val totalSessionsCount: Int = 0,
  val ratedSessionsCount: Int = 0,
  val avgFocusRating: Int? = null,
  val trendDeltaPct: Int? = null,
  val consistencyPct: Int = 0,
  val categoryItems: List<CategoryAnalyticsItem> = emptyList(),
  val topCategory: CategoryAnalyticsItem? = null,
  val focusNeededCategory: CategoryAnalyticsItem? = null,
  val monthlyTrajectory: List<MonthlyProgressPoint> = emptyList(),
  val scheduledMinutes: Int = totalLoggedMinutes,
  val earnedMinutesExact: Double = totalLoggedMinutes.toDouble()
)

private data class UnifiedAnalyticsSession(
  val key: String,
  val taskId: String,
  val taskTitle: String,
  val category: AnalyticsCategory,
  val scheduledMinutes: Int,
  val earnedMinutesExact: Double,
  val dateKey: String,
  val ratingPct: Int?,
  val taskStartMillis: Long,
  val taskEndMillis: Long
)

fun computeAnalyticsSummaries(
  ratingHistory: List<TaskRatingRecord>,
  occurrences90d: List<CompletedTaskOccurrence>,
  baselineMillis: Long,
  nowMillis: Long = System.currentTimeMillis(),
  activeTaskIds: Set<String> = emptySet()
): Map<AnalyticsTimeRange, RangeAnalyticsSummary> {
  val dayMillis = 86_400_000L
  val monthFormatter = SimpleDateFormat("MMM", Locale.US)

  fun buildSummary(range: AnalyticsTimeRange, windowDays: Long): RangeAnalyticsSummary {
    val cutoff = nowMillis - windowDays * dayMillis
    val occInWindow = occurrences90d.filter { it.taskEndMillis >= cutoff }
    val ratingsInWindow = ratingHistory.filter { it.timestamp >= cutoff }

    val ratingsByKey = HashMap<String, TaskRatingRecord>(ratingsInWindow.size * 2)
    for (r in ratingsInWindow) {
      val k = "${r.taskId}_${r.dateKey}"
      val existing = ratingsByKey[k]
      if (existing == null || r.ratedAtMillis >= existing.ratedAtMillis) {
        ratingsByKey[k] = r
      }
    }

    val sessions = ArrayList<UnifiedAnalyticsSession>(occInWindow.size + ratingsInWindow.size)
    val seenKeys = HashSet<String>(occInWindow.size * 2)
    for (occ in occInWindow) {
      val k = occ.occurrenceKey
      seenKeys.add(k)
      val schedMins = occ.durationMinutes.coerceAtLeast(0)
      val rPct = ratingsByKey[k]?.ratingPct
      val earnedExact = if (rPct != null) {
        schedMins.toDouble() * (rPct.coerceIn(0, 100) / 100.0)
      } else {
        0.0
      }
      sessions.add(
        UnifiedAnalyticsSession(
          key = k,
          taskId = occ.taskId,
          taskTitle = occ.taskTitle,
          category = resolveOccurrenceCategory(occ),
          scheduledMinutes = schedMins,
          earnedMinutesExact = earnedExact,
          dateKey = occ.dateKey,
          ratingPct = rPct,
          taskStartMillis = occ.taskStartMillis,
          taskEndMillis = occ.taskEndMillis
        )
      )
    }
    for (r in ratingsInWindow) {
      val k = "${r.taskId}_${r.dateKey}"
      if (seenKeys.add(k)) {
        val schedMins = r.durationMinutes.coerceAtLeast(0)
        val rPct = r.ratingPct.coerceIn(0, 100)
        val earnedExact = schedMins.toDouble() * (rPct / 100.0)
        val endMs = if (r.taskEndMillis > 0L) r.taskEndMillis else r.timestamp
        val startMs = (endMs - schedMins * 60_000L).coerceAtMost(endMs)
        sessions.add(
          UnifiedAnalyticsSession(
            key = k,
            taskId = r.taskId,
            taskTitle = r.taskTitle,
            category = resolveRecordCategory(r),
            scheduledMinutes = schedMins,
            earnedMinutesExact = earnedExact,
            dateKey = r.dateKey,
            ratingPct = rPct,
            taskStartMillis = startMs,
            taskEndMillis = endMs
          )
        )
      }
    }

    val totalSessionsCount = sessions.size
    val totalScheduledMinutes = sessions.sumOf { it.scheduledMinutes }
    val totalEarnedExact = sessions.sumOf { it.earnedMinutesExact }
    val totalEarnedRounded = totalEarnedExact.roundToInt()
    val ratedValues = sessions.mapNotNull { it.ratingPct }
    val ratedSessionsCount = ratedValues.size
    val avgFocusRating = if (ratedValues.isNotEmpty()) {
      ratedValues.average().roundToInt()
    } else null

    val trendDeltaPct: Int? = when (range) {
      AnalyticsTimeRange.DAY -> null
      AnalyticsTimeRange.WEEK -> {
        val prevRatings = ratingHistory.filter {
          it.timestamp >= nowMillis - 14L * dayMillis && it.timestamp < cutoff
        }
        if (avgFocusRating != null && prevRatings.isNotEmpty()) {
          avgFocusRating - prevRatings.map { it.ratingPct }.average().roundToInt()
        } else null
      }
      AnalyticsTimeRange.MONTH -> {
        val prevRatings = ratingHistory.filter {
          it.timestamp >= nowMillis - 60L * dayMillis && it.timestamp < cutoff
        }
        if (avgFocusRating != null && prevRatings.isNotEmpty()) {
          avgFocusRating - prevRatings.map { it.ratingPct }.average().roundToInt()
        } else null
      }
      AnalyticsTimeRange.THREE_MONTHS -> {
        val midpoint = nowMillis - 45L * dayMillis
        val recentHalf = ratingsInWindow.filter { it.timestamp >= midpoint }
        val earlierHalf = ratingsInWindow.filter { it.timestamp < midpoint }
        if (recentHalf.isNotEmpty() && earlierHalf.isNotEmpty()) {
          recentHalf.map { it.ratingPct }.average().roundToInt() -
            earlierHalf.map { it.ratingPct }.average().roundToInt()
        } else null
      }
    }

    val activeDaysCount = sessions.map { it.dateKey }.distinct().size
    val daysSinceBaseline = (((nowMillis - baselineMillis).coerceAtLeast(0L)) / dayMillis).toInt() + 1
    val denomDays = minOf(windowDays.toInt(), daysSinceBaseline.coerceAtLeast(1))
    val consistencyPct = if (activeDaysCount == 0) 0 else {
      ((activeDaysCount.toFloat() / denomDays.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    val grouped = sessions.groupBy { it.category.id }
    val categoryItems = grouped.values.mapNotNull { group ->
      val cat = group.firstOrNull()?.category ?: return@mapNotNull null
      val catSched = group.sumOf { it.scheduledMinutes }
      val catEarnedExact = group.sumOf { it.earnedMinutesExact }
      val catEarnedRounded = catEarnedExact.roundToInt()
      val pct = when {
        totalEarnedExact > 0.0 -> ((catEarnedExact / totalEarnedExact) * 100.0).toFloat()
        else -> 0f
      }
      val catRatings = group.mapNotNull { it.ratingPct }
      val sessionEntries = group
        .sortedByDescending { it.taskEndMillis }
        .map { s ->
          AnalyticsSessionEntry(
            taskId = s.taskId,
            taskTitle = s.taskTitle,
            dateKey = s.dateKey,
            taskStartMillis = s.taskStartMillis,
            taskEndMillis = s.taskEndMillis,
            scheduledMinutes = s.scheduledMinutes,
            earnedMinutesExact = s.earnedMinutesExact,
            ratingPct = s.ratingPct
          )
        }
      val taskSummaries = sessionEntries
        .groupBy { entry ->
          entry.taskId.ifBlank { "title:${entry.taskTitle.trim().lowercase(Locale.ROOT)}" }
        }
        .values
        .mapNotNull { entries ->
          val sortedEntries = entries.sortedByDescending { it.taskEndMillis }
          val rep = sortedEntries.firstOrNull() ?: return@mapNotNull null
          val tRatings = sortedEntries.mapNotNull { it.ratingPct }
          val tSched = sortedEntries.sumOf { it.scheduledMinutes }
          val tEarned = sortedEntries.sumOf { it.earnedMinutesExact }
          val isDeleted = activeTaskIds.isNotEmpty() && sortedEntries.none { it.taskId in activeTaskIds }
          AnalyticsTaskSummary(
            taskId = rep.taskId.ifBlank { "title:${rep.taskTitle.trim().lowercase(Locale.ROOT)}" },
            taskTitle = rep.taskTitle,
            totalScheduledMinutes = tSched,
            totalEarnedMinutesExact = tEarned,
            avgRatingPct = if (tRatings.isNotEmpty()) tRatings.average().roundToInt() else null,
            sessionsCount = sortedEntries.size,
            isDeletedTask = isDeleted,
            dateRecords = sortedEntries
          )
        }
        .sortedWith(
          compareByDescending<AnalyticsTaskSummary> { it.totalEarnedMinutesExact }
            .thenByDescending { it.totalScheduledMinutes }
            .thenByDescending { it.sessionsCount }
        )
      CategoryAnalyticsItem(
        category = cat,
        totalMinutes = catEarnedRounded,
        percentage = pct,
        sessionsCount = group.size,
        ratedCount = catRatings.size,
        avgRating = if (catRatings.isNotEmpty()) catRatings.average().roundToInt() else null,
        scheduledMinutes = catSched,
        earnedMinutesExact = catEarnedExact,
        sessions = sessionEntries,
        taskSummaries = taskSummaries
      )
    }.sortedWith(
      compareByDescending<CategoryAnalyticsItem> { it.earnedMinutesExact }
        .thenByDescending { it.scheduledMinutes }
        .thenByDescending { it.sessionsCount }
    )

    val ratedCategories = categoryItems.filter { it.avgRating != null }
    val topCategory = ratedCategories.maxWithOrNull(
      compareBy<CategoryAnalyticsItem> { it.avgRating ?: -1 }.thenBy { it.earnedMinutesExact }
    ) ?: categoryItems.firstOrNull()
    val focusNeededCategory = ratedCategories
      .filter { it.category.id != topCategory?.category?.id }
      .minWithOrNull(
        compareBy<CategoryAnalyticsItem> { it.avgRating ?: Int.MAX_VALUE }.thenByDescending { it.earnedMinutesExact }
      )

    val monthlyTrajectory = if (range == AnalyticsTimeRange.THREE_MONTHS) {
      val bucketWindows = listOf(
        Triple(-2, nowMillis - 90L * dayMillis, nowMillis - 60L * dayMillis),
        Triple(-1, nowMillis - 60L * dayMillis, nowMillis - 30L * dayMillis),
        Triple(0, nowMillis - 30L * dayMillis, nowMillis + 1L)
      )
      bucketWindows.map { (monthOffset, startMs, endMs) ->
        val labelCal = Calendar.getInstance().apply {
          timeInMillis = nowMillis
          add(Calendar.MONTH, monthOffset)
        }
        val bucketSessions = sessions.filter { it.taskEndMillis >= startMs && it.taskEndMillis < endMs }
        val bucketRatings = bucketSessions.mapNotNull { it.ratingPct }
        val bucketSched = bucketSessions.sumOf { it.scheduledMinutes }
        val bucketEarnedExact = bucketSessions.sumOf { it.earnedMinutesExact }
        MonthlyProgressPoint(
          label = monthFormatter.format(labelCal.time),
          totalMinutes = bucketEarnedExact.roundToInt(),
          sessionsCount = bucketSessions.size,
          avgRating = if (bucketRatings.isNotEmpty()) bucketRatings.average().roundToInt() else null,
          scheduledMinutes = bucketSched,
          earnedMinutesExact = bucketEarnedExact
        )
      }
    } else emptyList()

    return RangeAnalyticsSummary(
      range = range,
      totalLoggedMinutes = totalEarnedRounded,
      totalSessionsCount = totalSessionsCount,
      ratedSessionsCount = ratedSessionsCount,
      avgFocusRating = avgFocusRating,
      trendDeltaPct = trendDeltaPct,
      consistencyPct = consistencyPct,
      categoryItems = categoryItems,
      topCategory = topCategory,
      focusNeededCategory = focusNeededCategory,
      monthlyTrajectory = monthlyTrajectory,
      scheduledMinutes = totalScheduledMinutes,
      earnedMinutesExact = totalEarnedExact
    )
  }

  return mapOf(
    AnalyticsTimeRange.WEEK to buildSummary(AnalyticsTimeRange.WEEK, 7L),
    AnalyticsTimeRange.MONTH to buildSummary(AnalyticsTimeRange.MONTH, 30L),
    AnalyticsTimeRange.THREE_MONTHS to buildSummary(AnalyticsTimeRange.THREE_MONTHS, 90L)
  )
}

enum class NavigationTab(val title: String) {
  TIMELINE("Timeline"),
  CONSOLE("Bulk Terminal"),
  AUTOMATION("Automation"),
  SETTINGS("Sleep & Engine"),
  TRASH("Trash Bin")
}

enum class TimelineSortMode(val label: String) {
  EARLIEST_START("Earliest Start"),
  LATEST_START("Latest Start"),
  LONGEST_DURATION("Longest Duration"),
  SHORTEST_DURATION("Shortest Duration"),
  ACTIVE_FIRST("Active Task on Top"),
  HORIZON_REVERSE("Horizon / Last Task First"),
  ANCHORS_TOP("Anchors on Top"),
  ANCHORS_BOTTOM("Anchors at Bottom")
}

class RoutineViewModel internal constructor(
  application: Application,
  testPublicBackupFileOverride: File? = null
) : AndroidViewModel(application) {

  constructor(application: Application) : this(application, null)

  private val repository = RoutineRepository(application, testPublicBackupFileOverride)
  private val autoRestoredOnInit = repository.checkAndAutoRestoreVault()
  private val scheduleMutex = Mutex()

  private val _activeTab = MutableStateFlow(NavigationTab.TIMELINE)
  val activeTab: StateFlow<NavigationTab> = _activeTab.asStateFlow()

  private val _activeDay = MutableStateFlow(RoutineDay.today())
  val activeDay: StateFlow<RoutineDay> = _activeDay.asStateFlow()

  private val _sortMode = MutableStateFlow(repository.getSortMode())
  val sortMode: StateFlow<TimelineSortMode> = _sortMode.asStateFlow()

  private val _voicePresetId = MutableStateFlow(repository.getVoicePresetId())
  val voicePresetId: StateFlow<String> = _voicePresetId.asStateFlow()

  private val _sleepDurationMinutes = MutableStateFlow(repository.getSleepDurationMinutes())
  val sleepDurationMinutes: StateFlow<Int> = _sleepDurationMinutes.asStateFlow()

  private val _bufferMinutes = MutableStateFlow(0)
  val bufferMinutes: StateFlow<Int> = _bufferMinutes.asStateFlow()

  private val _anchors = MutableStateFlow(repository.getAnchors())
  val anchors: StateFlow<List<RoutineTask>> = _anchors.asStateFlow()

  private val _dynamicTasks = MutableStateFlow(repository.getDynamicTasks())
  val dynamicTasks: StateFlow<List<RoutineTask>> = _dynamicTasks.asStateFlow()

  private val _deletedTasks = MutableStateFlow(repository.getDeletedTasks())
  val deletedTasks: StateFlow<List<RoutineTask>> = _deletedTasks.asStateFlow()

  private val _taskRatingHistory = MutableStateFlow(repository.getTaskRatingHistory())
  val taskRatingHistory: StateFlow<List<TaskRatingRecord>> = _taskRatingHistory.asStateFlow()

  private val _completedOccurrences90d = MutableStateFlow(repository.getCompletedOccurrences90d())
  val completedOccurrences7d: StateFlow<List<CompletedTaskOccurrence>> = _completedOccurrences90d
    .map { list ->
      val cutoff7d = System.currentTimeMillis() - RATING_CATCHUP_WINDOW_MILLIS
      list.filter { it.taskEndMillis > cutoff7d }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, repository.getCompletedOccurrences7d())

  val pendingCatchUpCount: StateFlow<Int> = combine(
    completedOccurrences7d,
    _taskRatingHistory
  ) { occurrences, ratings ->
    val ratedKeys = HashSet<String>(ratings.size * 2)
    for (r in ratings) {
      ratedKeys.add("${r.taskId}_${r.dateKey}")
    }
    occurrences.count { !ratedKeys.contains(it.occurrenceKey) }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

  private val _currentMinute = MutableStateFlow(getCurrentMinuteOfDay())
  val currentMinute: StateFlow<Int> = _currentMinute.asStateFlow()

  private val _isDndGranted = MutableStateFlow(AutomationManager.isDndPermissionGranted(application))
  val isDndGranted: StateFlow<Boolean> = _isDndGranted.asStateFlow()

  private val _isBatteryOptimizationIgnored = MutableStateFlow(
    AutomationManager.isIgnoringBatteryOptimizations(application)
  )
  val isBatteryOptimizationIgnored: StateFlow<Boolean> = _isBatteryOptimizationIgnored.asStateFlow()

  private val _hasBackupStoragePermission = MutableStateFlow(
    AutomationManager.hasBackupStoragePermission(application)
  )
  val hasBackupStoragePermission: StateFlow<Boolean> = _hasBackupStoragePermission.asStateFlow()

  private val _backupVaultStatus = MutableStateFlow(repository.getBackupVaultStatus())
  val backupVaultStatus: StateFlow<BackupVaultStatus> = _backupVaultStatus.asStateFlow()

  private val _backupSyncState = MutableStateFlow(repository.evaluateBackupSyncState())
  val backupSyncState: StateFlow<BackupSyncState> = _backupSyncState.asStateFlow()

  private val _backupConflict = MutableStateFlow<BackupConflictState?>(null)
  val backupConflict: StateFlow<BackupConflictState?> = _backupConflict.asStateFlow()

  private val _isHomeBackupSkipped = MutableStateFlow(repository.isHomeBackupSkipped())
  val isHomeBackupSkipped: StateFlow<Boolean> = _isHomeBackupSkipped.asStateFlow()

  private val _todayDateKey = MutableStateFlow(currentLocalDateIso())
  val todayDateKey: StateFlow<String> = _todayDateKey.asStateFlow()

  val analyticsSummaries: StateFlow<Map<AnalyticsTimeRange, RangeAnalyticsSummary>> = combine(
    _taskRatingHistory,
    _completedOccurrences90d,
    _todayDateKey,
    _anchors,
    _dynamicTasks
  ) { ratings, occurrences90d, _, currentAnchors, currentDynamics ->
    val now = System.currentTimeMillis()
    val baseline = repository.getOrInitRatingSystemBaselineMillis(now)
    val activeIds = (currentAnchors + currentDynamics)
      .filter { !it.isDeleted }
      .map { it.id }
      .toSet()
    computeAnalyticsSummaries(
      ratingHistory = ratings,
      occurrences90d = occurrences90d,
      baselineMillis = baseline,
      nowMillis = now,
      activeTaskIds = activeIds
    )
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  private val _toastMessage = MutableStateFlow<String?>(null)
  val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

  val activeAutomation: StateFlow<ActiveAutomationState> = RoutineAutomationService.serviceState

  private val _pendingDraftTasks = MutableStateFlow<List<RoutineTask>?>(null)
  val pendingDraftTasks: StateFlow<List<RoutineTask>?> = _pendingDraftTasks.asStateFlow()

  private val _pendingDraftAnchors = MutableStateFlow<List<RoutineTask>?>(null)
  val pendingDraftAnchors: StateFlow<List<RoutineTask>?> = _pendingDraftAnchors.asStateFlow()

  private val _parkedTaskIds = MutableStateFlow<Set<String>>(emptySet())
  val parkedTaskIds: StateFlow<Set<String>> = _parkedTaskIds.asStateFlow()

  val parkedTasks: StateFlow<List<RoutineTask>> = combine(
    _pendingDraftTasks,
    _dynamicTasks,
    _parkedTaskIds
  ) { draftDyn, currentDyn, parkedIds ->
    if (parkedIds.isEmpty()) {
      emptyList()
    } else {
      (draftDyn ?: currentDyn).filter { !it.isDeleted && it.id in parkedIds }
    }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private val _baselineSnapshotSchedule = MutableStateFlow<ScheduleResult?>(null)
  private val _baselineDynamicTasksSnapshot = MutableStateFlow<List<RoutineTask>?>(null)
  private val _baselineAnchorsSnapshot = MutableStateFlow<List<RoutineTask>?>(null)

  val hasPendingEdits: StateFlow<Boolean> = combine(
    _pendingDraftTasks,
    _pendingDraftAnchors,
    _parkedTaskIds
  ) { dyn, anc, parked ->
    dyn != null || anc != null || parked.isNotEmpty()
  }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

  private val _hasPerformedInitialAutoScroll = MutableStateFlow(false)
  val hasPerformedInitialAutoScroll: StateFlow<Boolean> = _hasPerformedInitialAutoScroll.asStateFlow()

  fun markInitialAutoScrollPerformed() {
    _hasPerformedInitialAutoScroll.value = true
  }

  private var nextManualPlacementOrder: Long = System.currentTimeMillis()
  private var uiTickerJob: Job? = null
  private var toastDismissJob: Job? = null
  private var permissionFollowUpJob: Job? = null
  private var lastKnownDay: RoutineDay = RoutineDay.today()
  private var lastKnownEpochDay: Long = getCurrentLocalEpochDay()

  private fun syncTodayRatingCache(history: List<TaskRatingRecord>, dateKey: String) {
    com.example.ui.components.taskRatingCache.clear()
    for (r in history) {
      if (r.dateKey == dateKey) {
        com.example.ui.components.taskRatingCache[taskRatingCacheKey(r.taskId, dateKey)] = r.ratingPct
      }
    }
  }

  private fun autoSyncPublicBackupAndRefreshStatus(): Pair<BackupVaultStatus, BackupSyncState> {
    if (AutomationManager.hasBackupStoragePermission(getApplication()) &&
      (repository.hasMeaningfulLocalUserData() || repository.hasPublicBackup())
    ) {
      repository.writePublicBackupNow()
    }
    return repository.getBackupVaultStatus() to repository.evaluateBackupSyncState()
  }

  private fun refreshBackupSyncStateSync() {
    _backupVaultStatus.value = repository.getBackupVaultStatus()
    _backupSyncState.value = repository.evaluateBackupSyncState()
  }

  private fun refreshBackupSyncStateAsync() {
    viewModelScope.launch {
      val (status, syncState) = withContext(Dispatchers.IO) {
        repository.getBackupVaultStatus() to repository.evaluateBackupSyncState()
      }
      _backupVaultStatus.value = status
      _backupSyncState.value = syncState
    }
  }

  init {
    val todayKey = currentLocalDateIso()
    _todayDateKey.value = todayKey
    syncTodayRatingCache(_taskRatingHistory.value, todayKey)

    // Sweep any expired auto-delete 0m reminders on startup
    if (repository.sweepExpiredAutoDeleteTasks() > 0) {
      _dynamicTasks.value = repository.getDynamicTasks()
      _deletedTasks.value = repository.getDeletedTasks()
    }

    // Detect overnight/killed-app day rollover via persisted epoch day key
    val todayEpochDay = getCurrentLocalEpochDay()
    val savedEpochDay = repository.getLastActiveEpochDay()
    if (savedEpochDay != -1L && savedEpochDay != todayEpochDay) {
      val updatedDynamics = _dynamicTasks.value.map {
        if (it.isPausedTodayOnly) it.copy(isPausedTodayOnly = false, pausedUntilDateMillis = null) else it
      }
      if (updatedDynamics != _dynamicTasks.value) {
        _dynamicTasks.value = updatedDynamics
        repository.saveDynamicTasks(updatedDynamics)
      }
      val updatedAnchors = _anchors.value.map {
        if (it.isPausedTodayOnly) it.copy(isPausedTodayOnly = false, pausedUntilDateMillis = null) else it
      }
      if (updatedAnchors != _anchors.value) {
        _anchors.value = updatedAnchors
        repository.saveAnchors(updatedAnchors)
      }
      val today = RoutineDay.today()
      _activeDay.value = today
      lastKnownDay = today
      repository.setActiveDay(today)
    }
    if (savedEpochDay != todayEpochDay) {
      repository.setLastActiveEpochDay(todayEpochDay)
    }
    lastKnownEpochDay = todayEpochDay
    repository.backfillCompletedOccurrences()
    _completedOccurrences90d.value = repository.getCompletedOccurrences90d()
    refreshBackupSyncStateSync()
  }

  private fun getCurrentLocalEpochDay(): Long {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.YEAR).toLong() * 1000L + cal.get(Calendar.DAY_OF_YEAR).toLong()
  }

  private fun evaluationMillisForDay(day: RoutineDay): Long {
    val today = RoutineDay.today()
    if (day == today) return System.currentTimeMillis()
    val targetCalDay = when (day) {
      RoutineDay.SUNDAY -> Calendar.SUNDAY
      RoutineDay.MONDAY -> Calendar.MONDAY
      RoutineDay.TUESDAY -> Calendar.TUESDAY
      RoutineDay.WEDNESDAY -> Calendar.WEDNESDAY
      RoutineDay.THURSDAY -> Calendar.THURSDAY
      RoutineDay.FRIDAY -> Calendar.FRIDAY
      RoutineDay.SATURDAY -> Calendar.SATURDAY
    }
    val cal = Calendar.getInstance()
    for (offset in 1..6) {
      cal.add(Calendar.DAY_OF_YEAR, 1)
      if (cal.get(Calendar.DAY_OF_WEEK) == targetCalDay) {
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
      }
    }
    return System.currentTimeMillis()
  }

  fun onUiForegrounded() {
    refreshPermissions()
    syncBackupStorageOnResume()
    _currentMinute.value = getCurrentMinuteOfDay()
    viewModelScope.launch {
      val refreshed90d = withContext(Dispatchers.IO) {
        repository.backfillCompletedOccurrences()
        repository.getCompletedOccurrences90d()
      }
      _completedOccurrences90d.value = refreshed90d
    }
    uiTickerJob?.cancel()
    uiTickerJob = viewModelScope.launch {
      while (isActive) {
        checkDayRolloverAndSync()
        delay(15000L) // Refresh every 15 seconds while UI is foregrounded
      }
    }
  }

  fun onUiBackgrounded() {
    uiTickerJob?.cancel()
    uiTickerJob = null
  }

  override fun onCleared() {
    uiTickerJob?.cancel()
    uiTickerJob = null
    super.onCleared()
  }

  private suspend fun sweepExpiredAutoDeleteIfNeeded() {
    val swept = withContext(Dispatchers.IO) {
      repository.sweepExpiredAutoDeleteTasks()
    }
    if (swept > 0) {
      scheduleMutex.withLock {
        val (freshDyn, freshDel) = withContext(Dispatchers.IO) {
          val d = repository.getDynamicTasks()
          val del = repository.getDeletedTasks()
          AutomationManager.rescheduleAllAlarms(getApplication())
          d to del
        }
        _dynamicTasks.value = freshDyn
        _deletedTasks.value = freshDel
      }
    }
  }

  private suspend fun checkDayRolloverAndSync() {
    _currentMinute.value = getCurrentMinuteOfDay()
    val currentDateKey = currentLocalDateIso()
    if (currentDateKey != _todayDateKey.value) {
      _todayDateKey.value = currentDateKey
      syncTodayRatingCache(_taskRatingHistory.value, currentDateKey)
    }
    sweepExpiredAutoDeleteIfNeeded()
    val currentDay = RoutineDay.today()
    val currentEpochDay = getCurrentLocalEpochDay()
    val persistedEpochDay = repository.getLastActiveEpochDay()
    if (currentDay != lastKnownDay ||
      currentEpochDay != lastKnownEpochDay ||
      (persistedEpochDay != -1L && persistedEpochDay != currentEpochDay)
    ) {
      lastKnownDay = currentDay
      lastKnownEpochDay = currentEpochDay
      _activeDay.value = currentDay
      withContext(Dispatchers.IO) {
        repository.setActiveDay(currentDay)
        repository.setLastActiveEpochDay(currentEpochDay)
      }

      scheduleMutex.withLock {
        // Reset any expired isPausedTodayOnly tasks
        val updatedDynamics = _dynamicTasks.value.map {
          if (it.isPausedTodayOnly) it.copy(isPausedTodayOnly = false, pausedUntilDateMillis = null) else it
        }
        val dynamicsChanged = updatedDynamics != _dynamicTasks.value
        if (dynamicsChanged) {
          _dynamicTasks.value = updatedDynamics
        }

        val updatedAnchors = _anchors.value.map {
          if (it.isPausedTodayOnly) it.copy(isPausedTodayOnly = false, pausedUntilDateMillis = null) else it
        }
        val anchorsChanged = updatedAnchors != _anchors.value
        if (anchorsChanged) {
          _anchors.value = updatedAnchors
        }

        withContext(Dispatchers.IO) {
          if (dynamicsChanged) repository.saveDynamicTasks(updatedDynamics)
          if (anchorsChanged) repository.saveAnchors(updatedAnchors)
          AutomationManager.rescheduleAllAlarms(getApplication())
        }
        refreshBackupSyncStateAsync()
      }
    }
    val freshOccurrences = withContext(Dispatchers.IO) {
      repository.backfillCompletedOccurrences()
      repository.getCompletedOccurrences90d()
    }
    _completedOccurrences90d.value = freshOccurrences
  }

  fun checkAndAutoRestoreVault(): Boolean {
    val restored = repository.checkAndAutoRestoreVault()
    if (restored) {
      refreshFromRepository()
    }
    return restored
  }

  fun refreshFromRepository() {
    _sleepDurationMinutes.value = repository.getSleepDurationMinutes()
    _bufferMinutes.value = repository.getBufferMinutes().let { if (it == 5) 0 else it }
    _anchors.value = repository.getAnchors()
    _dynamicTasks.value = repository.getDynamicTasks()
    _deletedTasks.value = repository.getDeletedTasks()
    _activeDay.value = repository.getActiveDay()
    _sortMode.value = repository.getSortMode()
    _voicePresetId.value = repository.getVoicePresetId()
    val history = repository.getTaskRatingHistory()
    _taskRatingHistory.value = history
    val todayKey = currentLocalDateIso()
    _todayDateKey.value = todayKey
    syncTodayRatingCache(history, todayKey)
    repository.backfillCompletedOccurrences()
    _completedOccurrences90d.value = repository.getCompletedOccurrences90d()
    refreshBackupSyncStateSync()
  }

  private fun getCurrentMinuteOfDay(): Int {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
  }

  private fun computeWeeklyWorkloadsMap(dynamicTasksList: List<RoutineTask>): Map<RoutineDay, WorkloadTier> {
    val activeDynamics = dynamicTasksList.filter { !it.isDeleted && it.type == TaskType.DYNAMIC }
    return RoutineDay.entries.associateWith { day ->
      val evalMillis = evaluationMillisForDay(day)
      val totalDynamicMinutes = activeDynamics
        .filter { day in it.selectedDays && !it.isCurrentlyPaused(evalMillis) }
        .sumOf { it.durationMinutes.coerceAtLeast(0) }
      when {
        totalDynamicMinutes <= 0 -> WorkloadTier.NO_WORK
        totalDynamicMinutes <= 180 -> WorkloadTier.LOW
        totalDynamicMinutes <= 360 -> WorkloadTier.MODERATE
        else -> WorkloadTier.HEAVY
      }
    }
  }

  val weeklyWorkloads: StateFlow<Map<RoutineDay, WorkloadTier>> = combine(
    _dynamicTasks,
    _pendingDraftTasks,
    _todayDateKey
  ) { currentDyn, draftDyn, _ ->
    computeWeeklyWorkloadsMap(draftDyn ?: currentDyn)
  }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = computeWeeklyWorkloadsMap(_dynamicTasks.value)
  )

  @Suppress("UNCHECKED_CAST")
  val rawScheduleResult: StateFlow<ScheduleResult> = combine(
    listOf(
      _anchors,
      _dynamicTasks,
      _pendingDraftAnchors,
      _pendingDraftTasks,
      _activeDay,
      _bufferMinutes,
      _parkedTaskIds
    )
  ) { values ->
    val currentAnchors = values[0] as List<RoutineTask>
    val currentDynamics = values[1] as List<RoutineTask>
    val draftAnchors = values[2] as List<RoutineTask>?
    val draftDynamics = values[3] as List<RoutineTask>?
    val day = values[4] as RoutineDay
    val buffer = values[5] as Int
    val parkedIds = values[6] as Set<String>
    val activeAnchors = draftAnchors ?: currentAnchors
    val activeDynamics = (draftDynamics ?: currentDynamics).filter { !it.isDeleted && it.id !in parkedIds }
    SchedulerEngine.scheduleDay(
      anchors = activeAnchors,
      dynamicTasks = activeDynamics,
      activeDay = day,
      interTaskBufferMinutes = buffer,
      evaluationMillis = evaluationMillisForDay(day)
    )
  }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = SchedulerEngine.scheduleDay(
      anchors = _anchors.value,
      dynamicTasks = _dynamicTasks.value.filter { !it.isDeleted },
      activeDay = _activeDay.value,
      interTaskBufferMinutes = _bufferMinutes.value,
      evaluationMillis = evaluationMillisForDay(_activeDay.value)
    )
  )

  private val activeSortMinuteTicker = combine(_sortMode, _currentMinute) { sort, currMin ->
    if (sort == TimelineSortMode.ACTIVE_FIRST) currMin else -1
  }.distinctUntilChanged()

  val scheduleResult: StateFlow<ScheduleResult> = combine(
    rawScheduleResult,
    _sortMode,
    activeSortMinuteTicker,
    _activeDay
  ) { rawResult, sort, currMin, day ->
    val sortedScheduled = when (sort) {
      TimelineSortMode.EARLIEST_START -> rawResult.scheduledTasks.sortedBy { it.startTimeMinute }
      TimelineSortMode.LATEST_START -> rawResult.scheduledTasks.sortedByDescending { it.startTimeMinute }
      TimelineSortMode.LONGEST_DURATION -> rawResult.scheduledTasks.sortedByDescending { it.durationMinutes }
      TimelineSortMode.SHORTEST_DURATION -> rawResult.scheduledTasks.sortedBy { it.durationMinutes }
      TimelineSortMode.ACTIVE_FIRST -> {
        val isToday = day == RoutineDay.today()
        val active = rawResult.scheduledTasks.filter { com.example.ui.components.isTaskActiveAt(it, currMin, isToday) }
        val upcoming = rawResult.scheduledTasks.filter { !com.example.ui.components.isTaskActiveAt(it, currMin, isToday) && it.startTimeMinute >= currMin }.sortedBy { it.startTimeMinute }
        val completed = rawResult.scheduledTasks.filter { !com.example.ui.components.isTaskActiveAt(it, currMin, isToday) && it.startTimeMinute < currMin }.sortedBy { it.startTimeMinute }
        active + upcoming + completed
      }
      TimelineSortMode.HORIZON_REVERSE -> rawResult.scheduledTasks.sortedByDescending { it.startTimeMinute + it.durationMinutes }
      TimelineSortMode.ANCHORS_TOP -> {
        val (anchorsList, dynamicsList) = rawResult.scheduledTasks.partition {
          it.type == TaskType.ANCHOR_SLEEP || it.type == TaskType.ANCHOR_STANDARD || it.type == TaskType.ANCHOR_ELASTIC
        }
        anchorsList.sortedBy { it.slotNumber ?: 0 } + dynamicsList.sortedBy { it.startTimeMinute }
      }
      TimelineSortMode.ANCHORS_BOTTOM -> {
        val (anchorsList, dynamicsList) = rawResult.scheduledTasks.partition {
          it.type == TaskType.ANCHOR_SLEEP || it.type == TaskType.ANCHOR_STANDARD || it.type == TaskType.ANCHOR_ELASTIC
        }
        dynamicsList.sortedBy { it.startTimeMinute } + anchorsList.sortedBy { it.slotNumber ?: 0 }
      }
    }
    rawResult.copy(scheduledTasks = sortedScheduled)
  }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = rawScheduleResult.value
  )

  @Suppress("UNCHECKED_CAST")
  val pendingImpactDiff: StateFlow<List<ScheduleImpactItem>> = combine(
    listOf(
      _baselineSnapshotSchedule,
      rawScheduleResult,
      _pendingDraftTasks,
      _pendingDraftAnchors,
      _activeDay,
      _dynamicTasks,
      _anchors,
      _parkedTaskIds
    )
  ) { values ->
    val baseline = values[0] as ScheduleResult?
    val currentSchedule = values[1] as ScheduleResult
    val draftDyn = values[2] as List<RoutineTask>?
    val draftAnc = values[3] as List<RoutineTask>?
    val day = values[4] as RoutineDay
    val currentDyn = values[5] as List<RoutineTask>
    val currentAnc = values[6] as List<RoutineTask>
    val parkedIds = values[7] as Set<String>

    if (baseline == null || (draftDyn == null && draftAnc == null && parkedIds.isEmpty())) {
      emptyList()
    } else {
      SchedulerEngine.computeScheduleImpactDiff(
        baseline = baseline,
        draft = currentSchedule,
        baselineAllTasks = (_baselineDynamicTasksSnapshot.value ?: currentDyn) + (_baselineAnchorsSnapshot.value ?: currentAnc),
        draftAllTasks = (draftDyn ?: currentDyn) + (draftAnc ?: currentAnc),
        activeDay = day,
        parkedTaskIds = parkedIds
      )
    }
  }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = emptyList()
  )

  @Suppress("UNCHECKED_CAST")
  val smartAutoPlaceProposal: StateFlow<SmartAutoPlaceProposal?> = combine(
    listOf(
      _anchors,
      _dynamicTasks,
      _pendingDraftAnchors,
      _pendingDraftTasks,
      rawScheduleResult,
      _activeDay,
      _bufferMinutes,
      _parkedTaskIds
    )
  ) { values ->
    val currentAnchors = values[0] as List<RoutineTask>
    val currentDynamics = values[1] as List<RoutineTask>
    val draftAnchors = values[2] as List<RoutineTask>?
    val draftDynamics = values[3] as List<RoutineTask>?
    val draftResult = values[4] as ScheduleResult
    val day = values[5] as RoutineDay
    val buffer = values[6] as Int
    val parkedIds = values[7] as Set<String>

    if (draftDynamics == null && draftAnchors == null) {
      null
    } else {
      SchedulerEngine.findSmartAutoPlaceAlternative(
        anchors = draftAnchors ?: currentAnchors,
        baselineDynamicTasks = (_baselineDynamicTasksSnapshot.value ?: currentDynamics).filter { it.id !in parkedIds },
        draftDynamicTasks = (draftDynamics ?: currentDynamics).filter { it.id !in parkedIds },
        draftResult = draftResult,
        activeDay = day,
        interTaskBufferMinutes = buffer,
        evaluationMillis = evaluationMillisForDay(day),
        baseManualOrder = nextManualPlacementOrder
      )
    }
  }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = null
  )

  val hasSmartAutoPlaceCandidate: StateFlow<Boolean> = smartAutoPlaceProposal
    .map { it != null }
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  @Suppress("UNCHECKED_CAST")
  val compactProposal: StateFlow<CompactionOutcome?> = combine(
    listOf(
      _anchors,
      _dynamicTasks,
      _pendingDraftAnchors,
      _pendingDraftTasks,
      _activeDay,
      _bufferMinutes,
      _parkedTaskIds
    )
  ) { values ->
    val currentAnchors = values[0] as List<RoutineTask>
    val currentDynamics = values[1] as List<RoutineTask>
    val draftAnchors = values[2] as List<RoutineTask>?
    val draftDynamics = values[3] as List<RoutineTask>?
    val day = values[4] as RoutineDay
    val buffer = values[5] as Int
    val parkedIds = values[6] as Set<String>

    val workingAnchors = draftAnchors ?: currentAnchors
    val activeDynamics = (draftDynamics ?: currentDynamics).filter { !it.isDeleted && it.id !in parkedIds }
    if (activeDynamics.isEmpty()) {
      null
    } else {
      val outcome = SchedulerEngine.compactAndRescueSchedule(
        anchors = workingAnchors,
        allDynamicTasks = activeDynamics,
        activeDay = day,
        interTaskBufferMinutes = buffer,
        baseManualOrder = 0L,
        evaluationMillis = evaluationMillisForDay(day)
      )
      if (outcome.movedCount > 0 || outcome.rescuedCount > 0 || outcome.flexedCount > 0) {
        outcome
      } else {
        null
      }
    }
  }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = null
  )

  val hasCompactCandidate: StateFlow<Boolean> = compactProposal
    .map { it != null }
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  fun previewDragTaskMove(
    taskId: String,
    targetStartMinute: Int,
    onAnchorWallHit: (() -> Unit)? = null
  ) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value
        val workingTasks = _pendingDraftTasks.value ?: _dynamicTasks.value
        nextManualPlacementOrder = maxOf(nextManualPlacementOrder + 1L, System.currentTimeMillis())
        val order = nextManualPlacementOrder

        val parkedSnapshot = _parkedTaskIds.value
        val (baselineSchedule, previewResult) = withContext(Dispatchers.Default) {
          val resolvedBaseline = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val (updated, wall) = SchedulerEngine.applyDragReposition(
            allDynamicTasks = workingTasks,
            taskId = taskId,
            targetStartMinute = targetStartMinute,
            newManualOrder = order,
            anchors = workingAnchors,
            day = day,
            evaluationMillis = evalMillis
          )
          val draftSchedule = SchedulerEngine.scheduleDay(
            anchors = workingAnchors,
            dynamicTasks = updated.filter { !it.isDeleted && it.id !in parkedSnapshot },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val impactDiff = SchedulerEngine.computeScheduleImpactDiff(
            baseline = resolvedBaseline,
            draft = draftSchedule,
            baselineAllTasks = baselineDyn + baselineAnchors,
            draftAllTasks = updated + workingAnchors,
            activeDay = day,
            parkedTaskIds = parkedSnapshot
          )
          resolvedBaseline to Triple(updated, wall, impactDiff)
        }
        val (updatedTasks, hitWall, diff) = previewResult
        if (diff.isEmpty() && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) {
          _pendingDraftTasks.value = null
          _pendingDraftAnchors.value = null
          _baselineSnapshotSchedule.value = null
          _baselineDynamicTasksSnapshot.value = null
          _baselineAnchorsSnapshot.value = null
        } else {
          if (_baselineAnchorsSnapshot.value == null) {
            _baselineAnchorsSnapshot.value = baselineAnchors
          }
          if (_baselineDynamicTasksSnapshot.value == null) {
            _baselineDynamicTasksSnapshot.value = baselineDyn
          }
          if (_baselineSnapshotSchedule.value == null) {
            _baselineSnapshotSchedule.value = baselineSchedule
          }
          _pendingDraftTasks.value = updatedTasks
        }
        if (hitWall) {
          onAnchorWallHit?.invoke()
        }
      }
    }
  }

  fun previewVerticalDropMove(
    taskId: String,
    dropTarget: VerticalDropTarget,
    onAnchorWallHit: (() -> Unit)? = null
  ) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value
        val workingTasks = _pendingDraftTasks.value ?: _dynamicTasks.value
        val parkedSnapshot = _parkedTaskIds.value
        nextManualPlacementOrder = maxOf(nextManualPlacementOrder + 200L, System.currentTimeMillis())
        val baseOrder = nextManualPlacementOrder

        val (baselineSchedule, previewResult) = withContext(Dispatchers.Default) {
          val resolvedBaseline = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val workingSchedule = if (_pendingDraftTasks.value == null && _pendingDraftAnchors.value == null && parkedSnapshot.isEmpty()) {
            resolvedBaseline
          } else {
            SchedulerEngine.scheduleDay(
              anchors = workingAnchors,
              dynamicTasks = workingTasks.filter { !it.isDeleted && it.id !in parkedSnapshot },
              activeDay = day,
              interTaskBufferMinutes = buf,
              evaluationMillis = evalMillis
            )
          }
          val (updated, wall) = SchedulerEngine.applyVerticalDropReposition(
            allDynamicTasks = workingTasks,
            scheduledTasks = workingSchedule.scheduledTasks,
            taskId = taskId,
            dropTarget = dropTarget,
            baseManualOrder = baseOrder,
            anchors = workingAnchors,
            day = day,
            evaluationMillis = evalMillis
          )
          val draftSchedule = SchedulerEngine.scheduleDay(
            anchors = workingAnchors,
            dynamicTasks = updated.filter { !it.isDeleted && it.id !in parkedSnapshot },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val impactDiff = SchedulerEngine.computeScheduleImpactDiff(
            baseline = resolvedBaseline,
            draft = draftSchedule,
            baselineAllTasks = baselineDyn + baselineAnchors,
            draftAllTasks = updated + workingAnchors,
            activeDay = day,
            parkedTaskIds = parkedSnapshot
          )
          resolvedBaseline to Triple(updated, wall, impactDiff)
        }
        val (updatedTasks, hitWall, diff) = previewResult
        if (diff.isEmpty() && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) {
          _pendingDraftTasks.value = null
          _pendingDraftAnchors.value = null
          _baselineSnapshotSchedule.value = null
          _baselineDynamicTasksSnapshot.value = null
          _baselineAnchorsSnapshot.value = null
        } else {
          if (_baselineAnchorsSnapshot.value == null) {
            _baselineAnchorsSnapshot.value = baselineAnchors
          }
          if (_baselineDynamicTasksSnapshot.value == null) {
            _baselineDynamicTasksSnapshot.value = baselineDyn
          }
          if (_baselineSnapshotSchedule.value == null) {
            _baselineSnapshotSchedule.value = baselineSchedule
          }
          _pendingDraftTasks.value = updatedTasks
        }
        if (hitWall) {
          onAnchorWallHit?.invoke()
        }
      }
    }
  }

  fun previewCompactAndRescueSchedule(onNoChanges: (() -> Unit)? = null) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value
        val workingTasks = _pendingDraftTasks.value ?: _dynamicTasks.value
        val parkedSnapshot = _parkedTaskIds.value
        nextManualPlacementOrder = maxOf(nextManualPlacementOrder + 100L, System.currentTimeMillis())
        val baseOrder = nextManualPlacementOrder

        val (baselineSchedule, outcome, finalAndDiff) = withContext(Dispatchers.Default) {
          val resolvedBaseline = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val activeWorking = workingTasks.filter { it.id !in parkedSnapshot }
          val parkedWorking = workingTasks.filter { it.id in parkedSnapshot }
          val comp = SchedulerEngine.compactAndRescueSchedule(
            anchors = workingAnchors,
            allDynamicTasks = activeWorking,
            activeDay = day,
            interTaskBufferMinutes = buf,
            baseManualOrder = baseOrder,
            evaluationMillis = evalMillis
          )
          val mergedUpdated = comp.updatedDynamicTasks + parkedWorking
          val impactDiff = SchedulerEngine.computeScheduleImpactDiff(
            baseline = resolvedBaseline,
            draft = comp.scheduleResult,
            baselineAllTasks = baselineDyn + baselineAnchors,
            draftAllTasks = mergedUpdated + workingAnchors,
            activeDay = day,
            parkedTaskIds = parkedSnapshot
          )
          Triple(resolvedBaseline, comp, mergedUpdated to impactDiff)
        }
        val (mergedUpdatedTasks, diff) = finalAndDiff

        if (outcome.movedCount == 0 && outcome.rescuedCount == 0 && outcome.flexedCount == 0) {
          onNoChanges?.invoke()
          return@withLock
        }

        if (diff.isEmpty() && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) {
          _pendingDraftTasks.value = null
          _pendingDraftAnchors.value = null
          _baselineSnapshotSchedule.value = null
          _baselineDynamicTasksSnapshot.value = null
          _baselineAnchorsSnapshot.value = null
          onNoChanges?.invoke()
        } else {
          if (_baselineAnchorsSnapshot.value == null) {
            _baselineAnchorsSnapshot.value = baselineAnchors
          }
          if (_baselineDynamicTasksSnapshot.value == null) {
            _baselineDynamicTasksSnapshot.value = baselineDyn
          }
          if (_baselineSnapshotSchedule.value == null) {
            _baselineSnapshotSchedule.value = baselineSchedule
          }
          _pendingDraftTasks.value = mergedUpdatedTasks
        }
      }
    }
  }

  fun commitCompactAndRescueSchedule(onNoChanges: (() -> Unit)? = null) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val draftAnc = _pendingDraftAnchors.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val workingTasks = _pendingDraftTasks.value ?: _dynamicTasks.value
        val parkedSnapshot = _parkedTaskIds.value
        nextManualPlacementOrder = maxOf(nextManualPlacementOrder + 100L, System.currentTimeMillis())
        val baseOrder = nextManualPlacementOrder

        val (outcome, finalDynamics) = withContext(Dispatchers.Default) {
          val activeWorking = workingTasks.filter { !it.isDeleted && it.id !in parkedSnapshot }
          val preservedInactiveOrParked = workingTasks.filter { it.isDeleted || it.id in parkedSnapshot }
          val comp = SchedulerEngine.compactAndRescueSchedule(
            anchors = workingAnchors,
            allDynamicTasks = activeWorking,
            activeDay = day,
            interTaskBufferMinutes = buf,
            baseManualOrder = baseOrder,
            evaluationMillis = evalMillis
          )
          comp to (comp.updatedDynamicTasks + preservedInactiveOrParked)
        }

        if (outcome.movedCount == 0 && outcome.rescuedCount == 0 && outcome.flexedCount == 0) {
          onNoChanges?.invoke()
          return@withLock
        }

        if (draftAnc != null) {
          val slot1Dur = draftAnc.firstOrNull { it.slotNumber == 1 }?.durationMinutes
          if (slot1Dur != null) {
            _sleepDurationMinutes.value = slot1Dur.coerceIn(0, 720)
          }
          _anchors.value = draftAnc
        }
        _dynamicTasks.value = finalDynamics
        _pendingDraftTasks.value = null
        _pendingDraftAnchors.value = null
        _baselineSnapshotSchedule.value = null
        _baselineDynamicTasksSnapshot.value = null
        _baselineAnchorsSnapshot.value = null

        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          draftAnc?.let { anchorsList ->
            val slot1Dur = anchorsList.firstOrNull { it.slotNumber == 1 }?.durationMinutes
            if (slot1Dur != null) {
              repository.setSleepDurationMinutes(slot1Dur.coerceIn(0, 720))
            }
            repository.saveAnchors(anchorsList)
          }
          repository.saveDynamicTasks(finalDynamics)
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
        showToast("Schedule compacted")
      }
    }
  }

  fun previewSmartAutoPlace(onNoChanges: (() -> Unit)? = null) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value
        val workingTasks = _pendingDraftTasks.value ?: _dynamicTasks.value
        val parkedSnapshot = _parkedTaskIds.value
        nextManualPlacementOrder = maxOf(nextManualPlacementOrder + 500L, System.currentTimeMillis())
        val baseOrder = nextManualPlacementOrder

        val (resolvedBaseline, proposal) = withContext(Dispatchers.Default) {
          val baseSched = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val activeWorking = workingTasks.filter { it.id !in parkedSnapshot }
          val draftSched = SchedulerEngine.scheduleDay(
            anchors = workingAnchors,
            dynamicTasks = activeWorking.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val prop = SchedulerEngine.findSmartAutoPlaceAlternative(
            anchors = workingAnchors,
            baselineDynamicTasks = baselineDyn.filter { it.id !in parkedSnapshot },
            draftDynamicTasks = activeWorking,
            draftResult = draftSched,
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis,
            baseManualOrder = baseOrder
          )
          baseSched to prop
        }

        if (proposal == null) {
          onNoChanges?.invoke()
          return@withLock
        }

        val parkedWorking = workingTasks.filter { it.id in parkedSnapshot }
        val parkedIdsInProp = proposal.proposedDynamicTasks.map { it.id }.toSet()
        val mergedProposed = proposal.proposedDynamicTasks + parkedWorking.filter { it.id !in parkedIdsInProp }

        if (_baselineAnchorsSnapshot.value == null) {
          _baselineAnchorsSnapshot.value = baselineAnchors
        }
        if (_baselineDynamicTasksSnapshot.value == null) {
          _baselineDynamicTasksSnapshot.value = baselineDyn
        }
        if (_baselineSnapshotSchedule.value == null) {
          _baselineSnapshotSchedule.value = resolvedBaseline
        }
        _pendingDraftTasks.value = mergedProposed
      }
    }
  }

  fun previewQuickAdjustAnchor(slotNumber: Int, deltaMinutes: Int) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value
        val workingTasks = _pendingDraftTasks.value ?: _dynamicTasks.value

        val isFridaySlot3 = slotNumber == 3 && day == RoutineDay.FRIDAY
        val updatedAnchors = if (isFridaySlot3) {
          workingAnchors.map { task ->
            if (task.slotNumber == 3) {
              val currentFriStart = task.fridayStartTimeMinute ?: task.startTimeMinute
              val newFriStart = ((currentFriStart + deltaMinutes) % 1440 + 1440) % 1440
              task.copy(fridayStartTimeMinute = newFriStart)
            } else {
              task
            }
          }
        } else {
          SchedulerEngine.adjustAnchor(
            anchors = workingAnchors,
            slotNumber = slotNumber,
            deltaMinutes = deltaMinutes,
            sleepDurationMinutes = workingAnchors.firstOrNull { it.slotNumber == 1 }?.durationMinutes
              ?: _sleepDurationMinutes.value
          )
        }

        val (resolvedBaseline, diff) = withContext(Dispatchers.Default) {
          val baseSched = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val draftSched = SchedulerEngine.scheduleDay(
            anchors = updatedAnchors,
            dynamicTasks = workingTasks.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          baseSched to SchedulerEngine.computeScheduleImpactDiff(
            baseline = baseSched,
            draft = draftSched,
            baselineAllTasks = baselineDyn + baselineAnchors,
            draftAllTasks = workingTasks + updatedAnchors,
            activeDay = day
          )
        }

        if (diff.isEmpty() && _pendingDraftTasks.value == null && _pendingDraftAnchors.value == null) {
          _anchors.value = updatedAnchors
          val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
            repository.saveAnchors(updatedAnchors)
            AutomationManager.rescheduleAllAlarms(getApplication())
            autoSyncPublicBackupAndRefreshStatus()
          }
          _backupVaultStatus.value = vaultStatus
          _backupSyncState.value = syncState
        } else {
          if (_baselineAnchorsSnapshot.value == null) {
            _baselineAnchorsSnapshot.value = baselineAnchors
          }
          if (_baselineDynamicTasksSnapshot.value == null) {
            _baselineDynamicTasksSnapshot.value = baselineDyn
          }
          if (_baselineSnapshotSchedule.value == null) {
            _baselineSnapshotSchedule.value = resolvedBaseline
          }
          _pendingDraftAnchors.value = updatedAnchors
        }
      }
    }
  }

  fun parkTaskInHoldShelf(taskId: String) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val task = workingDyn.firstOrNull { it.id == taskId && !it.isDeleted && it.type == TaskType.DYNAMIC }
          ?: return@withLock
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val resolvedBaseline = _baselineSnapshotSchedule.value ?: withContext(Dispatchers.Default) {
          SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
        }
        if (_baselineAnchorsSnapshot.value == null) _baselineAnchorsSnapshot.value = baselineAnchors
        if (_baselineDynamicTasksSnapshot.value == null) _baselineDynamicTasksSnapshot.value = baselineDyn
        if (_baselineSnapshotSchedule.value == null) _baselineSnapshotSchedule.value = resolvedBaseline
        if (_pendingDraftTasks.value == null) _pendingDraftTasks.value = workingDyn
        _parkedTaskIds.value = _parkedTaskIds.value + task.id
      }
    }
  }

  private fun autoPlaceSingleTaskIntoWorkingSchedule(
    task: RoutineTask,
    workingDyn: List<RoutineTask>,
    workingAnchors: List<RoutineTask>,
    parkedExcludingTask: Set<String>,
    day: RoutineDay,
    buf: Int,
    evalMillis: Long,
    manualOrder: Long
  ): RoutineTask {
    val sched = SchedulerEngine.scheduleDay(
      anchors = workingAnchors,
      dynamicTasks = workingDyn.filter { !it.isDeleted && it.id !in parkedExcludingTask && it.id != task.id },
      activeDay = day,
      interTaskBufferMinutes = buf,
      evaluationMillis = evalMillis
    )
    val birthDur = SchedulerEngine.birthDurationOf(task)
    val taskBuf = task.interTaskBufferMinutes.coerceIn(0, 30)
    val minBlock = SchedulerEngine.minAllowedDurationOf(task) + taskBuf
    val fullBlock = birthDur + taskBuf
    val partnerWinKey = if (task.isFluidTwin && !task.fluidTwinId.isNullOrEmpty()) {
      val partner = workingDyn.firstOrNull {
        it.id != task.id &&
          it.fluidTwinId == task.fluidTwinId &&
          !it.isDeleted &&
          !it.isCurrentlyPaused(evalMillis) &&
          it.id !in parkedExcludingTask &&
          it.selectedDays.contains(day)
      }
      partner?.let { p ->
        val pStart = sched.scheduledTasks.firstOrNull { it.id == p.id }?.startTimeMinute ?: p.startTimeMinute
        SchedulerEngine.getInterAnchorWindowKey(workingAnchors, pStart, day, evalMillis)
      }
    } else {
      null
    }

    val eligibleGaps = sched.availableGaps.filter { gap ->
      partnerWinKey == null ||
        SchedulerEngine.getInterAnchorWindowKey(workingAnchors, gap.startMinute, day, evalMillis) != partnerWinKey
    }
    val chosenGap = eligibleGaps.firstOrNull { it.durationMinutes >= fullBlock }
      ?: eligibleGaps.firstOrNull { it.durationMinutes >= minBlock }
    val targetStart = chosenGap?.startMinute ?: (task.originalStartTimeMinute ?: task.startTimeMinute)
    return task.copy(
      startTimeMinute = targetStart,
      originalStartTimeMinute = targetStart,
      durationMinutes = birthDur,
      originalDurationMinutes = task.originalDurationMinutes ?: birthDur,
      manualPlacementOrder = manualOrder
    )
  }

  fun unparkTaskAutoPlace(taskId: String) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val task = workingDyn.firstOrNull { it.id == taskId && !it.isDeleted } ?: return@withLock
        val remainingParked = _parkedTaskIds.value - taskId
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        nextManualPlacementOrder = maxOf(nextManualPlacementOrder + 1L, System.currentTimeMillis())
        val placed = withContext(Dispatchers.Default) {
          autoPlaceSingleTaskIntoWorkingSchedule(
            task = task,
            workingDyn = workingDyn,
            workingAnchors = workingAnchors,
            parkedExcludingTask = remainingParked,
            day = day,
            buf = buf,
            evalMillis = evalMillis,
            manualOrder = nextManualPlacementOrder
          )
        }
        val updatedDyn = workingDyn.map { if (it.id == taskId) placed else it }
        _parkedTaskIds.value = remainingParked
        _pendingDraftTasks.value = updatedDyn
      }
    }
  }

  fun unparkTaskAtMinute(taskId: String, targetMinute: Int) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val task = workingDyn.firstOrNull { it.id == taskId && !it.isDeleted } ?: return@withLock
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val birthDur = SchedulerEngine.birthDurationOf(task)
        val minBlock = SchedulerEngine.minAllowedDurationOf(task) + task.interTaskBufferMinutes.coerceIn(0, 30)
        val (gapStart, gapEnd) = SchedulerEngine.findEnclosingAnchorBounds(workingAnchors, targetMinute, day, evalMillis)
        val clampedStart = targetMinute.coerceIn(gapStart, (gapEnd - minBlock).coerceAtLeast(gapStart))
        nextManualPlacementOrder = maxOf(nextManualPlacementOrder + 1L, System.currentTimeMillis())
        val updatedTask = task.copy(
          startTimeMinute = clampedStart,
          originalStartTimeMinute = clampedStart,
          durationMinutes = birthDur,
          originalDurationMinutes = task.originalDurationMinutes ?: birthDur,
          manualPlacementOrder = nextManualPlacementOrder
        )
        _parkedTaskIds.value = _parkedTaskIds.value - taskId
        _pendingDraftTasks.value = workingDyn.map { if (it.id == taskId) updatedTask else it }
      }
    }
  }

  fun autoPlaceAllParkedAndCommit() {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val parkedList = _parkedTaskIds.value.toList()
        if (parkedList.isNotEmpty()) {
          var workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
          val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
          val day = _activeDay.value
          val evalMillis = evaluationMillisForDay(day)
          val buf = _bufferMinutes.value
          val remainingParked = _parkedTaskIds.value.toMutableSet()
          withContext(Dispatchers.Default) {
            for (taskId in parkedList) {
              remainingParked.remove(taskId)
              val task = workingDyn.firstOrNull { it.id == taskId && !it.isDeleted } ?: continue
              nextManualPlacementOrder = maxOf(nextManualPlacementOrder + 1L, System.currentTimeMillis())
              val placed = autoPlaceSingleTaskIntoWorkingSchedule(
                task = task,
                workingDyn = workingDyn,
                workingAnchors = workingAnchors,
                parkedExcludingTask = remainingParked,
                day = day,
                buf = buf,
                evalMillis = evalMillis,
                manualOrder = nextManualPlacementOrder
              )
              workingDyn = workingDyn.map { if (it.id == taskId) placed else it }
            }
          }
          _parkedTaskIds.value = emptySet()
          _pendingDraftTasks.value = workingDyn
        }
        commitPendingEditsLocked()
      }
    }
  }

  fun commitPendingEdits() {
    if (_pendingDraftTasks.value == null && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) return
    viewModelScope.launch {
      scheduleMutex.withLock {
        commitPendingEditsLocked()
      }
    }
  }

  private suspend fun commitPendingEditsLocked() {
    if (_pendingDraftTasks.value == null && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) return
    val draftDyn = _pendingDraftTasks.value
    val draftAnc = _pendingDraftAnchors.value
    val previousDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
    val previousDynIds = previousDyn.map { it.id }.toSet()
    val newIds = draftDyn?.map { it.id }?.toSet() ?: previousDynIds
    val newlyDeletedIds = draftDyn
      ?.filter { it.isDeleted && previousDyn.none { p -> p.id == it.id && p.isDeleted } }
      ?.map { it.id }
      ?.toSet()
      .orEmpty()
    val deactivatedIds = (previousDynIds - newIds) + newlyDeletedIds

    deactivatedIds.forEach { id ->
      if (_activeAutomationStateIsTask(id)) {
        stopActiveAutomation()
      }
    }

    if (draftAnc != null) {
      val slot1Dur = draftAnc.firstOrNull { it.slotNumber == 1 }?.durationMinutes
      if (slot1Dur != null) {
        _sleepDurationMinutes.value = slot1Dur.coerceIn(0, 720)
      }
      _anchors.value = draftAnc
    }
    if (draftDyn != null) {
      _dynamicTasks.value = draftDyn
    }

    val newlyDeletedTasks = if (newlyDeletedIds.isNotEmpty()) {
      previousDyn.filter { it.id in newlyDeletedIds && !it.isDeleted }
    } else emptyList()
    val baseAnchorsForFlush = _baselineAnchorsSnapshot.value ?: draftAnc ?: _anchors.value

    val (hasStoragePerm, backedUp, resultTuple, flushedOccurrences) = withContext(Dispatchers.IO) {
      val flushed = if (newlyDeletedTasks.isNotEmpty()) {
        flushCompletedOccurrencesForTasks(
          tasksToFlush = newlyDeletedTasks,
          anchorsContext = baseAnchorsForFlush,
          allDynamicContext = previousDyn,
          nowMillis = System.currentTimeMillis()
        )
      } else null
      draftAnc?.let { anchorsList ->
        val slot1Dur = anchorsList.firstOrNull { it.slotNumber == 1 }?.durationMinutes
        if (slot1Dur != null) {
          repository.setSleepDurationMinutes(slot1Dur.coerceIn(0, 720))
        }
        repository.saveAnchors(anchorsList)
        anchorsList.filter { !it.enableDnd || it.isCurrentlyPaused() }.forEach {
          AutomationManager.releaseDndIfHeldByTask(getApplication(), it.id)
        }
      }
      draftDyn?.let { dynList ->
        repository.saveDynamicTasks(dynList)
        deactivatedIds.forEach { deactivatedId ->
          AutomationManager.cancelTaskAlarms(getApplication(), deactivatedId)
          AutomationManager.releaseDndIfHeldByTask(getApplication(), deactivatedId)
        }
        dynList.filter { !it.enableDnd || it.isCurrentlyPaused() }.forEach {
          AutomationManager.releaseDndIfHeldByTask(getApplication(), it.id)
        }
      }
      AutomationManager.rescheduleAllAlarms(getApplication())

      val freshDeleted = repository.getDeletedTasks()
      val perm = AutomationManager.hasBackupStoragePermission(getApplication())
      val didBackup = if (perm) repository.writePublicBackupNow() else false
      val vaultStatus = repository.getBackupVaultStatus()
      val syncState = repository.evaluateBackupSyncState()
      Quadruple(perm, didBackup, Triple(freshDeleted, vaultStatus, syncState), flushed)
    }

    if (flushedOccurrences != null) {
      _completedOccurrences90d.value = flushedOccurrences
    }
    _deletedTasks.value = resultTuple.first
    _hasBackupStoragePermission.value = hasStoragePerm
    _backupVaultStatus.value = resultTuple.second
    _backupSyncState.value = resultTuple.third

    _pendingDraftTasks.value = null
    _pendingDraftAnchors.value = null
    _parkedTaskIds.value = emptySet()
    _baselineSnapshotSchedule.value = null
    _baselineDynamicTasksSnapshot.value = null
    _baselineAnchorsSnapshot.value = null

    showToast(if (hasStoragePerm && backedUp) "Schedule & backup saved" else "Schedule saved")
  }

  fun discardPendingEdits() {
    _pendingDraftTasks.value = null
    _pendingDraftAnchors.value = null
    _parkedTaskIds.value = emptySet()
    _baselineSnapshotSchedule.value = null
    _baselineDynamicTasksSnapshot.value = null
    _baselineAnchorsSnapshot.value = null
  }

  fun selectTab(tab: NavigationTab) {
    _activeTab.value = tab
    if (tab == NavigationTab.TRASH) {
      refreshTrash()
    }
  }

  fun setActiveDay(day: RoutineDay) {
    _activeDay.value = day
    repository.setActiveDay(day)
    val baseDyn = _baselineDynamicTasksSnapshot.value
    val baseAnc = _baselineAnchorsSnapshot.value ?: _anchors.value
    if ((_pendingDraftTasks.value != null || _pendingDraftAnchors.value != null) && baseDyn != null) {
      _baselineSnapshotSchedule.value = SchedulerEngine.scheduleDay(
        anchors = baseAnc,
        dynamicTasks = baseDyn.filter { !it.isDeleted },
        activeDay = day,
        interTaskBufferMinutes = _bufferMinutes.value,
        evaluationMillis = evaluationMillisForDay(day)
      )
    }
  }

  fun setSortMode(mode: TimelineSortMode) {
    _sortMode.value = mode
    repository.setSortMode(mode)
    refreshBackupSyncStateAsync()
  }

  fun recordTaskRating(
    task: RoutineTask,
    ratingPct: Int,
    taskEndMillisOverride: Long? = null
  ) {
    val now = System.currentTimeMillis()
    val currentTodayKey = currentLocalDateIso()
    _todayDateKey.value = currentTodayKey
    val computedEndMillis = taskEndMillisOverride ?: computeCompletedTaskEndMillis(task, now)
    val initialDateKey = localDateIsoFromMillis(computedEndMillis)
    val taskEndMillis = if (taskEndMillisOverride == null) {
      val existingRecord = _taskRatingHistory.value.firstOrNull {
        it.taskId == task.id && (it.dateKey == initialDateKey || it.dateKey == currentTodayKey)
      }
      if (existingRecord != null && (existingRecord.taskEndMillis > 0L || existingRecord.timestamp > 0L)) {
        existingRecord.taskEndMillis.takeIf { it > 0L } ?: existingRecord.timestamp
      } else {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val currentMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val isCompletedNow = com.example.ui.components.isTaskCompletedAt(task, currentMinute, isToday = true)
        if (computedEndMillis > now && isCompletedNow) {
          now
        } else {
          computedEndMillis
        }
      }
    } else {
      taskEndMillisOverride
    }
    val dateKey = localDateIsoFromMillis(taskEndMillis)
    val taskStartMillis = (taskEndMillis - task.durationMinutes.coerceAtLeast(0) * 60_000L).coerceAtMost(taskEndMillis)
    val normalizedCategory = if (task.type != TaskType.DYNAMIC || task.slotNumber != null) {
      "anchor"
    } else {
      task.category?.trim()?.lowercase()?.ifBlank { null } ?: "general"
    }
    val record = TaskRatingRecord(
      taskId = task.id,
      taskTitle = task.title,
      category = normalizedCategory,
      durationMinutes = task.durationMinutes,
      ratingPct = ratingPct.coerceIn(0, 100),
      timestamp = taskEndMillis,
      dateKey = dateKey,
      taskEndMillis = taskEndMillis,
      ratedAtMillis = now
    )
    viewModelScope.launch {
      data class RatingSaveResult(
        val saved: Boolean,
        val history: List<TaskRatingRecord>,
        val occurrences90d: List<CompletedTaskOccurrence>?,
        val backupPair: Pair<BackupVaultStatus, BackupSyncState>?
      )
      val res = withContext(Dispatchers.IO) {
        val ok = repository.recordTaskRating(record, now)
        val occ90 = if (ok) {
          repository.recordTaskOccurrenceCompleted(task, taskStartMillis, taskEndMillis, nowMillis = now)
          repository.getCompletedOccurrences90d(now)
        } else null
        val hist = repository.getTaskRatingHistory()
        val syncPair = if (ok) autoSyncPublicBackupAndRefreshStatus() else null
        RatingSaveResult(ok, hist, occ90, syncPair)
      }
      _taskRatingHistory.value = res.history
      if (res.saved && res.occurrences90d != null) {
        _completedOccurrences90d.value = res.occurrences90d
      }
      syncTodayRatingCache(res.history, _todayDateKey.value)
      if (res.saved && res.backupPair != null) {
        _backupVaultStatus.value = res.backupPair.first
        _backupSyncState.value = res.backupPair.second
      }
    }
  }

  fun recordOccurrenceRating(occurrence: CompletedTaskOccurrence, ratingPct: Int) {
    val now = System.currentTimeMillis()
    val currentTodayKey = currentLocalDateIso()
    _todayDateKey.value = currentTodayKey
    val existingRecord = _taskRatingHistory.value.firstOrNull {
      it.taskId == occurrence.taskId && it.dateKey == occurrence.dateKey
    }
    val resolvedEndMillis = existingRecord?.taskEndMillis?.takeIf { it > 0L }
      ?: occurrence.taskEndMillis.coerceAtMost(now)
    val rawOccCategory = occurrence.category.trim().lowercase()
    val resolvedOccurrenceCategory = if (
      occurrence.slotNumber != null ||
      occurrence.taskId.startsWith("anchor_slot_") ||
      rawOccCategory in setOf("anchor", "anchor_elastic", "anchor_standard", "rest buffer", "anchor pillar")
    ) {
      "anchor"
    } else {
      rawOccCategory.ifBlank { "general" }
    }
    val record = TaskRatingRecord(
      taskId = occurrence.taskId,
      taskTitle = occurrence.taskTitle,
      category = resolvedOccurrenceCategory,
      durationMinutes = occurrence.durationMinutes.coerceAtLeast(0),
      ratingPct = ratingPct.coerceIn(0, 100),
      timestamp = resolvedEndMillis,
      dateKey = occurrence.dateKey,
      taskEndMillis = resolvedEndMillis,
      ratedAtMillis = now
    )
    val syntheticTask = RoutineTask(
      id = occurrence.taskId,
      title = occurrence.taskTitle,
      type = when {
        occurrence.slotNumber == 1 -> TaskType.ANCHOR_SLEEP
        occurrence.slotNumber == 5 -> TaskType.ANCHOR_ELASTIC
        occurrence.slotNumber != null -> TaskType.ANCHOR_STANDARD
        else -> TaskType.DYNAMIC
      },
      slotNumber = occurrence.slotNumber,
      startTimeMinute = 0,
      durationMinutes = occurrence.durationMinutes.coerceAtLeast(0),
      category = resolvedOccurrenceCategory,
      isFluidTwin = occurrence.isFluidTwin
    )
    viewModelScope.launch {
      data class OccurrenceSaveResult(
        val saved: Boolean,
        val history: List<TaskRatingRecord>,
        val occurrences90d: List<CompletedTaskOccurrence>?,
        val backupPair: Pair<BackupVaultStatus, BackupSyncState>?
      )
      val res = withContext(Dispatchers.IO) {
        val ok = repository.recordTaskRating(record, now)
        val occ90 = if (ok) {
          repository.recordTaskOccurrenceCompleted(
            syntheticTask,
            occurrence.taskStartMillis.coerceAtMost(resolvedEndMillis),
            resolvedEndMillis,
            nowMillis = now
          )
          repository.getCompletedOccurrences90d(now)
        } else null
        val hist = repository.getTaskRatingHistory()
        val syncPair = if (ok) autoSyncPublicBackupAndRefreshStatus() else null
        OccurrenceSaveResult(ok, hist, occ90, syncPair)
      }
      _taskRatingHistory.value = res.history
      if (res.saved && res.occurrences90d != null) {
        _completedOccurrences90d.value = res.occurrences90d
      }
      syncTodayRatingCache(res.history, _todayDateKey.value)
      if (res.saved && res.backupPair != null) {
        _backupVaultStatus.value = res.backupPair.first
        _backupSyncState.value = res.backupPair.second
      }
    }
  }

  fun getTaskRatingHistory(): List<TaskRatingRecord> = repository.getTaskRatingHistory()

  private fun refreshPermissionsNow() {
    val storageGranted = AutomationManager.hasBackupStoragePermission(getApplication())
    _isDndGranted.value = AutomationManager.isDndPermissionGranted(getApplication())
    _isBatteryOptimizationIgnored.value = AutomationManager.isIgnoringBatteryOptimizations(getApplication())
    _hasBackupStoragePermission.value = storageGranted
  }

  fun refreshPermissions() {
    refreshPermissionsNow()
    refreshBackupSyncStateAsync()
    permissionFollowUpJob?.cancel()
    permissionFollowUpJob = viewModelScope.launch {
      delay(250L)
      refreshPermissionsNow()
      refreshBackupSyncStateAsync()
    }
  }

  fun refreshDndPermission() = refreshPermissions()

  fun syncBackupStorageOnResume() {
    refreshPermissionsNow()
    viewModelScope.launch {
      val (occ90d, vault, syncState, conflict) = withContext(Dispatchers.IO) {
        repository.backfillCompletedOccurrences()
        val o = repository.getCompletedOccurrences90d()
        val v = repository.getBackupVaultStatus()
        val s = repository.evaluateBackupSyncState()
        val c = if (AutomationManager.hasBackupStoragePermission(getApplication())) {
          repository.checkBackupConflict()
        } else {
          null
        }
        listOf(o, v, s, c)
      }
      @Suppress("UNCHECKED_CAST")
      _completedOccurrences90d.value = occ90d as List<CompletedTaskOccurrence>
      _backupVaultStatus.value = vault as BackupVaultStatus
      _backupSyncState.value = syncState as BackupSyncState
      _backupConflict.value = conflict as BackupConflictState?
    }
    permissionFollowUpJob?.cancel()
    permissionFollowUpJob = viewModelScope.launch {
      delay(250L)
      refreshPermissionsNow()
      val (status, syncState) = withContext(Dispatchers.IO) {
        repository.getBackupVaultStatus() to repository.evaluateBackupSyncState()
      }
      _backupVaultStatus.value = status
      _backupSyncState.value = syncState
    }
  }

  fun onBackupFolderGranted(uri: Uri) {
    repository.setBackupTreeUri(uri)
    refreshPermissionsNow()
    viewModelScope.launch {
      val hasPerm = AutomationManager.hasBackupStoragePermission(getApplication())
      _hasBackupStoragePermission.value = hasPerm
      if (hasPerm && !repository.hasMeaningfulLocalUserData() && !repository.hasLocalUserState()) {
        val restored = withContext(Dispatchers.IO) {
          val ok = repository.restoreFromPublicBackupNow()
          if (ok) {
            AutomationManager.rescheduleAllAlarms(getApplication())
          }
          ok
        }
        if (restored) {
          clearPendingPreviewSnapshots()
          refreshFromRepository()
          _backupConflict.value = null
          showToast("Routine & history restored")
          return@launch
        }
      }
      val (vaultStatus, syncState, conflict) = withContext(Dispatchers.IO) {
        Triple(
          repository.getBackupVaultStatus(),
          repository.evaluateBackupSyncState(),
          if (hasPerm) repository.checkBackupConflict() else null
        )
      }
      _backupVaultStatus.value = vaultStatus
      _backupSyncState.value = syncState
      _backupConflict.value = conflict
    }
  }

  fun resolveBackupConflictRestore() {
    _backupConflict.value = null
    restoreBackupFromPublicVault()
  }

  fun resolveBackupConflictKeepLocal() {
    val conflict = _backupConflict.value
    _backupConflict.value = null
    viewModelScope.launch {
      val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
        repository.resolveBackupConflictKeepLocal(conflict?.externalTimestamp)
        repository.getBackupVaultStatus() to repository.evaluateBackupSyncState()
      }
      _backupVaultStatus.value = vaultStatus
      _backupSyncState.value = syncState
      showToast("Backup updated")
    }
  }

  fun showToast(message: String) {
    _toastMessage.value = message
    toastDismissJob?.cancel()
    toastDismissJob = viewModelScope.launch {
      delay(2000L)
      if (_toastMessage.value == message) {
        _toastMessage.value = null
      }
    }
  }

  fun dismissToast() {
    toastDismissJob?.cancel()
    _toastMessage.value = null
  }

  fun skipHomeBackupSetup() {
    repository.setHomeBackupSkipped(true)
    _isHomeBackupSkipped.value = true
  }

  fun triggerManualBackupNow(
    navigateToTimeline: Boolean = true,
    onResult: (Boolean, String) -> Unit = { _, _ -> }
  ) {
    viewModelScope.launch {
      val (ok, status, syncState) = withContext(Dispatchers.IO) {
        val written = repository.writePublicBackupNow()
        Triple(
          written,
          repository.getBackupVaultStatus(),
          repository.evaluateBackupSyncState()
        )
      }
      _backupVaultStatus.value = status
      _backupSyncState.value = syncState
      val msg = if (ok && status.publicBackupExists) {
        "Backup updated"
      } else if (ok) {
        "Saved to private vault (select backup folder for Documents mirror)"
      } else {
        "Backup failed"
      }
      if (ok && status.publicBackupExists) {
        _backupConflict.value = null
        if (navigateToTimeline) {
          selectTab(NavigationTab.TIMELINE)
        }
        showToast("Backup updated")
      } else {
        showToast(msg)
      }
      onResult(ok, msg)
    }
  }

  fun restoreBackupFromPublicVault(
    navigateToTimeline: Boolean = true,
    onResult: (Boolean) -> Unit = {}
  ) {
    viewModelScope.launch {
      val restored = withContext(Dispatchers.IO) {
        val ok = repository.restoreFromPublicBackupNow()
        if (ok) {
          AutomationManager.rescheduleAllAlarms(getApplication())
        }
        ok
      }
      if (restored) {
        clearPendingPreviewSnapshots()
        refreshFromRepository()
        _backupConflict.value = null
        if (navigateToTimeline) {
          selectTab(NavigationTab.TIMELINE)
        }
        showToast("Routine & history restored")
      } else {
        refreshBackupSyncStateAsync()
      }
      onResult(restored)
    }
  }

  fun deleteBackupData(
    clearCacheAndLocalData: Boolean = false,
    onComplete: () -> Unit = {}
  ) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        if (clearCacheAndLocalData) {
          val allKnownIds = (_anchors.value + _dynamicTasks.value + _deletedTasks.value)
            .map { it.id }
            .distinct()
          stopActiveAutomation()
          withContext(Dispatchers.IO) {
            allKnownIds.forEach { taskId ->
              AutomationManager.cancelTaskAlarms(getApplication(), taskId)
            }
            AutomationManager.setDndMode(getApplication(), false)
            repository.deleteBackupDataOnly(clearCacheAndLocalData = true)
          }
          com.example.ui.components.taskRatingCache.clear()
          clearPendingPreviewSnapshots()
          _parkedTaskIds.value = emptySet()
          _backupConflict.value = null
          _isHomeBackupSkipped.value = repository.isHomeBackupSkipped()
          _hasBackupStoragePermission.value = AutomationManager.hasBackupStoragePermission(getApplication())
          refreshFromRepository()
          showToast("Backup & local data cleared")
        } else {
          val (hasPerm, vaultStatus, syncState) = withContext(Dispatchers.IO) {
            repository.deleteBackupDataOnly(clearCacheAndLocalData = false)
            Triple(
              AutomationManager.hasBackupStoragePermission(getApplication()),
              repository.getBackupVaultStatus(),
              repository.evaluateBackupSyncState()
            )
          }
          _hasBackupStoragePermission.value = hasPerm
          _backupVaultStatus.value = vaultStatus
          _backupSyncState.value = syncState
          _isHomeBackupSkipped.value = true
          _backupConflict.value = null
          showToast("Backup deleted")
        }
      }
      onComplete()
    }
  }

  fun requestBatteryOptimizationExemption() {
    AutomationManager.requestIgnoreBatteryOptimizations(getApplication())
  }

  fun quickAdjustAnchor(slotNumber: Int, deltaMinutes: Int) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val current = _anchors.value
        val isFridaySlot3 = slotNumber == 3 && _activeDay.value == RoutineDay.FRIDAY
        val updated = if (isFridaySlot3) {
          current.map { task ->
            if (task.slotNumber == 3) {
              val currentFriStart = task.fridayStartTimeMinute ?: task.startTimeMinute
              val newFriStart = ((currentFriStart + deltaMinutes) % 1440 + 1440) % 1440
              task.copy(fridayStartTimeMinute = newFriStart)
            } else {
              task
            }
          }
        } else {
          SchedulerEngine.adjustAnchor(
            anchors = current,
            slotNumber = slotNumber,
            deltaMinutes = deltaMinutes,
            sleepDurationMinutes = _sleepDurationMinutes.value
          )
        }
        _anchors.value = updated
        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          repository.saveAnchors(updated)
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  fun updateSleepDuration(hours: Float) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val mins = (hours * 60).toInt().coerceIn(0, 720)
        _sleepDurationMinutes.value = mins
        val recalculated = SchedulerEngine.calculateAnchors(_anchors.value, mins)
        _anchors.value = recalculated
        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          repository.setSleepDurationMinutes(mins)
          repository.saveAnchors(recalculated)
          if (mins <= 0) {
            AutomationManager.releaseDndIfHeldByTask(getApplication(), "anchor_slot_1")
          }
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  fun updateBufferMinutes(minutes: Int) {
    val clamped = minutes.coerceIn(0, 30)
    _bufferMinutes.value = clamped
    viewModelScope.launch {
      val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
        repository.setBufferMinutes(clamped)
        autoSyncPublicBackupAndRefreshStatus()
      }
      _backupVaultStatus.value = vaultStatus
      _backupSyncState.value = syncState
    }
  }

  fun updateVoicePreset(presetId: String) {
    val resolved = if (presetId.startsWith("sys:") && presetId.contains("|")) {
      presetId
    } else {
      AutomationManager.getVoicePreset(presetId).id
    }
    _voicePresetId.value = resolved
    viewModelScope.launch {
      val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
        repository.setVoicePresetId(resolved)
        autoSyncPublicBackupAndRefreshStatus()
      }
      _backupVaultStatus.value = vaultStatus
      _backupSyncState.value = syncState
    }
  }

  fun pauseTask(
    taskId: String,
    isAnchor: Boolean,
    slotNumber: Int?,
    days: Int?,
    todayOnly: Boolean,
    indefinitely: Boolean
  ) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        if (slotNumber == 1) {
          // Slot 1 (Reverse Sleep) is strictly protected and cannot be paused
          return@withLock
        }

        val now = System.currentTimeMillis()
        val pausedUntil = when {
          indefinitely -> null
          todayOnly -> {
            val cal = Calendar.getInstance().apply {
              set(Calendar.HOUR_OF_DAY, 23)
              set(Calendar.MINUTE, 59)
              set(Calendar.SECOND, 59)
              set(Calendar.MILLISECOND, 999)
            }
            cal.timeInMillis
          }
          days != null && days > 0 -> {
            now + days * 24L * 60 * 60 * 1000
          }
          else -> null
        }

        val affectedIds = mutableListOf<String>()
        val targetIsAnchor = isAnchor || slotNumber != null || _anchors.value.any { it.id == taskId }
        var anchorsToSave: List<RoutineTask>? = null
        var dynamicsToSave: List<RoutineTask>? = null

        if (targetIsAnchor) {
          val targetSlot = slotNumber ?: _anchors.value.firstOrNull { it.id == taskId }?.slotNumber
          val updated = _anchors.value.map { task ->
            if (task.id == taskId || (targetSlot != null && task.slotNumber == targetSlot)) {
              affectedIds.add(task.id)
              task.copy(
                isPausedIndefinitely = indefinitely,
                isPausedTodayOnly = todayOnly,
                pausedUntilDateMillis = pausedUntil
              )
            } else {
              task
            }
          }
          _anchors.value = updated
          anchorsToSave = updated
        } else {
          val updated = _dynamicTasks.value.map { task ->
            if (task.id == taskId || task.parentTaskId == taskId) {
              affectedIds.add(task.id)
              task.copy(
                isPausedIndefinitely = indefinitely,
                isPausedTodayOnly = todayOnly,
                pausedUntilDateMillis = pausedUntil
              )
            } else {
              task
            }
          }
          _dynamicTasks.value = updated
          dynamicsToSave = updated
        }

        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          anchorsToSave?.let { repository.saveAnchors(it) }
          dynamicsToSave?.let { repository.saveDynamicTasks(it) }
          AutomationManager.cancelTaskAlarms(getApplication(), taskId)
          affectedIds.forEach { affectedId ->
            AutomationManager.releaseDndIfHeldByTask(getApplication(), affectedId)
          }
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  fun resumeTask(taskId: String, isAnchor: Boolean, slotNumber: Int?) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val targetIsAnchor = isAnchor || slotNumber != null || _anchors.value.any { it.id == taskId }
        var anchorsToSave: List<RoutineTask>? = null
        var dynamicsToSave: List<RoutineTask>? = null

        if (targetIsAnchor) {
          val targetSlot = slotNumber ?: _anchors.value.firstOrNull { it.id == taskId }?.slotNumber
          val updated = _anchors.value.map { task ->
            if (task.id == taskId || (targetSlot != null && task.slotNumber == targetSlot)) {
              task.copy(
                isPausedIndefinitely = false,
                isPausedTodayOnly = false,
                pausedUntilDateMillis = null
              )
            } else {
              task
            }
          }
          _anchors.value = updated
          anchorsToSave = updated
        } else {
          val updated = _dynamicTasks.value.map { task ->
            if (task.id == taskId || task.parentTaskId == taskId) {
              task.copy(
                isPausedIndefinitely = false,
                isPausedTodayOnly = false,
                pausedUntilDateMillis = null
              )
            } else {
              task
            }
          }
          _dynamicTasks.value = updated
          dynamicsToSave = updated
        }

        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          anchorsToSave?.let { repository.saveAnchors(it) }
          dynamicsToSave?.let { repository.saveDynamicTasks(it) }
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  private fun clearPendingPreviewSnapshots() {
    _pendingDraftTasks.value = null
    _pendingDraftAnchors.value = null
    _parkedTaskIds.value = emptySet()
    _baselineSnapshotSchedule.value = null
    _baselineDynamicTasksSnapshot.value = null
    _baselineAnchorsSnapshot.value = null
  }

  private fun sanitizeDynamicTaskForSave(
    task: RoutineTask,
    existingTasks: List<RoutineTask> = _dynamicTasks.value
  ): RoutineTask {
    val birthStart = task.originalStartTimeMinute ?: task.startTimeMinute
    val rawBirthDur = task.originalDurationMinutes ?: task.durationMinutes
    val safeBirthDur = rawBirthDur.coerceAtLeast(0)
    val existingCreatedAt = task.createdAtMillis.takeIf { it > 0L }
      ?: existingTasks.firstOrNull { it.id == task.id }?.createdAtMillis?.takeIf { it > 0L }
      ?: System.currentTimeMillis()
    val isZeroReminder = safeBirthDur == 0 && !task.isFluidTwin
    return if (isZeroReminder) {
      val safeDays = task.autoDeleteDays.coerceIn(1, 365)
      val expiresAt = if (task.isAutoDeleteEnabled) {
        task.autoDeleteExpiresAtMillis ?: RoutineTask.computeAutoDeleteExpiryMillis(safeDays)
      } else {
        null
      }
      task.copy(
        startTimeMinute = birthStart.coerceIn(0, 1439),
        originalStartTimeMinute = birthStart.coerceIn(0, 1439),
        durationMinutes = 0,
        originalDurationMinutes = 0,
        enableDnd = false,
        dndDelayMinutes = 0,
        toleranceMinutes = 0,
        customFlexibilityMinutes = 0,
        interTaskBufferMinutes = 0,
        allowSplitting = false,
        endVoiceMessage = "",
        fridayEndVoiceMessage = null,
        isAutoDeleteEnabled = task.isAutoDeleteEnabled,
        autoDeleteDays = safeDays,
        autoDeleteExpiresAtMillis = expiresAt,
        isDeleted = false,
        deletedTimestamp = null,
        createdAtMillis = existingCreatedAt
      )
    } else {
      task.copy(
        originalStartTimeMinute = birthStart,
        originalDurationMinutes = safeBirthDur,
        isAutoDeleteEnabled = false,
        autoDeleteExpiresAtMillis = null,
        isDeleted = false,
        deletedTimestamp = null,
        createdAtMillis = existingCreatedAt
      )
    }
  }

  private fun buildFluidTwinPair(
    request: FluidTwinSaveRequest,
    existingDynamicTasks: List<RoutineTask> = _pendingDraftTasks.value ?: _dynamicTasks.value
  ): Pair<RoutineTask, RoutineTask> {
    val twinId = request.existingTwinId?.ifBlank { null } ?: "fluid_${UUID.randomUUID().toString().take(8)}"
    val existingP1 = existingDynamicTasks.firstOrNull {
      it.id == "${twinId}_p1" || (it.fluidTwinId == twinId && it.fluidTwinPart == 1)
    }
    val existingP2 = existingDynamicTasks.firstOrNull {
      it.id == "${twinId}_p2" || (it.fluidTwinId == twinId && it.fluidTwinPart == 2)
    }
    val actualP1Title = request.part1Title.ifBlank { "${request.title} (Part 1)" }
    val actualP2Title = request.part2Title.ifBlank { "${request.title} (Part 2)" }
    val p1Dur = request.part1Duration.coerceAtLeast(1)
    val p2Dur = request.part2Duration.coerceAtLeast(1)
    val p1Floor = request.part1SafetyFloorMinutes.coerceIn(0, p1Dur)
    val p2Floor = request.part2SafetyFloorMinutes.coerceIn(0, p2Dur)
    val totalPool = request.totalPoolMinutes.coerceAtLeast(p1Dur + p2Dur)
    val clampedFlex = request.customFlexibilityMinutes.coerceIn(0, 30)
    val clampedDndDelay = if (request.enableDnd) request.dndDelayMinutes.coerceIn(0, 25) else 0
    val part1 = RoutineTask(
      id = existingP1?.id ?: "${twinId}_p1",
      title = actualP1Title,
      type = TaskType.DYNAMIC,
      startTimeMinute = request.part1StartMinute,
      originalStartTimeMinute = request.part1OriginalStartMinute ?: request.part1StartMinute,
      durationMinutes = p1Dur,
      originalDurationMinutes = p1Dur,
      voiceMessage = request.part1VoiceMessage,
      endVoiceMessage = request.part1EndVoiceMessage,
      enableDnd = request.enableDnd,
      dndDelayMinutes = clampedDndDelay,
      enableHaptic = request.enableHaptic,
      allowSplitting = false,
      selectedDays = request.selectedDays,
      isVoiceEnabled = request.part1IsVoiceEnabled,
      voiceVolume = request.part1VoiceVolume.coerceIn(0f, 1f),
      customNotificationTitle = request.customNotificationTitle.ifBlank { actualP1Title },
      customNotificationBody = request.customNotificationBody,
      isFluidTwin = true,
      fluidTwinId = twinId,
      fluidTwinPart = 1,
      fluidTotalPoolMinutes = totalPool,
      fluidSafetyFloorMinutes = p1Floor,
      customRingtoneUri = request.customRingtoneUri,
      customRingtoneTitle = request.customRingtoneTitle,
      isSoundAlertEnabled = request.isSoundAlertEnabled,
      interTaskBufferMinutes = request.interTaskBufferMinutes.coerceIn(0, 30),
      customFlexibilityMinutes = clampedFlex,
      toleranceMinutes = clampedFlex,
      category = request.category,
      isPausedIndefinitely = existingP1?.isPausedIndefinitely ?: false,
      pausedUntilDateMillis = existingP1?.pausedUntilDateMillis,
      isPausedTodayOnly = existingP1?.isPausedTodayOnly ?: false,
      isDeleted = false,
      deletedTimestamp = null,
      createdAtMillis = existingP1?.createdAtMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
    )
    val part2 = RoutineTask(
      id = existingP2?.id ?: "${twinId}_p2",
      title = actualP2Title,
      type = TaskType.DYNAMIC,
      startTimeMinute = request.part2StartMinute,
      originalStartTimeMinute = request.part2OriginalStartMinute ?: request.part2StartMinute,
      durationMinutes = p2Dur,
      originalDurationMinutes = p2Dur,
      voiceMessage = request.part2VoiceMessage,
      endVoiceMessage = request.part2EndVoiceMessage,
      enableDnd = request.enableDnd,
      dndDelayMinutes = clampedDndDelay,
      enableHaptic = request.enableHaptic,
      allowSplitting = false,
      selectedDays = request.selectedDays,
      isVoiceEnabled = request.part2IsVoiceEnabled,
      voiceVolume = request.part2VoiceVolume.coerceIn(0f, 1f),
      customNotificationTitle = request.customNotificationTitle.ifBlank { actualP2Title },
      customNotificationBody = request.customNotificationBody,
      isFluidTwin = true,
      fluidTwinId = twinId,
      fluidTwinPart = 2,
      fluidTotalPoolMinutes = totalPool,
      fluidSafetyFloorMinutes = p2Floor,
      customRingtoneUri = request.customRingtoneUri,
      customRingtoneTitle = request.customRingtoneTitle,
      isSoundAlertEnabled = request.isSoundAlertEnabled,
      interTaskBufferMinutes = request.interTaskBufferMinutes.coerceIn(0, 30),
      customFlexibilityMinutes = clampedFlex,
      toleranceMinutes = clampedFlex,
      category = request.category,
      isPausedIndefinitely = existingP2?.isPausedIndefinitely ?: false,
      pausedUntilDateMillis = existingP2?.pausedUntilDateMillis,
      isPausedTodayOnly = existingP2?.isPausedTodayOnly ?: false,
      isDeleted = false,
      deletedTimestamp = null,
      createdAtMillis = existingP2?.createdAtMillis?.takeIf { it > 0L }
        ?: existingP1?.createdAtMillis?.takeIf { it > 0L }
        ?: System.currentTimeMillis()
    )
    return part1 to part2
  }

  fun updateSlot5Protected(
    title: String,
    voiceMessage: String,
    selectedDays: Set<RoutineDay> = RoutineDay.allDays(),
    enableDnd: Boolean = false,
    dndDelayMinutes: Int = 0,
    enableHaptic: Boolean = true,
    isVoiceEnabled: Boolean = true,
    voiceVolume: Float = 1.0f,
    isSoundAlertEnabled: Boolean = true,
    customRingtoneUri: String? = null,
    customRingtoneTitle: String? = null,
    endVoiceMessage: String = ""
  ) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        clearPendingPreviewSnapshots()
        val current = _anchors.value.map { task ->
          if (task.slotNumber == 5) {
            task.copy(
              title = title.ifEmpty { "Elastic Rubber Buffer" },
              category = "anchor",
              voiceMessage = voiceMessage,
              endVoiceMessage = endVoiceMessage,
              durationMinutes = task.durationMinutes.takeIf { it > 0 } ?: 1,
              originalDurationMinutes = null,
              selectedDays = selectedDays,
              enableDnd = enableDnd,
              dndDelayMinutes = dndDelayMinutes.coerceIn(0, 25),
              enableHaptic = enableHaptic,
              isVoiceEnabled = isVoiceEnabled,
              voiceVolume = voiceVolume.coerceIn(0f, 1f),
              isSoundAlertEnabled = isSoundAlertEnabled,
              customRingtoneUri = customRingtoneUri,
              customRingtoneTitle = customRingtoneTitle
            )
          } else {
            task
          }
        }
        val recalculated = SchedulerEngine.calculateAnchors(current, _sleepDurationMinutes.value)
        _anchors.value = recalculated
        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          repository.saveAnchors(recalculated)
          val slot5 = recalculated.firstOrNull { it.slotNumber == 5 }
          if (slot5 != null && (!slot5.enableDnd || slot5.durationMinutes <= 0)) {
            AutomationManager.releaseDndIfHeldByTask(getApplication(), slot5.id)
          }
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  fun previewUpdateSlot5Protected(
    title: String,
    voiceMessage: String,
    selectedDays: Set<RoutineDay> = RoutineDay.allDays(),
    enableDnd: Boolean = false,
    dndDelayMinutes: Int = 0,
    enableHaptic: Boolean = true,
    isVoiceEnabled: Boolean = true,
    voiceVolume: Float = 1.0f,
    isSoundAlertEnabled: Boolean = true,
    customRingtoneUri: String? = null,
    customRingtoneTitle: String? = null,
    endVoiceMessage: String = "",
    fromEngineTab: Boolean = false
  ) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value

        val updatedRaw = workingAnchors.map { task ->
          if (task.slotNumber == 5) {
            task.copy(
              title = title.ifEmpty { "Elastic Rubber Buffer" },
              category = "anchor",
              voiceMessage = voiceMessage,
              endVoiceMessage = endVoiceMessage,
              durationMinutes = task.durationMinutes.takeIf { it > 0 } ?: 1,
              originalDurationMinutes = null,
              selectedDays = selectedDays,
              enableDnd = enableDnd,
              dndDelayMinutes = dndDelayMinutes.coerceIn(0, 25),
              enableHaptic = enableHaptic,
              isVoiceEnabled = isVoiceEnabled,
              voiceVolume = voiceVolume.coerceIn(0f, 1f),
              isSoundAlertEnabled = isSoundAlertEnabled,
              customRingtoneUri = customRingtoneUri,
              customRingtoneTitle = customRingtoneTitle
            )
          } else {
            task
          }
        }
        val recalculated = SchedulerEngine.calculateAnchors(
          updatedRaw,
          workingAnchors.firstOrNull { it.slotNumber == 1 }?.durationMinutes ?: _sleepDurationMinutes.value
        )

        val (resolvedBaseline, diff) = withContext(Dispatchers.Default) {
          val baseSched = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val draftSched = SchedulerEngine.scheduleDay(
            anchors = recalculated,
            dynamicTasks = workingDyn.filter { !it.isDeleted && it.id !in _parkedTaskIds.value },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          baseSched to SchedulerEngine.computeScheduleImpactDiff(
            baseline = baseSched,
            draft = draftSched,
            baselineAllTasks = baselineDyn + baselineAnchors,
            draftAllTasks = workingDyn + recalculated,
            activeDay = day,
            parkedTaskIds = _parkedTaskIds.value
          )
        }

        if (diff.isEmpty() && _pendingDraftTasks.value == null && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) {
          _anchors.value = recalculated
          val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
            repository.saveAnchors(recalculated)
            val slot5 = recalculated.firstOrNull { it.slotNumber == 5 }
            if (slot5 != null && (!slot5.enableDnd || slot5.durationMinutes <= 0)) {
              AutomationManager.releaseDndIfHeldByTask(getApplication(), slot5.id)
            }
            AutomationManager.rescheduleAllAlarms(getApplication())
            autoSyncPublicBackupAndRefreshStatus()
          }
          _backupVaultStatus.value = vaultStatus
          _backupSyncState.value = syncState
        } else {
          if (_baselineAnchorsSnapshot.value == null) _baselineAnchorsSnapshot.value = baselineAnchors
          if (_baselineDynamicTasksSnapshot.value == null) _baselineDynamicTasksSnapshot.value = baselineDyn
          if (_baselineSnapshotSchedule.value == null) _baselineSnapshotSchedule.value = resolvedBaseline
          _pendingDraftAnchors.value = recalculated
        }
      }
    }
  }

  fun updateAnchorDetails(
    slotNumber: Int,
    title: String,
    startMinute: Int,
    durationMinutes: Int,
    voiceMessage: String,
    enableDnd: Boolean,
    enableHaptic: Boolean,
    selectedDays: Set<RoutineDay>,
    isVoiceEnabled: Boolean = true,
    customNotificationTitle: String = "",
    customNotificationBody: String = "",
    customRingtoneUri: String? = null,
    customRingtoneTitle: String? = null,
    isSoundAlertEnabled: Boolean = true,
    fridayTitle: String? = null,
    fridayStartTimeMinute: Int? = null,
    fridayDurationMinutes: Int? = null,
    fridayVoiceMessage: String? = null,
    voiceVolume: Float = 1.0f,
    dndDelayMinutes: Int = 0,
    endVoiceMessage: String = "",
    fridayEndVoiceMessage: String? = null
  ) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        clearPendingPreviewSnapshots()
        var activeSleepMins = _sleepDurationMinutes.value
        if (slotNumber == 1) {
          activeSleepMins = durationMinutes.coerceIn(0, 720)
          _sleepDurationMinutes.value = activeSleepMins
        }
        val effectiveDur = if (slotNumber == 1) activeSleepMins else durationMinutes.coerceAtLeast(0)
        val hasTimedFri = slotNumber == 3 && (fridayDurationMinutes ?: effectiveDur) > 0
        val isZeroMain = effectiveDur <= 0
        val effDnd = if (isZeroMain && !hasTimedFri) false else enableDnd
        val effDelay = if (effDnd) dndDelayMinutes.coerceIn(0, 25) else 0
        val effEndVoice = if (isZeroMain) "" else endVoiceMessage
        val effFriEndVoice = if (slotNumber == 3 && fridayDurationMinutes == 0) "" else fridayEndVoiceMessage

        val current = _anchors.value.map { task ->
          if (task.slotNumber == slotNumber) {
            task.copy(
              title = title,
              category = "anchor",
              startTimeMinute = startMinute,
              durationMinutes = effectiveDur,
              voiceMessage = voiceMessage,
              endVoiceMessage = effEndVoice,
              enableDnd = effDnd,
              enableHaptic = enableHaptic,
              selectedDays = selectedDays,
              isVoiceEnabled = isVoiceEnabled,
              customNotificationTitle = customNotificationTitle,
              customNotificationBody = customNotificationBody,
              customRingtoneUri = customRingtoneUri,
              customRingtoneTitle = customRingtoneTitle,
              isSoundAlertEnabled = isSoundAlertEnabled,
              fridayTitle = if (slotNumber == 3) fridayTitle else task.fridayTitle,
              fridayStartTimeMinute = if (slotNumber == 3) fridayStartTimeMinute else task.fridayStartTimeMinute,
              fridayDurationMinutes = if (slotNumber == 3) fridayDurationMinutes?.coerceAtLeast(0) else task.fridayDurationMinutes,
              fridayVoiceMessage = if (slotNumber == 3) fridayVoiceMessage else task.fridayVoiceMessage,
              fridayEndVoiceMessage = if (slotNumber == 3) effFriEndVoice else task.fridayEndVoiceMessage,
              voiceVolume = voiceVolume,
              dndDelayMinutes = effDelay
            )
          } else {
            task
          }
        }
        val recalculated = SchedulerEngine.calculateAnchors(current, activeSleepMins)
        _anchors.value = recalculated
        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          if (slotNumber == 1) {
            repository.setSleepDurationMinutes(activeSleepMins)
          }
          repository.saveAnchors(recalculated)
          if (!effDnd) {
            recalculated.firstOrNull { it.slotNumber == slotNumber }?.let {
              AutomationManager.releaseDndIfHeldByTask(getApplication(), it.id)
            }
          }
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  fun previewUpdateAnchorTask(anchor: RoutineTask, fromEngineTab: Boolean = false) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val slotNumber = anchor.slotNumber ?: return@withLock
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value

        var activeSleepMins = workingAnchors.firstOrNull { it.slotNumber == 1 }?.durationMinutes
          ?: _sleepDurationMinutes.value
        if (slotNumber == 1) {
          activeSleepMins = anchor.durationMinutes.coerceIn(0, 720)
        }
        val effectiveDur = when (slotNumber) {
          1 -> activeSleepMins
          5 -> anchor.durationMinutes.coerceAtLeast(1)
          else -> anchor.durationMinutes.coerceAtLeast(0)
        }
        val hasTimedFri = slotNumber == 3 && (anchor.fridayDurationMinutes ?: effectiveDur) > 0
        val isZeroMain = if (slotNumber == 5) false else effectiveDur <= 0
        val effDnd = if (isZeroMain && !hasTimedFri) false else anchor.enableDnd
        val effDelay = if (effDnd) anchor.dndDelayMinutes.coerceIn(0, 25) else 0
        val effEndVoice = if (isZeroMain) "" else anchor.endVoiceMessage
        val effFriEndVoice = if (slotNumber == 3 && anchor.fridayDurationMinutes == 0) "" else anchor.fridayEndVoiceMessage

        val updatedRaw = workingAnchors.map { existing ->
          if (existing.slotNumber == slotNumber) {
            anchor.copy(
              category = "anchor",
              durationMinutes = effectiveDur,
              originalDurationMinutes = if (slotNumber == 5) null else anchor.originalDurationMinutes,
              enableDnd = effDnd,
              dndDelayMinutes = effDelay,
              endVoiceMessage = effEndVoice,
              fridayDurationMinutes = if (slotNumber == 3) anchor.fridayDurationMinutes?.coerceAtLeast(0) else anchor.fridayDurationMinutes,
              fridayEndVoiceMessage = if (slotNumber == 3) effFriEndVoice else anchor.fridayEndVoiceMessage
            )
          } else {
            existing
          }
        }
        val recalculated = SchedulerEngine.calculateAnchors(updatedRaw, activeSleepMins)

        val (resolvedBaseline, diff) = withContext(Dispatchers.Default) {
          val baseSched = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val draftSched = SchedulerEngine.scheduleDay(
            anchors = recalculated,
            dynamicTasks = workingDyn.filter { !it.isDeleted && it.id !in _parkedTaskIds.value },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          baseSched to SchedulerEngine.computeScheduleImpactDiff(
            baseline = baseSched,
            draft = draftSched,
            baselineAllTasks = baselineDyn + baselineAnchors,
            draftAllTasks = workingDyn + recalculated,
            activeDay = day,
            parkedTaskIds = _parkedTaskIds.value
          )
        }

        if (diff.isEmpty() && _pendingDraftTasks.value == null && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) {
          if (slotNumber == 1) _sleepDurationMinutes.value = activeSleepMins
          _anchors.value = recalculated
          val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
            if (slotNumber == 1) repository.setSleepDurationMinutes(activeSleepMins)
            repository.saveAnchors(recalculated)
            recalculated.firstOrNull { it.slotNumber == slotNumber }?.let { updatedSlot ->
              if (!updatedSlot.enableDnd || updatedSlot.durationMinutes <= 0) {
                AutomationManager.releaseDndIfHeldByTask(getApplication(), updatedSlot.id)
              }
            }
            AutomationManager.rescheduleAllAlarms(getApplication())
            autoSyncPublicBackupAndRefreshStatus()
          }
          _backupVaultStatus.value = vaultStatus
          _backupSyncState.value = syncState
        } else {
          if (_baselineAnchorsSnapshot.value == null) _baselineAnchorsSnapshot.value = baselineAnchors
          if (_baselineDynamicTasksSnapshot.value == null) _baselineDynamicTasksSnapshot.value = baselineDyn
          if (_baselineSnapshotSchedule.value == null) _baselineSnapshotSchedule.value = resolvedBaseline
          _pendingDraftAnchors.value = recalculated
        }
      }
    }
  }

  fun saveDynamicTask(task: RoutineTask) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        clearPendingPreviewSnapshots()
        val sanitized = sanitizeDynamicTaskForSave(task)
        val list = _dynamicTasks.value.filter { it.id != sanitized.id && it.parentTaskId != sanitized.id }.toMutableList()
        list.add(sanitized)
        _dynamicTasks.value = list
        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          repository.saveDynamicTasks(list)
          if (!sanitized.enableDnd || sanitized.isCurrentlyPaused()) {
            AutomationManager.releaseDndIfHeldByTask(getApplication(), sanitized.id)
          }
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  fun previewSaveDynamicTask(task: RoutineTask, fromEngineTab: Boolean = false) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value

        val sanitized = sanitizeDynamicTaskForSave(task, workingDyn)
        val updatedList = workingDyn.filter { it.id != sanitized.id && it.parentTaskId != sanitized.id }.toMutableList()
        updatedList.add(sanitized)

        val (resolvedBaseline, diff) = withContext(Dispatchers.Default) {
          val baseSched = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val draftSched = SchedulerEngine.scheduleDay(
            anchors = workingAnchors,
            dynamicTasks = updatedList.filter { !it.isDeleted && it.id !in _parkedTaskIds.value },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          baseSched to SchedulerEngine.computeScheduleImpactDiff(
            baseline = baseSched,
            draft = draftSched,
            baselineAllTasks = baselineDyn + baselineAnchors,
            draftAllTasks = updatedList + workingAnchors,
            activeDay = day,
            parkedTaskIds = _parkedTaskIds.value
          )
        }

        if (diff.isEmpty() && _pendingDraftTasks.value == null && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) {
          _dynamicTasks.value = updatedList
          val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
            repository.saveDynamicTasks(updatedList)
            if (!sanitized.enableDnd || sanitized.isCurrentlyPaused()) {
              AutomationManager.releaseDndIfHeldByTask(getApplication(), sanitized.id)
            }
            AutomationManager.rescheduleAllAlarms(getApplication())
            autoSyncPublicBackupAndRefreshStatus()
          }
          _backupVaultStatus.value = vaultStatus
          _backupSyncState.value = syncState
        } else {
          if (_baselineAnchorsSnapshot.value == null) _baselineAnchorsSnapshot.value = baselineAnchors
          if (_baselineDynamicTasksSnapshot.value == null) _baselineDynamicTasksSnapshot.value = baselineDyn
          if (_baselineSnapshotSchedule.value == null) _baselineSnapshotSchedule.value = resolvedBaseline
          _pendingDraftTasks.value = updatedList
        }
      }
    }
  }

  fun saveFluidTwin(request: FluidTwinSaveRequest) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        clearPendingPreviewSnapshots()
        val (part1, part2) = buildFluidTwinPair(request, _dynamicTasks.value)
        val twinId = part1.fluidTwinId!!
        val list = _dynamicTasks.value.filter {
          it.fluidTwinId != twinId && it.id != request.sourceSingleTaskId
        }.toMutableList()
        list.add(part1)
        list.add(part2)
        _dynamicTasks.value = list
        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          repository.saveDynamicTasks(list)
          request.sourceSingleTaskId?.let { sourceId ->
            AutomationManager.cancelTaskAlarms(getApplication(), sourceId)
            AutomationManager.releaseDndIfHeldByTask(getApplication(), sourceId)
          }
          if (!request.enableDnd) {
            AutomationManager.releaseDndIfHeldByTask(getApplication(), part1.id)
            AutomationManager.releaseDndIfHeldByTask(getApplication(), part2.id)
          }
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  fun previewSaveFluidTwin(request: FluidTwinSaveRequest, fromEngineTab: Boolean = false) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val existingBaselineSchedule = _baselineSnapshotSchedule.value

        val (part1, part2) = buildFluidTwinPair(request, workingDyn)
        val twinId = part1.fluidTwinId!!
        val updatedList = workingDyn.filter {
          it.fluidTwinId != twinId && it.id != request.sourceSingleTaskId
        }.toMutableList()
        updatedList.add(part1)
        updatedList.add(part2)

        val (resolvedBaseline, diff) = withContext(Dispatchers.Default) {
          val baseSched = existingBaselineSchedule ?: SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          val draftSched = SchedulerEngine.scheduleDay(
            anchors = workingAnchors,
            dynamicTasks = updatedList.filter { !it.isDeleted && it.id !in _parkedTaskIds.value },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
          baseSched to SchedulerEngine.computeScheduleImpactDiff(
            baseline = baseSched,
            draft = draftSched,
            baselineAllTasks = baselineDyn + baselineAnchors,
            draftAllTasks = updatedList + workingAnchors,
            activeDay = day,
            parkedTaskIds = _parkedTaskIds.value
          )
        }

        if (diff.isEmpty() && _pendingDraftTasks.value == null && _pendingDraftAnchors.value == null && _parkedTaskIds.value.isEmpty()) {
          _dynamicTasks.value = updatedList
          val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
            repository.saveDynamicTasks(updatedList)
            request.sourceSingleTaskId?.let { sourceId ->
              AutomationManager.cancelTaskAlarms(getApplication(), sourceId)
              AutomationManager.releaseDndIfHeldByTask(getApplication(), sourceId)
            }
            if (!request.enableDnd) {
              AutomationManager.releaseDndIfHeldByTask(getApplication(), part1.id)
              AutomationManager.releaseDndIfHeldByTask(getApplication(), part2.id)
            }
            AutomationManager.rescheduleAllAlarms(getApplication())
            autoSyncPublicBackupAndRefreshStatus()
          }
          _backupVaultStatus.value = vaultStatus
          _backupSyncState.value = syncState
        } else {
          if (_baselineAnchorsSnapshot.value == null) _baselineAnchorsSnapshot.value = baselineAnchors
          if (_baselineDynamicTasksSnapshot.value == null) _baselineDynamicTasksSnapshot.value = baselineDyn
          if (_baselineSnapshotSchedule.value == null) _baselineSnapshotSchedule.value = resolvedBaseline
          _pendingDraftTasks.value = updatedList
        }
      }
    }
  }

  fun moveToTrash(taskId: String, commitImmediately: Boolean = false) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val now = System.currentTimeMillis()
        if (commitImmediately) {
          val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
          val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
          val tasksToDelete = workingDyn.filter { (it.id == taskId || it.parentTaskId == taskId) && !it.isDeleted }
          val deletedIds = tasksToDelete.map { it.id }.toSet()
          deletedIds.forEach { id ->
            if (_activeAutomationStateIsTask(id)) {
              stopActiveAutomation()
            }
          }
          val updatedList = workingDyn.map { task ->
            if ((task.id == taskId || task.parentTaskId == taskId) && !task.isDeleted) {
              task.copy(isDeleted = true, deletedTimestamp = now)
            } else {
              task
            }
          }
          clearPendingPreviewSnapshots()
          _dynamicTasks.value = updatedList
          val (freshDeleted, backupPair, flushedOcc) = withContext(Dispatchers.IO) {
            val flushed = flushCompletedOccurrencesForTasks(
              tasksToFlush = tasksToDelete,
              anchorsContext = workingAnchors,
              allDynamicContext = workingDyn,
              nowMillis = now
            )
            repository.saveDynamicTasks(updatedList)
            deletedIds.forEach { id ->
              AutomationManager.cancelTaskAlarms(getApplication(), id)
              AutomationManager.releaseDndIfHeldByTask(getApplication(), id)
            }
            AutomationManager.rescheduleAllAlarms(getApplication())
            Triple(repository.getDeletedTasks(), autoSyncPublicBackupAndRefreshStatus(), flushed)
          }
          if (flushedOcc != null) {
            _completedOccurrences90d.value = flushedOcc
          }
          _deletedTasks.value = freshDeleted
          _backupVaultStatus.value = backupPair.first
          _backupSyncState.value = backupPair.second
          showToast("Moved to Trash")
          return@withLock
        }

        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value

        val resolvedBaseline = _baselineSnapshotSchedule.value ?: withContext(Dispatchers.Default) {
          SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
        }

        val updatedList = workingDyn.map { task ->
          if ((task.id == taskId || task.parentTaskId == taskId) && !task.isDeleted) {
            task.copy(isDeleted = true, deletedTimestamp = now)
          } else {
            task
          }
        }

        if (_baselineAnchorsSnapshot.value == null) _baselineAnchorsSnapshot.value = baselineAnchors
        if (_baselineDynamicTasksSnapshot.value == null) _baselineDynamicTasksSnapshot.value = baselineDyn
        if (_baselineSnapshotSchedule.value == null) _baselineSnapshotSchedule.value = resolvedBaseline
        _pendingDraftTasks.value = updatedList
        if (_activeTab.value != NavigationTab.TIMELINE && _activeTab.value != NavigationTab.SETTINGS) {
          _activeTab.value = NavigationTab.TIMELINE
        }
      }
    }
  }

  fun deleteBothFluidTwinParts(twinId: String, commitImmediately: Boolean = false) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val now = System.currentTimeMillis()
        if (commitImmediately) {
          val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
          val workingAnchors = _pendingDraftAnchors.value ?: _anchors.value
          val tasksToDelete = workingDyn.filter { it.fluidTwinId == twinId && !it.isDeleted }
          val deletedIds = tasksToDelete.map { it.id }.toSet()
          deletedIds.forEach { id ->
            if (_activeAutomationStateIsTask(id)) {
              stopActiveAutomation()
            }
          }
          val updatedList = workingDyn.map { task ->
            if (task.fluidTwinId == twinId && !task.isDeleted) {
              task.copy(isDeleted = true, deletedTimestamp = now)
            } else {
              task
            }
          }
          clearPendingPreviewSnapshots()
          _dynamicTasks.value = updatedList
          val (freshDeleted, backupPair, flushedOcc) = withContext(Dispatchers.IO) {
            val flushed = flushCompletedOccurrencesForTasks(
              tasksToFlush = tasksToDelete,
              anchorsContext = workingAnchors,
              allDynamicContext = workingDyn,
              nowMillis = now
            )
            repository.saveDynamicTasks(updatedList)
            deletedIds.forEach { id ->
              AutomationManager.cancelTaskAlarms(getApplication(), id)
              AutomationManager.releaseDndIfHeldByTask(getApplication(), id)
            }
            AutomationManager.rescheduleAllAlarms(getApplication())
            Triple(repository.getDeletedTasks(), autoSyncPublicBackupAndRefreshStatus(), flushed)
          }
          if (flushedOcc != null) {
            _completedOccurrences90d.value = flushedOcc
          }
          _deletedTasks.value = freshDeleted
          _backupVaultStatus.value = backupPair.first
          _backupSyncState.value = backupPair.second
          showToast("Moved to Trash")
          return@withLock
        }

        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value

        val resolvedBaseline = _baselineSnapshotSchedule.value ?: withContext(Dispatchers.Default) {
          SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
        }

        val updatedList = workingDyn.map { task ->
          if (task.fluidTwinId == twinId && !task.isDeleted) {
            task.copy(isDeleted = true, deletedTimestamp = now)
          } else {
            task
          }
        }

        if (_baselineAnchorsSnapshot.value == null) _baselineAnchorsSnapshot.value = baselineAnchors
        if (_baselineDynamicTasksSnapshot.value == null) _baselineDynamicTasksSnapshot.value = baselineDyn
        if (_baselineSnapshotSchedule.value == null) _baselineSnapshotSchedule.value = resolvedBaseline
        _pendingDraftTasks.value = updatedList
        if (_activeTab.value != NavigationTab.TIMELINE && _activeTab.value != NavigationTab.SETTINGS) {
          _activeTab.value = NavigationTab.TIMELINE
        }
      }
    }
  }

  fun deleteTwinAndAbsorbTime(taskToDeleteId: String, partnerTaskId: String, commitImmediately: Boolean = false) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val baselineAnchors = _baselineAnchorsSnapshot.value ?: _anchors.value
        val baselineDyn = _baselineDynamicTasksSnapshot.value ?: _dynamicTasks.value
        val workingDyn = _pendingDraftTasks.value ?: _dynamicTasks.value
        val day = _activeDay.value
        val evalMillis = evaluationMillisForDay(day)
        val buf = _bufferMinutes.value
        val now = System.currentTimeMillis()

        val taskToDelete = workingDyn.firstOrNull { it.id == taskToDeleteId && !it.isDeleted } ?: return@withLock
        val partnerTask = workingDyn.firstOrNull { it.id == partnerTaskId && !it.isDeleted }

        val updatedPartner = if (partnerTask != null) {
          val partnerBirthDur = partnerTask.originalDurationMinutes ?: partnerTask.durationMinutes
          val deleteBirthDur = taskToDelete.originalDurationMinutes ?: taskToDelete.durationMinutes
          val absorbedDuration = (partnerBirthDur + deleteBirthDur)
            .coerceAtLeast(partnerTask.fluidTotalPoolMinutes ?: (partnerBirthDur + deleteBirthDur))
          partnerTask.copy(
            durationMinutes = absorbedDuration,
            originalDurationMinutes = absorbedDuration,
            isFluidTwin = false,
            fluidTwinId = null,
            fluidTwinPart = null,
            fluidTotalPoolMinutes = null,
            fluidSafetyFloorMinutes = 0
          )
        } else {
          null
        }

        val updatedList = workingDyn.map { task ->
          when {
            task.id == taskToDeleteId || task.parentTaskId == taskToDeleteId ->
              task.copy(isDeleted = true, deletedTimestamp = now)
            updatedPartner != null && task.id == partnerTaskId ->
              updatedPartner
            else -> task
          }
        }

        if (commitImmediately) {
          val deletedIds = workingDyn
            .filter { (it.id == taskToDeleteId || it.parentTaskId == taskToDeleteId) && !it.isDeleted }
            .map { it.id }
            .toSet()
          deletedIds.forEach { id ->
            if (_activeAutomationStateIsTask(id)) {
              stopActiveAutomation()
            }
          }
          clearPendingPreviewSnapshots()
          _dynamicTasks.value = updatedList
          val (freshDeleted, backupPair) = withContext(Dispatchers.IO) {
            repository.saveDynamicTasks(updatedList)
            deletedIds.forEach { id ->
              AutomationManager.cancelTaskAlarms(getApplication(), id)
              AutomationManager.releaseDndIfHeldByTask(getApplication(), id)
            }
            AutomationManager.rescheduleAllAlarms(getApplication())
            repository.getDeletedTasks() to autoSyncPublicBackupAndRefreshStatus()
          }
          _deletedTasks.value = freshDeleted
          _backupVaultStatus.value = backupPair.first
          _backupSyncState.value = backupPair.second
          showToast("Absorbed twin & moved to Trash")
          return@withLock
        }

        val resolvedBaseline = _baselineSnapshotSchedule.value ?: withContext(Dispatchers.Default) {
          SchedulerEngine.scheduleDay(
            anchors = baselineAnchors,
            dynamicTasks = baselineDyn.filter { !it.isDeleted },
            activeDay = day,
            interTaskBufferMinutes = buf,
            evaluationMillis = evalMillis
          )
        }

        if (_baselineAnchorsSnapshot.value == null) _baselineAnchorsSnapshot.value = baselineAnchors
        if (_baselineDynamicTasksSnapshot.value == null) _baselineDynamicTasksSnapshot.value = baselineDyn
        if (_baselineSnapshotSchedule.value == null) _baselineSnapshotSchedule.value = resolvedBaseline
        _pendingDraftTasks.value = updatedList
        if (_activeTab.value != NavigationTab.TIMELINE && _activeTab.value != NavigationTab.SETTINGS) {
          _activeTab.value = NavigationTab.TIMELINE
        }
      }
    }
  }

  fun restoreFromTrash(taskId: String) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        clearPendingPreviewSnapshots()
        val (updatedAndDeleted, backupPair) = withContext(Dispatchers.IO) {
          var u = repository.restoreTask(taskId)
          val restoredTask = u.firstOrNull { it.id == taskId }
          if (restoredTask != null && restoredTask.isFluidTwin && !restoredTask.fluidTwinId.isNullOrBlank()) {
            val hasActivePartner = u.any {
              it.fluidTwinId == restoredTask.fluidTwinId && it.id != restoredTask.id && !it.isDeleted
            }
            if (!hasActivePartner) {
              u = u.map {
                if (it.id == restoredTask.id) {
                  it.copy(
                    isFluidTwin = false,
                    fluidTwinId = null,
                    fluidTwinPart = null,
                    fluidTotalPoolMinutes = null,
                    fluidSafetyFloorMinutes = 0
                  )
                } else {
                  it
                }
              }
              repository.saveDynamicTasks(u)
            }
          }
          val d = repository.getDeletedTasks()
          AutomationManager.rescheduleAllAlarms(getApplication())
          (u to d) to autoSyncPublicBackupAndRefreshStatus()
        }
        _dynamicTasks.value = updatedAndDeleted.first
        _deletedTasks.value = updatedAndDeleted.second
        _backupVaultStatus.value = backupPair.first
        _backupSyncState.value = backupPair.second
      }
    }
  }

  fun purgePermanently(taskId: String) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        clearPendingPreviewSnapshots()
        if (_activeAutomationStateIsTask(taskId)) {
          stopActiveAutomation()
        }
        val (updatedAndDeleted, backupPair) = withContext(Dispatchers.IO) {
          val u = repository.purgeTaskPermanently(taskId)
          AutomationManager.cancelTaskAlarms(getApplication(), taskId)
          AutomationManager.releaseDndIfHeldByTask(getApplication(), taskId)
          AutomationManager.rescheduleAllAlarms(getApplication())
          repository.persistPrivateMirrorNow(forceWrite = true)
          val d = repository.getDeletedTasks()
          (u to d) to autoSyncPublicBackupAndRefreshStatus()
        }
        _dynamicTasks.value = updatedAndDeleted.first
        _deletedTasks.value = updatedAndDeleted.second
        _backupVaultStatus.value = backupPair.first
        _backupSyncState.value = backupPair.second
      }
    }
  }

  fun emptyTrash() {
    viewModelScope.launch {
      scheduleMutex.withLock {
        val deletedIds = _deletedTasks.value.map { it.id }
        clearPendingPreviewSnapshots()
        deletedIds.forEach { id ->
          if (_activeAutomationStateIsTask(id)) {
            stopActiveAutomation()
          }
        }
        val (updated, backupPair) = withContext(Dispatchers.IO) {
          val u = repository.purgeAllDeletedTasks()
          deletedIds.forEach { id ->
            AutomationManager.cancelTaskAlarms(getApplication(), id)
            AutomationManager.releaseDndIfHeldByTask(getApplication(), id)
          }
          AutomationManager.rescheduleAllAlarms(getApplication())
          repository.persistPrivateMirrorNow(forceWrite = true)
          u to autoSyncPublicBackupAndRefreshStatus()
        }
        _dynamicTasks.value = updated
        _deletedTasks.value = emptyList()
        _backupVaultStatus.value = backupPair.first
        _backupSyncState.value = backupPair.second
      }
    }
  }

  private fun flushCompletedOccurrencesForTasks(
    tasksToFlush: List<RoutineTask>,
    anchorsContext: List<RoutineTask>,
    allDynamicContext: List<RoutineTask>,
    nowMillis: Long
  ): List<CompletedTaskOccurrence>? {
    if (tasksToFlush.isEmpty()) return null
    val today = RoutineDay.today()
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val dayMidnightMillis = (cal.clone() as Calendar).apply {
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val evalMiddayMillis = dayMidnightMillis + 12L * 60L * 60L * 1000L
    val todaySchedule = SchedulerEngine.scheduleDay(
      anchors = anchorsContext,
      dynamicTasks = allDynamicContext.filter { !it.isDeleted },
      activeDay = today,
      interTaskBufferMinutes = _bufferMinutes.value,
      evaluationMillis = evalMiddayMillis
    )
    val scheduledById = todaySchedule.scheduledTasks.associateBy { it.id }
    var flushedAny = false
    for (rawTask in tasksToFlush) {
      val scheduled = scheduledById[rawTask.id]
      val candidate = scheduled ?: rawTask
      if (candidate.isDeleted || candidate.isCurrentlyPaused(nowMillis)) continue
      if (scheduled == null && today !in rawTask.selectedDays) continue
      val startMs = dayMidnightMillis + candidate.startTimeMinute * 60_000L
      val endMs = startMs + candidate.durationMinutes.coerceAtLeast(0) * 60_000L
      val isCompletedToday = if (candidate.durationMinutes > 0) {
        endMs <= nowMillis
      } else {
        startMs < nowMillis
      }
      if (isCompletedToday) {
        repository.recordTaskOccurrenceCompleted(candidate, startMs, endMs, nowMillis = nowMillis)
        flushedAny = true
      }
    }
    return if (flushedAny) repository.getCompletedOccurrences90d(nowMillis) else null
  }

  private fun refreshTrash() {
    _deletedTasks.value = repository.getDeletedTasks()
  }

  private fun _activeAutomationStateIsTask(taskId: String): Boolean {
    return activeAutomation.value.isRunning && activeAutomation.value.taskId == taskId
  }

  private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

  fun applyBulkConsoleTasks(
    newTasks: List<RoutineTask>,
    replaceExisting: Boolean,
    parsedAnchors: List<RoutineTask> = emptyList(),
    backupSleepMinutes: Int? = null,
    backupBufferMinutes: Int? = null,
    parsedSlot3Regular: Boolean? = null,
    parsedSlot3Friday: Boolean? = null
  ) {
    viewModelScope.launch {
      scheduleMutex.withLock {
        clearPendingPreviewSnapshots()
        val syncedSleep = when {
          backupSleepMinutes != null -> backupSleepMinutes.coerceIn(0, 720)
          parsedAnchors.any { it.slotNumber == 1 } ->
            parsedAnchors.first { it.slotNumber == 1 }.durationMinutes.coerceIn(0, 720)
          else -> null
        }
        if (syncedSleep != null) {
          _sleepDurationMinutes.value = syncedSleep
        }
        backupBufferMinutes?.let { buf ->
          _bufferMinutes.value = buf.coerceIn(0, 30)
        }

        val recalculatedAnchors = if (parsedAnchors.isNotEmpty()) {
          val currentAnchors = _anchors.value.toMutableList()
          for (rawParsed in parsedAnchors) {
            val parsed = rawParsed.copy(
              category = "anchor",
              originalDurationMinutes = if (rawParsed.slotNumber == 5) null else rawParsed.originalDurationMinutes
            )
            val idx = currentAnchors.indexOfFirst { it.slotNumber == parsed.slotNumber }
            val merged = if (parsed.slotNumber == 3) {
              val existing = if (idx >= 0) {
                currentAnchors[idx]
              } else {
                SchedulerEngine.createDefaultAnchors(_sleepDurationMinutes.value).first { it.slotNumber == 3 }
              }
              val hasRegular = parsedSlot3Regular ?: (parsed.startTimeMinute >= 0)
              val hasFriday = parsedSlot3Friday ?: (
                parsed.fridayStartTimeMinute != null ||
                  parsed.fridayDurationMinutes != null ||
                  parsed.fridayTitle != null
                )
              when {
                hasRegular && !hasFriday -> parsed.copy(
                  category = "anchor",
                  fridayTitle = existing.fridayTitle,
                  fridayStartTimeMinute = existing.fridayStartTimeMinute,
                  fridayDurationMinutes = existing.fridayDurationMinutes,
                  fridayVoiceMessage = existing.fridayVoiceMessage,
                  fridayEndVoiceMessage = existing.fridayEndVoiceMessage
                )
                !hasRegular && hasFriday -> existing.copy(
                  category = "anchor",
                  fridayTitle = parsed.fridayTitle,
                  fridayStartTimeMinute = parsed.fridayStartTimeMinute,
                  fridayDurationMinutes = parsed.fridayDurationMinutes,
                  fridayVoiceMessage = parsed.fridayVoiceMessage,
                  fridayEndVoiceMessage = parsed.fridayEndVoiceMessage,
                  enableDnd = parsed.enableDnd,
                  dndDelayMinutes = parsed.dndDelayMinutes,
                  isSoundAlertEnabled = parsed.isSoundAlertEnabled,
                  enableHaptic = parsed.enableHaptic,
                  isVoiceEnabled = existing.isVoiceEnabled || parsed.isVoiceEnabled,
                  voiceVolume = parsed.voiceVolume,
                  customRingtoneUri = parsed.customRingtoneUri ?: existing.customRingtoneUri,
                  customRingtoneTitle = parsed.customRingtoneTitle ?: existing.customRingtoneTitle
                )
                else -> parsed
              }
            } else {
              parsed
            }
            if (idx >= 0) {
              currentAnchors[idx] = merged
            } else {
              currentAnchors.add(merged)
            }
          }
          SchedulerEngine.calculateAnchors(currentAnchors, _sleepDurationMinutes.value).also {
            _anchors.value = it
          }
        } else {
          null
        }

        val normalizedNewTasks = newTasks.map {
          sanitizeDynamicTaskForSave(
            it.copy(
              originalStartTimeMinute = it.originalStartTimeMinute ?: it.startTimeMinute,
              originalDurationMinutes = it.originalDurationMinutes ?: it.durationMinutes
            )
          )
        }
        val deletedExisting = _dynamicTasks.value.filter { it.isDeleted }
        val oldActiveTasks = if (replaceExisting) _dynamicTasks.value.filter { !it.isDeleted } else emptyList()
        val list = if (replaceExisting) {
          normalizedNewTasks + deletedExisting
        } else {
          _dynamicTasks.value.filter { !it.isDeleted } + normalizedNewTasks + deletedExisting
        }
        _dynamicTasks.value = list
        _deletedTasks.value = deletedExisting

        val (vaultStatus, syncState) = withContext(Dispatchers.IO) {
          if (syncedSleep != null) {
            repository.setSleepDurationMinutes(syncedSleep)
          }
          backupBufferMinutes?.let {
            repository.setBufferMinutes(_bufferMinutes.value)
          }
          recalculatedAnchors?.let {
            repository.saveAnchors(it)
          }
          oldActiveTasks.forEach {
            AutomationManager.cancelTaskAlarms(getApplication(), it.id)
            AutomationManager.releaseDndIfHeldByTask(getApplication(), it.id)
          }
          repository.saveDynamicTasks(list)
          AutomationManager.rescheduleAllAlarms(getApplication())
          autoSyncPublicBackupAndRefreshStatus()
        }
        _backupVaultStatus.value = vaultStatus
        _backupSyncState.value = syncState
      }
    }
  }

  fun stopActiveAutomation() {
    val activeTaskId = activeAutomation.value.taskId
    if (!activeTaskId.isNullOrBlank()) {
      AutomationManager.releaseDndIfHeldByTask(getApplication(), activeTaskId)
    } else {
      AutomationManager.setDndMode(getApplication(), false)
    }
    val intent = android.content.Intent(getApplication(), RoutineAutomationService::class.java).apply {
      action = RoutineAutomationService.ACTION_STOP_AUTOMATION
    }
    getApplication<Application>().startService(intent)
  }
}
