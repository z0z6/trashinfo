package com.segrego.odpady.core

import com.segrego.odpady.source.OstrolekaSource
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Sprawdza parser na prawdziwych PDF-ach ze strony miasta (uruchamiany w CI z -Plive).
 * Wyniki zapisuje w app/build/live/ – workflow dołącza je jako artefakt.
 */
class LivePdfTest {

    private fun extract(bytes: ByteArray): List<Glyph> {
        PDDocument.load(bytes).use { doc ->
            val out = ArrayList<Glyph>()
            val stripper = object : PDFTextStripper() {
                override fun processTextPosition(text: TextPosition) {
                    val u = text.unicode
                    if (!u.isNullOrEmpty()) {
                        out += Glyph(u, text.xDirAdj, text.yDirAdj, text.widthDirAdj, maxOf(text.heightDir, 1f), currentPageNo)
                    }
                    super.processTextPosition(text)
                }
            }
            stripper.setSortByPosition(true)
            stripper.getText(doc)
            return out
        }
    }

    @Test
    fun parsesCurrentSchedulesFromOstrolekaPl() {
        Assume.assumeTrue("Ustaw -Plive, aby pobrać prawdziwe PDF-y", System.getenv("LIVE_PDF_TEST") == "1")
        val outDir = File("build/live").apply { mkdirs() }
        val source = OstrolekaSource()
        val year = 2026
        val article = source.findArticle(year)
        assertNotNull("Nie znaleziono artykułu z harmonogramem $year", article)
        article!!
        println("Artykuł: ${article.title} – ${article.url}")
        article.attachments.forEach { println("  ${it.building}: ${it.url}") }
        assertTrue("Oczekiwano 3 załączników", article.attachments.size == 3)

        for (att in article.attachments) {
            val bytes = source.download(att.url)
            File(outDir, "${year}_${att.building}.pdf").writeBytes(bytes)
            val glyphs = extract(bytes)
            println("\n=== ${att.building}: ${glyphs.size} znaków, rok w PDF: ${ScheduleTableParser.detectYear(glyphs)}")
            val parsed = ScheduleTableParser.parse(glyphs, year, att.building)
            val text = BundledFormat.write(parsed)
            File(outDir, "${year}_${att.building}.txt").writeText(text)
            println(text)

            val bundledFile = listOf(
                File("src/main/assets/bundled/${year}_${att.building}.txt"),
                File("app/src/main/assets/bundled/${year}_${att.building}.txt")
            ).firstOrNull { it.exists() }
            if (bundledFile != null) {
                val bundled = BundledFormat.parse(bundledFile.readText()).pickups.toSet()
                val online = parsed.pickups.toSet()
                val missing = bundled - online
                val extra = online - bundled
                println("Porównanie z danymi wbudowanymi: brak ${missing.size}, nadmiar ${extra.size}")
                missing.take(15).forEach { println("  - $it") }
                extra.take(15).forEach { println("  + $it") }
            }
            assertTrue("${att.building}: za mało miesięcy", parsed.monthsCovered().size >= 11)
        }

        // Podgląd: czy jest już harmonogram na kolejny rok?
        val nextYear = LocalDate.now().year + 1
        println("\nHarmonogram na $nextYear: ${source.findArticle(nextYear)?.url ?: "jeszcze nieopublikowany"}")
    }
}
