package com.xdweb.jma3a.academic.data

import android.content.Context
import com.xdweb.jma3a.academic.setup.GameMode
import kotlin.random.Random

/**
 * Offline read and round-selection API for multilingual Classic and Undercover word packs.
 */
interface WordContentRepository {
    val schemaVersion: Int
    fun getLocales(): List<LocaleInfo>
    fun getAllCategory(): WordCategory
    fun getCategories(): List<WordCategory>
    fun getCategory(categoryId: String): WordCategory
    fun getCategoryLabel(categoryId: String, locale: String): String
    fun getClassicWords(categoryIds: Collection<String> = emptyList()): List<ClassicWordEntry>
    fun getUndercoverPairs(categoryIds: Collection<String> = emptyList()): List<UndercoverPairEntry>
    fun selectClassicWord(
        categoryIds: Collection<String> = emptyList(),
        random: Random = Random.Default,
    ): RoundWordSelection
    fun selectUndercoverPair(
        categoryIds: Collection<String> = emptyList(),
        random: Random = Random.Default,
    ): RoundWordSelection
    fun selectRoundWords(
        mode: GameMode,
        categoryIds: Collection<String> = emptyList(),
        random: Random = Random.Default,
    ): RoundWordSelection
}

/**
 * Pure offline [WordContentRepository] backed by a validated [WordPack].
 * Independent of Android Activity classes for straightforward unit testing and reuse.
 */
class OfflineWordContentRepository(
    private val wordPack: WordPack,
) : WordContentRepository {

    private val categoriesById: Map<String, WordCategory> =
        wordPack.categories.associateBy { it.id }

    private val supportedLocaleCodes: Set<String> =
        wordPack.locales.mapTo(linkedSetOf()) { it.code }

    override val schemaVersion: Int
        get() = wordPack.schemaVersion

    override fun getLocales(): List<LocaleInfo> = wordPack.locales

    override fun getAllCategory(): WordCategory = wordPack.allCategory

    override fun getCategories(): List<WordCategory> = wordPack.categories

    override fun getCategory(categoryId: String): WordCategory {
        if (categoryId == wordPack.allCategory.id) return wordPack.allCategory
        return categoriesById[categoryId]
            ?: throw ContentValidationException("Unknown category id '$categoryId'")
    }

    override fun getCategoryLabel(categoryId: String, locale: String): String {
        validateLocale(locale)
        return getCategory(categoryId).labelFor(locale)
    }

    override fun getClassicWords(categoryIds: Collection<String>): List<ClassicWordEntry> {
        val resolved = resolveCategoryIds(categoryIds)
        return resolved.flatMap { id ->
            wordPack.classicWordsByCategory[id]
                ?: throw ContentValidationException("Missing classic words for category '$id'")
        }
    }

    override fun getUndercoverPairs(categoryIds: Collection<String>): List<UndercoverPairEntry> {
        val resolved = resolveCategoryIds(categoryIds)
        return resolved.flatMap { id ->
            wordPack.undercoverPairsByCategory[id]
                ?: throw ContentValidationException("Missing undercover pairs for category '$id'")
        }
    }

    override fun selectClassicWord(
        categoryIds: Collection<String>,
        random: Random,
    ): RoundWordSelection {
        val resolved = resolveCategoryIds(categoryIds)
        val chosenCategory = resolved[random.nextInt(resolved.size)]
        val entries = wordPack.classicWordsByCategory[chosenCategory].orEmpty()
        if (entries.isEmpty()) {
            throw ContentValidationException("No classic words available for category '$chosenCategory'")
        }
        val entry = entries[random.nextInt(entries.size)]
        return RoundWordSelection(
            normalWords = entry.words,
            undercoverWords = null,
            categoryId = chosenCategory,
            entryId = entry.id,
        )
    }

    override fun selectUndercoverPair(
        categoryIds: Collection<String>,
        random: Random,
    ): RoundWordSelection {
        val resolved = resolveCategoryIds(categoryIds)
        val chosenCategory = resolved[random.nextInt(resolved.size)]
        val entries = wordPack.undercoverPairsByCategory[chosenCategory].orEmpty()
        if (entries.isEmpty()) {
            throw ContentValidationException("No undercover pairs available for category '$chosenCategory'")
        }
        val entry = entries[random.nextInt(entries.size)]
        // Flip normal vs undercover consistently across all locales so translations remain aligned.
        val swapSides = random.nextBoolean()
        return RoundWordSelection(
            normalWords = if (swapSides) entry.second else entry.first,
            undercoverWords = if (swapSides) entry.first else entry.second,
            categoryId = chosenCategory,
            entryId = entry.id,
        )
    }

    override fun selectRoundWords(
        mode: GameMode,
        categoryIds: Collection<String>,
        random: Random,
    ): RoundWordSelection = when (mode) {
        GameMode.CLASSIC -> selectClassicWord(categoryIds, random)
        GameMode.UNDERCOVER -> selectUndercoverPair(categoryIds, random)
    }

    fun validateLocale(locale: String): String {
        if (!supportedLocaleCodes.contains(locale)) {
            throw ContentValidationException("Unsupported locale '$locale'")
        }
        return locale
    }

    private fun resolveCategoryIds(categoryIds: Collection<String>): List<String> {
        if (categoryIds.isEmpty()) {
            return wordPack.categories.map { it.id }
        }
        var includesAll = false
        val distinct = linkedSetOf<String>()
        for (rawId in categoryIds) {
            if (rawId.isBlank()) {
                throw ContentValidationException("Category id must not be blank")
            }
            if (rawId == wordPack.allCategory.id) {
                includesAll = true
            } else {
                if (!categoriesById.containsKey(rawId)) {
                    throw ContentValidationException("Unknown category id '$rawId'")
                }
                distinct.add(rawId)
            }
        }
        return if (includesAll) {
            wordPack.categories.map { it.id }
        } else {
            distinct.toList()
        }
    }

    companion object {
        fun fromAssets(
            context: Context,
            assetPath: String = WordPackLoader.DEFAULT_ASSET_PATH,
        ): OfflineWordContentRepository =
            OfflineWordContentRepository(WordPackLoader.loadFromAssets(context, assetPath))
    }
}
