package com.xdweb.jma3a.academic.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import com.xdweb.jma3a.academic.R
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight native-Canvas confetti burst in Jma3a brand colors.
 * Pre-allocates particles to avoid per-frame allocations during draw.
 */
class ConfettiOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private class Particle {
        var angle = 0f
        var speed = 0f
        var size = 0f
        var color = 0
        var spin = 0f
        var isCircle = false
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val particles = Array(PARTICLE_COUNT) { Particle() }
    private var animator: ValueAnimator? = null
    private var progress = 0f

    init {
        visibility = GONE
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        val palette = intArrayOf(
            ContextCompat.getColor(context, R.color.primary),
            ContextCompat.getColor(context, R.color.secondary),
            ContextCompat.getColor(context, R.color.tertiary),
            ContextCompat.getColor(context, R.color.on_primary),
        )
        val rng = Random(2026)
        val density = resources.displayMetrics.density
        for (i in particles.indices) {
            val p = particles[i]
            p.angle = (-155f + rng.nextFloat() * 130f) * (Math.PI.toFloat() / 180f)
            p.speed = (180f + rng.nextFloat() * 260f) * density
            p.size = (5f + rng.nextFloat() * 5f) * density
            p.color = palette[i % palette.size]
            p.spin = (rng.nextFloat() - 0.5f) * 360f
            p.isCircle = i % 3 == 0
        }
    }

    fun startBurst(animationsEnabled: Boolean = true) {
        stop()
        if (!animationsEnabled) return
        visibility = VISIBLE
        progress = 0f
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                progress = anim.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    visibility = GONE
                    animator = null
                }

                override fun onAnimationCancel(animation: Animator) {
                    visibility = GONE
                    animator = null
                }
            })
            start()
        }
    }

    fun stop() {
        animator?.cancel()
        animator = null
        visibility = GONE
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (visibility != VISIBLE || width == 0 || height == 0) return

        val originX = width * 0.5f
        val originY = height * 0.24f
        val gravity = 280f * resources.displayMetrics.density
        val alpha = ((1f - progress * progress) * 255f).toInt().coerceIn(0, 255)

        for (i in particles.indices) {
            val p = particles[i]
            val t = progress
            val x = originX + cos(p.angle) * p.speed * t
            val y = originY + sin(p.angle) * p.speed * t + 0.5f * gravity * t * t
            paint.color = p.color
            paint.alpha = alpha
            if (p.isCircle) {
                canvas.drawCircle(x, y, p.size * 0.5f, paint)
            } else {
                canvas.save()
                canvas.translate(x, y)
                canvas.rotate(p.spin * t)
                val half = p.size * 0.5f
                canvas.drawRoundRect(-half, -half * 0.55f, half, half * 0.55f, 3f, 3f, paint)
                canvas.restore()
            }
        }
    }

    companion object {
        private const val PARTICLE_COUNT = 36
        const val DURATION_MS = 850L
    }
}
