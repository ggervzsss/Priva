package app.priva.vault

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.priva.vault.icons.Layers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AppChoice(val pkg: String, val name: String)

private fun String?.displayName() = this?.takeIf { it.length <= 60 && safeIdentifier(it) } ?: "Android app"

private fun Context.launcherApps(): List<AppChoice> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(intent,PackageManager.ResolveInfoFlags.of(0))
        .distinctBy { it.activityInfo.packageName }
        .filterNot { it.activityInfo.packageName in setOf(packageName,CHROME) }
        .map { app ->
            val name = runCatching { app.loadLabel(packageManager).toString() }.getOrNull()
            AppChoice(app.activityInfo.packageName,name.displayName())
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app: AppChoice -> app.name }.thenBy { it.pkg })
}

@Composable private fun AppIcon(pkg: String) {
    val pm = LocalContext.current.packageManager
    val size = with(LocalDensity.current) { 44.dp.roundToPx() }
    val icon by produceState<ImageBitmap?>(null,pkg,size) {
        value = withContext(Dispatchers.IO) {
            runCatching { pm.getApplicationIcon(pkg).toBitmap(size,size).asImageBitmap() }.getOrNull()
        }
    }
    Box(Modifier.size(44.dp),contentAlignment = Alignment.Center) {
        icon?.let { Image(it,null,Modifier.fillMaxSize()) } ?: Icon(Icons.Outlined.Layers,null,tint = colors.primary)
    }
}

@Composable internal fun LinkedApp(pin: String, unlink: () -> Unit) {
    val context = LocalContext.current
    val pkg = pin.substringBefore('/')
    val label by produceState<String?>(null,pin) {
        value = withContext(Dispatchers.IO) {
            if (context.installedPin(pkg) != pin) appVerificationIssue
            else runCatching {
                context.packageManager.getApplicationInfo(pkg,PackageManager.ApplicationInfoFlags.of(0))
                    .loadLabel(context.packageManager).toString()
            }.getOrNull().displayName()
        }
    }
    Panel {
        Row(Modifier.padding(start = 16.dp,end = 16.dp,top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AppIcon(pkg)
            Column(Modifier.weight(1f)) {
                Text(label ?: "Linked app",style = type.titleMedium)
                Note(pkg)
            }
        }
        TextButton(onClick = unlink,modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp)) {
            Text("Unlink app")
        }
    }
}

@Composable internal fun AppPicker(
    back: () -> Unit, ask: (ConfirmationDialog) -> Unit, link: (String) -> Unit
) {
    val context = LocalContext.current
    val session = vm
    var reload by remember { mutableIntStateOf(0) }
    val result by produceState<Result<List<AppChoice>>?>(null,reload) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { context.launcherApps() } }
    }
    var query by remember { mutableStateOf("") }
    val apps = result?.getOrNull()
    val filtered = remember(apps,query) {
        val q = query.trim()
        apps.orEmpty().filter { it.pkg.contains(q,true) || it.name.contains(q,true) }
    }
    val state = rememberLazyListState()
    LaunchedEffect(query) { state.scrollToItem(0) }
    fun review(app: AppChoice) {
        val selected = context.installedPin(app.pkg)
        if (selected == null || !validPin(selected)) {
            session.error("Couldn’t verify this app. Check that it’s installed and try again.")
            return
        }
        ask(ConfirmationDialog("Link this app?",
            "${app.name}\n${app.pkg}\n\nOnly link an app you trust. After you save the account, Priva can offer this password in the app. You’ll need to unlock Priva to fill it in.",
            "Link app","Cancel") {
            if (context.installedPin(app.pkg) == selected) link(selected)
            else session.error("The app changed or is unavailable. Check it before linking.")
        })
    }
    Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
        Top("Link an app",back)
        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = edge,vertical = 12.dp)) {
            Search(query,"Search installed apps") { query = it }
        }
        LazyColumn(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth(),state = state,
            contentPadding = PaddingValues(start = edge,end = edge,bottom = edge)) {
            when {
                result == null -> item { LoadingRows("Loading installed apps",apps = true) }
                apps == null -> item {
                    Problem("Couldn’t load your installed apps.")
                    Alternative("Try again") { reload++ }
                }
                filtered.isEmpty() -> item {
                    Heading(if (apps.isEmpty()) "No available apps" else "No matching apps")
                    Note("Only apps with a launcher icon appear here. For Chrome, use the Website field.")
                    if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Show all apps") }
                }
                else -> {
                    item {
                        Note("Check the app name and the package name below it. For Chrome, use the Website field.")
                        Heading(when {
                            filtered.size == 1 -> "1 app"
                            else -> "${filtered.size} apps"
                        })
                    }
                    items(filtered,key = { it.pkg }) { app ->
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { review(app) }
                            .padding(vertical = 14.dp),verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            AppIcon(app.pkg)
                            Column(Modifier.weight(1f)) {
                                Text(app.name,style = type.titleMedium)
                                Note(app.pkg)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null,tint = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
