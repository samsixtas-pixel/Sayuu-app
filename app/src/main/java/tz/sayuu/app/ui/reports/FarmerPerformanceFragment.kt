package tz.sayuu.app.ui.reports

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class FarmerPerformanceFragment : Fragment(R.layout.fragment_farmer_performance) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.farmer_performance)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val ctx = requireContext().applicationContext
        worker.execute {
            val list = CollectionStore(ctx).use { it.farmerPerformance() }
            main.post {
                val root = view ?: return@post
                val container = root.findViewById<LinearLayout>(R.id.container_farmer_perf)
                container.removeAllViews()
                if (list.isEmpty()) {
                    container.addView(TextView(requireContext()).apply {
                        setText(R.string.no_customers)
                        setPadding(16, 24, 16, 24)
                    })
                    return@post
                }
                val inflater = LayoutInflater.from(requireContext())
                list.forEachIndexed { idx, fp ->
                    val card = inflater.inflate(R.layout.item_farmer_card, container, false)
                    card.findViewById<TextView>(R.id.txt_farmer_initials).text = "#${idx + 1}"
                    card.findViewById<TextView>(R.id.txt_farmer_name).text = fp.name
                    card.findViewById<TextView>(R.id.txt_farmer_meta).text =
                        "${fp.card} · ${fp.deliveryCount} deliveries · Avg ${UiHelpers.formatLitres(fp.avgMl)} L"
                    card.findViewById<TextView>(R.id.txt_farmer_month_litres).text =
                        getString(R.string.litres_format, UiHelpers.formatLitres(fp.totalMl))
                    card.findViewById<TextView>(R.id.txt_farmer_status).text = fp.area.ifBlank { "—" }
                    card.setOnClickListener {
                        findNavController().navigate(
                            R.id.action_farmerPerf_to_farmerDetails,
                            Bundle().apply { putLong("farmerId", fp.customerId) }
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
