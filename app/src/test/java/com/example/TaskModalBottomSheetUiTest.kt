package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskType
import com.example.service.AutomationManager
import com.example.ui.components.AnchorEditBottomSheet
import com.example.ui.components.TaskModalBottomSheet
import com.example.ui.screens.SettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TaskModalBottomSheetUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `editing existing single dynamic task hides split pill and keeps priority pill visible`() {
    val existingTask = RoutineTask(
      id = "edit_single_1",
      title = "Morning Focus",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540, // 09:00 AM
      originalStartTimeMinute = 540,
      durationMinutes = 20,
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = existingTask,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("header_priority_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("header_split_pill").assertDoesNotExist()
    composeTestRule.onNodeWithTag("duration_hours_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("duration_mins_input").assertIsDisplayed()
    composeTestRule.onNodeWithText("ENDING TIME").assertIsDisplayed()
    composeTestRule.onNodeWithText(RoutineTask.formatTime(560)).assertIsDisplayed()
  }

  @Test
  fun `creating new dynamic task keeps both priority and split pills visible`() {
    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = null,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("header_priority_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("header_split_pill").assertIsDisplayed()
    composeTestRule.onNodeWithText("ENDING TIME").assertIsDisplayed()
  }

  @Test
  fun `editing slot 1 anchor renders sleep window and solid Anchor pill without reverse bedtime info box`() {
    val slot1 = RoutineTask(
      id = "anchor_slot_1",
      title = "Sleep",
      type = TaskType.ANCHOR_SLEEP,
      slotNumber = 1,
      startTimeMinute = 1380,
      durationMinutes = 360
    )

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = slot1,
          slot2StartMinute = 300,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithText("Edit Sleep").assertIsDisplayed()
    composeTestRule.onNodeWithText("Anchor").assertIsDisplayed()
    composeTestRule.onNodeWithText("GALAXY ONE UI ENGINE").assertDoesNotExist()
    composeTestRule.onNodeWithText("SLEEP WINDOW").assertIsDisplayed()
    composeTestRule.onNodeWithText("11:00 PM → 05:00 AM (6h)").assertIsDisplayed()
    composeTestRule.onNodeWithText("TARGET SLEEP QUOTA").assertDoesNotExist()
    composeTestRule.onNodeWithText("REVERSE BEDTIME CALCULATION").assertDoesNotExist()
  }

  @Test
  fun `editing slot 5 anchor renders auto schedule and hardware grid without accordion buffer guarantee box`() {
    val slot5 = RoutineTask(
      id = "anchor_slot_5",
      title = "Break",
      type = TaskType.ANCHOR_ELASTIC,
      slotNumber = 5,
      startTimeMinute = 990,
      durationMinutes = 45
    )

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = slot5,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithText("Edit Break").assertIsDisplayed()
    composeTestRule.onNodeWithText("Anchor").assertIsDisplayed()
    composeTestRule.onNodeWithText("AUTO SCHEDULE").assertIsDisplayed()
    composeTestRule.onNodeWithText("GALAXY ONE UI ENGINE").assertDoesNotExist()
    composeTestRule.onNodeWithText("RECURRENCE SCHEDULE").performScrollTo()
    composeTestRule.onNodeWithTag("anchor_sound_switch").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("TASK ALERTS").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("AUTO DND").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("ACCORDION BUFFER GUARANTEE").assertDoesNotExist()
  }

  @Test
  fun `settings screen renders redesigned voice persona studio without category filter pills`() {
    var selectedPreset = "natural_female"

    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          selectedVoicePresetId = selectedPreset,
          onSelectVoicePreset = { selectedPreset = it }
        )
      }
    }

    composeTestRule.onNodeWithTag("voice_persona_card").performScrollTo().assertIsDisplayed()
    // Collapsed initially: presets & test input should not be shown until trigger tapped
    composeTestRule.onNodeWithTag("voice_persona_test_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("voice_dropdown_trigger").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // No category filter pills exist in v2.3 Voice Persona Studio
    composeTestRule.onNodeWithTag("voice_category_all").assertDoesNotExist()
    composeTestRule.onNodeWithTag("voice_category_female").assertDoesNotExist()
    composeTestRule.onNodeWithTag("voice_category_youth").assertDoesNotExist()
    composeTestRule.onNodeWithTag("voice_category_male").assertDoesNotExist()

    // Test input + Install Natural Voices pill are displayed
    composeTestRule.onNodeWithTag("voice_persona_test_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("install_natural_voices_pill").performScrollTo().assertIsDisplayed()
    // Bring the entire 310dp NestedScrollListBox inside the 470dp outer viewport before scrolling inside it
    composeTestRule.onNodeWithTag("settings_trash_bin_card").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_preset_natural_female").performScrollTo().assertIsDisplayed()

    // Scroll inside bounded NestedScrollListBox to deep_male and open confirmation dialog
    composeTestRule.onNodeWithTag("voice_preset_deep_male").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("voice_confirm_dialog").assertIsDisplayed()

    // Cancel keeps current preset unchanged
    composeTestRule.onNodeWithTag("voice_confirm_cancel_button").performClick()
    composeTestRule.onNodeWithTag("voice_confirm_dialog").assertDoesNotExist()
    assertEquals("natural_female", selectedPreset)

    // Re-open and confirm applies selected preset
    composeTestRule.onNodeWithTag("voice_preset_deep_male").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("voice_confirm_apply_button").performClick()
    composeTestRule.onNodeWithTag("voice_confirm_dialog").assertDoesNotExist()
    assertEquals("deep_male", selectedPreset)
  }

  @Test
  fun `single dynamic task enables DND delay stepper and displays single checkmark on save button`() {
    val existingTask = RoutineTask(
      id = "single_dnd_delay_1",
      title = "Deep Reading",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      originalStartTimeMinute = 540,
      durationMinutes = 45,
      enableDnd = true,
      dndDelayMinutes = 12,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    var savedTask: RoutineTask? = null

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = existingTask,
          onDismiss = {},
          onSaveTask = { savedTask = it },
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("anchor_dnd_delay_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("✓ Save & Apply Routine").assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(12, savedTask?.dndDelayMinutes)
  }

  @Test
  fun `slot 1 and slot 5 anchors unlock custom DND delay input when DND enabled`() {
    val slot5 = RoutineTask(
      id = "anchor_slot_5",
      title = "Break",
      type = TaskType.ANCHOR_ELASTIC,
      slotNumber = 5,
      startTimeMinute = 1015,
      durationMinutes = 65,
      enableDnd = true,
      dndDelayMinutes = 14
    )
    var savedSlot5Delay = -1

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = slot5,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> },
          onSaveSlot5Detailed = { _, _, _, _, delay, _, _, _, _, _, _ -> savedSlot5Delay = delay }
        )
      }
    }

    composeTestRule.onNodeWithTag("anchor_dnd_delay_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(14, savedSlot5Delay)
  }

  @Test
  fun `timeline screen displays countdown pill, free gap indicator in earliest mode, and pending edits dialog`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val t1 = RoutineTask(
      id = "ui_gap_t1",
      title = "Morning Deep Work",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420, // 07:00 AM - 08:00 AM (free gap 08:00..13:15 after)
      durationMinutes = 60,
      selectedDays = RoutineDay.allDays()
    )
    val result = com.example.engine.SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(t1),
      activeDay = RoutineDay.today()
    )
    val impact = listOf(
      com.example.engine.ScheduleImpactItem(
        taskId = "ui_gap_t1",
        title = "Morning Deep Work",
        oldStartMinute = 420,
        newStartMinute = 480,
        oldDurationMinutes = 60,
        newDurationMinutes = 60,
        statusChange = "Shifted 07:00 AM → 08:00 AM"
      )
    )

    var showPending by mutableStateOf(false)
    var committed = false

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.TimelineScreen(
          activeDay = RoutineDay.today(),
          onSelectDay = {},
          scheduleResult = result,
          sleepDurationMinutes = 360,
          currentMinute = 390, // 06:30 AM -> next task t1 at 07:00 AM => "30m"
          isDndGranted = true,
          activeAutomation = com.example.service.ActiveAutomationState(),
          sortMode = com.example.ui.TimelineSortMode.EARLIEST_START,
          deletedCount = 0,
          onSelectSortMode = {},
          onQuickAdjustAnchor = { _, _ -> },
          onEditTask = {},
          onMoveToTrash = {},
          onOpenTrashBin = {},
          onStopAutomation = {},
          onRefreshDndPermission = {},
          anchors = anchors,
          hasPendingEdits = showPending,
          pendingImpactDiff = impact,
          onCommitPendingEdits = { committed = true },
          onDiscardPendingEdits = { showPending = false }
        )
      }
    }

    // Normal mode: compact countdown pill & free gap indicator visible
    composeTestRule.onNodeWithTag("next_task_countdown_pill").assertIsDisplayed()
    composeTestRule.onNode(hasText("30m") and hasAnyAncestor(hasTestTag("next_task_countdown_pill"))).assertIsDisplayed()
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("free_gap_indicator_ui_gap_t1"))
    composeTestRule.onNodeWithTag("free_gap_indicator_ui_gap_t1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pending_edits_header_controls").assertDoesNotExist()

    // Pending mode: header swaps to 3-button History / Apply / Discard controls
    showPending = true
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToIndex(0)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("next_task_countdown_pill").assertDoesNotExist()
    composeTestRule.onNodeWithTag("pending_edits_header_controls").assertIsDisplayed()

    composeTestRule.onNodeWithTag("pending_impact_history_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("schedule_impact_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("impact_dialog_apply_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(true, committed)
  }

  @Test
  fun `timeline screen hides free gap badge when covered by inter-task buffer and wraps late-night header countdown`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    // t1 at 06:00-07:00 (360..420) with 15m buffer (effective end 435); t2 starts at 07:15 (435) -> net gap == 0 (NO badge!)
    // After t2 (07:15-07:45, 435..465, 0m buffer), Dhuhr starts at 13:15 (795) -> net gap == 330m ("5h 30m")!
    val t1 = RoutineTask(
      id = "buf_t1",
      title = "Morning Warmup",
      type = TaskType.DYNAMIC,
      startTimeMinute = 360,
      durationMinutes = 60,
      interTaskBufferMinutes = 15,
      selectedDays = RoutineDay.allDays()
    )
    val t2 = RoutineTask(
      id = "buf_t2",
      title = "Deep Focus",
      type = TaskType.DYNAMIC,
      startTimeMinute = 435,
      durationMinutes = 30,
      interTaskBufferMinutes = 0,
      selectedDays = RoutineDay.allDays()
    )
    val today = RoutineDay.today()
    val result = com.example.engine.SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(t1, t2),
      activeDay = today,
      interTaskBufferMinutes = 0
    )

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.TimelineScreen(
          activeDay = today,
          onSelectDay = {},
          scheduleResult = result,
          sleepDurationMinutes = 360,
          // Late at night: 23:30 (1410m). Earliest scheduled task tomorrow is Fajr at 05:00 AM (300m) -> 300 + 1440 - 1410 = 330m = "5h 30m"
          currentMinute = 1410,
          isDndGranted = true,
          activeAutomation = com.example.service.ActiveAutomationState(),
          sortMode = com.example.ui.TimelineSortMode.EARLIEST_START,
          deletedCount = 0,
          onSelectSortMode = {},
          onQuickAdjustAnchor = { _, _ -> },
          onEditTask = {},
          onMoveToTrash = {},
          onOpenTrashBin = {},
          onStopAutomation = {},
          onRefreshDndPermission = {},
          anchors = anchors
        )
      }
    }

    // Header countdown must wrap around to tomorrow's earliest task (Fajr at 05:00 -> 5h 30m)
    composeTestRule.onNodeWithTag("next_task_countdown_pill").assertIsDisplayed()
    composeTestRule.onNode(hasText("5h 30m") and hasAnyAncestor(hasTestTag("next_task_countdown_pill"))).assertIsDisplayed()

    // Scroll to buf_t2: free_gap_indicator_buf_t1 must NOT exist (15m distance is 100% covered by buf_t1's 15m buffer)
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("free_gap_indicator_buf_t2"))
    composeTestRule.onNodeWithTag("free_gap_indicator_buf_t2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("free_gap_indicator_buf_t1").assertDoesNotExist()
  }

  @Test
  fun `timeline screen pins countdown and pending controls while scrolling and exposes compact and auto-fit buttons`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    // Fill Gap 2-3 (335..795 = 460m) with a fenced 460m task so overflowTask goes into Overflow Pool
    val fullGap = RoutineTask(
      id = "ui_full_23",
      title = "Full Morning",
      type = TaskType.DYNAMIC,
      startTimeMinute = 335,
      durationMinutes = 460,
      isHighPriority = true,
      selectedDays = RoutineDay.allDays()
    )
    val overflowTask = RoutineTask(
      id = "ui_ov_task",
      title = "Overflow Candidate",
      type = TaskType.DYNAMIC,
      startTimeMinute = 360,
      durationMinutes = 30,
      isHighPriority = true,
      selectedDays = RoutineDay.allDays()
    )
    val result = com.example.engine.SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(fullGap, overflowTask),
      activeDay = RoutineDay.today()
    )

    var compactInvokedCount = 0
    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.TimelineScreen(
          activeDay = RoutineDay.today(),
          onSelectDay = {},
          scheduleResult = result,
          sleepDurationMinutes = 360,
          currentMinute = 310, // Before 05:35 -> countdown visible
          isDndGranted = true,
          activeAutomation = com.example.service.ActiveAutomationState(),
          sortMode = com.example.ui.TimelineSortMode.EARLIEST_START,
          deletedCount = 0,
          onSelectSortMode = {},
          onQuickAdjustAnchor = { _, _ -> },
          onEditTask = {},
          onMoveToTrash = {},
          onOpenTrashBin = {},
          onStopAutomation = {},
          onRefreshDndPermission = {},
          anchors = anchors,
          hasCompactCandidate = true,
          hasPerformedInitialAutoScroll = true,
          onCompactAndRescueSchedule = { onNoChanges ->
            compactInvokedCount++
            onNoChanges()
          }
        )
      }
    }

    // Compact button visible when hasCompactCandidate=true -> clicking opens confirmation dialog
    composeTestRule.onNodeWithTag("compact_schedule_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("compact_confirm_dialog").assertIsDisplayed()
    assertEquals(0, compactInvokedCount)
    composeTestRule.onNodeWithTag("compact_confirm_apply_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, compactInvokedCount)
    composeTestRule.onNodeWithTag("optimal_schedule_toast").assertIsDisplayed()

    // Scroll down to bottom Overflow Pool -> countdown pill remains pinned and visible, Auto-Fit button visible!
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("auto_fit_overflow_button"))
    composeTestRule.onNodeWithTag("auto_fit_overflow_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(2, compactInvokedCount)
    composeTestRule.onNodeWithTag("next_task_countdown_pill").assertIsDisplayed()
  }

  @Test
  fun `dynamic task card displays flexed duration and relocated badges when compressed or migrated`() {
    val flexedAndMovedTask = RoutineTask(
      id = "badge_t1",
      title = "Smart Migrated Sprint",
      type = TaskType.DYNAMIC,
      startTimeMinute = 1110, // 06:30 PM
      originalStartTimeMinute = 540, // 09:00 AM
      durationMinutes = 45,
      originalDurationMinutes = 60,
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.components.DynamicTaskCard(
          task = flexedAndMovedTask,
          currentMinute = 300,
          isToday = false,
          onEditClick = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("flexed_duration_badge_badge_t1").assertIsDisplayed()
    composeTestRule.onNodeWithText("⚡ 60m→45m").assertIsDisplayed()
    composeTestRule.onNodeWithTag("relocated_task_badge_badge_t1").assertIsDisplayed()
    composeTestRule.onNodeWithText("↪ ${RoutineTask.formatTime(540)}").assertIsDisplayed()
  }

  @Test
  fun `editing flexed task shows active flex hint, initializes birth duration, and preserves originalDurationMinutes on save`() {
    val birthTask = RoutineTask(
      id = "modal_flex_1",
      title = "Elastic Deep Work",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      originalStartTimeMinute = 540,
      durationMinutes = 60,
      originalDurationMinutes = 60,
      customFlexibilityMinutes = 15,
      toleranceMinutes = 15,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    var savedTask: RoutineTask? = null

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = birthTask,
          onDismiss = {},
          onSaveTask = { savedTask = it },
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> },
          activeFlexedMinutes = 45
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("modal_active_flex_hint").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("⚡ Auto-flexed to 45m today (Birth duration: 1h preserved)").performScrollTo().assertIsDisplayed()
    composeTestRule.onNode(hasText("1") and hasTestTag("duration_hours_input")).performScrollTo().assertIsDisplayed()
    composeTestRule.onNode(hasText("0") and hasTestTag("duration_mins_input")).performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(60, savedTask?.durationMinutes)
    assertEquals(60, savedTask?.originalDurationMinutes)
  }

  @Test
  fun `settings screen omits removed voice volume mode card and preserves persona and trash navigation`() {
    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("voice_persona_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_trash_bin_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_volume_mode_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("voice_mode_per_task_option").assertDoesNotExist()
    composeTestRule.onNodeWithTag("voice_mode_same_all_option").assertDoesNotExist()
    composeTestRule.onNodeWithTag("open_sound_settings_button").assertDoesNotExist()
  }

  @Test
  fun `task modal always displays per-task voice volume slider in single mode and preserves voiceVolume`() {
    val singleTask = RoutineTask(
      id = "mode_single_1",
      title = "Focus Read",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      durationMinutes = 30,
      isVoiceEnabled = true,
      voiceVolume = 0.45f,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    var savedSingle: RoutineTask? = null

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = singleTask,
          onDismiss = {},
          onSaveTask = { savedSingle = it },
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("test_voice_button_volume_slider").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0.45f, savedSingle?.voiceVolume ?: -1f, 0.001f)
  }

  @Test
  fun `task modal always displays per-session and anchor voice volume sliders`() {
    val twin1 = RoutineTask(
      id = "mode_twin_p1",
      title = "Twin Part 1",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      durationMinutes = 30,
      isFluidTwin = true,
      fluidTwinId = "twin_mode_test",
      fluidTwinPart = 1,
      fluidTotalPoolMinutes = 60,
      isVoiceEnabled = true,
      voiceVolume = 0.5f,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    val twin2 = RoutineTask(
      id = "mode_twin_p2",
      title = "Twin Part 2",
      type = TaskType.DYNAMIC,
      startTimeMinute = 840,
      durationMinutes = 30,
      isFluidTwin = true,
      fluidTwinId = "twin_mode_test",
      fluidTwinPart = 2,
      fluidTotalPoolMinutes = 60,
      isVoiceEnabled = true,
      voiceVolume = 0.7f,
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = twin1,
          allDynamicTasks = listOf(twin1, twin2),
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("session_1_test_voice_button_volume_slider").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("session_2_test_voice_button_volume_slider").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `anchor modal always displays regular and friday voice volume sliders when enabled`() {
    val slot3Anchor = RoutineTask(
      id = "anchor_slot_3",
      title = "Dhuhr",
      type = TaskType.ANCHOR_STANDARD,
      slotNumber = 3,
      startTimeMinute = 795,
      durationMinutes = 35,
      isVoiceEnabled = true,
      voiceVolume = 0.65f,
      fridayTitle = "Jumu'ah",
      fridayStartTimeMinute = 750,
      fridayDurationMinutes = 120,
      fridayVoiceMessage = "জুমার সময় হয়েছে।",
      selectedDays = RoutineDay.allDays()
    )

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = slot3Anchor,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("test_voice_button_volume_slider").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Friday Mode \uD83D\uDD4C").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("test_friday_voice_button_volume_slider").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `zero minute fixed reminder swaps flexibility buffer auto dnd for task auto delete and hides end voice`() {
    val zeroReminder = RoutineTask(
      id = "ui_zero_rem_1",
      title = "Vitamin Pill",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      originalStartTimeMinute = 540,
      durationMinutes = 0,
      originalDurationMinutes = 0,
      enableDnd = true,
      customFlexibilityMinutes = 15,
      toleranceMinutes = 15,
      interTaskBufferMinutes = 10,
      isVoiceEnabled = true,
      voiceMessage = "Take vitamins",
      endVoiceMessage = "Should be cleared",
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    var savedTask: RoutineTask? = null

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = zeroReminder,
          onDismiss = {},
          onSaveTask = { savedTask = it },
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Swaps out Flexibility, Buffer Time, and Auto DND for TASK ALERTS + TASK AUTO DELETE
    composeTestRule.onNodeWithText("BUFFER TIME").assertDoesNotExist()
    composeTestRule.onNodeWithText("FLEXIBLE").assertDoesNotExist()
    composeTestRule.onNodeWithText("AUTO DND").assertDoesNotExist()
    composeTestRule.onNodeWithTag("end_voice_message_input").assertDoesNotExist()
    composeTestRule.onNode(
      hasText("${RoutineTask.formatTime(540)} • Reminder (0m)")
    ).performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithText("TASK ALERTS").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("task_auto_delete_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("auto_delete_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auto_delete_days_input").performScrollTo()
      .performTextReplacement("14")

    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, savedTask?.durationMinutes)
    assertEquals(false, savedTask?.enableDnd)
    assertEquals(0, savedTask?.toleranceMinutes)
    assertEquals(0, savedTask?.interTaskBufferMinutes)
    assertEquals("", savedTask?.endVoiceMessage)
    assertEquals(true, savedTask?.isAutoDeleteEnabled)
    assertEquals(14, savedTask?.autoDeleteDays)
    assertEquals(true, savedTask?.autoDeleteExpiresAtMillis != null)
  }

  @Test
  fun `dynamic and friday slot 3 end voice messages save through callbacks`() {
    val timedDynamic = RoutineTask(
      id = "ui_end_voice_dyn",
      title = "Reading Block",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      originalStartTimeMinute = 540,
      durationMinutes = 30,
      originalDurationMinutes = 30,
      isVoiceEnabled = true,
      voiceMessage = "Start reading",
      endVoiceMessage = "",
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    var savedDynamic: RoutineTask? = null

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = timedDynamic,
          onDismiss = {},
          onSaveTask = { savedDynamic = it },
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("end_voice_message_input").performScrollTo()
      .performTextReplacement("Finish reading chapter")
    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("Finish reading chapter", savedDynamic?.endVoiceMessage)
  }

  @Test
  fun `friday slot 3 anchor preserves blank friday voice and saves friday end voice`() {
    val slot3 = RoutineTask(
      id = "anchor_slot_3",
      title = "Dhuhr",
      type = TaskType.ANCHOR_STANDARD,
      slotNumber = 3,
      startTimeMinute = 795,
      durationMinutes = 35,
      isVoiceEnabled = true,
      voiceMessage = "Dhuhr start",
      endVoiceMessage = "Dhuhr end",
      fridayTitle = "Jumu'ah",
      fridayStartTimeMinute = 750,
      fridayDurationMinutes = 120,
      fridayVoiceMessage = "",
      fridayEndVoiceMessage = "",
      selectedDays = RoutineDay.allDays()
    )
    var savedAnchor: RoutineTask? = null

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = slot3,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> },
          onSaveAnchorComplete = { savedAnchor = it }
        )
      }
    }

    composeTestRule.onNodeWithText("Friday Mode \uD83D\uDD4C").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("friday_end_voice_message_input").performScrollTo()
      .performTextReplacement("Jumuah ended cleanly")
    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals("Dhuhr end", savedAnchor?.endVoiceMessage)
    assertEquals("", savedAnchor?.fridayVoiceMessage)
    assertEquals("Jumuah ended cleanly", savedAnchor?.fridayEndVoiceMessage)
  }

  @Test
  fun `timeline screen renders timed and 0m tasks directly without quick filter bar and supports smart auto place`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val timedTask = RoutineTask(
      id = "tl_v16_timed",
      title = "Focus Sprint",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      originalStartTimeMinute = 420,
      durationMinutes = 45,
      originalDurationMinutes = 45,
      selectedDays = RoutineDay.allDays()
    )
    val zeroReminder = RoutineTask(
      id = "tl_v16_rem",
      title = "Hydrate Alert",
      type = TaskType.DYNAMIC,
      startTimeMinute = 500,
      originalStartTimeMinute = 500,
      durationMinutes = 0,
      originalDurationMinutes = 0,
      selectedDays = RoutineDay.allDays()
    )
    val full23 = RoutineTask(
      id = "tl_v16_full23",
      title = "Full Morning",
      type = TaskType.DYNAMIC,
      startTimeMinute = 550,
      originalStartTimeMinute = 550,
      durationMinutes = 245,
      originalDurationMinutes = 245,
      isHighPriority = true,
      selectedDays = RoutineDay.allDays()
    )
    val overflow = RoutineTask(
      id = "tl_v16_ov",
      title = "Blocked Task",
      type = TaskType.DYNAMIC,
      startTimeMinute = 560,
      originalStartTimeMinute = 560,
      durationMinutes = 45,
      originalDurationMinutes = 45,
      isHighPriority = true,
      selectedDays = RoutineDay.allDays()
    )
    val result = com.example.engine.SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(timedTask, zeroReminder, full23, overflow),
      activeDay = RoutineDay.today()
    )
    var smartFitCalls = 0

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.TimelineScreen(
          activeDay = RoutineDay.today(),
          onSelectDay = {},
          scheduleResult = result,
          sleepDurationMinutes = 360,
          currentMinute = 390,
          isDndGranted = true,
          activeAutomation = com.example.service.ActiveAutomationState(),
          sortMode = com.example.ui.TimelineSortMode.EARLIEST_START,
          deletedCount = 0,
          onSelectSortMode = {},
          onQuickAdjustAnchor = { _, _ -> },
          onEditTask = {},
          onMoveToTrash = {},
          onOpenTrashBin = {},
          onStopAutomation = {},
          onRefreshDndPermission = {},
          anchors = anchors,
          hasPendingEdits = true,
          pendingImpactDiff = emptyList(),
          hasSmartAutoPlaceCandidate = true,
          onSmartAutoPlace = { _ -> smartFitCalls++ }
        )
      }
    }

    composeTestRule.onNodeWithTag("pending_smart_auto_place_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, smartFitCalls)

    // Quick filter UI was cleanly removed in v1.7; 7d Ratings pill moved exclusively to Engine/Settings
    composeTestRule.onNodeWithTag("timeline_filter_toggle_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("timeline_type_filter_row").assertDoesNotExist()
    composeTestRule.onNodeWithTag("timeline_filter_chip_reminders").assertDoesNotExist()
    composeTestRule.onNodeWithTag("rating_catch_up_pill").assertDoesNotExist()

    // Both timed and 0m reminder tasks render directly on the timeline
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Focus Sprint"))
    composeTestRule.onNodeWithText("Focus Sprint").assertIsDisplayed()
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Hydrate Alert"))
    composeTestRule.onNodeWithText("Hydrate Alert").assertIsDisplayed()
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Fixed Reminder (0m)"))
    composeTestRule.onNodeWithText("Fixed Reminder (0m)").assertIsDisplayed()
  }

  @Test
  fun `settings screen overview defaults to All Days, uses single filter bar, formats 60m+, and invokes edit`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val pausedLongTask = RoutineTask(
      id = "ov_paused_long",
      title = "Deep Architecture",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 75,
      isPausedTodayOnly = true,
      pausedUntilDateMillis = System.currentTimeMillis() + 3_600_000L,
      selectedDays = RoutineDay.allDays()
    )
    val reminderTask = RoutineTask(
      id = "ov_zero_rem",
      title = "Eye Drop Alert",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600,
      durationMinutes = 0,
      selectedDays = setOf(RoutineDay.FRIDAY)
    )
    var editedTaskId: String? = null

    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          anchors = anchors,
          dynamicTasks = listOf(pausedLongTask, reminderTask),
          onEditTask = { editedTaskId = it.id }
        )
      }
    }

    // Defaults to "All Days" and single filter row (no duplicate category row)
    composeTestRule.onNodeWithTag("overview_day_filter_button").performScrollTo().assertIsDisplayed()
      .assert(hasText("All Days"))
    composeTestRule.onNodeWithTag("overview_category_filter_row").assertDoesNotExist()
    composeTestRule.onNodeWithTag("overview_type_filter_row").performScrollTo().performScrollToNode(hasTestTag("overview_type_paused"))
    composeTestRule.onNodeWithTag("overview_type_paused").assertIsDisplayed()

    // Paused task stays visible in Overview with >= 60m formatting ("1h 15m")
    composeTestRule.onNodeWithTag("routine_tasks_overview_card").performScrollTo()
    composeTestRule.onNodeWithTag("overview_task_row_ov_paused_long").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("1h 15m").performScrollTo().assertIsDisplayed()

    // Slot 3 Friday badge visible under All Days
    composeTestRule.onNodeWithTag("overview_task_row_anchor_slot_3").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Fri: ${RoutineTask.formatTime(750)}").performScrollTo().assertIsDisplayed()

    // Edit callback wired on Overview row
    composeTestRule.onNodeWithTag("overview_task_edit_ov_paused_long").performScrollTo().performClick()
    assertEquals("ov_paused_long", editedTaskId)

    // Switch Overview day to Friday and filter by Reminders type chip
    composeTestRule.onNodeWithTag("overview_day_filter_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Friday").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("overview_type_filter_row").performScrollTo().performScrollToNode(hasTestTag("overview_type_reminders"))
    composeTestRule.onNodeWithTag("overview_type_reminders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("routine_tasks_overview_card").performScrollTo()
    composeTestRule.onNodeWithTag("overview_task_row_ov_zero_rem").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overview_task_row_ov_paused_long").assertDoesNotExist()
  }

  @Test
  fun `modals render clean English START VOICE and END VOICE labels and placeholders`() {
    val timedTask = RoutineTask(
      id = "ui_labels_1",
      title = "",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      durationMinutes = 30,
      isVoiceEnabled = true,
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = timedTask,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithText("Task name").assertIsDisplayed()
    composeTestRule.onNodeWithText("START VOICE").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("END VOICE").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("END-OF-TASK VOICE").assertDoesNotExist()
    composeTestRule.onNodeWithText("Task starting voice message").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Task ending voice message").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `slot 5 enforces strict auto-span mode with end voice and auto dnd enabled`() {
    val slot5 = RoutineTask(
      id = "anchor_slot_5",
      title = "Break",
      type = TaskType.ANCHOR_ELASTIC,
      slotNumber = 5,
      startTimeMinute = 1015,
      durationMinutes = 65,
      originalDurationMinutes = null,
      category = "anchor",
      enableDnd = true,
      dndDelayMinutes = 10,
      isVoiceEnabled = true,
      voiceMessage = "Break alert",
      endVoiceMessage = "Break ended",
      selectedDays = RoutineDay.allDays()
    )
    var savedAnchor: RoutineTask? = null

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = slot5,
          onDismiss = {},
          onSaveTask = {},
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> },
          onSaveAnchorComplete = { savedAnchor = it }
        )
      }
    }

    composeTestRule.onNodeWithTag("slot5_mode_auto_span").assertDoesNotExist()
    composeTestRule.onNodeWithTag("slot5_mode_point_alert").assertDoesNotExist()
    composeTestRule.onNodeWithTag("end_voice_message_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()

    org.junit.Assert.assertNull(savedAnchor?.originalDurationMinutes)
    assertEquals("anchor", savedAnchor?.category)
    assertEquals(true, savedAnchor?.enableDnd)
    assertEquals(10, savedAnchor?.dndDelayMinutes)
    assertEquals("Break ended", savedAnchor?.endVoiceMessage)
  }

  @Test
  fun `automation center displays 4-state backup vault card and triggers permission, backup, and restore`() {
    var requestStorageClicked = 0
    var backupNowClicked = 0
    var restoreClicked = 0
    var hasPermission by mutableStateOf(false)
    var syncState by mutableStateOf(com.example.data.BackupSyncState.LOCAL_DATA_NO_BACKUP)

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.AutomationCenterScreen(
          isDndGranted = true,
          isBatteryOptimizationIgnored = true,
          hasBackupStoragePermission = hasPermission,
          backupVaultStatus = com.example.data.BackupVaultStatus(
            publicBackupExists = syncState == com.example.data.BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS ||
              syncState == com.example.data.BackupSyncState.IDENTICAL ||
              syncState == com.example.data.BackupSyncState.DIFF_DETECTED,
            privateMirrorExists = true,
            lastBackupTimestamp = null,
            publicBackupPath = "Documents/Chronos/chronos_backup.json",
            isPublicIntegrityValid = true,
            diffSummary = com.example.data.BackupDiffSummary(
              localDynamicCount = 2,
              localAnchorCount = 7,
              localRatingCount = 1,
              publicDynamicCount = 3,
              publicAnchorCount = 7,
              publicRatingCount = 2
            )
          ),
          backupSyncState = syncState,
          onRequestBackupStoragePermission = { requestStorageClicked++ },
          onTriggerBackupNow = { cb ->
            backupNowClicked++
            cb("Backup updated")
          },
          onRestoreBackupNow = { restoreClicked++ }
        )
      }
    }

    // 1. Storage permission missing -> shows ONLY Select Backup Folder button
    composeTestRule.onNodeWithTag("backup_vault_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("grant_backup_storage_button").performScrollTo()
    composeTestRule.onNodeWithText("Select Backup Folder").assertIsDisplayed()
    composeTestRule.onNodeWithTag("grant_backup_storage_button").performClick()
    composeTestRule.onNodeWithTag("backup_vault_now_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("restore_backup_vault_button").assertDoesNotExist()
    assertEquals(1, requestStorageClicked)

    // 2. Permission granted + LOCAL_DATA_NO_BACKUP -> shows Backup to Storage
    hasPermission = true
    syncState = com.example.data.BackupSyncState.LOCAL_DATA_NO_BACKUP
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Backup to Storage").assertIsDisplayed()
    composeTestRule.onNodeWithTag("backup_vault_now_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("restore_backup_vault_button").assertDoesNotExist()
    assertEquals(1, backupNowClicked)

    // 3. NO_LOCAL_DATA_BACKUP_EXISTS -> shows storage summary + Restore from Storage
    syncState = com.example.data.BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Storage: 3 tasks • 2 ratings").assertIsDisplayed()
    composeTestRule.onNodeWithText("Restore from Storage").assertIsDisplayed()
    composeTestRule.onNodeWithTag("restore_backup_vault_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("backup_vault_now_button").assertDoesNotExist()
    assertEquals(1, restoreClicked)

    // 4. DIFF_DETECTED -> shows comparison box + confirmation dialogs for Update Storage and Restore & Replace
    syncState = com.example.data.BackupSyncState.DIFF_DETECTED
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("App: 2 tasks • 1 ratings").assertIsDisplayed()
    composeTestRule.onNodeWithText("Storage: 3 tasks • 2 ratings").assertIsDisplayed()
    composeTestRule.onNodeWithText("Update Storage").assertIsDisplayed()
    composeTestRule.onNodeWithText("Restore & Replace").assertIsDisplayed()

    composeTestRule.onNodeWithTag("backup_vault_now_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_update_storage_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_update_storage_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(2, backupNowClicked)

    composeTestRule.onNodeWithTag("restore_backup_vault_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_restore_replace_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_restore_replace_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(2, restoreClicked)

    // 5. IDENTICAL -> shows Synced status and neither action button
    syncState = com.example.data.BackupSyncState.IDENTICAL
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Synced • Up to date").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("backup_vault_now_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("restore_backup_vault_button").assertDoesNotExist()
  }

  @Test
  fun `dynamic card displays bold remaining progress and auto delete pill`() {
    val autoDeleteTask = RoutineTask(
      id = "card_autodel_1",
      title = "Vitamin D",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 0,
      isAutoDeleteEnabled = true,
      autoDeleteDays = 7,
      autoDeleteExpiresAtMillis = System.currentTimeMillis() + 7 * 86_400_000L,
      selectedDays = RoutineDay.allDays()
    )
    val activeTimed = RoutineTask(
      id = "card_live_1",
      title = "Live Focus",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      durationMinutes = 60,
      selectedDays = RoutineDay.allDays()
    )

    composeTestRule.setContent {
      MaterialTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.DynamicTaskCard(
            task = autoDeleteTask,
            currentMinute = 300,
            isToday = false,
            onEditClick = {}
          )
          com.example.ui.components.DynamicTaskCard(
            task = activeTimed,
            currentMinute = 570,
            isToday = true,
            onEditClick = {}
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("auto_delete_badge_card_autodel_1").assertIsDisplayed()
    composeTestRule.onNodeWithText("⏳ Auto-Del 7d").assertIsDisplayed()
    composeTestRule.onNodeWithText("Remaining: 30m (50%)").assertIsDisplayed()
  }

  @Test
  fun `settings screen hides zero-count overview chips and auto-resets selected filter when count drops to zero`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val pausedTask = RoutineTask(
      id = "ov_pause_reset",
      title = "Temp Paused Sprint",
      type = TaskType.DYNAMIC,
      startTimeMinute = 500,
      durationMinutes = 45,
      isPausedIndefinitely = true,
      selectedDays = RoutineDay.allDays()
    )
    var dynamicList by mutableStateOf(listOf(pausedTask))

    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          anchors = anchors,
          dynamicTasks = dynamicList
        )
      }
    }

    // Initially: Anchors (7), Dynamic (1), Paused (1); Reminders (0) & Twins (0) must NOT exist
    composeTestRule.onNodeWithTag("overview_type_filter_row").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overview_type_all").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overview_type_filter_row").performScrollToNode(hasTestTag("overview_type_anchors"))
    composeTestRule.onNodeWithTag("overview_type_anchors").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overview_type_filter_row").performScrollToNode(hasTestTag("overview_type_dynamic"))
    composeTestRule.onNodeWithTag("overview_type_dynamic").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overview_type_filter_row").performScrollToNode(hasTestTag("overview_type_paused"))
    composeTestRule.onNodeWithTag("overview_type_paused").assertIsDisplayed()
    composeTestRule.onNodeWithTag("overview_type_reminders").assertDoesNotExist()
    composeTestRule.onNodeWithTag("overview_type_twins").assertDoesNotExist()

    // Select Paused filter, then resume the task so pausedCount drops to 0 -> must auto-reset to "all"
    composeTestRule.onNodeWithTag("overview_type_paused").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("routine_tasks_overview_card").performScrollTo()
    composeTestRule.onNodeWithTag("overview_task_row_ov_pause_reset").performScrollTo().assertIsDisplayed()

    dynamicList = listOf(pausedTask.copy(isPausedIndefinitely = false))
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("overview_type_paused").assertDoesNotExist()
    // Anchors and the resumed task are visible again because filter auto-reset to "all" (Expand All removed in v2.3)
    composeTestRule.onNodeWithTag("toggle_overview_box_expand").assertDoesNotExist()
    // Ensure the expanded 600dp overview card top rows sit inside the 470dp Robolectric viewport
    composeTestRule.onNodeWithTag("routine_tasks_overview_card").performScrollTo()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overview_task_row_ov_pause_reset").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("overview_task_row_anchor_slot_3").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `console terminal collapses v2_6 grammar by default and numbers only task lines in gutter`() {
    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.ConsoleTerminalScreen(
          anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360),
          onApplyTasks = { _, _, _, _, _ -> }
        )
      }
    }

    // Default collapsed
    composeTestRule.onNodeWithText("CLI GRAMMAR GUIDE (v2.6)").assertIsDisplayed()
    composeTestRule.onNodeWithText("1. 0m REMINDER:", substring = true).assertDoesNotExist()

    // Toggle open
    composeTestRule.onNodeWithTag("toggle_cli_grammar_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("1. 0m REMINDER:", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("2. TIMED TASK:", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("3. SPLIT:", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("4. ANCHOR:", substring = true).assertIsDisplayed()
    composeTestRule.onAllNodes(hasText("Prefixes:", substring = true)).onFirst().assertIsDisplayed()

    // Task-only gutter: comment + blank + 2 tasks -> renders task indices "1" and "2", not "3" or "4"
    composeTestRule.onNodeWithTag("console_text_input").performScrollTo().performTextReplacement(
      "# Header comment\n\nWork | Morning Deep Work | 8:00 AM | 45\nEating | Vitamins | 9:00 AM | 0"
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("console_gutter_task_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("console_gutter_task_2").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("console_gutter_task_3").assertDoesNotExist()
    composeTestRule.onNodeWithTag("console_gutter_task_4").assertDoesNotExist()
  }

  @Test
  fun `task completion rating bar hides when not today and isolates ratings by todayDateKey`() {
    com.example.ui.components.taskRatingCache.clear()
    val completedTask = RoutineTask(
      id = "rate_scope_1",
      title = "Deep Reading",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 60,
      selectedDays = RoutineDay.allDays()
    )
    var activeDateKey by mutableStateOf("2026-11-28")
    var inspectIsToday by mutableStateOf(false)

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.components.DynamicTaskCard(
          task = completedTask,
          currentMinute = 600,
          isToday = inspectIsToday,
          todayDateKey = activeDateKey,
          isCompleted = true,
          onEditClick = {}
        )
      }
    }

    // Not today -> rating bar must NOT appear even if completed
    composeTestRule.onNodeWithText("Rate Performance & Focus Level:").assertDoesNotExist()

    // Switch to today (2026-11-28) -> rate 75% (double-tap pill to confirm)
    inspectIsToday = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Rate Performance & Focus Level:").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rate_pill_rate_scope_1_75").performClick()
    composeTestRule.onNodeWithTag("rate_pill_rate_scope_1_75").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Focus Rating:").assertIsDisplayed()
    composeTestRule.onNodeWithTag("re_rate_task_rate_scope_1").assertIsDisplayed()
    composeTestRule.onNodeWithText("75%").assertIsDisplayed()

    // Roll over to next dayKey -> yesterday's rating must NOT leak into new day
    activeDateKey = "2026-11-29"
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Rate Performance & Focus Level:").assertIsDisplayed()
    composeTestRule.onNodeWithText("Focus Rating:").assertDoesNotExist()
    composeTestRule.onNodeWithTag("re_rate_task_rate_scope_1").assertDoesNotExist()
    com.example.ui.components.taskRatingCache.clear()
  }

  @Test
  fun `timeline sequential HomeOnboardingCard progresses Backup Restore to DND to Battery and hides when complete`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val sched = com.example.engine.SchedulerEngine.scheduleDay(anchors, emptyList(), RoutineDay.MONDAY)

    var dndGranted by mutableStateOf(false)
    var storageGranted by mutableStateOf(false)
    var syncState by mutableStateOf(com.example.data.BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS)
    var backupSkipped by mutableStateOf(false)
    var batteryIgnored by mutableStateOf(false)

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.TimelineScreen(
          activeDay = RoutineDay.MONDAY,
          onSelectDay = {},
          scheduleResult = sched,
          sleepDurationMinutes = 360,
          currentMinute = 400,
          isDndGranted = dndGranted,
          activeAutomation = com.example.service.ActiveAutomationState(),
          sortMode = com.example.ui.TimelineSortMode.EARLIEST_START,
          deletedCount = 0,
          onSelectSortMode = {},
          onQuickAdjustAnchor = { _, _ -> },
          onEditTask = {},
          onMoveToTrash = {},
          onOpenTrashBin = {},
          onStopAutomation = {},
          onRefreshDndPermission = {},
          anchors = anchors,
          hasBackupStoragePermission = storageGranted,
          backupSyncState = syncState,
          isHomeBackupSkipped = backupSkipped,
          isBatteryOptimizationIgnored = batteryIgnored,
          onSkipHomeBackup = { backupSkipped = true }
        )
      }
    }

    // Step 1a: Select Backup Folder FIRST
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("skip_home_backup_button"))
    composeTestRule.onNodeWithTag("home_onboarding_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("grant_home_backup_storage_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("skip_home_backup_button").assertIsDisplayed()

    // Step 1b: Restore mode when public backup exists & no local data
    storageGranted = true
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("home_restore_backup_button"))
    composeTestRule.onNodeWithTag("home_restore_backup_button").assertIsDisplayed()

    // Step 1c: LOCAL_DATA_NO_BACKUP / DIFF_DETECTED must NOT show home_backup_now_button on HomeOnboardingCard (advances cleanly to DND)
    syncState = com.example.data.BackupSyncState.LOCAL_DATA_NO_BACKUP
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_backup_now_button").assertDoesNotExist()
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("grant_dnd_permission_button"))
    composeTestRule.onNodeWithTag("grant_dnd_permission_button").assertIsDisplayed()

    // Step 2: DND granted -> Battery Whitelist THIRD
    dndGranted = true
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("home_whitelist_battery_button"))
    composeTestRule.onNodeWithTag("home_whitelist_battery_button").assertIsDisplayed()

    // Step 3: All satisfied -> card vanishes
    batteryIgnored = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_onboarding_card").assertDoesNotExist()
  }

  @Test
  fun `timeline header omits top-right backup sync capsule and renders all 7 single-row day pills`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val sched = com.example.engine.SchedulerEngine.scheduleDay(anchors, emptyList(), RoutineDay.MONDAY)

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.TimelineScreen(
          activeDay = RoutineDay.MONDAY,
          onSelectDay = {},
          scheduleResult = sched,
          sleepDurationMinutes = 360,
          currentMinute = 400,
          isDndGranted = true,
          activeAutomation = com.example.service.ActiveAutomationState(),
          sortMode = com.example.ui.TimelineSortMode.EARLIEST_START,
          deletedCount = 0,
          onSelectSortMode = {},
          onQuickAdjustAnchor = { _, _ -> },
          onEditTask = {},
          onMoveToTrash = {},
          onOpenTrashBin = {},
          onStopAutomation = {},
          onRefreshDndPermission = {},
          anchors = anchors,
          hasBackupStoragePermission = true,
          backupSyncState = com.example.data.BackupSyncState.DIFF_DETECTED,
          isBatteryOptimizationIgnored = true
        )
      }
    }

    // All 7 day pills (Saturday -> Friday) are displayed without scrolling
    RoutineDay.entries.forEach { day ->
      composeTestRule.onNodeWithTag("day_pill_${day.name.lowercase()}").assertIsDisplayed()
    }

    // Top-right Sync capsule has been removed even when DIFF_DETECTED
    composeTestRule.onNodeWithTag("backup_sync_header_capsule").assertDoesNotExist()
  }

  @Test
  fun `taskCompletionRatingBar supports 24h non-destructive re-rate with cancel and 7d single-rate lock`() {
    com.example.ui.components.taskRatingCache.clear()
    val task = RoutineTask(
      id = "bar_lock_1",
      title = "Deep Focus",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 60,
      selectedDays = RoutineDay.allDays()
    )
    var windowState by mutableStateOf(com.example.model.RatingWindowState.EDITABLE_24H)
    var savedRecord by mutableStateOf<com.example.model.TaskRatingRecord?>(null)
    val callbacks = mutableListOf<Int>()

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.components.TaskCompletionRatingBar(
          task = task,
          dateKey = "2026-11-28",
          windowState = windowState,
          existingRecord = savedRecord,
          onRate = { pct ->
            callbacks.add(pct)
            val lock = windowState == com.example.model.RatingWindowState.SINGLE_RATE_FINAL_7D
            savedRecord = com.example.model.TaskRatingRecord(
              taskId = task.id,
              taskTitle = task.title,
              category = "general",
              durationMinutes = 60,
              ratingPct = pct,
              dateKey = "2026-11-28",
              isLocked = lock
            )
            if (lock) {
              windowState = com.example.model.RatingWindowState.LOCKED
            }
          }
        )
      }
    }

    // 1. Initial 2-tap inside 24h -> 50%
    composeTestRule.onNodeWithTag("rate_pill_bar_lock_1_50").performClick()
    composeTestRule.onNodeWithTag("rate_pill_bar_lock_1_50").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("50%").assertIsDisplayed()
    assertEquals(listOf(50), callbacks)

    // 2. Click edit then cancel -> existing 50% preserved cleanly without deleting cache
    composeTestRule.onNodeWithTag("re_rate_task_bar_lock_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cancel_re_rate_bar_lock_1").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("50%").assertIsDisplayed()

    // 3. Re-rate via unified 2-step flow -> first tap previews Save ✓, tapping another switches, second tap commits
    composeTestRule.onNodeWithTag("re_rate_task_bar_lock_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Update Focus Rating:").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rate_pill_bar_lock_1_100").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Save ✓").assertIsDisplayed()
    assertEquals("First tap must NOT save yet", listOf(50), callbacks)

    // Switch pill before confirming -> moves pendingPct without saving
    composeTestRule.onNodeWithTag("rate_pill_bar_lock_1_25").performClick()
    composeTestRule.waitForIdle()
    assertEquals("Switching pills must NOT save yet", listOf(50), callbacks)

    // Second tap on active pending pill commits 25%
    composeTestRule.onNodeWithTag("rate_pill_bar_lock_1_25").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("25%").assertIsDisplayed()
    assertEquals(listOf(50, 25), callbacks)

    // 4. Switch to SINGLE_RATE_FINAL_7D with unrated state -> shows "1x Final • Locks", then locks on save
    com.example.ui.components.taskRatingCache.clear()
    savedRecord = null
    windowState = com.example.model.RatingWindowState.SINGLE_RATE_FINAL_7D
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("single_rate_hint_bar_lock_1").assertIsDisplayed()

    composeTestRule.onNodeWithTag("rate_pill_bar_lock_1_75").performClick()
    composeTestRule.onNodeWithTag("rate_pill_bar_lock_1_75").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rating_locked_badge_bar_lock_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("re_rate_task_bar_lock_1").assertDoesNotExist()
    com.example.ui.components.taskRatingCache.clear()
  }

  @Test
  fun `ratingCatchUpBottomSheet filters All vs Unrated and locks 7d single-rate catch-up`() {
    com.example.ui.components.taskRatingCache.clear()
    val now = 1_800_000_000_000L
    val occRecent = com.example.model.CompletedTaskOccurrence(
      taskId = "occ_recent",
      taskTitle = "Morning Study",
      category = "study",
      durationMinutes = 45,
      dateKey = "2026-11-28",
      taskStartMillis = now - 3L * 3_600_000L,
      taskEndMillis = now - 2L * 3_600_000L
    )
    val occAged = com.example.model.CompletedTaskOccurrence(
      taskId = "occ_aged",
      taskTitle = "Project Review",
      category = "work",
      durationMinutes = 60,
      dateKey = "2026-11-26",
      taskStartMillis = now - 49L * 3_600_000L,
      taskEndMillis = now - 48L * 3_600_000L
    )

    var ratings by mutableStateOf(
      listOf(
        com.example.model.TaskRatingRecord(
          taskId = "occ_recent",
          taskTitle = "Morning Study",
          category = "study",
          durationMinutes = 45,
          ratingPct = 100,
          timestamp = occRecent.taskEndMillis,
          dateKey = occRecent.dateKey,
          taskEndMillis = occRecent.taskEndMillis,
          ratedAtMillis = now - 3_600_000L,
          isLocked = false
        )
      )
    )

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.components.RatingCatchUpBottomSheet(
          occurrences = listOf(occRecent, occAged),
          taskRatingHistory = ratings,
          nowMillis = now,
          onRateOccurrence = { occ, pct ->
            ratings = ratings + com.example.model.TaskRatingRecord(
              taskId = occ.taskId,
              taskTitle = occ.taskTitle,
              category = occ.category,
              durationMinutes = occ.durationMinutes,
              ratingPct = pct,
              timestamp = occ.taskEndMillis,
              dateKey = occ.dateKey,
              taskEndMillis = occ.taskEndMillis,
              ratedAtMillis = now,
              isLocked = true
            )
          },
          onDismiss = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("rating_catch_up_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("catchup_occurrence_${occRecent.occurrenceKey}").assertIsDisplayed()
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst()
      .performScrollToNode(hasTestTag("catchup_occurrence_${occAged.occurrenceKey}"))
    composeTestRule.onNodeWithTag("catchup_occurrence_${occAged.occurrenceKey}").assertIsDisplayed()

    // Filter Unrated -> recent rated item hides, aged unrated shows 1x Final hint
    composeTestRule.onNodeWithTag("catchup_filter_unrated").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("catchup_occurrence_${occRecent.occurrenceKey}").assertDoesNotExist()
    composeTestRule.onNodeWithTag("catchup_occurrence_${occAged.occurrenceKey}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("single_rate_hint_occ_aged").assertIsDisplayed()

    // Rate aged occurrence -> unrated list becomes empty & shows empty state; All shows Locked badge
    composeTestRule.onNodeWithTag("rate_pill_occ_aged_75").performClick()
    composeTestRule.onNodeWithTag("rate_pill_occ_aged_75").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("catchup_empty_state").assertIsDisplayed()

    composeTestRule.onNodeWithTag("catchup_filter_all").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodes(hasScrollToNodeAction()).onFirst()
      .performScrollToNode(hasTestTag("rating_locked_badge_occ_aged"))
    composeTestRule.onNodeWithTag("rating_locked_badge_occ_aged").assertIsDisplayed()
    com.example.ui.components.taskRatingCache.clear()
  }

  @Test
  fun `automationCenterScreen orders Backup Vault before DND before Battery before Exact Alarm`() {
    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.AutomationCenterScreen(
          isDndGranted = false,
          isBatteryOptimizationIgnored = false
        )
      }
    }

    val backupTop = composeTestRule.onNodeWithTag("backup_vault_card").fetchSemanticsNode().positionInRoot.y
    val dndTop = composeTestRule.onNodeWithTag("dnd_policy_card").fetchSemanticsNode().positionInRoot.y
    val batteryTop = composeTestRule.onNodeWithTag("battery_whitelist_card").fetchSemanticsNode().positionInRoot.y
    val alarmTop = composeTestRule.onNodeWithTag("exact_alarm_card").fetchSemanticsNode().positionInRoot.y

    org.junit.Assert.assertTrue("Backup Vault must appear above DND ($backupTop < $dndTop)", backupTop < dndTop)
    org.junit.Assert.assertTrue("DND must appear above Battery ($dndTop < $batteryTop)", dndTop < batteryTop)
    org.junit.Assert.assertTrue("Battery must appear above Exact Alarm ($batteryTop < $alarmTop)", batteryTop < alarmTop)
  }

  @Test
  fun `settingsScreen exposes settings_rating_catch_up_pill and opens 7d rating catch-up sheet`() {
    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          pendingCatchUpCount = 2
        )
      }
    }

    composeTestRule.onNodeWithTag("settings_rating_catch_up_pill")
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rating_catch_up_sheet").assertIsDisplayed()
  }

  @Test
  fun `settingsScreen renders nested scroll toggles, 90d pro metrics, trajectory strip, and highlights`() {
    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val categories = listOf("work", "studying", "training", "reading", "goals")
    val dynTasks = categories.mapIndexed { idx, cat ->
      RoutineTask(
        id = "pro_dyn_$idx",
        title = "Task $cat",
        type = TaskType.DYNAMIC,
        startTimeMinute = 480 + idx * 60,
        durationMinutes = 45,
        category = cat,
        selectedDays = RoutineDay.allDays()
      )
    }
    val ratings = listOf(
      com.example.model.TaskRatingRecord(
        taskId = "pro_dyn_0",
        taskTitle = "Task work",
        category = "work",
        durationMinutes = 60,
        ratingPct = 95,
        timestamp = now - 5L * dayMs,
        dateKey = com.example.model.localDateIsoFromMillis(now - 5L * dayMs)
      ),
      com.example.model.TaskRatingRecord(
        taskId = "pro_dyn_1",
        taskTitle = "Task studying",
        category = "studying",
        durationMinutes = 45,
        ratingPct = 65,
        timestamp = now - 35L * dayMs,
        dateKey = com.example.model.localDateIsoFromMillis(now - 35L * dayMs)
      ),
      com.example.model.TaskRatingRecord(
        taskId = "pro_dyn_2",
        taskTitle = "Task training",
        category = "training",
        durationMinutes = 30,
        ratingPct = 80,
        timestamp = now - 70L * dayMs,
        dateKey = com.example.model.localDateIsoFromMillis(now - 70L * dayMs)
      )
    )
    val summaries = com.example.ui.computeAnalyticsSummaries(
      ratingHistory = ratings,
      occurrences90d = emptyList(),
      baselineMillis = now - 80L * dayMs,
      nowMillis = now
    )

    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          scheduledTasks = anchors + dynTasks,
          anchors = anchors,
          dynamicTasks = dynTasks,
          taskRatingHistory = ratings,
          analyticsSummaries = summaries
        )
      }
    }

    // Expand All buttons are removed in v2.3 even when >6 tasks & >5 categories exist
    composeTestRule.onNodeWithTag("toggle_overview_box_expand").assertDoesNotExist()

    // Switch to PROGRESS_BARS -> Free Inter-Task Buffer shown in DAY mode, no toggle_category_box_expand
    composeTestRule.onNodeWithTag("view_mode_progress_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("toggle_category_box_expand").assertDoesNotExist()
    composeTestRule.onNodeWithText("Free Inter-Task Buffer").performScrollTo().assertIsDisplayed()

    // Switch to THREE_MONTHS -> hides Free Inter-Task Buffer and shows Pro 2x2 grid + trajectory + highlights
    composeTestRule.onNodeWithTag("filter_range_three_months").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Free Inter-Task Buffer").assertDoesNotExist()
    composeTestRule.onNodeWithTag("pro_analytics_metrics_grid").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("FOCUS SCORE").assertIsDisplayed()
    composeTestRule.onNodeWithText("EARNED TIME").assertIsDisplayed()
    composeTestRule.onNodeWithTag("three_month_trajectory_strip").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("category_highlights_pill").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `consoleTerminalScreen quick insert chips show 4 form-aligned templates with Anchor dropdown and insert field-label snippets`() {
    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.ConsoleTerminalScreen(
          anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360),
          onApplyTasks = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("terminal_quick_insert_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_zero_duration").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_duration").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_split").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_anchor").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_task").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_insert_reminder").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_insert_haptic").assertDoesNotExist()
    composeTestRule.onNodeWithTag("quick_insert_dnd5").assertDoesNotExist()

    composeTestRule.onNodeWithTag("quick_insert_duration").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_insert_split").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_insert_anchor").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_insert_anchor_regular").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_anchor_slot3").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_anchor_break").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_anchor_sleep").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_insert_anchor_slot3").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("console_text_input")
      .performScrollTo()
      .assertIsDisplayed()
      .assert(hasText("[Priority] | [Category] | Title | Start Time | Duration", substring = true))
      .assert(hasText("[Priority] | Split | [Category] | Total Duration | S1 Title | S1 Start Time | S1 Duration | [S1 Safety]", substring = true))
      .assert(hasText("Anchor | 3 | Title | Start Time | Duration", substring = true))
      .assert(hasText("Anchor | 3 | Friday | Title | Start Time | Duration", substring = true))
  }

  @Test
  fun `category selector dialog picks vector domain and saves default title without emoji`() {
    var savedTask: RoutineTask? = null

    composeTestRule.setContent {
      MaterialTheme {
        TaskModalBottomSheet(
          initialTask = null,
          onDismiss = {},
          onSaveTask = { savedTask = it },
          onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSaveSlot5 = { _, _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("category_selector_card").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Select Routine Domain").assertIsDisplayed()
    composeTestRule.onNodeWithText("14 FIXED CHRONOS DOMAINS").assertIsDisplayed()
    composeTestRule.onNodeWithText("Studying").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("save_task_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals("studying", savedTask?.category)
    assertEquals("Focused Study", savedTask?.title)
  }

  @Test
  fun `dynamic card renders vector category badge without emoji and full pill rating buttons`() {
    val completedTask = RoutineTask(
      id = "v22_card_1",
      title = "Deep Focus Session",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 60,
      category = "studying",
      selectedDays = RoutineDay.allDays()
    )

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.components.DynamicTaskCard(
          task = completedTask,
          currentMinute = 700,
          isToday = true,
          onEditClick = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("dynamic_task_category_badge_v22_card_1").assertIsDisplayed()
    composeTestRule.onNodeWithText("Studying").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rate_pill_v22_card_1_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rate_pill_v22_card_1_100").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Save ✓").assertIsDisplayed()
  }

  @Test
  fun `settingsScreen respects updated 6-task and 5-category expand thresholds and renders donut canvas`() {
    val tasks6 = (0 until 6).map { idx ->
      RoutineTask(
        id = "thresh_t_$idx",
        title = "Task $idx",
        type = TaskType.DYNAMIC,
        startTimeMinute = 420 + idx * 60,
        durationMinutes = 30,
        category = listOf("work", "studying", "training", "reading", "goals", "work")[idx],
        selectedDays = RoutineDay.allDays()
      )
    }

    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          scheduledTasks = tasks6,
          anchors = emptyList(),
          dynamicTasks = tasks6
        )
      }
    }

    composeTestRule.onNodeWithTag("circular_donut_canvas").assertIsDisplayed()
    // Exactly 6 tasks & 5 categories -> neither expand toggle is shown under v2.2 thresholds (>6 and >5)
    composeTestRule.onNodeWithTag("toggle_overview_box_expand").assertDoesNotExist()
    composeTestRule.onNodeWithTag("view_mode_progress_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("toggle_category_box_expand").assertDoesNotExist()
  }

  @Test
  fun `settingsScreen bottom delete backup is scroll gated and enforces 5 second countdown`() {
    var deletedCalled = false
    var capturedClearCache = false

    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          onDeleteBackup = { clearCache ->
            deletedCalled = true
            capturedClearCache = clearCache
          }
        )
      }
    }

    // Initially locked behind subtle bottom pull-down hint
    composeTestRule.onNodeWithTag("delete_backup_locked_hint").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("delete_backup_card").assertDoesNotExist()
    composeTestRule.waitForIdle()

    // First scroll fully to the absolute bottom of the page and settle so pageRestedAtBottom becomes true
    composeTestRule.onRoot().performTouchInput {
      val midX = centerX
      down(androidx.compose.ui.geometry.Offset(midX, bottom - 20f))
      repeat(10) {
        advanceEventTime(25L)
        moveBy(androidx.compose.ui.geometry.Offset(0f, -35f))
      }
      up()
    }
    composeTestRule.waitForIdle()

    // Now pull down past the rested bottom edge to cross pageUnlockThresholdPx (32.dp) without fling
    composeTestRule.onRoot().performTouchInput {
      val midX = centerX
      down(androidx.compose.ui.geometry.Offset(midX, bottom - 20f))
      repeat(12) {
        advanceEventTime(30L)
        moveBy(androidx.compose.ui.geometry.Offset(0f, -20f))
      }
      advanceEventTime(100L)
      up()
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("delete_backup_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Removes stored backup only • Keeps routines").assertIsDisplayed()
    // Outer card is intentionally non-clickable so scrolling never accidentally opens delete confirmation
    composeTestRule.onNodeWithTag("delete_backup_card").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("delete_backup_confirm_dialog").assertDoesNotExist()

    composeTestRule.onNodeWithTag("delete_backup_button").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("delete_backup_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("delete_backup_confirm_button").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Delete (5s)").assertIsDisplayed()

    composeTestRule.onNodeWithTag("delete_backup_clear_cache_checkbox").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.mainClock.advanceTimeBy(5_500L)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Confirm Delete").assertIsDisplayed()
    composeTestRule.onNodeWithTag("delete_backup_confirm_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    assertTrue(deletedCalled)
    assertTrue(capturedClearCache)
    composeTestRule.onNodeWithTag("delete_backup_confirm_dialog").assertDoesNotExist()
  }

  @Test
  fun `forceDeleteShortcutDialog enforces 5 second countdown and passes force clear flag`() {
    var confirmedForceClear: Boolean? = null

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ForceDeleteShortcutDialog(
          onConfirmUninstall = { confirmedForceClear = it },
          onDismiss = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("force_delete_shortcut_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("force_delete_confirm_button").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Uninstall (5s)").assertIsDisplayed()

    composeTestRule.onNodeWithTag("force_delete_checkbox").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.mainClock.advanceTimeBy(5_500L)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Uninstall").assertIsDisplayed()
    composeTestRule.onNodeWithTag("force_delete_confirm_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    assertEquals(true, confirmedForceClear)
  }

  @Test
  fun `settingsScreen Day mode syncs live when taskRatingHistory updates and shows earned duration`() {
    val now = System.currentTimeMillis()
    val todayKey = com.example.model.localDateIsoFromMillis(now)
    val workTask = RoutineTask(
      id = "day_sync_work",
      title = "Deep Architecture",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 80,
      category = "work",
      selectedDays = RoutineDay.allDays()
    )
    var history by mutableStateOf(
      listOf(
        com.example.model.TaskRatingRecord(
          taskId = "day_sync_work",
          taskTitle = "Deep Architecture",
          category = "work",
          durationMinutes = 80,
          ratingPct = 50,
          timestamp = now,
          dateKey = todayKey,
          taskEndMillis = now
        )
      )
    )

    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          scheduledTasks = listOf(workTask),
          anchors = emptyList(),
          dynamicTasks = listOf(workTask),
          taskRatingHistory = history
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("view_mode_progress_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNode(
      hasText("Productive Work") and hasText("40m / 1h 20m", substring = true)
    ).performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("40m earned / 1h 20m sched", substring = true).performScrollTo().assertIsDisplayed()

    // Mutate taskRatingHistory to 100% -> updates immediately to 1h 20m earned
    history = listOf(history.first().copy(ratingPct = 100))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("1h 20m earned / 1h 20m sched", substring = true).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `taskModalAndAnchorSheet expose sticky Save CTA immediately without scrolling`() {
    var showTaskSheet by mutableStateOf(true)
    var showAnchorSheet by mutableStateOf(false)
    val slot3 = com.example.engine.SchedulerEngine.createDefaultAnchors(360).first { it.slotNumber == 3 }

    composeTestRule.setContent {
      MaterialTheme {
        if (showTaskSheet) {
          TaskModalBottomSheet(
            initialTask = null,
            onDismiss = {},
            onSaveTask = {},
            onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
            onSaveSlot5 = { _, _, _, _, _ -> }
          )
        }
        if (showAnchorSheet) {
          AnchorEditBottomSheet(
            anchor = slot3,
            onDismiss = {}
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("save_task_button").assertIsDisplayed()

    showTaskSheet = false
    showAnchorSheet = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("save_anchor_button").assertIsDisplayed()
  }

  @Test
  fun `anchors dismiss cleanly in both TaskModalBottomSheet and AnchorEditBottomSheet with zero false discard dialog`() {
    val defaultAnchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    var dismissCount = 0
    var currentAnchor by mutableStateOf(defaultAnchors.first { it.slotNumber == 1 })
    var showTaskModal by mutableStateOf(true)
    var showAnchorEdit by mutableStateOf(false)

    composeTestRule.setContent {
      MaterialTheme {
        if (showTaskModal) {
          TaskModalBottomSheet(
            initialTask = currentAnchor,
            onDismiss = { dismissCount++ },
            onSaveTask = {},
            onSaveAnchorDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
            onSaveSlot5 = { _, _, _, _, _ -> }
          )
        }
        if (showAnchorEdit) {
          AnchorEditBottomSheet(
            anchor = currentAnchor,
            onDismiss = { dismissCount++ }
          )
        }
      }
    }

    for (slot in listOf(1, 2, 3, 5)) {
      currentAnchor = defaultAnchors.first { it.slotNumber == slot }
      composeTestRule.waitForIdle()
      val prev = dismissCount
      composeTestRule.onNodeWithTag("dismiss_modal_button").performClick()
      composeTestRule.waitForIdle()
      assertEquals("TaskModalBottomSheet slot $slot must dismiss without warning", prev + 1, dismissCount)
      composeTestRule.onNodeWithText("Discard Unsaved Changes?").assertDoesNotExist()
    }

    showTaskModal = false
    showAnchorEdit = true
    for (slot in listOf(1, 2, 3, 5)) {
      currentAnchor = defaultAnchors.first { it.slotNumber == slot }
      composeTestRule.waitForIdle()
      val prev = dismissCount
      composeTestRule.onNodeWithTag("dismiss_anchor_modal_button").performClick()
      composeTestRule.waitForIdle()
      assertEquals("AnchorEditBottomSheet slot $slot must dismiss without warning", prev + 1, dismissCount)
      composeTestRule.onNodeWithText("Discard Unsaved Changes?").assertDoesNotExist()
    }
  }

  @Test
  fun `timelineScreen hides compact button when hasCompactCandidate is false and confirms before applying when true`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val result = com.example.engine.SchedulerEngine.scheduleDay(anchors, emptyList(), RoutineDay.today())
    var hasCandidate by mutableStateOf(false)
    var compactCallbacks = 0

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.TimelineScreen(
          activeDay = RoutineDay.today(),
          onSelectDay = {},
          scheduleResult = result,
          sleepDurationMinutes = 360,
          currentMinute = 310,
          isDndGranted = true,
          activeAutomation = com.example.service.ActiveAutomationState(),
          sortMode = com.example.ui.TimelineSortMode.EARLIEST_START,
          deletedCount = 0,
          onSelectSortMode = {},
          onQuickAdjustAnchor = { _, _ -> },
          onEditTask = {},
          onMoveToTrash = {},
          onOpenTrashBin = {},
          onStopAutomation = {},
          onRefreshDndPermission = {},
          anchors = anchors,
          hasCompactCandidate = hasCandidate,
          hasPerformedInitialAutoScroll = true,
          onCompactAndRescueSchedule = { compactCallbacks++ }
        )
      }
    }

    composeTestRule.onNodeWithTag("compact_schedule_button").assertDoesNotExist()

    hasCandidate = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("compact_schedule_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("compact_confirm_dialog").assertIsDisplayed()

    composeTestRule.onNodeWithTag("compact_confirm_cancel_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, compactCallbacks)
    composeTestRule.onNodeWithTag("compact_confirm_dialog").assertDoesNotExist()

    composeTestRule.onNodeWithTag("compact_schedule_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("compact_confirm_apply_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, compactCallbacks)
  }

  @Test
  fun `timelineScreen performs initial active-task auto-scroll strictly once across day switches`() {
    val anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    val today = RoutineDay.today()
    val otherDay = if (today == RoutineDay.FRIDAY) RoutineDay.MONDAY else RoutineDay.FRIDAY
    val resultToday = com.example.engine.SchedulerEngine.scheduleDay(anchors, emptyList(), today)
    val resultOther = com.example.engine.SchedulerEngine.scheduleDay(anchors, emptyList(), otherDay)

    var activeDay by mutableStateOf(today)
    var hasAutoScrolled by mutableStateOf(false)
    var autoScrollTriggerCount = 0

    composeTestRule.setContent {
      MaterialTheme {
        com.example.ui.screens.TimelineScreen(
          activeDay = activeDay,
          onSelectDay = { activeDay = it },
          scheduleResult = if (activeDay == today) resultToday else resultOther,
          sleepDurationMinutes = 360,
          currentMinute = 310, // Inside Fajr (300..335)
          isDndGranted = true,
          activeAutomation = com.example.service.ActiveAutomationState(),
          sortMode = com.example.ui.TimelineSortMode.EARLIEST_START,
          deletedCount = 0,
          onSelectSortMode = {},
          onQuickAdjustAnchor = { _, _ -> },
          onEditTask = {},
          onMoveToTrash = {},
          onOpenTrashBin = {},
          onStopAutomation = {},
          onRefreshDndPermission = {},
          anchors = anchors,
          hasPerformedInitialAutoScroll = hasAutoScrolled,
          onInitialAutoScrollPerformed = {
            hasAutoScrolled = true
            autoScrollTriggerCount++
          }
        )
      }
    }

    composeTestRule.waitForIdle()
    assertEquals(1, autoScrollTriggerCount)
    assertTrue(hasAutoScrolled)

    activeDay = otherDay
    composeTestRule.waitForIdle()
    activeDay = today
    composeTestRule.waitForIdle()
    assertEquals("Auto-scroll must not re-fire after returning to today", 1, autoScrollTriggerCount)
  }

  @Test
  fun `anchorEditBottomSheet renders v2_7 headers, solid Anchor pill, live Slot 1 SLEEP WINDOW and ENDING TIME`() {
    val defaultAnchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360)
    var currentAnchor by mutableStateOf(defaultAnchors.first { it.slotNumber == 1 })

    composeTestRule.setContent {
      MaterialTheme {
        AnchorEditBottomSheet(
          anchor = currentAnchor,
          slot2StartMinute = 300,
          onDismiss = {}
        )
      }
    }

    composeTestRule.onNodeWithText("Edit Sleep").assertIsDisplayed()
    composeTestRule.onNodeWithText("Anchor").assertIsDisplayed()
    composeTestRule.onNodeWithText("SLEEP WINDOW").assertIsDisplayed()
    composeTestRule.onNodeWithText("11:00 PM → 05:00 AM (6h)").assertIsDisplayed()
    composeTestRule.onNodeWithText("GALAXY ONE UI ENGINE").assertDoesNotExist()

    // Live keystroke recomputation: change 6h 0m -> 7h 30m => 09:30 PM -> 05:00 AM (7h 30m)
    composeTestRule.onNodeWithTag("anchor_duration_hours_input").performScrollTo().performTextReplacement("7")
    composeTestRule.onNodeWithTag("anchor_duration_minutes_input").performScrollTo().performTextReplacement("30")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("09:30 PM → 05:00 AM (7h 30m)").performScrollTo().assertIsDisplayed()

    // 0m Sleep alert-only message
    composeTestRule.onNodeWithTag("anchor_duration_hours_input").performScrollTo().performTextReplacement("0")
    composeTestRule.onNodeWithTag("anchor_duration_minutes_input").performScrollTo().performTextReplacement("0")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("05:00 AM • Alert Only (0m)").performScrollTo().assertIsDisplayed()

    // Switch to Slot 3 -> Edit Anchor & ENDING TIME (not DURATION PREVIEW)
    currentAnchor = defaultAnchors.first { it.slotNumber == 3 }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Edit Anchor").assertIsDisplayed()
    composeTestRule.onAllNodes(hasText("ENDING TIME")).onFirst().performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("DURATION PREVIEW").assertDoesNotExist()
  }

  @Test
  fun `universal Android branding in Settings, AutomationCenter, and Chronos User Guide v2_7`() {
    var screenIndex by mutableStateOf(0)
    composeTestRule.setContent {
      MaterialTheme {
        when (screenIndex) {
          0 -> SettingsScreen(
            bufferMinutes = 0,
            onUpdateBufferMinutes = {}
          )
          1 -> com.example.ui.screens.AutomationCenterScreen(
            isDndGranted = true,
            isBatteryOptimizationIgnored = false
          )
          else -> com.example.ui.components.ChronosArchitectureGuideSheet(
            anchors = com.example.engine.SchedulerEngine.createDefaultAnchors(360),
            onDismiss = {}
          )
        }
      }
    }

    composeTestRule.onNodeWithText("Engine & Analytics").assertIsDisplayed()
    composeTestRule.onNodeWithText("Circadian analytics, voice & routine controls").assertIsDisplayed()

    screenIndex = 1
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("DND, background execution & alarms").assertIsDisplayed()
    composeTestRule.onNodeWithText("Background Execution Whitelist").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Allow Unrestricted").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Samsung One UI", substring = true).assertDoesNotExist()

    screenIndex = 2
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("chronos_architecture_guide_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithText("Chronos User Guide").assertIsDisplayed()
    composeTestRule.onNodeWithText("v2.7 • Quick Start").assertIsDisplayed()
    composeTestRule.onNodeWithText("THE CHRONOS GAZETTE").assertDoesNotExist()
  }

  @Test
  fun `settingsScreen historical category drilldown opens task summary list and date-by-date rating history`() {
    val now = System.currentTimeMillis()
    val twoDaysAgo = now - 2L * 86_400_000L
    val dateKey = com.example.model.localDateIsoFromMillis(twoDaysAgo)
    val record = com.example.ui.AnalyticsSessionEntry(
      taskId = "archived_sprint_1",
      taskTitle = "Old Sprint",
      dateKey = dateKey,
      scheduledMinutes = 60,
      earnedMinutesExact = 45.0,
      ratingPct = 75,
      taskStartMillis = twoDaysAgo - 3_600_000L,
      taskEndMillis = twoDaysAgo
    )
    val weekSummary = com.example.ui.RangeAnalyticsSummary(
      range = com.example.ui.screens.AnalyticsTimeRange.WEEK,
      totalLoggedMinutes = 45,
      scheduledMinutes = 60,
      earnedMinutesExact = 45.0,
      totalSessionsCount = 1,
      ratedSessionsCount = 1,
      avgFocusRating = 75,
      trendDeltaPct = null,
      categoryItems = listOf(
        com.example.ui.CategoryAnalyticsItem(
          category = com.example.ui.screens.ANALYTICS_CATEGORIES.getValue("work"),
          totalMinutes = 45,
          scheduledMinutes = 60,
          earnedMinutesExact = 45.0,
          sessionsCount = 1,
          ratedCount = 1,
          avgRating = 75,
          percentage = 100f,
          sessions = listOf(record),
          taskSummaries = listOf(
            com.example.ui.AnalyticsTaskSummary(
              taskId = "archived_sprint_1",
              taskTitle = "Old Sprint",
              isDeletedTask = true,
              sessionsCount = 1,
              totalScheduledMinutes = 60,
              totalEarnedMinutesExact = 45.0,
              avgRatingPct = 75,
              dateRecords = listOf(record)
            )
          )
        )
      )
    )

    composeTestRule.setContent {
      MaterialTheme {
        SettingsScreen(
          bufferMinutes = 0,
          onUpdateBufferMinutes = {},
          analyticsSummaries = mapOf(
            com.example.ui.screens.AnalyticsTimeRange.WEEK to weekSummary
          )
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("filter_range_week").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("view_mode_progress_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Expand Productive Work bar accordion -> shows Old Sprint summary with Deleted badge
    composeTestRule.onNode(
      hasText("Productive Work") and hasText("45m / 1h", substring = true)
    ).performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("category_task_summary_archived_sprint_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Deleted").assertIsDisplayed()

    // Tap task summary -> drills into date-by-date rating history with Back button
    composeTestRule.onNodeWithTag("category_task_summary_archived_sprint_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("inspected_task_history_back_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("All tasks").assertIsDisplayed()

    // Tap Back -> returns to category task list
    composeTestRule.onNodeWithTag("inspected_task_history_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("category_task_summary_archived_sprint_1").assertIsDisplayed()
  }
}

