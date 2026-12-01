package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BackupSyncState
import com.example.engine.ScheduleImpactItem
import com.example.engine.ScheduleResult
import com.example.engine.SchedulerEngine
import com.example.engine.VerticalDropPreview
import com.example.engine.VerticalDropTarget
import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskRatingRecord
import com.example.model.TaskType
import com.example.model.WorkloadTier
import com.example.model.currentLocalDateIso
import com.example.service.ActiveAutomationState
import com.example.service.AutomationManager
import com.example.ui.TimelineSortMode
import com.example.ui.components.AnchorSlotCard
import com.example.ui.components.DynamicTaskCard
import com.example.ui.components.OverflowTaskCard
import com.example.ui.components.isTaskActiveAt
import com.example.ui.components.isTaskCompletedAt
import com.example.ui.theme.AnchorGradientStart
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DynamicGradientEnd
import com.example.ui.theme.DynamicGradientStart
import com.example.ui.theme.ElasticGradientStart
import com.example.ui.theme.OneUiBackground
import com.example.ui.theme.OneUiBorder
import com.example.ui.theme.OneUiSurfaceElevated
import com.example.ui.theme.SleepGradientStart
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.workloadAccentColor
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class TimelineDragAxis {
  UNDECIDED,
  HORIZONTAL_SCRUB,
  VERTICAL_REORDER
}

