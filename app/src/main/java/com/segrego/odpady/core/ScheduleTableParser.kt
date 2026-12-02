package com.segrego.odpady.core

import java.text.Normalizer
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pojedynczy znak wyciągnięty z PDF wraz z położeniem.
 * Współrzędne w punktach, początek w lewym górnym rogu strony, [y] = linia bazowa.
 */
data class Glyph(
    val text: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val page: Int
)

class ScheduleParseException(message: String) : Exception(message)

/**
 * Parser tabeli harmonogramu oparty na geometrii tekstu, a nie na kolejności znaków.
 *
 * Kolejne kroki:
 *  1. znaki → linie → fragmenty (ciągi znaków bez dużych przerw),
 *  2. etykiety miesięcy (Styczeń…Grudzień) wyznaczają wiersze tabeli,
 *  3. słowa nagłówka (ZMIESZANE, POPIÓŁ, TWORZYWA…) wyznaczają kolumny,
 *  4. fragmenty z liczbami są grupowane w komórki i przypisywane do kolumn,
 *  5. gwiazdki (*) są doklejane do najbliższej liczby po lewej.
 *
 * Gdy nagłówka nie da się odczytać, a wiersz ma dokładnie 7 komórek,
 * używana jest kolejność kolumn z harmonogramów 2026 ([COLUMN_ORDER]).
 */
object ScheduleTableParser {

    val COLUMN_ORDER = listOf(
        WasteType.MIXED,
        WasteType.ASH,
        WasteType.PLASTIC_METAL,
        WasteType.PAPER,
        WasteType.GLASS,
        WasteType.BIO_KITCHEN,
        WasteType.BIO_GREEN
    )

    private val MONTHS = listOf(
        "styczen", "luty", "marzec", "kwiecien", "maj", "czerwiec",
        "lipiec", "sierpien", "wrzesien", "pazdziernik", "listopad", "grudzien"
    )

    private val HEADER_KEYS: Map<WasteType, List<String>> = mapOf(
        WasteType.MIXED to listOf("zmieszane"),
        WasteType.ASH to listOf("popiol"),
        WasteType.PLASTIC_METAL to listOf("tworzywa", "metale"),
        WasteType.PAPER to listOf("papier"),
        WasteType.GLASS to listOf("szklo"),
        WasteType.BIO_KITCHEN to listOf("kuchenne"),
        WasteType.BIO_GREEN to listOf("roslin", "pielegnacji", "ogrodow")
    )

    private const val DASHES = "-–—"

    // ---------------------------------------------------------------- struktury pomocnicze

    internal class Frag(val page: Int, val glyphs: List<Glyph>) {
        val x0: Float = glyphs.minOf { it.x }
        val x1: Float = glyphs.maxOf { it.x + it.w }
        val h: Float = max(glyphs.maxOf { it.h }, 1f)
        val baseline: Float = glyphs.map { it.y }.average().toFloat()
        val cy: Float get() = baseline - h / 2f
        val cx: Float get() = (x0 + x1) / 2f
        val text: String = glyphs.joinToString("") { it.text }
    }

    internal class Word(val text: String, val norm: String, val x0: Float, val x1: Float, val cy: Float, val page: Int) {
        val cx: Float get() = (x0 + x1) / 2f
    }

    internal class NumberToken(val value: Int, val x0: Float, val x1: Float, val baseline: Float, val h: Float) {
        var starred: Boolean = false
        val cx: Float get() = (x0 + x1) / 2f
    }

    private class Anchor(val type: WasteType, val x: Float)

    private class MonthRow(val month: Int, val page: Int, val cy: Float, val labelRight: Float)

    private class Cell(var x0: Float, var x1: Float) {
        val frags = mutableListOf<Frag>()
        val cx: Float get() = (x0 + x1) / 2f
    }

    // ---------------------------------------------------------------- API

