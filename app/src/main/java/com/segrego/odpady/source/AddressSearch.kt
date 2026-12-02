package com.segrego.odpady.source

import com.segrego.odpady.core.BuildingType
import com.segrego.odpady.core.ScheduleTableParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class AddressResult(
    val displayName: String,
    val street: String,
    val houseNumber: String,
    val city: String,
    val postcode: String,
    val lat: Double,
    val lon: Double,
    val supported: Boolean,
    val suggestedBuilding: BuildingType?
)

/**
 * Wyszukiwanie adresu w OpenStreetMap (Nominatim).
 * Zapytanie wysyłane tylko po zatwierdzeniu przez użytkownika (zgodnie z zasadami Nominatim).
 */
object AddressSearch {

    val SUPPORTED_CITIES = setOf("ostroleka")

    suspend fun search(query: String): List<AddressResult> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 3) return@withContext emptyList()
        val withCity = if ("ostro" in ScheduleTableParser.normalize(q)) q else "$q, Ostrołęka"

        val url = "https://nominatim.openstreetmap.org/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", withCity)
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("addressdetails", "1")
            .addQueryParameter("extratags", "1")
            .addQueryParameter("limit", "8")
            .addQueryParameter("countrycodes", "pl")
            .addQueryParameter("accept-language", "pl")
            .addQueryParameter("viewbox", "21.48,53.13,21.66,53.03")
            .build()

        val request = Request.Builder().url(url).get().build()
        val body = Http.client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Wyszukiwarka adresów: HTTP ${resp.code}")
            resp.body?.string() ?: "[]"
        }
        val arr = JSONArray(body)
        (0 until arr.length()).mapNotNull { parse(arr.getJSONObject(it)) }
            .distinctBy { "${it.street}|${it.houseNumber}|${it.city}" }
            .sortedByDescending { it.supported }
    }

    private fun parse(o: JSONObject): AddressResult? {
        val addr = o.optJSONObject("address") ?: return null
        val city = listOf("city", "town", "village", "municipality")
            .map { addr.optString(it) }.firstOrNull { it.isNotBlank() } ?: ""
        val street = listOf("road", "pedestrian", "square", "residential", "neighbourhood")
            .map { addr.optString(it) }.firstOrNull { it.isNotBlank() } ?: ""
        return AddressResult(
            displayName = o.optString("display_name"),
            street = street,
            houseNumber = addr.optString("house_number"),
            city = city,
            postcode = addr.optString("postcode"),
            lat = o.optString("lat").toDoubleOrNull() ?: 0.0,
            lon = o.optString("lon").toDoubleOrNull() ?: 0.0,
            supported = ScheduleTableParser.normalize(city) in SUPPORTED_CITIES,
            suggestedBuilding = suggestBuilding(o)
        )
    }

    private fun suggestBuilding(o: JSONObject): BuildingType? {
        val extra = o.optJSONObject("extratags")
        val tag = extra?.optString("building")?.takeIf { it.isNotBlank() && it != "yes" }
            ?: o.optString("type").takeIf { o.optString("category") == "building" }
        val flats = extra?.optString("building:flats")?.toIntOrNull()
        if (flats != null) return if (flats > 2) BuildingType.MULTI_FAMILY else BuildingType.SINGLE_FAMILY
        return when (tag) {
            "house", "detached", "semidetached_house", "terrace", "bungalow", "farm", "cabin" -> BuildingType.SINGLE_FAMILY
            "apartments", "dormitory", "residential" -> BuildingType.MULTI_FAMILY
            "commercial", "retail", "office", "industrial", "warehouse", "school", "kindergarten",
            "public", "church", "hospital", "hotel", "civic", "government", "supermarket", "university",
            "college", "service", "train_station", "sports_hall" -> BuildingType.NON_RESIDENTIAL
            else -> null
        }
    }
}
