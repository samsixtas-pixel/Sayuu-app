package tz.sayuu.app.ui.secondary

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.ui.common.UiHelpers

class HelpCentreFragment : Fragment(R.layout.fragment_help_centre) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.help_centre_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        bindFaqToggle(view.findViewById(R.id.card_faq_1), view.findViewById(R.id.txt_faq_1_a))
        bindFaqToggle(view.findViewById(R.id.card_faq_2), view.findViewById(R.id.txt_faq_2_a))
        bindFaqToggle(view.findViewById(R.id.card_faq_3), view.findViewById(R.id.txt_faq_3_a))

        view.findViewById<View>(R.id.btn_help_contact_support).setOnClickListener {
            findNavController().navigate(R.id.action_helpCentre_to_contactSupport)
        }
    }

    private fun bindFaqToggle(card: View, answer: View) {
        card.setOnClickListener {
            answer.visibility = if (answer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
    }
}
