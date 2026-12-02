package com.segrego.odpady.core

/** Kolory pojemników i emoji używane w UI i powiadomieniach. */
val WasteType.argb: Long
    get() = when (this) {
        WasteType.MIXED -> 0xFF2C2C30
        WasteType.ASH -> 0xFF9AA0A6
        WasteType.PLASTIC_METAL -> 0xFFF2B705
        WasteType.PAPER -> 0xFF2F7BF6
        WasteType.GLASS -> 0xFF1FA45B
        WasteType.BIO_KITCHEN -> 0xFF9A5B34
        WasteType.BIO_GREEN -> 0xFF72B83E
        WasteType.CHRISTMAS_TREE -> 0xFF0E7A4B
    }

val WasteType.emoji: String
    get() = when (this) {
        WasteType.MIXED -> "🗑️"
        WasteType.ASH -> "🔥"
        WasteType.PLASTIC_METAL -> "🧴"
        WasteType.PAPER -> "📰"
        WasteType.GLASS -> "🍾"
        WasteType.BIO_KITCHEN -> "🍎"
        WasteType.BIO_GREEN -> "🌿"
        WasteType.CHRISTMAS_TREE -> "🎄"
    }
