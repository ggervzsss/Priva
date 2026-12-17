package app.priva.vault

import android.app.UiAutomation
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/** The provider can omit downloaded JSON from Recent. Navigate the actual DocumentsUI drawer. */
internal fun selectFixture(automation: UiAutomation, returned: () -> Boolean) {
    fun nodes(root: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(root)
        for (i in 0 until root.childCount) root.getChild(i)?.let { yieldAll(nodes(it)) }
    }
    fun tap(node: AccessibilityNodeInfo) {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        check(!bounds.isEmpty)
        val cmd = "input tap " + bounds.centerX() + " " + bounds.centerY()
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(cmd)).use { input ->
            val buffer = ByteArray(1024)
            while (input.read(buffer) != -1) { // Wait for the shell command to finish.
            }
        }
        Thread.sleep(1300)
    }
    val until = SystemClock.elapsedRealtime() + 90000
    var opened = false
    var tapped = false
    while (SystemClock.elapsedRealtime() < until) {
        if (returned()) return
        val root = automation.rootInActiveWindow
        if (!tapped && root != null && root.packageName?.toString().orEmpty().endsWith("documentsui")) {
            val visible = nodes(root).filter { it.isVisibleToUser }.toList()
            val fixture = visible.firstOrNull {
                it.text?.startsWith("PrivaQA") == true || it.contentDescription?.startsWith("PrivaQA") == true
            }
            val download = visible.firstOrNull { it.text?.toString() == "Downloads" }
            val drawer = visible.firstOrNull { it.contentDescription?.toString().orEmpty().contains("roots",ignoreCase=true) ||
                it.contentDescription?.toString().orEmpty().contains("navigation drawer",ignoreCase=true) }
            when {
                fixture != null -> { tap(fixture); tapped = true }
                opened && download != null -> { tap(download); opened = false }
                drawer != null && !opened && visible.any { it.text?.toString() == "Recent" } -> {
                    tap(drawer)
                    opened = true
                }
            }
        }
        Thread.sleep(500)
    }
    error("The synthetic local file did not return from DocumentsUI")
}
