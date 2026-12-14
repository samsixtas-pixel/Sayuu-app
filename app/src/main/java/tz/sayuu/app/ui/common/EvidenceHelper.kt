package tz.sayuu.app.ui.common

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

object EvidenceHelper {
    fun createEvidenceImageUri(context: Context, prefix: String): Pair<File, Uri> {
        val dir = File(context.filesDir, "evidence")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    @SuppressLint("MissingPermission")
    fun readBestLastKnownLocation(context: Context): Pair<String, String>? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        var best: Location? = null
        for (p in providers) {
            if (runCatching { lm.isProviderEnabled(p) }.getOrDefault(false)) {
                val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull()
                if (loc != null && (best == null || loc.accuracy < best.accuracy)) {
                    best = loc
                }
            }
        }
        return best?.let {
            String.format(Locale.US, "%.5f", it.latitude) to String.format(Locale.US, "%.5f", it.longitude)
        }
    }
}
