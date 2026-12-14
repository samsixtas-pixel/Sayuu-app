package tz.sayuu.app.ui.secondary

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class SyncDetailsFragment : Fragment(R.layout.fragment_sync_details) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var collectionId = 0L

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.sync_details_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        collectionId = arguments?.getLong("collectionId") ?: 0L
        loadRecord()

        view.findViewById<View>(R.id.btn_sync_detail_retry).apply {
            (this as? TextView)?.setText(R.string.back)
            setOnClickListener { findNavController().navigateUp() }
        }
    }

    private fun loadRecord() {
        val ctx = requireContext().applicationContext
        worker.execute {
            val entry = CollectionStore(ctx).use { it.collectionById(collectionId) }
            main.post {
                val root = view ?: return@post
                if (entry == null) return@post
                root.findViewById<TextView>(R.id.txt_sync_detail_body).text =
                    "Reference: ${entry.referenceUuid}\n" +
                        "Farmer: ${entry.name} (${entry.card})\n" +
                        "Quantity: ${UiHelpers.formatLitres(entry.millilitres)} L\n" +
                        "Storage: ${getString(R.string.saved_on_device)}\n" +
                        "Note: ${getString(R.string.vps_not_connected)}\n" +
                        "Created: ${UiHelpers.formatTimestamp(entry.createdAt)}\n" +
                        "Updated: ${UiHelpers.formatTimestamp(entry.updatedAt)}"
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
