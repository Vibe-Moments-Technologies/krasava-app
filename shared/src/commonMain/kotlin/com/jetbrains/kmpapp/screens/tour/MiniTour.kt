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
internal data class TourPreferences(val enabled: Boolean = true, val seen: Set<String> = emptySet()) {
    fun encode() = (if (enabled) seen else seen + DISABLED).joinToString(",")

    companion object {
        private const val DISABLED = "!off"
        fun decode(raw: String?): TourPreferences {
            val ids = raw.orEmpty().split(',').filter { it.isNotBlank() }.toSet()
            return TourPreferences(DISABLED !in ids, ids - DISABLED)
        }
    }
}

internal class Tours(private val save: (String) -> Unit) {
    var preferences by mutableStateOf<TourPreferences?>(null)
    fun update(value: TourPreferences) {
        preferences = value
        save(value.encode())
    }

    var session by mutableStateOf<TourSession?>(null)
}

internal val LocalTours = staticCompositionLocalOf<Tours?> { null }
private val LocalSession = compositionLocalOf<TourSession?> { null }

/** Only the top page can offer a tour. Back-stack parents and unfocused tabs stay dormant. */
@Composable
internal fun PageTour(tour: MiniTour, ready: Boolean = true): Boolean {
    val tours = LocalTours.current ?: return false
    if (!LocalBackHandlerEnabled.current || !ready) return false
    val prefs = tours.preferences ?: return false
    // Resetting or enabling tours takes effect on the next visit, not while editing settings.
    val eligible = remember(tours, tour) { prefs.enabled && tour.id !in prefs.seen }
    if (!eligible || !prefs.enabled || (tour.id in prefs.seen && tours.session?.tour !== tour)) return false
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
    val writer = remember { Dispatchers.Default.limitedParallelism(1) }
    val scope = rememberCoroutineScope()
    val tours = remember(storage) {
        Tours { encoded -> scope.launch(writer) { storage.saveString(SEEN_TOURS, encoded) } }
    }
    LaunchedEffect(storage) {
        tours.preferences = withContext(writer) {
            TourPreferences.decode(storage.getString(SEEN_TOURS))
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
                val prefs = tours.preferences ?: return@TourOverlay
                if (session.tour.id !in prefs.seen) {
                    tours.update(prefs.copy(seen = prefs.seen + session.tour.id))
                }
                if (next == null) tours.session = null else session.step = next
            }
        }
    }
}
