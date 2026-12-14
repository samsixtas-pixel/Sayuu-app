package tz.sayuu.app.ui.reports

import android.app.DatePickerDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

class DailyReportFragment : Fragment(R.layout.fragment_daily_report) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val cal = Calendar.getInstance()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.daily_report)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val dateBtn = view.findViewById<Button>(R.id.btn_daily_pick_date)
        dateBtn.setOnClickListener {
            DatePickerDialog(
                requireContext(),
                { _, y, m, d -> cal.set(y, m, d); loadDaily() },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
        view.findViewById<View>(R.id.btn_daily_export).setOnClickListener {
            findNavController().navigate(R.id.action_dailyReport_to_export)
        }
        loadDaily()
    }

    private fun loadDaily() {
        val root = view ?: return
        val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        root.findViewById<Button>(R.id.btn_daily_pick_date).text = getString(R.string.date_label, key)
        val ctx = requireContext().applicationContext
        worker.execute {
            val stats = CollectionStore(ctx).use { it.dashboardStats(key) }
            main.post {
                val r = view ?: return@post
                val avg = if (stats.todayDeliveries > 0) stats.todayTotalMl / stats.todayDeliveries else 0L
                r.findViewById<TextView>(R.id.txt_daily_report_summary).text =
                    "Selected Date: $key\n" +
                        "Total Litres: ${UiHelpers.formatLitres(stats.todayTotalMl)} L\n" +
                        "Morning Litres: ${UiHelpers.formatLitres(stats.todayMorningMl)} L\n" +
                        "Evening Litres: ${UiHelpers.formatLitres(stats.todayEveningMl)} L\n" +
                        "Farmers Served: ${stats.todayFarmersServed}\n" +
                        "Transactions: ${stats.todayDeliveries}\n" +
                        "Average per Collection: ${UiHelpers.formatLitres(avg)} L"
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
