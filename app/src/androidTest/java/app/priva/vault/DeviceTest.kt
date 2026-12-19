package app.priva.vault

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DeviceTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val phrase = "synthetic passphrase 🗝"
    private val fixture by lazy { instrumentation.context.assets.open("v1.priva.json").use { it.readBytes() } }
    private val session get() = ViewModelProvider(rule.activity)[Session::class.java]
    private fun waitFor(condition: () -> Boolean) = rule.waitUntil(120000,condition)
    private fun idle() {
        rule.waitForIdle()
        waitFor { !session.now.busy }
        rule.waitForIdle()
        assertNull(session.now.error)
    }
    private fun inputs(root: View): List<EditText> = when (root) {
        is EditText -> listOf(root)
        is ViewGroup -> (0 until root.childCount).flatMap { inputs(root.getChildAt(it)) }
        else -> emptyList()
    }
    private fun typeSecrets(vararg values: String) {
        rule.runOnIdle {
            val fields = inputs(rule.activity.window.decorView)
            assertEquals(values.size, fields.size)
            values.forEachIndexed { i, s -> fields[i].setText(s) }
        }
        rule.waitForIdle()
    }
    private fun tap(text: String) {
        val button = rule.onNode(hasText(text) and hasClickAction())
        if (!button.isDisplayed()) button.performScrollTo()
        button.performClick()
    }
    // Only called on this test's synthetic installation. Never changes FLAG_SECURE.
    private fun render(name: String, height: Int? = null) {
        rule.waitForIdle()
        val image = rule.runOnIdle {
            val root = rule.activity.findViewById<View>(android.R.id.content)
            Bitmap.createBitmap(root.width,height ?: root.height,Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
        }
        File(context.cacheDir,"$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        image.recycle()
    }

    // Recreate a 960 x 680 dp window without modifying device-wide display settings.
    @Test fun expandedEmptyStates() {
        val testSession = session
        val vault = mutableStateOf(Vault())
        val scale = mutableStateOf(1f)
        val density = context.resources.displayMetrics.widthPixels / 960f
        val h = (680 * density).toInt()
        rule.runOnUiThread {
            rule.activity.setContent {
                val state = Ui(true,Appearance("Light"),vault = vault.value)
                val window = object : WindowInfo by LocalWindowInfo.current {
                    override val containerDpSize = DpSize(960.dp,680.dp)
                    override val containerSize = IntSize(context.resources.displayMetrics.widthPixels,h)
                }
                CompositionLocalProvider(LocalWindowInfo provides window,
                    LocalDensity provides Density(density,scale.value),
                    LocalSession provides testSession,LocalUi provides state) {
                    PrivaTheme(state.appearance) {
                        Surface(Modifier.fillMaxWidth().height(680.dp),color = colors.background) {
                            VaultNavigation(vault.value)
                        }
                    }
                }
            }
        }
        rule.onNodeWithText("Select an item").assertDoesNotExist()
        rule.onNodeWithText("Import backup").assertExists()
        render("expanded-empty",h)
        rule.runOnIdle {
            vault.value = Vault(listOf(Record(serviceId = "google",serviceName = "Google",
                title = "Google", identifier = "demo",password = "demo")))
        }
        rule.onNodeWithText("Select an item").assertExists()
        rule.onNodeWithContentDescription("Favorites").performClick()
        rule.onNodeWithText("No item selected").assertExists()
        rule.onNodeWithText("Show all items").assertExists()
        render("expanded-none",h)
        rule.runOnIdle { scale.value = 2f }
        rule.onNodeWithText("Show all items").performScrollTo()
        render("expanded-large",h)
    }

    @Test fun nativeFormat() {
        val crypto = Crypto()
        val data = crypto.restore(fixture,phrase)
        assertEquals(2,data.records.size)
        assertEquals("  你好=\"demo\"\n ",data.records[1].variables[0].value)
        val bytes = crypto.export(Vault(data.records),phrase,data.exportedAt)
        assertEquals(data,crypto.restore(bytes,phrase))
        File(context.cacheDir,"android.priva.json").writeBytes(bytes)
        assertFalse(fixture.contentEquals(bytes))
        assertTrue(rule.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
    }

    @Test fun journey() {
        check(!session.now.exists) { "Requires an empty isolated test install" }
        render("welcome")
        tap("Create vault")
        typeSecrets(phrase,phrase)
        tap("Create vault")
        idle()
        rule.runOnIdle { session.dismiss() }
        idle()
        render("empty")
        rule.onNodeWithContentDescription("Add").performClick()
        rule.onNodeWithText("Account").performClick()
        rule.onNodeWithText("Google").performClick()
        rule.onNodeWithText("Account nickname (optional)").performTextInput("Personal")
        rule.onNodeWithText("Email or username").performTextInput("a@example.test")
        typeSecrets("synthetic-example")
        tap("Save")
        idle()
        rule.onNodeWithText("synthetic-example").assertDoesNotExist()
        rule.onNodeWithContentDescription("Add to favorites").performClick()
        idle()
        rule.runOnIdle { session.dismiss() }
        rule.onNodeWithContentDescription("Back").performClick()
        idle()
        val backup = Crypto().restore(fixture,phrase)
        val extra = backup.records + listOf(
            Record(serviceId = "github",serviceName = "GitHub",title = "GitHub",label = "Work",identifier = "demo",password = "demo",favorite = true),
            Record(serviceId = "meralco",serviceName = "Meralco",title = "Meralco",label = "Parents’ house",identifier = "demo",password = "demo"),
            backup.records.last().copy(id = java.util.UUID.randomUUID().toString(),environment = "Test",favorite = false),
            Record(serviceId = "gcash",serviceName = "GCash",title = "GCash",identifier = "demo",password = "demo")
        )
        rule.runOnIdle {
            val plan = Merge(session.now.vault!!,Backup(utc(),extra))
            session.merge(plan,plan.rows.map { it.default })
        }
        idle()
        rule.runOnIdle { session.dismiss(); session.set(Appearance(theme = "Light")) }
        idle()
        render("phone")
        rule.runOnIdle { session.set(Appearance(theme = "Dark",solid = true,reduced = true)) }
        idle()
        render("dark")
        rule.runOnIdle { session.set(Appearance(theme = "Light")) }
        idle()
        rule.onNodeWithText("Production").performClick()
        idle()
        render("detail")
        rule.onAllNodesWithContentDescription("Reveal Value")[0].performClick()
        idle()
        assertNotNull(session.now.reveal)
        rule.runOnIdle { session.lock() }
        idle()
        assertNull(session.now.vault)
        assertNull(session.now.reveal)
        rule.runOnIdle { session.unlock(phrase) }
        idle()
        assertEquals(7,session.now.vault!!.records.size)
        rule.onAllNodesWithText("Production")[0].assertExists()
        assertNull(session.now.reveal)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        assertNotNull(session.now.vault)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        idle()
        rule.onNodeWithText("Unlock Priva").assertDoesNotExist()
        rule.runOnIdle { session.lock() }
        idle()
        rule.onNodeWithText("Unlock Priva").assertExists()
        typeSecrets(phrase)
        tap("Unlock")
        idle()
        assertNotNull(session.now.vault)
        val v = session.now.vault!!
        val test = v.records.single { it.environment == "Test" }
        val production = v.records.single { it.environment == "Production" }
        val rotate = test.copy(variables = test.variables.mapIndexed { i,row ->
            if (i == 0) row.copy(value = "  replacement=Δ\n ") else row
        })
        rule.runOnIdle { session.save(rotate,true) {} }
        idle()
        assertEquals(production,session.now.vault!!.records.single { it.id == production.id })
        assertEquals(rotate,session.now.vault!!.records.single { it.id == test.id })
        rule.runOnIdle { session.delete(test.id) {} }
        idle()
        assertFalse(session.now.vault!!.records.any { it.id == test.id })
        rule.runOnIdle { session.lock() }
    }

    @Test fun storage() = runBlocking {
        check(!session.now.exists) { "Requires an empty isolated test install" }
        val files = LocalFiles(context)
        val repo = VaultRepository(context,files)
        val fixtureRecords = Crypto().restore(fixture,phrase).records
        val v = Vault(fixtureRecords)
        repo.create(v,phrase).use { opened ->
            val next = v.changed(v.records.reversed())
            repo.replace(v,next,opened.key)
            assertTrue(runCatching { repo.replace(v,next,opened.key) }.isFailure)
            val partial = android.util.AtomicFile(File(context.noBackupFilesDir,"vault.v1"))
            partial.startWrite().use { it.write(byteArrayOf(1,2,3)) }
            repo.unlock(phrase).use { assertEquals(next,it.vault) }
            val (name,history) = repo.export(next,opened.key,"separate synthetic backup","Priva-test-" + System.currentTimeMillis() + ".priva.json")
            assertEquals(next.revision,history!!.backedUp)
            val path = File(context.cacheDir,"published.txt")
            path.writeText(name)
            val newPhrase = "rotated testing passphrase"
            repo.rotate(opened.key,newPhrase,history).close()
            assertTrue(runCatching { repo.unlock(phrase) }.isFailure)
            repo.unlock(newPhrase).use { assertEquals(history,it.vault) }
        }
        val local = File(context.noBackupFilesDir,"vault.v1").readText()
        assertFalse(local.contains("Checkout"))
        assertFalse(local.contains("example.test"))
    }
}
