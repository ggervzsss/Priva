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
                        !exists -> item { Text("Open Priva and create or restore a vault first.") }
                        vault == null -> item {
                            Column(Modifier.fillMaxWidth().dockGlass().padding(16.dp)) { Verify("Unlock") }
                        }
                        login == null && matches.isEmpty() -> item {
                            Text("No matching password",style = type.titleLarge)
                            Gap()
                            Note(if (target.site == null) "Edit a password in Priva and link this app, or sign in to save a new password."
                                else "Edit a password in Priva and add this exact HTTPS website, or sign in to save a new password.")
                        }
                        login != null && matches.isEmpty() -> item {
                            Column(Modifier.fillMaxWidth().dockGlass().padding(16.dp)) {
                                Note("Username")
                                Text(login.user,style = type.titleLarge)
                                Gap(16)
                                Primary("Save in Priva",Icons.Outlined.Key) { choose(null) }
                            }
                        }
                        else -> {
                            item { Note(if (login == null) "Choose an account to fill" else
                                "Check the account before replacing a saved password.") }
                            items(matches,key = { it.id }) { record ->
                                Panel {
                                    Row(Modifier.padding(16.dp),verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        ServiceMark(record.service,44.dp)
                                        Column(Modifier.weight(1f)) {
                                            Text(record.label ?: record.title,style = type.titleMedium)
                                            Note(record.identifier)
                                            if (login != null && record.website != null && record.appPin != null)
                                                Note("Also used for " + (if (target.site == null) record.website else record.appPin.substringBefore('/')))
                                        }
                                    }
                                    Column(Modifier.padding(start = 12.dp,end = 12.dp,bottom = 12.dp)) {
                                        val unchanged = login?.secret == record.password
                                        if (unchanged) { Note("This password is already saved."); Gap() }
                                        Primary(when {
                                            login == null -> "Fill password"
                                            unchanged -> "Done"
                                            else -> "Update password"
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
        Note("Opening Android Settings locks your vault.")
        Heading("Set up a password")
        Text("Edit a password entry. Under Autofill, link an installed app or enter the HTTPS website where you sign in. You can use both.")
        Heading("Use Chrome")
        Text("In Chrome’s Autofill settings, choose Autofill using another service and restart Chrome.")
        Gap(8)
        Note("Priva matches only the exact website you enter. Other subdomains and embedded browsers are blocked.")
        Heading("Fill a password")
        Text("Choose Unlock Priva on a supported form. Verify with biometrics or your vault passphrase, then choose an account.")
        Heading("Save or update")
        Text("When Android offers to save, choose Priva. Check the app or website and username before confirming.")
    }
}
