package tz.sayuu.app.ui.collections

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.domain.MilkCalculator
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class CollectionDetailsFragment : Fragment(R.layout.fragment_collection_details) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var collectionId = 0L
    private var currentEntry: CollectionStore.Entry? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.collection_details_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        collectionId = arguments?.getLong("collectionId") ?: 0L

        view.findViewById<View>(R.id.btn_col_detail_receipt).setOnClickListener {
            findNavController().navigate(
                R.id.action_collectionDetails_to_receiptPreview,
                Bundle().apply { putLong("collectionId", collectionId) }
            )
        }
        view.findViewById<View>(R.id.btn_col_detail_edit).setOnClickListener {
            promptAuditableCorrection()
        }

        loadDetails()
    }

    private fun loadDetails() {
        val ctx = requireContext().applicationContext
        worker.execute {
            val entry = CollectionStore(ctx).use { it.collectionById(collectionId) }
            main.post {
                val root = view ?: return@post
                currentEntry = entry
                if (entry == null) return@post
                val photoLabel = if (entry.photoUri.isNotBlank()) getString(R.string.photo_attached) else getString(R.string.photo_none)
                root.findViewById<TextView>(R.id.txt_col_detail_body).text =
                    "Reference / UUID: ${entry.referenceUuid}\n" +
                        "Farmer: ${entry.name} (${entry.card})\n" +
                        "Phone: ${entry.phone.ifBlank { "—" }}\n" +
                        "Quantity: ${UiHelpers.formatLitres(entry.millilitres)} L\n" +
                        "Date: ${entry.date}\n" +
                        "Session: ${entry.session}\n" +
                        "Quality Status: ${entry.quality}\n" +
                        "Collection Point: ${entry.collectionPoint.ifBlank { "—" }}\n" +
                        "GPS: ${if (entry.gpsLat.isNotBlank()) "${entry.gpsLat}, ${entry.gpsLng}" else getString(R.string.gps_not_captured)}\n" +
                        "Photo: $photoLabel\n" +
                        "Collector: ${entry.collectorName.ifBlank { "—" }}\n" +
                        "Created: ${UiHelpers.formatTimestamp(entry.createdAt)}\n" +
                        "Last Updated: ${UiHelpers.formatTimestamp(entry.updatedAt)}\n" +
                        "Storage: ${getString(R.string.saved_on_device)}\n" +
                        "Notes: ${entry.notes.ifBlank { "—" }}"
            }
        }
    }

    private fun promptAuditableCorrection() {
        val entry = currentEntry ?: return
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val litresInput = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(UiHelpers.formatLitres(entry.millilitres))
            hint = getString(R.string.litres_hint)
        }
        val reasonInput = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            hint = getString(R.string.correction_reason_hint)
        }
        container.addView(litresInput)
        container.addView(reasonInput)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.edit)
            .setMessage(R.string.edit_synced_warning)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save_changes) { _, _ ->
                val newMl = MilkCalculator.parseLitresToMillilitres(litresInput.text.toString())
                val reason = reasonInput.text.toString().trim()
                if (newMl == null) {
                    Toast.makeText(requireContext(), R.string.invalid_litres, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (reason.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.correction_reason_hint, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val ctx = requireContext().applicationContext
                val actor = SessionManager(ctx).userName
                worker.execute {
                    val ok = CollectionStore(ctx).use {
                        it.correctCollectionAuditable(
                            originalId = entry.id,
                            newMillilitres = newMl,
                            newSession = entry.session,
                            newQuality = entry.quality,
                            newNotes = entry.notes,
                            reason = reason,
                            actor = actor
                        )
                    }
                    main.post {
                        if (!isAdded) return@post
                        if (ok) {
                            Toast.makeText(requireContext(), R.string.collection_corrected, Toast.LENGTH_SHORT).show()
                            findNavController().navigateUp()
                        } else {
                            MaterialAlertDialogBuilder(requireContext())
                                .setMessage(R.string.month_closed_edit_blocked)
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                        }
                    }
                }
            }
            .show()
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
