package tz.sayuu.app.ui.secondary

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class NotificationDetailsFragment : Fragment(R.layout.fragment_notification_details) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.notification_details_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val id = arguments?.getLong("notificationId") ?: 0L
        val openBtn = view.findViewById<Button>(R.id.btn_notification_open_related)
        val ctx = requireContext().applicationContext

        worker.execute {
            val item = CollectionStore(ctx).use { store ->
                store.markNotificationRead(id)
                store.notificationById(id)
            }
            main.post {
                val root = view ?: return@post
                if (item == null) return@post
                root.findViewById<TextView>(R.id.txt_notification_detail_body).text =
                    "${item.title}\n\n${item.message}\n\nCategory: ${item.category}\nTime: ${UiHelpers.formatTimestamp(item.createdAt)}"
                openBtn.setOnClickListener {
                    when (item.relatedType) {
                        "COLLECTION" -> findNavController().navigate(
                            R.id.action_notificationDetails_to_collectionDetails,
                            Bundle().apply { putLong("collectionId", item.relatedId) }
                        )
                        "SYNC_CENTRE" -> findNavController().navigate(R.id.action_notificationDetails_to_syncCentre)
                        else -> findNavController().navigate(R.id.action_notificationDetails_to_offlineInfo)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
