package tz.sayuu.app.ui.collections

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.util.UUID
import java.util.concurrent.Executors

class CollectionConfirmationFragment : Fragment(R.layout.fragment_collection_confirmation) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var idempotencyKey = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.confirm_collection_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val args = arguments ?: Bundle()
        val customerId = args.getLong("customerId")
        val customerName = args.getString("customerName").orEmpty()
        val customerCard = args.getString("customerCard").orEmpty()
        val date = args.getString("date").orEmpty()
        val session = args.getString("session", "MORNING")
        val ml = args.getLong("millilitres")
        val quality = args.getString("quality", "GOOD")
        val point = args.getString("collectionPoint").orEmpty()
        val gpsLat = args.getString("gpsLat").orEmpty()
        val gpsLng = args.getString("gpsLng").orEmpty()
        val photoUri = args.getString("photoUri").orEmpty()
        val collector = args.getString("collectorName").orEmpty()
        val notes = args.getString("notes").orEmpty()
        val ref = args.getString("referenceUuid").orEmpty()
        idempotencyKey = savedInstanceState?.getString("idem_key")
            ?: args.getString("idempotencyKey")?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString()

        val photoSummary = if (photoUri.isNotBlank()) getString(R.string.photo_attached) else getString(R.string.photo_none)
        val gpsSummary = if (gpsLat.isNotBlank()) "$gpsLat, $gpsLng" else getString(R.string.gps_not_captured)

        view.findViewById<TextView>(R.id.txt_confirm_summary).text =
            "Reference: $ref\n" +
                "Farmer: $customerName ($customerCard)\n" +
                "Date: $date\n" +
                "Session: $session\n" +
                "Quantity: ${UiHelpers.formatLitres(ml)} L\n" +
                "Quality: $quality\n" +
                "Collection Point: ${point.ifBlank { "—" }}\n" +
                "Photo: $photoSummary\n" +
                "GPS: $gpsSummary\n" +
                "Collector: ${collector.ifBlank { "—" }}\n" +
                "Notes: ${notes.ifBlank { "—" }}"

        view.findViewById<View>(R.id.btn_confirm_edit).setOnClickListener {
            findNavController().navigateUp()
        }

        val confirmBtn = view.findViewById<View>(R.id.btn_confirm_save)
        confirmBtn.setOnClickListener {
            confirmBtn.isEnabled = false
            val ctx = requireContext().applicationContext
            worker.execute {
                val res = runCatching {
                    CollectionStore(ctx).use {
                        it.addCollection(
                            customerId = customerId,
                            date = date,
                            session = session,
                            millilitres = ml,
                            quality = quality,
                            collectionPoint = point,
                            gpsLat = gpsLat,
                            gpsLng = gpsLng,
                            photoUri = photoUri,
                            collectorName = collector,
                            notes = notes,
                            referenceUuid = ref,
                            idempotencyKey = idempotencyKey
                        )
                    }
                }
                main.post {
                    if (!isAdded) return@post
                    confirmBtn.isEnabled = true
                    res.onSuccess { savedId ->
                        findNavController().navigate(
                            R.id.action_confirmation_to_success,
                            Bundle().apply { putLong("collectionId", savedId) }
                        )
                    }.onFailure {
                        MaterialAlertDialogBuilder(requireContext())
                            .setMessage(R.string.storage_error)
                            .setPositiveButton(android.R.string.ok, null)
                            .show()
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("idem_key", idempotencyKey)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
