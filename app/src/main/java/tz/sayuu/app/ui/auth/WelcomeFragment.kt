package tz.sayuu.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.ui.common.FriesianBackgroundView
import tz.sayuu.app.ui.common.UiAnimations

class WelcomeFragment : Fragment(R.layout.fragment_welcome) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<FriesianBackgroundView>(R.id.friesian_bg_welcome).intensity =
            FriesianBackgroundView.Intensity.PROMINENT

        val startBtn = view.findViewById<View>(R.id.btn_get_started)
        val loginBtn = view.findViewById<View>(R.id.btn_go_login)
        UiAnimations.attachPressFeedback(startBtn)
        UiAnimations.attachPressFeedback(loginBtn)

        startBtn.setOnClickListener {
            findNavController().navigate(R.id.action_welcome_to_register)
        }
        loginBtn.setOnClickListener {
            findNavController().navigate(R.id.action_welcome_to_login)
        }
    }
}
