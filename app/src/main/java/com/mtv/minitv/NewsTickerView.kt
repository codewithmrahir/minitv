package com.mtv.minitv

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.ceil

/**
 * Broadcast-style continuous scrolling TV news headline ticker.
 * Glides smoothly right-to-left at a steady speed even for short notices,
 * repeating seamlessly with news-style diamond separators.
 */
class NewsTickerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        textSize = 13f * scaledDensity
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }

    private val separatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF7A2F")
        textSize = 11f * scaledDensity
        typeface = Typeface.DEFAULT_BOLD
    }

    private val edgeFadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var leftFadeShader: LinearGradient? = null
    private var rightFadeShader: LinearGradient? = null
    private val fadeWidthPx = 18f * density
    private val fadeBgColor = Color.parseColor("#180E14")

    private var headlineItems: List<String> = emptyList()
    private val itemGapPx = 42f * density
    private var itemWidths: FloatArray = FloatArray(0)
    private var singleCycleWidth = 0f

    private var scrollOffsetPx = 0f
    private var scrollAnimator: ValueAnimator? = null
    private val speedPxPerSec = 62f * density

    fun setHeadlineText(rawText: String) {
        val parts = rawText
            .split("\n", "|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (parts == headlineItems) {
            if (isShown && scrollAnimator?.isRunning != true) {
                startScrolling()
            }
            return
        }

        headlineItems = parts
        recalculateMetrics()
        scrollOffsetPx = 0f
        stopScrolling()
        if (headlineItems.isNotEmpty() && isShown) {
            startScrolling()
        }
        invalidate()
    }

    private fun recalculateMetrics() {
        if (headlineItems.isEmpty()) {
            itemWidths = FloatArray(0)
            singleCycleWidth = 0f
            return
        }
        val widths = FloatArray(headlineItems.size)
        var total = 0f
        for (i in headlineItems.indices) {
            val w = textPaint.measureText(headlineItems[i])
            widths[i] = w
            total += w + itemGapPx
        }
        itemWidths = widths
        // Ensure a comfortable minimum gap before repeating short notices
        val minCycle = (width.takeIf { it > 0 }?.toFloat() ?: (280f * density)) * 0.72f
        singleCycleWidth = maxOf(total, minCycle)
    }

    private fun startScrolling() {
        if (headlineItems.isEmpty()) return
        if (singleCycleWidth <= 0f) {
            recalculateMetrics()
        }
        if (singleCycleWidth <= 0f) return

        stopScrolling()
        val durationMs = ((singleCycleWidth / speedPxPerSec) * 1000f).toLong().coerceAtLeast(2500L)
        scrollAnimator = ValueAnimator.ofFloat(0f, singleCycleWidth).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                scrollOffsetPx = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stopScrolling() {
        scrollAnimator?.cancel()
        scrollAnimator = null
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0) {
            leftFadeShader = LinearGradient(
                0f, 0f, fadeWidthPx, 0f,
                fadeBgColor, Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            rightFadeShader = LinearGradient(
                w - fadeWidthPx, 0f, w.toFloat(), 0f,
                Color.TRANSPARENT, fadeBgColor,
                Shader.TileMode.CLAMP
            )
            recalculateMetrics()
            if (isShown && headlineItems.isNotEmpty()) {
                startScrolling()
            }
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isShown && headlineItems.isNotEmpty()) {
            startScrolling()
        } else {
            stopScrolling()
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && isShown && headlineItems.isNotEmpty()) {
            startScrolling()
        } else {
            stopScrolling()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (isShown && headlineItems.isNotEmpty()) {
            startScrolling()
        }
    }

    override fun onDetachedFromWindow() {
        stopScrolling()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (headlineItems.isEmpty() || singleCycleWidth <= 0f || width <= 0) return

        val fm = textPaint.fontMetrics
        val baselineY = (height / 2f) - ((fm.ascent + fm.descent) / 2f)

        val cyclesNeeded = ceil((width + singleCycleWidth) / singleCycleWidth).toInt().coerceAtLeast(2)
        var startX = -scrollOffsetPx

        for (cycle in 0 until cyclesNeeded) {
            var cursorX = startX + cycle * singleCycleWidth
            for (i in headlineItems.indices) {
                val text = headlineItems[i]
                val w = itemWidths[i]
                if (cursorX + w >= 0f && cursorX <= width) {
                    canvas.drawText(text, cursorX, baselineY, textPaint)
                }
                cursorX += w + itemGapPx
            }
        }

        // Subtle left & right broadcast fade edges
        leftFadeShader?.let { shader ->
            edgeFadePaint.shader = shader
            canvas.drawRect(0f, 0f, fadeWidthPx, height.toFloat(), edgeFadePaint)
        }
        rightFadeShader?.let { shader ->
            edgeFadePaint.shader = shader
            canvas.drawRect(width - fadeWidthPx, 0f, width.toFloat(), height.toFloat(), edgeFadePaint)
        }
    }
}
