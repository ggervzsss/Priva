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
    val entries = if (dev) Catalog.developer + Catalog.accounts else Catalog.accounts + Catalog.developer
    val columns = if (LocalDensity.current.fontScale > 1.25f) 2 else 3
    val visible = entries.filter { q.trim().lowercase() in it.search }
    val state = rememberLazyListState()
    LaunchedEffect(q) { state.scrollToItem(0) }
    Column {
        Top("Choose a service",back)
        LazyColumn(Modifier.fillMaxWidth(),state = state,contentPadding = PaddingValues(edge)) {
            item {
                Search(q,"Search services") { q = it }
                Gap(10)
                if (q.isNotBlank()) {
                    if (q.validText(80)) Panel {
                        Option(Icons.Outlined.Add,"Use “$q”","Custom service") { select(Catalog.custom(q)) }
                    } else Problem("Use up to 80 characters for a custom name.")
                } else Note("Search or enter a custom service name.")
            }
            visible.groupBy { it.category }.forEach { (name,items) ->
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

private val environments = listOf("Development","Test","Staging","Production")
@Composable fun Editor(existing: Record?,dev: Boolean,back: () -> Unit,open: (String) -> Unit) {
    val first = remember { existing ?: if (dev) Record(type = "developer",variables = listOf(Variable())) else Record() }
    var draft by remember { mutableStateOf(first) }
    var picker by remember { mutableStateOf(existing == null) }
    var custom by remember { mutableStateOf(first.environment.isNotEmpty() && first.environment !in environments) }
    var check by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var duplicate by remember { mutableStateOf<Record?>(null) }
    var focus by remember { mutableIntStateOf(-1) }
    val session = vm
    val records = ui.vault!!.records
    val scroll = rememberScrollState()
    val nameErrors = draft.variables.map { variable ->
        when {
            !variablePattern.matches(variable.name) -> "Start with a letter or underscore. Use up to 128 ASCII letters, digits or underscores."
            draft.variables.count { it.name == variable.name } > 1 -> "Use a different name in this group."
            else -> null
        }
    }
    fun leave() {
        session.hide()
        when {
            picker && draft.serviceId.isNotEmpty() -> picker = false
            first != draft -> discard = true
            else -> back()
        }
    }
    BackHandler { leave() }
    fun save() {
        val item = draft.copy(updatedAt = utc())
        session.save(item,existing != null) { open(item.id) }
    }
    Step(picker,back = picker) {
        if (picker) PickerPage(dev,::leave) { service ->
            val suggest = dev && service.id == "google-auth" && draft.variables == listOf(Variable())
            draft = draft.copy(serviceId = service.id,serviceName = service.name,
                title = if (!dev && (draft.title.isEmpty() || draft.title == draft.serviceName)) service.name else draft.title,
                variables = if (suggest) listOf(Variable("GOOGLE_CLIENT_ID"),Variable("GOOGLE_CLIENT_SECRET")) else draft.variables)
            picker = false
        } else Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
            val title = when {
                dev && existing == null -> "New developer secret"
                dev -> "Edit developer secret"
                existing == null -> "New account"
                else -> "Edit account"
            }
            Top(title,::leave)
            Column(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth().verticalScroll(scroll).padding(edge)) {
                Box(Modifier.fillMaxWidth().frosted(RoundedCornerShape(24.dp))) {
                    Row(Modifier.fillMaxWidth().clickable { session.hide(); picker = true }.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        ServiceMedallion(draft.service,56.dp)
                        Column(Modifier.weight(1f)) { Note("Service"); Text(draft.serviceName,style = type.titleMedium) }
                        Icon(Icons.Outlined.SwapHoriz,"Change service",tint = colors.primary)
                    }
                }
                Gap(14)
                val field = if (dev) "Project" else "Title"
                Field(field,draft.title,issue = if (check && !draft.title.validText(100)) "Enter 1–100 characters." else null) {
                    draft = draft.copy(title = it)
                }
                Gap(10)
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
                    if (check && !draft.environment.validText(40)) Problem("Choose an environment or enter up to 40 characters.")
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
                            if (check && !variable.value.validSecret()) "Enter 1–16,384 UTF-8 bytes." else null,true) {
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
                    Field("Account label (optional)",draft.label.orEmpty(),
                        issue = if (check && draft.label?.validText(60) == false) "Enter up to 60 characters or leave blank." else null) {
                        draft = draft.copy(label = it.ifEmpty { null })
                    }
                    Gap(10)
                    Field("Email or username",draft.identifier,
                        issue = if (check && !draft.identifier.validText(320)) "Enter an email, username, phone number or ID up to 320 characters." else null) {
                        draft = draft.copy(identifier = it)
                    }
                    Gap(16)
                    SecretField("Password",draft.password,"password",
                        if (check && !draft.password.validSecret()) "Enter 1–16,384 UTF-8 bytes." else null,true) {
                        draft = draft.copy(password = it)
                    }
                }
                Gap(24)
                if (check && runCatching { draft.validate() }.isFailure) Problem("Check the highlighted fields above.")
                Primary(if (existing == null) "Save" else "Save changes") {
                    session.hide()
                    check = true
                    if (runCatching { draft.validate() }.isSuccess) {
                        duplicate = records.firstOrNull { it.id != draft.id && draft.similar(it) }
                        if (duplicate == null) save()
                    }
                }
            }
        }
    }
    if (discard) Confirm("Discard changes?","Your unsaved changes will be lost.","Discard changes","Keep editing",
        { discard = false },danger = true) { discard = false; back() }
    duplicate?.let { match ->
        Confirm("Similar item found",match.title + " / " + match.summary +
            " already exists. Saving another keeps both items.","Save another","Review existing",
            cancel = { duplicate = null },dismiss = { duplicate = null; open(match.id) }) {
            duplicate = null
            save()
        }
    }
}
