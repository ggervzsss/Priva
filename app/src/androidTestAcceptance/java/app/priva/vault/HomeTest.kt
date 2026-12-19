package app.priva.vault

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.math.roundToInt

class HomeTest {
    @Test fun positionsWithinSession() {
        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val rows = List(45) { i ->
            val title = "Library ${100+i}"
            Record(title = title,serviceId = "custom",serviceName = title,identifier = "demo",password = "synthetic")
        } + List(30) { i ->
            Record(title = "Google",serviceId = "google",serviceName = "Google",label = "Member ${100+i}",
                identifier = "demo$i",password = "synthetic")
        }
        val data = mutableStateOf<Vault?>(Vault(rows))
        rule.runOnUiThread {
            rule.activity.setContent {
                val state = Ui(true,Appearance("Light"),vault = data.value)
                CompositionLocalProvider(LocalSession provides session,LocalUi provides state) {
                    PrivaTheme(state.appearance) { Surface(Modifier.fillMaxSize()) { Root() } }
                }
            }
        }
        fun tab(label: String) = rule.onNode(hasText(label) and isSelectable()).performClick()
        fun top(label: String) = rule.onNodeWithText(label).assertIsDisplayed().getUnclippedBoundsInRoot().top
        fun scroll(index: Int) = rule.onNode(hasScrollToIndexAction()).performScrollToIndex(index)
        fun group() = rule.onNodeWithContentDescription("30 accounts").performClick()
        fun back() = rule.onNodeWithContentDescription("Back").performClick()
        scroll(22)
        val all = top("Library 119")
        tab("Accounts")
        group()
        scroll(16)
        val member = top("Member 116")
        back()
        group()
        assertEquals(member,top("Member 116"))
        back()
        rule.onNodeWithText("All categories").performClick()
        rule.onNode(hasText("Other accounts") and isSelectable()).performClick()
        scroll(28)
        val category = top("Library 129")
        tab("All")
        assertEquals(all,top("Library 119"))
        tab("Accounts")
        rule.onNodeWithContentDescription("Clear category").assertIsDisplayed()
        assertEquals(category,top("Library 129"))
        rule.onNodeWithContentDescription("Clear category").performClick()
        rule.onNodeWithContentDescription("30 accounts").assertIsDisplayed()
        rule.runOnIdle { data.value = null }
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
        rule.runOnIdle { data.value = Vault(rows) }
        rule.onNodeWithText("All").assertIsSelected()
        rule.onNodeWithText("Browse").assertIsDisplayed()
        group()
        rule.onNodeWithText("Member 100").assertIsDisplayed()
    }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == QA_ID)
    }

    private fun render(name: String) {
        rule.waitForIdle()
        val image = rule.runOnIdle {
            val window = rule.activity.window
            check(window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
            val root = rule.activity.findViewById<View>(android.R.id.content)
            Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
        }
        File(context.cacheDir,"home-$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        image.recycle()
    }

    @Test fun backupWording() {
        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val google = samples().first()
        val github = Record(serviceId = "github",serviceName = "GitHub",title = "GitHub",
            signIn = SignIn.Provider,providerId = google.id)
        val renderAccount = Record(serviceId = "render",serviceName = "Render",title = "Render",
            signIn = SignIn.Provider,providerId = github.id)
        val vault = Vault(listOf(google,github,renderAccount))
        val mode = Appearance("Light",reduced = true)
        val review = mutableStateOf(false)
        val backup = Backup(utc(),listOf(google.copy(signIn = SignIn.Identity,password = "")))
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalSession provides session, LocalUi provides Ui(true,mode,vault = vault)) {
                    PrivaTheme(mode) {
                        Surface(Modifier.fillMaxSize()) {
                            ScreenFrame {
                                if (review.value) ReviewBackup(vault,backup) else BackupPage(vault,{},{})
                            }
                        }
                    }
                }
            }
        }
        rule.onNodeWithText("No backup recorded").assertIsDisplayed()
        rule.onNodeWithText("Priva 1.6.0 or later",substring = true).performScrollTo().assertIsDisplayed()
        render("restore-hint")
        rule.runOnIdle { review.value = true }
        rule.onNodeWithText("1 item in this backup").assertIsDisplayed()
        rule.onNodeWithText("removes the password",substring = true).assertExists()
        rule.onNodeWithText("Keep current").assertIsSelected()
        rule.onNodeWithText("Keep both").performScrollTo().performClick()
        rule.onAllNodesWithText("Add 1, replace 0, skip 0").onFirst().assertExists()
        rule.onNodeWithText(google.password).assertDoesNotExist()
        render("review-backup")
    }

    @Test fun autofillWording() {
        // Show Priva-owned screens only. No system provider or clipboard changes.
        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val target = requireNotNull(Destination.verified("$CHROME/$CHROME_SHA","https://example.test"))
        val google = samples().first().copy(website = target.site)
        val mode = Appearance("Dark",reduced = true)
        val request = mutableStateOf(PasswordRequest(target))
        val state = mutableStateOf(Ui(true,mode,vault = Vault()))
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalSession provides session, LocalUi provides state.value) {
                    PrivaTheme(mode) {
                        Surface(Modifier.fillMaxSize(),color = colors.background,contentColor = colors.onBackground) {
                            PasswordAccess(request.value,{},{})
                        }
                    }
                }
            }
        }
        rule.onNodeWithText("No matching password").assertIsDisplayed()
        rule.runOnIdle { request.value = PasswordRequest(target,Submitted(google.identifier,"new-sample")) }
        rule.onNodeWithText("Email or username").assertIsDisplayed()
        rule.onNodeWithText("Save in Priva").assertIsDisplayed()
        rule.runOnIdle { state.value = state.value.copy(vault = Vault(listOf(google))) }
        rule.onNodeWithText("Update in Priva").assertIsDisplayed()
        rule.onNodeWithText("new-sample").assertDoesNotExist()
        rule.onNodeWithText(google.password).assertDoesNotExist()
        render("update-password")
        rule.runOnIdle { request.value = PasswordRequest(target,Submitted(google.identifier,google.password)) }
        rule.onNodeWithText("This password is already saved.").assertIsDisplayed()
        rule.onNodeWithText("Update in Priva").assertDoesNotExist()
    }

    @Test fun unlockFeedbackAtLargeType() {
        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val mode = Appearance("Dark",solid = true,reduced = true)
        val state = mutableStateOf(Ui(true,mode,bioEnabled = true,error = biometricFallback,
            errorTarget = ErrorTarget.Biometrics))
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalSession provides session, LocalUi provides state.value,
                    LocalDensity provides Density(LocalDensity.current.density,2f)) {
                    PrivaTheme(mode) { Surface(Modifier.fillMaxSize()) { Root() } }
                }
            }
        }
        rule.onNodeWithText(biometricFallback).performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Dismiss").assertDoesNotExist()
        render("unlock-large")
        rule.onNodeWithText("Unlock").performScrollTo().assertIsDisplayed()
        val details = "Saved Priva-20261217-090000.priva.json in Downloads/Priva"
        rule.runOnIdle { state.value = Ui(true,mode,notice = details) }
        rule.onNodeWithText(details).assertIsDisplayed()
        rule.onNodeWithContentDescription("Dismiss").assertIsDisplayed()
        rule.onNodeWithText("Unlock").performScrollTo().assertIsDisplayed()
        render("notice-large")
    }

    @Test fun generatorCopy() {
        // Exercise the real approval and copy flow without overwriting the phone clipboard.
        var clip: String? = null
        val session = rule.runOnIdle { Session(rule.activity.application,Copies { clip = it }) }
        try {
            rule.runOnUiThread { session.create(TEST_KEY) }
            rule.waitUntil(30000) { !session.now.busy }
            rule.runOnUiThread {
                session.dismiss()
                rule.activity.setContent {
                    val state by session.ui.collectAsState()
                    CompositionLocalProvider(LocalSession provides session, LocalUi provides state) {
                        PrivaTheme(state.appearance) { Surface(Modifier.fillMaxSize()) { Root() } }
                    }
                }
            }
            val before = session.now.vault
            rule.onNodeWithContentDescription("Password generator").performClick()
            rule.onNodeWithContentDescription("Increase length").performClick()
            rule.onNodeWithText("Symbols").performScrollTo().performClick()
            val copy = rule.onNodeWithText("Copy password")
            copy.performClick()
            assertNull(clip)
            rule.onNodeWithText("Copy").performClick()
            val first = requireNotNull(clip)
            assertEquals(21,first.length)
            assertTrue(first.none { it in Alphabet.Symbols.characters })
            rule.onNodeWithText("Copied").assertIsDisplayed()
            rule.onNodeWithContentDescription("Reveal generated password").performClick()
            rule.onNodeWithText(first).assertDoesNotExist()
            rule.onNodeWithContentDescription("Generate another password").performClick()
            copy.performClick()
            assertTrue(first != clip)
            rule.onNodeWithContentDescription("Hide generated password").assertIsDisplayed()
            rule.onNodeWithText(requireNotNull(clip)).assertDoesNotExist()
            assertTrue(session.warned)
            assertEquals(before,session.now.vault)
            val previous = clip
            rule.runOnIdle { session.lock(); session.copy("blocked") }
            assertTrue(previous == clip)
        } finally {
            rule.runOnUiThread { session.lock(); session.viewModelScope.cancel() }
        }
    }

    @Test fun loadingAndLargeGenerator() {
        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val scale = mutableFloatStateOf(1f)
        val mode = mutableStateOf(Appearance("Light"))
        val step = mutableIntStateOf(0)
        rule.runOnUiThread {
            rule.activity.setContent {
                val state = Ui(true,mode.value,operation = if (step.intValue == 1) Operation.Open else null)
                CompositionLocalProvider(LocalSession provides session, LocalUi provides state,
                    LocalDensity provides Density(LocalDensity.current.density,scale.floatValue)) {
                    PrivaTheme(state.appearance) {
                        Surface(Modifier.fillMaxSize(),color = colors.background,contentColor = colors.onBackground) {
                            ScreenFrame {
                                when (step.intValue) {
                                    0 -> Column(Modifier.fillMaxSize()) {
                                        Top("Link an app",{})
                                        Column(Modifier.padding(horizontal = edge,vertical = edge)) {
                                            Search("","Search installed apps") {}
                                            LoadingRows("Loading installed apps",apps = true)
                                        }
                                    }
                                    1 -> Unit
                                    else -> GeneratorPage(back = {},ask = {})
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.onNodeWithText("Loading installed apps").assertIsDisplayed()
        render("skeleton")
        rule.runOnIdle { mode.value = Appearance("Dark",solid = true,reduced = true); step.intValue = 1 }
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("Unlocking Priva…").assertIsDisplayed()
        render("still")
        rule.runOnIdle { scale.floatValue = 2f; step.intValue = 2 }
        render("standalone-large")
        rule.onNodeWithText("Copy password").performScrollTo().assertIsDisplayed()
    }

    @Test fun organizedBrowse() {
        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val demo = samples()
        fun account(id: String, label: String) = Record(serviceId = id,serviceName = Catalog.all.getValue(id).name,
            title = Catalog.all.getValue(id).name,identifier = "user@example.test",password = "test",label = label)
        val cash = account("gcash","Wallet").copy(favorite = true)
        val entries = demo.take(4) + listOf(cash,account("bpi","Savings"),account("github","Projects").copy(favorite = true),
            account("discord","Gaming"),account("spotify","Music"),demo.last())
        val data = mutableStateOf(Vault(entries))
        val mode = mutableStateOf(Appearance("Light"))
        rule.runOnUiThread {
            rule.activity.setContent {
                val state = Ui(true,mode.value,vault = data.value)
                CompositionLocalProvider(LocalSession provides session,LocalUi provides state) {
                    PrivaTheme(state.appearance) { Surface(Modifier.fillMaxSize()) { Root() } }
                }
            }
        }
        val list = rule.onNode(hasScrollToIndexAction())
        fun tab(label: String) = rule.onNode(hasText(label) and isSelectable())
        fun section(label: String) = rule.onNode(hasText(label) and hasClickAction())
        val star = rule.onNodeWithContentDescription("Favorites")
        val all = tab("All")
        val bounds = star.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(all.assertIsSelected().getUnclippedBoundsInRoot().right <= bounds.left)
        assertTrue(bounds.right <= tab("Accounts").getUnclippedBoundsInRoot().left)
        star.performClick().assertIsSelected()
        rule.onNodeWithText("Browse").assertDoesNotExist()
        all.performClick().assertIsSelected()
        val work = section("Accounts & work")
        val banking = section("Banking, wallets & credit")
        work.assert(hasContentDescription("3 items")).assertIsDisplayed()
        render("organized")
        work.performClick().assert(hasStateDescription("Collapsed"))
        rule.onNodeWithContentDescription("2 accounts").assertDoesNotExist()
        banking.performScrollTo().assert(hasContentDescription("2 items"))
        list.performScrollToNode(hasText("BPI"))
        rule.onNodeWithText("BPI").assertIsDisplayed()
        render("collapsed")
        val accounts = tab("Accounts")
        val selector = rule.onNode(hasText("All categories") and hasStateDescription("Collapsed"))
        tab("Work").assertDoesNotExist()
        accounts.performClick().assertIsSelected()
        selector.performClick()
        render("categories")
        rule.onNode(hasText("Banking, wallets & credit") and isSelectable()).performClick()
        accounts.assertIsSelected()
        rule.onNodeWithText("BPI").assertIsDisplayed().performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        accounts.assertIsSelected().assertIsDisplayed()
        rule.onNode(hasText("Banking, wallets & credit") and hasStateDescription("Collapsed")).assertIsDisplayed()
        rule.onNodeWithText("GCash").assertIsDisplayed()
        rule.onNodeWithText("Google").assertDoesNotExist()
        rule.runOnIdle { mode.value = Appearance("Dark") }
        render("banking")
        rule.onNodeWithContentDescription("Clear category").performClick()
        selector.assertIsDisplayed()
        all.performClick()
        work.assert(hasStateDescription("Collapsed"))
        list.performScrollToNode(hasText("Spotify"))
        // Bringing a row into view can land between physical pixels. Compare
        // the same visible row after the list has been measured again.
        fun spotifyTop() = rule.onNodeWithText("Spotify").assertIsDisplayed()
            .fetchSemanticsNode().positionInRoot.y.roundToInt()
        val before = spotifyTop()
        rule.onNode(hasSetTextAction()).performTextInput("gmail")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.onNodeWithText("Search results").assertIsDisplayed()
        rule.onAllNodesWithText("Google").assertCountEquals(2)
        work.assertDoesNotExist()
        rule.onNodeWithContentDescription("Clear search").performClick()
        assertEquals(before.toDouble(),spotifyTop().toDouble(),1.0)
        list.performScrollToIndex(0)
        work.assert(hasStateDescription("Collapsed")).performClick()
        rule.onNodeWithContentDescription("2 accounts").assertIsDisplayed()
        accounts.performClick()
        selector.performClick()
        rule.onNode(hasText("Banking, wallets & credit") and isSelectable()).performClick()
        rule.runOnIdle { data.value = Vault(demo) }
        accounts.assertIsSelected()
        selector.assertIsDisplayed()
        rule.runOnIdle { data.value = Vault(demo.take(2)) }
        selector.assertDoesNotExist()
        accounts.assertIsSelected().assertIsDisplayed()
        star.assertIsDisplayed()
        rule.onNodeWithContentDescription("Add").assertIsDisplayed()
    }

    @Test fun dockAndFavorites() {
        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val mode = mutableStateOf(Appearance("Light"))
        val scale = mutableFloatStateOf(1f)
        val favorites = listOf("google","github","gcash")
        val ids = favorites + listOf("meralco","brevo","supabase")
        val entries = ids.mapIndexed { i,id ->
            val service = Catalog.all.getValue(id)
            assertNotNull(service.artwork)
            if (i < 4) Record(serviceId = id,serviceName = service.name,title = service.name,favorite = i < 3,
                label = listOf("Personal","Work","Wallet","Home")[i],identifier = "example",password = "example")
            else Record(type = "developer",serviceId = id,serviceName = service.name,title = service.name,
                environment = if (i == 4) "Production" else "Staging",variables = listOf(Variable("KEY","example")))
        }
        val data = mutableStateOf(Vault(entries))
        rule.runOnUiThread {
            rule.activity.setContent {
                val state = Ui(true,mode.value,vault = data.value)
                CompositionLocalProvider(LocalSession provides session, LocalUi provides state,
                    LocalDensity provides Density(LocalDensity.current.density,scale.floatValue)) {
                    PrivaTheme(state.appearance) {
                        Surface(Modifier.fillMaxSize(),color = colors.background,contentColor = colors.onBackground) { Root() }
                    }
                }
            }
        }
        val add = rule.onNodeWithContentDescription("Add")
        val search = rule.onNodeWithText("Search vault")
        val dockY = search.assertIsDisplayed().getUnclippedBoundsInRoot().top
        assertTrue(dockY > rule.onAllNodesWithText("Google").onFirst().getUnclippedBoundsInRoot().top)
        add.assertIsDisplayed()
        render("light")
        rule.runOnIdle { mode.value = Appearance("Dark") }
        render("dark")
        rule.runOnIdle { mode.value = Appearance("Light",solid = true,reduced = true); scale.floatValue = 1.5f }
        render("large")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Staging"))
        rule.onNodeWithText("Staging").assertIsDisplayed()
        add.assertIsDisplayed()
        rule.runOnIdle { scale.floatValue = 2f; mode.value = Appearance("Dark",dynamic = true) }
        add.assertIsDisplayed()
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
        render("double")
        rule.runOnIdle { scale.floatValue = 1f; mode.value = Appearance("Light") }
        search.performClick().performTextInput("Gmail")
        rule.onNodeWithText("Google").assertIsDisplayed()
        rule.onNodeWithText("GitHub").assertDoesNotExist()
        rule.onNodeWithContentDescription("Clear search").assertIsDisplayed()
        add.assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.onNodeWithContentDescription("Clear search").performClick()
        rule.onNodeWithContentDescription("Favorites").performClick()
        rule.onNodeWithText("Meralco").assertDoesNotExist()
        rule.onNodeWithText("All").performClick()
        // All restores the position reached while checking Staging at large type.
        // Return to the shortcuts before opening the GitHub favorite.
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        rule.onAllNodes(hasText("Work") and hasText("GitHub")).onFirst().assertIsDisplayed().performClick()
        rule.onNodeWithContentDescription("Edit").assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.runOnIdle { data.value = Vault(entries + List(25) { Record(title = "Test $it",serviceId = "google") }) }
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("26 accounts"))
        rule.onNodeWithContentDescription("26 accounts").assertIsDisplayed().performClick()
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Test 9"))
        rule.onNodeWithText("Test 9").assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(dockY,search.getUnclippedBoundsInRoot().top)
        add.performClick()
        rule.onNodeWithText("Account").assertIsDisplayed().performClick()
        rule.onNodeWithText("Choose a service").assertIsDisplayed()
        render("picker")
        assertNull(Catalog.custom("City Library").artwork)
        for (service in Catalog.all.values) {
            assertNotNull(service.id,service.artwork)
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(service.name))
            rule.onNodeWithText(service.name).assertIsDisplayed()
            if (service.id in setOf("docker","roblox")) render("catalog-${service.id}")
        }
        rule.onNodeWithContentDescription("Back").performClick()
        val custom = "City Library / Member portal"
        val memberships = List(2) { index ->
            Record(title = custom,serviceName = custom,serviceId = "custom",label = "Library member ${index+1}",
                identifier = "reader.$index@fictional-library.example",password = "synthetic")
        }
        rule.runOnIdle {
            mode.value = Appearance("Light",solid = true,reduced = true)
            scale.floatValue = 2f
            data.value = Vault(memberships)
        }
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("2 accounts"))
        rule.onNodeWithContentDescription("2 accounts").assertIsDisplayed().performClick()
        rule.onNodeWithText("Add account").assertIsDisplayed()
        render("groupdouble")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Library member 2"))
        rule.onNodeWithText("Library member 2").assertIsDisplayed()
        rule.onNodeWithText("Add account").performClick()
        rule.onNodeWithContentDescription("Edit account title").performClick()
        rule.onNode(hasText("Account title") and hasSetTextAction()).assertTextContains(custom)
        render("editorDouble")
        rule.onNode(hasStateDescription("Collapsed") and hasText("Password")).performScrollTo().performClick()
        rule.onNodeWithText("Email or username only").performScrollTo().assertIsDisplayed()
        render("methodsDouble")
        rule.onNodeWithText("Email or username only").performClick()
        rule.onNode(hasStateDescription("Collapsed") and hasText("Email or username only")).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Save").performScrollTo().assertIsDisplayed()
    }
}
