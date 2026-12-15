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
import android.app.KeyguardManager
import android.content.*
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val session by viewModels<Session>()
    private lateinit var cover: PrivacyCover
    private var focusedModal: View? = null
    private var drawnReveal: String? = null
    private var drawnGeneration = -1L
    private val composition get() =
        findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as? ComposeView
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { conceal(); session.lock() }
    }
    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (session.picking) {
            val uri = if (result.resultCode == RESULT_OK) Picker.selected(result.data) else null
            session.selected(uri,uri == null && result.resultCode == RESULT_OK)
        }
    }
    fun pick() {
        session.picking = true
        session.lock()
        try { picker.launch(Picker.request()) }
        catch (_: Exception) { session.selected(null,true) }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.setHideOverlayWindows(true)
        super.onCreate(savedInstanceState)
        setRecentsScreenshotEnabled(false)
        enableEdgeToEdge()
        window.decorView.apply {
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
        }
        registerReceiver(screenOff,IntentFilter(Intent.ACTION_SCREEN_OFF),RECEIVER_NOT_EXPORTED)
        cover = PrivacyCover(this)
        setContent {
            val s by session.ui.collectAsStateWithLifecycle()
            PrivaTheme(s.appearance) {
                val light = !dark
                val top = colors.background.toArgb()
                val bottom = if (s.appearance.solid) top else colors.surfaceContainerHigh.toArgb()
                SideEffect {
                    cover.setPalette(top,bottom)
                    drawnReveal = s.reveal
                    drawnGeneration = s.generation
                    WindowCompat.getInsetsController(window,window.decorView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                    if (s.generation == session.now.generation) showIfActive()
                }
                CompositionLocalProvider(LocalSession provides session, LocalUi provides s) {
                    Surface(Modifier.fillMaxSize(),color = colors.background,contentColor = colors.onBackground) {
                        key(s.generation) { Root() }
                    }
                }
            }
        }
        addContentView(cover, ViewGroup.LayoutParams(-1,-1))
        lifecycleScope.launch {
            var previous = session.now.generation
            session.ui.collect {
                if (previous != it.generation) { previous = it.generation; conceal() }
            }
        }
    }
    private fun conceal() {
        if (::cover.isInitialized) cover.visibility = View.VISIBLE
        session.hide()
    }
    private fun modalHasFocus() = focusedModal?.let { it.isAttachedToWindow && it.hasWindowFocus() } == true

    internal fun modalFocus(root: View, focused: Boolean) {
        if (root === window.decorView) return
        if (focused) {
            focusedModal = root
            session.checkExpiry()
            session.hide()
            cover.post { showIfActive() }
        } else if (focusedModal === root) {
            focusedModal = null
            if (!hasWindowFocus()) conceal()
        }
    }

    private fun showIfActive() {
        if (!::cover.isInitialized || drawnGeneration != session.now.generation ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            getSystemService(KeyguardManager::class.java).isDeviceLocked) return
        if (hasWindowFocus() || (modalHasFocus() && drawnReveal == null && session.now.reveal == null))
            cover.visibility = View.GONE
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            if (modalHasFocus() && drawnReveal == null) session.hide() else conceal()
        } else {
            session.checkExpiry()
            cover.post { showIfActive() }
        }
    }
    override fun onUserInteraction() { super.onUserInteraction(); session.interact() }
    override fun onPause() { conceal(); super.onPause() }
    override fun onStart() {
        super.onStart()
        composition?.takeIf { it.isAttachedToWindow }?.createComposition()
    }
    override fun onStop() {
        if (!isChangingConfigurations) {
            session.lock()
            composition?.disposeComposition()
        }
        super.onStop()
    }
    override fun onResume() {
        super.onResume()
        if (getSystemService(KeyguardManager::class.java).isDeviceLocked) session.lock()
        session.checkExpiry()
        cover.post { showIfActive() }
    }
    override fun onDestroy() { unregisterReceiver(screenOff); super.onDestroy() }
}

