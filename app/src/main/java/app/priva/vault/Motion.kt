package app.priva.vault

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// A short shared-axis shift leaves the glass canvas stationary. Fade the old
// labels out early to avoid superimposing two screens of text.
internal class PageMotion(private val distance: Int, private val reduced: Boolean) {
    fun enter(back: Boolean = false): EnterTransition {
        if (reduced) return EnterTransition.None
        return slideInHorizontally(tween(230,easing = LinearOutSlowInEasing)) {
            if (back) -distance else distance
        } + fadeIn(tween(165,delayMillis = 18,easing = LinearOutSlowInEasing))
    }

    // A replacement has no outgoing layer underneath it. Start fully visible
    // and use a smaller shift so the canvas never flashes through an empty step.
    fun replace(back: Boolean): EnterTransition {
        if (reduced) return EnterTransition.None
        return slideInHorizontally(tween(160,easing = LinearOutSlowInEasing)) {
            (if (back) -distance else distance) / 2
        }
    }

    fun exit(back: Boolean = false): ExitTransition {
        if (reduced) return ExitTransition.None
        return slideOutHorizontally(tween(165)) {
            if (back) distance / 2 else -distance / 2
        } + fadeOut(tween(110))
    }
}

@Composable internal fun pageMotion(): PageMotion {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val distance = with(LocalDensity.current) { 32.dp.roundToPx() } * direction
    val reduced = ui.appearance.reduced
    return remember(distance,reduced) { PageMotion(distance,reduced) }
}

// For steps with a password field, dispose the old step immediately. Keeping
// two native inputs alive during an AnimatedContent exit could retain focus.
@Composable internal fun Step(step: Any?, back: Boolean = false, content: @Composable () -> Unit) {
    val motion = pageMotion()
    val token = remember(step) { Any() }
    val firstToken = remember { token }
    val visible = remember(token) { MutableTransitionState(token === firstToken).apply { targetState = true } }
    key(token) {
        AnimatedVisibility(visibleState = visible,enter = motion.replace(back),exit = ExitTransition.None) { content() }
    }
}
