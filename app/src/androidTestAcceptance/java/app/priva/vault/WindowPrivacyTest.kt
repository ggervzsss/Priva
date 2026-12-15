package app.priva.vault

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Real activity and window stack, never a replacement composition or a personal vault. */
class WindowPrivacyTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == QA_ID)
    }
    private val session get() = ViewModelProvider(rule.activity)[Session::class.java]
    private val root get() = rule.activity.findViewById<ViewGroup>(android.R.id.content)
    private val cover get() = (0 until root.childCount).map(root::getChildAt).filterIsInstance<PrivacyCover>().single()
    private fun icon(name: String) = rule.onNodeWithContentDescription(name).performClick()
    private fun choose(text: String) = rule.onNode(hasText(text) and hasClickAction()).performClick()
    private fun action(block: Session.() -> Unit) {
        rule.runOnIdle { session.block() }
        rule.waitUntil(30000) { !session.now.busy }
        rule.waitForIdle()
        assertNull(session.now.error)
    }
    private fun secure(view: View) {
        val params = view.layoutParams as LayoutParams
        assertTrue(params.flags and LayoutParams.FLAG_SECURE != 0)
        if (params.flags and LayoutParams.FLAG_DIM_BEHIND != 0) assertTrue(params.dimAmount <= .27f)
    }

    // Draw the QA window only. Android owns the biometric UI.
    private fun render(name: String, dialog: Boolean = false, privacy: Boolean = false) {
        rule.waitForIdle()
        val bitmap = rule.runOnIdle {
            assertEquals(name,privacy,cover.visibility == View.VISIBLE)
            secure(rule.activity.window.decorView)
            val image = Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(image)
            root.draw(canvas)
            if (dialog) {
                assertTrue(rule.activity.hasWindowFocus())
                assertNull(session.now.reveal)
            }
            image
        }
        File(context.cacheDir,"ui-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }

    private fun field(label: String, value: String) =
        rule.onNode(hasText(label) and hasSetTextAction()).performTextReplacement(value)

    private fun tap(label: String) {
        rule.runOnIdle { rule.activity.onUserInteraction() }
        rule.onNode(hasText(label) and hasClickAction() and !hasSetTextAction())
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        action {}
    }

    private fun startService(name: String, fromProvider: Boolean = false) {
        if (fromProvider) tap("Link another service")
        else {
            icon("Add")
            tap("Account")
        }
        rule.onNodeWithText("Search services").performTextInput(name)
        tap(name)
        if (!fromProvider) {
            tap("Provider")
            tap("Choose a provider")
        }
    }

    @Test fun linkedAccounts() {
        check(!session.now.exists)
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        action { dismiss() }
        val personal = samples().first()
        action { save(personal,false) {} }
        action { dismiss() }
        startService("Render")
        render("providers")
        tap("Google")
        field("Email or username","work@example.test")
        field("Identity label (optional)","Work")
        tap("Use this identity")
        assertEquals(1,session.now.vault!!.records.size)
        field("Account label (optional)","Studio")
        render("linkededitor")
        field("Service username (optional)","studio-dev")
        tap("Website and notes")
        field("Website (optional)","dashboard.render.com")
        field("Notes (optional)","Production deployments")
        tap("Save")
        action { clearFeedback() }
        val v = session.now.vault!!
        val work = v.records.single { it.signIn == SignIn.Identity }
        val renderAccount = v.dependents(work.id).single()
        assertEquals("render",renderAccount.serviceId)
        assertTrue(renderAccount.password.isEmpty())
        rule.onNodeWithContentDescription("Reveal Password").assertDoesNotExist()
        rule.onNodeWithText(work.identifier).assertExists()
        render("linkedservice")
        tap("View Google account")
        rule.onNodeWithText("No password saved").assertExists()
        startService("Vercel",true)
        tap("Save")
        assertEquals(2,session.now.vault!!.dependents(work.id).size)
        icon("Add to favorites")
        action { clearFeedback() }
        tap("View Google account")
        render("identity")
        val trace = WindowTrace(rule)
        trace.measure("Protected identity") {
            tap("Delete account")
            rule.onNodeWithText("Account still in use").assertExists()
            tap("Review linked accounts")
        }
        trace.assertContinuous()
        tap("Render")
        tap("View Google account")
        icon("Edit")
        field("Email or username","studio@example.test")
        tap("Save changes")
        tap("Save changes")
        assertTrue(session.matches(renderAccount,"studio@example.test"))
        assertFalse(session.matches(renderAccount,"work@example.test"))
        icon("Back")
        action { clearFeedback() }
        render("linkedhome")
        rule.onNodeWithText("studio@example.test").assertDoesNotExist()
        rule.onNodeWithText("Search vault").performTextInput("studio@example.test")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()
        render("linkedsearch")
        rule.onNodeWithText("Linked services").assertExists()
        rule.onNodeWithText("Render").assertExists()
        rule.onNodeWithText("Vercel").assertExists()
        icon("Clear search")
        tap("Render")
        action { set(Appearance("Dark",reduced = true)) }
        render("linkeddark")
        icon("Edit")
        tap("Google · Work")
        tap(personal.identifier)
        tap("Save changes")
        assertEquals(1,session.now.vault!!.dependents(work.id).size)
        assertEquals(renderAccount.id,session.now.vault!!.dependents(personal.id).single().id)
        val saved = session.now.vault!!.records
        action { lock() }
        action { unlock(TEST_KEY) }
        assertEquals(saved,session.now.vault!!.records)
        action { unlock(TEST_KEY) {} }
        val name = qaName()
        action { export(PORTABLE_KEY,name) {} }
        QaDownloads(context).verifyAndRemove(name,saved)
    }

    @Test fun customAndConversion() {
        check(!session.now.exists)
        action { create(TEST_KEY) }
        action { dismiss() }
        val google = samples().first()
        action { save(google,false) {} }
        action { dismiss() }
        startService("Render")
        rule.onNodeWithText("Search accounts or providers").performTextInput("Studio SSO")
        tap("Use “Studio SSO”")
        field("Email or username","qa-user")
        tap("Use this identity")
        icon("Back")
        tap("Discard changes")
        assertEquals(listOf(google),session.now.vault!!.records)
        startService("Render")
        rule.onNodeWithText("Search accounts or providers").performTextInput("Studio SSO")
        tap("Use “Studio SSO”")
        field("Email or username","qa-user")
        tap("Use this identity")
        tap("Save")
        rule.onNodeWithText("Sign in with Studio SSO").assertExists()
        icon("Back")
        tap("Personal")
        icon("Edit")
        tap("Provider")
        tap("Choose a provider")
        tap("qa-user")
        tap("Save changes")
        tap("Keep editing")
        assertEquals(google,session.now.vault!!.records.first())
        tap("Save changes")
        tap("Save changes")
        val saved = session.now.vault!!
        assertTrue(saved.records.first().password.isEmpty())
        assertEquals(2,saved.dependents(saved.records.single { it.signIn == SignIn.Identity }.id).size)
    }

    @Test fun windows() {
        check(!session.now.exists)
        action { set(Appearance("Light")) }
        render("welcome")
        action { create(TEST_KEY) }
        if (session.now.offerBio) {
            render("offer",dialog = true)
            choose("Maybe later")
        }
        action { save(samples().first(),false) {} }
        action { dismiss() }
        icon("Add")
        rule.onNodeWithText("Account").assertIsDisplayed()
        render("add")
        choose("Account")
        choose("Google")
        render("editor")
        icon("Back")
        render("discard",dialog = true)
        choose("Discard changes")
        choose("Personal")
        render("detail")
        icon("Reveal Password")
        assertNotNull(session.now.reveal)
        icon("Copy password for Google, Personal")
        render("copy",dialog = true)
        choose("Cancel")
        rule.onNodeWithContentDescription("Reveal Password").assertExists()
        choose("Delete account")
        render("delete",dialog = true)
        // The cover must sit above the whole Compose tree, including the dialog.
        rule.onNodeWithContentDescription("Edit").assertDoesNotExist()
        rule.runOnIdle { assertSame(cover,root.getChildAt(root.childCount - 1)) }
        val outside = rule.runOnIdle {
            android.app.Dialog(rule.activity).apply {
                window!!.addFlags(LayoutParams.FLAG_SECURE)
                setContentView(View(rule.activity))
                show()
            }
        }
        try {
            rule.waitUntil(5000) { cover.visibility == View.VISIBLE && !rule.activity.hasWindowFocus() }
        } finally {
            rule.runOnUiThread { outside.dismiss() }
        }
        rule.waitUntil(5000) { cover.visibility == View.GONE && rule.activity.hasWindowFocus() }
        choose("Cancel")
        icon("Back")
        icon("Settings")
        render("settings")
        choose("Backup & restore")
        render("backup")
        icon("Back")
        choose("Security")
        render("security")
        icon("Back")
        choose("Appearance")
        render("appearance")
        action { set(Appearance("Dark",reduced = true)) }
        render("dark")
        icon("Back")
        icon("Back")
        icon("Add")
        render("reduced")
        choose("Developer secret")
        icon("Back")
        action { set(Appearance("Light")) }
        icon("Lock now")
        render("locked")
        action { unlock(TEST_KEY) }
        icon("Add")
        render("reopened")
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertNull(session.now.vault)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
    }

    // No touch or biometric enrollment required. A lock cancels the temporary prompt.
    @Test fun biometricCover() {
        check(!session.now.exists)
        org.junit.Assume.assumeTrue(session.eligible)
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        choose("Enable")
        try {
            rule.waitUntil(10000) { !rule.activity.hasWindowFocus() && cover.visibility == View.VISIBLE }
            assertTrue(session.now.busy)
            render("biometric",privacy = true)
        } finally {
            rule.runOnUiThread { session.lock() }
        }
        rule.waitUntil(10000) { rule.activity.hasWindowFocus() && cover.visibility == View.GONE }
        assertFalse(session.now.bioEnabled)
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
    }

    @Test fun addContinuity() {
        check(!session.now.exists)
        action { create(TEST_KEY) }
        action { dismiss() }
        val trace = WindowTrace(rule)
        trace.measure("Add") {
            repeat(4) {
                icon("Add")
                rule.onNodeWithText("Account").assertIsDisplayed()
                androidx.test.espresso.Espresso.pressBack()
                rule.onNodeWithContentDescription("Add").assertIsDisplayed()
            }
        }
        trace.assertContinuous()
    }

    @Test fun confirmationContinuity() {
        check(!session.now.exists)
        val trace = WindowTrace(rule)
        trace.measure("Biometric offer") {
            action { create(TEST_KEY) }
            if (session.now.offerBio) choose("Maybe later")
        }
        action { save(samples().first(),false) {} }
        action { dismiss() }
        icon("Add")
        choose("Account")
        choose("Google")
        trace.measure("Discard") {
            icon("Back")
            choose("Keep editing")
            icon("Back")
            choose("Discard changes")
        }
        choose("Personal")
        trace.measure("First copy") {
            repeat(2) {
                icon("Reveal Password")
                icon("Copy password for Google, Personal")
                rule.onNodeWithText("Before you copy").assertIsDisplayed()
                assertNull(session.now.reveal)
                choose("Cancel")
            }
        }
        trace.measure("Delete") {
            repeat(2) {
                choose("Delete account")
                choose("Cancel")
            }
        }
        trace.assertContinuous()
    }

    @Test fun interruptedConfirmation() {
        check(!session.now.exists)
        action { set(Appearance("Dark",solid = true,reduced = true)) }
        action { create(TEST_KEY) }
        action { dismiss() }
        action { save(samples().first(),false) {} }
        choose("Personal")
        val trace = WindowTrace(rule)
        trace.measure("Reduced motion") {
            choose("Delete account")
            render("reduceddelete",dialog = true)
            androidx.test.espresso.Espresso.pressBack()
            rule.onNodeWithText("Delete account").assertIsDisplayed()
        }
        trace.assertContinuous()
        choose("Delete account")
        rule.onNodeWithText("Delete").assertIsDisplayed()
        action { lock() }
        rule.onNodeWithText("Delete").assertDoesNotExist()
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
        action { unlock(TEST_KEY) }
        assertEquals(samples().take(1),session.now.vault!!.records)
        rule.onNodeWithText("Delete").assertDoesNotExist()
    }

    @Test fun motionAndFeedback() {
        check(!session.now.exists)
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        action { dismiss() }
        val sample = samples().first().copy(favorite = false)
        action { save(sample,false) {} }
        rule.onNodeWithText("Account saved").assertIsDisplayed()
        assertNull(session.now.notice)
        val toast = rule.onNodeWithText("Account saved").getUnclippedBoundsInRoot()
        val dock = rule.onNodeWithContentDescription("Add").getUnclippedBoundsInRoot()
        assertTrue(toast.bottom < dock.top)
        render("saved")
        choose("Personal")
        icon("Add to favorites")
        rule.waitUntil(10000) { session.now.feedback?.confirmation == Confirmation.Pinned }
        rule.onNodeWithText("Added to favorites").assertIsDisplayed()
        rule.onNodeWithText("Account saved").assertDoesNotExist()
        render("favorite")
        icon("Remove from favorites")
        rule.waitUntil(10000) { session.now.feedback?.confirmation == Confirmation.Unpinned }
        rule.onNodeWithText("Removed from favorites").assertIsDisplayed()
        rule.waitUntil(15000) { session.now.feedback == null }
        rule.onNodeWithText("Removed from favorites").assertDoesNotExist()
        icon("Back")
        val clock = rule.mainClock
        for (reduced in listOf(false,true)) {
            action { set(Appearance(if (reduced) "Dark" else "Light",reduced = reduced)) }
            val mode = if (reduced) "still" else "motion"
            render(mode + "home")
            clock.autoAdvance = false
            try {
                icon("Settings")
                clock.advanceTimeBy(96)
                render(mode + "forward")
                clock.advanceTimeBy(320)
                render(mode + "settings")
                icon("Back")
                clock.advanceTimeBy(112)
                render(mode + "return")
                clock.advanceTimeBy(320)
            } finally { clock.autoAdvance = true }
            icon("Add")
            render(mode + "sheet")
            rule.onNodeWithContentDescription("Settings").assertDoesNotExist()
            rule.onNodeWithContentDescription("Dismiss").performClick()
            rule.onNodeWithContentDescription("Add").assertIsDisplayed()
        }
        action { set(Appearance("Light")) }
        icon("Add")
        rule.onNodeWithText("What would you like to save?").performTouchInput {
            swipe(center,center.copy(y = center.y + 450f),200)
        }
        rule.onNodeWithContentDescription("Add").assertIsDisplayed()
        choose("Personal")
        choose("Delete account")
        choose("Delete")
        rule.waitUntil(10000) { session.now.feedback?.confirmation == Confirmation.Deleted }
        rule.onNodeWithText("Item deleted").assertIsDisplayed()
        render("deleted")
        action { lock() }
        assertNull(session.now.feedback)
        rule.onNodeWithText("Item deleted").assertDoesNotExist()
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
    }
}