    fun parse(glyphs: List<Glyph>, year: Int, building: BuildingType): ParsedSchedule {
        val clean = dedupe(glyphs.filter { it.text.isNotEmpty() })
        if (clean.isEmpty()) throw ScheduleParseException("PDF nie zawiera tekstu (może to skan?)")

        val frags = buildFragments(clean)
        val words = frags.flatMap { splitWords(it) }

        val months = findMonthRows(words)
        if (months.size < 6) {
            throw ScheduleParseException("Nie znaleziono wierszy miesięcy w tabeli (znaleziono ${months.size}).")
        }

        val result = LinkedHashSet<Pickup>()
        for ((page, rowsOnPage) in months.groupBy { it.page }) {
            val sorted = rowsOnPage.sortedBy { it.cy }
            val spacing = medianSpacing(sorted)
            val anchors = findAnchors(words.filter { it.page == page }, sorted.first().cy, spacing)
            val pageFrags = frags.filter { it.page == page }
            val starGlyphs = clean.filter { it.page == page && it.text == "*" }
            parsePage(pageFrags, starGlyphs, sorted, spacing, anchors, year, result)
        }

        val pickups = result
            .map { p ->
                if (p.type == WasteType.BIO_GREEN && p.starred && building != BuildingType.NON_RESIDENTIAL) {
                    Pickup(p.date, WasteType.CHRISTMAS_TREE, false)
                } else p
            }
            .distinctBy { Triple(it.date, it.type, it.starred) }
            .sortedWith(compareBy<Pickup>({ it.date }, { it.type.ordinal }))

        val mixedMonths = pickups.filter { it.type == WasteType.MIXED }.map { it.date.monthValue }.toSet()
        if (mixedMonths.size < 6) {
            throw ScheduleParseException(
                "Tabela odczytana niekompletnie (odpady zmieszane w ${mixedMonths.size} miesiącach)."
            )
        }
        return ParsedSchedule(year, building, pickups)
    }

    /** Rok harmonogramu odczytany z treści („Rok 2026”, „na rok 2026”). */
    fun detectYear(glyphs: List<Glyph>): Int? {
        val text = buildFragments(dedupe(glyphs)).joinToString(" ") { it.text }
        val m = Regex("""(?i)rok\s*(20\d\d)""").find(normalize(text)) ?: return null
        return m.groupValues[1].toIntOrNull()
    }

    // ---------------------------------------------------------------- etapy

    private fun dedupe(glyphs: List<Glyph>): List<Glyph> {
        // Pogrubienie bywa symulowane dwukrotnym wydrukiem tego samego znaku.
        val seen = HashSet<String>()
        return glyphs.filter {
            seen.add("${it.page}|${it.text}|${(it.x * 2).toInt()}|${(it.y * 2).toInt()}")
        }
    }

    internal fun buildFragments(glyphs: List<Glyph>): List<Frag> {
        val out = mutableListOf<Frag>()
        for ((page, pageGlyphs) in glyphs.groupBy { it.page }) {
            // linie: grupowanie po linii bazowej
            val lines = mutableListOf<MutableList<Glyph>>()
            for (g in pageGlyphs.sortedBy { it.y }) {
                val line = lines.lastOrNull()
                val ref = line?.let { l -> l.map { it.y }.average().toFloat() }
                val tol = 0.35f * max(g.h, line?.maxOf { it.h } ?: g.h)
                if (line != null && ref != null && abs(g.y - ref) <= tol) line.add(g) else lines.add(mutableListOf(g))
            }
            for (line in lines) {
                val sorted = line.sortedBy { it.x }
                var current = mutableListOf<Glyph>()
                var right = Float.NEGATIVE_INFINITY
                for (g in sorted) {
                    val hRef = max(g.h, current.lastOrNull()?.h ?: g.h)
                    val gap = g.x - right
                    if (current.isNotEmpty() && gap > 0.9f * hRef) {
                        addFrag(out, page, current)
                        current = mutableListOf()
                    }
                    current.add(g)
                    right = max(right, g.x + g.w)
                }
                addFrag(out, page, current)
            }
        }
        return out
    }

    private fun addFrag(out: MutableList<Frag>, page: Int, glyphs: List<Glyph>) {
        val trimmed = glyphs.dropWhile { it.text.isBlank() }.dropLastWhile { it.text.isBlank() }
        if (trimmed.isNotEmpty()) out.add(Frag(page, trimmed))
    }

