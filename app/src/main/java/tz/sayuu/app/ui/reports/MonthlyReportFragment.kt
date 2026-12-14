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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

class MonthlyReportFragment : Fragment(R.layout.fragment_monthly_report) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.monthly_report)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<View>(R.id.btn_monthly_export).setOnClickListener {
            findNavController().navigate(R.id.action_monthlyReport_to_export)
        }

        val cal = Calendar.getInstance()
        val currPrefix = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
        cal.add(Calendar.MONTH, -1)
        val prevPrefix = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)

        val ctx = requireContext().applicationContext
        worker.execute {
            val (currEntries, prevEntries) = CollectionStore(ctx).use { store ->
                store.collectionsFiltered(startDate = "$currPrefix-01", endDate = "$currPrefix-31") to
                    store.collectionsFiltered(startDate = "$prevPrefix-01", endDate = "$prevPrefix-31")
            }
            main.post {
                val root = view ?: return@post
                val currTotal = currEntries.sumOf { it.millilitres }
                val prevTotal = prevEntries.sumOf { it.millilitres }
                val morning = currEntries.filter { it.session == "MORNING" }.sumOf { it.millilitres }
                val evening = currEntries.filter { it.session == "EVENING" }.sumOf { it.millilitres }
                val daysWithData = currEntries.map { it.date }.distinct().size.coerceAtLeast(1)
                val avg = currTotal / daysWithData

                val weekBuckets = (0..3).map { w ->
                    val start = w * 7 + 1
                    val end = if (w == 3) 31 else (w + 1) * 7
                    val sum = currEntries.filter {
                        val day = it.date.takeLast(2).toIntOrNull() ?: 0
                        day in start..end
                    }.sumOf { it.millilitres }
                    SimpleBarChartView.BarItem("W${w + 1}", sum)
                }
                root.findViewById<SimpleBarChartView>(R.id.chart_monthly_report).setData(weekBuckets)

                root.findViewById<TextView>(R.id.txt_monthly_report_summary).text =
                    "Month: $currPrefix\n" +
                        "Total Litres: ${UiHelpers.formatLitres(currTotal)} L\n" +
                        "Daily Average: ${UiHelpers.formatLitres(avg)} L\n" +
                        "Previous Month ($prevPrefix): ${UiHelpers.formatLitres(prevTotal)} L\n" +
                        "Morning vs Evening: ${UiHelpers.formatLitres(morning)} L / ${UiHelpers.formatLitres(evening)} L\n" +
                        "Contributing Farmers: ${currEntries.map { it.customerId }.distinct().size}"
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
