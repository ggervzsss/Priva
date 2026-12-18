package app.priva.vault

import android.os.Build
import android.os.Bundle
import android.os.Parcel
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.BackEventCompat
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class FlowTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val context = inst.targetContext.also { check(it.packageName == QA_ID) }
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val session get() = ViewModelProvider(rule.activity)[Session::class.java]
    private val records get() = session.now.vault!!.records
    private val wrapper get() = File(context.noBackupFilesDir,"bio.v1")

    @Test fun brokenShortcut() {
        fresh()
        for (length in listOf(60,61,59)) {
            wrapper.writeBytes(ByteArray(length))
            action { lock() }
            assertTrue(session.now.bioEnabled)
            rule.runOnIdle { session.biometric(rule.activity) }
            rule.waitUntil(10000) { !session.now.busy }
            assertFalse(session.now.bioEnabled)
            assertFalse(wrapper.exists())
            assertNull(session.now.vault)
            assertFalse(session.now.verified)
            assertTrue(session.now.error!!.contains("passphrase"))
            action { unlock(TEST_KEY) }
        }
    }

    // Run manually with an owner present. Each method starts in a new process.
    @Test fun fingerprintSetup() {
        fresh()
        assertTrue(session.eligible)
        action { save(samples().first(),false) {} }
        action { dismiss() }
        action { enableBiometrics(rule.activity,TEST_KEY) {} }
        assertTrue(session.now.bioEnabled)
        assertEquals(60L,wrapper.length())
    }

    @Test fun fingerprintRecovery() {
        assertNull(session.now.vault)
        assertTrue(session.now.bioEnabled)
        action { biometric(rule.activity) }
        val expected = listOf(samples().first())
        assertEquals(expected,records)
        assertFalse(session.now.verified)
        action { biometric(rule.activity,verified = {}) }
        assertTrue(session.now.verified)
        val name = qaName()
        action { export(PORTABLE_KEY,name) {} }
        assertFalse(session.now.verified)
        assertNotNull(session.now.vault!!.lastExport)
        QaDownloads(context).verifyAndRemove(name,expected)
        action { rotate(TEST_KEY,"new synthetic vault phrase") {} }
        assertFalse(wrapper.exists())
        assertFalse(session.now.bioEnabled)
        action { lock() }
        action { unlock("new synthetic vault phrase") }
        assertEquals(expected,records)
    }

    private fun ready() {
        rule.waitForIdle()
        rule.waitUntil(120000) { !session.now.busy }
        rule.waitForIdle()
        assertNull(session.now.error)
    }
    private fun action(block: Session.() -> Unit) {
        rule.runOnIdle { session.block() }
        ready()
    }
    private fun fresh() {
        check(!session.now.exists)
        action { create(TEST_KEY) }
        action { dismiss() }
    }
    // Compose semantics actions bypass Activity.onUserInteraction. Count these simulated
    // taps just as the host activity counts a touch. Never refresh during a wait.
    private fun click(s: String) {
        rule.runOnIdle { rule.activity.onUserInteraction() }
        rule.onNode(hasText(s) and hasClickAction() and !hasSetTextAction())
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { assertTrue(it()) }
    }
    private fun icon(s: String) = rule.onNodeWithContentDescription(s).performClick()
    private fun field(s: String, value: String) =
        rule.onNode(hasText(s) and hasSetTextAction()).performTextReplacement(value)
    private fun inputs(v: View): List<EditText> = when (v) {
        is EditText -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { inputs(v.getChildAt(it)) }
        else -> emptyList()
    }
    private fun secret(value: String, count: Int = 1) {
        rule.runOnIdle {
            val fields = inputs(rule.activity.window.decorView)
            assertEquals(count,fields.size)
            fields.forEach {
                it.setText(value)
                val node = it.createAccessibilityNodeInfo()
                assertTrue(node.isPassword)
                assertNull(node.text)
                val event = android.view.accessibility.AccessibilityEvent()
                event.beforeText = value
                event.text.add(value)
                it.onInitializeAccessibilityEvent(event)
                it.dispatchPopulateAccessibilityEvent(event)
                assertTrue(event.isPassword)
                assertNull(event.beforeText)
                assertTrue(event.text.isEmpty())
                assertFalse(it.isSaveEnabled)
                assertFalse(it.onTextContextMenuItem(android.R.id.copy))
                assertFalse(it.onTextContextMenuItem(android.R.id.cut))
            }
        }
        rule.waitForIdle()
    }
    private fun startItem(kind: String, name: String) {
        icon("Add")
        click(kind)
        rule.onNodeWithText("Search services").performTextInput(name)
        click(if (name == "Lending desk") "Use “Lending desk”" else name)
    }
    private fun save() {
        val button = rule.onNode(hasText("Save") and hasClickAction())
        if (!button.isDisplayed()) button.performScrollTo()
        button.performClick()
        ready()
    }
    @Test fun authorization() {
        fresh()
        fun rejected(block: Session.() -> Unit) {
            rule.runOnIdle { session.block() }
            rule.waitUntil(30000) { !session.now.busy }
            assertNotNull(session.now.error)
            assertFalse(session.now.verified)
            action { dismiss() }
        }
        rejected { enableBiometrics(rule.activity,"invalid synthetic passphrase") { fail() } }
        assertFalse(session.now.bioEnabled)
        action { unlock(TEST_KEY) {} }
        assertTrue(session.now.verified)
        // An invalid export phrase fails before creating a MediaStore entry.
        rejected { export("","Priva-invalid.priva.json") { fail() } }
        assertNull(session.now.vault!!.lastExport)
        rejected { export(PORTABLE_KEY,"Priva-repeated.priva.json") { fail() } }
        action { lock() }
        rule.runOnIdle {
            session.unlock(TEST_KEY)
            session.lock()
        }
        // Wait for any in-flight derivation to exit the repository mutex.
        kotlinx.coroutines.runBlocking { VaultRepository(context,LocalFiles(context)).cleanup() }
        rule.waitForIdle()
        assertNull(session.now.vault)
        assertFalse(session.now.verified)
        action { unlock(TEST_KEY) }
        assertTrue(records.isEmpty())
    }

    @Test fun accounts() {
        fresh()
        val items = samples().take(4)
        for (item in items) {
            startItem("Account",item.title)
            field("Account nickname (optional)",item.label!!)
            field("Email or username",item.identifier)
            secret(item.password)
            save()
            action { dismiss() }
            icon("Back")
        }
        assertEquals(items.map { it.serviceId },records.map { it.serviceId })
        val original = records.first()
        startItem("Account","Google")
        field("Email or username",original.identifier)
        secret("duplicate test")
        val trace = WindowTrace(rule)
        trace.measure("Duplicate dismissal") {
            save()
            rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
            rule.onNodeWithText("Similar item found").assertDoesNotExist()
            rule.onNodeWithText("New account").assertIsDisplayed()
            save()
            rule.onNodeWithContentDescription("Dismiss").performTouchInput {
                click(center.copy(y = height * .15f))
            }
            rule.onNodeWithText("Similar item found").assertDoesNotExist()
            rule.onNodeWithText("New account").assertIsDisplayed()
        }
        trace.measure("Duplicate") {
            save()
            rule.onNodeWithText("Similar item found").assertExists()
            assertEquals(4,records.size)
            click("Review existing")
        }
        trace.assertContinuous()
        assertEquals(original,records.first())
        icon("Edit")
        field("Account nickname (optional)","Updated")
        secret("updated sample")
        click("Save changes")
        ready()
        assertEquals(original.id,records.first().id)
        icon("Back")
        icon("2 accounts")
        click("Work")
        click("Delete account")
        click("Delete")
        ready()
        assertEquals(3,records.size)
        action { lock() }
    }
    @Test fun restart() {
        rule.onNodeWithText("Unlock Priva").assertExists()
        assertNull(session.now.vault)
        secret(TEST_KEY)
        click("Unlock")
        ready()
        assertEquals(listOf("Updated","Parents’ house","Local"),records.map { it.label })
        assertEquals("updated sample",records.first().password)
        assertFalse(records.any { it.identifier == "test2@example.test" })
        rule.onNodeWithText("Search vault").performTextInput("GMAIL")
        rule.onNodeWithText("Updated").assertExists()
        rule.onNodeWithText("Local").assertDoesNotExist()
        icon("Lock now")
        action { unlock(TEST_KEY) }
        rule.onNodeWithText("Search vault").assertExists()
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Local"))
        rule.onNodeWithText("Local").assertIsDisplayed()
    }
    @Test fun developers() {
        fresh()
        for (item in samples().takeLast(2)) {
            startItem("Developer secret","Brevo")
            field("Project",item.title)
            rule.onNodeWithText(item.environment).performClick()
            field("Variable name","BREVO_API_KEY")
            secret(item.variables.first().value)
            save()
            action { dismiss() }
            rule.onNodeWithContentDescription("Copy name for BREVO_API_KEY, Brevo / " + item.environment).assertExists()
            rule.onNodeWithContentDescription("Copy value for BREVO_API_KEY, Checkout, Brevo / " + item.environment).assertExists()
            rule.onNodeWithText(item.variables.first().value,useUnmergedTree = true).assertDoesNotExist()
            icon("Back")
        }
        action { lock() }
        action { unlock(TEST_KEY) }
        assertEquals(samples().takeLast(2).map { it.variables.first() },records.map { it.variables.single() })
        click("Production")
        icon("Reveal Value")
        ready()
        assertNotNull(session.now.reveal)
        Thread.sleep(11_000) // Stay on the same screen past the old ten-second timeout.
        icon("Hide Value")
        ready()
        assertNull(session.now.reveal)
        icon("Reveal Value")
        icon("Edit")
        ready()
        assertNull(session.now.reveal)
        secret("transient-synthetic-draft")
        val saved = Bundle()
        rule.runOnIdle {
            inst.callActivityOnSaveInstanceState(rule.activity,saved)
            val p = Parcel.obtain()
            try {
                p.writeBundle(saved)
                val bytes = p.marshall()
                for (needle in listOf("transient-synthetic-draft","BREVO_API_KEY","Checkout")) {
                    assertFalse(bytes.toString(Charsets.ISO_8859_1).contains(needle))
                    assertFalse(bytes.toString(Charsets.UTF_16LE).contains(needle))
                }
            } finally { p.recycle() }
        }
        action { lock() }
        action { unlock(TEST_KEY) }
        assertEquals(samples()[4].variables.first(),records.first().variables.single())
        assertNull(session.now.reveal)
    }
    @Test fun discardToPicker() {
        fresh()
        for (developer in listOf(false,true)) {
            val fieldName = if (developer) "Project" else "Email or username"
            startItem(if (developer) "Developer secret" else "Account","Brevo")
            field(fieldName,"discard@example.test")
            secret("discarded synthetic value")
            rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
            click("Keep editing")
            rule.onNodeWithText("discard@example.test").assertExists()
            icon("Back")
            click("Discard changes")
            rule.onNodeWithText("Choose a service").assertIsDisplayed()
            rule.onNodeWithText("Search services").performTextInput("Render")
            click("Render")
            rule.onNodeWithText(if (developer) "New developer secret" else "New account").assertExists()
            rule.onNodeWithText("discard@example.test").assertDoesNotExist()
            rule.runOnIdle { assertTrue(inputs(rule.activity.window.decorView).single().text.isEmpty()) }
            rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
            click("Discard changes")
            rule.onNodeWithText("Choose a service").assertIsDisplayed()
            icon("Back")
            rule.onNodeWithContentDescription("Add").assertIsDisplayed()
            assertTrue(records.isEmpty())
        }
    }
    @Test fun backAndTheme() {
        fresh()
        action { set(Appearance(theme="Dark",dynamic=true,solid=true,reduced=true,seconds=30)) }
        startItem("Account","Google")
        field("Email or username","draft@example.test")
        secret("unsaved credential")
        rule.runOnIdle {
            val back = rule.activity.onBackPressedDispatcher
            back.dispatchOnBackStarted(BackEventCompat(0f,100f,0f,0))
            back.dispatchOnBackProgressed(BackEventCompat(100f,100f,.5f,0))
            back.dispatchOnBackCancelled()
        }
        rule.onNodeWithText("draft@example.test").assertExists()
        rule.onNodeWithText("Discard changes?").assertDoesNotExist()
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        click("Keep editing")
        rule.onNodeWithText("draft@example.test").assertExists()
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        click("Discard changes")
        rule.onNodeWithText("Choose a service").assertIsDisplayed()
        icon("Back")
        assertTrue(records.isEmpty())
        action { set(Appearance(theme="Light",dynamic=true,seconds=30)); interact() }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Restore backup").assertExists()
        icon("Password generator")
        icon("Reveal generated password")
        rule.onNodeWithContentDescription("Hide generated password").assertExists()
        rule.waitUntil(40000) { session.now.vault == null }
        assertNull(session.now.reveal)
        rule.onNodeWithText("Unlock Priva").assertExists()
    }

    // The following tests use disposable emulators only. Keep the physical clipboard and settings intact.
    private fun emulatorOnly() {
        check(Build.FINGERPRINT.contains("generic") || Build.MODEL.contains("sdk") || Build.HARDWARE.startsWith("ranchu"))
    }
    private fun review() {
        selectFixture(inst.uiAutomation) { session.now.incoming != null || session.now.error != null }
        rule.waitUntil(45000) { session.now.incoming != null || session.now.error != null }
        ready()
        if (session.now.exists) {
            assertNull(session.now.vault)
            secret(TEST_KEY)
            click("Unlock")
            ready()
        }
        secret(PORTABLE_KEY)
        click("Open backup")
        ready()
        assertEquals(samples(),session.now.backup!!.records)
    }
    private fun lastButton(text: String) {
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
        click(text)
        ready()
    }
    @Test fun transfer() {
        emulatorOnly()
        check(!session.now.exists)
        click("Restore backup")
        review()
        lastButton("Continue")
        secret(TEST_KEY,2)
        click("Restore vault")
        ready()
        action { dismiss() }
        assertEquals(samples(),records)
        icon("Settings")
        click("Backup & restore")
        click("Export encrypted backup")
        secret(TEST_KEY)
        click("Verify")
        ready()
        secret(PORTABLE_KEY,2)
        click("Continue")
        click("Save and verify")
        ready()
        assertEquals(session.now.vault!!.revision,session.now.vault!!.backedUp)
        File(context.cacheDir,"publication").writeText(session.now.notice!!.substringAfter("Saved ").substringBefore(" in Downloads"))
        action { dismiss() }
        val edited = records.first().copy(password = "changed after restore")
        action { save(edited,true) {} }
        repeat(2) {
            action { dismiss() }
            rule.runOnIdle { rule.activity.pick() }
            review()
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Keep current"))
            rule.onNodeWithText("Keep current").assertExists()
            lastButton("Confirm import")
            assertEquals(6,records.size)
            assertEquals(edited,records.first())
        }
    }
}
