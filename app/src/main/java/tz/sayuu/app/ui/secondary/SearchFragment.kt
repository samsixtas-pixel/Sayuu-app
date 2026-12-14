package tz.sayuu.app.ui.secondary

import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.card.MaterialCardView
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class SearchFragment : Fragment(R.layout.fragment_search) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.global_search_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val input = view.findViewById<EditText>(R.id.input_global_search)
        input.doAfterTextChanged { runSearch(it?.toString().orEmpty()) }
        runSearch("")
    }

    private fun runSearch(query: String) {
        val ctx = requireContext().applicationContext
        val q = query.trim()
        worker.execute {
            val (farmers, collections) = CollectionStore(ctx).use { store ->
                val f = store.customers().filter {
                    q.isEmpty() || it.name.contains(q, true) || it.card.contains(q, true) || it.phone.contains(q, true)
                }.take(10)
                val c = store.collectionsFiltered(query = q).take(10)
                f to c
            }
            main.post {
                val root = view ?: return@post
                val container = root.findViewById<LinearLayout>(R.id.container_global_search_results)
                container.removeAllViews()
                val uiCtx = requireContext()
                val surface = ContextCompat.getColor(uiCtx, R.color.card_surface)
                val border = ContextCompat.getColor(uiCtx, R.color.divider_subtle)
                val textPrimary = ContextCompat.getColor(uiCtx, R.color.text_primary)
                val textSecondary = ContextCompat.getColor(uiCtx, R.color.text_secondary)

                fun addResultCard(title: String, subtitle: String, onClick: () -> Unit) {
                    val card = MaterialCardView(uiCtx).apply {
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
                    val body = LinearLayout(uiCtx).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(24, 18, 24, 18)
                    }
                    body.addView(TextView(uiCtx).apply {
                        text = title
                        setTextColor(textPrimary)
                        textSize = 14.5f
                        setTypeface(null, Typeface.BOLD)
                    })
                    body.addView(TextView(uiCtx).apply {
                        text = subtitle
                        setTextColor(textSecondary)
                        textSize = 12.5f
                        setPadding(0, 4, 0, 0)
                    })
                    card.addView(body)
                    card.setOnClickListener { onClick() }
                    container.addView(card)
                }

                farmers.forEach { farmer ->
                    addResultCard(
                        title = "${farmer.name} (${farmer.card})",
                        subtitle = "${getString(R.string.nav_customers)} · ${farmer.phone.ifBlank { "—" }}"
                    ) {
                        findNavController().navigate(
                            R.id.action_search_to_farmerDetails,
                            Bundle().apply { putLong("farmerId", farmer.id) }
                        )
                    }
                }
                collections.forEach { col ->
                    addResultCard(
                        title = "${col.name} · ${UiHelpers.formatLitres(col.millilitres)} L",
                        subtitle = "${col.referenceUuid} · ${col.date} · ${col.session}"
                    ) {
                        findNavController().navigate(
                            R.id.action_search_to_collectionDetails,
                            Bundle().apply { putLong("collectionId", col.id) }
                        )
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
