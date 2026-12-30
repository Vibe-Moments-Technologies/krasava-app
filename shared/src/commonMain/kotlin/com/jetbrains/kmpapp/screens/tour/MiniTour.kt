package com.jetbrains.kmpapp.screens.tour

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.jetbrains.kmpapp.data.storage.KeyValueStore
import com.jetbrains.kmpapp.screens.components.LocalBackHandlerEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

internal data class TourStep(val target: String, val title: String, val text: String)

internal class MiniTour(val id: String, val title: String, vararg steps: TourStep) {
    val steps = steps.toList()
    fun available(keys: Set<String>) = steps.filter { it.target in keys }
}

internal class TourAnchor {
    val requester = BringIntoViewRequester()
    var bounds by mutableStateOf(Rect.Zero)
    var height = 0
}

internal class TourSession(val tour: MiniTour) {
    val targets = mutableStateMapOf<String, TourAnchor>()
    var step by mutableStateOf<TourStep?>(null)
}

private const val SEEN_TOURS = "krasava_mini_tours"
private class Tours {
    var seen by mutableStateOf<Set<String>?>(null)
    var session by mutableStateOf<TourSession?>(null)
}

private val LocalTours = staticCompositionLocalOf<Tours?> { null }
private val LocalSession = compositionLocalOf<TourSession?> { null }

/** Only the top page can offer a tour. Back-stack parents and unfocused tabs stay dormant. */
@Composable
internal fun PageTour(tour: MiniTour, ready: Boolean = true): Boolean {
    val tours = LocalTours.current ?: return false
    if (!LocalBackHandlerEnabled.current || !ready) return false
    val seen = tours.seen ?: return false
    if (tour.id in seen && tours.session?.tour !== tour) return false
    DisposableEffect(tours, tour) {
        val session = TourSession(tour)
        tours.session = session
        onDispose {
            if (tours.session === session) tours.session = null
        }
    }
    return true
}

/** No layout callbacks or scroll requests on a page whose tour is over. */
internal fun Modifier.tourTarget(key: String) = composed {
    val session = LocalSession.current
    if (session == null || !LocalBackHandlerEnabled.current || session.tour.steps.none { it.target == key }) {
        return@composed this
    }
    val anchor = remember(session, key) { TourAnchor() }
    DisposableEffect(anchor) {
        session.targets[key] = anchor
        onDispose { if (session.targets[key] === anchor) session.targets.remove(key) }
    }
    bringIntoViewRequester(anchor.requester).onGloballyPositioned {
        anchor.height = it.size.height
        anchor.bounds = it.boundsInRoot()
    }
}

@Composable
internal fun MiniTourHost(allowed: Boolean, content: @Composable BoxScope.() -> Unit) {
    val storage = koinInject<KeyValueStore>()
    val tours = remember { Tours() }
    val writer = remember { Dispatchers.Default.limitedParallelism(1) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(storage) {
        tours.seen = withContext(writer) {
            storage.getString(SEEN_TOURS).orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        }
    }

    val session = tours.session
    val ime = session != null && WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var visible by remember(session) { mutableStateOf(false) }
    // Wait for the navigation animation and any higher-priority system dialog.
    LaunchedEffect(session, allowed, ime) {
        if (session != null && allowed && !ime) {
            delay(420)
            visible = true
        }
    }
    val show = session != null && visible && allowed && !ime && session.targets.isNotEmpty()
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalTours provides tours, LocalSession provides session) {
            Box(
                if (show) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize(),
                content = content
            )
        }
        if (show) {
            // Record the choice immediately, even if the app closes halfway through the tour.
            TourOverlay(session) { next ->
                val seen = tours.seen.orEmpty()
                if (session.tour.id !in seen) {
                    val updated = seen + session.tour.id
                    tours.seen = updated
                    scope.launch(writer) { storage.saveString(SEEN_TOURS, updated.joinToString(",")) }
                }
                if (next == null) tours.session = null else session.step = next
            }
        }
    }
}
