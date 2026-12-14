package tz.sayuu.app.ui.reports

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

class ReportBreakdownFragment : Fragment(R.layout.fragment_report_breakdown) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val mode = arguments?.getString("mode") ?: "SESSION"
        val header = view.findViewById<View>(R.id.header)
        val titleRes = when (mode) {
            "AREA" -> R.string.area_report
            "QUALITY" -> R.string.quality_report
            else -> R.string.session_comparison_report
        }
        header.findViewById<TextView>(R.id.header_title).setText(titleRes)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<View>(R.id.btn_breakdown_export).setOnClickListener {
            findNavController().navigate(R.id.action_breakdown_to_export)
        }

        val ctx = requireContext().applicationContext
        worker.execute {
            val entries = CollectionStore(ctx).use { it.collectionsFiltered() }
            main.post {
                val root = view ?: return@post
                val body = root.findViewById<TextView>(R.id.txt_breakdown_body)
                if (entries.isEmpty()) {
                    body.setText(R.string.no_collections)
                    return@post
                }
                body.text = when (mode) {
                    "AREA" -> entries.groupBy { it.area.ifBlank { it.collectionPoint }.ifBlank { "Unspecified" } }
                        .entries.sortedByDescending { it.value.sumOf { e -> e.millilitres } }
                        .joinToString("\n") { (area, list) ->
                            "$area: ${UiHelpers.formatLitres(list.sumOf { it.millilitres })} L (${list.size} deliveries)"
                        }
                    "QUALITY" -> entries.groupBy { it.quality }
                        .entries.joinToString("\n") { (q, list) ->
                            "$q: ${UiHelpers.formatLitres(list.sumOf { it.millilitres })} L (${list.size} deliveries)"
                        }
                    else -> {
                        val morning = entries.filter { it.session == "MORNING" }
                        val evening = entries.filter { it.session == "EVENING" }
                        "Morning: ${UiHelpers.formatLitres(morning.sumOf { it.millilitres })} L (${morning.size} deliveries)\n" +
                            "Evening: ${UiHelpers.formatLitres(evening.sumOf { it.millilitres })} L (${evening.size} deliveries)\n" +
                            "Combined Total: ${UiHelpers.formatLitres(entries.sumOf { it.millilitres })} L"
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
