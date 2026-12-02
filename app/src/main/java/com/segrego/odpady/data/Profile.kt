package com.segrego.odpady.data

import com.segrego.odpady.core.BuildingType
import com.segrego.odpady.core.Frequency
import com.segrego.odpady.core.WasteType
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Jeden adres (gospodarstwo) śledzony w aplikacji. */
data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val street: String,
    val houseNumber: String,
    val city: String = "Ostrołęka",
    val postcode: String = "",
    val lat: Double? = null,
    val lon: Double? = null,
    val building: BuildingType,
    val frequency: Frequency = Frequency.FOUR_TIMES_A_MONTH,
    val trackedTypes: Set<WasteType> = defaultTracked(),
    val notify: Boolean = true,
    val colorIndex: Int = 0
) {
    val addressLine: String
        get() = listOf(street, houseNumber).filter { it.isNotBlank() }.joinToString(" ")

    val fullAddress: String
        get() = listOf(addressLine, listOf(postcode, city).filter { it.isNotBlank() }.joinToString(" "))
            .filter { it.isNotBlank() }.joinToString(", ")

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("street", street)
        put("houseNumber", houseNumber)
        put("city", city)
        put("postcode", postcode)
        lat?.let { put("lat", it) }
        lon?.let { put("lon", it) }
        put("building", building.name)
        put("frequency", frequency.name)
        put("tracked", JSONArray(trackedTypes.map { it.name }))
        put("notify", notify)
        put("colorIndex", colorIndex)
    }

    companion object {
        fun defaultTracked(): Set<WasteType> = WasteType.entries.toSet() - WasteType.ASH

        fun fromJson(o: JSONObject): Profile? = runCatching {
            val tracked = o.optJSONArray("tracked")?.let { arr ->
                (0 until arr.length()).mapNotNull { WasteType.fromName(arr.getString(it)) }.toSet()
            } ?: defaultTracked()
            Profile(
                id = o.getString("id"),
                name = o.optString("name", "Dom"),
                street = o.optString("street"),
                houseNumber = o.optString("houseNumber"),
                city = o.optString("city", "Ostrołęka"),
                postcode = o.optString("postcode"),
                lat = if (o.has("lat")) o.getDouble("lat") else null,
                lon = if (o.has("lon")) o.getDouble("lon") else null,
                building = BuildingType.fromName(o.getString("building")) ?: BuildingType.SINGLE_FAMILY,
                frequency = Frequency.fromName(o.optString("frequency")) ?: Frequency.FOUR_TIMES_A_MONTH,
                trackedTypes = tracked,
                notify = o.optBoolean("notify", true),
                colorIndex = o.optInt("colorIndex", 0)
            )
        }.getOrNull()
    }
}

enum class ThemeMode(val label: String) { SYSTEM("Systemowy"), LIGHT("Jasny"), DARK("Ciemny") }

/** Ustawienia przypomnień i aplikacji (wspólne dla wszystkich adresów). */
data class AppSettings(
    val remindersEnabled: Boolean = true,
    val daysBefore: Int = 1,
    val hour: Int = 19,
    val minute: Int = 0,
    val morningOfPickup: Boolean = true,
    val morningHour: Int = 6,
    val morningMinute: Int = 15,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoSync: Boolean = true,
    val onboardingDone: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("remindersEnabled", remindersEnabled)
        put("daysBefore", daysBefore)
        put("hour", hour)
        put("minute", minute)
        put("morningOfPickup", morningOfPickup)
        put("morningHour", morningHour)
        put("morningMinute", morningMinute)
        put("themeMode", themeMode.name)
        put("autoSync", autoSync)
        put("onboardingDone", onboardingDone)
    }

    companion object {
        fun fromJson(o: JSONObject?): AppSettings {
            if (o == null) return AppSettings()
            val d = AppSettings()
            return AppSettings(
                remindersEnabled = o.optBoolean("remindersEnabled", d.remindersEnabled),
                daysBefore = o.optInt("daysBefore", d.daysBefore).coerceIn(0, 14),
                hour = o.optInt("hour", d.hour).coerceIn(0, 23),
                minute = o.optInt("minute", d.minute).coerceIn(0, 59),
                morningOfPickup = o.optBoolean("morningOfPickup", d.morningOfPickup),
                morningHour = o.optInt("morningHour", d.morningHour).coerceIn(0, 23),
                morningMinute = o.optInt("morningMinute", d.morningMinute).coerceIn(0, 59),
                themeMode = runCatching { ThemeMode.valueOf(o.optString("themeMode")) }.getOrDefault(d.themeMode),
                autoSync = o.optBoolean("autoSync", d.autoSync),
                onboardingDone = o.optBoolean("onboardingDone", d.onboardingDone)
            )
        }
    }
}
