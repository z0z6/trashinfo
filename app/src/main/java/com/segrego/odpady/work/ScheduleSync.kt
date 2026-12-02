package com.segrego.odpady.work

import android.content.Context
import android.util.Log
import com.segrego.odpady.core.ScheduleTableParser
import com.segrego.odpady.data.Origin
import com.segrego.odpady.data.Repo
import com.segrego.odpady.data.StoredSchedule
import com.segrego.odpady.notify.Notifier
import com.segrego.odpady.notify.ReminderScheduler
import com.segrego.odpady.source.OstrolekaSource
import com.segrego.odpady.source.PdfGlyphExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Pobranie i przetworzenie harmonogramów (wołane z workera i z przycisku „Synchronizuj”). */
object ScheduleSync {

    private const val TAG = "ScheduleSync"
    private val mutex = Mutex()

    data class Report(
        val updated: Int,
        val errors: List<String>,
        val changedLabels: List<String>,
        val newYears: List<Int>
    ) {
        val ok: Boolean get() = updated > 0 && errors.isEmpty()
    }

    suspend fun run(context: Context, notifyAboutChanges: Boolean): Report = mutex.withLock {
        withContext(Dispatchers.IO) {
            Repo.init(context)
            Repo.setSyncRunning(true)
            val source = OstrolekaSource()
            val today = LocalDate.now()
            val years = buildList {
                add(today.year)
                if (today.monthValue >= 10) add(today.year + 1)
            }
            val errors = mutableListOf<String>()
            val changed = mutableListOf<String>()
            val newYears = mutableListOf<Int>()
            var updated = 0

            for (year in years) {
                val article = try {
                    source.findArticle(year)
                } catch (e: Exception) {
                    Log.w(TAG, "findArticle $year", e)
                    errors += "Brak połączenia ze stroną miasta (${e.message ?: e.javaClass.simpleName})"
                    null
                }
                if (article == null) {
                    if (year == today.year && errors.isEmpty()) errors += "Nie znaleziono harmonogramu na rok $year"
                    continue
                }
                for (att in article.attachments) {
                    try {
                        val bytes = source.download(att.url)
                        val glyphs = PdfGlyphExtractor.extract(bytes)
                        val detected = ScheduleTableParser.detectYear(glyphs)
                        if (detected != null && detected != year) {
                            errors += "${att.building.shortLabel}: PDF dotyczy roku $detected, oczekiwano $year"
                            continue
                        }
                        val parsed = ScheduleTableParser.parse(glyphs, year, att.building)
                        val old = Repo.schedule(year, att.building)
                        val differs = old == null || old.schedule.pickups.toSet() != parsed.pickups.toSet()
                        Repo.saveSchedule(
                            StoredSchedule(parsed, Origin.ONLINE, att.url, article.url, System.currentTimeMillis())
                        )
                        updated++
                        if (old == null && year != today.year && year !in newYears) newYears += year
                        if (differs && old?.origin == Origin.ONLINE) changed += "${att.building.shortLabel} $year"
                    } catch (e: Exception) {
                        Log.w(TAG, "parse ${att.url}", e)
                        errors += "${att.building.shortLabel} $year: ${e.message ?: e.javaClass.simpleName}"
                    }
                }
            }

            Repo.setSyncResult(success = updated > 0, error = errors.firstOrNull())
            ReminderScheduler.reschedule(context)

            if (notifyAboutChanges) {
                val tracked = Repo.profiles.value.map { it.building }.toSet()
                val relevantChanges = changed.filter { label -> tracked.any { label.startsWith(it.shortLabel) } }
                if (relevantChanges.isNotEmpty()) {
                    Notifier.showInfo(
                        context, 2001, "Harmonogram został zmieniony",
                        "Miasto zaktualizowało terminy (${relevantChanges.joinToString()}). Kalendarz jest już poprawiony."
                    )
                }
                if (newYears.isNotEmpty()) {
                    Notifier.showInfo(
                        context, 2002, "Nowy harmonogram na ${newYears.joinToString()}",
                        "Terminy na kolejny rok są już w kalendarzu."
                    )
                }
            }
            Report(updated, errors, changed, newYears)
        }
    }
}
