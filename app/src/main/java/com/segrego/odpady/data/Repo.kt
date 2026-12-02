package com.segrego.odpady.data

import android.content.Context
import android.content.SharedPreferences
import com.segrego.odpady.core.BuildingType
import com.segrego.odpady.core.BundledFormat
import com.segrego.odpady.core.ParsedSchedule
import com.segrego.odpady.core.Pickup
import com.segrego.odpady.core.WasteType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class Origin { ONLINE, BUNDLED }

data class StoredSchedule(
    val schedule: ParsedSchedule,
    val origin: Origin,
    val pdfUrl: String?,
    val articleUrl: String?,
    val fetchedAt: Long
) {
    val key: String get() = keyOf(schedule.year, schedule.building)

    companion object {
        fun keyOf(year: Int, building: BuildingType) = "${year}_${building.name}"
    }
}

data class SyncStatus(
    val running: Boolean = false,
    val lastSuccessAt: Long = 0L,
    val lastAttemptAt: Long = 0L,
    val lastError: String? = null
)

/** Jedno źródło prawdy dla całej aplikacji (UI, workerów i odbiorników alarmów). */
object Repo {
    private lateinit var appContext: Context
    private lateinit var prefs: SharedPreferences
    @Volatile private var initialized = false

    private val _profiles = MutableStateFlow<List<Profile>>(emptyList())
    val profiles: StateFlow<List<Profile>> = _profiles.asStateFlow()

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _schedules = MutableStateFlow<Map<String, StoredSchedule>>(emptyMap())
    val schedules: StateFlow<Map<String, StoredSchedule>> = _schedules.asStateFlow()

    private val _sync = MutableStateFlow(SyncStatus())
    val sync: StateFlow<SyncStatus> = _sync.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("segrego", Context.MODE_PRIVATE)
        _profiles.value = loadProfiles()
        _activeId.value = prefs.getString("activeId", null) ?: _profiles.value.firstOrNull()?.id
        _settings.value = AppSettings.fromJson(prefs.getString("settings", null)?.let { runCatching { JSONObject(it) }.getOrNull() })
        _sync.value = SyncStatus(
            lastSuccessAt = prefs.getLong("syncOk", 0L),
            lastAttemptAt = prefs.getLong("syncAttempt", 0L),
            lastError = prefs.getString("syncError", null)
        )
        _schedules.value = loadSchedules()
        initialized = true
    }

    // ------------------------------------------------------------------ profile

    fun upsertProfile(profile: Profile) {
        _profiles.update { list ->
            val idx = list.indexOfFirst { it.id == profile.id }
            if (idx >= 0) list.toMutableList().also { it[idx] = profile } else list + profile
        }
        if (_activeId.value == null) setActive(profile.id)
        saveProfiles()
    }

    fun deleteProfile(id: String) {
        _profiles.update { list -> list.filterNot { it.id == id } }
        if (_activeId.value == id) setActive(_profiles.value.firstOrNull()?.id)
        saveProfiles()
    }

    fun setActive(id: String?) {
        _activeId.value = id
        prefs.edit().putString("activeId", id).apply()
    }

    fun activeProfile(): Profile? = _profiles.value.firstOrNull { it.id == _activeId.value } ?: _profiles.value.firstOrNull()

    private fun saveProfiles() {
        val arr = JSONArray()
        _profiles.value.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("profiles", arr.toString()).apply()
    }

    private fun loadProfiles(): List<Profile> {
        val raw = prefs.getString("profiles", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { Profile.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    // ------------------------------------------------------------------ ustawienia

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _settings.update(transform)
        prefs.edit().putString("settings", _settings.value.toJson().toString()).apply()
    }

    // ------------------------------------------------------------------ harmonogramy

    private fun scheduleDir() = File(appContext.filesDir, "schedules").apply { mkdirs() }

    fun schedule(year: Int, building: BuildingType): StoredSchedule? =
        _schedules.value[StoredSchedule.keyOf(year, building)]

    fun saveSchedule(stored: StoredSchedule) {
        val file = File(scheduleDir(), "${stored.key}.txt")
        val text = buildString {
            appendLine("#@origin=${stored.origin.name}")
            appendLine("#@fetchedAt=${stored.fetchedAt}")
            stored.pdfUrl?.let { appendLine("#@pdf=$it") }
            stored.articleUrl?.let { appendLine("#@article=$it") }
            append(BundledFormat.write(stored.schedule))
        }
        file.writeText(text)
        _schedules.update { it + (stored.key to stored) }
    }

    private fun loadSchedules(): Map<String, StoredSchedule> {
        val map = LinkedHashMap<String, StoredSchedule>()
        // 1) dane wbudowane (kopia zapasowa)
        val assets = appContext.assets
        runCatching { assets.list("bundled")?.toList().orEmpty() }.getOrDefault(emptyList())
            .filter { it.endsWith(".txt") }
            .forEach { name ->
                runCatching {
                    val text = assets.open("bundled/$name").bufferedReader().use { it.readText() }
                    val s = StoredSchedule(BundledFormat.parse(text), Origin.BUNDLED, null, null, 0L)
                    map[s.key] = s
                }
            }
        // 2) dane pobrane – nadpisują wbudowane
        scheduleDir().listFiles()?.filter { it.name.endsWith(".txt") }?.forEach { file ->
            runCatching {
                val text = file.readText()
                val meta = text.lines().filter { it.startsWith("#@") }
                    .associate { it.removePrefix("#@").substringBefore("=") to it.substringAfter("=") }
                val s = StoredSchedule(
                    schedule = BundledFormat.parse(text),
                    origin = runCatching { Origin.valueOf(meta["origin"] ?: "ONLINE") }.getOrDefault(Origin.ONLINE),
                    pdfUrl = meta["pdf"],
                    articleUrl = meta["article"],
                    fetchedAt = meta["fetchedAt"]?.toLongOrNull() ?: file.lastModified()
                )
                map[s.key] = s
            }
        }
        return map
    }

    // ------------------------------------------------------------------ synchronizacja

    fun setSyncRunning(running: Boolean) = _sync.update { it.copy(running = running) }

    fun setSyncResult(success: Boolean, error: String?) {
        val now = System.currentTimeMillis()
        _sync.update {
            it.copy(
                running = false,
                lastAttemptAt = now,
                lastSuccessAt = if (success) now else it.lastSuccessAt,
                lastError = error
            )
        }
        prefs.edit()
            .putLong("syncAttempt", now)
            .putLong("syncOk", _sync.value.lastSuccessAt)
            .putString("syncError", error)
            .apply()
    }

    // ------------------------------------------------------------------ zapytania

    fun pickupsFor(profile: Profile, all: Map<String, StoredSchedule> = _schedules.value): List<Pickup> =
        all.values
            .filter { it.schedule.building == profile.building }
            .flatMap { it.schedule.forFrequency(profile.frequency) }
            .filter { it.type in profile.trackedTypes }
            .distinctBy { it.date to it.type }
            .sortedWith(compareBy<Pickup>({ it.date }, { it.type.ordinal }))

    fun sourcesFor(building: BuildingType): List<StoredSchedule> =
        _schedules.value.values.filter { it.schedule.building == building }.sortedBy { it.schedule.year }

    fun allTypesFor(building: BuildingType): Set<WasteType> =
        sourcesFor(building).flatMap { s -> s.schedule.pickups.map { it.type } }.toSet()

    // ------------------------------------------------------------------ alarmy

    var lastReminderFiredAt: Long
        get() = prefs.getLong("lastReminderFiredAt", 0L)
        set(value) { prefs.edit().putLong("lastReminderFiredAt", value).apply() }
}
