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
import tz.sayuu.app.ui.common.SimpleBarChartView
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class WeeklyReportFragment : Fragment(R.layout.fragment_weekly_report) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.weekly_report)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<View>(R.id.btn_weekly_export).setOnClickListener {
            findNavController().navigate(R.id.action_weeklyReport_to_export)
        }

        val ctx = requireContext().applicationContext
        worker.execute {
            val bars = CollectionStore(ctx).use { it.weeklyBars() }
            main.post {
                val root = view ?: return@post
                root.findViewById<SimpleBarChartView>(R.id.chart_weekly_report).setData(
                    bars.map { SimpleBarChartView.BarItem(it.label, it.totalMl) }
                )
                val total = bars.sumOf { it.totalMl }
                val avg = total / 7L
                val highest = bars.maxByOrNull { it.totalMl }
                val lowest = bars.minByOrNull { it.totalMl }
                root.findViewById<TextView>(R.id.txt_weekly_report_summary).text =
                    "Weekly Total: ${UiHelpers.formatLitres(total)} L\n" +
                        "Daily Average: ${UiHelpers.formatLitres(avg)} L\n" +
                        "Highest Day: ${highest?.dateKey ?: "—"} (${UiHelpers.formatLitres(highest?.totalMl ?: 0L)} L)\n" +
                        "Lowest Day: ${lowest?.dateKey ?: "—"} (${UiHelpers.formatLitres(lowest?.totalMl ?: 0L)} L)"
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
