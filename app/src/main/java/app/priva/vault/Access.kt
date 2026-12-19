@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.priva.vault

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import app.priva.vault.icons.*
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import kotlinx.coroutines.delay

const val phraseHelp = "Use 15–128 characters. Try several unrelated words. Spaces count."
const val clipHelp = "Your keyboard or other apps may keep a copy. Paste only into apps and websites you trust."

@Composable internal fun Seal(size: Dp) {
    Box(Modifier.size(size).raised(CircleShape,6).frosted(CircleShape),contentAlignment = Alignment.Center) {
        Mark(size * .62f)
    }
}

@Composable fun Welcome() {
    val session = vm
    val activity = LocalActivity.current as MainActivity
    var creating by remember { mutableStateOf(false) }
    Step(creating,back = !creating) {
        if (creating) {
            val cancel = { creating = false; session.hide(); session.error(null) }
            BackHandler { cancel() }
            Page("Create vault",cancel) {
                Gap()
                Text("Choose a passphrase",style = type.headlineMedium)
                Gap()
                Text("Your vault stays on this phone. To restore it elsewhere, you’ll need an encrypted backup and its passphrase.")
                Gap(24)
                PairFields("Vault passphrase","Create vault",session::create)
            }
        } else BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 520.dp
            val msg = @Composable {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Seal(134.dp)
                    Gap(16)
                    Text("Priva",style = type.displaySmall)
                    Gap(10)
                    Text("Your offline vault for accounts\nand developer secrets.",style = type.bodyLarge,
                        color = colors.onSurfaceVariant,textAlign = TextAlign.Center)
                }
            }
            val buttons = @Composable {
                Column(Modifier.widthIn(max = 420.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.fillMaxWidth().dockGlass().padding(12.dp)) {
                        Primary("Create vault",Icons.Outlined.Add) { creating = true }
                        Gap()
                        Alternative("Restore backup") { activity.pick() }
                    }
                    Gap(20)
                    Text("Keep your vault passphrase safe.\nPriva can’t reset it.",
                        style = type.bodyMedium,color = colors.onSurfaceVariant,textAlign = TextAlign.Center)
                }
            }
            if (maxWidth >= 700.dp) {
                Row(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f),contentAlignment = Alignment.Center) { msg() }
                    Box(Modifier.weight(1f),contentAlignment = Alignment.Center) { buttons() }
                }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp,vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(1f))
                msg()
                Gap(if (compact) 24 else 56)
                Spacer(Modifier.weight(1f))
                buttons()
            }
        }
    }
}

@Composable fun PairFields(label: String,action: String, submit: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var check by remember { mutableStateOf(false) }
    val session = vm
    SecretField(label,pass,"first",if (check && !pass.phrase()) phraseHelp else null) { pass = it }
    if (!check || pass.phrase()) { Gap(6); Note(phraseHelp) }
    Gap(18)
    SecretField("Confirm passphrase",again,"again",
        if (check && pass != again) "The passphrases don’t match. Enter the same passphrase in both fields." else null) { again = it }
    Gap(24)
    Primary(action) {
        session.hide()
        check = true
        if (pass.phrase() && again == pass) submit(pass)
    }
}
@Composable fun Verify(action: String, after: (() -> Unit)? = null) {
    val session = vm
    var phrase by remember { mutableStateOf("") }
    val activity = requireNotNull(LocalActivity.current)
    var wait by remember { mutableLongStateOf(session.remaining()) }
    LaunchedEffect(ui.busy) {
        do {
            wait = session.remaining()
            delay(500)
        } while (wait > 0)
    }
    val issue = ui.issue(ErrorTarget.Passphrase)
    SecretField("Vault passphrase",phrase,"unlock",issue) {
        phrase = it
        if (issue != null) session.error(null)
    }
    Gap(if (issue == null) 18 else 8)
    if (wait > 0) Note(retryMessage(wait))
    else Primary(action,Icons.Outlined.LockOpen) { session.unlock(phrase,after) }
    val available = ui.bioEnabled && session.eligible
    if (available) {
        Gap()
        Alternative("Use biometrics") { session.biometric(activity,verified = after) }
    }
    val reset = ui.issue(ErrorTarget.BiometricReset)
    val status = reset ?: ui.issue(ErrorTarget.Biometrics)
        ?: if (ui.bioEnabled && !available) "Biometrics are unavailable. Use your vault passphrase." else null
    if (status != null) {
        Gap()
        AuthenticationStatus(status,warning = reset != null)
    }
}
@Composable fun Locked() {
    val session = vm
    var help by remember { mutableStateOf(false) }
    Step(help,back = !help) {
        if (help) {
            BackHandler { help = false }
            Page("Can’t unlock?",{ help = false }) {
                Text("Priva can’t reset your vault passphrase. If you can still unlock with biometrics, export a backup now. You’ll need to verify again.")
                Gap()
                Text("If you have a backup, copy it to Downloads on another phone. Open Priva there, choose Restore backup and enter the backup passphrase. Check your items before clearing this phone.")
                Gap()
                Text("Clearing Priva’s data deletes this vault. Backups won’t include changes made after export.",color = colors.error)
            }
        } else Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 440.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                Seal(104.dp)
                Gap(18)
                Text("Unlock Priva",style = type.headlineMedium)
                if (ui.incoming != null) { Gap(); Note("Unlock this vault before importing the backup.") }
                Gap(28)
                Column(Modifier.fillMaxWidth().dockGlass().padding(16.dp)) { Verify("Unlock") }
                Gap()
                TextButton(onClick = { session.hide(); help = true }) { Text("Can’t unlock?") }
            }
        }
    }
}
@Composable fun ChangePass(back: () -> Unit) {
    val session = vm
    Page("Change passphrase",back) {
        var current by remember { mutableStateOf("") }
        Text("Changing your vault passphrase turns off biometric unlock. Existing backups keep their original passphrases.")
        Gap(18)
        SecretField("Current passphrase",current,"current") { current = it }
        Gap(18)
        PairFields("New vault passphrase","Change passphrase") { session.rotate(current,it,back) }
    }
}
