package app.priva.vault

import android.content.Intent
import android.content.pm.PackageManager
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
            Option(Icons.Outlined.Key,"Autofill",if (enabled) "Priva is enabled" else "Choose Priva in Android Settings") {
                open(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE)
            }
            if (Build.VERSION.SDK_INT >= 35) {
                HorizontalDivider()
                Option(Icons.Outlined.Shield,"Credential Manager","Manage password providers") {
                    open(Settings.ACTION_CREDENTIAL_PROVIDER)
                }
            }
        }
        Gap()
        Note("Opening Android Settings locks your vault.")
        Heading("Use a saved password")
        Text("Choose Unlock Priva in a supported sign-in form. Verify with biometrics or your vault passphrase, then choose an account.")
        Heading("Match the destination")
        Text("In a password entry, link the installed app or add the exact HTTPS sign-in URL under Website and notes. Priva checks the app’s signing certificate or the website reported by Chrome.")
        Gap()
        Note("If you use Chrome, choose another autofill service in Chrome’s Autofill settings and restart Chrome. Embedded browsers and unverified sites are blocked.")
        Heading("Save or update")
        Text("After signing in, choose Priva when Android offers to save. Unlock and review the destination and username before confirming.")
    }
}

@Composable internal fun AppBinding(pin: String?, bind: (String?) -> Unit) {
    val context = LocalContext.current
    val session = vm
    var expanded by remember { mutableStateOf(false) }
    if (pin != null) {
        Note("Linked app")
        Text(pin.substringBefore('/'),style = type.titleMedium)
        TextButton(onClick = { bind(null) }) { Text("Unlink app") }
    } else if (!expanded) {
        TextButton(onClick = { session.hide(); expanded = true }) {
            Icon(Icons.Outlined.Key,null)
            Spacer(Modifier.width(8.dp))
            Text("Link app for autofill")
        }
    } else {
        val apps by produceState<List<Pair<String,String>>?>(null) {
            value = withContext(Dispatchers.IO) {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                context.packageManager.queryIntentActivities(intent,PackageManager.ResolveInfoFlags.of(0))
                    .distinctBy { it.activityInfo.packageName }
                    .filterNot { it.activityInfo.packageName in setOf(context.packageName,CHROME) }
                    .map { app ->
                        val name = runCatching { app.loadLabel(context.packageManager).toString() }.getOrNull()
                        app.activityInfo.packageName to (name?.takeIf { it.length <= 60 && safeIdentifier(it) } ?: "Android app")
                    }.sortedBy { it.second.lowercase() }
            }
        }
        var query by remember { mutableStateOf("") }
        Note("Choose only an app you trust. Check the package name before saving.")
        Gap()
        Field("Find app or package",query) { query = it }
        Gap()
        val filtered = apps.orEmpty().filter { it.first.contains(query,true) || it.second.contains(query,true) }
        if (apps == null) LinearProgressIndicator()
        else if (filtered.isEmpty()) Note("No installed app matches.")
        else Panel {
            filtered.take(6).forEach { (pkg,name) ->
                Option(Icons.Outlined.Key,name,pkg) {
                    val selected = context.installedPin(pkg)
                    if (selected == null) session.error("Couldn’t verify this app.")
                    else { bind(selected); expanded = false }
                }
            }
        }
        if (filtered.size > 6) Note("Showing 6 of ${filtered.size}. Type more to narrow the list.")
        TextButton(onClick = { expanded = false }) { Text("Cancel linking") }
    }
}
