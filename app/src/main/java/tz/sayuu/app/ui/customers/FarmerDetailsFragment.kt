package tz.sayuu.app.ui.customers

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.domain.SettlementCalculator
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class FarmerDetailsFragment : Fragment(R.layout.fragment_farmer_details) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var farmerId = 0L
    private var currentFarmer: CollectionStore.Customer? = null
    private var currentStats: CollectionStore.FarmerStats? = null
    private var currentSettlement: SettlementCalculator.FarmerSettlement? = null
    private var currentHistory: List<CollectionStore.Entry> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.farmer_details_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        farmerId = arguments?.getLong("farmerId") ?: 0L

        view.findViewById<View>(R.id.btn_farmer_record_milk).setOnClickListener {
            findNavController().navigate(
                R.id.action_farmerDetails_to_newCollection,
                Bundle().apply { putLong("farmerId", farmerId) }
            )
        }
        view.findViewById<View>(R.id.btn_farmer_edit).setOnClickListener {
            findNavController().navigate(
                R.id.action_farmerDetails_to_editFarmer,
                Bundle().apply { putLong("farmerId", farmerId) }
            )
        }
        view.findViewById<View>(R.id.btn_farmer_statement).setOnClickListener {
            findNavController().navigate(
                R.id.action_farmerDetails_to_farmerCard,
                Bundle().apply { putLong("farmerId", farmerId) }
            )
        }
        view.findViewById<Button>(R.id.btn_farmer_toggle_active).setOnClickListener {
            val f = currentFarmer ?: return@setOnClickListener
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(if (f.isActive) "Deactivate ${f.name}?" else "Activate ${f.name}?")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm) { _, _ -> toggleActive(!f.isActive) }
                .show()
        }

        view.findViewById<TabLayout>(R.id.tabs_farmer_details).addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) { renderTab(tab?.position ?: 0) }
            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        loadDetails()
    }

    override fun onResume() {
        super.onResume()
        loadDetails()
    }

    private fun loadDetails() {
        val ctx = requireContext().applicationContext
        val defaultPrice = SessionManager(ctx).defaultPriceTsh
        val ym = CollectionStore.currentYearMonth()
        worker.execute {
            val res = runCatching {
                CollectionStore(ctx).use { store ->
                    val f = store.customerById(farmerId)
                    val s = store.farmerStats(farmerId)
                    val st = store.farmerSettlement(farmerId, ym, defaultPrice)
                    val h = store.collectionsForCustomer(farmerId)
                    listOf(f, s, st, h)
                }
            }
            main.post {
                val root = view ?: return@post
                res.onSuccess { items ->
                    val f = items[0] as? CollectionStore.Customer
                    val s = items[1] as? CollectionStore.FarmerStats
                    val st = items[2] as? SettlementCalculator.FarmerSettlement
                    @Suppress("UNCHECKED_CAST")
                    val h = items[3] as? List<CollectionStore.Entry> ?: emptyList()

                    currentFarmer = f
                    currentStats = s
                    currentSettlement = st
                    currentHistory = h
                    if (f == null || s == null) return@onSuccess
                    root.findViewById<TextView>(R.id.txt_detail_farmer_name).text = f.name
                    val statusLabel = getString(if (f.isActive) R.string.farmer_status_active else R.string.farmer_status_inactive)
                    root.findViewById<TextView>(R.id.txt_detail_farmer_meta).text =
                        "${f.card} · ${f.phone.ifBlank { "—" }} · ${f.village.ifBlank { f.collectionPoint }} · $statusLabel"
                    root.findViewById<TextView>(R.id.txt_detail_farmer_stats).text =
                        "${getString(R.string.total_litres)}: ${UiHelpers.formatLitres(s.totalMl)} L  ·  " +
                            "${getString(R.string.avg_daily)}: ${UiHelpers.formatLitres(s.avgMl)} L"
                    root.findViewById<Button>(R.id.btn_farmer_toggle_active).setText(
                        if (f.isActive) R.string.deactivate_farmer else R.string.activate_farmer
                    )
                    renderTab(root.findViewById<TabLayout>(R.id.tabs_farmer_details).selectedTabPosition)
                }
            }
        }
    }

    private fun renderTab(position: Int) {
        val root = view ?: return
        val f = currentFarmer ?: return
        val s = currentStats ?: return
        val st = currentSettlement
        val textView = root.findViewById<TextView>(R.id.txt_farmer_tab_content)
        textView.text = when (position) {
            0 -> "ID: ${f.card}\nPhone: ${f.phone}\nAlt Phone: ${f.altPhone.ifBlank { "—" }}\n" +
                "Registered: ${f.registeredAt.ifBlank { "—" }}\n" +
                "Location: ${listOf(f.village, f.ward, f.district).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "—" }}\n" +
                "Collection Point: ${f.collectionPoint.ifBlank { "—" }}\n" +
                "Morning Total: ${UiHelpers.formatLitres(s.morningMl)} L\n" +
                "Evening Total: ${UiHelpers.formatLitres(s.eveningMl)} L\n" +
                "Deliveries: ${s.deliveryCount}\n" +
                "Notes: ${f.notes.ifBlank { "—" }}"
            1 -> if (currentHistory.isEmpty()) getString(R.string.no_collections)
            else currentHistory.take(20).joinToString("\n") {
                "${it.date} · ${it.session} · ${UiHelpers.formatLitres(it.millilitres)} L · ${getString(R.string.saved_on_device)}"
            }
            2 -> if (st == null) "" else {
                val statusLabel = when (st.status) {
                    SettlementCalculator.SettlementStatus.ZERO_BALANCE -> getString(R.string.status_zero)
                    SettlementCalculator.SettlementStatus.UNPAID -> getString(R.string.status_unpaid)
                    SettlementCalculator.SettlementStatus.PARTIAL -> getString(R.string.status_partial)
                    SettlementCalculator.SettlementStatus.PAID -> getString(R.string.status_paid)
                    SettlementCalculator.SettlementStatus.OVERPAID -> getString(R.string.status_overpaid)
                }
                "Monthly Rate: ${UiHelpers.formatCurrencyTsh(requireContext(), st.pricePerLitreTsh)}/L\n" +
                    "This Month Litres: ${UiHelpers.formatLitres(st.totalMillilitres)} L\n" +
                    "Gross Payable: ${UiHelpers.formatCurrencyTsh(requireContext(), st.grossTsh)}\n" +
                    "Actual Advances: ${UiHelpers.formatCurrencyTsh(requireContext(), st.actualAdvancesTsh)}\n" +
                    "Advance Requests (not deducted): ${UiHelpers.formatCurrencyTsh(requireContext(), st.advanceRequestsTsh)}\n" +
                    "Approved Deductions: ${UiHelpers.formatCurrencyTsh(requireContext(), st.approvedDeductionsTsh)}\n" +
                    "Other Payments: ${UiHelpers.formatCurrencyTsh(requireContext(), st.otherPaymentsTsh)}\n" +
                    "Remaining Due: ${UiHelpers.formatCurrencyTsh(requireContext(), st.remainingDueTsh)}\n" +
                    (if (st.overpaidTsh > 0L) "Overpaid: ${UiHelpers.formatCurrencyTsh(requireContext(), st.overpaidTsh)}\n" else "") +
                    "Status: $statusLabel"
            }
            else -> "KADI YA MFUGAJI (${f.card})\nName: ${f.name}\nThis Month: ${UiHelpers.formatLitres(s.monthMl)} L\nTap 'Open Kadi ya Mfugaji' below to view the full weekly card & export PDF."
        }
    }

    private fun toggleActive(active: Boolean) {
        val ctx = requireContext().applicationContext
        worker.execute {
            CollectionStore(ctx).use { it.setCustomerActive(farmerId, active) }
            main.post { loadDetails() }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
