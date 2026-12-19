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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.activity.compose.BackHandler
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
                    Note("Via " + provider.service.name + (provider.summary.takeIf { it != item.label && (provider.label != null || provider.identifier.isNotBlank()) }?.let { " · $it" } ?: ""))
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

@Composable private fun Filters(selected: VaultFilter, change: (VaultFilter) -> Unit) {
    val reduced = ui.appearance.reduced
    val motion = MaterialTheme.motionScheme
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp,vertical = 8.dp)) {
        // Keep all four destinations visible, including at large font sizes.
        val wrap = maxWidth.value < 112f + 170f * LocalDensity.current.fontScale
        FlowRow(Modifier.fillMaxWidth().selectableGroup(),maxItemsInEachRow = if (wrap) 2 else 4,
            horizontalArrangement = Arrangement.spacedBy(4.dp),verticalArrangement = Arrangement.spacedBy(4.dp)) {
            VaultFilter.tabs.forEach { option ->
                val weight = when {
                    wrap -> 1f
                    option == VaultFilter.Accounts -> 1.65f
                    option == VaultFilter.Secrets -> 1.35f
                    else -> 1f
                }
                val active = selected == option
                val amount by animateFloatAsState(if (active) 1f else 0f,
                    if (reduced) snap() else motion.fastSpatialSpec(),label = "Tab indicator")
                val tint by animateColorAsState(if (active) colors.primaryContainer else Color.Transparent,
                    if (reduced) snap() else motion.fastEffectsSpec(),label = "Tab tint")
                val fg = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                val indicator = colors.primary
                // Read animated values while drawing. Tint and underline changes
                // do not need to recompose or remeasure the tabs each frame.
                Box(Modifier.weight(weight).heightIn(min = 48.dp)
                    .clip(round).drawBehind {
                        drawRect(tint)
                        val width = 30.dp.toPx() * amount.coerceIn(0f,1f)
                        val height = 4.dp.toPx()
                        if (width > 0f) drawRoundRect(indicator,Offset((size.width-width)/2,size.height-height),
                            Size(width,height),CornerRadius(height/2))
                    }.selectable(active,role = Role.Tab) { change(option) },
                    contentAlignment = Alignment.Center) {
                    if (option == VaultFilter.Favorites)
                        Icon(if (active) Icons.Filled.Star else Icons.Outlined.StarOutline,option.label,Modifier.size(26.dp),tint = fg)
                    else Text(option.label,style = type.titleMedium,color = fg,modifier = Modifier.padding(horizontal = 2.dp,vertical = 10.dp)
                        .then(if (option == VaultFilter.Secrets) Modifier.clearAndSetSemantics { contentDescription = option.title } else Modifier))
                }
            }
        }
    }
}

private val VaultFilter.categoryLabel get() = if (this == VaultFilter.Accounts) "All categories" else title

@Composable private fun CategorySelector(filter: VaultFilter, expanded: Boolean, toggle: () -> Unit, reset: () -> Unit) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f,
        if (ui.appearance.reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),label = "Category selector")
    Row(Modifier.padding(horizontal = edge,vertical = 4.dp).fillMaxWidth().frosted(round),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = 48.dp)
            .clickable(role = Role.Button,onClickLabel = if (expanded) "Close categories" else "Choose category",onClick = toggle)
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .padding(horizontal = 14.dp,vertical = 10.dp),verticalAlignment = Alignment.CenterVertically) {
            Text(filter.categoryLabel,Modifier.weight(1f),style = type.titleMedium,color = colors.onPrimaryContainer)
            Icon(Icons.Outlined.KeyboardArrowDown,null,Modifier.rotate(rotation),tint = colors.primary)
        }
        if (filter != VaultFilter.Accounts) Action(Icons.Outlined.Close,"Clear category",click = reset)
    }
}

@Composable private fun CategoryChoices(categories: List<VaultFilter>, filter: VaultFilter, choose: (VaultFilter) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = edge,vertical = 6.dp)) {
        Panel {
            Column(Modifier.selectableGroup()) {
                for (option in listOf(VaultFilter.Accounts) + categories) {
                    val active = option == filter
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .selectable(active,role = Role.RadioButton) { choose(option) }
                        .padding(horizontal = 16.dp,vertical = 12.dp),verticalAlignment = Alignment.CenterVertically) {
                        Text(option.categoryLabel,Modifier.weight(1f),style = type.titleMedium,
                            color = if (active) colors.primary else colors.onSurface)
                        if (active) Icon(Icons.Outlined.Check,null,tint = colors.primary)
                    }
                }
            }
        }
    }
}

