@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.priva.vault

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import app.priva.vault.icons.*
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup

@Composable fun EnvironmentTag(name: String) {
    val production = name.equals("Production",true)
    val bg = if (!production) colors.primaryContainer else if (dark) Color(0xff583016) else Color(0xffffe6cc)
    val fg = if (!production) colors.onPrimaryContainer else if (dark) Color(0xffffd7aa) else Color(0xff884509)
    Row(Modifier.background(bg,if (production) RoundedCornerShape(6.dp) else CircleShape).padding(horizontal = 9.dp,vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (production) {
            Icon(Icons.Outlined.WarningAmber,null,Modifier.size(16.dp),tint = fg)
            Spacer(Modifier.width(4.dp))
        }
        Text(name,style = type.labelMedium,color = fg)
    }
}
@Composable fun Summary(item: Record, modifier: Modifier = Modifier, provider: Record? = null) {
    Column(modifier) {
        Text(item.title,style = type.titleMedium.copy(fontSize = 18.sp))
        Gap(2)
        if (item.dev) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (item.title != item.service.name) Text(item.service.name,Modifier.align(Alignment.CenterVertically),style = type.bodyMedium,color = colors.onSurfaceVariant)
            EnvironmentTag(item.environment)
        } else if (provider != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val prefix = listOfNotNull(item.service.name.takeIf { it != item.title },item.label).joinToString(" · ")
                if (prefix.isNotEmpty()) Note("$prefix ·")
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ServiceMark(provider.service,16.dp)
                    Note(provider.service.name + (provider.summary.takeIf { it != item.label }?.let { " · $it" } ?: ""))
                }
            }
        } else Note(if (item.title == item.service.name) item.summary else item.service.name + " / " + item.summary)
    }
}

@Composable fun Search(value: String, placeholder: String, dock: Boolean = false, change: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val glass = dock && !ui.appearance.solid
    val base = if (glass && !focused && value.isEmpty()) colors.surface.copy(if (dark) .72f else .56f) else colors.surface
    val rim = when {
        focused -> colors.primary
        glass -> Color.White.copy(if (dark) .32f else .9f)
        else -> colors.outlineVariant
    }
    TextField(value,change,Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
        .border(if (focused) 2.dp else 1.dp,rim,CircleShape),singleLine = true,shape = CircleShape,
        placeholder = { Text(placeholder,style = if (dock) type.titleMedium.copy(fontSize = 18.sp) else type.bodyLarge) },
        leadingIcon = { Icon(Icons.Outlined.Search,null,Modifier.size(25.dp)) },
        trailingIcon = if (value.isNotEmpty()) { { Action(Icons.Outlined.Close,"Clear search") { change("") } } } else null,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false,imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = TextFieldDefaults.colors(focusedContainerColor = colors.surface,unfocusedContainerColor = base,
            unfocusedIndicatorColor = Color.Transparent,focusedIndicatorColor = Color.Transparent,
            unfocusedLeadingIconColor = colors.onSurface,unfocusedPlaceholderColor = colors.onSurface))
}

@Composable private fun VaultDock(query: String, search: (String) -> Unit, add: () -> Unit) {
    Row(Modifier.padding(start = 16.dp,end = 16.dp,top = 8.dp,bottom = 14.dp)
        .widthIn(max = 560.dp).fillMaxWidth().dockGlass().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val short = maxWidth.value < 62 + 120 * LocalDensity.current.fontScale
            Search(query,if (short) "Search" else "Search vault",dock = true,change = search)
        }
        FloatingActionButton(onClick = add,shape = CircleShape,
            modifier = Modifier.size(56.dp),containerColor = colors.primary,contentColor = colors.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(0.dp,0.dp,0.dp,0.dp)) {
            Icon(Icons.Outlined.Add,"Add",Modifier.size(36.dp))
        }
    }
}

