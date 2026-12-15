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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelProvider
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
        rule.onNodeWithText("Staging").performScrollTo().assertIsDisplayed()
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
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Test 9"))
        rule.onNodeWithText("Test 9").assertIsDisplayed()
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
    }
}
