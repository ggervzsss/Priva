package app.priva.vault

import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.compose.ui.test.junit4.AndroidComposeTestRule

/** Collect only window focus and cover visibility, never the contents of the window. */
internal class WindowTrace(private val rule: AndroidComposeTestRule<*,MainActivity>) {
    private val results = mutableListOf<String>()
    private var interrupted = false

    fun measure(name: String, block: () -> Unit) {
        var draws = 0
        var covered = 0
        var losses = 0
        val activity = rule.activity
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val cover = (0 until root.childCount).map(root::getChildAt).filterIsInstance<PrivacyCover>().single()
        val observer = activity.window.decorView.viewTreeObserver
        val draw = ViewTreeObserver.OnDrawListener {
            draws++
            if (cover.visibility == View.VISIBLE) covered++
        }
        val focus = ViewTreeObserver.OnWindowFocusChangeListener { if (!it) losses++ }
        rule.runOnIdle {
            check(activity.hasWindowFocus() && cover.visibility == View.GONE)
            observer.addOnDrawListener(draw)
            observer.addOnWindowFocusChangeListener(focus)
        }
        try {
            block()
            rule.waitForIdle()
        } finally {
            rule.runOnUiThread {
                observer.removeOnDrawListener(draw)
                observer.removeOnWindowFocusChangeListener(focus)
                val result = "$name: losses=$losses, covered=$covered/$draws"
                results += result
                android.util.Log.i("PrivaWindowTest",result)
                if (draws == 0 || covered != 0 || losses != 0 || !activity.hasWindowFocus()) interrupted = true
            }
        }
    }

    fun assertContinuous() = org.junit.Assert.assertFalse(results.joinToString(),interrupted)
}
