package app.priva.vault

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal class GroupMotion(val shared: SharedTransitionScope, val page: AnimatedVisibilityScope)
internal val LocalGroupMotion = staticCompositionLocalOf<GroupMotion?> { null }

@Composable private fun GroupMark(group: AccountGroup, large: Boolean) {
    val motion = LocalGroupMotion.current
    val size = if (large) 56.dp else 40.dp
    val modifier = if (motion == null || ui.appearance.reduced) Modifier else with(motion.shared) {
        Modifier.sharedElement(rememberSharedContentState(group.key),motion.page)
    }
    Box(modifier.size(size),contentAlignment = Alignment.Center) { ServiceMark(group.service,size) }
}

@Composable internal fun GroupRow(group: AccountGroup, selected: Boolean, modifier: Modifier, open: (Service) -> Unit) {
    val count = group.members.size
    Box(modifier.padding(horizontal = edge,vertical = 6.dp)) {
        Spacer(Modifier.matchParentSize().padding(horizontal = 10.dp).offset(y = 4.dp)
            .background(colors.surfaceContainerHigh,round))
        Row(Modifier.fillMaxWidth().raised(round,3).clip(round)
            .background(if (selected) colors.surfaceContainerHigh else colors.surface)
            .clickable(role = Role.Button) { open(group.service) }
            .padding(start = 16.dp,end = 16.dp,top = 14.dp,bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            GroupMark(group,false)
            Spacer(Modifier.width(14.dp))
            Text(group.service.name,Modifier.weight(1f),style = type.titleMedium.copy(fontSize = 18.sp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.frosted(CircleShape).defaultMinSize(minWidth = 36.dp,minHeight = 36.dp)
                .padding(horizontal = 10.dp,vertical = 4.dp)
                .clearAndSetSemantics { contentDescription = "$count accounts" },contentAlignment = Alignment.Center) {
                Text("$count",style = type.titleMedium,color = colors.onPrimaryContainer)
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null,tint = colors.onSurfaceVariant)
        }
    }
}

@Composable internal fun GroupPage(group: AccountGroup, groups: AccountGroups, positions: BrowsePositions, back: () -> Unit,
                                   add: () -> Unit, open: (String) -> Unit) {
    val session = vm
    val members = groups.sortedMembers(group)
    val name = group.service.name
    Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
        Top("Accounts",back) { Action(Icons.Outlined.Lock,"Lock now") { session.lock() } }
        LazyColumn(Modifier.weight(1f).widthIn(max = 580.dp).fillMaxWidth(),
            state = positions.stateFor(group.key),contentPadding = PaddingValues(horizontal = edge,vertical = 12.dp)) {
            item("header") {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp,bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(88.dp).raised(CircleShape,5).background(colors.surface,CircleShape),
                        contentAlignment = Alignment.Center) { GroupMark(group,true) }
                    Gap(10)
                    Text(name,Modifier.semantics { heading() },style = type.headlineMedium,textAlign = TextAlign.Center)
                    Note("${members.size} accounts")
                }
            }
            items(members,key = { it.id },contentType = { "member" }) { item ->
                MemberRow(item,groups.byId[item.providerId],groups.linkedCounts[item.id] ?: 0,open)
            }
        }
        val short = name.removeSuffix(" account")
        val label = if (short.length <= 18 && short.isNotBlank()) "Add $short account" else "Add account"
        Box(Modifier.padding(horizontal = 16.dp,vertical = 12.dp).widthIn(max = 560.dp).fillMaxWidth()
            .dockGlass().padding(10.dp)) {
            Primary(label,Icons.Outlined.Add,add)
        }
    }
}

@Composable private fun MemberRow(item: Record, provider: Record?, links: Int, open: (String) -> Unit) {
    val name = item.accountName(provider)
    Row(Modifier.padding(vertical = 5.dp).fillMaxWidth().raised(round,3).clip(round).background(colors.surface)
        .clickable(role = Role.Button) { open(item.id) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name,Modifier.weight(1f,false),style = type.titleMedium.copy(fontSize = 18.sp))
                if (item.favorite) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Filled.Star,"Favorite",Modifier.size(18.dp),tint = colors.primary)
                }
            }
            if (item.title != name && item.title != item.service.name && item.title != item.identifier) Note(item.title)
            if (item.identifier.isNotBlank() && item.identifier != name) Note(item.identifier)
            if (provider != null) {
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ServiceMark(provider.service,18.dp)
                    Note("Sign in with " + provider.service.name +
                        if (provider.identifier.isBlank() || provider.identifier == name) "" else " · " + provider.identifier)
                }
            }
            if (links > 0) Text(if (links == 1) "1 linked service" else "$links linked services",
                style = type.labelLarge,color = colors.primary)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null,tint = colors.onSurfaceVariant)
    }
}
