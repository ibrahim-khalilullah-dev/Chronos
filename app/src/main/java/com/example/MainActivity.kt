package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon as AndroidIcon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.RoutineTask
import com.example.model.WorkloadTier
import com.example.service.AutomationManager
import com.example.service.RoutineAutomationService
import com.example.ui.NavigationTab
import com.example.ui.RoutineViewModel
import com.example.ui.components.ChronosArchitectureGuideSheet
import com.example.ui.components.TaskModalBottomSheet
import com.example.ui.screens.AutomationCenterScreen
import com.example.ui.screens.ConsoleTerminalScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.TrashBinScreen
import com.example.ui.theme.AnchorGradientStart
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.OneUiSurface
import com.example.ui.theme.OneUiSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.workloadBackgroundBrush

const val ACTION_FORCE_DELETE_SHORTCUT = "com.example.ACTION_FORCE_DELETE_SHORTCUT"

class MainActivity : ComponentActivity() {
  private var pendingForceDeleteShortcut by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    registerForceDeleteShortcut()
    if (intent?.action == ACTION_FORCE_DELETE_SHORTCUT) {
      pendingForceDeleteShortcut = true
    }
    setContent {
      MyApplicationTheme {
        MainScreen(
          showForceDeleteDialog = pendingForceDeleteShortcut,
          onDismissForceDeleteDialog = { pendingForceDeleteShortcut = false }
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.action == ACTION_FORCE_DELETE_SHORTCUT) {
      pendingForceDeleteShortcut = true
    }
  }

  private fun registerForceDeleteShortcut() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
    try {
      val shortcutManager = getSystemService(ShortcutManager::class.java) ?: return
      val shortcutIntent = Intent(this, MainActivity::class.java).apply {
        action = ACTION_FORCE_DELETE_SHORTCUT
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val shortcut = ShortcutInfo.Builder(this, "force_delete_uninstall")
        .setShortLabel("Force Delete")
        .setLongLabel("Force Delete & Uninstall")
        .setIcon(AndroidIcon.createWithResource(this, android.R.drawable.ic_menu_delete))
        .setIntent(shortcutIntent)
        .build()
      shortcutManager.dynamicShortcuts = listOf(shortcut)
    } catch (_: Throwable) {}
  }

  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    if (event.action == KeyEvent.ACTION_DOWN &&
      (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
    ) {
      val stoppedServiceVoice = RoutineAutomationService.stopVoiceIfSpeaking(applicationContext)
      val stoppedPreviewVoice = AutomationManager.stopActivePreviewVoiceIfPlaying()
      if (stoppedServiceVoice || stoppedPreviewVoice) {
        return true
      }
    }
    return super.dispatchKeyEvent(event)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
  viewModel: RoutineViewModel = viewModel(),
  showForceDeleteDialog: Boolean = false,
  onDismissForceDeleteDialog: () -> Unit = {}
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current

  // State collectors
  val activeTab by viewModel.activeTab.collectAsState()
  val activeDay by viewModel.activeDay.collectAsState()
  val scheduleResult by viewModel.scheduleResult.collectAsState()
  val sleepDurationMinutes by viewModel.sleepDurationMinutes.collectAsState()
  val bufferMinutes by viewModel.bufferMinutes.collectAsState()
  val isDndGranted by viewModel.isDndGranted.collectAsState()
  val isBatteryOptimizationIgnored by viewModel.isBatteryOptimizationIgnored.collectAsState()
  val activeAutomation by viewModel.activeAutomation.collectAsState()
  val anchors by viewModel.anchors.collectAsState()
  val dynamicTasks by viewModel.dynamicTasks.collectAsState()
  val sortMode by viewModel.sortMode.collectAsState()
  val deletedTasks by viewModel.deletedTasks.collectAsState()
  val currentMinute by viewModel.currentMinute.collectAsState()
  val taskRatingHistory by viewModel.taskRatingHistory.collectAsState()
  val completedOccurrences7d by viewModel.completedOccurrences7d.collectAsState()
  val pendingCatchUpCount by viewModel.pendingCatchUpCount.collectAsState()
  val voicePresetId by viewModel.voicePresetId.collectAsState()
  val hasPendingEdits by viewModel.hasPendingEdits.collectAsState()
  val pendingImpactDiff by viewModel.pendingImpactDiff.collectAsState()
  val pendingDraftTasks by viewModel.pendingDraftTasks.collectAsState()
  val pendingDraftAnchors by viewModel.pendingDraftAnchors.collectAsState()
  val hasSmartAutoPlaceCandidate by viewModel.hasSmartAutoPlaceCandidate.collectAsState()
  val hasCompactCandidate by viewModel.hasCompactCandidate.collectAsState()
  val hasPerformedInitialAutoScroll by viewModel.hasPerformedInitialAutoScroll.collectAsState()
  val hasBackupStoragePermission by viewModel.hasBackupStoragePermission.collectAsState()
  val backupVaultStatus by viewModel.backupVaultStatus.collectAsState()
  val backupSyncState by viewModel.backupSyncState.collectAsState()
  val backupConflict by viewModel.backupConflict.collectAsState()
  val isHomeBackupSkipped by viewModel.isHomeBackupSkipped.collectAsState()
  val parkedTasks by viewModel.parkedTasks.collectAsState()
  val todayDateKey by viewModel.todayDateKey.collectAsState()
  val analyticsSummaries by viewModel.analyticsSummaries.collectAsState()
  val toastMessage by viewModel.toastMessage.collectAsState()
  val weeklyWorkloads by viewModel.weeklyWorkloads.collectAsState()
  val activeWorkloadTier = weeklyWorkloads[activeDay] ?: WorkloadTier.NO_WORK
  val timelineListState = rememberLazyListState()

  // Modal Sheet State
  var isModalOpen by remember { mutableStateOf(false) }
  var editingTask by remember { mutableStateOf<RoutineTask?>(null) }
  var editingTaskActiveFlexedMinutes by remember { mutableStateOf<Int?>(null) }
  var editingFromEngineTab by remember { mutableStateOf(false) }
  var showAddChooserSheet by remember { mutableStateOf(false) }
  var showArchitectureGuideSheet by remember { mutableStateOf(false) }

  // Runtime Notification Permission for Android 13+
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
    onResult = { /* Permission handled */ }
  )

  // Storage Access Framework (SAF) Folder Picker for Play-Safe Backup (Android 7-16)
  val backupFolderPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree(),
    onResult = { uri ->
      if (uri != null) {
        try {
          val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
          context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: SecurityException) {
        }
        viewModel.onBackupFolderGranted(uri)
      } else {
        viewModel.refreshPermissions()
        viewModel.syncBackupStorageOnResume()
      }
    }
  )

