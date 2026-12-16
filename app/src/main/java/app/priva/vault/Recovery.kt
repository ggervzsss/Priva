@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.priva.vault

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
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
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable fun BackupPage(v: Vault,back: () -> Unit,go: (String) -> Unit) {
    val activity = LocalActivity.current as MainActivity
    Page("Backup & restore",back) {
        Column(Modifier.fillMaxWidth().frosted(RoundedCornerShape(24.dp)).padding(18.dp)) {
            Icon(Icons.Outlined.Backup,null,Modifier.size(32.dp),tint = colors.primary)
            Gap()
            Text(if (v.revision != v.backedUp) "Changes since last backup" else "No changes since last backup",
                style = type.titleLarge,modifier = Modifier.semantics { heading() })
            Gap(6)
            Note(v.lastExport?.let { "Last verified backup on " + localTime(it) } ?: "No verified backup on this device.")
        }
        Gap(24)
        Panel {
            Option(Icons.Outlined.SaveAlt,"Export encrypted backup","Save a snapshot to Downloads/Priva.") { go("export") }
            Option(Icons.Outlined.FileOpen,"Import backup","Review items before merging. You’ll need to unlock again.") { activity.pick() }
        }
        Gap()
        Note("Existing backups keep their original passphrases when you change the vault passphrase.")
        if (v.records.any { it.appPin != null }) {
            Gap()
            Note("App links require Priva 1.3.0 or newer to restore.")
        } else if (v.records.any { it.needsV2 }) {
            Gap()
            Note("This backup requires Priva 1.1.0 or newer to restore.")
        }
        Heading("Moving phones?")
        Text("Copy the file by cable or USB storage to local Downloads. On the new phone, open Priva and choose Restore backup. Changes on either device won’t update the other.")
        Gap()
        Note("Uninstalling Priva or clearing its data can remove your vault. Open and check your entries on the new phone first.")
    }
}

@Composable fun Export(back: () -> Unit) {
    val session = vm
    var pass by remember { mutableStateOf<String?>(null) }
    var verified by remember { mutableStateOf(false) }
    val name = remember { "Priva-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".priva.json" }
    DisposableEffect(Unit) { onDispose { session.forgetVerification() } }
    Step((verified && ui.verified) to (pass != null)) {
        Page("Export encrypted backup",back) {
            when {
                !verified || !ui.verified -> {
                    Heading("Verify your identity")
                    Text("This backup is a snapshot. Future edits won’t update the file.")
                    Gap(22)
                    Verify("Verify") { verified = true; pass = null }
                }
                pass == null -> {
                    Heading("Protect the file")
                    Text("Choose a unique phrase and keep it apart from the file. If you forget this passphrase, Priva can’t recover this backup.")
                    Gap(22)
                    PairFields("Backup passphrase","Continue") { pass = it }
                }
                else -> {
                    Heading("Downloads/Priva")
                    Text(name,style = type.titleMedium)
                    Gap()
                    Text("This device will hold an encrypted copy. File managers and other tools may sync shared folders.")
                    Gap(24)
                    Primary("Save and verify") { session.export(pass!!,name,back) }
                    Gap()
                    Alternative("Cancel",back)
                }
            }
        }
    }
}
@Composable fun Restore() {
    val session = vm
    val s = ui
    val backup = s.backup
    BackHandler { session.cancelImport() }
    Step((backup != null) to s.restoreNew) {
        when {
            backup == null -> Page(if (s.exists) "Import backup" else "Restore backup",session::cancelImport) {
                var pass by remember { mutableStateOf("") }
                Heading("Open encrypted file")
                Text("Enter the backup passphrase you chose when exporting this file.")
                Gap(18)
                SecretField("Backup passphrase",pass,"backup") { pass = it }
                Gap(20)
                Primary("Open backup") { session.inspect(pass) }
                Gap()
                Alternative("Cancel",session::cancelImport)
            }
            s.restoreNew -> Page("Restore vault",session::cancelImport) {
                Heading("Choose a new vault passphrase")
                Text("This unlocks the new vault on this device. The original backup stays unchanged.")
                Gap(18)
                PairFields("New vault passphrase","Restore vault",session::create)
            }
            else -> ReviewBackup(s.vault,backup)
        }
    }
}
@Composable fun ReviewBackup(v: Vault?, backup: Backup) {
    val session = vm
    val plan = remember(v,backup) { Merge(v ?: Vault(),backup) }
    val choices = remember(plan) { plan.rows.map { it.default }.toMutableStateList() }
    val count = counts(choices)
    val issue = plan.linkIssue(choices)
    val local = remember(v) { v?.records.orEmpty().associateBy { it.id } }
    Column {
        Top("Review backup",session::cancelImport)
        LazyColumn(Modifier.fillMaxSize(),contentPadding = PaddingValues(edge),verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(localTime(backup.exportedAt),style = type.titleLarge)
                Gap(6)
                Note(backup.records.size.toString() + " items in this backup")
                Gap()
                if (v != null) Text("Items missing from this backup stay on your phone. Importing can bring back deleted items.")
                Gap()
                Text(count,style = type.titleMedium)
            }
            itemsIndexed(plan.rows,key = { _,row -> row.incoming.id }) { index,row ->
                Panel {
                    val r = row.incoming
                    Row(Modifier.padding(16.dp),verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ServiceMark(r.service)
                        Summary(r,Modifier.weight(1f),plan.incomingById[r.providerId])
                    }
                    if (r.signIn == SignIn.Identity) Box(Modifier.padding(start = 16.dp,bottom = 8.dp)) {
                        Note("Identity only · No password saved")
                    }
                    if (v != null) when {
                        row.identical -> Box(Modifier.padding(16.dp)) { Note("Identical item. Skipped.") }
                        row.current != null -> {
                            HorizontalDivider()
                            Column(Modifier.padding(16.dp)) {
                                Note("On this phone")
                                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ServiceMark(row.current.service)
                                    Summary(row.current,Modifier.weight(1f),local[row.current.providerId])
                                }
                                if (row.identityChanged) Note("The linked identity differs between this phone and the backup.")
                                else if (row.current.signIn == SignIn.Password && !row.current.dev && r.signIn != SignIn.Password)
                                    Note("Using the backup replaces your saved password with a passwordless entry.")
                                else Note("The contents differ. Secret values stay hidden.")
                            }
                            val options = listOf(Choice.Skip,Choice.Replace,Choice.Both)
                            Radios(listOf("Keep current","Use backup","Keep both"),options.indexOf(choices[index])) {
                                choices[index] = options[it]
                            }
                        }
                        else -> {
                            if (row.similar != null) Box(Modifier.padding(horizontal = 16.dp)) {
                                Note("Similar to " + row.similar.title + " / " + row.similar.summary + ". This will be a separate item.")
                            }
                            Toggle("Add this item",choices[index] == Choice.Add) { choices[index] = if (it) Choice.Add else Choice.Skip }
                        }
                    }
                }
            }
            item {
                Text(count,style = type.titleMedium)
                Gap(16)
                if (issue != null) Problem(issue)
                else Primary(if (v == null) "Continue" else "Confirm import") { session.merge(plan,choices.toList()) }
                Gap()
                Alternative("Cancel",session::cancelImport)
            }
        }
    }
}