private data class HoveredDropVisual(
  val target: VerticalDropTarget,
  val preview: VerticalDropPreview,
  val dropShadowCenterY: Float,
  val splitIndex: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
  activeDay: RoutineDay,
  onSelectDay: (RoutineDay) -> Unit,
  scheduleResult: ScheduleResult,
  sleepDurationMinutes: Int,
  currentMinute: Int,
  isDndGranted: Boolean,
  activeAutomation: ActiveAutomationState,
  sortMode: TimelineSortMode,
  deletedCount: Int,
  onSelectSortMode: (TimelineSortMode) -> Unit,
  onQuickAdjustAnchor: (slotNumber: Int, deltaMinutes: Int) -> Unit,
  onEditTask: (RoutineTask) -> Unit,
  onMoveToTrash: (taskId: String) -> Unit,
  onOpenTrashBin: () -> Unit,
  onStopAutomation: () -> Unit,
  onRefreshDndPermission: () -> Unit,
  onRateTask: ((RoutineTask, Int) -> Unit)? = null,
  onDeleteBothFluidTwinParts: ((String) -> Unit)? = null,
  onDeleteTwinAndAbsorbTime: ((String, String) -> Unit)? = null,
  anchors: List<RoutineTask> = emptyList(),
  hasPendingEdits: Boolean = false,
  pendingImpactDiff: List<ScheduleImpactItem> = emptyList(),
  onPreviewDragTaskMove: ((taskId: String, targetStartMinute: Int, onAnchorWallHit: () -> Unit) -> Unit)? = null,
  onPreviewVerticalDropMove: ((taskId: String, dropTarget: VerticalDropTarget, onAnchorWallHit: () -> Unit) -> Unit)? = null,
  onCommitPendingEdits: (() -> Unit)? = null,
  onDiscardPendingEdits: (() -> Unit)? = null,
  onCompactAndRescueSchedule: ((onNoChanges: () -> Unit) -> Unit)? = null,
  hasCompactCandidate: Boolean = false,
  hasSmartAutoPlaceCandidate: Boolean = false,
  onSmartAutoPlace: ((onNoChanges: () -> Unit) -> Unit)? = null,
  listState: LazyListState = rememberLazyListState(),
  hasPerformedInitialAutoScroll: Boolean = false,
  onInitialAutoScrollPerformed: () -> Unit = {},
  todayDateKey: String = currentLocalDateIso(),
  hasBackupStoragePermission: Boolean = true,
  backupSyncState: BackupSyncState = BackupSyncState.IDENTICAL,
  isHomeBackupSkipped: Boolean = true,
  isBatteryOptimizationIgnored: Boolean = true,
  weeklyWorkloads: Map<RoutineDay, WorkloadTier> = emptyMap(),
  onRequestBackupStoragePermission: () -> Unit = {},
  onRestoreBackupNow: () -> Unit = {},
  onTriggerBackupNow: () -> Unit = {},
  onSkipHomeBackup: () -> Unit = {},
  onRequestBatteryOptimization: () -> Unit = {},
  taskRatingHistory: List<TaskRatingRecord> = emptyList(),
  parkedTasks: List<RoutineTask> = emptyList(),
  onParkTaskInHoldShelf: ((String) -> Unit)? = null,
  onUnparkTaskAutoPlace: ((String) -> Unit)? = null,
  onUnparkTaskAtMinute: ((String, Int) -> Unit)? = null,
  onAutoPlaceAllParkedAndCommit: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()

  // Real device calendar day dynamically updated with currentMinute / midnight rollover
  val systemToday = remember(currentMinute) {
    when (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)) {
      java.util.Calendar.SATURDAY -> RoutineDay.SATURDAY
      java.util.Calendar.SUNDAY -> RoutineDay.SUNDAY
      java.util.Calendar.MONDAY -> RoutineDay.MONDAY
      java.util.Calendar.TUESDAY -> RoutineDay.TUESDAY
      java.util.Calendar.WEDNESDAY -> RoutineDay.WEDNESDAY
      java.util.Calendar.THURSDAY -> RoutineDay.THURSDAY
      java.util.Calendar.FRIDAY -> RoutineDay.FRIDAY
      else -> RoutineDay.SATURDAY
    }
  }

  val isToday = (activeDay == systemToday)

  // State for Confirmation Dialogs
  var taskToDeleteConfirm by remember { mutableStateOf<RoutineTask?>(null) }
  var showCompactConfirmDialog by remember { mutableStateOf(false) }

  val freeGapsBeforeTaskId = remember(scheduleResult.scheduledTasks) {
    SchedulerEngine.computeTimelineFreeGaps(scheduleResult.scheduledTasks)
  }

  val showBackupOnboardingStep = !isHomeBackupSkipped &&
    (!hasBackupStoragePermission || backupSyncState == BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS)
  val showOnboardingCard = !isDndGranted || showBackupOnboardingStep || !isBatteryOptimizationIgnored

  // Header offset in LazyColumn items:
  // Item 0: OneUiHeader
  // Item 1 (if showOnboardingCard): HomeOnboardingCard
  // Item: Section Title "Daily Timeline & Anchors"
  val headerItemsOffset = 1 + (if (showOnboardingCard) 1 else 0) + 1

  // Real-time active running task (strictly evaluated only when viewing today)
  val activeTaskIndex = remember(scheduleResult.scheduledTasks, currentMinute, isToday) {
    if (!isToday) {
      -1
    } else {
      scheduleResult.scheduledTasks.indexOfFirst {
        isTaskActiveAt(it, currentMinute, isToday = true)
      }
    }
  }
  val activeLazyItemIndex = if (activeTaskIndex >= 0) headerItemsOffset + activeTaskIndex else -1

  // Auto-scroll to currently active running task strictly once per app session
  LaunchedEffect(activeLazyItemIndex) {
    if (!hasPerformedInitialAutoScroll && activeLazyItemIndex >= 0) {
      try {
        if (listState.layoutInfo.totalItemsCount <= activeLazyItemIndex) {
          snapshotFlow { listState.layoutInfo.totalItemsCount }
            .first { it > activeLazyItemIndex }
        }
        onInitialAutoScrollPerformed()
        listState.animateScrollToItem(activeLazyItemIndex)
      } catch (_: Exception) {}
    }
  }

  // Floating Jump Pill visibility states
  val showScrollToTop by remember(activeLazyItemIndex) {
    derivedStateOf {
      val firstVisible = listState.firstVisibleItemIndex
      if (activeLazyItemIndex >= 0) {
        firstVisible > activeLazyItemIndex
      } else {
        firstVisible > 2
      }
    }
  }

  val showScrollToActive by remember(activeLazyItemIndex) {
    derivedStateOf {
      val firstVisible = listState.firstVisibleItemIndex
      activeLazyItemIndex >= 0 && firstVisible < activeLazyItemIndex
    }
  }

  // Launcher-Grade Outer Overlay Drag-and-Drop State (Zero LazyColumn layout jumping)
  var draggedTask by remember { mutableStateOf<RoutineTask?>(null) }
  var draggedCardHeightPx by remember { mutableIntStateOf(0) }
  var fingerOffsetInCardY by remember { mutableFloatStateOf(0f) }
  var dragOverlayY by remember { mutableFloatStateOf(0f) }
  var pointerViewportY by remember { mutableFloatStateOf(0f) }
  var dragAxis by remember { mutableStateOf(TimelineDragAxis.UNDECIDED) }
  var horizontalScrubMinute by remember { mutableIntStateOf(0) }
  var activeScrubBounds by remember { mutableStateOf(0..1439) }
  var outerBoxWidthPx by remember { mutableIntStateOf(0) }
  var outerBoxHeightPx by remember { mutableIntStateOf(0) }
  var outerBoxTopInRootPx by remember { mutableFloatStateOf(-1f) }
  var lazyColumnTopInBoxPx by remember { mutableFloatStateOf(0f) }
  var listViewportHeightPx by remember { mutableIntStateOf(0) }
  val cardHeightsById = remember { mutableStateMapOf<String, Int>() }
  val cardTopsById = remember { mutableMapOf<String, Float>() }
  var openSlotSplitIndex by remember { mutableIntStateOf(-1) }
  var openSlotTopPx by remember { mutableFloatStateOf(-1f) }
  var lockedHoveredDrop by remember { mutableStateOf<HoveredDropVisual?>(null) }
  var isSettlingVerticalDrop by remember { mutableStateOf(false) }
  var settlingPhase by remember { mutableIntStateOf(0) } // 0 = idle, 1 = awaiting new schedule, 2 = gliding to settled cardTop
  var settlingAnimProgress by remember { mutableFloatStateOf(0f) }
  var settlingBaselineTasks by remember { mutableStateOf<List<RoutineTask>?>(null) }
  var lastClearWasCommit by remember { mutableStateOf(false) }
  var anchorWallToastVisible by remember { mutableStateOf(false) }
  var anchorWallHitCounter by remember { mutableIntStateOf(0) }
  var lastWallHitWasTwin by remember { mutableStateOf(false) }
  var optimalToastVisible by remember { mutableStateOf(false) }
  var optimalToastCounter by remember { mutableIntStateOf(0) }
  var showImpactDialog by remember { mutableStateOf(false) }
  var showParkedCommitGuardDialog by remember { mutableStateOf(false) }
  var selectedParkedTaskForDialog by remember { mutableStateOf<RoutineTask?>(null) }
  var pickTimeForParkedTask by remember { mutableStateOf<RoutineTask?>(null) }
  var holdZoneTopInBoxPx by remember { mutableFloatStateOf(-1f) }
  var holdZoneBottomInBoxPx by remember { mutableFloatStateOf(-1f) }
  val isHoveringHoldZone by remember {
    derivedStateOf {
      onParkTaskInHoldShelf != null &&
        draggedTask != null &&
        dragAxis == TimelineDragAxis.VERTICAL_REORDER &&
        settlingPhase != 2 &&
        holdZoneBottomInBoxPx > holdZoneTopInBoxPx &&
        pointerViewportY in holdZoneTopInBoxPx..holdZoneBottomInBoxPx
    }
  }

  val latestScheduledTasks by rememberUpdatedState(scheduleResult.scheduledTasks)
  val latestAnchors by rememberUpdatedState(anchors)
  val latestActiveDay by rememberUpdatedState(activeDay)
  val latestHeaderOffset by rememberUpdatedState(headerItemsOffset)
  val latestSortMode by rememberUpdatedState(sortMode)
  val latestOnParkTaskInHoldShelf by rememberUpdatedState(onParkTaskInHoldShelf)
  val latestIsHoveringHoldZone by rememberUpdatedState(isHoveringHoldZone)

  val nextCountdownLabel = remember(scheduleResult.scheduledTasks, currentMinute, isToday) {
    computeNextCountdownLabel(scheduleResult.scheduledTasks, currentMinute, isToday)
  }
  val showTopScrim by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
    }
  }

  // Two-phase silky-smooth vertical drop settling:
  // Phase 1: hold ghost source + open destination slot until updated scheduleResult arrives (or 180ms fallback).
  // Phase 2: snap destination slot closed, hide only the permanent target card (alpha = 0f),
  //          and smoothly glide the floating overlay onto cardTopsById[task.id] with scale/elevation settle.
  LaunchedEffect(isSettlingVerticalDrop, settlingPhase, scheduleResult.scheduledTasks) {
    if (isSettlingVerticalDrop && settlingPhase == 1 && scheduleResult.scheduledTasks !== settlingBaselineTasks) {
      lastClearWasCommit = true
      lockedHoveredDrop = null
      openSlotSplitIndex = -1
      openSlotTopPx = -1f
      settlingPhase = 2
    }
  }
  LaunchedEffect(isSettlingVerticalDrop, settlingPhase) {
    if (isSettlingVerticalDrop && settlingPhase == 1) {
      delay(180L)
      if (isSettlingVerticalDrop && settlingPhase == 1) {
        lastClearWasCommit = true
        lockedHoveredDrop = null
        openSlotSplitIndex = -1
        openSlotTopPx = -1f
        settlingPhase = 2
      }
    }
  }
  LaunchedEffect(settlingPhase) {
    if (settlingPhase != 2) return@LaunchedEffect
    val settlingTask = draggedTask
    if (settlingTask == null) {
      isSettlingVerticalDrop = false
      settlingPhase = 0
      settlingAnimProgress = 0f
      settlingBaselineTasks = null
      dragAxis = TimelineDragAxis.UNDECIDED
      cardTopsById.clear()
      return@LaunchedEffect
    }

    val startY = dragOverlayY
    val startNanos = withFrameNanos { it }
    val durationNs = 260_000_000L
    val capNs = 360_000_000L
    var frameCount = 0

    while (isSettlingVerticalDrop && settlingPhase == 2) {
      val nowNanos = withFrameNanos { it }
      frameCount++
      val elapsedNs = (nowNanos - startNanos).coerceAtLeast(0L)
      val t = (elapsedNs.toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)
      val eased = FastOutSlowInEasing.transform(t)
      settlingAnimProgress = eased
      val destY = cardTopsById[settlingTask.id]
      if (destY != null) {
        val currentY = startY + (destY - startY) * eased
        dragOverlayY = currentY
        val deltaPx = abs(destY - currentY)
        if ((t >= 1f || (frameCount >= 2 && deltaPx <= 1f && t >= 0.45f)) || elapsedNs >= capNs) {
          dragOverlayY = destY
          settlingAnimProgress = 1f
          break
        }
      } else if (elapsedNs >= capNs) {
        break
      }
    }

    isSettlingVerticalDrop = false
    settlingPhase = 0
    settlingAnimProgress = 0f
    settlingBaselineTasks = null
    draggedTask = null
    dragAxis = TimelineDragAxis.UNDECIDED
    lockedHoveredDrop = null
    openSlotSplitIndex = -1
    openSlotTopPx = -1f
    cardTopsById.clear()
  }

  // Hover Slot Calculation with Anti-Ping-Pong Hysteresis
  LaunchedEffect(draggedTask?.id, dragAxis) {
    if (draggedTask == null || dragAxis != TimelineDragAxis.VERTICAL_REORDER) {
      if (!isSettlingVerticalDrop) {
        lockedHoveredDrop = null
        openSlotSplitIndex = -1
        openSlotTopPx = -1f
      }
      return@LaunchedEffect
    }

    val spacingPx = with(density) { 14.dp.toPx() }
    val hysteresisPx = with(density) { 8.dp.toPx() }
    val dropPaddingPx = with(density) { 4.dp.toPx() }
    val anchorDropPaddingPx = with(density) { 6.dp.toPx() }

    snapshotFlow {
      Triple(
        dragOverlayY,
        pointerViewportY,
        listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
      )
    }.collect {
      if (isSettlingVerticalDrop) return@collect
      val task = draggedTask ?: return@collect
      val scheduled = latestScheduledTasks
      val currAnchors = latestAnchors
      val day = latestActiveDay
      val headerOff = latestHeaderOffset
      val layoutInfo = listState.layoutInfo
      val beforePad = layoutInfo.beforeContentPadding.toFloat()
      val floatingCenterY = dragOverlayY + draggedCardHeightPx / 2f

      if (latestIsHoveringHoldZone) {
        lockedHoveredDrop = null
        openSlotSplitIndex = -1
        openSlotTopPx = -1f
        return@collect
      }

      val visibleScheduled = layoutInfo.visibleItemsInfo.filter { info ->
        info.index in headerOff until (headerOff + scheduled.size)
      }
      if (visibleScheduled.isEmpty()) {
        lockedHoveredDrop = null
        return@collect
      }

      // Direct Swap Center 40% Band (works across anchor boundaries including HP tasks when capacity permits)
      val rawHoveredForSwap = visibleScheduled.firstOrNull { info ->
        val itemTask = scheduled[info.index - headerOff]
        val cardTop = cardTopsById[itemTask.id] ?: (lazyColumnTopInBoxPx + beforePad + info.offset)
        val cardH = (cardHeightsById[itemTask.id] ?: info.size).toFloat()
        floatingCenterY >= cardTop && floatingCenterY <= cardTop + cardH
      }
      if (rawHoveredForSwap != null) {
        val rawHoveredTask = scheduled[rawHoveredForSwap.index - headerOff]
        val rawCardTop = cardTopsById[rawHoveredTask.id] ?: (lazyColumnTopInBoxPx + beforePad + rawHoveredForSwap.offset)
        val rawCardH = (cardHeightsById[rawHoveredTask.id] ?: rawHoveredForSwap.size).toFloat()
        val inSwapCenterBand = floatingCenterY in (rawCardTop + rawCardH * 0.30f)..(rawCardTop + rawCardH * 0.70f)
        if (rawHoveredTask.id != task.id &&
          rawHoveredTask.type == TaskType.DYNAMIC &&
          rawHoveredTask.durationMinutes > 0 &&
          task.durationMinutes > 0 &&
          inSwapCenterBand &&
          SchedulerEngine.canDirectSwapTasks(
            allDynamicTasks = scheduled,
            scheduledTasks = scheduled,
            draggedTaskId = task.id,
            targetTaskId = rawHoveredTask.id,
            anchors = currAnchors,
            day = day
          )
        ) {
          val swapTarget = VerticalDropTarget.SwapWithTask(rawHoveredTask.id)
          val swapPreview = SchedulerEngine.previewVerticalDrop(
            allDynamicTasks = scheduled,
            scheduledTasks = scheduled,
            taskId = task.id,
            dropTarget = swapTarget,
            anchors = currAnchors,
            day = day
          )
          lockedHoveredDrop = HoveredDropVisual(
            target = swapTarget,
            preview = swapPreview,
            dropShadowCenterY = rawCardTop + rawCardH / 2f,
            splitIndex = -1
          )
          openSlotSplitIndex = -1
          openSlotTopPx = -1f
          return@collect
        }
      }

      val isHighPriorityLocked = task.isHighPriority && !task.isFluidTwin
      val activePartner = if (task.isFluidTwin && !task.fluidTwinId.isNullOrEmpty()) {
        scheduled.firstOrNull {
          it.id != task.id &&
            it.fluidTwinId == task.fluidTwinId &&
            !it.isDeleted &&
            !it.isCurrentlyPaused()
        }
      } else {
        null
      }
      val partnerWinKey = activePartner?.let {
        SchedulerEngine.getInterAnchorWindowKey(currAnchors, it.startTimeMinute, day)
      }
      val draggedWinKey = SchedulerEngine.getInterAnchorWindowKey(currAnchors, task.startTimeMinute, day)
      val enforceTwinExclusion = task.isFluidTwin && partnerWinKey != null && draggedWinKey != partnerWinKey

      val fenceBounds = if (isHighPriorityLocked || enforceTwinExclusion) {
        SchedulerEngine.findEnclosingAnchorBounds(
          currAnchors,
          task.originalStartTimeMinute ?: task.startTimeMinute,
          day
        )
      } else {
        0 to 1440
      }

      val candidateInfos = when {
        isHighPriorityLocked -> visibleScheduled.filter { info ->
          val itemTask = scheduled[info.index - headerOff]
          itemTask.type == TaskType.DYNAMIC && itemTask.startTimeMinute in fenceBounds.first until fenceBounds.second
        }
        enforceTwinExclusion -> visibleScheduled.filter { info ->
          val itemTask = scheduled[info.index - headerOff]
          if (itemTask.type != TaskType.DYNAMIC) {
            true
          } else {
            SchedulerEngine.getInterAnchorWindowKey(currAnchors, itemTask.startTimeMinute, day) != partnerWinKey
          }
        }
        else -> visibleScheduled
      }

      var isOutsideFence = false
      if (isHighPriorityLocked) {
        val pointerInListY = pointerViewportY - lazyColumnTopInBoxPx - beforePad
        val hitRaw = visibleScheduled.firstOrNull { info ->
          pointerInListY >= info.offset && pointerInListY <= info.offset + info.size
        }
        if (hitRaw != null) {
          val hitRawTask = scheduled[hitRaw.index - headerOff]
          if (hitRawTask.startTimeMinute !in fenceBounds.first until fenceBounds.second) {
            isOutsideFence = true
          }
        }
        if (candidateInfos.isNotEmpty()) {
          val firstTask = scheduled[candidateInfos.first().index - headerOff]
          val lastTask = scheduled[candidateInfos.last().index - headerOff]
          val firstTop = cardTopsById[firstTask.id] ?: (lazyColumnTopInBoxPx + beforePad + candidateInfos.first().offset)
          val lastTop = cardTopsById[lastTask.id] ?: (lazyColumnTopInBoxPx + beforePad + candidateInfos.last().offset)
          val lastH = (cardHeightsById[lastTask.id] ?: candidateInfos.last().size).toFloat()
          if (floatingCenterY < firstTop - hysteresisPx || floatingCenterY > lastTop + lastH + hysteresisPx) {
            isOutsideFence = true
          }
        }
      } else if (enforceTwinExclusion) {
        val pointerInListY = pointerViewportY - lazyColumnTopInBoxPx - beforePad
        val hitRaw = visibleScheduled.firstOrNull { info ->
          pointerInListY >= info.offset && pointerInListY <= info.offset + info.size
        }
        if (hitRaw != null) {
          val hitRawTask = scheduled[hitRaw.index - headerOff]
          if (hitRawTask.type == TaskType.DYNAMIC &&
            SchedulerEngine.getInterAnchorWindowKey(currAnchors, hitRawTask.startTimeMinute, day) == partnerWinKey
          ) {
            isOutsideFence = true
          }
        }
      }

      // Keep splitIndex locked while floatingCenterY stays within [openedSlotTop - 8dp .. openedSlotBottom + 8dp]
      val existingLocked = lockedHoveredDrop
      if (existingLocked != null && existingLocked.splitIndex >= 0 && !isOutsideFence) {
        val fullSlotHeight = draggedCardHeightPx.toFloat() + spacingPx
        val slotTop: Float? = if (existingLocked.splitIndex == openSlotSplitIndex && openSlotTopPx >= 0f) {
          openSlotTopPx
        } else if (existingLocked.splitIndex < scheduled.size) {
          visibleScheduled.firstOrNull { it.index - headerOff == existingLocked.splitIndex }
            ?.let { lazyColumnTopInBoxPx + beforePad + it.offset }
        } else if (scheduled.isNotEmpty()) {
          visibleScheduled.firstOrNull { it.index - headerOff == scheduled.lastIndex }
            ?.let { lazyColumnTopInBoxPx + beforePad + it.offset + it.size - fullSlotHeight }
        } else {
          null
        }
        if (slotTop != null) {
          val slotBottom = slotTop + fullSlotHeight
          if (floatingCenterY in (slotTop - hysteresisPx)..(slotBottom + hysteresisPx)) {
            return@collect
          }
        }
      }

      val hoveredInfo = candidateInfos.firstOrNull { info ->
        val itemTask = scheduled[info.index - headerOff]
        val cardTop = cardTopsById[itemTask.id] ?: (lazyColumnTopInBoxPx + beforePad + info.offset)
        val cardH = (cardHeightsById[itemTask.id] ?: info.size).toFloat()
        floatingCenterY >= cardTop && floatingCenterY <= cardTop + cardH
      } ?: candidateInfos.minByOrNull { info ->
        val itemTask = scheduled[info.index - headerOff]
        val cardTop = cardTopsById[itemTask.id] ?: (lazyColumnTopInBoxPx + beforePad + info.offset)
        val cardH = (cardHeightsById[itemTask.id] ?: info.size).toFloat()
        abs((cardTop + cardH / 2f) - floatingCenterY)
      }

      if (hoveredInfo == null) {
        if (isOutsideFence) {
          val minDur = if (task.isFluidTwin) task.fluidSafetyFloorMinutes.coerceAtLeast(1) else task.durationMinutes
          val minBlock = minDur + task.interTaskBufferMinutes.coerceIn(0, 30)
          val edgeStart = if (floatingCenterY < lazyColumnTopInBoxPx + listViewportHeightPx / 2f) {
            fenceBounds.first
          } else {
            (fenceBounds.second - minBlock).coerceAtLeast(fenceBounds.first)
          }
          val clampedSplit = if (candidateInfos.isNotEmpty()) {
            if (floatingCenterY < lazyColumnTopInBoxPx + listViewportHeightPx / 2f) {
              candidateInfos.first().index - headerOff
            } else {
              (candidateInfos.last().index - headerOff) + 1
            }
          } else {
            -1
          }
          val target = VerticalDropTarget.IntoGap(edgeStart)
          val preview = SchedulerEngine.previewVerticalDrop(
            allDynamicTasks = scheduled,
            scheduledTasks = scheduled,
            taskId = task.id,
            dropTarget = target,
            anchors = currAnchors,
            day = day
          ).copy(hitAnchorWall = true)
          lockedHoveredDrop = HoveredDropVisual(target, preview, floatingCenterY, clampedSplit)
        } else {
          lockedHoveredDrop = null
        }
        return@collect
      }

      val schedIdx = hoveredInfo.index - headerOff
      val hoveredTask = scheduled[schedIdx]
      val draggedIdxInSched = scheduled.indexOfFirst { it.id == task.id }
      if (hoveredTask.id == task.id && !isOutsideFence) {
        lockedHoveredDrop = null
        return@collect
      }

      val cardTop = cardTopsById[hoveredTask.id] ?: (lazyColumnTopInBoxPx + beforePad + hoveredInfo.offset)
      val cardHeight = (cardHeightsById[hoveredTask.id] ?: hoveredInfo.size).toFloat()
      val cardMid = cardTop + cardHeight / 2f
      val nextTask = scheduled.getOrNull(schedIdx + 1)
      val netGap = if (latestSortMode == TimelineSortMode.EARLIEST_START &&
        hoveredTask.type == TaskType.DYNAMIC &&
        nextTask != null
      ) {
        SchedulerEngine.computeNetFreeGapMinutes(hoveredTask, nextTask)
      } else {
        0
      }

      val computed: Triple<VerticalDropTarget, Float, Int>? = when {
        hoveredTask.type != TaskType.DYNAMIC -> {
          if (floatingCenterY < cardMid) {
            Triple(
              VerticalDropTarget.InsertBeforeTask(hoveredTask.id),
              cardTop - anchorDropPaddingPx,
              schedIdx
            )
          } else {
            Triple(
              VerticalDropTarget.InsertAfterTask(hoveredTask.id),
              cardTop + cardHeight + anchorDropPaddingPx,
              schedIdx + 1
            )
          }
        }
        netGap > 0 && floatingCenterY > cardTop + cardHeight -> {
          val effEnd = hoveredTask.startTimeMinute +
            hoveredTask.durationMinutes +
            hoveredTask.interTaskBufferMinutes.coerceIn(0, 30)
          val gapCenter = cardTop + cardHeight + ((hoveredInfo.size - cardHeight).coerceAtLeast(24f) / 2f)
          Triple(
            VerticalDropTarget.IntoGap(effEnd.coerceIn(0, 1439)),
            gapCenter,
            schedIdx + 1
          )
        }
        draggedIdxInSched >= 0 && schedIdx == draggedIdxInSched + 1 &&
          (hoveredTask.startTimeMinute - (task.startTimeMinute + task.durationMinutes + task.interTaskBufferMinutes.coerceIn(0, 30))) <= 15 -> {
          if (floatingCenterY >= cardTop + cardHeight * 0.30f) {
            Triple(
              VerticalDropTarget.InsertAfterTask(hoveredTask.id),
              cardTop + cardHeight + dropPaddingPx,
              schedIdx + 1
            )
          } else {
            null
          }
        }
        draggedIdxInSched >= 0 && schedIdx == draggedIdxInSched - 1 &&
          (task.startTimeMinute - (hoveredTask.startTimeMinute + hoveredTask.durationMinutes + hoveredTask.interTaskBufferMinutes.coerceIn(0, 30))) <= 15 -> {
          if (floatingCenterY <= cardTop + cardHeight * 0.70f) {
            Triple(
              VerticalDropTarget.InsertBeforeTask(hoveredTask.id),
              cardTop - dropPaddingPx,
              schedIdx
            )
          } else {
            null
          }
        }
        floatingCenterY < cardMid -> {
          Triple(
            VerticalDropTarget.InsertBeforeTask(hoveredTask.id),
            cardTop - dropPaddingPx,
            schedIdx
          )
        }
        else -> {
          Triple(
            VerticalDropTarget.InsertAfterTask(hoveredTask.id),
            cardTop + cardHeight + dropPaddingPx,
            schedIdx + 1
          )
        }
      }

      if (computed == null) {
        lockedHoveredDrop = null
        return@collect
      }

      val (target, shadowCenterY, splitIdx) = computed
      val rawPreview = SchedulerEngine.previewVerticalDrop(
        allDynamicTasks = scheduled,
        scheduledTasks = scheduled,
        taskId = task.id,
        dropTarget = target,
        anchors = currAnchors,
        day = day
      )
      val finalPreview = if (isOutsideFence) rawPreview.copy(hitAnchorWall = true) else rawPreview
      lockedHoveredDrop = HoveredDropVisual(
        target = target,
        preview = finalPreview,
        dropShadowCenterY = shadowCenterY,
        splitIndex = splitIdx
      )
    }
  }
  val latestHoveredDrop by rememberUpdatedState(lockedHoveredDrop)

  LaunchedEffect(anchorWallHitCounter) {
    if (anchorWallHitCounter > 0) {
      anchorWallToastVisible = true
      delay(1800L)
      anchorWallToastVisible = false
    }
  }
  LaunchedEffect(optimalToastCounter) {
    if (optimalToastCounter > 0) {
      optimalToastVisible = true
      delay(1800L)
      optimalToastVisible = false
    }
  }

  // Frame-Rate Independent Smooth Edge Auto-Scroll during Vertical Drag Reordering (60Hz/90Hz/120Hz)
  LaunchedEffect(draggedTask?.id, dragAxis) {
    if (draggedTask == null || dragAxis != TimelineDragAxis.VERTICAL_REORDER) return@LaunchedEffect
    val edgeThresholdPx = with(density) { 96.dp.toPx() }
    val minSpeedPxPerSec = with(density) { 260.dp.toPx() }
    val maxSpeedPxPerSec = with(density) { 980.dp.toPx() }
    var lastNanos = 0L
    while (draggedTask != null && dragAxis == TimelineDragAxis.VERTICAL_REORDER) {
      val frameNanos = withFrameNanos { it }
      val dtSeconds = if (lastNanos == 0L) {
        0f
      } else {
        ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
      }
      lastNanos = frameNanos
      if (dtSeconds > 0f) {
        val yInList = pointerViewportY - lazyColumnTopInBoxPx
        val h = listViewportHeightPx.toFloat()
        if (h > 0f) {
          when {
            yInList < edgeThresholdPx -> {
              val proximity = ((edgeThresholdPx - yInList) / edgeThresholdPx).coerceIn(0f, 1f)
              val speed = minSpeedPxPerSec + proximity * (maxSpeedPxPerSec - minSpeedPxPerSec)
              listState.scrollBy(-(speed * dtSeconds))
            }
            yInList > h - edgeThresholdPx -> {
              val proximity = ((yInList - (h - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0f, 1f)
              val speed = minSpeedPxPerSec + proximity * (maxSpeedPxPerSec - minSpeedPxPerSec)
              listState.scrollBy(speed * dtSeconds)
            }
          }
        }
      }
    }
  }

  val dragEnabled = onPreviewDragTaskMove != null || onPreviewVerticalDropMove != null
  val outerGestureModifier = if (dragEnabled) {
    Modifier.pointerInput(dragEnabled) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (isSettlingVerticalDrop) return@awaitEachGesture
        val scheduled = latestScheduledTasks
        val layoutInfo = listState.layoutInfo
        val headerOff = latestHeaderOffset
        val beforePad = layoutInfo.beforeContentPadding.toFloat()
        val pointerInListY = down.position.y - lazyColumnTopInBoxPx - beforePad

        val hitInfo = layoutInfo.visibleItemsInfo.firstOrNull { info ->
          info.index in headerOff until (headerOff + scheduled.size) &&
            pointerInListY >= info.offset &&
            pointerInListY <= info.offset + info.size
        } ?: return@awaitEachGesture

        val schedIdx = hitInfo.index - headerOff
        val hitTask = scheduled.getOrNull(schedIdx) ?: return@awaitEachGesture
        if (hitTask.type != TaskType.DYNAMIC) return@awaitEachGesture

        val hitCardTopInBox = lazyColumnTopInBoxPx + beforePad + hitInfo.offset
        val actualCardHeight = cardHeightsById[hitTask.id] ?: hitInfo.size
        val touchLocalY = down.position.y - hitCardTopInBox
        if (touchLocalY < 0f || touchLocalY > actualCardHeight) return@awaitEachGesture

        // Never intercept taps on the top-right Edit pencil IconButton
        val editZoneLeftPx = outerBoxWidthPx - with(density) { 80.dp.toPx() }
        val editZoneBottomPx = with(density) { 64.dp.toPx() }
        if (outerBoxWidthPx > 0 && down.position.x >= editZoneLeftPx && touchLocalY <= editZoneBottomPx) {
          return@awaitEachGesture
        }

        // Wait for long press without consuming events so taps & scrolling work 100% natively
        var cancelledBeforeLongPress = false
        val completedWait = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
              cancelledBeforeLongPress = true
              break
            }
          }
        }
        if (cancelledBeforeLongPress || completedWait != null) {
          return@awaitEachGesture
        }

        // Long-press confirmed
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        lastClearWasCommit = false
        isSettlingVerticalDrop = false
        settlingPhase = 0
        settlingAnimProgress = 0f
        settlingBaselineTasks = null

        val localScrubBounds = SchedulerEngine.computeHorizontalScrubBounds(
          task = hitTask,
          scheduledTasks = scheduled,
          anchors = latestAnchors,
          day = latestActiveDay
        )
        activeScrubBounds = localScrubBounds
        draggedTask = hitTask
        draggedCardHeightPx = actualCardHeight
        fingerOffsetInCardY = touchLocalY.coerceIn(0f, actualCardHeight.toFloat())
        pointerViewportY = down.position.y
        dragOverlayY = hitCardTopInBox
        dragAxis = TimelineDragAxis.UNDECIDED
        horizontalScrubMinute = hitTask.startTimeMinute

        var totalDx = 0f
        var totalDy = 0f
        var scrubAccumMin = 0f
        val axisLockPx = with(density) { 10.dp.toPx() }

        try {
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed) {
              change?.consume()
              break
            }
            val delta = change.position - change.previousPosition
            change.consume()

            totalDx += delta.x
            totalDy += delta.y

            if (dragAxis == TimelineDragAxis.UNDECIDED) {
              if (abs(totalDx) > axisLockPx && abs(totalDx) > abs(totalDy) * 1.15f) {
                dragAxis = TimelineDragAxis.HORIZONTAL_SCRUB
              } else if (abs(totalDy) > axisLockPx && abs(totalDy) > abs(totalDx) * 1.15f) {
                dragAxis = TimelineDragAxis.VERTICAL_REORDER
              }
            }

            if (dragAxis == TimelineDragAxis.HORIZONTAL_SCRUB) {
              if (localScrubBounds.last > localScrubBounds.first) {
                val speedPx = abs(delta.x)
                val sensitivity = when {
                  speedPx < 6f -> 0.18f
                  speedPx < 18f -> 0.48f
                  else -> 0.95f
                }
                scrubAccumMin += (delta.x / density.density) * sensitivity
                horizontalScrubMinute = (hitTask.startTimeMinute + scrubAccumMin.roundToInt())
                  .coerceIn(localScrubBounds.first, localScrubBounds.last)
              } else {
                horizontalScrubMinute = hitTask.startTimeMinute
              }
            } else {
              pointerViewportY = change.position.y
              val maxOverlayY = (outerBoxHeightPx - actualCardHeight).coerceAtLeast(0).toFloat()
              dragOverlayY = (change.position.y - fingerOffsetInCardY).coerceIn(0f, maxOverlayY)
            }
          }
        } finally {
          val releasedAxis = dragAxis
          val releasedScrubMin = horizontalScrubMinute
          val releasedDrop = latestHoveredDrop

          if (releasedAxis == TimelineDragAxis.HORIZONTAL_SCRUB) {
            draggedTask = null
            dragAxis = TimelineDragAxis.UNDECIDED
            lockedHoveredDrop = null
            cardTopsById.clear()
            if (releasedScrubMin != hitTask.startTimeMinute) {
              onPreviewDragTaskMove?.invoke(hitTask.id, releasedScrubMin) {
                lastWallHitWasTwin = hitTask.isFluidTwin
                anchorWallHitCounter++
              }
            }
          } else if (releasedAxis == TimelineDragAxis.VERTICAL_REORDER &&
            latestIsHoveringHoldZone &&
            latestOnParkTaskInHoldShelf != null
          ) {
            draggedTask = null
            dragAxis = TimelineDragAxis.UNDECIDED
            lockedHoveredDrop = null
            openSlotSplitIndex = -1
            openSlotTopPx = -1f
            cardTopsById.clear()
            latestOnParkTaskInHoldShelf?.invoke(hitTask.id)
          } else if (releasedAxis == TimelineDragAxis.VERTICAL_REORDER && releasedDrop != null) {
            if (releasedDrop.preview.hitAnchorWall) {
              lastWallHitWasTwin = hitTask.isFluidTwin
              anchorWallHitCounter++
            }
            settlingBaselineTasks = latestScheduledTasks
            settlingPhase = 1
            settlingAnimProgress = 0f
            isSettlingVerticalDrop = true
            if (onPreviewVerticalDropMove != null) {
              onPreviewVerticalDropMove.invoke(hitTask.id, releasedDrop.target) {
                lastWallHitWasTwin = hitTask.isFluidTwin
                anchorWallHitCounter++
              }
            } else {
              onPreviewDragTaskMove?.invoke(hitTask.id, releasedDrop.preview.previewStartMinute) {
                lastWallHitWasTwin = hitTask.isFluidTwin
                anchorWallHitCounter++
              }
            }
          } else {
            draggedTask = null
            dragAxis = TimelineDragAxis.UNDECIDED
            lockedHoveredDrop = null
            cardTopsById.clear()
          }
        }
      }
    }
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color.Transparent)
      .statusBarsPadding()
      .onGloballyPositioned { coords ->
        outerBoxTopInRootPx = coords.positionInRoot().y
      }
      .onSizeChanged {
        outerBoxWidthPx = it.width
        outerBoxHeightPx = it.height
      }
      .then(outerGestureModifier)
  ) {
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .onGloballyPositioned { coords ->
          lazyColumnTopInBoxPx = coords.positionInParent().y
        }
        .onSizeChanged { listViewportHeightPx = it.height },
      contentPadding = PaddingValues(
        top = if (parkedTasks.isNotEmpty()) 68.dp else 14.dp,
        start = 20.dp,
        end = 20.dp,
        bottom = 14.dp
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // One UI Reachability Header with 24h Ribbon & Sorting Controls
      item {
        OneUiHeader(
          activeDay = activeDay,
          systemToday = systemToday,
          onSelectDay = { day ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelectDay(day)
          },
          totalScheduledMinutes = scheduleResult.totalScheduledMinutes,
          scheduledCount = scheduleResult.scheduledTasks.size,
          overflowCount = scheduleResult.overflowTasks.size,
          deletedCount = deletedCount,
          scheduledTasks = scheduleResult.scheduledTasks,
          hasPendingEdits = hasPendingEdits,
          hasCompactCandidate = hasCompactCandidate,
          hasSmartAutoPlaceCandidate = hasSmartAutoPlaceCandidate && onSmartAutoPlace != null,
          hasCountdownPill = nextCountdownLabel != null,
          sortMode = sortMode,
          onSelectSortMode = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelectSortMode(it)
          },
          onCompactAndRescue = if (hasCompactCandidate && onCompactAndRescueSchedule != null) {
            {
              showCompactConfirmDialog = true
            }
          } else {
            null
          },
          onOpenTrashBin = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenTrashBin()
          },
          weeklyWorkloads = weeklyWorkloads
        )
      }

      // Single Sequential Permission & Backup Onboarding Card (DND -> Backup -> Battery)
      if (showOnboardingCard) {
        item {
          HomeOnboardingCard(
            isDndGranted = isDndGranted,
            hasBackupStoragePermission = hasBackupStoragePermission,
            backupSyncState = backupSyncState,
            isHomeBackupSkipped = isHomeBackupSkipped,
            isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
            onOpenDndSettings = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              AutomationManager.openDndSettings(context)
              onRefreshDndPermission()
            },
            onRequestBackupStorage = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onRequestBackupStoragePermission()
            },
            onRestoreBackup = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onRestoreBackupNow()
            },
            onBackupNow = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onTriggerBackupNow()
            },
            onSkipBackup = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSkipHomeBackup()
            },
            onRequestBatteryOptimization = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onRequestBatteryOptimization()
            }
          )
        }
      }

      // Section Title: Daily Timeline & Anchors
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Daily Timeline & Anchors",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${scheduleResult.totalScheduledMinutes / 60}h ${scheduleResult.totalScheduledMinutes % 60}m active",
            fontSize = 11.sp,
            color = TextSecondary,
            maxLines = 1
          )
        }
      }

      // Scheduled items: 7 Anchors and fitted Dynamic Tasks
      itemsIndexed(
        items = scheduleResult.scheduledTasks,
        key = { _, task -> task.id }
      ) { index, task ->
        val activeDrag = draggedTask
        val hoveredDrop = lockedHoveredDrop
        val isVerticalDropActive = activeDrag != null && dragAxis == TimelineDragAxis.VERTICAL_REORDER && settlingPhase != 2
        val isHorizontalScrubActive = activeDrag != null && dragAxis == TimelineDragAxis.HORIZONTAL_SCRUB
        val isTrackPosActive = (activeDrag != null && dragAxis == TimelineDragAxis.VERTICAL_REORDER) || isSettlingVerticalDrop
        val targetCardHeightDp = with(density) { draggedCardHeightPx.coerceAtLeast(0).toDp() }
        val isDropBeforeThisItem = isVerticalDropActive && hoveredDrop != null && hoveredDrop.splitIndex == index
        val isDropAtEndAfterLastItem = isVerticalDropActive &&
          index == scheduleResult.scheduledTasks.lastIndex &&
          hoveredDrop != null &&
          hoveredDrop.splitIndex == scheduleResult.scheduledTasks.size

        fun liveTaskFor(t: RoutineTask): RoutineTask {
          return if (isHorizontalScrubActive && activeDrag?.id == t.id) {
            t.copy(startTimeMinute = horizontalScrubMinute)
          } else {
            t
          }
        }

        val liveCurrentTask = liveTaskFor(task)
        val isScrubbingThisCard = isHorizontalScrubActive && activeDrag?.id == task.id
        val isCardActive = isTaskActiveAt(liveCurrentTask, currentMinute, isToday)
        val isCardCompleted = isTaskCompletedAt(liveCurrentTask, currentMinute, isToday)
        val cardCurrentMinute = if (isCardActive) currentMinute else -1
        val horizontalNudgePx = if (isScrubbingThisCard && activeScrubBounds.last > activeScrubBounds.first) {
          val span = (activeScrubBounds.last - activeScrubBounds.first).coerceAtLeast(1)
          val maxNudgePx = with(density) { 10.dp.toPx() }
          val progress = ((horizontalScrubMinute - task.startTimeMinute).toFloat() / minOf(span.toFloat(), 30f))
            .coerceIn(-1f, 1f)
          progress * maxNudgePx
        } else {
          0f
        }

        val trackCardPositionModifier = Modifier
          .onGloballyPositioned { coords ->
            if (coords.isAttached) {
              val h = coords.size.height
              if (cardHeightsById[task.id] != h) {
                cardHeightsById[task.id] = h
              }
              if (isTrackPosActive && outerBoxTopInRootPx >= 0f) {
                cardTopsById[task.id] = coords.positionInRoot().y - outerBoxTopInRootPx
              }
            }
          }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .animateItem(
              fadeInSpec = tween(200),
              fadeOutSpec = tween(200),
              placementSpec = spring(
                stiffness = Spring.StiffnessMediumLow,
                dampingRatio = Spring.DampingRatioLowBouncy
              )
            )
        ) {
          // Top Full-Sized Destination Drop Shadow Slot (expands cleanly at splitIndex == index)
          DestinationDropShadowSlot(
            visible = isDropBeforeThisItem,
            targetCardHeightDp = targetCardHeightDp,
            snapClose = lastClearWasCommit,
            draggedTitle = activeDrag?.title ?: "",
            isFluidTwin = activeDrag?.isFluidTwin == true,
            preview = hoveredDrop?.preview,
            durationMinutes = activeDrag?.durationMinutes ?: 0,
            onSlotTopPositioned = { slotRootY ->
              if (outerBoxTopInRootPx >= 0f) {
                openSlotSplitIndex = index
                openSlotTopPx = slotRootY - outerBoxTopInRootPx
              }
            }
          )

          when (liveCurrentTask.type) {
            TaskType.ANCHOR_SLEEP,
            TaskType.ANCHOR_STANDARD,
            TaskType.ANCHOR_ELASTIC -> {
              AnchorSlotCard(
                task = liveCurrentTask,
                sleepDurationMinutes = sleepDurationMinutes,
                currentMinute = cardCurrentMinute,
                isToday = isToday,
                todayDateKey = todayDateKey,
                taskRatingHistory = taskRatingHistory,
                isCompleted = isCardCompleted,
                onQuickAdjust = { delta ->
                  liveCurrentTask.slotNumber?.let { slot -> onQuickAdjustAnchor(slot, delta) }
                },
                onEditClick = { onEditTask(task) },
                onRateTask = { _, rating -> onRateTask?.invoke(task, rating) },
                modifier = trackCardPositionModifier
              )
            }
            TaskType.DYNAMIC -> {
              val isGhostSource = isVerticalDropActive && activeDrag?.id == task.id
              val isSettlingHiddenCard = settlingPhase == 2 && activeDrag?.id == task.id
              val isSwapTarget = isVerticalDropActive &&
                (hoveredDrop?.target as? VerticalDropTarget.SwapWithTask)?.targetTaskId == task.id
              Box(modifier = Modifier.fillMaxWidth()) {
                DynamicTaskCard(
                  task = liveCurrentTask,
                  currentMinute = cardCurrentMinute,
                  isToday = isToday,
                  todayDateKey = todayDateKey,
                  taskRatingHistory = taskRatingHistory,
                  isCompleted = isCardCompleted,
                  isDragging = isScrubbingThisCard,
                  isDragSourceGhost = isGhostSource,
                  onEditClick = { onEditTask(task) },
                  onDeleteClick = { taskToDeleteConfirm = task },
                  onRateTask = { _, rating -> onRateTask?.invoke(task, rating) },
                  modifier = trackCardPositionModifier.graphicsLayer {
                    translationX = horizontalNudgePx
                    alpha = if (isSettlingHiddenCard) 0f else 1f
                  }.let { baseMod ->
                    if (isSwapTarget) {
                      baseMod.border(2.dp, CyanAccent, RoundedCornerShape(24.dp))
                    } else {
                      baseMod
                    }
                  }
                )
                if (isSwapTarget) {
                  Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF0F172A).copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, CyanAccent),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                      .align(Alignment.Center)
                      .testTag("swap_target_badge_${task.id}")
                  ) {
                    Text(
                      text = "🔄 Swap with ${task.title}",
                      color = CyanAccent,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                  }
                }
              }
            }
          }

          // Corner Stopwatch Free-Time Gap Pill (Right-aligned capsule, ignoring 0m Fixed Reminders so pins never invent/split free gaps)
          if (sortMode == TimelineSortMode.EARLIEST_START && liveCurrentTask.durationMinutes > 0) {
            val nextTimedIndex = ((index + 1) until scheduleResult.scheduledTasks.size)
              .firstOrNull { scheduleResult.scheduledTasks[it].durationMinutes > 0 }
            if (nextTimedIndex != null) {
              val nextRawTask = scheduleResult.scheduledTasks[nextTimedIndex]
              val gapMinutes = if (isHorizontalScrubActive &&
                (activeDrag?.id == task.id || activeDrag?.id == nextRawTask.id)
              ) {
                SchedulerEngine.computeNetFreeGapMinutes(liveCurrentTask, liveTaskFor(nextRawTask))
              } else {
                freeGapsBeforeTaskId[nextRawTask.id] ?: 0
              }
              if (gapMinutes > 0) {
                val gh = gapMinutes / 60
                val gm = gapMinutes % 60
                val gapLabel = when {
                  gh > 0 && gm > 0 -> "${gh}h ${gm}m"
                  gh > 0 -> "${gh}h"
                  else -> "${gm}m"
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End
                ) {
                  Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF161E2E),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    modifier = Modifier.testTag("free_gap_indicator_${task.id}")
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = Color(0xFFCBD5E1),
                        modifier = Modifier.size(13.dp)
                      )
                      Spacer(modifier = Modifier.width(5.dp))
                      Text(
                        text = gapLabel,
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                      )
                    }
                  }
                }
              }
            }
          }

          // Bottom Full-Sized Destination Drop Shadow Slot (expands cleanly below last item when splitIndex == scheduled.size)
          if (index == scheduleResult.scheduledTasks.lastIndex) {
            DestinationDropShadowSlot(
              visible = isDropAtEndAfterLastItem,
              targetCardHeightDp = targetCardHeightDp,
              snapClose = lastClearWasCommit,
              draggedTitle = activeDrag?.title ?: "",
              isFluidTwin = activeDrag?.isFluidTwin == true,
              preview = hoveredDrop?.preview,
              durationMinutes = activeDrag?.durationMinutes ?: 0,
              isBottomSlot = true,
              onSlotTopPositioned = { slotRootY ->
                if (outerBoxTopInRootPx >= 0f) {
                  openSlotSplitIndex = scheduleResult.scheduledTasks.size
                  openSlotTopPx = slotRootY - outerBoxTopInRootPx
                }
              }
            )
          }
        }
      }

      // Empty State for Dynamic Tasks
      val dynamicCount = scheduleResult.scheduledTasks.count { it.type == TaskType.DYNAMIC }
      if (dynamicCount == 0) {
        item {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .border(BorderStroke(1.dp, OneUiBorder), RoundedCornerShape(22.dp)),
            color = OneUiSurfaceElevated
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = Color(0xFF67E8F9),
                modifier = Modifier.size(24.dp)
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "Open Schedule on ${activeDay.fullName}",
                  color = TextPrimary,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "Your 7 immutable anchors are running. Tap 'Add Task' in the bottom navigation bar to schedule dynamic blocks via Form or Terminal.",
                  color = TextSecondary,
                  fontSize = 11.sp,
                  lineHeight = 16.sp
                )
              }
            }
          }
        }
      }

      // Overflow Pool Section
      if (scheduleResult.overflowTasks.isNotEmpty()) {
        item {
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f)
            ) {
              Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = WarningAmber,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Overflow / Pending Tasks Pool (${scheduleResult.overflowTasks.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = WarningAmber
              )
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (hasSmartAutoPlaceCandidate && onSmartAutoPlace != null) {
                Surface(
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSmartAutoPlace { optimalToastCounter++ }
                  },
                  shape = RoundedCornerShape(10.dp),
                  color = WarningAmber.copy(alpha = 0.16f),
                  border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                  modifier = Modifier.testTag("overflow_smart_auto_place_button")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.AutoAwesome,
                      contentDescription = "Smart Auto-Place",
                      tint = WarningAmber,
                      modifier = Modifier.size(14.dp)
                    )
                    Text(
                      text = "Smart Fit",
                      color = WarningAmber,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold
                    )
                  }
                }
              }
              if (onCompactAndRescueSchedule != null) {
                Surface(
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCompactAndRescueSchedule {
                      optimalToastCounter++
                    }
                  },
                  shape = RoundedCornerShape(10.dp),
                  color = CyanAccent.copy(alpha = 0.16f),
                  border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                  modifier = Modifier.testTag("auto_fit_overflow_button")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.AutoAwesome,
                      contentDescription = "Auto-Fit Overflow",
                      tint = CyanAccent,
                      modifier = Modifier.size(14.dp)
                    )
                    Text(
                      text = "Auto-Fit",
                      color = CyanAccent,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold
                    )
                  }
                }
              }
            }
          }
        }

        itemsIndexed(
          items = scheduleResult.overflowTasks,
          key = { index, task -> "overflow_${task.id}_${task.startTimeMinute}_$index" }
        ) { _, task ->
          OverflowTaskCard(
            task = task,
            onEditClick = { onEditTask(task) }
          )
        }
      }

      // Bottom padding for navigation bar
      item {
        Spacer(modifier = Modifier.height(32.dp))
      }
    }

    // Pure Icon Floating Jump Pills
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(end = 20.dp, bottom = 24.dp),
      contentAlignment = Alignment.BottomEnd
    ) {
      // 1. Pure Icon "Scroll to Top" Button: displayed when scrolled down past active task
      androidx.compose.animation.AnimatedVisibility(
        visible = showScrollToTop,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }
      ) {
        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            coroutineScope.launch {
              listState.animateScrollToItem(0)
            }
          },
          shape = CircleShape,
          color = OneUiSurfaceElevated,
          border = BorderStroke(1.dp, AnchorGradientStart.copy(alpha = 0.6f)),
          shadowElevation = 8.dp,
          modifier = Modifier
            .size(48.dp)
            .testTag("jump_to_top_button")
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
          ) {
            Icon(
              imageVector = Icons.Default.KeyboardArrowUp,
              contentDescription = "Scroll to Top",
              tint = AnchorGradientStart,
              modifier = Modifier.size(24.dp)
            )
          }
        }
      }

      // 2. Pure Icon "Active Task" Button: displayed when viewing top items while active task is running
      androidx.compose.animation.AnimatedVisibility(
        visible = showScrollToActive && !showScrollToTop,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }
      ) {
        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            coroutineScope.launch {
              if (activeLazyItemIndex >= 0) {
                listState.animateScrollToItem(activeLazyItemIndex)
              }
            }
          },
          shape = CircleShape,
          color = OneUiSurfaceElevated,
          border = BorderStroke(1.dp, Color(0xFF67E8F9).copy(alpha = 0.6f)),
          shadowElevation = 8.dp,
          modifier = Modifier
            .size(48.dp)
            .testTag("jump_to_active_button")
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
          ) {
            Icon(
              imageVector = Icons.Default.GpsFixed,
              contentDescription = "Jump to Active Task",
              tint = Color(0xFF67E8F9),
              modifier = Modifier.size(22.dp)
            )
          }
        }
      }
    }

    // Top 48dp Vertical Fade Scrim behind pinned top-right glass capsule while scrolled
    val currentActiveDrag = draggedTask
    AnimatedVisibility(
      visible = showTopScrim && (hasPendingEdits || nextCountdownLabel != null) && currentActiveDrag == null,
      enter = fadeIn(tween(180)),
      exit = fadeOut(tween(180)),
      modifier = Modifier.align(Alignment.TopCenter)
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .background(
            Brush.verticalGradient(
              colors = listOf(
                OneUiBackground.copy(alpha = 0.92f),
                OneUiBackground.copy(alpha = 0.55f),
                Color.Transparent
              )
            )
          )
      )
    }

    // Sticky Top-Right Obsidian Glass Capsule (Drag Confirmation > Countdown)
    if (currentActiveDrag == null && (hasPendingEdits || nextCountdownLabel != null)) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 10.dp, end = 20.dp)
      ) {
        if (hasPendingEdits) {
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
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSmartAutoPlace { optimalToastCounter++ }
                  },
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
                onClick = {
                  if (parkedTasks.isNotEmpty()) {
                    showParkedCommitGuardDialog = true
                  } else {
                    onCommitPendingEdits?.invoke()
                  }
                },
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
        } else if (nextCountdownLabel != null) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F172A).copy(alpha = 0.90f),
            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f)),
            shadowElevation = 6.dp,
            modifier = Modifier.testTag("next_task_countdown_pill")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.Timer,
                contentDescription = null,
                tint = CyanAccent,
                modifier = Modifier.size(13.dp)
              )
              Text(
                text = nextCountdownLabel,
                color = CyanAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }
    }

    // Non-Destructive Hold / Park Shelf Bar pinned below top header when parkedTasks is non-empty
    if (currentActiveDrag == null && parkedTasks.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.94f),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
        shadowElevation = 8.dp,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .fillMaxWidth()
          .padding(top = 64.dp, start = 20.dp, end = 20.dp)
          .testTag("hold_park_shelf_bar")
      ) {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          items(parkedTasks, key = { "parked_${it.id}" }) { pTask ->
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedParkedTaskForDialog = pTask
              },
              shape = RoundedCornerShape(12.dp),
              color = CyanAccent.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.55f)),
              modifier = Modifier.testTag("parked_task_chip_${pTask.id}")
            ) {
              Text(
                text = "📌 ${pTask.title} (${pTask.formattedDuration})",
                color = TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
              )
            }
          }
        }
      }
    }

    // Floating Elevated Card Overlay (only during vertical reorder / two-phase settle so horizontal scrub keeps gap pills unobscured)
    val hoveredDropVisual = lockedHoveredDrop
    if (currentActiveDrag != null && dragAxis == TimelineDragAxis.VERTICAL_REORDER) {
      val displayFloatingTask = if (settlingPhase == 2) {
        scheduleResult.scheduledTasks.firstOrNull { it.id == currentActiveDrag.id } ?: currentActiveDrag
      } else {
        val previewStart = hoveredDropVisual?.preview?.previewStartMinute ?: currentActiveDrag.startTimeMinute
        if (previewStart != currentActiveDrag.startTimeMinute) {
          currentActiveDrag.copy(startTimeMinute = previewStart)
        } else {
          currentActiveDrag
        }
      }
      val overlayScale = if (settlingPhase == 2) 1.025f - (0.025f * settlingAnimProgress) else 1.025f
      val overlayShadow = if (settlingPhase == 2) (18f - (16f * settlingAnimProgress)).dp else 18.dp
      val isFloatingActive = isTaskActiveAt(displayFloatingTask, currentMinute, isToday)
      val isFloatingCompleted = isTaskCompletedAt(displayFloatingTask, currentMinute, isToday)

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .offset { IntOffset(0, dragOverlayY.roundToInt()) }
          .graphicsLayer {
            scaleX = overlayScale
            scaleY = overlayScale
          }
          .shadow(elevation = overlayShadow, shape = RoundedCornerShape(24.dp), clip = false)
          .testTag("floating_drag_card_overlay")
      ) {
        DynamicTaskCard(
          task = displayFloatingTask,
          currentMinute = if (isFloatingActive) currentMinute else -1,
          isToday = isToday,
          todayDateKey = todayDateKey,
          isCompleted = isFloatingCompleted,
          isDragging = settlingPhase != 2,
          onEditClick = {},
          onDeleteClick = null,
          onRateTask = null
        )
      }
    }

    // Top Floating Live Time Banner, Anchor Wall / Twin Exclusion Status Pill & Optimal Schedule Toast
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 10.dp, start = 20.dp, end = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      AnimatedVisibility(
        visible = currentActiveDrag != null && settlingPhase != 2,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 }
      ) {
        val activeDragSafe = currentActiveDrag ?: return@AnimatedVisibility
        val shownStart = when {
          dragAxis == TimelineDragAxis.HORIZONTAL_SCRUB -> horizontalScrubMinute
          dragAxis == TimelineDragAxis.VERTICAL_REORDER && hoveredDropVisual != null ->
            hoveredDropVisual.preview.previewStartMinute
          else -> activeDragSafe.startTimeMinute
        }
        val shownEnd = when {
          dragAxis == TimelineDragAxis.VERTICAL_REORDER && hoveredDropVisual != null ->
            hoveredDropVisual.preview.previewEndMinute
          else -> (shownStart + activeDragSafe.durationMinutes) % 1440
        }
        val showFencePill = hoveredDropVisual?.preview?.hitAnchorWall == true || anchorWallToastVisible
        val wallText = if (activeDragSafe.isFluidTwin) {
          "Twin parts must stay in separate anchor gaps"
        } else {
          "Anchor Wall"
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFF0F172A).copy(alpha = 0.96f),
          border = BorderStroke(1.5.dp, if (showFencePill) WarningAmber else CyanAccent),
          shadowElevation = 10.dp,
          modifier = Modifier.testTag("drag_live_time_overlay")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Schedule,
              contentDescription = null,
              tint = CyanAccent,
              modifier = Modifier.size(16.dp)
            )
            Text(
              text = activeDragSafe.title,
              color = TextPrimary,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold
            )
            val swapTargetId = (hoveredDropVisual?.target as? VerticalDropTarget.SwapWithTask)?.targetTaskId
            val swapTargetTitle = if (swapTargetId != null) {
              scheduleResult.scheduledTasks.firstOrNull { it.id == swapTargetId }?.title
            } else {
              null
            }
            val dragTimeText = when {
              swapTargetTitle != null -> "🔄 Swap with $swapTargetTitle"
              activeDragSafe.durationMinutes <= 0 -> "${RoutineTask.formatTime(shownStart)} • Reminder"
              else -> "${RoutineTask.formatTime(shownStart)} -> ${RoutineTask.formatTime(shownEnd)}"
            }
            Text(
              text = dragTimeText,
              color = CyanAccent,
              fontSize = 12.sp,
              fontWeight = FontWeight.ExtraBold
            )
            if (showFencePill) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = WarningAmber.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.7f)),
                modifier = Modifier.testTag("anchor_wall_toast")
              ) {
                Text(
                  text = wallText,
                  color = WarningAmber,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
              }
            }
          }
        }
      }

      AnimatedVisibility(
        visible = currentActiveDrag != null &&
          dragAxis == TimelineDragAxis.VERTICAL_REORDER &&
          settlingPhase != 2 &&
          onParkTaskInHoldShelf != null,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 }
      ) {
        val activeHover = isHoveringHoldZone
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = if (activeHover) Color(0xFF0E7490).copy(alpha = 0.96f) else Color(0xFF0F172A).copy(alpha = 0.92f),
          border = BorderStroke(
            width = if (activeHover) 2.dp else 1.dp,
            color = if (activeHover) Color(0xFF67E8F9) else CyanAccent.copy(alpha = 0.5f)
          ),
          shadowElevation = 10.dp,
          modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
              if (coords.isAttached && outerBoxTopInRootPx >= 0f) {
                val topInBox = coords.positionInRoot().y - outerBoxTopInRootPx
                holdZoneTopInBoxPx = topInBox
                holdZoneBottomInBoxPx = topInBox + coords.size.height
              }
            }
            .testTag("drag_to_hold_drop_zone")
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (activeHover) "📥 Release to Hold / Park" else "📥 Drop here to Hold / Park",
              color = if (activeHover) Color.White else CyanAccent,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }
      }

      AnimatedVisibility(
        visible = currentActiveDrag == null && anchorWallToastVisible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 }
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFF2B1215).copy(alpha = 0.95f),
          border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.8f)),
          shadowElevation = 8.dp,
          modifier = Modifier.testTag("anchor_wall_toast")
        ) {
          Text(
            text = if (lastWallHitWasTwin) "Twin parts must stay in separate anchor gaps" else "Anchor Wall",
            color = WarningAmber,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
          )
        }
      }

      AnimatedVisibility(
        visible = currentActiveDrag == null && optimalToastVisible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 }
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFF0F172A).copy(alpha = 0.96f),
          border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.75f)),
          shadowElevation = 8.dp,
          modifier = Modifier.testTag("optimal_schedule_toast")
        ) {
          Text(
            text = "Schedule already optimal",
            color = SuccessGreen,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
          )
        }
      }
    }
  }

  // Schedule Impact Preview AlertDialog (History icon in Pending Edits Header)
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
            if (parkedTasks.isNotEmpty()) {
              showParkedCommitGuardDialog = true
            } else {
              onCommitPendingEdits?.invoke()
            }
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

  // Parked Task Chip Quick-Action Dialog
  selectedParkedTaskForDialog?.let { pTask ->
    val origMin = pTask.originalStartTimeMinute ?: pTask.startTimeMinute
    AlertDialog(
      onDismissRequest = { selectedParkedTaskForDialog = null },
      title = {
        Text(
          text = "📌 ${pTask.title}",
          color = TextPrimary,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Choose how to return this ${pTask.formattedDuration} task back into your day:",
            color = TextSecondary,
            fontSize = 13.sp
          )
          Button(
            onClick = {
              selectedParkedTaskForDialog = null
              onUnparkTaskAutoPlace?.invoke(pTask.id)
            },
            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color.Black),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("parked_auto_place_button")
          ) {
            Text("⚡ Auto-Place in Open Gap", fontWeight = FontWeight.Bold)
          }
          Button(
            onClick = {
              selectedParkedTaskForDialog = null
              pickTimeForParkedTask = pTask
            },
            colors = ButtonDefaults.buttonColors(containerColor = OneUiSurfaceElevated, contentColor = TextPrimary),
            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("parked_pick_time_button")
          ) {
            Text("🕒 Pick Time", fontWeight = FontWeight.SemiBold)
          }
          Button(
            onClick = {
              selectedParkedTaskForDialog = null
              onUnparkTaskAtMinute?.invoke(pTask.id, origMin)
            },
            colors = ButtonDefaults.buttonColors(containerColor = OneUiSurfaceElevated, contentColor = TextPrimary),
            border = BorderStroke(1.dp, OneUiBorder),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("parked_restore_original_button")
          ) {
            Text("↩ Restore Original Position (${RoutineTask.formatTime(origMin)})", fontWeight = FontWeight.SemiBold)
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { selectedParkedTaskForDialog = null }) {
          Text("Cancel", color = TextSecondary)
        }
      },
      containerColor = OneUiSurfaceElevated,
      shape = RoundedCornerShape(24.dp),
      modifier = Modifier.testTag("parked_task_action_dialog")
    )
  }

  // TimePicker Dialog for Unparking at a chosen time
  pickTimeForParkedTask?.let { pTask ->
    val initMin = pTask.originalStartTimeMinute ?: pTask.startTimeMinute
    val timePickerState = rememberTimePickerState(
      initialHour = (initMin / 60).coerceIn(0, 23),
      initialMinute = (initMin % 60).coerceIn(0, 59),
      is24Hour = false
    )
    AlertDialog(
      onDismissRequest = { pickTimeForParkedTask = null },
      title = {
        Text(
          text = "🕒 Pick Time for ${pTask.title}",
          color = TextPrimary,
          fontWeight = FontWeight.Bold,
          fontSize = 16.sp
        )
      },
      text = {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          TimePicker(state = timePickerState)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val pickedMinute = timePickerState.hour * 60 + timePickerState.minute
            pickTimeForParkedTask = null
            onUnparkTaskAtMinute?.invoke(pTask.id, pickedMinute)
          },
          colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color.Black),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("parked_time_picker_confirm_button")
        ) {
          Text("Place Task", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { pickTimeForParkedTask = null }) {
          Text("Cancel", color = TextSecondary)
        }
      },
      containerColor = OneUiSurfaceElevated,
      shape = RoundedCornerShape(24.dp),
      modifier = Modifier.testTag("parked_time_picker_dialog")
    )
  }

  // Commit Guard Dialog when tasks remain parked in the Hold Shelf
  if (showParkedCommitGuardDialog && parkedTasks.isNotEmpty()) {
    AlertDialog(
      onDismissRequest = { showParkedCommitGuardDialog = false },
      title = {
        Text(
          text = "Parked Tasks Pending (${parkedTasks.size})",
          color = WarningAmber,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp
        )
      },
      text = {
        Text(
          text = "You still have ${parkedTasks.joinToString { it.title }} parked in the Hold Shelf. Auto-place them into open gaps before saving?",
          color = TextSecondary,
          fontSize = 13.sp
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showParkedCommitGuardDialog = false
            onAutoPlaceAllParkedAndCommit?.invoke()
          },
          colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.Black),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("parked_guard_auto_place_commit_button")
        ) {
          Text("Auto-Place All & Save", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TextButton(
            onClick = {
              showParkedCommitGuardDialog = false
              onDiscardPendingEdits?.invoke()
            },
            modifier = Modifier.testTag("parked_guard_discard_all_button")
          ) {
            Text("Discard All", color = DangerRed)
          }
          TextButton(
            onClick = { showParkedCommitGuardDialog = false },
            modifier = Modifier.testTag("parked_guard_keep_editing_button")
          ) {
            Text("Keep Editing", color = TextSecondary)
          }
        }
      },
      containerColor = OneUiSurfaceElevated,
      shape = RoundedCornerShape(24.dp),
      modifier = Modifier.testTag("parked_commit_guard_dialog")
    )
  }

  // Samsung One UI Styled Safe Delete / Fluid Twin Action Dialog
  taskToDeleteConfirm?.let { task ->
    val partnerTask = if (task.isFluidTwin && !task.fluidTwinId.isNullOrBlank()) {
      (scheduleResult.scheduledTasks + scheduleResult.overflowTasks).firstOrNull {
        it.fluidTwinId == task.fluidTwinId && it.id != task.id && !it.isDeleted
      }
    } else null

    if (task.isFluidTwin && !task.fluidTwinId.isNullOrBlank() && partnerTask != null) {
      // Specialized Fluid Twin Dialog
      AlertDialog(
        onDismissRequest = { taskToDeleteConfirm = null },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.CallSplit,
              contentDescription = null,
              tint = CyanAccent,
              modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Fluid Twin Task Action",
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
              fontSize = 18.sp
            )
          }
        },
        text = {
          Column {
            Text(
              text = "“${task.title}” is linked with “${partnerTask.title}” (Total Pool: ${task.fluidTotalPoolMinutes ?: (task.durationMinutes + partnerTask.durationMinutes)}m).",
              color = TextPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "Would you like to absorb this task's ${task.durationMinutes}m into “${partnerTask.title}”, or delete both parts completely?",
              color = TextSecondary,
              fontSize = 13.sp,
              lineHeight = 18.sp
            )
          }
        },
        confirmButton = {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val targetId = task.id
                val partnerId = partnerTask.id
                taskToDeleteConfirm = null
                if (onDeleteTwinAndAbsorbTime != null) {
                  onDeleteTwinAndAbsorbTime(targetId, partnerId)
                } else {
                  onMoveToTrash(targetId)
                }
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = CyanAccent,
                contentColor = Color.Black
              ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("absorb_twin_duration_button")
            ) {
              Text("Absorb Time into Partner", fontWeight = FontWeight.Bold)
            }

            Button(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val twinId = task.fluidTwinId!!
                taskToDeleteConfirm = null
                if (onDeleteBothFluidTwinParts != null) {
                  onDeleteBothFluidTwinParts(twinId)
                } else {
                  onMoveToTrash(task.id)
                }
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = DangerRed,
                contentColor = Color.White
              ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("delete_both_twin_parts_button")
            ) {
              Text("Delete Both Parts", fontWeight = FontWeight.Bold)
            }

            TextButton(
              onClick = { taskToDeleteConfirm = null },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("cancel_fluid_twin_dialog_button")
            ) {
              Text("Cancel", color = TextSecondary)
            }
          }
        },
        dismissButton = null,
        containerColor = OneUiSurfaceElevated,
        shape = RoundedCornerShape(24.dp)
      )
    } else {
      AlertDialog(
        onDismissRequest = { taskToDeleteConfirm = null },
        title = {
          Text(
            text = "Delete Task?",
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            fontSize = 18.sp
          )
        },
        text = {
          Text(
            text = "This task will be moved to the Trash Bin. You can restore it within 30 days.",
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              val id = task.id
              taskToDeleteConfirm = null
              onMoveToTrash(id)
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = DangerRed,
              contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("confirm_move_to_trash_button")
          ) {
            Text("Move to Trash", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(
            onClick = { taskToDeleteConfirm = null },
            modifier = Modifier.testTag("cancel_delete_task_button")
          ) {
            Text("Cancel", color = TextSecondary)
          }
        },
        containerColor = OneUiSurfaceElevated,
        shape = RoundedCornerShape(24.dp)
      )
    }
  }

  if (showCompactConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showCompactConfirmDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = CyanAccent,
            modifier = Modifier.size(20.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Compact & Optimize Schedule?",
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            fontSize = 18.sp
          )
        }
      },
      text = {
        Text(
          text = "This will tighten fragmented gaps inside anchor windows and automatically rescue any fitting overflow tasks.",
          color = TextSecondary,
          fontSize = 13.sp,
          lineHeight = 18.sp
        )
      },
      confirmButton = {
        Button(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            showCompactConfirmDialog = false
            onCompactAndRescueSchedule?.invoke {
              optimalToastCounter++
            }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = CyanAccent,
            contentColor = Color.Black
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("compact_confirm_apply_button")
        ) {
          Text("Compact", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showCompactConfirmDialog = false },
          modifier = Modifier.testTag("compact_confirm_cancel_button")
        ) {
          Text("Cancel", color = TextSecondary)
        }
      },
      containerColor = OneUiSurfaceElevated,
      shape = RoundedCornerShape(24.dp),
      modifier = Modifier.testTag("compact_confirm_dialog")
    )
  }
}

