package tz.sayuu.app.ui.auth

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.UiHelpers

class AccountApprovalFragment : Fragment(R.layout.fragment_account_approval) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.approval_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val session = SessionManager(requireContext())
        val statusView = view.findViewById<TextView>(R.id.txt_approval_status)
        if (session.isSetupCompleted) {
            statusView.setText(R.string.approval_status_active)
        } else {
            statusView.setText(R.string.approval_status_pending)
        }

        view.findViewById<View>(R.id.btn_continue_dashboard).setOnClickListener {
            if (session.isSetupCompleted) {
                findNavController().navigate(R.id.action_approval_to_home)
            } else {
                findNavController().navigateUp()
            }
        }
    }
}
