package com.segrego.odpady.core

/**
 * Generuje „znaki z PDF” imitujące układ tabel z ostroleka.pl:
 * kolumna miesięcy, dwupoziomowy nagłówek, zawijane i wyśrodkowane komórki,
 * legenda i telefon pod tabelą.
 */
object SyntheticPdf {

    data class Options(
        val colWidth: Float = 70f,
        val fontSize: Float = 8f,
        val withHeader: Boolean = true,
        val superscriptStars: Boolean = false,
        val upperCaseMonths: Boolean = false,
        val shuffleColumns: List<Int>? = null // permutacja kolumn (test odczytu nagłówka)
    )

    private val MONTH_LABELS = listOf(
        "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
        "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień"
    )

    private val HEADER_LEAF = listOf(
        "pojemnik czarny",
        "worek szary*",
        "TWORZYWA SZTUCZNE, METALE pojemnik żółty",
        "PAPIER pojemnik niebieski",
        "SZKŁO pojemnik zielony",
        "Odpady kuchenne ulegające biodegradacji",
        "Odpady stanowiące części roślin pochodzących z pielęgnacji terenów zielonych"
    )
    private val HEADER_TOP = listOf(
        "ODPADY KOMUNALNE ZMIESZANE", "POPIÓŁ", "", "", "", "", ""
    )

    fun build(bundled: String, o: Options = Options()): List<Glyph> {
        val rows = bundled.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.contains("=") }
            .map { it.split("|") }
        val fs = o.fontSize
        val cw = 0.5f * fs
        val h = 0.7f * fs
        val lineH = fs * 1.3f
        val out = mutableListOf<Glyph>()
        val order = o.shuffleColumns ?: (0 until 7).toList()

        fun text(s: String, x: Float, baseline: Float) {
            var cx = x
            for (ch in s) {
                val c = ch.toString()
                if (ch == '*' && o.superscriptStars) {
                    out += Glyph(c, cx, baseline - 0.35f * fs, 0.4f * fs, h * 0.6f, 1)
                    cx += 0.4f * fs
                } else {
                    val w = if (ch == ' ') 0.25f * fs else cw
                    out += Glyph(c, cx, baseline, w, h, 1)
                    cx += w
                }
            }
        }

        fun width(s: String) = s.sumOf { (if (it == ' ') 0.25f * fs else cw).toDouble() }.toFloat()

        fun wrap(s: String, maxW: Float): List<String> {
            val words = s.split(" ").filter { it.isNotEmpty() }
            val lines = mutableListOf<String>()
            var cur = ""
            for (w in words) {
                val cand = if (cur.isEmpty()) w else "$cur $w"
                if (width(cand) <= maxW || cur.isEmpty()) cur = cand else { lines += cur; cur = w }
            }
            if (cur.isNotEmpty()) lines += cur
            return lines
        }

        fun centered(s: String, colX: Float, colW: Float, topY: Float): Int {
            val lines = wrap(s, colW - 6f)
            lines.forEachIndexed { i, line ->
                val x = colX + (colW - width(line)) / 2f
                text(line, x, topY + (i + 1) * lineH)
            }
            return lines.size
        }

        val tableLeft = 80f
        val firstColX = tableLeft + 60f
        var y = 60f
        text("Zabudowa Jednorodzinna Rok 2026", 200f, y)
        y += 30f

        if (o.withHeader) {
            text("MIESIĄC", tableLeft + 5f, y + 40f)
            if (o.shuffleColumns == null) {
                centered("ODPADY SELEKTYWNE", firstColX + 2 * o.colWidth, 3 * o.colWidth, y)
                centered("ODPADY BIODEGRADOWALNE", firstColX + 5 * o.colWidth, 2 * o.colWidth, y)
            }
            var maxLeaf = 1
            for (pos in 0 until 7) {
                val src = order[pos]
                val colX = firstColX + pos * o.colWidth
                if (HEADER_TOP[src].isNotEmpty()) centered(HEADER_TOP[src], colX, o.colWidth, y)
                maxLeaf = maxOf(maxLeaf, centered(HEADER_LEAF[src], colX, o.colWidth, y + 3 * lineH))
            }
            y += 3 * lineH + (maxLeaf + 1) * lineH
        }

        for ((mi, cells) in rows.withIndex()) {
            val wrapped = (0 until 7).map { pos ->
                val raw = cells[order[pos] + 1].replace(" ", "").split(",").joinToString(", ")
                wrap(raw, o.colWidth - 6f)
            }
            val nLines = wrapped.maxOf { it.size }
            val rowH = nLines * lineH + 8f
            val label = MONTH_LABELS[mi].let { if (o.upperCaseMonths) it.uppercase() else it }
            text(label, tableLeft + 4f, y + rowH / 2f + h / 2f)
            for (pos in 0 until 7) {
                val colX = firstColX + pos * o.colWidth
                val lines = wrapped[pos]
                val blockTop = y + (rowH - lines.size * lineH) / 2f
                lines.forEachIndexed { li, line ->
                    val x = colX + (o.colWidth - width(line)) / 2f
                    text(line, x, blockTop + (li + 1) * lineH - (lineH - h) / 2f)
                }
            }
            y += rowH
        }

        y += 40f
        text("ODPADY ZMIESZANE (Odpady pozostałe po segregacji)", tableLeft, y)
        text("PAPIER WRZUCAMY: gazety, 12 zeszytów", tableLeft, y + 14f)
        text("Ostrołęckie Przedsiębiorstwo Komunalne tel. 29 69 11 472", tableLeft, y + 28f)
        return out
    }
}
