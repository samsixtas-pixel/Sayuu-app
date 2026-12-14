package tz.sayuu.app.ui.auth

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.ui.common.UiHelpers

class LoginFragment : Fragment(R.layout.fragment_login) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.login)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<View>(R.id.btn_go_register).setOnClickListener {
            findNavController().navigate(R.id.action_login_to_register)
        }
        view.findViewById<View>(R.id.btn_back_welcome).setOnClickListener {
            findNavController().navigateUp()
        }
    }
}
