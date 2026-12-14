package tz.sayuu.app.ui.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.ImageButton
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import tz.sayuu.app.R
import java.math.BigDecimal
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object UiHelpers {
    fun formatLitres(ml: Long): String =
        BigDecimal.valueOf(ml, 3).stripTrailingZeros().toPlainString()

    fun formatCurrencyTsh(context: Context, amount: Long): String {
        val formatted = NumberFormat.getIntegerInstance(Locale.US).format(amount)
        return context.getString(R.string.currency_tsh, formatted)
    }

    fun greetingResId(): Int {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 12 -> R.string.greeting_morning
            hour < 17 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
    }

    fun syncStatusLabel(context: Context, status: String): String = when (status) {
        "SYNCED" -> context.getString(R.string.sync_synced)
        "SYNCING" -> context.getString(R.string.sync_syncing)
        "FAILED" -> context.getString(R.string.sync_failed)
        else -> context.getString(R.string.sync_pending)
    }

    fun bindBackButton(fragment: Fragment, button: ImageButton?) {
        button?.setOnClickListener { fragment.findNavController().navigateUp() }
    }
}
