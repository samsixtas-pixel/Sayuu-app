package tz.sayuu.app.ui.common

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import tz.sayuu.app.R

class FloatingOvalNavigationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private data class TabItem(
        val destinationId: Int,
        val container: View,
        val icon: ImageView,
        val label: TextView,
        val dot: View
    )

    private val tabs: List<TabItem>
    private val collectButton: View
    private var selectedDestinationId: Int = R.id.mwanzoFragment
    private var onTabSelected: ((Int) -> Unit)? = null
    private var onCollectClicked: (() -> Unit)? = null

    init {
        clipChildren = false
        clipToPadding = false
        LayoutInflater.from(context).inflate(R.layout.view_floating_oval_nav, this, true)

        tabs = listOf(
            TabItem(
                R.id.mwanzoFragment,
                findViewById(R.id.nav_item_home),
                findViewById(R.id.nav_icon_home),
                findViewById(R.id.nav_label_home),
                findViewById(R.id.nav_dot_home)
            ),
            TabItem(
                R.id.watejaFragment,
                findViewById(R.id.nav_item_farmers),
                findViewById(R.id.nav_icon_farmers),
                findViewById(R.id.nav_label_farmers),
                findViewById(R.id.nav_dot_farmers)
            ),
            TabItem(
                R.id.ripotiFragment,
                findViewById(R.id.nav_item_reports),
                findViewById(R.id.nav_icon_reports),
                findViewById(R.id.nav_label_reports),
                findViewById(R.id.nav_dot_reports)
            ),
            TabItem(
                R.id.settingsFragment,
                findViewById(R.id.nav_item_profile),
                findViewById(R.id.nav_icon_profile),
                findViewById(R.id.nav_label_profile),
                findViewById(R.id.nav_dot_profile)
            )
        )

        collectButton = findViewById(R.id.btn_floating_collect)

        tabs.forEach { tab ->
            tab.container.setOnClickListener {
                if (tab.destinationId != selectedDestinationId) {
                    setSelectedDestination(tab.destinationId, animate = true)
                }
                onTabSelected?.invoke(tab.destinationId)
            }
        }

        collectButton.setOnClickListener {
            UiAnimations.animateCollectFab(collectButton)
            onCollectClicked?.invoke()
        }

        setSelectedDestination(R.id.mwanzoFragment, animate = false)
    }

    fun setOnTabSelectedListener(listener: (Int) -> Unit) {
        onTabSelected = listener
    }

    fun setOnCollectClickListener(listener: () -> Unit) {
        onCollectClicked = listener
    }

    fun setSelectedDestination(destinationId: Int, animate: Boolean = true) {
        selectedDestinationId = destinationId
        val activeColor = ContextCompat.getColor(context, R.color.floating_nav_active)
        val inactiveColor = ContextCompat.getColor(context, R.color.floating_nav_inactive)
        val duration = if (animate && UiAnimations.animationsEnabled()) 200L else 0L

        tabs.forEach { tab ->
            val selected = tab.destinationId == destinationId
            tab.icon.setColorFilter(if (selected) activeColor else inactiveColor)
            tab.label.setTextColor(if (selected) activeColor else inactiveColor)
            tab.label.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)

            val targetScale = if (selected) 1.08f else 1.0f
            val targetDotAlpha = if (selected) 1f else 0f
            if (duration > 0L) {
                tab.icon.animate().scaleX(targetScale).scaleY(targetScale).setDuration(duration).start()
                tab.dot.animate().alpha(targetDotAlpha).scaleX(if (selected) 1f else 0.4f)
                    .scaleY(if (selected) 1f else 0.4f).setDuration(duration).start()
            } else {
                tab.icon.scaleX = targetScale
                tab.icon.scaleY = targetScale
                tab.dot.alpha = targetDotAlpha
            }
        }
    }
}
