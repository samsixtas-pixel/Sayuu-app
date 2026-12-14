package tz.sayuu.app.ui.collections

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.ChipGroup
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class CollectionHistoryFragment : Fragment(R.layout.fragment_collection_history) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var selectedChip = R.id.chip_hist_all
    private lateinit var adapter: HistoryAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.collection_history)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        adapter = HistoryAdapter { entry ->
            findNavController().navigate(
                R.id.action_history_to_collectionDetails,
                Bundle().apply { putLong("collectionId", entry.id) }
            )
        }
        val recycler = view.findViewById<RecyclerView>(R.id.recycler_history_list)
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter

        view.findViewById<EditText>(R.id.input_history_search).doAfterTextChanged { loadHistory() }
        view.findViewById<ChipGroup>(R.id.chip_group_history).setOnCheckedStateChangeListener { _, checkedIds ->
            selectedChip = checkedIds.firstOrNull() ?: R.id.chip_hist_all
            loadHistory()
        }
        loadHistory()
    }

    override fun onResume() {
        super.onResume()
        loadHistory()
    }

    private fun loadHistory() {
        val root = view ?: return
        val query = root.findViewById<EditText>(R.id.input_history_search).text?.toString().orEmpty()
        val session = when (selectedChip) {
            R.id.chip_hist_morning -> "MORNING"
            R.id.chip_hist_evening -> "EVENING"
            else -> ""
        }
        val quality = when (selectedChip) {
            R.id.chip_hist_good -> "GOOD"
            R.id.chip_hist_rejected -> "REJECTED"
            else -> ""
        }
        val ctx = requireContext().applicationContext
        worker.execute {
            val entries = CollectionStore(ctx).use {
                it.collectionsFiltered(query = query, session = session, quality = quality)
            }
            main.post {
                val r = view ?: return@post
                val empty = r.findViewById<TextView>(R.id.txt_history_empty)
                if (entries.isEmpty()) {
                    empty.visibility = View.VISIBLE
                    adapter.submitList(emptyList())
                } else {
                    empty.visibility = View.GONE
                    adapter.submitList(entries)
                }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }

    private class HistoryAdapter(
        private val onClick: (CollectionStore.Entry) -> Unit
    ) : RecyclerView.Adapter<HistoryAdapter.VH>() {

        private var items: List<CollectionStore.Entry> = emptyList()

        fun submitList(newItems: List<CollectionStore.Entry>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_collection_card, parent, false)
            return VH(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val entry = items[position]
            val ctx = holder.itemView.context
            holder.farmer.text = entry.name
            holder.meta.text = "${entry.referenceUuid} · ${entry.date} · ${entry.session} · ${entry.quality}"
            holder.litres.text = ctx.getString(R.string.litres_format, UiHelpers.formatLitres(entry.millilitres))
            val isRejected = entry.quality == "REJECTED"
            holder.sync.setText(if (isRejected) R.string.quality_rejected else R.string.saved_on_device)
            holder.sync.setTextColor(
                ContextCompat.getColor(ctx, if (isRejected) R.color.status_unpaid else R.color.status_paid)
            )
            holder.sync.setBackgroundResource(
                if (isRejected) R.drawable.bg_status_badge_error else R.drawable.bg_status_badge_success
            )
            holder.itemView.setOnClickListener { onClick(entry) }
        }

        class VH(view: View) : RecyclerView.ViewHolder(view) {
            val farmer: TextView = view.findViewById(R.id.txt_item_col_farmer)
            val meta: TextView = view.findViewById(R.id.txt_item_col_meta)
            val litres: TextView = view.findViewById(R.id.txt_item_col_litres)
            val sync: TextView = view.findViewById(R.id.txt_item_col_sync)
        }
    }
}
