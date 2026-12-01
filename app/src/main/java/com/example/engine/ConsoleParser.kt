package com.example.engine

import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskType
import com.example.ui.theme.RoutineDomainPalette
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
  val successCount: Int,
  val parsedSlot3Regular: Boolean = false,
  val parsedSlot3Friday: Boolean = false
)

object ConsoleParser {

  // Default is clean and empty so no dummy tasks are accidentally committed
  const val DEFAULT_CONSOLE_TEMPLATE = ""

  // Sample template showcasing user's circadian routine in v2.5 tag-free positional syntax
  val SAMPLE_SNIPPET = """
A | 1 | রাতের ঘুম | 6:00 | শুভ রাত্রি। |  | Sound | 0 | D
A | 2 | ফজরের সালাত | 5:40 AM | 20 | ফজরের সালাতের সময়। |  | Sound | 5 | D
A | 3 | জোহরের সালাত | 1:25 PM | 25 | জোহরের সালাতের সময়। |  | Sound | 5 | D
A | 3 | Fri | জুমার সালাত | 12:30 PM | 2:00 | জুমার সালাতের সময়। |  | Sound | 5 | Fri
A | 4 | আসরের সালাত | 4:15 PM | 15 | আসরের সালাতের সময়। |  | Sound | 5 | D
A | 5 | ফ্রি টাইম | বিকেলের ফ্রি টাইম। |  | Sound | N | D
A | 6 | মাগরিবের সালাত | 5:25 PM | 20 | মাগরিবের সালাতের সময়। |  | Sound | 5 | D
A | 7 | এশার সালাত | 7:45 PM | 25 | এশার সালাতের সময়। |  | Sound | 5 | D
ঘুম থেকে ওঠা | General | 5:00 AM | 25 | ঘুম থেকে ওঠার সময়। |  | 5 | 0 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
ফজর প্রস্তুতি | General | 5:25 AM | 15 | ফজরের প্রস্তুতি নিন। |  | 5 | 0 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
শরীরচর্চা | Training | 6:05 AM | 40 | শরীরচর্চা শুরু করুন। |  | 10 | 5 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
সকালের নাস্তা ও প্রস্তুতি | Eating | 6:50 AM | 45 | সকালের নাস্তা সেরে নিন। |  | 10 | 5 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
P | কোর ফোকাস ব্লক ১ | Work | 7:45 AM | 2:30 | প্রথম ফোকাস সেশন শুরু। |  | 15 | 5 | Sound | 0 | Sat,Sun,Mon,Tue,Wed,Thu
হালকা রিফ্রেশমেন্ট | Break | 10:20 AM | 20 | কিছুটা বিশ্রাম নিন। |  | 5 | 5 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
P | কোর ফোকাস ব্লক ২ | Work | 10:45 AM | 2:40 | দ্বিতীয় ফোকাস সেশন শুরু। |  | 15 | 0 | Sound | 0 | Sat,Sun,Mon,Tue,Wed,Thu
দুপুরের খাবার ও বিশ্রাম | Eating | 1:55 PM | 1:00 | খাবার ও কাইলুলাহ বিশ্রাম। |  | 15 | 5 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
বিকেলের স্টাডি ও স্কিল | Studying | 3:00 PM | 1:15 | স্কিল প্র্যাকটিস ও পড়াশোনা। |  | 10 | 0 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
P | সন্ধ্যার কোডিং ও প্রজেক্ট | Work | 5:50 PM | 1:55 | সন্ধ্যার কোডিং ও প্রজেক্ট কাজ। |  | 15 | 0 | Sound | 0 | Sat,Sun,Mon,Tue,Wed,Thu
রাতের খাবার ও পরিবার | Home & Family | 8:15 PM | 50 | রাতের খাবার ও পারিবারিক সময়। |  | 10 | 5 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
দিনের পর্যালোচনা ও পরিকল্পনা | Personal Goals | 9:10 PM | 45 | সারাদিনের পর্যালোচনা। |  | 10 | 5 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
ঘুমের প্রস্তুতি | Sleep | 10:00 PM | 1:00 | স্ক্রিন বন্ধ করে ঘুমের প্রস্তুতি। |  | 15 | 0 | Sound | N | Sat,Sun,Mon,Tue,Wed,Thu
ঘুম থেকে ওঠা | General | 5:00 AM | 25 | ঘুম থেকে ওঠার সময়। |  | 5 | 0 | Sound | N | Fri
ফজর প্রস্তুতি | General | 5:25 AM | 15 | ফজরের প্রস্তুতি নিন। |  | 5 | 0 | Sound | N | Fri
সূরা কাহাফ তিলাওয়াত ও জিকির | Reading | 6:05 AM | 1:00 | সূরা কাহাফ ও জিকির তিলাওয়াত। |  | 10 | 5 | Sound | N | Fri
সকালের নাস্তা ও বিশ্রাম | Eating | 7:15 AM | 1:00 | সকালের নাস্তা ও বিশ্রাম। |  | 15 | 5 | Sound | N | Fri
P | ব্যক্তিগত প্রজেক্ট ও গবেষণা | Studying | 8:30 AM | 2:00 | ব্যক্তিগত প্রজেক্ট ও গবেষণা কাজ। |  | 15 | 5 | Sound | 0 | Fri
জুমার প্রস্তুতি ও গোসল | General | 11:15 AM | 1:00 | জুমার সালাতের প্রস্তুতি ও গোসল। |  | 10 | 5 | Sound | N | Fri
জুমার দুপুরের খাবার ও বিশ্রাম | Eating | 2:35 PM | 1:00 | জুমার দুপুরের খাবার ও বিশ্রাম। |  | 10 | 5 | Sound | N | Fri
পারিবারিক আলোচনা ও বই পড়া | Home & Family | 3:40 PM | 35 | পারিবারিক আলোচনা ও বই পড়া। |  | 5 | 0 | Sound | N | Fri
P | সাপ্তাহিক পর্যালোচনা ও পরিকল্পনা | Personal Goals | 5:50 PM | 1:55 | সাপ্তাহিক পর্যালোচনা ও পরিকল্পনা। |  | 15 | 0 | Sound | N | Fri
রাতের খাবার ও আড্ডা | Home & Family | 8:15 PM | 50 | রাতের খাবার ও পারিবারিক সময়। |  | 10 | 5 | Sound | N | Fri
পরবর্তী সপ্তাহের প্রস্তুতি ও বই | Reading | 9:10 PM | 50 | বই পড়া ও প্রস্তুতি। |  | 10 | 5 | Sound | N | Fri
ঘুমের প্রস্তুতি | Sleep | 10:05 PM | 55 | ঘুমের প্রস্তুতি নিন। |  | 10 | 0 | Sound | N | Fri
  """.trimIndent()

  private val COLON_DUR_REGEX = Regex("^(\\d+):(\\d{1,2})$")
  private val HM_REGEX = Regex("^(\\d+)\\s*h\\s*(?:(\\d{1,2})\\s*m)?$", RegexOption.IGNORE_CASE)
  private val M_ONLY_REGEX = Regex("^(\\d+)\\s*m$", RegexOption.IGNORE_CASE)
  private val INT_ONLY_REGEX = Regex("^\\d+$")
  private val SIGNED_MIN_REGEX = Regex("^-?\\d+(?:\\s*m)?$", RegexOption.IGNORE_CASE)

