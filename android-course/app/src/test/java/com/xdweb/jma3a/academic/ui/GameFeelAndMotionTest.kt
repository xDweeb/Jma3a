package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class GameFeelAndMotionTest {

    @Test
    fun cardFlipDefersSecretRevealUntilMidFlipAndCancelsCleanly() {
        val context: Context = RuntimeEnvironment.getApplication()
        val motion = GameMotionController { true }
        val card = View(context)

        var midFlipCalls = 0
        var completeCalls = 0
        motion.flipSecretCard(
            card = card,
            onMidFlip = { midFlipCalls += 1 },
            onComplete = { completeCalls += 1 },
        )

        assertTrue(motion.isRevealAnimating)
        // Before half-flip completes, secret content must NOT have been exposed yet.
        assertEquals(0, midFlipCalls)
        assertEquals(0, completeCalls)

        // Rapid second tap must be ignored while flip is in progress.
        motion.flipSecretCard(card, onMidFlip = { midFlipCalls += 10 }, onComplete = { completeCalls += 10 })
        assertEquals(0, midFlipCalls)

        // Cancel mid-flight (simulating Activity pause/stop): resets card and suppresses callbacks.
        motion.cancelAll()
        assertFalse(motion.isRevealAnimating)
        assertEquals(0f, card.rotationY)
        assertEquals(0, midFlipCalls)
        assertEquals(0, completeCalls)

        // Complete a full flip cleanly.
        motion.flipSecretCard(
            card = card,
            onMidFlip = { midFlipCalls += 1 },
            onComplete = { completeCalls += 1 },
        )
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        assertFalse(motion.isRevealAnimating)
        assertEquals(1, midFlipCalls)
        assertEquals(1, completeCalls)
        assertEquals(0f, card.rotationY)
    }

    @Test
    fun screenEntranceAndReducedMotionBehaveDeterministically() {
        val context: Context = RuntimeEnvironment.getApplication()
        val container = FrameLayout(context)
        val newView = View(context)
        container.addView(newView)

        val animatedMotion = GameMotionController { true }
        animatedMotion.animateScreenEntrance(newView, slideDirection = 1)
        assertTrue(animatedMotion.isTransitioning)
        assertEquals(0f, newView.alpha)

        animatedMotion.cancelAll()
        assertFalse(animatedMotion.isTransitioning)
        assertEquals(1f, newView.alpha)
        assertEquals(0f, newView.translationY)

        // With reduced motion enabled, flips and transitions settle synchronously.
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val reducedMotion = GameMotionController { ctx ->
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }
        assertFalse(reducedMotion.areAnimationsEnabled(context))

        var mid = false
        var done = false
        reducedMotion.flipSecretCard(newView, onMidFlip = { mid = true }, onComplete = { done = true })
        assertTrue(mid)
        assertTrue(done)
        assertFalse(reducedMotion.isRevealAnimating)
    }

    @Test
    fun confettiOverlayRespectsAnimationPreferenceAndStopsOnLifecycleClear() {
        val context: Context = RuntimeEnvironment.getApplication()
        val confetti = ConfettiOverlayView(context)
        assertEquals(View.GONE, confetti.visibility)

        confetti.startBurst(animationsEnabled = false)
        assertEquals(View.GONE, confetti.visibility)

        confetti.startBurst(animationsEnabled = true)
        assertEquals(View.VISIBLE, confetti.visibility)

        confetti.stop()
        assertEquals(View.GONE, confetti.visibility)
    }
}
