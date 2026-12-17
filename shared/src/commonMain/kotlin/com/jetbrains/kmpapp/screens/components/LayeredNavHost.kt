package com.jetbrains.kmpapp.screens.components

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.max

// Каждая вкладка владеет своей цепочкой видимых слоёв, в том числе во время Crossfade.
internal class BackLayer(val close: (() -> Unit)? = null) {
    var child by mutableStateOf<BackLayer?>(null)

    fun pop() {
        val next = child
        if (next != null) next.pop() else close?.invoke()
    }
}

internal val LocalBackLayer = compositionLocalOf<BackLayer?> { null }

@Composable
internal fun ServiceBackButton() {
    val layer = LocalBackLayer.current ?: return
    if (layer.close == null) return
    IconButton(onClick = layer::pop) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
    }
}

/**
 * Послойная навигация «родитель под дочерним» вместо AnimatedContent:
 *  - родитель всегда скомпонован ПОД дочерним экраном — при свайпе он
 *    виден сразу, «мёртвой зоны» и однотонной подложки нет;
 *  - анимируется ОДИН слой (graphicsLayer translationX) — на Android
 *    это радикально дешевле, чем две анимируемые композиции
 *    AnimatedContent (меньше «рваности»);
 *  - вперёд — въезд справа с плавным торможением (300 мс), родитель
 *    уезжает с параллаксом на четверть ширины (ripple нажатой карточки
 *    не «обрезается»); назад — продолжение жеста
 *    (350 мс, линейный старт → плавное торможение);
 *  - быстрый короткий флик — сразу назад; медленный малый сдвиг —
 *    отскок; дотянул четверть экрана и отпустил — назад.
 *
 * `screen == null` — корень; иначе сверху дочерний слой, под ним
 * `parentScreen` (или корень). Все кнопки «назад» зову́т один и тот же
 * `back` — выход к родителю через анимацию.
 */
@Composable
fun LayeredNavHost(
    screen: Any?,
    parentScreen: Any?,
    onBackToParent: () -> Unit,
    // Вызывается в момент старта возврата (до анимации): экран, который
    // сейчас закроется. Нужен, чтобы при тапе по новой карточке во время
    // анимации снять именно старый слой, а не только что открытый.
    onBackStarted: (screen: Any?) -> Unit = {},
    // Возврат из другой вкладки с уже открытой подстраницей: показать её
    // сразу, без повторной анимации въезда («настройки сами открываются»).
    initiallyRevealed: Boolean = false,
    // Свайп-назад не для всех экранов: карта управляет жестом сама.
    swipeGestureEnabled: (screen: Any?) -> Boolean = { true },
    modifier: Modifier = Modifier,
    rootContent: @Composable () -> Unit,
    screenContent: @Composable (screen: Any?, back: () -> Unit) -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val widthPx = constraints.maxWidth.toFloat()

        // Живёт и на корне. После первого кадра без въезда показываем только
        // родителя, уже видимого под закрывающимся экраном.
        var revealed by remember { mutableStateOf(if (initiallyRevealed) screen else null) }
        SideEffect { revealed = parentScreen }

        // Корень — без слоёв и параллакса: ранний return, как до
        // перестройки (перестройка «постоянного дерева» ломала корень —
        // параллакс-сдвиг layerX=0 уводил его влево, правая половина
        // экрана уходила в чёрный, репорт владельца).
        if (screen == null) {
            rootContent()
            return@BoxWithConstraints
        }

        var exitVelocity by remember(screen) { mutableStateOf<Float?>(null) }
        val enterOnPlace = remember(screen) { screen == revealed }
        val layerX = remember(screen) {
            mutableFloatStateOf(if (enterOnPlace) 0f else widthPx)
        }

        val parent = LocalBackLayer.current
        val back: (Float) -> Unit = exit@{ initialVelocity ->
            if (exitVelocity != null) return@exit
            exitVelocity = initialVelocity
            onBackStarted(screen)
        }

        val latestBack by rememberUpdatedState(back)
        val layer = remember(screen) { BackLayer { latestBack(0f) } }
        if (parent != null && LocalBackHandlerEnabled.current) {
            DisposableEffect(parent, layer) {
                parent.child = layer
                onDispose { if (parent.child === layer) parent.child = null }
            }
        }

        // Смена страницы отменяет незавершённый возврат, чтобы он не закрыл новую страницу.
        LaunchedEffect(screen, exitVelocity) {
            val velocity = exitVelocity
            if (velocity != null) {
                animate(
                    layerX.floatValue, widthPx, velocity,
                    animationSpec = tween(350, easing = LinearOutSlowInEasing)
                ) { v, _ -> layerX.floatValue = v }
                onBackToParent()
            } else if (!enterOnPlace) {
                // Въезд — с плавным торможением (LinearOutSlowIn): без
                // «вылета» рывком с правого края.
                animate(
                    layerX.floatValue, 0f,
                    animationSpec = tween(300, easing = LinearOutSlowInEasing)
                ) { v, _ -> layerX.floatValue = v }
            }
        }

        // Слой родителя с параллаксом, как в iOS: пока дочерний закрывает
        // экран, родитель уезжает на четверть ширины; по мере раскрытия —
        // доезжает до места. Ripple нажатой карточки уезжает вместе с
        // родителем, а не «обрезается» въезжающим экраном. Одна
        // graphicsLayer-трансформация статичного слоя — дешево для Android.
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -(1f - layerX.floatValue / widthPx) * widthPx * 0.25f
                }
        ) {
            if (parentScreen != null) {
                // back недостижим: родитель полностью закрыт дочерним экраном.
                // Отключаем его PlatformBackHandler, иначе он, будучи добавлен
                // позже дочернего, перехватывает системный «назад» и делает
                // вид, что кнопка не работает.
                CompositionLocalProvider(LocalBackHandlerEnabled provides false) {
                    screenContent(parentScreen) {}
                }
            } else {
                CompositionLocalProvider(LocalBackHandlerEnabled provides false) { rootContent() }
            }
        }

        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = layerX.floatValue.coerceIn(0f, widthPx) }
                .swipeBackLayer(
                    layerX = layerX,
                    widthPx = widthPx,
                    // Жест обязан перезапускаться при смене экрана: узел
                    // pointerInput держит ссылки на состояния старого экрана,
                    // иначе после возврата свайп пишет в мёртвый слой
                    // (баг «после выхода жест не работает»).
                    restartKey = screen,
                    gestureEnabled = layer.child == null && swipeGestureEnabled(screen),
                    isCommitted = { exitVelocity != null },
                    onCommit = { velocity -> back(velocity) }
                )
        ) {
            CompositionLocalProvider(LocalBackLayer provides layer) {
                screenContent(screen, layer::pop)
            }
        }
    }
}

