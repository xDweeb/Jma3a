package com.xdweb.jma3a.academic.ui
import com.xdweb.jma3a.academic.game.WordPayload
import com.xdweb.jma3a.academic.setup.GameMode
class BuildContentProvider : RoundContentProvider {
    override fun categories() = listOf("sample")
    override fun nextWords(mode: GameMode, categories: Set<String>): WordPayload? = WordPayload("sample", mapOf("en" to "Tea", "fr" to "Thé", "it" to "Tè", "ar" to "أتاي"), if (mode == GameMode.UNDERCOVER) mapOf("en" to "Coffee", "fr" to "Café", "it" to "Caffè", "ar" to "قهوة") else null)
}
