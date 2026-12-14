package tz.sayuu.app.ui.secondary

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import tz.sayuu.app.R
import tz.sayuu.app.data.DocumentExporter
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class PdfPreviewFragment : Fragment(R.layout.fragment_pdf_preview) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.pdf_preview_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val title = arguments?.getString("title") ?: getString(R.string.pdf_preview_title)
        val content = arguments?.getString("content") ?: getString(R.string.data_source_local)
        val session = SessionManager(requireContext())
        val formatted = "${session.businessName}\n$title\n--------------------------------\n$content"
        view.findViewById<TextView>(R.id.txt_pdf_preview_body).text = formatted

        view.findViewById<View>(R.id.btn_pdf_share).setOnClickListener {
            val appCtx = requireContext().applicationContext
            worker.execute {
                val res = runCatching {
                    val file = DocumentExporter.exportTextDocumentPdf(appCtx, "${session.businessName} — $title", content)
                    DocumentExporter.uriForFile(appCtx, file)
                }
                main.post {
                    if (!isAdded) return@post
                    res.onSuccess { uri ->
                        Toast.makeText(requireContext(), R.string.export_pdf_done, Toast.LENGTH_SHORT).show()
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, title)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(Intent.createChooser(shareIntent, getString(R.string.share)))
                    }.onFailure {
                        Toast.makeText(requireContext(), R.string.storage_error, Toast.LENGTH_SHORT).show()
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
