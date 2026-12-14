package tz.sayuu.app.ui.customers

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiAnimations
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class WatejaFragment : Fragment(R.layout.fragment_customers) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var customers = emptyList<CollectionStore.Customer>()
    private var activeFilter = R.id.chip_all

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val addBtn = view.findViewById<View>(R.id.add_customer)
        UiAnimations.attachPressFeedback(addBtn)
        addBtn.setOnClickListener {
            findNavController().navigate(R.id.action_customers_to_registerFarmer)
        }
        view.findViewById<EditText>(R.id.customer_search).doAfterTextChanged { renderList() }
        view.findViewById<ChipGroup>(R.id.chip_group_farmers).setOnCheckedStateChangeListener { _, checkedIds ->
            activeFilter = checkedIds.firstOrNull() ?: R.id.chip_all
            renderList()
        }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val root = view ?: return
        root.findViewById<ProgressBar>(R.id.customer_loading).visibility = View.VISIBLE
        val context = requireContext().applicationContext
        worker.execute {
            val result = runCatching { CollectionStore(context).use { it.customers() } }
            main.post {
                val r = view ?: return@post
                r.findViewById<ProgressBar>(R.id.customer_loading).visibility = View.GONE
                result.onSuccess {
                    customers = it
                    renderList()
                }.onFailure { showError() }
            }
        }
    }

    private fun renderList() {
        val root = view ?: return
        val total = customers.size
        val activeCount = customers.count { it.isActive }
        val inactiveCount = total - activeCount
        root.findViewById<TextView>(R.id.stat_farmers_total).text = total.toString()
        root.findViewById<TextView>(R.id.stat_farmers_active).text = activeCount.toString()
        root.findViewById<TextView>(R.id.stat_farmers_inactive).text = inactiveCount.toString()

        val query = root.findViewById<EditText>(R.id.customer_search).text?.toString()?.trim().orEmpty()
        val filtered = customers.filter { c ->
            val matchesQuery = query.isEmpty() ||
                c.name.contains(query, true) ||
                c.card.contains(query, true) ||
                c.phone.contains(query, true) ||
                c.village.contains(query, true)
            val matchesFilter = when (activeFilter) {
                R.id.chip_active -> c.isActive
                R.id.chip_inactive -> !c.isActive
                else -> true
            }
            matchesQuery && matchesFilter
        }.let { list ->
            if (activeFilter == R.id.chip_recent) list.sortedByDescending { it.id } else list
        }

        val container = root.findViewById<LinearLayout>(R.id.customer_list_container)
        val empty = root.findViewById<TextView>(R.id.customer_empty)
        container.removeAllViews()

        if (filtered.isEmpty()) {
            empty.visibility = View.VISIBLE
            empty.setText(if (customers.isEmpty()) R.string.no_customers else R.string.no_matching_customers)
            return
        }
        empty.visibility = View.GONE
        val inflater = LayoutInflater.from(requireContext())
        filtered.forEach { farmer ->
            val card = inflater.inflate(R.layout.item_farmer_card, container, false)
            val initials = farmer.name.trim().split(" ").filter { it.isNotEmpty() }.take(2)
                .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
            card.findViewById<TextView>(R.id.txt_farmer_initials).text = initials
            card.findViewById<TextView>(R.id.txt_farmer_name).text = farmer.name
            val area = farmer.village.ifBlank { farmer.collectionPoint }.ifBlank { "—" }
            card.findViewById<TextView>(R.id.txt_farmer_meta).text =
                "${farmer.card} · ${farmer.phone.ifBlank { "—" }} · $area"
            card.findViewById<TextView>(R.id.txt_farmer_month_litres).text =
                getString(R.string.litres_format, UiHelpers.formatLitres(farmer.monthlyMillilitres))
            card.findViewById<TextView>(R.id.txt_farmer_status).apply {
                setText(if (farmer.isActive) R.string.farmer_status_active else R.string.farmer_status_inactive)
                setTextColor(
                    ContextCompat.getColor(
                        requireContext(),
                        if (farmer.isActive) R.color.status_paid else R.color.status_unpaid
                    )
                )
                setBackgroundResource(
                    if (farmer.isActive) R.drawable.bg_status_badge_success else R.drawable.bg_status_badge_error
                )
            }
            card.setOnClickListener {
                findNavController().navigate(
                    R.id.action_customers_to_farmerDetails,
                    Bundle().apply { putLong("farmerId", farmer.id) }
                )
            }
            container.addView(card)
        }
    }

    private fun showError() {
        if (isAdded) {
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.storage_error)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
