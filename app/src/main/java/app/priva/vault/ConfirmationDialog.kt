@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package app.priva.vault

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

internal val LocalModalBlocked = compositionLocalOf { false }

// Requests live only in the unlocked navigation tree. Back and outside taps
// cancel the request, even when the secondary button has its own action.
internal class ConfirmationDialog(
    val title: String,
    val body: String,
    val yes: String,
    val no: String,
    val danger: Boolean = false,
    val alternative: (() -> Unit)? = null,
    val accept: () -> Unit
)

// Keep the modal anchored while the keyboard retracts.
internal val modalInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

@Composable internal fun ModalScrim(modifier: Modifier, close: () -> Unit) {
    Box(modifier.background(if (dark) Color.Black.copy(.26f) else Ink.copy(.18f))
        .clickable(interactionSource = null,indication = null,onClick = close)
        .semantics { contentDescription = "Dismiss" })
}

@Composable internal fun ConfirmationHost(
    transition: Transition<Boolean>,
    request: ConfirmationDialog?,
    resolve: (ConfirmationDialog, (() -> Unit)?) -> Unit
) {
    val reduced = ui.appearance.reduced
    transition.AnimatedVisibility(visible = { it },
        enter = if (reduced) EnterTransition.None else fadeIn(tween(130)),
        exit = if (reduced) ExitTransition.None else fadeOut(tween(100))) {
        // Keep the panel mounted through its fade. Only the active request
        // can dispatch an action, and locking disposes this whole host.
        val shown = remember { request } ?: return@AnimatedVisibility
        val focus = remember { FocusRequester() }
        fun close() = resolve(shown,null)
        BackHandler { close() }
        Box(Modifier.fillMaxSize().onPreviewKeyEvent {
            if (it.key == androidx.compose.ui.input.key.Key.Escape && it.type == KeyEventType.KeyUp) {
                close()
                true
            } else false
        },contentAlignment = Alignment.Center) {
            ModalScrim(Modifier.matchParentSize(),::close)
            Surface(Modifier.windowInsetsPadding(modalInsets).padding(24.dp)
                .widthIn(max = 380.dp).fillMaxWidth()
                .animateEnterExit(
                    enter = if (reduced) EnterTransition.None else scaleIn(tween(160),initialScale = .96f),
                    exit = ExitTransition.None)
                .semantics {
                    dialog()
                    paneTitle = shown.title
                    isTraversalGroup = true
                    dismiss { close(); true }
                }.focusRequester(focus).focusGroup(),
                shape = RoundedCornerShape(28.dp),color = colors.surface) {
                Column(Modifier.modalGlass().verticalScroll(rememberScrollState()).padding(24.dp)) {
                    Text(shown.title,Modifier.semantics { heading() },style = type.headlineSmall)
                    Gap(16)
                    Text(shown.body,style = type.bodyLarge,color = colors.onSurfaceVariant)
                    Gap(24)
                    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(8.dp,Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { resolve(shown,shown.alternative) },modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(shown.no)
                        }
                        Button(onClick = { resolve(shown,shown.accept) },shapes = actionShapes(),
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = if (shown.danger) ButtonDefaults.buttonColors(
                                containerColor = colors.error,contentColor = colors.onError)
                            else ButtonDefaults.buttonColors()) { Text(shown.yes) }
                    }
                }
            }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
