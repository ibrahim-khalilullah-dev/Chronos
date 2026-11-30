package com.example.engine

import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskType
import java.util.UUID

data class ConsoleLineDiagnostic(
  val lineNumber: Int,
  val rawLine: String,
  val isCommentOrEmpty: Boolean = false,
  val isValid: Boolean = true,
  val errorMessage: String? = null,
  val parsedTask: RoutineTask? = null
)

data class ConsoleParseResult(
  val diagnostics: List<ConsoleLineDiagnostic>,
  val validTasks: List<RoutineTask>,
  val parsedAnchors: List<RoutineTask> = emptyList(),
  val backupSleepMinutes: Int? = null,
  val backupBufferMinutes: Int? = null,
  val errorCount: Int,
  val successCount: Int
)

object ConsoleParser {

  // Default is clean and empty so no dummy tasks are accidentally committed
  const val DEFAULT_CONSOLE_TEMPLATE = ""

  // Sample template showcasing user's precision circadian routine
  val SAMPLE_SNIPPET = """
# ==============================================================
# CHRONOS PRECISION CIRCADIAN ROUTINE
# ==============================================================

# 1. THE 7 CIRCADIAN ANCHORS (Daily Fixed Boundaries)
ANCHOR | 1 | রাতের ঘুম | 23:00 | 360 | Y | 0 | Y | শুভ রাত্রি।
ANCHOR | 2 | ফজরের সালাত | 05:40 | 20 | Y | 5 | Y | ফজরের সালাতের সময়।
ANCHOR | 3 | জোহরের সালাত | 13:25 | 25 | Y | 5 | Y | জোহরের সালাতের সময়। | জুমার সালাত | 12:30 | 120 | জুমার সালাতের সময়।
ANCHOR | 4 | আসরের সালাত | 16:15 | 15 | Y | 5 | Y | আসরের সালাতের সময়।
ANCHOR | 5 | ফ্রি টাইম | 16:30 | 45 | N | 0 | Y | বিকেলের ফ্রি টাইম।
ANCHOR | 6 | মাগরিবের সালাত | 17:25 | 20 | Y | 5 | Y | মাগরিবের সালাতের সময়।
ANCHOR | 7 | এশার সালাত | 19:45 | 25 | Y | 5 | Y | এশার সালাতের সময়।

# 2. SATURDAY - THURSDAY DAILY DYNAMIC ROUTINE
# Format: Name | Dur(m) | Start(HH:mm) | DND(Y/N) | Days | Voice(Y/N) | Message | Flex(0-30) | Rest(0-30) | Priority(Y/N) | Category
ঘুম থেকে ওঠা | 25 | 05:00 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | ঘুম থেকে ওঠার সময়। | 5 | 0 | N | general
ফজর প্রস্তুতি | 15 | 05:25 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | ফজরের প্রস্তুতি নিন। | 5 | 0 | N | general
শরীরচর্চা | 40 | 06:05 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | শরীরচর্চা শুরু করুন। | 10 | 5 | N | training
সকালের নাস্তা ও প্রস্তুতি | 45 | 06:50 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | সকালের নাস্তা সেরে নিন। | 10 | 5 | N | eating
কোর ফোকাস ব্লক ১ | 150 | 07:45 | Y | Sat,Sun,Mon,Tue,Wed,Thu | Y | প্রথম ফোকাস সেশন শুরু। | 15 | 5 | Y | work
হালকা রিফ্রেশমেন্ট | 20 | 10:20 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | কিছুটা বিশ্রাম নিন। | 5 | 5 | N | break
কোর ফোকাস ব্লক ২ | 160 | 10:45 | Y | Sat,Sun,Mon,Tue,Wed,Thu | Y | দ্বিতীয় ফোকাস সেশন শুরু। | 15 | 0 | Y | work
দুপুরের খাবার ও বিশ্রাম | 60 | 13:55 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | খাবার ও কাইলুলাহ বিশ্রাম। | 15 | 5 | N | eating
বিকেলের স্টাডি ও স্কিল | 75 | 15:00 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | স্কিল প্র্যাকটিস ও পড়াশোনা। | 10 | 0 | N | studying
সন্ধ্যার কোডিং ও প্রজেক্ট | 115 | 17:50 | Y | Sat,Sun,Mon,Tue,Wed,Thu | Y | সন্ধ্যার কোডিং ও প্রজেক্ট কাজ। | 15 | 0 | Y | work
রাতের খাবার ও পরিবার | 50 | 20:15 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | রাতের খাবার ও পারিবারিক সময়। | 10 | 5 | N | family
দিনের পর্যালোচনা ও পরিকল্পনা | 45 | 21:10 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | সারাদিনের পর্যালোচনা। | 10 | 5 | N | goals
ঘুমের প্রস্তুতি | 60 | 22:00 | N | Sat,Sun,Mon,Tue,Wed,Thu | Y | স্ক্রিন বন্ধ করে ঘুমের প্রস্তুতি। | 15 | 0 | N | sleep

# 3. FRIDAY SPECIAL ROUTINE
ঘুম থেকে ওঠা | 25 | 05:00 | N | Fri | Y | ঘুম থেকে ওঠার সময়। | 5 | 0 | N | general
ফজর প্রস্তুতি | 15 | 05:25 | N | Fri | Y | ফজরের প্রস্তুতি নিন। | 5 | 0 | N | general
সূরা কাহাফ তিলাওয়াত ও জিকির | 60 | 06:05 | N | Fri | Y | সূরা কাহাফ ও জিকির তিলাওয়াত। | 10 | 5 | N | reading
সকালের নাস্তা ও বিশ্রাম | 60 | 07:15 | N | Fri | Y | সকালের নাস্তা ও বিশ্রাম। | 15 | 5 | N | eating
ব্যক্তিগত প্রজেক্ট ও গবেষণা | 120 | 08:30 | Y | Fri | Y | ব্যক্তিগত প্রজেক্ট ও গবেষণা কাজ। | 15 | 5 | Y | studying
জুমার প্রস্তুতি ও গোসল | 60 | 11:15 | N | Fri | Y | জুমার সালাতের প্রস্তুতি ও গোসল। | 10 | 5 | N | general
জুমার দুপুরের খাবার ও বিশ্রাম | 60 | 14:35 | N | Fri | Y | জুমার দুপুরের খাবার ও বিশ্রাম। | 10 | 5 | N | eating
পারিবারিক আলোচনা ও বই পড়া | 35 | 15:40 | N | Fri | Y | পারিবারিক আলোচনা ও বই পড়া। | 5 | 0 | N | family
সাপ্তাহিক পর্যালোচনা ও পরিকল্পনা | 115 | 17:50 | N | Fri | Y | সাপ্তাহিক পর্যালোচনা ও পরিকল্পনা। | 15 | 0 | Y | goals
রাতের খাবার ও আড্ডা | 50 | 20:15 | N | Fri | Y | রাতের খাবার ও পারিবারিক সময়। | 10 | 5 | N | family
পরবর্তী সপ্তাহের প্রস্তুতি ও বই | 50 | 21:10 | N | Fri | Y | বই পড়া ও প্রস্তুতি। | 10 | 5 | N | reading
ঘুমের প্রস্তুতি | 55 | 22:05 | N | Fri | Y | ঘুমের প্রস্তুতি নিন। | 10 | 0 | N | sleep
""".trimIndent()

  fun parse(text: String): ConsoleParseResult {
    val lines = text.lines()
    val diagnostics = mutableListOf<ConsoleLineDiagnostic>()
    val validTasks = mutableListOf<RoutineTask>()
    val parsedAnchors = mutableListOf<RoutineTask>()
    var sleepMinutes: Int? = null
    var bufferMinutes: Int? = null

    for ((index, rawLine) in lines.withIndex()) {
      val lineNum = index + 1
      val trimmed = rawLine.trim()

      if (trimmed.isEmpty() || trimmed.startsWith("//")) {
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isCommentOrEmpty = true,
            isValid = true
          )
        )
        continue
      }

