package com.xdweb.jma3a.academic.data

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream

/**
 * Parses and strictly validates the exported multilingual word-pack JSON.
 */
object WordPackParser {
    const val SUPPORTED_SCHEMA_VERSION = 1
    const val ALL_CATEGORY_ID = "global"
    val REQUIRED_LOCALES: List<String> = listOf("ar", "fr", "en", "it")

    fun parse(inputStream: InputStream): WordPack {
        val raw = try {
            inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (ex: IOException) {
            throw ContentValidationException("Failed to read word-pack stream", ex)
        }
        return parse(raw)
    }

    fun parse(jsonText: String): WordPack {
        if (jsonText.isBlank()) {
            throw ContentValidationException("Word-pack JSON is empty")
        }
        val root = try {
            JSONObject(jsonText)
        } catch (ex: JSONException) {
            throw ContentValidationException("Malformed word-pack JSON", ex)
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            throw ContentValidationException("Unsupported schemaVersion: $schemaVersion")
        }

        val locales = parseLocales(root.optJSONArray("locales"))
        val allCategoryObj = root.optJSONObject("allCategory")
            ?: throw ContentValidationException("Missing 'allCategory' object")
        val allCategory = parseCategoryMeta(allCategoryObj, expectedId = ALL_CATEGORY_ID)

        val categoriesArray = root.optJSONArray("categories")
            ?: throw ContentValidationException("Missing 'categories' array")
        if (categoriesArray.length() == 0) {
            throw ContentValidationException("'categories' array must not be empty")
        }

        val categories = mutableListOf<WordCategory>()
        val classicByCategory = linkedMapOf<String, List<ClassicWordEntry>>()
        val pairsByCategory = linkedMapOf<String, List<UndercoverPairEntry>>()
        val seenCategoryIds = hashSetOf<String>()

        for (i in 0 until categoriesArray.length()) {
            val catObj = categoriesArray.optJSONObject(i)
                ?: throw ContentValidationException("Category at index $i is not a JSON object")
            val category = parseCategoryMeta(catObj)
            if (category.id == ALL_CATEGORY_ID) {
                throw ContentValidationException("Category '$ALL_CATEGORY_ID' must only appear in 'allCategory'")
            }
            if (!seenCategoryIds.add(category.id)) {
                throw ContentValidationException("Duplicate category id '${category.id}'")
            }

            val classicWords = parseClassicWords(category.id, catObj.optJSONArray("classicWords"))
            val undercoverPairs = parseUndercoverPairs(category.id, catObj.optJSONArray("undercoverPairs"))

            categories.add(category)
            classicByCategory[category.id] = classicWords
            pairsByCategory[category.id] = undercoverPairs
        }

        return WordPack(
            schemaVersion = schemaVersion,
            locales = locales,
            allCategory = allCategory,
            categories = categories,
            classicWordsByCategory = classicByCategory,
            undercoverPairsByCategory = pairsByCategory,
        )
    }

    private fun parseLocales(array: JSONArray?): List<LocaleInfo> {
        if (array == null || array.length() != REQUIRED_LOCALES.size) {
            throw ContentValidationException(
                "Expected ${REQUIRED_LOCALES.size} locales (${REQUIRED_LOCALES.joinToString(", ")})",
            )
        }
        val locales = mutableListOf<LocaleInfo>()
        val seenCodes = linkedSetOf<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i)
                ?: throw ContentValidationException("Locale at index $i is not a JSON object")
            val code = requireNonBlankString(item, "code", "locales[$i]")
            val label = requireNonBlankString(item, "label", "locales[$i]")
            if (!REQUIRED_LOCALES.contains(code)) {
                throw ContentValidationException("Unsupported locale code '$code'")
            }
            if (!seenCodes.add(code)) {
                throw ContentValidationException("Duplicate locale code '$code'")
            }
            locales.add(LocaleInfo(code = code, label = label))
        }
        if (seenCodes.size != REQUIRED_LOCALES.size) {
            throw ContentValidationException("Missing required locales")
        }
        return locales
    }

    private fun parseCategoryMeta(obj: JSONObject, expectedId: String? = null): WordCategory {
        val id = requireNonBlankString(obj, "id", "category")
        if (expectedId != null && id != expectedId) {
            throw ContentValidationException("Expected category id '$expectedId' but found '$id'")
        }
        val emoji = requireNonBlankString(obj, "emoji", "category '$id'")
        val labelsObj = obj.optJSONObject("labels")
            ?: throw ContentValidationException("Missing 'labels' object for category '$id'")
        val labels = parseLocaleStringMap(labelsObj, "category '$id' labels")
        return WordCategory(id = id, emoji = emoji, labels = labels)
    }

    private fun parseClassicWords(categoryId: String, array: JSONArray?): List<ClassicWordEntry> {
        if (array == null || array.length() == 0) {
            throw ContentValidationException("Category '$categoryId' has no classicWords")
        }
        val entries = mutableListOf<ClassicWordEntry>()
        val seenIds = hashSetOf<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i)
                ?: throw ContentValidationException("Classic word $categoryId[$i] is not a JSON object")
            val id = requireNonBlankString(item, "id", "$categoryId.classicWords[$i]")
            if (!seenIds.add(id)) {
                throw ContentValidationException("Duplicate classic word id '$id'")
            }
            val wordsObj = item.optJSONObject("words")
                ?: throw ContentValidationException("Missing 'words' map in '$id'")
            val words = parseLocaleStringMap(wordsObj, "classic word '$id'")
            entries.add(ClassicWordEntry(id = id, categoryId = categoryId, words = words))
        }
        return entries
    }

    private fun parseUndercoverPairs(categoryId: String, array: JSONArray?): List<UndercoverPairEntry> {
        if (array == null || array.length() == 0) {
            throw ContentValidationException("Category '$categoryId' has no undercoverPairs")
        }
        val entries = mutableListOf<UndercoverPairEntry>()
        val seenIds = hashSetOf<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i)
                ?: throw ContentValidationException("Undercover pair $categoryId[$i] is not a JSON object")
            val id = requireNonBlankString(item, "id", "$categoryId.undercoverPairs[$i]")
            if (!seenIds.add(id)) {
                throw ContentValidationException("Duplicate undercover pair id '$id'")
            }
            val firstObj = item.optJSONObject("first")
                ?: throw ContentValidationException("Missing 'first' map in '$id'")
            val secondObj = item.optJSONObject("second")
                ?: throw ContentValidationException("Missing 'second' map in '$id'")
            val first = parseLocaleStringMap(firstObj, "undercover pair '$id'.first")
            val second = parseLocaleStringMap(secondObj, "undercover pair '$id'.second")
            for (locale in REQUIRED_LOCALES) {
                if (first.getValue(locale) == second.getValue(locale)) {
                    throw ContentValidationException(
                        "Undercover pair '$id' has identical words in locale '$locale'",
                    )
                }
            }
            entries.add(
                UndercoverPairEntry(
                    id = id,
                    categoryId = categoryId,
                    first = first,
                    second = second,
                ),
            )
        }
        return entries
    }

    private fun parseLocaleStringMap(obj: JSONObject, contextLabel: String): Map<String, String> {
        if (obj.length() != REQUIRED_LOCALES.size) {
            throw ContentValidationException(
                "$contextLabel must define exactly ${REQUIRED_LOCALES.size} locales (${REQUIRED_LOCALES.joinToString(", ")})",
            )
        }
        val result = linkedMapOf<String, String>()
        for (locale in REQUIRED_LOCALES) {
            if (!obj.has(locale) || obj.isNull(locale)) {
                throw ContentValidationException("$contextLabel is missing locale '$locale'")
            }
            val value = obj.opt(locale) as? String
                ?: throw ContentValidationException("$contextLabel locale '$locale' must be a string")
            if (value.isBlank()) {
                throw ContentValidationException("$contextLabel locale '$locale' must not be blank")
            }
            result[locale] = value
        }
        return result
    }

    private fun requireNonBlankString(obj: JSONObject, key: String, contextLabel: String): String {
        if (!obj.has(key) || obj.isNull(key)) {
            throw ContentValidationException("$contextLabel is missing '$key'")
        }
        val value = obj.opt(key) as? String
            ?: throw ContentValidationException("$contextLabel.'$key' must be a string")
        if (value.isBlank()) {
            throw ContentValidationException("$contextLabel.'$key' must not be blank")
        }
        return value
    }
}

/**
 * Loads [WordPack] from Android APK assets using an application [Context] (never holding an Activity).
 */
object WordPackLoader {
    const val DEFAULT_ASSET_PATH = "word_packs.json"

    fun loadFromAssets(
        context: Context,
        assetPath: String = DEFAULT_ASSET_PATH,
    ): WordPack {
        val appContext = context.applicationContext
        val stream = try {
            appContext.assets.open(assetPath)
        } catch (ex: IOException) {
            throw ContentValidationException("Missing word-pack asset '$assetPath'", ex)
        }
        return stream.use { WordPackParser.parse(it) }
    }

    suspend fun loadFromAssetsAsync(
        context: Context,
        assetPath: String = DEFAULT_ASSET_PATH,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): WordPack = withContext(ioDispatcher) {
        loadFromAssets(context, assetPath)
    }
}
