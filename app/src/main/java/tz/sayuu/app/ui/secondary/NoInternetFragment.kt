package tz.sayuu.app.ui.secondary

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.ui.common.UiHelpers

class NoInternetFragment : Fragment(R.layout.fragment_no_internet) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.no_internet_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<View>(R.id.btn_no_internet_continue).setOnClickListener {
            findNavController().navigateUp()
        }
    }
}
