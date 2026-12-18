package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.pager.PagerState
import kotlin.math.roundToInt

internal const val DaySnapThreshold = 0.18f
internal val daySnapAnimation = tween<Float>(180, easing = LinearOutSlowInEasing)

// Смещения измеряются в страницах до цели предыдущей анимации.
// Например, при движении вперёд от 0.32 до 0.07 новый свайп прошёл
// четверть экрана, но обычный snap снова выбрал бы ту же цель.
internal fun continuedDayTarget(
    target: Int, atDown: Float, atRelease: Float, pagesPerSecond: Float, count: Int
): Int? {
    if (atDown <= 0f || atDown >= 1f || atRelease < 0f || target >= count - 1) return null
    val moved = atDown - atRelease
    val quickFlick = moved >= 0.04f && pagesPerSecond >= 1f
    if (pagesPerSecond <= -1f || (moved < DaySnapThreshold && !quickFlick)) return null
    return target + 1
}

internal class DayPagerFling(
    private val pager: PagerState,
    private val standard: TargetedFlingBehavior
) : TargetedFlingBehavior {
    private var animatingTo: Int? = null
    private var interrupted: Int? = null
    private var atDown = 0f

    fun onDown() {
        interrupted = animatingTo
        interrupted?.let { atDown = pager.getOffsetDistanceInPages(it) }
    }

    override suspend fun ScrollScope.performFling(
        initialVelocity: Float, onRemainingDistanceUpdated: (Float) -> Unit
    ): Float {
        val width = pager.layoutInfo.pageSize
        val previous = interrupted
        interrupted = null
        val next = if (previous != null && width > 0) continuedDayTarget(
            previous, atDown, pager.getOffsetDistanceInPages(previous), initialVelocity / width, pager.pageCount
        ) else null
        try {
            if (next == null) {
                return with(standard) {
                    performFling(initialVelocity) { remaining ->
                        if (width > 0 && remaining != 0f) {
                            animatingTo = (pager.currentPage +
                                (pager.currentPageOffsetFraction + remaining / width).roundToInt())
                                .coerceIn(0, pager.pageCount - 1)
                        }
                        onRemainingDistanceUpdated(remaining)
                    }
                }
            }
            // Выполняем внутри текущего scroll, чтобы новое касание отменило
            // анимацию штатно, без отложенного перехода после отпускания.
            animatingTo = next
            val distance = pager.getOffsetDistanceInPages(next) * width
            var consumed = 0f
            animate(0f, distance, animationSpec = daySnapAnimation) { value, _ ->
                consumed += scrollBy(value - consumed)
                onRemainingDistanceUpdated(distance - consumed)
            }
            return 0f
        } finally {
            animatingTo = null
        }
    }
}
