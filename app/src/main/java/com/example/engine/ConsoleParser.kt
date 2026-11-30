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

  // Sample template showcasing user's precision circadian routine in concise v2.4 syntax
  val SAMPLE_SNIPPET = """
ANCHOR | 1 | রাতের ঘুম | 23:00 | 6.00 | শুভ রাত্রি। | DND=0
ANCHOR | 2 | ফজরের সালাত | 05:40 | 20 | ফজরের সালাতের সময়। | DND=5
ANCHOR | 3 | জোহরের সালাত | 13:25 | 25 | জোহরের সালাতের সময়। | DND=5 | FriTitle=জুমার সালাত | FriStart=12:30 | FriDur=2.00 | FriVoice=জুমার সালাতের সময়।
ANCHOR | 4 | আসরের সালাত | 16:15 | 15 | আসরের সালাতের সময়। | DND=5
ANCHOR | 5 | ফ্রি টাইম | 16:30 | 45 | বিকেলের ফ্রি টাইম।
ANCHOR | 6 | মাগরিবের সালাত | 17:25 | 20 | মাগরিবের সালাতের সময়। | DND=5
ANCHOR | 7 | এশার সালাত | 19:45 | 25 | এশার সালাতের সময়। | DND=5
ঘুম থেকে ওঠা | general | 05:00 | 25 | ঘুম থেকে ওঠার সময়। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=5
ফজর প্রস্তুতি | general | 05:25 | 15 | ফজরের প্রস্তুতি নিন। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=5
শরীরচর্চা | training | 06:05 | 40 | শরীরচর্চা শুরু করুন। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=10 | Rest=5
সকালের নাস্তা ও প্রস্তুতি | eating | 06:50 | 45 | সকালের নাস্তা সেরে নিন। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=10 | Rest=5
কোর ফোকাস ব্লক ১ | P1 | work | 07:45 | 2.30 | প্রথম ফোকাস সেশন শুরু। | Sat,Sun,Mon,Tue,Wed,Thu | DND=0 | Flex=15 | Rest=5
হালকা রিফ্রেশমেন্ট | break | 10:20 | 20 | কিছুটা বিশ্রাম নিন। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=5 | Rest=5
কোর ফোকাস ব্লক ২ | P1 | work | 10:45 | 2.40 | দ্বিতীয় ফোকাস সেশন শুরু। | Sat,Sun,Mon,Tue,Wed,Thu | DND=0 | Flex=15
দুপুরের খাবার ও বিশ্রাম | eating | 13:55 | 1.00 | খাবার ও কাইলুলাহ বিশ্রাম। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=15 | Rest=5
বিকেলের স্টাডি ও স্কিল | studying | 15:00 | 1.15 | স্কিল প্র্যাকটিস ও পড়াশোনা। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=10
সন্ধ্যার কোডিং ও প্রজেক্ট | P1 | work | 17:50 | 1.55 | সন্ধ্যার কোডিং ও প্রজেক্ট কাজ। | Sat,Sun,Mon,Tue,Wed,Thu | DND=0 | Flex=15
রাতের খাবার ও পরিবার | family | 20:15 | 50 | রাতের খাবার ও পারিবারিক সময়। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=10 | Rest=5
দিনের পর্যালোচনা ও পরিকল্পনা | goals | 21:10 | 45 | সারাদিনের পর্যালোচনা। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=10 | Rest=5
ঘুমের প্রস্তুতি | sleep | 22:00 | 1.00 | স্ক্রিন বন্ধ করে ঘুমের প্রস্তুতি। | Sat,Sun,Mon,Tue,Wed,Thu | Flex=15
ঘুম থেকে ওঠা | general | 05:00 | 25 | ঘুম থেকে ওঠার সময়। | Fri | Flex=5
ফজর প্রস্তুতি | general | 05:25 | 15 | ফজরের প্রস্তুতি নিন। | Fri | Flex=5
সূরা কাহাফ তিলাওয়াত ও জিকির | reading | 06:05 | 1.00 | সূরা কাহাফ ও জিকির তিলাওয়াত। | Fri | Flex=10 | Rest=5
সকালের নাস্তা ও বিশ্রাম | eating | 07:15 | 1.00 | সকালের নাস্তা ও বিশ্রাম। | Fri | Flex=15 | Rest=5
ব্যক্তিগত প্রজেক্ট ও গবেষণা | P1 | studying | 08:30 | 2.00 | ব্যক্তিগত প্রজেক্ট ও গবেষণা কাজ। | Fri | DND=0 | Flex=15 | Rest=5
জুমার প্রস্তুতি ও গোসল | general | 11:15 | 1.00 | জুমার সালাতের প্রস্তুতি ও গোসল। | Fri | Flex=10 | Rest=5
জুমার দুপুরের খাবার ও বিশ্রাম | eating | 14:35 | 1.00 | জুমার দুপুরের খাবার ও বিশ্রাম। | Fri | Flex=10 | Rest=5
পারিবারিক আলোচনা ও বই পড়া | family | 15:40 | 35 | পারিবারিক আলোচনা ও বই পড়া। | Fri | Flex=5
সাপ্তাহিক পর্যালোচনা ও পরিকল্পনা | P1 | goals | 17:50 | 1.55 | সাপ্তাহিক পর্যালোচনা ও পরিকল্পনা। | Fri | Flex=15
রাতের খাবার ও আড্ডা | family | 20:15 | 50 | রাতের খাবার ও পারিবারিক সময়। | Fri | Flex=10 | Rest=5
পরবর্তী সপ্তাহের প্রস্তুতি ও বই | reading | 21:10 | 50 | বই পড়া ও প্রস্তুতি। | Fri | Flex=10 | Rest=5
ঘুমের প্রস্তুতি | sleep | 22:05 | 55 | ঘুমের প্রস্তুতি নিন। | Fri | Flex=10
  """.trimIndent()

  private sealed interface DurationParse {
    data class Valid(val minutes: Int) : DurationParse
    data object Auto : DurationParse
    data class InvalidDot(val raw: String) : DurationParse
    data class Invalid(val raw: String) : DurationParse
  }

  private val DOT_NUMBER_REGEX = Regex("^-?\\d*\\.\\d*$")
  private val VALID_DOT_DURATION_REGEX = Regex("^(\\d+)\\.(\\d{2})$")
  private val HM_REGEX = Regex("^(\\d+)\\s*h\\s*(?:(\\d+)\\s*m)?$", RegexOption.IGNORE_CASE)
  private val M_ONLY_REGEX = Regex("^(\\d+)\\s*m$", RegexOption.IGNORE_CASE)
  private val INT_ONLY_REGEX = Regex("^\\d+$")

  fun parseFlexibleTime(input: String): Int? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null

    // Delegate HH:mm and H:mm (with optional AM/PM) or single-hour with AM/PM
    val upper = trimmed.uppercase()
    val hasAm = upper.endsWith("AM")
    val hasPm = upper.endsWith("PM")

    val numericPart = when {
      hasAm -> trimmed.dropLast(2).trim()
      hasPm -> trimmed.dropLast(2).trim()
      else -> trimmed
    }

    if (numericPart.contains(":")) {
      val parts = numericPart.split(":")
      if (parts.size != 2) return null
      val hourStr = parts[0].trim()
      val minStr = parts[1].trim()
      if (hourStr.isEmpty() || minStr.length != 2) return null
      var hours = hourStr.toIntOrNull() ?: return null
      val mins = minStr.toIntOrNull() ?: return null
      if (mins !in 0..59) return null

      if (hasAm || hasPm) {
        if (hours !in 1..12) return null
        if (hasAm && hours == 12) hours = 0
        else if (hasPm && hours < 12) hours += 12
      } else {
        if (hours !in 0..23) return null
      }
      return hours * 60 + mins
    }

    // Single hour like "9 AM", "12pm" (requires AM/PM so bare integers aren't misread as time)
    if (hasAm || hasPm) {
      var hours = numericPart.toIntOrNull() ?: return null
      if (hours !in 1..12) return null
      if (hasAm && hours == 12) hours = 0
      else if (hasPm && hours < 12) hours += 12
      return hours * 60
    }

    return null
  }

  private fun parseFlexibleDuration(raw: String): DurationParse {
    val t = raw.trim()
    if (t.equals("auto", ignoreCase = true) || t == "-") return DurationParse.Auto
    if (t.isEmpty()) return DurationParse.Invalid(raw)

    if (t.contains(".")) {
      val m = VALID_DOT_DURATION_REGEX.matchEntire(t)
      if (m != null) {
        val h = m.groupValues[1].toIntOrNull()
        val mins = m.groupValues[2].toIntOrNull()
        if (h != null && mins != null && mins in 0..59) {
          return DurationParse.Valid(h * 60 + mins)
        }
      }
      return DurationParse.InvalidDot(raw)
    }

    HM_REGEX.matchEntire(t)?.let { m ->
      val h = m.groupValues[1].toIntOrNull() ?: return DurationParse.Invalid(raw)
      val minsStr = m.groupValues[2]
      val mins = if (minsStr.isEmpty()) 0 else (minsStr.toIntOrNull() ?: return DurationParse.Invalid(raw))
      if (minsStr.isNotEmpty() && mins !in 0..59) return DurationParse.Invalid(raw)
      return DurationParse.Valid(h * 60 + mins)
    }

    M_ONLY_REGEX.matchEntire(t)?.let { m ->
      val mins = m.groupValues[1].toIntOrNull() ?: return DurationParse.Invalid(raw)
      return DurationParse.Valid(mins)
    }

    INT_ONLY_REGEX.matchEntire(t)?.let {
      val mins = t.toIntOrNull() ?: return DurationParse.Invalid(raw)
      return DurationParse.Valid(mins)
    }

    return DurationParse.Invalid(raw)
  }

  private fun looksLikeMalformedDotDuration(raw: String): Boolean {
    val t = raw.trim()
    if (!t.contains(".")) return false
    return DOT_NUMBER_REGEX.matches(t) && parseFlexibleDuration(t) !is DurationParse.Valid
  }

  private fun dotDurationErrorMessage(raw: String): String =
    "Invalid dot-duration '$raw'. Use strictly 2 digits 00..59 after the decimal point (e.g. 1.05 = 1h 5m, 1.20 = 1h 20m)."

  fun resolveCategoryAlias(raw: String): String? {
    val key = raw.trim()
      .lowercase()
      .replace("&", " and ")
      .replace("_", " ")
      .replace("-", " ")
      .replace(Regex("\\s+"), " ")
      .trim()
    return CATEGORY_ALIASES[key]
  }

  private val CATEGORY_ALIASES: Map<String, String> = mapOf(
    "general" to "general",
    "gen" to "general",
    "default" to "general",
    "misc" to "general",
    "other" to "general",
    "routine" to "general",

    "break" to "break",
    "rest" to "break",
    "rest and break" to "break",
    "coffee" to "break",
    "relax" to "break",
    "free" to "break",

    "commuting" to "commuting",
    "commute" to "commuting",
    "commute and transit" to "commuting",
    "transit" to "commuting",
    "travel" to "commuting",
    "drive" to "commuting",
    "driving" to "commuting",

    "eating" to "eating",
    "eat" to "eating",
    "meal" to "eating",
    "meals" to "eating",
    "food" to "eating",
    "nutrition" to "eating",
    "nutrition and meals" to "eating",
    "breakfast" to "eating",
    "lunch" to "eating",
    "dinner" to "eating",
    "snack" to "eating",

    "family" to "family",
    "home" to "family",
    "home and family" to "family",
    "chores" to "family",
    "house" to "family",

    "internet" to "internet",
    "web" to "internet",
    "research" to "internet",
    "web and research" to "internet",
    "browse" to "internet",
    "browsing" to "internet",
    "online" to "internet",

    "goals" to "goals",
    "goal" to "goals",
    "personal goals" to "goals",
    "planning" to "goals",
    "plan" to "goals",
    "review" to "goals",
    "sprint" to "goals",
    "project" to "goals",

    "reading" to "reading",
    "read" to "reading",
    "deep reading" to "reading",
    "book" to "reading",
    "books" to "reading",
    "quran" to "reading",
    "tilawat" to "reading",

    "relationship" to "relationship",
    "relationships" to "relationship",
    "friends" to "relationship",
    "friend" to "relationship",
    "social" to "relationship",
    "partner" to "relationship",
    "connection" to "relationship",

    "sleep" to "sleep",
    "sleep recovery" to "sleep",
    "nap" to "sleep",
    "bed" to "sleep",
    "bedtime" to "sleep",
    "recovery" to "sleep",

    "studying" to "studying",
    "study" to "studying",
    "deep study" to "studying",
    "learn" to "studying",
    "learning" to "studying",
    "course" to "studying",
    "class" to "studying",
    "exam" to "studying",

    "training" to "training",
    "train" to "training",
    "fitness" to "training",
    "fitness and health" to "training",
    "health" to "training",
    "workout" to "training",
    "gym" to "training",
    "exercise" to "training",
    "run" to "training",
    "running" to "training",
    "cardio" to "training",
    "sport" to "training",

    "tv" to "tv",
    "leisure" to "tv",
    "media" to "tv",
    "leisure and media" to "tv",
    "games" to "tv",
    "game" to "tv",
    "gaming" to "tv",
    "screen" to "tv",
    "entertainment" to "tv",
    "movie" to "tv",
    "youtube" to "tv",

    "work" to "work",
    "productive work" to "work",
    "coding" to "work",
    "code" to "work",
    "dev" to "work",
    "office" to "work",
    "job" to "work",
    "focus" to "work",
    "deep work" to "work",
    "career" to "work"
  )

  private fun parsePriorityValue(raw: String): Boolean? {
    return when (raw.trim().uppercase()) {
      "P1", "HIGH", "HI", "URGENT", "Y", "YES", "TRUE", "1" -> true
      "P2", "LOW", "NORMAL", "NORM", "STD", "STANDARD", "N", "NO", "FALSE", "0" -> false
      else -> null
    }
  }

  private fun isStandaloneDaysToken(raw: String, allowNone: Boolean = true): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    val upper = trimmed.uppercase()
    if (upper in setOf("ALL", "DAILY", "*", "WEEKDAYS", "WEEKENDS")) return true
    if (allowNone && upper == "NONE") return true
    val parts = trimmed.split(",").map { it.trim() }
    if (parts.isEmpty()) return false
    return parts.all { RoutineDay.fromString(it) != null }
  }

  private fun isBoolFlagToken(raw: String): Boolean =
    raw.trim().uppercase() in setOf("Y", "YES", "TRUE", "1", "N", "NO", "FALSE", "0")

  private fun isExplicitVoiceOffToken(raw: String): Boolean =
    raw.trim().uppercase() in setOf("N", "NO", "OFF", "FALSE", "NONE")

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
      // DIRECTIVE 1: ANCHOR (Form-Aligned v2.4 + Legacy v2 Compat)
      // -------------------------------------------------------------
      if (directive == "ANCHOR") {
        val diag = parseAnchorLine(lineNum, rawLine, rawTokens)
        diagnostics.add(diag)
        if (diag.isValid && diag.parsedTask != null) {
          parsedAnchors.add(diag.parsedTask)
        }
        continue
      }

      // -------------------------------------------------------------
      // DIRECTIVE 2: SPLIT / TWIN (Form-Aligned v2.4 + Legacy v2 Compat)
      // -------------------------------------------------------------
      if (directive == "SPLIT" || directive == "TWIN") {
        val (diag, twinPair) = parseSplitOrTwinLine(lineNum, rawLine, rawTokens, directive)
        diagnostics.add(diag)
        if (diag.isValid) {
          validTasks.addAll(twinPair)
        }
        continue
      }

      // -------------------------------------------------------------
      // DIRECTIVE 3: DYNAMIC / 0m REMINDER (Form-Aligned v2.4 + Legacy v2 Compat)
      // -------------------------------------------------------------
      val tokens = if (directive == "DYNAMIC") rawTokens.drop(1) else rawTokens
      val diag = parseDynamicLine(lineNum, rawLine, tokens)
      diagnostics.add(diag)
      if (diag.isValid && diag.parsedTask != null) {
        validTasks.add(diag.parsedTask)
      }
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

  private fun failDiagnostic(lineNum: Int, rawLine: String, msg: String): ConsoleLineDiagnostic =
    ConsoleLineDiagnostic(
      lineNumber = lineNum,
      rawLine = rawLine,
      isValid = false,
      errorMessage = msg
    )

  private fun parseAnchorLine(
    lineNum: Int,
    rawLine: String,
    rawTokens: List<String>
  ): ConsoleLineDiagnostic {
    if (rawTokens.size < 4) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "ANCHOR requires at least: ANCHOR | Slot(1-7) | Title | Start | [Duration]"
      )
    }

    val slot = rawTokens[1].toIntOrNull()
    if (slot == null || slot !in 1..7) {
      return failDiagnostic(lineNum, rawLine, "Invalid slot number '${rawTokens[1]}'. Must be 1 to 7.")
    }

    val title = rawTokens[2]
    if (title.isBlank()) {
      return failDiagnostic(lineNum, rawLine, "Anchor title cannot be empty.")
    }

    val startMinutes = parseFlexibleTime(rawTokens[3])
    if (startMinutes == null && slot != 1 && slot != 5) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "Invalid start time '${rawTokens[3]}'. Expected 05:00 or 5 AM."
      )
    }

    val earlyTagScan = extractNamedTags(rawTokens.drop(4))
    val hasRawEndTimeTag = earlyTagScan.first.containsKey("endtime") || earlyTagScan.first.containsKey("end")

    // Check if token 4 is duration or omitted (when token 4 is a named tag or missing)
    var duration: Int? = null
    var afterDurIdx = 5
    if (rawTokens.size <= 4) {
      duration = if (hasRawEndTimeTag) null else 0
      afterDurIdx = 4
    } else {
      val rawDurTok = rawTokens[4].trim()
      if (isKnownNamedTag(rawDurTok)) {
        duration = if (hasRawEndTimeTag) null else 0
        afterDurIdx = 4
      } else {
        when (val durParse = parseFlexibleDuration(rawDurTok)) {
          is DurationParse.Valid -> duration = durParse.minutes
          DurationParse.Auto -> {
            if (!hasRawEndTimeTag) {
              return failDiagnostic(
                lineNum,
                rawLine,
                "Duration '$rawDurTok' requires End=<time> or EndTime=<time>."
              )
            }
          }
          is DurationParse.InvalidDot -> {
            return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(durParse.raw))
          }
          is DurationParse.Invalid -> {
            return failDiagnostic(
              lineNum,
              rawLine,
              "Invalid duration '${rawTokens[4]}'. Use minutes (30), 1h 30m, or H.MM (1.20)."
            )
          }
        }
      }
    }

    var enableDnd = false
    var dndDelayMinutes = 0
    var isVoiceEnabled = true
    var message = "$title starting now."
    var friTitle: String? = null
    var friStart: Int? = null
    var friDur: Int? = null
    var friVoice: String? = null
    var selectedDays = RoutineDay.allDays()
    var isSoundAlertEnabled = true
    var voiceVolume = 1.0f
    var endVoiceMessage = ""
    var friEndVoiceMessage: String? = null

    val remaining = rawTokens.subList(afterDurIdx.coerceAtMost(rawTokens.size), rawTokens.size)
    val isLegacyAnchorLayout = remaining.isNotEmpty() && !isKnownNamedTag(remaining[0]) && isBoolFlagToken(remaining[0])

    val namedTags: Map<String, String>
    if (isLegacyAnchorLayout) {
      val dndToken = remaining[0].uppercase()
      enableDnd = dndToken in setOf("Y", "YES", "TRUE", "1")
      var nextIdx = 1

      if (remaining.size > nextIdx && !isKnownNamedTag(remaining[nextIdx])) {
        val tok = remaining[nextIdx]
        val parsedDelay = tok.toIntOrNull()
        if (parsedDelay != null) {
          dndDelayMinutes = parsedDelay.coerceIn(0, 25)
          nextIdx++
          if (remaining.size > nextIdx && !isKnownNamedTag(remaining[nextIdx])) {
            isVoiceEnabled = remaining[nextIdx].uppercase() in setOf("Y", "YES", "TRUE", "1")
            nextIdx++
          }
          if (remaining.size > nextIdx && !isKnownNamedTag(remaining[nextIdx])) {
            message = remaining[nextIdx]
            nextIdx++
          }
        } else {
          isVoiceEnabled = tok.uppercase() in setOf("Y", "YES", "TRUE", "1")
          nextIdx++
          if (remaining.size > nextIdx && !isKnownNamedTag(remaining[nextIdx])) {
            message = remaining[nextIdx]
            nextIdx++
          }
        }
      }

      if (slot == 3 && remaining.size > nextIdx && !isKnownNamedTag(remaining[nextIdx])) {
        val maybeFriStart = remaining.getOrNull(nextIdx + 1)?.let { parseFlexibleTime(it) }
        if (maybeFriStart != null) {
          friTitle = remaining.getOrNull(nextIdx)?.takeIf { it.isNotBlank() }
          friStart = maybeFriStart
          val rawFriDurStr = remaining.getOrNull(nextIdx + 2)
          if (rawFriDurStr != null) {
            when (val fdp = parseFlexibleDuration(rawFriDurStr)) {
              is DurationParse.Valid -> friDur = fdp.minutes
              DurationParse.Auto -> {
                val hasFriEndTag = (nextIdx + 3 until remaining.size).any { idx ->
                  val t = remaining[idx].trim()
                  t.startsWith("FriEndTime=", ignoreCase = true) || t.startsWith("FriEnd=", ignoreCase = true)
                }
                if (!hasFriEndTag) {
                  return failDiagnostic(lineNum, rawLine, "Friday duration 'auto' requires FriEndTime=<time>.")
                }
              }
              is DurationParse.InvalidDot -> return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(fdp.raw))
              is DurationParse.Invalid -> return failDiagnostic(lineNum, rawLine, "Invalid Friday duration '$rawFriDurStr'.")
            }
          }
          friVoice = if (remaining.size > nextIdx + 3 && !isKnownNamedTag(remaining[nextIdx + 3])) {
            nextIdx += 4
            remaining[nextIdx - 1]
          } else {
            nextIdx += 3
            null
          }
        }
      }

      val (extractedTags, anchorTrailing) = extractNamedTags(
        remaining.subList(nextIdx.coerceAtMost(remaining.size), remaining.size)
      )
      namedTags = extractedTags

      var tailIdx = 0
      if (anchorTrailing.size > tailIdx) {
        val daysTok = anchorTrailing[tailIdx].trim()
        if (daysTok.isNotBlank()) {
          if (slot == 5 && daysTok.equals("NONE", ignoreCase = true)) {
            selectedDays = emptySet()
          } else {
            val parsedDays = parseDaysToken(daysTok)
            if (parsedDays.isEmpty()) {
              return failDiagnostic(lineNum, rawLine, "No valid days in '$daysTok'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL")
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
        val volTok = anchorTrailing[tailIdx].trim().removeSuffix("%")
        volTok.toIntOrNull()?.let { voiceVolume = it.coerceIn(0, 100) / 100f }
        tailIdx++
      }
      if (namedTags["endmessage"] == null && namedTags["endvoice"] == null && anchorTrailing.size > tailIdx) {
        endVoiceMessage = stripNamedMessagePrefix(anchorTrailing[tailIdx], "EndVoice", "EndMessage")
        tailIdx++
      }
      if (slot == 3 && namedTags["friendmessage"] == null && namedTags["friendvoice"] == null && anchorTrailing.size > tailIdx) {
        friEndVoiceMessage = stripNamedMessagePrefix(anchorTrailing[tailIdx], "FriEndVoice", "FriEndMessage", "EndVoice", "EndMessage")
      }
    } else {
      // New concise Form-Aligned ANCHOR syntax:
      // ANCHOR | Slot | Title | Start | Dur | [VoiceMsg] | [Days] | [Key=Value tags...]
      val (extractedTags, posTokens) = extractNamedTags(remaining)
      namedTags = extractedTags

      var assignedVoice = false
      for (tok in posTokens) {
        val t = tok.trim()
        if (t.isEmpty()) continue
        if (isStandaloneDaysToken(t, allowNone = true)) {
          selectedDays = if (slot == 5 && t.equals("NONE", ignoreCase = true)) emptySet() else parseDaysToken(t)
        } else if (!assignedVoice) {
          if (isExplicitVoiceOffToken(t)) {
            isVoiceEnabled = false
          } else {
            isVoiceEnabled = true
            message = t
          }
          assignedVoice = true
        } else if (endVoiceMessage.isEmpty()) {
          endVoiceMessage = stripNamedMessagePrefix(t, "EndVoice", "EndMessage")
        }
      }
    }

    // Resolve named overrides (shared by both Form-Aligned and Legacy)
    namedTags["endmessage"]?.let { endVoiceMessage = it }
    namedTags["endvoice"]?.let { endVoiceMessage = it }
    namedTags["friendmessage"]?.let { friEndVoiceMessage = it }
    namedTags["friendvoice"]?.let { friEndVoiceMessage = it }

    val endTimeError = resolveNamedEndTimeDuration(namedTags, listOf("endtime", "end"), startMinutes ?: 0)
    if (endTimeError.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, endTimeError.errorMessage)
    }
    if (endTimeError.computedDuration != null) {
      duration = endTimeError.computedDuration
    }
    val finalAnchorDur = duration ?: 0

    if (slot == 3) {
      namedTags["frititle"]?.takeIf { it.isNotBlank() }?.let { friTitle = it }
      namedTags["fristart"]?.let { rawFriStart ->
        friStart = parseFlexibleTime(rawFriStart)
          ?: return failDiagnostic(lineNum, rawLine, "Invalid FriStart '$rawFriStart'. Expected HH:mm or 12:30 PM.")
      }
      namedTags["fridur"]?.let { rawFriDur ->
        when (val fdp = parseFlexibleDuration(rawFriDur)) {
          is DurationParse.Valid -> friDur = fdp.minutes
          DurationParse.Auto -> Unit
          is DurationParse.InvalidDot -> return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(fdp.raw))
          is DurationParse.Invalid -> return failDiagnostic(lineNum, rawLine, "Invalid FriDur '$rawFriDur'.")
        }
      }
      namedTags["frivoice"]?.let { friVoice = it }
      if (namedTags.containsKey("friendtime") || namedTags.containsKey("friend")) {
        val friEndRes = resolveNamedEndTimeDuration(namedTags, listOf("friendtime", "friend"), friStart ?: 750)
        if (friEndRes.errorMessage != null) {
          return failDiagnostic(lineNum, rawLine, friEndRes.errorMessage)
        }
        if (friEndRes.computedDuration != null) {
          friDur = friEndRes.computedDuration
        }
      }
    }

    namedTags["dnd"]?.let { rawDnd ->
      val (enabled, delay) = parseDndTag(rawDnd, enableDnd)
      enableDnd = enabled
      if (delay != null) dndDelayMinutes = delay
    }
    namedTags["dnddelay"]?.toIntOrNull()?.let { dndDelayMinutes = it.coerceIn(0, 25) }
    namedTags["voice"]?.let { isVoiceEnabled = parseBoolTag(it, isVoiceEnabled) }
    namedTags["days"]?.let { dTok ->
      if (slot == 5 && dTok.equals("NONE", ignoreCase = true)) {
        selectedDays = emptySet()
      } else {
        val parsed = parseDaysToken(dTok)
        if (parsed.isEmpty()) {
          return failDiagnostic(lineNum, rawLine, "No valid days in '$dTok'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL")
        }
        selectedDays = parsed
      }
    }
    (namedTags["alert"] ?: namedTags["alerts"] ?: namedTags["sound"])?.let { rawAlert ->
      val upper = rawAlert.trim().uppercase()
      when (upper) {
        "NONE", "SILENT", "MUTE" -> {
          isSoundAlertEnabled = false
          if (upper == "NONE") isVoiceEnabled = false
        }
        "ALL", "BOTH" -> {
          isSoundAlertEnabled = true
          isVoiceEnabled = true
        }
        else -> isSoundAlertEnabled = parseBoolTag(rawAlert, isSoundAlertEnabled)
      }
    }
    namedTags["vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.let {
      voiceVolume = it.coerceIn(0, 100) / 100f
    }

    val enableHaptic = namedTags["haptic"]?.let { parseBoolTag(it, true) } ?: true
    val notifTitle = namedTags["notiftitle"] ?: ""
    val notifBody = namedTags["notifbody"] ?: ""
    val ringtoneTitle = (namedTags["ringtone"] ?: namedTags["ringtonetitle"])?.takeIf { it.isNotBlank() }
    val ringtoneUri = namedTags["ringtoneuri"]?.takeIf { it.isNotBlank() }
    val pauseParse = parsePauseTag(namedTags["pause"])
    if (pauseParse.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, pauseParse.errorMessage)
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
      customRingtoneTitle = ringtoneTitle,
      customRingtoneUri = ringtoneUri,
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
    return ConsoleLineDiagnostic(
      lineNumber = lineNum,
      rawLine = rawLine,
      isValid = true,
      parsedTask = anchorTask
    )
  }

  private fun parseSplitOrTwinLine(
    lineNum: Int,
    rawLine: String,
    rawTokens: List<String>,
    directive: String
  ): Pair<ConsoleLineDiagnostic, List<RoutineTask>> {
    // Detect Legacy TWIN format:
    // TWIN | Pool | P1Title | P1Start | P1Dur | P1Voice | P2Title | P2Start | P2Dur | P2Voice | ...
    val isLegacyTwin = directive == "TWIN" &&
      rawTokens.size >= 10 &&
      parseFlexibleTime(rawTokens[3]) != null &&
      parseFlexibleTime(rawTokens[7]) != null &&
      (parseFlexibleDuration(rawTokens[1]) is DurationParse.Valid || looksLikeMalformedDotDuration(rawTokens[1]))

    if (isLegacyTwin) {
      return parseLegacyTwinLine(lineNum, rawLine, rawTokens)
    }

    // Form-Aligned SPLIT syntax:
    // SPLIT | [Priority] | Category | [Pool] | P1Title | P1Start | [P1Dur] | [P1Voice] | P2Title | P2Start | [P2Dur] | [P2Voice] | [Days] | [Tags...]
    val bodyTokens = rawTokens.drop(1)
    val (namedTags, posTokens) = extractNamedTags(bodyTokens)
    if (posTokens.size < 4) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "$directive requires Category, Part 1 (Title, Start), and Part 2 (Title, Start)."
      ) to emptyList()
    }

    var cursor = 0
    var isHighPriority = false
    parsePriorityValue(posTokens[cursor])?.let { prio ->
      isHighPriority = prio
      cursor++
    }

    if (cursor >= posTokens.size) {
      return failDiagnostic(lineNum, rawLine, "$directive is missing category and sessions.") to emptyList()
    }

    var category = "general"
    var categoryExplicitlySet = false
    val maybeCat = resolveCategoryAlias(posTokens[cursor])
    if (maybeCat != null) {
      category = maybeCat
      categoryExplicitlySet = true
      cursor++
    } else {
      // Check if user omitted category and started directly with Pool or P1Title (followed by P1Start)
      val nextIsTime = posTokens.getOrNull(cursor + 1)?.let { parseFlexibleTime(it) != null } == true
      val twoAheadIsTime = posTokens.getOrNull(cursor + 2)?.let { parseFlexibleTime(it) != null } == true
      if (!nextIsTime && !twoAheadIsTime) {
        return failDiagnostic(lineNum, rawLine, "Unknown category '${posTokens[cursor]}' in $directive.") to emptyList()
      }
    }

    // Check optional Pool token before P1Title | P1Start
    var requestedPool: Int? = null
    val token1AheadIsTime = posTokens.getOrNull(cursor + 1)?.let { parseFlexibleTime(it) != null } == true
    val token2AheadIsTime = posTokens.getOrNull(cursor + 2)?.let { parseFlexibleTime(it) != null } == true
    if (!token1AheadIsTime && token2AheadIsTime) {
      val rawPoolTok = posTokens[cursor].trim()
      if (rawPoolTok.isEmpty() || rawPoolTok.equals("auto", ignoreCase = true) || rawPoolTok == "-") {
        requestedPool = null
      } else {
        when (val pp = parseFlexibleDuration(rawPoolTok)) {
          is DurationParse.Valid -> requestedPool = pp.minutes
          DurationParse.Auto -> requestedPool = null
          is DurationParse.InvalidDot -> return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(pp.raw)) to emptyList()
          is DurationParse.Invalid -> return failDiagnostic(lineNum, rawLine, "Invalid pool duration '$rawPoolTok'.") to emptyList()
        }
      }
      cursor++
    }

    if (cursor + 1 >= posTokens.size) {
      return failDiagnostic(lineNum, rawLine, "$directive is missing Part 1 Title and Start Time.") to emptyList()
    }

    val p1Title = posTokens[cursor].ifBlank { "Session 1" }
    val p1Start = parseFlexibleTime(posTokens[cursor + 1])
      ?: return failDiagnostic(lineNum, rawLine, "Invalid Part 1 start time '${posTokens[cursor + 1]}'.") to emptyList()
    cursor += 2

    // Locate P2Start: first token at or after (cursor + 1) that parses as a valid Time
    var p2StartIdx = -1
    for (i in (cursor + 1) until posTokens.size) {
      if (parseFlexibleTime(posTokens[i]) != null) {
        p2StartIdx = i
        break
      }
    }
    if (p2StartIdx == -1) {
      return failDiagnostic(lineNum, rawLine, "$directive is missing Part 2 Title and Start Time.") to emptyList()
    }

    val p2TitleIdx = p2StartIdx - 1
    val p2Title = posTokens[p2TitleIdx].ifBlank { "Session 2" }
    val p2Start = parseFlexibleTime(posTokens[p2StartIdx])!!

    // Tokens between cursor and p2TitleIdx belong to [P1Dur] and [P1Voice]
    val betweenP1AndP2 = posTokens.subList(cursor, p2TitleIdx)
    var p1Dur: Int? = null
    var p1Voice = ""
    var p1VoiceExplicitlyProvided = false
    var p1VoiceExplicitFlag: Boolean? = null

    if (betweenP1AndP2.isNotEmpty()) {
      val first = betweenP1AndP2[0].trim()
      var voiceStartOffset = 0
      when (val dp = parseFlexibleDuration(first)) {
        is DurationParse.Valid -> {
          p1Dur = dp.minutes
          voiceStartOffset = 1
        }
        DurationParse.Auto -> {
          p1Dur = null
          voiceStartOffset = 1
        }
        is DurationParse.InvalidDot -> {
          return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(dp.raw)) to emptyList()
        }
        is DurationParse.Invalid -> {
          // If it wasn't a duration at all (e.g. voice text), treat as voice and leave p1Dur null/auto
          voiceStartOffset = 0
        }
      }
      if (voiceStartOffset < betweenP1AndP2.size) {
        val rawV1 = betweenP1AndP2[voiceStartOffset].trim()
        if (rawV1.isNotEmpty()) {
          if (isExplicitVoiceOffToken(rawV1)) {
            p1VoiceExplicitFlag = false
          } else {
            p1Voice = rawV1
            p1VoiceExplicitlyProvided = true
          }
        }
      }
    }

    // Tokens after p2StartIdx belong to [P2Dur], [P2Voice], [Days]
    val afterP2Start = posTokens.subList(p2StartIdx + 1, posTokens.size)
    var p2Dur: Int? = null
    var p2Voice = ""
    var p2VoiceExplicitlyProvided = false
    var p2VoiceExplicitFlag: Boolean? = null
    var selectedDays = RoutineDay.allDays()

    var afterCursor = 0
    if (afterP2Start.isNotEmpty()) {
      val firstAfter = afterP2Start[0].trim()
      when (val dp = parseFlexibleDuration(firstAfter)) {
        is DurationParse.Valid -> {
          p2Dur = dp.minutes
          afterCursor = 1
        }
        DurationParse.Auto -> {
          p2Dur = null
          afterCursor = 1
        }
        is DurationParse.InvalidDot -> {
          return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(dp.raw)) to emptyList()
        }
        is DurationParse.Invalid -> {
          afterCursor = 0
        }
      }
    }

    for (i in afterCursor until afterP2Start.size) {
      val t = afterP2Start[i].trim()
      if (t.isEmpty()) continue
      if (isStandaloneDaysToken(t, allowNone = false)) {
        selectedDays = parseDaysToken(t)
      } else if (!categoryExplicitlySet && resolveCategoryAlias(t) != null) {
        category = resolveCategoryAlias(t)!!
        categoryExplicitlySet = true
      } else if (!p2VoiceExplicitlyProvided && p2VoiceExplicitFlag == null) {
        if (isExplicitVoiceOffToken(t)) {
          p2VoiceExplicitFlag = false
        } else {
          p2Voice = t
          p2VoiceExplicitlyProvided = true
        }
      }
    }

    // Apply named EndTime overrides before auto-balancing
    val p1EndTimeRes = resolveNamedEndTimeDuration(namedTags, listOf("p1endtime", "p1end"), p1Start)
    if (p1EndTimeRes.errorMessage != null) return failDiagnostic(lineNum, rawLine, p1EndTimeRes.errorMessage) to emptyList()
    if (p1EndTimeRes.computedDuration != null) p1Dur = p1EndTimeRes.computedDuration

    val p2EndTimeRes = resolveNamedEndTimeDuration(namedTags, listOf("p2endtime", "p2end"), p2Start)
    if (p2EndTimeRes.errorMessage != null) return failDiagnostic(lineNum, rawLine, p2EndTimeRes.errorMessage) to emptyList()
    if (p2EndTimeRes.computedDuration != null) p2Dur = p2EndTimeRes.computedDuration

    // Smart Pool & Duration Auto-Balancing
    val finalP1Dur: Int
    val finalP2Dur: Int
    val finalPool: Int
    when {
      p1Dur != null && p2Dur != null -> {
        finalP1Dur = p1Dur
        finalP2Dur = p2Dur
        finalPool = (requestedPool ?: (finalP1Dur + finalP2Dur)).coerceAtLeast(finalP1Dur + finalP2Dur)
      }
      p1Dur == null && p2Dur == null -> {
        finalPool = (requestedPool ?: 120).coerceAtLeast(2)
        finalP1Dur = finalPool / 2
        finalP2Dur = finalPool - finalP1Dur
      }
      p1Dur != null && p2Dur == null -> {
        val pool = requestedPool ?: (p1Dur * 2)
        if (pool <= p1Dur) {
          return failDiagnostic(lineNum, rawLine, "Total pool (${pool}m) must exceed Part 1 (${p1Dur}m) when Part 2 duration is auto.") to emptyList()
        }
        finalP1Dur = p1Dur
        finalP2Dur = pool - p1Dur
        finalPool = pool
      }
      else -> {
        val dur2 = p2Dur!!
        val pool = requestedPool ?: (dur2 * 2)
        if (pool <= dur2) {
          return failDiagnostic(lineNum, rawLine, "Total pool (${pool}m) must exceed Part 2 (${dur2}m) when Part 1 duration is auto.") to emptyList()
        }
        finalP2Dur = dur2
        finalP1Dur = pool - dur2
        finalPool = pool
      }
    }

    if (finalP1Dur < 1 || finalP2Dur < 1) {
      return failDiagnostic(lineNum, rawLine, "$directive session durations must each be at least 1 minute.") to emptyList()
    }

    namedTags["priority"]?.let { parsePriorityValue(it)?.let { p -> isHighPriority = p } }
    namedTags["prio"]?.let { parsePriorityValue(it)?.let { p -> isHighPriority = p } }
    namedTags["category"]?.takeIf { it.isNotBlank() }?.let { rawCat ->
      category = resolveCategoryAlias(rawCat)
        ?: return failDiagnostic(lineNum, rawLine, "Unknown category '$rawCat'.") to emptyList()
    }
    namedTags["cat"]?.takeIf { it.isNotBlank() }?.let { rawCat ->
      category = resolveCategoryAlias(rawCat)
        ?: return failDiagnostic(lineNum, rawLine, "Unknown category '$rawCat'.") to emptyList()
    }
    namedTags["days"]?.let { dTok ->
      val parsed = parseDaysToken(dTok)
      if (parsed.isEmpty()) return failDiagnostic(lineNum, rawLine, "No valid days in '$dTok'.") to emptyList()
      selectedDays = parsed
    }

    var enableDnd = false
    var dndDelayMinutes = 0
    namedTags["dnd"]?.let { rawDnd ->
      val (enabled, delay) = parseDndTag(rawDnd, enableDnd)
      enableDnd = enabled
      if (delay != null) dndDelayMinutes = delay
    }
    namedTags["dnddelay"]?.toIntOrNull()?.let { dndDelayMinutes = it.coerceIn(0, 25) }
    val finalDndDelay = if (enableDnd) dndDelayMinutes.coerceIn(0, 25) else 0

    val flex = namedTags["flex"]?.toIntOrNull()?.coerceIn(0, 30) ?: 0
    val rest = (namedTags["rest"] ?: namedTags["buffer"])?.toIntOrNull()?.coerceIn(0, 30) ?: 0

    val p1Safety = namedTags["p1safety"]?.toIntOrNull()?.also {
      if (it < 0 || it > finalP1Dur) {
        return failDiagnostic(lineNum, rawLine, "Part 1 safety floor '$it' cannot exceed Part 1 duration (${finalP1Dur}m).") to emptyList()
      }
    } ?: 0
    val p2Safety = namedTags["p2safety"]?.toIntOrNull()?.also {
      if (it < 0 || it > finalP2Dur) {
        return failDiagnostic(lineNum, rawLine, "Part 2 safety floor '$it' cannot exceed Part 2 duration (${finalP2Dur}m).") to emptyList()
      }
    } ?: 0

    var p1VoiceEnabled = p1VoiceExplicitFlag ?: p1VoiceExplicitlyProvided
    var p2VoiceEnabled = p2VoiceExplicitFlag ?: p2VoiceExplicitlyProvided
    namedTags["voice"]?.let {
      val v = parseBoolTag(it, true)
      p1VoiceEnabled = v
      p2VoiceEnabled = v
    }
    namedTags["p1voice"]?.let { p1VoiceEnabled = parseBoolTag(it, p1VoiceEnabled) }
    namedTags["p2voice"]?.let { p2VoiceEnabled = parseBoolTag(it, p2VoiceEnabled) }

    var p1Vol = 1.0f
    var p2Vol = 1.0f
    namedTags["vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.let {
      val v = it.coerceIn(0, 100) / 100f
      p1Vol = v
      p2Vol = v
    }
    namedTags["p1vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.let { p1Vol = it.coerceIn(0, 100) / 100f }
    namedTags["p2vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.let { p2Vol = it.coerceIn(0, 100) / 100f }

    var isSoundEnabled = true
    (namedTags["alert"] ?: namedTags["alerts"] ?: namedTags["sound"])?.let { rawAlert ->
      val upper = rawAlert.trim().uppercase()
      when (upper) {
        "NONE", "SILENT", "MUTE" -> {
          isSoundEnabled = false
          if (upper == "NONE") {
            p1VoiceEnabled = false
            p2VoiceEnabled = false
          }
        }
        "ALL", "BOTH" -> {
          isSoundEnabled = true
          p1VoiceEnabled = true
          p2VoiceEnabled = true
        }
        else -> isSoundEnabled = parseBoolTag(rawAlert, isSoundEnabled)
      }
    }

    val p1EndVoice = namedTags["p1endvoice"] ?: namedTags["p1endmessage"] ?: namedTags["endvoice"] ?: namedTags["endmessage"] ?: ""
    val p2EndVoice = namedTags["p2endvoice"] ?: namedTags["p2endmessage"] ?: ""
    val enableHaptic = namedTags["haptic"]?.let { parseBoolTag(it, true) } ?: true
    val customNotifTitle = namedTags["notiftitle"]
    val customNotifBody = namedTags["notifbody"]
    val ringtoneTitle = (namedTags["ringtone"] ?: namedTags["ringtonetitle"])?.takeIf { it.isNotBlank() }
    val ringtoneUri = namedTags["ringtoneuri"]?.takeIf { it.isNotBlank() }
    val pauseParse = parsePauseTag(namedTags["pause"])
    if (pauseParse.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, pauseParse.errorMessage) to emptyList()
    }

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
      dndDelayMinutes = finalDndDelay,
      enableHaptic = enableHaptic,
      allowSplitting = false,
      isHighPriority = isHighPriority,
      selectedDays = selectedDays,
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
      fluidTotalPoolMinutes = finalPool,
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
      dndDelayMinutes = finalDndDelay,
      enableHaptic = enableHaptic,
      allowSplitting = false,
      isHighPriority = isHighPriority,
      selectedDays = selectedDays,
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
      fluidTotalPoolMinutes = finalPool,
      fluidSafetyFloorMinutes = p2Safety,
      toleranceMinutes = flex,
      customFlexibilityMinutes = flex,
      interTaskBufferMinutes = rest,
      category = category,
      createdAtMillis = System.currentTimeMillis()
    )

    return ConsoleLineDiagnostic(
      lineNumber = lineNum,
      rawLine = rawLine,
      isValid = true,
      parsedTask = part1
    ) to listOf(part1, part2)
  }

  private fun parseLegacyTwinLine(
    lineNum: Int,
    rawLine: String,
    rawTokens: List<String>
  ): Pair<ConsoleLineDiagnostic, List<RoutineTask>> {
    val requestedPool = when (val pp = parseFlexibleDuration(rawTokens[1])) {
      is DurationParse.Valid -> pp.minutes
      is DurationParse.InvalidDot -> return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(pp.raw)) to emptyList()
      else -> 180
    }
    val p1Title = rawTokens[2].ifBlank { "Session 1" }
    val p1Start = parseFlexibleTime(rawTokens[3])
      ?: return failDiagnostic(lineNum, rawLine, "Invalid Part 1 start time '${rawTokens[3]}'.") to emptyList()

    val p1Dur = when (val dp = parseFlexibleDuration(rawTokens[4])) {
      is DurationParse.Valid -> dp.minutes
      is DurationParse.InvalidDot -> return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(dp.raw)) to emptyList()
      else -> return failDiagnostic(lineNum, rawLine, "Invalid Part 1 duration '${rawTokens[4]}'. Minimum 1m.") to emptyList()
    }
    if (p1Dur < 1) return failDiagnostic(lineNum, rawLine, "Invalid Part 1 duration '${rawTokens[4]}'. Minimum 1m.") to emptyList()
    val p1Voice = rawTokens[5]

    val p2Title = rawTokens[6].ifBlank { "Session 2" }
    val p2Start = parseFlexibleTime(rawTokens[7])
      ?: return failDiagnostic(lineNum, rawLine, "Invalid Part 2 start time '${rawTokens[7]}'.") to emptyList()

    val p2Dur = when (val dp = parseFlexibleDuration(rawTokens[8])) {
      is DurationParse.Valid -> dp.minutes
      is DurationParse.InvalidDot -> return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(dp.raw)) to emptyList()
      else -> return failDiagnostic(lineNum, rawLine, "Invalid Part 2 duration '${rawTokens[8]}'. Minimum 1m.") to emptyList()
    }
    if (p2Dur < 1) return failDiagnostic(lineNum, rawLine, "Invalid Part 2 duration '${rawTokens[8]}'. Minimum 1m.") to emptyList()
    val p2Voice = rawTokens[9]

    val (twinNamedTags, twinTailTokens) = extractNamedTags(
      if (rawTokens.size > 12) rawTokens.subList(12, rawTokens.size) else emptyList()
    )
    val earlyTwinTags = mutableMapOf<String, String>()
    if (rawTokens.size > 10 && isKnownNamedTag(rawTokens[10])) {
      earlyTwinTags.putAll(extractNamedTags(listOf(rawTokens[10])).first)
    }
    if (rawTokens.size > 11 && isKnownNamedTag(rawTokens[11])) {
      earlyTwinTags.putAll(extractNamedTags(listOf(rawTokens[11])).first)
    }
    val mergedTwinTags = earlyTwinTags + twinNamedTags

    val dndToken = if (rawTokens.size > 10 && !isKnownNamedTag(rawTokens[10])) rawTokens[10].uppercase() else "N"
    var enableDnd = dndToken in setOf("Y", "YES", "TRUE", "1")
    var dndDelayTagOverride: Int? = null
    mergedTwinTags["dnd"]?.let {
      val (e, d) = parseDndTag(it, enableDnd)
      enableDnd = e
      dndDelayTagOverride = d
    }

    val daysToken = if (rawTokens.size > 11 && !isKnownNamedTag(rawTokens[11])) {
      rawTokens[11].takeIf { it.isNotBlank() } ?: "ALL"
    } else {
      mergedTwinTags["days"] ?: "ALL"
    }
    val parsedDays = parseDaysToken(daysToken)
    if (parsedDays.isEmpty()) {
      return failDiagnostic(lineNum, rawLine, "No valid days in '$daysToken'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL") to emptyList()
    }

    val p1EndTimeRes = resolveNamedEndTimeDuration(mergedTwinTags, listOf("p1endtime", "p1end"), p1Start)
    if (p1EndTimeRes.errorMessage != null) return failDiagnostic(lineNum, rawLine, p1EndTimeRes.errorMessage) to emptyList()
    val finalP1Dur = p1EndTimeRes.computedDuration ?: p1Dur
    if (finalP1Dur < 1) return failDiagnostic(lineNum, rawLine, "Part 1 duration from P1EndTime must be at least 1m.") to emptyList()

    val p2EndTimeRes = resolveNamedEndTimeDuration(mergedTwinTags, listOf("p2endtime", "p2end"), p2Start)
    if (p2EndTimeRes.errorMessage != null) return failDiagnostic(lineNum, rawLine, p2EndTimeRes.errorMessage) to emptyList()
    val finalP2Dur = p2EndTimeRes.computedDuration ?: p2Dur
    if (finalP2Dur < 1) return failDiagnostic(lineNum, rawLine, "Part 2 duration from P2EndTime must be at least 1m.") to emptyList()

    var flex = twinTailTokens.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 30) ?: 0
    mergedTwinTags["flex"]?.toIntOrNull()?.let { flex = it.coerceIn(0, 30) }
    var rest = twinTailTokens.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 30) ?: 0
    (mergedTwinTags["rest"] ?: mergedTwinTags["buffer"])?.toIntOrNull()?.let { rest = it.coerceIn(0, 30) }
    var category = twinTailTokens.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() }?.let { resolveCategoryAlias(it) ?: it.lowercase() } ?: "general"
    (mergedTwinTags["category"] ?: mergedTwinTags["cat"])?.takeIf { it.isNotBlank() }?.let {
      category = resolveCategoryAlias(it) ?: it.trim().lowercase()
    }

    val p1SafetyTok = twinTailTokens.getOrNull(3)?.trim()
    val p1Safety = if (p1SafetyTok.isNullOrEmpty()) {
      mergedTwinTags["p1safety"]?.toIntOrNull()?.coerceIn(0, finalP1Dur) ?: 0
    } else {
      val parsed = p1SafetyTok.toIntOrNull()
      if (parsed == null || parsed < 0 || parsed > finalP1Dur) {
        return failDiagnostic(lineNum, rawLine, "Part 1 safety floor '$p1SafetyTok' cannot exceed Part 1 duration (${finalP1Dur}m).") to emptyList()
      }
      parsed
    }

    val p2SafetyTok = twinTailTokens.getOrNull(4)?.trim()
    val p2Safety = if (p2SafetyTok.isNullOrEmpty()) {
      mergedTwinTags["p2safety"]?.toIntOrNull()?.coerceIn(0, finalP2Dur) ?: 0
    } else {
      val parsed = p2SafetyTok.toIntOrNull()
      if (parsed == null || parsed < 0 || parsed > finalP2Dur) {
        return failDiagnostic(lineNum, rawLine, "Part 2 safety floor '$p2SafetyTok' cannot exceed Part 2 duration (${finalP2Dur}m).") to emptyList()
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

    var p1Vol = twinTailTokens.getOrNull(7)?.removeSuffix("%")?.toIntOrNull()?.coerceIn(0, 100)?.div(100f) ?: 1.0f
    (mergedTwinTags["p1vol"] ?: mergedTwinTags["vol"])?.removeSuffix("%")?.toIntOrNull()?.let { p1Vol = it.coerceIn(0, 100) / 100f }
    var p2Vol = twinTailTokens.getOrNull(8)?.removeSuffix("%")?.toIntOrNull()?.coerceIn(0, 100)?.div(100f) ?: 1.0f
    (mergedTwinTags["p2vol"] ?: mergedTwinTags["vol"])?.removeSuffix("%")?.toIntOrNull()?.let { p2Vol = it.coerceIn(0, 100) / 100f }

    var isSoundEnabled = twinTailTokens.getOrNull(9)?.takeIf { it.isNotBlank() }?.uppercase()?.let {
      it in setOf("Y", "YES", "TRUE", "1")
    } ?: true
    (mergedTwinTags["alert"] ?: mergedTwinTags["alerts"] ?: mergedTwinTags["sound"])?.let {
      isSoundEnabled = parseBoolTag(it, isSoundEnabled)
    }

    var rawDndDelay = twinTailTokens.getOrNull(10)?.trim()?.toIntOrNull()?.coerceIn(0, 25) ?: (dndDelayTagOverride ?: 0)
    mergedTwinTags["dnddelay"]?.toIntOrNull()?.let { rawDndDelay = it.coerceIn(0, 25) }
    val dndDelayMinutes = if (enableDnd) rawDndDelay else 0

    val p1EndVoice = (mergedTwinTags["p1endvoice"] ?: mergedTwinTags["p1endmessage"] ?: mergedTwinTags["endvoice"] ?: mergedTwinTags["endmessage"])
      ?: stripNamedMessagePrefix(twinTailTokens.getOrNull(11) ?: "", "P1EndVoice", "P1EndMessage", "EndVoice", "EndMessage")
    val p2EndVoice = (mergedTwinTags["p2endvoice"] ?: mergedTwinTags["p2endmessage"])
      ?: stripNamedMessagePrefix(twinTailTokens.getOrNull(12) ?: "", "P2EndVoice", "P2EndMessage", "EndVoice", "EndMessage")

    val enableHaptic = mergedTwinTags["haptic"]?.let { parseBoolTag(it, true) } ?: true
    val customNotifTitle = mergedTwinTags["notiftitle"]
    val customNotifBody = mergedTwinTags["notifbody"]
    val ringtoneTitle = (mergedTwinTags["ringtone"] ?: mergedTwinTags["ringtonetitle"])?.takeIf { it.isNotBlank() }
    val ringtoneUri = mergedTwinTags["ringtoneuri"]?.takeIf { it.isNotBlank() }
    val pauseParse = parsePauseTag(mergedTwinTags["pause"])
    if (pauseParse.errorMessage != null) return failDiagnostic(lineNum, rawLine, pauseParse.errorMessage) to emptyList()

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

    return ConsoleLineDiagnostic(
      lineNumber = lineNum,
      rawLine = rawLine,
      isValid = true,
      parsedTask = part1
    ) to listOf(part1, part2)
  }

  private fun parseDynamicLine(
    lineNum: Int,
    rawLine: String,
    tokens: List<String>
  ): ConsoleLineDiagnostic {
    if (tokens.size < 3) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "Requires at least: Name | [Priority] | Category | StartTime"
      )
    }

    val name = tokens[0]
    if (name.isEmpty()) {
      return failDiagnostic(lineNum, rawLine, "Task name cannot be empty")
    }

    // Disambiguate Form-Aligned v2.4 vs Legacy v2:
    // Case A (Form-Aligned with Priority): Name | Priority | Category | StartTime | ...
    // Case B (Form-Aligned without Priority): Name | Category | StartTime | ...
    // Case C (Legacy v2): Name | Duration | StartTime | ...
    val tok1 = tokens[1].trim()
    val tok2 = tokens[2].trim()
    val tok3 = tokens.getOrNull(3)?.trim()
    val prioFromTok1 = parsePriorityValue(tok1)
    val catFromTok1 = resolveCategoryAlias(tok1)
    val catFromTok2 = resolveCategoryAlias(tok2)
    val timeAt2 = parseFlexibleTime(tok2)
    val timeAt3 = tok3?.let { parseFlexibleTime(it) }

    val isNewWithPriority = prioFromTok1 != null && timeAt3 != null
    val isNewWithoutPriority = !isNewWithPriority && catFromTok1 != null && timeAt2 != null

    if (isNewWithPriority || isNewWithoutPriority) {
      val isHighPriorityInit = if (isNewWithPriority) prioFromTok1!! else false
      val parsedCategoryInit = if (isNewWithPriority) {
        catFromTok2 ?: return failDiagnostic(lineNum, rawLine, "Unknown category '$tok2'.")
      } else {
        catFromTok1!!
      }
      val startMinutes = if (isNewWithPriority) timeAt3!! else timeAt2!!
      val afterStartIdx = if (isNewWithPriority) 4 else 3

      val (dynNamedTags, posAfterStart) = extractNamedTags(tokens.subList(afterStartIdx, tokens.size))
      val hasEndTimeTag = dynNamedTags.containsKey("endtime") || dynNamedTags.containsKey("end")

      var duration: Int? = null
      var tailOffset = 0
      if (posAfterStart.isNotEmpty()) {
        val durCandidate = posAfterStart[0].trim()
        when (val dp = parseFlexibleDuration(durCandidate)) {
          is DurationParse.Valid -> {
            duration = dp.minutes
            tailOffset = 1
          }
          DurationParse.Auto -> {
            if (!hasEndTimeTag) {
              return failDiagnostic(lineNum, rawLine, "Duration '$durCandidate' requires End=<time> or EndTime=<time>.")
            }
            tailOffset = 1
          }
          is DurationParse.InvalidDot -> {
            return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(dp.raw))
          }
          is DurationParse.Invalid -> {
            // If someone wrote Voice/Days directly without duration (e.g. 0m reminder or End=...)
            duration = if (hasEndTimeTag) null else 0
            tailOffset = 0
          }
        }
      } else if (!hasEndTimeTag) {
        duration = 0
      }

      var selectedDays = RoutineDay.allDays()
      var isVoiceEnabled = true
      var customMessage = "$name starting now."
      var endVoiceMessage = ""
      var assignedVoice = false
      var assignedEndVoice = false

      for (i in tailOffset until posAfterStart.size) {
        val t = posAfterStart[i].trim()
        if (t.isEmpty()) continue
        if (isStandaloneDaysToken(t, allowNone = false)) {
          selectedDays = parseDaysToken(t)
        } else if (!assignedVoice) {
          if (isExplicitVoiceOffToken(t)) {
            isVoiceEnabled = false
          } else {
            isVoiceEnabled = true
            customMessage = t
          }
          assignedVoice = true
        } else if (!assignedEndVoice) {
          endVoiceMessage = stripNamedMessagePrefix(t, "EndVoice", "EndMessage")
          assignedEndVoice = true
        }
      }

      return buildDynamicTaskDiagnostic(
        lineNum = lineNum,
        rawLine = rawLine,
        name = name,
        startMinutes = startMinutes,
        initialDuration = duration,
        initialEnableDnd = false,
        initialDndDelay = 0,
        initialSelectedDays = selectedDays,
        initialVoiceEnabled = isVoiceEnabled,
        initialCustomMessage = customMessage,
        initialEndVoiceMessage = endVoiceMessage,
        initialTolerance = 0,
        initialRestBuffer = 0,
        initialHighPriority = isHighPriorityInit,
        initialCategory = parsedCategoryInit,
        initialVoiceVolume = 1.0f,
        initialSoundEnabled = true,
        dynNamedTags = dynNamedTags
      )
    }

    // Legacy v2 path (or malformed first duration / unknown category)
    val startMinutes = timeAt2
    if (startMinutes != null && looksLikeMalformedDotDuration(tok1)) {
      return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(tok1))
    }

    val durParse = parseFlexibleDuration(tok1)
    var duration: Int? = null
    val hasDynEndTimeTag = (3 until tokens.size).any { idx ->
      val t = tokens[idx].trim()
      t.startsWith("EndTime=", ignoreCase = true) || t.startsWith("End=", ignoreCase = true)
    }
    when (durParse) {
      is DurationParse.Valid -> duration = durParse.minutes
      DurationParse.Auto -> {
        if (!hasDynEndTimeTag) {
          return failDiagnostic(lineNum, rawLine, "Duration '$tok1' requires End=<time> or EndTime=<time>.")
        }
      }
      is DurationParse.InvalidDot -> {
        return failDiagnostic(lineNum, rawLine, dotDurationErrorMessage(durParse.raw))
      }
      is DurationParse.Invalid -> {
        if (startMinutes != null) {
          return failDiagnostic(
            lineNum,
            rawLine,
            "Unknown category or invalid duration '${tokens[1]}'. Use a valid category (Work, Studying, etc.) or duration (45, 1.20, 1h 30m)."
          )
        }
        return failDiagnostic(
          lineNum,
          rawLine,
          "Invalid duration '${tokens[1]}'. Must be 0 or positive duration (e.g. 45, 1.20, 1h 30m)."
        )
      }
    }

    if (startMinutes == null) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "Invalid time '${tokens[2]}'. Format: 09:30, 14:15, or 9 AM / 2:30 PM."
      )
    }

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
    val enableDnd = dndToken in setOf("Y", "YES", "TRUE", "1")

    val daysToken = earlyDynPositional.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
      ?: dynNamedTags["days"]
      ?: "ALL"
    val parsedDays = parseDaysToken(daysToken)
    if (parsedDays.isEmpty()) {
      return failDiagnostic(lineNum, rawLine, "No valid days in '$daysToken'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL")
    }

    var isVoiceEnabled = true
    var customMessage = "$name starting now."
    if (earlyDynPositional.size >= 4) {
      isVoiceEnabled = earlyDynPositional[2].uppercase() in setOf("Y", "YES", "TRUE", "1")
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

    var tolerance = 0
    var restBuffer = 0
    if (dynamicTailTokens.isNotEmpty()) {
      val t7 = dynamicTailTokens[0].trim()
      if (t7.isNotEmpty()) {
        val parsedFlex = t7.toIntOrNull()
          ?: return failDiagnostic(lineNum, rawLine, "Invalid flexibility '$t7'. Expected 0–30 minutes (use SPLIT for Fluid Twins)")
        tolerance = parsedFlex.coerceIn(0, 30)
      }
      if (dynamicTailTokens.size > 1) {
        val rTok = dynamicTailTokens[1].trim()
        if (rTok.isNotEmpty()) {
          restBuffer = rTok.toIntOrNull()?.coerceIn(0, 30) ?: 0
        }
      }
    }

    var isHighPriority = false
    var parsedCategory = "general"
    var parsedVoiceVolume = 1.0f
    var parsedSoundEnabled = true
    var parsedDndDelayMinutes = 0
    var parsedEndVoiceMessage = ""

    if (dynamicTailTokens.size > 2) {
      isHighPriority = parsePriorityValue(dynamicTailTokens[2]) ?: false
    }
    if (dynamicTailTokens.size > 3) {
      val rawCat = dynamicTailTokens[3].trim()
      if (rawCat.isNotBlank()) {
        parsedCategory = resolveCategoryAlias(rawCat) ?: rawCat.lowercase()
      }
    }
    if (dynamicTailTokens.size > 4) {
      dynamicTailTokens[4].trim().removeSuffix("%").toIntOrNull()?.let {
        parsedVoiceVolume = it.coerceIn(0, 100) / 100f
      }
    }
    if (dynamicTailTokens.size > 5) {
      val soundTok = dynamicTailTokens[5].trim().uppercase()
      if (soundTok.isNotBlank()) {
        parsedSoundEnabled = soundTok in setOf("Y", "YES", "TRUE", "1")
      }
    }
    if (dynamicTailTokens.size > 6) {
      dynamicTailTokens[6].trim().toIntOrNull()?.let {
        parsedDndDelayMinutes = if (enableDnd) it.coerceIn(0, 25) else 0
      }
    }
    if (dynamicTailTokens.size > 7) {
      parsedEndVoiceMessage = stripNamedMessagePrefix(dynamicTailTokens[7], "EndVoice", "EndMessage")
    }

    return buildDynamicTaskDiagnostic(
      lineNum = lineNum,
      rawLine = rawLine,
      name = name,
      startMinutes = startMinutes,
      initialDuration = duration,
      initialEnableDnd = enableDnd,
      initialDndDelay = parsedDndDelayMinutes,
      initialSelectedDays = parsedDays,
      initialVoiceEnabled = isVoiceEnabled,
      initialCustomMessage = customMessage,
      initialEndVoiceMessage = parsedEndVoiceMessage,
      initialTolerance = tolerance,
      initialRestBuffer = restBuffer,
      initialHighPriority = isHighPriority,
      initialCategory = parsedCategory,
      initialVoiceVolume = parsedVoiceVolume,
      initialSoundEnabled = parsedSoundEnabled,
      dynNamedTags = dynNamedTags
    )
  }

  private fun buildDynamicTaskDiagnostic(
    lineNum: Int,
    rawLine: String,
    name: String,
    startMinutes: Int,
    initialDuration: Int?,
    initialEnableDnd: Boolean,
    initialDndDelay: Int,
    initialSelectedDays: Set<RoutineDay>,
    initialVoiceEnabled: Boolean,
    initialCustomMessage: String,
    initialEndVoiceMessage: String,
    initialTolerance: Int,
    initialRestBuffer: Int,
    initialHighPriority: Boolean,
    initialCategory: String,
    initialVoiceVolume: Float,
    initialSoundEnabled: Boolean,
    dynNamedTags: Map<String, String>
  ): ConsoleLineDiagnostic {
    var duration = initialDuration
    val dynEndTimeRes = resolveNamedEndTimeDuration(dynNamedTags, listOf("endtime", "end"), startMinutes)
    if (dynEndTimeRes.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, dynEndTimeRes.errorMessage)
    }
    if (dynEndTimeRes.computedDuration != null) {
      duration = dynEndTimeRes.computedDuration
    }
    val resolvedDuration = duration ?: 0

    var enableDnd = initialEnableDnd
    var dndDelayMinutes = initialDndDelay
    dynNamedTags["dnd"]?.let { rawDnd ->
      val (enabled, delay) = parseDndTag(rawDnd, enableDnd)
      enableDnd = enabled
      if (delay != null) dndDelayMinutes = delay
    }
    dynNamedTags["dnddelay"]?.toIntOrNull()?.let { dndDelayMinutes = it.coerceIn(0, 25) }

    var selectedDays = initialSelectedDays
    dynNamedTags["days"]?.let { dTok ->
      val parsed = parseDaysToken(dTok)
      if (parsed.isEmpty()) {
        return failDiagnostic(lineNum, rawLine, "No valid days in '$dTok'. Use Sat,Sun,Mon,Tue,Wed,Thu,Fri or ALL")
      }
      selectedDays = parsed
    }

    var isVoiceEnabled = initialVoiceEnabled
    dynNamedTags["voice"]?.let { isVoiceEnabled = parseBoolTag(it, isVoiceEnabled) }

    var tolerance = initialTolerance
    dynNamedTags["flex"]?.toIntOrNull()?.let { tolerance = it.coerceIn(0, 30) }

    var restBuffer = initialRestBuffer
    (dynNamedTags["rest"] ?: dynNamedTags["buffer"])?.toIntOrNull()?.let { restBuffer = it.coerceIn(0, 30) }

    var isHighPriority = initialHighPriority
    (dynNamedTags["priority"] ?: dynNamedTags["prio"])?.let {
      parsePriorityValue(it)?.let { p -> isHighPriority = p }
    }

    var parsedCategory = initialCategory
    (dynNamedTags["category"] ?: dynNamedTags["cat"])?.takeIf { it.isNotBlank() }?.let { rawCat ->
      parsedCategory = resolveCategoryAlias(rawCat)
        ?: return failDiagnostic(lineNum, rawLine, "Unknown category '$rawCat'.")
    }

    var parsedVoiceVolume = initialVoiceVolume
    dynNamedTags["vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.let {
      parsedVoiceVolume = it.coerceIn(0, 100) / 100f
    }

    var parsedSoundEnabled = initialSoundEnabled
    (dynNamedTags["alert"] ?: dynNamedTags["alerts"] ?: dynNamedTags["sound"])?.let { rawAlert ->
      val upper = rawAlert.trim().uppercase()
      when (upper) {
        "NONE", "SILENT", "MUTE" -> {
          parsedSoundEnabled = false
          if (upper == "NONE") isVoiceEnabled = false
        }
        "ALL", "BOTH" -> {
          parsedSoundEnabled = true
          isVoiceEnabled = true
        }
        else -> parsedSoundEnabled = parseBoolTag(rawAlert, parsedSoundEnabled)
      }
    }

    val parsedEndVoiceMessage = dynNamedTags["endvoice"] ?: dynNamedTags["endmessage"] ?: initialEndVoiceMessage

    var autoDeleteEnabled = false
    var autoDeleteDays = 7
    (dynNamedTags["del"] ?: dynNamedTags["autodelete"])?.let { rawDays ->
      val upperDel = rawDays.trim().uppercase()
      if (upperDel in setOf("N", "NO", "OFF", "FALSE")) {
        autoDeleteEnabled = false
      } else {
        val parsedDelDays = rawDays.toIntOrNull()
        if (parsedDelDays == null || parsedDelDays < 1) {
          return failDiagnostic(lineNum, rawLine, "Invalid AutoDelete value '$rawDays'. Expected Del=<1..365>.")
        }
        autoDeleteEnabled = true
        autoDeleteDays = parsedDelDays.coerceIn(1, 365)
      }
    }

    val enableHaptic = dynNamedTags["haptic"]?.let { parseBoolTag(it, true) } ?: true
    val notifTitle = dynNamedTags["notiftitle"] ?: name
    val notifBody = dynNamedTags["notifbody"] ?: initialCustomMessage
    val ringtoneTitle = (dynNamedTags["ringtone"] ?: dynNamedTags["ringtonetitle"])?.takeIf { it.isNotBlank() }
    val ringtoneUri = dynNamedTags["ringtoneuri"]?.takeIf { it.isNotBlank() }
    val pauseParse = parsePauseTag(dynNamedTags["pause"])
    if (pauseParse.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, pauseParse.errorMessage)
    }

    val isZeroDuration = resolvedDuration == 0
    val finalEnableDnd = if (isZeroDuration) false else enableDnd
    val finalDndDelay = if (isZeroDuration || !finalEnableDnd) 0 else dndDelayMinutes.coerceIn(0, 25)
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
      voiceMessage = initialCustomMessage,
      endVoiceMessage = finalEndVoice,
      enableDnd = finalEnableDnd,
      dndDelayMinutes = finalDndDelay,
      enableHaptic = enableHaptic,
      allowSplitting = true,
      isHighPriority = isHighPriority,
      selectedDays = selectedDays,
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

    return ConsoleLineDiagnostic(
      lineNumber = lineNum,
      rawLine = rawLine,
      isValid = true,
      parsedTask = task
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
   * and generates a context-aware inline syntax ghost prediction recommendation (v2.4).
   */
  fun getSyntaxPrediction(currentLine: String): String? {
    val trimmed = currentLine.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
      return null
    }

    val upper = trimmed.uppercase()
    val pipeCount = currentLine.count { it == '|' }
    val endsWithPipe = currentLine.trimEnd().endsWith("|")
    val endsWithSpace = currentLine.endsWith(" ")

    // ANCHOR branch
    if (upper.startsWith("ANCHOR")) {
      return when (pipeCount) {
        0 -> " | 2 | Morning Routine | 5 AM | 30 | Morning time | DND=0"
        1 -> if (endsWithPipe) " 2 | Morning Routine | 5 AM | 30 | Morning time | DND=0" else " | Morning Routine | 5 AM | 30 | Morning time | DND=0"
        2 -> if (endsWithPipe) " Morning Routine | 5 AM | 30 | Morning time | DND=0" else " | 5 AM | 30 | Morning time | DND=0"
        3 -> if (endsWithPipe) " 5 AM | 30 | Morning time | DND=0" else " | 30 | Morning time | DND=0"
        4 -> if (endsWithPipe) " 30 | Morning time | DND=0" else " | Morning time | DND=0"
        5 -> if (endsWithPipe) " Morning time | DND=0" else " | DND=0"
        6 -> if (endsWithPipe) " DND=0" else null
        else -> null
      }
    }

    // SPLIT / TWIN branch
    if (upper.startsWith("SPLIT") || upper.startsWith("TWIN")) {
      return when (pipeCount) {
        0 -> " | work | 3.00 | Morning Focus | 9 AM | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5"
        1 -> if (endsWithPipe) " work | 3.00 | Morning Focus | 9 AM | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5" else " | 3.00 | Morning Focus | 9 AM | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5"
        2 -> if (endsWithPipe) " 3.00 | Morning Focus | 9 AM | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5" else " | Morning Focus | 9 AM | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5"
        3 -> if (endsWithPipe) " Morning Focus | 9 AM | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5" else " | 9 AM | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5"
        4 -> if (endsWithPipe) " 9 AM | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5" else " | 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5"
        5 -> if (endsWithPipe) " 1.30 | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5" else " | Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5"
        6 -> if (endsWithPipe) " Sprint 1 | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5" else " | Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5"
        7 -> if (endsWithPipe) " Afternoon Review | 2 PM | 1.30 | Sprint 2 | DND=5" else " | 2 PM | 1.30 | Sprint 2 | DND=5"
        8 -> if (endsWithPipe) " 2 PM | 1.30 | Sprint 2 | DND=5" else " | 1.30 | Sprint 2 | DND=5"
        9 -> if (endsWithPipe) " 1.30 | Sprint 2 | DND=5" else " | Sprint 2 | DND=5"
        10 -> if (endsWithPipe) " Sprint 2 | DND=5" else " | DND=5"
        11 -> if (endsWithPipe) " DND=5" else null
        else -> null
      }
    }

    // Standard Form-Aligned DYNAMIC branch: Name | work | 9 AM | 45 | Focus session | DND=0
    return when (pipeCount) {
      0 -> " | work | 9 AM | 45 | Focus session | DND=0"
      1 -> if (endsWithPipe) " work | 9 AM | 45 | Focus session | DND=0"
           else if (endsWithSpace) "| 9 AM | 45 | Focus session | DND=0"
           else " | 9 AM | 45 | Focus session | DND=0"
      2 -> if (endsWithPipe) " 9 AM | 45 | Focus session | DND=0"
           else if (endsWithSpace) "| 45 | Focus session | DND=0"
           else " | 45 | Focus session | DND=0"
      3 -> if (endsWithPipe) " 45 | Focus session | DND=0"
           else if (endsWithSpace) "| Focus session | DND=0"
           else " | Focus session | DND=0"
      4 -> if (endsWithPipe) " Focus session | DND=0"
           else if (endsWithSpace) "| DND=0"
           else " | DND=0"
      5 -> if (endsWithPipe) " DND=0" else null
      else -> null
    }
  }

  /**
   * Lossless concise v2.4 export in Form-Aligned syntax (no # comments or blank lines).
   * Preserves originalStartTimeMinute and originalDurationMinutes and round-trips cleanly via parse().
   */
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
      val parts = mutableListOf(
        "ANCHOR",
        slot.toString(),
        title,
        timeStr,
        duration.toString()
      )

      if (anchor.isVoiceEnabled) {
        if (anchor.voiceMessage.isNotBlank()) {
          parts.add(anchor.voiceMessage)
        }
      } else {
        if (anchor.voiceMessage.isNotBlank() && anchor.voiceMessage != "$title starting now.") {
          parts.add(anchor.voiceMessage)
        }
        parts.add("Voice=N")
      }

      if (anchor.selectedDays.size != 7) {
        parts.add(formatDaysToken(anchor.selectedDays))
      }

      if (anchor.enableDnd) {
        parts.add("DND=${anchor.dndDelayMinutes.coerceIn(0, 25)}")
      }

      if (!anchor.isSoundAlertEnabled) {
        parts.add("Alert=N")
      }

      val volPct = (anchor.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
      if (volPct != 100) {
        parts.add("Vol=$volPct")
      }

      if (duration > 0 && anchor.endVoiceMessage.isNotEmpty()) {
        parts.add("EndVoice=${anchor.endVoiceMessage}")
      }

      if (slot == 3) {
        anchor.fridayTitle?.takeIf { it.isNotBlank() }?.let { parts.add("FriTitle=$it") }
        anchor.fridayStartTimeMinute?.let { parts.add("FriStart=${RoutineTask.formatTime24(it)}") }
        anchor.fridayDurationMinutes?.let { parts.add("FriDur=$it") }
        anchor.fridayVoiceMessage?.takeIf { it.isNotEmpty() }?.let { parts.add("FriVoice=$it") }
        anchor.fridayEndVoiceMessage?.takeIf { it.isNotEmpty() }?.let { parts.add("FriEndVoice=$it") }
      }

      val optTags = formatOptionalTaskTags(
        task = anchor,
        defaultNotifTitle = "",
        defaultNotifBody = ""
      )
      var line = parts.joinToString(" | ")
      line += optTags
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
            val cat = p1.category?.trim()?.lowercase()?.ifBlank { null } ?: "general"

            val parts = mutableListOf("SPLIT")
            if (p1.isHighPriority) parts.add("P1")
            parts.add(cat)
            parts.add(pool.toString())
            parts.add(p1.title)
            parts.add(p1Start)
            parts.add(p1BirthDur.toString())
            if (p1.voiceMessage.isNotBlank()) parts.add(p1.voiceMessage)
            parts.add(p2.title)
            parts.add(p2Start)
            parts.add(p2BirthDur.toString())
            if (p2.voiceMessage.isNotBlank()) parts.add(p2.voiceMessage)

            if (p1.selectedDays.size != 7) {
              parts.add(formatDaysToken(p1.selectedDays))
            }
            if (p1.enableDnd) {
              parts.add("DND=${p1.dndDelayMinutes.coerceIn(0, 25)}")
            }
            val flex = maxOf(p1.toleranceMinutes, p1.customFlexibilityMinutes).coerceIn(0, 30)
            if (flex > 0) parts.add("Flex=$flex")
            val rest = p1.interTaskBufferMinutes.coerceIn(0, 30)
            if (rest > 0) parts.add("Rest=$rest")
            val p1Safety = p1.fluidSafetyFloorMinutes.coerceIn(0, p1BirthDur)
            if (p1Safety > 0) parts.add("P1Safety=$p1Safety")
            val p2Safety = p2.fluidSafetyFloorMinutes.coerceIn(0, p2BirthDur)
            if (p2Safety > 0) parts.add("P2Safety=$p2Safety")

            if (!p1.isVoiceEnabled) {
              parts.add("P1Voice=N")
            } else if (p1.voiceMessage.isBlank()) {
              parts.add("P1Voice=Y")
            }
            if (!p2.isVoiceEnabled) {
              parts.add("P2Voice=N")
            } else if (p2.voiceMessage.isBlank()) {
              parts.add("P2Voice=Y")
            }

            val p1VolPct = (p1.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
            if (p1VolPct != 100) parts.add("P1Vol=$p1VolPct")
            val p2VolPct = (p2.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
            if (p2VolPct != 100) parts.add("P2Vol=$p2VolPct")

            if (!p1.isSoundAlertEnabled) parts.add("Alert=N")
            if (p1.endVoiceMessage.isNotEmpty()) parts.add("P1EndVoice=${p1.endVoiceMessage}")
            if (p2.endVoiceMessage.isNotEmpty()) parts.add("P2EndVoice=${p2.endVoiceMessage}")

            var line = parts.joinToString(" | ")
            line += formatOptionalTaskTags(
              task = p1,
              defaultNotifTitle = p1.title,
              defaultNotifBody = p1.voiceMessage
            )
            sb.appendLine(line)
            continue
          }
        }

        val title = task.title
        val duration = task.originalDurationMinutes ?: task.durationMinutes
        val timeStr = RoutineTask.formatTime24(task.originalStartTimeMinute ?: task.startTimeMinute)
        val cat = task.category?.trim()?.lowercase()?.ifBlank { null } ?: "general"

        val parts = mutableListOf(title)
        if (task.isHighPriority) parts.add("P1")
        parts.add(cat)
        parts.add(timeStr)
        parts.add(duration.toString())

        if (task.isVoiceEnabled) {
          if (task.voiceMessage.isNotBlank()) {
            parts.add(task.voiceMessage)
          }
        } else {
          if (task.voiceMessage.isNotBlank() && task.voiceMessage != "$title starting now.") {
            parts.add(task.voiceMessage)
          }
          parts.add("Voice=N")
        }

        if (duration > 0 && task.endVoiceMessage.isNotEmpty()) {
          parts.add("EndVoice=${task.endVoiceMessage}")
        }
        if (task.selectedDays.size != 7) {
          parts.add(formatDaysToken(task.selectedDays))
        }
        if (duration > 0 && task.enableDnd) {
          parts.add("DND=${task.dndDelayMinutes.coerceIn(0, 25)}")
        }
        val flex = if (duration <= 0) 0 else task.toleranceMinutes.coerceAtLeast(task.customFlexibilityMinutes).coerceIn(0, 30)
        if (flex > 0) parts.add("Flex=$flex")
        val rest = if (duration <= 0) 0 else task.interTaskBufferMinutes.coerceIn(0, 30)
        if (rest > 0) parts.add("Rest=$rest")
        val volPct = (task.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
        if (volPct != 100) parts.add("Vol=$volPct")
        if (!task.isSoundAlertEnabled) parts.add("Alert=N")
        if (duration <= 0 && task.isAutoDeleteEnabled) {
          parts.add("Del=${task.autoDeleteDays.coerceIn(1, 365)}")
        }

        var line = parts.joinToString(" | ")
        line += formatOptionalTaskTags(
          task = task,
          defaultNotifTitle = task.title,
          defaultNotifBody = task.voiceMessage
        )
        sb.appendLine(line)
      }
    }

    return sb.toString().trimEnd()
  }

  private val KNOWN_NAMED_TAG_KEYS = setOf(
    "endtime", "end", "p1endtime", "p1end", "p2endtime", "p2end", "friendtime", "friend",
    "haptic", "notiftitle", "notifbody",
    "ringtonetitle", "ringtoneuri", "ringtone",
    "pause", "dnddelay", "flex", "rest", "buffer", "priority", "prio", "category", "cat",
    "vol", "p1vol", "p2vol", "sound", "alert", "alerts", "dnd", "days",
    "voice", "p1voice", "p2voice", "p1safety", "p2safety", "autodelete", "del",
    "endmessage", "endvoice", "friendmessage", "friendvoice",
    "p1endmessage", "p1endvoice", "p2endmessage", "p2endvoice",
    "frititle", "fristart", "fridur", "frivoice"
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
      val endMin = parseFlexibleTime(raw)
        ?: return EndTimeResolution(errorMessage = "Invalid $key '$raw'. Expected HH:mm or 5:30 PM.")
      val dur = ((endMin - startMinutes) + 1440) % 1440
      return EndTimeResolution(computedDuration = dur)
    }
    return EndTimeResolution()
  }

  private fun parseDndTag(raw: String, fallbackEnable: Boolean): Pair<Boolean, Int?> {
    val trimmed = raw.trim()
    val asInt = trimmed.toIntOrNull()
    if (asInt != null) {
      return true to asInt.coerceIn(0, 25)
    }
    val upper = trimmed.uppercase()
    return when (upper) {
      "Y", "YES", "TRUE", "ON" -> true to null
      "N", "NO", "FALSE", "OFF" -> false to 0
      else -> fallbackEnable to null
    }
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
      "Y", "YES", "TRUE", "1", "ON" -> true
      "N", "NO", "FALSE", "0", "OFF" -> false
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
