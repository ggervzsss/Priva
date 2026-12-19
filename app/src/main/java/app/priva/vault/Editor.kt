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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable

@Composable fun PickerPage(dev: Boolean, back: () -> Unit, select: (Service) -> Unit) {
    var q by remember { mutableStateOf("") }
    val entries = remember(dev) { if (dev) Catalog.developer + Catalog.accounts else Catalog.all.values }
    val columns = if (LocalDensity.current.fontScale > 1.25f) 2 else 3
    val term = q.trim().lowercase()
    val visible = remember(entries,term) { entries.filter { term in it.search } }
    val offerCustom = term.isNotEmpty() && visible.none { it.named(term) }
    val state = rememberLazyListState()
    LaunchedEffect(q) { state.scrollToItem(0) }
    Column {
        Top("Choose a service",back)
        LazyColumn(Modifier.fillMaxWidth(),state = state,contentPadding = PaddingValues(edge)) {
            item {
                Search(q,"Search services") { q = it }
                Gap(10)
                if (offerCustom) {
                    if (q.validText(80)) Panel {
                        Option(Icons.Outlined.Add,"Use “$q”","Custom service") { select(Catalog.custom(q)) }
                    } else Problem("Use up to 80 characters for a custom name.")
                } else if (term.isEmpty()) Note("Search for a service or type a name to add your own.")
            }
            visible.groupBy { it.category.title }.forEach { (name,items) ->
                item { Heading(name) }
                items(items.chunked(columns)) { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { service ->
                            Column(Modifier.weight(1f).fillMaxHeight().padding(vertical = 5.dp).raised(round,3).clip(round).background(colors.surface)
                                .clickable(role = Role.Button) { select(service) }.padding(vertical = 16.dp,horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                ServiceMark(service)
                                Gap(8)
                                Text(service.name,style = type.labelLarge,textAlign = TextAlign.Center)
                            }
                        }
                        repeat(columns-row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

private fun variableTemplate(serviceId: String) = when (serviceId) {
    "google-auth" -> listOf(Variable("GOOGLE_CLIENT_ID"),Variable("GOOGLE_CLIENT_SECRET"))
    "cloudinary" -> listOf(Variable("CLOUDINARY_URL"))
    else -> listOf(Variable())
}

private val environments = listOf("Development","Test","Staging","Production")
@Composable internal fun Editor(
    existing: Record?, dev: Boolean, back: () -> Unit, open: (String) -> Unit,
    ask: (ConfirmationDialog) -> Unit, initialProvider: Record? = null, initialService: Service? = null
) {
    // Only flows that began with a service picker have a picker to return to.
    // Replace the entire form so a second selection inherits no draft or pending identity.
    if (existing == null && initialService == null) {
        var attempt by remember { mutableIntStateOf(0) }
        val session = vm
        Step(attempt,back = true) {
            EditorDraft(null,dev,back,open,ask,initialProvider,null,discard = {
                session.error(null)
                attempt++
            })
        }
    } else {
        EditorDraft(existing,dev,back,open,ask,initialProvider,initialService,discard = back)
    }
}

private enum class EditorPage { FirstService, Form, ChangeService, Provider, App }

@Composable private fun EditorDraft(
    existing: Record?, dev: Boolean, back: () -> Unit, open: (String) -> Unit,
    ask: (ConfirmationDialog) -> Unit, initialProvider: Record?, initialService: Service?,
    discard: () -> Unit
) {
    val first = remember {
        when {
            existing != null -> existing
            dev -> Record(type = "developer",variables = listOf(Variable()))
            initialService != null -> Record(serviceId = initialService.id,serviceName = initialService.name,title = initialService.name)
            initialProvider != null -> Record(signIn = SignIn.Provider,providerId = initialProvider.id)
            else -> Record()
        }
    }
    var draft by remember { mutableStateOf(first) }
    var page by remember {
        mutableStateOf(if (first.serviceId.isEmpty()) EditorPage.FirstService else EditorPage.Form)
    }
    var returning by remember { mutableStateOf(false) }
    fun show(next: EditorPage) {
        // The first service advances to the form. A picker opened from
        // that form returns to it, whether the user selects or cancels.
        returning = next == EditorPage.Form && page != EditorPage.FirstService
        page = next
    }
    var pendingIdentity by remember { mutableStateOf<Record?>(null) }
    var methodsOpen by remember { mutableStateOf(false) }
    var editTitle by remember { mutableStateOf(first.title != first.serviceName) }
    var custom by remember { mutableStateOf(first.environment.isNotEmpty() && first.environment !in environments) }
    var check by remember { mutableStateOf(false) }
    var focus by remember { mutableIntStateOf(-1) }
    val session = vm
    val vault = ui.vault!!
    val records = vault.records
    val chains = remember(records) { SignInChains(records) }
    val linkedCount = remember(chains,first.id) { chains.descendants(first.id).size }
    val provider = pendingIdentity ?: chains.byId[draft.providerId]
    // Preserve typed fields across method switches, but never persist a hidden password or link.
    val candidate = when (draft.signIn) {
        SignIn.Password -> draft.copy(providerId = null)
        SignIn.Identity -> draft.copy(password = "",providerId = null,appPin = null)
        SignIn.Provider -> draft.copy(password = "",appPin = null)
    }
    val scroll = rememberScrollState()
    val nameErrors = draft.variables.map { variable ->
        when {
            !variablePattern.matches(variable.name) -> "Use up to 128 letters (A–Z, a–z), digits or underscores. Don’t start with a digit."
            draft.variables.count { it.name == variable.name } > 1 -> "Each variable needs a unique name."
            else -> null
        }
    }
    val subpage = page != EditorPage.FirstService && page != EditorPage.Form
    val dirty = first != draft
    fun leave() {
        session.hide()
        session.error(null)
        when {
            methodsOpen -> methodsOpen = false
            subpage -> show(EditorPage.Form)
            dirty -> ask(ConfirmationDialog("Discard changes?","You’ll lose the changes you made on this screen.",
                "Discard changes","Keep editing",danger = true,accept = discard))
            else -> back()
        }
    }
    // Only intercept Back for local steps or an unsaved draft. Otherwise
    // NavHost can preview the actual destination from either swipe edge.
    BackHandler(methodsOpen || subpage || dirty) { leave() }
    fun save() {
        val item = candidate.copy(updatedAt = utc())
        session.save(item,existing != null,pendingIdentity?.takeIf { it.id == item.providerId }) { open(item.id) }
    }
    fun review() {
        val match = records.firstOrNull { it.id != candidate.id && candidate.similar(it) }
        val remove = existing != null && existing.password.isNotEmpty() && candidate.password.isEmpty()
        val changeIdentity = linkedCount > 0 && existing?.sameIdentity(candidate) != true
        val warning = buildList {
            if (remove) add("Priva will remove the saved password for ${first.title}. Your password at the service won’t change.")
            if (remove && first.appPin != null) add("Priva will also remove the Autofill link to the app for this account.")
            if (changeIdentity) add("This changes the sign-in details Priva shows for $linkedCount linked " +
                if (linkedCount == 1) "service." else "services.")
            if (match != null) {
                add(match.title + " / " + match.summary + " is already in your vault. Saving keeps both items.")
                if (!remove && !changeIdentity) add("Viewing the saved item discards your unsaved changes.")
            }
        }.joinToString("\n\n")
        when {
            remove || changeIdentity -> ask(ConfirmationDialog(if (remove) "Remove saved password?" else "Change sign-in details?",
                warning,"Save changes","Keep editing",danger = remove,accept = ::save))
            match != null -> ask(ConfirmationDialog("Similar item found",warning,if (existing == null) "Save another" else "Save changes","View saved item",
                alternative = { open(match.id) },accept = ::save))
            else -> save()
        }
    }
    val saveText = if (existing == null) "Save" else "Save changes"
    fun submit() {
        session.hide()
        methodsOpen = false
        check = true
        if (runCatching { candidate.validate() }.isSuccess) review()
    }
    Step(page,back = returning) {
        if (page == EditorPage.App) AppPicker(::leave,ask) { pin ->
            draft = draft.copy(appPin = pin)
            show(EditorPage.Form)
        }
        else if (page == EditorPage.Provider) ProviderPicker(records,first.id,::leave) { selected ->
            pendingIdentity = selected.takeUnless { item -> records.any { it.id == item.id } }
            draft = draft.copy(providerId = selected.id)
            show(EditorPage.Form)
        }
        else if (page == EditorPage.FirstService || page == EditorPage.ChangeService) PickerPage(dev,::leave) { service ->
            // Only replace a blank row or an untouched template when switching services.
            val suggest = dev && (draft.variables == listOf(Variable()) || draft.variables == variableTemplate(draft.serviceId))
            draft = draft.copy(serviceId = service.id,serviceName = service.name,
                title = if (!dev && (draft.title.isEmpty() || draft.title == draft.serviceName)) service.name else draft.title,
                variables = if (suggest) variableTemplate(service.id) else draft.variables)
            show(EditorPage.Form)
        } else Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
            val title = when {
                dev && existing == null -> "New developer secret"
                dev -> "Edit developer secret"
                existing == null -> "New account"
                else -> "Edit account"
            }
            Top(title,::leave) {
                if (!dev && !editTitle) Action(Icons.Outlined.Edit,"Edit account title") { methodsOpen = false; editTitle = true }
            }
            val docked = !dev && LocalWindowInfo.current.containerSize.height >= with(LocalDensity.current) { 540.dp.roundToPx() } &&
                LocalDensity.current.fontScale <= 1.5f && !WindowInsets.isImeVisible
            Column(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth().verticalScroll(scroll).padding(edge)) {
                Box(Modifier.fillMaxWidth().frosted(RoundedCornerShape(24.dp))) {
                    Row(Modifier.fillMaxWidth().clickable(enabled = linkedCount == 0) { session.hide(); methodsOpen = false; show(EditorPage.ChangeService) }.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        ServiceMedallion(draft.service,56.dp)
                        Column(Modifier.weight(1f)) { Note("Service"); Text(draft.serviceName,style = type.titleMedium) }
                        if (linkedCount == 0) Icon(Icons.Outlined.SwapHoriz,"Change service",tint = colors.primary)
                    }
                }
                Gap(14)
                if (dev || editTitle) {
                    Field(if (dev) "Project" else "Account title",draft.title,
                        issue = if (check && !draft.title.validText(100)) "Enter a name of up to 100 characters." else null) {
                        draft = draft.copy(title = it)
                    }
                    Gap(10)
                }
                if (dev) {
                    Heading("Environment")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (environments + "Custom").forEach { env ->
                            FilterChip(if (env == "Custom") custom else !custom && draft.environment == env,
                                onClick = {
                                    custom = env == "Custom"
                                    draft = draft.copy(environment = if (custom) "" else env)
                                },label = { Text(env) })
                        }
                    }
                    if (custom) Field("Custom environment",draft.environment) { draft = draft.copy(environment = it) }
                    if (check && !draft.environment.validText(40)) Problem("Choose an environment or enter a name of up to 40 characters.")
                    draft.variables.forEachIndexed { index, variable ->
                        val requester = remember { FocusRequester() }
                        val bring = remember { BringIntoViewRequester() }
                        LaunchedEffect(focus) {
                            if (focus == index) {
                                requester.requestFocus()
                                delay(200)
                                bring.bringIntoView()
                                focus = -1
                            }
                        }
                        fun update(v: Variable) {
                            draft = draft.copy(variables = draft.variables.toMutableList().apply { set(index,v) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Heading("Variable " + (index+1))
                            Spacer(Modifier.weight(1f))
                            if (draft.variables.size > 1) Action(Icons.Outlined.RemoveCircleOutline,"Remove variable " + (index+1)) {
                                session.hide()
                                draft = draft.copy(variables = draft.variables.filterIndexed { i,_ -> i != index })
                            }
                        }
                        Field("Variable name",variable.name,Modifier.focusRequester(requester).bringIntoViewRequester(bring),
                            if (check) nameErrors[index] else null) { update(variable.copy(name = it)) }
                        Gap(12)
                        SecretField("Value",variable.value,"variable$index",
                            if (check) secretIssue(variable.value,password = false) else null,true) {
                            update(variable.copy(value = it))
                        }
                    }
                    Gap(10)
                    if (draft.variables.size < 50) TextButton(onClick = {
                        session.hide()
                        focus = draft.variables.size
                        draft = draft.copy(variables = draft.variables + Variable())
                    }) { Icon(Icons.Outlined.Add,null); Text("Add variable") }
                } else {
                    Field("Account nickname (optional)",draft.label.orEmpty(),placeholder = "Personal or Work",
                        issue = if (check && draft.label?.validText(60) == false) "Use up to 60 characters or leave this blank." else null) {
                        draft = draft.copy(label = it.ifEmpty { null })
                    }
                    SignInFields(draft,provider,chains.byId[provider?.providerId],linkedCount,check,methodsOpen,
                        selectMethod = { method ->
                            methodsOpen = !methodsOpen && method == draft.signIn
                            if (method != draft.signIn) draft = draft.copy(signIn = method)
                        },
                        choose = { session.hide(); methodsOpen = false; show(EditorPage.Provider) },update = { draft = it })
                    AccountDetails(draft,check,pickApp = { session.hide(); methodsOpen = false; show(EditorPage.App) }) { draft = it }
                }
                if (!docked) {
                    Gap(24)
                    if (check && runCatching { candidate.validate() }.isFailure) Problem("Review the fields marked with an error.")
                    Primary(saveText,action = ::submit)
                }
            }
            if (docked) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxWidth()
                    .padding(horizontal = 16.dp,vertical = 10.dp).dockGlass().padding(10.dp)) {
                    if (check && runCatching { candidate.validate() }.isFailure) Problem("Review the fields marked with an error.")
                    Primary(saveText,action = ::submit)
                }
            }
        }
    }
}
