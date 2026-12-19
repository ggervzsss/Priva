package app.priva.vault

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.EditText
import android.view.accessibility.AccessibilityNodeInfo
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams
import androidx.activity.BackEventCompat
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
    // A lone favorite is also present in its Browse section.
    private fun openPersonalShortcut() {
        rule.onAllNodes(hasText("Personal") and hasClickAction()).onFirst().assertIsDisplayed().performClick()
        action {}
    }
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
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { assertTrue(it()) }
        action {}
    }

    private fun chooseMethod(method: String) {
        rule.onNode(hasStateDescription("Collapsed") and hasClickAction()).performScrollTo().performClick()
        rule.onNode(hasStateDescription("Expanded") and hasClickAction()).assertExists()
        tap(method)
        rule.onNode(hasStateDescription("Collapsed") and hasText(method)).assertExists()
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
            chooseMethod("Another account")
            tap("Choose an account")
        }
    }

    @Test fun cloudinaryAccountAndSecret() {
        action { set(Appearance("Light",reduced = true)) }
        action { create(TEST_KEY) }
        action { dismiss() }
        fun pick(query: String) {
            rule.onNodeWithText("Search services").performTextInput(query)
            rule.onNodeWithText("Use “$query”").assertDoesNotExist()
            rule.onNodeWithText("Cloudinary").assertIsDisplayed()
            tap("Cloudinary")
        }

        icon("Add")
        tap("Account")
        pick("console.cloudinary.com")
        field("Email or username","media@example.test")
        rule.runOnIdle { inputs(root).single { it.hint == "Password" }.setText("synthetic") }
        val site = "https://console.cloudinary.com/users/login"
        tap("Use $site")
        tap("Save")
        val account = session.now.vault!!.records.single()
        assertEquals("cloudinary",account.serviceId)
        assertEquals(site,account.website)
        assertNull(account.appPin)
        render("cloudinary-account")
        icon("Back")

        action { set(Appearance("Dark",reduced = true)) }
        icon("Add")
        tap("Developer secret")
        pick("cloudinary.com")
        rule.onNodeWithText("CLOUDINARY_URL").assertExists()
        tap("Cloudinary")
        rule.onNodeWithText("Search services").performTextInput("Brevo")
        tap("Brevo")
        rule.onNodeWithText("CLOUDINARY_URL").assertDoesNotExist()
        tap("Brevo")
        pick("Cloudinary Console")
        field("Project","Media")
        tap("Staging")
        val value = "synthetic-media-value"
        rule.runOnIdle { inputs(root).single { it.hint == "Value" }.setText(value) }
        tap("Save")
        val secret = session.now.vault!!.records.single { it.dev }
        assertEquals("cloudinary",secret.serviceId)
        assertEquals(listOf(Variable("CLOUDINARY_URL",value)),secret.variables)
        assertNull(secret.website)
        rule.onNodeWithText(value,useUnmergedTree = true).assertDoesNotExist()
        render("cloudinary-secret")
        action { lock() }
        action { unlock(TEST_KEY) }
        assertEquals(listOf(account,secret),session.now.vault!!.records)
        icon("Back")
        rule.onNode(hasText("Accounts") and isSelectable()).performClick()
        rule.onNodeWithText("Cloudinary").assertIsDisplayed()
        rule.onNodeWithText(account.summary).assertIsDisplayed()
        rule.onNodeWithText("Media").assertDoesNotExist()
        rule.onNode(hasContentDescription("Developer secrets") and isSelectable()).performClick()
        rule.onNodeWithText("Media").assertIsDisplayed()
        rule.onNodeWithText(account.summary).assertDoesNotExist()
    }

    @Test fun catalogWorkflow() {
        action { set(Appearance("Light",reduced = true)) }
        action { create(TEST_KEY) }
        action { dismiss() }
        fun pick(term: String, name: String) {
            icon("Add")
            tap("Account")
            rule.onNodeWithText("Search services").performTextInput(term)
            rule.onNodeWithText("Use “$term”").assertDoesNotExist()
            tap(name)
        }
        pick("sis1.pup.edu.ph","PUP SIS")
        field("Email or username","demo@example.test")
        rule.runOnIdle { inputs(root).single { it.hint == "Password" }.setText("synthetic") }
        tap("Use https://sis1.pup.edu.ph/student/")
        tap("Save")
        val student = session.now.vault!!.records.single()
        assertEquals("pup-sis",student.serviceId)
        assertEquals("https://sis1.pup.edu.ph/student/",student.website)
        assertNull(student.appPin)
        icon("Back")
        pick("McDo","McDonald's")
        rule.onNodeWithText("Service website · https://www.mcdonalds.com.ph").assertExists()
        chooseMethod("Email or username only")
        field("Email or username","demo@example.test")
        tap("Save")
        val food = session.now.vault!!.records.single { it.serviceId == "mcdonalds" }
        assertNull(food.website)
        icon("Back")
        pick("WuWa","Wuthering Waves")
        chooseMethod("Another account")
        tap("Choose an account")
        rule.onNodeWithText("Search accounts or services").performTextInput("MS Teams")
        rule.onNodeWithText("Use “MS Teams”").assertDoesNotExist()
        tap("Microsoft Teams")
        field("Email or username","school@example.test")
        tap("Use this account")
        tap("Save")
        action { lock() }
        action { unlock(TEST_KEY) }
        val vault = session.now.vault!!
        assertEquals(4,vault.records.size)
        assertEquals(student,vault.records.single { it.id == student.id })
        val identity = vault.records.single { it.serviceId == "teams" }
        val linked = vault.dependents(identity.id).single()
        assertEquals("wuthering",linked.serviceId)
        // A recent unlock restores the detail screen that was open at lock.
        assertEquals(linked.id,session.detail)
        icon("Back")
        rule.onNode(hasText("Accounts") and isSelectable()).performClick()
        tap("All categories")
        rule.onNode(hasText("Games") and isSelectable()).performClick()
        rule.onNodeWithText("Wuthering Waves").assertIsDisplayed()
        rule.onNodeWithText("PUP SIS").assertDoesNotExist()
        render("catalog-games")
    }

    @Test fun autofillSetup() {
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        action { dismiss() }
        val login = samples().first()
        action { save(login,false) {} }
        action { dismiss(); clearFeedback() }
        icon("Settings")
        tap("Autofill & passwords")
        val manager = rule.onNodeWithText("Credential Manager")
        if (android.os.Build.VERSION.SDK_INT >= 35) manager.assertIsDisplayed() else manager.assertDoesNotExist()
        render("provider")
        icon("Back")
        icon("Back")
        openPersonalShortcut()
        icon("Edit")
        render("edit")
        rule.onNode(hasStateDescription("Collapsed") and hasText("Password")).performClick()
        rule.onNodeWithText("Another account").assertIsDisplayed()
        render("choices")
        icon("Back")
        rule.onNodeWithText("Email or username only").assertDoesNotExist()
        rule.onNodeWithText("Edit account").assertIsDisplayed()
        rule.onNodeWithText("Use https://accounts.google.com").performScrollTo().assertIsDisplayed()
        render("autofill")
        tap("Use https://accounts.google.com")
        rule.onNodeWithText("Priva can offer this password on any page at https://accounts.google.com in Chrome.").assertExists()
        field("Notes (optional)","Synthetic note")
        tap("Link an app")
        rule.waitUntil(15000) { rule.onAllNodes(hasText("Check the app name",substring = true)).fetchSemanticsNodes().isNotEmpty() }
        // Exercise a row beyond the old six-result cutoff without recording installed app names.
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(8)
        rule.onNodeWithText("Search installed apps").performTextInput("nonexistent.app.example")
        rule.onNodeWithText("No matching apps").assertExists()
        tap("Show all apps")
        rule.onNodeWithText("Search installed apps").performTextInput("app.priva.testlogin")
        rule.waitUntil(10000) { rule.onAllNodesWithText("app.priva.testlogin").fetchSemanticsNodes().size >= 2 }
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()
        render("apps")
        tap("Priva test login")
        render("confirmapp",dialog = true)
        tap("Cancel")
        icon("Back")
        rule.onNodeWithText("Unlink app").assertDoesNotExist()
        tap("Link an app")
        rule.onNodeWithText("Search installed apps").performTextInput("Priva test login")
        rule.waitUntil(15000) { rule.onAllNodesWithText("app.priva.testlogin").fetchSemanticsNodes().isNotEmpty() }
        tap("app.priva.testlogin")
        tap("Link app")
        assertEquals(login,session.now.vault!!.records.single())
        rule.onNodeWithText("Unlink app").performScrollTo()
        render("linkedapp")
        tap("Save changes")
        assertEquals("https://accounts.google.com",session.now.vault!!.records.single().website)
        assertEquals("Synthetic note",session.now.vault!!.records.single().notes)
        val selected = requireNotNull(context.installedPin("app.priva.testlogin"))
        assertEquals(selected,session.now.vault!!.records.single().appPin)
        icon("Edit")
        tap("Unlink app")
        tap("Save changes")
        assertNull(session.now.vault!!.records.single().appPin)
    }

    @Test fun editorMethods() {
        action { set(Appearance("Dark")) }
        action { create(TEST_KEY) }
        action { dismiss() }
        val record = samples().first().copy(title = "Custom title",appPin = requireNotNull(context.installedPin("app.priva.testlogin")))
        action { save(record,false) {} }
        action { dismiss(); clearFeedback() }
        openPersonalShortcut()
        icon("Edit")
        rule.onNode(hasText("Account title") and hasSetTextAction()).assertTextContains(record.title)
        rule.onNodeWithText("Email or username only").assertDoesNotExist()
        icon("Reveal Password")
        assertEquals("password",session.now.reveal)
        val trace = WindowTrace(rule)
        trace.measure("Sign-in dropdown") {
            rule.onNode(hasStateDescription("Collapsed") and hasText("Password")).performClick()
            rule.onNodeWithText("Email or username only").assertIsDisplayed()
            render("methods",dialog = true)
            androidx.test.espresso.Espresso.pressBack()
            rule.onNodeWithText("Email or username only").assertDoesNotExist()
            rule.onNodeWithText("Edit account").assertIsDisplayed()
            chooseMethod("Email or username only")
        }
        trace.assertContinuous()
        render("identityonly")
        rule.onNodeWithContentDescription("Reveal Password").assertDoesNotExist()
        rule.onNodeWithText("Unlink app").assertDoesNotExist()
        tap("Save changes")
        tap("Keep editing")
        assertEquals(record,session.now.vault!!.records.single())
        chooseMethod("Password")
        rule.onNodeWithContentDescription("Reveal Password").assertExists()
        rule.onNodeWithText("Unlink app").assertExists()
        chooseMethod("Email or username only")
        tap("Save changes")
        tap("Save changes")
        val identity = session.now.vault!!.records.single()
        assertEquals(SignIn.Identity,identity.signIn)
        assertEquals("",identity.password)
        assertNull(identity.website)
        assertNull(identity.appPin)
        assertEquals(record.title,identity.title)
        assertEquals(record.label,identity.label)
    }

    @Test fun smartGroups() {
        check(!session.now.exists)
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        action { dismiss() }
        val personal = samples()[0].copy(identifier = "alex@example.test")
        val work = samples()[1].copy(identifier = "team@example.test",favorite = true)
        val school = personal.copy(id = java.util.UUID.randomUUID().toString(),label = "School",
            identifier = "study@example.test",favorite = false)
        fun linked(id: String, provider: Record, label: String) =
            Record(serviceId = id,serviceName = Catalog.all.getValue(id).name,title = Catalog.all.getValue(id).name,
                signIn = SignIn.Provider,providerId = provider.id,label = label)
        val records = listOf(personal,work,school,linked("render",personal,"Sandbox"),linked("render",work,"Studio"),
            linked("vercel",work,"Deployments"),samples()[2])
        records.forEach { action { save(it,false) {} } }
        action { dismiss(); clearFeedback() }
        rule.onNodeWithText(work.identifier).assertDoesNotExist()
        render("grouphome")
        openPersonalShortcut()
        assertEquals(personal.id,session.detail)
        icon("Back")
        icon("Favorites")
        rule.onNodeWithContentDescription("3 accounts").assertDoesNotExist()
        rule.onNode(hasText("Work") and hasText("Google")).performClick()
        assertEquals(work.id,session.detail)
        icon("Back")
        tap("Accounts")
        val trace = WindowTrace(rule)
        trace.measure("Open service group") {
            icon("3 accounts")
            rule.onNodeWithText("2 linked services").assertIsDisplayed()
        }
        trace.assertContinuous()
        render("groupmembers")
        tap("Add Google account")
        rule.onNodeWithText("New account").assertExists()
        rule.onNodeWithText("Choose a service").assertDoesNotExist()
        rule.onNodeWithContentDescription("Edit account title").performClick()
        rule.onNode(hasText("Account title") and hasSetTextAction()).assertTextContains("Google")
        icon("Back")
        tap("School")
        icon("Edit")
        field("Account nickname (optional)","University")
        tap("Save changes")
        icon("Back")
        rule.onNodeWithText("University").assertExists()
        icon("Back")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("2 accounts"))
        icon("2 accounts")
        action { set(Appearance("Dark",reduced = true)); clearFeedback() }
        render("grouplinked")
        tap("Studio")
        tap("View Google account")
        assertEquals(work.id,session.detail)
        icon("Back")
        icon("Back")
        tap("Add Render account")
        chooseMethod("Another account")
        tap("Choose an account")
        tap(school.identifier)
        field("Account nickname (optional)","Project")
        tap("Save")
        val newItem = session.now.vault!!.records.last()
        assertEquals("render",newItem.serviceId)
        assertEquals(school.id,newItem.providerId)
        icon("Back")
        rule.onNodeWithText("3 accounts").assertExists()
        tap("Project")
        tap("Delete account")
        tap("Delete")
        rule.onNodeWithText("2 accounts").assertExists()
        tap("Sandbox")
        tap("Delete account")
        tap("Delete")
        rule.onNodeWithContentDescription("2 accounts").assertDoesNotExist()
        tap("Render")
        assertEquals(records[4].id,session.detail)
        icon("Back")
        rule.onNodeWithText("Search vault").performTextInput(work.identifier)
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.onNodeWithContentDescription("3 accounts").assertDoesNotExist()
        rule.onNodeWithText("Linked services").assertExists()
        rule.onNode(hasText("Work") and hasText("Google")).performClick()
        assertEquals(work.id,session.detail)
        icon("Back")
        icon("Clear search")
        icon("Settings")
        tap("Appearance")
        tap("Show individual accounts")
        assertFalse(session.now.appearance.groupAccounts)
        icon("Back")
        icon("Back")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("University"))
        tap("University")
        assertEquals(school.id,session.detail)
        icon("Back")
        tap("Accounts")
        tap("All categories")
        rule.onNode(hasText("Developer tools") and isSelectable()).performScrollTo().performClick()
        rule.onNodeWithText("Accounts").assertIsSelected()
        rule.onNodeWithContentDescription("Clear category").assertIsDisplayed()
        icon("Lock now")
        assertNull(session.now.vault)
        action { unlock(TEST_KEY) }
        rule.onNodeWithText("All").assertIsSelected()
        icon("Lock now")
    }

    @Test fun groupsRestart() {
        check(session.now.exists)
        assertFalse(session.now.appearance.groupAccounts)
        action { unlock(TEST_KEY) }
        val saved = session.now.vault!!
        rule.onNodeWithContentDescription("3 accounts").assertDoesNotExist()
        icon("Settings")
        tap("Appearance")
        tap("Group by service")
        icon("Back")
        icon("Back")
        icon("3 accounts")
        rule.onNodeWithText("University").assertExists()
        assertEquals(saved,session.now.vault)
        icon("Lock now")
        rule.onNodeWithText("University").assertDoesNotExist()
        action { unlock(TEST_KEY) }
        rule.onNodeWithText("Search vault").assertIsDisplayed()
    }

    @Test fun linkedReturnState() {
        check(!session.now.exists)
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        val google = samples().first()
        fun linked(name: String, provider: Record) = Record(serviceId = name.lowercase(),
            serviceName = name,title = name,signIn = SignIn.Provider,providerId = provider.id)
        val github = linked("GitHub",google)
        val render = linked("Render",github)
        val others = listOf("Brevo","Discord","Docker","Expo","Figma").map { linked(it,google) }
        for (record in listOf(google,github,render) + others) action { save(record,false) {} }
        action { dismiss(); clearFeedback() }
        fun scrollTo(label: String) {
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label))
        }
        fun expand() {
            rule.onNodeWithText("Email or username").assertIsDisplayed()
            scrollTo("View all 6 services")
            tap("View all 6 services")
            scrollTo("Through GitHub")
            rule.onNode(hasText("Through GitHub") and hasStateDescription("Collapsed")).assertExists()
            tap("Through GitHub")
            scrollTo("Render")
        }
        fun renderTop() = rule.onNodeWithText("Render").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        openPersonalShortcut()
        expand()
        val top = renderTop()
        tap("Render")
        assertEquals(render.id,session.detail)
        icon("Back")
        action {}
        assertEquals(google.id,session.detail)
        assertEquals(top,renderTop(),1f)
        rule.onNode(hasText("Through GitHub") and hasStateDescription("Expanded")).assertIsDisplayed()
        icon("Back")
        openPersonalShortcut()
        expand()
        action { lock() }
        action { unlock(TEST_KEY) }
        assertEquals(google.id,session.detail)
        expand()
    }

    @Test fun servicePickerMotion() {
        check(!session.now.exists)
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        action { dismiss() }
        val clock = rule.mainClock
        fun transition(target: SemanticsMatcher, title: String, back: Boolean = false) {
            clock.autoAdvance = false
            val early = try {
                rule.onNode(target and hasClickAction()).performSemanticsAction(
                    androidx.compose.ui.semantics.SemanticsActions.OnClick) { assertTrue(it()) }
                clock.advanceTimeBy(48)
                rule.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
            } finally { clock.autoAdvance = true }
            rule.waitForIdle()
            val end = rule.onNodeWithText(title).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals(end.top,early.top,.5f)
            val dx = early.left - end.left
            assertTrue("$title back=$back offset=$dx",if (back) dx < 0f else dx > 0f)
        }
        icon("Add")
        tap("Account")
        transition(hasText("Google"),"New account")
        transition(hasText("Service"),"Choose a service")
        transition(hasContentDescription("Back"),"New account",back = true)
        transition(hasText("Service"),"Choose a service")
        transition(hasText("GitHub"),"New account",back = true)
        icon("Back")
        tap("Discard changes")
        rule.onNodeWithText("Choose a service").assertIsDisplayed()
        transition(hasText("Google"),"New account")
    }

    @Test fun signInChains() {
        check(!session.now.exists)
        action { set(Appearance("Light",reduced = true)) }
        action { create(TEST_KEY) }
        val (personal,work) = samples()
        action { save(personal,false) {} }
        action { save(work,false) {} }
        action { dismiss() }
        startService("GitHub")
        tap(personal.identifier)
        field("Service username (optional)","studio-dev")
        tap("Save")
        action { clearFeedback() }
        val github = session.now.vault!!.dependents(personal.id).single()
        rule.onNodeWithText("Link a service").assertExists()
        icon("Back")
        startService("Render")
        rule.onNodeWithText("Via Google · Personal").assertExists()
        render("chain-picker")
        tap("studio-dev")
        tap("Save")
        action { clearFeedback() }
        val saved = session.now.vault!!
        val service = saved.dependents(github.id).single()
        assertEquals("render",service.serviceId)
        assertTrue(service.password.isEmpty())
        rule.onNodeWithText("Sign-in chain").assertIsDisplayed()
        rule.onAllNodes(hasContentDescription("Copy ",substring = true)).assertCountEquals(0)
        render("chain")
        tap("GitHub")
        render("chain-middle")
        assertEquals(github.id,session.detail)
        rule.onNodeWithText("Linked services").assertIsDisplayed()
        tap("View Google account")
        tap("Through GitHub")
        rule.onNodeWithText("Via GitHub").assertIsDisplayed()
        render("chain-branch")
        tap("Render")
        icon("Back")
        rule.onNodeWithText("Search vault").assertIsDisplayed()
        rule.onNodeWithText("Search vault").performTextInput(personal.identifier)
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.onNodeWithText("Linked services").assertExists()
        rule.onNodeWithText("GitHub").assertExists()
        tap("Render")
        action { set(Appearance("Dark",reduced = true)) }
        render("chain-dark")
        tap("GitHub")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Delete account"))
        tap("Delete account")
        tap("Review linked services")
        rule.onNodeWithText("Linked services").assertIsDisplayed()
        icon("Edit")
        tap(personal.identifier)
        rule.onNodeWithText("Render").assertDoesNotExist()
        rule.onNodeWithText("studio-dev").assertDoesNotExist()
        tap(work.identifier)
        tap("Save changes")
        rule.onNodeWithText("Change sign-in details?").assertExists()
        tap("Save changes")
        val latest = session.now.vault!!
        assertEquals(work,SignInChains(latest.records).providers(service.id).last())
        val groups = AccountGroups(latest.records)
        fun linkedTo(id: String) = groups.organize(VaultFilter.All,true,id,session::matchesOwn).linked
        assertTrue(linkedTo(personal.identifier).isEmpty())
        assertTrue(service in linkedTo(work.identifier))
        action { lock() }
        action { unlock(TEST_KEY) }
        assertEquals(latest.records,session.now.vault!!.records)
        action { unlock(TEST_KEY) {} }
        val name = qaName()
        action { export(PORTABLE_KEY,name) {} }
        QaDownloads(context).verifyAndRemove(name,latest.records)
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
        field("Account nickname (optional)","Work")
        tap("Use this account")
        assertEquals(1,session.now.vault!!.records.size)
        field("Account nickname (optional)","Studio")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        rule.onNodeWithText("work@example.test").performScrollTo().assertIsDisplayed()
        render("linkededitor")
        field("Service username (optional)","studio-dev")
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
        rule.onNodeWithText("studio-dev").assertIsDisplayed()
        rule.onNodeWithText("Website").assertExists()
        rule.onAllNodes(hasContentDescription("Copy ",substring = true)).assertCountEquals(0)
        render("linkedservice")
        tap("View Google account")
        rule.onNodeWithText("No password saved").assertExists()
        rule.onNode(hasContentDescription("Copy email or username for Google",substring = true)).assertIsDisplayed()
        startService("Render",true)
        field("Service username (optional)","discard-me")
        icon("Back")
        tap("Discard changes")
        rule.onNodeWithText("Choose a service").assertIsDisplayed()
        rule.onNodeWithText("Search services").performTextInput("Vercel")
        tap("Vercel")
        rule.onNodeWithText("discard-me").assertDoesNotExist()
        tap("Save")
        assertEquals(2,session.now.vault!!.dependents(work.id).size)
        icon("Add to favorites")
        action { clearFeedback() }
        tap("View Google account")
        render("identity")
        val trace = WindowTrace(rule)
        trace.measure("Protected identity") {
            tap("Delete account")
            rule.onNodeWithText("Can’t delete this account yet").assertExists()
            tap("Review linked services")
        }
        trace.assertContinuous()
        tap("Render")
        tap("View Google account")
        icon("Edit")
        rule.onNode(hasStateDescription("Collapsed") and hasText("Email or username only")).performClick()
        rule.onNodeWithText("Another account").assertExists()
        rule.onNode(hasStateDescription("Expanded") and hasText("Email or username only")).performClick()
        field("Email or username","studio@example.test")
        tap("Save changes")
        tap("Save changes")
        val groups = AccountGroups(session.now.vault!!.records)
        fun linkedTo(term: String) = groups.organize(VaultFilter.All,true,term,session::matchesOwn).linked
        assertTrue(renderAccount in linkedTo("studio@example.test"))
        assertFalse(renderAccount in linkedTo("work@example.test"))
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
        rule.onNodeWithText("Search accounts or services").performTextInput("Studio SSO")
        tap("Use “Studio SSO”")
        field("Email or username","qa-user")
        tap("Use this account")
        icon("Back")
        tap("Discard changes")
        assertEquals(listOf(google),session.now.vault!!.records)
        rule.onNodeWithText("Choose a service").assertIsDisplayed()
        rule.onNodeWithText("Search services").performTextInput("Render")
        tap("Render")
        rule.onNodeWithText("Studio SSO").assertDoesNotExist()
        chooseMethod("Another account")
        tap("Choose an account")
        rule.onNodeWithText("Search accounts or services").performTextInput("Studio SSO")
        tap("Use “Studio SSO”")
        field("Email or username","qa-user")
        tap("Use this account")
        tap("Save")
        rule.onNodeWithText("Sign-in account").assertExists()
        icon("Back")
        openPersonalShortcut()
        icon("Edit")
        chooseMethod("Another account")
        tap("Choose an account")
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

    @Test fun passphraseVisibility() {
        tap("Create vault")
        icon("Reveal Vault passphrase")
        icon("Reveal Confirm passphrase")
        rule.onNodeWithContentDescription("Reveal Vault passphrase").assertExists()
        icon("Hide Confirm passphrase")
        rule.onNodeWithContentDescription("Reveal Confirm passphrase").assertExists()
        icon("Reveal Vault passphrase")
        icon("Back")
        tap("Create vault")
        rule.onNodeWithContentDescription("Reveal Vault passphrase").assertExists()
        assertNull(session.now.reveal)
    }

    @Test fun standaloneGenerator() {
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        action { dismiss() }
        val before = session.now.vault
        render("empty-tools")
        icon("Password generator")
        rule.onNodeWithText("20 characters").assertIsDisplayed()
        rule.onNodeWithText("Copy password").assertIsDisplayed()
        rule.onNodeWithText("Use password").assertDoesNotExist()
        render("generator")
        icon("Reveal generated password")
        assertEquals("generated",session.now.reveal)
        icon("Generate another password")
        rule.onNodeWithText("New password ready").assertExists()
        val shown = rule.onNodeWithContentDescription("Hide generated password")
        shown.assertIsDisplayed()
        rule.onNodeWithContentDescription("Password length")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { assertTrue(it(22f)) }
        rule.onNodeWithText("22 characters").assertExists()
        shown.assertIsDisplayed()
        icon("Decrease length")
        shown.assertIsDisplayed()
        tap("Symbols")
        shown.assertExists()
        icon("Hide generated password")
        icon("Generate another password")
        assertNull(session.now.reveal)
        icon("Reveal generated password")
        tap("Copy password")
        rule.onNodeWithText("Before you copy").assertIsDisplayed()
        assertNull(session.now.reveal)
        tap("Cancel")
        assertFalse(session.warned)
        icon("Reveal generated password")
        icon("Back")
        assertNull(session.now.reveal)
        icon("Add")
        render("utility-menu")
        tap("Password generator")
        rule.onNodeWithText("21 characters").assertIsDisplayed()
        rule.onNodeWithText("Symbols").assertIsOff()
        icon("Reveal generated password")
        action { lock() }
        assertNull(session.now.reveal)
        rule.onNodeWithText("Copy password").assertDoesNotExist()
        action { unlock(TEST_KEY) }
        action { set(Appearance("Dark")) }
        icon("Password generator")
        rule.onNodeWithText("21 characters").assertExists()
        rule.onNodeWithText("Symbols").assertIsOff()
        render("generator-dark")
        androidx.test.espresso.Espresso.pressBack()
        assertEquals(before,session.now.vault)
        icon("Add")
        tap("Account")
        tap("Google")
        rule.onNodeWithContentDescription("Reveal Password").assertExists()
        rule.onNodeWithText("Generate password").assertDoesNotExist()
        rule.onNodeWithText("Password generator").assertDoesNotExist()
        render("new-account")
        assertEquals(before,session.now.vault)
    }

    @Test fun passwordEditor() {
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        action { dismiss() }
        val original = samples().first().copy(website = "https://example.test")
        action { save(original,false) {} }
        action { dismiss(); clearFeedback() }
        openPersonalShortcut()
        rule.onNodeWithContentDescription("Copy email or username for Google, Personal").assertIsDisplayed()
        rule.onNodeWithContentDescription("Copy password for Google, Personal").assertIsDisplayed()
        rule.onNodeWithText("Website").assertExists()
        rule.onAllNodes(hasContentDescription("Copy ",substring = true)).assertCountEquals(2)
        icon("Edit")
        rule.onNodeWithText("Generate password").assertDoesNotExist()
        rule.onNodeWithText("Password generator").assertDoesNotExist()
        rule.onNodeWithContentDescription("Reveal Password").assertIsDisplayed()
        render("edit-account")
        field("Account nickname (optional)","Renamed")
        tap("Save changes")
        action { lock() }
        action { unlock(TEST_KEY) }
        val saved = session.now.vault!!.records.single()
        assertTrue(original.password == saved.password)
        assertEquals("Renamed",saved.label)
    }

    @Test fun quickReturn() {
        action { create(TEST_KEY) }
        action { dismiss() }
        action { save(samples().first(),false) {} }
        action { dismiss(); clearFeedback() }
        icon("Settings")
        tap("Security")
        tap("5 minutes")
        assertEquals(300,session.now.appearance.seconds)
        render("inactivity")
        icon("Back")
        icon("Back")
        openPersonalShortcut()
        icon("Edit")
        field("Account nickname (optional)","Unsaved nickname")
        icon("Reveal Password")
        val generation = session.now.generation
        val scenario = rule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        assertNull(session.now.reveal)
        assertEquals(View.VISIBLE,cover.visibility)
        assertNotNull(session.now.vault)
        scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitUntil(5000) { cover.visibility == View.GONE }
        assertEquals(generation,session.now.generation)
        rule.onNodeWithText("Unsaved nickname").assertExists()
        rule.onNodeWithContentDescription("Reveal Password").assertExists()
        icon("Back")
        tap("Discard changes")
        tap("Delete account")
        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        rule.onNodeWithText("Delete").assertDoesNotExist()
        rule.onNodeWithText("Personal").assertExists()
        action { unlock(TEST_KEY) {} }
        assertTrue(session.now.verified)
        scenario.moveToState(Lifecycle.State.CREATED)
        assertFalse(session.now.verified)
        scenario.moveToState(Lifecycle.State.RESUMED)
        assertNotNull(session.now.vault)
        action { lock() }
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
    }

    @Test fun suspendedReturn() {
        action { create(TEST_KEY) }
        action { dismiss(); set(Appearance(seconds = 300)); interact() }
        val scenario = rule.activityRule.scenario
        val original = session.now.generation
        // Simulate Android suspending the deadline coroutine. Only the QA
        // session's last input changes. Never adjust the device clock.
        val last = Session::class.java.getDeclaredField("last").apply { isAccessible = true }
        val active = session
        fun idleFor(seconds: Int) {
            scenario.moveToState(Lifecycle.State.CREATED)
            rule.runOnUiThread {
                assertEquals(View.VISIBLE,cover.visibility)
                last.setLong(active,android.os.SystemClock.elapsedRealtime() - seconds * 1000L)
            }
            scenario.moveToState(Lifecycle.State.RESUMED)
        }
        idleFor(240)
        assertNotNull(active.now.vault)
        assertEquals(original,active.now.generation)
        assertTrue(android.os.SystemClock.elapsedRealtime() - last.getLong(active) >= 240000)
        idleFor(300)
        assertNull(active.now.vault)
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
    }

    @Test fun awayTimeout() {
        action { create(TEST_KEY) }
        action { dismiss(); set(Appearance(seconds = 30)); interact() }
        val scenario = rule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        assertNotNull(session.now.vault)
        Thread.sleep(31000)
        scenario.moveToState(Lifecycle.State.RESUMED)
        assertNull(session.now.vault)
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
        action { unlock(TEST_KEY) }
        assertNotNull(session.now.vault)
    }

    @Test fun concurrentUpdate() {
        action { create(TEST_KEY) }
        action { dismiss() }
        action { save(samples().first(),false) {} }
        action { dismiss() }
        val scenario = rule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        val other = VaultRepository(context,LocalFiles(context))
        kotlinx.coroutines.runBlocking {
            other.unlock(TEST_KEY).use {
                val updated = it.vault.changed(samples().take(2))
                other.replace(it.vault,updated,it.key)
            }
        }
        scenario.moveToState(Lifecycle.State.RESUMED)
        action {}
        assertEquals(2,session.now.vault!!.records.size)
        rule.onNodeWithContentDescription("2 accounts").assertExists()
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
        rule.onNodeWithText("Choose a service").assertIsDisplayed()
        icon("Back")
        openPersonalShortcut()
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
        assertNotNull(session.now.vault)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.onNodeWithText("Account").assertIsDisplayed()
    }

    private fun inputs(view: View): List<EditText> = when (view) {
        is EditText -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { inputs(view.getChildAt(it)) }
        else -> emptyList()
    }

    @Test fun authenticationFeedback() {
        action { set(Appearance("Light")) }
        action { create(TEST_KEY) }
        action { lock() }
        choose("Unlock")
        rule.waitUntil(30000) { !session.now.busy && session.now.error != null }
        val issue = requireNotNull(session.now.issue(ErrorTarget.Passphrase))
        val message = rule.onNodeWithText(issue).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(message.top >= rule.onNodeWithText("Vault passphrase").getUnclippedBoundsInRoot().bottom)
        rule.onNodeWithContentDescription("Dismiss").assertDoesNotExist()
        render("passphrase-error")
        rule.runOnIdle { inputs(root).single().setText("draft") }
        rule.onNodeWithText(issue).assertDoesNotExist()
        File(context.noBackupFilesDir,"bio.v1").writeBytes(ByteArray(59))
        action { lock() }
        rule.runOnIdle { session.biometric(rule.activity) }
        val reset = requireNotNull(session.now.issue(ErrorTarget.BiometricReset))
        rule.onNodeWithText(reset).assertIsDisplayed()
        rule.onNodeWithText("Use biometrics").assertDoesNotExist()
        render("unlock-reset")
        rule.runOnIdle { session.set(Appearance("Dark",reduced = true)) }
        render("unlock-reset-dark")
        action { unlock(TEST_KEY) }
        action { save(samples().first(),false) {} }
        assertTrue(session.now.reminder)
        val heading = rule.onNodeWithContentDescription("Settings")
        val before = heading.getUnclippedBoundsInRoot()
        val failure = "Couldn’t save. Check the fields and device storage, then try again."
        rule.runOnIdle { session.error(failure) }
        assertEquals(before,heading.getUnclippedBoundsInRoot())
        val warning = rule.onNodeWithText(failure).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(warning.bottom < rule.onNodeWithText("Search vault").getUnclippedBoundsInRoot().top)
        render("toast-error")
        icon("Dismiss")
        assertEquals(before,heading.getUnclippedBoundsInRoot())
        assertNull(session.now.error)
        assertTrue(session.now.reminder)
    }

    @Test fun pageToastNavigation() {
        action { create(TEST_KEY) }
        action { dismiss() }
        icon("Settings")
        tap("Security")
        val message = "Couldn’t change your vault passphrase. Check your current passphrase and available storage."
        val back = rule.activity.onBackPressedDispatcher
        for (gesture in listOf(true,false)) {
            tap("Change passphrase")
            val title = rule.onNodeWithContentDescription("Back")
            val position = title.getUnclippedBoundsInRoot()
            rule.runOnIdle { session.error(message) }
            rule.onNodeWithText(message).assertIsDisplayed()
            assertEquals(position,title.getUnclippedBoundsInRoot())
            if (gesture) {
                fun start() = rule.runOnIdle {
                    back.dispatchOnBackStarted(BackEventCompat(0f,100f,0f,BackEventCompat.EDGE_LEFT))
                    back.dispatchOnBackProgressed(BackEventCompat(120f,100f,.35f,BackEventCompat.EDGE_LEFT))
                }
                start()
                rule.runOnIdle { back.dispatchOnBackCancelled() }
                rule.onNodeWithText(message).assertIsDisplayed()
                start()
                rule.runOnIdle { back.onBackPressed() }
            } else icon("Back")
            rule.onNodeWithText("Lock after inactivity").assertIsDisplayed()
            rule.onNodeWithText(message).assertDoesNotExist()
            assertNull(session.now.error)
        }
    }

    // Run after FlowTest#fingerprintSetup, preserving only the disposable QA vault.
    private fun startUnlockPrompt() {
        check(session.now.bioEnabled && session.now.vault == null)
        action { set(Appearance("Light")) }
        rule.runOnIdle { inputs(root).single().setText("synthetic draft") }
        icon("Reveal Vault passphrase")
        assertNotNull(session.now.reveal)
        choose("Use biometrics")
        rule.waitUntil(10000) { !rule.activity.hasWindowFocus() && cover.visibility == View.GONE &&
            session.now.unlockPrompt }
        rule.runOnIdle {
            assertTrue(session.biometricPending)
            assertTrue(inputs(root).isEmpty())
            assertNull(session.now.reveal)
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                root.getChildAt(0).importantForAccessibility)
        }
        render("unlock-prompt")
    }

    @Test fun unlockPromptCancel() {
        startUnlockPrompt()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        rule.waitUntil(5000) {
            val window = automation.rootInActiveWindow
            if (window?.packageName?.toString() != "com.android.systemui") false
            else window.findAccessibilityNodeInfosByText("Use passphrase").any {
                it.isVisibleToUser && it.text.toString().equals("Use passphrase",ignoreCase = true) &&
                    it.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }
        rule.waitUntil(10000) { rule.activity.hasWindowFocus() && !session.now.busy && cover.visibility == View.GONE }
        action {
            assertNull(now.vault)
            assertNull(now.reveal)
            assertTrue(now.bioEnabled)
            val input = inputs(root).single()
            assertTrue(input.text.toString() == "synthetic draft")
            assertNotNull(input.transformationMethod)
        }
    }

    // Observe only state flags and draw counts in the disposable QA activity.
    // Do not read the contents of the system prompt or the user's vault.
    @Test fun fingerprintHandoff() {
        startUnlockPrompt()
        val activity = rule.activity
        val active = session
        val shield = cover
        val view = root
        val observer = activity.window.decorView.viewTreeObserver
        val counts = mutableMapOf<String,Int>()
        val draw = android.view.ViewTreeObserver.OnDrawListener {
            val ui = active.now
            val stage = when {
                ui.vault != null -> "home"
                active.biometricPending -> "prompt"
                ui.busy -> "opening"
                else -> "locked"
            }
            val status = "$stage focus=${activity.hasWindowFocus()} cover=${shield.visibility == View.VISIBLE} editor=${inputs(view).isNotEmpty()}"
            counts[status] = (counts[status] ?: 0) + 1
        }
        rule.runOnIdle {
            observer.addOnDrawListener(draw)
            android.util.Log.i("PrivaWindowTest","QA unlock prompt ready")
        }
        try {
            rule.waitUntil(90000) { !active.now.busy && activity.hasWindowFocus() && shield.visibility == View.GONE }
            rule.onNodeWithText("Search vault").assertIsDisplayed()
            rule.runOnIdle {
                assertEquals(listOf(samples().first()),active.now.vault?.records)
                assertFalse(active.now.verified)
                secure(activity.window.decorView)
            }
        } finally {
            rule.runOnUiThread {
                observer.removeOnDrawListener(draw)
                android.util.Log.i("PrivaWindowTest","QA handoff $counts")
                active.lock()
            }
        }
        rule.onNodeWithText("Unlock Priva").assertIsDisplayed()
        assertTrue(counts.toString(),counts.keys.any { it.startsWith("home focus=true cover=false") })
        assertFalse(counts.toString(),counts.keys.any { "cover=true" in it ||
            it.startsWith("locked") || (it.startsWith("opening") && "editor=true" in it) })
    }

    @Test fun unlockPromptSuccess() {
        startUnlockPrompt()
        rule.waitUntil(60000) { !session.now.busy && rule.activity.hasWindowFocus() && cover.visibility == View.GONE }
        action {
            assertEquals(listOf(samples().first()),now.vault?.records)
            assertFalse(now.verified)
            lock()
        }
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

    // The toolbar Back button does not exercise NavHost's predictive transitions.
    @Test fun predictiveBack() {
        check(!session.now.exists)
        action { create(TEST_KEY) }
        action { dismiss() }
        val back = rule.activity.onBackPressedDispatcher
        val clock = rule.mainClock
        for (reduced in listOf(false,true)) {
            action { set(Appearance(if (reduced) "Dark" else "Light",reduced = reduced)) }
            icon("Settings")
            rule.waitForIdle()
            val title = rule.onNodeWithText("Settings").fetchSemanticsNode()
            val start = rule.runOnIdle { title.boundsInRoot }
            for (edge in listOf(BackEventCompat.EDGE_LEFT,BackEventCompat.EDGE_RIGHT)) {
                val sign = if (edge == BackEventCompat.EDGE_LEFT) 1 else -1
                fun event(progress: Float) = BackEventCompat(0f,100f,progress,edge)
                fun offset(progress: Float): Float {
                    rule.runOnUiThread { back.dispatchOnBackProgressed(event(progress)) }
                    clock.advanceTimeBy(80)
                    return rule.runOnIdle {
                        secure(rule.activity.window.decorView)
                        assertEquals(View.GONE,cover.visibility)
                        val box = title.boundsInRoot
                        assertEquals(start.height,box.height,.5f)
                        assertEquals(start.top,box.top,.5f)
                        (box.left - start.left) * sign
                    }
                }
                clock.autoAdvance = false
                try {
                    rule.runOnUiThread { back.dispatchOnBackStarted(event(0f)) }
                    val early = offset(.18f)
                    val middle = offset(.4f)
                    val reverse = offset(.2f)
                    if (reduced) {
                        for (value in listOf(early,middle,reverse)) assertEquals(0f,value,.5f)
                    } else {
                        assertTrue("edge=$edge offsets=$early,$middle,$reverse",
                            early > 0 && middle > early && reverse in 0f..<middle)
                    }
                } finally {
                    rule.runOnUiThread { back.dispatchOnBackCancelled() }
                    clock.autoAdvance = true
                }
                rule.waitForIdle()
                rule.onNodeWithText("Settings").assertIsDisplayed()
                rule.runOnIdle { assertEquals(start,title.boundsInRoot) }
            }
            // Finish a new gesture after the cancelled ones, including when
            // reduced motion gives the transition a duration of zero.
            rule.runOnIdle {
                back.dispatchOnBackStarted(BackEventCompat(0f,100f,0f,BackEventCompat.EDGE_LEFT))
                back.dispatchOnBackProgressed(BackEventCompat(150f,100f,.6f,BackEventCompat.EDGE_LEFT))
            }
            rule.runOnIdle { back.onBackPressed() }
            rule.onNodeWithText("Search vault").assertIsDisplayed()
        }
    }

    // Sample the synthetic QA content in memory only. A blank light canvas
    // has no dark foreground and an opaque black flash has no light areas.
    @Test fun navigationContinuity() {
        check(!session.now.exists)
        action { set(Appearance("Light")); create(TEST_KEY) }
        action { dismiss() }
        for (item in samples()) action { save(item,false) {} }
        action { dismiss(); clearFeedback() }
        val trace = WindowTrace(rule)
        val clock = rule.mainClock
        val blank = mutableListOf<String>()
        fun sample(name: String, frame: Int) {
            rule.runOnIdle {
                secure(rule.activity.window.decorView)
                check(cover.visibility == View.GONE)
                val image = Bitmap.createBitmap(root.width/4,root.height/4,Bitmap.Config.ARGB_8888)
                try {
                    root.draw(Canvas(image).apply { scale(.25f,.25f) })
                    val pixels = IntArray(image.width * image.height)
                    image.getPixels(pixels,0,image.width,0,0,image.width,image.height)
                    val dark = pixels.count { android.graphics.Color.green(it) < 180 }
                    val light = pixels.count { android.graphics.Color.green(it) > 190 }
                    if (dark < 30 || light < pixels.size / 5) blank.add("$name/$frame ($dark,$light)")
                } finally { image.recycle() }
            }
        }
        fun transition(name: String, target: SemanticsMatcher) {
            trace.measure(name) {
                clock.autoAdvance = false
                try {
                    rule.onNode(target).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) {
                        assertTrue(it())
                    }
                    repeat(16) { frame ->
                        clock.advanceTimeBy(16)
                        sample(name,frame)
                    }
                } finally { clock.autoAdvance = true }
            }
        }
        transition("Accounts tab",hasText("Accounts") and isSelectable())
        transition("Category chooser",hasText("All categories") and hasClickAction())
        transition("Category selection",hasText("Accounts & work") and isSelectable())
        transition("Open group",hasContentDescription("2 accounts"))
        transition("Group to detail",hasText("Personal") and hasClickAction())
        transition("Back to group",hasContentDescription("Back"))
        transition("Back to Accounts",hasContentDescription("Back"))
        transition("Show All",hasText("All") and isSelectable())
        transition("Settings",hasContentDescription("Settings"))
        transition("Return home",hasContentDescription("Back"))
        transition("Open Add",hasContentDescription("Add"))
        transition("Choose account",hasText("Account") and hasClickAction())
        transition("Select service",hasText("Google") and hasClickAction())
        rule.onNodeWithText("New account").assertIsDisplayed()
        transition("Show discard",hasContentDescription("Back"))
        transition("Discard to picker",hasText("Discard changes") and hasClickAction())
        rule.onNodeWithText("Choose a service").assertIsDisplayed()
        transition("Leave picker",hasContentDescription("Back"))
        transition("Open generator",hasContentDescription("Password generator"))
        transition("Exit generator",hasContentDescription("Back"))
        trace.assertContinuous()
        assertTrue("Unexpected blank samples $blank",blank.isEmpty())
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
            rule.onNodeWithText("Choose a service").assertIsDisplayed()
        }
        icon("Back")
        openPersonalShortcut()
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
        openPersonalShortcut()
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
        rule.onNodeWithText("What would you like to do?").performTouchInput {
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
