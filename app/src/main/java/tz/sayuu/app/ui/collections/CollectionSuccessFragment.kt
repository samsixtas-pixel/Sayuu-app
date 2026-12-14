package tz.sayuu.app.ui.collections

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.AnimatedCheckmarkView
import tz.sayuu.app.ui.common.FriesianBackgroundView
import tz.sayuu.app.ui.common.UiAnimations
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class CollectionSuccessFragment : Fragment(R.layout.fragment_collection_success) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<FriesianBackgroundView>(R.id.friesian_bg_success).intensity =
            FriesianBackgroundView.Intensity.SUBTLE
        view.findViewById<AnimatedCheckmarkView>(R.id.view_success_checkmark).play()

        val collectionId = arguments?.getLong("collectionId") ?: 0L
        val ctx = requireContext().applicationContext

        worker.execute {
            val entry = CollectionStore(ctx).use { it.collectionById(collectionId) }
            main.post {
                val root = view ?: return@post
                if (entry != null) {
                    root.findViewById<TextView>(R.id.txt_success_details).text =
                        "Reference: ${entry.referenceUuid}\n" +
                            "Farmer: ${entry.name} (${entry.card})\n" +
                            "Quantity: ${UiHelpers.formatLitres(entry.millilitres)} L\n" +
                            "Date & Session: ${entry.date} · ${entry.session}\n" +
                            "Storage: ${getString(R.string.saved_on_device)}"
                }
            }
        }

        val anotherBtn = view.findViewById<View>(R.id.btn_success_another)
        val detailsBtn = view.findViewById<View>(R.id.btn_success_details)
        val receiptBtn = view.findViewById<View>(R.id.btn_success_receipt)
        listOf(anotherBtn, detailsBtn, receiptBtn).forEach { UiAnimations.attachPressFeedback(it) }

        anotherBtn.setOnClickListener {
            findNavController().navigate(R.id.action_success_to_newCollection)
        }
        detailsBtn.setOnClickListener {
            findNavController().navigate(
                R.id.action_success_to_details,
                Bundle().apply { putLong("collectionId", collectionId) }
            )
        }
        receiptBtn.setOnClickListener {
            findNavController().navigate(
                R.id.action_success_to_receipt,
                Bundle().apply { putLong("collectionId", collectionId) }
            )
        }
        view.findViewById<View>(R.id.btn_success_done).setOnClickListener {
            findNavController().navigate(R.id.action_success_to_collect)
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
