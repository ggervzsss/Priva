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
@Composable fun Detail(item: Record, back: () -> Unit, edit: () -> Unit, backup: () -> Unit) {
    val session = vm
    var delete by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val reminder = ui.reminder
    fun copy(text: String) {
        if (session.warned) session.copy(text)
        else pending = { session.copy(text) }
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
        LazyColumn(Modifier.fillMaxSize(),contentPadding = PaddingValues(start = edge,end = edge,top = 14.dp,bottom = 48.dp),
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
            } else item {
                val account = item.title + ", " + item.summary
                Panel {
                    ValueLine("Email or username",item.identifier,"Copy identifier for $account",null,::copy)
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp),color = colors.outlineVariant)
                    ValueLine("Password",item.password,"Copy password for $account","detail",::copy)
                }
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
                TextButton(onClick = { session.hide(); delete = true }) {
                    Icon(Icons.Outlined.DeleteOutline,null,tint = colors.error)
                    Spacer(Modifier.width(8.dp))
                    Text(if (item.dev) "Delete group" else "Delete account",color = colors.error)
                }
            }
        }
    }
    if (delete) Confirm("Delete “" + item.title + "”?",item.summary +
        "\n\nThis can’t be undone. Older backups keep their copies.","Delete","Cancel",{ delete = false },true) {
        delete = false
        session.delete(item.id,back)
    }
    pending?.let { action -> Confirm("Before you copy",clipHelp,"Copy","Cancel",{ pending = null }) {
        pending = null
        action()
    } }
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
