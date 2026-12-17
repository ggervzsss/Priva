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

class HomeTest {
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
                val state = Ui(true,mode.value)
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
                                    1 -> Working(Operation.Open)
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
        assertTrue(dockY > rule.onNodeWithText("Google").getUnclippedBoundsInRoot().top)
        add.assertIsDisplayed()
        render("light")
        rule.runOnIdle { mode.value = Appearance("Dark") }
        render("dark")
        rule.runOnIdle { mode.value = Appearance("Light",solid = true,reduced = true); scale.floatValue = 1.5f }
        render("large")
        rule.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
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
        rule.onNodeWithText("Work").performClick()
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
        rule.onNodeWithContentDescription("Customize title").performClick()
        rule.onNode(hasText("Title") and hasSetTextAction()).assertTextContains(custom)
        render("editorDouble")
        rule.onNode(hasStateDescription("Collapsed") and hasText("Password")).performScrollTo().performClick()
        rule.onNodeWithText("Identity only").performScrollTo().assertIsDisplayed()
        render("methodsDouble")
        rule.onNodeWithText("Identity only").performClick()
        rule.onNode(hasStateDescription("Collapsed") and hasText("Identity only")).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Save").performScrollTo().assertIsDisplayed()
    }
}
