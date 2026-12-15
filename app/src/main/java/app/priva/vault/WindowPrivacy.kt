package app.priva.vault

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

// A separate, opaque Android view can conceal the entire Compose tree synchronously,
// including the last rendered frame. It never reads vault contents.
internal class PrivacyCover(context: Context) : FrameLayout(context) {
    private val shield = ImageView(context).apply { setImageResource(R.drawable.priva) }
    private var palette: Pair<Int,Int>? = null

    init {
        isClickable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setBackgroundColor(Soft.toArgb())
        val side = (68 * resources.displayMetrics.density).toInt()
        addView(shield, LayoutParams(side,side,Gravity.TOP or Gravity.CENTER_HORIZONTAL))
    }

    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int) {
        super.onSizeChanged(w,h,oldw,oldh)
        shield.translationY = (h * .22f - shield.layoutParams.height / 2f).coerceAtLeast(0f)
    }

    fun setPalette(top: Int,bottom: Int) {
        if (palette == (top to bottom)) return
        palette = top to bottom
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(top,bottom))
    }
}

// Only an attached, focused Priva window can keep the masked activity visible.
// A Boolean "dialog open" would also allow an external window on top of the dialog.
@Composable internal fun SecureModalFocus(sheet: Boolean = false) {
    val host = LocalActivity.current as MainActivity
    val view = LocalView.current
    val dim = if (dark) .26f else .18f
    DisposableEffect(view,host,dim,sheet) {
        val root = view.rootView
        val dialog = (view.parent as? DialogWindowProvider)?.window
        // A sheet draws its own scrim. Avoid stacking platform and Compose dimming.
        dialog?.setDimAmount(if (sheet) 0f else dim)
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
            // The activity cover is below this window. Hide the dialog's own
            // labels too if another window takes focus while it stays mounted.
            if (root !== host.window.decorView) root.alpha = if (focused) 1f else 0f
            host.modalFocus(root,focused)
        }
        root.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        if (root.hasWindowFocus()) host.modalFocus(root,true)
        onDispose {
            val observer = root.viewTreeObserver
            if (observer.isAlive) observer.removeOnWindowFocusChangeListener(listener)
            host.modalFocus(root,false)
        }
    }
}
