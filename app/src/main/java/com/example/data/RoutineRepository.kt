package com.example.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import com.example.engine.SchedulerEngine
import com.example.model.CompletedTaskOccurrence
import com.example.model.RATING_CATCHUP_WINDOW_MILLIS
import com.example.model.RATING_EDIT_WINDOW_MILLIS
import com.example.model.RoutineDay
import com.example.model.RoutineTask
import com.example.model.TaskRatingRecord
import com.example.model.TaskType
import com.example.model.localDateIsoFromMillis
import com.example.ui.TimelineSortMode
import java.io.File
import java.security.MessageDigest
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class BackupSyncState {
  IDENTICAL,
  NO_LOCAL_DATA_BACKUP_EXISTS,
  LOCAL_DATA_NO_BACKUP,
  DIFF_DETECTED
}

data class BackupConflictState(
  val externalTimestamp: Long,
  val localTimestamp: Long,
  val anchorCount: Int,
  val dynamicTaskCount: Int
)

@androidx.compose.runtime.Immutable
data class BackupDiffSummary(
  val localDynamicCount: Int = 0,
  val localAnchorCount: Int = 7,
  val localRatingCount: Int = 0,
  val publicDynamicCount: Int = 0,
  val publicAnchorCount: Int = 7,
  val publicRatingCount: Int = 0,
  val publicTimestamp: Long? = null
)

data class BackupVaultStatus(
  val publicBackupExists: Boolean,
  val privateMirrorExists: Boolean,
  val lastBackupTimestamp: Long?,
  val publicBackupPath: String,
  val isPublicIntegrityValid: Boolean,
  val diffSummary: BackupDiffSummary? = null
)

