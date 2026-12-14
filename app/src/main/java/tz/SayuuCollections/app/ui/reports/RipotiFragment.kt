package tz.sayuu.app.ui.reports

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R

class RipotiFragment : Fragment(R.layout.fragment_reports) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<View>(R.id.btn_report_daily).setOnClickListener {
            findNavController().navigate(R.id.action_reports_to_daily)
        }
        view.findViewById<View>(R.id.btn_report_weekly).setOnClickListener {
            findNavController().navigate(R.id.action_reports_to_weekly)
        }
        view.findViewById<View>(R.id.btn_report_monthly).setOnClickListener {
            findNavController().navigate(R.id.action_reports_to_monthly)
        }
        view.findViewById<View>(R.id.btn_report_farmer_perf).setOnClickListener {
            findNavController().navigate(R.id.action_reports_to_farmerPerformance)
        }
        view.findViewById<View>(R.id.btn_report_session).setOnClickListener {
            findNavController().navigate(
                R.id.action_reports_to_breakdown,
                Bundle().apply { putString("mode", "SESSION") }
            )
        }
        view.findViewById<View>(R.id.btn_report_area).setOnClickListener {
            findNavController().navigate(
                R.id.action_reports_to_breakdown,
                Bundle().apply { putString("mode", "AREA") }
            )
        }
        view.findViewById<View>(R.id.btn_report_quality).setOnClickListener {
            findNavController().navigate(
                R.id.action_reports_to_breakdown,
                Bundle().apply { putString("mode", "QUALITY") }
            )
        }
        view.findViewById<View>(R.id.btn_report_export).setOnClickListener {
            findNavController().navigate(R.id.action_reports_to_export)
        }
    }
}