    internal fun splitWords(frag: Frag): List<Word> {
        val words = mutableListOf<Word>()
        var cur = mutableListOf<Glyph>()
        fun flush() {
            if (cur.isNotEmpty()) {
                val t = cur.joinToString("") { it.text }
                words.add(
                    Word(t, normalize(t), cur.minOf { it.x }, cur.maxOf { it.x + it.w }, frag.cy, frag.page)
                )
                cur = mutableListOf()
            }
        }
        var right = Float.NEGATIVE_INFINITY
        for (g in frag.glyphs) {
            if (g.text.isBlank()) { flush(); right = Float.NEGATIVE_INFINITY; continue }
            if (cur.isNotEmpty() && g.x - right > 0.25f * g.h) flush()
            cur.add(g)
            right = g.x + g.w
        }
        flush()
        return words
    }

    private fun findMonthRows(words: List<Word>): List<MonthRow> {
        val rows = mutableListOf<MonthRow>()
        for ((idx, name) in MONTHS.withIndex()) {
            val candidates = words.filter { it.norm.filter { c -> c.isLetter() } == name }
            val best = candidates.minByOrNull { it.x0 } ?: continue
            rows.add(MonthRow(idx + 1, best.page, best.cy, best.x1))
        }
        return rows
    }

    private fun medianSpacing(rows: List<MonthRow>): Float {
        if (rows.size < 2) return 30f
        val d = rows.zipWithNext { a, b -> b.cy - a.cy }.filter { it > 0 }.sorted()
        return if (d.isEmpty()) 30f else d[d.size / 2]
    }

    private fun findAnchors(words: List<Word>, firstRowCy: Float, spacing: Float): Map<WasteType, Anchor> {
        val top = firstRowCy - max(10f * spacing, 160f)
        val bottom = firstRowCy - 0.3f * spacing
        val zone = words.filter { it.cy in top..bottom }
        val anchors = mutableMapOf<WasteType, Anchor>()
        for ((type, keys) in HEADER_KEYS) {
            val match = zone
                .filter { w -> keys.any { k -> w.norm.startsWith(k) } }
                .maxByOrNull { it.cy } // najbliżej tabeli
            if (match != null) anchors[type] = Anchor(type, match.cx)
        }
        return anchors
    }

    private fun isDataFrag(f: Frag): Boolean {
        val t = f.text
        if (t.none { it.isDigit() || it in DASHES }) return false
        return t.all { it.isDigit() || it.isWhitespace() || it in ",.;*" || it in DASHES }
    }

    private fun parsePage(
        frags: List<Frag>,
        stars: List<Glyph>,
        rows: List<MonthRow>,
        spacing: Float,
        anchors: Map<WasteType, Anchor>,
        year: Int,
        out: MutableSet<Pickup>
    ) {
        val maxDy = 0.75f * spacing
        val byRow = HashMap<Int, MutableList<Frag>>()
        for (f in frags) {
            if (!isDataFrag(f)) continue
            val row = rows.minByOrNull { abs(it.cy - f.cy) } ?: continue
            if (abs(row.cy - f.cy) > maxDy) continue
            if (f.x0 < row.labelRight - 1f) continue
            byRow.getOrPut(row.month) { mutableListOf() }.add(f)
        }

        val allTokens = mutableListOf<NumberToken>()
        val tokensByFrag = HashMap<Frag, List<NumberToken>>()
        for (list in byRow.values) for (f in list) {
            val t = numberTokens(f)
            tokensByFrag[f] = t
            allTokens += t
        }
        // Gwiazdki, które nie przylegały bezpośrednio do liczby (np. indeks górny).
        for (s in stars) {
            val target = allTokens
                .filter { tok ->
                    val dx = s.x - tok.x1
                    dx >= -0.3f * tok.h && dx <= 1.2f * tok.h && abs(s.y - tok.baseline) <= 1.0f * tok.h
                }
                .minByOrNull { abs(s.x - it.x1) }
            target?.starred = true
        }

        val complete = anchors.size == COLUMN_ORDER.size
        for (row in rows) {
            val rowFrags = byRow[row.month] ?: continue
            val cells = groupCells(rowFrags)
            for ((index, cell) in cells.withIndex()) {
                val tokens = cell.frags.flatMap { tokensByFrag[it].orEmpty() }
                if (tokens.isEmpty()) continue
                val inside = anchors.values.filter { it.x >= cell.x0 - 1f && it.x <= cell.x1 + 1f }
                when {
                    complete && inside.size >= 2 -> tokens.forEach { tok ->
                        val a = inside.minBy { abs(it.x - tok.cx) }
                        emit(out, year, row.month, tok, a.type)
                    }
                    complete -> {
                        val a = anchors.values.minBy { abs(it.x - cell.cx) }
                        tokens.forEach { emit(out, year, row.month, it, a.type) }
                    }
                    cells.size == COLUMN_ORDER.size -> {
                        tokens.forEach { emit(out, year, row.month, it, COLUMN_ORDER[index]) }
                    }
                    anchors.size >= 4 -> {
                        val a = anchors.values.minBy { abs(it.x - cell.cx) }
                        tokens.forEach { emit(out, year, row.month, it, a.type) }
                    }
                    else -> Unit // wiersz nieczytelny – pomijamy
                }
            }
        }
    }

