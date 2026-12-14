package tz.sayuu.app.ui.auth

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.ui.common.UiHelpers

class OtpVerificationFragment : Fragment(R.layout.fragment_otp_verification) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.otp_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<TextView>(R.id.txt_otp_subtitle).setText(R.string.server_auth_unavailable_body)
        view.findViewById<View>(R.id.btn_verify_otp).setOnClickListener {
            findNavController().navigateUp()
        }
    }
}
