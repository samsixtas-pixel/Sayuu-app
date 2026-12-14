package tz.sayuu.app.ui.collections

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiAnimations
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class KusanyaFragment : Fragment(R.layout.fragment_collections) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val newBtn = view.findViewById<View>(R.id.btn_col_new)
        val histBtn = view.findViewById<View>(R.id.btn_col_history)
        val pendBtn = view.findViewById<View>(R.id.btn_col_pending)
        listOf(newBtn, histBtn, pendBtn).forEach { UiAnimations.attachPressFeedback(it) }

        newBtn.setOnClickListener {
            findNavController().navigate(R.id.action_collect_to_newCollection)
        }
        histBtn.setOnClickListener {
            findNavController().navigate(R.id.action_collect_to_collectionHistory)
        }
        pendBtn.setOnClickListener {
            findNavController().navigate(R.id.action_collect_to_syncCentre)
        }
        loadOverview()
    }

    override fun onResume() {
        super.onResume()
        loadOverview()
    }

    private fun loadOverview() {
        val ctx = requireContext().applicationContext
        val today = CollectionStore.todayString()
        worker.execute {
            val res = runCatching {
                CollectionStore(ctx).use { store ->
                    store.dashboardStats(today) to store.collections(today)
                }
            }
            main.post {
                val root = view ?: return@post
                res.onSuccess { (stats, entries) ->
                    root.findViewById<TextView>(R.id.txt_col_today_total).text =
                        getString(R.string.litres_format, UiHelpers.formatLitres(stats.todayTotalMl))
                    root.findViewById<TextView>(R.id.txt_col_today_breakdown).text =
                        "${getString(R.string.morning)}: ${UiHelpers.formatLitres(stats.todayMorningMl)} L  ·  " +
                            "${getString(R.string.evening)}: ${UiHelpers.formatLitres(stats.todayEveningMl)} L\n" +
                            "${getString(R.string.collections_count)}: ${stats.todayDeliveries}  ·  " +
                            "${getString(R.string.farmers_served)}: ${stats.todayFarmersServed}"

                    val container = root.findViewById<LinearLayout>(R.id.collection_today_container)
                    val empty = root.findViewById<TextView>(R.id.collection_empty)
                    container.removeAllViews()
                    if (entries.isEmpty()) {
                        empty.visibility = View.VISIBLE
                    } else {
                        empty.visibility = View.GONE
                        val inflater = LayoutInflater.from(requireContext())
                        entries.forEach { entry ->
                            val item = inflater.inflate(R.layout.item_collection_card, container, false)
                            item.findViewById<TextView>(R.id.txt_item_col_farmer).text = entry.name
                            val sessionLabel = getString(if (entry.session == "MORNING") R.string.morning else R.string.evening)
                            item.findViewById<TextView>(R.id.txt_item_col_meta).text =
                                "$sessionLabel · ${entry.referenceUuid} · ${entry.quality}"
                            item.findViewById<TextView>(R.id.txt_item_col_litres).text =
                                getString(R.string.litres_format, UiHelpers.formatLitres(entry.millilitres))
                            item.findViewById<TextView>(R.id.txt_item_col_sync).apply {
                                val isRejected = entry.quality == "REJECTED"
                                setText(if (isRejected) R.string.quality_rejected else R.string.saved_on_device)
                                setTextColor(
                                    ContextCompat.getColor(
                                        requireContext(),
                                        if (isRejected) R.color.status_unpaid else R.color.status_paid
                                    )
                                )
                                setBackgroundResource(
                                    if (isRejected) R.drawable.bg_status_badge_error else R.drawable.bg_status_badge_success
                                )
                            }
                            item.setOnClickListener {
                                findNavController().navigate(
                                    R.id.action_collect_to_collectionDetails,
                                    Bundle().apply { putLong("collectionId", entry.id) }
                                )
                            }
                            container.addView(item)
                        }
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
