package com.example.service

import android.app.AlarmManager
import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.DocumentsContract
import android.provider.Settings
import android.service.notification.Condition
import android.speech.tts.TextToSpeech
import com.example.data.RoutineRepository
import com.example.engine.SchedulerEngine
import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskType
import com.example.receiver.RoutineAlarmReceiver
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object AutomationManager {

  const val ACTION_START_TASK = "com.example.ACTION_START_TASK"
  const val ACTION_END_TASK = "com.example.ACTION_END_TASK"
  const val ACTION_APPLY_DND = "com.example.ACTION_APPLY_DND"
  const val EXTRA_TASK_ID = "extra_task_id"
  const val EXTRA_TASK_TITLE = "extra_task_title"
  const val EXTRA_VOICE_MESSAGE = "extra_voice_message"
  const val EXTRA_ENABLE_DND = "extra_enable_dnd"
  const val EXTRA_ENABLE_HAPTIC = "extra_enable_haptic"
  const val EXTRA_IS_VOICE_ENABLED = "extra_is_voice_enabled"
  const val EXTRA_IS_SOUND_ALERT_ENABLED = "extra_is_sound_alert_enabled"
  const val EXTRA_CUSTOM_RINGTONE_URI = "extra_custom_ringtone_uri"
  const val EXTRA_NOTIFICATION_TITLE = "extra_notification_title"
  const val EXTRA_NOTIFICATION_BODY = "extra_notification_body"
  const val EXTRA_VOICE_VOLUME = "extra_voice_volume"
  const val EXTRA_CATEGORY_EMOJI = "extra_category_emoji"
  const val EXTRA_CATEGORY_NAME = "extra_category_name"
  const val EXTRA_FORMATTED_DURATION = "extra_formatted_duration"
  const val EXTRA_FORMATTED_END_TIME = "extra_formatted_end_time"
  const val EXTRA_FORMATTED_DND_START_TIME = "extra_formatted_dnd_start_time"
  const val EXTRA_DND_DELAY_MINUTES = "extra_dnd_delay_minutes"
  const val EXTRA_TASK_START_MILLIS = "extra_task_start_millis"
  const val EXTRA_TASK_END_MILLIS = "extra_task_end_millis"
  const val EXTRA_END_VOICE_MESSAGE = "extra_end_voice_message"
  const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"

  fun resolveCategoryInfo(task: RoutineTask, activeDay: RoutineDay = RoutineDay.today()): Pair<String, String> {
    return when {
      task.type != TaskType.DYNAMIC || task.slotNumber != null -> {
        if (task.slotNumber == 3 && activeDay == RoutineDay.FRIDAY) "🕌" to "Friday Jumu'ah" else "⚓" to "Anchor"
      }
      else -> when (task.category?.lowercase()?.trim()) {
        "work" -> "💼" to "Productive Work"
        "studying" -> "👓" to "Studying"
        "reading" -> "📖" to "Reading"
        "training" -> "🏃" to "Training"
        "break" -> "☕" to "Break"
        "eating" -> "🍴" to "Eating"
        "sleep" -> "☁️" to "Sleep"
        "commuting" -> "🚗" to "Commuting"
        "family" -> "🏠" to "Home & Family"
        "internet" -> "🖥️" to "Internet"
        "goals" -> "🎯" to "Personal Goals"
        "relationship" -> "❤️" to "Relationship"
        "tv" -> "📺" to "TV"
        else -> "⏱️" to "Dynamic Focus"
      }
    }
  }

  private val previewLock = Any()
  @Volatile
  private var activePreviewStopHandler: (() -> Unit)? = null

  fun registerActivePreviewStop(onStop: () -> Unit) {
    synchronized(previewLock) {
      activePreviewStopHandler = onStop
    }
  }

  fun clearActivePreviewStop(onStop: () -> Unit) {
    synchronized(previewLock) {
      if (activePreviewStopHandler === onStop) {
        activePreviewStopHandler = null
      }
    }
  }

  fun stopActivePreviewVoiceIfPlaying(): Boolean {
    val handler = synchronized(previewLock) {
      val current = activePreviewStopHandler
      activePreviewStopHandler = null
      current
    } ?: return false
    try {
      handler.invoke()
    } catch (_: Exception) {}
    return true
  }

  fun configureAlarmTtsAttributes(tts: TextToSpeech?) {
    if (tts == null) return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        tts.setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        )
      }
    } catch (_: Exception) {}
  }

  fun requestTransientAlarmAudioFocus(audioManager: AudioManager?): AudioFocusRequest? {
    if (audioManager == null) return null
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val playbackAttributes = AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ALARM)
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .build()
        val afr = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
          .setAudioAttributes(playbackAttributes)
          .setAcceptsDelayedFocusGain(false)
          .setOnAudioFocusChangeListener { }
          .build()
        audioManager.requestAudioFocus(afr)
        afr
      } else {
        @Suppress("DEPRECATION")
        audioManager.requestAudioFocus(
          null,
          AudioManager.STREAM_ALARM,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        )
        null
      }
    } catch (_: Exception) {
      null
    }
  }

  fun abandonTransientAlarmAudioFocus(audioManager: AudioManager?, focusRequest: AudioFocusRequest?) {
    if (audioManager == null) return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
      } else {
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(null)
      }
    } catch (_: Exception) {}
  }

  fun createTtsVolumeParams(volume: Float): Bundle {
    val clamped = volume.coerceIn(0.0f, 1.0f)
    return Bundle().apply {
      putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM)
      putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, clamped)
    }
  }

  private val bengaliTtsLocales: List<Locale> = listOf(
    Locale.forLanguageTag("bn-BD"),
    Locale.forLanguageTag("bn-IN"),
    Locale("bn")
  )

  fun containsBengali(text: String): Boolean {
    return text.any { it in '\u0980'..'\u09FF' }
  }

  fun isBengaliTtsAvailable(tts: TextToSpeech?): Boolean {
    if (tts == null) return false
    return try {
      val localeAvailable = bengaliTtsLocales.any { locale ->
        val res = tts.isLanguageAvailable(locale)
        res >= TextToSpeech.LANG_AVAILABLE
      }
      if (localeAvailable) return true
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        val voices = tts.voices
        voices?.any { voice ->
          voice.locale?.language.equals("bn", ignoreCase = true) &&
            !voice.isNetworkConnectionRequired
        } == true
      } else {
        false
      }
    } catch (_: Exception) {
      false
    }
  }

  data class VoicePreset(
    val id: String,
    val label: String,
    val emoji: String,
    val description: String,
    val category: String,
    val preferredGender: String,
    val pitch: Float,
    val nativeMalePitch: Float? = null,
    val speechRate: Float,
    val defaultSampleText: String,
    val voiceSlotIndex: Int = 0
  )

  val VOICE_PRESETS: List<VoicePreset> = listOf(
    // Female Collection
    VoicePreset(
      id = "natural_female",
      label = "Natural Female",
      emoji = "🌸",
      description = "Warm, clear & balanced studio voice",
      category = "female",
      preferredGender = "female",
      pitch = 1.02f,
      speechRate = 0.98f,
      defaultSampleText = "স্বাগতম! আপনার নির্ধারিত রুটিন কাজ শুরু করার সময় হয়েছে।",
      voiceSlotIndex = 0
    ),
    VoicePreset(
      id = "calm_female",
      label = "Calm Soft Female",
      emoji = "🌙",
      description = "Soft, gentle & unhurried cadence",
      category = "female",
      preferredGender = "female",
      pitch = 1.04f,
      speechRate = 0.90f,
      defaultSampleText = "শান্ত মনে আপনার পরবর্তী কাজটি এখনই শুরু করুন।",
      voiceSlotIndex = 1
    ),
    VoicePreset(
      id = "sweet_melodic_female",
      label = "Sweet Melodic Female",
      emoji = "✨",
      description = "Bright, friendly & uplifting tone",
      category = "female",
      preferredGender = "female",
      pitch = 1.08f,
      speechRate = 1.00f,
      defaultSampleText = "নতুন সেশনের সময় হয়ে গেছে, মনোযোগ দিয়ে শুরু করুন।",
      voiceSlotIndex = 2
    ),
    VoicePreset(
      id = "executive_female",
      label = "Crisp Executive Female",
      emoji = "💼",
      description = "Articulate, confident & focused pace",
      category = "female",
      preferredGender = "female",
      pitch = 0.98f,
      speechRate = 1.05f,
      defaultSampleText = "আপনার ফোকাস টাইম শুরু হয়েছে, এখন কাজ শুরু করুন।",
      voiceSlotIndex = 0
    ),
    VoicePreset(
      id = "night_sanctuary_female",
      label = "Night Sanctuary Female",
      emoji = "🕯️",
      description = "Extra soft, slow & peaceful bedtime tone",
      category = "female",
      preferredGender = "female",
      pitch = 0.97f,
      speechRate = 0.86f,
      defaultSampleText = "রাতের বিশ্রামের সময় হয়েছে, সারাদিনের কাজ গুছিয়ে নিন।",
      voiceSlotIndex = 1
    ),
    // Youth 10–15 yrs Collection
    VoicePreset(
      id = "teen_girl",
      label = "Young Girl (10–15 yrs)",
      emoji = "🎀",
      description = "Light, bright & youthful girl voice",
      category = "youth",
      preferredGender = "female",
      pitch = 1.11f,
      speechRate = 1.03f,
      defaultSampleText = "হ্যালো! আপনার রুটিনের নতুন কাজ শুরু করার সময় হয়েছে।",
      voiceSlotIndex = 2
    ),
    VoicePreset(
      id = "cheerful_kid_girl",
      label = "Sweet Kid Girl (10–12 yrs)",
      emoji = "🦋",
      description = "Airy, cheerful & sweet young girl tone",
      category = "youth",
      preferredGender = "female",
      pitch = 1.12f,
      speechRate = 1.04f,
      defaultSampleText = "সময় হয়ে গেছে! এখন সুন্দরভাবে কাজটি শুরু করা যাক।",
      voiceSlotIndex = 3
    ),
    VoicePreset(
      id = "teen_boy",
      label = "Young Boy (10–15 yrs)",
      emoji = "🧢",
      description = "Clear, lively & youthful boy voice",
      category = "youth",
      preferredGender = "male",
      pitch = 1.03f,
      nativeMalePitch = 1.06f,
      speechRate = 1.03f,
      defaultSampleText = "হ্যালো! এখন আপনার নির্ধারিত রুটিন সেশন শুরু করার সময়।",
      voiceSlotIndex = 0
    ),
    // Male & Studio Collection
    VoicePreset(
      id = "deep_male",
      label = "Deep Calm Male",
      emoji = "🎙️",
      description = "Rich, resonant & commanding baritone",
      category = "male",
      preferredGender = "male",
      pitch = 0.88f,
      nativeMalePitch = 0.91f,
      speechRate = 0.93f,
      defaultSampleText = "এখন আপনার নির্ধারিত গুরুত্বপূর্ণ কাজ শুরু করার সময় হয়েছে।",
      voiceSlotIndex = 1
    ),
    VoicePreset(
      id = "crisp_male",
      label = "Crisp Focus Male",
      emoji = "⚡",
      description = "Energetic, articulate & brisk delivery",
      category = "male",
      preferredGender = "male",
      pitch = 0.93f,
      nativeMalePitch = 0.99f,
      speechRate = 1.03f,
      defaultSampleText = "সময় হয়ে গেছে, পূর্ণ মনোযোগে কাজটি শুরু করুন।",
      voiceSlotIndex = 2
    ),
    VoicePreset(
      id = "mentor_male",
      label = "Warm Mentor Male",
      emoji = "📖",
      description = "Steady, wise & unhurried narrator",
      category = "male",
      preferredGender = "male",
      pitch = 0.90f,
      nativeMalePitch = 0.95f,
      speechRate = 0.89f,
      defaultSampleText = "ধীরস্থিরভাবে আপনার পরবর্তী রুটিন ধাপটি শুরু করুন।",
      voiceSlotIndex = 3
    ),
    VoicePreset(
      id = "neutral_studio",
      label = "Neutral Studio",
      emoji = "🎧",
      description = "Balanced default reference tone",
      category = "male",
      preferredGender = "neutral",
      pitch = 1.00f,
      speechRate = 0.99f,
      defaultSampleText = "আপনার রুটিন অ্যালার্ট এখন সক্রিয় হয়েছে।",
      voiceSlotIndex = 0
    )
  )

  data class DiscoveredTtsVoice(
    val id: String,
    val enginePackage: String,
    val voiceName: String,
    val label: String,
    val localeTag: String,
    val languageLabel: String,
    val quality: Int
  )

  data class ScriptSegment(
    val text: String,
    val languageCode: String
  )

  private val discoveredVoicesCache = ConcurrentHashMap<String, DiscoveredTtsVoice>()

  fun parseSysVoiceId(id: String?): Pair<String, String>? {
    if (id.isNullOrBlank() || !id.startsWith("sys:")) return null
    val raw = id.removePrefix("sys:")
    val sep = raw.indexOf('|')
    if (sep <= 0 || sep >= raw.length - 1) return null
    val pkg = raw.substring(0, sep).trim()
    val voiceName = raw.substring(sep + 1).trim()
    if (pkg.isBlank() || voiceName.isBlank()) return null
    return pkg to voiceName
  }

  private fun cleanEngineShortName(enginePackage: String): String {
    val lower = enginePackage.lowercase(Locale.ROOT)
    return when {
      lower.contains("google") -> "Google"
      lower.contains("samsung") -> "Samsung"
      lower.contains("rhvoice") -> "RHVoice"
      lower.contains("espeak") -> "eSpeak"
      lower.contains("sherpa") -> "Sherpa"
      lower.contains("ivona") -> "Ivona"
      else -> enginePackage.substringAfterLast('.').replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
      }.ifBlank { "Device" }
    }
  }

  private fun formatDiscoveredVoiceLabel(
    locale: Locale?,
    voiceName: String,
    enginePackage: String
  ): Pair<String, String> {
    val langCode = locale?.language?.lowercase(Locale.ROOT).orEmpty()
    val country = locale?.country?.uppercase(Locale.ROOT).orEmpty()
    val langName = when (langCode) {
      "bn" -> "Bangla"
      "en" -> "English"
      "ar" -> "Arabic"
      "hi" -> "Hindi"
      "ur" -> "Urdu"
      else -> locale?.getDisplayLanguage(Locale.ENGLISH)?.takeIf { it.isNotBlank() } ?: "System"
    }
    val languageLabel = if (country.isNotBlank()) "$langName ($country)" else langName
    val lowerName = voiceName.lowercase(Locale.ROOT)
    val styleHint = when {
      lowerName.contains("female") || lowerName.contains("woman") || lowerName.contains("bnf") ||
        lowerName.contains("bdf") || lowerName.contains("sfg") || lowerName.contains("tpf") ||
        lowerName.contains("sfc") || lowerName.contains("iob") -> "Female"
      lowerName.contains("male") || lowerName.contains("man") || lowerName.contains("bnm") ||
        lowerName.contains("bdm") || lowerName.contains("tpm") || lowerName.contains("tpd") ||
        lowerName.contains("iom") || lowerName.contains("iol") || lowerName.contains("rjs") ||
        lowerName.contains("bnc") -> "Male"
      else -> null
    }
    val tailCode = voiceName
      .substringAfterLast('#')
      .substringAfterLast('-')
      .removeSuffix("_local")
      .take(10)
      .uppercase(Locale.ROOT)
    val engineLabel = cleanEngineShortName(enginePackage)
    val detail = listOfNotNull(styleHint, tailCode.takeIf { it.isNotBlank() && styleHint == null })
      .joinToString(" ")
    val label = if (detail.isNotBlank()) {
      "$languageLabel • $detail ($engineLabel)"
    } else {
      "$languageLabel ($engineLabel)"
    }
    return label to languageLabel
  }

  fun resolveVoiceLabel(context: Context, id: String?): String {
    if (id.isNullOrBlank()) return VOICE_PRESETS.first().label
    discoveredVoicesCache[id]?.let { return it.label }
    val parsed = parseSysVoiceId(id)
    if (parsed != null) {
      val (pkg, voiceName) = parsed
      val cleanToken = voiceName
        .replace('#', ' ')
        .replace('_', ' ')
        .replace('-', ' ')
        .trim()
      val lower = cleanToken.lowercase(Locale.ROOT)
      val inferredLang = when {
        lower.contains("bn bd") || lower.contains("bn in") || lower.startsWith("bn") -> "Bangla"
        lower.contains("en us") || lower.contains("en gb") || lower.startsWith("en") -> "English"
        lower.contains("ar ") || lower.startsWith("ar") -> "Arabic"
        else -> null
      }
      val engineShort = cleanEngineShortName(pkg)
      return if (inferredLang != null) "$inferredLang • $engineShort Voice" else "$engineShort Voice"
    }
    return getVoicePreset(id).label
  }

  fun scanInstalledTtsVoices(context: Context, onResult: (List<DiscoveredTtsVoice>) -> Unit) {
    val appCtx = context.applicationContext ?: context
    val mainHandler = Handler(Looper.getMainLooper())
    val pm = appCtx.packageManager
    val orderedPackages = linkedSetOf<String>()

    fun addIfValid(pkg: String?) {
      if (!pkg.isNullOrBlank()) orderedPackages.add(pkg)
    }

    if (hasGoogleTtsEngine(appCtx)) {
      addIfValid("com.google.android.tts")
    }
    try {
      val probe = TextToSpeech(appCtx, null)
      addIfValid(probe.defaultEngine)
      probe.engines?.forEach { info -> addIfValid(info.name) }
      probe.shutdown()
    } catch (_: Throwable) {}

    if (pm != null) {
      val intentActions = listOf(
        TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE,
        "android.speech.tts.TextToSpeech.Engine"
      )
      for (action in intentActions) {
        try {
          val ttsIntent = Intent(action)
          val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentServices(ttsIntent, PackageManager.ResolveInfoFlags.of(0L))
          } else {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(ttsIntent, 0)
          }
          for (ri in services) {
            addIfValid(ri.serviceInfo?.packageName)
          }
        } catch (_: Throwable) {}
      }
    }

    if (orderedPackages.isEmpty()) {
      mainHandler.post { onResult(emptyList()) }
      return
    }

    val packages = orderedPackages.toList()
    val pending = AtomicInteger(packages.size)
    val collected = ConcurrentHashMap<String, DiscoveredTtsVoice>()

    fun finishOne() {
      if (pending.decrementAndGet() <= 0) {
        val sorted = collected.values
          .sortedWith(
            compareBy<DiscoveredTtsVoice>(
              {
                when {
                  it.localeTag.startsWith("bn", ignoreCase = true) -> 0
                  it.localeTag.startsWith("en", ignoreCase = true) -> 1
                  else -> 2
                }
              },
              { if (it.enginePackage == "com.google.android.tts") 0 else 1 },
              { -it.quality },
              { it.label }
            )
          )
        sorted.forEach { discoveredVoicesCache[it.id] = it }
        mainHandler.post { onResult(sorted) }
      }
    }

    for (pkg in packages) {
      var tempTts: TextToSpeech? = null
      try {
        tempTts = TextToSpeech(appCtx, { status ->
          try {
            if (status == TextToSpeech.SUCCESS && tempTts != null) {
              val voices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                try {
                  tempTts?.voices?.filter { !it.isNetworkConnectionRequired }.orEmpty()
                } catch (_: Throwable) {
                  emptyList()
                }
              } else {
                emptyList()
              }
              for (voice in voices) {
                val name = voice.name ?: continue
                val id = "sys:$pkg|$name"
                val locale = voice.locale
                val localeTag = locale?.toLanguageTag().orEmpty()
                val (label, langLabel) = formatDiscoveredVoiceLabel(locale, name, pkg)
                collected[id] = DiscoveredTtsVoice(
                  id = id,
                  enginePackage = pkg,
                  voiceName = name,
                  label = label,
                  localeTag = localeTag,
                  languageLabel = langLabel,
                  quality = voice.quality
                )
              }
            }
          } catch (_: Throwable) {
          } finally {
            try {
              tempTts?.shutdown()
            } catch (_: Throwable) {}
            finishOne()
          }
        }, pkg)
      } catch (_: Throwable) {
        try {
          tempTts?.shutdown()
        } catch (_: Throwable) {}
        finishOne()
      }
    }
  }

  private fun detectCharScript(ch: Char): String? {
    return when {
      ch in '\u0980'..'\u09FF' -> "bn"
      ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' -> "ar"
      ch in '\u0900'..'\u097F' -> "hi"
      ch in '\u0400'..'\u04FF' -> "ru"
      ch in '\u4E00'..'\u9FFF' || ch in '\u3040'..'\u30FF' || ch in '\uAC00'..'\uD7AF' -> "cjk"
      ch in 'A'..'Z' || ch in 'a'..'z' -> "en"
      else -> null
    }
  }

  fun shapeProsodyText(raw: String): String {
    val trimmed = raw.trim().replace(Regex("\\s+"), " ")
    if (trimmed.isBlank()) return ""
    var shaped = trimmed
      .replace("→", ", to ")
      .replace("•", ", ")
      .replace("...", "… ")
      .replace(";", ", ")
      .replace(":", ", ")
      .replace("—", ", ")
      .replace(" - ", ", ")
      .replace(" | ", ", ")
      .replace(Regex(",\\s*,+"), ", ")
      .replace(Regex("\\s+"), " ")
      .trim()
    val last = shaped.lastOrNull()
    if (last != null && last !in charArrayOf('.', '!', '?', '।', '…', '؟')) {
      shaped += if (containsBengali(shaped)) "।" else "."
    }
    return shaped
  }

  fun segmentByScript(text: String): List<ScriptSegment> {
    val cleaned = text.trim()
    if (cleaned.isEmpty()) return emptyList()
    val result = mutableListOf<ScriptSegment>()
    val current = StringBuilder()
    var currentScript: String? = null

    for (ch in cleaned) {
      val script = detectCharScript(ch)
      if (script == null) {
        current.append(ch)
      } else if (currentScript == null || currentScript == script) {
        currentScript = script
        current.append(ch)
      } else {
        val segmentStr = current.toString().trim()
        if (segmentStr.isNotEmpty()) {
          result.add(ScriptSegment(segmentStr, currentScript))
        }
        current.clear()
        current.append(ch)
        currentScript = script
      }
    }
    val tail = current.toString().trim()
    if (tail.isNotEmpty()) {
      val fallbackLang = currentScript ?: if (containsBengali(tail)) "bn" else "en"
      result.add(ScriptSegment(tail, fallbackLang))
    }
    return result
  }

  fun getVoicePreset(id: String?): VoicePreset {
    return VOICE_PRESETS.firstOrNull { it.id == id } ?: VOICE_PRESETS.first()
  }

  private fun matchesPreferredGender(voiceName: String, preferredGender: String): Boolean {
    val lower = voiceName.lowercase(Locale.ROOT)
    val isFemale = lower.contains("female") ||
      lower.contains("woman") ||
      lower.contains("tpf") ||
      lower.contains("sfg") ||
      lower.contains("sfc") ||
      lower.contains("iob") ||
      lower.contains("gba") ||
      lower.contains("ban") ||
      lower.contains("bin") ||
      lower.contains("bnf") ||
      lower.contains("bdf")
    val isMale = !isFemale &&
      (lower.contains("male") ||
        lower.contains("man") ||
        lower.contains("tpd") ||
        lower.contains("tpm") ||
        lower.contains("iom") ||
        lower.contains("iol") ||
        lower.contains("gbd") ||
        lower.contains("rjs") ||
        lower.contains("sfs") ||
        lower.contains("bnm") ||
        lower.contains("bdm") ||
        lower.contains("bnc"))
    return when (preferredGender) {
      "female" -> isFemale
      "male" -> isMale
      else -> false
    }
  }

  private fun selectOfflineQualityVoice(
    voices: List<android.speech.tts.Voice>,
    preset: VoicePreset,
    allowAnyFallback: Boolean
  ): android.speech.tts.Voice? {
    if (voices.isEmpty()) return null
    val comparator = compareByDescending<android.speech.tts.Voice> { it.quality }.thenBy { it.name }
    val candidates = if (preset.preferredGender != "neutral") {
      val offlineGender = voices
        .filter { !it.isNetworkConnectionRequired && matchesPreferredGender(it.name, preset.preferredGender) }
        .sortedWith(comparator)
      if (offlineGender.isNotEmpty()) {
        offlineGender
      } else {
        val anyGender = voices
          .filter { matchesPreferredGender(it.name, preset.preferredGender) }
          .sortedWith(comparator)
        if (anyGender.isNotEmpty() || !allowAnyFallback) {
          anyGender
        } else {
          val offlineAny = voices.filter { !it.isNetworkConnectionRequired }.sortedWith(comparator)
          offlineAny.ifEmpty { voices.sortedWith(comparator) }
        }
      }
    } else {
      val offlineAny = voices.filter { !it.isNetworkConnectionRequired }.sortedWith(comparator)
      if (offlineAny.isNotEmpty()) offlineAny else voices.sortedWith(comparator)
    }
    if (candidates.isEmpty()) return null
    val index = preset.voiceSlotIndex.coerceAtLeast(0) % candidates.size
    return candidates[index]
  }

  private fun applyLanguageForSegment(
    tts: TextToSpeech,
    segmentText: String,
    languageHint: String,
    voicePresetId: String
  ): Boolean {
    configureAlarmTtsAttributes(tts)
    val sysVoice = parseSysVoiceId(voicePresetId)
    if (sysVoice != null) {
      val (_, targetVoiceName) = sysVoice
      val exactVoice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        try {
          tts.voices?.firstOrNull { it.name == targetVoiceName }
        } catch (_: Throwable) {
          null
        }
      } else null
      val exactLang = exactVoice?.locale?.language?.lowercase(Locale.ROOT)
      if (exactVoice != null && (exactLang == languageHint || languageHint.isBlank())) {
        try {
          tts.voice = exactVoice
          exactVoice.locale?.let { tts.language = it }
        } catch (_: Throwable) {}
        tts.setPitch(1.0f)
        tts.setSpeechRate(0.98f)
        return true
      }
    }

    val preset = getVoicePreset(voicePresetId)
    var selectedDistinctMaleVoice = false
    val resolvedLang = languageHint.ifBlank {
      if (containsBengali(segmentText)) "bn" else "en"
    }
    val languageOk = when (resolvedLang) {
      "bn" -> {
        val matchedLocale = bengaliTtsLocales.firstOrNull { locale ->
          tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        }
        if (matchedLocale != null) {
          tts.language = matchedLocale
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val bnVoices = tts.voices?.filter { voice ->
              voice.locale?.language.equals("bn", ignoreCase = true)
            }.orEmpty()
            val matchingVoice = selectOfflineQualityVoice(bnVoices, preset, allowAnyFallback = true)
            if (matchingVoice != null) {
              tts.voice = matchingVoice
              if (preset.preferredGender == "male" && matchesPreferredGender(matchingVoice.name, "male")) {
                selectedDistinctMaleVoice = true
              }
            }
          }
          true
        } else {
          tts.language = Locale.forLanguageTag("bn-BD")
          false
        }
      }
      "ar", "hi", "ru" -> {
        val candidateLocale = Locale(resolvedLang)
        val avail = tts.isLanguageAvailable(candidateLocale) >= TextToSpeech.LANG_AVAILABLE
        if (avail) {
          tts.language = candidateLocale
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val voices = tts.voices?.filter { it.locale?.language.equals(resolvedLang, ignoreCase = true) }.orEmpty()
            selectOfflineQualityVoice(voices, preset, allowAnyFallback = true)?.let { tts.voice = it }
          }
          true
        } else {
          tts.language = Locale.US
          false
        }
      }
      else -> {
        val englishCandidates = listOf(Locale.US, Locale.ENGLISH, Locale.getDefault())
        val matchedEnglish = englishCandidates.firstOrNull { locale ->
          tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        } ?: Locale.US
        tts.language = matchedEnglish
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          val enVoices = tts.voices?.filter { voice ->
            voice.locale?.language.equals("en", ignoreCase = true)
          }.orEmpty()
          val matchingVoice = selectOfflineQualityVoice(enVoices, preset, allowAnyFallback = false)
          if (matchingVoice != null) {
            tts.voice = matchingVoice
            if (preset.preferredGender == "male" && matchesPreferredGender(matchingVoice.name, "male")) {
              selectedDistinctMaleVoice = true
            }
          }
        }
        true
      }
    }

    val effectivePitch = if (sysVoice != null) {
      1.0f
    } else if (preset.preferredGender == "male" && selectedDistinctMaleVoice) {
      preset.nativeMalePitch ?: (preset.pitch + 0.06f).coerceAtMost(1.04f)
    } else {
      preset.pitch
    }
    val effectiveRate = if (sysVoice != null) 0.98f else preset.speechRate
    tts.setPitch(effectivePitch)
    tts.setSpeechRate(effectiveRate)
    return languageOk
  }

  fun applyTtsLanguage(
    tts: TextToSpeech?,
    text: String,
    voicePresetId: String = "natural_female"
  ): Boolean {
    if (tts == null) return false
    return try {
      val hint = if (containsBengali(text)) "bn" else "en"
      applyLanguageForSegment(tts, text, hint, voicePresetId)
    } catch (_: Exception) {
      false
    }
  }

  fun speakWithAutoDetect(
    tts: TextToSpeech?,
    text: String,
    presetId: String = "natural_female",
    volumeParams: Bundle,
    utteranceId: String
  ): Int {
    if (tts == null) return TextToSpeech.ERROR
    val shaped = shapeProsodyText(text)
    if (shaped.isBlank()) return TextToSpeech.ERROR
    val segments = segmentByScript(shaped)
    if (segments.isEmpty()) return TextToSpeech.ERROR
    if (segments.size == 1) {
      applyLanguageForSegment(tts, segments[0].text, segments[0].languageCode, presetId)
      return tts.speak(segments[0].text, TextToSpeech.QUEUE_FLUSH, volumeParams, utteranceId)
    }
    var overallStatus = TextToSpeech.SUCCESS
    segments.forEachIndexed { idx, seg ->
      val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
      val segUttId = if (idx == segments.lastIndex) utteranceId else "${utteranceId}_seg_$idx"
      applyLanguageForSegment(tts, seg.text, seg.languageCode, presetId)
      val res = tts.speak(seg.text, queueMode, volumeParams, segUttId)
      if (res == TextToSpeech.ERROR && idx == 0) {
        overallStatus = TextToSpeech.ERROR
      }
    }
    return overallStatus
  }

  fun hasGoogleTtsEngine(context: Context): Boolean {
    val googlePkg = "com.google.android.tts"
    val pm = context.packageManager ?: return false
    try {
      val ttsIntent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
      val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentServices(ttsIntent, PackageManager.ResolveInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentServices(ttsIntent, 0)
      }
      if (services.any { it.serviceInfo?.packageName == googlePkg }) {
        return true
      }
    } catch (_: Exception) {}

    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(googlePkg, PackageManager.PackageInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(googlePkg, 0)
      }
      true
    } catch (_: Exception) {
      false
    }
  }

  fun isDndPermissionGranted(context: Context): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    return nm?.isNotificationPolicyAccessGranted == true
  }

  fun openDndSettings(context: Context) {
    try {
      val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
      context.startActivity(intent)
    } catch (_: Exception) {}
  }

  fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  fun requestIgnoreBatteryOptimizations(context: Context) {
    try {
      val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
        data = Uri.parse("package:${context.packageName}")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
      context.startActivity(intent)
    } catch (_: Exception) {
      try {
        val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(fallbackIntent)
      } catch (_: Exception) {}
    }
  }

  fun canScheduleExactAlarms(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
      am?.canScheduleExactAlarms() == true
    } else {
      true
    }
  }

  fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      try {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
      } catch (_: Exception) {}
    }
  }

  fun hasBackupStoragePermission(context: Context): Boolean {
    return try {
      val prefs = context.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)
      val rawUri = prefs.getString("key_backup_tree_uri", null)?.takeIf { it.isNotBlank() }
        ?: return false
      val treeUri = Uri.parse(rawUri)
      val hasPersistedGrant = context.contentResolver.persistedUriPermissions.any {
        it.uri == treeUri && it.isReadPermission && it.isWritePermission
      }
      if (!hasPersistedGrant) return false
      val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
      val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
      val cursor = context.contentResolver.query(
        docUri,
        arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
        null,
        null,
        null
      )
      if (cursor != null) {
        cursor.use {
          if (!it.moveToFirst()) return false
        }
      }
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun openBackupStorageSettings(context: Context) {
    openAppDetailsSettings(context)
  }

  private fun openAppDetailsSettings(context: Context) {
    try {
      val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
      context.startActivity(intent)
    } catch (_: Exception) {}
  }

  private const val PREFS_DND = "chronos_dnd_prefs"
  private const val KEY_PREVIOUS_DND_FILTER = "key_previous_dnd_filter"
  private const val KEY_ACTIVE_DND_TASK_ID = "key_active_dnd_task_id"
  private const val KEY_ZEN_RULE_ID = "key_zen_rule_id"
  internal val CHRONOS_ZEN_CONDITION_ID: Uri by lazy { Uri.parse("chronos://dnd/active") }

  fun getActiveDndTaskId(context: Context): String? {
    val prefs = context.getSharedPreferences(PREFS_DND, Context.MODE_PRIVATE)
    return prefs.getString(KEY_ACTIVE_DND_TASK_ID, null)
  }

  fun buildDndRuleDescription(
    taskTitle: String?,
    startTimeLabel: String?,
    endTimeLabel: String?
  ): String {
    val safeTitle = taskTitle?.trim().takeIf { !it.isNullOrBlank() } ?: "Chronos Focus"
    val cleanStart = startTimeLabel?.trim().orEmpty()
    val cleanEnd = endTimeLabel?.trim().orEmpty()
    return when {
      cleanStart.isNotEmpty() && cleanEnd.isNotEmpty() -> "$safeTitle • $cleanStart → $cleanEnd"
      cleanEnd.isNotEmpty() -> "$safeTitle • Ends $cleanEnd"
      else -> safeTitle
    }
  }

  private fun applyOrUpdateChronosZenRule(
    context: Context,
    nm: NotificationManager,
    prefs: SharedPreferences,
    enabled: Boolean,
    ruleLabel: String
  ): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return try {
      val existingRules = try {
        nm.automaticZenRules ?: emptyMap()
      } catch (_: Throwable) {
        emptyMap()
      }
      var ruleId = prefs.getString(KEY_ZEN_RULE_ID, null)
      for ((id, rule) in existingRules) {
        if (rule.conditionId == CHRONOS_ZEN_CONDITION_ID) {
          if (ruleId == null) {
            ruleId = id
            prefs.edit().putString(KEY_ZEN_RULE_ID, id).commit()
          } else if (id != ruleId) {
            try {
              nm.removeAutomaticZenRule(id)
            } catch (_: Throwable) {}
          }
        }
      }
      if (ruleId != null && existingRules.isNotEmpty() && !existingRules.containsKey(ruleId)) {
        ruleId = null
      }

      val effectiveName = if (enabled) ruleLabel else "Chronos Auto DND"
      val configActivity = android.content.ComponentName(context.packageName, "com.example.MainActivity")
      val rule = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        AutomaticZenRule.Builder(effectiveName, CHRONOS_ZEN_CONDITION_ID)
          .setConfigurationActivity(configActivity)
          .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
          .setEnabled(enabled)
          .setTriggerDescription(effectiveName)
          .build()
      } else {
        AutomaticZenRule(
          effectiveName,
          null,
          configActivity,
          CHRONOS_ZEN_CONDITION_ID,
          null,
          NotificationManager.INTERRUPTION_FILTER_PRIORITY,
          enabled
        )
      }

      if (ruleId != null) {
        val updated = nm.updateAutomaticZenRule(ruleId, rule)
        if (!updated) return false
        try {
          val state = if (enabled) Condition.STATE_TRUE else Condition.STATE_FALSE
          nm.setAutomaticZenRuleState(ruleId, Condition(CHRONOS_ZEN_CONDITION_ID, effectiveName, state))
        } catch (_: Throwable) {}
        true
      } else {
        if (!enabled) return false
        val createdId = nm.addAutomaticZenRule(rule)
        if (createdId.isNullOrBlank()) return false
        prefs.edit().putString(KEY_ZEN_RULE_ID, createdId).commit()
        try {
          nm.updateAutomaticZenRule(createdId, rule)
          nm.setAutomaticZenRuleState(createdId, Condition(CHRONOS_ZEN_CONDITION_ID, effectiveName, Condition.STATE_TRUE))
        } catch (_: Throwable) {}
        true
      }
    } catch (_: Throwable) {
      false
    }
  }

  fun setDndMode(
    context: Context,
    enabled: Boolean,
    taskId: String? = null,
    taskTitle: String? = null,
    startTimeLabel: String? = null,
    endTimeLabel: String? = null
  ): Boolean {
    if (!isDndPermissionGranted(context)) return false
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
    val prefs = context.getSharedPreferences(PREFS_DND, Context.MODE_PRIVATE)
    return try {
      if (enabled) {
        val currentFilter = nm.currentInterruptionFilter
        val editor = prefs.edit()
        if (currentFilter != NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
          editor.putInt(KEY_PREVIOUS_DND_FILTER, currentFilter)
        } else if (!prefs.contains(KEY_PREVIOUS_DND_FILTER)) {
          editor.putInt(KEY_PREVIOUS_DND_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
        }
        if (!taskId.isNullOrBlank()) {
          editor.putString(KEY_ACTIVE_DND_TASK_ID, taskId)
        }
        editor.commit()
        val ruleLabel = buildDndRuleDescription(taskTitle, startTimeLabel, endTimeLabel)
        val zenApplied = applyOrUpdateChronosZenRule(context, nm, prefs, enabled = true, ruleLabel = ruleLabel)
        if (!zenApplied || nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
          nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }
      } else {
        val savedFilter = prefs.getInt(KEY_PREVIOUS_DND_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
        prefs.edit().remove(KEY_ACTIVE_DND_TASK_ID).commit()
        val zenDeactivated = applyOrUpdateChronosZenRule(context, nm, prefs, enabled = false, ruleLabel = "Chronos Auto DND")
        if (!zenDeactivated || nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
          nm.setInterruptionFilter(savedFilter)
        }
      }
      true
    } catch (_: SecurityException) {
      false
    } catch (_: Exception) {
      false
    }
  }

  fun releaseDndIfHeldByTask(context: Context, taskId: String) {
    if (taskId.isBlank()) return
    val activeDndTaskId = getActiveDndTaskId(context)
    if (activeDndTaskId == taskId) {
      setDndMode(context, false, taskId)
    }
  }

  fun findZeroDelayFollowUpDndTask(context: Context, endingTaskId: String?): RoutineTask? {
    if (endingTaskId.isNullOrBlank()) return null
    return try {
      val repository = RoutineRepository(context)
      val anchors = repository.getAnchors().filter { !it.isDeleted }
      val dynamicTasks = repository.getDynamicTasks().filter { !it.isDeleted }
      val sleepDuration = repository.getSleepDurationMinutes()
      val bufferMinutes = repository.getBufferMinutes()
      val calculatedAnchors = SchedulerEngine.calculateAnchors(anchors, sleepDuration)
      val nowMillis = System.currentTimeMillis()
      val todaySchedule = SchedulerEngine.scheduleDay(
        calculatedAnchors,
        dynamicTasks,
        RoutineDay.today(),
        bufferMinutes,
        nowMillis
      )
      val endingTask = todaySchedule.scheduledTasks.firstOrNull { it.id == endingTaskId } ?: return null
      val endMinuteOfDay = ((endingTask.startTimeMinute + endingTask.durationMinutes) % 1440 + 1440) % 1440
      todaySchedule.scheduledTasks.firstOrNull { other ->
        other.id != endingTaskId &&
          other.durationMinutes > 0 &&
          other.enableDnd &&
          other.dndDelayMinutes == 0 &&
          ((other.startTimeMinute % 1440) + 1440) % 1440 == endMinuteOfDay
      }
    } catch (_: Exception) {
      null
    }
  }

  fun hasZeroDelayFollowUpDndTask(context: Context, endingTaskId: String?): Boolean {
    return findZeroDelayFollowUpDndTask(context, endingTaskId) != null
  }

  fun triggerHaptic(context: Context) {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        val vibrator = vm?.defaultVibrator
        val effect = VibrationEffect.createWaveform(
          longArrayOf(0, 120, 80, 200),
          intArrayOf(0, 255, 0, 200),
          -1
        )
        vibrator?.vibrate(effect)
      } else {
        @Suppress("DEPRECATION")
        val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          v?.vibrate(
            VibrationEffect.createWaveform(
              longArrayOf(0, 120, 80, 200),
              -1
            )
          )
        } else {
          @Suppress("DEPRECATION")
          v?.vibrate(longArrayOf(0, 120, 80, 200), -1)
        }
      }
    } catch (_: Exception) {}
  }

  fun calculateNextOccurrenceMillis(
    task: RoutineTask,
    currentMillis: Long = System.currentTimeMillis()
  ): Long {
    if (task.selectedDays.isEmpty()) return -1L

    val nowCal = Calendar.getInstance().apply { timeInMillis = currentMillis }

    for (dayOffset in 0..7) {
      val testCal = (nowCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, dayOffset)
      }

      val routineDay = when (testCal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> RoutineDay.SATURDAY
        Calendar.SUNDAY -> RoutineDay.SUNDAY
        Calendar.MONDAY -> RoutineDay.MONDAY
        Calendar.TUESDAY -> RoutineDay.TUESDAY
        Calendar.WEDNESDAY -> RoutineDay.WEDNESDAY
        Calendar.THURSDAY -> RoutineDay.THURSDAY
        Calendar.FRIDAY -> RoutineDay.FRIDAY
        else -> RoutineDay.SATURDAY
      }

      if (task.selectedDays.contains(routineDay)) {
        val dayStartMinute = if (task.slotNumber == 3 && routineDay == RoutineDay.FRIDAY) {
          task.fridayStartTimeMinute ?: task.startTimeMinute
        } else {
          task.startTimeMinute
        }

        testCal.apply {
          set(Calendar.HOUR_OF_DAY, dayStartMinute / 60)
          set(Calendar.MINUTE, dayStartMinute % 60)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }

        val taskStartMillis = testCal.timeInMillis
        val taskDuration = if (task.slotNumber == 3 && routineDay == RoutineDay.FRIDAY) {
          task.fridayDurationMinutes ?: task.durationMinutes
        } else {
          task.durationMinutes
        }
        val taskEndMillis = taskStartMillis + (taskDuration * 60L * 1000L)

        // If today and ongoing (started but not ended), preserve today's alarms
        if (dayOffset == 0 && taskStartMillis <= currentMillis && currentMillis < taskEndMillis) {
          return taskStartMillis
        }

        if (dayOffset > 0 || taskStartMillis > currentMillis + 1500L) {
          return taskStartMillis
        }
      }
    }
    return -1L
  }

  fun calculateNextOccurrenceMillis(
    startMinuteOfDay: Int,
    selectedDays: Set<RoutineDay>,
    currentMillis: Long = System.currentTimeMillis()
  ): Long {
    val dummyTask = RoutineTask(
      id = "temp_calc",
      title = "Temp",
      type = TaskType.DYNAMIC,
      startTimeMinute = startMinuteOfDay,
      durationMinutes = 0,
      selectedDays = selectedDays
    )
    return calculateNextOccurrenceMillis(dummyTask, currentMillis)
  }

  fun scheduleTaskAlarms(context: Context, task: RoutineTask) {
    if (task.isDeleted || task.isAutoDeleteExpired() || task.isCurrentlyPaused() || task.isOverflow) {
      cancelTaskAlarms(context, task.id)
      return
    }
    if (task.slotNumber == 5 && task.selectedDays.isEmpty()) {
      cancelTaskAlarms(context, task.id)
      return
    }

    val startMillis = calculateNextOccurrenceMillis(task)
    if (startMillis <= 0L) {
      cancelTaskAlarms(context, task.id)
      return
    }

    val targetCal = Calendar.getInstance().apply { timeInMillis = startMillis }
    val targetRoutineDay = calendarToRoutineDay(targetCal)
    scheduleTaskAlarmsForOccurrence(context, task, startMillis, targetRoutineDay)
  }

  private fun calendarToRoutineDay(cal: Calendar): RoutineDay {
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
      Calendar.SATURDAY -> RoutineDay.SATURDAY
      Calendar.SUNDAY -> RoutineDay.SUNDAY
      Calendar.MONDAY -> RoutineDay.MONDAY
      Calendar.TUESDAY -> RoutineDay.TUESDAY
      Calendar.WEDNESDAY -> RoutineDay.WEDNESDAY
      Calendar.THURSDAY -> RoutineDay.THURSDAY
      Calendar.FRIDAY -> RoutineDay.FRIDAY
      else -> RoutineDay.SATURDAY
    }
  }

  private val rescheduleLock = Any()
  internal val receiverScope = kotlinx.coroutines.CoroutineScope(
    kotlinx.coroutines.Dispatchers.Default + kotlinx.coroutines.SupervisorJob()
  )
  private var hasCleanedLegacySlots = false
  private val lastScheduledStartIds = HashSet<String>()
  private val lastScheduledDndIds = HashSet<String>()
  private val lastScheduledEndIds = HashSet<String>()

  private enum class AlarmKind { START, DND, END }

  private data class PlannedAlarmItem(
    val taskId: String,
    val kind: AlarmKind,
    val triggerMillis: Long,
    val pendingIntent: PendingIntent,
    val eligibleForAlarmClock: Boolean
  )

  private fun formatDurationMinutes(durationMinutes: Int): String {
    val safeMins = durationMinutes.coerceAtLeast(0)
    val h = safeMins / 60
    val m = safeMins % 60
    return when {
      h > 0 && m > 0 -> "${h}h ${m}m"
      h > 0 -> "${h}h"
      else -> "${m}m"
    }
  }

  private fun buildTaskAlarmsForOccurrence(
    context: Context,
    task: RoutineTask,
    startMillis: Long,
    targetRoutineDay: RoutineDay,
    now: Long = System.currentTimeMillis()
  ): List<PlannedAlarmItem> {
    if (task.isDeleted || task.isAutoDeleteExpired(now) || task.isCurrentlyPaused(startMillis) || task.isOverflow) {
      return emptyList()
    }
    if (task.type == TaskType.DYNAMIC &&
      task.durationMinutes <= 0 &&
      task.isAutoDeleteEnabled &&
      task.autoDeleteExpiresAtMillis != null &&
      startMillis >= task.autoDeleteExpiresAtMillis
    ) {
      return emptyList()
    }
    if (task.slotNumber == 5 && task.selectedDays.isEmpty()) {
      return emptyList()
    }

    var effectiveDurationMin = task.durationMinutes
    var effectiveTitle = task.title
    var effectiveVoiceMessage = task.voiceMessage
    var effectiveEndVoiceMessage = task.endVoiceMessage
    val effectiveDndDelay = task.dndDelayMinutes.coerceIn(0, 25)
    val effectiveVoiceVolume = task.voiceVolume.coerceIn(0.0f, 1.0f)

    // Slot 3 Friday dual-mode check: if target day is Friday, use Friday overrides while preserving explicit blanks and custom DND delay
    if (task.slotNumber == 3 && targetRoutineDay == RoutineDay.FRIDAY) {
      effectiveTitle = task.fridayTitle?.ifBlank { null } ?: task.title
      effectiveDurationMin = task.fridayDurationMinutes ?: task.durationMinutes
      effectiveVoiceMessage = task.fridayVoiceMessage ?: task.voiceMessage
      effectiveEndVoiceMessage = task.fridayEndVoiceMessage ?: ""
    }

    val isZeroDuration = effectiveDurationMin <= 0
    val targetCal = Calendar.getInstance().apply { timeInMillis = startMillis }
    val (catEmoji, catName) = resolveCategoryInfo(task, targetRoutineDay)

    val startHourMin = targetCal.get(Calendar.HOUR_OF_DAY) * 60 + targetCal.get(Calendar.MINUTE)
    val endHourMin = ((startHourMin + effectiveDurationMin) % 1440 + 1440) % 1440
    val dndStartHourMin = ((startHourMin + if (isZeroDuration) 0 else effectiveDndDelay) % 1440 + 1440) % 1440
    val formattedEndTime = if (isZeroDuration) "" else RoutineTask.formatTime(endHourMin)
    val formattedDndStartTime = if (isZeroDuration) "" else RoutineTask.formatTime(dndStartHourMin)
    val formattedEffectiveDuration = if (isZeroDuration) "0m Fixed" else formatDurationMinutes(effectiveDurationMin)
    val endMillis = startMillis + (effectiveDurationMin * 60L * 1000L)
    val items = mutableListOf<PlannedAlarmItem>()

    // 1. Task Start Alarm (only if start time is in the future)
    if (startMillis > now + 1500L) {
      val startIntent = Intent(context, RoutineAlarmReceiver::class.java).apply {
        action = ACTION_START_TASK
        putExtra(EXTRA_TASK_ID, task.id)
        putExtra(EXTRA_TASK_TITLE, effectiveTitle)
        putExtra(EXTRA_VOICE_MESSAGE, effectiveVoiceMessage)
        putExtra(EXTRA_ENABLE_DND, if (isZeroDuration) false else task.enableDnd)
        putExtra(EXTRA_ENABLE_HAPTIC, task.enableHaptic)
        putExtra(EXTRA_IS_VOICE_ENABLED, task.isVoiceEnabled)
        putExtra(EXTRA_IS_SOUND_ALERT_ENABLED, task.isSoundAlertEnabled)
        putExtra(EXTRA_CUSTOM_RINGTONE_URI, task.customRingtoneUri)
        putExtra(EXTRA_NOTIFICATION_TITLE, if (task.customNotificationTitle.isNotBlank()) task.customNotificationTitle else effectiveTitle)
        putExtra(EXTRA_NOTIFICATION_BODY, if (task.customNotificationBody.isNotBlank()) task.customNotificationBody else effectiveVoiceMessage.ifBlank { "$effectiveTitle starting now." })
        putExtra(EXTRA_VOICE_VOLUME, effectiveVoiceVolume)
        putExtra(EXTRA_CATEGORY_EMOJI, catEmoji)
        putExtra(EXTRA_CATEGORY_NAME, catName)
        putExtra(EXTRA_FORMATTED_DURATION, formattedEffectiveDuration)
        putExtra(EXTRA_FORMATTED_END_TIME, formattedEndTime)
        putExtra(EXTRA_FORMATTED_DND_START_TIME, formattedDndStartTime)
        putExtra(EXTRA_DND_DELAY_MINUTES, if (isZeroDuration) 0 else effectiveDndDelay)
        putExtra(EXTRA_DURATION_MINUTES, effectiveDurationMin)
      }

      val pendingStart = PendingIntent.getBroadcast(
        context,
        task.id.hashCode(),
        startIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      items.add(PlannedAlarmItem(task.id, AlarmKind.START, startMillis, pendingStart, eligibleForAlarmClock = true))
    }

    // Deep Sleep Immune Delayed DND via AlarmManager (only for non-zero tasks, if trigger precedes task end)
    if (!isZeroDuration && task.enableDnd && effectiveDndDelay > 0) {
      val dndTriggerMillis = startMillis + (effectiveDndDelay * 60L * 1000L)
      if (dndTriggerMillis > now && dndTriggerMillis < endMillis) {
        val dndIntent = Intent(context, RoutineAlarmReceiver::class.java).apply {
          action = ACTION_APPLY_DND
          putExtra(EXTRA_TASK_ID, task.id)
          putExtra(EXTRA_TASK_TITLE, effectiveTitle)
          putExtra(EXTRA_ENABLE_DND, task.enableDnd)
          putExtra(EXTRA_DND_DELAY_MINUTES, effectiveDndDelay)
          putExtra(EXTRA_TASK_END_MILLIS, endMillis)
          putExtra(EXTRA_FORMATTED_DND_START_TIME, formattedDndStartTime)
          putExtra(EXTRA_FORMATTED_END_TIME, formattedEndTime)
        }
        val pendingDnd = PendingIntent.getBroadcast(
          context,
          (task.id + "_dnd").hashCode(),
          dndIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        items.add(PlannedAlarmItem(task.id, AlarmKind.DND, dndTriggerMillis, pendingDnd, eligibleForAlarmClock = true))
      }
    }

    // Synchronize end alarm (skipped for 0m Fixed Reminders)
    if (!isZeroDuration && endMillis > now) {
      val endIntent = Intent(context, RoutineAlarmReceiver::class.java).apply {
        action = ACTION_END_TASK
        putExtra(EXTRA_TASK_ID, task.id)
        putExtra(EXTRA_TASK_TITLE, effectiveTitle)
        putExtra(EXTRA_ENABLE_DND, task.enableDnd)
        putExtra(EXTRA_DND_DELAY_MINUTES, effectiveDndDelay)
        putExtra(EXTRA_END_VOICE_MESSAGE, effectiveEndVoiceMessage)
        putExtra(EXTRA_IS_VOICE_ENABLED, task.isVoiceEnabled)
        putExtra(EXTRA_VOICE_VOLUME, effectiveVoiceVolume)
        putExtra(EXTRA_TASK_START_MILLIS, startMillis)
        putExtra(EXTRA_TASK_END_MILLIS, endMillis)
        putExtra(EXTRA_DURATION_MINUTES, effectiveDurationMin)
      }
      val pendingEnd = PendingIntent.getBroadcast(
        context,
        (task.id + "_end").hashCode(),
        endIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      val eligibleForAlarm = task.enableDnd || (task.isVoiceEnabled && effectiveEndVoiceMessage.isNotBlank())
      items.add(PlannedAlarmItem(task.id, AlarmKind.END, endMillis, pendingEnd, eligibleForAlarmClock = eligibleForAlarm))
    }

    return items
  }

  private fun scheduleTaskAlarmsForOccurrence(
    context: Context,
    task: RoutineTask,
    startMillis: Long,
    targetRoutineDay: RoutineDay,
    now: Long = System.currentTimeMillis(),
    skipCancel: Boolean = false
  ) {
    if (task.isDeleted || task.isAutoDeleteExpired(now) || task.isCurrentlyPaused(startMillis) || task.isOverflow) {
      if (!skipCancel) cancelTaskAlarms(context, task.id)
      return
    }
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

    if (!skipCancel) {
      cancelTaskAlarms(context, task.id)
    }

    val items = buildTaskAlarmsForOccurrence(
      context,
      task,
      startMillis,
      targetRoutineDay,
      now
    )
    val earliestAlarmClockMillis = items.filter { it.eligibleForAlarmClock }.minOfOrNull { it.triggerMillis }
    for (item in items) {
      val useAlarmClock = item.eligibleForAlarmClock &&
        earliestAlarmClockMillis != null &&
        item.triggerMillis == earliestAlarmClockMillis
      scheduleExactOrAlarmClock(am, item.triggerMillis, item.pendingIntent, useAlarmClock = useAlarmClock)
    }
  }

  private fun scheduleExactOrAlarmClock(
    am: AlarmManager,
    triggerMillis: Long,
    pendingIntent: PendingIntent,
    useAlarmClock: Boolean
  ) {
    try {
      if (useAlarmClock) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          if (am.canScheduleExactAlarms()) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMillis, pendingIntent), pendingIntent)
          } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
          }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMillis, pendingIntent), pendingIntent)
        } else {
          am.setExact(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }
      } else {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
          am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
          am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        } else {
          am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }
      }
    } catch (_: SecurityException) {
      try {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
      } catch (_: Exception) {}
    } catch (_: Exception) {}
  }

  private fun cancelSingleAlarmIntent(
    context: Context,
    am: AlarmManager,
    requestCode: Int,
    actionName: String
  ) {
    val intent = Intent(context, RoutineAlarmReceiver::class.java).apply {
      action = actionName
    }
    val pi = PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) {
      am.cancel(pi)
      pi.cancel()
    }
  }

  fun cancelTaskAlarms(context: Context, taskId: String) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    cancelSingleAlarmIntent(context, am, taskId.hashCode(), ACTION_START_TASK)
    cancelSingleAlarmIntent(context, am, (taskId + "_end").hashCode(), ACTION_END_TASK)
    cancelSingleAlarmIntent(context, am, (taskId + "_dnd").hashCode(), ACTION_APPLY_DND)
  }

  fun reconcileStaleDndState(context: Context, nowMillis: Long = System.currentTimeMillis()) {
    try {
      getActiveDndTaskId(context) ?: return
      val repository = RoutineRepository(context)
      val anchors = repository.getAnchors().filter { !it.isDeleted }
      val dynamicTasks = repository.getDynamicTasks().filter { !it.isDeleted }
      val sleepDuration = repository.getSleepDurationMinutes()
      val bufferMinutes = repository.getBufferMinutes()
      val calculatedAnchors = SchedulerEngine.calculateAnchors(anchors, sleepDuration)
      reconcileStaleDndStateInternal(context, calculatedAnchors, dynamicTasks, bufferMinutes, nowMillis)
    } catch (_: Exception) {}
  }

  private fun reconcileStaleDndStateInternal(
    context: Context,
    calculatedAnchors: List<RoutineTask>,
    dynamicTasks: List<RoutineTask>,
    bufferMinutes: Int,
    nowMillis: Long
  ) {
    try {
      val activeDndTaskId = getActiveDndTaskId(context) ?: return
      val baseCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
      var hasValidOngoingDndOccurrence = false

      for (dayOffset in -1..0) {
        val dayCal = (baseCal.clone() as Calendar).apply {
          add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        val routineDay = calendarToRoutineDay(dayCal)
        val daySchedule = SchedulerEngine.scheduleDay(
          calculatedAnchors,
          dynamicTasks,
          routineDay,
          bufferMinutes,
          dayCal.timeInMillis
        )

        val matchingTask = daySchedule.scheduledTasks.firstOrNull { it.id == activeDndTaskId }
        if (matchingTask != null && !matchingTask.isDeleted && !matchingTask.isCurrentlyPaused(nowMillis) && matchingTask.enableDnd && matchingTask.durationMinutes > 0) {
          val startCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, matchingTask.startTimeMinute / 60)
            set(Calendar.MINUTE, matchingTask.startTimeMinute % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
          }
          val startMillis = startCal.timeInMillis
          val endMillis = startMillis + matchingTask.durationMinutes * 60L * 1000L
          val effectiveDndDelay = matchingTask.dndDelayMinutes.coerceIn(0, 25)
          val effectiveDndStartMillis = startMillis + effectiveDndDelay * 60L * 1000L
          if (nowMillis in effectiveDndStartMillis until endMillis) {
            hasValidOngoingDndOccurrence = true
            break
          }
        }
      }

      if (!hasValidOngoingDndOccurrence) {
        if (!setDndMode(context, false, activeDndTaskId)) {
          val prefs = context.getSharedPreferences(PREFS_DND, Context.MODE_PRIVATE)
          if (prefs.getString(KEY_ACTIVE_DND_TASK_ID, null) == activeDndTaskId) {
            prefs.edit().remove(KEY_ACTIVE_DND_TASK_ID).commit()
          }
        }
      }
    } catch (_: Exception) {}
  }

  fun rescheduleAllAlarms(context: Context) {
    rescheduleAllAlarmsAt(context, System.currentTimeMillis())
  }

  internal fun rescheduleAllAlarmsAt(context: Context, now: Long) {
    synchronized(rescheduleLock) {
      try {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val repository = RoutineRepository(context)
        val anchors = repository.getAnchors().filter { !it.isDeleted }
        val dynamicTasks = repository.getDynamicTasks().filter { !it.isDeleted && !it.isAutoDeleteExpired(now) }
        val sleepDuration = repository.getSleepDurationMinutes()
        val bufferMinutes = repository.getBufferMinutes()
        val calculatedAnchors = SchedulerEngine.calculateAnchors(anchors, sleepDuration)

        reconcileStaleDndStateInternal(context, calculatedAnchors, dynamicTasks, bufferMinutes, now)

        val baseCal = Calendar.getInstance().apply { timeInMillis = now }
        val scheduledTaskIds = mutableSetOf<String>()
        val allPlannedAlarms = mutableListOf<PlannedAlarmItem>()

        for (dayOffset in -1..6) {
          val dayCal = (baseCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
          }
          val routineDay = calendarToRoutineDay(dayCal)
          val daySchedule = SchedulerEngine.scheduleDay(
            calculatedAnchors,
            dynamicTasks,
            routineDay,
            bufferMinutes,
            dayCal.timeInMillis
          )

          for (task in daySchedule.scheduledTasks) {
            if (task.id in scheduledTaskIds) continue
            val startCal = (dayCal.clone() as Calendar).apply {
              set(Calendar.HOUR_OF_DAY, task.startTimeMinute / 60)
              set(Calendar.MINUTE, task.startTimeMinute % 60)
              set(Calendar.SECOND, 0)
              set(Calendar.MILLISECOND, 0)
            }
            val startMillis = startCal.timeInMillis
            val endMillis = startMillis + task.durationMinutes * 60L * 1000L

            val isUpcomingOrOngoing = if (dayOffset <= 0) {
              if (task.durationMinutes <= 0) startMillis > now + 1500L else endMillis > now
            } else {
              startMillis > now
            }

            if (isUpcomingOrOngoing) {
              val built = buildTaskAlarmsForOccurrence(
                context,
                task,
                startMillis,
                routineDay,
                now
              )
              if (built.isNotEmpty()) {
                allPlannedAlarms.addAll(built)
                scheduledTaskIds.add(task.id)
              }
            }
          }
        }

        val plannedStartIds = HashSet<String>()
        val plannedDndIds = HashSet<String>()
        val plannedEndIds = HashSet<String>()
        for (item in allPlannedAlarms) {
          when (item.kind) {
            AlarmKind.START -> plannedStartIds.add(item.taskId)
            AlarmKind.DND -> plannedDndIds.add(item.taskId)
            AlarmKind.END -> plannedEndIds.add(item.taskId)
          }
        }

        if (!hasCleanedLegacySlots) {
          hasCleanedLegacySlots = true
          for (slot in 1..7) {
            cancelTaskAlarms(context, "slot_$slot")
          }
          // On initial run, also purge any stale alarms on known tasks not in planned sets
          for (task in calculatedAnchors) {
            if (task.id !in plannedStartIds) cancelSingleAlarmIntent(context, am, task.id.hashCode(), ACTION_START_TASK)
            if (task.id !in plannedDndIds) cancelSingleAlarmIntent(context, am, (task.id + "_dnd").hashCode(), ACTION_APPLY_DND)
            if (task.id !in plannedEndIds) cancelSingleAlarmIntent(context, am, (task.id + "_end").hashCode(), ACTION_END_TASK)
          }
          for (dyn in dynamicTasks) {
            if (dyn.id !in plannedStartIds) cancelSingleAlarmIntent(context, am, dyn.id.hashCode(), ACTION_START_TASK)
            if (dyn.id !in plannedDndIds) cancelSingleAlarmIntent(context, am, (dyn.id + "_dnd").hashCode(), ACTION_APPLY_DND)
            if (dyn.id !in plannedEndIds) cancelSingleAlarmIntent(context, am, (dyn.id + "_end").hashCode(), ACTION_END_TASK)
          }
        } else {
          for (id in lastScheduledStartIds) {
            if (id !in plannedStartIds) cancelSingleAlarmIntent(context, am, id.hashCode(), ACTION_START_TASK)
          }
          for (id in lastScheduledDndIds) {
            if (id !in plannedDndIds) cancelSingleAlarmIntent(context, am, (id + "_dnd").hashCode(), ACTION_APPLY_DND)
          }
          for (id in lastScheduledEndIds) {
            if (id !in plannedEndIds) cancelSingleAlarmIntent(context, am, (id + "_end").hashCode(), ACTION_END_TASK)
          }
        }

        lastScheduledStartIds.clear()
        lastScheduledStartIds.addAll(plannedStartIds)
        lastScheduledDndIds.clear()
        lastScheduledDndIds.addAll(plannedDndIds)
        lastScheduledEndIds.clear()
        lastScheduledEndIds.addAll(plannedEndIds)

        // Single earliest upcoming alarm timestamp across Start / Delayed-DND / DND-End uses setAlarmClock()
        // to pierce Deep Doze without flooding SystemUI; all subsequent future alarms use setExactAndAllowWhileIdle().
        val earliestAlarmClockMillis = allPlannedAlarms
          .filter { it.eligibleForAlarmClock }
          .minOfOrNull { it.triggerMillis }

        for (item in allPlannedAlarms) {
          val useAlarmClock = item.eligibleForAlarmClock &&
            earliestAlarmClockMillis != null &&
            item.triggerMillis == earliestAlarmClockMillis
          scheduleExactOrAlarmClock(am, item.triggerMillis, item.pendingIntent, useAlarmClock = useAlarmClock)
        }
      } catch (_: Exception) {}
    }
  }

  fun rescheduleCompletedTaskNextCycle(context: Context, taskId: String) {
    try {
      rescheduleAllAlarms(context)
    } catch (_: Exception) {}
  }

  fun startAutomationService(context: Context, task: RoutineTask) {
    if (task.isDeleted) return
    val (catEmoji, catName) = resolveCategoryInfo(task)

    val endHourMin = ((task.startTimeMinute + task.durationMinutes) % 1440 + 1440) % 1440
    val isZeroDuration = task.durationMinutes <= 0
    val formattedEndTime = if (isZeroDuration) "" else RoutineTask.formatTime(endHourMin)
    val formattedDuration = if (isZeroDuration) "0m Fixed" else task.formattedDuration

    val dndStartHourMin = ((task.startTimeMinute + if (isZeroDuration) 0 else task.dndDelayMinutes) % 1440 + 1440) % 1440
    val formattedDndStartTime = if (isZeroDuration) "" else RoutineTask.formatTime(dndStartHourMin)

    val effectiveVoiceVolume = task.voiceVolume.coerceIn(0.0f, 1.0f)

    val serviceIntent = Intent(context, RoutineAutomationService::class.java).apply {
      action = ACTION_START_TASK
      putExtra(EXTRA_TASK_ID, task.id)
      putExtra(EXTRA_TASK_TITLE, task.title)
      putExtra(EXTRA_VOICE_MESSAGE, task.voiceMessage)
      putExtra(EXTRA_ENABLE_DND, if (isZeroDuration) false else task.enableDnd)
      putExtra(EXTRA_ENABLE_HAPTIC, task.enableHaptic)
      putExtra(EXTRA_IS_VOICE_ENABLED, task.isVoiceEnabled)
      putExtra(EXTRA_IS_SOUND_ALERT_ENABLED, task.isSoundAlertEnabled)
      putExtra(EXTRA_CUSTOM_RINGTONE_URI, task.customRingtoneUri)
      putExtra(EXTRA_NOTIFICATION_TITLE, task.notificationDisplayTitle)
      putExtra(EXTRA_NOTIFICATION_BODY, task.notificationDisplayBody)
      putExtra(EXTRA_VOICE_VOLUME, effectiveVoiceVolume)
      putExtra(EXTRA_CATEGORY_EMOJI, catEmoji)
      putExtra(EXTRA_CATEGORY_NAME, catName)
      putExtra(EXTRA_FORMATTED_DURATION, formattedDuration)
      putExtra(EXTRA_FORMATTED_END_TIME, formattedEndTime)
      putExtra(EXTRA_FORMATTED_DND_START_TIME, formattedDndStartTime)
      putExtra(EXTRA_DND_DELAY_MINUTES, if (isZeroDuration) 0 else task.dndDelayMinutes)
      putExtra(EXTRA_DURATION_MINUTES, task.durationMinutes)
    }
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(serviceIntent)
      } else {
        context.startService(serviceIntent)
      }
    } catch (e: Exception) {
      try {
        context.startService(serviceIntent)
      } catch (_: Exception) {}
    }
  }
}