  fun parseFlexibleTime(input: String): Int? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null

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
      if (hourStr.isEmpty() || minStr.length !in 1..2 || !hourStr.all { it.isDigit() } || !minStr.all { it.isDigit() }) {
        return null
      }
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
      if (numericPart.isEmpty() || !numericPart.all { it.isDigit() }) return null
      var hours = numericPart.toIntOrNull() ?: return null
      if (hours !in 1..12) return null
      if (hasAm && hours == 12) hours = 0
      else if (hasPm && hours < 12) hours += 12
      return hours * 60
    }

    return null
  }

  fun parseDurationValue(raw: String, isSplitTotalPool: Boolean = false): Int? {
    val t = raw.trim()
    if (t.isEmpty()) return null

    COLON_DUR_REGEX.matchEntire(t)?.let { m ->
      val h = m.groupValues[1].toIntOrNull() ?: return null
      val mins = m.groupValues[2].toIntOrNull() ?: return null
      if (h < 0 || mins !in 0..59) return null
      return h * 60 + mins
    }

    HM_REGEX.matchEntire(t)?.let { m ->
      val h = m.groupValues[1].toIntOrNull() ?: return null
      val minsStr = m.groupValues[2]
      val mins = if (minsStr.isEmpty()) 0 else (minsStr.toIntOrNull() ?: return null)
      if (h < 0 || mins !in 0..59) return null
      return h * 60 + mins
    }

    M_ONLY_REGEX.matchEntire(t)?.let { m ->
      return m.groupValues[1].toIntOrNull()?.takeIf { it >= 0 }
    }

    INT_ONLY_REGEX.matchEntire(t)?.let {
      val n = t.toIntOrNull() ?: return null
      if (n < 0) return null
      return if (isSplitTotalPool && n in 1..12) n * 60 else n
    }

    return null
  }

  fun resolveCategoryAlias(raw: String, allowSinglePForPersonalGoals: Boolean = false): String? {
    val key = raw.trim()
      .lowercase()
      .replace("&", " and ")
      .replace("_", " ")
      .replace("-", " ")
      .replace(Regex("\\s+"), " ")
      .trim()
    if (key == "p") {
      return if (allowSinglePForPersonalGoals) "goals" else null
    }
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

  private val SILENT_MODIFIER_KEYS = setOf(
    "vol", "p1vol", "p2vol",
    "pause", "haptic",
    "ringtone", "ringtonetitle", "ringtoneuri",
    "notiftitle", "notifbody"
  )

  private val REMOVED_TAG_KEYS = setOf(
    "dnd", "dnddelay", "flex", "rest", "buffer",
    "del", "autodelete", "end", "endtime",
    "p1end", "p1endtime", "p2end", "p2endtime",
    "endvoice", "endmessage", "friend", "friendtime",
    "frititle", "fristart", "fridur", "frivoice",
    "friendvoice", "friendmessage", "p1endvoice", "p1endmessage",
    "p2endvoice", "p2endmessage", "days", "alert", "alerts",
    "sound", "voice", "p1voice", "p2voice",
    "p1safety", "p2safety", "priority", "prio", "category", "cat"
  )

  private fun parsePriorityPrefix(raw: String): Boolean? {
    return when (raw.trim().uppercase()) {
      "P", "PRIORITY", "HIGH", "HI", "URGENT", "P1" -> true
      "NORMAL", "NORM", "STANDARD", "STD", "P2" -> false
      else -> null
    }
  }

  private fun isStandaloneDaysToken(raw: String, allowNone: Boolean = true): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    val upper = trimmed.uppercase()
    if (upper in setOf("D", "DAILY", "ALL", "*", "WEEKDAYS", "WEEKENDS")) return true
    if (allowNone && upper == "NONE") return true
    val parts = trimmed.split(",").map { it.trim() }
    if (parts.isEmpty()) return false
    return parts.all { RoutineDay.fromString(it) != null }
  }

  private fun parseDaysToken(token: String): Set<RoutineDay> {
    val upper = token.uppercase().trim()
    if (upper in setOf("D", "ALL", "DAILY", "*")) {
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
    if (upper == "NONE") {
      return emptySet()
    }
    val dayStrings = token.split(",").map { it.trim() }
    val result = mutableSetOf<RoutineDay>()
    for (ds in dayStrings) {
      RoutineDay.fromString(ds)?.let { result.add(it) }
    }
    return result
  }

  private fun isUnambiguousNotifToken(raw: String): Boolean =
    raw.trim().uppercase() in setOf("SOUND", "ALERT", "ALERTS", "SILENT", "MUTE", "ON", "OFF")

  private fun isBoolLikeNotifToken(raw: String): Boolean =
    raw.trim().uppercase() in setOf("Y", "YES", "TRUE", "1", "N", "NO", "FALSE", "0")

  private fun parseNotifToken(raw: String): Boolean? {
    return when (raw.trim().uppercase()) {
      "SOUND", "ALERT", "ALERTS", "ON", "Y", "YES", "TRUE", "1", "ALL", "BOTH" -> true
      "SILENT", "MUTE", "OFF", "N", "NO", "FALSE", "0", "NONE" -> false
      else -> null
    }
  }

  private fun parseAutoDndToken(raw: String): Pair<Boolean, Int>? {
    val trimmed = raw.trim()
    val upper = trimmed.uppercase()
    if (upper in setOf("N", "NO", "OFF", "FALSE")) return false to 0
    if (upper in setOf("Y", "YES", "ON", "TRUE", "DND")) return true to 0
    val cleanNum = if (upper.endsWith("M") && upper.dropLast(1).all { it.isDigit() || it == '-' }) {
      upper.dropLast(1).trim()
    } else {
      trimmed
    }
    val asInt = cleanNum.toIntOrNull() ?: return null
    if (asInt !in 0..25) return null
    return true to asInt
  }

  private fun isAutoDndToken(raw: String): Boolean = parseAutoDndToken(raw) != null

  private fun parseNonNegativeIntMinutes(raw: String): Int? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    val clean = if (t.endsWith("m", ignoreCase = true)) t.dropLast(1).trim() else t
    if (clean.startsWith("-")) return null
    return clean.toIntOrNull()
  }

  private fun checkRemovedTags(tokens: List<String>): String? {
    for (tok in tokens) {
      val trimmed = tok.trim()
      val eqIdx = trimmed.indexOf('=')
      if (eqIdx > 0) {
        val key = trimmed.substring(0, eqIdx).trim().lowercase()
        if (key in REMOVED_TAG_KEYS) {
          return "Tag '$trimmed' is removed in v2.5. Use tag-free positional fields instead."
        }
      }
    }
    return null
  }

  private fun extractSilentModifiers(tokens: List<String>): Pair<Map<String, String>, List<String>> {
    val modifiers = linkedMapOf<String, String>()
    val positional = mutableListOf<String>()
    for (tok in tokens) {
      val trimmed = tok.trim()
      val eqIdx = trimmed.indexOf('=')
      if (eqIdx > 0) {
        val key = trimmed.substring(0, eqIdx).trim().lowercase()
        if (key in SILENT_MODIFIER_KEYS) {
          modifiers[key] = trimmed.substring(eqIdx + 1).trim()
          continue
        }
      }
      positional.add(tok)
    }
    return modifiers to positional
  }

  private data class TrailingScheduleFlags(
    val coreTokens: List<String>,
    val isSoundAlertEnabled: Boolean = true,
    val enableDnd: Boolean = false,
    val dndDelayMinutes: Int = 0,
    val selectedDays: Set<RoutineDay> = RoutineDay.allDays(),
    val errorMessage: String? = null
  )

  private fun extractNotifDndDaysFromRight(
    tokens: List<String>,
    allowNoneDays: Boolean,
    allowTrailingNumericAutoDndWithoutNotif: Boolean
  ): TrailingScheduleFlags {
    var working = tokens.toMutableList()
    var selectedDays = RoutineDay.allDays()
    var isSoundAlertEnabled = true
    var enableDnd = false
    var dndDelayMinutes = 0

    // 1. Optional [Days] at the rightmost non-blank slot
    if (working.isNotEmpty() && working.last().isNotBlank() && isStandaloneDaysToken(working.last(), allowNone = allowNoneDays)) {
      val daysRaw = working.removeAt(working.lastIndex)
      selectedDays = parseDaysToken(daysRaw)
    }

    // 2. Find explicit [Notif] token (Sound/Mute/Alert/Silent) or bool [Notif] followed by [AutoDND]
    var notifIdx = -1
    for (i in working.indices.reversed()) {
      val tok = working[i].trim()
      if (tok.isEmpty()) continue
      if (isUnambiguousNotifToken(tok)) {
        notifIdx = i
        break
      }
      if (isBoolLikeNotifToken(tok) && i == working.size - 2 && isAutoDndToken(working[i + 1])) {
        notifIdx = i
        break
      }
    }

    if (notifIdx != -1) {
      val notifVal = parseNotifToken(working[notifIdx])
      if (notifVal != null) {
        isSoundAlertEnabled = notifVal
      }
      val afterNotif = working.subList(notifIdx + 1, working.size)
      if (afterNotif.size > 1) {
        return TrailingScheduleFlags(
          coreTokens = working,
          errorMessage = "Unexpected extra field after Notification '${working[notifIdx]}'. Expected optional [AutoDND] then [Days]."
        )
      }
      if (afterNotif.size == 1) {
        val dndTok = afterNotif[0].trim()
        if (dndTok.isNotEmpty()) {
          val parsedDnd = parseAutoDndToken(dndTok)
            ?: return TrailingScheduleFlags(
              coreTokens = working,
              errorMessage = "Invalid AutoDND '$dndTok'. Use N, DND, or 0..25 minutes."
            )
          enableDnd = parsedDnd.first
          dndDelayMinutes = parsedDnd.second
        }
      }
      working = working.subList(0, notifIdx).toMutableList()
    } else if (working.isNotEmpty()) {
      val lastTrimmed = working.last().trim()
      if (lastTrimmed.equals("DND", ignoreCase = true) ||
        lastTrimmed.equals("N", ignoreCase = true) ||
        lastTrimmed.equals("NO", ignoreCase = true) ||
        lastTrimmed.equals("Y", ignoreCase = true) ||
        lastTrimmed.equals("YES", ignoreCase = true) ||
        (allowTrailingNumericAutoDndWithoutNotif && SIGNED_MIN_REGEX.matches(lastTrimmed))
      ) {
        val parsedDnd = parseAutoDndToken(lastTrimmed)
          ?: return TrailingScheduleFlags(
            coreTokens = working,
            errorMessage = "Invalid AutoDND '$lastTrimmed'. Use N, DND, or 0..25 minutes."
          )
        enableDnd = parsedDnd.first
        dndDelayMinutes = parsedDnd.second
        working.removeAt(working.lastIndex)
      }
    }

    return TrailingScheduleFlags(
      coreTokens = working,
      isSoundAlertEnabled = isSoundAlertEnabled,
      enableDnd = enableDnd,
      dndDelayMinutes = dndDelayMinutes,
      selectedDays = selectedDays
    )
  }

  fun parse(text: String): ConsoleParseResult {
    val lines = text.lines()
    val diagnostics = mutableListOf<ConsoleLineDiagnostic>()
    val validTasks = mutableListOf<RoutineTask>()
    val rawAnchors = mutableListOf<RoutineTask>()
    var slot3RegularAnchor: RoutineTask? = null
    var slot3FridayAnchor: RoutineTask? = null
    var parsedSlot3Regular = false
    var parsedSlot3Friday = false

    for ((index, rawLine) in lines.withIndex()) {
      val lineNum = index + 1
      val trimmed = rawLine.trim()

      if (trimmed.isEmpty() || trimmed.startsWith("//") || trimmed.startsWith("#")) {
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
      val (silentModifiers, allPositional) = extractSilentModifiers(rawTokens)
      if (allPositional.isEmpty()) {
        diagnostics.add(failDiagnostic(lineNum, rawLine, "Empty directive line."))
        continue
      }

      val removedTagErr = checkRemovedTags(allPositional)
      if (removedTagErr != null) {
        diagnostics.add(failDiagnostic(lineNum, rawLine, removedTagErr))
        continue
      }

      val firstUpper = allPositional[0].uppercase()

      // DIRECTIVE 1: ANCHOR (A | Slot | ... or ANCHOR | Slot | ...)
      if (firstUpper == "ANCHOR" || firstUpper == "A") {
        val anchorOutcome = parseAnchorLine(lineNum, rawLine, allPositional, silentModifiers)
        diagnostics.add(anchorOutcome.diagnostic)
        val anchor = anchorOutcome.diagnostic.parsedTask
        if (anchorOutcome.diagnostic.isValid && anchor != null) {
          if (anchor.slotNumber == 3) {
            if (anchorOutcome.isSlot3Friday) {
              parsedSlot3Friday = true
              slot3FridayAnchor = anchor
            } else {
              parsedSlot3Regular = true
              slot3RegularAnchor = anchor
            }
          } else {
            rawAnchors.add(anchor)
          }
        }
        continue
      }

      // Check optional Priority prefix: [P |] before Split or Dynamic
      var isHighPriority = false
      var cmdTokens = allPositional
      val prioCheck = parsePriorityPrefix(allPositional[0])
      if (prioCheck != null) {
        val nextIsSplit = allPositional.getOrNull(1)?.uppercase() in setOf("SPLIT", "S")
        val isSingleP = firstUpper == "P"
        val looksLikeDynamicWithPrio = allPositional.size >= 5 &&
          resolveCategoryAlias(allPositional[2], allowSinglePForPersonalGoals = false) != null &&
          parseFlexibleTime(allPositional[3]) != null
        if (nextIsSplit || isSingleP || looksLikeDynamicWithPrio) {
          isHighPriority = prioCheck
          cmdTokens = allPositional.drop(1)
        }
      }

      if (cmdTokens.isEmpty()) {
        diagnostics.add(failDiagnostic(lineNum, rawLine, "Missing task or directive after Priority marker."))
        continue
      }

      val cmdUpper = cmdTokens[0].uppercase()
      if (cmdUpper == "ANCHOR" || cmdUpper == "A") {
        diagnostics.add(failDiagnostic(lineNum, rawLine, "Anchors do not take Priority prefix. Start with 'A | Slot | ...'."))
        continue
      }

      // DIRECTIVE 2: SPLIT (S | ... or SPLIT | ...)
      if (cmdUpper == "SPLIT" || cmdUpper == "S") {
        val (diag, twinPair) = parseSplitLine(
          lineNum = lineNum,
          rawLine = rawLine,
          isHighPriority = isHighPriority,
          tokens = cmdTokens.drop(1),
          silentModifiers = silentModifiers
        )
        diagnostics.add(diag)
        if (diag.isValid) {
          validTasks.addAll(twinPair)
        }
        continue
      }

      // DIRECTIVE 3: DYNAMIC (Format A 0m Reminder / Format B Timed Task)
      val diag = parseDynamicLine(
        lineNum = lineNum,
        rawLine = rawLine,
        isHighPriority = isHighPriority,
        tokens = cmdTokens,
        silentModifiers = silentModifiers
      )
      diagnostics.add(diag)
      if (diag.isValid && diag.parsedTask != null) {
        validTasks.add(diag.parsedTask)
      }
    }

    // Merge Slot 3 Regular + Slot 3 Friday if both appeared in the script
    val finalAnchors = rawAnchors.toMutableList()
    if (slot3RegularAnchor != null && slot3FridayAnchor != null) {
      val mergedSlot3 = slot3RegularAnchor.copy(
        category = "anchor",
        isVoiceEnabled = slot3RegularAnchor.isVoiceEnabled || slot3FridayAnchor.isVoiceEnabled,
        fridayTitle = slot3FridayAnchor.fridayTitle,
        fridayStartTimeMinute = slot3FridayAnchor.fridayStartTimeMinute,
        fridayDurationMinutes = slot3FridayAnchor.fridayDurationMinutes,
        fridayVoiceMessage = slot3FridayAnchor.fridayVoiceMessage,
        fridayEndVoiceMessage = slot3FridayAnchor.fridayEndVoiceMessage
      )
      finalAnchors.add(mergedSlot3)
    } else if (slot3RegularAnchor != null) {
      finalAnchors.add(slot3RegularAnchor)
    } else if (slot3FridayAnchor != null) {
      finalAnchors.add(slot3FridayAnchor)
    }
    finalAnchors.sortBy { it.slotNumber ?: Int.MAX_VALUE }

    val sleepAnchor = finalAnchors.firstOrNull { it.slotNumber == 1 }
    val errors = diagnostics.count { !it.isValid }
    return ConsoleParseResult(
      diagnostics = diagnostics,
      validTasks = validTasks,
      parsedAnchors = finalAnchors,
      backupSleepMinutes = sleepAnchor?.durationMinutes,
      backupBufferMinutes = null,
      errorCount = errors,
      successCount = validTasks.size + finalAnchors.size,
      parsedSlot3Regular = parsedSlot3Regular,
      parsedSlot3Friday = parsedSlot3Friday
    )
  }

  private fun failDiagnostic(lineNum: Int, rawLine: String, msg: String): ConsoleLineDiagnostic =
    ConsoleLineDiagnostic(
      lineNumber = lineNum,
      rawLine = rawLine,
      isValid = false,
      errorMessage = msg
    )

  private data class AnchorParseOutcome(
    val diagnostic: ConsoleLineDiagnostic,
    val isSlot3Friday: Boolean = false
  )

  private fun parseAnchorLine(
    lineNum: Int,
    rawLine: String,
    posTokens: List<String>,
    silentModifiers: Map<String, String>
  ): AnchorParseOutcome {
    if (posTokens.size < 3) {
      return AnchorParseOutcome(
        failDiagnostic(lineNum, rawLine, "Anchor requires: A | Slot(1-7) | Title | ...")
      )
    }

    val slot = posTokens[1].toIntOrNull()
    if (slot == null || slot !in 1..7) {
      return AnchorParseOutcome(
        failDiagnostic(lineNum, rawLine, "Invalid slot number '${posTokens[1]}'. Must be 1 to 7.")
      )
    }

    // Extract shared silent modifiers
    val voiceVolume = silentModifiers["vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.coerceIn(0, 100)?.div(100f) ?: 1.0f
    val enableHaptic = silentModifiers["haptic"]?.let { parseBoolMod(it, true) } ?: true
    val notifTitle = silentModifiers["notiftitle"] ?: ""
    val notifBody = silentModifiers["notifbody"] ?: ""
    val ringtoneTitle = (silentModifiers["ringtone"] ?: silentModifiers["ringtonetitle"])?.takeIf { it.isNotBlank() }
    val ringtoneUri = silentModifiers["ringtoneuri"]?.takeIf { it.isNotBlank() }
    val pauseParse = parsePauseTag(silentModifiers["pause"])
    if (pauseParse.errorMessage != null) {
      return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, pauseParse.errorMessage))
    }

    return when (slot) {
      1 -> {
        // A | 1 | Title | Dur | [StartVoice] | [EndVoice] | [Notif] | [AutoDND] | [Days]
        if (posTokens.size < 4) {
          return AnchorParseOutcome(
            failDiagnostic(lineNum, rawLine, "Slot 1 (Sleep) requires: A | 1 | Title | Duration | [StartVoice] | [EndVoice] | [Notif] | [AutoDND] | [Days]")
          )
        }
        val title = posTokens[2]
        if (title.isBlank()) {
          return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, "Anchor title cannot be empty."))
        }
        val rawDur = parseDurationValue(posTokens[3], isSplitTotalPool = false)
          ?: return AnchorParseOutcome(
            failDiagnostic(lineNum, rawLine, "Invalid sleep duration '${posTokens[3]}'. Use H:MM (6:00), 6h, or minutes (360).")
          )
        val dur = rawDur.coerceIn(0, 720)
        val flags = extractNotifDndDaysFromRight(
          tokens = posTokens.drop(4),
          allowNoneDays = false,
          allowTrailingNumericAutoDndWithoutNotif = true
        )
        if (flags.errorMessage != null) {
          return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, flags.errorMessage))
        }
        val voices = flags.coreTokens
        if (voices.size > 2) {
          return AnchorParseOutcome(
            failDiagnostic(lineNum, rawLine, "Too many positional fields in Slot 1 line. Expected [StartVoice] | [EndVoice].")
          )
        }
        val startVoice = voices.getOrNull(0)?.trim().orEmpty()
        val rawEndVoice = voices.getOrNull(1)?.trim().orEmpty()
        val endVoice = if (dur == 0) "" else rawEndVoice
        val enableDnd = if (dur == 0) false else flags.enableDnd
        val dndDelay = if (enableDnd) flags.dndDelayMinutes else 0
        val voiceEnabled = startVoice.isNotBlank() || endVoice.isNotBlank()

        val task = RoutineTask(
          id = "anchor_slot_1",
          title = title,
          type = TaskType.ANCHOR_SLEEP,
          slotNumber = 1,
          startTimeMinute = 1380,
          durationMinutes = dur,
          originalDurationMinutes = null,
          category = "anchor",
          voiceMessage = startVoice,
          endVoiceMessage = endVoice,
          enableDnd = enableDnd,
          dndDelayMinutes = dndDelay,
          enableHaptic = enableHaptic,
          isVoiceEnabled = voiceEnabled,
          voiceVolume = voiceVolume,
          isSoundAlertEnabled = flags.isSoundAlertEnabled,
          customNotificationTitle = notifTitle,
          customNotificationBody = notifBody,
          customRingtoneTitle = ringtoneTitle,
          customRingtoneUri = ringtoneUri,
          isPausedTodayOnly = pauseParse.isPausedTodayOnly,
          isPausedIndefinitely = pauseParse.isPausedIndefinitely,
          pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
          selectedDays = flags.selectedDays
        )
        AnchorParseOutcome(ConsoleLineDiagnostic(lineNum, rawLine, isValid = true, parsedTask = task))
      }

      5 -> {
        // A | 5 | Title | [StartVoice] | [EndVoice] | [Notif] | [AutoDND] | [Days]
        val title = posTokens[2]
        if (title.isBlank()) {
          return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, "Slot 5 title cannot be empty."))
        }
        val flags = extractNotifDndDaysFromRight(
          tokens = posTokens.drop(3),
          allowNoneDays = true,
          allowTrailingNumericAutoDndWithoutNotif = true
        )
        if (flags.errorMessage != null) {
          return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, flags.errorMessage))
        }
        val voices = flags.coreTokens
        if (voices.size > 2) {
          return AnchorParseOutcome(
            failDiagnostic(lineNum, rawLine, "Slot 5 takes no StartTime or Duration: A | 5 | Title | [StartVoice] | [EndVoice] | [Notif] | [AutoDND] | [Days].")
          )
        }
        val startVoice = voices.getOrNull(0)?.trim().orEmpty()
        val endVoice = voices.getOrNull(1)?.trim().orEmpty()
        val voiceEnabled = startVoice.isNotBlank() || endVoice.isNotBlank()

        val task = RoutineTask(
          id = "anchor_slot_5",
          title = title,
          type = TaskType.ANCHOR_ELASTIC,
          slotNumber = 5,
          startTimeMinute = 1015,
          durationMinutes = 65,
          originalDurationMinutes = null,
          category = "anchor",
          voiceMessage = startVoice,
          endVoiceMessage = endVoice,
          enableDnd = flags.enableDnd,
          dndDelayMinutes = if (flags.enableDnd) flags.dndDelayMinutes else 0,
          enableHaptic = enableHaptic,
          isVoiceEnabled = voiceEnabled,
          voiceVolume = voiceVolume,
          isSoundAlertEnabled = flags.isSoundAlertEnabled,
          customNotificationTitle = notifTitle,
          customNotificationBody = notifBody,
          customRingtoneTitle = ringtoneTitle,
          customRingtoneUri = ringtoneUri,
          isPausedTodayOnly = pauseParse.isPausedTodayOnly,
          isPausedIndefinitely = pauseParse.isPausedIndefinitely,
          pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
          selectedDays = flags.selectedDays
        )
        AnchorParseOutcome(ConsoleLineDiagnostic(lineNum, rawLine, isValid = true, parsedTask = task))
      }

      3 -> {
        val tok2 = posTokens[2].trim()
        if (tok2.equals("Fri", ignoreCase = true) || tok2.equals("Friday", ignoreCase = true)) {
          // A | 3 | Fri | FriTitle | FriStart | FriDur | [FriStartVoice] | [FriEndVoice] | [Notif] | [AutoDND] | [Days]
          if (posTokens.size < 6) {
            return AnchorParseOutcome(
              failDiagnostic(lineNum, rawLine, "Friday Slot 3 requires: A | 3 | Fri | FriTitle | FriStart | FriDur")
            )
          }
          val friTitle = posTokens[3]
          if (friTitle.isBlank()) {
            return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, "Friday Slot 3 title cannot be empty."))
          }
          val friStart = parseFlexibleTime(posTokens[4])
            ?: return AnchorParseOutcome(
              failDiagnostic(lineNum, rawLine, "Invalid Friday start time '${posTokens[4]}'. Use 12h AM/PM (12:30 PM) or 24h HH:mm.")
            )
          val friDur = parseDurationValue(posTokens[5], isSplitTotalPool = false)
            ?: return AnchorParseOutcome(
              failDiagnostic(lineNum, rawLine, "Invalid Friday duration '${posTokens[5]}'. Use H:MM (2:00), 2h, or minutes (120).")
            )
          val flags = extractNotifDndDaysFromRight(
            tokens = posTokens.drop(6),
            allowNoneDays = false,
            allowTrailingNumericAutoDndWithoutNotif = true
          )
          if (flags.errorMessage != null) {
            return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, flags.errorMessage))
          }
          val voices = flags.coreTokens
          if (voices.size > 2) {
            return AnchorParseOutcome(
              failDiagnostic(lineNum, rawLine, "Too many positional fields in Friday Slot 3 line. Expected [FriStartVoice] | [FriEndVoice].")
            )
          }
          val friStartVoice = voices.getOrNull(0)?.trim().orEmpty()
          val rawFriEndVoice = voices.getOrNull(1)?.trim().orEmpty()
          val friEndVoice = if (friDur == 0) "" else rawFriEndVoice
          val voiceEnabled = friStartVoice.isNotBlank() || friEndVoice.isNotBlank()

          val task = RoutineTask(
            id = "anchor_slot_3",
            title = "",
            type = TaskType.ANCHOR_STANDARD,
            slotNumber = 3,
            startTimeMinute = -1,
            durationMinutes = 0,
            originalDurationMinutes = null,
            category = "anchor",
            voiceMessage = "",
            endVoiceMessage = "",
            enableDnd = flags.enableDnd,
            dndDelayMinutes = if (flags.enableDnd) flags.dndDelayMinutes else 0,
            enableHaptic = enableHaptic,
            isVoiceEnabled = voiceEnabled,
            voiceVolume = voiceVolume,
            isSoundAlertEnabled = flags.isSoundAlertEnabled,
            customNotificationTitle = notifTitle,
            customNotificationBody = notifBody,
            customRingtoneTitle = ringtoneTitle,
            customRingtoneUri = ringtoneUri,
            isPausedTodayOnly = pauseParse.isPausedTodayOnly,
            isPausedIndefinitely = pauseParse.isPausedIndefinitely,
            pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
            selectedDays = RoutineDay.allDays(),
            fridayTitle = friTitle,
            fridayStartTimeMinute = friStart,
            fridayDurationMinutes = friDur,
            fridayVoiceMessage = friStartVoice,
            fridayEndVoiceMessage = friEndVoice
          )
          AnchorParseOutcome(
            diagnostic = ConsoleLineDiagnostic(lineNum, rawLine, isValid = true, parsedTask = task),
            isSlot3Friday = true
          )
        } else {
          parseStandardAnchorLine(
            lineNum = lineNum,
            rawLine = rawLine,
            slot = 3,
            posTokens = posTokens,
            voiceVolume = voiceVolume,
            enableHaptic = enableHaptic,
            notifTitle = notifTitle,
            notifBody = notifBody,
            ringtoneTitle = ringtoneTitle,
            ringtoneUri = ringtoneUri,
            pauseParse = pauseParse
          )
        }
      }

      else -> parseStandardAnchorLine(
        lineNum = lineNum,
        rawLine = rawLine,
        slot = slot,
        posTokens = posTokens,
        voiceVolume = voiceVolume,
        enableHaptic = enableHaptic,
        notifTitle = notifTitle,
        notifBody = notifBody,
        ringtoneTitle = ringtoneTitle,
        ringtoneUri = ringtoneUri,
        pauseParse = pauseParse
      )
    }
  }

  private fun parseStandardAnchorLine(
    lineNum: Int,
    rawLine: String,
    slot: Int,
    posTokens: List<String>,
    voiceVolume: Float,
    enableHaptic: Boolean,
    notifTitle: String,
    notifBody: String,
    ringtoneTitle: String?,
    ringtoneUri: String?,
    pauseParse: PauseTagResolution
  ): AnchorParseOutcome {
    if (posTokens.size < 5) {
      return AnchorParseOutcome(
        failDiagnostic(lineNum, rawLine, "Anchor requires: A | $slot | Title | Start | Duration")
      )
    }
    val title = posTokens[2]
    if (title.isBlank()) {
      return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, "Anchor title cannot be empty."))
    }
    val startMinutes = parseFlexibleTime(posTokens[3])
      ?: return AnchorParseOutcome(
        failDiagnostic(lineNum, rawLine, "Invalid start time '${posTokens[3]}'. Use 12h AM/PM (5 AM) or 24h HH:mm (05:00).")
      )
    val dur = parseDurationValue(posTokens[4], isSplitTotalPool = false)
      ?: return AnchorParseOutcome(
        failDiagnostic(lineNum, rawLine, "Invalid duration '${posTokens[4]}'. Use minutes (35, 0), H:MM (1:20), or 1h 30m.")
      )

    val flags = extractNotifDndDaysFromRight(
      tokens = posTokens.drop(5),
      allowNoneDays = false,
      allowTrailingNumericAutoDndWithoutNotif = true
    )
    if (flags.errorMessage != null) {
      return AnchorParseOutcome(failDiagnostic(lineNum, rawLine, flags.errorMessage))
    }
    val voices = flags.coreTokens
    if (voices.size > 2) {
      return AnchorParseOutcome(
        failDiagnostic(lineNum, rawLine, "Too many positional fields in Anchor line. Expected [StartVoice] | [EndVoice].")
      )
    }
    val startVoice = voices.getOrNull(0)?.trim().orEmpty()
    val rawEndVoice = voices.getOrNull(1)?.trim().orEmpty()
    val endVoice = if (dur == 0) "" else rawEndVoice
    val enableDnd = if (dur == 0) false else flags.enableDnd
    val dndDelay = if (enableDnd) flags.dndDelayMinutes else 0
    val voiceEnabled = startVoice.isNotBlank() || endVoice.isNotBlank()

    val task = RoutineTask(
      id = "anchor_slot_$slot",
      title = title,
      type = TaskType.ANCHOR_STANDARD,
      slotNumber = slot,
      startTimeMinute = startMinutes,
      durationMinutes = dur,
      originalDurationMinutes = null,
      category = "anchor",
      voiceMessage = startVoice,
      endVoiceMessage = endVoice,
      enableDnd = enableDnd,
      dndDelayMinutes = dndDelay,
      enableHaptic = enableHaptic,
      isVoiceEnabled = voiceEnabled,
      voiceVolume = voiceVolume,
      isSoundAlertEnabled = flags.isSoundAlertEnabled,
      customNotificationTitle = notifTitle,
      customNotificationBody = notifBody,
      customRingtoneTitle = ringtoneTitle,
      customRingtoneUri = ringtoneUri,
      isPausedTodayOnly = pauseParse.isPausedTodayOnly,
      isPausedIndefinitely = pauseParse.isPausedIndefinitely,
      pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
      selectedDays = flags.selectedDays
    )
    return AnchorParseOutcome(ConsoleLineDiagnostic(lineNum, rawLine, isValid = true, parsedTask = task))
  }

  private fun parseSplitLine(
    lineNum: Int,
    rawLine: String,
    isHighPriority: Boolean,
    tokens: List<String>,
    silentModifiers: Map<String, String>
  ): Pair<ConsoleLineDiagnostic, List<RoutineTask>> {
    // S | Category | TotalPool | S1Title | S1Start | S1Dur | [S1StartVoice] | [S1EndVoice] | [S1Safety] | S2Title | S2Start | [S2StartVoice] | [S2EndVoice] | [S2Safety] | [Flex] | [Buffer] | [Notif] | [AutoDND] | [Days]
    if (tokens.size < 7) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "SPLIT requires: S | Category | TotalPool | S1Title | S1Start | S1Dur | S2Title | S2Start"
      ) to emptyList()
    }

    val category = resolveCategoryAlias(tokens[0], allowSinglePForPersonalGoals = true)
      ?: return failDiagnostic(lineNum, rawLine, "Unknown category '${tokens[0]}' in SPLIT.") to emptyList()

    val totalPool = parseDurationValue(tokens[1], isSplitTotalPool = true)
      ?: return failDiagnostic(
        lineNum,
        rawLine,
        "Invalid SPLIT total pool '${tokens[1]}'. Use 1..12 (hours), H:MM (2:30), 2h, or >=13 minutes."
      ) to emptyList()

    val s1Title = tokens[2]
    if (s1Title.isBlank()) {
      return failDiagnostic(lineNum, rawLine, "SPLIT Session 1 title cannot be empty.") to emptyList()
    }
    val s1Start = parseFlexibleTime(tokens[3])
      ?: return failDiagnostic(lineNum, rawLine, "Invalid Session 1 start time '${tokens[3]}'.") to emptyList()

    val s1Dur = parseDurationValue(tokens[4], isSplitTotalPool = false)
      ?: return failDiagnostic(lineNum, rawLine, "Invalid Session 1 duration '${tokens[4]}'. Use minutes or H:MM.") to emptyList()

    if (s1Dur < 1) {
      return failDiagnostic(lineNum, rawLine, "Session 1 duration must be at least 1 minute.") to emptyList()
    }
    if (totalPool <= s1Dur) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "Total pool (${totalPool}m) must exceed Session 1 (${s1Dur}m)."
      ) to emptyList()
    }
    val s2Dur = totalPool - s1Dur

    // Find S2Start: first valid time token at index >= 6 (leaving index >= 5 for S2Title)
    var s2StartIdx = -1
    for (i in 6 until tokens.size) {
      if (parseFlexibleTime(tokens[i]) != null) {
        s2StartIdx = i
        break
      }
    }
    if (s2StartIdx == -1) {
      return failDiagnostic(lineNum, rawLine, "SPLIT requires Session 2 Title and Start Time.") to emptyList()
    }

    val s2TitleIdx = s2StartIdx - 1
    val s2Title = tokens[s2TitleIdx]
    if (s2Title.isBlank()) {
      return failDiagnostic(lineNum, rawLine, "SPLIT Session 2 title cannot be empty.") to emptyList()
    }
    val s2Start = parseFlexibleTime(tokens[s2StartIdx])!!

    // Parse [S1StartVoice] | [S1EndVoice] | [S1Safety]
    val between = tokens.subList(5, s2TitleIdx)
    var s1StartVoice = ""
    var s1EndVoice = ""
    var s1Safety = 0
    when {
      between.isEmpty() -> Unit
      between.size > 3 -> {
        return failDiagnostic(
          lineNum,
          rawLine,
          "Too many fields between Session 1 duration and Session 2 title. Expected [S1StartVoice] | [S1EndVoice] | [S1Safety]."
        ) to emptyList()
      }
      between.size == 3 -> {
        s1StartVoice = between[0].trim()
        s1EndVoice = between[1].trim()
        val sTok = between[2].trim()
        if (sTok.isNotEmpty()) {
          val parsedSafety = parseNonNegativeIntMinutes(sTok)
          if (parsedSafety == null || parsedSafety > s1Dur) {
            return failDiagnostic(
              lineNum,
              rawLine,
              "Part 1 safety floor '$sTok' must be between 0 and ${s1Dur}m."
            ) to emptyList()
          }
          s1Safety = parsedSafety
        }
      }
      else -> {
        val lastTrimmed = between.last().trim()
        if (SIGNED_MIN_REGEX.matches(lastTrimmed)) {
          val parsedSafety = parseNonNegativeIntMinutes(lastTrimmed)
          if (parsedSafety == null || parsedSafety > s1Dur) {
            return failDiagnostic(
              lineNum,
              rawLine,
              "Part 1 safety floor '$lastTrimmed' must be between 0 and ${s1Dur}m."
            ) to emptyList()
          }
          s1Safety = parsedSafety
          if (between.size == 2) {
            s1StartVoice = between[0].trim()
          }
        } else {
          s1StartVoice = between[0].trim()
          if (between.size >= 2) {
            s1EndVoice = between[1].trim()
          }
        }
      }
    }

    // Parse [S2StartVoice] | [S2EndVoice] | [S2Safety] | [Flex] | [Buffer] | [Notif] | [AutoDND] | [Days]
    val afterS2Start = tokens.subList(s2StartIdx + 1, tokens.size)
    val flags = extractNotifDndDaysFromRight(
      tokens = afterS2Start,
      allowNoneDays = false,
      allowTrailingNumericAutoDndWithoutNotif = false
    )
    if (flags.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, flags.errorMessage) to emptyList()
    }

    val core = flags.coreTokens
    if (core.size > 5) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "Too many positional fields in SPLIT Session 2 tail. Expected [S2StartVoice] | [S2EndVoice] | [S2Safety] | [Flex] | [Buffer]."
      ) to emptyList()
    }

    var s2StartVoice = ""
    var s2EndVoice = ""
    var s2Safety = 0
    var flex = 0
    var buffer = 0

    if (core.size >= 3 && (SIGNED_MIN_REGEX.matches(core[2].trim()) || core[2].trim().isEmpty())) {
      s2StartVoice = core[0].trim()
      s2EndVoice = core[1].trim()
      val s2SafetyTok = core[2].trim()
      if (s2SafetyTok.isNotEmpty()) {
        val parsed = parseNonNegativeIntMinutes(s2SafetyTok)
        if (parsed == null || parsed > s2Dur) {
          return failDiagnostic(lineNum, rawLine, "Part 2 safety floor '$s2SafetyTok' must be between 0 and ${s2Dur}m.") to emptyList()
        }
        s2Safety = parsed
      }
      val flexTok = core.getOrNull(3)?.trim().orEmpty()
      if (flexTok.isNotEmpty()) {
        val parsed = parseNonNegativeIntMinutes(flexTok)
          ?: return failDiagnostic(lineNum, rawLine, "Invalid Flex '$flexTok'.") to emptyList()
        flex = parsed.coerceIn(0, 30)
      }
      val bufTok = core.getOrNull(4)?.trim().orEmpty()
      if (bufTok.isNotEmpty()) {
        val parsed = parseNonNegativeIntMinutes(bufTok)
          ?: return failDiagnostic(lineNum, rawLine, "Invalid Buffer '$bufTok'.") to emptyList()
        buffer = parsed.coerceIn(0, 30)
      }
    } else {
      // Compact omitted fields: count trailing numeric tokens (up to 3 -> S2Safety, Flex, Buffer)
      var numStart = core.size
      while (numStart > 0 && core.size - numStart < 3 && SIGNED_MIN_REGEX.matches(core[numStart - 1].trim())) {
        numStart--
      }
      val textPart = core.subList(0, numStart)
      val numPart = core.subList(numStart, core.size)
      if (textPart.size > 2) {
        return failDiagnostic(
          lineNum,
          rawLine,
          "Unexpected field '${textPart[2]}' after Session 2 EndVoice."
        ) to emptyList()
      }
      s2StartVoice = textPart.getOrNull(0)?.trim().orEmpty()
      s2EndVoice = textPart.getOrNull(1)?.trim().orEmpty()
      if (numPart.isNotEmpty()) {
        val parsed = parseNonNegativeIntMinutes(numPart[0])
        if (parsed == null || parsed > s2Dur) {
          return failDiagnostic(lineNum, rawLine, "Part 2 safety floor '${numPart[0]}' must be between 0 and ${s2Dur}m.") to emptyList()
        }
        s2Safety = parsed
      }
      if (numPart.size >= 2) {
        val parsed = parseNonNegativeIntMinutes(numPart[1])
          ?: return failDiagnostic(lineNum, rawLine, "Invalid Flex '${numPart[1]}'.") to emptyList()
        flex = parsed.coerceIn(0, 30)
      }
      if (numPart.size >= 3) {
        val parsed = parseNonNegativeIntMinutes(numPart[2])
          ?: return failDiagnostic(lineNum, rawLine, "Invalid Buffer '${numPart[2]}'.") to emptyList()
        buffer = parsed.coerceIn(0, 30)
      }
    }

    var p1Vol = 1.0f
    var p2Vol = 1.0f
    silentModifiers["vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.let {
      val v = it.coerceIn(0, 100) / 100f
      p1Vol = v
      p2Vol = v
    }
    silentModifiers["p1vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.let { p1Vol = it.coerceIn(0, 100) / 100f }
    silentModifiers["p2vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.let { p2Vol = it.coerceIn(0, 100) / 100f }
    val enableHaptic = silentModifiers["haptic"]?.let { parseBoolMod(it, true) } ?: true
    val customNotifTitle = silentModifiers["notiftitle"]
    val customNotifBody = silentModifiers["notifbody"]
    val ringtoneTitle = (silentModifiers["ringtone"] ?: silentModifiers["ringtonetitle"])?.takeIf { it.isNotBlank() }
    val ringtoneUri = silentModifiers["ringtoneuri"]?.takeIf { it.isNotBlank() }
    val pauseParse = parsePauseTag(silentModifiers["pause"])
    if (pauseParse.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, pauseParse.errorMessage) to emptyList()
    }

    val p1VoiceEnabled = s1StartVoice.isNotBlank() || s1EndVoice.isNotBlank()
    val p2VoiceEnabled = s2StartVoice.isNotBlank() || s2EndVoice.isNotBlank()

    val twinId = "fluid_${UUID.randomUUID().toString().take(8)}"
    val part1 = RoutineTask(
      id = "${twinId}_p1",
      title = s1Title,
      type = TaskType.DYNAMIC,
      startTimeMinute = s1Start,
      originalStartTimeMinute = s1Start,
      durationMinutes = s1Dur,
      originalDurationMinutes = s1Dur,
      voiceMessage = s1StartVoice,
      endVoiceMessage = s1EndVoice,
      enableDnd = flags.enableDnd,
      dndDelayMinutes = if (flags.enableDnd) flags.dndDelayMinutes else 0,
      enableHaptic = enableHaptic,
      allowSplitting = false,
      isHighPriority = isHighPriority,
      selectedDays = flags.selectedDays,
      isVoiceEnabled = p1VoiceEnabled,
      voiceVolume = p1Vol,
      isSoundAlertEnabled = flags.isSoundAlertEnabled,
      customNotificationTitle = customNotifTitle ?: s1Title,
      customNotificationBody = customNotifBody ?: s1StartVoice,
      customRingtoneTitle = ringtoneTitle,
      customRingtoneUri = ringtoneUri,
      isPausedTodayOnly = pauseParse.isPausedTodayOnly,
      isPausedIndefinitely = pauseParse.isPausedIndefinitely,
      pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
      isFluidTwin = true,
      fluidTwinId = twinId,
      fluidTwinPart = 1,
      fluidTotalPoolMinutes = totalPool,
      fluidSafetyFloorMinutes = s1Safety,
      toleranceMinutes = flex,
      customFlexibilityMinutes = flex,
      interTaskBufferMinutes = buffer,
      category = category,
      createdAtMillis = System.currentTimeMillis()
    )

    val part2 = RoutineTask(
      id = "${twinId}_p2",
      title = s2Title,
      type = TaskType.DYNAMIC,
      startTimeMinute = s2Start,
      originalStartTimeMinute = s2Start,
      durationMinutes = s2Dur,
      originalDurationMinutes = s2Dur,
      voiceMessage = s2StartVoice,
      endVoiceMessage = s2EndVoice,
      enableDnd = flags.enableDnd,
      dndDelayMinutes = if (flags.enableDnd) flags.dndDelayMinutes else 0,
      enableHaptic = enableHaptic,
      allowSplitting = false,
      isHighPriority = isHighPriority,
      selectedDays = flags.selectedDays,
      isVoiceEnabled = p2VoiceEnabled,
      voiceVolume = p2Vol,
      isSoundAlertEnabled = flags.isSoundAlertEnabled,
      customNotificationTitle = customNotifTitle ?: s2Title,
      customNotificationBody = customNotifBody ?: s2StartVoice,
      customRingtoneTitle = ringtoneTitle,
      customRingtoneUri = ringtoneUri,
      isPausedTodayOnly = pauseParse.isPausedTodayOnly,
      isPausedIndefinitely = pauseParse.isPausedIndefinitely,
      pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
      isFluidTwin = true,
      fluidTwinId = twinId,
      fluidTwinPart = 2,
      fluidTotalPoolMinutes = totalPool,
      fluidSafetyFloorMinutes = s2Safety,
      toleranceMinutes = flex,
      customFlexibilityMinutes = flex,
      interTaskBufferMinutes = buffer,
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
    isHighPriority: Boolean,
    tokens: List<String>,
    silentModifiers: Map<String, String>
  ): ConsoleLineDiagnostic {
    if (tokens.size < 4) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "Requires: [P |] Title | Category | Start | Duration"
      )
    }

    val title = tokens[0]
    if (title.isBlank()) {
      return failDiagnostic(lineNum, rawLine, "Task title cannot be empty.")
    }

    val category = resolveCategoryAlias(tokens[1], allowSinglePForPersonalGoals = false)
      ?: return failDiagnostic(
        lineNum,
        rawLine,
        "Unknown category '${tokens[1]}'. Use Work, Studying, Eating, Break, General, Personal Goals, etc."
      )

    val startMinutes = parseFlexibleTime(tokens[2])
      ?: return failDiagnostic(
        lineNum,
        rawLine,
        "Invalid start time '${tokens[2]}'. Use 12h AM/PM (9 AM, 9:05 AM) or 24h HH:mm (14:15)."
      )

    val duration = parseDurationValue(tokens[3], isSplitTotalPool = false)
      ?: return failDiagnostic(
        lineNum,
        rawLine,
        "Invalid duration '${tokens[3]}'. Use minutes (45, 0), H:MM (1:20), or 1h 30m."
      )

    val voiceVolume = silentModifiers["vol"]?.removeSuffix("%")?.trim()?.toIntOrNull()?.coerceIn(0, 100)?.div(100f) ?: 1.0f
    val enableHaptic = silentModifiers["haptic"]?.let { parseBoolMod(it, true) } ?: true
    val ringtoneTitle = (silentModifiers["ringtone"] ?: silentModifiers["ringtonetitle"])?.takeIf { it.isNotBlank() }
    val ringtoneUri = silentModifiers["ringtoneuri"]?.takeIf { it.isNotBlank() }
    val pauseParse = parsePauseTag(silentModifiers["pause"])
    if (pauseParse.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, pauseParse.errorMessage)
    }

    val tail = tokens.drop(4)

    if (duration == 0) {
      // FORMAT A (Zero Duration 0m Reminder):
      // [P |] Title | Category | Start | 0 | [StartVoice] | [Notif] | [AutoDeleteDays] | [Days]
      var working = tail.toMutableList()
      var selectedDays = RoutineDay.allDays()
      if (working.isNotEmpty() && working.last().isNotBlank() && isStandaloneDaysToken(working.last(), allowNone = false)) {
        selectedDays = parseDaysToken(working.removeAt(working.lastIndex))
      }

      var isSoundAlertEnabled = true
      var isAutoDeleteEnabled = false
      var autoDeleteDays = 7

      // Find optional Notif token
      var notifIdx = -1
      for (i in working.indices.reversed()) {
        val tok = working[i].trim()
        if (tok.isEmpty()) continue
        if (isUnambiguousNotifToken(tok)) {
          notifIdx = i
          break
        }
        if (isBoolLikeNotifToken(tok) && i == working.size - 2) {
          notifIdx = i
          break
        }
      }

      if (notifIdx != -1) {
        parseNotifToken(working[notifIdx])?.let { isSoundAlertEnabled = it }
        val afterNotif = working.subList(notifIdx + 1, working.size)
        if (afterNotif.size > 1) {
          return failDiagnostic(lineNum, rawLine, "Too many fields after Notification in 0m reminder. Expected [AutoDeleteDays].")
        }
        if (afterNotif.size == 1) {
          val delTok = afterNotif[0].trim()
          if (delTok.isNotEmpty()) {
            val upperDel = delTok.uppercase()
            if (upperDel in setOf("N", "NO", "OFF", "FALSE")) {
              isAutoDeleteEnabled = false
            } else {
              val parsedDays = delTok.removeSuffix("d").removeSuffix("D").trim().toIntOrNull()
              if (parsedDays == null || parsedDays < 1) {
                return failDiagnostic(lineNum, rawLine, "Invalid AutoDeleteDays '$delTok'. Use 1..365 or N.")
              }
              isAutoDeleteEnabled = true
              autoDeleteDays = parsedDays.coerceIn(1, 365)
            }
          }
        }
        working = working.subList(0, notifIdx).toMutableList()
      } else if (working.isNotEmpty()) {
        val lastTrimmed = working.last().trim()
        val upperLast = lastTrimmed.uppercase()
        if (upperLast in setOf("N", "NO", "OFF", "FALSE")) {
          isAutoDeleteEnabled = false
          working.removeAt(working.lastIndex)
        } else if (Regex("^-?\\d+[dD]?$").matches(lastTrimmed)) {
          val parsedDays = lastTrimmed.removeSuffix("d").removeSuffix("D").trim().toIntOrNull()
          if (parsedDays == null || parsedDays < 1) {
            return failDiagnostic(lineNum, rawLine, "Invalid AutoDeleteDays '$lastTrimmed'. Use 1..365 or N.")
          }
          isAutoDeleteEnabled = true
          autoDeleteDays = parsedDays.coerceIn(1, 365)
          working.removeAt(working.lastIndex)
        }
      }

      if (working.size > 1) {
        return failDiagnostic(
          lineNum,
          rawLine,
          "Too many positional fields for 0m reminder: [P |] Title | Category | Start | 0 | [StartVoice] | [Notif] | [AutoDeleteDays] | [Days]."
        )
      }

      val startVoice = working.getOrNull(0)?.trim().orEmpty()
      val isVoiceEnabled = startVoice.isNotBlank()
      val notifTitle = silentModifiers["notiftitle"] ?: title
      val notifBody = silentModifiers["notifbody"] ?: startVoice
      val autoDeleteExpiresAt = if (isAutoDeleteEnabled) {
        RoutineTask.computeAutoDeleteExpiryMillis(autoDeleteDays)
      } else {
        null
      }

      val task = RoutineTask(
        id = "dynamic_${UUID.randomUUID().toString().take(8)}",
        title = title,
        type = TaskType.DYNAMIC,
        startTimeMinute = startMinutes,
        originalStartTimeMinute = startMinutes,
        durationMinutes = 0,
        originalDurationMinutes = 0,
        voiceMessage = startVoice,
        endVoiceMessage = "",
        enableDnd = false,
        dndDelayMinutes = 0,
        enableHaptic = enableHaptic,
        allowSplitting = true,
        isHighPriority = isHighPriority,
        selectedDays = selectedDays,
        isVoiceEnabled = isVoiceEnabled,
        voiceVolume = voiceVolume,
        isSoundAlertEnabled = isSoundAlertEnabled,
        customNotificationTitle = notifTitle,
        customNotificationBody = notifBody,
        customRingtoneUri = ringtoneUri,
        customRingtoneTitle = ringtoneTitle,
        isPausedTodayOnly = pauseParse.isPausedTodayOnly,
        isPausedIndefinitely = pauseParse.isPausedIndefinitely,
        pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
        toleranceMinutes = 0,
        customFlexibilityMinutes = 0,
        interTaskBufferMinutes = 0,
        category = category,
        isAutoDeleteEnabled = isAutoDeleteEnabled,
        autoDeleteDays = autoDeleteDays,
        autoDeleteExpiresAtMillis = autoDeleteExpiresAt,
        createdAtMillis = System.currentTimeMillis()
      )
      return ConsoleLineDiagnostic(lineNum, rawLine, isValid = true, parsedTask = task)
    }

    // FORMAT B (Timed Dynamic Task > 0m):
    // [P |] Title | Category | Start | Dur | [StartVoice] | [EndVoice] | [Flex] | [Buffer] | [Notif] | [AutoDND] | [Days]
    val flags = extractNotifDndDaysFromRight(
      tokens = tail,
      allowNoneDays = false,
      allowTrailingNumericAutoDndWithoutNotif = false
    )
    if (flags.errorMessage != null) {
      return failDiagnostic(lineNum, rawLine, flags.errorMessage)
    }

    val core = flags.coreTokens
    if (core.size > 4) {
      return failDiagnostic(
        lineNum,
        rawLine,
        "Too many positional fields. Expected [StartVoice] | [EndVoice] | [Flex] | [Buffer]."
      )
    }

    var startVoice = ""
    var endVoice = ""
    var flex = 0
    var buffer = 0

    if (core.size >= 3 && (SIGNED_MIN_REGEX.matches(core[2].trim()) || core[2].trim().isEmpty())) {
      startVoice = core[0].trim()
      endVoice = core[1].trim()
      val flexTok = core[2].trim()
      if (flexTok.isNotEmpty()) {
        val parsed = parseNonNegativeIntMinutes(flexTok)
          ?: return failDiagnostic(lineNum, rawLine, "Invalid Flex '$flexTok'.")
        flex = parsed.coerceIn(0, 30)
      }
      val bufTok = core.getOrNull(3)?.trim().orEmpty()
      if (bufTok.isNotEmpty()) {
        val parsed = parseNonNegativeIntMinutes(bufTok)
          ?: return failDiagnostic(lineNum, rawLine, "Invalid Buffer '$bufTok'.")
        buffer = parsed.coerceIn(0, 30)
      }
    } else {
      var numStart = core.size
      while (numStart > 0 && core.size - numStart < 2 && SIGNED_MIN_REGEX.matches(core[numStart - 1].trim())) {
        numStart--
      }
      val textPart = core.subList(0, numStart)
      val numPart = core.subList(numStart, core.size)
      if (textPart.size > 2) {
        return failDiagnostic(lineNum, rawLine, "Unexpected field '${textPart[2]}' after EndVoice.")
      }
      startVoice = textPart.getOrNull(0)?.trim().orEmpty()
      endVoice = textPart.getOrNull(1)?.trim().orEmpty()
      if (numPart.isNotEmpty()) {
        val parsed = parseNonNegativeIntMinutes(numPart[0])
          ?: return failDiagnostic(lineNum, rawLine, "Invalid Flex '${numPart[0]}'.")
        flex = parsed.coerceIn(0, 30)
      }
      if (numPart.size >= 2) {
        val parsed = parseNonNegativeIntMinutes(numPart[1])
          ?: return failDiagnostic(lineNum, rawLine, "Invalid Buffer '${numPart[1]}'.")
        buffer = parsed.coerceIn(0, 30)
      }
    }

    val isVoiceEnabled = startVoice.isNotBlank() || endVoice.isNotBlank()
    val notifTitle = silentModifiers["notiftitle"] ?: title
    val notifBody = silentModifiers["notifbody"] ?: startVoice

    val task = RoutineTask(
      id = "dynamic_${UUID.randomUUID().toString().take(8)}",
      title = title,
      type = TaskType.DYNAMIC,
      startTimeMinute = startMinutes,
      originalStartTimeMinute = startMinutes,
      durationMinutes = duration,
      originalDurationMinutes = duration,
      voiceMessage = startVoice,
      endVoiceMessage = endVoice,
      enableDnd = flags.enableDnd,
      dndDelayMinutes = if (flags.enableDnd) flags.dndDelayMinutes else 0,
      enableHaptic = enableHaptic,
      allowSplitting = true,
      isHighPriority = isHighPriority,
      selectedDays = flags.selectedDays,
      isVoiceEnabled = isVoiceEnabled,
      voiceVolume = voiceVolume,
      isSoundAlertEnabled = flags.isSoundAlertEnabled,
      customNotificationTitle = notifTitle,
      customNotificationBody = notifBody,
      customRingtoneUri = ringtoneUri,
      customRingtoneTitle = ringtoneTitle,
      isPausedTodayOnly = pauseParse.isPausedTodayOnly,
      isPausedIndefinitely = pauseParse.isPausedIndefinitely,
      pausedUntilDateMillis = pauseParse.pausedUntilDateMillis,
      toleranceMinutes = flex,
      customFlexibilityMinutes = flex,
      interTaskBufferMinutes = buffer,
      category = category,
      isAutoDeleteEnabled = false,
      autoDeleteDays = 7,
      autoDeleteExpiresAtMillis = null,
      createdAtMillis = System.currentTimeMillis()
    )

    return ConsoleLineDiagnostic(lineNum, rawLine, isValid = true, parsedTask = task)
  }

  /**
   * Context-aware inline syntax ghost prediction recommendation (v2.5 tag-free positional).
   */
  fun getSyntaxPrediction(currentLine: String): String? {
    val trimmed = currentLine.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
      return null
    }

    val rawTokens = trimmed.split("|").map { it.trim() }
    val firstUpper = rawTokens[0].uppercase()
    val pipeCount = currentLine.count { it == '|' }
    val endsWithPipe = currentLine.trimEnd().endsWith("|")
    val endsWithSpace = currentLine.endsWith(" ")

    // ANCHOR branch
    if (firstUpper == "A" || firstUpper == "ANCHOR") {
      val slot = rawTokens.getOrNull(1)?.toIntOrNull()
      val templateTokens: List<String> = when (slot) {
        1 -> listOf("A", "1", "Sleep", "6:00", "Sleep time", "Wake up", "Sound", "0", "D")
        5 -> listOf("A", "5", "Break", "Break time", "Break over", "Sound", "N", "D")
        3 -> {
          val isFri = rawTokens.getOrNull(2)?.let {
            it.equals("Fri", ignoreCase = true) || it.equals("Friday", ignoreCase = true)
          } == true
          if (isFri) {
            listOf("A", "3", "Fri", "Jumu'ah", "12:30 PM", "2:00", "Jumu'ah time", "Jumu'ah complete", "Sound", "8", "Fri")
          } else {
            listOf("A", "3", "Dhuhr", "1:15 PM", "35", "Dhuhr time", "Dhuhr complete", "Sound", "8", "D")
          }
        }
        else -> listOf("A", "2", "Fajr", "5:00 AM", "35", "Fajr time", "Fajr complete", "Sound", "8", "D")
      }
      return buildRemainingPrediction(templateTokens, pipeCount, endsWithPipe, endsWithSpace)
    }

    // Priority + SPLIT or SPLIT branch
    val hasPriority = firstUpper == "P"
    val splitOffset = if (hasPriority && rawTokens.getOrNull(1)?.uppercase() in setOf("S", "SPLIT")) 1 else 0
    if (firstUpper == "S" || firstUpper == "SPLIT" || splitOffset == 1) {
      val base = listOf(
        "S", "Work", "2",
        "Focus Part 1", "9:00 AM", "1:00", "Start part 1", "Part 1 done", "15",
        "Focus Part 2", "4:00 PM", "Start part 2", "Part 2 done", "15",
        "10", "5", "Sound", "5", "D"
      )
      val templateTokens = if (splitOffset == 1) listOf("P") + base else base
      return buildRemainingPrediction(templateTokens, pipeCount, endsWithPipe, endsWithSpace)
    }

    // Check 0m Reminder vs Timed Dynamic Task
    val durIdx = if (hasPriority) 4 else 3
    val durTok = rawTokens.getOrNull(durIdx)?.trim()
    val isZeroReminder = durTok == "0" || durTok.equals("0m", ignoreCase = true)
    val templateTokens = when {
      isZeroReminder && hasPriority -> listOf("P", "Vitamin Dose", "Eating", "8:00 AM", "0", "Time for vitamins", "Sound", "7", "D")
      isZeroReminder -> listOf("Vitamin Dose", "Eating", "8:00 AM", "0", "Time for vitamins", "Sound", "7", "D")
      hasPriority -> listOf("P", "Deep Focus", "Work", "9:00 AM", "45", "Start deep focus", "Session complete", "10", "5", "Sound", "5", "D")
      else -> listOf("Deep Focus", "Work", "9:00 AM", "45", "Start deep focus", "Session complete", "10", "5", "Sound", "5", "D")
    }
    return buildRemainingPrediction(templateTokens, pipeCount, endsWithPipe, endsWithSpace)
  }

  private fun buildRemainingPrediction(
    templateTokens: List<String>,
    pipeCount: Int,
    endsWithPipe: Boolean,
    endsWithSpace: Boolean
  ): String? {
    val startIdx = pipeCount + 1
    if (startIdx >= templateTokens.size) return null
    val rest = templateTokens.drop(startIdx).joinToString(" | ")
    return when {
      pipeCount == 0 -> " | $rest"
      endsWithPipe -> " $rest"
      endsWithSpace -> "| $rest"
      else -> " | $rest"
    }
  }

  /**
   * Lossless v2.5 export in tag-free positional syntax (no # comments or blank lines).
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
      val startVoice = if (anchor.isVoiceEnabled) anchor.voiceMessage else ""
      val endVoice = if (anchor.isVoiceEnabled && (slot == 5 || anchor.durationMinutes > 0)) anchor.endVoiceMessage else ""
      val notifStr = if (anchor.isSoundAlertEnabled) "Sound" else "Mute"
      val dndStr = if (anchor.enableDnd && (slot == 5 || anchor.durationMinutes > 0)) {
        anchor.dndDelayMinutes.coerceIn(0, 25).toString()
      } else {
        "N"
      }
      val daysStr = formatDaysToken(anchor.selectedDays)
      val volPct = (anchor.voiceVolume.coerceIn(0f, 1f) * 100).toInt()

      val parts: MutableList<String> = when (slot) {
        1 -> mutableListOf(
          "A", "1", title,
          formatExportDuration(anchor.durationMinutes.coerceIn(0, 720)),
          startVoice, endVoice, notifStr, dndStr, daysStr
        )
        5 -> mutableListOf(
          "A", "5", title,
          startVoice, endVoice, notifStr, dndStr, daysStr
        )
        else -> mutableListOf(
          "A", slot.toString(), title,
          formatExportTime12h(anchor.startTimeMinute),
          formatExportDuration(anchor.durationMinutes),
          startVoice, endVoice, notifStr, dndStr, daysStr
        )
      }

      if (volPct != 100) {
        parts.add("Vol=$volPct")
      }
      var line = parts.joinToString(" | ")
      line += formatOptionalTaskTags(anchor, defaultNotifTitle = "", defaultNotifBody = "")
      sb.appendLine(line)

      if (slot == 3 && (anchor.fridayTitle != null || anchor.fridayStartTimeMinute != null || anchor.fridayDurationMinutes != null)) {
        val friTitle = anchor.fridayTitle?.takeIf { it.isNotBlank() } ?: title
        val friStart = anchor.fridayStartTimeMinute ?: anchor.startTimeMinute
        val friDur = anchor.fridayDurationMinutes ?: anchor.durationMinutes
        val friStartVoice = if (anchor.isVoiceEnabled) anchor.fridayVoiceMessage.orEmpty() else ""
        val friEndVoice = if (anchor.isVoiceEnabled && friDur > 0) anchor.fridayEndVoiceMessage.orEmpty() else ""
        val friParts = listOf(
          "A", "3", "Fri",
          friTitle,
          formatExportTime12h(friStart),
          formatExportDuration(friDur),
          friStartVoice,
          friEndVoice,
          notifStr,
          dndStr,
          "Fri"
        )
        sb.appendLine(friParts.joinToString(" | "))
      }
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
            val p1BirthDur = (p1.originalDurationMinutes ?: p1.durationMinutes).coerceAtLeast(1)
            val p2BirthDur = (p2.originalDurationMinutes ?: p2.durationMinutes).coerceAtLeast(1)
            val pool = (p1.fluidTotalPoolMinutes ?: (p1BirthDur + p2BirthDur)).coerceAtLeast(p1BirthDur + p2BirthDur)
            val p1Start = formatExportTime12h(p1.originalStartTimeMinute ?: p1.startTimeMinute)
            val p2Start = formatExportTime12h(p2.originalStartTimeMinute ?: p2.startTimeMinute)
            val catTitle = RoutineDomainPalette.forId(p1.category).title
            val s1StartVoice = if (p1.isVoiceEnabled) p1.voiceMessage else ""
            val s1EndVoice = if (p1.isVoiceEnabled) p1.endVoiceMessage else ""
            val s2StartVoice = if (p2.isVoiceEnabled) p2.voiceMessage else ""
            val s2EndVoice = if (p2.isVoiceEnabled) p2.endVoiceMessage else ""
            val s1Safety = p1.fluidSafetyFloorMinutes.coerceIn(0, p1BirthDur)
            val s2Safety = p2.fluidSafetyFloorMinutes.coerceIn(0, p2BirthDur)
            val flex = maxOf(p1.toleranceMinutes, p1.customFlexibilityMinutes).coerceIn(0, 30)
            val buffer = p1.interTaskBufferMinutes.coerceIn(0, 30)
            val notifStr = if (p1.isSoundAlertEnabled) "Sound" else "Mute"
            val dndStr = if (p1.enableDnd) p1.dndDelayMinutes.coerceIn(0, 25).toString() else "N"
            val daysStr = formatDaysToken(p1.selectedDays)

            val parts = mutableListOf<String>()
            if (p1.isHighPriority) parts.add("P")
            parts.addAll(
              listOf(
                "S",
                catTitle,
                formatExportPool(pool),
                p1.title,
                p1Start,
                formatExportDuration(p1BirthDur),
                s1StartVoice,
                s1EndVoice,
                s1Safety.toString(),
                p2.title,
                p2Start,
                s2StartVoice,
                s2EndVoice,
                s2Safety.toString(),
                flex.toString(),
                buffer.toString(),
                notifStr,
                dndStr,
                daysStr
              )
            )
            val p1VolPct = (p1.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
            if (p1VolPct != 100) parts.add("P1Vol=$p1VolPct")
            val p2VolPct = (p2.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
            if (p2VolPct != 100) parts.add("P2Vol=$p2VolPct")

            var line = parts.joinToString(" | ")
            line += formatOptionalTaskTags(
              task = p1,
              defaultNotifTitle = p1.title,
              defaultNotifBody = s1StartVoice
            )
            sb.appendLine(line)
            continue
          }
        }

        val birthDur = (task.originalDurationMinutes ?: task.durationMinutes).coerceAtLeast(0)
        val birthStart = formatExportTime12h(task.originalStartTimeMinute ?: task.startTimeMinute)
        val catTitle = RoutineDomainPalette.forId(task.category).title
        val startVoice = if (task.isVoiceEnabled) task.voiceMessage else ""
        val notifStr = if (task.isSoundAlertEnabled) "Sound" else "Mute"
        val daysStr = formatDaysToken(task.selectedDays)

        val parts = mutableListOf<String>()
        if (task.isHighPriority) parts.add("P")
        parts.add(task.title)
        parts.add(catTitle)
        parts.add(birthStart)
        parts.add(formatExportDuration(birthDur))

        if (birthDur == 0) {
          val delStr = if (task.isAutoDeleteEnabled) task.autoDeleteDays.coerceIn(1, 365).toString() else "N"
          parts.addAll(listOf(startVoice, notifStr, delStr, daysStr))
        } else {
          val endVoice = if (task.isVoiceEnabled) task.endVoiceMessage else ""
          val flex = maxOf(task.toleranceMinutes, task.customFlexibilityMinutes).coerceIn(0, 30)
          val buffer = task.interTaskBufferMinutes.coerceIn(0, 30)
          val dndStr = if (task.enableDnd) task.dndDelayMinutes.coerceIn(0, 25).toString() else "N"
          parts.addAll(
            listOf(
              startVoice,
              endVoice,
              flex.toString(),
              buffer.toString(),
              notifStr,
              dndStr,
              daysStr
            )
          )
        }

        val volPct = (task.voiceVolume.coerceIn(0f, 1f) * 100).toInt()
        if (volPct != 100) parts.add("Vol=$volPct")

        var line = parts.joinToString(" | ")
        line += formatOptionalTaskTags(
          task = task,
          defaultNotifTitle = task.title,
          defaultNotifBody = startVoice
        )
        sb.appendLine(line)
      }
    }

    return sb.toString().trimEnd()
  }

  private fun formatExportTime12h(totalMinutes: Int): String = RoutineTask.formatTime(totalMinutes)

  private fun formatExportDuration(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    return if (safe >= 60) {
      String.format("%d:%02d", safe / 60, safe % 60)
    } else {
      safe.toString()
    }
  }

  private fun formatExportPool(poolMinutes: Int): String {
    val safe = poolMinutes.coerceAtLeast(2)
    return if (safe % 60 == 0 && (safe / 60) in 1..12) {
      (safe / 60).toString()
    } else {
      formatExportDuration(safe)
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
      upper in setOf("N", "NONE", "NO", "FALSE", "0") -> PauseTagResolution()
      upper == "TODAY" -> {
        val endOfToday = java.util.Calendar.getInstance().apply {
          set(java.util.Calendar.HOUR_OF_DAY, 23)
          set(java.util.Calendar.MINUTE, 59)
          set(java.util.Calendar.SECOND, 59)
          set(java.util.Calendar.MILLISECOND, 999)
        }.timeInMillis
        PauseTagResolution(isPausedTodayOnly = true, pausedUntilDateMillis = endOfToday)
      }
      upper in setOf("INDEF", "INDEFINITE", "INDEFINITELY") ->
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

  private fun parseBoolMod(raw: String, fallback: Boolean): Boolean {
    return when (raw.trim().uppercase()) {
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

  private fun formatDaysToken(days: Set<RoutineDay>): String {
    return when {
      days.isEmpty() -> "NONE"
      days.size == 7 -> "D"
      else -> days.sortedBy { it.ordinal }.joinToString(",") { it.shortName }
    }
  }
}
