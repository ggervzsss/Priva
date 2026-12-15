package app.priva.vault

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.ui.graphics.toArgb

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
