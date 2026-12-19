@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package app.priva.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.priva.vault.icons.Key
import app.priva.vault.icons.Layers
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

internal val Record.identityName: String
    get() = listOfNotNull(service.name, title.takeIf { it != service.name }, label).joinToString(" · ")

@Composable internal fun AccountLink(service: Service, title: String, subtitle: String? = null, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button,onClick = click).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ServiceMark(service,36.dp)
        Column(Modifier.weight(1f)) {
            Text(title,style = type.titleMedium)
            subtitle?.let { Gap(3); Note(it) }
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null,tint = colors.onSurfaceVariant)
    }
}

@Composable private fun MethodRow(method: SignIn, current: Boolean, expanded: Boolean, click: () -> Unit) {
    val title = when (method) {
        SignIn.Password -> "Password"
        SignIn.Provider -> "Another account"
        SignIn.Identity -> "Email or username only"
    }
    val hint = when (method) {
        SignIn.Password -> "Save the password you use for this service."
        SignIn.Provider -> "Link the account you use, such as Google or GitHub."
        SignIn.Identity -> "Save this account without a password."
    }
    val icon = when (method) {
        SignIn.Password -> Icons.Outlined.Key
        SignIn.Provider -> Icons.Outlined.Layers
        SignIn.Identity -> Icons.Outlined.Person
    }
    val surface = if (current) Modifier.frosted(round).semantics {
        stateDescription = if (expanded) "Expanded" else "Collapsed"
    } else Modifier
    Row(surface.fillMaxWidth().clickable(
        role = Role.Button,
        onClickLabel = if (!current) "Choose $title" else if (expanded) "Close sign-in options" else "Show sign-in options",
        onClick = click
    ).padding(horizontal = 14.dp,vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).background(if (current) colors.primary else colors.surfaceContainer,CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(if (current && expanded) Icons.Outlined.Check else icon,null,
                tint = if (current) colors.onPrimary else colors.primary)
        }
        Column(Modifier.weight(1f)) {
            Text(title,style = type.titleMedium,color = if (current) colors.onPrimaryContainer else colors.onSurface)
            Gap(2)
            Note(hint)
        }
        if (current) {
            val rotation by animateFloatAsState(if (expanded) 180f else 0f,
                if (ui.appearance.reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),label = "Sign-in arrow")
            Icon(Icons.Outlined.KeyboardArrowDown,null,Modifier.graphicsLayer { rotationZ = rotation },tint = colors.primary)
        }
    }
}

@Composable private fun MethodSelector(
    method: SignIn, expanded: Boolean, select: (SignIn) -> Unit
) {
    val session = vm
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val motion = MaterialTheme.motionScheme
    val resize = if (ui.appearance.reduced) Modifier else Modifier.animateContentSize(motion.fastSpatialSpec())
    fun choose(value: SignIn) {
        session.hide()
        focus.clearFocus(force = true)
        keyboard?.hide()
        select(value)
    }
    Panel {
        Column(resize.fillMaxWidth()) {
            MethodRow(method,current = true,expanded = expanded) { choose(method) }
            if (expanded) {
                for (option in SignIn.entries) {
                    if (option == method) continue
                    MethodRow(option,current = false,expanded = true) { choose(option) }
                }
            }
        }
    }
}

@Composable internal fun SignInFields(
    draft: Record, provider: Record?, via: Record?, linkedCount: Int, check: Boolean,
    expanded: Boolean, selectMethod: (SignIn) -> Unit, choose: () -> Unit, update: (Record) -> Unit
) {
    val linked = draft.signIn == SignIn.Provider
    val identity = draft.signIn == SignIn.Identity
    Heading("Sign-in details")
    MethodSelector(draft.signIn,expanded,selectMethod)
    if (linkedCount > 0) {
        Gap(8)
        Note(if (linkedCount == 1) "One linked service uses this account for sign-in."
             else "$linkedCount linked services use this account for sign-in.")
    }
    Gap(14)
    Step(draft.signIn,back = !linked) {
        Column {
            if (linked) {
                Panel {
                    if (provider == null) Option(Icons.Outlined.Person,"Choose an account","Use a saved account or add one",choose)
                    else ProviderLink(provider,via,choose)
                }
                if (check && provider == null) Problem("Choose the account you use to sign in.")
                Gap()
                Note("This link is only in Priva. It won’t change how you sign in to the service.")
                Gap(14)
            }
            Field(if (linked) "Service username (optional)" else "Email or username",draft.identifier,
                issue = if (check && !(linked && draft.identifier.isEmpty()) && !draft.identifier.validText(320))
                    if (linked) "Use up to 320 characters or leave this blank." else emailIssue
                else null) {
                update(draft.copy(identifier = it))
            }
            if (!identity && !linked) {
                Gap(14)
                SecretField("Password",draft.password,"password",
                    if (check) secretIssue(draft.password,password = true) else null,true) {
                    update(draft.copy(password = it))
                }
            }
        }
    }
}

