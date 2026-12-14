package tz.sayuu.app.ui.payments

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.DocumentExporter
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.domain.SettlementCalculator
import tz.sayuu.app.ui.common.UiHelpers
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

class MalipoFragment : Fragment(R.layout.fragment_payments) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var selectedYear = Calendar.getInstance().get(Calendar.YEAR)
    private var selectedMonth = Calendar.getInstance().get(Calendar.MONTH) + 1
    private var currentPriceInfo: CollectionStore.MonthlyPriceInfo? = null
    private var currentSettlements: List<SettlementCalculator.FarmerSettlement> = emptyList()
    private var currentCustomers: List<CollectionStore.Customer> = emptyList()

    private fun yearMonth(): String = String.format(Locale.US, "%04d-%02d", selectedYear, selectedMonth)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.screen_payments)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        savedInstanceState?.let {
            selectedYear = it.getInt("year", selectedYear)
            selectedMonth = it.getInt("month", selectedMonth)
        }

        view.findViewById<View>(R.id.btn_pay_prev_month).setOnClickListener {
            if (selectedMonth == 1) { selectedMonth = 12; selectedYear-- } else { selectedMonth-- }
            loadSettlements()
        }
        view.findViewById<View>(R.id.btn_pay_next_month).setOnClickListener {
            if (selectedMonth == 12) { selectedMonth = 1; selectedYear++ } else { selectedMonth++ }
            loadSettlements()
        }
        view.findViewById<View>(R.id.btn_pay_change_price).setOnClickListener { showPriceChangeDialog() }
        view.findViewById<View>(R.id.btn_pay_close_month).setOnClickListener { confirmCloseMonth() }
        view.findViewById<View>(R.id.btn_pay_price_history).setOnClickListener { showPriceHistory() }
        view.findViewById<View>(R.id.btn_pay_record_entry).setOnClickListener { showRecordEntryDialog() }
        view.findViewById<View>(R.id.btn_pay_export_pdf).setOnClickListener { exportSettlementPdf() }

        loadSettlements()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("year", selectedYear)
        outState.putInt("month", selectedMonth)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        loadSettlements()
    }

    private fun loadSettlements() {
        val ctx = requireContext().applicationContext
        val defaultPrice = SessionManager(ctx).defaultPriceTsh
        val ym = yearMonth()

        worker.execute {
            val res = runCatching {
                CollectionStore(ctx).use { store ->
                    val priceInfo = store.monthlyPriceInfo(ym, defaultPrice)
                    val settlements = store.monthlySettlements(ym, defaultPrice)
                    val ledger = store.payments(ym)
                    val customers = store.customers()
                    listOf(priceInfo, settlements, ledger, customers)
                }
            }
            main.post {
                val root = view ?: return@post
                res.onSuccess { items ->
                    val priceInfo = items[0] as CollectionStore.MonthlyPriceInfo
                    @Suppress("UNCHECKED_CAST")
                    val settlements = items[1] as List<SettlementCalculator.FarmerSettlement>
                    @Suppress("UNCHECKED_CAST")
                    val ledger = items[2] as List<CollectionStore.PaymentItem>
                    @Suppress("UNCHECKED_CAST")
                    val customers = items[3] as List<CollectionStore.Customer>

                    currentPriceInfo = priceInfo
                    currentSettlements = settlements
                    currentCustomers = customers

                    root.findViewById<TextView>(R.id.txt_pay_year_month).text = ym
                    root.findViewById<TextView>(R.id.txt_pay_month_status).apply {
                        setText(if (priceInfo.isClosed) R.string.month_status_closed else R.string.month_status_open)
                        setTextColor(ContextCompat.getColor(requireContext(), if (priceInfo.isClosed) R.color.status_unpaid else R.color.status_paid))
                    }
                    root.findViewById<Button>(R.id.btn_pay_change_price).isEnabled = !priceInfo.isClosed
                    root.findViewById<Button>(R.id.btn_pay_close_month).isEnabled = !priceInfo.isClosed

                    val totalMl = settlements.sumOf { it.totalMillilitres }
                    val totalGross = settlements.sumOf { it.grossTsh }
                    val totalPaid = settlements.sumOf { it.totalPaidTsh }
                    val totalDue = settlements.sumOf { it.remainingDueTsh }
                    val rateTxt = UiHelpers.formatCurrencyTsh(requireContext(), priceInfo.priceTsh)
                    root.findViewById<TextView>(R.id.txt_payments_summary).text =
                        "${getString(R.string.monthly_rate_label, ym, rateTxt)}\n" +
                            "Total Litres: ${UiHelpers.formatLitres(totalMl)} L\n" +
                            "Gross Payable: ${UiHelpers.formatCurrencyTsh(requireContext(), totalGross)}\n" +
                            "Paid & Advances: ${UiHelpers.formatCurrencyTsh(requireContext(), totalPaid)}\n" +
                            "Total Remaining Due: ${UiHelpers.formatCurrencyTsh(requireContext(), totalDue)}"

                    renderSettlementCards(root.findViewById(R.id.container_payments_list), settlements)
                    renderLedgerEntries(root.findViewById(R.id.container_ledger_entries), ledger)
                }
            }
        }
    }

    private fun renderSettlementCards(container: LinearLayout, settlements: List<SettlementCalculator.FarmerSettlement>) {
        container.removeAllViews()
        val ctx = requireContext()
        val surface = ContextCompat.getColor(ctx, R.color.card_surface)
        val border = ContextCompat.getColor(ctx, R.color.divider_subtle)
        val textPrimary = ContextCompat.getColor(ctx, R.color.text_primary)
        val textSecondary = ContextCompat.getColor(ctx, R.color.text_secondary)

        if (settlements.isEmpty()) {
            container.addView(TextView(ctx).apply {
                setText(R.string.no_customers)
                setPadding(16, 20, 16, 20)
            })
            return
        }

        for (s in settlements) {
            val card = MaterialCardView(ctx).apply {
                setCardBackgroundColor(surface)
                radius = 20f
                cardElevation = 0f
                strokeColor = border
                strokeWidth = 2
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 14 }
            }
            val body = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(24, 20, 24, 20)
            }
            val topRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val nameTv = TextView(ctx).apply {
                text = "${s.customerName} (${s.cardNumber})"
                setTextColor(textPrimary)
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val (statusRes, statusColor, statusBg) = when (s.status) {
                SettlementCalculator.SettlementStatus.ZERO_BALANCE -> Triple(R.string.status_zero, R.color.text_secondary, R.drawable.bg_badge_pill)
                SettlementCalculator.SettlementStatus.UNPAID -> Triple(R.string.status_unpaid, R.color.status_unpaid, R.drawable.bg_status_badge_error)
                SettlementCalculator.SettlementStatus.PARTIAL -> Triple(R.string.status_partial, R.color.status_partial, R.drawable.bg_status_badge_warning)
                SettlementCalculator.SettlementStatus.PAID -> Triple(R.string.status_paid, R.color.status_paid, R.drawable.bg_status_badge_success)
                SettlementCalculator.SettlementStatus.OVERPAID -> Triple(R.string.status_overpaid, R.color.status_info, R.drawable.bg_status_badge_info)
            }
            val badgeTv = TextView(ctx).apply {
                setText(statusRes)
                setTextColor(ContextCompat.getColor(ctx, statusColor))
                setBackgroundResource(statusBg)
                setPadding(16, 6, 16, 6)
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
            }
            topRow.addView(nameTv)
            topRow.addView(badgeTv)

            val detailsTv = TextView(ctx).apply {
                val lines = buildString {
                    append("${UiHelpers.formatLitres(s.totalMillilitres)} L · Gross: ${UiHelpers.formatCurrencyTsh(ctx, s.grossTsh)}")
                    append("\nPaid: ${UiHelpers.formatCurrencyTsh(ctx, s.totalPaidTsh)} · Due: ${UiHelpers.formatCurrencyTsh(ctx, s.remainingDueTsh)}")
                    if (s.approvedDeductionsTsh > 0L) append(" · Ded: ${UiHelpers.formatCurrencyTsh(ctx, s.approvedDeductionsTsh)}")
                    if (s.overpaidTsh > 0L) append("\nOverpaid: ${UiHelpers.formatCurrencyTsh(ctx, s.overpaidTsh)}")
                }
                text = lines
                setTextColor(textSecondary)
                textSize = 13f
                setPadding(0, 6, 0, 0)
            }
            body.addView(topRow)
            body.addView(detailsTv)
            card.addView(body)
            card.setOnClickListener {
                findNavController().navigate(
                    R.id.action_payments_to_farmerDetails,
                    Bundle().apply { putLong("farmerId", s.customerId) }
                )
            }
            container.addView(card)
        }
    }

    private fun renderLedgerEntries(container: LinearLayout, ledger: List<CollectionStore.PaymentItem>) {
        container.removeAllViews()
        val ctx = requireContext()
        val surface = ContextCompat.getColor(ctx, R.color.card_surface)
        val border = ContextCompat.getColor(ctx, R.color.divider_subtle)
        val textPrimary = ContextCompat.getColor(ctx, R.color.text_primary)
        if (ledger.isEmpty()) {
            container.addView(TextView(ctx).apply {
                setText(R.string.no_collections)
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                setPadding(16, 16, 16, 16)
            })
            return
        }
        for (item in ledger.take(25)) {
            val card = MaterialCardView(ctx).apply {
                setCardBackgroundColor(surface)
                radius = 20f
                cardElevation = 0f
                strokeColor = border
                strokeWidth = 2
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 12 }
            }
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(24, 18, 24, 18)
            }
            val approvalLabel = if (item.entryType == "DEDUCTION") {
                if (item.approvalStatus == "APPROVED") " [${getString(R.string.approved_tag)}]"
                else " [${getString(R.string.pending_approval_tag)}]"
            } else ""
            val infoTv = TextView(ctx).apply {
                text = "${item.customerName} (${item.card})\n" +
                    "${item.entryType}$approvalLabel · ${UiHelpers.formatCurrencyTsh(ctx, item.amountTsh)} · ${item.paymentMethod}\n" +
                    "${UiHelpers.formatTimestamp(item.createdAt)}${if (item.notes.isNotBlank()) " · ${item.notes}" else ""}"
                setTextColor(textPrimary)
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            row.addView(infoTv)
            if (item.entryType == "DEDUCTION" && item.approvalStatus == "PENDING") {
                val approveBtn = Button(ctx).apply {
                    setText(R.string.approve_deduction)
                    setOnClickListener {
                        val appCtx = ctx.applicationContext
                        worker.execute {
                            CollectionStore(appCtx).use { it.approveDeduction(item.id) }
                            main.post { loadSettlements() }
                        }
                    }
                }
                row.addView(approveBtn)
            }
            card.addView(row)
            container.addView(card)
        }
    }

    private fun showPriceChangeDialog() {
        val info = currentPriceInfo ?: return
        if (info.isClosed) return
        val ym = yearMonth()
        val ctx = requireContext()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val priceEdit = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(info.priceTsh.toString())
            hint = getString(R.string.initial_price_label)
        }
        val reasonEdit = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            hint = getString(R.string.price_change_reason_hint)
        }
        layout.addView(priceEdit)
        layout.addView(reasonEdit)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.change_monthly_price)
            .setView(layout)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val newPrice = priceEdit.text.toString().trim().toLongOrNull()
                if (newPrice == null || newPrice < 0L) {
                    Toast.makeText(ctx, R.string.invalid_price, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val reason = reasonEdit.text.toString().trim()
                val appCtx = ctx.applicationContext
                val defaultPrice = SessionManager(appCtx).defaultPriceTsh
                worker.execute {
                    val preview = CollectionStore(appCtx).use {
                        it.previewMonthlyPriceChange(ym, defaultPrice, newPrice)
                    }
                    main.post {
                        if (!isAdded) return@post
                        val msg = getString(
                            R.string.preview_price_impact,
                            ym,
                            UiHelpers.formatCurrencyTsh(requireContext(), preview.oldPriceTsh),
                            UiHelpers.formatCurrencyTsh(requireContext(), preview.newPriceTsh),
                            UiHelpers.formatCurrencyTsh(requireContext(), preview.oldGrossTotalTsh),
                            UiHelpers.formatCurrencyTsh(requireContext(), preview.newGrossTotalTsh),
                            UiHelpers.formatCurrencyTsh(requireContext(), preview.differenceTsh)
                        )
                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle(R.string.change_monthly_price)
                            .setMessage(msg)
                            .setNegativeButton(R.string.cancel, null)
                            .setPositiveButton(R.string.save_changes) { _, _ ->
                                val actor = SessionManager(appCtx).userName
                                worker.execute {
                                    CollectionStore(appCtx).use {
                                        it.updateMonthlyPrice(ym, newPrice, defaultPrice, actor, reason)
                                    }
                                    main.post { loadSettlements() }
                                }
                            }
                            .show()
                    }
                }
            }
            .show()
    }

    private fun confirmCloseMonth() {
        val ym = yearMonth()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.close_month_btn)
            .setMessage(getString(R.string.close_month_confirm, ym))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val appCtx = requireContext().applicationContext
                val session = SessionManager(appCtx)
                worker.execute {
                    CollectionStore(appCtx).use { it.closeMonth(ym, session.defaultPriceTsh, session.userName) }
                    main.post { loadSettlements() }
                }
            }
            .show()
    }

    private fun showPriceHistory() {
        val ym = yearMonth()
        val appCtx = requireContext().applicationContext
        worker.execute {
            val history = CollectionStore(appCtx).use { it.priceHistory(ym) }
            main.post {
                if (!isAdded) return@post
                val text = if (history.isEmpty()) {
                    getString(R.string.no_collections)
                } else {
                    history.joinToString("\n\n") {
                        "${UiHelpers.formatTimestamp(it.createdAt)} · ${it.changedBy}\n" +
                            "${it.oldPriceTsh} -> ${it.newPriceTsh} TSh/L" +
                            if (it.reason.isNotBlank()) "\nReason: ${it.reason}" else ""
                    }
                }
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("${getString(R.string.price_history_title)} ($ym)")
                    .setMessage(text)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
        }
    }

    private fun showRecordEntryDialog() {
        if (currentCustomers.isEmpty()) {
            Toast.makeText(requireContext(), R.string.no_customers, Toast.LENGTH_SHORT).show()
            return
        }
        val ctx = requireContext()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val farmerSpinner = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, currentCustomers.map { it.toString() })
        }
        val typeValues = listOf(
            SettlementCalculator.EntryType.PARTIAL_PAYMENT,
            SettlementCalculator.EntryType.FINAL_PAYMENT,
            SettlementCalculator.EntryType.ADVANCE_PAID,
            SettlementCalculator.EntryType.ADVANCE_REQUEST,
            SettlementCalculator.EntryType.DEDUCTION
        )
        val typeLabels = listOf(
            getString(R.string.entry_partial_payment),
            getString(R.string.entry_final_payment),
            getString(R.string.entry_advance_paid),
            getString(R.string.entry_advance_request),
            getString(R.string.entry_deduction)
        )
        val typeSpinner = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, typeLabels)
        }
        val amountEdit = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = getString(R.string.amount_tsh_hint)
        }
        val methodEdit = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setText("CASH")
            hint = getString(R.string.payment_method_hint)
        }
        val refEdit = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            hint = getString(R.string.payment_ref_hint)
        }
        val notesEdit = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            hint = getString(R.string.notes_label)
        }
        layout.addView(farmerSpinner)
        layout.addView(typeSpinner)
        layout.addView(amountEdit)
        layout.addView(methodEdit)
        layout.addView(refEdit)
        layout.addView(notesEdit)

        val idemKey = UUID.randomUUID().toString()
        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.record_payment_advance)
            .setView(layout)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val customer = currentCustomers.getOrNull(farmerSpinner.selectedItemPosition) ?: return@setPositiveButton
                val entryType = typeValues[typeSpinner.selectedItemPosition]
                val amount = amountEdit.text.toString().trim().toLongOrNull()
                if (amount == null || amount <= 0L) {
                    Toast.makeText(ctx, R.string.required_field, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val approvalStatus = if (entryType == SettlementCalculator.EntryType.DEDUCTION) {
                    SettlementCalculator.ApprovalStatus.PENDING
                } else {
                    SettlementCalculator.ApprovalStatus.APPROVED
                }
                val ym = yearMonth()
                val method = methodEdit.text.toString().trim().ifBlank { "CASH" }
                val refCode = refEdit.text.toString().trim()
                val notes = notesEdit.text.toString().trim()
                val appCtx = ctx.applicationContext
                worker.execute {
                    CollectionStore(appCtx).use {
                        it.recordLedgerEntry(
                            customerId = customer.id,
                            monthKey = ym,
                            amountTsh = amount,
                            entryType = entryType,
                            approvalStatus = approvalStatus,
                            paymentMethod = method,
                            referenceCode = refCode,
                            notes = notes,
                            idempotencyKey = idemKey
                        )
                    }
                    main.post {
                        if (!isAdded) return@post
                        Toast.makeText(requireContext(), R.string.payment_recorded, Toast.LENGTH_SHORT).show()
                        loadSettlements()
                    }
                }
            }
            .show()
    }

    private fun exportSettlementPdf() {
        val priceInfo = currentPriceInfo ?: return
        val ym = yearMonth()
        val settlements = currentSettlements
        val appCtx = requireContext().applicationContext
        val bizName = SessionManager(appCtx).businessName
        worker.execute {
            val res = runCatching {
                val file = DocumentExporter.exportMonthlySettlementPdf(
                    context = appCtx,
                    businessName = bizName,
                    yearMonth = ym,
                    pricePerLitreTsh = priceInfo.priceTsh,
                    settlements = settlements
                )
                DocumentExporter.uriForFile(appCtx, file)
            }
            main.post {
                if (!isAdded) return@post
                res.onSuccess { uri ->
                    Toast.makeText(requireContext(), R.string.export_pdf_done, Toast.LENGTH_SHORT).show()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Sayuu Settlement $ym")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, getString(R.string.share)))
                }.onFailure {
                    Toast.makeText(requireContext(), R.string.storage_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
