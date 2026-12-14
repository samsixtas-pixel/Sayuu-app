package tz.sayuu.app.ui.customers

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.textfield.TextInputEditText
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class EditFarmerFragment : Fragment(R.layout.fragment_edit_farmer) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var farmerId = 0L
    private var existingGender = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.edit_farmer_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        farmerId = arguments?.getLong("farmerId") ?: 0L
        val name = view.findViewById<TextInputEditText>(R.id.input_edit_farmer_name)
        val phone = view.findViewById<TextInputEditText>(R.id.input_edit_farmer_phone)
        val altPhone = view.findViewById<TextInputEditText>(R.id.input_edit_farmer_alt_phone)
        val village = view.findViewById<TextInputEditText>(R.id.input_edit_farmer_village)
        val ward = view.findViewById<TextInputEditText>(R.id.input_edit_farmer_ward)
        val district = view.findViewById<TextInputEditText>(R.id.input_edit_farmer_district)
        val point = view.findViewById<TextInputEditText>(R.id.input_edit_farmer_point)
        val notes = view.findViewById<TextInputEditText>(R.id.input_edit_farmer_notes)

        val ctx = requireContext().applicationContext
        worker.execute {
            val f = CollectionStore(ctx).use { it.customerById(farmerId) }
            main.post {
                if (!isAdded || f == null) return@post
                existingGender = f.gender
                name.setText(f.name)
                phone.setText(f.phone)
                altPhone.setText(f.altPhone)
                village.setText(f.village)
                ward.setText(f.ward)
                district.setText(f.district)
                point.setText(f.collectionPoint)
                notes.setText(f.notes)
            }
        }

        view.findViewById<View>(R.id.btn_cancel_edit_farmer).setOnClickListener {
            findNavController().navigateUp()
        }
        view.findViewById<View>(R.id.btn_save_edit_farmer).setOnClickListener {
            val n = name.text?.toString()?.trim().orEmpty()
            if (n.isEmpty()) {
                name.error = getString(R.string.required_field)
                return@setOnClickListener
            }
            worker.execute {
                CollectionStore(ctx).use {
                    it.updateCustomer(
                        id = farmerId,
                        name = n,
                        phone = phone.text?.toString().orEmpty(),
                        altPhone = altPhone.text?.toString().orEmpty(),
                        gender = existingGender,
                        village = village.text?.toString().orEmpty(),
                        ward = ward.text?.toString().orEmpty(),
                        district = district.text?.toString().orEmpty(),
                        collectionPoint = point.text?.toString().orEmpty(),
                        notes = notes.text?.toString().orEmpty()
                    )
                }
                main.post { if (isAdded) findNavController().navigateUp() }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
