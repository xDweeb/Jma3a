package com.xdweb.jma3a.academic.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import com.xdweb.jma3a.academic.data.SettingsRepository

enum class HapticCue {
    SELECT,
    CONFIRM,
    REVEAL,
    OUTCOME,
    REJECT,
}

fun interface HapticDispatcher {
    fun dispatch(view: View, feedbackConstant: Int): Boolean
}

/**
 * Subtle, system-respecting haptic feedback helper using [View.performHapticFeedback].
 */
class GameHaptics(
    private val settingsRepository: SettingsRepository,
    private val sdkVersionProvider: () -> Int = { Build.VERSION.SDK_INT },
    private val dispatcher: HapticDispatcher = HapticDispatcher { view, constant ->
        view.performHapticFeedback(constant)
    },
) {
    fun isHapticsEnabled(): Boolean = settingsRepository.isHapticsEnabled()

    fun perform(view: View?, cue: HapticCue): Boolean {
        if (view == null || !isHapticsEnabled()) return false
        return dispatcher.dispatch(view, feedbackConstantFor(cue, sdkVersionProvider()))
    }

    internal fun feedbackConstantFor(cue: HapticCue, sdkVersion: Int): Int = when (cue) {
        HapticCue.SELECT -> HapticFeedbackConstants.CLOCK_TICK
        HapticCue.CONFIRM -> HapticFeedbackConstants.CONTEXT_CLICK
        HapticCue.REVEAL, HapticCue.OUTCOME ->
            if (sdkVersion >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
        HapticCue.REJECT ->
            if (sdkVersion >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
    }
}
