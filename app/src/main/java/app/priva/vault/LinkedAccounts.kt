@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.priva.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Person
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

@Composable internal fun SignInFields(
    draft: Record, provider: Record?, linkedCount: Int, check: Boolean,
    choose: () -> Unit, update: (Record) -> Unit
) {
    val session = vm
    val linked = draft.signIn == SignIn.Provider
    val identity = draft.signIn == SignIn.Identity
    fun method(value: SignIn) {
        session.hide()
        update(draft.copy(signIn = value))
    }
    if (linkedCount == 0) {
        Heading("How do you sign in?")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(if (identity) "Identity only" else "Password","Provider").forEachIndexed { i,label ->
                SegmentedButton(selected = linked == (i == 1),
                    shape = SegmentedButtonDefaults.itemShape(i,2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = colors.primaryContainer,activeContentColor = colors.onPrimaryContainer,
                        activeBorderColor = colors.primary,inactiveContainerColor = colors.surface,
                        inactiveContentColor = colors.onSurface,inactiveBorderColor = colors.outline),
                    onClick = {
                        if (i == 1 && !linked) method(SignIn.Provider)
                        if (i == 0 && linked) method(SignIn.Password)
                    },modifier = Modifier.heightIn(min = 50.dp),label = { Text(label) })
            }
        }
    } else {
        Heading("Sign-in identity")
        Note("Used by $linkedCount " + if (linkedCount == 1) "service." else "services.")
    }
    Gap(12)
    Step(draft.signIn,back = !linked) {
        Column {
            if (linked) {
                Panel {
                    if (provider == null) Option(Icons.Outlined.Person,"Choose a provider","Google, GitHub or another account",choose)
                    else AccountLink(provider.service,provider.identityName,provider.identifier,choose)
                }
                if (check && provider == null) Problem("Choose the account you sign in with.")
                Gap()
                Note("This only updates your sign-in details in Priva.")
                Gap(14)
            }
            Field(if (linked) "Service username (optional)" else "Email or username",draft.identifier,
                issue = if (check && !(linked && draft.identifier.isEmpty()) && !draft.identifier.validText(320))
                    "Enter an email or username up to 320 characters." else null) {
                update(draft.copy(identifier = it))
            }
            if (!linked) {
                Gap(14)
                if (!identity) SecretField("Password",draft.password,"password",
                    if (check && !draft.password.validSecret()) "Enter 1–16,384 UTF-8 bytes." else null,true) {
                    update(draft.copy(password = it))
                }
                if (identity || draft.service in Catalog.providers || linkedCount > 0 || draft.serviceId == "custom") {
                    TextButton(onClick = { method(if (identity) SignIn.Password else SignIn.Identity) }) {
                        Text(if (identity) "Add password" else "Save identity without a password")
                    }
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
    val saved = remember(records,exclude) {
        records.filter { it.id != exclude && it.canProvide }.sortedBy { it.identityName.lowercase() }
    }
    var expanded by remember(query) { mutableStateOf(false) }
    val q = query.trim()
    val term = q.lowercase()
    val matches = remember(saved,term) { saved.filter { term in it.index() } }
    val services = remember(saved) {
        (Catalog.providers + saved.map { it.service }).distinctBy { it.name.lowercase() }
    }
    val visible = services.filter { term in it.search }
    val list = rememberLazyListState()
    LaunchedEffect(query) { list.scrollToItem(0) }
    Step(adding,back = adding == null) {
        val service = adding
        if (service == null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Top("Sign-in provider",back)
            LazyColumn(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth(),state = list,
                contentPadding = PaddingValues(edge),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Search(query,"Search accounts or providers") { query = it } }
                if (matches.isNotEmpty()) {
                    item { Heading("Saved accounts") }
                    items(if (expanded) matches else matches.take(5),key = { it.id }) { r ->
                        Panel { AccountLink(r.service,r.identityName,r.identifier) { select(r) } }
                    }
                    if (matches.size > 5 && !expanded) item {
                        TextButton(onClick = { expanded = true }) { Text("Show all ${matches.size} accounts") }
                    }
                }
                item { Heading("Add an identity") }
                if (q.isNotEmpty() && services.none { it.name.equals(q,true) }) item {
                    if (q.validText(80)) Panel {
                        Option(Icons.Outlined.Add,"Use “$q”","Custom provider") { adding = Catalog.custom(q) }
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
            Page("New identity",::cancel) {
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ServiceMedallion(service,56.dp)
                    Text(service.name,style = type.titleLarge)
                }
                Gap(20)
                Field("Email or username",email,issue = if (check && !identity.identifier.validText(320))
                    "Enter an email or username up to 320 characters." else null) { email = it }
                Gap(12)
                Field("Identity label (optional)",label,issue = if (check && identity.label?.validText(60) == false)
                    "Use up to 60 characters." else null) { label = it }
                Gap(16)
                if (existing != null) {
                    Note("Already saved. Select the existing account.")
                    Gap()
                    Panel { AccountLink(existing.service,existing.identityName,existing.identifier) { select(existing) } }
                } else {
                    Note("Priva will save this identity with the service. You can add a password later.")
                    Gap(20)
                    Primary("Use this identity") {
                        check = true
                        if (runCatching { identity.validate() }.isSuccess) select(identity)
                    }
                }
            }
        }
    }
}
