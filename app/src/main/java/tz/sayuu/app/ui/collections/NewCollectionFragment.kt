package tz.sayuu.app.ui.collections

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textfield.TextInputEditText
import tz.sayuu.app.R
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class NewCollectionFragment : Fragment(R.layout.fragment_new_collection) {

    // Temporary data for search (Will be replaced by Room Database in Milestone 2)
    private val mockFarmers = listOf(
        Farmer(1, "Asha Juma", "C-001", "0712345678"),
        Farmer(2, "John Mwangi", "C-002", "0755123456"),
        Farmer(3, "Neema Joseph", "C-003", "0788765432")
    )

    private var selectedFarmer: Farmer? = null
    private var filteredFarmers = listOf<Farmer>()

    // We will fetch this from the database later. Hardcoded for now.
    private val pricePerLitre = BigDecimal("1200")

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Setup Header
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).text = "Kusanya Maziwa"
        header.findViewById<View>(R.id.btn_back).setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        // 2. Setup Auto Date & Session
        setupAutoDateAndSession(view)

        // 3. Setup Search & Suggestions
        setupSearch(view)

        // 4. Setup Litres Input & Live Calculation
        setupCalculation(view)

        // 5. Setup Save Button
        view.findViewById<View>(R.id.save_collection).setOnClickListener {
            validateAndSave()
        }
    }

    private fun setupAutoDateAndSession(view: View) {
        val dateText = view.findViewById<TextView>(R.id.txt_auto_date)
        val sessionText = view.findViewById<TextView>(R.id.txt_auto_session)

        val calendar = Calendar.getInstance()
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val currentDate = dateFormat.format(calendar.time)

        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val session = if (hour < 12) "Asubuhi (Morning)" else "Jioni (Evening)"

        dateText.text = "Today, $currentDate"
        sessionText.text = session
    }

    private fun setupSearch(view: View) {
        val searchInput = view.findViewById<TextInputEditText>(R.id.input_farmer_search)
        val recyclerSuggestions = view.findViewById<RecyclerView>(R.id.recycler_farmer_suggestions)

        recyclerSuggestions.layoutManager = LinearLayoutManager(requireContext())
        val adapter = FarmerSuggestionAdapter { farmer ->
            // When a farmer is clicked:
            selectedFarmer = farmer
            searchInput.setText(farmer.name)
            recyclerSuggestions.visibility = View.GONE
            Toast.makeText(requireContext(), "${farmer.name} selected", Toast.LENGTH_SHORT).show()
        }
        recyclerSuggestions.adapter = adapter

        searchInput.doAfterTextChanged { text ->
            val query = text.toString().trim()
            if (query.length > 1) {
                filteredFarmers = mockFarmers.filter {
                    it.name.contains(query, true) || it.cardNumber.contains(query, true)
                }
                if (filteredFarmers.isNotEmpty()) {
                    recyclerSuggestions.visibility = View.VISIBLE
                    adapter.submitList(filteredFarmers)
                } else {
                    recyclerSuggestions.visibility = View.GONE
                }
            } else {
                recyclerSuggestions.visibility = View.GONE
                selectedFarmer = null
            }
        }
    }

    private fun setupCalculation(view: View) {
        val litresInput = view.findViewById<TextInputEditText>(R.id.collection_litres)
        val amountText = view.findViewById<TextView>(R.id.txt_calculated_amount)

        litresInput.doAfterTextChanged { text ->
            val litresStr = text.toString()
            if (litresStr.isNotEmpty()) {
                try {
                    val litres = BigDecimal(litresStr)
                    val total = litres.multiply(pricePerLitre)
                    amountText.text = "Amount: TZS ${total.setScale(0, BigDecimal.ROUND_HALF_UP)}"
                } catch (e: NumberFormatException) {
                    amountText.text = "Amount: TZS 0"
                }
            } else {
                amountText.text = "Amount: TZS 0"
            }
        }
    }

    private fun validateAndSave() {
        val view = view ?: return
        val litresInput = view.findViewById<TextInputEditText>(R.id.collection_litres)

        if (selectedFarmer == null) {
            Toast.makeText(requireContext(), "Please search and select a farmer.", Toast.LENGTH_SHORT).show()
            return
        }

        val litres = litresInput.text.toString()
        if (litres.isEmpty() || BigDecimal(litres) <= BigDecimal.ZERO) {
            litresInput.error = "Enter valid litres"
            return
        }

        // TODO: Milestone 2 - Save this to the Room Database!
        Toast.makeText(requireContext(), "Saved ${litres}L for ${selectedFarmer?.name}", Toast.LENGTH_LONG).show()

        // Reset form for next entry
        view.findViewById<TextInputEditText>(R.id.input_farmer_search).text?.clear()
        litresInput.text?.clear()
        selectedFarmer = null
    }

    // --- Inner Data Classes & Adapters (For UI Only, will be moved to proper files later) ---

    data class Farmer(val id: Int, val name: String, val cardNumber: String, val phone: String)

    class FarmerSuggestionAdapter(
        private val onClick: (Farmer) -> Unit
    ) : RecyclerView.Adapter<FarmerSuggestionAdapter.ViewHolder>() {

        private var items = listOf<Farmer>()

        fun submitList(newItems: List<Farmer>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
            val view = android.view.LayoutInflater.from(parent.context).inflate(android.R.layout.simple_list_item_2, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val farmer = items[position]
            holder.text1.text = farmer.name
            holder.text2.text = "Card: ${farmer.cardNumber} | Phone: ${farmer.phone}"
            holder.itemView.setOnClickListener { onClick(farmer) }
        }

        override fun getItemCount() = items.size

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val text1: TextView = view.findViewById(android.R.id.text1)
            val text2: TextView = view.findViewById(android.R.id.text2)
        }
    }
}