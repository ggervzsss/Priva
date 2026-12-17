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

@Composable internal fun BoxScope.FeedbackHost(aboveDock: Boolean) {
    val session = vm
    val message = ui.feedback
    val reduced = ui.appearance.reduced
    val accessibility = LocalAccessibilityManager.current
    var shown by remember { mutableStateOf<Confirmation?>(null) }
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        shown = message.confirmation
        delay(accessibility?.calculateRecommendedTimeoutMillis(
            3500L,containsIcons = true,containsText = true,containsControls = false) ?: 3500L)
        if (session.now.feedback === message) session.clearFeedback()
    }
    AnimatedVisibility(visible = message != null,
        modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = edge,vertical = 12.dp).padding(bottom = if (aboveDock) 94.dp else 8.dp),
        enter = if (reduced) EnterTransition.None else fadeIn(tween(140)) + slideInVertically(tween(160)) { it / 4 },
        exit = if (reduced) ExitTransition.None else fadeOut(tween(100))) {
        val text = shown?.text ?: return@AnimatedVisibility
        Snackbar(Modifier.widthIn(max = 440.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            dismiss { session.clearFeedback(); true }
        },shape = RoundedCornerShape(24.dp),containerColor = colors.onSurface,contentColor = colors.surface) {
            Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Check,null,Modifier.size(26.dp).background(colors.primaryContainer,CircleShape)
                    .padding(4.dp),tint = colors.onPrimaryContainer)
                Text(text,style = type.titleSmall)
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

// Persistent, page-wide outcomes need room for recovery steps and backup details.
// Keep dismissal reachable even when the message needs to scroll at large type.
@Composable internal fun StatusBanner(message: String, error: Boolean, dismiss: () -> Unit) {
    val accent = if (error) colors.error else colors.primary
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp,vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        val limit = (maxHeight * .4f).coerceIn(48.dp,320.dp)
        Row(Modifier.widthIn(max = 600.dp).fillMaxWidth().frosted(round)
            .background(accent.copy(alpha = if (error) .075f else .035f),round)
            .padding(start = 14.dp,end = 4.dp),verticalAlignment = Alignment.CenterVertically) {
            Icon(if (error) Icons.Outlined.WarningAmber else Icons.Outlined.Check,null,
                Modifier.size(22.dp),tint = accent)
            Text(message,Modifier.weight(1f).heightIn(max = limit).verticalScroll(rememberScrollState())
                .padding(start = 12.dp,top = 12.dp,bottom = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },style = type.bodyMedium,color = colors.onSurface)
            Action(Icons.Outlined.Close,"Dismiss",colors.onSurfaceVariant,dismiss)
        }
    }
}
