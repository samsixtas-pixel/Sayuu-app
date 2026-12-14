package tz.sayuu.app.ui.secondary

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.chip.ChipGroup
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.DocumentExporter
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class SyncCentreFragment : Fragment(R.layout.fragment_sync_centre) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var selectedChip = R.id.chip_sync_all

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.sync_centre_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<ChipGroup>(R.id.chip_group_sync).setOnCheckedStateChangeListener { _, ids ->
            selectedChip = ids.firstOrNull() ?: R.id.chip_sync_all
            loadRecords()
        }

        view.findViewById<View>(R.id.btn_sync_centre_now).setOnClickListener {
            val appCtx = requireContext().applicationContext
            worker.execute {
                val res = runCatching {
                    val entries = CollectionStore(appCtx).use { it.collectionsFiltered() }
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
                            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.export_local_backup))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(Intent.createChooser(intent, getString(R.string.share)))
                        loadRecords()
                    }.onFailure {
                        Toast.makeText(requireContext(), R.string.storage_error, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        loadRecords()
    }

    override fun onResume() {
        super.onResume()
        loadRecords()
    }

    private fun loadRecords() {
        val sessionFilter = when (selectedChip) {
            R.id.chip_sync_morning -> "MORNING"
            R.id.chip_sync_evening -> "EVENING"
            else -> ""
        }
        val ctx = requireContext().applicationContext
        val lastBackup = SessionManager(ctx).lastBackupDisplay.ifBlank { getString(R.string.never_synced) }
        worker.execute {
            val list = CollectionStore(ctx).use { it.collectionsFiltered(session = sessionFilter) }
            main.post {
                val root = view ?: return@post
                root.findViewById<TextView>(R.id.txt_sync_centre_status).text =
                    "${getString(R.string.vps_not_connected)}\n${getString(R.string.last_sync_label, lastBackup)}"
                val container = root.findViewById<LinearLayout>(R.id.container_sync_records)
                container.removeAllViews()
                if (list.isEmpty()) {
                    container.addView(TextView(requireContext()).apply {
                        setText(R.string.no_collections)
                        setPadding(16, 24, 16, 24)
                    })
                    return@post
                }
                val inflater = LayoutInflater.from(requireContext())
                list.forEach { entry ->
                    val card = inflater.inflate(R.layout.item_collection_card, container, false)
                    card.findViewById<TextView>(R.id.txt_item_col_farmer).text = entry.name
                    card.findViewById<TextView>(R.id.txt_item_col_meta).text =
                        "${entry.referenceUuid} · ${entry.date} · ${entry.session}"
                    card.findViewById<TextView>(R.id.txt_item_col_litres).text =
                        getString(R.string.litres_format, UiHelpers.formatLitres(entry.millilitres))
                    card.findViewById<TextView>(R.id.txt_item_col_sync).apply {
                        setText(R.string.saved_on_device)
                        setBackgroundResource(R.drawable.bg_status_badge_success)
                        setTextColor(ContextCompat.getColor(requireContext(), R.color.status_paid))
                    }
                    card.setOnClickListener {
                        findNavController().navigate(
                            R.id.action_syncCentre_to_syncDetails,
                            Bundle().apply { putLong("collectionId", entry.id) }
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
