package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.pager.PagerState
import kotlin.math.roundToInt

internal const val DaySnapThreshold = 0.18f
// Та же критически затухающая пружина, что и у стандартного Pager.
internal val daySnapAnimation = spring<Float>(
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = 1f
)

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
            val motion = AnimationState(initialValue = 0f, initialVelocity = initialVelocity.coerceAtLeast(0f))
            motion.animateTo(distance, animationSpec = daySnapAnimation) {
                // Сильный бросок может пересечь цель раньше окончания пружины.
                consumed += scrollBy(value.coerceAtMost(distance) - consumed)
                onRemainingDistanceUpdated(distance - consumed)
                if (value >= distance) cancelAnimation()
            }
            return 0f
        } finally {
            animatingTo = null
        }
    }
}