@Composable fun Root() {
    val s = ui
    val session = vm
    val activity = LocalActivity.current as MainActivity
    Column(Modifier.fillMaxSize().vaultCanvas().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (s.error != null || s.notice != null) {
            val error = s.error != null
            Surface(color = if (error) colors.errorContainer else colors.primaryContainer) {
                Row(Modifier.fillMaxWidth().heightIn(max = 144.dp).verticalScroll(rememberScrollState()).padding(start = edge),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(s.error ?: s.notice.orEmpty(),Modifier.weight(1f).padding(vertical = 10.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },style = type.bodyMedium)
                    Action(Icons.Outlined.Close,"Dismiss",LocalContentColor.current) { session.dismiss() }
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when {
                s.exists && s.vault == null -> Locked()
                s.incoming != null -> Restore()
                s.vault == null -> Welcome()
                else -> VaultNavigation(s.vault)
            }
            if (s.busy) {
                Box(Modifier.matchParentSize().clickable(interactionSource = null,indication = null) {})
                BackHandler {}
            }
        }
    }
    if (s.offerBio) Confirm("Unlock with biometrics?","You can still use your vault passphrase.",
        "Enable","Maybe later",session::dismiss) { session.biometric(activity,enroll = true) }
}

@Composable fun VaultNavigation(v: Vault) {
    val session = vm
    // A cold process must never restore the previous back stack from the Activity bundle.
    val context = LocalContext.current
    val nav = remember {
        androidx.navigation.NavHostController(context).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            navigatorProvider.addNavigator(DialogNavigator())
        }
    }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) }
    val startId = ui.returnId
    fun go(route: String) {
        session.hide()
        session.error(null)
        nav.navigate(route) { launchSingleTop = true }
    }
    fun back() { session.hide(); session.error(null); nav.popBackStack() }
    fun home() { session.hide(); nav.popBackStack("home",false) }
    fun open(id: String) {
        home()
        go("detail/$id")
    }
    LaunchedEffect(Unit) { if (startId != null && nav.currentDestination?.route == "home") go("detail/$startId") }
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    val results = remember(v.records,query,filter) {
        val q = query.trim().lowercase()
        v.records.filter { session.matches(it,q) && when (filter) {
            1 -> !it.dev
            2 -> it.dev
            3 -> it.favorite
            else -> true
        } }.sortedBy { it.title.lowercase() }.partition { it.favorite }
    }
    @Composable fun ListPane(selected: String? = null) {
        Home(v,results,query,{ query = it },filter,{ filter = it },selected,::go,::open)
    }
    NavHost(nav,startDestination = "home",enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }) {
        composable("home") {
            if (wide && v.records.isEmpty()) {
                Box(Modifier.fillMaxSize(),contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 580.dp)) { ListPane() }
                }
            } else if (wide) Row {
                Box(Modifier.weight(1f)) { ListPane() }
                VerticalDivider()
                Box(Modifier.weight(1.1f).fillMaxHeight(),contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Mark(60.dp); Gap()
                        if (results.first.isEmpty() && results.second.isEmpty()) {
                            Text("No item selected", style = type.headlineSmall)
                            Note("Change your search or clear the filters.")
                        } else {
                            Text("Select an item", style = type.headlineSmall)
                            Note("Your details will appear here.")
                        }
                    }
                }
            } else ListPane()
        }
        composable("detail/{id}") { entry ->
            val item = v.records.find { it.id == entry.arguments?.getString("id") } ?: return@composable
            DisposableEffect(item.id) {
                session.detail = item.id
                onDispose { session.detail = null; session.hide() }
            }
            Row {
                if (wide) {
                    Box(Modifier.weight(1f)) { ListPane(item.id) }
                    VerticalDivider()
                }
                Box(Modifier.weight(1.1f)) { Detail(item,::back,{ go("edit/" + item.id) },{ go("backup") }) }
            }
        }
        composable("new/{type}") { Editor(null,it.arguments?.getString("type") == "developer",::back,::open) }
        composable("edit/{id}") { entry ->
            val item = v.records.find { it.id == entry.arguments?.getString("id") } ?: return@composable
            Editor(item,item.dev,::back,::open)
        }
        composable("settings") { Settings(::back,::go) }
        composable("security") { Security(::back,::go) }
        composable("change") { ChangePass(::back) }
        composable("appearance") { AppearancePage(::back) }
        composable("backup") { BackupPage(v,::back,::go) }
        composable("export") { Export(::back) }
        composable("help") { Help(::back,::go) }
        composable("licenses") { Licenses(::back) }
    }
}
