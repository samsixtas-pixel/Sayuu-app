package tz.sayuu.app.ui.secondary

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import tz.sayuu.app.R
import tz.sayuu.app.ui.common.UiHelpers

class OfflineInfoFragment : Fragment(R.layout.fragment_offline_info) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.offline_info_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        view.findViewById<TextView>(R.id.txt_offline_info_body).text =
            "Available Without Internet:\n" +
                "• View Dashboard statistics and charts\n" +
                "• Search and register farmers\n" +
                "• Record morning and evening milk deliveries\n" +
                "• View historical collections and receipts\n" +
                "• Generate daily, weekly, and monthly local reports\n\n" +
                "Requires Internet:\n" +
                "• Uploading pending collections to the cooperative server"
    }
}
