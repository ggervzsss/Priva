package app.priva.vault

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Close
import app.priva.vault.icons.WarningAmber
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Only fixed, non-sensitive strings can enter this channel. Identity gives two
// consecutive saves independent timeouts without queuing stale confirmations.
enum class Confirmation(val text: String) {
    AccountSaved("Account saved"), GroupSaved("Developer secret saved"),
    Updated("Changes saved"), Deleted("Item deleted"),
    Pinned("Added to favorites"), Unpinned("Removed from favorites"),
    BioOn("Biometric unlock enabled"), BioOff("Biometric unlock disabled"),
    Passphrase("Vault passphrase changed")
}
class Feedback(val confirmation: Confirmation)

// Keep all messages inside the secure window. Field and authentication issues
// belong to the form and must never be promoted to page feedback.
internal data class ToastMessage(
    val text: String, val error: Boolean = false, val feedback: Feedback? = null
)

internal val Ui.toast: ToastMessage? get() =
    issue(ErrorTarget.Page)?.let { ToastMessage(it,error = true) }
        ?: feedback?.let { ToastMessage(it.confirmation.text,feedback = it) }
        ?: notice?.let { ToastMessage(it) }

@Composable internal fun BoxScope.FeedbackHost(aboveDock: Boolean) {
    val session = vm
    val message = ui.toast
    val reduced = ui.appearance.reduced
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        val duration = when {
            message.feedback != null -> 3500L
            message.error -> 8000L
            else -> 12000L
        }
        delay(accessibility?.calculateRecommendedTimeoutMillis(duration,containsIcons = true,
            containsText = true,containsControls = message.feedback == null) ?: duration)
        session.dismissToast(message)
    }
    AnimatedVisibility(visible = message != null,modifier = Modifier.align(Alignment.BottomCenter),
        enter = if (reduced) EnterTransition.None else fadeIn(tween(140)) + slideInVertically(tween(160)) { it / 4 },
        exit = if (reduced) ExitTransition.None else fadeOut(tween(100))) {
        // Retain the outgoing text only for the exit animation.
        var last by remember { mutableStateOf(message) }
        if (message != null) SideEffect { last = message }
        val shown = message ?: last ?: return@AnimatedVisibility
        key(shown) {
            ToastCard(shown.text,aboveDock,error = shown.error,close = shown.feedback == null) {
                session.dismissToast(shown)
            }
        }
    }
}

@Composable internal fun ToastCard(
    text: String, aboveDock: Boolean, modifier: Modifier = Modifier, error: Boolean = false,
    progress: Boolean = false, close: Boolean = false, onDismiss: (() -> Unit)? = null
) {
    val symbol = when {
        error -> Icons.Outlined.WarningAmber
        progress -> Icons.Outlined.Lock
        else -> Icons.Outlined.Check
    }
    BoxWithConstraints(modifier.padding(horizontal = 16.dp)
        .padding(bottom = if (aboveDock) 114.dp else 20.dp),contentAlignment = Alignment.Center) {
        val limit = (maxHeight * .4f).coerceIn(56.dp,280.dp)
        Surface(Modifier.widthIn(max = 460.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            if (onDismiss != null) dismiss { onDismiss(); true }
            if (progress) progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        },shape = RoundedCornerShape(24.dp),color = colors.onSurface,
            contentColor = colors.surface,shadowElevation = 5.dp) {
            Row(Modifier.heightIn(min = 56.dp).padding(start = 14.dp,end = if (close) 4.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(symbol,null,Modifier.size(28.dp)
                    .background(if (error) colors.errorContainer else colors.primaryContainer,CircleShape)
                    .padding(5.dp),tint = if (error) colors.onErrorContainer else colors.onPrimaryContainer)
                Spacer(Modifier.width(12.dp))
                Text(text,Modifier.weight(1f,fill = false).heightIn(max = limit)
                    .verticalScroll(rememberScrollState()).padding(vertical = 14.dp),style = type.titleSmall)
                if (close && onDismiss != null) Action(Icons.Outlined.Close,"Dismiss",colors.surface,onDismiss)
            }
        }
    }
}

// Keep the fallback beside the authentication controls until the next attempt.
@Composable internal fun AuthenticationStatus(message: String, warning: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp,vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(if (warning) Icons.Outlined.WarningAmber else Icons.Outlined.Lock,null,
            Modifier.size(20.dp),tint = if (warning) colors.error else colors.primary)
        Text(message,Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = type.bodyMedium,color = colors.onSurface)
    }
}
