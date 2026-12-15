@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package app.priva.vault

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import app.priva.vault.icons.*

// Keep Add in the activity's secure window. A dialog window would briefly leave
// neither window focused, correctly triggering the external-window privacy cover.
@Composable internal fun AddSheet(state: MutableTransitionState<Boolean>, go: (String) -> Unit) {
    val reduced = ui.appearance.reduced
    val motion = MaterialTheme.motionScheme
    fun close() { state.targetState = false }
    fun select(route: String) {
        if (!state.targetState) return
        close()
        go(route)
    }
    BackHandler(state.targetState || !state.isIdle) { close() }
    AnimatedVisibility(visibleState = state,
        enter = EnterTransition.None, exit = ExitTransition.None) {
        val focus = remember { FocusRequester() }
        val scroll = rememberScrollState()
        val title = "What would you like to save?"
        val fling = with(LocalDensity.current) { 400.dp.toPx() }
        var height by remember { mutableIntStateOf(0) }
        var drag by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        val offset by animateFloatAsState(drag,
            if (dragging || reduced) snap() else motion.fastEffectsSpec(),label = "Sheet drag")
        Box(Modifier.fillMaxSize().onPreviewKeyEvent {
            if (it.key == androidx.compose.ui.input.key.Key.Escape && it.type == KeyEventType.KeyUp) { close(); true } else false
        }) {
            Box(Modifier.matchParentSize().animateEnterExit(
                enter = if (reduced) EnterTransition.None else fadeIn(motion.fastEffectsSpec()),
                exit = if (reduced) ExitTransition.None else fadeOut(motion.fastEffectsSpec()))
                .background(if (dark) Color.Black.copy(.26f) else Ink.copy(.18f))
                .clickable(interactionSource = null,indication = null,onClick = ::close)
                .semantics { contentDescription = "Dismiss" })
            Surface(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Top)).widthIn(max = 580.dp).fillMaxWidth()
                .animateEnterExit(
                    enter = if (reduced) EnterTransition.None else slideInVertically(motion.defaultEffectsSpec()) { it },
                    exit = if (reduced) ExitTransition.None else slideOutVertically(motion.fastEffectsSpec()) { it })
                .onSizeChanged { height = it.height }.graphicsLayer { translationY = offset }
                .draggable(rememberDraggableState { drag = (drag + it).coerceIn(0f,height.toFloat()) },
                    Orientation.Vertical,enabled = state.targetState,onDragStarted = { dragging = true },
                    onDragStopped = { velocity ->
                        dragging = false
                        if (velocity > fling || (velocity > -fling && drag > height * .32f)) close()
                        else drag = 0f
                    })
                .semantics { paneTitle = title; isTraversalGroup = true; dismiss { close(); true } }
                .focusRequester(focus).focusGroup(),
                shape = RoundedCornerShape(topStart = 32.dp,topEnd = 32.dp),color = colors.background) {
                Column(Modifier.modalGlass().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = edge)) {
                    BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
                    // The handle always drags. Let the choices take vertical gestures
                    // only when a small viewport or large type requires scrolling.
                    Column(Modifier.verticalScroll(scroll,enabled = scroll.maxValue > 0)) {
                        Text(title,Modifier.semantics { heading() },style = type.headlineSmall)
                        Gap(16)
                        Panel { Option(Icons.Outlined.Person,"Account","Email, username and password.") { select("new/account") } }
                        Gap(10)
                        Panel { Option(Icons.Outlined.DataObject,"Developer secret","API keys and environment variables.") { select("new/developer") } }
                        Gap(20)
                    }
                }
            }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
