package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.data.SettingsRepository

enum class GameSound(@RawRes val resId: Int, val volume: Float) {
    TAP(R.raw.sfx_tap, 0.55f),
    SELECT(R.raw.sfx_select, 0.60f),
    REVEAL(R.raw.sfx_reveal, 0.72f),
    VOTE(R.raw.sfx_vote, 0.70f),
    VICTORY(R.raw.sfx_victory, 0.80f),
    DEFEAT(R.raw.sfx_defeat, 0.75f),
    TIE(R.raw.sfx_tie, 0.68f),
    MR_WHITE(R.raw.sfx_mr_white, 0.78f),
}

interface SoundBackend {
    fun preload()
    fun play(sound: GameSound): Boolean
    fun release()
}

/**
 * Centralized, lifecycle-safe sound effects controller backed by [SoundPool].
 * Uses `USAGE_GAME` + `CONTENT_TYPE_SONIFICATION` without stealing media audio focus.
 */
class GameSoundManager(
    private val settingsRepository: SettingsRepository,
    private val backend: SoundBackend,
) {
    private var preloaded = false

    constructor(
        context: Context,
        settingsRepository: SettingsRepository,
    ) : this(settingsRepository, AndroidSoundPoolBackend(context.applicationContext))

    fun preload() {
        if (preloaded) return
        preloaded = true
        backend.preload()
    }

    fun isSoundEnabled(): Boolean = settingsRepository.isSoundEffectsEnabled()

    fun play(sound: GameSound): Boolean {
        if (!isSoundEnabled()) return false
        preload()
        return backend.play(sound)
    }

    fun release() {
        preloaded = false
        backend.release()
    }
}

private class AndroidSoundPoolBackend(
    private val appContext: Context,
) : SoundBackend {
    private var soundPool: SoundPool? = null
    private val sampleIds = LinkedHashMap<GameSound, Int>()
    private val loadedSampleIds = HashSet<Int>()
    private var released = false

    override fun preload() {
        if (released || soundPool != null) return
        try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attributes)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) loadedSampleIds.add(sampleId)
            }
            GameSound.entries.forEach { sound ->
                val sampleId = pool.load(appContext, sound.resId, 1)
                if (sampleId != 0) sampleIds[sound] = sampleId
            }
            soundPool = pool
        } catch (_: Throwable) {
            soundPool = null
        }
    }

    override fun play(sound: GameSound): Boolean {
        val pool = soundPool ?: return false
        val sampleId = sampleIds[sound] ?: return false
        if (sampleId !in loadedSampleIds) return false
        return try {
            pool.play(sampleId, sound.volume, sound.volume, 1, 0, 1.0f) != 0
        } catch (_: Throwable) {
            false
        }
    }

    override fun release() {
        released = true
        loadedSampleIds.clear()
        sampleIds.clear()
        try {
            soundPool?.release()
        } catch (_: Throwable) {
        } finally {
            soundPool = null
        }
    }
}
