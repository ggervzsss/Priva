@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.priva.vault

import androidx.activity.compose.BackHandler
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
@Composable internal fun Detail(item: Record, back: () -> Unit, edit: () -> Unit, backup: () -> Unit, ask: (ConfirmationDialog) -> Unit,
    view: (String) -> Unit, link: () -> Unit) {
    val session = vm
    val reminder = ui.reminder
    val vault = ui.vault!!
    val provider = remember(vault.records,item.providerId) { vault.records.find { it.id == item.providerId } }
    val linked = remember(vault.records,item.id) { vault.dependents(item.id).sortedBy { it.title.lowercase() } }
    var expanded by remember { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    var review by remember { mutableStateOf(false) }
    LaunchedEffect(review) {
        if (review) {
            scroll.scrollToItem(2)
            review = false
        }
    }
    fun copy(text: String) {
        if (session.warned) session.copy(text)
        else ask(ConfirmationDialog("Before you copy",clipHelp,"Copy","Cancel") { session.copy(text) })
    }
    Column(Modifier.fillMaxSize()) {
        Top(if (item.dev) "Developer secret" else "Account",back) {
            Action(if (item.favorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                if (item.favorite) "Remove from favorites" else "Add to favorites",
                if (item.favorite) colors.primary else colors.onSurface) {
                session.save(item.copy(favorite = !item.favorite,updatedAt = utc()),true) {}
            }
            Action(Icons.Outlined.Edit,"Edit",click = edit)
        }
        if (item.dev) {
            BoxWithConstraints {
                Row(Modifier.fillMaxWidth().heightIn(max = maxHeight * .32f).verticalScroll(rememberScrollState())
                    .padding(horizontal = edge,vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Layers,null,tint = colors.onSurfaceVariant)
                    EnvironmentTag(item.environment)
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(),state = scroll,contentPadding = PaddingValues(start = edge,end = edge,top = 14.dp,bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp),verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ServiceMedallion(item.service,76.dp)
                    Column(Modifier.weight(1f)) {
                        Text(item.title,style = type.headlineSmall)
                        if (item.title != item.serviceName) Note(item.serviceName)
                        item.label?.let { Note(it) }
                    }
                }
            }
            if (item.dev) itemsIndexed(item.variables) { index, row ->
                Panel {
                    ValueLine("Variable name",row.name,"Copy name for " + row.name + ", " + item.summary,null,::copy)
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp),color = colors.outlineVariant)
                    ValueLine("Value",row.value,"Copy value for " + row.name + ", " + item.title + ", " + item.summary,
                        "v$index",::copy)
                }
            } else {
                val account = item.title + ", " + item.summary
                if (provider != null) item {
                    Panel {
                        Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ServiceMedallion(provider.service,44.dp)
                            Text("Sign in with " + provider.service.name,style = type.titleMedium)
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp),color = colors.outlineVariant)
                        ReferenceLine(provider.identityName,provider.identifier)
                        TextButton(onClick = { view(provider.id) },modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text("View " + provider.service.name.removeSuffix(" account") + " account",Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null)
                        }
                    }
                }
                if (item.identifier.isNotEmpty()) item {
                    Panel {
                        if (item.signIn == SignIn.Provider) ReferenceLine("Service username",item.identifier)
                        else ValueLine("Email or username",item.identifier,"Copy identifier for $account",null,::copy)
                        if (item.signIn == SignIn.Password) {
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp),color = colors.outlineVariant)
                            ValueLine("Password",item.password,"Copy password for $account","detail",::copy)
                        } else if (item.signIn == SignIn.Identity) {
                            Box(Modifier.padding(start = 16.dp,end = 16.dp,bottom = 12.dp)) { Note("No password saved") }
                        }
                    }
                }
                if (linked.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Used to sign in to",Modifier.weight(1f).semantics { heading() },style = type.titleLarge)
                            Text(linked.size.toString(),color = colors.primary,style = type.titleMedium)
                        }
                    }
                    items(if (expanded) linked else linked.take(5),key = { it.id }) { r ->
                        Panel { AccountLink(r.service,r.title,r.summary.takeIf { r.label != null || r.identifier.isNotEmpty() }) { view(r.id) } }
                    }
                    if (!expanded && linked.size > 5) item {
                        TextButton(onClick = { expanded = true }) { Text("View all ${linked.size} services") }
                    }
                }
                if (item.canProvide && (linked.isNotEmpty() || item.service in Catalog.providers ||
                        item.signIn == SignIn.Identity || item.serviceId == "custom")) item {
                    Alternative(if (linked.isEmpty()) "Link a service" else "Link another service",link)
                }
                item.appPin?.let { pin -> item {
                    Panel { Column(Modifier.padding(16.dp)) {
                        Note("Autofill app")
                        Text(pin.substringBefore('/'),style = type.titleMedium)
                        val context = LocalContext.current
                        val valid by produceState<Boolean?>(null,pin) {
                            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                context.installedPin(pin.substringBefore('/')) == pin
                            }
                        }
                        if (valid == false) Problem("App missing or signature changed. Autofill is blocked.")
                    } }
                } }
                item.website?.let { site -> item { Panel { ReferenceLine("Website",site) } } }
                item.notes?.let { notes -> item {
                    Panel { ReferenceLine("Notes",notes) }
                } }
            }
            if (reminder) item {
                Surface(shape = round,color = colors.primaryContainer) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Keep a backup",style = type.titleMedium)
                        Text("If you lose this phone, you’ll need a backup and its passphrase.",style = type.bodyMedium)
                        FlowRow {
                            TextButton(onClick = { session.dismiss(); backup() }) { Text("Back up now") }
                            TextButton(onClick = session::dismiss) { Text("Dismiss") }
                        }
                    }
                }
            }
            item {
                Gap(18)
                TextButton(onClick = {
                    if (linked.isNotEmpty()) {
                        val count = if (linked.size == 1) "1 service uses" else "${linked.size} services use"
                        ask(ConfirmationDialog("Account still in use",
                            "$count this identity. Edit each linked service in Priva to change its sign-in method first." +
                                if (item.signIn == SignIn.Password) " You can also remove just the password." else "",
                            "Review linked accounts","Cancel") { expanded = true; review = true })
                    } else ask(ConfirmationDialog("Delete “" + item.title + "”?",item.summary +
                        "\n\nThis can’t be undone. Older backups keep their copies.","Delete","Cancel",danger = true) {
                        session.delete(item.id,back)
                    })
                }) {
                    Icon(Icons.Outlined.DeleteOutline,null,tint = colors.error)
                    Spacer(Modifier.width(8.dp))
                    Text(if (item.dev) "Delete group" else "Delete account",color = colors.error)
                }
            }
        }
    }
}

// Descriptive fields never receive a clipboard callback. Linked credentials
// are available from the provider's own account.
@Composable private fun ReferenceLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Note(label)
        Gap(4)
        Text(value,style = type.bodyLarge)
    }
}

@Composable private fun ValueLine(label: String,value: String,description: String,tag: String?,copy: (String) -> Unit) {
    val visible = tag == null || ui.reveal == tag
    val session = vm
    Row(Modifier.fillMaxWidth().padding(start = 16.dp,end = 6.dp,top = 14.dp,bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Note(label)
            Gap(4)
            if (visible) Text(value,style = type.bodyLarge)
            else Text("••••••••",Modifier.clearAndSetSemantics { stateDescription = "Hidden" },style = type.bodyLarge)
        }
        if (tag != null) Reveal(label,visible) { session.reveal(tag) }
        IconButton(onClick = { copy(value) },modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(40.dp).frosted(CircleShape),contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ContentCopy,description,tint = colors.primary)
            }
        }
    }
}
