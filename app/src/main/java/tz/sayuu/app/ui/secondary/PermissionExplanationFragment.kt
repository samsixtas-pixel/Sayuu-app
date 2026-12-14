package tz.sayuu.app.ui.secondary

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import tz.sayuu.app.R
import tz.sayuu.app.ui.common.UiHelpers

class PermissionExplanationFragment : Fragment(R.layout.fragment_permission_explanation) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.permission_explanation_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<TextView>(R.id.txt_permission_body).text =
            "• Camera: Used to attach optional delivery evidence photos.\n\n" +
                "• Location (GPS): Used to tag collection coordinates for field verification.\n\n" +
                "• Notifications: Used to alert collectors about pending uploads and sync completion.\n\n" +
                "All core collection features continue to work even if optional permissions are declined."

        view.findViewById<View>(R.id.btn_open_app_settings).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", requireContext().packageName, null)
                }
            )
        }
    }
}
