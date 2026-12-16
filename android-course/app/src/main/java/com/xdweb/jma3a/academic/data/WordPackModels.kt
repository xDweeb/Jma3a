package com.xdweb.jma3a.academic.data

/**
 * Thrown when offline word-pack JSON or requested category/locale metadata fails validation.
 */
class ContentValidationException(
    message: String,
    cause: Throwable? = null,
) : IllegalArgumentException(message, cause)

data class LocaleInfo(
    val code: String,
    val label: String,
)

data class WordCategory(
    val id: String,
    val emoji: String,
    val labels: Map<String, String>,
) {
    fun labelFor(locale: String): String =
        labels[locale] ?: throw ContentValidationException("Missing label for category '$id' in locale '$locale'")
}

data class ClassicWordEntry(
    val id: String,
    val categoryId: String,
    val words: Map<String, String>,
) {
    fun wordFor(locale: String): String =
        words[locale] ?: throw ContentValidationException("Missing word for entry '$id' in locale '$locale'")
}

data class UndercoverPairEntry(
    val id: String,
    val categoryId: String,
    val first: Map<String, String>,
    val second: Map<String, String>,
) {
    fun firstWordFor(locale: String): String =
        first[locale] ?: throw ContentValidationException("Missing first pair word for entry '$id' in locale '$locale'")

    fun secondWordFor(locale: String): String =
        second[locale] ?: throw ContentValidationException("Missing second pair word for entry '$id' in locale '$locale'")
}

data class WordPack(
    val schemaVersion: Int,
    val locales: List<LocaleInfo>,
    val allCategory: WordCategory,
    val categories: List<WordCategory>,
    val classicWordsByCategory: Map<String, List<ClassicWordEntry>>,
    val undercoverPairsByCategory: Map<String, List<UndercoverPairEntry>>,
)

/**
 * Word payload returned to the UI/engine adapter for starting a Classic or Undercover round.
 *
 * Property names intentionally align with the game engine contract:
 * - [normalWords]: locale -> civilian/normal word across all supported locales
 * - [undercoverWords]: locale -> undercover word across all supported locales, or null in Classic mode
 * - [categoryId]: concrete category ID from which the entry was drawn
 */
data class RoundWordSelection(
    val normalWords: Map<String, String>,
    val undercoverWords: Map<String, String>?,
    val categoryId: String,
    val entryId: String,
) {
    fun normalWordFor(locale: String): String =
        normalWords[locale] ?: throw ContentValidationException("Unsupported locale '$locale'")

    fun undercoverWordFor(locale: String): String? =
        undercoverWords?.let { words ->
            words[locale] ?: throw ContentValidationException("Unsupported locale '$locale'")
        }
}