private fun computeNextCountdownLabel(
  scheduledTasks: List<RoutineTask>,
  currentMinute: Int,
  isToday: Boolean
): String? {
  if (!isToday || currentMinute < 0 || scheduledTasks.isEmpty()) return null
  val nextTaskToday = scheduledTasks
    .filter { it.startTimeMinute > currentMinute }
    .minByOrNull { it.startTimeMinute }
  val diff = if (nextTaskToday != null) {
    nextTaskToday.startTimeMinute - currentMinute
  } else {
    val earliestTomorrow = scheduledTasks.minByOrNull { it.startTimeMinute }
    if (earliestTomorrow != null) (earliestTomorrow.startTimeMinute + 1440) - currentMinute else 0
  }
  if (diff <= 0) return null
  val h = diff / 60
  val m = diff % 60
  return when {
    h > 0 && m > 0 -> "${h}h ${m}m"
    h > 0 -> "${h}h"
    else -> "${m}m"
  }
}

@Composable
fun OneUiHeader(
  activeDay: RoutineDay,
  systemToday: RoutineDay,
  onSelectDay: (RoutineDay) -> Unit,
  totalScheduledMinutes: Int,
  scheduledCount: Int,
  overflowCount: Int,
  deletedCount: Int,
  scheduledTasks: List<RoutineTask>,
  hasPendingEdits: Boolean = false,
  hasCompactCandidate: Boolean = false,
  hasSmartAutoPlaceCandidate: Boolean = false,
  hasCountdownPill: Boolean = false,
  sortMode: TimelineSortMode,
  onSelectSortMode: (TimelineSortMode) -> Unit,
  onCompactAndRescue: (() -> Unit)? = null,
  onOpenTrashBin: () -> Unit,
  weeklyWorkloads: Map<RoutineDay, WorkloadTier> = emptyMap()
) {
  val haptic = LocalHapticFeedback.current
  var sortMenuExpanded by remember { mutableStateOf(false) }

  val titleEndClearance = when {
    hasPendingEdits && hasSmartAutoPlaceCandidate -> 196.dp
    hasPendingEdits -> 152.dp
    hasCountdownPill -> 92.dp
    else -> 0.dp
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 8.dp, bottom = 8.dp)
  ) {
    // Top Row: App Title & Subtitle with right clearance for pinned top-right Countdown / Pending Controls
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(end = titleEndClearance)
    ) {
      Text(
        text = "Chronos",
        fontSize = when {
          hasPendingEdits && hasSmartAutoPlaceCandidate -> 26.sp
          hasPendingEdits -> 29.sp
          else -> 32.sp
        },
        fontWeight = FontWeight.ExtraBold,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = "Smart Dynamic Routine & Device Automation",
        fontSize = 13.sp,
        color = TextSecondary,
        fontWeight = FontWeight.Medium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Day Pills Selector (Sat to Fri): Fits all 7 pills on one screen with Today-Only Dot & Soft Colors
    Row(
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      RoutineDay.entries.forEach { day ->
        val isRealToday = day == systemToday
        val isSelected = day == activeDay
        val isFriday = day == RoutineDay.FRIDAY
        val workloadTier = weeklyWorkloads[day] ?: WorkloadTier.NO_WORK
        val workloadTint = workloadAccentColor(workloadTier)
        val fridayGoldBorder = Color(0xFFD4A843)
        val fridayGoldText = Color(0xFFF3DE9B)

        val (pillBorder, pillBackground, pillTextColor) = when {
          isFriday && isSelected && isRealToday -> Triple(
            BorderStroke(1.4.dp, Color(0xFF10B981).copy(alpha = 0.85f)),
            Color(0xFF10B981).copy(alpha = 0.16f),
            fridayGoldText
          )
          isFriday && isSelected && !isRealToday -> Triple(
            BorderStroke(1.4.dp, Color(0xFFF87171).copy(alpha = 0.78f)),
            fridayGoldBorder.copy(alpha = 0.10f),
            fridayGoldText
          )
          isFriday && !isSelected && isRealToday -> Triple(
            BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
            fridayGoldBorder.copy(alpha = 0.06f),
            fridayGoldText
          )
          isFriday -> Triple(
            BorderStroke(1.dp, fridayGoldBorder.copy(alpha = 0.42f)),
            fridayGoldBorder.copy(alpha = 0.06f),
            fridayGoldText
          )
          isSelected && isRealToday -> Triple(
            BorderStroke(1.4.dp, Color(0xFF10B981).copy(alpha = 0.85f)),
            Color(0xFF10B981).copy(alpha = 0.16f),
            Color.White
          )
          isSelected && !isRealToday -> Triple(
            BorderStroke(1.4.dp, Color(0xFFF87171).copy(alpha = 0.78f)),
            Color(0xFFEF4444).copy(alpha = 0.12f),
            Color.White
          )
          !isSelected && isRealToday -> Triple(
            BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
            Color(0xFF10B981).copy(alpha = 0.06f),
            Color(0xFFE2E8F0)
          )
          else -> Triple(
            BorderStroke(
              1.dp,
              if (workloadTier == WorkloadTier.NO_WORK) Color.White.copy(alpha = 0.08f) else workloadTint.copy(alpha = 0.22f)
            ),
            if (workloadTier == WorkloadTier.NO_WORK) Color(0xFF131822) else workloadTint.copy(alpha = 0.05f),
            TextSecondary
          )
        }

        Surface(
          modifier = Modifier
            .weight(if (isRealToday) 1.15f else 1f)
            .clip(RoundedCornerShape(14.dp))
            .border(pillBorder, RoundedCornerShape(14.dp))
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSelectDay(day)
            }
            .testTag("day_pill_${day.name.lowercase()}"),
          color = pillBackground,
          shape = RoundedCornerShape(14.dp)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = day.shortName,
              color = pillTextColor,
              fontWeight = when {
                isSelected || isRealToday -> FontWeight.Bold
                isFriday -> FontWeight.SemiBold
                else -> FontWeight.Medium
              },
              fontSize = 12.sp,
              maxLines = 1,
              softWrap = false
            )

            if (isRealToday) {
              Spacer(modifier = Modifier.width(3.dp))
              Box(
                modifier = Modifier
                  .size(5.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF10B981))
              )
            }
          }
        }
      }
    }

    // Inspected Day Contextual Indicator Banner (When user inspects a day other than real today)
    if (activeDay != systemToday) {
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFFEF4444).copy(alpha = 0.12f))
          .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
          .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(Color(0xFFEF4444))
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Inspecting ${activeDay.fullName} • Today is ${systemToday.fullName}",
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFFFCA5A5)
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 24h Timeline Visual Ribbon
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp)),
      color = OneUiSurfaceElevated
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(text = "24-Hour Cycle Map", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (hasCompactCandidate && onCompactAndRescue != null) {
              Row(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(CyanAccent.copy(alpha = 0.14f))
                  .border(1.dp, CyanAccent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCompactAndRescue()
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("compact_schedule_button"),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.AutoAwesome,
                  contentDescription = "Compact Schedule",
                  tint = CyanAccent,
                  modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Compact",
                  color = CyanAccent,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }

            // Sorting Dropdown Chip (Requirement 2)
            Box {
              Row(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(Color.White.copy(alpha = 0.08f))
                  .clickable { sortMenuExpanded = true }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("timeline_sort_chip"),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = AnchorGradientStart, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = sortMode.label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
              }

              DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
                modifier = Modifier.background(OneUiSurfaceElevated)
              ) {
                TimelineSortMode.entries.forEach { mode ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = mode.label,
                        color = if (mode == sortMode) AnchorGradientStart else TextPrimary,
                        fontWeight = if (mode == sortMode) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 12.sp
                      )
                    },
                    onClick = {
                      sortMenuExpanded = false
                      onSelectSortMode(mode)
                    }
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Visual Ribbon Bar (single Canvas draw pass with timed segments + 0m reminder marker pins)
        val cycleSegments = remember(scheduledTasks) {
          val timed = scheduledTasks.filter { it.durationMinutes > 0 }
          val raw = timed.map { task ->
            val segColor = when (task.type) {
              TaskType.ANCHOR_SLEEP -> SleepGradientStart
              TaskType.ANCHOR_ELASTIC -> ElasticGradientStart
              TaskType.ANCHOR_STANDARD -> AnchorGradientStart
              TaskType.DYNAMIC -> DynamicGradientStart
            }
            val w = (task.durationMinutes.toFloat() / 1440f).coerceAtLeast(0.01f)
            segColor to w
          }
          val totalW = raw.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(1f)
          raw.map { (c, w) -> c to (w / totalW) }
        }
        val reminderPinFractions = remember(scheduledTasks) {
          scheduledTasks
            .filter { it.durationMinutes <= 0 }
            .map { (it.startTimeMinute.coerceIn(0, 1439).toFloat() / 1440f) }
        }
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Color.White.copy(alpha = 0.08f))
        ) {
          var x = 0f
          val totalWidth = size.width
          val h = size.height
          for ((segColor, normFraction) in cycleSegments) {
            val segWidth = totalWidth * normFraction
            if (segWidth > 0f) {
              drawRect(
                color = segColor,
                topLeft = Offset(x, 0f),
                size = Size(segWidth, h)
              )
              x += segWidth
            }
          }
          val pinWidth = 2.dp.toPx()
          for (frac in reminderPinFractions) {
            val pinX = (frac * totalWidth).coerceIn(0f, (totalWidth - pinWidth).coerceAtLeast(0f))
            drawRect(
              color = CyanAccent,
              topLeft = Offset(pinX, 0f),
              size = Size(pinWidth, h)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Quick Metrics Strip (Frosted One UI 8.5 Luxury Aesthetic)
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(20.dp)),
      color = Color(0xFF121620)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
      ) {
        MetricItem(
          label = "7 Anchors",
          value = "Locked 🔒",
          dotColor = Color(0xFF818CF8),
          valueColor = Color(0xFFA5B4FC)
        )
        Box(
          modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(Color.White.copy(alpha = 0.08f))
        )
        MetricItem(
          label = "Scheduled",
          value = "$scheduledCount tasks",
          dotColor = Color(0xFF38BDF8),
          valueColor = Color(0xFFE2E8F0)
        )
        Box(
          modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(Color.White.copy(alpha = 0.08f))
        )
        MetricItem(
          label = "Overflow",
          value = if (overflowCount == 0) "Clear ✓" else "$overflowCount pending",
          dotColor = if (overflowCount == 0) Color(0xFF10B981) else WarningAmber,
          valueColor = if (overflowCount == 0) Color(0xFF34D399) else WarningAmber
        )
      }
    }
  }
}

