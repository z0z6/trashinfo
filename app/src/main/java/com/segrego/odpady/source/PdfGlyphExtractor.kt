package com.segrego.odpady.source

import com.segrego.odpady.core.Glyph
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlin.math.max

/** Wyciąga z PDF pojedyncze znaki z położeniem (PdfBox-Android). */
object PdfGlyphExtractor {

    fun extract(bytes: ByteArray): List<Glyph> {
        PDDocument.load(bytes).use { doc ->
            val glyphs = ArrayList<Glyph>()
            val stripper = object : PDFTextStripper() {
                override fun processTextPosition(text: TextPosition) {
                    val unicode = text.unicode
                    if (!unicode.isNullOrEmpty()) {
                        glyphs += Glyph(
                            text = unicode,
                            x = text.xDirAdj,
                            y = text.yDirAdj,
                            w = text.widthDirAdj,
                            h = max(text.heightDir, 1f),
                            page = currentPageNo
                        )
                    }
                    super.processTextPosition(text)
                }
            }
            stripper.setSortByPosition(true)
            stripper.setStartPage(1)
            stripper.setEndPage(doc.numberOfPages)
            stripper.getText(doc)
            return glyphs
        }
    }
}
