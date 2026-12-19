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
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.updateTransition
import androidx.navigation.NavController
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : SecureActivity() {
    override fun background() = session.background()
    @Composable override fun Screen() = Root()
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
}

abstract class SecureActivity : ComponentActivity() {
    @Composable protected abstract fun Screen()
    protected val session by viewModels<Session>()
    private lateinit var cover: PrivacyCover
    private var stopped = false
    protected open fun background() = session.lock()
    private var drawnUnlockPrompt = false
    private var drawnReveal: String? = null
    private var drawnGeneration = -1L
    private val composition get() =
        findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as? ComposeView
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { conceal(); session.lock() }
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
                    drawnUnlockPrompt = s.unlockPrompt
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
                        key(s.generation) { Screen() }
                    }
                }
            }
        }
        addContentView(cover, ViewGroup.LayoutParams(-1,-1))
        lifecycleScope.launch {
            var previous = session.now.generation
            session.ui.collect {
                if (previous != it.generation) {
                    previous = it.generation
                    conceal()
                    // A stopped composition won't collect state until the next
                    // start. Release its drafts and native inputs on expiry now.
                    if (stopped) discardContent()
                }
            }
        }
    }
    private fun discardContent() {
        drawnGeneration = -1
        composition?.disposeComposition()
    }
    private fun conceal() {
        if (::cover.isInitialized) {
            cover.visibility = View.VISIBLE
            composition?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        session.hide()
    }
    private fun showIfActive(focused: Boolean = hasWindowFocus()) {
        if (!::cover.isInitialized) return
        if (cover.isVisible) session.checkExpiry()
        val current = session.now
        if (drawnGeneration != current.generation ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            conceal()
            return
        }
        // Android can return the fingerprint result before it restores focus.
        // Keep only the already-drawn, empty unlock form through that handoff.
        if (this is MainActivity && drawnUnlockPrompt && current.unlockPrompt &&
            (session.biometricPending || current.operation == Operation.BiometricOpen)) {
            composition?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            cover.visibility = View.GONE
            return
        }
        if (!focused || session.biometricPending || current.operation == Operation.Refresh) {
            conceal()
            return
        }
        if (drawnReveal == null && session.now.reveal == null) {
            composition?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            cover.visibility = View.GONE
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            showIfActive(false)
        } else {
            session.checkExpiry()
            cover.post { showIfActive() }
        }
    }
    override fun onUserInteraction() { super.onUserInteraction(); session.interact() }
    override fun onPause() { conceal(); super.onPause() }
    override fun onStart() {
        session.checkExpiry()
        stopped = false
        super.onStart()
        composition?.takeIf { it.isAttachedToWindow }?.createComposition()
    }
    override fun onStop() {
        if (!isChangingConfigurations) {
            conceal()
            stopped = true
            background()
            if (session.now.vault == null || drawnGeneration != session.now.generation) discardContent()
        }
        super.onStop()
    }
    override fun onResume() {
        super.onResume()
        if (getSystemService(KeyguardManager::class.java).isDeviceLocked) session.lock()
        else session.foreground()
        cover.post { showIfActive() }
    }
    override fun onDestroy() { unregisterReceiver(screenOff); super.onDestroy() }
}

@Composable fun Root() {
    val s = ui
    Box(Modifier.fillMaxSize().vaultCanvas()) {
        if (s.vault != null && s.incoming == null) VaultNavigation(s.vault)
        else ScreenFrame {
            when {
                s.exists && s.vault == null -> Locked()
                s.incoming != null -> Restore()
                else -> Welcome()
            }
        }
    }
}