@Composable
private fun MetricItem(label: String, value: String, dotColor: Color, valueColor: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(dotColor)
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = label,
        color = Color(0xFF94A3B8),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp
      )
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = value,
      color = valueColor,
      fontSize = 13.sp,
      fontWeight = FontWeight.Bold
    )
  }
}

@Composable
fun ActiveAutomationBanner(
  automationState: ActiveAutomationState,
  onStop: () -> Unit
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .border(BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.5f)), RoundedCornerShape(20.dp))
      .testTag("active_automation_banner"),
    color = Color(0xFF1E1B4B).copy(alpha = 0.85f)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = Icons.Default.RecordVoiceOver,
          contentDescription = null,
          tint = Color(0xFFA5B4FC),
          modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = automationState.taskTitle ?: "Automation Active",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp
            )
            if (automationState.isDndActive) {
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "• DND 🌙",
                color = WarningAmber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
          Text(
            text = automationState.notificationBody ?: automationState.voiceMessage ?: "Running routine task",
            color = Color(0xFFCBD5E1),
            fontSize = 11.sp,
            maxLines = 1
          )
        }
      }

      Button(
        onClick = onStop,
        colors = ButtonDefaults.buttonColors(
          containerColor = DangerRed,
          contentColor = Color.White
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.testTag("stop_automation_button")
      ) {
        Text("Stop & Revert", fontSize = 11.sp, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
fun HomeOnboardingCard(
  isDndGranted: Boolean,
  hasBackupStoragePermission: Boolean,
  backupSyncState: BackupSyncState,
  isHomeBackupSkipped: Boolean,
  isBatteryOptimizationIgnored: Boolean,
  onOpenDndSettings: () -> Unit,
  onRequestBackupStorage: () -> Unit,
  onRestoreBackup: () -> Unit,
  onBackupNow: () -> Unit,
  onSkipBackup: () -> Unit,
  onRequestBatteryOptimization: () -> Unit
) {
  val showBackupStep = !isHomeBackupSkipped &&
    (!hasBackupStoragePermission || backupSyncState == BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS)

  when {
    showBackupStep -> {
      val isRestoreMode = hasBackupStoragePermission && backupSyncState == BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS
      val accentColor = if (isRestoreMode) Color(0xFF38BDF8) else WarningAmber
      val titleText = when {
        !hasBackupStoragePermission -> "Select Backup Folder"
        isRestoreMode -> "Previous Backup Found"
        else -> "Sync Backup Vault"
      }
      val subtitleText = when {
        !hasBackupStoragePermission -> "Select Documents or Chronos folder for Play-safe backup"
        isRestoreMode -> "Restore your saved routine & ratings from your backup folder"
        else -> "Save your latest changes to your selected backup folder"
      }
      val primaryLabel = when {
        !hasBackupStoragePermission -> "Select Backup Folder"
        isRestoreMode -> "Restore"
        else -> "Backup Now"
      }
      val primaryTag = when {
        !hasBackupStoragePermission -> "grant_home_backup_storage_button"
        isRestoreMode -> "home_restore_backup_button"
        else -> "home_backup_now_button"
      }
      val primaryAction = when {
        !hasBackupStoragePermission -> onRequestBackupStorage
        isRestoreMode -> onRestoreBackup
        else -> onBackupNow
      }

      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(20.dp))
          .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)), RoundedCornerShape(20.dp))
          .testTag("home_onboarding_card"),
        color = accentColor.copy(alpha = 0.10f)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.CloudDone,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = titleText,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
              )
              Text(
                text = subtitleText,
                color = TextSecondary,
                fontSize = 11.sp
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
          ) {
            TextButton(
              onClick = onSkipBackup,
              modifier = Modifier.testTag("skip_home_backup_button")
            ) {
              Text("Skip for now", color = TextSecondary, fontSize = 11.sp)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
              onClick = primaryAction,
              colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color.Black
              ),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag(primaryTag)
            ) {
              Text(primaryLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    !isDndGranted -> {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(20.dp))
          .border(BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)), RoundedCornerShape(20.dp))
          .testTag("home_onboarding_card"),
        color = WarningAmber.copy(alpha = 0.12f)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.Security,
              contentDescription = null,
              tint = WarningAmber,
              modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "DND Policy Access Needed",
                color = WarningAmber,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
              )
              Text(
                text = "Grant permission for automatic Do Not Disturb mode switching",
                color = TextSecondary,
                fontSize = 11.sp
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          Button(
            onClick = onOpenDndSettings,
            colors = ButtonDefaults.buttonColors(
              containerColor = WarningAmber,
              contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("grant_dnd_permission_button")
          ) {
            Text("Enable", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    !isBatteryOptimizationIgnored -> {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(20.dp))
          .border(BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)), RoundedCornerShape(20.dp))
          .testTag("home_onboarding_card"),
        color = WarningAmber.copy(alpha = 0.12f)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.BatteryChargingFull,
              contentDescription = null,
              tint = WarningAmber,
              modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Battery Optimization Active",
                color = WarningAmber,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
              )
              Text(
                text = "Allow unrestricted background alarms for exact schedules",
                color = TextSecondary,
                fontSize = 11.sp
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          Button(
            onClick = onRequestBatteryOptimization,
            colors = ButtonDefaults.buttonColors(
              containerColor = WarningAmber,
              contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("home_whitelist_battery_button")
          ) {
            Text("Whitelist", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun DestinationDropShadowSlot(
  visible: Boolean,
  targetCardHeightDp: Dp,
  snapClose: Boolean,
  draggedTitle: String,
  isFluidTwin: Boolean = false,
  preview: VerticalDropPreview?,
  durationMinutes: Int,
  isBottomSlot: Boolean = false,
  onSlotTopPositioned: (Float) -> Unit
) {
  val spacingDp = 14.dp
  val targetTotalDp = if (visible && targetCardHeightDp > 0.dp) targetCardHeightDp + spacingDp else 0.dp
  val animatedTotalDp by animateDpAsState(
    targetValue = targetTotalDp,
    animationSpec = spring(
      stiffness = Spring.StiffnessMediumLow,
      dampingRatio = Spring.DampingRatioNoBouncy
    ),
    label = "drop_slot_height"
  )
  val displayTotalDp = if (!visible && snapClose) 0.dp else animatedTotalDp

  if (displayTotalDp > 1.dp) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .height(displayTotalDp)
        .onGloballyPositioned { coords ->
          if (visible && coords.isAttached) {
            onSlotTopPositioned(coords.positionInRoot().y)
          }
        }
    ) {
      if (isBottomSlot) {
        Spacer(modifier = Modifier.height(spacingDp))
      }
      val cardSpaceDp = (displayTotalDp - spacingDp).coerceAtLeast(0.dp)
      if (cardSpaceDp > 24.dp && preview != null) {
        val startLabel = RoutineTask.formatTime(preview.previewStartMinute)
        val endLabel = RoutineTask.formatTime(preview.previewEndMinute)
        val accentColor = if (preview.hitAnchorWall) WarningAmber else CyanAccent

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(cardSpaceDp)
            .clip(RoundedCornerShape(24.dp))
            .background(accentColor.copy(alpha = 0.12f))
            .drawWithCache {
              val radius = 24.dp.toPx()
              val stroke = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
              )
              onDrawBehind {
                drawRoundRect(
                  color = accentColor,
                  cornerRadius = CornerRadius(radius, radius),
                  style = stroke
                )
              }
            }
            .testTag("drop_shadow_indicator"),
          contentAlignment = Alignment.Center
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 16.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                text = draggedTitle,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
              )
              Surface(
                shape = RoundedCornerShape(50),
                color = accentColor.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f))
              ) {
                Text(
                  text = when {
                    preview.hitAnchorWall && isFluidTwin -> "Same-Gap Excluded"
                    preview.hitAnchorWall -> "Anchor Wall"
                    else -> "Drop here"
                  },
                  color = accentColor,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
              }
            }
            Text(
              text = "$startLabel → $endLabel • ${durationMinutes}m",
              color = accentColor,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }
      if (!isBottomSlot) {
        Spacer(modifier = Modifier.height(spacingDp))
      }
    }
  }
}

