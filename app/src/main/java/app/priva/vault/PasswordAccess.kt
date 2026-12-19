package app.priva.vault

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.autofill.AutofillManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.priva.vault.icons.*

@Composable internal fun PasswordAccess(request: PasswordRequest, cancel: () -> Unit, choose: (Record?) -> Unit) {
    val exists = ui.exists
    val vault = ui.vault
    val login = request.submitted
    val target = request.target
    val matches = remember(vault,request) { vault?.let {
        target.matches(it,request.allowed,login?.user)
    }.orEmpty() }
    Box(Modifier.fillMaxSize().vaultCanvas()) {
        ScreenFrame {
            Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
                Top(when {
                    vault == null -> "Unlock Priva"
                    login == null -> "Fill password"
                    matches.isEmpty() -> "Save password"
                    else -> "Review password"
                },cancel)
                LazyColumn(Modifier.widthIn(max = 540.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = edge,vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        Seal(80.dp)
                        Gap(18)
                        Text(target.name,style = type.headlineSmall,textAlign = TextAlign.Center)
                        Gap(4)
                        Note(if (target.site == null) "Android app" else "Website in Chrome")
                        Gap()
                    }
                    when {
                        !exists -> item { Text("Open Priva to create a vault or restore a backup first.") }
                        vault == null -> item {
                            Column(Modifier.fillMaxWidth().dockGlass().padding(16.dp)) { Verify("Unlock") }
                        }
                        login == null && matches.isEmpty() -> item {
                            Text("No matching password",style = type.titleLarge)
                            Gap()
                            Note(if (target.site == null) "Edit the account in Priva and link this app under Autofill."
                                else "Edit the account in Priva. In the Website field, enter the exact HTTPS address shown above.")
                        }
                        login != null && matches.isEmpty() -> item {
                            Column(Modifier.fillMaxWidth().dockGlass().padding(16.dp)) {
                                Note("Email or username")
                                Text(login.user,style = type.titleLarge)
                                Gap(16)
                                Primary("Save in Priva",Icons.Outlined.Key) { choose(null) }
                            }
                        }
                        else -> {
                            item { Note(if (login == null) "Choose which account to use." else
                                "Check the account. Updating here changes only the password saved in Priva.") }
                            items(matches,key = { it.id }) { record ->
                                Panel {
                                    Row(Modifier.padding(16.dp),verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        ServiceMark(record.service,44.dp)
                                        Column(Modifier.weight(1f)) {
                                            Text(record.label ?: record.title,style = type.titleMedium)
                                            Note(record.identifier)
                                            if (login != null && record.website != null && record.appPin != null)
                                                Note("Also listed on this account · " + (if (target.site == null) record.website else record.appPin.substringBefore('/')))
                                        }
                                    }
                                    Column(Modifier.padding(start = 12.dp,end = 12.dp,bottom = 12.dp)) {
                                        val unchanged = login?.secret == record.password
                                        if (unchanged) { Note("This password is already saved."); Gap() }
                                        Primary(when {
                                            login == null -> "Fill password"
                                            unchanged -> "Done"
                                            else -> "Update in Priva"
                                        }) { choose(record) }
                                    }
                                }
                            }
                        }
                    }
                    item { Alternative("Cancel",cancel) }
                }
            }
        }
    }
}

@Composable internal fun PasswordSettings(back: () -> Unit) {
    val context = LocalContext.current
    val session = vm
    fun open(action: String) {
        try {
            context.startActivity(Intent(action,Uri.fromParts("package",context.packageName,null)))
            session.lock()
        } catch (_: Exception) {
            session.error("Open Android Settings and search for Passwords or Autofill. Choose Priva as your preferred service.")
        }
    }
    Page("Autofill & passwords",back) {
        val enabled = remember { context.getSystemService(AutofillManager::class.java).hasEnabledAutofillServices() }
        Panel {
            Option(Icons.Outlined.Key,"Autofill",if (enabled) "Priva is enabled" else "Choose Priva for sign-in forms") {
                open(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE)
            }
            if (Build.VERSION.SDK_INT >= 35) {
                HorizontalDivider()
                Option(Icons.Outlined.Shield,"Credential Manager","Choose Priva for Android’s password picker") {
                    open(Settings.ACTION_CREDENTIAL_PROVIDER)
                }
            }
        }
        Gap()
        Note("Opening Android Settings from here locks your vault.")
        Heading("Set up Autofill")
        Text("Edit an account with a saved password. Under Autofill, link an app, enter the HTTPS sign-in address or do both.")
        Heading("Use Chrome")
        Text("In Chrome’s Autofill settings, choose the option to use another service, then restart Chrome.")
        Gap(8)
        Note("Priva can offer the password on any page at that exact HTTPS domain. Other subdomains and browsers inside apps are excluded.")
        Heading("Fill a password")
        Text("On a supported sign-in form, choose Unlock Priva. Each time, verify with biometrics or your vault passphrase and choose an account.")
        Heading("Save or update")
        Text("When Android offers to save a password, choose Priva. Check the app or website and the email or username. Updating a password here only changes your saved copy.")
    }
}
