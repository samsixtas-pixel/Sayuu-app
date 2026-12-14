package tz.sayuu.app.ui.secondary

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.ui.common.UiHelpers

class ErrorStateFragment : Fragment(R.layout.fragment_error_state) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.error_state_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        arguments?.getString("message")?.let {
            view.findViewById<TextView>(R.id.txt_error_state_message).text = it
        }
        view.findViewById<View>(R.id.btn_error_retry).setOnClickListener {
            findNavController().navigateUp()
        }
    }
}
