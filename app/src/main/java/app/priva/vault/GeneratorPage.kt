package app.priva.vault

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.priva.vault.icons.Key
import app.priva.vault.icons.ContentCopy
import kotlin.math.roundToInt

@Composable internal fun GeneratorPage(replacing: Boolean, back: () -> Unit, ask: (ConfirmationDialog) -> Unit, use: (String) -> Unit) {
    val session = vm
    var length by remember { mutableIntStateOf(PasswordGenerator.DEFAULT) }
    var groups by remember { mutableStateOf(Alphabet.entries.toSet()) }
    var revision by remember { mutableIntStateOf(0) }
    // Neither the candidate nor the editor draft enters saved instance state.
    val candidate = remember(length,groups,revision) { PasswordGenerator.generate(length,groups) }
    val visible = ui.reveal == "generated"
    val docked = LocalWindowInfo.current.containerSize.height >= with(LocalDensity.current) { 540.dp.roundToPx() } &&
        LocalDensity.current.fontScale <= 1.5f
    @Composable fun Accept() {
        Primary(if (replacing) "Replace in editor" else "Use password",Icons.Outlined.Key) {
            session.hide()
            use(candidate)
        }
    }
    Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
        Top("Generate password",back)
        Column(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(edge)) {
            Panel {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp,end = 6.dp,top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Generated password",Modifier.weight(1f),style = type.labelLarge,color = colors.onSurfaceVariant)
                    Reveal("generated password",visible) { session.reveal("generated") }
                    Spacer(Modifier.width(8.dp))
                    Action(Icons.Outlined.ContentCopy,"Copy generated password",colors.primary) {
                        session.hide()
                        if (session.warned) session.copy(candidate)
                        else ask(ConfirmationDialog("Before you copy",clipHelp,"Copy","Cancel") { session.copy(candidate) })
                    }
                    Spacer(Modifier.width(8.dp))
                    Action(Icons.Outlined.Refresh,"Generate another password",colors.primary) {
                        session.hide()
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
                    TextButton(onClick = { session.hide(); length-- },enabled = length > PasswordGenerator.MIN,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Decrease length" },
                        contentPadding = PaddingValues(0.dp)) { Text("−",style = type.headlineSmall) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { session.hide(); length++ },enabled = length < PasswordGenerator.MAX,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Increase length" },
                        contentPadding = PaddingValues(0.dp)) { Text("+",style = type.headlineSmall) }
                }
                Slider(length.toFloat(),onValueChange = {
                    session.hide()
                    length = it.roundToInt()
                },valueRange = PasswordGenerator.MIN.toFloat()..PasswordGenerator.MAX.toFloat(),
                    steps = PasswordGenerator.MAX - PasswordGenerator.MIN - 1,
                    modifier = Modifier.semantics { contentDescription = "Password length"; stateDescription = "$length characters" })
            }
            Heading("Include")
            Panel {
                Alphabet.entries.forEach { group ->
                    val selected = group in groups
                    Toggle(group.title,selected,enabled = !selected || groups.size > 1) {
                        session.hide()
                        groups = if (it) groups + group else groups - group
                    }
                }
            }
            Gap()
            if (groups.size == 1) {
                Note("Keep at least one character type. A longer password is safer with fewer character types.")
                Gap()
            }
            Note(if (replacing) "This changes your draft only. Update the password on the service before saving in Priva."
                else "Use this password on the service, then save the account in Priva.")
            if (!docked) { Gap(18); Accept() }
        }
        if (docked) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth()
                .padding(horizontal = 16.dp,vertical = 10.dp).dockGlass().padding(10.dp)) { Accept() }
        }
    }
}
