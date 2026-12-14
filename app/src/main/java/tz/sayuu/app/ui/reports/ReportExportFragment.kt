package tz.sayuu.app.ui.reports

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.DocumentExporter
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class ReportExportFragment : Fragment(R.layout.fragment_report_export) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var cachedEntries: List<CollectionStore.Entry> = emptyList()
    private var cachedSummary = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.export_reports)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val ctx = requireContext().applicationContext
        worker.execute {
            val entries = CollectionStore(ctx).use { it.collectionsFiltered() }
            val totalMl = entries.sumOf { it.millilitres }
            val text = "SAYUU COLLECTION REPORT\nRecords: ${entries.size}\nTotal Litres: ${UiHelpers.formatLitres(totalMl)} L\n\n" +
                entries.take(40).joinToString("\n") {
                    "${it.date} | ${it.referenceUuid} | ${it.name} | ${it.session} | ${UiHelpers.formatLitres(it.millilitres)} L | ${it.quality}"
                }
            main.post {
                cachedEntries = entries
                cachedSummary = text
            }
        }

        view.findViewById<View>(R.id.btn_export_csv).setOnClickListener {
            exportCsvAndShare()
        }
        view.findViewById<View>(R.id.btn_export_pdf).setOnClickListener {
            findNavController().navigate(
                R.id.action_export_to_pdfPreview,
                Bundle().apply {
                    putString("title", getString(R.string.screen_reports))
                    putString("content", cachedSummary.ifBlank { getString(R.string.no_collections) })
                }
            )
        }
        view.findViewById<View>(R.id.btn_export_share).setOnClickListener {
            exportPdfAndShare()
        }
        view.findViewById<View>(R.id.btn_export_print).setOnClickListener {
            findNavController().navigate(
                R.id.action_export_to_pdfPreview,
                Bundle().apply {
                    putString("title", getString(R.string.print))
                    putString("content", cachedSummary.ifBlank { getString(R.string.no_collections) })
                }
            )
        }
    }

    private fun exportCsvAndShare() {
        val appCtx = requireContext().applicationContext
        val entries = cachedEntries
        worker.execute {
            val res = runCatching {
                val file = DocumentExporter.exportCollectionsCsv(appCtx, entries)
                CollectionStore(appCtx).use {
                    it.recordBackupEvent("LOCAL_CSV", "SUCCESS", entries.size, file.length(), file.name)
                }
                SessionManager(appCtx).lastBackupDisplay = UiHelpers.formatTimestamp(System.currentTimeMillis())
                DocumentExporter.uriForFile(appCtx, file)
            }
            main.post {
                if (!isAdded) return@post
                res.onSuccess { uri ->
                    Toast.makeText(requireContext(), R.string.export_csv_done, Toast.LENGTH_SHORT).show()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, getString(R.string.export_reports))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, getString(R.string.share)))
                }.onFailure {
                    Toast.makeText(requireContext(), R.string.storage_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun exportPdfAndShare() {
        val appCtx = requireContext().applicationContext
        val title = getString(R.string.screen_reports)
        val body = cachedSummary.ifBlank { getString(R.string.no_collections) }
        worker.execute {
            val res = runCatching {
                val file = DocumentExporter.exportTextDocumentPdf(appCtx, title, body)
                DocumentExporter.uriForFile(appCtx, file)
            }
            main.post {
                if (!isAdded) return@post
                res.onSuccess { uri ->
                    Toast.makeText(requireContext(), R.string.export_pdf_done, Toast.LENGTH_SHORT).show()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, getString(R.string.share)))
                }.onFailure {
                    Toast.makeText(requireContext(), R.string.storage_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
