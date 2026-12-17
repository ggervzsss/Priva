package app.priva.vault

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.service.credentials.CredentialProviderService
import android.service.credentials.GetCredentialRequest
import android.service.credentials.CreateCredentialRequest
import android.credentials.CredentialOption
import androidx.credentials.PasswordCredential
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.credentials.provider.CallingAppInfo
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class PasswordTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext.also { check(it.packageName == QA_ID) }
    private val repo = VaultRepository(context,LocalFiles(context))
    private val site = "https://login.example.test"

    // Synthetic framework requests using the installed browser's actual signer.
    @Test fun browserRequests() {
        val info = context.packageManager.getPackageInfo(CHROME,PackageManager.PackageInfoFlags.of(
            PackageManager.GET_SIGNING_CERTIFICATES.toLong())).signingInfo!!
        val user = "site@example.test"
        val data = Bundle().apply {
            putString("androidx.credentials.BUNDLE_KEY_ID",user)
            putString("androidx.credentials.BUNDLE_KEY_PASSWORD","synthetic")
        }
        val caller = android.service.credentials.CallingAppInfo(CHROME,info,site)
        val type = PasswordCredential.TYPE_PASSWORD_CREDENTIAL
        val create = Intent().putExtra(CredentialProviderService.EXTRA_CREATE_CREDENTIAL_REQUEST,
            CreateCredentialRequest(caller,type,data))
        val request = CredentialBridge.read(context,create,true)
        val record = request.target.saving(requireNotNull(request.submitted),null)
        assertEquals(site,record.website)
        assertNull(record.appPin)
        val allowed = Bundle().apply {
            putStringArrayList("androidx.credentials.BUNDLE_KEY_ALLOWED_USER_IDS",arrayListOf(user))
        }
        val option = CredentialOption.Builder(type,allowed,allowed).build()
        fun get(origin: String): PasswordRequest {
            val browser = android.service.credentials.CallingAppInfo(CHROME,info,origin)
            val intent = Intent().putExtra(CredentialProviderService.EXTRA_GET_CREDENTIAL_REQUEST,
                GetCredentialRequest(browser,listOf(option)))
            return CredentialBridge.read(context,intent,false)
        }
        val vault = Vault(listOf(record,record.copy(identifier = "another")))
        val read = get(site)
        assertEquals(setOf(user),read.allowed)
        assertEquals(listOf(record),read.target.matches(vault,read.allowed))
        assertTrue(get("$site.evil.test").target.matches(vault).isEmpty())
        for (bad in listOf("http://login.example.test","$site:8443","https://someone@login.example.test"))
            assertTrue(runCatching { get(bad) }.isFailure)
    }

    @Test fun identityAndPrivacy() {
        val pm = context.packageManager
        val serviceFlags = PackageManager.ComponentInfoFlags.of(0)
        assertEquals("android.permission.BIND_AUTOFILL_SERVICE",
            pm.getServiceInfo(ComponentName(context,PrivaAutofill::class.java),serviceFlags).permission)
        assertEquals("android.permission.BIND_CREDENTIAL_PROVIDER_SERVICE",
            pm.getServiceInfo(ComponentName(context,PrivaCredentials::class.java),serviceFlags).permission)
        assertFalse(pm.getActivityInfo(ComponentName(context,PasswordActivity::class.java),serviceFlags).exported)
        assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission("android.permission.INTERNET"))

        val info = pm.getPackageInfo(CHROME,PackageManager.PackageInfoFlags.of(
            PackageManager.GET_SIGNING_CERTIFICATES.toLong())).signingInfo!!
        val destination = CredentialBridge.verify(context,CallingAppInfo(CHROME,info,site))
        assertEquals(site,destination.name)
        for (bad in listOf(CallingAppInfo(CHROME,info,"http://login.example.test"),
            CallingAppInfo(CHROME,info,null),CallingAppInfo("app.priva.testlogin",info,site)))
            assertTrue(runCatching { CredentialBridge.verify(context,bad) }.isFailure)

        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val first = samples()[0].copy(website = site)
        val other = samples()[1].copy(website = "https://other.example.test")
        fun ready(vm: Session) {
            rule.waitUntil(30000) { !vm.now.busy }
            rule.waitForIdle()
            assertNull(vm.now.error)
        }
        rule.runOnIdle { session.create(TEST_KEY) }
        ready(session)
        rule.runOnIdle { session.dismiss(); session.save(first,false) {} }
        ready(session)
        rule.runOnIdle { session.save(other,false) {} }
        ready(session)
        val monitor = instrumentation.addMonitor(PasswordActivity::class.java.name,null,false)
        val launch = Handoffs.form(context,PasswordRequest(destination))
        try {
            rule.runOnIdle { launch.send() }
            val activity = requireNotNull(instrumentation.waitForMonitorWithTimeout(monitor,10000)) as PasswordActivity
            val access = ViewModelProvider(activity)[Session::class.java]
            rule.waitUntil(15000) { activity.hasWindowFocus() }
            assertNull(access.now.vault)
            rule.onNodeWithText(first.identifier).assertDoesNotExist()
            fun render(name: String) {
                rule.waitForIdle()
                val image = rule.runOnIdle {
                    assertTrue(activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
                    val root = activity.findViewById<ViewGroup>(android.R.id.content)
                    assertFalse(root.getChildAt(1).isShown)
                    Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
                }
                File(context.cacheDir,"$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
                image.recycle()
            }
            render("locked")
            rule.runOnIdle { access.unlock(TEST_KEY) }
            ready(access)
            rule.onNodeWithText(first.identifier).assertIsDisplayed()
            rule.onNodeWithText(other.identifier).assertDoesNotExist()
            render("select")
            rule.runOnIdle { access.lock() }
            rule.waitForIdle()
            rule.onNodeWithText(first.identifier).assertDoesNotExist()
            rule.runOnIdle { activity.finish() }
            assertThrows(android.app.PendingIntent.CanceledException::class.java) { launch.send() }
        } finally { instrumentation.removeMonitor(monitor) }
    }

    @Test fun seed() {
        runBlocking { repo.create(Vault(),"synthetic demo key").close() }
    }

    @Test fun verifyUpdated() {
        runBlocking {
            repo.unlock("synthetic demo key").use {
                val record = it.vault.records.single()
                assertEquals(context.installedPin("app.priva.testlogin"),record.appPin)
                assertNotNull(record.appPin)
                assertTrue(record.identifier == "demo@example.test" && record.password == "synthetic-next")
                assertEquals(2L,it.vault.revision)
            }
        }
    }
}
