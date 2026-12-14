package tz.sayuu.app.ui.secondary

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.textfield.TextInputEditText
import tz.sayuu.app.R
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.UiHelpers

class ContactSupportFragment : Fragment(R.layout.fragment_contact_support) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.contact_support_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val input = view.findViewById<TextInputEditText>(R.id.input_support_message)
        view.findViewById<View>(R.id.btn_support_submit).setOnClickListener {
            val msg = input.text?.toString()?.trim().orEmpty()
            if (msg.isEmpty()) {
                input.error = getString(R.string.required_field)
                return@setOnClickListener
            }
            val session = SessionManager(requireContext())
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Sayuu Support (${session.businessName})")
                putExtra(Intent.EXTRA_TEXT, "Collector: ${session.userName} (${session.userPhone})\n\n$msg")
            }
            startActivity(Intent.createChooser(intent, getString(R.string.share)))
            findNavController().navigateUp()
        }
    }
}
