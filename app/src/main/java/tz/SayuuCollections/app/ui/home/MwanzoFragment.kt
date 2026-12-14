package tz.sayuu.app.ui.home

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.FriesianBackgroundView
import tz.sayuu.app.ui.common.SimpleBarChartView
import tz.sayuu.app.ui.common.UiAnimations
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class MwanzoFragment : Fragment(R.layout.fragment_home) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Background intensities (safe because IDs exist in fragment_home.xml)
        view.findViewById<FriesianBackgroundView>(R.id.friesian_bg_home).intensity =
            FriesianBackgroundView.Intensity.SUBTLE
        view.findViewById<FriesianBackgroundView>(R.id.friesian_bg_hero).intensity =
            FriesianBackgroundView.Intensity.HERO_DARK

        val session = SessionManager(requireContext())
        view.findViewById<TextView>(R.id.txt_home_greeting).setText(UiHelpers.greetingResId())
        view.findViewById<TextView>(R.id.txt_home_user_name).text =
            session.userName.ifBlank { session.centreName }

        // Connectivity badge
        val online = UiHelpers.isOnline(requireContext())
        view.findViewById<TextView>(R.id.badge_connectivity).apply {
            setText(if (online) R.string.online_status else R.string.offline_status)
            setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (online) R.color.status_paid else R.color.status_partial
                )
            )
            setBackgroundResource(
                if (online) R.drawable.bg_status_badge_success else R.drawable.bg_status_badge_warning
            )
            setOnClickListener {
                findNavController().navigate(
                    if (online) R.id.action_home_to_offlineInfo else R.id.action_home_to_noInternet
                )
            }
        }

        // Header buttons
        view.findViewById<View>(R.id.btn_home_search).setOnClickListener {
            findNavController().navigate(R.id.action_home_to_search)
        }
        view.findViewById<View>(R.id.btn_home_notifications).setOnClickListener {
            findNavController().navigate(R.id.action_home_to_notifications)
        }

        // Performance card -> Reports
        view.findViewById<View>(R.id.card_performance).setOnClickListener {
            findNavController().navigate(R.id.ripotiFragment)
        }

        // Remaining quick action buttons in the XML
        val quickRecord = view.findViewById<View>(R.id.btn_quick_record)
        val quickHistory = view.findViewById<View>(R.id.btn_quick_history)
        val quickPayments = view.findViewById<View>(R.id.btn_quick_payments)
        listOf(quickRecord, quickHistory, quickPayments).forEach {
            UiAnimations.attachPressFeedback(it)
        }

        quickRecord.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_newCollection)
        }
        quickHistory.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_collectionHistory)
        }
        quickPayments.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_payments)
        }

        loadDashboardData()
    }

    override fun onResume() {
        super.onResume()
        loadDashboardData()
    }

    private fun loadDashboardData() {
        val ctx = requireContext().applicationContext
        val session = SessionManager(ctx)

        worker.execute {
            val result = runCatching {
                CollectionStore(ctx).use { store ->
                    // We only need stats + unread badge now (no recent activity / sync summary UI)
                    Pair(store.dashboardStats(), store.unreadNotificationCount())
                }
            }

            main.post {
                val root = view ?: return@post

                result.onSuccess { (stats, unread) ->
                    root.findViewById<TextView>(R.id.stat_today_total).text =
                        getString(R.string.litres_format, UiHelpers.formatLitres(stats.todayTotalMl))

                    root.findViewById<TextView>(R.id.stat_morning_total).text =
                        getString(R.string.litres_format, UiHelpers.formatLitres(stats.todayMorningMl))

                    root.findViewById<TextView>(R.id.stat_evening_total).text =
                        getString(R.string.litres_format, UiHelpers.formatLitres(stats.todayEveningMl))

                    val periodText = getString(
                        R.string.period_comparison,
                        UiHelpers.formatLitres(stats.sevenDayTotalMl)
                    )
                    root.findViewById<TextView>(R.id.txt_hero_period_summary).text = periodText
                    root.findViewById<TextView>(R.id.txt_period_comparison).text = periodText

                    root.findViewById<SimpleBarChartView>(R.id.chart_weekly_home).setData(
                        stats.dailyBars.map { SimpleBarChartView.BarItem(it.label, it.totalMl) }
                    )

                    val badge = root.findViewById<TextView>(R.id.txt_notification_badge)
                    if (unread > 0) {
                        badge.visibility = View.VISIBLE
                        badge.text = unread.coerceAtMost(99).toString()
                    } else {
                        badge.visibility = View.GONE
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