package com.xdweb.jma3a.academic.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ProgressBar
import androidx.interpolator.view.animation.FastOutSlowInInterpolator

/**
 * Coordinates lightweight native Android animations, reduced-motion awareness,
 * rapid-tap guards, and lifecycle cancellation.
 */
class GameMotionController(
    private val animationsEnabledProvider: (Context) -> Boolean = ::defaultAnimationsEnabled,
) {
    private val activeAnimators = linkedSetOf<Animator>()
    private var transitionAnimator: Animator? = null
    private var revealAnimator: Animator? = null

    var isTransitioning: Boolean = false
        private set

    var isRevealAnimating: Boolean = false
        private set

    fun areAnimationsEnabled(context: Context): Boolean = animationsEnabledProvider(context)

    /**
     * Animates the newly added screen view into place without keeping an obsolete view at index 0.
     */
    fun animateScreenEntrance(newView: View, slideDirection: Int = 1) {
        cancelScreenTransition()
        if (!areAnimationsEnabled(newView.context)) {
            newView.alpha = 1f
            newView.translationY = 0f
            return
        }
        val slidePx = 12f * newView.resources.displayMetrics.density * slideDirection
        newView.alpha = 0f
        newView.translationY = slidePx
        isTransitioning = true
        val fade = ObjectAnimator.ofFloat(newView, View.ALPHA, 0f, 1f)
        val slide = ObjectAnimator.ofFloat(newView, View.TRANSLATION_Y, slidePx, 0f)
        val set = AnimatorSet().apply {
            duration = DURATION_SCREEN_MS
            interpolator = FastOutSlowInInterpolator()
            playTogether(fade, slide)
            addListener(object : AnimatorListenerAdapter() {
                private var settled = false
                private fun finish() {
                    if (settled) return
                    settled = true
                    newView.alpha = 1f
                    newView.translationY = 0f
                    activeAnimators.remove(this@apply)
                    if (transitionAnimator === this@apply) transitionAnimator = null
                    isTransitioning = false
                }

                override fun onAnimationEnd(animation: Animator) = finish()
                override fun onAnimationCancel(animation: Animator) = finish()
            })
        }
        transitionAnimator = set
        trackAndStart(set)
    }

    fun transitionScreen(
        container: ViewGroup,
        oldView: View?,
        newView: View,
        slideDirection: Int = 1,
    ) {
        cancelScreenTransition()
        if (!areAnimationsEnabled(container.context) || oldView == null) {
            oldView?.let { container.removeView(it) }
            newView.alpha = 1f
            newView.translationY = 0f
            return
        }

        val slidePx = 14f * container.resources.displayMetrics.density * slideDirection
        newView.alpha = 0f
        newView.translationY = slidePx
        isTransitioning = true

        val enterFade = ObjectAnimator.ofFloat(newView, View.ALPHA, 0f, 1f)
        val enterSlide = ObjectAnimator.ofFloat(newView, View.TRANSLATION_Y, slidePx, 0f)
        val exitFade = ObjectAnimator.ofFloat(oldView, View.ALPHA, oldView.alpha, 0f)

        val set = AnimatorSet().apply {
            duration = DURATION_SCREEN_MS
            interpolator = FastOutSlowInInterpolator()
            playTogether(enterFade, enterSlide, exitFade)
            addListener(object : AnimatorListenerAdapter() {
                private var settled = false

                private fun finish() {
                    if (settled) return
                    settled = true
                    container.removeView(oldView)
                    newView.alpha = 1f
                    newView.translationY = 0f
                    activeAnimators.remove(this@apply)
                    if (transitionAnimator === this@apply) transitionAnimator = null
                    isTransitioning = false
                }

                override fun onAnimationEnd(animation: Animator) = finish()
                override fun onAnimationCancel(animation: Animator) = finish()
            })
        }
        transitionAnimator = set
        trackAndStart(set)
    }

    fun flipSecretCard(
        card: View,
        onMidFlip: () -> Unit,
        onComplete: () -> Unit = {},
    ) {
        if (isRevealAnimating) return
        if (!areAnimationsEnabled(card.context)) {
            card.rotationY = 0f
            onMidFlip()
            onComplete()
            return
        }

        isRevealAnimating = true
        card.cameraDistance = 8000f * card.resources.displayMetrics.density
        var cancelled = false
        var midApplied = false

        val firstHalf = ObjectAnimator.ofFloat(card, View.ROTATION_Y, 0f, 90f).apply {
            duration = DURATION_FLIP_HALF_MS
            interpolator = AccelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled && !midApplied) {
                        midApplied = true
                        onMidFlip()
                        card.rotationY = -90f
                    }
                }
            })
        }

        val secondHalf = ObjectAnimator.ofFloat(card, View.ROTATION_Y, -90f, 0f).apply {
            duration = DURATION_FLIP_SECOND_MS
            interpolator = DecelerateInterpolator()
        }

        val flipSet = AnimatorSet().apply {
            playSequentially(firstHalf, secondHalf)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    card.rotationY = 0f
                    isRevealAnimating = false
                    activeAnimators.remove(this@apply)
                    if (revealAnimator === this@apply) revealAnimator = null
                }

                override fun onAnimationEnd(animation: Animator) {
                    card.rotationY = 0f
                    isRevealAnimating = false
                    activeAnimators.remove(this@apply)
                    if (revealAnimator === this@apply) revealAnimator = null
                    if (!cancelled) onComplete()
                }
            })
        }
        revealAnimator = flipSet
        trackAndStart(flipSet)
    }

    fun concealCardTransition(
        card: View,
        onConcealed: () -> Unit,
    ) {
        if (isRevealAnimating) return
        if (!areAnimationsEnabled(card.context)) {
            onConcealed()
            return
        }

        isRevealAnimating = true
        var cancelled = false
        val hideHalf = AnimatorSet().apply {
            duration = DURATION_CONCEAL_HALF_MS
            interpolator = AccelerateInterpolator()
            playTogether(
                ObjectAnimator.ofFloat(card, View.ALPHA, 1f, 0.25f),
                ObjectAnimator.ofFloat(card, View.SCALE_X, 1f, 0.96f),
                ObjectAnimator.ofFloat(card, View.SCALE_Y, 1f, 0.96f),
            )
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) onConcealed()
                }
            })
        }
        val showHalf = AnimatorSet().apply {
            duration = DURATION_CONCEAL_HALF_MS
            interpolator = DecelerateInterpolator()
            playTogether(
                ObjectAnimator.ofFloat(card, View.ALPHA, 0.25f, 1f),
                ObjectAnimator.ofFloat(card, View.SCALE_X, 0.96f, 1f),
                ObjectAnimator.ofFloat(card, View.SCALE_Y, 0.96f, 1f),
            )
        }
        val set = AnimatorSet().apply {
            playSequentially(hideHalf, showHalf)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    card.alpha = 1f
                    card.scaleX = 1f
                    card.scaleY = 1f
                    isRevealAnimating = false
                    activeAnimators.remove(this@apply)
                    if (revealAnimator === this@apply) revealAnimator = null
                }

                override fun onAnimationEnd(animation: Animator) {
                    card.alpha = 1f
                    card.scaleX = 1f
                    card.scaleY = 1f
                    isRevealAnimating = false
                    activeAnimators.remove(this@apply)
                    if (revealAnimator === this@apply) revealAnimator = null
                }
            })
        }
        revealAnimator = set
        trackAndStart(set)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attachPressFeedback(view: View) {
        view.setOnTouchListener { target, event ->
            if (!areAnimationsEnabled(target.context) || !target.isEnabled) {
                return@setOnTouchListener false
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> target.animate()
                    .scaleX(0.97f)
                    .scaleY(0.97f)
                    .setDuration(DURATION_PRESS_DOWN_MS)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> target.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(DURATION_PRESS_UP_MS)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            false
        }
    }

    fun animateSelectionPulse(view: View) {
        if (!areAnimationsEnabled(view.context)) return
        val pulseX = ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, 1.025f, 1f)
        val pulseY = ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, 1.025f, 1f)
        val set = AnimatorSet().apply {
            duration = DURATION_SELECT_MS
            interpolator = FastOutSlowInInterpolator()
            playTogether(pulseX, pulseY)
            addListener(cleanupListener(this))
        }
        trackAndStart(set)
    }

    fun animateProgress(progressBar: ProgressBar, targetProgress: Int) {
        if (!areAnimationsEnabled(progressBar.context)) {
            progressBar.progress = targetProgress
            return
        }
        val anim = ObjectAnimator.ofInt(progressBar, "progress", progressBar.progress, targetProgress).apply {
            duration = DURATION_PROGRESS_MS
            interpolator = FastOutSlowInInterpolator()
            addListener(cleanupListener(this))
        }
        trackAndStart(anim)
    }

    fun animateScorePop(view: View) {
        if (!areAnimationsEnabled(view.context)) return
        val popX = ObjectAnimator.ofFloat(view, View.SCALE_X, 0.90f, 1.06f, 1f)
        val popY = ObjectAnimator.ofFloat(view, View.SCALE_Y, 0.90f, 1.06f, 1f)
        val set = AnimatorSet().apply {
            duration = DURATION_SCORE_MS
            interpolator = OvershootInterpolator(1.2f)
            playTogether(popX, popY)
            addListener(cleanupListener(this))
        }
        trackAndStart(set)
    }

    fun cancelScreenTransition() {
        transitionAnimator?.cancel()
        transitionAnimator = null
        isTransitioning = false
    }

    fun cancelAll() {
        activeAnimators.toList().forEach { it.cancel() }
        activeAnimators.clear()
        transitionAnimator = null
        revealAnimator = null
        isTransitioning = false
        isRevealAnimating = false
    }

    private fun trackAndStart(animator: Animator) {
        activeAnimators.add(animator)
        animator.start()
    }

    private fun cleanupListener(animator: Animator) = object : AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: Animator) {
            activeAnimators.remove(animator)
        }

        override fun onAnimationCancel(animation: Animator) {
            activeAnimators.remove(animator)
        }
    }

    companion object {
        const val DURATION_SCREEN_MS = 200L
        const val DURATION_PRESS_DOWN_MS = 100L
        const val DURATION_PRESS_UP_MS = 130L
        const val DURATION_SELECT_MS = 150L
        const val DURATION_FLIP_HALF_MS = 180L
        const val DURATION_FLIP_SECOND_MS = 200L
        const val DURATION_CONCEAL_HALF_MS = 95L
        const val DURATION_PROGRESS_MS = 220L
        const val DURATION_SCORE_MS = 340L

        fun defaultAnimationsEnabled(context: Context): Boolean {
            if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                return false
            }
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            if (scale <= 0f) return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ValueAnimator.areAnimatorsEnabled()
            } else {
                true
            }
        }
    }
}
