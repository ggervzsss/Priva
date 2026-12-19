package app.priva.vault

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Refresh
import kotlinx.coroutines.delay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.priva.vault.icons.ContentCopy
import kotlin.math.roundToInt

@Composable internal fun GeneratorPage(back: () -> Unit, ask: (ConfirmationDialog) -> Unit) {
    val session = vm
    var options by remember { mutableStateOf(session.generatorOptions()) }
    val (length,groups) = options
    var revision by remember { mutableIntStateOf(0) }
    // Keep the candidate in this screen only. Never put it in saved instance state.
    val candidate = remember(options,revision) { PasswordGenerator.generate(length,groups) }
    val visible = ui.reveal == "generated"
    var copied by remember(options,revision) { mutableStateOf(false) }
    var refreshed by remember(options,revision) { mutableStateOf(revision > 0) }
    LaunchedEffect(copied) { if (copied) { delay(2000); copied = false } }
    LaunchedEffect(refreshed,revision) { if (refreshed) { delay(1600); refreshed = false } }
    fun copy() {
        fun send() { copied = session.copy(candidate) }
        if (session.warned) send()
        else ask(ConfirmationDialog("Before you copy",clipHelp,"Copy","Cancel",accept = ::send))
    }
    fun configure(next: GeneratorOptions, save: Boolean = true) {
        options = next
        revision = 0
        if (save) session.rememberGenerator(next)
    }
    val docked = LocalWindowInfo.current.containerSize.height >= with(LocalDensity.current) { 540.dp.roundToPx() } &&
        LocalDensity.current.fontScale <= 1.5f
    @Composable fun CopyButton() {
        Primary(if (copied) "Copied" else "Copy password",
            if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,::copy)
    }
    Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
        Top("Password generator",back)
        Column(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(edge)) {
            Panel {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp,end = 6.dp,top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (refreshed) "New password ready" else "Generated password",
                        Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        style = type.labelLarge,color = colors.onSurfaceVariant)
                    Reveal("generated password",visible) { session.reveal("generated") }
                    Spacer(Modifier.width(8.dp))
                    Action(Icons.Outlined.Refresh,"Generate another password",colors.primary) {
                        revision++
                    }
                }
                Text(if (visible) candidate else "••••••••••••",
                    Modifier.padding(start = 16.dp,end = 16.dp,bottom = 16.dp).clearAndSetSemantics { password() },
                    style = type.titleLarge.copy(fontFamily = FontFamily.Monospace))
            }
            Heading("Length")
            Column(Modifier.fillMaxWidth().frosted(round).padding(horizontal = 16.dp,vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$length characters",Modifier.weight(1f),style = type.titleMedium,color = colors.onPrimaryContainer)
                    TextButton(onClick = { configure(options.copy(length = length - 1)) },enabled = length > PasswordGenerator.MIN,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Decrease length" },
                        contentPadding = PaddingValues(0.dp)) { Text("−",style = type.headlineSmall) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { configure(options.copy(length = length + 1)) },enabled = length < PasswordGenerator.MAX,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Increase length" },
                        contentPadding = PaddingValues(0.dp)) { Text("+",style = type.headlineSmall) }
                }
                val lengthSlider = remember {
                    SliderState(length.toFloat(),steps = PasswordGenerator.MAX - PasswordGenerator.MIN - 1,
                        trackRange = PasswordGenerator.MIN.toFloat()..PasswordGenerator.MAX.toFloat())
                }
                // The step buttons and drag gesture share the same generator options.
                lengthSlider.value = length.toFloat()
                Slider(state = lengthSlider,onValueChange = {
                    configure(options.copy(length = it.roundToInt()),save = false)
                },onValueChangeFinished = { session.rememberGenerator(options) },
                    modifier = Modifier.semantics { contentDescription = "Password length"; stateDescription = "$length characters" })
            }
            Heading("Character types")
            Panel {
                Alphabet.entries.forEach { group ->
                    val selected = group in groups
                    Toggle(group.title,selected,enabled = !selected || groups.size > 1) {
                        configure(options.copy(groups = if (it) groups + group else groups - group))
                    }
                }
            }
            Gap()
            if (groups.size == 1) {
                Note("Keep at least one type selected. To turn this one off, select another type first.")
                Gap()
            }
            Note("Priva saves your settings but keeps no password history. Copy this password before you leave or change a setting.")
            if (!docked) { Gap(18); CopyButton() }
        }
        if (docked) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth()
                .padding(horizontal = 16.dp,vertical = 10.dp).dockGlass().padding(10.dp)) { CopyButton() }
        }
    }
}