  val requestBackupStorageAccess: () -> Unit = {
    val initialUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      DocumentsContract.buildDocumentUri(
        "com.android.externalstorage.documents",
        "primary:Documents"
      )
    } else {
      null
    }
    backupFolderPickerLauncher.launch(initialUri)
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> viewModel.onUiForegrounded()
        Lifecycle.Event.ON_RESUME -> {
          viewModel.refreshPermissions()
          viewModel.syncBackupStorageOnResume()
        }
        Lifecycle.Event.ON_STOP -> viewModel.onUiBackgrounded()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      viewModel.onUiBackgrounded()
    }
  }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED
      ) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
    viewModel.refreshDndPermission()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(workloadBackgroundBrush(activeWorkloadTier))
  ) {
  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    bottomBar = {
      NavigationBar(
        modifier = Modifier
          .windowInsetsPadding(WindowInsets.navigationBars)
          .testTag("one_ui_bottom_navigation"),
        containerColor = OneUiSurface,
        contentColor = TextPrimary,
        tonalElevation = 6.dp
      ) {
        // Tab 1: Timeline
        NavigationBarItem(
          selected = activeTab == NavigationTab.TIMELINE,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showAddChooserSheet = false
            viewModel.selectTab(NavigationTab.TIMELINE)
          },
          icon = { Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "Timeline") },
          label = { Text("Timeline", fontSize = 11.sp) },
          colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Color.White,
            selectedTextColor = TextPrimary,
            indicatorColor = AnchorGradientStart,
            unselectedIconColor = TextSecondary,
            unselectedTextColor = TextSecondary
          ),
          modifier = Modifier.testTag("nav_tab_timeline")
        )

        // Tab 2: Single Unified "Add Task" Navigation Button (Requirement 1)
        NavigationBarItem(
          selected = showAddChooserSheet,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            showAddChooserSheet = !showAddChooserSheet
          },
          icon = {
            Icon(
              imageVector = Icons.Default.AddCircle,
              contentDescription = "Add Task",
              modifier = Modifier.size(24.dp)
            )
          },
          label = { Text("Add Task", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
          colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Color.White,
            selectedTextColor = Color(0xFF67E8F9),
            indicatorColor = AnchorGradientStart,
            unselectedIconColor = Color(0xFF67E8F9),
            unselectedTextColor = Color(0xFF67E8F9)
          ),
          modifier = Modifier.testTag("nav_tab_add_task")
        )

        // Tab 3: Automation Center
        NavigationBarItem(
          selected = activeTab == NavigationTab.AUTOMATION,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showAddChooserSheet = false
            viewModel.selectTab(NavigationTab.AUTOMATION)
            viewModel.refreshPermissions()
          },
          icon = { Icon(Icons.Default.Security, contentDescription = "Automation") },
          label = { Text("Automation", fontSize = 11.sp) },
          colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Color.White,
            selectedTextColor = TextPrimary,
            indicatorColor = AnchorGradientStart,
            unselectedIconColor = TextSecondary,
            unselectedTextColor = TextSecondary
          ),
          modifier = Modifier.testTag("nav_tab_automation")
        )

        // Tab 4: Sleep & Engine
        NavigationBarItem(
          selected = activeTab == NavigationTab.SETTINGS,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showAddChooserSheet = false
            viewModel.selectTab(NavigationTab.SETTINGS)
          },
          icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
          label = { Text("Engine", fontSize = 11.sp) },
          colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Color.White,
            selectedTextColor = TextPrimary,
            indicatorColor = AnchorGradientStart,
            unselectedIconColor = TextSecondary,
            unselectedTextColor = TextSecondary
          ),
          modifier = Modifier.testTag("nav_tab_settings")
        )
      }
    }
  ) { paddingValues ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = paddingValues.calculateBottomPadding())
    ) {
      when (activeTab) {
        NavigationTab.TIMELINE -> {
          val effectiveAnchors = pendingDraftAnchors ?: anchors
          val effectiveDynamics = pendingDraftTasks ?: dynamicTasks
          TimelineScreen(
            activeDay = activeDay,
            onSelectDay = { viewModel.setActiveDay(it) },
            scheduleResult = scheduleResult,
            sleepDurationMinutes = sleepDurationMinutes,
            currentMinute = currentMinute,
            isDndGranted = isDndGranted,
            activeAutomation = activeAutomation,
            sortMode = sortMode,
            deletedCount = deletedTasks.size,
            onSelectSortMode = { viewModel.setSortMode(it) },
            onQuickAdjustAnchor = { slotNum, delta ->
              viewModel.previewQuickAdjustAnchor(slotNum, delta)
            },
            onEditTask = { task ->
              editingFromEngineTab = false
              if (task.slotNumber != null) {
                editingTaskActiveFlexedMinutes = null
                editingTask = effectiveAnchors.firstOrNull { it.slotNumber == task.slotNumber } ?: task
              } else {
                val saved = effectiveDynamics.firstOrNull { it.id == task.id }
                val birthStart = task.originalStartTimeMinute
                  ?: saved?.originalStartTimeMinute
                  ?: saved?.startTimeMinute
                  ?: task.startTimeMinute
                val birthDur = task.originalDurationMinutes
                  ?: saved?.originalDurationMinutes
                  ?: saved?.durationMinutes
                  ?: task.durationMinutes
                editingTaskActiveFlexedMinutes = if (task.durationMinutes < birthDur) task.durationMinutes else null
                editingTask = task.copy(
                  originalStartTimeMinute = birthStart,
                  durationMinutes = birthDur,
                  originalDurationMinutes = birthDur
                )
              }
              isModalOpen = true
            },
            onMoveToTrash = { taskId ->
              viewModel.moveToTrash(taskId)
            },
            onOpenTrashBin = {
              viewModel.selectTab(NavigationTab.TRASH)
            },
            onStopAutomation = {
              viewModel.stopActiveAutomation()
            },
            onRefreshDndPermission = {
              viewModel.refreshDndPermission()
            },
            onRateTask = { task, rating ->
              viewModel.recordTaskRating(task, rating)
            },
            onDeleteBothFluidTwinParts = { twinId ->
              viewModel.deleteBothFluidTwinParts(twinId)
            },
            onDeleteTwinAndAbsorbTime = { toDeleteId, partnerId ->
              viewModel.deleteTwinAndAbsorbTime(toDeleteId, partnerId)
            },
            anchors = effectiveAnchors,
            hasPendingEdits = hasPendingEdits,
            pendingImpactDiff = pendingImpactDiff,
            onPreviewDragTaskMove = { taskId, targetMin, onWallHit ->
              viewModel.previewDragTaskMove(taskId, targetMin, onWallHit)
            },
            onPreviewVerticalDropMove = { taskId, dropTarget, onWallHit ->
              viewModel.previewVerticalDropMove(taskId, dropTarget, onWallHit)
            },
            onCommitPendingEdits = {
              viewModel.commitPendingEdits()
            },
            onDiscardPendingEdits = {
              viewModel.discardPendingEdits()
            },
            onCompactAndRescueSchedule = { onNoChanges ->
              viewModel.commitCompactAndRescueSchedule(onNoChanges)
            },
            hasCompactCandidate = hasCompactCandidate,
            hasSmartAutoPlaceCandidate = hasSmartAutoPlaceCandidate,
            onSmartAutoPlace = { onNoChanges ->
              viewModel.previewSmartAutoPlace(onNoChanges)
            },
            listState = timelineListState,
            hasPerformedInitialAutoScroll = hasPerformedInitialAutoScroll,
            onInitialAutoScrollPerformed = {
              viewModel.markInitialAutoScrollPerformed()
            },
            todayDateKey = todayDateKey,
            hasBackupStoragePermission = hasBackupStoragePermission,
            backupSyncState = backupSyncState,
            isHomeBackupSkipped = isHomeBackupSkipped,
            isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
            weeklyWorkloads = weeklyWorkloads,
            onRequestBackupStoragePermission = requestBackupStorageAccess,
            onRestoreBackupNow = { viewModel.restoreBackupFromPublicVault() },
            onTriggerBackupNow = { viewModel.triggerManualBackupNow() },
            onSkipHomeBackup = { viewModel.skipHomeBackupSetup() },
            onRequestBatteryOptimization = {
              viewModel.requestBatteryOptimizationExemption()
              viewModel.refreshPermissions()
            },
            taskRatingHistory = taskRatingHistory,
            parkedTasks = parkedTasks,
            onParkTaskInHoldShelf = { viewModel.parkTaskInHoldShelf(it) },
            onUnparkTaskAutoPlace = { viewModel.unparkTaskAutoPlace(it) },
            onUnparkTaskAtMinute = { taskId, minute -> viewModel.unparkTaskAtMinute(taskId, minute) },
            onAutoPlaceAllParkedAndCommit = { viewModel.autoPlaceAllParkedAndCommit() }
          )
        }

        NavigationTab.CONSOLE -> {
          ConsoleTerminalScreen(
            anchors = anchors,
            dynamicTasks = dynamicTasks,
            sleepDurationMinutes = sleepDurationMinutes,
            bufferMinutes = bufferMinutes,
            onApplyTasks = { newTasks, replaceAll, parsedAnchors, sleepMins, bufMins ->
              viewModel.applyBulkConsoleTasks(newTasks, replaceAll, parsedAnchors, sleepMins, bufMins)
              viewModel.selectTab(NavigationTab.TIMELINE)
            },
            onBack = {
              viewModel.selectTab(NavigationTab.TIMELINE)
            }
          )
        }

        NavigationTab.AUTOMATION -> {
          AutomationCenterScreen(
            isDndGranted = isDndGranted,
            isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
            activeAutomation = activeAutomation,
            onRefreshDndPermission = { viewModel.refreshPermissions() },
            onRequestBatteryOptimization = {
              viewModel.requestBatteryOptimizationExemption()
              viewModel.refreshPermissions()
            },
            onTestVoice = { task ->
              AutomationManager.startAutomationService(context, task)
            },
            onStopAutomation = { viewModel.stopActiveAutomation() },
            hasBackupStoragePermission = hasBackupStoragePermission,
            backupVaultStatus = backupVaultStatus,
            backupSyncState = backupSyncState,
            onRequestBackupStoragePermission = requestBackupStorageAccess,
            onTriggerBackupNow = { onResult ->
              viewModel.triggerManualBackupNow(navigateToTimeline = false) { _, msg -> onResult(msg) }
            },
            onRestoreBackupNow = { viewModel.restoreBackupFromPublicVault(navigateToTimeline = false) }
          )
        }

        NavigationTab.SETTINGS -> {
          val effectiveAnchors = pendingDraftAnchors ?: anchors
          val effectiveDynamics = pendingDraftTasks ?: dynamicTasks
          val slot1 = effectiveAnchors.firstOrNull { it.slotNumber == 1 }
          val slot2 = effectiveAnchors.firstOrNull { it.slotNumber == 2 }
          val allTasks = (effectiveAnchors + effectiveDynamics).filter { !it.isDeleted }
          SettingsScreen(
            sleepDurationMinutes = sleepDurationMinutes,
            bufferMinutes = bufferMinutes,
            slot1Task = slot1,
            slot2Task = slot2,
            deletedCount = deletedTasks.size,
            scheduledTasks = scheduleResult.scheduledTasks,
            allTasks = allTasks,
            onUpdateSleepDuration = { viewModel.updateSleepDuration(it) },
            onUpdateBufferMinutes = { viewModel.updateBufferMinutes(it) },
            onOpenTrashBin = { viewModel.selectTab(NavigationTab.TRASH) },
            onPauseTask = { id, isAnchor, slot, days, todayOnly, indef ->
              viewModel.pauseTask(id, isAnchor, slot, days, todayOnly, indef)
            },
            onResumeTask = { id, isAnchor, slot ->
              viewModel.resumeTask(id, isAnchor, slot)
            },
            taskRatingHistory = taskRatingHistory,
            selectedVoicePresetId = voicePresetId,
            onSelectVoicePreset = { viewModel.updateVoicePreset(it) },
            anchors = effectiveAnchors,
            dynamicTasks = effectiveDynamics,
            onEditTask = { task ->
              editingFromEngineTab = true
              if (task.slotNumber != null) {
                editingTaskActiveFlexedMinutes = null
                editingTask = effectiveAnchors.firstOrNull { it.slotNumber == task.slotNumber } ?: task
              } else {
                val saved = effectiveDynamics.firstOrNull { it.id == task.id }
                val birthStart = task.originalStartTimeMinute
                  ?: saved?.originalStartTimeMinute
                  ?: saved?.startTimeMinute
                  ?: task.startTimeMinute
                val birthDur = task.originalDurationMinutes
                  ?: saved?.originalDurationMinutes
                  ?: saved?.durationMinutes
                  ?: task.durationMinutes
                editingTaskActiveFlexedMinutes = if (task.durationMinutes < birthDur) task.durationMinutes else null
                editingTask = task.copy(
                  originalStartTimeMinute = birthStart,
                  durationMinutes = birthDur,
                  originalDurationMinutes = birthDur
                )
              }
              isModalOpen = true
            },
            todayDateKey = todayDateKey,
            completedOccurrences7d = completedOccurrences7d,
            pendingCatchUpCount = pendingCatchUpCount,
            onRateOccurrence = { occ, pct ->
              viewModel.recordOccurrenceRating(occ, pct)
            },
            hasPendingEdits = hasPendingEdits,
            pendingImpactDiff = pendingImpactDiff,
            hasSmartAutoPlaceCandidate = hasSmartAutoPlaceCandidate,
            onSmartAutoPlace = { onNoChanges ->
              viewModel.previewSmartAutoPlace(onNoChanges)
            },
            onCommitPendingEdits = { viewModel.commitPendingEdits() },
            onDiscardPendingEdits = { viewModel.discardPendingEdits() },
            analyticsSummaries = analyticsSummaries,
            onDeleteBackup = { clearCacheAndData ->
              viewModel.deleteBackupData(clearCacheAndLocalData = clearCacheAndData)
            }
          )
        }

        NavigationTab.TRASH -> {
          BackHandler { viewModel.selectTab(NavigationTab.TIMELINE) }
          TrashBinScreen(
            deletedTasks = deletedTasks,
            onRestoreTask = { viewModel.restoreFromTrash(it) },
            onPurgePermanently = { viewModel.purgePermanently(it) },
            onEmptyTrash = { viewModel.emptyTrash() },
            onBack = { viewModel.selectTab(NavigationTab.TIMELINE) }
          )
        }
      }

      // Luxury Minimalist Floating Speed-Dial Menu (Anchored above Bottom Navigation Bar)
      BackHandler(enabled = showAddChooserSheet) {
        showAddChooserSheet = false
      }

      if (showAddChooserSheet) {
        // Dimmed backdrop overlay
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null
            ) {
              showAddChooserSheet = false
            }
        )
      }

      AnimatedVisibility(
        visible = showAddChooserSheet,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 12.dp, start = 20.dp, end = 20.dp)
      ) {
        Surface(
          modifier = Modifier
            .widthIn(max = 280.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(20.dp)),
          color = Color(0xFF0A0D14),
          tonalElevation = 16.dp,
          shadowElevation = 16.dp,
          shape = RoundedCornerShape(20.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // 1. Manual Form Pill
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showAddChooserSheet = false
                editingFromEngineTab = false
                editingTask = null
                editingTaskActiveFlexedMinutes = null
                isModalOpen = true
              },
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF121622),
              border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("choose_manual_form_option")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF06B6D4).copy(alpha = 0.15f)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Default.EditNote,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(18.dp)
                  )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                  text = "Manual Form",
                  color = Color(0xFFF8FAFC),
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp
                )
              }
            }

            // 2. Terminal Pill
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showAddChooserSheet = false
                viewModel.selectTab(NavigationTab.CONSOLE)
              },
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF121622),
              border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("choose_terminal_console_option")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF8B5CF6).copy(alpha = 0.15f)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Default.Code,
                    contentDescription = null,
                    tint = Color(0xFFC4B5FD),
                    modifier = Modifier.size(18.dp)
                  )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                  text = "Terminal",
                  color = Color(0xFFF8FAFC),
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp
                )
              }
            }

            // 3. Documentation Pill
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showAddChooserSheet = false
                showArchitectureGuideSheet = true
              },
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF121622),
              border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("choose_architecture_guide_option")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF59E0B).copy(alpha = 0.15f)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = Color(0xFFFCD34D),
                    modifier = Modifier.size(18.dp)
                  )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                  text = "Documentation",
                  color = Color(0xFFF8FAFC),
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp
                )
              }
            }
          }
        }
      }

      // Visual GUI Form Modal Sheet
      if (isModalOpen) {
        val effectiveAnchors = pendingDraftAnchors ?: anchors
        val effectiveDynamics = pendingDraftTasks ?: dynamicTasks
        val slot2Start = effectiveAnchors.firstOrNull { it.slotNumber == 2 }?.startTimeMinute ?: 300
        TaskModalBottomSheet(
          initialTask = editingTask,
          activeFlexedMinutes = editingTaskActiveFlexedMinutes,
          onDismiss = {
            isModalOpen = false
            editingTask = null
            editingTaskActiveFlexedMinutes = null
            editingFromEngineTab = false
          },
          onSaveTask = { task ->
            viewModel.previewSaveDynamicTask(task, fromEngineTab = editingFromEngineTab)
          },
          onSaveFluidTwin = { request ->
            viewModel.previewSaveFluidTwin(request, fromEngineTab = editingFromEngineTab)
          },
          onSaveAnchorDetails = { slot, title, start, duration, voice, dnd, haptic, days, isVoice, notifTitle, notifBody, ringUri, ringTitle, isSoundAlert, friTitle, friStart, friDur, friVoice, volume, dndDelay ->
            viewModel.updateAnchorDetails(
              slotNumber = slot,
              title = title,
              startMinute = start,
              durationMinutes = duration,
              voiceMessage = voice,
              enableDnd = dnd,
              enableHaptic = haptic,
              selectedDays = days,
              isVoiceEnabled = isVoice,
              customNotificationTitle = notifTitle,
              customNotificationBody = notifBody,
              customRingtoneUri = ringUri,
              customRingtoneTitle = ringTitle,
              isSoundAlertEnabled = isSoundAlert,
              fridayTitle = friTitle,
              fridayStartTimeMinute = friStart,
              fridayDurationMinutes = friDur,
              fridayVoiceMessage = friVoice,
              voiceVolume = volume,
              dndDelayMinutes = dndDelay
            )
          },
          onSaveSlot5 = { title, voice, days, dnd, dndDelay ->
            viewModel.updateSlot5Protected(title, voice, days, dnd, dndDelay)
          },
          onSaveSlot5Detailed = { title, voice, days, dnd, dndDelay, hapticOn, voiceOn, volume, soundOn, ringUri, ringTitle ->
            viewModel.updateSlot5Protected(
              title = title,
              voiceMessage = voice,
              selectedDays = days,
              enableDnd = dnd,
              dndDelayMinutes = dndDelay,
              enableHaptic = hapticOn,
              isVoiceEnabled = voiceOn,
              voiceVolume = volume,
              isSoundAlertEnabled = soundOn,
              customRingtoneUri = ringUri,
              customRingtoneTitle = ringTitle
            )
          },
          onSaveAnchorComplete = { updatedAnchor ->
            viewModel.previewUpdateAnchorTask(updatedAnchor, fromEngineTab = editingFromEngineTab)
          },
          onMoveToTrash = { taskId ->
            viewModel.moveToTrash(taskId, commitImmediately = editingFromEngineTab)
          },
          slot2StartMinute = slot2Start,
          allDynamicTasks = effectiveDynamics.filter { !it.isDeleted },
          onAbsorbTwin = { toDelete, partner ->
            viewModel.deleteTwinAndAbsorbTime(toDelete, partner, commitImmediately = editingFromEngineTab)
          },
          onDeleteTwinBoth = { twinId ->
            viewModel.deleteBothFluidTwinParts(twinId, commitImmediately = editingFromEngineTab)
          },
          activeVoicePresetId = voicePresetId
        )
      }

      // Backup Conflict Dialog (when both local routine and external SAF backup contain differing data)
      backupConflict?.let { conflict ->
        AlertDialog(
          onDismissRequest = { viewModel.resolveBackupConflictKeepLocal() },
          title = {
            Text(
              text = "Backup Conflict Detected",
              color = TextPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 17.sp
            )
          },
          text = {
            val localDynamicCount = dynamicTasks.count { !it.isDeleted }
            Text(
              text = "The selected backup file (${conflict.dynamicTaskCount} tasks, ${conflict.anchorCount} anchors) differs from your current routine ($localDynamicCount tasks). Choose whether to restore the backup or keep and sync your current schedule.",
              color = TextSecondary,
              fontSize = 13.sp
            )
          },
          confirmButton = {
            Button(
              onClick = { viewModel.resolveBackupConflictRestore() },
              colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color.Black),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.testTag("backup_conflict_restore_button")
            ) {
              Text("Restore Backup", fontWeight = FontWeight.Bold)
            }
          },
          dismissButton = {
            TextButton(
              onClick = { viewModel.resolveBackupConflictKeepLocal() },
              modifier = Modifier.testTag("backup_conflict_keep_local_button")
            ) {
              Text("Keep Current & Update", color = TextSecondary)
            }
          },
          containerColor = OneUiSurfaceElevated,
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.testTag("backup_conflict_dialog")
        )
      }

      // In-App Architecture Guide Modal Sheet (Requirement 9)
      if (showArchitectureGuideSheet) {
        ChronosArchitectureGuideSheet(
          anchors = anchors,
          onDismiss = { showArchitectureGuideSheet = false }
        )
      }

      // Minimal 2-Second Bottom Action Toast Overlay (Backup updated / Routine & history restored)
      AnimatedVisibility(
        visible = toastMessage != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 18.dp, start = 20.dp, end = 20.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = Color(0xFF0A1424).copy(alpha = 0.96f),
          border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.65f)),
          shadowElevation = 10.dp,
          modifier = Modifier.testTag("backup_action_toast")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.CloudDone,
              contentDescription = null,
              tint = Color(0xFF34D399),
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = toastMessage.orEmpty(),
              color = Color(0xFFECFDF5),
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }

      if (showForceDeleteDialog) {
        ForceDeleteShortcutDialog(
          onConfirmUninstall = { forceClearAll ->
            onDismissForceDeleteDialog()
            if (forceClearAll) {
              viewModel.deleteBackupData(clearCacheAndLocalData = true) {
                launchAppUninstallIntent(context)
              }
            } else {
              launchAppUninstallIntent(context)
            }
          },
          onDismiss = onDismissForceDeleteDialog
        )
      }
    }
  }
  }
}

