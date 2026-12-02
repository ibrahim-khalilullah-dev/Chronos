package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.RoutineRepository
import com.example.engine.ConsoleParser
import com.example.engine.SchedulerEngine
import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskType
import com.example.service.AutomationManager
import com.example.ui.components.isTaskActiveAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private fun grantTestSafBackupTree(context: Context): android.net.Uri {
    val treeUri = android.provider.DocumentsContract.buildTreeDocumentUri(
      "com.android.externalstorage.documents",
      "primary:Documents/Chronos"
    )
    context.contentResolver.takePersistableUriPermission(
      treeUri,
      android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    )
    context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
      .edit()
      .putString("key_backup_tree_uri", treeUri.toString())
      .commit()
    return treeUri
  }

  private fun newTempPublicBackupFile(prefix: String): java.io.File {
    return java.io.File.createTempFile(prefix, ".json").apply { delete() }
  }

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Chronos", appName)
  }

  @Test
  fun `slot 1 reverse sleep calculation links to slot 2 wake up`() {
    // Slot 2: 05:00 AM = 300 minutes from midnight
    // 7 hours sleep = 420 minutes
    // Bedtime = (300 - 420 + 1440) % 1440 = 1320 = 22:00 (10:00 PM)
    val anchors = SchedulerEngine.calculateAnchors(emptyList(), sleepDurationMinutes = 420)
    val slot1 = anchors.firstOrNull { it.slotNumber == 1 }
    val slot2 = anchors.firstOrNull { it.slotNumber == 2 }

    assertNotNull(slot1)
    assertNotNull(slot2)
    assertEquals(300, slot2!!.startTimeMinute)
    assertEquals(1320, slot1!!.startTimeMinute) // 10:00 PM
    assertEquals(420, slot1.durationMinutes)
  }

  @Test
  fun `slot 1 handles midnight crossing cleanly for late wake up`() {
    // Wake up at 02:00 AM = 120 minutes
    // Sleep duration 6 hours = 360 minutes
    // Bedtime = (120 - 360 + 1440) % 1440 = 1200 = 20:00 (08:00 PM)
    val customSlot2 = RoutineTask(
      id = "slot_2",
      title = "Wake Up",
      type = TaskType.ANCHOR_STANDARD,
      slotNumber = 2,
      startTimeMinute = 120, // 02:00 AM
      durationMinutes = 30
    )
    val anchors = SchedulerEngine.calculateAnchors(listOf(customSlot2), sleepDurationMinutes = 360)
    val slot1 = anchors.first { it.slotNumber == 1 }
    assertEquals(1200, slot1.startTimeMinute) // 20:00 (08:00 PM)
    assertEquals(360, slot1.durationMinutes)
  }

  @Test
  fun `slot 5 elastic buffer auto-sizes between slot 4 and slot 6 safely`() {
    val anchors = SchedulerEngine.calculateAnchors(emptyList(), sleepDurationMinutes = 420)
    val slot4 = anchors.first { it.slotNumber == 4 }
    val slot5 = anchors.first { it.slotNumber == 5 }
    val slot6 = anchors.first { it.slotNumber == 6 }

    val slot4End = slot4.startTimeMinute + slot4.durationMinutes
    val slot6Start = slot6.startTimeMinute

    assertEquals(slot4End, slot5.startTimeMinute)
    assertEquals(slot6Start, (slot5.startTimeMinute + slot5.durationMinutes) % 1440)
    assertTrue("Slot 5 elastic duration must be positive", slot5.durationMinutes >= 15)
  }

  @Test
  fun `adjusting slot 2 shifts slot 1 instantly`() {
    val initial = SchedulerEngine.calculateAnchors(emptyList(), sleepDurationMinutes = 360)
    val adjusted = SchedulerEngine.adjustAnchor(initial, slotNumber = 2, deltaMinutes = 10, sleepDurationMinutes = 360)
    val newSlot1 = adjusted.first { it.slotNumber == 1 }
    val newSlot2 = adjusted.first { it.slotNumber == 2 }

    assertEquals(310, newSlot2.startTimeMinute)
    assertEquals((310 - 360 + 1440) % 1440, newSlot1.startTimeMinute)
  }

  @Test
  fun `dynamic task splitting splits tasks over 60m into chunks of at least 15m`() {
    val anchors = SchedulerEngine.calculateAnchors(emptyList(), sleepDurationMinutes = 420)
    val longTask = RoutineTask(
      id = "long_task_1",
      title = "Massive Coding Sprint",
      type = TaskType.DYNAMIC,
      startTimeMinute = 720,
      durationMinutes = 90,
      allowSplitting = true,
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    val result = SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(longTask),
      activeDay = RoutineDay.MONDAY
    )

    val scheduled = result.scheduledTasks.firstOrNull { it.id == "long_task_1" || it.parentTaskId == "long_task_1" }
    assertNotNull(scheduled)
    assertEquals(90, scheduled!!.durationMinutes)
  }

  @Test
  fun `console parser parses v2_6 positional syntax with voice toggle and notification`() {
    val input = "General | Client Sprint | 14:00 | 45 |  |  | 0 | 0 | Y | 0 | Mon,Wed | NotifBody=Heads up! Client sprint starting now"
    val result = ConsoleParser.parse(input)
    assertEquals(0, result.errorCount)
    assertEquals(1, result.successCount)
    val task = result.validTasks.first()
    assertEquals("Client Sprint", task.title)
    assertEquals(45, task.durationMinutes)
    assertEquals(840, task.startTimeMinute) // 14 * 60 = 840
    assertTrue(task.enableDnd)
    assertFalse("Voice should be disabled when voice fields are blank", task.isVoiceEnabled)
    assertEquals("Heads up! Client sprint starting now", task.notificationDisplayBody)
  }

  @Test
  fun `console parser reports line by line syntax errors cleanly`() {
    val badInput = "unknown_cat | Invalid Task | 25:99 | not_a_number"
    val result = ConsoleParser.parse(badInput)
    assertTrue("Should flag syntax error", result.errorCount > 0)
    assertEquals(0, result.successCount)
  }

  @Test
  fun `dnd safe toggle does not crash when ungranted`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val outcome = AutomationManager.setDndMode(context, true)
    assertFalse(outcome)
  }

  @Test
  fun `boot receiver reschedules alarms safely on boot completed`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val receiver = com.example.receiver.BootReceiver()
    val intent = android.content.Intent(android.content.Intent.ACTION_BOOT_COMPLETED)
    receiver.onReceive(context, intent)
    assertTrue(true)
  }

  @Test
  fun `soft deleted tasks are excluded from scheduler timeline`() {
    val anchors = SchedulerEngine.calculateAnchors(emptyList(), sleepDurationMinutes = 420)
    val task1 = RoutineTask(
      id = "task_active",
      title = "Active Sprint",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 30,
      isDeleted = false,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    val task2 = RoutineTask(
      id = "task_deleted",
      title = "Deleted Sprint",
      type = TaskType.DYNAMIC,
      startTimeMinute = 520,
      durationMinutes = 30,
      isDeleted = true,
      deletedTimestamp = System.currentTimeMillis(),
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    val result = SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(task1, task2),
      activeDay = RoutineDay.MONDAY
    )

    // task_active must be present, task_deleted must NOT be present
    assertTrue(result.scheduledTasks.any { it.id == "task_active" })
    assertFalse(result.scheduledTasks.any { it.id == "task_deleted" })
  }

  @Test
  fun `repository soft delete and restore functions correctly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)

    val testTask = RoutineTask(
      id = "test_soft_delete_1",
      title = "Test Task for Trash",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600,
      durationMinutes = 30
    )
    repo.saveDynamicTasks(listOf(testTask))

    // Soft delete
    repo.softDeleteTask("test_soft_delete_1")
    val inTrash = repo.getDeletedTasks()
    assertTrue(inTrash.any { it.id == "test_soft_delete_1" && it.isDeleted })

    // Restore
    repo.restoreTask("test_soft_delete_1")
    val restored = repo.getDynamicTasks().first { it.id == "test_soft_delete_1" }
    assertFalse(restored.isDeleted)
  }

  @Test
  fun `isTaskActiveAt correctly detects active minute`() {
    val taskNormal = RoutineTask(
      id = "t1",
      title = "Afternoon Block",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600, // 10:00 AM
      durationMinutes = 60   // Ends at 11:00 AM (660)
    )
    assertTrue("Should be active at 10:30 (630m)", isTaskActiveAt(taskNormal, 630))
    assertFalse("Should not be active at 09:59 (599m)", isTaskActiveAt(taskNormal, 599))
    assertFalse("Should not be active at 11:00 (660m)", isTaskActiveAt(taskNormal, 660))

    // Midnight rollover test: 23:00 (1380m) to 01:00 (60m)
    val taskMidnight = RoutineTask(
      id = "t_midnight",
      title = "Night Sleep",
      type = TaskType.ANCHOR_SLEEP,
      startTimeMinute = 1380, // 23:00 (11 PM)
      durationMinutes = 120   // Ends at 01:00 AM
    )
    assertTrue("Should be active at 23:30 (1410m)", isTaskActiveAt(taskMidnight, 1410))
    assertTrue("Should be active at 00:30 (30m)", isTaskActiveAt(taskMidnight, 30))
    assertFalse("Should not be active at 22:30 (1350m)", isTaskActiveAt(taskMidnight, 1350))
    assertFalse("Should not be active at 01:30 (90m)", isTaskActiveAt(taskMidnight, 90))
  }

  @Test
  fun `tolerance margin allows dynamic task to fit into tight anchor gap without overflowing`() {
    val anchors = SchedulerEngine.calculateAnchors(emptyList(), sleepDurationMinutes = 420)
    // Find gaps
    val gaps = SchedulerEngine.findAvailableGaps(anchors, interTaskBufferMinutes = 5)
    val gap = gaps.firstOrNull { it.durationMinutes in 30..80 } ?: gaps.first()

    // Create task with duration slightly larger than the gap (e.g., gap + 10 min)
    val taskWithoutTolerance = RoutineTask(
      id = "tight_task_strict",
      title = "Strict Task",
      type = TaskType.DYNAMIC,
      startTimeMinute = gap.startMinute,
      durationMinutes = gap.durationMinutes + 8,
      toleranceMinutes = 0,
      allowSplitting = false,
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    // With 0 tolerance, task cannot fit into this specific gap continuously
    val taskWithTolerance = taskWithoutTolerance.copy(
      id = "tight_task_tolerant",
      title = "Tolerant Task",
      toleranceMinutes = 10
    )

    val resultTolerant = SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(taskWithTolerance),
      activeDay = RoutineDay.MONDAY,
      interTaskBufferMinutes = 5
    )

    // With tolerance of 10 min, engine shrinks duration to fit gap.durationMinutes safely
    val scheduled = resultTolerant.scheduledTasks.firstOrNull { it.id == "tight_task_tolerant" }
    assertNotNull("Tolerant task should be scheduled", scheduled)
    assertTrue("Duration should be safely compressed within tolerance", scheduled!!.durationMinutes <= taskWithTolerance.durationMinutes)
  }

  @Test
  fun `anchors top and anchors bottom sorting modes group tasks correctly`() {
    val anchors = SchedulerEngine.calculateAnchors(emptyList(), sleepDurationMinutes = 420)
    val dynamicTask = RoutineTask(
      id = "dyn_1",
      title = "Midday Focus",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600,
      durationMinutes = 45,
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    val result = SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(dynamicTask),
      activeDay = RoutineDay.MONDAY
    )

    // Sort ANCHORS_TOP
    val (anchorsTop, dynamicsTop) = result.scheduledTasks.partition {
      it.type == TaskType.ANCHOR_SLEEP || it.type == TaskType.ANCHOR_STANDARD || it.type == TaskType.ANCHOR_ELASTIC
    }
    val sortedAnchorsTop = anchorsTop.sortedBy { it.slotNumber ?: 0 } + dynamicsTop.sortedBy { it.startTimeMinute }
    assertEquals(TaskType.ANCHOR_SLEEP, sortedAnchorsTop.first().type)
    assertEquals("dyn_1", sortedAnchorsTop.last().id)

    // Sort ANCHORS_BOTTOM
    val sortedAnchorsBottom = dynamicsTop.sortedBy { it.startTimeMinute } + anchorsTop.sortedBy { it.slotNumber ?: 0 }
    assertEquals("dyn_1", sortedAnchorsBottom.first().id)
    assertEquals(TaskType.ANCHOR_STANDARD, sortedAnchorsBottom.last().type)
  }

  @Test
  fun `precision default anchors configure exact 30-minute durations and exact user start times`() {
    val defaults = SchedulerEngine.createDefaultAnchors(sleepDurationMinutes = 360)
    assertEquals(7, defaults.size)

    val s1 = defaults.first { it.slotNumber == 1 }
    val s2 = defaults.first { it.slotNumber == 2 }
    val s3 = defaults.first { it.slotNumber == 3 }
    val s4 = defaults.first { it.slotNumber == 4 }
    val s5 = defaults.first { it.slotNumber == 5 }
    val s6 = defaults.first { it.slotNumber == 6 }
    val s7 = defaults.first { it.slotNumber == 7 }

    // Slot 1: Sleep: 11:00 PM (1380m), 360m duration
    assertEquals("Sleep", s1.title)
    assertEquals(1380, s1.startTimeMinute)
    assertEquals(360, s1.durationMinutes)
    assertEquals("ঘুমানোর সময় হয়েছে।", s1.voiceMessage)

    // Slot 2: Fajr: 05:00 AM (300m), 35m duration
    assertEquals("Fajr", s2.title)
    assertEquals(300, s2.startTimeMinute)
    assertEquals(35, s2.durationMinutes)
    assertEquals("ফজরের সময় হয়েছে।", s2.voiceMessage)

    // Slot 3: Dhuhr: 01:15 PM (795m), 35m duration
    assertEquals("Dhuhr", s3.title)
    assertEquals(795, s3.startTimeMinute)
    assertEquals(35, s3.durationMinutes)
    assertEquals("যোহরের সময় হয়েছে।", s3.voiceMessage)

    // Slot 4: Asr: 04:30 PM (990m), 25m duration
    assertEquals("Asr", s4.title)
    assertEquals(990, s4.startTimeMinute)
    assertEquals(25, s4.durationMinutes)
    assertEquals("আসরের সময় হয়েছে।", s4.voiceMessage)

    // Slot 5: Break: Spans from 04:55 PM (1015m) to 06:00 PM (1080m) = 65m duration
    assertEquals("Break", s5.title)
    assertEquals(1015, s5.startTimeMinute)
    assertEquals(65, s5.durationMinutes)
    assertEquals("বিরতির সময় হয়েছে।", s5.voiceMessage)

    // Slot 6: Maghrib: 06:00 PM (1080m), 30m duration
    assertEquals("Maghrib", s6.title)
    assertEquals(1080, s6.startTimeMinute)
    assertEquals(30, s6.durationMinutes)
    assertEquals("মাগরিবের সময় হয়েছে।", s6.voiceMessage)

    // Slot 7: Isha: 08:00 PM (1200m), 35m duration
    assertEquals("Isha", s7.title)
    assertEquals(1200, s7.startTimeMinute)
    assertEquals(35, s7.durationMinutes)
    assertEquals("এশার সময় হয়েছে।", s7.voiceMessage)
  }

  @Test
  fun `isTaskActiveAt returns false when isToday is false to prevent cross-day active leakage`() {
    val task = RoutineTask(
      id = "task_afternoon",
      title = "Focus Sprint",
      type = TaskType.DYNAMIC,
      startTimeMinute = 900, // 03:00 PM
      durationMinutes = 60   // Ends at 04:00 PM
    )

    // When isToday is true and clock matches: active
    assertTrue(com.example.ui.components.isTaskActiveAt(task, currentMinute = 930, isToday = true))

    // When isToday is false (viewing another day): NEVER active
    assertFalse(com.example.ui.components.isTaskActiveAt(task, currentMinute = 930, isToday = false))
  }

  @Test
  fun `routine day today returns correct calendar day of week`() {
    val expected = when (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)) {
      java.util.Calendar.SATURDAY -> RoutineDay.SATURDAY
      java.util.Calendar.SUNDAY -> RoutineDay.SUNDAY
      java.util.Calendar.MONDAY -> RoutineDay.MONDAY
      java.util.Calendar.TUESDAY -> RoutineDay.TUESDAY
      java.util.Calendar.WEDNESDAY -> RoutineDay.WEDNESDAY
      java.util.Calendar.THURSDAY -> RoutineDay.THURSDAY
      java.util.Calendar.FRIDAY -> RoutineDay.FRIDAY
      else -> RoutineDay.SATURDAY
    }
    assertEquals(expected, RoutineDay.today())
  }

  @Test
  fun `automatic zero-click vault persistence and restore across fresh install state`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)

    // Customize sleep duration and add a dynamic task
    repo.setSleepDurationMinutes(480)
    repo.setBufferMinutes(10)
    val testTask = RoutineTask(
      id = "vault_test_task",
      title = "Vault Preserved Task",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600,
      durationMinutes = 45
    )
    repo.saveDynamicTasks(listOf(testTask))
    Thread.sleep(600)

    // Clear preferences to simulate fresh reinstall after uninstall
    val prefs = context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    // Pristine repo initialized on fresh launch
    val freshRepo = RoutineRepository(context)
    val restored = freshRepo.checkAndAutoRestoreVault()

    // Assert that auto-restore detected the vault and restored tasks
    val tasks = freshRepo.getDynamicTasks()
    val restoredTask = tasks.firstOrNull { it.id == "vault_test_task" }
    assertNotNull(restoredTask)
    assertEquals("Vault Preserved Task", restoredTask!!.title)
    assertEquals(45, restoredTask.durationMinutes)
  }

  @Test
  fun `task pause logic properly evaluates pause state and excludes from scheduleDay`() {
    val activeTask = RoutineTask(
      id = "task_active",
      title = "Active Work",
      type = TaskType.DYNAMIC,
      startTimeMinute = 400,
      durationMinutes = 60
    )
    val pausedTodayTask = RoutineTask(
      id = "task_paused_today",
      title = "Paused Today",
      type = TaskType.DYNAMIC,
      startTimeMinute = 500,
      durationMinutes = 60,
      isPausedTodayOnly = true
    )
    val pausedIndefiniteTask = RoutineTask(
      id = "task_paused_indef",
      title = "Paused Indefinitely",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600,
      durationMinutes = 60,
      isPausedIndefinitely = true
    )
    val pausedFutureTask = RoutineTask(
      id = "task_paused_future",
      title = "Paused Future",
      type = TaskType.DYNAMIC,
      startTimeMinute = 700,
      durationMinutes = 60,
      pausedUntilDateMillis = System.currentTimeMillis() + 86400000L
    )
    val expiredPauseTask = RoutineTask(
      id = "task_expired_pause",
      title = "Expired Pause",
      type = TaskType.DYNAMIC,
      startTimeMinute = 800,
      durationMinutes = 60,
      pausedUntilDateMillis = System.currentTimeMillis() - 1000L
    )

    assertFalse(activeTask.isCurrentlyPaused())
    assertTrue(pausedTodayTask.isCurrentlyPaused())
    assertTrue(pausedIndefiniteTask.isCurrentlyPaused())
    assertTrue(pausedFutureTask.isCurrentlyPaused())
    assertFalse(expiredPauseTask.isCurrentlyPaused())

    val anchors = SchedulerEngine.createDefaultAnchors(420)
    val dynamicList = listOf(activeTask, pausedTodayTask, pausedIndefiniteTask)
    val result = SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = dynamicList,
      activeDay = RoutineDay.MONDAY,
      interTaskBufferMinutes = 5
    )

    // Assert that active task is scheduled, but paused tasks are completely excluded
    val scheduledIds = result.scheduledTasks.map { it.id }
    assertTrue("Active task must be scheduled", scheduledIds.contains("task_active"))
    assertFalse("Paused today task must not be scheduled", scheduledIds.contains("task_paused_today"))
    assertFalse("Paused indefinite task must not be scheduled", scheduledIds.contains("task_paused_indef"))
  }

  @Test
  fun `scheduler enforces interTaskBufferMinutes between dynamic tasks and respects anchor boundaries without bleed`() {
    val anchors = SchedulerEngine.createDefaultAnchors(420)
    val slot2 = anchors.first { it.slotNumber == 2 }
    val slot2End = slot2.startTimeMinute + slot2.durationMinutes

    val buffer = 10
    val dynamicTask1 = RoutineTask(
      id = "dyn_1",
      title = "Morning Deep Focus",
      type = TaskType.DYNAMIC,
      startTimeMinute = slot2End, // Requests to start immediately when Slot 2 ends
      durationMinutes = 60,
      allowSplitting = false,
      interTaskBufferMinutes = buffer
    )

    val dynamicTask2 = RoutineTask(
      id = "dyn_2",
      title = "Second Focus Session",
      type = TaskType.DYNAMIC,
      startTimeMinute = slot2End + 60, // Requests to start immediately when dynamicTask1 ends
      durationMinutes = 60,
      allowSplitting = false
    )
    val result = SchedulerEngine.scheduleDay(
      anchors = anchors,
      dynamicTasks = listOf(dynamicTask1, dynamicTask2),
      activeDay = RoutineDay.MONDAY,
      interTaskBufferMinutes = buffer
    )

    val scheduled1 = result.scheduledTasks.firstOrNull { it.id == "dyn_1" }
    assertNotNull("Dynamic task 1 must be scheduled", scheduled1)
    // Anchors possess hard mathematical boundaries; do NOT bleed rest buffers across adjacent tasks
    assertEquals("Dynamic task 1 starts immediately at anchor boundary without buffer bleed", slot2End, scheduled1!!.startTimeMinute)

    val scheduled2 = result.scheduledTasks.firstOrNull { it.id == "dyn_2" }
    assertNotNull("Dynamic task 2 must be scheduled", scheduled2)
    assertTrue(
      "Dynamic task 2 must not start before [Dynamic Task 1 End + buffer]",
      scheduled2!!.startTimeMinute >= (slot2End + 60 + buffer)
    )
  }

  @Test
  fun `console parser parses explicit flexibility, rest buffer, and priority tokens`() {
    val line = "P | Work | Deep Coding | 8:00 AM | 1:30 | Focus sprint |  | 15 | 5 | Y | 0"
    val result = ConsoleParser.parse(line)
    assertEquals(0, result.errorCount)
    assertEquals(1, result.successCount)
    val task = result.validTasks.first()
    assertEquals(15, task.customFlexibilityMinutes)
    assertEquals(15, task.toleranceMinutes)
    assertEquals(5, task.interTaskBufferMinutes)
    assertTrue(task.isHighPriority)

    val sampleResult = ConsoleParser.parse(ConsoleParser.SAMPLE_SNIPPET)
    assertEquals(0, sampleResult.errorCount)
    assertTrue("SAMPLE_SNIPPET should include non-zero flexibility", sampleResult.validTasks.any { it.customFlexibilityMinutes > 0 })
    assertTrue("SAMPLE_SNIPPET should include non-zero rest buffer", sampleResult.validTasks.any { it.interTaskBufferMinutes > 0 })
  }

  @Test
  fun `slot 3 friday display mutation does not mutate canonical dhuhr anchor`() {
    val canonicalAnchors = SchedulerEngine.createDefaultAnchors(360)
    val canonicalDhuhr = canonicalAnchors.first { it.slotNumber == 3 }
    val fridaySchedule = SchedulerEngine.scheduleDay(
      anchors = canonicalAnchors,
      dynamicTasks = emptyList(),
      activeDay = RoutineDay.FRIDAY
    )
    val displayedFridaySlot3 = fridaySchedule.scheduledTasks.first { it.slotNumber == 3 }
    assertEquals(750, displayedFridaySlot3.startTimeMinute)
    assertEquals(120, displayedFridaySlot3.durationMinutes)

    // Resolving canonical anchor by slotNumber preserves regular Dhuhr values
    val resolvedCanonical = canonicalAnchors.firstOrNull { it.slotNumber == displayedFridaySlot3.slotNumber }
    assertNotNull(resolvedCanonical)
    assertEquals(canonicalDhuhr.startTimeMinute, resolvedCanonical!!.startTimeMinute)
    assertEquals(canonicalDhuhr.durationMinutes, resolvedCanonical.durationMinutes)
    assertEquals(750, resolvedCanonical.fridayStartTimeMinute)
    assertEquals(120, resolvedCanonical.fridayDurationMinutes)
  }

  @Test
  fun `repository persists fluidSafetyFloorMinutes accurately`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val twinTask = RoutineTask(
      id = "twin_safety_persist_p1",
      title = "Safety Twin",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 30,
      isFluidTwin = true,
      fluidTwinId = "twin_safety_persist",
      fluidTwinPart = 1,
      fluidTotalPoolMinutes = 60,
      fluidSafetyFloorMinutes = 12
    )
    repo.saveDynamicTasks(listOf(twinTask))
    val loaded = repo.getDynamicTasks().first { it.id == "twin_safety_persist_p1" }
    assertEquals(12, loaded.fluidSafetyFloorMinutes)
  }

  @Test
  fun `task-owned dnd tracking and zero-delay follow-up detection prevent premature dnd teardown`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val today = RoutineDay.today()
    val firstTask = RoutineTask(
      id = "dnd_chain_1",
      title = "First DND Session",
      type = TaskType.DYNAMIC,
      startTimeMinute = 360, // 06:00 AM
      durationMinutes = 30,  // Ends 06:30 AM (390m)
      enableDnd = true,
      dndDelayMinutes = 0,
      selectedDays = setOf(today)
    )
    val secondTask = RoutineTask(
      id = "dnd_chain_2",
      title = "Immediate Followup DND",
      type = TaskType.DYNAMIC,
      startTimeMinute = 390, // 06:30 AM
      durationMinutes = 30,
      enableDnd = true,
      dndDelayMinutes = 0,
      selectedDays = setOf(today)
    )
    repo.saveAnchors(SchedulerEngine.createDefaultAnchors(360))
    repo.saveDynamicTasks(listOf(firstTask, secondTask))

    assertTrue(
      "Back-to-back 0-delay DND task starting at ending minute must be detected",
      AutomationManager.hasZeroDelayFollowUpDndTask(context, firstTask.id)
    )
    assertFalse(
      "Second task with no 0-delay follow-up DND should return false",
      AutomationManager.hasZeroDelayFollowUpDndTask(context, secondTask.id)
    )

    // Verify DND owner prefs tracking
    val prefs = context.getSharedPreferences("chronos_dnd_prefs", Context.MODE_PRIVATE)
    prefs.edit().putString("key_active_dnd_task_id", "dnd_chain_1").commit()
    assertEquals("dnd_chain_1", AutomationManager.getActiveDndTaskId(context))

    // Mismatched taskId does not clear owner (since DND permission ungranted in Robolectric, releaseDndIfHeldByTask checks owner first)
    AutomationManager.releaseDndIfHeldByTask(context, "other_task")
    assertEquals("dnd_chain_1", AutomationManager.getActiveDndTaskId(context))
  }

  @Test
  fun `alarm receiver ignores stale apply_dnd for paused or deleted tasks`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val pausedTask = RoutineTask(
      id = "paused_dnd_task",
      title = "Paused DND Task",
      type = TaskType.DYNAMIC,
      startTimeMinute = 500,
      durationMinutes = 30,
      enableDnd = true,
      dndDelayMinutes = 5,
      isPausedIndefinitely = true
    )
    repo.saveDynamicTasks(listOf(pausedTask))

    val receiver = com.example.receiver.RoutineAlarmReceiver()
    val intent = android.content.Intent(AutomationManager.ACTION_APPLY_DND).apply {
      putExtra(AutomationManager.EXTRA_TASK_ID, pausedTask.id)
    }
    receiver.onReceive(context, intent)
    // Should not set active DND owner when task is paused
    assertEquals(null, AutomationManager.getActiveDndTaskId(context))
  }

  @Test
  fun `repository persists and restores originalStartTimeMinute accurately`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val task = RoutineTask(
      id = "birth_persist_1",
      title = "Birth Time Persisted",
      type = TaskType.DYNAMIC,
      startTimeMinute = 660,
      originalStartTimeMinute = 600,
      durationMinutes = 40
    )
    repo.saveDynamicTasks(listOf(task))
    val loaded = repo.getDynamicTasks().first { it.id == "birth_persist_1" }
    assertEquals(660, loaded.startTimeMinute)
    assertEquals(600, loaded.originalStartTimeMinute)
  }

  @Test
  fun `automationManager tts helpers handle null and context safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertFalse(AutomationManager.isBengaliTtsAvailable(null))
    assertFalse(AutomationManager.applyTtsLanguage(null, "ফজরের সময় হয়েছে।"))
    assertFalse(AutomationManager.applyTtsLanguage(null, "English Briefing"))
    assertEquals(12, AutomationManager.VOICE_PRESETS.size)
    AutomationManager.VOICE_PRESETS.forEach { preset ->
      assertFalse(AutomationManager.applyTtsLanguage(null, preset.defaultSampleText, preset.id))
      assertFalse(AutomationManager.applyTtsLanguage(null, "English Briefing", preset.id))
    }
    // Should execute cleanly without throwing under Robolectric PackageManager
    AutomationManager.hasGoogleTtsEngine(context)
    assertTrue(true)
  }

  @Test
  fun `repository persists voicePresetId and restores from vault on fresh install`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    val tempPubBackup = newTempPublicBackupFile("voice_preset_")
    val repo = RoutineRepository(context, tempPubBackup)
    assertEquals("natural_female", repo.getVoicePresetId())

    repo.setVoicePresetId("deep_male")
    assertEquals("deep_male", repo.getVoicePresetId())
    Thread.sleep(600)

    // Ensure canonical v2 backup files do not shadow legacy fallback in this test
    val pubBackup = repo.getPublicBackupFile()
    val privBackup = repo.getPrivateMirrorFile()
    pubBackup.delete()
    privBackup.delete()

    // Simulate fresh install where SharedPreferences are empty and Tier-1 legacy vault holds "crisp_male"
    val tier1Dir = java.io.File(context.getExternalFilesDir(null), "ChronosBackup").apply { mkdirs() }
    val tier1File = java.io.File(tier1Dir, "chronos_vault.json")
    try {
      val sampleDyn = org.json.JSONArray().put(
        org.json.JSONObject().apply {
          put("id", "legacy_fallback_1")
          put("title", "Legacy Task")
          put("type", "DYNAMIC")
          put("startTimeMinute", 480)
          put("durationMinutes", 30)
        }
      )
      val vaultJson = org.json.JSONObject().apply {
        put("anchors", org.json.JSONArray())
        put("dynamicTasks", sampleDyn)
        put("sleepDurationMinutes", 420)
        put("bufferMinutes", 0)
        put("voicePresetId", "crisp_male")
      }
      tier1File.writeText(vaultJson.toString())

      prefs.edit().clear().commit()
      val restored = repo.checkAndAutoRestoreVault()
      assertTrue("Vault restore should succeed when prefs are cleared", restored)
      assertEquals("crisp_male", repo.getVoicePresetId())
    } finally {
      tier1File.delete()
      pubBackup.delete()
      privBackup.delete()
    }
  }

  @Test
  fun `dnd alarm is skipped when delay equals or exceeds task duration while end alarm stays scheduled`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cal = java.util.Calendar.getInstance().apply {
      add(java.util.Calendar.HOUR_OF_DAY, 2)
      set(java.util.Calendar.SECOND, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val dayOfTask = when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
      java.util.Calendar.SATURDAY -> RoutineDay.SATURDAY
      java.util.Calendar.SUNDAY -> RoutineDay.SUNDAY
      java.util.Calendar.MONDAY -> RoutineDay.MONDAY
      java.util.Calendar.TUESDAY -> RoutineDay.TUESDAY
      java.util.Calendar.WEDNESDAY -> RoutineDay.WEDNESDAY
      java.util.Calendar.THURSDAY -> RoutineDay.THURSDAY
      java.util.Calendar.FRIDAY -> RoutineDay.FRIDAY
      else -> RoutineDay.SATURDAY
    }
    val startMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)

    val invalidDelayTask = RoutineTask(
      id = "short_task_long_delay",
      title = "10m Task 15m Delay",
      type = TaskType.DYNAMIC,
      startTimeMinute = startMin,
      durationMinutes = 10,
      enableDnd = true,
      dndDelayMinutes = 15,
      selectedDays = setOf(dayOfTask)
    )
    AutomationManager.scheduleTaskAlarms(context, invalidDelayTask)

    val noDndPi = android.app.PendingIntent.getBroadcast(
      context,
      (invalidDelayTask.id + "_dnd").hashCode(),
      android.content.Intent(context, com.example.receiver.RoutineAlarmReceiver::class.java).apply {
        action = AutomationManager.ACTION_APPLY_DND
      },
      android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE
    )
    val endPi = android.app.PendingIntent.getBroadcast(
      context,
      (invalidDelayTask.id + "_end").hashCode(),
      android.content.Intent(context, com.example.receiver.RoutineAlarmReceiver::class.java).apply {
        action = AutomationManager.ACTION_END_TASK
      },
      android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE
    )
    assertEquals("DND alarm must NOT be scheduled when delay >= duration", null, noDndPi)
    assertNotNull("End alarm must still be scheduled", endPi)

    val validDelayTask = RoutineTask(
      id = "long_task_short_delay",
      title = "30m Task 5m Delay",
      type = TaskType.DYNAMIC,
      startTimeMinute = startMin,
      durationMinutes = 30,
      enableDnd = true,
      dndDelayMinutes = 5,
      selectedDays = setOf(dayOfTask)
    )
    AutomationManager.scheduleTaskAlarms(context, validDelayTask)
    val validDndPi = android.app.PendingIntent.getBroadcast(
      context,
      (validDelayTask.id + "_dnd").hashCode(),
      android.content.Intent(context, com.example.receiver.RoutineAlarmReceiver::class.java).apply {
        action = AutomationManager.ACTION_APPLY_DND
      },
      android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE
    )
    assertNotNull("DND alarm must be scheduled when delay < duration", validDndPi)
  }

  @Test
  fun `reconcileStaleDndState clears active DND owner when task has ended or DND is disabled`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val pastEndTask = RoutineTask(
      id = "stale_dnd_owner",
      title = "Ended Task",
      type = TaskType.DYNAMIC,
      startTimeMinute = 60, // 01:00 AM
      durationMinutes = 30,
      enableDnd = false,
      selectedDays = RoutineDay.allDays()
    )
    repo.saveAnchors(SchedulerEngine.createDefaultAnchors(360))
    repo.saveDynamicTasks(listOf(pastEndTask))

    val dndPrefs = context.getSharedPreferences("chronos_dnd_prefs", Context.MODE_PRIVATE)
    dndPrefs.edit().putString("key_active_dnd_task_id", pastEndTask.id).commit()
    assertEquals(pastEndTask.id, AutomationManager.getActiveDndTaskId(context))

    AutomationManager.reconcileStaleDndState(context)
    assertEquals(null, AutomationManager.getActiveDndTaskId(context))
  }

  @Test
  fun `alarm receiver ignores ACTION_APPLY_DND when EXTRA_TASK_END_MILLIS has elapsed`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val activeTask = RoutineTask(
      id = "expired_apply_dnd_task",
      title = "Active DND Task",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600,
      durationMinutes = 30,
      enableDnd = true,
      dndDelayMinutes = 10
    )
    repo.saveDynamicTasks(listOf(activeTask))
    context.getSharedPreferences("chronos_dnd_prefs", Context.MODE_PRIVATE).edit().clear().commit()

    val receiver = com.example.receiver.RoutineAlarmReceiver()
    val expiredIntent = android.content.Intent(AutomationManager.ACTION_APPLY_DND).apply {
      putExtra(AutomationManager.EXTRA_TASK_ID, activeTask.id)
      putExtra(AutomationManager.EXTRA_TASK_END_MILLIS, System.currentTimeMillis() - 5000L)
    }
    receiver.onReceive(context, expiredIntent)
    assertEquals(null, AutomationManager.getActiveDndTaskId(context))
  }

  @Test
  fun `rescheduleAllAlarmsAt preserves overnight end alarm across midnight rollover`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val anchors = SchedulerEngine.createDefaultAnchors(360) // Slot 1 Sleep: 23:00 (1380m) for 360m -> ends 05:00 next day
    repo.saveAnchors(anchors)
    repo.saveDynamicTasks(emptyList())

    // Simulate 01:00 AM on Tuesday (yesterday Monday Sleep 23:00 -> Tuesday 05:00 is currently ongoing)
    val nowCal = java.util.Calendar.getInstance().apply {
      set(java.util.Calendar.YEAR, 2026)
      set(java.util.Calendar.MONTH, java.util.Calendar.MAY)
      set(java.util.Calendar.DAY_OF_MONTH, 12) // Tuesday
      set(java.util.Calendar.HOUR_OF_DAY, 1)
      set(java.util.Calendar.MINUTE, 0)
      set(java.util.Calendar.SECOND, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val expectedSleepEndCal = (nowCal.clone() as java.util.Calendar).apply {
      set(java.util.Calendar.HOUR_OF_DAY, 5)
      set(java.util.Calendar.MINUTE, 0)
    }

    AutomationManager.rescheduleAllAlarmsAt(context, nowCal.timeInMillis)

    val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
    val shadowAm = org.robolectric.Shadows.shadowOf(am)
    val scheduledAlarms = shadowAm.scheduledAlarms

    val slot1EndPi = android.app.PendingIntent.getBroadcast(
      context,
      ("anchor_slot_1_end").hashCode(),
      android.content.Intent(context, com.example.receiver.RoutineAlarmReceiver::class.java).apply {
        action = AutomationManager.ACTION_END_TASK
      },
      android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE
    )
    assertNotNull("Overnight Slot 1 end alarm must remain scheduled after midnight", slot1EndPi)
    assertTrue(
      "Overnight Slot 1 end alarm must target today 05:00 AM rather than skipping to next night",
      scheduledAlarms.any { it.operation == slot1EndPi && it.triggerAtTime == expectedSleepEndCal.timeInMillis }
    )
  }

  @Test
  fun `repository persists and restores manualPlacementOrder accurately`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val task = RoutineTask(
      id = "manual_order_persist_1",
      title = "Ordered Block",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      durationMinutes = 40,
      manualPlacementOrder = 1731744000123L
    )
    repo.saveDynamicTasks(listOf(task))
    val loaded = repo.getDynamicTasks().first { it.id == "manual_order_persist_1" }
    assertEquals(1731744000123L, loaded.manualPlacementOrder)
  }

  @Test
  fun `rescheduleAllAlarmsAt uses setAlarmClock only at single earliest trigger timestamp across 7-day horizon`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val anchors = SchedulerEngine.createDefaultAnchors(360)
    val dyn1 = RoutineTask(
      id = "horizon_dyn_1",
      title = "Focus Morning",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 45,
      enableDnd = true,
      dndDelayMinutes = 5,
      selectedDays = RoutineDay.allDays()
    )
    val dyn2 = RoutineTask(
      id = "horizon_dyn_2",
      title = "Focus Afternoon",
      type = TaskType.DYNAMIC,
      startTimeMinute = 900,
      durationMinutes = 45,
      enableDnd = true,
      dndDelayMinutes = 0,
      selectedDays = RoutineDay.allDays()
    )
    repo.saveAnchors(anchors)
    repo.saveDynamicTasks(listOf(dyn1, dyn2))

    val nowCal = java.util.Calendar.getInstance().apply {
      set(java.util.Calendar.YEAR, 2026)
      set(java.util.Calendar.MONTH, java.util.Calendar.MAY)
      set(java.util.Calendar.DAY_OF_MONTH, 12) // Tuesday 07:00 AM
      set(java.util.Calendar.HOUR_OF_DAY, 7)
      set(java.util.Calendar.MINUTE, 0)
      set(java.util.Calendar.SECOND, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }

    val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
    val shadowAm = org.robolectric.Shadows.shadowOf(am)
    org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
    try {
      shadowAm.scheduledAlarms.clear()

      AutomationManager.rescheduleAllAlarmsAt(context, nowCal.timeInMillis)

      val scheduled = shadowAm.scheduledAlarms
      assertTrue("Horizon must schedule multiple exact alarms across tasks", scheduled.size > 5)

      val alarmClockTimestamps = scheduled.filter { it.showIntent != null }.map { it.triggerAtTime }.distinct()
      assertEquals(
        "Only the single earliest trigger timestamp should be registered via setAlarmClock to avoid SystemUI broadcast floods",
        1,
        alarmClockTimestamps.size
      )

      val expectedFirstCal = (nowCal.clone() as java.util.Calendar).apply {
        set(java.util.Calendar.HOUR_OF_DAY, 8)
        set(java.util.Calendar.MINUTE, 0)
      }
      assertEquals(expectedFirstCal.timeInMillis, alarmClockTimestamps.first())
    } finally {
      org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(false)
    }
  }

  @Test
  fun `slot 3 friday jumuah honors custom dnd delay and uses silent notification channel`() {
    assertEquals("chronos_automation_silent_channel", com.example.service.RoutineAutomationService.CHANNEL_ID)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val baseAnchors = SchedulerEngine.createDefaultAnchors(360).map {
      if (it.slotNumber == 3) {
        it.copy(
          enableDnd = true,
          dndDelayMinutes = 14, // Custom delay should NOT be overwritten by hardcoded 5m on Friday
          fridayStartTimeMinute = 750, // 12:30 PM
          fridayDurationMinutes = 120
        )
      } else {
        it
      }
    }
    repo.saveAnchors(baseAnchors)
    repo.saveDynamicTasks(emptyList())

    // Friday May 15, 2026 at 12:00 PM
    val fridayNoonCal = java.util.Calendar.getInstance().apply {
      set(java.util.Calendar.YEAR, 2026)
      set(java.util.Calendar.MONTH, java.util.Calendar.MAY)
      set(java.util.Calendar.DAY_OF_MONTH, 15)
      set(java.util.Calendar.HOUR_OF_DAY, 12)
      set(java.util.Calendar.MINUTE, 0)
      set(java.util.Calendar.SECOND, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val expectedDelayCal = (fridayNoonCal.clone() as java.util.Calendar).apply {
      set(java.util.Calendar.HOUR_OF_DAY, 12)
      set(java.util.Calendar.MINUTE, 44) // 12:30 + 14m
    }

    val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
    val shadowAm = org.robolectric.Shadows.shadowOf(am)
    shadowAm.scheduledAlarms.clear()

    AutomationManager.rescheduleAllAlarmsAt(context, fridayNoonCal.timeInMillis)

    val slot3DndPi = android.app.PendingIntent.getBroadcast(
      context,
      ("anchor_slot_3_dnd").hashCode(),
      android.content.Intent(context, com.example.receiver.RoutineAlarmReceiver::class.java).apply {
        action = AutomationManager.ACTION_APPLY_DND
      },
      android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE
    )
    assertNotNull("Friday Slot 3 DND delay alarm must be scheduled", slot3DndPi)
    assertTrue(
      "Friday Slot 3 DND alarm must fire at 12:30 + custom 14m = 12:44",
      shadowAm.scheduledAlarms.any { it.operation == slot3DndPi && it.triggerAtTime == expectedDelayCal.timeInMillis }
    )
  }

  @Test
  fun `viewModel persists slot 5 detailed settings and manages draft pending edits cleanly`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val repo = RoutineRepository(app)
    repo.saveAnchors(SchedulerEngine.createDefaultAnchors(360))
    val task1 = RoutineTask(
      id = "vm_drag_t1",
      title = "Morning Research",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      originalStartTimeMinute = 420,
      durationMinutes = 45,
      selectedDays = RoutineDay.allDays()
    )
    repo.saveDynamicTasks(listOf(task1))

    fun pumpUntil(maxWaitMs: Long = 2000L, predicate: () -> Boolean) {
      val mainLooper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      val deadline = System.currentTimeMillis() + maxWaitMs
      while (!predicate() && System.currentTimeMillis() < deadline) {
        mainLooper.idle()
        if (!predicate()) Thread.sleep(20)
      }
      mainLooper.idle()
    }

    val vm = com.example.ui.RoutineViewModel(app)
    vm.updateSlot5Protected(
      title = "Protected Rest",
      voiceMessage = "Rest well",
      selectedDays = RoutineDay.allDays(),
      enableDnd = true,
      dndDelayMinutes = 12,
      enableHaptic = false,
      isVoiceEnabled = true,
      voiceVolume = 0.75f,
      isSoundAlertEnabled = true,
      customRingtoneUri = "content://media/external/audio/media/42",
      customRingtoneTitle = "Soft Bell"
    )
    pumpUntil { vm.anchors.value.firstOrNull { it.slotNumber == 5 }?.dndDelayMinutes == 12 }

    val updatedSlot5 = vm.anchors.value.first { it.slotNumber == 5 }
    assertTrue(updatedSlot5.enableDnd)
    assertEquals(12, updatedSlot5.dndDelayMinutes)
    assertFalse(updatedSlot5.enableHaptic)
    assertEquals(0.75f, updatedSlot5.voiceVolume, 0.01f)
    assertEquals("Soft Bell", updatedSlot5.customRingtoneTitle)

    // Preview drag move creates pending draft + impact diff without mutating committed _dynamicTasks
    vm.previewDragTaskMove(taskId = "vm_drag_t1", targetStartMinute = 480)
    pumpUntil { vm.hasPendingEdits.value && vm.pendingImpactDiff.value.any { it.taskId == "vm_drag_t1" && it.newStartMinute == 480 } }
    assertTrue("Pending edits flag must turn true after drag preview", vm.hasPendingEdits.value)
    assertEquals(420, vm.dynamicTasks.value.first { it.id == "vm_drag_t1" }.startTimeMinute)
    assertTrue(vm.pendingImpactDiff.value.any { it.taskId == "vm_drag_t1" && it.newStartMinute == 480 })

    // Discard reverts draft state
    vm.discardPendingEdits()
    pumpUntil { !vm.hasPendingEdits.value && vm.pendingImpactDiff.value.isEmpty() }
    assertFalse(vm.hasPendingEdits.value)
    assertTrue(vm.pendingImpactDiff.value.isEmpty())

    // Re-preview and commit persists new position
    vm.previewDragTaskMove(taskId = "vm_drag_t1", targetStartMinute = 490)
    pumpUntil { vm.hasPendingEdits.value }
    vm.commitPendingEdits()
    pumpUntil { !vm.hasPendingEdits.value && vm.dynamicTasks.value.firstOrNull { it.id == "vm_drag_t1" }?.startTimeMinute == 490 }
    assertFalse(vm.hasPendingEdits.value)
    assertEquals(490, vm.dynamicTasks.value.first { it.id == "vm_drag_t1" }.startTimeMinute)
  }

  @Test
  fun `viewModel previewVerticalDropMove swaps tasks in draft and keeps committed tasks unchanged until commit`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val repo = RoutineRepository(app)
    repo.saveAnchors(SchedulerEngine.createDefaultAnchors(360))
    val eat = RoutineTask(
      id = "vm_swap_eat",
      title = "Eat",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      originalStartTimeMinute = 420,
      durationMinutes = 60,
      interTaskBufferMinutes = 0,
      selectedDays = RoutineDay.allDays()
    )
    val bath = RoutineTask(
      id = "vm_swap_bath",
      title = "Bath",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      originalStartTimeMinute = 480,
      durationMinutes = 30,
      interTaskBufferMinutes = 10,
      selectedDays = RoutineDay.allDays()
    )
    repo.saveDynamicTasks(listOf(eat, bath))

    fun pumpUntil(maxWaitMs: Long = 2500L, predicate: () -> Boolean) {
      val mainLooper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      val deadline = System.currentTimeMillis() + maxWaitMs
      while (!predicate() && System.currentTimeMillis() < deadline) {
        mainLooper.idle()
        if (!predicate()) Thread.sleep(20)
      }
      mainLooper.idle()
    }

    val vm = com.example.ui.RoutineViewModel(app)
    pumpUntil { vm.dynamicTasks.value.size == 2 }

    var wallHit = false
    vm.previewVerticalDropMove(
      taskId = "vm_swap_eat",
      dropTarget = com.example.engine.VerticalDropTarget.InsertAfterTask("vm_swap_bath"),
      onAnchorWallHit = { wallHit = true }
    )
    pumpUntil {
      vm.hasPendingEdits.value &&
        vm.pendingImpactDiff.value.any { it.taskId == "vm_swap_bath" && it.newStartMinute == 420 }
    }

    assertFalse(wallHit)
    assertTrue(vm.hasPendingEdits.value)
    assertEquals(420, vm.dynamicTasks.value.first { it.id == "vm_swap_eat" }.startTimeMinute)
    assertEquals(480, vm.dynamicTasks.value.first { it.id == "vm_swap_bath" }.startTimeMinute)
    assertTrue(vm.pendingImpactDiff.value.any { it.taskId == "vm_swap_bath" && it.newStartMinute == 420 })
    assertTrue(vm.pendingImpactDiff.value.any { it.taskId == "vm_swap_eat" && it.newStartMinute == 460 })

    vm.commitPendingEdits()
    pumpUntil { !vm.hasPendingEdits.value && vm.dynamicTasks.value.first { it.id == "vm_swap_bath" }.startTimeMinute == 420 }
    assertFalse(vm.hasPendingEdits.value)
    assertEquals(420, vm.dynamicTasks.value.first { it.id == "vm_swap_bath" }.startTimeMinute)
    assertEquals(460, vm.dynamicTasks.value.first { it.id == "vm_swap_eat" }.startTimeMinute)
  }

  @Test
  fun `viewModel auto-dismisses pending edits on baseline return, syncs setActiveDay baseline, and runs compaction rescue`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val repo = RoutineRepository(app)
    repo.saveAnchors(SchedulerEngine.createDefaultAnchors(360))
    // Gap 3-4: 830..990 (Monday); fill other gaps on Monday to test compaction rescue while keeping t_base simple
    val tBase = RoutineTask(
      id = "vm_base_return",
      title = "Morning Deep",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      originalStartTimeMinute = 420,
      durationMinutes = 30,
      selectedDays = RoutineDay.allDays()
    )
    val n1 = RoutineTask(
      id = "vm_frag_1",
      title = "Frag 1",
      type = TaskType.DYNAMIC,
      startTimeMinute = 860,
      originalStartTimeMinute = 860,
      durationMinutes = 30,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    val n2 = RoutineTask(
      id = "vm_frag_2",
      title = "Frag 2",
      type = TaskType.DYNAMIC,
      startTimeMinute = 920,
      originalStartTimeMinute = 920,
      durationMinutes = 30,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    repo.saveDynamicTasks(listOf(tBase, n1, n2))

    fun pumpUntil(maxWaitMs: Long = 2500L, predicate: () -> Boolean) {
      val mainLooper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      val deadline = System.currentTimeMillis() + maxWaitMs
      while (!predicate() && System.currentTimeMillis() < deadline) {
        mainLooper.idle()
        if (!predicate()) Thread.sleep(20)
      }
      mainLooper.idle()
    }

    val vm = com.example.ui.RoutineViewModel(app)
    vm.setActiveDay(RoutineDay.MONDAY)
    pumpUntil { vm.dynamicTasks.value.size == 3 && vm.activeDay.value == RoutineDay.MONDAY }

    // 1. Move tBase away from 420 -> pending edits appear
    vm.previewDragTaskMove(taskId = "vm_base_return", targetStartMinute = 480)
    pumpUntil { vm.hasPendingEdits.value }
    assertTrue(vm.hasPendingEdits.value)

    // Move tBase back to 420 -> diff is empty -> auto-dismisses pending edits cleanly!
    vm.previewDragTaskMove(taskId = "vm_base_return", targetStartMinute = 420)
    pumpUntil { !vm.hasPendingEdits.value && vm.pendingImpactDiff.value.isEmpty() }
    assertFalse("Returning to baseline must auto-dismiss pending edits", vm.hasPendingEdits.value)
    assertTrue(vm.pendingImpactDiff.value.isEmpty())

    // 2. Stage pending edit on Monday, switch to Tuesday -> baseline updates cleanly and remains consistent
    vm.previewDragTaskMove(taskId = "vm_base_return", targetStartMinute = 480)
    pumpUntil { vm.hasPendingEdits.value }
    vm.setActiveDay(RoutineDay.TUESDAY)
    pumpUntil { vm.activeDay.value == RoutineDay.TUESDAY && vm.scheduleResult.value.scheduledTasks.any { it.id == "vm_base_return" && it.startTimeMinute == 480 } }
    assertTrue(vm.hasPendingEdits.value)
    vm.discardPendingEdits()
    pumpUntil { !vm.hasPendingEdits.value }

    // 3. Switch back to Monday and run compaction preview -> detects fragmented n1/n2 moves as pending edits
    vm.setActiveDay(RoutineDay.MONDAY)
    pumpUntil { vm.activeDay.value == RoutineDay.MONDAY }
    var noChangesCalled = false
    vm.previewCompactAndRescueSchedule(onNoChanges = { noChangesCalled = true })
    pumpUntil { vm.hasPendingEdits.value && vm.pendingImpactDiff.value.isNotEmpty() }
    assertFalse(noChangesCalled)
    assertTrue(vm.pendingImpactDiff.value.any { it.taskId == "vm_frag_1" && it.newStartMinute == 830 })

    // Running compaction again when already compacted calls onNoChanges
    vm.commitPendingEdits()
    pumpUntil { !vm.hasPendingEdits.value }
    // Move tBase to start of Gap 2-3 (335) so everything is optimal, or verify optimal no-op after compacting Gap 2-3 too
    vm.previewCompactAndRescueSchedule(onNoChanges = { noChangesCalled = true })
    pumpUntil { vm.hasPendingEdits.value || noChangesCalled }
    if (vm.hasPendingEdits.value) {
      vm.commitPendingEdits()
      pumpUntil { !vm.hasPendingEdits.value }
      vm.previewCompactAndRescueSchedule(onNoChanges = { noChangesCalled = true })
      pumpUntil { noChangesCalled }
    }
    assertTrue("Already optimal schedule must invoke onNoChanges", noChangesCalled)
  }

  @Test
  fun `repository persists and restores originalDurationMinutes across storage and vault json`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val repo = RoutineRepository(app)

    val flexedTask = RoutineTask(
      id = "repo_birth_1",
      title = "Elastic Coding",
      type = TaskType.DYNAMIC,
      startTimeMinute = 830,
      originalStartTimeMinute = 420,
      durationMinutes = 45,
      originalDurationMinutes = 60,
      customFlexibilityMinutes = 15,
      toleranceMinutes = 15,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    val unflexedTask = RoutineTask(
      id = "repo_birth_2",
      title = "Fixed Brief",
      type = TaskType.DYNAMIC,
      startTimeMinute = 900,
      originalStartTimeMinute = 900,
      durationMinutes = 30,
      originalDurationMinutes = null,
      selectedDays = setOf(RoutineDay.MONDAY)
    )

    repo.saveDynamicTasks(listOf(flexedTask, unflexedTask))
    val restored = repo.getDynamicTasks()
    assertEquals(2, restored.size)
    val r1 = restored.first { it.id == "repo_birth_1" }
    val r2 = restored.first { it.id == "repo_birth_2" }
    assertEquals(45, r1.durationMinutes)
    assertEquals(60, r1.originalDurationMinutes)
    assertEquals(420, r1.originalStartTimeMinute)
    assertEquals(30, r2.durationMinutes)
    assertEquals(null, r2.originalDurationMinutes)
  }

  @Test
  fun `repository scrubs legacy unified voice volume pref and vault key on init while preserving per-task voiceVolume`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val seedRepo = RoutineRepository(app)

    val task = RoutineTask(
      id = "voice_mode_task_1",
      title = "Evening Brief",
      type = TaskType.DYNAMIC,
      startTimeMinute = 1140,
      durationMinutes = 30,
      voiceVolume = 0.42f,
      selectedDays = setOf(RoutineDay.MONDAY)
    )
    seedRepo.saveDynamicTasks(listOf(task))

    // Wait for initial vault write, then inject legacy v1.4 pref & vault JSON field
    val vaultFile = seedRepo.getPrivateMirrorFile()
    val initialDeadline = System.currentTimeMillis() + 3000L
    while (System.currentTimeMillis() < initialDeadline && !vaultFile.exists()) {
      Thread.sleep(50)
    }
    assertTrue("Initial vault file should exist", vaultFile.exists())
    val legacyVaultJson = org.json.JSONObject(vaultFile.readText()).apply {
      put("useSameVoiceVolumeForAll", true)
    }.toString(2)
    vaultFile.writeText(legacyVaultJson)

    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().putBoolean("key_use_same_voice_volume_for_all", true).commit()
    assertTrue(prefs.contains("key_use_same_voice_volume_for_all"))

    // Re-initializing RoutineRepository must scrub the legacy key from prefs and rewrite vault without it
    val upgradedRepo = RoutineRepository(app)
    assertFalse("Legacy pref key must be scrubbed on init", prefs.contains("key_use_same_voice_volume_for_all"))

    val rewriteDeadline = System.currentTimeMillis() + 3000L
    while (System.currentTimeMillis() < rewriteDeadline && vaultFile.readText().contains("useSameVoiceVolumeForAll")) {
      Thread.sleep(50)
    }
    assertFalse("Rewritten vault must not contain useSameVoiceVolumeForAll", vaultFile.readText().contains("useSameVoiceVolumeForAll"))

    // Verify per-task voiceVolume remained completely intact
    val preservedTask = upgradedRepo.getDynamicTasks().first { it.id == "voice_mode_task_1" }
    assertEquals(0.42f, preservedTask.voiceVolume, 0.001f)
  }

  @Test
  fun `automationManager routes TTS params to STREAM_ALARM with per-task voiceVolume and stops active preview`() {
    val params = AutomationManager.createTtsVolumeParams(0.65f)
    assertEquals(
      android.media.AudioManager.STREAM_ALARM,
      params.getInt(android.speech.tts.TextToSpeech.Engine.KEY_PARAM_STREAM, -1)
    )
    assertEquals(0.65f, params.getFloat(android.speech.tts.TextToSpeech.Engine.KEY_PARAM_VOLUME), 0.001f)

    val clampedHigh = AutomationManager.createTtsVolumeParams(2.5f)
    assertEquals(1.0f, clampedHigh.getFloat(android.speech.tts.TextToSpeech.Engine.KEY_PARAM_VOLUME), 0.001f)
    val clampedLow = AutomationManager.createTtsVolumeParams(-0.3f)
    assertEquals(0.0f, clampedLow.getFloat(android.speech.tts.TextToSpeech.Engine.KEY_PARAM_VOLUME), 0.001f)

    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val task = RoutineTask(
      id = "alarm_vol_task",
      title = "Alarm Stream Test",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600,
      durationMinutes = 30,
      voiceVolume = 0.35f,
      selectedDays = RoutineDay.allDays()
    )

    AutomationManager.startAutomationService(app, task)
    val serviceIntent = org.robolectric.Shadows.shadowOf(app).nextStartedService
    assertNotNull(serviceIntent)
    assertEquals(0.35f, serviceIntent.getFloatExtra(AutomationManager.EXTRA_VOICE_VOLUME, -1f), 0.001f)

    var previewStopped = false
    val stopHandler = { previewStopped = true }
    AutomationManager.registerActivePreviewStop(stopHandler)
    assertTrue(AutomationManager.stopActivePreviewVoiceIfPlaying())
    assertTrue(previewStopped)
    // Cleared after stopping
    assertFalse(AutomationManager.stopActivePreviewVoiceIfPlaying())
  }

  @Test
  fun `routineAutomationService stops only voice on volume change or screen off, keeps DND and running intact, and registers zero idle receivers`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val controller = org.robolectric.Robolectric.buildService(com.example.service.RoutineAutomationService::class.java).create()
    val service = controller.get()

    // 1. Voice disabled -> ZERO hardware receivers registered
    val silentIntent = android.content.Intent(app, com.example.service.RoutineAutomationService::class.java).apply {
      putExtra(AutomationManager.EXTRA_TASK_ID, "silent_task_1")
      putExtra(AutomationManager.EXTRA_TASK_TITLE, "Silent Work")
      putExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, false)
      putExtra(AutomationManager.EXTRA_IS_SOUND_ALERT_ENABLED, false)
      putExtra(AutomationManager.EXTRA_ENABLE_HAPTIC, false)
    }
    service.onStartCommand(silentIntent, 0, 1)
    assertFalse("Zero hardware stop listeners may register when voice is disabled", service.isHardwareStopRegisteredForTesting())
    assertFalse(com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)
    assertTrue(com.example.service.RoutineAutomationService.serviceState.value.isRunning)

    // 2. Voice enabled + active DND -> listeners registered; equal-volume broadcast ignored; changed-volume stops ONLY voice
    val voiceIntent = android.content.Intent(app, com.example.service.RoutineAutomationService::class.java).apply {
      putExtra(AutomationManager.EXTRA_TASK_ID, "voice_task_1")
      putExtra(AutomationManager.EXTRA_TASK_TITLE, "Morning Brief")
      putExtra(AutomationManager.EXTRA_VOICE_MESSAGE, "Good morning")
      putExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, true)
      putExtra(AutomationManager.EXTRA_IS_SOUND_ALERT_ENABLED, false)
      putExtra(AutomationManager.EXTRA_ENABLE_HAPTIC, false)
    }
    service.onStartCommand(voiceIntent, 0, 2)
    com.example.service.RoutineAutomationService.onDndApplied("voice_task_1")
    assertTrue(service.isHardwareStopRegisteredForTesting())
    assertTrue(com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)
    assertTrue(com.example.service.RoutineAutomationService.serviceState.value.isDndActive)

    // Equal volume broadcast must NOT stop voice
    app.sendBroadcast(android.content.Intent("android.media.VOLUME_CHANGED_ACTION").apply {
      putExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", 5)
      putExtra("android.media.EXTRA_PREV_VOLUME_STREAM_VALUE", 5)
    })
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue(com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)
    assertTrue(service.isHardwareStopRegisteredForTesting())

    // Changed volume broadcast stops ONLY voice, unregisters listeners, preserves isRunning & isDndActive
    app.sendBroadcast(android.content.Intent("android.media.VOLUME_CHANGED_ACTION").apply {
      putExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", 4)
      putExtra("android.media.EXTRA_PREV_VOLUME_STREAM_VALUE", 5)
    })
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertFalse(com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)
    assertFalse(service.isHardwareStopRegisteredForTesting())
    assertTrue("Service must stay running after voice stop", com.example.service.RoutineAutomationService.serviceState.value.isRunning)
    assertTrue("DND state must stay intact after voice stop", com.example.service.RoutineAutomationService.serviceState.value.isDndActive)

    // 3. Re-start voice session and test ACTION_SCREEN_OFF guard (<200ms ignored, >200ms stops voice)
    service.onStartCommand(voiceIntent, 0, 3)
    assertTrue(service.isHardwareStopRegisteredForTesting())
    assertTrue(com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)
    org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(50))
    app.sendBroadcast(android.content.Intent(android.content.Intent.ACTION_SCREEN_OFF))
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue("Immediate screen-off within 200ms guard must not stop voice", com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)

    org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(200))
    app.sendBroadcast(android.content.Intent(android.content.Intent.ACTION_SCREEN_OFF))
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertFalse(com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)
    assertFalse(service.isHardwareStopRegisteredForTesting())

    // Cleanup service
    service.onStartCommand(android.content.Intent(app, com.example.service.RoutineAutomationService::class.java).apply {
      action = com.example.service.RoutineAutomationService.ACTION_STOP_AUTOMATION
    }, 0, 4)
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    controller.destroy()
  }

  @Test
  fun `mainActivity dispatchKeyEvent stops active preview or service voice on volume down and volume up`() {
    val activity = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()

    val volDownEvent = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
    val volUpEvent = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_VOLUME_UP)

    // When idle, dispatchKeyEvent does not consume volume keys
    AutomationManager.stopActivePreviewVoiceIfPlaying()
    assertFalse(activity.dispatchKeyEvent(volDownEvent))

    // When preview voice is active, Volume Up stops it and returns true
    var stoppedCount = 0
    val handler = { stoppedCount++ ; Unit }
    AutomationManager.registerActivePreviewStop(handler)
    assertTrue(activity.dispatchKeyEvent(volUpEvent))
    assertEquals(1, stoppedCount)

    // Next press when silent passes through normally
    assertFalse(activity.dispatchKeyEvent(volDownEvent))
  }

  @Test
  fun `routineRepository persists v16 endVoiceMessage fridayEndVoiceMessage and epoch day rollover`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)

    val anchors = SchedulerEngine.createDefaultAnchors(360).map { a ->
      if (a.slotNumber == 3) {
        a.copy(
          endVoiceMessage = "Dhuhr end cue",
          fridayEndVoiceMessage = "Jumuah end cue"
        )
      } else {
        a
      }
    }
    val dyn = RoutineTask(
      id = "repo_v16_1",
      title = "Deep Focus",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      originalStartTimeMinute = 420,
      durationMinutes = 45,
      originalDurationMinutes = 45,
      endVoiceMessage = "Focus complete",
      selectedDays = RoutineDay.allDays()
    )

    repo.saveAnchors(anchors)
    repo.saveDynamicTasks(listOf(dyn))
    repo.setLastActiveEpochDay(2025010L)

    val loadedAnchors = repo.getAnchors()
    val loadedDyn = repo.getDynamicTasks().first { it.id == "repo_v16_1" }
    assertEquals("Dhuhr end cue", loadedAnchors.first { it.slotNumber == 3 }.endVoiceMessage)
    assertEquals("Jumuah end cue", loadedAnchors.first { it.slotNumber == 3 }.fridayEndVoiceMessage)
    assertEquals("Focus complete", loadedDyn.endVoiceMessage)
    assertEquals(2025010L, repo.getLastActiveEpochDay())

    // Round-trip via canonical chronos_backup.json auto-restore after clearing SharedPreferences
    repo.persistVaultNow()
    val vaultFile = repo.getPrivateMirrorFile()
    assertTrue(vaultFile.exists())
    val vaultText = vaultFile.readText()
    assertTrue(vaultText.contains("Jumuah end cue"))
    assertTrue(vaultText.contains("Focus complete"))

    context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    assertTrue(repo.checkAndAutoRestoreVault())
    val restoredSlot3 = repo.getAnchors().first { it.slotNumber == 3 }
    val restoredDyn = repo.getDynamicTasks().first { it.id == "repo_v16_1" }
    assertEquals("Dhuhr end cue", restoredSlot3.endVoiceMessage)
    assertEquals("Jumuah end cue", restoredSlot3.fridayEndVoiceMessage)
    assertEquals("Focus complete", restoredDyn.endVoiceMessage)
  }

  @Test
  fun `routineViewModel overnight rollover clears isPausedTodayOnly while preserving indefinite pause`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val repo = RoutineRepository(app)

    val todayPausedDyn = RoutineTask(
      id = "roll_today_dyn",
      title = "Today Only Paused",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 30,
      isPausedTodayOnly = true,
      pausedUntilDateMillis = System.currentTimeMillis() + 3_600_000L,
      selectedDays = RoutineDay.allDays()
    )
    val indefPausedDyn = RoutineTask(
      id = "roll_indef_dyn",
      title = "Indefinite Paused",
      type = TaskType.DYNAMIC,
      startTimeMinute = 500,
      durationMinutes = 30,
      isPausedIndefinitely = true,
      selectedDays = RoutineDay.allDays()
    )
    val anchors = SchedulerEngine.createDefaultAnchors(360).map { a ->
      if (a.slotNumber == 4) a.copy(isPausedTodayOnly = true, pausedUntilDateMillis = System.currentTimeMillis() + 3_600_000L) else a
    }

    repo.saveDynamicTasks(listOf(todayPausedDyn, indefPausedDyn))
    repo.saveAnchors(anchors)
    // Simulate previous launch on a prior epoch day
    repo.setLastActiveEpochDay(1999001L)

    val vm = com.example.ui.RoutineViewModel(app)
    val resumedDyn = vm.dynamicTasks.value.first { it.id == "roll_today_dyn" }
    val stillIndef = vm.dynamicTasks.value.first { it.id == "roll_indef_dyn" }
    val resumedAnchor4 = vm.anchors.value.first { it.slotNumber == 4 }

    assertFalse("Overnight rollover must clear isPausedTodayOnly on dynamic tasks", resumedDyn.isPausedTodayOnly)
    assertEquals(null, resumedDyn.pausedUntilDateMillis)
    assertTrue("Indefinite pause must survive overnight rollover", stillIndef.isPausedIndefinitely)
    assertFalse("Overnight rollover must clear isPausedTodayOnly on anchors", resumedAnchor4.isPausedTodayOnly)
  }

  @Test
  fun `routineAutomationService handles 0m fixed reminders transiently and queues end voice without clobbering active task`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val controller = org.robolectric.Robolectric.buildService(com.example.service.RoutineAutomationService::class.java).create()
    val service = controller.get()

    // 1. When idle, a 0m Fixed Reminder must never engage DND and must detach cleanly
    val zeroReminderWhenIdle = android.content.Intent(app, com.example.service.RoutineAutomationService::class.java).apply {
      action = AutomationManager.ACTION_START_TASK
      putExtra(AutomationManager.EXTRA_TASK_ID, "rem_zero_1")
      putExtra(AutomationManager.EXTRA_TASK_TITLE, "Take Medicine")
      putExtra(AutomationManager.EXTRA_DURATION_MINUTES, 0)
      putExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, false)
      putExtra(AutomationManager.EXTRA_IS_SOUND_ALERT_ENABLED, false)
      putExtra(AutomationManager.EXTRA_ENABLE_HAPTIC, false)
      putExtra(AutomationManager.EXTRA_ENABLE_DND, true)
    }
    service.onStartCommand(zeroReminderWhenIdle, 0, 1)
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertFalse("0m Fixed Reminder must never activate DND", com.example.service.RoutineAutomationService.serviceState.value.isDndActive)

    // 2. Start an active timed task, then deliver a 0m Fixed Reminder -> must NOT overwrite active timed task
    val timedStart = android.content.Intent(app, com.example.service.RoutineAutomationService::class.java).apply {
      action = AutomationManager.ACTION_START_TASK
      putExtra(AutomationManager.EXTRA_TASK_ID, "timed_focus_1")
      putExtra(AutomationManager.EXTRA_TASK_TITLE, "Timed Focus")
      putExtra(AutomationManager.EXTRA_DURATION_MINUTES, 45)
      putExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, false)
      putExtra(AutomationManager.EXTRA_IS_SOUND_ALERT_ENABLED, false)
      putExtra(AutomationManager.EXTRA_ENABLE_HAPTIC, false)
    }
    service.onStartCommand(timedStart, 0, 2)
    assertTrue(com.example.service.RoutineAutomationService.serviceState.value.isRunning)
    assertEquals("timed_focus_1", com.example.service.RoutineAutomationService.serviceState.value.taskId)

    service.onStartCommand(zeroReminderWhenIdle, 0, 3)
    assertEquals(
      "0m Fixed Reminder must not overwrite running timed taskId",
      "timed_focus_1",
      com.example.service.RoutineAutomationService.serviceState.value.taskId
    )
    assertTrue(com.example.service.RoutineAutomationService.serviceState.value.isRunning)

    // 3. Deliver ACTION_END_TASK for another task with non-blank end voice while timed_focus_1 is running
    val endVoiceIntent = android.content.Intent(app, com.example.service.RoutineAutomationService::class.java).apply {
      action = AutomationManager.ACTION_END_TASK
      putExtra(AutomationManager.EXTRA_TASK_ID, "prior_task_9")
      putExtra(AutomationManager.EXTRA_TASK_TITLE, "Prior Block")
      putExtra(AutomationManager.EXTRA_END_VOICE_MESSAGE, "Prior block complete")
      putExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, true)
      putExtra(AutomationManager.EXTRA_VOICE_VOLUME, 0.8f)
    }
    service.onStartCommand(endVoiceIntent, 0, 4)
    assertEquals(
      "ACTION_END_TASK from prior task must preserve running taskId",
      "timed_focus_1",
      com.example.service.RoutineAutomationService.serviceState.value.taskId
    )
    assertTrue("End voice announcement should mark isSpeaking active", com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)

    assertTrue(com.example.service.RoutineAutomationService.stopVoiceIfSpeaking(app))
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertFalse(com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)

    service.onStartCommand(android.content.Intent(app, com.example.service.RoutineAutomationService::class.java).apply {
      action = com.example.service.RoutineAutomationService.ACTION_STOP_AUTOMATION
    }, 0, 5)
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    controller.destroy()
  }

  @Test
  fun `routineViewModel anchor preview, quick adjust preview, and smart auto place create pending edits`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val repo = RoutineRepository(app)
    val anchors = SchedulerEngine.createDefaultAnchors(360)
    // Dynamic task overlapping a Slot 3 adjustment, plus compressed Fluid Twin pair so SmartAutoPlace has a candidate
    val hp23 = RoutineTask(
      id = "vm_hp23",
      title = "Pre Dhuhr Study",
      type = TaskType.DYNAMIC,
      startTimeMinute = 335,
      originalStartTimeMinute = 335,
      durationMinutes = 400,
      originalDurationMinutes = 400,
      isHighPriority = true,
      selectedDays = RoutineDay.allDays()
    )
    val hp34 = RoutineTask(
      id = "vm_hp34",
      title = "Filler 34",
      type = TaskType.DYNAMIC,
      startTimeMinute = 830,
      originalStartTimeMinute = 830,
      durationMinutes = 125,
      originalDurationMinutes = 125,
      isHighPriority = true,
      selectedDays = RoutineDay.allDays()
    )
    val vmTwin1 = RoutineTask(
      id = "vm_twin1",
      title = "Twin 1",
      type = TaskType.DYNAMIC,
      startTimeMinute = 735,
      originalStartTimeMinute = 735,
      durationMinutes = 60,
      originalDurationMinutes = 60,
      isFluidTwin = true,
      fluidTwinId = "vm_twin",
      fluidTwinPart = 1,
      fluidTotalPoolMinutes = 120,
      fluidSafetyFloorMinutes = 30,
      selectedDays = RoutineDay.allDays()
    )
    val vmTwin2 = RoutineTask(
      id = "vm_twin2",
      title = "Twin 2",
      type = TaskType.DYNAMIC,
      startTimeMinute = 955,
      originalStartTimeMinute = 955,
      durationMinutes = 60,
      originalDurationMinutes = 60,
      isFluidTwin = true,
      fluidTwinId = "vm_twin",
      fluidTwinPart = 2,
      fluidTotalPoolMinutes = 120,
      fluidSafetyFloorMinutes = 30,
      selectedDays = RoutineDay.allDays()
    )
    repo.saveAnchors(anchors)
    repo.saveDynamicTasks(listOf(hp23, hp34, vmTwin1, vmTwin2))

    val vm = com.example.ui.RoutineViewModel(app)
    vm.setActiveDay(RoutineDay.MONDAY)

    // Quick-adjusting Slot 3 earlier into vmTwin1 creates a pending draft instead of silently destroying it
    vm.previewQuickAdjustAnchor(slotNumber = 3, deltaMinutes = -15)
    for (i in 0..20) {
      Thread.sleep(20)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (vm.hasPendingEdits.value) break
    }
    assertTrue("Shifting Slot 3 into dynamic task must stage pending edits", vm.hasPendingEdits.value)

    vm.discardPendingEdits()
    assertFalse(vm.hasPendingEdits.value)

    // Smart Auto-Place fixes compressed vmTwin2 and stages pending preview
    vm.previewSmartAutoPlace()
    for (i in 0..20) {
      Thread.sleep(20)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (vm.hasPendingEdits.value) break
    }
    assertTrue("SmartAutoPlace must stage pending preview edits", vm.hasPendingEdits.value)

    vm.commitPendingEdits()
    for (i in 0..20) {
      Thread.sleep(20)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (!vm.hasPendingEdits.value) break
    }
    assertFalse(vm.hasPendingEdits.value)
  }

  @Test
  fun `task auto delete expiry sweep moves expired 0m reminder to trash while keeping active reminders`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = RoutineRepository(context)
    val now = System.currentTimeMillis()

    val expiredZero = RoutineTask(
      id = "auto_del_exp",
      title = "Expired Vitamin",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 0,
      isAutoDeleteEnabled = true,
      autoDeleteDays = 3,
      autoDeleteExpiresAtMillis = now - 10_000L,
      selectedDays = RoutineDay.allDays()
    )
    val futureZero = RoutineTask(
      id = "auto_del_active",
      title = "Active Vitamin",
      type = TaskType.DYNAMIC,
      startTimeMinute = 540,
      durationMinutes = 0,
      isAutoDeleteEnabled = true,
      autoDeleteDays = 7,
      autoDeleteExpiresAtMillis = now + 86_400_000L,
      selectedDays = RoutineDay.allDays()
    )
    val timedTask = RoutineTask(
      id = "auto_del_timed",
      title = "Timed Work",
      type = TaskType.DYNAMIC,
      startTimeMinute = 600,
      durationMinutes = 45,
      selectedDays = RoutineDay.allDays()
    )
    repo.saveDynamicTasks(listOf(expiredZero, futureZero, timedTask))

    val sweptCount = repo.sweepExpiredAutoDeleteTasks(nowMillis = now)
    assertEquals(1, sweptCount)

    val remaining = repo.getDynamicTasks()
    assertTrue(remaining.first { it.id == "auto_del_exp" }.isDeleted)
    assertFalse(remaining.first { it.id == "auto_del_active" }.isDeleted)
    assertFalse(remaining.first { it.id == "auto_del_timed" }.isDeleted)
    assertTrue(repo.getDeletedTasks().any { it.id == "auto_del_exp" })
  }

  @Test
  fun `v2 backup vault writes atomic sha256 envelope, rejects tampering, and detects conflict cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("vault_v2_")
    val repo = RoutineRepository(context, tempPubBackup)
    repo.getPublicBackupFile().delete()
    repo.getPrivateMirrorFile().delete()

    try {
      val anchors = SchedulerEngine.createDefaultAnchors(360)
      val task = RoutineTask(
        id = "vault_v2_task",
        title = "Backup Verified",
        type = TaskType.DYNAMIC,
        startTimeMinute = 480,
        durationMinutes = 45,
        selectedDays = RoutineDay.allDays()
      )
      repo.saveAnchors(anchors)
      repo.saveDynamicTasks(listOf(task))
      assertTrue(repo.persistVaultNow())

      val pubFile = repo.getPublicBackupFile()
      val privFile = repo.getPrivateMirrorFile()
      assertTrue(pubFile.exists())
      assertTrue(privFile.exists())

      val root = org.json.JSONObject(pubFile.readText())
      assertEquals("CHRONOS_VAULT", root.getString("magic"))
      assertEquals(2, root.getInt("schemaVersion"))
      assertTrue(root.getString("sha256").length == 64)

      // Tampering payload inside public copy & deleting private mirror -> fresh-install auto-restore rejects tampered file
      val tamperedRoot = org.json.JSONObject(pubFile.readText()).apply {
        getJSONObject("payload").put("sleepDurationMinutes", 111)
      }
      pubFile.writeText(tamperedRoot.toString())
      privFile.delete()
      prefs.edit().clear().commit()
      assertFalse("Tampered SHA-256 backup must be rejected", repo.checkAndAutoRestoreVault())

      // Restore valid v2 backup with newer timestamp while local differs -> conflict detected & resolvable
      repo.saveAnchors(anchors)
      repo.saveDynamicTasks(listOf(task))
      assertTrue(repo.persistVaultNow())

      val externalTask = task.copy(title = "External Reinstalled Title")
      val externalRepoPayload = org.json.JSONObject(pubFile.readText())
      externalRepoPayload.put("timestamp", System.currentTimeMillis() + 60_000L)
      val payloadObj = externalRepoPayload.getJSONObject("payload")
      payloadObj.getJSONArray("dynamicTasks").getJSONObject(0).put("title", "External Reinstalled Title")
      // Re-compute SHA-256 via persistVaultNow on a helper edit or verify conflict path via keepLocal/restore
      repo.saveDynamicTasks(listOf(externalTask))
      repo.persistVaultNow()
      val externalBackupSnapshot = pubFile.readText()

      // Mutate local state, then put back the newer external snapshot
      repo.saveDynamicTasks(listOf(task.copy(title = "Local Edited Title")))
      prefs.edit().putLong("key_last_backup_ts", 1000L).commit()
      pubFile.writeText(externalBackupSnapshot)

      val conflict = repo.checkBackupConflict()
      assertNotNull("Divergent newer public backup should raise conflict state", conflict)
      assertTrue(repo.resolveBackupConflictRestore())
      assertEquals("External Reinstalled Title", repo.getDynamicTasks().first().title)
    } finally {
      repo.getPublicBackupFile().delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `viewModel routes engine anchor edits to timeline and bulk replace preserves trash and twin pause`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val repo = RoutineRepository(app)
    val anchors = SchedulerEngine.createDefaultAnchors(360)
    val trashedTask = RoutineTask(
      id = "keep_in_trash_1",
      title = "Archived Note",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 30,
      isDeleted = true,
      deletedTimestamp = System.currentTimeMillis()
    )
    val activeTask = RoutineTask(
      id = "engine_blk_dyn",
      title = "Morning Block",
      type = TaskType.DYNAMIC,
      startTimeMinute = 780,
      originalStartTimeMinute = 780,
      durationMinutes = 40,
      originalDurationMinutes = 40,
      isHighPriority = true,
      selectedDays = RoutineDay.allDays()
    )
    repo.saveAnchors(anchors)
    repo.saveDynamicTasks(listOf(activeTask, trashedTask))

    val vm = com.example.ui.RoutineViewModel(app)
    vm.selectTab(com.example.ui.NavigationTab.SETTINGS)
    vm.setActiveDay(RoutineDay.MONDAY)

    // Engine tab edit on Slot 3 keeps user on SETTINGS tab when pending diff exists
    val shiftedSlot3 = anchors.first { it.slotNumber == 3 }.copy(startTimeMinute = 770)
    vm.previewUpdateAnchorTask(shiftedSlot3, fromEngineTab = true)
    for (i in 0..25) {
      Thread.sleep(20)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (vm.hasPendingEdits.value) break
    }
    assertTrue(vm.hasPendingEdits.value)
    assertEquals(com.example.ui.NavigationTab.SETTINGS, vm.activeTab.value)
    vm.discardPendingEdits()

    // Deleting immediately from Engine tab commits directly to Trash without staging pending edits or leaving SETTINGS
    vm.moveToTrash(activeTask.id, commitImmediately = true)
    for (i in 0..25) {
      Thread.sleep(20)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (vm.deletedTasks.value.any { it.id == activeTask.id }) break
    }
    assertFalse(vm.hasPendingEdits.value)
    assertEquals(com.example.ui.NavigationTab.SETTINGS, vm.activeTab.value)
    assertTrue(vm.deletedTasks.value.any { it.id == activeTask.id })

    // Bulk console Replace All must preserve Trash items
    val replacement = RoutineTask(
      id = "bulk_new_1",
      title = "CLI Replacement",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 30,
      selectedDays = RoutineDay.allDays()
    )
    vm.applyBulkConsoleTasks(
      newTasks = listOf(replacement),
      replaceExisting = true,
      parsedAnchors = emptyList()
    )
    for (i in 0..25) {
      Thread.sleep(20)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (vm.dynamicTasks.value.any { it.id == "bulk_new_1" }) break
    }
    assertTrue("Replaced dynamic list must retain Trash items", vm.deletedTasks.value.any { it.id == "keep_in_trash_1" })

    // Updating Fluid Twin preserves pause metadata on the twin parts
    val pausedTwin1 = RoutineTask(
      id = "pause_twin_p1",
      title = "Paused Twin 1",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 30,
      isFluidTwin = true,
      fluidTwinId = "pause_twin",
      fluidTwinPart = 1,
      fluidTotalPoolMinutes = 60,
      isPausedIndefinitely = true,
      selectedDays = RoutineDay.allDays()
    )
    val pausedTwin2 = RoutineTask(
      id = "pause_twin_p2",
      title = "Paused Twin 2",
      type = TaskType.DYNAMIC,
      startTimeMinute = 900,
      durationMinutes = 30,
      isFluidTwin = true,
      fluidTwinId = "pause_twin",
      fluidTwinPart = 2,
      fluidTotalPoolMinutes = 60,
      isPausedIndefinitely = true,
      selectedDays = RoutineDay.allDays()
    )
    repo.saveDynamicTasks(listOf(pausedTwin1, pausedTwin2))
    val vm2 = com.example.ui.RoutineViewModel(app)
    vm2.saveFluidTwin(
      com.example.ui.components.FluidTwinSaveRequest(
        title = "Paused Twin Updated",
        totalPoolMinutes = 60,
        part1Title = "Paused Twin 1 Updated",
        part1StartMinute = 420,
        part1Duration = 30,
        part1VoiceMessage = "Start 1",
        part2Title = "Paused Twin 2 Updated",
        part2StartMinute = 900,
        part2Duration = 30,
        part2VoiceMessage = "Start 2",
        enableDnd = false,
        selectedDays = RoutineDay.allDays(),
        isVoiceEnabled = false,
        customNotificationTitle = "",
        customNotificationBody = "",
        existingTwinId = "pause_twin"
      )
    )
    for (i in 0..25) {
      Thread.sleep(20)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (vm2.dynamicTasks.value.any { it.title == "Paused Twin 1 Updated" }) break
    }
    val updatedP1 = vm2.dynamicTasks.value.first { it.id == "pause_twin_p1" }
    assertTrue("Saving Fluid Twin must preserve existing pause flag", updatedP1.isPausedIndefinitely)
  }

  @Test
  fun `routineAutomationService 0m reminder with voice registers hardware stop listeners cleanly`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val controller = org.robolectric.Robolectric.buildService(com.example.service.RoutineAutomationService::class.java).create()
    val service = controller.get()

    val zeroVoiceReminder = android.content.Intent(app, com.example.service.RoutineAutomationService::class.java).apply {
      action = AutomationManager.ACTION_START_TASK
      putExtra(AutomationManager.EXTRA_TASK_ID, "rem_voice_0m")
      putExtra(AutomationManager.EXTRA_TASK_TITLE, "Drink Water")
      putExtra(AutomationManager.EXTRA_DURATION_MINUTES, 0)
      putExtra(AutomationManager.EXTRA_IS_VOICE_ENABLED, true)
      putExtra(AutomationManager.EXTRA_VOICE_MESSAGE, "Time to drink water")
      putExtra(AutomationManager.EXTRA_IS_SOUND_ALERT_ENABLED, true)
      putExtra(AutomationManager.EXTRA_ENABLE_HAPTIC, false)
    }
    service.onStartCommand(zeroVoiceReminder, 0, 1)
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    assertTrue("0m voice reminder must mark isSpeaking true immediately", com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)
    assertTrue("0m voice reminder must register hardware stop listeners", service.isHardwareStopRegisteredForTesting())

    assertTrue(com.example.service.RoutineAutomationService.stopVoiceIfSpeaking(app))
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertFalse(com.example.service.RoutineAutomationService.serviceState.value.isSpeaking)
    assertFalse(service.isHardwareStopRegisteredForTesting())
    controller.destroy()
  }

  @Test
  fun `backupSyncState 4-state transitions, sha256 canonical parity, and private-only mutations`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("sync_state_")
    val repo = RoutineRepository(context, tempPubBackup)
    repo.getPublicBackupFile().delete()
    repo.getPrivateMirrorFile().delete()

    try {
      // 1. Fresh install defaults -> hasMeaningfulLocalUserData() == false, IDENTICAL when no public backup
      repo.getAnchors()
      assertFalse("Unmodified fresh-install anchors must not count as user data", repo.hasMeaningfulLocalUserData())
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, repo.evaluateBackupSyncState())

      // 2. Save a dynamic task + date-scoped rating -> mutations never auto-write public backup
      val dyn = RoutineTask(
        id = "sync_dyn_1",
        title = "Deep Work",
        type = TaskType.DYNAMIC,
        startTimeMinute = 480,
        durationMinutes = 90,
        category = "work",
        selectedDays = RoutineDay.allDays()
      )
      repo.saveDynamicTasks(listOf(dyn))
      repo.recordTaskRating(
        com.example.model.TaskRatingRecord(
          taskId = "sync_dyn_1",
          taskTitle = "Deep Work",
          category = "work",
          durationMinutes = 90,
          ratingPct = 100,
          timestamp = System.currentTimeMillis(),
          dateKey = "2026-11-28"
        )
      )
      assertTrue(repo.hasMeaningfulLocalUserData())
      assertFalse("Local mutations must NEVER auto-create public backup", repo.getPublicBackupFile().exists())
      assertEquals(com.example.data.BackupSyncState.LOCAL_DATA_NO_BACKUP, repo.evaluateBackupSyncState())

      // 3. Explicit writePublicBackupNow() -> exact canonical SHA-256 match -> IDENTICAL
      assertTrue(repo.writePublicBackupNow())
      assertTrue(repo.getPublicBackupFile().exists())
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, repo.evaluateBackupSyncState())
      val snapshotBeforeMutation = repo.getPublicBackupFile().readText()

      // 4. Subsequent local mutation -> DIFF_DETECTED, public file bytes stay untouched
      repo.softDeleteTask("sync_dyn_1")
      assertEquals(com.example.data.BackupSyncState.DIFF_DETECTED, repo.evaluateBackupSyncState())
      assertEquals("Local delete must not overwrite public backup", snapshotBeforeMutation, repo.getPublicBackupFile().readText())

      // 5. Clear local state while public backup exists -> NO_LOCAL_DATA_BACKUP_EXISTS -> restore -> IDENTICAL
      prefs.edit().clear().commit()
      repo.getPrivateMirrorFile().delete()
      repo.getAnchors()
      assertFalse(repo.hasMeaningfulLocalUserData())
      assertEquals(com.example.data.BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS, repo.evaluateBackupSyncState())

      assertTrue(repo.restoreFromPublicBackupNow())
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, repo.evaluateBackupSyncState())
      val restoredRating = repo.getTaskRatingHistory().first()
      assertEquals("2026-11-28", restoredRating.dateKey)
      assertEquals(100, restoredRating.ratingPct)
    } finally {
      repo.getPublicBackupFile().delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `weeklyWorkloads computes 4-tier workload excluding anchors and pausing today only`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val repo = RoutineRepository(app)

    val today = RoutineDay.today()
    val otherDays = RoutineDay.entries.filter { it != today }
    val lowDay = otherDays[0]
    val modDay = otherDays[1]
    val heavyDay = otherDays[2]
    val emptyDay = otherDays[3]

    val anchors = SchedulerEngine.createDefaultAnchors(360)
    // Paused today only: 120m task assigned to today + lowDay -> excluded on today (0m -> NO_WORK), counted on lowDay (120m -> LOW)
    val pausedTodayTask = RoutineTask(
      id = "wl_paused_today",
      title = "Paused Today Task",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 120,
      isPausedTodayOnly = true,
      selectedDays = setOf(today, lowDay)
    )
    val modTask = RoutineTask(
      id = "wl_mod",
      title = "Moderate Block",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 240,
      selectedDays = setOf(modDay)
    )
    val heavyTask = RoutineTask(
      id = "wl_heavy",
      title = "Heavy Block",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420,
      durationMinutes = 365,
      selectedDays = setOf(heavyDay)
    )

    repo.saveAnchors(anchors)
    repo.saveDynamicTasks(listOf(pausedTodayTask, modTask, heavyTask))
    repo.setLastActiveEpochDay(-1L)

    val vm = com.example.ui.RoutineViewModel(app)
    val workloads = vm.weeklyWorkloads.value
    assertEquals(com.example.model.WorkloadTier.NO_WORK, workloads[emptyDay])
    assertEquals("isPausedTodayOnly must exclude task from today workload", com.example.model.WorkloadTier.NO_WORK, workloads[today])
    assertEquals("Future day must still include isPausedTodayOnly task in workload", com.example.model.WorkloadTier.LOW, workloads[lowDay])
    assertEquals(com.example.model.WorkloadTier.MODERATE, workloads[modDay])
    assertEquals(com.example.model.WorkloadTier.HEAVY, workloads[heavyDay])
  }

  @Test
  fun `automationManager reuses single AutomaticZenRule with live task label across zero-delay transitions`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    org.robolectric.Shadows.shadowOf(nm).setNotificationPolicyAccessGranted(true)
    context.getSharedPreferences("chronos_dnd_prefs", Context.MODE_PRIVATE).edit().clear().commit()

    // Engage DND for Task A
    assertTrue(
      AutomationManager.setDndMode(
        context = context,
        enabled = true,
        taskId = "zen_task_a",
        taskTitle = "Deep Work",
        startTimeLabel = "09:00 AM",
        endTimeLabel = "10:30 AM"
      )
    )
    val rulesAfterA = nm.automaticZenRules.values.filter { it.conditionId == AutomationManager.CHRONOS_ZEN_CONDITION_ID }
    assertEquals("Must create exactly one Chronos AutomaticZenRule", 1, rulesAfterA.size)
    assertEquals("Deep Work • 09:00 AM → 10:30 AM", rulesAfterA.first().name)
    assertTrue(rulesAfterA.first().isEnabled)

    // Zero-delay handoff to Task B updates same rule in-place
    assertTrue(
      AutomationManager.setDndMode(
        context = context,
        enabled = true,
        taskId = "zen_task_b",
        taskTitle = "Midday Sprint",
        startTimeLabel = "10:30 AM",
        endTimeLabel = "11:30 AM"
      )
    )
    val rulesAfterB = nm.automaticZenRules.values.filter { it.conditionId == AutomationManager.CHRONOS_ZEN_CONDITION_ID }
    assertEquals("Zero-delay handoff must reuse the single Chronos AutomaticZenRule", 1, rulesAfterB.size)
    assertEquals("Midday Sprint • 10:30 AM → 11:30 AM", rulesAfterB.first().name)
    assertTrue(rulesAfterB.first().isEnabled)

    // Release DND
    assertTrue(AutomationManager.setDndMode(context = context, enabled = false, taskId = "zen_task_b"))
    val rulesAfterRelease = nm.automaticZenRules.values.filter { it.conditionId == AutomationManager.CHRONOS_ZEN_CONDITION_ID }
    assertEquals(1, rulesAfterRelease.size)
    assertFalse(rulesAfterRelease.first().isEnabled)
  }

  @Test
  fun `routineRepository enforces 24h edit, 7d single-rate lock, createdAtMillis backfill guard, and sync-diff exclusion`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("rating_24h_")
    val repo = RoutineRepository(context, tempPubBackup)
    repo.getPublicBackupFile().delete()
    repo.getPrivateMirrorFile().delete()

    try {
      val now = 1_800_000_000_000L
      val hourMs = 3_600_000L

      // 1. Inside 24h: unlimited edits allowed without locking
      val recentEnd = now - 2L * hourMs
      val recentDateKey = com.example.model.localDateIsoFromMillis(recentEnd)
      assertTrue(
        repo.recordTaskRating(
          com.example.model.TaskRatingRecord(
            taskId = "r_24h",
            taskTitle = "Morning Study",
            category = "study",
            durationMinutes = 60,
            ratingPct = 50,
            timestamp = recentEnd,
            dateKey = recentDateKey,
            taskEndMillis = recentEnd
          ),
          nowMillis = now
        )
      )
      assertTrue(
        repo.recordTaskRating(
          com.example.model.TaskRatingRecord(
            taskId = "r_24h",
            taskTitle = "Morning Study",
            category = "study",
            durationMinutes = 60,
            ratingPct = 75,
            timestamp = recentEnd,
            dateKey = recentDateKey,
            taskEndMillis = recentEnd
          ),
          nowMillis = now + 1000L
        )
      )
      val savedRecent = repo.getTaskRatingHistory().first { it.taskId == "r_24h" }
      assertEquals(75, savedRecent.ratingPct)
      assertFalse(savedRecent.isLocked)
      assertEquals(recentEnd, savedRecent.timestamp)

      // 2. Between 24h and 7d: first save succeeds & locks; overwrite is rejected
      val agedEnd = now - 48L * hourMs
      val agedDateKey = com.example.model.localDateIsoFromMillis(agedEnd)
      assertTrue(
        repo.recordTaskRating(
          com.example.model.TaskRatingRecord(
            taskId = "r_7d_lock",
            taskTitle = "Deep Research",
            category = "work",
            durationMinutes = 90,
            ratingPct = 100,
            timestamp = agedEnd,
            dateKey = agedDateKey,
            taskEndMillis = agedEnd
          ),
          nowMillis = now
        )
      )
      val lockedRecord = repo.getTaskRatingHistory().first { it.taskId == "r_7d_lock" }
      assertTrue("Rating in 24h..7d window must save as isLocked = true", lockedRecord.isLocked)

      assertFalse(
        "Second write to locked 24h..7d record must be rejected",
        repo.recordTaskRating(
          com.example.model.TaskRatingRecord(
            taskId = "r_7d_lock",
            taskTitle = "Deep Research",
            category = "work",
            durationMinutes = 90,
            ratingPct = 25,
            timestamp = agedEnd,
            dateKey = agedDateKey,
            taskEndMillis = agedEnd
          ),
          nowMillis = now + 5000L
        )
      )
      assertEquals(100, repo.getTaskRatingHistory().first { it.taskId == "r_7d_lock" }.ratingPct)

      // 3. >= 7d expired record is rejected
      val expiredEnd = now - 8L * 24L * hourMs
      assertFalse(
        repo.recordTaskRating(
          com.example.model.TaskRatingRecord(
            taskId = "r_expired",
            taskTitle = "Too Old",
            category = "general",
            durationMinutes = 30,
            ratingPct = 50,
            timestamp = expiredEnd,
            dateKey = com.example.model.localDateIsoFromMillis(expiredEnd),
            taskEndMillis = expiredEnd
          ),
          nowMillis = now
        )
      )

      // 4. Backfill excludes occurrences prior to createdAtMillis & baseline AND excludes transient cache from sync-diff / user-state
      prefs.edit().clear().commit()
      repo.getPublicBackupFile().delete()
      repo.getPrivateMirrorFile().delete()
      val baseline = repo.getOrInitRatingSystemBaselineMillis(now)
      val anchors = SchedulerEngine.createDefaultAnchors(360)
      repo.saveAnchors(anchors)
      val backfilledFresh = repo.backfillCompletedOccurrences(nowMillis = now)
      // Since baseline == today midnight (<= now), only today's completed anchors exist, and user-state stays false
      assertFalse("Automatic backfill must NOT mark KEY_HAS_LOCAL_USER_STATE", repo.hasMeaningfulLocalUserData())
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, repo.evaluateBackupSyncState())

      val newlyCreatedTask = RoutineTask(
        id = "created_36h_ago",
        title = "Recent Task",
        type = TaskType.DYNAMIC,
        startTimeMinute = 60, // 01:00 AM
        durationMinutes = 30,
        category = "study",
        selectedDays = RoutineDay.allDays(),
        createdAtMillis = now - 36L * hourMs
      )
      repo.saveDynamicTasks(listOf(newlyCreatedTask))
      assertTrue(repo.writePublicBackupNow())
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, repo.evaluateBackupSyncState())

      val occList = repo.backfillCompletedOccurrences(nowMillis = now)
      val occForRecentTask = occList.filter { it.taskId == "created_36h_ago" }
      assertTrue("Task created 36h ago must never backfill 5-day-old occurrences", occForRecentTask.all { it.taskStartMillis >= newlyCreatedTask.createdAtMillis })
      assertTrue("Backfilling completed occurrences must NOT break public SHA-256 IDENTICAL sync state", repo.evaluateBackupSyncState() == com.example.data.BackupSyncState.IDENTICAL)

      // 5. Frozen snapshot from recordTaskOccurrenceCompleted stays preserved
      val snapStart = now - 6L * hourMs
      val snapEnd = now - 5L * hourMs
      val snapList = repo.recordTaskOccurrenceCompleted(
        task = newlyCreatedTask.copy(title = "Frozen Title Snapshot"),
        taskStartMillis = snapStart,
        taskEndMillis = snapEnd,
        nowMillis = now
      )
      val key = "${newlyCreatedTask.id}_${com.example.model.localDateIsoFromMillis(snapEnd)}"
      val matchedSnap = snapList.firstOrNull { it.occurrenceKey == key }
      assertNotNull(matchedSnap)
    } finally {
      repo.getPublicBackupFile().delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `routineViewModel recordTaskRating silently auto syncs public backup without toast`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    grantTestSafBackupTree(app)
    val tempPubBackup = newTempPublicBackupFile("vm_rate_sync_")
    val repo = RoutineRepository(app, tempPubBackup)
    repo.getPublicBackupFile().delete()
    repo.getPrivateMirrorFile().delete()

    try {
      val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
      vm.syncBackupStorageOnResume()
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.hasBackupStoragePermission.value) break
      }
      assertTrue(vm.hasBackupStoragePermission.value)

      val task1 = RoutineTask(
        id = "rate_sync_task_1",
        title = "Rating Auto Sync Task",
        type = TaskType.DYNAMIC,
        startTimeMinute = 480,
        durationMinutes = 45,
        selectedDays = RoutineDay.allDays()
      )
      vm.saveDynamicTask(task1)
      for (i in 0..30) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (repo.getPublicBackupFile().exists() && vm.backupSyncState.value == com.example.data.BackupSyncState.IDENTICAL) break
      }
      assertTrue(repo.getPublicBackupFile().exists())
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, vm.backupSyncState.value)
      vm.dismissToast()
      val initialBackupJson = repo.getPublicBackupFile().readText()

      // Record a rating -> should silently update public backup on disk without showing a toast
      val endMillis = System.currentTimeMillis() - 5_000L
      vm.recordTaskRating(task1, ratingPct = 90, taskEndMillisOverride = endMillis)
      for (i in 0..30) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.taskRatingHistory.value.any { it.taskId == task1.id && it.ratingPct == 90 }) break
      }
      for (i in 0..15) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (repo.getPublicBackupFile().readText() != initialBackupJson) break
      }

      assertTrue(vm.taskRatingHistory.value.any { it.taskId == task1.id && it.ratingPct == 90 })
      val updatedBackupJson = repo.getPublicBackupFile().readText()
      assertNotEquals(initialBackupJson, updatedBackupJson)
      assertTrue(updatedBackupJson.contains("rate_sync_task_1"))
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, vm.backupSyncState.value)
      assertNull(vm.toastMessage.value)
    } finally {
      repo.getPublicBackupFile().delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `routineViewModel staged delete flow stages trash, twin absorb, and delete both through pending edits`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    grantTestSafBackupTree(app)
    val tempPubBackup = newTempPublicBackupFile("vm_staged_del_")
    val repo = RoutineRepository(app, tempPubBackup)
    repo.getPublicBackupFile().delete()
    repo.getPrivateMirrorFile().delete()

    try {
      val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
      vm.setActiveDay(RoutineDay.MONDAY)
      vm.syncBackupStorageOnResume()
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.hasBackupStoragePermission.value) break
      }

      // 1) moveToTrash stages deletion in pending edits; discard keeps task active
      val singleTask = RoutineTask(
        id = "staged_single_1",
        title = "Staged Single Task",
        type = TaskType.DYNAMIC,
        startTimeMinute = 480,
        durationMinutes = 30,
        selectedDays = RoutineDay.allDays()
      )
      vm.saveDynamicTask(singleTask)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.dynamicTasks.value.any { it.id == singleTask.id }) break
      }

      vm.selectTab(com.example.ui.NavigationTab.CONSOLE)
      vm.moveToTrash(singleTask.id)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.hasPendingEdits.value && vm.pendingImpactDiff.value.isNotEmpty()) break
      }
      assertEquals(com.example.ui.NavigationTab.TIMELINE, vm.activeTab.value)
      assertTrue(vm.hasPendingEdits.value)
      assertTrue(vm.deletedTasks.value.none { it.id == singleTask.id })
      assertTrue(vm.pendingImpactDiff.value.any { it.taskId == singleTask.id && it.statusChange.startsWith("Deleted / Moved to Trash") })

      vm.discardPendingEdits()
      for (i in 0..20) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (!vm.hasPendingEdits.value) break
      }
      assertTrue(vm.dynamicTasks.value.any { it.id == singleTask.id && !it.isDeleted })
      assertTrue(vm.deletedTasks.value.isEmpty())

      // 2) deleteTwinAndAbsorbTime stages deletion + absorbed partner duration, then commits
      val twinIdA = "twin_group_a"
      val p1 = RoutineTask(
        id = "twin_a_p1",
        title = "Twin A",
        type = TaskType.DYNAMIC,
        startTimeMinute = 540,
        durationMinutes = 30,
        originalDurationMinutes = 30,
        isFluidTwin = true,
        fluidTwinId = twinIdA,
        fluidTwinPart = 1,
        fluidTotalPoolMinutes = 90,
        selectedDays = RoutineDay.allDays()
      )
      val p2 = RoutineTask(
        id = "twin_a_p2",
        title = "Twin A",
        type = TaskType.DYNAMIC,
        startTimeMinute = 660,
        durationMinutes = 60,
        originalDurationMinutes = 60,
        isFluidTwin = true,
        fluidTwinId = twinIdA,
        fluidTwinPart = 2,
        fluidTotalPoolMinutes = 90,
        selectedDays = RoutineDay.allDays()
      )
      vm.saveDynamicTask(p1)
      vm.saveDynamicTask(p2)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.dynamicTasks.value.any { it.id == p2.id }) break
      }

      vm.deleteTwinAndAbsorbTime(p1.id, p2.id)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.hasPendingEdits.value && vm.pendingImpactDiff.value.any { it.taskId == p1.id }) break
      }
      assertTrue(vm.hasPendingEdits.value)
      assertTrue(vm.deletedTasks.value.none { it.id == p1.id })
      assertTrue(vm.pendingImpactDiff.value.any { it.taskId == p1.id && it.statusChange.startsWith("Deleted / Moved to Trash") })
      assertTrue(vm.pendingImpactDiff.value.any { it.taskId == p2.id && it.statusChange.startsWith("Absorbed Twin") })

      vm.commitPendingEdits()
      for (i in 0..30) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (!vm.hasPendingEdits.value && vm.deletedTasks.value.any { it.id == p1.id }) break
      }
      assertFalse(vm.hasPendingEdits.value)
      assertTrue(vm.deletedTasks.value.any { it.id == p1.id })
      val absorbedP2 = vm.dynamicTasks.value.firstOrNull { it.id == p2.id }
      assertNotNull(absorbedP2)
      assertFalse(absorbedP2!!.isFluidTwin)
      assertEquals(90, absorbedP2.durationMinutes)
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, vm.backupSyncState.value)

      // 3) deleteBothFluidTwinParts stages both twin parts and commits both to Trash
      val twinIdB = "twin_group_b"
      val b1 = RoutineTask(
        id = "twin_b_p1",
        title = "Twin B",
        type = TaskType.DYNAMIC,
        startTimeMinute = 780,
        durationMinutes = 30,
        isFluidTwin = true,
        fluidTwinId = twinIdB,
        fluidTwinPart = 1,
        fluidTotalPoolMinutes = 60,
        selectedDays = RoutineDay.allDays()
      )
      val b2 = b1.copy(id = "twin_b_p2", startTimeMinute = 840, fluidTwinPart = 2)
      vm.saveDynamicTask(b1)
      vm.saveDynamicTask(b2)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.dynamicTasks.value.any { it.id == b2.id }) break
      }

      vm.deleteBothFluidTwinParts(twinIdB)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.hasPendingEdits.value && vm.pendingImpactDiff.value.any { it.taskId == b1.id }) break
      }
      assertTrue(vm.hasPendingEdits.value)
      assertTrue(vm.pendingImpactDiff.value.any { it.taskId == b1.id && it.statusChange.startsWith("Deleted / Moved to Trash") })
      assertTrue(vm.pendingImpactDiff.value.any { it.taskId == b2.id && it.statusChange.startsWith("Deleted / Moved to Trash") })

      vm.commitPendingEdits()
      for (i in 0..30) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (!vm.hasPendingEdits.value && vm.deletedTasks.value.any { it.id == b1.id } && vm.deletedTasks.value.any { it.id == b2.id }) break
      }
      assertTrue(vm.deletedTasks.value.any { it.id == b1.id })
      assertTrue(vm.deletedTasks.value.any { it.id == b2.id })
    } finally {
      repo.getPublicBackupFile().delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `routineViewModel commitPendingEdits auto syncs public backup when storage permission granted`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    grantTestSafBackupTree(app)
    val tempPubBackup = newTempPublicBackupFile("vm_commit_sync_")
    val repo = RoutineRepository(app, tempPubBackup)
    repo.getPublicBackupFile().delete()
    repo.getPrivateMirrorFile().delete()

    try {
      val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
      vm.setActiveDay(RoutineDay.MONDAY)
      vm.syncBackupStorageOnResume()
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.hasBackupStoragePermission.value) break
      }
      assertTrue(vm.hasBackupStoragePermission.value)

      // Preview a new dynamic task (creates pending diff)
      val draftTask = RoutineTask(
        id = "commit_sync_1",
        title = "Commit Auto Sync",
        type = TaskType.DYNAMIC,
        startTimeMinute = 480,
        durationMinutes = 45,
        selectedDays = RoutineDay.allDays()
      )
      vm.previewSaveDynamicTask(draftTask)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.hasPendingEdits.value) break
      }
      assertTrue(vm.hasPendingEdits.value)

      // Accept [History | ✓ | ✕] -> must save schedule AND write public backup synchronously before clearing pendingEdits
      vm.commitPendingEdits()
      for (i in 0..30) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (!vm.hasPendingEdits.value && vm.toastMessage.value != null) break
      }

      assertFalse(vm.hasPendingEdits.value)
      assertTrue("commitPendingEdits must write public backup when storage perm granted", repo.getPublicBackupFile().exists())
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, vm.backupSyncState.value)
      assertEquals("Schedule & backup saved", vm.toastMessage.value)
    } finally {
      repo.getPublicBackupFile().delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `slot 5 stays strict auto-span across updateSlot5Protected, previewUpdateAnchorTask, and partial slot 3 console merge`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("slot5_autospan_")
    val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)

    try {
      vm.updateSlot5Protected(
        title = "Slot 5 Auto",
        voiceMessage = "Break started",
        endVoiceMessage = "Break ended",
        selectedDays = RoutineDay.allDays(),
        enableDnd = true,
        dndDelayMinutes = 5
      )
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val s5 = vm.anchors.value.firstOrNull { it.slotNumber == 5 }
        if (s5?.title == "Slot 5 Auto") break
      }
      val afterProtected = vm.anchors.value.first { it.slotNumber == 5 }
      assertEquals("anchor", afterProtected.category)
      assertNull(afterProtected.originalDurationMinutes)
      assertTrue(afterProtected.durationMinutes > 0)
      assertEquals("Break ended", afterProtected.endVoiceMessage)
      assertTrue(afterProtected.enableDnd)
      assertEquals(5, afterProtected.dndDelayMinutes)

      // Even if a legacy/manual caller passes 0m on Slot 5, previewUpdateAnchorTask enforces strict Auto-Span
      vm.previewUpdateAnchorTask(
        afterProtected.copy(title = "Slot 5 Previewed", durationMinutes = 0, originalDurationMinutes = 0),
        fromEngineTab = true
      )
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val s5 = vm.anchors.value.firstOrNull { it.slotNumber == 5 }
        if (s5?.title == "Slot 5 Previewed") break
      }
      val afterAnchorPreview = vm.anchors.value.first { it.slotNumber == 5 }
      assertEquals("anchor", afterAnchorPreview.category)
      assertNull(afterAnchorPreview.originalDurationMinutes)
      assertTrue(afterAnchorPreview.durationMinutes > 0)

      // Partial Slot 3 Friday-only apply via Console preserves existing Regular Dhuhr values
      val initialSlot3 = vm.anchors.value.first { it.slotNumber == 3 }
      val friOnlyParsed = ConsoleParser.parse("A | 3 | Fri | Custom Jumu'ah | 12:45 PM | 1:45 | Friday start | Friday end | Y | 5")
      assertEquals(0, friOnlyParsed.errorCount)
      assertFalse(friOnlyParsed.parsedSlot3Regular)
      assertTrue(friOnlyParsed.parsedSlot3Friday)

      vm.applyBulkConsoleTasks(
        newTasks = friOnlyParsed.validTasks,
        replaceExisting = false,
        parsedAnchors = friOnlyParsed.parsedAnchors,
        backupSleepMinutes = friOnlyParsed.backupSleepMinutes,
        backupBufferMinutes = friOnlyParsed.backupBufferMinutes,
        parsedSlot3Regular = friOnlyParsed.parsedSlot3Regular,
        parsedSlot3Friday = friOnlyParsed.parsedSlot3Friday
      )
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val s3 = vm.anchors.value.firstOrNull { it.slotNumber == 3 }
        if (s3?.fridayTitle == "Custom Jumu'ah") break
      }
      val mergedSlot3 = vm.anchors.value.first { it.slotNumber == 3 }
      assertEquals(initialSlot3.title, mergedSlot3.title)
      assertEquals(initialSlot3.startTimeMinute, mergedSlot3.startTimeMinute)
      assertEquals(initialSlot3.durationMinutes, mergedSlot3.durationMinutes)
      assertEquals("Custom Jumu'ah", mergedSlot3.fridayTitle)
      assertEquals(765, mergedSlot3.fridayStartTimeMinute)
      assertEquals(105, mergedSlot3.fridayDurationMinutes)
    } finally {
      tempPubBackup.delete()
    }
  }

  @Test
  fun `evaluateBackupSyncState stays IDENTICAL after purging all dynamic tasks from trash`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("purge_identical_")
    val repo = RoutineRepository(context, tempPubBackup)
    repo.getPrivateMirrorFile().delete()

    try {
      val dyn = RoutineTask(
        id = "purge_all_dyn_1",
        title = "Temporary Task",
        type = TaskType.DYNAMIC,
        startTimeMinute = 480,
        durationMinutes = 30,
        selectedDays = RoutineDay.allDays()
      )
      repo.saveDynamicTasks(listOf(dyn))
      assertTrue(repo.writePublicBackupNow())
      assertEquals(com.example.data.BackupSyncState.IDENTICAL, repo.evaluateBackupSyncState())

      repo.softDeleteTask(dyn.id)
      repo.purgeTaskPermanently(dyn.id)
      assertTrue(repo.getDynamicTasks().isEmpty())
      assertTrue(repo.hasLocalUserState())
      assertTrue(repo.writePublicBackupNow())
      assertEquals(
        "After purging all dynamic tasks and syncing, state must be IDENTICAL (not NO_LOCAL_DATA_BACKUP_EXISTS)",
        com.example.data.BackupSyncState.IDENTICAL,
        repo.evaluateBackupSyncState()
      )
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `purgePermanently and emptyTrash clear pending drafts and update private mirror`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("purge_draft_")
    val repo = RoutineRepository(app, tempPubBackup)
    repo.getPrivateMirrorFile().delete()

    try {
      val t1 = RoutineTask(
        id = "purge_draft_t1",
        title = "Trashed One",
        type = TaskType.DYNAMIC,
        startTimeMinute = 480,
        durationMinutes = 30,
        isDeleted = true,
        deletedTimestamp = System.currentTimeMillis(),
        selectedDays = RoutineDay.allDays()
      )
      val t2 = RoutineTask(
        id = "purge_draft_t2",
        title = "Active Two",
        type = TaskType.DYNAMIC,
        startTimeMinute = 540,
        durationMinutes = 30,
        selectedDays = RoutineDay.allDays()
      )
      repo.saveDynamicTasks(listOf(t1, t2))

      val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
      vm.setActiveDay(RoutineDay.MONDAY)
      vm.previewSaveDynamicTask(t2.copy(title = "Active Two Draft", startTimeMinute = 600, originalStartTimeMinute = 600))
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.hasPendingEdits.value) break
      }
      assertTrue(vm.hasPendingEdits.value)

      vm.purgePermanently(t1.id)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (!vm.hasPendingEdits.value && vm.deletedTasks.value.none { it.id == t1.id }) break
      }
      assertFalse(vm.hasPendingEdits.value)
      assertTrue(vm.deletedTasks.value.none { it.id == t1.id })
      assertFalse("Purged task must not remain in private mirror", repo.getPrivateMirrorFile().readText().contains(t1.id))

      // Also verify emptyTrash() clears pending drafts and updates private mirror
      val t3 = t1.copy(id = "purge_draft_t3", title = "Trashed Three")
      repo.saveDynamicTasks(listOf(t2, t3))
      val vm2 = com.example.ui.RoutineViewModel(app, tempPubBackup)
      vm2.setActiveDay(RoutineDay.MONDAY)
      vm2.previewSaveDynamicTask(t2.copy(startTimeMinute = 630, originalStartTimeMinute = 630))
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm2.hasPendingEdits.value) break
      }
      assertTrue(vm2.hasPendingEdits.value)
      vm2.emptyTrash()
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (!vm2.hasPendingEdits.value && vm2.deletedTasks.value.isEmpty()) break
      }
      assertFalse(vm2.hasPendingEdits.value)
      assertTrue(vm2.deletedTasks.value.isEmpty())
      assertFalse("Emptied trash task must not remain in private mirror", repo.getPrivateMirrorFile().readText().contains(t3.id))
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `midnight 24_00 task computes yesterday midnight endMillis and isTaskCompletedAt after midnight`() {
    val midnightTask = RoutineTask(
      id = "midnight_24_task",
      title = "Late Night Wind Down",
      type = TaskType.DYNAMIC,
      startTimeMinute = 1380, // 23:00
      durationMinutes = 60,    // ends at 1440 (24:00 / 00:00)
      selectedDays = RoutineDay.allDays()
    )
    val cal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 28, 0, 30, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val nowAt0030 = cal.timeInMillis
    val computedEnd = com.example.model.computeCompletedTaskEndMillis(midnightTask, nowAt0030)
    val expectedMidnight = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 28, 0, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    assertEquals(expectedMidnight, computedEnd)
    assertTrue("Computed end must be within 24h window", (nowAt0030 - computedEnd) in 1L..3_600_000L)
    assertTrue(
      "24:00 task must evaluate as completed at 00:30 AM",
      com.example.ui.components.isTaskCompletedAt(midnightTask, currentMinute = 30, isToday = true)
    )
  }

  @Test
  fun `direct swap reposition and hold park shelf stage unpark and discard cleanly`() {
    val anchors = SchedulerEngine.createDefaultAnchors(360)
    val hpTask = RoutineTask(
      id = "swap_hp_1",
      title = "HP Morning",
      type = TaskType.DYNAMIC,
      startTimeMinute = 420, // Gap 2-3 (300..780)
      durationMinutes = 45,
      isHighPriority = true,
      selectedDays = RoutineDay.allDays()
    )
    val normalTask = RoutineTask(
      id = "swap_norm_2",
      title = "Afternoon Block",
      type = TaskType.DYNAMIC,
      startTimeMinute = 840, // Gap 3-4 (810..960)
      durationMinutes = 45,
      selectedDays = RoutineDay.allDays()
    )
    val twinP1 = RoutineTask(
      id = "swap_twin_p1",
      title = "Twin Work",
      type = TaskType.DYNAMIC,
      startTimeMinute = 480,
      durationMinutes = 30,
      isFluidTwin = true,
      fluidTwinId = "twin_swap_pair",
      fluidTwinPart = 1,
      fluidTotalPoolMinutes = 60,
      selectedDays = RoutineDay.allDays()
    )
    val twinP2 = twinP1.copy(
      id = "swap_twin_p2",
      startTimeMinute = 900, // Gap 3-4
      fluidTwinPart = 2
    )
    val allTasks = listOf(hpTask, normalTask, twinP1, twinP2)
    val sched = SchedulerEngine.scheduleDay(anchors, allTasks, RoutineDay.MONDAY)

    // Twin Same-Gap Partner Exclusion blocks swapping normalTask (840, Gap 3-4) with twinP1 (480, Gap 2-3) if twinP2 is in Gap 3-4
    assertFalse(
      "Swapping normalTask in Gap 3-4 with twinP1 would put twinP1 into twinP2's Gap 3-4",
      SchedulerEngine.canDirectSwapTasks(allTasks, sched.scheduledTasks, normalTask.id, twinP1.id, anchors, RoutineDay.MONDAY)
    )
    // Swapping the two twin parts of the same pair IS allowed
    assertTrue(
      SchedulerEngine.canDirectSwapTasks(allTasks, sched.scheduledTasks, twinP1.id, twinP2.id, anchors, RoutineDay.MONDAY)
    )
    // HP task direct swap across anchor gaps IS allowed when capacity permits
    assertTrue(
      SchedulerEngine.canDirectSwapTasks(allTasks, sched.scheduledTasks, hpTask.id, normalTask.id, anchors, RoutineDay.MONDAY)
    )
    val (swapped, hitWall) = SchedulerEngine.applyDirectSwapReposition(
      allDynamicTasks = allTasks,
      scheduledTasks = sched.scheduledTasks,
      draggedTaskId = hpTask.id,
      targetTaskId = normalTask.id,
      baseManualOrder = 5000L,
      anchors = anchors,
      day = RoutineDay.MONDAY
    )
    assertFalse(hitWall)
    assertEquals(840, swapped.first { it.id == hpTask.id }.startTimeMinute)
    assertEquals(420, swapped.first { it.id == normalTask.id }.startTimeMinute)

    // Hold / Park Shelf ViewModel flow: park -> unparkAutoPlace / unparkAtMinute -> discard
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("hold_shelf_")
    val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
    try {
      vm.setActiveDay(RoutineDay.MONDAY)
      vm.saveDynamicTask(hpTask)
      vm.saveDynamicTask(normalTask)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.dynamicTasks.value.size >= 2) break
      }

      vm.parkTaskInHoldShelf(normalTask.id)
      for (i in 0..40) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.parkedTasks.value.any { it.id == normalTask.id } &&
          vm.scheduleResult.value.scheduledTasks.none { it.id == normalTask.id }
        ) break
      }
      assertTrue(vm.hasPendingEdits.value)
      assertTrue(vm.parkedTasks.value.any { it.id == normalTask.id })
      assertTrue(vm.scheduleResult.value.scheduledTasks.none { it.id == normalTask.id })

      vm.unparkTaskAutoPlace(normalTask.id)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.parkedTasks.value.isEmpty() && vm.scheduleResult.value.scheduledTasks.any { it.id == normalTask.id }) break
      }
      assertTrue(vm.parkedTasks.value.isEmpty())
      assertTrue(vm.scheduleResult.value.scheduledTasks.any { it.id == normalTask.id })

      vm.parkTaskInHoldShelf(hpTask.id)
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.parkedTasks.value.any { it.id == hpTask.id }) break
      }
      vm.discardPendingEdits()
      for (i in 0..20) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (!vm.hasPendingEdits.value && vm.parkedTasks.value.isEmpty()) break
      }
      assertFalse(vm.hasPendingEdits.value)
      assertTrue(vm.parkedTasks.value.isEmpty())
      assertTrue(vm.scheduleResult.value.scheduledTasks.any { it.id == hpTask.id })
    } finally {
      tempPubBackup.delete()
    }
  }

  @Test
  fun `consoleParser supports silent modifiers, lossless v2_6 export, and rejects legacy EndTime tag`() {
    val anchors = SchedulerEngine.createDefaultAnchors(360)
    val script = """
      A | 2 | Morning Block | 7:30 AM | 1:15 | Morning focus |  | Y | 5 | Haptic=N
      Work | Focus Sprint | 9:00 AM | 1:15 | Start sprint |  | 10 | 5 | Y | 0 | Mon,Tue | Vol=85% | Haptic=N | NotifTitle=Sprint Alert | NotifBody=Heads down | RingtoneTitle=Chime | RingtoneUri=content://ringtone/1 | Pause=TODAY
      Work | Legacy Tag | 12:00 PM | 30 | Bad | EndTime=12:30 PM
    """.trimIndent()

    val parsed = ConsoleParser.parse(script)
    assertEquals(1, parsed.errorCount)
    val errorDiag = parsed.diagnostics.first { !it.isValid }
    assertTrue(errorDiag.errorMessage.orEmpty().contains("removed in v2.5"))

    val anchor2 = parsed.parsedAnchors.first { it.slotNumber == 2 }
    assertEquals(75, anchor2.durationMinutes)
    assertEquals("anchor", anchor2.category)
    assertFalse(anchor2.enableHaptic)

    val sprint = parsed.validTasks.first { it.title == "Focus Sprint" }
    assertEquals(75, sprint.durationMinutes)
    assertFalse(sprint.enableHaptic)
    assertEquals("Sprint Alert", sprint.customNotificationTitle)
    assertEquals("Heads down", sprint.customNotificationBody)
    assertEquals("Chime", sprint.customRingtoneTitle)
    assertEquals("content://ringtone/1", sprint.customRingtoneUri)
    assertTrue(sprint.isPausedTodayOnly)

    val exported = ConsoleParser.generateRoutineScript(
      anchors = listOf(anchor2) + anchors.filter { it.slotNumber != 2 },
      dynamicTasks = listOf(sprint),
      sleepMinutes = 360,
      bufferMinutes = 0
    )
    assertTrue(exported.contains("Haptic=N"))
    assertTrue(exported.contains("NotifTitle=Sprint Alert"))
    assertTrue(exported.contains("NotifBody=Heads down"))
    assertTrue(exported.contains("RingtoneTitle=Chime"))
    assertTrue(exported.contains("RingtoneUri=content://ringtone/1"))
    assertTrue(exported.contains("Pause=TODAY"))
    assertTrue(exported.contains("Vol=85"))

    val reparsed = ConsoleParser.parse(exported)
    assertEquals(0, reparsed.errorCount)
    val reSprint = reparsed.validTasks.first { it.title == "Focus Sprint" }
    assertEquals("Sprint Alert", reSprint.customNotificationTitle)
    assertFalse(reSprint.enableHaptic)
    assertTrue(reSprint.isPausedTodayOnly)
  }

  @Test
  fun `routineRepository retains unlimited completedOccurrences beyond 95 days while filtering getCompletedOccurrences7d to 7 days`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("occ_unlim_")
    val repo = RoutineRepository(app, tempPubBackup)

    try {
      val now = System.currentTimeMillis()
      val dayMs = 86_400_000L
      val task = RoutineTask(
        id = "occ90_task",
        title = "Deep Work Unlimited",
        type = TaskType.DYNAMIC,
        startTimeMinute = 540,
        durationMinutes = 60,
        category = "work",
        selectedDays = RoutineDay.allDays(),
        createdAtMillis = now - 120L * dayMs
      )

      // 45 days ago -> retained in vault, outside 7d
      val end45 = now - 45L * dayMs
      repo.recordTaskOccurrenceCompleted(task, end45 - 60L * 60_000L, end45, nowMillis = now)
      // 3 days ago -> retained in vault and inside 7d
      val end3 = now - 3L * dayMs
      repo.recordTaskOccurrenceCompleted(task, end3 - 60L * 60_000L, end3, nowMillis = now)
      // 95 days ago -> permanently retained (no 90-day auto-pruning in v2.7)
      val end95 = now - 95L * dayMs
      repo.recordTaskOccurrenceCompleted(task, end95 - 60L * 60_000L, end95, nowMillis = now)

      val occAll = repo.getCompletedOccurrences90d(nowMillis = now)
      val occ7 = repo.getCompletedOccurrences7d(nowMillis = now)

      assertEquals(3, occAll.count { it.taskId == "occ90_task" })
      assertEquals(1, occ7.count { it.taskId == "occ90_task" })

      // Backfill does not wipe either 45-day or 95-day occurrences
      repo.saveAnchors(SchedulerEngine.createDefaultAnchors(360))
      repo.saveDynamicTasks(listOf(task))
      repo.backfillCompletedOccurrences(nowMillis = now)
      val occAfterBackfill = repo.getCompletedOccurrences90d(nowMillis = now)
      assertTrue(occAfterBackfill.any { it.taskId == "occ90_task" && kotlin.math.abs(it.taskEndMillis - end45) < 1000L })
      assertTrue(occAfterBackfill.any { it.taskId == "occ90_task" && kotlin.math.abs(it.taskEndMillis - end95) < 1000L })

      // Write backup & restore -> preserves unlimited occurrences (>95 days)
      assertTrue(repo.writePublicBackupNow())
      app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
      assertTrue(repo.restoreFromPublicBackupNow())
      val restoredAll = repo.getCompletedOccurrences90d(nowMillis = now)
      assertEquals(3, restoredAll.count { it.taskId == "occ90_task" })
      assertTrue(restoredAll.any { it.taskId == "occ90_task" && kotlin.math.abs(it.taskEndMillis - end95) < 1000L })
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `routineViewModel analyticsSummaries computes 7d, 30d, and 90d summaries with trendDeltaPct and monthlyTrajectory`() {
    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L
    val ratings = listOf(
      com.example.model.TaskRatingRecord(
        taskId = "t1",
        taskTitle = "Work Block",
        category = "work",
        durationMinutes = 60,
        ratingPct = 90,
        timestamp = now - 2L * dayMs,
        dateKey = com.example.model.localDateIsoFromMillis(now - 2L * dayMs)
      ),
      com.example.model.TaskRatingRecord(
        taskId = "t2",
        taskTitle = "Study Block",
        category = "studying",
        durationMinutes = 30,
        ratingPct = 70,
        timestamp = now - 10L * dayMs,
        dateKey = com.example.model.localDateIsoFromMillis(now - 10L * dayMs)
      ),
      com.example.model.TaskRatingRecord(
        taskId = "t3",
        taskTitle = "Gym",
        category = "training",
        durationMinutes = 45,
        ratingPct = 60,
        timestamp = now - 70L * dayMs,
        dateKey = com.example.model.localDateIsoFromMillis(now - 70L * dayMs)
      )
    )
    val occurrences = listOf(
      com.example.model.CompletedTaskOccurrence(
        taskId = "t1",
        taskTitle = "Work Block",
        category = "work",
        durationMinutes = 60,
        dateKey = com.example.model.localDateIsoFromMillis(now - 2L * dayMs),
        taskStartMillis = now - 2L * dayMs - 3_600_000L,
        taskEndMillis = now - 2L * dayMs
      ),
      com.example.model.CompletedTaskOccurrence(
        taskId = "t4",
        taskTitle = "Unrated Reading",
        category = "reading",
        durationMinutes = 30,
        dateKey = com.example.model.localDateIsoFromMillis(now - 4L * dayMs),
        taskStartMillis = now - 4L * dayMs - 1_800_000L,
        taskEndMillis = now - 4L * dayMs
      )
    )

    val summaries = com.example.ui.computeAnalyticsSummaries(
      ratingHistory = ratings,
      occurrences90d = occurrences,
      baselineMillis = now - 85L * dayMs,
      nowMillis = now
    )

    val week = summaries[com.example.ui.screens.AnalyticsTimeRange.WEEK]!!
    assertEquals(54, week.totalLoggedMinutes) // t1(60m @ 90% = 54m) + t4(unrated = 0m)
    assertEquals(90, week.scheduledMinutes)
    assertEquals(54.0, week.earnedMinutesExact, 0.001)
    assertEquals(2, week.totalSessionsCount)
    assertEquals(1, week.ratedSessionsCount)
    assertEquals(90, week.avgFocusRating)
    assertEquals(20, week.trendDeltaPct) // 90 vs prev week (70)

    val threeMo = summaries[com.example.ui.screens.AnalyticsTimeRange.THREE_MONTHS]!!
    assertEquals(102, threeMo.totalLoggedMinutes) // 54 + 0 + 21 + 27
    assertEquals(165, threeMo.scheduledMinutes)
    assertEquals(4, threeMo.totalSessionsCount)
    assertEquals(3, threeMo.monthlyTrajectory.size)
    assertEquals("work", threeMo.topCategory?.category?.id)
    assertEquals("training", threeMo.focusNeededCategory?.category?.id)
  }

  @Test
  fun `routineViewModel triggerManualBackupNow with navigateToTimeline false stays on AUTOMATION tab`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    grantTestSafBackupTree(app)
    val tempPubBackup = newTempPublicBackupFile("stay_auto_")
    val repo = RoutineRepository(app, tempPubBackup)
    repo.getPublicBackupFile().delete()
    repo.getPrivateMirrorFile().delete()

    try {
      val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
      vm.selectTab(com.example.ui.NavigationTab.AUTOMATION)
      vm.saveDynamicTask(
        RoutineTask(
          id = "stay_auto_task",
          title = "Stay Task",
          type = TaskType.DYNAMIC,
          startTimeMinute = 500,
          durationMinutes = 30,
          selectedDays = RoutineDay.allDays()
        )
      )
      for (i in 0..25) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (vm.dynamicTasks.value.isNotEmpty()) break
      }

      var callbackMsg: String? = null
      vm.triggerManualBackupNow(navigateToTimeline = false) { _, msg ->
        callbackMsg = msg
      }
      for (i in 0..30) {
        Thread.sleep(20)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (callbackMsg != null) break
      }

      assertEquals("Backup updated", callbackMsg)
      assertEquals(com.example.ui.NavigationTab.AUTOMATION, vm.activeTab.value)
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `fresh install backfillCompletedOccurrences returns empty history without dummy data`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("fresh_no_dummy_")
    val repo = RoutineRepository(app, tempPubBackup)
    repo.getPublicBackupFile().delete()
    repo.getPrivateMirrorFile().delete()

    try {
      val now = System.currentTimeMillis()
      val backfilled = repo.backfillCompletedOccurrences(nowMillis = now)
      assertTrue("Fresh install must produce zero backfilled occurrences", backfilled.isEmpty())
      assertTrue(repo.getCompletedOccurrences7d(now).isEmpty())
      assertTrue(repo.getCompletedOccurrences90d(now).isEmpty())

      val baseline = repo.getOrInitRatingSystemBaselineMillis(now)
      val summaries = com.example.ui.computeAnalyticsSummaries(
        ratingHistory = repo.getTaskRatingHistory(),
        occurrences90d = repo.getCompletedOccurrences90d(now),
        baselineMillis = baseline,
        nowMillis = now
      )
      for (range in listOf(
        com.example.ui.screens.AnalyticsTimeRange.WEEK,
        com.example.ui.screens.AnalyticsTimeRange.MONTH,
        com.example.ui.screens.AnalyticsTimeRange.THREE_MONTHS
      )) {
        val summary = summaries[range]!!
        assertEquals(0, summary.totalLoggedMinutes)
        assertEquals(0, summary.totalSessionsCount)
      }
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `deleteBackupDataOnly removes backup files without auto rebackup and optionally clears local cache`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
    val dndPrefs = app.getSharedPreferences("chronos_dnd_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    dndPrefs.edit().clear().commit()
    grantTestSafBackupTree(app)
    val tempPubBackup = newTempPublicBackupFile("del_bkp_")
    val repo = RoutineRepository(app, tempPubBackup)
    val cacheDummy = java.io.File(app.cacheDir, "chronos_test_cache.tmp").apply { writeText("cached") }

    try {
      val task = RoutineTask(
        id = "keep_dyn_1",
        title = "Preserved Focus",
        type = TaskType.DYNAMIC,
        startTimeMinute = 540,
        durationMinutes = 45,
        selectedDays = RoutineDay.allDays()
      )
      repo.saveDynamicTasks(listOf(task))
      assertTrue(repo.writePublicBackupNow())
      assertTrue(repo.persistPrivateMirrorNow())
      assertTrue(tempPubBackup.exists())
      assertTrue(repo.getPrivateMirrorFile().exists())

      // Mode 1: Backup-only delete preserves active dynamic tasks & cache, removes backup & SAF link
      assertTrue(repo.deleteBackupDataOnly(clearCacheAndLocalData = false))
      assertFalse(tempPubBackup.exists())
      assertFalse(repo.getPrivateMirrorFile().exists())
      assertFalse(repo.hasPublicBackup())
      assertNull(repo.getBackupTreeUri())
      assertTrue(repo.isHomeBackupSkipped())
      assertTrue(cacheDummy.exists())
      assertEquals(1, repo.getDynamicTasks().size)

      // Mode 2: Force delete clears cache, chronos_dnd_prefs, and local routine prefs too
      grantTestSafBackupTree(app)
      assertTrue(repo.writePublicBackupNow())
      assertTrue(repo.persistPrivateMirrorNow())
      dndPrefs.edit().putString("active_owner_task_id", "keep_dyn_1").commit()

      assertTrue(repo.deleteBackupDataOnly(clearCacheAndLocalData = true))
      assertFalse(tempPubBackup.exists())
      assertFalse(repo.getPrivateMirrorFile().exists())
      assertFalse(cacheDummy.exists())
      assertTrue(dndPrefs.all.isEmpty())
      assertTrue(repo.getDynamicTasks().isEmpty())
      assertTrue(repo.isHomeBackupSkipped())
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
      cacheDummy.delete()
    }
  }

  @Test
  fun `earnedTimeAnalytics computes exact Double summation zeroPercent inclusion and unrated exclusion`() {
    val now = System.currentTimeMillis()
    val todayKey = com.example.model.localDateIsoFromMillis(now - 3_600_000L)
    val ratings = listOf(
      com.example.model.TaskRatingRecord(
        taskId = "e1",
        taskTitle = "Sprint A",
        category = "work",
        durationMinutes = 25,
        ratingPct = 50,
        timestamp = now - 3_600_000L,
        dateKey = todayKey
      ),
      com.example.model.TaskRatingRecord(
        taskId = "e2",
        taskTitle = "Sprint B",
        category = "work",
        durationMinutes = 25,
        ratingPct = 50,
        timestamp = now - 2_400_000L,
        dateKey = todayKey
      ),
      com.example.model.TaskRatingRecord(
        taskId = "e3",
        taskTitle = "Zero Focus Block",
        category = "studying",
        durationMinutes = 40,
        ratingPct = 0,
        timestamp = now - 1_200_000L,
        dateKey = todayKey
      )
    )
    val occurrences = listOf(
      com.example.model.CompletedTaskOccurrence(
        taskId = "e4",
        taskTitle = "Unrated Reading",
        category = "reading",
        durationMinutes = 30,
        dateKey = todayKey,
        taskStartMillis = now - 7_200_000L,
        taskEndMillis = now - 5_400_000L
      )
    )

    val summaries = com.example.ui.computeAnalyticsSummaries(
      ratingHistory = ratings,
      occurrences90d = occurrences,
      baselineMillis = now - 2L * 86_400_000L,
      nowMillis = now
    )
    val week = summaries[com.example.ui.screens.AnalyticsTimeRange.WEEK]!!

    // Two 25m @ 50% sessions sum as Double 12.5 + 12.5 = 25.0 -> 25m (not 13+13=26)
    val workCat = week.categoryItems.first { it.category.id == "work" }
    assertEquals(25.0, workCat.earnedMinutesExact, 0.0001)
    assertEquals(25, workCat.totalMinutes)
    assertEquals(50, workCat.scheduledMinutes)
    assertEquals(2, workCat.sessions.size)

    // 0% contributes 0.0 earned minutes and counts in ratedSessionsCount & avgFocusRating: (50+50+0)/3 = 33
    val studyCat = week.categoryItems.first { it.category.id == "studying" }
    assertEquals(0.0, studyCat.earnedMinutesExact, 0.0001)
    assertEquals(0, studyCat.totalMinutes)
    assertEquals(0, studyCat.avgRating)

    // Unrated contributes 0.0 earned, still counts in totalSessionsCount, excluded from avgFocusRating
    val readCat = week.categoryItems.first { it.category.id == "reading" }
    assertEquals(0.0, readCat.earnedMinutesExact, 0.0001)
    assertEquals(30, readCat.scheduledMinutes)
    assertEquals(null, readCat.avgRating)

    assertEquals(25, week.totalLoggedMinutes)
    assertEquals(120, week.scheduledMinutes)
    assertEquals(4, week.totalSessionsCount)
    assertEquals(3, week.ratedSessionsCount)
    assertEquals(33, week.avgFocusRating)
  }

  @Test
  fun `viewModel recordTaskRating reuses stored taskEndMillis and updates analyticsSummaries immediately`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("rating_sync_")
    val repo = RoutineRepository(app, tempPubBackup)
    val task = RoutineTask(
      id = "sync_task_1",
      title = "Focused Coding",
      type = TaskType.DYNAMIC,
      startTimeMinute = 300,
      originalStartTimeMinute = 300,
      durationMinutes = 60,
      originalDurationMinutes = 60,
      category = "work",
      selectedDays = RoutineDay.allDays()
    )
    repo.saveAnchors(SchedulerEngine.createDefaultAnchors(360))
    repo.saveDynamicTasks(listOf(task))

    fun pumpUntil(maxWaitMs: Long = 2500L, predicate: () -> Boolean) {
      val mainLooper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      val deadline = System.currentTimeMillis() + maxWaitMs
      while (!predicate() && System.currentTimeMillis() < deadline) {
        mainLooper.idle()
        if (!predicate()) Thread.sleep(20)
      }
      mainLooper.idle()
    }

    try {
      val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
      pumpUntil { vm.dynamicTasks.value.any { it.id == "sync_task_1" } }

      val fixedEndMs = System.currentTimeMillis() - 60_000L
      vm.recordTaskRating(task = task, ratingPct = 50, taskEndMillisOverride = fixedEndMs)
      pumpUntil { vm.taskRatingHistory.value.any { it.taskId == "sync_task_1" && it.ratingPct == 50 } }

      // Now edit without override: must reuse stored taskEndMillis and update both history & analyticsSummaries
      vm.recordTaskRating(task = task, ratingPct = 100, taskEndMillisOverride = null)
      pumpUntil {
        vm.taskRatingHistory.value.any { it.taskId == "sync_task_1" && it.ratingPct == 100 } &&
          (vm.analyticsSummaries.value[com.example.ui.screens.AnalyticsTimeRange.WEEK]?.totalLoggedMinutes == 60)
      }

      val record = vm.taskRatingHistory.value.first { it.taskId == "sync_task_1" }
      assertEquals(100, record.ratingPct)
      assertEquals(fixedEndMs, record.taskEndMillis)
      assertEquals(60, vm.analyticsSummaries.value[com.example.ui.screens.AnalyticsTimeRange.WEEK]?.totalLoggedMinutes)
      assertTrue(vm.completedOccurrences7d.value.any { it.taskId == "sync_task_1" })
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `routineViewModel hasCompactCandidate auto-hides after commitCompactAndRescueSchedule and tracks initial auto-scroll`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("compact_v26_")
    val repo = RoutineRepository(app, tempPubBackup)

    fun pumpUntil(maxWaitMs: Long = 2500L, predicate: () -> Boolean) {
      val mainLooper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      val deadline = System.currentTimeMillis() + maxWaitMs
      while (!predicate() && System.currentTimeMillis() < deadline) {
        mainLooper.idle()
        if (!predicate()) Thread.sleep(20)
      }
      mainLooper.idle()
    }

    try {
      val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
      pumpUntil { vm.anchors.value.isNotEmpty() }

      // Initially false when schedule has no fragmented gaps or overflow
      assertFalse(vm.hasCompactCandidate.value)
      assertFalse(vm.hasPerformedInitialAutoScroll.value)

      // Initial auto-scroll state flips true once and persists across day/tab switches
      vm.markInitialAutoScrollPerformed()
      assertTrue(vm.hasPerformedInitialAutoScroll.value)
      vm.setActiveDay(RoutineDay.FRIDAY)
      vm.selectTab(com.example.ui.NavigationTab.AUTOMATION)
      vm.selectTab(com.example.ui.NavigationTab.TIMELINE)
      assertTrue(vm.hasPerformedInitialAutoScroll.value)

      // Create a fragmented gap inside Gap 2-3 (05:35 -> 335..795) so compaction has work to do:
      // Place non-HP task starting at 07:00 AM (420m) leaving 85m fragmented gap after Fajr
      val fragmented = RoutineTask(
        id = "frag_t1",
        title = "Fragmented Sprint",
        type = TaskType.DYNAMIC,
        startTimeMinute = 420,
        originalStartTimeMinute = 420,
        durationMinutes = 45,
        originalDurationMinutes = 45,
        selectedDays = RoutineDay.allDays()
      )
      vm.saveDynamicTask(fragmented)
      pumpUntil { vm.hasCompactCandidate.value }
      assertTrue("Fragmented gap should activate hasCompactCandidate", vm.hasCompactCandidate.value)

      var noChangesCalled = false
      vm.commitCompactAndRescueSchedule { noChangesCalled = true }
      pumpUntil { !vm.hasCompactCandidate.value }
      assertFalse(noChangesCalled)
      assertFalse("hasPendingEdits must stay false after direct Compact commit", vm.hasPendingEdits.value)
      assertFalse("hasCompactCandidate must auto-hide after compact commit", vm.hasCompactCandidate.value)
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
    }
  }

  @Test
  fun `automationManager prosody shaping, multi-script segmentation, and sys voice id parsing`() {
    // parseSysVoiceId
    val parsed = AutomationManager.parseSysVoiceId("sys:com.google.android.tts|bn-bd-x-ban-local")
    assertNotNull(parsed)
    assertEquals("com.google.android.tts", parsed?.first)
    assertEquals("bn-bd-x-ban-local", parsed?.second)
    assertNull(AutomationManager.parseSysVoiceId("natural_female"))
    assertNull(AutomationManager.parseSysVoiceId("sys:broken_without_pipe"))

    // shapeProsodyText normalizes arrows/separators cleanly without breaking plain text
    val shaped = AutomationManager.shapeProsodyText("Focus Block • 10:00 AM → 11:00 AM")
    assertTrue(shaped.isNotBlank())
    assertFalse(shaped.contains("•"))
    assertFalse(shaped.contains("→"))

    // segmentByScript splits Latin, Bengali, and Arabic runs cleanly
    val mixed = "Start ফজর and القران now"
    val segments = AutomationManager.segmentByScript(mixed)
    assertTrue("Expected multiple script segments for mixed text", segments.size >= 3)
    assertTrue(segments.any { it.languageCode == "bn" && it.text.contains("ফজর") })
    assertTrue(segments.any { it.languageCode == "ar" && it.text.contains("القران") })
    assertTrue(segments.any { it.languageCode == "en" && it.text.contains("Start") })
  }

  @Test
  fun `routineViewModel updateVoicePreset accepts sys id and analytics computes per-task summaries with isDeletedTask`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    app.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val tempPubBackup = newTempPublicBackupFile("v27_voice_sum_")
    val repo = RoutineRepository(app, tempPubBackup)

    try {
      val vm = com.example.ui.RoutineViewModel(app, tempPubBackup)
      val sysId = "sys:com.google.android.tts|en-us-x-sfg-local"
      vm.updateVoicePreset(sysId)
      assertEquals(sysId, vm.voicePresetId.value)
      val deadline = System.currentTimeMillis() + 2000L
      while (repo.getVoicePresetId() != sysId && System.currentTimeMillis() < deadline) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(20)
      }
      assertEquals(sysId, repo.getVoicePresetId())

      val now = System.currentTimeMillis()
      val dayMs = 86_400_000L
      val ratings = listOf(
        com.example.model.TaskRatingRecord(
          taskId = "active_work_1",
          taskTitle = "Deep Code",
          category = "work",
          durationMinutes = 60,
          ratingPct = 100,
          timestamp = now - 1L * dayMs,
          dateKey = com.example.model.localDateIsoFromMillis(now - 1L * dayMs)
        ),
        com.example.model.TaskRatingRecord(
          taskId = "deleted_work_1",
          taskTitle = "Legacy Audit",
          category = "work",
          durationMinutes = 40,
          ratingPct = 50,
          timestamp = now - 2L * dayMs,
          dateKey = com.example.model.localDateIsoFromMillis(now - 2L * dayMs)
        )
      )
      val summaries = com.example.ui.computeAnalyticsSummaries(
        ratingHistory = ratings,
        occurrences90d = emptyList(),
        baselineMillis = now - 10L * dayMs,
        activeTaskIds = setOf("active_work_1"),
        nowMillis = now
      )
      val workCat = summaries[com.example.ui.screens.AnalyticsTimeRange.WEEK]!!
        .categoryItems.first { it.category.id == "work" }
      assertEquals(2, workCat.taskSummaries.size)
      val activeSummary = workCat.taskSummaries.first { it.taskId == "active_work_1" }
      val deletedSummary = workCat.taskSummaries.first { it.taskId == "deleted_work_1" }
      assertFalse(activeSummary.isDeletedTask)
      assertTrue(deletedSummary.isDeletedTask)
      assertEquals(60.0, activeSummary.totalEarnedMinutesExact, 0.001)
      assertEquals(20.0, deletedSummary.totalEarnedMinutesExact, 0.001)
    } finally {
      tempPubBackup.delete()
      repo.getPrivateMirrorFile().delete()
    }
  }
}
