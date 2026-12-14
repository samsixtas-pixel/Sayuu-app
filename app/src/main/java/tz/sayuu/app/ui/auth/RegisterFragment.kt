package tz.sayuu.app.ui.auth

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.textfield.TextInputEditText
import tz.sayuu.app.R
import tz.sayuu.app.data.CollectionStore
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.UiHelpers
import java.util.concurrent.Executors

class RegisterFragment : Fragment(R.layout.fragment_register) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val header = view.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.header_title).setText(R.string.register_title)
        UiHelpers.bindBackButton(this, header.findViewById(R.id.btn_back))

        val session = SessionManager(requireContext())
        val nameInput = view.findViewById<TextInputEditText>(R.id.input_reg_name)
        val phoneInput = view.findViewById<TextInputEditText>(R.id.input_reg_phone)
        val bizInput = view.findViewById<TextInputEditText>(R.id.input_reg_business)
        val centreInput = view.findViewById<TextInputEditText>(R.id.input_reg_centre)
        val addrInput = view.findViewById<TextInputEditText>(R.id.input_reg_address)
        val priceInput = view.findViewById<TextInputEditText>(R.id.input_reg_price)
        val emailInput = view.findViewById<TextInputEditText>(R.id.input_reg_email)
        val errorText = view.findViewById<TextView>(R.id.txt_reg_error)

        if (session.userName.isNotBlank()) nameInput.setText(session.userName)
        if (session.userPhone.isNotBlank()) phoneInput.setText(session.userPhone)
        bizInput.setText(session.businessName)
        centreInput.setText(session.centreName)
        addrInput.setText(session.businessAddress)
        priceInput.setText(session.defaultPriceTsh.toString())
        if (session.userEmail.isNotBlank()) emailInput.setText(session.userEmail)

        val submitBtn = view.findViewById<View>(R.id.btn_register_submit)
        submitBtn.setOnClickListener {
            val name = nameInput.text?.toString()?.trim().orEmpty()
            val phone = phoneInput.text?.toString()?.trim().orEmpty()
            val biz = bizInput.text?.toString()?.trim().orEmpty()
            val centre = centreInput.text?.toString()?.trim().orEmpty()
            val address = addrInput.text?.toString()?.trim().orEmpty()
            val email = emailInput.text?.toString()?.trim().orEmpty()
            val price = priceInput.text?.toString()?.trim()?.toLongOrNull()

            when {
                name.isEmpty() || phone.length < 7 || biz.isEmpty() || centre.isEmpty() -> {
                    errorText.setText(R.string.required_field)
                    errorText.visibility = View.VISIBLE
                    tz.sayuu.app.ui.common.UiAnimations.shakeError(errorText)
                }
                price == null || price < 0L -> {
                    errorText.setText(R.string.invalid_price)
                    errorText.visibility = View.VISIBLE
                    tz.sayuu.app.ui.common.UiAnimations.shakeError(errorText)
                }
                else -> {
                    errorText.visibility = View.GONE
                    submitBtn.isEnabled = false
                    session.userName = name
                    session.userPhone = phone
                    session.userEmail = email
                    session.businessName = biz
                    session.centreName = centre
                    session.businessAddress = address
                    session.cardHeading = biz
                    session.cardPhone = phone
                    session.defaultPriceTsh = price
                    session.isSetupCompleted = true

                    val ctx = requireContext().applicationContext
                    val ym = CollectionStore.currentYearMonth()
                    worker.execute {
                        runCatching {
                            CollectionStore(ctx).use { store ->
                                if (!store.monthlyPriceInfo(ym, price).hasExplicitPrice) {
                                    store.updateMonthlyPrice(ym, price, price, name, "Initial workspace setup")
                                }
                            }
                        }
                        main.post {
                            if (!isAdded) return@post
                            submitBtn.isEnabled = true
                            findNavController().navigate(R.id.action_register_to_home)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