@Composable internal fun ScreenFrame(
    blocked: Boolean = false, aboveDock: Boolean = false, content: @Composable () -> Unit
) {
    val state = ui
    val shield = if (blocked) Modifier.clearAndSetSemantics { }.focusProperties { canFocus = false }
        else Modifier
    // Feedback is a sibling of the entire page. Its size never enters page layout.
    Box(shield.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Box(if (!state.busy) Modifier else Modifier.clearAndSetSemantics { }.focusProperties { canFocus = false }) {
            CompositionLocalProvider(LocalModalBlocked provides (blocked || state.busy),content = content)
        }
        if (state.operation != null) {
            Box(Modifier.matchParentSize().clickable(interactionSource = null,indication = null) {}
                .clearAndSetSemantics { })
            Working(state.operation,aboveDock)
            BackHandler {}
        } else if (!blocked) {
            key(state.generation) { FeedbackHost(aboveDock) }
        }
    }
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
    val groups = remember(v.records) { AccountGroups(v.records) }
    // Only a single group can sit between Home and details. Never persist its name.
    var activeService by remember { mutableStateOf<Service?>(null) }
    val sheet = remember { MutableTransitionState(false) }
    val activity = LocalActivity.current as MainActivity
    val focus = LocalFocusManager.current
    var pending by remember { mutableStateOf<ConfirmationDialog?>(null) }
    // A destructive or copy confirmation is never an outstanding authorization
    // after the user switches away. Keep any underlying ordinary draft.
    DisposableEffect(activity) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _,event ->
            if (event == Lifecycle.Event.ON_STOP) pending = null
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    fun prepareModal() {
        session.hide()
        session.clearFeedback()
        focus.clearFocus(force = true)
        // The native password EditText can leave the IME up after Compose
        // clears focus. Dismiss it in the same window before showing a modal.
        val window = activity.window
        WindowCompat.getInsetsController(window,window.decorView).hide(WindowInsetsCompat.Type.ime())
    }
    fun ask(dialog: ConfirmationDialog) {
        if (pending != null || session.now.busy || session.now.offerBio) return
        prepareModal()
        pending = dialog
    }
    val offer = remember(activity,session) {
        ConfirmationDialog("Enable biometric unlock?","You can use biometrics on this phone to unlock Priva. Keep your vault passphrase in case biometrics are unavailable.",
            "Enable","Maybe later") { session.biometric(activity,enroll = true) }
    }
    val dialog = if (ui.offerBio) offer else pending
    val confirmation = updateTransition(dialog != null,label = "Confirmation")
    val blocked = sheet.targetState || !sheet.isIdle || confirmation.currentState || confirmation.targetState
    // Only committed navigation changes the trail. A cancelled Back preview
    // keeps both visits, and locking discards the entire unlocked tree.
    val trail = remember(nav) { mutableListOf<DetailVisit>() }
    // Track the actual route, so its disposal cannot clear a newer detail.
    DisposableEffect(nav) {
        var previous = nav.currentBackStackEntry
        val listener = NavController.OnDestinationChangedListener { controller,destination,args ->
            // Clear page errors on committed moves, including system Back. A
            // cancelled preview and the initial listener callback keep them.
            val current = controller.currentBackStackEntry
            if (previous != null && previous !== current) session.error(null)
            previous = current
            pending = null
            if (destination.route == "home") activeService = null
            session.hide()
            session.sensitivePage = destination.route in setOf("change","export")
            session.detail = if (destination.route == "detail/{id}") args?.getString("id") else null
            if (destination.route == "home" || destination.route == "group") trail.clear()
            session.detail?.let { id ->
                val index = trail.indexOfFirst { it.id == id }
                if (index < 0) trail.add(DetailVisit(id)) else trail.subList(index + 1,trail.size).clear()
            }
        }
        nav.addOnDestinationChangedListener(listener)
        onDispose { nav.removeOnDestinationChangedListener(listener); session.detail = null }
    }
    var query by remember { mutableStateOf("") }
    // Keep all organization state inside the unlocked navigation session.
    val categories = remember(groups) { VaultFilter.accountCategories(v.records) }
    var tab by remember { mutableStateOf(VaultFilter.All) }
    var accountFilter by remember { mutableStateOf(VaultFilter.Accounts) }
    val resolved = accountFilter.resolve(categories)
    LaunchedEffect(resolved) { if (accountFilter != resolved) accountFilter = resolved }
    val filter = if (tab == VaultFilter.Accounts) resolved else tab
    fun select(option: VaultFilter) {
        // Reopening Accounts restores its category. Choosing All categories
        // or tapping Accounts while already there clears the category.
        if (option.tab == VaultFilter.Accounts && tab == VaultFilter.Accounts) accountFilter = option
        tab = option.tab
    }
    var collapsed by remember { mutableStateOf(emptySet<VaultFilter>()) }
    val startId = ui.returnId
    fun go(route: String) {
        if (route == "generator") prepareModal() else session.hide()
        nav.navigate(route) { launchSingleTop = true }
    }
    // The save/delete callbacks run before recomposition sees the new vault.
    fun currentGroup(): AccountGroup? {
        val service = activeService ?: return null
        val records = session.now.vault?.records ?: v.records
        return (if (records === v.records) groups else AccountGroups(records)).find(service)
    }
    fun back() {
        session.hide()
        if (nav.previousBackStackEntry?.destination?.route == "group" && currentGroup() == null)
            nav.popBackStack("home",false)
        else nav.popBackStack()
    }
    fun showGroup(service: Service) {
        session.hide()
        activeService = service
        nav.navigate("group") { popUpTo("home") }
    }
    fun open(id: String) {
        session.hide()
        val returnToGroup = currentGroup()?.members?.any { it.id == id } == true
        if (!returnToGroup) activeService = null
        trail.clear()
        nav.navigate("detail/$id") { popUpTo(if (returnToGroup) "group" else "home"); launchSingleTop = true }
    }
    fun followLink(id: String) {
        session.hide()
        // A shortcut can jump several levels back to an account already open.
        val index = trail.indexOfFirst { it.id == id }
        if (index < 0) nav.navigate("detail/$id")
        else repeat(trail.lastIndex - index) { nav.popBackStack() }
    }
    LaunchedEffect(Unit) { if (startId != null && nav.currentDestination?.route == "home") go("detail/$startId") }
    val wide = LocalWindowInfo.current.containerDpSize.width >= 840.dp
    val grouped = ui.appearance.groupAccounts
    val positions = remember(groups,grouped) { BrowsePositions() }
    val results = remember(groups,query,filter,grouped) {
        groups.organize(filter,grouped,query,session::matchesOwn)
    }
    @Composable fun ListPane(selected: String? = null) {
        Home(v,groups,::showGroup,results,positions,query,{ query = it },filter,categories,::select,
            collapsed,{ collapsed = if (it in collapsed) collapsed - it else collapsed + it },selected,{
            prepareModal()
            sheet.targetState = true
        },::go,::open)
    }
    val motion = pageMotion()
    val current by nav.currentBackStackEntryAsState()
    Box(Modifier.fillMaxSize()) {
        ScreenFrame(blocked = blocked,aboveDock = wide || current?.destination?.route in listOf("home","group","edit/{id}","new/{type}","link/{id}","addMember")) {
            SharedTransitionLayout {
                val shared = this
                NavHost(nav,startDestination = "home",enterTransition = { motion.enter() },
                    exitTransition = { motion.exit() },popEnterTransition = { motion.enter(back = true) },
                    popExitTransition = { motion.exit(back = true) },
                    predictivePopEnterTransition = { edge -> motion.enter(back = true,edge = edge) },
                    predictivePopExitTransition = { edge -> motion.exit(back = true,edge = edge) }) {
                    composable("home") { entry ->
                        CompositionLocalProvider(LocalGroupMotion provides remember(entry) { GroupMotion(shared,this) }) {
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
                                        if (results.empty) {
                                            Text("No item selected", style = type.headlineSmall)
                                            Note("Change your search or clear the filters.")
                                        } else {
                                            Text("Select an item", style = type.headlineSmall)
                                            Note("Choose an account or developer secret to see its details here.")
                                        }
                                    }
                                }
                            } else ListPane()
                        }
                    }
                    composable("group") { entry ->
                        val service = remember(entry) { activeService }
                        val group = service?.let(groups::find)
                        if (group == null) {
                            // Removing or moving the penultimate member dissolves the group.
                            LaunchedEffect(entry) { if (nav.currentBackStackEntry == entry) back() }
                        } else CompositionLocalProvider(LocalGroupMotion provides remember(entry) { GroupMotion(shared,this) }) {
                            GroupPage(group,groups,positions,::back,{ go("addMember") },::open)
                        }
                    }
                    composable("addMember") { entry ->
                        val service = remember(entry) { activeService } ?: return@composable
                        Editor(null,false,::back,::open,::ask,initialService = service)
                    }
                    composable("detail/{id}") { entry ->
                        val item = groups.byId[entry.arguments?.getString("id")]
                            ?: return@composable
                        // An outgoing entry may still draw after its visit is popped.
                        val visit = remember(entry) { trail.lastOrNull { it.id == item.id } ?: DetailVisit(item.id) }
                        Row {
                            if (wide) {
                                Box(Modifier.weight(1f)) { ListPane(item.id) }
                                VerticalDivider()
                            }
                            Box(Modifier.weight(1.1f)) { Detail(item,visit,::back,{ go("edit/" + item.id) },{ go("backup") },::ask,
                                ::followLink) { go("link/" + item.id) } }
                        }
                    }
                    composable("new/{type}") { Editor(null,it.arguments?.getString("type") == "developer",::back,::open,::ask) }
                    composable("link/{id}") { entry ->
                        val provider = groups.byId[entry.arguments?.getString("id")]?.takeIf { it.canProvide } ?: return@composable
                        Editor(null,false,::back,::open,::ask,provider)
                    }
                    composable("edit/{id}") { entry ->
                        val item = groups.byId[entry.arguments?.getString("id")] ?: return@composable
                        Editor(item,item.dev,::back,::open,::ask)
                    }
                    composable("generator") { GeneratorPage(back = ::back,ask = ::ask) }
                    composable("settings") { Settings(::back,::go) }
                    composable("autofill") { PasswordSettings(::back) }
                    composable("security") { Security(::back,::go) }
                    composable("change") { ChangePass(::back) }
                    composable("appearance") { AppearancePage(::back) }
                    composable("backup") { BackupPage(v,::back,::go) }
                    composable("export") { Export(::back) }
                    composable("help") { Help(::back,::go) }
                    composable("licenses") { Licenses(::back) }
                }
            }
        }
        AddSheet(sheet,::go)
        ConfirmationHost(confirmation,dialog) { request,action ->
            // Resolve each request at most once, including during its exit.
            if (request === offer && session.now.offerBio) {
                if (action == null) session.declineBiometrics() else action()
            } else if (request === pending) {
                pending = null
                action?.invoke()
            }
        }
    }
}
