package tz.sayuu.app.ui.customers

import android.Manifest
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.ui.common.EvidenceHelper
import tz.sayuu.app.ui.common.UiHelpers
import java.io.File
import java.util.concurrent.Executors

class RegisterFarmerFragment : Fragment(R.layout.fragment_register_farmer) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var pendingPhotoFile: File? = null
    private var pendingPhotoUri: Uri? = null
    private var photoUri = ""
    private var gpsLat = ""
    private var gpsLng = ""

    private val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved && pendingPhotoUri != null) {
            photoUri = pendingPhotoUri.toString()
        } else {
            pendingPhotoFile?.delete()
        }
        pendingPhotoFile = null
        refreshEvidenceUi()
    }

    private val requestCameraPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera()
        else Toast.makeText(requireContext(), R.string.permission_denied_optional, Toast.LENGTH_SHORT).show()
    }

    private val requestLocationPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) captureLocation()
        else Toast.makeText(requireContext(), R.string.permission_denied_optional, Toast.LENGTH_SHORT).show()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.register_farmer_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        savedInstanceState?.let {
            photoUri = it.getString("photo_uri", "")
            gpsLat = it.getString("gps_lat", "")
            gpsLng = it.getString("gps_lng", "")
        }

        val name = view.findViewById<TextInputEditText>(R.id.input_farmer_name)
        val card = view.findViewById<TextInputEditText>(R.id.input_farmer_card)
        val phone = view.findViewById<TextInputEditText>(R.id.input_farmer_phone)
        val altPhone = view.findViewById<TextInputEditText>(R.id.input_farmer_alt_phone)
        val gender = view.findViewById<TextInputEditText>(R.id.input_farmer_gender)
        val village = view.findViewById<TextInputEditText>(R.id.input_farmer_village)
        val ward = view.findViewById<TextInputEditText>(R.id.input_farmer_ward)
        val district = view.findViewById<TextInputEditText>(R.id.input_farmer_district)
        val point = view.findViewById<TextInputEditText>(R.id.input_farmer_point)
        val notes = view.findViewById<TextInputEditText>(R.id.input_farmer_notes)

        view.findViewById<View>(R.id.btn_farmer_photo).setOnClickListener {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                launchCamera()
            } else {
                requestCameraPermLauncher.launch(Manifest.permission.CAMERA)
            }
        }
        view.findViewById<View>(R.id.btn_farmer_clear_photo).setOnClickListener {
            photoUri = ""
            refreshEvidenceUi()
        }
        view.findViewById<View>(R.id.btn_farmer_gps).setOnClickListener {
            val fine = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (fine || coarse) captureLocation()
            else requestLocationPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        refreshEvidenceUi()

        view.findViewById<View>(R.id.btn_clear_farmer).setOnClickListener {
            listOf(name, card, phone, altPhone, gender, village, ward, district, point, notes).forEach { it.text?.clear() }
            photoUri = ""; gpsLat = ""; gpsLng = ""
            refreshEvidenceUi()
        }
        view.findViewById<View>(R.id.btn_cancel_farmer).setOnClickListener {
            findNavController().navigateUp()
        }

        val saveBtn = view.findViewById<View>(R.id.btn_save_farmer)
        saveBtn.setOnClickListener {
            val fName = name.text?.toString()?.trim().orEmpty()
            val fCard = card.text?.toString()?.trim().orEmpty()
            val fPhone = phone.text?.toString()?.trim().orEmpty()
            val fVillage = village.text?.toString()?.trim().orEmpty()
            val fPoint = point.text?.toString()?.trim().orEmpty()

            if (fName.isEmpty()) { name.error = getString(R.string.required_field); return@setOnClickListener }
            if (fCard.isEmpty()) { card.error = getString(R.string.required_field); return@setOnClickListener }
            if (fPhone.length < 7) { phone.error = getString(R.string.invalid_phone); return@setOnClickListener }
            if (fVillage.isEmpty() && fPoint.isEmpty()) {
                village.error = getString(R.string.required_field)
                return@setOnClickListener
            }

            saveBtn.isEnabled = false
            val ctx = requireContext().applicationContext
            worker.execute {
                val res = runCatching {
                    CollectionStore(ctx).use {
                        it.addCustomer(
                            name = fName,
                            card = fCard,
                            phone = fPhone,
                            altPhone = altPhone.text?.toString().orEmpty(),
                            gender = gender.text?.toString().orEmpty(),
                            village = fVillage,
                            ward = ward.text?.toString().orEmpty(),
                            district = district.text?.toString().orEmpty(),
                            collectionPoint = fPoint,
                            photoUri = photoUri,
                            gpsLat = gpsLat,
                            gpsLng = gpsLng,
                            notes = notes.text?.toString().orEmpty()
                        )
                    }
                }
                main.post {
                    if (!isAdded) return@post
                    saveBtn.isEnabled = true
                    res.onSuccess { findNavController().navigateUp() }
                        .onFailure { err ->
                            if (err is SQLiteConstraintException) {
                                card.error = getString(R.string.card_exists)
                            } else {
                                MaterialAlertDialogBuilder(requireContext())
                                    .setMessage(R.string.storage_error)
                                    .setPositiveButton(android.R.string.ok, null)
                                    .show()
                            }
                        }
                }
            }
        }
    }

    private fun launchCamera() {
        val (file, uri) = EvidenceHelper.createEvidenceImageUri(requireContext(), "farmer")
        pendingPhotoFile = file
        pendingPhotoUri = uri
        runCatching { takePictureLauncher.launch(uri) }
            .onFailure {
                file.delete()
                Toast.makeText(requireContext(), R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
            }
    }

    private fun captureLocation() {
        val loc = EvidenceHelper.readBestLastKnownLocation(requireContext())
        if (loc != null) {
            gpsLat = loc.first
            gpsLng = loc.second
            refreshEvidenceUi()
        } else {
            Toast.makeText(requireContext(), R.string.gps_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshEvidenceUi() {
        val root = view ?: return
        val status = root.findViewById<TextView>(R.id.txt_farmer_evidence_status)
        val previewLayout = root.findViewById<View>(R.id.layout_farmer_photo_preview)
        val previewImage = root.findViewById<ImageView>(R.id.img_farmer_photo_preview)
        val photoBtn = root.findViewById<MaterialButton>(R.id.btn_farmer_photo)

        val photoSummary = if (photoUri.isNotBlank()) getString(R.string.photo_attached) else getString(R.string.photo_none)
        val gpsSummary = if (gpsLat.isNotBlank()) getString(R.string.gps_captured, gpsLat, gpsLng) else getString(R.string.gps_not_captured)
        status.text = "$photoSummary · $gpsSummary"

        if (photoUri.isNotBlank()) {
            previewLayout.visibility = View.VISIBLE
            previewImage.setImageURI(Uri.parse(photoUri))
            photoBtn.setText(R.string.retake_photo)
        } else {
            previewLayout.visibility = View.GONE
            previewImage.setImageDrawable(null)
            photoBtn.setText(R.string.capture_photo)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("photo_uri", photoUri)
        outState.putString("gps_lat", gpsLat)
        outState.putString("gps_lng", gpsLng)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