class RoutineRepository internal constructor(
  context: Context,
  private val testPublicBackupFileOverride: File? = null
) {

  constructor(context: Context) : this(context, null)

  private val appContext: Context = context.applicationContext
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences("chronos_routine_prefs", Context.MODE_PRIVATE)

  @Volatile
  var restoredFromBackupOnStartup: Boolean = false
    private set

  private data class ParsedBackupEnvelope(
    val timestamp: Long,
    val sha256: String,
    val syncDiffSha256: String,
    val payload: JSONObject,
    val anchorsCount: Int,
    val dynamicTasksCount: Int
  )

  companion object {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val ioScope = CoroutineScope(Dispatchers.IO.limitedParallelism(1) + SupervisorJob())
    @Volatile
    private var vaultPersistJob: Job? = null
    @Volatile
    private var lastPersistedPrivatePayloadHash: String? = null

    private const val VAULT_DEBOUNCE_MS = 400L
    private const val KEY_ANCHORS = "key_anchors_json"
    private const val KEY_DYNAMIC_TASKS = "key_dynamic_tasks_json"
    private const val KEY_SLEEP_DURATION = "key_sleep_duration_mins"
    private const val KEY_BUFFER_DURATION = "key_buffer_duration_mins"
    private const val KEY_ACTIVE_DAY = "key_active_day"
    private const val KEY_SORT_MODE = "key_sort_mode"
    private const val KEY_TASK_RATING_HISTORY = "key_task_rating_history_json"
    private const val KEY_COMPLETED_OCCURRENCES = "key_completed_occurrences_json"
    private const val KEY_RATING_SYSTEM_BASELINE_MILLIS = "key_rating_system_baseline_millis"
    private const val KEY_VOICE_PRESET_ID = "key_voice_preset_id"
    private const val LEGACY_KEY_USE_SAME_VOICE_VOLUME_FOR_ALL = "key_use_same_voice_volume_for_all"
    private const val PURGE_THRESHOLD_MILLIS = 30L * 24 * 60 * 60 * 1000L // 30 Days
    private const val RATING_HISTORY_THRESHOLD_MILLIS = 90L * 24 * 60 * 60 * 1000L // 90 Days
    private const val TWENTY_FOUR_HOURS_MILLIS = RATING_EDIT_WINDOW_MILLIS
    private const val SEVEN_DAYS_MILLIS = RATING_CATCHUP_WINDOW_MILLIS
    private const val KEY_LAST_ACTIVE_EPOCH_DAY = "key_last_active_epoch_day"

    private const val KEY_HAS_LOCAL_USER_STATE = "key_has_local_user_state"
    private const val KEY_STORAGE_PROMPT_DISMISSED = "key_storage_prompt_dismissed"
    private const val KEY_HOME_BACKUP_SKIPPED = "key_home_backup_skipped"
    private const val KEY_DISMISSED_CONFLICT_TS = "key_dismissed_conflict_ts"
    private const val KEY_LAST_BACKUP_TS = "key_last_backup_ts"
    private const val KEY_BACKUP_TREE_URI = "key_backup_tree_uri"

    private const val BACKUP_MAGIC = "CHRONOS_VAULT"
    private const val BACKUP_SCHEMA_VERSION = 2
    const val CANONICAL_BACKUP_DIR = "Chronos"
    const val CANONICAL_BACKUP_FILE = "chronos_backup.json"
    private const val LEGACY_VAULT_DIR = "ChronosBackup"
    private const val LEGACY_VAULT_FILE = "chronos_vault.json"
  }

  init {
    // Force-migrate any legacy 5-minute global buffer to 0 minutes
    if (prefs.getInt(KEY_BUFFER_DURATION, 0) == 5) {
      prefs.edit().putInt(KEY_BUFFER_DURATION, 0).apply()
    }
    // Upgrade safety from v1.4: scrub legacy unified-voice-volume flag from SharedPreferences & private mirror
    if (prefs.contains(LEGACY_KEY_USE_SAME_VOICE_VOLUME_FOR_ALL)) {
      prefs.edit().remove(LEGACY_KEY_USE_SAME_VOICE_VOLUME_FOR_ALL).apply()
      lastPersistedPrivatePayloadHash = null
      persistPrivateMirrorAsync()
    }
  }

  fun hasLocalUserState(): Boolean = prefs.getBoolean(KEY_HAS_LOCAL_USER_STATE, false)

  fun isStoragePromptDismissed(): Boolean = prefs.getBoolean(KEY_STORAGE_PROMPT_DISMISSED, false)

  fun dismissStoragePrompt() {
    prefs.edit().putBoolean(KEY_STORAGE_PROMPT_DISMISSED, true).apply()
  }

  fun isHomeBackupSkipped(): Boolean = prefs.getBoolean(KEY_HOME_BACKUP_SKIPPED, false)

  fun setHomeBackupSkipped(skipped: Boolean) {
    prefs.edit().putBoolean(KEY_HOME_BACKUP_SKIPPED, skipped).apply()
  }

  fun setBackupTreeUri(uri: Uri?) {
    prefs.edit().apply {
      if (uri == null) remove(KEY_BACKUP_TREE_URI)
      else putString(KEY_BACKUP_TREE_URI, uri.toString())
    }.apply()
  }

  fun getBackupTreeUri(): Uri? {
    val raw = prefs.getString(KEY_BACKUP_TREE_URI, null)?.takeIf { it.isNotBlank() } ?: return null
    return try {
      Uri.parse(raw)
    } catch (_: Exception) {
      null
    }
  }

  fun hasPersistedBackupTreeAccess(): Boolean {
    if (testPublicBackupFileOverride != null) return true
    val treeUri = getBackupTreeUri() ?: return false
    return try {
      val hasGrant = appContext.contentResolver.persistedUriPermissions.any {
        it.uri == treeUri && it.isReadPermission && it.isWritePermission
      }
      if (!hasGrant) return false
      val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
      val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
      val cursor = appContext.contentResolver.query(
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

  private fun queryChildDocument(
    treeUri: Uri,
    parentDocId: String,
    displayName: String,
    wantDir: Boolean
  ): Pair<String, Uri>? {
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
    val projection = arrayOf(
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE
    )
    appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
      val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
      val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
      val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
      while (cursor.moveToNext()) {
        val docId = if (idCol >= 0) cursor.getString(idCol) else null
        val name = if (nameCol >= 0) cursor.getString(nameCol) else null
        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
        if (docId != null && name != null && name.equals(displayName, ignoreCase = true)) {
          val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
          if (isDir == wantDir) {
            return docId to DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
          }
        }
      }
    }
    return null
  }

  private fun resolveOrCreateBackupDocumentUri(treeUri: Uri, createIfMissing: Boolean): Uri? {
    return try {
      val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
      val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
      var rootName: String? = null
      appContext.contentResolver.query(
        rootDocUri,
        arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
        null,
        null,
        null
      )?.use { c ->
        if (c.moveToFirst()) {
          val idx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
          if (idx >= 0) rootName = c.getString(idx)
        }
      }

      val targetParentDocId: String
      val targetParentUri: Uri
      if (rootName?.equals(CANONICAL_BACKUP_DIR, ignoreCase = true) == true) {
        targetParentDocId = rootDocId
        targetParentUri = rootDocUri
      } else {
        val existingDir = queryChildDocument(treeUri, rootDocId, CANONICAL_BACKUP_DIR, wantDir = true)
        if (existingDir != null) {
          targetParentDocId = existingDir.first
          targetParentUri = existingDir.second
        } else if (createIfMissing) {
          val createdDirUri = DocumentsContract.createDocument(
            appContext.contentResolver,
            rootDocUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            CANONICAL_BACKUP_DIR
          ) ?: return null
          targetParentUri = createdDirUri
          targetParentDocId = DocumentsContract.getDocumentId(createdDirUri)
        } else {
          return null
        }
      }

      val existingFile = queryChildDocument(treeUri, targetParentDocId, CANONICAL_BACKUP_FILE, wantDir = false)
      if (existingFile != null) {
        return existingFile.second
      }
      if (!createIfMissing) return null
      DocumentsContract.createDocument(
        appContext.contentResolver,
        targetParentUri,
        "application/json",
        CANONICAL_BACKUP_FILE
      )
    } catch (_: Throwable) {
      null
    }
  }

  private fun readSafDocumentTextAndTimestamp(docUri: Uri): Pair<String, Long>? {
    return try {
      val raw = appContext.contentResolver.openInputStream(docUri)?.use { input ->
        input.bufferedReader(Charsets.UTF_8).readText()
      } ?: return null
      var lastMod = System.currentTimeMillis()
      try {
        appContext.contentResolver.query(
          docUri,
          arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
          null,
          null,
          null
        )?.use { c ->
          if (c.moveToFirst()) {
            val idx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            if (idx >= 0 && !c.isNull(idx)) {
              lastMod = c.getLong(idx).coerceAtLeast(0L)
            }
          }
        }
      } catch (_: Exception) {}
      raw to lastMod
    } catch (_: Throwable) {
      null
    }
  }

  private fun writeSafDocumentText(docUri: Uri, content: String): Boolean {
    return try {
      val out = try {
        appContext.contentResolver.openOutputStream(docUri, "wt")
      } catch (_: Exception) {
        appContext.contentResolver.openOutputStream(docUri, "w")
      } ?: return false
      out.use { stream ->
        stream.write(content.toByteArray(Charsets.UTF_8))
        stream.flush()
      }
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun hasPublicBackup(): Boolean {
    val overrideFile = testPublicBackupFileOverride
    if (overrideFile != null) {
      return try {
        overrideFile.exists() && overrideFile.length() > 0L
      } catch (_: Exception) {
        false
      }
    }
    val treeUri = getBackupTreeUri() ?: return false
    if (!hasPersistedBackupTreeAccess()) return false
    return resolveOrCreateBackupDocumentUri(treeUri, createIfMissing = false) != null
  }

  fun getPublicBackupFile(): File {
    testPublicBackupFileOverride?.let { return it }
    return File(File(appContext.filesDir, CANONICAL_BACKUP_DIR), "saf_public_placeholder.json")
  }

  fun getPrivateMirrorFile(): File {
    val dir = File(appContext.filesDir, CANONICAL_BACKUP_DIR)
    return File(dir, CANONICAL_BACKUP_FILE)
  }

  private fun findLegacyVaultFile(): File? {
    val candidates = listOfNotNull(
      try {
        File(File(appContext.getExternalFilesDir(null), LEGACY_VAULT_DIR), LEGACY_VAULT_FILE)
      } catch (_: Exception) {
        null
      },
      try {
        File(File(appContext.filesDir, LEGACY_VAULT_DIR), LEGACY_VAULT_FILE)
      } catch (_: Exception) {
        null
      }
    )
    return candidates.firstOrNull { file ->
      try {
        file.exists() && file.canRead() && file.length() > 0L
      } catch (_: Exception) {
        false
      }
    }
  }

  private fun computeSha256(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  private fun canonicalJsonString(value: Any?): String {
    return when (value) {
      null, JSONObject.NULL -> "null"
      is JSONObject -> {
        val keys = mutableListOf<String>()
        val iter = value.keys()
        while (iter.hasNext()) {
          keys.add(iter.next())
        }
        keys.sort()
        keys.joinToString(prefix = "{", postfix = "}", separator = ",") { key ->
          "${JSONObject.quote(key)}:${canonicalJsonString(value.opt(key))}"
        }
      }
      is JSONArray -> {
        (0 until value.length()).joinToString(prefix = "[", postfix = "]", separator = ",") { idx ->
          canonicalJsonString(value.opt(idx))
        }
      }
      is String -> JSONObject.quote(value)
      is Boolean, is Int, is Long -> value.toString()
      is Number -> {
        val d = value.toDouble()
        if (d.isFinite() && d == d.toLong().toDouble()) {
          d.toLong().toString()
        } else {
          value.toString()
        }
      }
      else -> JSONObject.quote(value.toString())
    }
  }

  private fun computeSyncDiffPayloadSha256(payloadObj: JSONObject): String {
    val cloned = JSONObject(payloadObj.toString())
    cloned.remove("completedOccurrences")
    return computeSha256(canonicalJsonString(cloned))
  }

  fun getCurrentSyncDiffSha256(): String = computeSyncDiffPayloadSha256(buildCurrentPayloadObject())

  private fun buildCanonicalPayloadJson(
    sleepDurationMinutes: Int,
    bufferMinutes: Int,
    sortModeName: String,
    voicePresetId: String,
    anchorsList: List<RoutineTask>,
    dynamicTasksList: List<RoutineTask>,
    ratingRecords: List<TaskRatingRecord>,
    completedOccurrencesList: List<CompletedTaskOccurrence> = emptyList(),
    nowMillis: Long = System.currentTimeMillis()
  ): JSONObject {
    val cleanSleep = sleepDurationMinutes.coerceIn(0, 720)
    val cleanBuffer = bufferMinutes.let { if (it == 5) 0 else it }.coerceIn(0, 30)
    val cleanSort = try {
      TimelineSortMode.valueOf(sortModeName).name
    } catch (_: Exception) {
      TimelineSortMode.EARLIEST_START.name
    }
    val cleanVoicePreset = voicePresetId.takeIf { it.isNotBlank() } ?: "natural_female"

    val anchorsArray = JSONArray(serializeTaskList(anchorsList))
    val cleanDynamics = dynamicTasksList.filter { task ->
      !task.isSplitPart && if (task.isDeleted && task.deletedTimestamp != null) {
        (nowMillis - task.deletedTimestamp) < PURGE_THRESHOLD_MILLIS
      } else {
        true
      }
    }
    val dynamicArray = JSONArray(serializeTaskList(cleanDynamics))

    val cutoff = nowMillis - RATING_HISTORY_THRESHOLD_MILLIS
    val ratingArray = JSONArray()
    for (record in ratingRecords) {
      if (record.timestamp >= cutoff) {
        val cleanTaskEnd = if (record.taskEndMillis > 0L) record.taskEndMillis else record.timestamp
        val cleanDateKey = record.dateKey.ifBlank { localDateIsoFromMillis(cleanTaskEnd) }
        val cleanRatedAt = if (record.ratedAtMillis > 0L) record.ratedAtMillis else record.timestamp
        ratingArray.put(
          JSONObject().apply {
            put("taskId", record.taskId)
            put("taskTitle", record.taskTitle)
            put("category", record.category.ifBlank { "General" })
            put("durationMinutes", record.durationMinutes.coerceAtLeast(0))
            put("ratingPct", record.ratingPct.coerceIn(0, 100))
            put("timestamp", record.timestamp)
            put("dateKey", cleanDateKey)
            put("taskEndMillis", cleanTaskEnd)
            put("ratedAtMillis", cleanRatedAt)
            put("isLocked", record.isLocked)
          }
        )
      }
    }

    val occurrenceCutoff = nowMillis - RATING_HISTORY_THRESHOLD_MILLIS
    val occurrencesArray = serializeCompletedOccurrencesToJsonArray(
      completedOccurrencesList.filter { it.taskEndMillis > occurrenceCutoff && it.taskEndMillis <= nowMillis }
    )

    return JSONObject().apply {
      put("sleepDurationMinutes", cleanSleep)
      put("bufferMinutes", cleanBuffer)
      put("sortMode", cleanSort)
      put("voicePresetId", cleanVoicePreset)
      put("anchors", anchorsArray)
      put("dynamicTasks", dynamicArray)
      put("ratingHistory", ratingArray)
      put("completedOccurrences", occurrencesArray)
    }
  }

  private fun parseRatingsFromJsonArray(ratingArr: JSONArray?): List<TaskRatingRecord> {
    if (ratingArr == null) return emptyList()
    val result = mutableListOf<TaskRatingRecord>()
    for (i in 0 until ratingArr.length()) {
      val obj = ratingArr.optJSONObject(i) ?: continue
      val ts = obj.optLong("timestamp", 0L)
      val taskEnd = obj.optLong("taskEndMillis", ts).takeIf { it > 0L } ?: ts
      val ratedAt = obj.optLong("ratedAtMillis", ts).takeIf { it > 0L } ?: ts
      val dateKey = obj.optString("dateKey", "").takeIf { it.isNotBlank() } ?: localDateIsoFromMillis(taskEnd)
      val locked = obj.optBoolean("isLocked", false)
      val taskId = obj.optString("taskId", "")
      val rawCat = obj.optString("category", "General")
      result.add(
        TaskRatingRecord(
          taskId = taskId,
          taskTitle = obj.optString("taskTitle", ""),
          category = normalizeAnalyticsCategory(rawCat, taskId),
          durationMinutes = obj.optInt("durationMinutes", 0).coerceAtLeast(0),
          ratingPct = obj.optInt("ratingPct", 0).coerceIn(0, 100),
          timestamp = ts,
          dateKey = dateKey,
          taskEndMillis = taskEnd,
          ratedAtMillis = ratedAt,
          isLocked = locked
        )
      )
    }
    return result
  }

  private fun serializeCompletedOccurrencesToJsonArray(items: List<CompletedTaskOccurrence>): JSONArray {
    val array = JSONArray()
    for (occ in items) {
      array.put(
        JSONObject().apply {
          put("taskId", occ.taskId)
          put("taskTitle", occ.taskTitle)
          put("category", occ.category.ifBlank { "general" })
          put("durationMinutes", occ.durationMinutes.coerceAtLeast(0))
          put("dateKey", occ.dateKey.ifBlank { localDateIsoFromMillis(occ.taskEndMillis) })
          put("taskStartMillis", occ.taskStartMillis)
          put("taskEndMillis", occ.taskEndMillis)
          if (occ.slotNumber != null) put("slotNumber", occ.slotNumber)
          put("isFluidTwin", occ.isFluidTwin)
        }
      )
    }
    return array
  }

  private fun parseCompletedOccurrencesFromJsonArray(arr: JSONArray?): List<CompletedTaskOccurrence> {
    if (arr == null) return emptyList()
    val result = mutableListOf<CompletedTaskOccurrence>()
    for (i in 0 until arr.length()) {
      val obj = arr.optJSONObject(i) ?: continue
      val taskId = obj.optString("taskId", "")
      if (taskId.isBlank()) continue
      val endMillis = obj.optLong("taskEndMillis", 0L)
      if (endMillis <= 0L) continue
      val startMillis = obj.optLong("taskStartMillis", endMillis).coerceAtLeast(0L)
      val dateKey = obj.optString("dateKey", "").takeIf { it.isNotBlank() } ?: localDateIsoFromMillis(endMillis)
      val slotNum = if (obj.has("slotNumber") && !obj.isNull("slotNumber")) obj.optInt("slotNumber") else null
      val rawCat = obj.optString("category", "general")
      result.add(
        CompletedTaskOccurrence(
          taskId = taskId,
          taskTitle = obj.optString("taskTitle", ""),
          category = normalizeAnalyticsCategory(rawCat, taskId, slotNum),
          durationMinutes = obj.optInt("durationMinutes", 0).coerceAtLeast(0),
          dateKey = dateKey,
          taskStartMillis = startMillis,
          taskEndMillis = endMillis,
          slotNumber = slotNum,
          isFluidTwin = obj.optBoolean("isFluidTwin", false)
        )
      )
    }
    return result
  }

  private fun sanitizeParsedPayload(payload: JSONObject): JSONObject {
    val sleepDur = payload.optInt("sleepDurationMinutes", 360)
    val bufferMins = payload.optInt("bufferMinutes", 0)
    val rawSort = if (payload.has("sortMode") && !payload.isNull("sortMode")) {
      payload.optString("sortMode", TimelineSortMode.EARLIEST_START.name)
    } else {
      TimelineSortMode.EARLIEST_START.name
    }
    val voicePreset = payload.optString("voicePresetId", "natural_female")

    val anchorsArr = payload.optJSONArray("anchors") ?: JSONArray()
    val anchorsList = try {
      deserializeTaskList(anchorsArr.toString())
    } catch (_: Exception) {
      emptyList()
    }

    val dynamicArr = payload.optJSONArray("dynamicTasks") ?: JSONArray()
    val dynamicList = try {
      deserializeTaskList(dynamicArr.toString())
    } catch (_: Exception) {
      emptyList()
    }

    val ratingList = parseRatingsFromJsonArray(payload.optJSONArray("ratingHistory"))
    val occurrencesList = parseCompletedOccurrencesFromJsonArray(payload.optJSONArray("completedOccurrences"))
    return buildCanonicalPayloadJson(
      sleepDurationMinutes = sleepDur,
      bufferMinutes = bufferMins,
      sortModeName = rawSort,
      voicePresetId = voicePreset,
      anchorsList = anchorsList,
      dynamicTasksList = dynamicList,
      ratingRecords = ratingList,
      completedOccurrencesList = occurrencesList
    )
  }

  private fun parseBackupEnvelope(file: File): ParsedBackupEnvelope? {
    return try {
      if (!file.exists() || !file.canRead() || file.length() <= 0L) return null
      val raw = file.readText(Charsets.UTF_8)
      parseBackupEnvelopeFromString(raw, file.lastModified())
    } catch (_: Exception) {
      null
    }
  }

  private fun parseBackupEnvelopeFromString(
    raw: String,
    fallbackTimestamp: Long
  ): ParsedBackupEnvelope? {
    return try {
      if (raw.isBlank()) return null
      val root = JSONObject(raw)

      val isV2 = root.optString("magic", "") == BACKUP_MAGIC &&
        root.optInt("schemaVersion", 0) == BACKUP_SCHEMA_VERSION &&
        root.has("payload")

      val rawPayload: JSONObject
      val timestamp: Long
      val verifiedSha: String
      val syncDiffSha: String

      if (isV2) {
        val payloadObj = root.optJSONObject("payload") ?: return null
        val declaredSha = root.optString("sha256", "").trim()
        if (declaredSha.isEmpty()) return null
        val computedSha = computeSha256(canonicalJsonString(payloadObj))
        if (!declaredSha.equals(computedSha, ignoreCase = true)) {
          return null
        }
        rawPayload = sanitizeParsedPayload(payloadObj)
        timestamp = root.optLong("timestamp", fallbackTimestamp).coerceAtLeast(0L)
        verifiedSha = computeSha256(canonicalJsonString(rawPayload))
        syncDiffSha = computeSyncDiffPayloadSha256(rawPayload)
      } else if (root.has("anchors") || root.has("dynamicTasks")) {
        rawPayload = sanitizeParsedPayload(root)
        timestamp = root.optLong("timestamp", fallbackTimestamp).coerceAtLeast(0L)
        verifiedSha = computeSha256(canonicalJsonString(rawPayload))
        syncDiffSha = computeSyncDiffPayloadSha256(rawPayload)
      } else {
        return null
      }

      val anchorsCount = rawPayload.optJSONArray("anchors")?.length() ?: 0
      val dynamicCount = rawPayload.optJSONArray("dynamicTasks")?.length() ?: 0
      if (anchorsCount == 0 && dynamicCount == 0) return null

      ParsedBackupEnvelope(
        timestamp = timestamp,
        sha256 = verifiedSha,
        syncDiffSha256 = syncDiffSha,
        payload = rawPayload,
        anchorsCount = anchorsCount,
        dynamicTasksCount = dynamicCount
      )
    } catch (_: Exception) {
      null
    }
  }

  private fun readPublicBackupEnvelope(): ParsedBackupEnvelope? {
    val overrideFile = testPublicBackupFileOverride
    if (overrideFile != null) {
      return parseBackupEnvelope(overrideFile)
    }
    val treeUri = getBackupTreeUri() ?: return null
    if (!hasPersistedBackupTreeAccess()) return null
    val docUri = resolveOrCreateBackupDocumentUri(treeUri, createIfMissing = false) ?: return null
    val (raw, ts) = readSafDocumentTextAndTimestamp(docUri) ?: return null
    return parseBackupEnvelopeFromString(raw, ts)
  }

  private fun applyParsedBackupToPrefs(parsed: ParsedBackupEnvelope): Boolean {
    val payload = parsed.payload
    val anchorsJson = payload.optJSONArray("anchors")
    val dynamicTasksJson = payload.optJSONArray("dynamicTasks")
    val sleepDuration = payload.optInt("sleepDurationMinutes", 360).coerceIn(0, 720)
    val bufferMinutes = payload.optInt("bufferMinutes", 0).coerceIn(0, 30)
    val sortModeName = payload.optString("sortMode", TimelineSortMode.EARLIEST_START.name)
    val ratingHistoryJson = payload.optJSONArray("ratingHistory")
    val completedOccurrencesJson = payload.optJSONArray("completedOccurrences")
    val voicePresetId = payload.optString("voicePresetId", "natural_female")

    val editor = prefs.edit()
    editor.putInt(KEY_SLEEP_DURATION, sleepDuration)
    editor.putInt(KEY_BUFFER_DURATION, bufferMinutes)
    editor.putString(KEY_SORT_MODE, sortModeName)
    editor.putString(KEY_VOICE_PRESET_ID, voicePresetId)
    if (anchorsJson != null && anchorsJson.length() > 0) {
      editor.putString(KEY_ANCHORS, anchorsJson.toString())
    }
    if (dynamicTasksJson != null) {
      editor.putString(KEY_DYNAMIC_TASKS, dynamicTasksJson.toString())
    }
    if (ratingHistoryJson != null) {
      editor.putString(KEY_TASK_RATING_HISTORY, ratingHistoryJson.toString())
    }
    if (completedOccurrencesJson != null) {
      editor.putString(KEY_COMPLETED_OCCURRENCES, completedOccurrencesJson.toString())
    }
    editor.putBoolean(KEY_HAS_LOCAL_USER_STATE, true)
    editor.putLong(KEY_LAST_BACKUP_TS, parsed.timestamp)
    val committed = editor.commit()
    if (committed) {
      lastPersistedPrivatePayloadHash = null
    }
    return committed
  }

  /**
   * Returns true if the local database contains any user-authored tasks (active or deleted),
   * ratings, customized settings, or modified anchors beyond fresh-install defaults.
   * Transient unrated completedOccurrences are intentionally ignored.
   */
  fun hasMeaningfulLocalUserData(): Boolean {
    val dynamicsRaw = prefs.getString(KEY_DYNAMIC_TASKS, null)
    if (!dynamicsRaw.isNullOrBlank()) {
      val parsedDynamics = try {
        deserializeTaskList(dynamicsRaw)
      } catch (_: Exception) {
        emptyList()
      }
      if (parsedDynamics.isNotEmpty()) return true
    }

    if (getTaskRatingHistory().isNotEmpty()) return true
    if (getSleepDurationMinutes() != 360) return true
    if (getVoicePresetId() != "natural_female") return true

    val anchorsRaw = prefs.getString(KEY_ANCHORS, null)
    if (!anchorsRaw.isNullOrBlank()) {
      val currentAnchors = try {
        SchedulerEngine.calculateAnchors(deserializeTaskList(anchorsRaw), getSleepDurationMinutes())
          .map { it.copy(createdAtMillis = 0L) }
      } catch (_: Exception) {
        return false
      }
      val baselineAnchors = SchedulerEngine.calculateAnchors(
        SchedulerEngine.createDefaultAnchors(360),
        360
      ).map { it.copy(createdAtMillis = 0L) }
      if (currentAnchors != baselineAnchors) return true
    }
    return false
  }

  fun evaluateBackupSyncState(): BackupSyncState {
    val publicParsed = readPublicBackupEnvelope()
    val localSyncSha = computeSyncDiffPayloadSha256(buildCurrentPayloadObject())
    if (publicParsed != null && localSyncSha.equals(publicParsed.syncDiffSha256, ignoreCase = true)) {
      return BackupSyncState.IDENTICAL
    }
    val hasLocalData = hasMeaningfulLocalUserData()
    if (!hasLocalData) {
      return when {
        publicParsed != null && !hasLocalUserState() -> BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS
        publicParsed != null && hasLocalUserState() -> BackupSyncState.DIFF_DETECTED
        else -> BackupSyncState.IDENTICAL
      }
    }
    if (publicParsed == null) {
      return BackupSyncState.LOCAL_DATA_NO_BACKUP
    }
    return BackupSyncState.DIFF_DETECTED
  }

  fun checkAndAutoRestoreVault(): Boolean {
    if (hasLocalUserState() || hasMeaningfulLocalUserData()) {
      return false
    }

    val publicParsed = readPublicBackupEnvelope()
    val privateParsed = parseBackupEnvelope(getPrivateMirrorFile())

    val chosen = when {
      publicParsed != null && privateParsed != null ->
        if (publicParsed.timestamp >= privateParsed.timestamp) publicParsed else privateParsed
      publicParsed != null -> publicParsed
      privateParsed != null -> privateParsed
      else -> findLegacyVaultFile()?.let { parseBackupEnvelope(it) }
    } ?: return false

    val restored = applyParsedBackupToPrefs(chosen)
    if (restored) {
      restoredFromBackupOnStartup = true
      persistPrivateMirrorAsync()
    }
    return restored
  }

  fun tryAutoRestoreWhenPermissionGranted(): Boolean {
    if (hasMeaningfulLocalUserData() || hasLocalUserState()) return false
    return restoreFromPublicBackupNow()
  }

  fun checkBackupConflict(): BackupConflictState? {
    val publicParsed = readPublicBackupEnvelope() ?: return null
    val dismissedTs = prefs.getLong(KEY_DISMISSED_CONFLICT_TS, -1L)
    if (publicParsed.timestamp == dismissedTs) return null

    val localPayload = buildCurrentPayloadObject()
    val localSyncSha = computeSyncDiffPayloadSha256(localPayload)
    if (publicParsed.syncDiffSha256.equals(localSyncSha, ignoreCase = true)) {
      return null
    }

    val localTs = prefs.getLong(KEY_LAST_BACKUP_TS, 0L)
    if (!hasMeaningfulLocalUserData() || publicParsed.timestamp > localTs) {
      return BackupConflictState(
        externalTimestamp = publicParsed.timestamp,
        localTimestamp = localTs,
        anchorCount = publicParsed.anchorsCount,
        dynamicTaskCount = publicParsed.dynamicTasksCount
      )
    }
    return null
  }

  fun restoreFromPublicBackupNow(): Boolean {
    val publicParsed = readPublicBackupEnvelope()
      ?: findLegacyVaultFile()?.let { parseBackupEnvelope(it) }
      ?: return false
    val restored = applyParsedBackupToPrefs(publicParsed)
    if (restored) {
      prefs.edit().remove(KEY_DISMISSED_CONFLICT_TS).apply()
      persistPrivateMirrorNow()
    }
    return restored
  }

  fun resolveBackupConflictRestore(): Boolean = restoreFromPublicBackupNow()

  fun resolveBackupConflictKeepLocal(externalTimestamp: Long? = null) {
    if (externalTimestamp != null && externalTimestamp > 0L) {
      prefs.edit().putLong(KEY_DISMISSED_CONFLICT_TS, externalTimestamp).apply()
    }
    writePublicBackupNow()
  }

  fun getBackupVaultStatus(): BackupVaultStatus {
    val privateFile = getPrivateMirrorFile()
    val publicExists = hasPublicBackup()
    val privateExists = try {
      privateFile.exists() && privateFile.length() > 0L
    } catch (_: Exception) {
      false
    }
    val publicParsed = if (publicExists) readPublicBackupEnvelope() else null
    val privateParsed = if (privateExists) parseBackupEnvelope(privateFile) else null
    val lastTs = prefs.getLong(KEY_LAST_BACKUP_TS, 0L).takeIf { it > 0L }
      ?: publicParsed?.timestamp
      ?: privateParsed?.timestamp
    val localDynamicCount = getDynamicTasks().count { !it.isDeleted }
    val localAnchorCount = getAnchors().size
    val localRatingCount = getTaskRatingHistory().size
    val pubPayload = publicParsed?.payload
    val pubDynArr = pubPayload?.optJSONArray("dynamicTasks")
    var pubDynCount = 0
    if (pubDynArr != null) {
      for (i in 0 until pubDynArr.length()) {
        val obj = pubDynArr.optJSONObject(i) ?: continue
        if (!obj.optBoolean("isDeleted", false)) pubDynCount++
      }
    }
    val pubAnchorCount = pubPayload?.optJSONArray("anchors")?.length()
      ?: publicParsed?.anchorsCount
      ?: 0
    val pubRatingCount = pubPayload?.optJSONArray("ratingHistory")?.length() ?: 0
    val diffSummary = BackupDiffSummary(
      localDynamicCount = localDynamicCount,
      localAnchorCount = localAnchorCount,
      localRatingCount = localRatingCount,
      publicDynamicCount = pubDynCount,
      publicAnchorCount = pubAnchorCount,
      publicRatingCount = pubRatingCount,
      publicTimestamp = publicParsed?.timestamp
    )
    return BackupVaultStatus(
      publicBackupExists = publicExists,
      privateMirrorExists = privateExists,
      lastBackupTimestamp = lastTs,
      publicBackupPath = testPublicBackupFileOverride?.absolutePath
        ?: "Documents/$CANONICAL_BACKUP_DIR/$CANONICAL_BACKUP_FILE",
      isPublicIntegrityValid = publicParsed != null,
      diffSummary = diffSummary
    )
  }

  private fun buildCurrentPayloadObject(): JSONObject {
    val sleepDuration = getSleepDurationMinutes()
    val anchorsRaw = prefs.getString(KEY_ANCHORS, null)
    val anchorsList = if (anchorsRaw.isNullOrBlank()) {
      SchedulerEngine.calculateAnchors(SchedulerEngine.createDefaultAnchors(sleepDuration), sleepDuration)
    } else {
      try {
        deserializeTaskList(anchorsRaw)
      } catch (_: Exception) {
        SchedulerEngine.calculateAnchors(SchedulerEngine.createDefaultAnchors(sleepDuration), sleepDuration)
      }
    }

    val dynamicRaw = prefs.getString(KEY_DYNAMIC_TASKS, null)
    val dynamicList = if (dynamicRaw.isNullOrBlank()) {
      emptyList()
    } else {
      try {
        deserializeTaskList(dynamicRaw)
      } catch (_: Exception) {
        emptyList()
      }
    }

    val ratingRaw = prefs.getString(KEY_TASK_RATING_HISTORY, null)
    val ratingList = if (ratingRaw.isNullOrBlank()) {
      emptyList()
    } else {
      try {
        parseRatingsFromJsonArray(JSONArray(ratingRaw))
      } catch (_: Exception) {
        emptyList()
      }
    }

    val occurrencesList = getCompletedOccurrences90d()

    return buildCanonicalPayloadJson(
      sleepDurationMinutes = sleepDuration,
      bufferMinutes = getBufferMinutes(),
      sortModeName = getSortMode().name,
      voicePresetId = getVoicePresetId(),
      anchorsList = anchorsList,
      dynamicTasksList = dynamicList,
      ratingRecords = ratingList,
      completedOccurrencesList = occurrencesList
    )
  }

  private fun writeFileAtomically(target: File, content: String): Boolean {
    return try {
      val parent = target.parentFile
      if (parent != null && !parent.exists()) {
        parent.mkdirs()
      }
      val tmpFile = File(parent, "${target.name}.tmp")
      tmpFile.writeText(content, Charsets.UTF_8)
      if (target.exists() && !target.delete()) {
        // Fallback overwrite directly if delete refused
        target.writeText(content, Charsets.UTF_8)
        tmpFile.delete()
        return true
      }
      if (!tmpFile.renameTo(target)) {
        target.writeText(content, Charsets.UTF_8)
        tmpFile.delete()
      }
      true
    } catch (_: Exception) {
      false
    }
  }

  /**
   * Real-time mutations update ONLY the private mirror asynchronously; they never overwrite
   * Documents/Chronos/chronos_backup.json until the user explicitly triggers a backup.
   */
  private fun persistPrivateMirrorAsync() {
    vaultPersistJob?.cancel()
    vaultPersistJob = ioScope.launch {
      delay(VAULT_DEBOUNCE_MS)
      try {
        persistPrivateMirrorNow(forceWrite = false)
      } catch (_: Exception) {}
    }
  }

  internal fun persistPrivateMirrorNow(forceWrite: Boolean = true): Boolean {
    vaultPersistJob?.cancel()
    val payloadObj = buildCurrentPayloadObject()
    val payloadHash = computeSha256(canonicalJsonString(payloadObj))
    val privateFile = getPrivateMirrorFile()

    if (!forceWrite &&
      payloadHash == lastPersistedPrivatePayloadHash &&
      privateFile.exists() &&
      privateFile.length() > 0L
    ) {
      return true
    }

    val now = System.currentTimeMillis()
    val envelope = JSONObject().apply {
      put("magic", BACKUP_MAGIC)
      put("schemaVersion", BACKUP_SCHEMA_VERSION)
      put("timestamp", now)
      put("sha256", payloadHash)
      put("payload", payloadObj)
    }
    val privateOk = writeFileAtomically(privateFile, envelope.toString())
    if (privateOk) {
      lastPersistedPrivatePayloadHash = payloadHash
    }
    return privateOk
  }

  fun writePublicBackupNow(): Boolean {
    vaultPersistJob?.cancel()
    lastPersistedPrivatePayloadHash = null
    val payloadObj = buildCurrentPayloadObject()
    val payloadHash = computeSha256(canonicalJsonString(payloadObj))
    val now = System.currentTimeMillis()
    val envelope = JSONObject().apply {
      put("magic", BACKUP_MAGIC)
      put("schemaVersion", BACKUP_SCHEMA_VERSION)
      put("timestamp", now)
      put("sha256", payloadHash)
      put("payload", payloadObj)
    }
    val content = envelope.toString()

    val privateOk = writeFileAtomically(getPrivateMirrorFile(), content)
    val overrideFile = testPublicBackupFileOverride
    val publicOk = if (overrideFile != null) {
      writeFileAtomically(overrideFile, content)
    } else {
      val treeUri = getBackupTreeUri()
      if (treeUri != null && hasPersistedBackupTreeAccess()) {
        val docUri = resolveOrCreateBackupDocumentUri(treeUri, createIfMissing = true)
        if (docUri != null) writeSafDocumentText(docUri, content) else false
      } else {
        false
      }
    }
    if (privateOk) {
      lastPersistedPrivatePayloadHash = payloadHash
    }
    if (publicOk || privateOk) {
      prefs.edit().putLong(KEY_LAST_BACKUP_TS, now).apply()
    }
    return publicOk
  }

  fun persistVaultNow(): Boolean = writePublicBackupNow()

  private fun clearDirectoryContents(dir: File?) {
    if (dir == null || !dir.exists()) return
    try {
      dir.listFiles()?.forEach { child ->
        try {
          child.deleteRecursively()
        } catch (_: Exception) {}
      }
    } catch (_: Exception) {}
  }

  fun deleteBackupDataOnly(clearCacheAndLocalData: Boolean = false): Boolean {
    vaultPersistJob?.cancel()
    lastPersistedPrivatePayloadHash = null

    val treeUri = getBackupTreeUri()
    val overrideFile = testPublicBackupFileOverride
    if (overrideFile != null) {
      try {
        if (overrideFile.exists()) overrideFile.delete()
      } catch (_: Exception) {}
    } else if (treeUri != null) {
      try {
        val docUri = resolveOrCreateBackupDocumentUri(treeUri, createIfMissing = false)
        if (docUri != null) {
          DocumentsContract.deleteDocument(appContext.contentResolver, docUri)
        }
      } catch (_: Throwable) {}
      try {
        appContext.contentResolver.releasePersistableUriPermission(
          treeUri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
      } catch (_: Throwable) {}
    }

    try {
      val privateFile = getPrivateMirrorFile()
      if (privateFile.exists()) privateFile.delete()
    } catch (_: Exception) {}

    try {
      val legacyFile = findLegacyVaultFile()
      if (legacyFile != null && legacyFile.exists()) legacyFile.delete()
    } catch (_: Exception) {}

    if (clearCacheAndLocalData) {
      clearDirectoryContents(appContext.cacheDir)
      try {
        clearDirectoryContents(appContext.codeCacheDir)
      } catch (_: Throwable) {}
      try {
        appContext.getSharedPreferences("chronos_dnd_prefs", Context.MODE_PRIVATE)
          .edit()
          .clear()
          .commit()
      } catch (_: Exception) {}
      prefs.edit()
        .clear()
        .putBoolean(KEY_HOME_BACKUP_SKIPPED, true)
        .putLong(KEY_RATING_SYSTEM_BASELINE_MILLIS, System.currentTimeMillis())
        .commit()
    } else {
      prefs.edit()
        .remove(KEY_BACKUP_TREE_URI)
        .remove(KEY_LAST_BACKUP_TS)
        .remove(KEY_DISMISSED_CONFLICT_TS)
        .putBoolean(KEY_HOME_BACKUP_SKIPPED, true)
        .commit()
    }
    return true
  }

  fun getSleepDurationMinutes(): Int {
    return prefs.getInt(KEY_SLEEP_DURATION, 360).coerceIn(0, 720)
  }

  fun setSleepDurationMinutes(minutes: Int) {
    prefs.edit()
      .putInt(KEY_SLEEP_DURATION, minutes.coerceIn(0, 720))
      .putBoolean(KEY_HAS_LOCAL_USER_STATE, true)
      .apply()
    persistPrivateMirrorAsync()
  }

  fun getBufferMinutes(): Int {
    return prefs.getInt(KEY_BUFFER_DURATION, 0).coerceIn(0, 30)
  }

  fun setBufferMinutes(minutes: Int) {
    prefs.edit()
      .putInt(KEY_BUFFER_DURATION, minutes.coerceIn(0, 30))
      .putBoolean(KEY_HAS_LOCAL_USER_STATE, true)
      .apply()
    persistPrivateMirrorAsync()
  }

  fun getActiveDay(): RoutineDay {
    val systemToday = when (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)) {
      java.util.Calendar.SATURDAY -> RoutineDay.SATURDAY
      java.util.Calendar.SUNDAY -> RoutineDay.SUNDAY
      java.util.Calendar.MONDAY -> RoutineDay.MONDAY
      java.util.Calendar.TUESDAY -> RoutineDay.TUESDAY
      java.util.Calendar.WEDNESDAY -> RoutineDay.WEDNESDAY
      java.util.Calendar.THURSDAY -> RoutineDay.THURSDAY
      java.util.Calendar.FRIDAY -> RoutineDay.FRIDAY
      else -> RoutineDay.SATURDAY
    }
    val name = prefs.getString(KEY_ACTIVE_DAY, systemToday.name) ?: systemToday.name
    return RoutineDay.fromString(name) ?: systemToday
  }

  fun setActiveDay(day: RoutineDay) {
    prefs.edit().putString(KEY_ACTIVE_DAY, day.name).apply()
  }

  fun getLastActiveEpochDay(): Long {
    return prefs.getLong(KEY_LAST_ACTIVE_EPOCH_DAY, -1L)
  }

  fun setLastActiveEpochDay(epochDay: Long) {
    prefs.edit().putLong(KEY_LAST_ACTIVE_EPOCH_DAY, epochDay).apply()
  }

  fun getSortMode(): TimelineSortMode {
    val name = prefs.getString(KEY_SORT_MODE, TimelineSortMode.EARLIEST_START.name)
    return try {
      TimelineSortMode.valueOf(name ?: TimelineSortMode.EARLIEST_START.name)
    } catch (_: Exception) {
      TimelineSortMode.EARLIEST_START
    }
  }

  fun setSortMode(mode: TimelineSortMode) {
    prefs.edit()
      .putString(KEY_SORT_MODE, mode.name)
      .putBoolean(KEY_HAS_LOCAL_USER_STATE, true)
      .apply()
    persistPrivateMirrorAsync()
  }

  fun getVoicePresetId(): String {
    return prefs.getString(KEY_VOICE_PRESET_ID, "natural_female")?.takeIf { it.isNotBlank() }
      ?: "natural_female"
  }

  fun setVoicePresetId(presetId: String) {
    prefs.edit()
      .putString(KEY_VOICE_PRESET_ID, presetId)
      .putBoolean(KEY_HAS_LOCAL_USER_STATE, true)
      .apply()
    persistPrivateMirrorAsync()
  }

  fun getOrInitRatingSystemBaselineMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    val existing = prefs.getLong(KEY_RATING_SYSTEM_BASELINE_MILLIS, 0L)
    if (existing > 0L) return existing
    prefs.edit().putLong(KEY_RATING_SYSTEM_BASELINE_MILLIS, nowMillis).apply()
    return nowMillis
  }

  private fun routineDayFromCalendar(cal: Calendar): RoutineDay {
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

  private fun normalizeAnalyticsCategory(
    rawCategory: String?,
    taskId: String = "",
    slotNumber: Int? = null
  ): String {
    val trimmed = rawCategory?.trim()?.lowercase().orEmpty()
    if (taskId.startsWith("anchor_slot_") ||
      slotNumber != null ||
      trimmed in setOf("anchor", "anchor_elastic", "anchor_standard", "rest buffer", "anchor pillar")
    ) {
      return "anchor"
    }
    return trimmed.ifBlank { "general" }
  }

  private fun normalizedCategoryForTask(task: RoutineTask): String {
    return if (task.type != TaskType.DYNAMIC || task.slotNumber != null) {
      "anchor"
    } else {
      task.category?.trim()?.lowercase()?.ifBlank { null } ?: "general"
    }
  }

  private fun saveCompletedOccurrencesMirrorOnly(items: List<CompletedTaskOccurrence>) {
    val sorted = items.sortedByDescending { it.taskEndMillis }
    val array = serializeCompletedOccurrencesToJsonArray(sorted)
    prefs.edit()
      .putString(KEY_COMPLETED_OCCURRENCES, array.toString())
      .apply()
    if (hasMeaningfulLocalUserData()) {
      persistPrivateMirrorAsync()
    }
  }

  fun getCompletedOccurrences90d(nowMillis: Long = System.currentTimeMillis()): List<CompletedTaskOccurrence> {
    val rawJson = prefs.getString(KEY_COMPLETED_OCCURRENCES, null) ?: return emptyList()
    return try {
      val rawArray = JSONArray(rawJson)
      val parsed = parseCompletedOccurrencesFromJsonArray(rawArray)
      val cutoff = nowMillis - RATING_HISTORY_THRESHOLD_MILLIS
      val valid = parsed.filter { it.taskEndMillis > cutoff && it.taskEndMillis <= nowMillis }
        .sortedByDescending { it.taskEndMillis }
      val hasLegacyCategory = (0 until rawArray.length()).any { idx ->
        val obj = rawArray.optJSONObject(idx) ?: return@any false
        val id = obj.optString("taskId", "")
        val slotNum = if (obj.has("slotNumber") && !obj.isNull("slotNumber")) obj.optInt("slotNumber") else null
        val cat = obj.optString("category", "general")
        normalizeAnalyticsCategory(cat, id, slotNum) != cat
      }
      if (valid.size != parsed.size || hasLegacyCategory) {
        saveCompletedOccurrencesMirrorOnly(valid)
      }
      valid
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun getCompletedOccurrences7d(nowMillis: Long = System.currentTimeMillis()): List<CompletedTaskOccurrence> {
    val cutoff7d = nowMillis - SEVEN_DAYS_MILLIS
    return getCompletedOccurrences90d(nowMillis).filter { it.taskEndMillis > cutoff7d }
  }

  fun recordTaskOccurrenceCompleted(
    task: RoutineTask,
    taskStartMillis: Long,
    taskEndMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
  ): List<CompletedTaskOccurrence> {
    if (task.isDeleted || task.isCurrentlyPaused(taskStartMillis)) {
      return getCompletedOccurrences7d(nowMillis)
    }
    if (taskEndMillis > nowMillis || (nowMillis - taskEndMillis) >= RATING_HISTORY_THRESHOLD_MILLIS) {
      return getCompletedOccurrences7d(nowMillis)
    }
    val dateKey = localDateIsoFromMillis(taskEndMillis)
    val occurrence = CompletedTaskOccurrence(
      taskId = task.id,
      taskTitle = task.title,
      category = normalizedCategoryForTask(task),
      durationMinutes = task.durationMinutes.coerceAtLeast(0),
      dateKey = dateKey,
      taskStartMillis = taskStartMillis,
      taskEndMillis = taskEndMillis,
      slotNumber = task.slotNumber,
      isFluidTwin = task.isFluidTwin
    )
    val existing = getCompletedOccurrences90d(nowMillis)
    val byKey = LinkedHashMap<String, CompletedTaskOccurrence>(existing.size + 1)
    for (item in existing) {
      byKey[item.occurrenceKey] = item
    }
    if (!byKey.containsKey(occurrence.occurrenceKey)) {
      byKey[occurrence.occurrenceKey] = occurrence
      val updated = byKey.values.sortedByDescending { it.taskEndMillis }
      saveCompletedOccurrencesMirrorOnly(updated)
      val cutoff7d = nowMillis - SEVEN_DAYS_MILLIS
      return updated.filter { it.taskEndMillis > cutoff7d }
    }
    val cutoff7d = nowMillis - SEVEN_DAYS_MILLIS
    return existing.filter { it.taskEndMillis > cutoff7d }
  }

  fun backfillCompletedOccurrences(nowMillis: Long = System.currentTimeMillis()): List<CompletedTaskOccurrence> {
    val baselineMillis = getOrInitRatingSystemBaselineMillis(nowMillis)
    if (!hasLocalUserState() && !hasMeaningfulLocalUserData()) {
      return getCompletedOccurrences7d(nowMillis)
    }
    val anchors = getAnchors()
    val activeDynamics = getDynamicTasks().filter { !it.isDeleted }
    val bufferMinutes = getBufferMinutes()
    val existing = getCompletedOccurrences90d(nowMillis)
    val byKey = LinkedHashMap<String, CompletedTaskOccurrence>(existing.size + 32)
    for (item in existing) {
      byKey[item.occurrenceKey] = item
    }

    var changed = false
    for (dayOffset in -7..0) {
      val dayCal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, dayOffset)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
      val dayMidnightMillis = dayCal.timeInMillis
      val evalMiddayMillis = dayMidnightMillis + 12L * 60L * 60L * 1000L
      val routineDay = routineDayFromCalendar(dayCal)
      val schedule = SchedulerEngine.scheduleDay(
        anchors = anchors,
        dynamicTasks = activeDynamics,
        activeDay = routineDay,
        interTaskBufferMinutes = bufferMinutes,
        evaluationMillis = evalMiddayMillis
      )
      for (task in schedule.scheduledTasks) {
        if (task.isDeleted || task.isCurrentlyPaused(evalMiddayMillis)) continue
        val taskStartMillis = dayMidnightMillis + task.startTimeMinute * 60_000L
        val taskEndMillis = taskStartMillis + task.durationMinutes.coerceAtLeast(0) * 60_000L
        val isCompleted = if (task.durationMinutes <= 0) {
          nowMillis > taskEndMillis
        } else {
          nowMillis >= taskEndMillis
        }
        if (!isCompleted) continue
        val elapsedSinceEnd = nowMillis - taskEndMillis
        if (elapsedSinceEnd < 0L || elapsedSinceEnd >= SEVEN_DAYS_MILLIS) continue
        val effectiveCreatedAt = maxOf(
          if (task.createdAtMillis > 0L) task.createdAtMillis else baselineMillis,
          baselineMillis
        )
        if (taskStartMillis < effectiveCreatedAt) continue

        val dateKey = localDateIsoFromMillis(taskEndMillis)
        val occKey = "${task.id}_${dateKey}"
        if (!byKey.containsKey(occKey)) {
          byKey[occKey] = CompletedTaskOccurrence(
            taskId = task.id,
            taskTitle = task.title,
            category = normalizedCategoryForTask(task),
            durationMinutes = task.durationMinutes.coerceAtLeast(0),
            dateKey = dateKey,
            taskStartMillis = taskStartMillis,
            taskEndMillis = taskEndMillis,
            slotNumber = task.slotNumber,
            isFluidTwin = task.isFluidTwin
          )
          changed = true
        }
      }
    }

    val result = byKey.values.sortedByDescending { it.taskEndMillis }
    if (changed) {
      saveCompletedOccurrencesMirrorOnly(result)
    }
    val cutoff7d = nowMillis - SEVEN_DAYS_MILLIS
    return result.filter { it.taskEndMillis > cutoff7d }
  }

  fun getTaskRatingHistory(): List<TaskRatingRecord> {
    val rawJson = prefs.getString(KEY_TASK_RATING_HISTORY, null) ?: return emptyList()
    return try {
      val array = JSONArray(rawJson)
      val list = mutableListOf<TaskRatingRecord>()
      val cutoff = System.currentTimeMillis() - RATING_HISTORY_THRESHOLD_MILLIS
      var needsResave = false
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val ts = obj.optLong("timestamp", 0L)
        if (ts >= cutoff) {
          val taskEnd = obj.optLong("taskEndMillis", ts).takeIf { it > 0L } ?: ts
          val ratedAt = obj.optLong("ratedAtMillis", ts).takeIf { it > 0L } ?: ts
          val dateKey = obj.optString("dateKey", "").takeIf { it.isNotBlank() } ?: localDateIsoFromMillis(taskEnd)
          val isLocked = obj.optBoolean("isLocked", false)
          val taskId = obj.optString("taskId", "")
          val rawCategory = obj.optString("category", "General")
          val normalizedCategory = normalizeAnalyticsCategory(rawCategory, taskId)
          if (normalizedCategory != rawCategory) {
            needsResave = true
          }
          list.add(
            TaskRatingRecord(
              taskId = taskId,
              taskTitle = obj.optString("taskTitle", ""),
              category = normalizedCategory,
              durationMinutes = obj.optInt("durationMinutes", 0),
              ratingPct = obj.optInt("ratingPct", 0),
              timestamp = ts,
              dateKey = dateKey,
              taskEndMillis = taskEnd,
              ratedAtMillis = ratedAt,
              isLocked = isLocked
            )
          )
        } else {
          needsResave = true
        }
      }
      if (needsResave) {
        saveTaskRatingHistoryInternal(list)
      }
      list
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun recordTaskRating(
    record: TaskRatingRecord,
    nowMillis: Long = System.currentTimeMillis()
  ): Boolean {
    val resolvedEndMillis = if (record.taskEndMillis > 0L) record.taskEndMillis else record.timestamp
    val elapsed = nowMillis - resolvedEndMillis
    if (elapsed < 0L || elapsed >= SEVEN_DAYS_MILLIS) {
      return false
    }

    val existingList = getTaskRatingHistory().toMutableList()
    val resolvedDateKey = record.dateKey.ifBlank { localDateIsoFromMillis(resolvedEndMillis) }
    val index = existingList.indexOfFirst { it.taskId == record.taskId && it.dateKey == resolvedDateKey }
    val existingRecord = if (index >= 0) existingList[index] else null

    val sanitizedRecord = if (elapsed < TWENTY_FOUR_HOURS_MILLIS) {
      if (existingRecord?.isLocked == true) {
        return false
      }
      record.copy(
        timestamp = resolvedEndMillis,
        dateKey = resolvedDateKey,
        taskEndMillis = resolvedEndMillis,
        ratedAtMillis = nowMillis,
        isLocked = false
      )
    } else {
      if (existingRecord != null) {
        return false
      }
      record.copy(
        timestamp = resolvedEndMillis,
        dateKey = resolvedDateKey,
        taskEndMillis = resolvedEndMillis,
        ratedAtMillis = nowMillis,
        isLocked = true
      )
    }

    if (index >= 0) {
      existingList[index] = sanitizedRecord
    } else {
      existingList.add(sanitizedRecord)
    }
    saveTaskRatingHistoryInternal(existingList)
    return true
  }

  private fun saveTaskRatingHistoryInternal(records: List<TaskRatingRecord>) {
    val array = JSONArray()
    for (r in records) {
      val cleanEnd = if (r.taskEndMillis > 0L) r.taskEndMillis else r.timestamp
      val cleanRatedAt = if (r.ratedAtMillis > 0L) r.ratedAtMillis else r.timestamp
      val obj = JSONObject().apply {
        put("taskId", r.taskId)
        put("taskTitle", r.taskTitle)
        put("category", r.category)
        put("durationMinutes", r.durationMinutes)
        put("ratingPct", r.ratingPct)
        put("timestamp", r.timestamp)
        put("dateKey", r.dateKey.ifBlank { localDateIsoFromMillis(cleanEnd) })
        put("taskEndMillis", cleanEnd)
        put("ratedAtMillis", cleanRatedAt)
        put("isLocked", r.isLocked)
      }
      array.put(obj)
    }
    prefs.edit()
      .putString(KEY_TASK_RATING_HISTORY, array.toString())
      .putBoolean(KEY_HAS_LOCAL_USER_STATE, true)
      .apply()
    persistPrivateMirrorAsync()
  }

  fun getAnchors(): List<RoutineTask> {
    val rawJson = prefs.getString(KEY_ANCHORS, null)
    val sleepDuration = getSleepDurationMinutes()
    if (rawJson.isNullOrEmpty()) {
      val defaultAnchors = SchedulerEngine.createDefaultAnchors(sleepDuration)
        .map { it.copy(category = "anchor") }
      // Seed defaults without flagging as user-edited so BackupSyncState sees fresh install accurately
      val json = serializeTaskList(defaultAnchors)
      prefs.edit().putString(KEY_ANCHORS, json).apply()
      return defaultAnchors
    }

    return try {
      val list = deserializeTaskList(rawJson).map { it.copy(category = "anchor") }
      SchedulerEngine.calculateAnchors(list, sleepDuration)
        .map { it.copy(category = "anchor") }
    } catch (_: Exception) {
      val defaultAnchors = SchedulerEngine.createDefaultAnchors(sleepDuration)
        .map { it.copy(category = "anchor") }
      saveAnchors(defaultAnchors)
      defaultAnchors
    }
  }

  fun saveAnchors(anchors: List<RoutineTask>) {
    val normalizedAnchors = anchors.map {
      if (it.type != TaskType.DYNAMIC || it.slotNumber != null) it.copy(category = "anchor") else it
    }
    val json = serializeTaskList(normalizedAnchors)
    prefs.edit()
      .putString(KEY_ANCHORS, json)
      .putBoolean(KEY_HAS_LOCAL_USER_STATE, true)
      .apply()
    persistPrivateMirrorAsync()
  }

  fun getDynamicTasks(): List<RoutineTask> {
    val rawJson = prefs.getString(KEY_DYNAMIC_TASKS, null)
    if (rawJson.isNullOrEmpty()) {
      return emptyList()
    }

    return try {
      val allTasks = deserializeTaskList(rawJson)
      // Auto-purge any tasks deleted more than 30 days ago
      val now = System.currentTimeMillis()
      val cleaned = allTasks.filter { task ->
        if (task.isDeleted && task.deletedTimestamp != null) {
          (now - task.deletedTimestamp) < PURGE_THRESHOLD_MILLIS
        } else {
          true
        }
      }
      if (cleaned.size != allTasks.size) {
        saveDynamicTasks(cleaned)
      }
      cleaned
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun saveDynamicTasks(tasks: List<RoutineTask>) {
    val nonSplitTasks = tasks.filter { !it.isSplitPart }
    val json = serializeTaskList(nonSplitTasks)
    prefs.edit()
      .putString(KEY_DYNAMIC_TASKS, json)
      .putBoolean(KEY_HAS_LOCAL_USER_STATE, true)
      .apply()
    persistPrivateMirrorAsync()
  }

  fun sweepExpiredAutoDeleteTasks(nowMillis: Long = System.currentTimeMillis()): Int {
    val current = getDynamicTasks()
    if (current.isEmpty()) return 0
    var expiredCount = 0
    val updated = current.map { task ->
      if (!task.isDeleted && task.isAutoDeleteExpired(nowMillis)) {
        expiredCount++
        task.copy(
          isDeleted = true,
          deletedTimestamp = nowMillis
        )
      } else {
        task
      }
    }
    if (expiredCount > 0) {
      saveDynamicTasks(updated)
    }
    return expiredCount
  }

  fun softDeleteTask(taskId: String): List<RoutineTask> {
    val current = getDynamicTasks()
    val updated = current.map { task ->
      if (task.id == taskId || task.parentTaskId == taskId) {
        task.copy(
          isDeleted = true,
          deletedTimestamp = System.currentTimeMillis()
        )
      } else {
        task
      }
    }
    saveDynamicTasks(updated)
    return updated
  }

  fun restoreTask(taskId: String): List<RoutineTask> {
    val current = getDynamicTasks()
    val now = System.currentTimeMillis()
    val updated = current.map { task ->
      if (task.id == taskId || task.parentTaskId == taskId) {
        val recomputedExpiry = if (task.type == TaskType.DYNAMIC && task.durationMinutes <= 0 && task.isAutoDeleteEnabled) {
          RoutineTask.computeAutoDeleteExpiryMillis(task.autoDeleteDays, now)
        } else {
          task.autoDeleteExpiresAtMillis
        }
        task.copy(
          isDeleted = false,
          deletedTimestamp = null,
          autoDeleteExpiresAtMillis = recomputedExpiry
        )
      } else {
        task
      }
    }
    saveDynamicTasks(updated)
    return updated
  }

  fun purgeTaskPermanently(taskId: String): List<RoutineTask> {
    val current = getDynamicTasks()
    val updated = current.filter { it.id != taskId && it.parentTaskId != taskId }
    saveDynamicTasks(updated)
    persistPrivateMirrorNow(forceWrite = true)
    return updated
  }

  fun purgeAllDeletedTasks(): List<RoutineTask> {
    val current = getDynamicTasks()
    val updated = current.filter { !it.isDeleted }
    saveDynamicTasks(updated)
    persistPrivateMirrorNow(forceWrite = true)
    return updated
  }

  fun getDeletedTasks(): List<RoutineTask> {
    return getDynamicTasks().filter { it.isDeleted }
  }

  private fun serializeTaskList(tasks: List<RoutineTask>): String {
    val jsonArray = JSONArray()
    for (t in tasks) {
      val obj = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("type", t.type.name)
        if (t.slotNumber != null) put("slotNumber", t.slotNumber)
        put("startTimeMinute", t.startTimeMinute)
        put("durationMinutes", t.durationMinutes)
        put("voiceMessage", t.voiceMessage)
        put("enableDnd", t.enableDnd)
        put("enableHaptic", t.enableHaptic)
        put("allowSplitting", t.allowSplitting)
        put("isHighPriority", t.isHighPriority)
        put("customFlexibilityMinutes", t.customFlexibilityMinutes)
        put("isDeleted", t.isDeleted)
        if (t.deletedTimestamp != null) put("deletedTimestamp", t.deletedTimestamp)
        put("isVoiceEnabled", t.isVoiceEnabled)
        put("customNotificationTitle", t.customNotificationTitle)
        put("customNotificationBody", t.customNotificationBody)
        put("isFluidTwin", t.isFluidTwin)
        if (t.fluidTwinId != null) put("fluidTwinId", t.fluidTwinId)
        if (t.fluidTwinPart != null) put("fluidTwinPart", t.fluidTwinPart)
        if (t.fluidTotalPoolMinutes != null) put("fluidTotalPoolMinutes", t.fluidTotalPoolMinutes)
        put("fluidSafetyFloorMinutes", t.fluidSafetyFloorMinutes)
        if (t.customRingtoneUri != null) put("customRingtoneUri", t.customRingtoneUri)
        if (t.customRingtoneTitle != null) put("customRingtoneTitle", t.customRingtoneTitle)
        put("isSoundAlertEnabled", t.isSoundAlertEnabled)
        put("toleranceMinutes", t.toleranceMinutes)
        put("interTaskBufferMinutes", t.interTaskBufferMinutes)
        if (t.category != null) put("category", t.category)
        if (t.fridayTitle != null) put("fridayTitle", t.fridayTitle)
        if (t.fridayStartTimeMinute != null) put("fridayStartTimeMinute", t.fridayStartTimeMinute)
        if (t.fridayDurationMinutes != null) put("fridayDurationMinutes", t.fridayDurationMinutes)
        if (t.fridayVoiceMessage != null) put("fridayVoiceMessage", t.fridayVoiceMessage)
        put("voiceVolume", t.voiceVolume.toDouble())
        put("isPausedIndefinitely", t.isPausedIndefinitely)
        if (t.pausedUntilDateMillis != null) put("pausedUntilDateMillis", t.pausedUntilDateMillis)
        put("isPausedTodayOnly", t.isPausedTodayOnly)
        put("dndDelayMinutes", t.dndDelayMinutes)
        if (t.originalStartTimeMinute != null) put("originalStartTimeMinute", t.originalStartTimeMinute)
        if (t.manualPlacementOrder != 0L) put("manualPlacementOrder", t.manualPlacementOrder)
        if (t.originalDurationMinutes != null) put("originalDurationMinutes", t.originalDurationMinutes)
        put("endVoiceMessage", t.endVoiceMessage)
        if (t.fridayEndVoiceMessage != null) put("fridayEndVoiceMessage", t.fridayEndVoiceMessage)
        put("isAutoDeleteEnabled", t.isAutoDeleteEnabled)
        put("autoDeleteDays", t.autoDeleteDays.coerceIn(1, 365))
        if (t.autoDeleteExpiresAtMillis != null) put("autoDeleteExpiresAtMillis", t.autoDeleteExpiresAtMillis)
        if (t.createdAtMillis > 0L) put("createdAtMillis", t.createdAtMillis)

        val daysArray = JSONArray()
        t.selectedDays.forEach { daysArray.put(it.name) }
        put("selectedDays", daysArray)
      }
      jsonArray.put(obj)
    }
    return jsonArray.toString()
  }

  private fun deserializeTaskList(jsonStr: String): List<RoutineTask> {
    val list = mutableListOf<RoutineTask>()
    val jsonArray = JSONArray(jsonStr)
    val baselineMillis = getOrInitRatingSystemBaselineMillis()
    for (i in 0 until jsonArray.length()) {
      val obj = jsonArray.getJSONObject(i)
      val slotNum = if (obj.has("slotNumber") && !obj.isNull("slotNumber")) obj.getInt("slotNumber") else null
      val daysSet = mutableSetOf<RoutineDay>()
      val daysArray = obj.optJSONArray("selectedDays")
      if (daysArray != null) {
        for (d in 0 until daysArray.length()) {
          RoutineDay.fromString(daysArray.getString(d))?.let { daysSet.add(it) }
        }
      }
      if (daysArray == null || (daysSet.isEmpty() && slotNum != 5)) {
        daysSet.addAll(RoutineDay.allDays())
      }

      val taskType = try {
        TaskType.valueOf(obj.getString("type"))
      } catch (_: Exception) {
        TaskType.DYNAMIC
      }
      val createdAt = if (obj.has("createdAtMillis") && !obj.isNull("createdAtMillis")) {
        obj.optLong("createdAtMillis", 0L).coerceAtLeast(0L)
      } else if (taskType == TaskType.DYNAMIC) {
        baselineMillis
      } else {
        0L
      }

      val isAnchorTask = taskType != TaskType.DYNAMIC || slotNum != null
      val resolvedCategory = if (isAnchorTask) {
        "anchor"
      } else if (obj.has("category") && !obj.isNull("category")) {
        obj.getString("category")
      } else {
        null
      }
      val resolvedOriginalDuration = if (slotNum == 5) {
        null
      } else if (obj.has("originalDurationMinutes") && !obj.isNull("originalDurationMinutes")) {
        obj.getInt("originalDurationMinutes")
      } else {
        null
      }

      val task = RoutineTask(
        id = obj.getString("id"),
        title = obj.getString("title"),
        type = taskType,
        slotNumber = slotNum,
        startTimeMinute = obj.getInt("startTimeMinute"),
        durationMinutes = obj.getInt("durationMinutes"),
        voiceMessage = obj.optString("voiceMessage", ""),
        enableDnd = obj.optBoolean("enableDnd", false),
        enableHaptic = obj.optBoolean("enableHaptic", true),
        allowSplitting = obj.optBoolean("allowSplitting", false),
        isHighPriority = obj.optBoolean("isHighPriority", false),
        customFlexibilityMinutes = obj.optInt("customFlexibilityMinutes", 0),
        selectedDays = daysSet,
        isDeleted = obj.optBoolean("isDeleted", false),
        deletedTimestamp = if (obj.has("deletedTimestamp") && !obj.isNull("deletedTimestamp")) obj.getLong("deletedTimestamp") else null,
        isVoiceEnabled = obj.optBoolean("isVoiceEnabled", true),
        customNotificationTitle = obj.optString("customNotificationTitle", ""),
        customNotificationBody = obj.optString("customNotificationBody", ""),
        isFluidTwin = obj.optBoolean("isFluidTwin", false),
        fluidTwinId = if (obj.has("fluidTwinId") && !obj.isNull("fluidTwinId")) obj.getString("fluidTwinId") else null,
        fluidTwinPart = if (obj.has("fluidTwinPart") && !obj.isNull("fluidTwinPart")) obj.getInt("fluidTwinPart") else null,
        fluidTotalPoolMinutes = if (obj.has("fluidTotalPoolMinutes") && !obj.isNull("fluidTotalPoolMinutes")) obj.getInt("fluidTotalPoolMinutes") else null,
        fluidSafetyFloorMinutes = obj.optInt("fluidSafetyFloorMinutes", 0).coerceAtLeast(0),
        customRingtoneUri = if (obj.has("customRingtoneUri") && !obj.isNull("customRingtoneUri")) obj.getString("customRingtoneUri") else null,
        customRingtoneTitle = if (obj.has("customRingtoneTitle") && !obj.isNull("customRingtoneTitle")) obj.getString("customRingtoneTitle") else null,
        isSoundAlertEnabled = obj.optBoolean("isSoundAlertEnabled", true),
        toleranceMinutes = obj.optInt("toleranceMinutes", 0),
        interTaskBufferMinutes = obj.optInt("interTaskBufferMinutes", 0).coerceIn(0, 30),
        category = resolvedCategory,
        fridayTitle = if (obj.has("fridayTitle") && !obj.isNull("fridayTitle")) obj.getString("fridayTitle") else null,
        fridayStartTimeMinute = if (obj.has("fridayStartTimeMinute") && !obj.isNull("fridayStartTimeMinute")) obj.getInt("fridayStartTimeMinute") else null,
        fridayDurationMinutes = if (obj.has("fridayDurationMinutes") && !obj.isNull("fridayDurationMinutes")) obj.getInt("fridayDurationMinutes") else null,
        fridayVoiceMessage = if (obj.has("fridayVoiceMessage") && !obj.isNull("fridayVoiceMessage")) obj.getString("fridayVoiceMessage") else null,
        voiceVolume = if (obj.has("voiceVolume")) obj.getDouble("voiceVolume").toFloat() else 1.0f,
        isPausedIndefinitely = obj.optBoolean("isPausedIndefinitely", false),
        pausedUntilDateMillis = if (obj.has("pausedUntilDateMillis") && !obj.isNull("pausedUntilDateMillis")) obj.getLong("pausedUntilDateMillis") else null,
        isPausedTodayOnly = obj.optBoolean("isPausedTodayOnly", false),
        dndDelayMinutes = obj.optInt("dndDelayMinutes", 0).coerceIn(0, 25),
        originalStartTimeMinute = if (obj.has("originalStartTimeMinute") && !obj.isNull("originalStartTimeMinute")) obj.getInt("originalStartTimeMinute") else null,
        manualPlacementOrder = obj.optLong("manualPlacementOrder", 0L),
        originalDurationMinutes = resolvedOriginalDuration,
        endVoiceMessage = obj.optString("endVoiceMessage", ""),
        fridayEndVoiceMessage = if (obj.has("fridayEndVoiceMessage") && !obj.isNull("fridayEndVoiceMessage")) obj.getString("fridayEndVoiceMessage") else null,
        isAutoDeleteEnabled = obj.optBoolean("isAutoDeleteEnabled", false),
        autoDeleteDays = obj.optInt("autoDeleteDays", 7).coerceIn(1, 365),
        autoDeleteExpiresAtMillis = if (obj.has("autoDeleteExpiresAtMillis") && !obj.isNull("autoDeleteExpiresAtMillis")) {
          obj.getLong("autoDeleteExpiresAtMillis")
        } else {
          null
        },
        createdAtMillis = createdAt
      )
      list.add(task)
    }
    return list
  }
}
