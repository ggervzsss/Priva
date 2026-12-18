package app.priva.vault

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Only the placeholders change opacity. One layer and clock for the whole list.
@Composable private fun Modifier.pulsing(): Modifier {
    if (ui.appearance.reduced) return this
    val pulse = rememberInfiniteTransition(label = "Loading")
    val opacity by pulse.animateFloat(.55f,1f,
        infiniteRepeatable(tween(850,easing = FastOutSlowInEasing),RepeatMode.Reverse),label = "Pulse")
    return graphicsLayer { alpha = opacity }
}

// The count and lengths never depend on a vault, installed package or match.
@Composable internal fun LoadingRows(label: String, apps: Boolean = false) {
    val tint = colors.outline.copy(alpha = .32f)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
        liveRegion = LiveRegionMode.Polite
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }) {
        Text(label,Modifier.padding(vertical = 16.dp),style = type.titleLarge)
        Column(Modifier.fillMaxWidth().pulsing(),verticalArrangement = Arrangement.spacedBy(if (apps) 0.dp else 12.dp)) {
            repeat(if (apps) 7 else 4) { index ->
                val background = if (apps) Modifier else Modifier.background(colors.surface,round).padding(horizontal = 16.dp)
                Row(background.fillMaxWidth().padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.size(44.dp).background(tint,CircleShape))
                    Column(Modifier.weight(1f)) {
                        Spacer(Modifier.fillMaxWidth(if (index % 2 == 0) .52f else .37f).height(16.dp).background(tint,round))
                        Gap(8)
                        Spacer(Modifier.fillMaxWidth(if (index % 2 == 0) .73f else .61f).height(12.dp).background(tint,round))
                    }
                }
            }
        }
    }
}

@Composable internal fun Working(operation: Operation) {
    if (operation == Operation.Prompt || operation == Operation.BiometricOpen) return
    // Block input immediately, but don't flash a placeholder on a fast write.
    var show by remember(operation) { mutableStateOf(false) }
    LaunchedEffect(operation) { delay(180); show = true }
    if (!show) return
    if (operation == Operation.Open || operation == Operation.Inspect) {
        Box(Modifier.fillMaxSize().vaultCanvas(),contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(edge)) { LoadingRows(operation.label) }
        }
    } else {
        Box(Modifier.fillMaxWidth().padding(12.dp),contentAlignment = Alignment.TopCenter) {
            Text(operation.label,Modifier.frosted(round).padding(horizontal = 20.dp,vertical = 14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },style = type.titleMedium,color = colors.onPrimaryContainer)
        }
    }
}
