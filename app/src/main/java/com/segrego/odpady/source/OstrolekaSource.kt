package com.segrego.odpady.source

import com.segrego.odpady.core.BuildingType
import com.segrego.odpady.core.ScheduleTableParser
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.util.concurrent.TimeUnit

object Http {
    const val USER_AGENT = "Segrego/1.0 (Android; harmonogram odbioru odpadow Ostroleka)"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .header("Accept-Language", "pl,en;q=0.5")
                        .build()
                )
            }
            .build()
    }
}

/**
 * Pobiera harmonogramy ze strony Urzędu Miasta Ostrołęki.
 * Strona publikuje co roku artykuł „Harmonogramy odbioru odpadów na rok XXXX”
 * z trzema PDF-ami: zabudowa jednorodzinna, wielorodzinna i nieruchomości niezamieszkałe.
 */
class OstrolekaSource(private val client: OkHttpClient = Http.client) {

    data class Attachment(val building: BuildingType, val url: String, val title: String)
    data class Article(val year: Int, val url: String, val title: String, val attachments: List<Attachment>)

    companion object {
        const val BASE = "https://www.ostroleka.pl"
        const val LIST_URL = "$BASE/urzad/ochrona_srodowiska_i_gospodarka_odpadami/harmonogram_wywozu_odpadow"
        const val PAGE_2026 = "$LIST_URL/a/harmonogramy_odbioru_odpadow_na_rok_2026"
    }

    fun findArticle(year: Int): Article? {
        val candidates = LinkedHashSet<String>()

        // 1) linki z listy artykułów działu „Harmonogram wywozu odpadów”
        runCatching {
            val list = getHtml(LIST_URL)
            list.select("a[href]")
                .map { it.absUrl("href").substringBefore('#') to ScheduleTableParser.normalize(it.text()) }
                .filter { (href, text) ->
                    val h = ScheduleTableParser.normalize(href)
                    "/a/" in href &&
                        ("harmonogram" in h || "harmonogram" in text) &&
                        ("$year" in h || "$year" in text) &&
                        "zmian" !in h
                }
                .sortedByDescending { (href, _) -> if ("na_rok_$year" in href) 1 else 0 }
                .forEach { candidates += it.first }
        }

        // 2) znane wzorce adresów
        candidates += "$LIST_URL/a/harmonogramy_odbioru_odpadow_na_rok_$year"
        candidates += "$BASE/aktualnosci/a/harmonogramy_odbioru_odpadow_na_rok_$year"
        candidates += "$LIST_URL/a/harmonogram_odbioru_odpadow_na_rok_$year"
        candidates += "$BASE/aktualnosci/a/harmonogram_odbioru_odpadow_na_rok_$year"

        for (url in candidates) {
            val doc = runCatching { getHtml(url) }.getOrNull() ?: continue
            val attachments = attachments(doc)
            if (attachments.isNotEmpty()) {
                val title = doc.selectFirst("h1")?.text() ?: doc.title()
                return Article(year, url, title, attachments)
            }
        }
        return null
    }

    fun attachments(doc: Document): List<Attachment> {
        val found = LinkedHashMap<BuildingType, Attachment>()
        for (a in doc.select("a[href]")) {
            val href = a.absUrl("href")
            if (href.isBlank()) continue
            val lowerHref = href.lowercase()
            if (!lowerHref.contains(".pdf") && !lowerHref.contains("/doc/")) continue
            val decoded = runCatching { java.net.URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
            val key = ScheduleTableParser.normalize(a.text() + " " + decoded)
            val building = when {
                "jednorodzin" in key -> BuildingType.SINGLE_FAMILY
                "wielorodzin" in key -> BuildingType.MULTI_FAMILY
                "niezamieszk" in key -> BuildingType.NON_RESIDENTIAL
                else -> null
            } ?: continue
            if (building !in found) found[building] = Attachment(building, href, a.text().trim())
        }
        return found.values.toList()
    }

    fun download(url: String): ByteArray {
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} dla $url")
            val body = resp.body ?: throw IOException("Pusta odpowiedź z $url")
            return body.bytes()
        }
    }

    private fun getHtml(url: String): Document {
        val bytes = download(url)
        return Jsoup.parse(String(bytes, Charsets.UTF_8), url)
    }
}
