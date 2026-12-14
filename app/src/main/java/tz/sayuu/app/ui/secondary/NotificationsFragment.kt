package tz.sayuu.app.ui.secondary

import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.card.MaterialCardView
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class NotificationsFragment : Fragment(R.layout.fragment_notifications) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.notifications_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))
        loadNotifications()
    }

    override fun onResume() {
        super.onResume()
        loadNotifications()
    }

    private fun loadNotifications() {
        val ctx = requireContext().applicationContext
        worker.execute {
            val items = CollectionStore(ctx).use { it.notifications() }
            main.post {
                val root = view ?: return@post
                val container = root.findViewById<LinearLayout>(R.id.container_notifications)
                container.removeAllViews()
                val uiCtx = requireContext()
                val surface = ContextCompat.getColor(uiCtx, R.color.card_surface)
                val border = ContextCompat.getColor(uiCtx, R.color.divider_subtle)
                val textPrimary = ContextCompat.getColor(uiCtx, R.color.text_primary)
                val textSecondary = ContextCompat.getColor(uiCtx, R.color.text_secondary)

                if (items.isEmpty()) {
                    container.addView(TextView(uiCtx).apply {
                        setText(R.string.no_notifications_yet)
                        setTextColor(textSecondary)
                        setPadding(16, 24, 16, 24)
                    })
                    return@post
                }
                items.forEach { n ->
                    val card = MaterialCardView(uiCtx).apply {
                        setCardBackgroundColor(surface)
                        radius = 20f
                        cardElevation = 0f
                        strokeColor = border
                        strokeWidth = 2
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = 14 }
                    }
                    val body = LinearLayout(uiCtx).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(24, 20, 24, 20)
                    }
                    val prefix = if (n.isRead) "" else "● "
                    body.addView(TextView(uiCtx).apply {
                        text = "$prefix${n.title}"
                        setTextColor(textPrimary)
                        textSize = 15f
                        setTypeface(null, Typeface.BOLD)
                    })
                    body.addView(TextView(uiCtx).apply {
                        text = n.message
                        setTextColor(textSecondary)
                        textSize = 13f
                        setPadding(0, 6, 0, 6)
                    })
                    body.addView(TextView(uiCtx).apply {
                        text = UiHelpers.formatTimestamp(n.createdAt)
                        setTextColor(textSecondary)
                        textSize = 11.5f
                    })
                    card.addView(body)
                    card.setOnClickListener {
                        findNavController().navigate(
                            R.id.action_notifications_to_details,
                            Bundle().apply { putLong("notificationId", n.id) }
                        )
                    }
                    container.addView(card)
                }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