/**
 * Жест сдвига дочернего слоя. Пишет прямо в layerX хоста:
 * палец двигает слой 1:1, коммит — флик по скорости или четверть экрана,
 * иначе отскок на место.
 */
private fun Modifier.swipeBackLayer(
    layerX: androidx.compose.runtime.MutableFloatState,
    widthPx: Float,
    restartKey: Any?,
    gestureEnabled: Boolean,
    isCommitted: () -> Boolean,
    onCommit: (velocityPxPerSec: Float) -> Unit
): Modifier = composed {
    var startedAtEdge by remember { mutableStateOf(false) }
    val velocityTracker = remember { VelocityTracker() }
    val scope = rememberCoroutineScope()
    val flingVelocityPx = with(LocalDensity.current) { 800.dp.toPx() }

    // gestureEnabled в ключе: смена экрана или включенность жеста
    // перезапускают узел (карта жест отключает насовсем).
    pointerInput(restartKey, gestureEnabled) {
        if (!gestureEnabled) return@pointerInput
        detectHorizontalDragGestures(
            onDragStart = { offset ->
                startedAtEdge = offset.x <= 200f
                velocityTracker.resetTracking()
            },
            onHorizontalDrag = { change, dragAmount ->
                if (startedAtEdge && !isCommitted()) {
                    // Экран следует за пальцем до самого отпускания — коммита
                    // «на лету» нет, решение принимается в onDragEnd.
                    layerX.floatValue = (layerX.floatValue + dragAmount).coerceIn(0f, widthPx)
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                }
            },
            onDragEnd = {
                if (startedAtEdge && !isCommitted()) {
                    val vx = velocityTracker.calculateVelocity().x
                    // Назад: быстрый флик ИЛИ дотянул четверть экрана.
                    // Скорость жеста передаётся в анимацию — страница уходит
                    // с той же скоростью, с которой её отпустили (без рывка).
                    val shouldGoBack = vx >= flingVelocityPx || layerX.floatValue >= max(120f, widthPx * 0.25f)
                    if (shouldGoBack) {
                        onCommit(vx)
                    } else {
                        scope.launch {
                            animate(
                                layerX.floatValue, 0f,
                                animationSpec = tween(200)
                            ) { v, _ -> layerX.floatValue = v }
                        }
                    }
                }
                startedAtEdge = false
            },
            onDragCancel = {
                if (startedAtEdge && !isCommitted()) {
                    scope.launch {
                        animate(
                            layerX.floatValue, 0f,
                            animationSpec = tween(200)
                        ) { v, _ -> layerX.floatValue = v }
                    }
                }
                startedAtEdge = false
            }
        )
    }
}
