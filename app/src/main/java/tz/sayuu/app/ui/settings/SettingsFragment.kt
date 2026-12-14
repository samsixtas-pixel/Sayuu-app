package tz.sayuu.app.ui.settings

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.DocumentExporter
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class SettingsFragment : Fragment(R.layout.fragment_settings) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val session = SessionManager(requireContext())

        view.findViewById<View>(R.id.btn_settings_edit_profile).setOnClickListener {
            showEditProfileDialog(session)
        }
        view.findViewById<View>(R.id.btn_settings_change_password).setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_resetPassword)
        }
        view.findViewById<View>(R.id.btn_settings_logout).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.lock_reset_setup)
                .setMessage(R.string.lock_reset_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm) { _, _ ->
                    session.clearLocalSetup()
                    findNavController().navigate(R.id.action_settings_to_welcome)
                }
                .show()
        }

        view.findViewById<View>(R.id.btn_settings_edit_business).setOnClickListener {
            showEditBusinessDialog(session)
        }

        view.findViewById<View>(R.id.btn_settings_sync_now).setOnClickListener {
            exportCsvBackup()
        }
        view.findViewById<View>(R.id.btn_settings_sync_centre).setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_syncCentre)
        }

        view.findViewById<View>(R.id.btn_lang_en).setOnClickListener {
            session.languageCode = "en"
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
        }
        view.findViewById<View>(R.id.btn_lang_sw).setOnClickListener {
            session.languageCode = "sw"
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("sw"))
        }

        view.findViewById<View>(R.id.btn_theme_light).setOnClickListener {
            session.themeMode = AppCompatDelegate.MODE_NIGHT_NO
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
        view.findViewById<View>(R.id.btn_theme_dark).setOnClickListener {
            session.themeMode = AppCompatDelegate.MODE_NIGHT_YES
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }
        view.findViewById<View>(R.id.btn_theme_system).setOnClickListener {
            session.themeMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }

        view.findViewById<MaterialSwitch>(R.id.switch_notifications).apply {
            isChecked = session.notificationsEnabled
            setOnCheckedChangeListener { _, isChecked -> session.notificationsEnabled = isChecked }
        }

        view.findViewById<TextView>(R.id.txt_settings_device_info).text =
            "Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}) · Auto-lock target: ${session.autoLockMinutes} min"

        view.findViewById<View>(R.id.btn_settings_export).setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_reportExport)
        }
        view.findViewById<View>(R.id.btn_settings_clear_cache).setOnClickListener {
            requireContext().cacheDir.deleteRecursively()
            Toast.makeText(requireContext(), R.string.clear_cache_done, Toast.LENGTH_SHORT).show()
        }
        view.findViewById<View>(R.id.btn_settings_help).setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_helpCentre)
        }

        refreshDynamicInfo()
    }

    override fun onResume() {
        super.onResume()
        refreshDynamicInfo()
    }

    private fun exportCsvBackup() {
        val appCtx = requireContext().applicationContext
        worker.execute {
            val res = runCatching {
                val entries = CollectionStore(appCtx).use { it.collectionsFiltered() }
                val file = DocumentExporter.exportCollectionsCsv(appCtx, entries)
                CollectionStore(appCtx).use {
                    it.recordBackupEvent("LOCAL_CSV", "SUCCESS", entries.size, file.length(), file.name)
                }
                SessionManager(appCtx).lastBackupDisplay = UiHelpers.formatTimestamp(System.currentTimeMillis())
                DocumentExporter.uriForFile(appCtx, file)
            }
            main.post {
                if (!isAdded) return@post
                res.onSuccess { uri ->
                    refreshDynamicInfo()
                    Toast.makeText(requireContext(), R.string.export_csv_done, Toast.LENGTH_SHORT).show()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, getString(R.string.export_local_backup))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, getString(R.string.share)))
                }.onFailure {
                    Toast.makeText(requireContext(), R.string.storage_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun refreshDynamicInfo() {
        val root = view ?: return
        val session = SessionManager(requireContext())
        val initials = session.userName.trim().split(" ").filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifEmpty { "S" }
        root.findViewById<TextView>(R.id.txt_settings_initials)?.text = initials
        root.findViewById<TextView>(R.id.txt_settings_account_info).text =
            "${session.userName}\n${session.userPhone}${if (session.userEmail.isNotBlank()) " · ${session.userEmail}" else ""}"
        root.findViewById<TextView>(R.id.txt_settings_business_info).text =
            "${session.businessName}\nCentre: ${session.centreName}\n" +
                "Address: ${session.businessAddress.ifBlank { "—" }}\n" +
                "Card Heading: ${session.cardHeading} · Card Phone: ${session.cardPhone.ifBlank { "—" }}\n" +
                "Default Monthly Price: ${UiHelpers.formatCurrencyTsh(requireContext(), session.defaultPriceTsh)}/L"

        val ctx = requireContext().applicationContext
        val online = UiHelpers.isOnline(ctx)
        worker.execute {
            val (stats, totalCount) = CollectionStore(ctx).use { it.dashboardStats() to it.totalCollectionsCount() }
            val dbSizeKb = ctx.getDatabasePath("sayuu.db").length() / 1024L
            main.post {
                val r = view ?: return@post
                val lastBackup = session.lastBackupDisplay.ifBlank { getString(R.string.never_synced) }
                r.findViewById<TextView>(R.id.txt_settings_sync_info).text =
                    "Connectivity: ${getString(if (online) R.string.online_status else R.string.offline_status)}\n" +
                        "${getString(R.string.backup_not_connected_badge)}\n" +
                        "${getString(R.string.last_sync_label, lastBackup)}"
                r.findViewById<TextView>(R.id.txt_settings_storage_info).text =
                    "Stored Collections: $totalCount\nRegistered Farmers: ${stats.totalFarmersCount}\nLocal Database Size: ${dbSizeKb} KB"
            }
        }
    }

    private fun showEditProfileDialog(session: SessionManager) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val nameEdit = EditText(requireContext()).apply { setText(session.userName); hint = getString(R.string.full_name) }
        val phoneEdit = EditText(requireContext()).apply { setText(session.userPhone); hint = getString(R.string.phone_number) }
        val emailEdit = EditText(requireContext()).apply { setText(session.userEmail); hint = getString(R.string.email_optional) }
        container.addView(nameEdit); container.addView(phoneEdit); container.addView(emailEdit)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.edit_profile)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                if (nameEdit.text.isNotBlank()) session.userName = nameEdit.text.toString()
                if (phoneEdit.text.isNotBlank()) session.userPhone = phoneEdit.text.toString()
                session.userEmail = emailEdit.text.toString()
                refreshDynamicInfo()
            }
            .show()
    }

    private fun showEditBusinessDialog(session: SessionManager) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val bizEdit = EditText(requireContext()).apply { setText(session.businessName); hint = getString(R.string.business_name_label) }
        val centreEdit = EditText(requireContext()).apply { setText(session.centreName); hint = getString(R.string.centre_name_label) }
        val addrEdit = EditText(requireContext()).apply { setText(session.businessAddress); hint = getString(R.string.business_address_label) }
        val cardHeadingEdit = EditText(requireContext()).apply { setText(session.cardHeading); hint = getString(R.string.card_heading_label) }
        val cardPhoneEdit = EditText(requireContext()).apply { setText(session.cardPhone); hint = getString(R.string.card_phone_label) }
        val priceEdit = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(session.defaultPriceTsh.toString())
            hint = getString(R.string.initial_price_label)
        }
        container.addView(bizEdit)
        container.addView(centreEdit)
        container.addView(addrEdit)
        container.addView(cardHeadingEdit)
        container.addView(cardPhoneEdit)
        container.addView(priceEdit)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.edit_business)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                if (bizEdit.text.isNotBlank()) session.businessName = bizEdit.text.toString()
                if (centreEdit.text.isNotBlank()) session.centreName = centreEdit.text.toString()
                session.businessAddress = addrEdit.text.toString()
                if (cardHeadingEdit.text.isNotBlank()) session.cardHeading = cardHeadingEdit.text.toString()
                session.cardPhone = cardPhoneEdit.text.toString()
                priceEdit.text.toString().toLongOrNull()?.let { if (it >= 0L) session.defaultPriceTsh = it }
                refreshDynamicInfo()
            }
            .show()
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
