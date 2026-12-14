package tz.sayuu.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.FriesianBackgroundView
import tz.sayuu.app.ui.common.UiAnimations

class SplashFragment : Fragment(R.layout.fragment_splash) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<FriesianBackgroundView>(R.id.friesian_bg_splash).intensity =
            FriesianBackgroundView.Intensity.PROMINENT

        UiAnimations.animateSplash(
            logo = view.findViewById(R.id.splash_logo_container),
            wordmark = view.findViewById(R.id.splash_wordmark),
            subtitle = view.findViewById(R.id.splash_subtitle)
        )

        view.postDelayed({
            if (!isAdded) return@postDelayed
            val session = SessionManager(requireContext())
            val destination = if (session.isSetupCompleted) {
                R.id.action_splash_to_home
            } else {
                R.id.action_splash_to_welcome
            }
            findNavController().navigate(destination)
        }, 450L)
    }
}