@Composable private fun SectionHeader(section: BrowseSection, folded: Boolean, modifier: Modifier, toggle: () -> Unit) {
    val rotation by animateFloatAsState(if (folded) -90f else 0f,
        if (ui.appearance.reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),label = "Section disclosure")
    Row(modifier.padding(horizontal = 12.dp).fillMaxWidth().heightIn(min = 48.dp)
        .clip(round).clickable(role = Role.Button,onClickLabel = if (folded) "Expand" else "Collapse",onClick = toggle)
        .semantics {
            heading()
            stateDescription = if (folded) "Collapsed" else "Expanded"
        }.padding(horizontal = 8.dp,vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),verticalAlignment = Alignment.CenterVertically) {
        Text(section.category.title,Modifier.weight(1f),style = type.titleMedium)
        val count = section.count
        Text(count.toString(),Modifier.clearAndSetSemantics {
            contentDescription = itemCount(count)
        },style = type.labelLarge,color = colors.onSurfaceVariant)
        Icon(Icons.Outlined.KeyboardArrowDown,null,Modifier.size(22.dp).rotate(rotation),tint = colors.onSurfaceVariant)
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
                .semantics { contentDescription = "Uses ${provider.service.name} for sign-in" }) {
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
    v: Vault, groups: AccountGroups, showGroup: (Service) -> Unit, browse: VaultBrowse, positions: BrowsePositions,
    query: String, search: (String) -> Unit, filter: VaultFilter, categories: List<VaultFilter>,
    change: (VaultFilter) -> Unit, collapsed: Set<VaultFilter>, toggle: (VaultFilter) -> Unit,
    selected: String?, add: () -> Unit, go: (String) -> Unit, open: (String) -> Unit
) {
    val session = vm
    val activity = LocalActivity.current as MainActivity
    val byId = groups.byId
    val canChoose = filter.tab == VaultFilter.Accounts && categories.size > 1
    var choosing by remember(filter,categories,query) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun select(option: VaultFilter) {
        choosing = false
        change(option)
    }
    BackHandler(enabled = choosing && !LocalModalBlocked.current) { choosing = false }
    // Clearing search restores the browse position even after opening a result.
    val browseScroll = positions.stateFor(filter.name)
    val searchScroll = rememberLazyListState()
    val scroll = if (query.isBlank()) browseScroll else searchScroll
    LaunchedEffect(query,filter) { if (query.isNotBlank()) searchScroll.scrollToItem(0) }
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
        Filters(filter.tab,::select)
        if (canChoose) CategorySelector(filter,choosing,toggle = {
            focus.clearFocus()
            choosing = !choosing
        },reset = { select(VaultFilter.Accounts) })
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if (choosing) {
                CategoryChoices(categories,filter,::select)
                return@BoxWithConstraints
            }
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val columns = ((maxWidth.value - 32f) / (104f * scale)).toInt().coerceIn(1,5)
            val favorites = browse.shortcuts
            val sectioned = filter == VaultFilter.All || filter == VaultFilter.Accounts
            val reduced = ui.appearance.reduced
            key(filter,query.isNotBlank()) {
                LazyColumn(Modifier.fillMaxSize(),state = scroll,contentPadding = PaddingValues(bottom = 12.dp)) {
                    if (browse.empty) item("empty") {
                        val empty = v.records.isEmpty()
                        Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp,vertical = 44.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(if (empty) Icons.Outlined.Key else Icons.Outlined.SearchOff,null,Modifier.size(54.dp),tint = colors.primary)
                            Gap(16)
                            Text(emptyVaultMessage(empty,filter,query),
                                style = type.headlineSmall,textAlign = TextAlign.Center)
                            Gap(10)
                            if (empty) TextButton(onClick = { activity.pick() }) { Text("Import backup") }
                            else TextButton(onClick = { search(""); change(VaultFilter.All) }) { Text(if (query.isBlank()) "Show all items" else "Clear search and filters") }
                        }
                    }
                    if (favorites.isNotEmpty()) {
                        item("pinned") { VaultHeading("Favorites") }
                        items((favorites.size + columns - 1) / columns,contentType = { "shortcuts" }) { row ->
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
                    if (!canChoose && browse.sections.isNotEmpty()) item("items") { VaultHeading(filter.title) }
                    for (section in browse.sections) {
                        val category = section.category
                        val folded = sectioned && category in collapsed
                        if (sectioned) item("section/${category.name}",contentType = "section") {
                            SectionHeader(section,folded,if (reduced) Modifier else Modifier.animateItem()) { toggle(category) }
                        }
                        if (!folded) items(section.rows,key = { it.key },contentType = { it is BrowseRow.Group }) { row ->
                            val animation = if (reduced) Modifier else Modifier.animateItem()
                            when (row) {
                                is BrowseRow.Single -> RecordRow(row.item,byId[row.item.providerId],row.item.id == selected,animation,open)
                                is BrowseRow.Group -> GroupRow(row.group,selected != null && groups.groupOf(selected) == row.group,
                                    animation,showGroup)
                            }
                        }
                    }
                    fun results(title: String, records: List<Record>) {
                        if (records.isEmpty()) return
                        item(title) { VaultHeading(title) }
                        items(records,key = { it.id },contentType = { "result" }) { item ->
                            RecordRow(item,byId[item.providerId],item.id == selected,Modifier,open)
                        }
                    }
                    results("Search results",browse.matches)
                    results("Linked services",browse.linked)
                }
            }
        }
        VaultDock(query,search,add)
    }
}

@Composable private fun VaultHeading(title: String) {
    Text(title,Modifier.padding(start = edge,end = edge,top = 10.dp,bottom = 6.dp)
        .semantics { heading() },style = type.headlineSmall)
}
