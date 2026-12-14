package tz.sayuu.app.ui.secondary

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class ReceiptPreviewFragment : Fragment(R.layout.fragment_receipt_preview) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var receiptText = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.receipt_preview_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val collectionId = arguments?.getLong("collectionId") ?: 0L
        val ctx = requireContext().applicationContext
        val session = SessionManager(ctx)

        worker.execute {
            val entry = CollectionStore(ctx).use { it.collectionById(collectionId) }
            main.post {
                val root = view ?: return@post
                receiptText = if (entry != null) {
                    "==============================\n" +
                        "${session.businessName}\n" +
                        "${session.centreName}\n" +
                        "==============================\n" +
                        "RECEIPT REF : ${entry.referenceUuid}\n" +
                        "DATE        : ${entry.date}\n" +
                        "SESSION     : ${entry.session}\n" +
                        "FARMER      : ${entry.name}\n" +
                        "FARMER ID   : ${entry.card}\n" +
                        "QUANTITY    : ${UiHelpers.formatLitres(entry.millilitres)} L\n" +
                        "QUALITY     : ${entry.quality}\n" +
                        "COLLECTOR   : ${entry.collectorName.ifBlank { session.userName }}\n" +
                        "STORAGE     : ${getString(R.string.saved_on_device)}\n" +
                        "=============================="
                } else {
                    getString(R.string.no_collections)
                }
                root.findViewById<TextView>(R.id.txt_receipt_body).text = receiptText
            }
        }

        view.findViewById<View>(R.id.btn_receipt_share).setOnClickListener {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.receipt_preview_title))
                putExtra(Intent.EXTRA_TEXT, receiptText)
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.share)))
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