@Composable private fun Filters(selected: Int, compact: Boolean, change: (Int) -> Unit) {
    val reduced = ui.appearance.reduced
    val motion = MaterialTheme.motionScheme
    val scale = LocalDensity.current.fontScale
    FlowRow(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 16.dp),
        maxItemsInEachRow = if (compact) 2 else 4,
        horizontalArrangement = Arrangement.spacedBy(4.dp),verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("All","Accounts","Secrets","Favorites").forEachIndexed { i,text ->
            val active = selected == i
            val amount by animateFloatAsState(if (active) 1f else 0f,
                if (reduced) snap() else motion.fastSpatialSpec(),label = "Tab indicator")
            val tint by animateColorAsState(if (active) colors.primaryContainer else Color.Transparent,
                if (reduced) snap() else motion.fastEffectsSpec(),label = "Tab tint")
            val fg = if (active) colors.primary else colors.onSurfaceVariant
            val minWidth = if (compact) 48 else when (i) { 1 -> 82; 2 -> 70; else -> 48 }
            Box(Modifier.weight(if (compact) 1f else if (i == 1) 1.32f else if (i == 3) .7f else 1.1f)
                .widthIn(min = (minWidth * scale.coerceAtLeast(1f)).dp).heightIn(min = 48.dp)
                .clip(round).background(tint).selectable(active,role = Role.Tab) { change(i) },
                contentAlignment = Alignment.Center) {
                if (i == 3) Icon(if (active) Icons.Filled.Star else Icons.Outlined.StarOutline,text,Modifier.size(26.dp),tint = fg)
                else Text(text,style = type.titleMedium,color = fg,modifier = Modifier.padding(vertical = 9.dp)
                    .then(if (i == 2) Modifier.clearAndSetSemantics { contentDescription = "Developer secrets" } else Modifier))
                if (amount > 0f) Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth((.86f*amount).coerceAtMost(1f))
                    .height(4.dp).background(colors.primary,CircleShape))
            }
        }
    }
}

@Composable private fun Favorite(item: Record, provider: Record?, multiple: Boolean, selected: Boolean, modifier: Modifier, open: (String) -> Unit) {
    Column(modifier.clip(round).clickable(role = Role.Button) { open(item.id) }.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        val ring = if (selected) Modifier.border(3.dp,colors.primary,CircleShape) else Modifier
        Box(Modifier.size(92.dp).raised(CircleShape,5).background(colors.surface,CircleShape).then(ring),
            contentAlignment = Alignment.Center) {
            ServiceMark(item.service,54.dp)
            if (provider != null) Box(Modifier.align(Alignment.BottomEnd).raised(CircleShape,2)
                .background(colors.surface,CircleShape).padding(6.dp)
                .semantics { contentDescription = "Sign in with " + provider.service.name }) {
                ServiceMark(provider.service,22.dp)
            }
        }
        Gap(8)
        if (multiple) {
            val caption = item.label ?: item.title.takeIf { it != item.service.name }
                ?: if (item.identifier.isNotBlank()) item.summary else provider?.summary ?: item.summary
            Text(caption,style = type.titleMedium,textAlign = TextAlign.Center)
            Text(item.service.name,style = type.bodyMedium,color = colors.onSurfaceVariant,textAlign = TextAlign.Center)
            return@Column
        }
        Text(item.title,style = type.titleMedium,textAlign = TextAlign.Center)
        if (item.title != item.service.name)
            Text(item.service.name,style = type.bodyMedium,color = colors.onSurfaceVariant,textAlign = TextAlign.Center)
        if (item.dev) {
            Gap(3)
            EnvironmentTag(item.environment)
        } else Text(if (provider == null) item.summary else item.label ?: provider.label ?: provider.service.name,style = type.bodyMedium,color = colors.onSurfaceVariant,textAlign = TextAlign.Center)
    }
}

@Composable private fun RecordRow(item: Record, provider: Record?, selected: Boolean, modifier: Modifier, open: (String) -> Unit) {
    Row(modifier.padding(horizontal = edge,vertical = 5.dp).fillMaxWidth().raised(round,3).clip(round)
        .background(if (selected) colors.surfaceContainerHigh else colors.surface)
        .clickable(role = Role.Button) { open(item.id) }.padding(horizontal = 16.dp,vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),verticalAlignment = Alignment.CenterVertically) {
        ServiceMark(item.service)
        Summary(item,Modifier.weight(1f),provider)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null,tint = colors.onSurfaceVariant)
    }
}