@Composable
fun ForceDeleteShortcutDialog(
  onConfirmUninstall: (forceClearCacheAndBackup: Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  var remainingSeconds by remember { mutableIntStateOf(5) }
  var forceClearCacheAndBackup by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    while (remainingSeconds > 0) {
      kotlinx.coroutines.delay(1000L)
      remainingSeconds -= 1
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("force_delete_shortcut_dialog"),
    containerColor = OneUiSurfaceElevated,
    shape = RoundedCornerShape(24.dp),
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.DeleteForever,
          contentDescription = null,
          tint = DangerRed,
          modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Force Delete & Uninstall",
          color = TextPrimary,
          fontWeight = FontWeight.Bold,
          fontSize = 18.sp
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Uninstall Chronos from this device. Your external storage backup will be preserved unless you enable Force Delete below.",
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
            .clickable { forceClearCacheAndBackup = !forceClearCacheAndBackup }
            .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Checkbox(
            checked = forceClearCacheAndBackup,
            onCheckedChange = { forceClearCacheAndBackup = it },
            colors = CheckboxDefaults.colors(
              checkedColor = DangerRed,
              uncheckedColor = TextSecondary,
              checkmarkColor = Color.White
            ),
            modifier = Modifier.testTag("force_delete_checkbox")
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Force Delete (Clear Cache & Backup)",
            color = TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirmUninstall(forceClearCacheAndBackup) },
        enabled = remainingSeconds == 0,
        colors = ButtonDefaults.buttonColors(
          containerColor = DangerRed,
          contentColor = Color.White,
          disabledContainerColor = Color(0xFF334155),
          disabledContentColor = Color(0xFF94A3B8)
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("force_delete_confirm_button")
      ) {
        Text(
          text = if (remainingSeconds > 0) "Uninstall (${remainingSeconds}s)" else "Uninstall",
          fontWeight = FontWeight.Bold
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("force_delete_close_button")
      ) {
        Text("Close", color = TextSecondary)
      }
    }
  )
}

private fun launchAppUninstallIntent(context: Context) {
  try {
    val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", context.packageName, null)).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    context.startActivity(intent)
  } catch (_: Exception) {}
}