      if (trimmed.startsWith("#")) {
        if (trimmed.startsWith("# SLEEP_MINUTES=")) {
          sleepMinutes = trimmed.substringAfter("=").trim().toIntOrNull()
        } else if (trimmed.startsWith("# BUFFER_MINUTES=")) {
          bufferMinutes = trimmed.substringAfter("=").trim().toIntOrNull()
        }
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isCommentOrEmpty = true,
            isValid = true
          )
        )
        continue
      }

      val rawTokens = trimmed.split("|").map { it.trim() }
      val directive = rawTokens[0].uppercase()

      // -------------------------------------------------------------
      // DIRECTIVE 1: ANCHOR
      // Syntax: ANCHOR | Slot(1-7) | Title | Start(HH:mm) | Duration(m) | DND(Y/N) | DndDelay(0-25) | Voice(Y/N) | Message
      // Optional Friday overrides for Slot 3: | FriTitle | FriStart | FriDuration | FriMessage
      // -------------------------------------------------------------
      if (directive == "ANCHOR") {
        if (rawTokens.size < 5) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "ANCHOR requires at least: ANCHOR | Slot(1-7) | Title | Start(HH:mm) | Duration(m)"
            )
          )
          continue
        }

        val slot = rawTokens[1].toIntOrNull()
        if (slot == null || slot !in 1..7) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Invalid slot number '${rawTokens[1]}'. Must be 1 to 7."
            )
          )
          continue
        }

        val title = rawTokens[2]
        if (title.isBlank()) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Anchor title cannot be empty."
            )
          )
          continue
        }

        val startMinutes = RoutineTask.parseTime24(rawTokens[3])
        if (startMinutes == null && slot != 1 && slot != 5) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Invalid start time '${rawTokens[3]}'. Expected HH:mm (e.g. 05:00)."
            )
          )
          continue
        }

        val rawDurTok = rawTokens[4].trim()
        val hasRawEndTimeTag = (6 until rawTokens.size).any { idx ->
          val t = rawTokens[idx].trim()
          t.startsWith("EndTime=", ignoreCase = true) || t.startsWith("End=", ignoreCase = true)
        }
        var duration = rawDurTok.toIntOrNull()
        val isAutoDurToken = rawDurTok.equals("auto", ignoreCase = true) || rawDurTok == "-"
        if ((duration == null || duration < 0) && !(isAutoDurToken && hasRawEndTimeTag)) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Invalid duration '${rawTokens[4]}'. Must be 0 or positive minutes."
            )
          )
          continue
        }

        val dndToken = rawTokens.getOrNull(5)?.uppercase() ?: "N"
        var enableDnd = dndToken in setOf("Y", "YES", "TRUE", "1")

        // Disambiguate token 6: can be DndDelay (0..25) or Voice (Y/N), skipping if named Key=Value
        var dndDelayMinutes = 0
        var isVoiceEnabled = true
        var message = "$title starting now."
        var nextIdx = 6

        if (rawTokens.size > 6 && !isKnownNamedTag(rawTokens[6])) {
          val tok6 = rawTokens[6]
          val parsedDelay = tok6.toIntOrNull()
          if (parsedDelay != null) {
            dndDelayMinutes = parsedDelay.coerceIn(0, 25)
            nextIdx = 7
            if (rawTokens.size > nextIdx && !isKnownNamedTag(rawTokens[nextIdx])) {
              val voiceTok = rawTokens[nextIdx].uppercase()
              isVoiceEnabled = voiceTok in setOf("Y", "YES", "TRUE", "1")
              nextIdx++
            }
            if (rawTokens.size > nextIdx && !isKnownNamedTag(rawTokens[nextIdx])) {
              message = rawTokens[nextIdx]
              nextIdx++
            }
          } else {
            // Backward-compatible: token 6 is voice
            val voiceTok = tok6.uppercase()
            isVoiceEnabled = voiceTok in setOf("Y", "YES", "TRUE", "1")
            nextIdx = 7
            if (rawTokens.size > nextIdx && !isKnownNamedTag(rawTokens[nextIdx])) {
              message = rawTokens[nextIdx]
              nextIdx++
            }
          }
        }

        // Optional Friday overrides for Slot 3 (detect if token at nextIdx+1 is a valid HH:mm time)
        var friTitle: String? = null
        var friStart: Int? = null
        var friDur: Int? = null
        var friVoice: String? = null

        if (slot == 3 && rawTokens.size > nextIdx && !isKnownNamedTag(rawTokens[nextIdx])) {
          val maybeFriStart = rawTokens.getOrNull(nextIdx + 1)?.let { RoutineTask.parseTime24(it) }
          if (maybeFriStart != null) {
            friTitle = rawTokens.getOrNull(nextIdx)?.takeIf { it.isNotBlank() }
            friStart = maybeFriStart
            val rawFriDurStr = rawTokens.getOrNull(nextIdx + 2)
            val parsedFriDur = rawFriDurStr?.toIntOrNull()
            val hasFriEndTag = (nextIdx + 3 until rawTokens.size).any { idx ->
              rawTokens[idx].trim().startsWith("FriEndTime=", ignoreCase = true)
            }
            val isFriAuto = rawFriDurStr != null && (rawFriDurStr.equals("auto", ignoreCase = true) || rawFriDurStr == "-")
            if (rawFriDurStr != null && (parsedFriDur == null || parsedFriDur < 0) && !(isFriAuto && hasFriEndTag)) {
              diagnostics.add(
                ConsoleLineDiagnostic(
                  lineNumber = lineNum,
                  rawLine = rawLine,
                  isValid = false,
                  errorMessage = "Invalid Friday duration '$rawFriDurStr'. Must be 0 or positive minutes."
                )
              )
              continue
            }
            friDur = parsedFriDur
            friVoice = if (rawTokens.size > nextIdx + 3 && !isKnownNamedTag(rawTokens[nextIdx + 3])) {
              nextIdx += 4
              rawTokens[nextIdx - 1]
            } else {
              nextIdx += 3
              null
            }
          }
        }

        // Extract named Key=Value tokens anywhere in trailing anchor tokens
        val (namedTags, anchorTrailing) = extractNamedTags(rawTokens.subList(nextIdx.coerceAtMost(rawTokens.size), rawTokens.size))
        val namedEndVoice = namedTags["endmessage"]
        val namedFriEndVoice = namedTags["friendmessage"]

        val endTimeError = resolveNamedEndTimeDuration(namedTags, listOf("endtime", "end"), startMinutes ?: 0)
        if (endTimeError.errorMessage != null) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = endTimeError.errorMessage
            )
          )
          continue
        }
        if (endTimeError.computedDuration != null) {
          duration = endTimeError.computedDuration
        }
        val finalAnchorDur = duration ?: 0

        if (slot == 3 && namedTags.containsKey("friendtime")) {
          val friEndRes = resolveNamedEndTimeDuration(namedTags, listOf("friendtime"), friStart ?: 750)
          if (friEndRes.errorMessage != null) {
            diagnostics.add(
              ConsoleLineDiagnostic(
                lineNumber = lineNum,
                rawLine = rawLine,
                isValid = false,
                errorMessage = friEndRes.errorMessage
              )
            )
            continue
          }
          if (friEndRes.computedDuration != null) {
            friDur = friEndRes.computedDuration
          }
        }

        // Optional trailing fields for all anchors: Days | Sound(Y/N) | VoiceVol(0-100)
        var selectedDays = RoutineDay.allDays()
        var isSoundAlertEnabled = true
        var voiceVolume = 1.0f
        var tailIdx = 0

        if (anchorTrailing.size > tailIdx) {
          val daysTok = anchorTrailing[tailIdx].trim()
          if (daysTok.isNotBlank()) {
            if (slot == 5 && daysTok.equals("NONE", ignoreCase = true)) {
              selectedDays = emptySet()
            } else {
              val parsedDays = parseDaysToken(daysTok)
              if (parsedDays.isEmpty()) {
                diagnostics.add(
                  ConsoleLineDiagnostic(
                    lineNumber = lineNum,
                    rawLine = rawLine,
                    isValid = false,
                    errorMessage = if (slot == 5) {
                      "No valid days in '$daysTok'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri, ALL, or NONE"
                    } else {
                      "No valid days in '$daysTok'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL"
                    }
                  )
                )
                continue
              }
              selectedDays = parsedDays
            }
          }
          tailIdx++
        }

        if (anchorTrailing.size > tailIdx) {
          val soundTok = anchorTrailing[tailIdx].uppercase()
          if (soundTok.isNotBlank()) {
            isSoundAlertEnabled = soundTok in setOf("Y", "YES", "TRUE", "1")
          }
          tailIdx++
        }

        if (anchorTrailing.size > tailIdx) {
          val volTok = anchorTrailing[tailIdx].trim()
          if (volTok.isNotBlank()) {
            val parsedVol = volTok.toIntOrNull()
            if (parsedVol != null) {
              voiceVolume = parsedVol.coerceIn(0, 100) / 100f
            }
          }
          tailIdx++
        }

        var endVoiceMessage = namedEndVoice ?: ""
        var friEndVoiceMessage: String? = namedFriEndVoice
        if (namedEndVoice == null && anchorTrailing.size > tailIdx) {
          endVoiceMessage = stripNamedMessagePrefix(anchorTrailing[tailIdx], "EndMessage")
          tailIdx++
        }
        if (slot == 3 && namedFriEndVoice == null && anchorTrailing.size > tailIdx) {
          friEndVoiceMessage = stripNamedMessagePrefix(anchorTrailing[tailIdx], "FriEndMessage", "EndMessage")
          tailIdx++
        }

        // Named overrides for ANCHOR
        namedTags["dnd"]?.let { enableDnd = parseBoolTag(it, enableDnd) }
        namedTags["dnddelay"]?.toIntOrNull()?.let { dndDelayMinutes = it.coerceIn(0, 25) }
        namedTags["voice"]?.let { isVoiceEnabled = parseBoolTag(it, isVoiceEnabled) }
        namedTags["days"]?.let { dTok ->
          if (slot == 5 && dTok.equals("NONE", ignoreCase = true)) {
            selectedDays = emptySet()
          } else {
            val parsed = parseDaysToken(dTok)
            if (parsed.isEmpty()) {
              diagnostics.add(
                ConsoleLineDiagnostic(
                  lineNumber = lineNum,
                  rawLine = rawLine,
                  isValid = false,
                  errorMessage = "No valid days in '$dTok'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL"
                )
              )
              continue
            }
            selectedDays = parsed
          }
        }
        namedTags["sound"]?.let { isSoundAlertEnabled = parseBoolTag(it, isSoundAlertEnabled) }
        namedTags["vol"]?.toIntOrNull()?.let { voiceVolume = it.coerceIn(0, 100) / 100f }

        val enableHaptic = namedTags["haptic"]?.let { parseBoolTag(it, true) } ?: true
        val notifTitle = namedTags["notiftitle"] ?: ""
        val notifBody = namedTags["notifbody"] ?: ""
        val ringtoneTitle = namedTags["ringtone"] ?: namedTags["ringtonetitle"]
        val ringtoneUri = namedTags["ringtoneuri"]
        val pauseParse = parsePauseTag(namedTags["pause"])
        if (pauseParse.errorMessage != null) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = pauseParse.errorMessage
            )
          )
          continue
        }

        val anchorType = when (slot) {
          1 -> TaskType.ANCHOR_SLEEP
          5 -> TaskType.ANCHOR_ELASTIC
          else -> TaskType.ANCHOR_STANDARD
        }

        val isRegularZero = finalAnchorDur == 0
        val hasTimedFriday = slot == 3 && (friDur ?: finalAnchorDur) > 0
        val effectiveEnableDnd = if (isRegularZero && !hasTimedFriday) false else enableDnd
        val effectiveDndDelay = if (effectiveEnableDnd) dndDelayMinutes.coerceIn(0, 25) else 0
        val effectiveEndVoice = if (isRegularZero) "" else endVoiceMessage
        val effectiveFriEndVoice = if (slot == 3 && friDur == 0) "" else friEndVoiceMessage

        val anchorTask = RoutineTask(
          id = "anchor_slot_$slot",
          title = title,
          type = anchorType,
          slotNumber = slot,
          startTimeMinute = startMinutes ?: 0,
          durationMinutes = finalAnchorDur,
          originalDurationMinutes = if (slot == 5 && finalAnchorDur == 0) 0 else null,
          voiceMessage = message,
          enableDnd = effectiveEnableDnd,
          dndDelayMinutes = effectiveDndDelay,
          enableHaptic = enableHaptic,
          isVoiceEnabled = isVoiceEnabled,
          voiceVolume = voiceVolume,
          isSoundAlertEnabled = isSoundAlertEnabled,
          customNotificationTitle = notifTitle,
          customNotificationBody = notifBody,
          customRingtoneTitle = ringtoneTitle?.takeIf { it.isNotBlank() },
          customRingtoneUri = ringtoneUri?.takeIf { it.isNotBlank() },
          isPausedTodayOnly = pauseParse.isPausedTodayOnly,
          isPausedIndefinitely = pauseParse.isPausedIndefinitely,
          pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
          selectedDays = selectedDays,
          fridayTitle = friTitle,
          fridayStartTimeMinute = friStart,
          fridayDurationMinutes = friDur,
          fridayVoiceMessage = friVoice,
          endVoiceMessage = effectiveEndVoice,
          fridayEndVoiceMessage = effectiveFriEndVoice
        )
        parsedAnchors.add(anchorTask)
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = true,
            parsedTask = anchorTask
          )
        )
        continue
      }

      // -------------------------------------------------------------
      // DIRECTIVE 2: TWIN
      // Syntax: TWIN | TotalPool(m) | P1Title | P1Start(HH:mm) | P1Dur(m) | P1Voice | P2Title | P2Start(HH:mm) | P2Dur(m) | P2Voice | DND(Y/N) | Days | Flex(0-30) | Rest(0-30) | Category | P1Safety | P2Safety | P1VoiceOn(Y/N) | P2VoiceOn(Y/N) | P1Vol(0-100) | P2Vol(0-100) | Sound(Y/N)
      // -------------------------------------------------------------
      if (directive == "TWIN") {
        if (rawTokens.size < 10) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "TWIN requires: TWIN | TotalPool | P1Title | P1Start | P1Dur | P1Voice | P2Title | P2Start | P2Dur | P2Voice"
            )
          )
          continue
        }

        val requestedPool = rawTokens[1].toIntOrNull() ?: 180
        val p1Title = rawTokens[2].ifBlank { "Session 1" }
        val p1Start = RoutineTask.parseTime24(rawTokens[3])
        if (p1Start == null) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Invalid Part 1 start time '${rawTokens[3]}'. Expected HH:mm."
            )
          )
          continue
        }

        val p1Dur = rawTokens[4].toIntOrNull()
        if (p1Dur == null || p1Dur < 1) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Invalid Part 1 duration '${rawTokens[4]}'. Minimum 1m."
            )
          )
          continue
        }

        val p1Voice = rawTokens[5]

        val p2Title = rawTokens[6].ifBlank { "Session 2" }
        val p2Start = RoutineTask.parseTime24(rawTokens[7])
        if (p2Start == null) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Invalid Part 2 start time '${rawTokens[7]}'. Expected HH:mm."
            )
          )
          continue
        }

        val p2Dur = rawTokens[8].toIntOrNull()
        if (p2Dur == null || p2Dur < 1) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Invalid Part 2 duration '${rawTokens[8]}'. Minimum 1m."
            )
          )
          continue
        }

        val p2Voice = rawTokens[9]

        val (twinNamedTags, twinTailTokens) = extractNamedTags(
          if (rawTokens.size > 12) rawTokens.subList(12, rawTokens.size) else emptyList()
        )
        // Also scan tokens 10..11 in case trailing optional positionals were omitted and Key=Value started early
        val earlyTwinTags = mutableMapOf<String, String>()
        if (rawTokens.size > 10 && isKnownNamedTag(rawTokens[10])) {
          val (extra, _) = extractNamedTags(listOf(rawTokens[10]))
          earlyTwinTags.putAll(extra)
        }
        if (rawTokens.size > 11 && isKnownNamedTag(rawTokens[11])) {
          val (extra, _) = extractNamedTags(listOf(rawTokens[11]))
          earlyTwinTags.putAll(extra)
        }
        val mergedTwinTags = earlyTwinTags + twinNamedTags

        val dndToken = if (rawTokens.size > 10 && !isKnownNamedTag(rawTokens[10])) rawTokens[10].uppercase() else "N"
        var enableDnd = dndToken in setOf("Y", "YES", "TRUE", "1")
        mergedTwinTags["dnd"]?.let { enableDnd = parseBoolTag(it, enableDnd) }

        val daysToken = if (rawTokens.size > 11 && !isKnownNamedTag(rawTokens[11])) rawTokens[11].takeIf { it.isNotBlank() } ?: "ALL" else (mergedTwinTags["days"] ?: "ALL")
        val parsedDays = parseDaysToken(daysToken)
        if (parsedDays.isEmpty()) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "No valid days in '$daysToken'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL"
            )
          )
          continue
        }

        val p1EndTimeRes = resolveNamedEndTimeDuration(mergedTwinTags, listOf("p1endtime"), p1Start)
        if (p1EndTimeRes.errorMessage != null) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = p1EndTimeRes.errorMessage
            )
          )
          continue
        }
        val finalP1Dur = p1EndTimeRes.computedDuration ?: p1Dur
        if (finalP1Dur < 1) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Part 1 duration from P1EndTime must be at least 1m."
            )
          )
          continue
        }

        val p2EndTimeRes = resolveNamedEndTimeDuration(mergedTwinTags, listOf("p2endtime"), p2Start)
        if (p2EndTimeRes.errorMessage != null) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = p2EndTimeRes.errorMessage
            )
          )
          continue
        }
        val finalP2Dur = p2EndTimeRes.computedDuration ?: p2Dur
        if (finalP2Dur < 1) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Part 2 duration from P2EndTime must be at least 1m."
            )
          )
          continue
        }

        val namedP1EndVoice = mergedTwinTags["p1endmessage"] ?: mergedTwinTags["endmessage"]
        val namedP2EndVoice = mergedTwinTags["p2endmessage"]

        var flex = twinTailTokens.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 30) ?: 0
        mergedTwinTags["flex"]?.toIntOrNull()?.let { flex = it.coerceIn(0, 30) }
        var rest = twinTailTokens.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 30) ?: 0
        mergedTwinTags["rest"]?.toIntOrNull()?.let { rest = it.coerceIn(0, 30) }
        var category = twinTailTokens.getOrNull(2)?.trim()?.lowercase()?.ifBlank { null } ?: "general"
        mergedTwinTags["category"]?.takeIf { it.isNotBlank() }?.let { category = it.trim().lowercase() }

        val p1SafetyTok = twinTailTokens.getOrNull(3)?.trim()
        val p1Safety = if (p1SafetyTok.isNullOrEmpty()) {
          0
        } else {
          val parsed = p1SafetyTok.toIntOrNull()
          if (parsed == null || parsed < 0 || parsed > finalP1Dur) {
            diagnostics.add(
              ConsoleLineDiagnostic(
                lineNumber = lineNum,
                rawLine = rawLine,
                isValid = false,
                errorMessage = "Part 1 safety floor '$p1SafetyTok' cannot exceed Part 1 duration (${finalP1Dur}m)."
              )
            )
            continue
          }
          parsed
        }

        val p2SafetyTok = twinTailTokens.getOrNull(4)?.trim()
        val p2Safety = if (p2SafetyTok.isNullOrEmpty()) {
          0
        } else {
          val parsed = p2SafetyTok.toIntOrNull()
          if (parsed == null || parsed < 0 || parsed > finalP2Dur) {
            diagnostics.add(
              ConsoleLineDiagnostic(
                lineNumber = lineNum,
                rawLine = rawLine,
                isValid = false,
                errorMessage = "Part 2 safety floor '$p2SafetyTok' cannot exceed Part 2 duration (${finalP2Dur}m)."
              )
            )
            continue
          }
          parsed
        }

        var p1VoiceEnabled = twinTailTokens.getOrNull(5)?.takeIf { it.isNotBlank() }?.uppercase()?.let {
          it in setOf("Y", "YES", "TRUE", "1")
        } ?: true
        (mergedTwinTags["p1voice"] ?: mergedTwinTags["voice"])?.let { p1VoiceEnabled = parseBoolTag(it, p1VoiceEnabled) }
        var p2VoiceEnabled = twinTailTokens.getOrNull(6)?.takeIf { it.isNotBlank() }?.uppercase()?.let {
          it in setOf("Y", "YES", "TRUE", "1")
        } ?: true
        (mergedTwinTags["p2voice"] ?: mergedTwinTags["voice"])?.let { p2VoiceEnabled = parseBoolTag(it, p2VoiceEnabled) }
        var p1Vol = twinTailTokens.getOrNull(7)?.toIntOrNull()?.coerceIn(0, 100)?.div(100f) ?: 1.0f
        (mergedTwinTags["p1vol"] ?: mergedTwinTags["vol"])?.toIntOrNull()?.let { p1Vol = it.coerceIn(0, 100) / 100f }
        var p2Vol = twinTailTokens.getOrNull(8)?.toIntOrNull()?.coerceIn(0, 100)?.div(100f) ?: 1.0f
        (mergedTwinTags["p2vol"] ?: mergedTwinTags["vol"])?.toIntOrNull()?.let { p2Vol = it.coerceIn(0, 100) / 100f }
        var isSoundEnabled = twinTailTokens.getOrNull(9)?.takeIf { it.isNotBlank() }?.uppercase()?.let {
          it in setOf("Y", "YES", "TRUE", "1")
        } ?: true
        mergedTwinTags["sound"]?.let { isSoundEnabled = parseBoolTag(it, isSoundEnabled) }
        var rawDndDelay = twinTailTokens.getOrNull(10)?.trim()?.toIntOrNull()?.coerceIn(0, 25) ?: 0
        mergedTwinTags["dnddelay"]?.toIntOrNull()?.let { rawDndDelay = it.coerceIn(0, 25) }
        val dndDelayMinutes = if (enableDnd) rawDndDelay else 0
        val p1EndVoice = namedP1EndVoice ?: stripNamedMessagePrefix(twinTailTokens.getOrNull(11) ?: "", "P1EndMessage", "EndMessage")
        val p2EndVoice = namedP2EndVoice ?: stripNamedMessagePrefix(twinTailTokens.getOrNull(12) ?: "", "P2EndMessage", "EndMessage")

        val enableHaptic = mergedTwinTags["haptic"]?.let { parseBoolTag(it, true) } ?: true
        val customNotifTitle = mergedTwinTags["notiftitle"]
        val customNotifBody = mergedTwinTags["notifbody"]
        val ringtoneTitle = (mergedTwinTags["ringtone"] ?: mergedTwinTags["ringtonetitle"])?.takeIf { it.isNotBlank() }
        val ringtoneUri = mergedTwinTags["ringtoneuri"]?.takeIf { it.isNotBlank() }
        val pauseParse = parsePauseTag(mergedTwinTags["pause"])
        if (pauseParse.errorMessage != null) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = pauseParse.errorMessage
            )
          )
          continue
        }

        val totalPool = requestedPool.coerceAtLeast((finalP1Dur + finalP2Dur).coerceAtLeast(2))
        val twinId = "fluid_${UUID.randomUUID().toString().take(8)}"

        val part1 = RoutineTask(
          id = "${twinId}_p1",
          title = p1Title,
          type = TaskType.DYNAMIC,
          startTimeMinute = p1Start,
          originalStartTimeMinute = p1Start,
          durationMinutes = finalP1Dur,
          originalDurationMinutes = finalP1Dur,
          voiceMessage = p1Voice,
          endVoiceMessage = p1EndVoice,
          enableDnd = enableDnd,
          dndDelayMinutes = dndDelayMinutes,
          enableHaptic = enableHaptic,
          allowSplitting = false,
          selectedDays = parsedDays,
          isVoiceEnabled = p1VoiceEnabled,
          voiceVolume = p1Vol,
          isSoundAlertEnabled = isSoundEnabled,
          customNotificationTitle = customNotifTitle ?: p1Title,
          customNotificationBody = customNotifBody ?: p1Voice,
          customRingtoneTitle = ringtoneTitle,
          customRingtoneUri = ringtoneUri,
          isPausedTodayOnly = pauseParse.isPausedTodayOnly,
          isPausedIndefinitely = pauseParse.isPausedIndefinitely,
          pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
          isFluidTwin = true,
          fluidTwinId = twinId,
          fluidTwinPart = 1,
          fluidTotalPoolMinutes = totalPool,
          fluidSafetyFloorMinutes = p1Safety,
          toleranceMinutes = flex,
          customFlexibilityMinutes = flex,
          interTaskBufferMinutes = rest,
          category = category,
          createdAtMillis = System.currentTimeMillis()
        )

        val part2 = RoutineTask(
          id = "${twinId}_p2",
          title = p2Title,
          type = TaskType.DYNAMIC,
          startTimeMinute = p2Start,
          originalStartTimeMinute = p2Start,
          durationMinutes = finalP2Dur,
          originalDurationMinutes = finalP2Dur,
          voiceMessage = p2Voice,
          endVoiceMessage = p2EndVoice,
          enableDnd = enableDnd,
          dndDelayMinutes = dndDelayMinutes,
          enableHaptic = enableHaptic,
          allowSplitting = false,
          selectedDays = parsedDays,
          isVoiceEnabled = p2VoiceEnabled,
          voiceVolume = p2Vol,
          isSoundAlertEnabled = isSoundEnabled,
          customNotificationTitle = customNotifTitle ?: p2Title,
          customNotificationBody = customNotifBody ?: p2Voice,
          customRingtoneTitle = ringtoneTitle,
          customRingtoneUri = ringtoneUri,
          isPausedTodayOnly = pauseParse.isPausedTodayOnly,
          isPausedIndefinitely = pauseParse.isPausedIndefinitely,
          pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
          isFluidTwin = true,
          fluidTwinId = twinId,
          fluidTwinPart = 2,
          fluidTotalPoolMinutes = totalPool,
          fluidSafetyFloorMinutes = p2Safety,
          toleranceMinutes = flex,
          customFlexibilityMinutes = flex,
          interTaskBufferMinutes = rest,
          category = category,
          createdAtMillis = System.currentTimeMillis()
        )

        validTasks.add(part1)
        validTasks.add(part2)
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = true,
            parsedTask = part1
          )
        )
        continue
      }

      // -------------------------------------------------------------
      // DIRECTIVE 3: DYNAMIC (or default without prefix)
      // Syntax: Name | Duration(m) | Start(HH:mm) | DND(Y/N) | Days | Voice(Y/N) | Message | Flex(0-30) | Rest(0-30) | Priority(Y/N) | Category
      // -------------------------------------------------------------
      val tokens = if (directive == "DYNAMIC") {
        rawTokens.drop(1)
      } else {
        rawTokens
      }

      if (tokens.size < 3) {
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = false,
            errorMessage = "Requires at least: Name | Duration(m) | Start(HH:mm)"
          )
        )
        continue
      }

      val name = tokens[0]
      if (name.isEmpty()) {
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = false,
            errorMessage = "Task name cannot be empty"
          )
        )
        continue
      }

      val rawDynDurTok = tokens[1].trim()
      val hasDynEndTimeTag = (3 until tokens.size).any { idx ->
        val t = tokens[idx].trim()
        t.startsWith("EndTime=", ignoreCase = true) || t.startsWith("End=", ignoreCase = true)
      }
      var duration = rawDynDurTok.toIntOrNull()
      val isDynAutoDur = rawDynDurTok.equals("auto", ignoreCase = true) || rawDynDurTok == "-"
      if ((duration == null || duration < 0) && !(isDynAutoDur && hasDynEndTimeTag)) {
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = false,
            errorMessage = "Invalid duration '${tokens[1]}'. Must be 0 or positive integer in minutes."
          )
        )
        continue
      }

      val startMinutes = RoutineTask.parseTime24(tokens[2])
      if (startMinutes == null) {
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = false,
            errorMessage = "Invalid time '${tokens[2]}'. Format: HH:mm (e.g. 09:30, 14:15) or 12-hr (02:30 PM)."
          )
        )
        continue
      }

      // Extract named Key=Value tokens starting as early as index 3 (if optional positionals omitted)
      val earlyDynPositional = mutableListOf<String>()
      val earlyDynTagTokens = mutableListOf<String>()
      for (idx in 3 until minOf(7, tokens.size)) {
        if (isKnownNamedTag(tokens[idx])) {
          earlyDynTagTokens.add(tokens[idx])
        } else {
          earlyDynPositional.add(tokens[idx])
        }
      }
      val (earlyDynTags, _) = extractNamedTags(earlyDynTagTokens)
      val (tailDynTags, dynamicTailTokens) = extractNamedTags(
        if (tokens.size > 7) tokens.subList(7, tokens.size) else emptyList()
      )
      val dynNamedTags = earlyDynTags + tailDynTags

      val dndToken = earlyDynPositional.getOrNull(0)?.uppercase() ?: "N"
      var enableDnd = dndToken in setOf("Y", "YES", "TRUE", "1")
      dynNamedTags["dnd"]?.let { enableDnd = parseBoolTag(it, enableDnd) }

      val daysToken = earlyDynPositional.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        ?: dynNamedTags["days"]
        ?: "ALL"
      val parsedDays = parseDaysToken(daysToken)
      if (parsedDays.isEmpty()) {
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = false,
            errorMessage = "No valid days in '$daysToken'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL"
          )
        )
        continue
      }

      // Voice Enabled & Custom Message
      var isVoiceEnabled = true
      var customMessage = "$name starting now."

      if (earlyDynPositional.size >= 4) {
        val voiceToken = earlyDynPositional[2].uppercase()
        isVoiceEnabled = voiceToken in setOf("Y", "YES", "TRUE", "1")
        customMessage = earlyDynPositional[3]
      } else if (earlyDynPositional.size == 3) {
        val t5Upper = earlyDynPositional[2].uppercase()
        if (t5Upper in setOf("Y", "N", "YES", "NO", "TRUE", "FALSE", "1", "0")) {
          isVoiceEnabled = t5Upper in setOf("Y", "YES", "TRUE", "1")
        } else {
          isVoiceEnabled = true
          customMessage = earlyDynPositional[2]
        }
      }
      dynNamedTags["voice"]?.let { isVoiceEnabled = parseBoolTag(it, isVoiceEnabled) }

      val dynEndTimeRes = resolveNamedEndTimeDuration(dynNamedTags, listOf("endtime", "end"), startMinutes)
      if (dynEndTimeRes.errorMessage != null) {
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = false,
            errorMessage = dynEndTimeRes.errorMessage
          )
        )
        continue
      }
      if (dynEndTimeRes.computedDuration != null) {
        duration = dynEndTimeRes.computedDuration
      }
      val resolvedDuration = duration ?: 0

      var autoDeleteEnabled = false
      var autoDeleteDays = 7
      dynNamedTags["autodelete"]?.let { rawDays ->
        val parsedDelDays = rawDays.toIntOrNull()
        if (parsedDelDays == null || parsedDelDays < 1) {
          diagnostics.add(
            ConsoleLineDiagnostic(
              lineNumber = lineNum,
              rawLine = rawLine,
              isValid = false,
              errorMessage = "Invalid AutoDelete value '$rawDays'. Expected AutoDelete=<1..365>."
            )
          )
          continue
        }
        autoDeleteEnabled = true
        autoDeleteDays = parsedDelDays.coerceIn(1, 365)
      }
      val namedEndVoice = dynNamedTags["endmessage"]

      // Flexibility (toleranceMinutes) & Rest Buffer (interTaskBufferMinutes) — reject legacy Y Fluid Twin trap
      var tolerance = 0
      var restBuffer = 0
      if (dynamicTailTokens.isNotEmpty()) {
        val t7 = dynamicTailTokens[0].trim()
        if (t7.isNotEmpty()) {
          val parsedFlex = t7.toIntOrNull()
          if (parsedFlex == null) {
            diagnostics.add(
              ConsoleLineDiagnostic(
                lineNumber = lineNum,
                rawLine = rawLine,
                isValid = false,
                errorMessage = "Invalid flexibility '$t7'. Expected 0–30 minutes (use TWIN for Fluid Twins)"
              )
            )
            continue
          }
          tolerance = parsedFlex.coerceIn(0, 30)
        }
        if (dynamicTailTokens.size > 1) {
          val rTok = dynamicTailTokens[1].trim()
          if (rTok.isNotEmpty()) {
            restBuffer = rTok.toIntOrNull()?.coerceIn(0, 30) ?: 0
          }
        }
      }
      dynNamedTags["flex"]?.toIntOrNull()?.let { tolerance = it.coerceIn(0, 30) }
      dynNamedTags["rest"]?.toIntOrNull()?.let { restBuffer = it.coerceIn(0, 30) }

      var isHighPriority = false
      var parsedCategory = "general"
      var parsedVoiceVolume = 1.0f
      var parsedSoundEnabled = true
      var parsedDndDelayMinutes = 0
      var parsedEndVoiceMessage = namedEndVoice ?: ""
      if (dynamicTailTokens.size > 2) {
        val prioToken = dynamicTailTokens[2].uppercase()
        isHighPriority = prioToken in setOf("Y", "YES", "TRUE", "1")
      }
      dynNamedTags["priority"]?.let { isHighPriority = parseBoolTag(it, isHighPriority) }
      if (dynamicTailTokens.size > 3) {
        parsedCategory = dynamicTailTokens[3].trim().lowercase().ifBlank { "general" }
      }
      dynNamedTags["category"]?.takeIf { it.isNotBlank() }?.let { parsedCategory = it.trim().lowercase() }
      if (dynamicTailTokens.size > 4) {
        val volInt = dynamicTailTokens[4].trim().toIntOrNull()
        if (volInt != null) {
          parsedVoiceVolume = volInt.coerceIn(0, 100) / 100f
        }
      }
      dynNamedTags["vol"]?.toIntOrNull()?.let { parsedVoiceVolume = it.coerceIn(0, 100) / 100f }
      if (dynamicTailTokens.size > 5) {
        val soundTok = dynamicTailTokens[5].trim().uppercase()
        if (soundTok.isNotBlank()) {
          parsedSoundEnabled = soundTok in setOf("Y", "YES", "TRUE", "1")
        }
      }
      dynNamedTags["sound"]?.let { parsedSoundEnabled = parseBoolTag(it, parsedSoundEnabled) }
      if (dynamicTailTokens.size > 6) {
        val delayInt = dynamicTailTokens[6].trim().toIntOrNull()
        if (delayInt != null) {
          parsedDndDelayMinutes = if (enableDnd) delayInt.coerceIn(0, 25) else 0
        }
      }
      dynNamedTags["dnddelay"]?.toIntOrNull()?.let {
        parsedDndDelayMinutes = if (enableDnd) it.coerceIn(0, 25) else 0
      }
      if (namedEndVoice == null && dynamicTailTokens.size > 7) {
        parsedEndVoiceMessage = stripNamedMessagePrefix(dynamicTailTokens[7], "EndMessage")
      }

      val enableHaptic = dynNamedTags["haptic"]?.let { parseBoolTag(it, true) } ?: true
      val notifTitle = dynNamedTags["notiftitle"] ?: name
      val notifBody = dynNamedTags["notifbody"] ?: customMessage
      val ringtoneTitle = (dynNamedTags["ringtone"] ?: dynNamedTags["ringtonetitle"])?.takeIf { it.isNotBlank() }
      val ringtoneUri = dynNamedTags["ringtoneuri"]?.takeIf { it.isNotBlank() }
      val pauseParse = parsePauseTag(dynNamedTags["pause"])
      if (pauseParse.errorMessage != null) {
        diagnostics.add(
          ConsoleLineDiagnostic(
            lineNumber = lineNum,
            rawLine = rawLine,
            isValid = false,
            errorMessage = pauseParse.errorMessage
          )
        )
        continue
      }

      val isZeroDuration = resolvedDuration == 0
      val finalEnableDnd = if (isZeroDuration) false else enableDnd
      val finalDndDelay = if (isZeroDuration || !finalEnableDnd) 0 else parsedDndDelayMinutes
      val finalTolerance = if (isZeroDuration) 0 else tolerance
      val finalRestBuffer = if (isZeroDuration) 0 else restBuffer
      val finalEndVoice = if (isZeroDuration) "" else parsedEndVoiceMessage
      val finalAutoDeleteEnabled = isZeroDuration && autoDeleteEnabled
      val finalAutoDeleteDays = if (finalAutoDeleteEnabled) autoDeleteDays.coerceIn(1, 365) else 7
      val finalAutoDeleteExpiresAt = if (finalAutoDeleteEnabled) {
        RoutineTask.computeAutoDeleteExpiryMillis(finalAutoDeleteDays)
      } else {
        null
      }

      val task = RoutineTask(
        id = "dynamic_${UUID.randomUUID().toString().take(8)}",
        title = name,
        type = TaskType.DYNAMIC,
        startTimeMinute = startMinutes,
        originalStartTimeMinute = startMinutes,
        durationMinutes = resolvedDuration,
        originalDurationMinutes = resolvedDuration,
        voiceMessage = customMessage,
        endVoiceMessage = finalEndVoice,
        enableDnd = finalEnableDnd,
        dndDelayMinutes = finalDndDelay,
        enableHaptic = enableHaptic,
        allowSplitting = true,
        isHighPriority = isHighPriority,
        selectedDays = parsedDays,
        isVoiceEnabled = isVoiceEnabled,
        voiceVolume = parsedVoiceVolume,
        isSoundAlertEnabled = parsedSoundEnabled,
        customNotificationTitle = notifTitle,
        customNotificationBody = notifBody,
        customRingtoneUri = ringtoneUri,
        customRingtoneTitle = ringtoneTitle,
        isPausedTodayOnly = pauseParse.isPausedTodayOnly,
        isPausedIndefinitely = pauseParse.isPausedIndefinitely,
        pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
        toleranceMinutes = finalTolerance,
        customFlexibilityMinutes = finalTolerance,
        interTaskBufferMinutes = finalRestBuffer,
        category = parsedCategory,
        isAutoDeleteEnabled = finalAutoDeleteEnabled,
        autoDeleteDays = finalAutoDeleteDays,
        autoDeleteExpiresAtMillis = finalAutoDeleteExpiresAt,
        createdAtMillis = System.currentTimeMillis()
      )

      validTasks.add(task)
      diagnostics.add(
        ConsoleLineDiagnostic(
          lineNumber = lineNum,
          rawLine = rawLine,
          isValid = true,
          parsedTask = task
        )
      )
    }

    val errors = diagnostics.count { !it.isValid }
    return ConsoleParseResult(
      diagnostics = diagnostics,
      validTasks = validTasks,
      parsedAnchors = parsedAnchors,
      backupSleepMinutes = sleepMinutes,
      backupBufferMinutes = bufferMinutes,
      errorCount = errors,
      successCount = validTasks.size + parsedAnchors.size
    )
  }

  private fun parseDaysToken(token: String): Set<RoutineDay> {
    val upper = token.uppercase().trim()
    if (upper == "ALL" || upper == "DAILY" || upper == "*") {
      return RoutineDay.allDays()
    }
    if (upper == "WEEKDAYS") {
      return setOf(
        RoutineDay.MONDAY,
        RoutineDay.TUESDAY,
        RoutineDay.WEDNESDAY,
        RoutineDay.THURSDAY,
        RoutineDay.FRIDAY
      )
    }
    if (upper == "WEEKENDS") {
      return setOf(RoutineDay.SATURDAY, RoutineDay.SUNDAY)
    }

    val dayStrings = token.split(",").map { it.trim() }
    val result = mutableSetOf<RoutineDay>()
    for (ds in dayStrings) {
      val matched = RoutineDay.fromString(ds)
      if (matched != null) {
        result.add(matched)
      }
    }
    return result
  }

  /**
   * Evaluates the directive and pipe '|' delimiters in the active typing line
   * and generates a context-aware inline syntax ghost prediction recommendation.
   */
  fun getSyntaxPrediction(currentLine: String): String? {
    val trimmed = currentLine.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
      return null
    }

    val upper = trimmed.uppercase()
    val pipeCount = currentLine.count { it == '|' }
    val endsWithPipe = currentLine.trimEnd().endsWith("|")

    // ANCHOR branch
    if (upper.startsWith("ANCHOR")) {
      return when (pipeCount) {
        0 -> " | 2 | Morning Routine | 05:00 | 30 | Y | 0 | Y | Morning time"
        1 -> if (endsWithPipe) " 2 | Morning Routine | 05:00 | 30 | Y | 0 | Y | Morning time" else " | Morning Routine | 05:00 | 30 | Y | 0 | Y | Morning time"
        2 -> if (endsWithPipe) " Morning Routine | 05:00 | 30 | Y | 0 | Y | Morning time" else " | 05:00 | 30 | Y | 0 | Y | Morning time"
        3 -> if (endsWithPipe) " 05:00 | 30 | Y | 0 | Y | Morning time" else " | 30 | Y | 0 | Y | Morning time"
        4 -> if (endsWithPipe) " 30 | Y | 0 | Y | Morning time" else " | Y | 0 | Y | Morning time"
        5 -> if (endsWithPipe) " Y | 0 | Y | Morning time" else " | 0 | Y | Morning time"
        6 -> if (endsWithPipe) " 0 | Y | Morning time" else " | Y | Morning time"
        7 -> if (endsWithPipe) " Y | Morning time" else " | Morning time"
        8 -> if (endsWithPipe) " Morning time starting now" else null
        else -> null
      }
    }

    // TWIN branch
    if (upper.startsWith("TWIN")) {
      return when (pipeCount) {
        0 -> " | 180 | Morning Focus | 09:00 | 90 | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL"
        1 -> if (endsWithPipe) " 180 | Morning Focus | 09:00 | 90 | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL" else " | Morning Focus | 09:00 | 90 | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL"
        2 -> if (endsWithPipe) " Morning Focus | 09:00 | 90 | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL" else " | 09:00 | 90 | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL"
        3 -> if (endsWithPipe) " 09:00 | 90 | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL" else " | 90 | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL"
        4 -> if (endsWithPipe) " 90 | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL" else " | Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL"
        5 -> if (endsWithPipe) " Sprint 1 | Review | 14:00 | 90 | Sprint 2 | Y | ALL" else " | Review | 14:00 | 90 | Sprint 2 | Y | ALL"
        6 -> if (endsWithPipe) " Review | 14:00 | 90 | Sprint 2 | Y | ALL" else " | 14:00 | 90 | Sprint 2 | Y | ALL"
        7 -> if (endsWithPipe) " 14:00 | 90 | Sprint 2 | Y | ALL" else " | 90 | Sprint 2 | Y | ALL"
        8 -> if (endsWithPipe) " 90 | Sprint 2 | Y | ALL" else " | Sprint 2 | Y | ALL"
        9 -> if (endsWithPipe) " Sprint 2 | Y | ALL" else " | Y | ALL"
        10 -> if (endsWithPipe) " Y | ALL" else " | ALL"
        11 -> if (endsWithPipe) " ALL" else null
        else -> null
      }
    }

    // Standard DYNAMIC branch
    val endsWithSpace = currentLine.endsWith(" ")
    return when (pipeCount) {
      0 -> " | 45 | 10:00 | N | ALL | Y | Focus session | 15 | 5 | N | work"
      1 -> if (endsWithPipe) " 45 | 10:00 | N | ALL | Y | Focus session | 15 | 5 | N | work"
           else if (endsWithSpace) "| 10:00 | N | ALL | Y | Focus session | 15 | 5 | N | work"
           else " | 10:00 | N | ALL | Y | Focus session | 15 | 5 | N | work"
      2 -> if (endsWithPipe) " 10:00 | N | ALL | Y | Focus session | 15 | 5 | N | work"
           else if (endsWithSpace) "| N | ALL | Y | Focus session | 15 | 5 | N | work"
           else " | N | ALL | Y | Focus session | 15 | 5 | N | work"
      3 -> if (endsWithPipe) " N | ALL | Y | Focus session | 15 | 5 | N | work"
           else if (endsWithSpace) "| ALL | Y | Focus session | 15 | 5 | N | work"
           else " | ALL | Y | Focus session | 15 | 5 | N | work"
      4 -> if (endsWithPipe) " ALL | Y | Focus session | 15 | 5 | N | work"
           else if (endsWithSpace) "| Y | Focus session | 15 | 5 | N | work"
           else " | Y | Focus session | 15 | 5 | N | work"
      5 -> if (endsWithPipe) " Y | Focus session | 15 | 5 | N | work"
           else if (endsWithSpace) "| Focus session | 15 | 5 | N | work"
           else " | Focus session | 15 | 5 | N | work"
      6 -> if (endsWithPipe) " Focus session | 15 | 5 | N | work"
           else if (endsWithSpace) "| 15 | 5 | N | work"
           else " | 15 | 5 | N | work"
      7 -> if (endsWithPipe) " 15 | 5 | N | work"
           else if (endsWithSpace) "| 5 | N | work"
           else " | 5 | N | work"
      8 -> if (endsWithPipe) " 5 | N | work"
           else if (endsWithSpace) "| N | work"
           else " | N | work"
      9 -> if (endsWithPipe) " N | work"
           else if (endsWithSpace) "| work"
           else " | work"
      10 -> if (endsWithPipe) " work" else null
      else -> null
    }
  }

  fun generateRoutineScript(
    anchors: List<RoutineTask>,
    dynamicTasks: List<RoutineTask>,
    sleepMinutes: Int,
    bufferMinutes: Int
  ): String {
    val sb = StringBuilder()

    val sortedAnchors = anchors.sortedBy { it.slotNumber ?: 0 }
    for (anchor in sortedAnchors) {
      val slot = anchor.slotNumber ?: continue
      val title = anchor.title
      val timeStr = RoutineTask.formatTime24(anchor.startTimeMinute)
      val duration = anchor.durationMinutes
      val dndStr = if (anchor.enableDnd) "Y" else "N"
      val delay = anchor.dndDelayMinutes
      val voiceStr = if (anchor.isVoiceEnabled) "Y" else "N"
      val voiceMsg = anchor.voiceMessage
      val daysStr = formatDaysToken(anchor.selectedDays)
      val soundStr = if (anchor.isSoundAlertEnabled) "Y" else "N"
      val volPct = (anchor.voiceVolume.coerceIn(0f, 1f) * 100).toInt()

      var line = "ANCHOR | $slot | $title | $timeStr | $duration | $dndStr | $delay | $voiceStr | $voiceMsg"

      if (slot == 3 && (anchor.fridayTitle != null || anchor.fridayStartTimeMinute != null || anchor.fridayDurationMinutes != null || anchor.fridayVoiceMessage != null || anchor.fridayEndVoiceMessage != null)) {
        val friTitle = anchor.fridayTitle?.ifBlank { null } ?: "Jumu'ah"
        val friStart = RoutineTask.formatTime24(anchor.fridayStartTimeMinute ?: 750)
        val friDur = anchor.fridayDurationMinutes ?: 120
        val friVoice = anchor.fridayVoiceMessage ?: ""
        line += " | $friTitle | $friStart | $friDur | $friVoice"
      }
      line += " | $daysStr | $soundStr | $volPct"
      val hasFriEnd = slot == 3 && !anchor.fridayEndVoiceMessage.isNullOrEmpty()
      if (anchor.endVoiceMessage.isNotEmpty() || hasFriEnd) {
        line += " | ${anchor.endVoiceMessage}"
        if (hasFriEnd) {
          line += " | ${anchor.fridayEndVoiceMessage}"
        }
      }
      line += formatOptionalTaskTags(
        task = anchor,
        defaultNotifTitle = "",
        defaultNotifBody = ""
      )
      sb.appendLine(line)
    }

    val activeDynamics = dynamicTasks.filter { !it.isDeleted }
    if (activeDynamics.isNotEmpty()) {
      val exportedTwinIds = mutableSetOf<String>()

      for (task in activeDynamics) {
        if (task.isFluidTwin && !task.fluidTwinId.isNullOrBlank()) {
          val twinId = task.fluidTwinId
          if (twinId in exportedTwinIds) continue
          val pair = activeDynamics.filter { it.fluidTwinId == twinId }
          val p1 = pair.firstOrNull { it.fluidTwinPart == 1 } ?: pair.getOrNull(0)
          val p2 = pair.firstOrNull { it.fluidTwinPart == 2 && it.id != p1?.id } ?: pair.firstOrNull { it.id != p1?.id }
          if (p1 != null && p2 != null) {
            exportedTwinIds.add(twinId)
            val p1BirthDur = p1.originalDurationMinutes ?: p1.durationMinutes
            val p2BirthDur = p2.originalDurationMinutes ?: p2.durationMinutes
            val pool = p1.fluidTotalPoolMinutes ?: (p1BirthDur + p2BirthDur)
            val p1Start = RoutineTask.formatTime24(p1.originalStartTimeMinute ?: p1.startTimeMinute)
            val p2Start = RoutineTask.formatTime24(p2.originalStartTimeMinute ?: p2.startTimeMinute)
            val p1VoiceMsg = p1.voiceMessage
            val p2VoiceMsg = p2.voiceMessage
            val dndStr = if (p1.enableDnd) "Y" else "N"
            val daysStr = formatDaysToken(p1.selectedDays)
            val flex = maxOf(p1.toleranceMinutes, p1.customFlexibilityMinutes).coerceIn(0, 30)
            val rest = p1.interTaskBufferMinutes.coerceIn(0, 30)
            val cat = p1.category?.trim()?.lowercase()?.ifBlank { null } ?: "general"
            val p1Safety = p1.fluidSafetyFloorMinutes.coerceIn(0, p1BirthDur)
            val p2Safety = p2.fluidSafetyFloorMinutes.coerceIn(0, p2BirthDur)
            val p1VoiceStr = if (p1.isVoiceEnabled) "Y" else "N"
            val p2VoiceStr = if (p2.isVoiceEnabled) "Y" else "N"
            val p1VolPct = (p1.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
            val p2VolPct = (p2.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
            val soundStr = if (p1.isSoundAlertEnabled) "Y" else "N"
            val dndDelay = if (p1.enableDnd) p1.dndDelayMinutes.coerceIn(0, 25) else 0
            val p1End = p1.endVoiceMessage
            val p2End = p2.endVoiceMessage
            val endSuffix = if (p1End.isNotEmpty() || p2End.isNotEmpty()) " | $p1End | $p2End" else ""
            val tagSuffix = formatOptionalTaskTags(
              task = p1,
              defaultNotifTitle = p1.title,
              defaultNotifBody = p1.voiceMessage
            )

            sb.appendLine(
              "TWIN | $pool | ${p1.title} | $p1Start | $p1BirthDur | $p1VoiceMsg | " +
                "${p2.title} | $p2Start | $p2BirthDur | $p2VoiceMsg | " +
                "$dndStr | $daysStr | $flex | $rest | $cat | $p1Safety | $p2Safety | $p1VoiceStr | $p2VoiceStr | $p1VolPct | $p2VolPct | $soundStr | $dndDelay$endSuffix$tagSuffix"
            )
            continue
          }
        }

        val title = task.title
        val duration = task.originalDurationMinutes ?: task.durationMinutes
        val timeStr = RoutineTask.formatTime24(task.originalStartTimeMinute ?: task.startTimeMinute)
        val dndStr = if (task.enableDnd) "Y" else "N"
        val daysStr = formatDaysToken(task.selectedDays)
        val voiceStr = if (task.isVoiceEnabled) "Y" else "N"
        val voiceMsg = task.voiceMessage
        val flex = if (duration <= 0) 0 else task.toleranceMinutes.coerceAtLeast(task.customFlexibilityMinutes)
        val rest = if (duration <= 0) 0 else task.interTaskBufferMinutes
        val prioStr = if (task.isHighPriority) "Y" else "N"
        val cat = task.category?.trim()?.lowercase()?.ifBlank { null } ?: "general"
        val volPct = (task.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
        val soundStr = if (task.isSoundAlertEnabled) "Y" else "N"
        val dndDelay = if (duration > 0 && task.enableDnd) task.dndDelayMinutes.coerceIn(0, 25) else 0
        val endSuffix = if (duration > 0 && task.endVoiceMessage.isNotEmpty()) " | ${task.endVoiceMessage}" else ""
        val autoDeleteSuffix = if (duration <= 0 && task.isAutoDeleteEnabled) {
          " | AutoDelete=${task.autoDeleteDays.coerceIn(1, 365)}"
        } else {
          ""
        }
        val tagSuffix = formatOptionalTaskTags(
          task = task,
          defaultNotifTitle = task.title,
          defaultNotifBody = task.voiceMessage
        )

        sb.appendLine("$title | $duration | $timeStr | $dndStr | $daysStr | $voiceStr | $voiceMsg | $flex | $rest | $prioStr | $cat | $volPct | $soundStr | $dndDelay$endSuffix$autoDeleteSuffix$tagSuffix")
      }
    }

    return sb.toString().trimEnd()
  }

  private val KNOWN_NAMED_TAG_KEYS = setOf(
    "endtime", "end", "p1endtime", "p2endtime", "friendtime",
    "haptic", "notiftitle", "notifbody",
    "ringtonetitle", "ringtoneuri", "ringtone",
    "pause", "dnddelay", "flex", "rest", "priority", "category",
    "vol", "p1vol", "p2vol", "sound", "dnd", "days",
    "voice", "p1voice", "p2voice", "autodelete",
    "endmessage", "friendmessage", "p1endmessage", "p2endmessage"
  )

  private fun isKnownNamedTag(rawToken: String): Boolean {
    val eqIdx = rawToken.indexOf('=')
    if (eqIdx <= 0) return false
    val key = rawToken.substring(0, eqIdx).trim().lowercase()
    return key in KNOWN_NAMED_TAG_KEYS
  }

  private fun extractNamedTags(tokens: List<String>): Pair<Map<String, String>, List<String>> {
    val tags = linkedMapOf<String, String>()
    val positional = mutableListOf<String>()
    for (tok in tokens) {
      val trimmed = tok.trim()
      val eqIdx = trimmed.indexOf('=')
      if (eqIdx > 0) {
        val key = trimmed.substring(0, eqIdx).trim().lowercase()
        if (key in KNOWN_NAMED_TAG_KEYS) {
          tags[key] = trimmed.substring(eqIdx + 1).trim()
          continue
        }
      }
      positional.add(tok)
    }
    return tags to positional
  }

  private data class EndTimeResolution(
    val computedDuration: Int? = null,
    val errorMessage: String? = null
  )

  private fun resolveNamedEndTimeDuration(
    tags: Map<String, String>,
    keys: List<String>,
    startMinutes: Int
  ): EndTimeResolution {
    for (key in keys) {
      val raw = tags[key] ?: continue
      val endMin = RoutineTask.parseTime24(raw)
        ?: return EndTimeResolution(errorMessage = "Invalid ${key} '$raw'. Expected HH:mm.")
      val dur = ((endMin - startMinutes) + 1440) % 1440
      return EndTimeResolution(computedDuration = dur)
    }
    return EndTimeResolution()
  }

  private data class PauseTagResolution(
    val isPausedTodayOnly: Boolean = false,
    val isPausedIndefinitely: Boolean = false,
    val pausedUntilDateMillis: Long? = null,
    val errorMessage: String? = null
  )

  private fun parsePauseTag(rawPause: String?): PauseTagResolution {
    if (rawPause.isNullOrBlank()) return PauseTagResolution()
    val norm = rawPause.trim()
    val upper = norm.uppercase()
    return when {
      upper == "N" || upper == "NONE" || upper == "NO" || upper == "FALSE" || upper == "0" ->
        PauseTagResolution()
      upper == "TODAY" -> {
        val endOfToday = java.util.Calendar.getInstance().apply {
          set(java.util.Calendar.HOUR_OF_DAY, 23)
          set(java.util.Calendar.MINUTE, 59)
          set(java.util.Calendar.SECOND, 59)
          set(java.util.Calendar.MILLISECOND, 999)
        }.timeInMillis
        PauseTagResolution(isPausedTodayOnly = true, pausedUntilDateMillis = endOfToday)
      }
      upper == "INDEF" || upper == "INDEFINITE" || upper == "INDEFINITELY" ->
        PauseTagResolution(isPausedIndefinitely = true)
      upper.startsWith("UNTIL:") -> {
        val msStr = norm.substringAfter(":").trim()
        val ms = msStr.toLongOrNull()
        if (ms == null || ms <= 0L) {
          PauseTagResolution(errorMessage = "Invalid Pause '$rawPause'. Expected TODAY, INDEF, UNTIL:<epochMillis>, or N.")
        } else {
          PauseTagResolution(pausedUntilDateMillis = ms)
        }
      }
      else ->
        PauseTagResolution(errorMessage = "Invalid Pause '$rawPause'. Expected TODAY, INDEF, UNTIL:<epochMillis>, or N.")
    }
  }

  private fun parseBoolTag(raw: String, fallback: Boolean): Boolean {
    val upper = raw.trim().uppercase()
    return when (upper) {
      "Y", "YES", "TRUE", "1" -> true
      "N", "NO", "FALSE", "0" -> false
      else -> fallback
    }
  }

  private fun formatOptionalTaskTags(
    task: RoutineTask,
    defaultNotifTitle: String,
    defaultNotifBody: String
  ): String {
    val parts = mutableListOf<String>()
    if (!task.enableHaptic) {
      parts.add("Haptic=N")
    }
    if (!task.customRingtoneUri.isNullOrBlank()) {
      parts.add("RingtoneUri=${task.customRingtoneUri}")
    }
    if (!task.customRingtoneTitle.isNullOrBlank()) {
      parts.add("RingtoneTitle=${task.customRingtoneTitle}")
    }
    if (task.customNotificationTitle.isNotBlank() && task.customNotificationTitle != defaultNotifTitle) {
      parts.add("NotifTitle=${task.customNotificationTitle}")
    }
    if (task.customNotificationBody.isNotBlank() && task.customNotificationBody != defaultNotifBody) {
      parts.add("NotifBody=${task.customNotificationBody}")
    }
    val nowMs = System.currentTimeMillis()
    if (task.isPausedIndefinitely) {
      parts.add("Pause=INDEF")
    } else if (task.isPausedTodayOnly) {
      parts.add("Pause=TODAY")
    } else if (task.pausedUntilDateMillis != null && task.pausedUntilDateMillis > nowMs) {
      parts.add("Pause=UNTIL:${task.pausedUntilDateMillis}")
    }
    return if (parts.isEmpty()) "" else " | " + parts.joinToString(" | ")
  }

  private fun stripNamedMessagePrefix(raw: String, vararg prefixes: String): String {
    val trimmed = raw.trim()
    for (prefix in prefixes) {
      val needle = "$prefix="
      if (trimmed.startsWith(needle, ignoreCase = true)) {
        return trimmed.substring(needle.length).trim()
      }
    }
    return raw
  }

  private fun formatDaysToken(days: Set<RoutineDay>): String {
    return when {
      days.isEmpty() -> "NONE"
      days.size == 7 -> "All"
      else -> days.sortedBy { it.ordinal }.joinToString(",") { it.shortName }
    }
  }
}