@Composable internal fun Home(
    v: Vault, groups: AccountGroups, showGroup: (Service) -> Unit, list: Pair<List<Record>,List<Record>>,
    query: String, search: (String) -> Unit, filter: Int, change: (Int) -> Unit,
    selected: String?, add: () -> Unit, go: (String) -> Unit, open: (String) -> Unit
) {
    val session = vm
    val activity = LocalActivity.current as MainActivity
    val byId = groups.byId
    val scroll = key(filter,query.isNotBlank()) { rememberLazyListState() }
    val grouped = ui.appearance.groupAccounts && filter in 0..1 && query.isBlank()
    LaunchedEffect(query) { if (query.isNotBlank()) scroll.scrollToItem(0) }
    Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
        Glass {
            Spacer(Modifier.width(10.dp))
            Mark(38.dp)
            Spacer(Modifier.width(9.dp))
            Text("Priva",Modifier.weight(1f),style = type.headlineMedium)
            Action(Icons.Outlined.Key,"Password generator",colors.primary) { go("generator") }
            Spacer(Modifier.width(8.dp))
            Action(Icons.Outlined.Lock,"Lock now") { session.lock() }
            Spacer(Modifier.width(8.dp))
            Action(Icons.Outlined.Settings,"Settings") { go("settings") }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val columns = ((maxWidth.value - 32f) / (104f * scale)).toInt().coerceIn(1,5)
            // Keep a provider's services together during search, even if some are starred.
            val (favorites,others,viaProvider) = remember(list,query,byId) {
                val q = query.trim().lowercase()
                if (q.isEmpty()) Triple(list.first,list.second,emptyList<Record>())
                else {
                    val (via,direct) = (list.first + list.second).partition {
                        byId[it.providerId]?.let { p -> session.matches(p,q) } == true
                    }
                    if (via.isEmpty()) Triple(list.first,list.second,emptyList<Record>())
                    else Triple(emptyList<Record>(),direct,via.sortedBy { it.title.lowercase() })
                }
            }
            val rows = remember(groups,others,grouped) {
                if (grouped) groups.browse(others) else others.map { BrowseRow.Single(it) }
            }
            val compact = maxWidth.value < 32f + 275f * scale
            LazyColumn(Modifier.fillMaxSize(),state = scroll,contentPadding = PaddingValues(top = 12.dp,bottom = 12.dp)) {
                item("filters") { Filters(filter,compact,change) }
                if (favorites.isEmpty() && rows.isEmpty() && viaProvider.isEmpty()) item("empty") {
                    val empty = v.records.isEmpty()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp,vertical = 44.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(if (empty) Icons.Outlined.Key else Icons.Outlined.SearchOff,null,Modifier.size(54.dp),tint = colors.primary)
                        Gap(16)
                        Text(if (empty) "Save your first login or API key." else "No matching items",
                            style = type.headlineSmall,textAlign = TextAlign.Center)
                        Gap(10)
                        if (empty) TextButton(onClick = { activity.pick() }) { Text("Restore backup") }
                        else TextButton(onClick = { search(""); change(0) }) { Text("Clear filters") }
                    }
                }
                if (favorites.isNotEmpty()) {
                    item("pinned") { VaultHeading("Favorites") }
                    items((favorites.size + columns - 1) / columns) { row ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            repeat(columns) { col ->
                                val record = favorites.getOrNull(row * columns + col)
                                if (record == null) Spacer(Modifier.weight(1f))
                                else key(record.id) { Favorite(record,byId[record.providerId],
                                    groups.groupOf(record.id) != null,record.id == selected,Modifier.weight(1f),open) }
                            }
                        }
                    }
                }
                if (rows.isNotEmpty()) {
                    item("items") { VaultHeading(when {
                        viaProvider.isNotEmpty() -> "Matches"
                        grouped && rows.any { it is BrowseRow.Group } && favorites.isNotEmpty() -> "Browse"
                        favorites.isNotEmpty() -> "Other items"
                        filter == 1 -> "Accounts"
                        filter == 2 -> "Developer secrets"
                        else -> "All items"
                    }) }
                    items(rows,key = { it.key }) { row ->
                        val animation = if (ui.appearance.reduced) Modifier else Modifier.animateItem()
                        when (row) {
                            is BrowseRow.Single -> RecordRow(row.item,byId[row.item.providerId],row.item.id == selected,animation,open)
                            is BrowseRow.Group -> GroupRow(row.group,selected != null && groups.groupOf(selected) == row.group,
                                animation,showGroup)
                        }
                    }
                }
                if (viaProvider.isNotEmpty()) {
                    item("linked") { VaultHeading("Linked services") }
                    items(viaProvider,key = { it.id }) { item ->
                        RecordRow(item,byId[item.providerId],item.id == selected,Modifier,open)
                    }
                }
            }
        }
        VaultDock(query,search,add)
    }
}

@Composable private fun VaultHeading(title: String) {
    Text(title,Modifier.padding(start = edge,end = edge,top = 20.dp,bottom = 10.dp)
        .semantics { heading() },style = type.headlineSmall)
}