// All new identities stay in the editor until the service and identity are saved together.
@Composable internal fun ProviderPicker(
    records: List<Record>, exclude: String, back: () -> Unit, select: (Record) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf<Service?>(null) }
    val chains = remember(records) { SignInChains(records) }
    val saved = remember(chains,exclude) {
        chains.eligible(exclude).sortedBy { it.identityName.lowercase() }
    }
    var expanded by remember(query) { mutableStateOf(false) }
    val q = query.trim()
    val term = q.lowercase()
    val matches = remember(saved,term) {
        if (term.isEmpty()) saved else {
            val hits = chains.matching(term) { r,q -> q in r.index() }
            saved.filter { it.id in hits }
        }
    }
    val services = remember(saved) {
        (Catalog.providers + saved.map { it.service }).distinctBy { it.name.lowercase() }
    }
    // An exact catalog name or alias can also introduce a new provider.
    // Keep the short provider list for an empty query.
    val visible = remember(services,term) {
        val known = Catalog.all.values.firstOrNull { term.isNotEmpty() && it.named(term) }
        (listOfNotNull(known) + services.filter { term in it.search }).distinctBy { it.name.lowercase() }
    }
    val list = rememberLazyListState()
    LaunchedEffect(query) { list.scrollToItem(0) }
    Step(adding,back = adding == null) {
        val service = adding
        if (service == null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Top("Choose a sign-in account",back)
            LazyColumn(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth(),state = list,
                contentPadding = PaddingValues(edge),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Search(query,"Search accounts or services") { query = it } }
                if (chains.direct(exclude).isNotEmpty()) item {
                    Note("To avoid a sign-in loop, Priva hides accounts that already use this one.")
                }
                if (matches.isNotEmpty()) {
                    item { Heading("Saved accounts") }
                    items(if (expanded) matches else matches.take(5),key = { it.id }) { r ->
                        Panel { ProviderLink(r,chains.byId[r.providerId]) { select(r) } }
                    }
                    if (matches.size > 5 && !expanded) item {
                        TextButton(onClick = { expanded = true }) { Text("Show all ${matches.size} accounts") }
                    }
                }
                item { Heading("Add a sign-in account") }
                if (q.isNotEmpty() && visible.none { it.named(q) }) item {
                    if (q.validText(80)) Panel {
                        Option(Icons.Outlined.Add,"Use “$q”","Custom service") { adding = Catalog.custom(q) }
                    } else Problem("Use up to 80 characters for a custom name.")
                }
                items(visible) { provider ->
                    Panel { AccountLink(provider,provider.name) { adding = provider } }
                }
            }
        } else {
            var email by remember { mutableStateOf("") }
            var label by remember { mutableStateOf("") }
            var check by remember { mutableStateOf(false) }
            fun cancel() { adding = null }
            BackHandler { cancel() }
            val new = remember(service) { Record(serviceId = service.id,serviceName = service.name,
                title = service.name,signIn = SignIn.Identity) }
            val identity = new.copy(identifier = email.trim(),label = label.trim().ifEmpty { null })
            val existing = saved.firstOrNull { it.similar(identity) }
            Page("New sign-in account",::cancel) {
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ServiceMedallion(service,56.dp)
                    Text(service.name,style = type.titleLarge)
                }
                Gap(20)
                Field("Email or username",email,issue = if (check && !identity.identifier.validText(320))
                    emailIssue else null) { email = it }
                Gap(12)
                Field("Account nickname (optional)",label,placeholder = "Personal or Work",issue = if (check && identity.label?.validText(60) == false)
                    "Use up to 60 characters or leave this blank." else null) { label = it }
                Gap(16)
                if (existing != null) {
                    Note("This account is already in Priva. Choose it below.")
                    Gap()
                    Panel { AccountLink(existing.service,existing.identityName,existing.identifier) { select(existing) } }
                } else {
                    Note("Priva saves both accounts when you save the service. You can add a password to this account later.")
                    Gap(20)
                    Primary("Use this account") {
                        check = true
                        if (runCatching { identity.validate() }.isSuccess) select(identity)
                    }
                }
            }
        }
    }
}

// Keep the saved account and the identity it uses visually distinct, even
// when a service has no username of its own.
@Composable internal fun ProviderLink(account: Record, via: Record?, select: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button,onClick = select).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ServiceMark(account.service,36.dp)
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(account.identityName,style = type.titleMedium)
            if (account.identifier.isNotBlank()) Note(account.identifier)
            if (via != null) {
                val name = via.identityName + if (via.label == null && via.identifier.isNotBlank()) " · " + via.identifier else ""
                Text("Via $name",style = type.labelLarge,color = colors.primary)
            }
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null,tint = colors.onSurfaceVariant)
    }
}

@Composable internal fun ThroughButton(account: Record, count: Int, expanded: Boolean, toggle: () -> Unit) {
    val angle by animateFloatAsState(if (expanded) 180f else 0f,
        if (ui.appearance.reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),label = "Indirect services")
    Row(Modifier.fillMaxWidth().frosted(round).semantics {
        stateDescription = if (expanded) "Expanded" else "Collapsed"
    }.clickable(role = Role.Button,onClick = toggle).heightIn(min = 52.dp).padding(horizontal = 16.dp,vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Through " + account.identityName,Modifier.weight(1f),style = type.titleMedium,color = colors.onPrimaryContainer)
        Text(count.toString(),style = type.titleMedium,color = colors.primary)
        Icon(Icons.Outlined.KeyboardArrowDown,null,Modifier.graphicsLayer { rotationZ = angle },tint = colors.primary)
    }
}
