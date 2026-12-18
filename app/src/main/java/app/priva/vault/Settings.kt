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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable

@Composable fun Settings(back: () -> Unit,go: (String) -> Unit) {
    val session = vm
    Page("Settings",back) {
        Panel {
            Option(Icons.Outlined.Shield,"Security","Unlock methods and automatic locking") { go("security") }
        }
        Gap()
        Panel {
            Option(Icons.Outlined.Key,"Autofill & passwords","Use Priva in apps and on websites") { go("autofill") }
        }
        Gap()
        Panel {
            Option(Icons.Outlined.Backup,"Backup & restore","Export or import an encrypted file") { go("backup") }
        }
        Gap()
        Panel {
            Option(Icons.Outlined.Palette,"Appearance","Theme, account groups and motion") { go("appearance") }
        }
        Gap()
        Panel {
            Option(Icons.Outlined.Info,"About","Offline help, version and licenses") { go("help") }
        }
        Gap(22)
        Alternative("Lock now") { session.lock() }
    }
}
@Composable fun Toggle(name: String, on: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(on,enabled = enabled, role = Role.Switch,onValueChange = change).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(name,Modifier.weight(1f).padding(end = 12.dp))
        Switch(on,null,enabled = enabled)
    }
}
@Composable fun Radios(options: List<String>, selected: Int, choose: (Int) -> Unit) {
    Column(Modifier.selectableGroup()) {
        options.forEachIndexed { index, text ->
            Row(Modifier.fillMaxWidth().selectable(index == selected,role = Role.RadioButton) { choose(index) }
                .heightIn(min = 52.dp).padding(horizontal = 16.dp,vertical = 8.dp),verticalAlignment = Alignment.CenterVertically) {
                RadioButton(index == selected,null)
                Spacer(Modifier.width(12.dp))
                Text(text)
            }
        }
    }
}
@Composable fun Security(back: () -> Unit,go: (String) -> Unit) {
    val session = vm
    val a = ui.appearance
    val activity = LocalActivity.current as MainActivity
    val times = listOf(30,120,300)
    var enrolling by remember { mutableStateOf(false) }
    Step(enrolling,back = !enrolling) {
        if (enrolling) {
            DisposableEffect(session) {
                session.sensitivePage = true
                onDispose { session.sensitivePage = false }
            }
            var phrase by remember { mutableStateOf("") }
            val cancel = { enrolling = false; session.hide(); session.error(null) }
            BackHandler(onBack = cancel)
            Page("Enable biometric unlock",cancel) {
                Text("Confirm your vault passphrase first. Android will then ask for your biometric.")
                Gap(18)
                SecretField("Vault passphrase",phrase,"enroll",ui.issue(ErrorTarget.Passphrase)) {
                    phrase = it
                    if (session.now.errorTarget == ErrorTarget.Passphrase) session.error(null)
                }
                Gap(20)
                Primary("Continue") { session.enableBiometrics(activity,phrase) { enrolling = false } }
            }
        } else Page("Security",back) {
            Panel {
                Option(Icons.Outlined.Key,"Change passphrase") { go("change") }
                if (session.eligible || ui.bioEnabled) Toggle("Biometric unlock",ui.bioEnabled) {
                    if (it) enrolling = true else session.disableBio()
                } else Box(Modifier.padding(16.dp)) { Note("Strong biometrics aren’t available on this device.") }
            }
            Heading("Lock after inactivity")
            Panel {
                Radios(listOf("30 seconds","2 minutes","5 minutes"),times.indexOf(a.seconds)) {
                    session.set(a.copy(seconds = times[it]))
                }
            }
            Gap()
            Note("Time away counts from your last activity in Priva. Until then, anyone using your unlocked phone can return to the vault. Turning off the screen locks it immediately.")
            Heading("Clipboard privacy")
            Text(clipHelp)
            Gap()
            Note("Android clears copied text automatically. Priva can’t guarantee when or erase your keyboard history.")
        }
    }
}
@Composable fun AppearancePage(back: () -> Unit) {
    val session = vm
    val a = ui.appearance
    val modes = listOf("System","Light","Dark")
    Page("Appearance",back) {
        Heading("Theme")
        Panel {
            Radios(modes,modes.indexOf(a.theme)) { session.set(a.copy(theme = modes[it])) }
            Toggle("Use device colors",a.dynamic) { session.set(a.copy(dynamic = it)) }
        }
        Heading("Account organization")
        Panel {
            Radios(listOf("Group by service","Show individual accounts"),if (a.groupAccounts) 0 else 1) {
                session.set(a.copy(groupAccounts = it == 0))
            }
        }
        Gap()
        Note("Two or more accounts for a service form a group. Search and favorites always open individual accounts.")
        Heading("Display")
        Panel {
            Toggle("Solid surfaces",a.solid) { session.set(a.copy(solid = it)) }
            Toggle("Reduce motion",a.reduced) { session.set(a.copy(reduced = it)) }
        }
        Gap()
        Note("Solid surfaces replaces the glass finish with opaque colors.")
    }
}
@Composable fun Help(back: () -> Unit,go: (String) -> Unit) {
    Page("About Priva",back) {
        Seal(72.dp)
        Heading("Priva " + BuildConfig.VERSION_NAME)
        Text("Your vault stays on this device. No account or connection is needed.")
        Heading("Find and copy")
        Text("Search by service, label, username, project, environment or variable name. Star an item to pin it. Check the environment before copying a developer value.")
        Gap()
        Text("Tap the copy icon beside a field to copy it. Tap the eye to show a value and tap it again to hide it. Priva hides it when you leave the screen or switch apps.")
        Gap()
        Note(clipHelp)
        Heading("Generate a password")
        Text("Tap the key on Home or choose Password generator from +. Adjust the length and character types, then copy the password to use anywhere. Priva remembers these settings and keeps no password history.")
        Gap()
        Text("To save it in Priva, copy it first. Then add or edit an account and paste it into the password field.")
        Heading("Linked accounts")
        Text("Choose Provider when saving a service, then select the account you use to sign in. Open that account to see its linked services. Priva records these links offline. To change your actual sign-in, visit the service.")
        Heading("Move to another phone")
        Text("Export a backup, then copy it by cable or USB storage to Downloads on your new phone. Choose Restore backup and enter the backup passphrase. Check your entries before erasing the original device.")
        Heading("What stays private")
        Text("A compromised device, keyboard, accessibility service or external camera can expose unlocked data. File managers may sync exported files. Service marks help identify entries and don’t verify a website or app.")
        Gap(20)
        Panel { Option(Icons.AutoMirrored.Outlined.Article,"Acknowledgments and licenses") { go("licenses") } }
    }
}
@Composable fun Licenses(back: () -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<String?>(null) }
    fun leave() { if (selected == null) back() else selected = null }
    BackHandler(enabled = selected != null) { leave() }
    Step(selected,back = selected == null) {
        Page("Licenses",::leave) {
            val file = selected
            if (file == null) {
                Text("Priva uses Kotlin, AndroidX, Material icons, Jackson Core, Argon2Kt, the Argon2 reference implementation and Manrope. Service names belong to their respective owners.")
                Gap()
                Panel {
                    listOf("Apache" to "Kotlin, AndroidX, Material icons and Jackson Core",
                        "Argon2Kt" to "Argon2Kt", "Argon2" to "Argon2", "Manrope" to "Manrope",
                        "ServiceIcons" to "Service icons · Devicon and Simple Icons").forEach { (name,title) ->
                        Option(Icons.Outlined.Description,title) { selected = name }
                    }
                }
            } else Text(remember(file) { context.assets.open("$file.txt").bufferedReader().use { it.readText() } },style = type.bodyMedium)
        }
    }
}
