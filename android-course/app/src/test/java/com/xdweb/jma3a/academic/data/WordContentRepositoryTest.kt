package com.xdweb.jma3a.academic.data

import android.content.Context
import com.xdweb.jma3a.academic.setup.GameMode
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class WordContentRepositoryTest {

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Test
    fun loadsExportedAssetWithAllCategoriesAndLocales() = runBlocking {
        val repo = OfflineWordContentRepository.fromAssets(context)
        val asyncPack = WordPackLoader.loadFromAssetsAsync(context)

        assertEquals(WordPackParser.SUPPORTED_SCHEMA_VERSION, repo.schemaVersion)
        assertEquals(listOf("ar", "fr", "en", "it"), repo.getLocales().map { it.code })
        assertEquals(18, repo.getCategories().size)
        assertEquals(18, asyncPack.categories.size)
        assertEquals("global", repo.getAllCategory().id)
        assertEquals("كولشي", repo.getCategoryLabel("global", "ar"))
        assertEquals("Food", repo.getCategoryLabel("food", "en"))
        assertEquals("ماكلة", repo.getCategoryLabel("food", "ar"))
        assertEquals("Nourriture", repo.getCategoryLabel("food", "fr"))
        assertEquals("Cibo", repo.getCategoryLabel("food", "it"))

        assertEquals(436, repo.getClassicWords().size)
        assertEquals(360, repo.getUndercoverPairs().size)

        for (category in repo.getCategories()) {
            assertEquals(setOf("ar", "fr", "en", "it"), category.labels.keys)
            val classic = repo.getClassicWords(listOf(category.id))
            val pairs = repo.getUndercoverPairs(listOf(category.id))
            assertTrue("Expected classic words for ${category.id}", classic.isNotEmpty())
            assertTrue("Expected undercover pairs for ${category.id}", pairs.isNotEmpty())
            classic.forEach { entry ->
                assertEquals(setOf("ar", "fr", "en", "it"), entry.words.keys)
                entry.words.values.forEach { word -> assertTrue(word.isNotBlank()) }
            }
            pairs.forEach { pair ->
                assertEquals(setOf("ar", "fr", "en", "it"), pair.first.keys)
                assertEquals(setOf("ar", "fr", "en", "it"), pair.second.keys)
                for (locale in listOf("ar", "fr", "en", "it")) {
                    assertNotEquals(pair.first.getValue(locale), pair.second.getValue(locale))
                }
            }
        }
    }

    @Test
    fun selectsSingleMultipleAndAllCategoriesWithAlignedTranslations() {
        val repo = OfflineWordContentRepository.fromAssets(context)
        val rng = Random(42)

        val classicSingle = repo.selectRoundWords(GameMode.CLASSIC, listOf("food"), rng)
        assertEquals("food", classicSingle.categoryId)
        assertNull(classicSingle.undercoverWords)
        assertEquals(setOf("ar", "fr", "en", "it"), classicSingle.normalWords.keys)
        val matchingClassic = repo.getClassicWords(listOf("food")).first { it.id == classicSingle.entryId }
        assertEquals(matchingClassic.words, classicSingle.normalWords)

        val allowedCategories = setOf("animals", "sport")
        repeat(20) {
            val selection = repo.selectRoundWords(GameMode.UNDERCOVER, allowedCategories, rng)
            assertTrue(allowedCategories.contains(selection.categoryId))
            val undercoverWords = selection.undercoverWords
            assertNotNull(undercoverWords)
            assertEquals(setOf("ar", "fr", "en", "it"), selection.normalWords.keys)
            assertEquals(setOf("ar", "fr", "en", "it"), undercoverWords!!.keys)

            val sourcePair = repo.getUndercoverPairs(listOf(selection.categoryId))
                .first { it.id == selection.entryId }
            val matchesDirect = selection.normalWords == sourcePair.first &&
                undercoverWords == sourcePair.second
            val matchesSwapped = selection.normalWords == sourcePair.second &&
                undercoverWords == sourcePair.first
            assertTrue("Pair translations were misaligned across locales", matchesDirect || matchesSwapped)
        }

        val allClassic = repo.selectClassicWord(emptyList(), rng)
        assertTrue(repo.getCategories().any { it.id == allClassic.categoryId })

        val globalUndercover = repo.selectUndercoverPair(listOf("global"), rng)
        assertTrue(repo.getCategories().any { it.id == globalUndercover.categoryId })
    }

    @Test(expected = ContentValidationException::class)
    fun rejectsUnknownCategorySelection() {
        val repo = OfflineWordContentRepository.fromAssets(context)
        repo.selectClassicWord(listOf("doesNotExist"))
    }

    @Test(expected = ContentValidationException::class)
    fun rejectsUnsupportedLocaleLookup() {
        val repo = OfflineWordContentRepository.fromAssets(context)
        repo.getCategoryLabel("food", "es")
    }

    @Test(expected = ContentValidationException::class)
    fun rejectsMissingAssetFile() {
        WordPackLoader.loadFromAssets(context, "missing_word_packs.json")
    }

    @Test
    fun rejectsMalformedJsonAndInvalidSchemaPayloads() {
        val validJson = context.assets.open(WordPackLoader.DEFAULT_ASSET_PATH)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

        val wrongLocaleList = JSONObject(validJson).apply {
            getJSONArray("locales").getJSONObject(3).put("code", "es")
        }.toString()

        val blankCategoryLabel = JSONObject(validJson).apply {
            getJSONArray("categories").getJSONObject(0)
                .getJSONObject("labels").put("it", "")
        }.toString()

        val identicalPairWords = JSONObject(validJson).apply {
            val firstPair = getJSONArray("categories").getJSONObject(0)
                .getJSONArray("undercoverPairs").getJSONObject(0)
            val arFirst = firstPair.getJSONObject("first").getString("ar")
            firstPair.getJSONObject("second").put("ar", arFirst)
        }.toString()

        val invalidSamples = listOf(
            "",
            "{ not valid json",
            validJson.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99"),
            wrongLocaleList,
            blankCategoryLabel,
            identicalPairWords,
        )

        invalidSamples.forEachIndexed { index, sample ->
            var threw = false
            try {
                WordPackParser.parse(sample)
            } catch (_: ContentValidationException) {
                threw = true
            }
            assertTrue("Expected ContentValidationException for invalid sample #$index", threw)
        }
    }
}
