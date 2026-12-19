package app.priva.vault

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo as Node
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Black-box test of the separately signed R8 build. Use a new disposable emulator. */
@RunWith(AndroidJUnit4::class)
class ReleaseTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val automation = inst.getUiAutomation(android.app.UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private val target = "app.priva.vault"
    init {
        check(inst.targetContext.packageName == QA_ID)
        check(Build.HARDWARE.startsWith("ranchu") || Build.MODEL.contains("sdk"))
        check(InstrumentationRegistry.getArguments().getString("disposable") == "yes")
    }
    private fun shell(cmd: String) {
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(cmd)).use { input ->
            val buffer = ByteArray(1024)
            while (input.read(buffer) != -1) { // Wait for the shell command to finish.
            }
        }
    }
    private fun tree(root: Node): Sequence<Node> = sequence {
        yield(root)
        for (i in 0 until root.childCount) root.getChild(i)?.let { yieldAll(tree(it)) }
    }
    private fun nodes(): List<Node> = automation.rootInActiveWindow?.let { tree(it).toList() }.orEmpty()
    private fun find(label: String, match: (Node) -> Boolean): Node {
        val end = SystemClock.elapsedRealtime()+35000
        while (SystemClock.elapsedRealtime() < end) {
            nodes().firstOrNull(match)?.let { return it }
            Thread.sleep(400)
        }
        error("Missing control $label in " + automation.rootInActiveWindow?.packageName)
    }
    private fun control(label: String) = find(label) {
        it.packageName?.toString() == target && (it.text?.toString() == label || it.contentDescription?.toString() == label)
    }
    private fun click(node: Node) {
        var n = node
        while (!n.isClickable) n = requireNotNull(n.parent)
        check(n.performAction(Node.ACTION_CLICK))
        Thread.sleep(450)
    }
    private fun tap(label: String) {
        if (label == "Restore vault") {
            click(find(label) { it.text?.toString() == label && (it.isClickable || it.parent?.isClickable == true) })
        } else click(control(label))
    }
    private fun type(value: String, count: Int = 1) {
        find("password input") { it.packageName?.toString() == target && it.isPassword && it.isEditable }
        val fields = nodes().filter { it.packageName?.toString() == target && it.isPassword && it.isEditable }
        assertEquals(count,fields.size)
        fields.forEach { node ->
            assertTrue(node.performAction(Node.ACTION_SET_TEXT,Bundle().apply {
                putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)
            }))
        }
        Thread.sleep(400)
    }
    private fun restore() {
        shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $target/.MainActivity")
        tap("Restore backup")
        selectFixture(automation) { nodes().any { it.text?.toString() == "Open encrypted backup" } }
        control("Open encrypted backup")
        type(PORTABLE_KEY)
        tap("Open backup")
        control("Review backup")
        repeat(6) {
            if (nodes().any { it.text?.toString() == "Continue" }) return@repeat
            find("review scroll area") { it.isScrollable }.performAction(Node.ACTION_SCROLL_FORWARD)
            Thread.sleep(600)
        }
        tap("Continue")
        control("Choose a new vault passphrase")
        type(TEST_KEY,2)
        tap("Restore vault")
        control("Personal")
    }
    private fun unlock() {
        control("Unlock Priva")
        type(TEST_KEY)
        tap("Unlock")
    }
    private fun pasteInSecondApp(expected: String) {
        // The QA application and the release application run under distinct Linux UIDs.
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var focused = false
            for (i in 1..40) {
                scenario.onActivity { focused = it.hasWindowFocus() }
                if (focused) break
                Thread.sleep(250)
            }
            assertTrue(focused)
            scenario.onActivity {
                val cm = it.getSystemService(ClipboardManager::class.java)
                val clip = requireNotNull(cm.primaryClip)
                assertEquals("Priva",clip.description.label.toString())
                assertTrue(requireNotNull(clip.description.extras).getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
                val input = EditText(it)
                it.setContentView(input)
                input.requestFocus()
                assertTrue(input.onTextContextMenuItem(android.R.id.paste))
                assertEquals(expected,input.text.toString())
                cm.setPrimaryClip(ClipData.newPlainText("QA","replacement"))
            }
        }
        shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $target/.MainActivity")
        unlock()
    }
    @Test fun releaseClipboard() {
        restore()
        copyAndReturn(firstCopy = true)
    }
    @Test fun withTalkBack() {
        val manager = inst.targetContext.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        fun bound() = manager.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_SPOKEN)
            .any { it.id.contains("talkback", ignoreCase=true) } && manager.isTouchExplorationEnabled
        assertTrue(bound())
        cold()
        copyAndReturn(firstCopy = false)
        assertTrue(bound())
    }
    private fun copyAndReturn(firstCopy: Boolean) {
        tap("Personal")
        tap("Copy email or username for Google, Personal")
        if (firstCopy) tap("Copy")
        pasteInSecondApp(samples().first().identifier)
        control("Reveal Password")
        assertTrue(nodes().none { it.text?.toString() == samples().first().password })
        tap("Copy password for Google, Personal")
        pasteInSecondApp(samples().first().password)
        control("Reveal Password")
        tap("Back")
        tap("Production")
        tap("Copy value for BREVO_API_KEY, Checkout, Brevo / Production")
        pasteInSecondApp(samples()[4].variables.first().value)
        control("Reveal Value")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Thread.sleep(1000)
            scenario.onActivity {
                assertEquals("replacement",it.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString())
            }
        }
    }
    @Test fun killedEditor() {
        cold()
        tap("Personal")
        tap("Edit")
        type("temporary QA password")
        shell("am force-stop $target")
        cold()
        tap("Personal")
        control("Reveal Password")
        assertFalse(nodes().any { it.text?.toString() == "temporary QA password" })
        tap("Reveal Password")
        control(samples().first().password)
        shell("input keyevent KEYCODE_SLEEP")
        Thread.sleep(2200)
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        unlock()
        control("Reveal Password")
        assertFalse(nodes().any { it.text?.toString() == samples().first().password })
    }
    @Test fun cold() {
        shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $target/.MainActivity")
        unlock()
        control("Personal")
        control("Production")
    }
}
