package tz.sayuu.app.ui.customers

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.card.MaterialCardView
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.DocumentExporter
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.domain.FarmerCardBuilder
import tz.sayuu.app.domain.MilkCalculator
import tz.sayuu.app.ui.common.UiHelpers
import java.util.Calendar
import java.util.concurrent.Executors

class FarmerCardFragment : Fragment(R.layout.fragment_farmer_card) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var farmerId = 0L
    private var selectedYear = Calendar.getInstance().get(Calendar.YEAR)
    private var selectedMonth = Calendar.getInstance().get(Calendar.MONTH) + 1
    private var loadedFarmer: CollectionStore.Customer? = null
    private var loadedCard: FarmerCardBuilder.FarmerMonthlyCard? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.farmer_card_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        farmerId = arguments?.getLong("farmerId") ?: 0L
        savedInstanceState?.let {
            selectedYear = it.getInt("year", selectedYear)
            selectedMonth = it.getInt("month", selectedMonth)
        }

        view.findViewById<View>(R.id.btn_card_prev_month).setOnClickListener {
            if (selectedMonth == 1) {
                selectedMonth = 12
                selectedYear--
            } else {
                selectedMonth--
            }
            loadCard()
        }
        view.findViewById<View>(R.id.btn_card_next_month).setOnClickListener {
            if (selectedMonth == 12) {
                selectedMonth = 1
                selectedYear++
            } else {
                selectedMonth++
            }
            loadCard()
        }
        view.findViewById<View>(R.id.btn_card_export_pdf).setOnClickListener {
            exportPdf()
        }

        loadCard()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("year", selectedYear)
        outState.putInt("month", selectedMonth)
        super.onSaveInstanceState(outState)
    }

    private fun loadCard() {
        val ctx = requireContext().applicationContext
        val session = SessionManager(ctx)
        worker.execute {
            val res = runCatching {
                CollectionStore(ctx).use { store ->
                    val f = store.customerById(farmerId)
                    val card = store.farmerCard(farmerId, selectedYear, selectedMonth)
                    f to card
                }
            }
            main.post {
                val root = view ?: return@post
                res.onSuccess { (farmer, card) ->
                    loadedFarmer = farmer
                    loadedCard = card
                    root.findViewById<TextView>(R.id.txt_card_year_month).text = card.yearMonth
                    root.findViewById<TextView>(R.id.txt_card_business_heading).text = session.cardHeading.uppercase()
                    val addr = session.businessAddress.ifBlank { session.centreName }
                    root.findViewById<TextView>(R.id.txt_card_contact_line).text =
                        "KADI YA MFUGAJI · ${session.cardPhone.ifBlank { "—" }} · $addr"
                    root.findViewById<TextView>(R.id.txt_card_farmer_line).text =
                        if (farmer != null) "${farmer.name}  ·  Kadi Na: ${farmer.card}" else "—"

                    renderGroups(root.findViewById(R.id.container_card_groups), card)
                    root.findViewById<TextView>(R.id.txt_card_totals).text = getString(
                        R.string.card_month_totals,
                        MilkCalculator.formatMillilitresAsLitres(card.totalMorningMl),
                        MilkCalculator.formatMillilitresAsLitres(card.totalEveningMl),
                        MilkCalculator.formatMillilitresAsLitres(card.monthlyTotalMl)
                    )
                }
            }
        }
    }

    private fun renderGroups(container: LinearLayout, card: FarmerCardBuilder.FarmerMonthlyCard) {
        container.removeAllViews()
        val ctx = requireContext()
        val border = ContextCompat.getColor(ctx, R.color.divider_subtle)
        val surface = ContextCompat.getColor(ctx, R.color.card_surface)
        val textPrimary = ContextCompat.getColor(ctx, R.color.text_primary)
        val textSecondary = ContextCompat.getColor(ctx, R.color.text_secondary)
        val brandPrimary = ContextCompat.getColor(ctx, R.color.brand_primary)

        for (group in card.groups) {
            val cardView = MaterialCardView(ctx).apply {
                setCardBackgroundColor(surface)
                radius = 24f
                cardElevation = 0f
                strokeColor = border
                strokeWidth = 2
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 20 }
            }
            val table = TableLayout(ctx).apply {
                isStretchAllColumns = true
                setPadding(16, 14, 16, 14)
            }

            fun makeCell(txt: String, bold: Boolean = false, color: Int = textPrimary, alignEnd: Boolean = false): TextView =
                TextView(ctx).apply {
                    text = txt
                    textSize = 11.5f
                    setTextColor(color)
                    if (bold) setTypeface(null, Typeface.BOLD)
                    gravity = if (alignEnd) Gravity.END else Gravity.CENTER
                    setPadding(4, 6, 4, 6)
                }

            val headerRow = TableRow(ctx)
            headerRow.addView(makeCell("${getString(R.string.card_week_col)} ${group.title}", bold = true, color = brandPrimary))
            for (i in 0 until 7) {
                val day = group.days.getOrNull(i)?.dayOfMonth?.toString() ?: ""
                headerRow.addView(makeCell(day, bold = true))
            }
            headerRow.addView(makeCell(getString(R.string.card_weekly_total), bold = true, color = brandPrimary, alignEnd = true))
            table.addView(headerRow)

            val morningRow = TableRow(ctx)
            morningRow.addView(makeCell(getString(R.string.card_asubuhi), bold = true, color = textSecondary))
            for (i in 0 until 7) {
                val cell = group.days.getOrNull(i)
                val v = if (cell == null) "" else if (cell.morningMl > 0L) MilkCalculator.formatMillilitresAsLitres(cell.morningMl) else "—"
                morningRow.addView(makeCell(v))
            }
            morningRow.addView(makeCell(MilkCalculator.formatMillilitresAsLitres(group.morningTotalMl), bold = true, alignEnd = true))
            table.addView(morningRow)

            val eveningRow = TableRow(ctx)
            eveningRow.addView(makeCell(getString(R.string.card_jioni), bold = true, color = textSecondary))
            for (i in 0 until 7) {
                val cell = group.days.getOrNull(i)
                val v = if (cell == null) "" else if (cell.eveningMl > 0L) MilkCalculator.formatMillilitresAsLitres(cell.eveningMl) else "—"
                eveningRow.addView(makeCell(v))
            }
            eveningRow.addView(makeCell(MilkCalculator.formatMillilitresAsLitres(group.eveningTotalMl), bold = true, alignEnd = true))
            table.addView(eveningRow)

            // Visual-only SAHIHI row (no signature capture or calculation)
            val sahihiRow = TableRow(ctx)
            sahihiRow.addView(makeCell(getString(R.string.card_sahihi), bold = true, color = textSecondary))
            for (i in 0 until 7) {
                val cell = group.days.getOrNull(i)
                sahihiRow.addView(makeCell(if (cell == null) "" else "____", color = textSecondary))
            }
            sahihiRow.addView(makeCell("${MilkCalculator.formatMillilitresAsLitres(group.groupTotalMl)} L", bold = true, color = brandPrimary, alignEnd = true))
            table.addView(sahihiRow)

            cardView.addView(table)
            container.addView(cardView)
        }
    }

    private fun exportPdf() {
        val farmer = loadedFarmer ?: return
        val card = loadedCard ?: return
        val ctx = requireContext().applicationContext
        val session = SessionManager(ctx)
        worker.execute {
            val res = runCatching {
                val file = DocumentExporter.exportFarmerCardPdf(
                    context = ctx,
                    cardHeading = session.cardHeading,
                    cardPhone = session.cardPhone,
                    cardAddress = session.businessAddress.ifBlank { session.centreName },
                    farmer = farmer,
                    card = card
                )
                DocumentExporter.uriForFile(ctx, file)
            }
            main.post {
                if (!isAdded) return@post
                res.onSuccess { uri ->
                    Toast.makeText(requireContext(), R.string.export_pdf_done, Toast.LENGTH_SHORT).show()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Kadi ya Mfugaji - ${farmer.name} (${card.yearMonth})")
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