    private fun groupCells(frags: List<Frag>): List<Cell> {
        val cells = mutableListOf<Cell>()
        for (f in frags.sortedBy { it.x0 }) {
            val hit = cells.firstOrNull { min(it.x1, f.x1) - max(it.x0, f.x0) > 0f }
            if (hit != null) {
                hit.frags += f
                hit.x0 = min(hit.x0, f.x0)
                hit.x1 = max(hit.x1, f.x1)
            } else {
                cells += Cell(f.x0, f.x1).also { it.frags += f }
            }
        }
        // scalenie komórek, które po rozszerzeniu zaczęły się nakładać
        var merged = true
        while (merged) {
            merged = false
            outer@ for (i in cells.indices) for (j in i + 1 until cells.size) {
                val a = cells[i]; val b = cells[j]
                if (min(a.x1, b.x1) - max(a.x0, b.x0) > 0f) {
                    a.frags += b.frags
                    a.x0 = min(a.x0, b.x0); a.x1 = max(a.x1, b.x1)
                    cells.removeAt(j)
                    merged = true
                    break@outer
                }
            }
        }
        return cells.sortedBy { it.x0 }
    }

    internal fun numberTokens(f: Frag): List<NumberToken> {
        val tokens = mutableListOf<NumberToken>()
        var digits = StringBuilder()
        var x0 = 0f; var x1 = 0f; var base = 0f; var h = 0f
        var last: NumberToken? = null
        var lastRight = Float.NEGATIVE_INFINITY

        fun flush() {
            if (digits.isNotEmpty()) {
                val v = digits.toString().toIntOrNull()
                if (v != null && digits.length <= 2) {
                    val t = NumberToken(v, x0, x1, base, h)
                    tokens += t
                    last = t
                }
                digits = StringBuilder()
            }
        }

        for (g in f.glyphs) {
            val c = g.text
            if (c.length == 1 && c[0].isDigit()) {
                if (digits.isNotEmpty() && g.x - lastRight > 0.3f * g.h) flush()
                if (digits.isEmpty()) { x0 = g.x; base = g.y; h = g.h }
                digits.append(c)
                x1 = g.x + g.w
                lastRight = x1
            } else {
                flush()
                if (c == "*") {
                    val t = last
                    if (t != null && g.x - t.x1 <= 0.8f * t.h) t.starred = true
                } else {
                    last = null
                }
            }
        }
        flush()
        return tokens
    }

    private fun emit(out: MutableSet<Pickup>, year: Int, month: Int, tok: NumberToken, type: WasteType) {
        val date = runCatching { LocalDate.of(year, month, tok.value) }.getOrNull() ?: return
        out += Pickup(date, type, tok.starred)
    }

    fun normalize(s: String): String {
        val lower = s.lowercase().replace('ł', 'l')
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    }
}
