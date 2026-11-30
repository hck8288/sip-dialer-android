package org.linphone.ui.onboarding

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.linphone.LinphoneApplication.Companion.coreContext
import org.linphone.R
import org.linphone.core.Account
import org.linphone.core.Core
import org.linphone.core.CoreListenerStub
import org.linphone.core.Factory
import org.linphone.core.RegistrationState
import org.linphone.core.TransportType
import org.linphone.core.tools.Log
import org.linphone.ui.main.MainActivity

class OnboardingActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "[Onboarding]"
    }

    private lateinit var flipper: ViewFlipper
    private lateinit var username: EditText
    private lateinit var password: EditText
    private lateinit var server: EditText
    private lateinit var tls: CheckBox
    private lateinit var error: TextView
    private lateinit var status: TextView
    private lateinit var saveButton: Button
    private var createdAccount: Account? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var registrationSucceeded = false

    private val coreListener = object : CoreListenerStub() {
        override fun onAccountRegistrationStateChanged(
            core: Core,
            account: Account,
            state: RegistrationState?,
            message: String
        ) {
            runOnUiThread {
                when (state) {
                    RegistrationState.Ok -> {
                        registrationSucceeded = true
                        status.text = getString(R.string.onboarding_registered)
                        status.visibility = View.VISIBLE
                        saveButton.isEnabled = false
                        mainHandler.postDelayed({ goToMain() }, 900)
                    }
                    RegistrationState.Failed -> {
                        if (!registrationSucceeded) {
                            status.text = getString(R.string.onboarding_register_failed, message)
                            status.visibility = View.VISIBLE
                            saveButton.isEnabled = true
                            saveButton.text = getString(R.string.onboarding_retry)
                        }
                    }
                    RegistrationState.Progress -> {
                        if (!registrationSucceeded) {
                            status.text = getString(R.string.onboarding_registering)
                            status.visibility = View.VISIBLE
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        showAccountPage()
    }

    private val qrLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val raw = result.data?.getStringExtra(QrImportActivity.EXTRA_RAW)
            if (raw.isNullOrEmpty()) {
                Toast.makeText(this, R.string.onboarding_qr_invalid, Toast.LENGTH_SHORT).show()
            } else {
                applyQrConfig(raw)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.onboarding_activity)

        flipper = findViewById(R.id.flipper)
        username = findViewById(R.id.account_username)
        password = findViewById(R.id.account_password)
        server = findViewById(R.id.account_server)
        tls = findViewById(R.id.account_tls)
        error = findViewById(R.id.account_error)
        status = findViewById(R.id.account_status)
        saveButton = findViewById(R.id.account_save)

        coreContext.postOnCoreThread { core -> core.addListener(coreListener) }

        findViewById<Button>(R.id.welcome_start).setOnClickListener { showPage(1) }
        findViewById<View>(R.id.welcome_qr).setOnClickListener {
            qrLauncher.launch(Intent(this, QrImportActivity::class.java))
        }
        findViewById<View>(R.id.welcome_later).setOnClickListener { finish() }

        findViewById<Button>(R.id.permissions_continue).setOnClickListener { requestPermissions() }
        findViewById<View>(R.id.permissions_skip).setOnClickListener { showAccountPage() }

        findViewById<Button>(R.id.account_save).setOnClickListener { saveAccount() }
        findViewById<View>(R.id.account_skip).setOnClickListener { finish() }
    }

    private fun applyQrConfig(raw: String) {
        var user = ""
        var pass = ""
        var host = ""
        var port = -1
        var useTls = true

        try {
            val uri = Uri.parse(raw)
            if (uri.scheme.equals("sipdialer", ignoreCase = true)) {
                val userInfo = uri.userInfo.orEmpty()
                user = userInfo.substringBefore(":")
                pass = userInfo.substringAfter(":", "")
                host = uri.host.orEmpty()
                port = uri.port
                useTls = uri.getQueryParameter("tls") != "0"
            } else if (raw.trim().startsWith("{")) {
                val json = org.json.JSONObject(raw)
                user = json.optString("user")
                pass = json.optString("password")
                host = json.optString("host")
                port = json.optInt("port", -1)
                useTls = json.optBoolean("tls", true)
            }
        } catch (e: Exception) {
            Log.e("$TAG Failed to parse QR: $e")
        }

        if (user.isEmpty() || host.isEmpty()) {
            Toast.makeText(this, R.string.onboarding_qr_invalid, Toast.LENGTH_SHORT).show()
            return
        }

        username.setText(user)
        password.setText(pass)
        server.setText(if (port > 0) "$host:$port" else host)
        tls.isChecked = useTls
        status.text = getString(R.string.onboarding_qr_filled)
        status.visibility = View.VISIBLE
        showAccountPage()
    }

    private fun showPage(index: Int) {
        flipper.displayedChild = index
    }

    private fun requestPermissions() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissions.add(Manifest.permission.READ_CONTACTS)
        permissionsLauncher.launch(permissions.toTypedArray())
    }

    private fun showAccountPage() {
        showPage(2)
    }

    private fun saveAccount() {
        val userValue = username.text.toString().trim()
        val serverValue = server.text.toString().trim().removePrefix("sip:").removePrefix("sips:")

        if (userValue.isEmpty() || serverValue.isEmpty()) {
            showError(getString(R.string.onboarding_error_fill))
            return
        }

        val host = serverValue.substringBefore(":")
        if (host.isEmpty()) {
            showError(getString(R.string.onboarding_error_server))
            return
        }

        error.visibility = View.GONE
        status.text = getString(R.string.onboarding_registering)
        status.visibility = View.VISIBLE
        saveButton.isEnabled = false
        registrationSucceeded = false
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (!registrationSucceeded) {
                status.text = getString(R.string.onboarding_register_timeout)
                saveButton.isEnabled = true
                saveButton.text = getString(R.string.onboarding_retry)
            }
        }, 12_000)
        Log.i("$TAG Saving account [$userValue@$host] tls [${tls.isChecked}]")

        coreContext.postOnCoreThread { core ->
            try {
                val identity = Factory.instance().createAddress("sip:$userValue@$host")
                if (identity == null) {
                    coreContext.postOnMainThread { showError(getString(R.string.onboarding_error_server)) }
                    return@postOnCoreThread
                }

                val authInfo = Factory.instance().createAuthInfo(
                    userValue,
                    null,
                    password.text.toString(),
                    null,
                    null,
                    host
                )
                core.addAuthInfo(authInfo)

                val params = core.createAccountParams()
                params.identityAddress = identity
                val serverAddress = Factory.instance().createAddress(
                    if (serverValue.startsWith("sip:")) serverValue else "sip:$serverValue"
                )
                serverAddress?.transport = if (tls.isChecked) TransportType.Tls else TransportType.Udp
                params.serverAddress = serverAddress
                params.isRegisterEnabled = true

                val account = core.createAccount(params)
                createdAccount = account
                core.addAccount(account)
                core.defaultAccount = account
                core.refreshRegisters()
            } catch (e: Exception) {
                Log.e("$TAG Failed to create account: $e")
                coreContext.postOnMainThread { showError(e.message ?: "创建账号失败") }
            }
        }
    }

    private fun goToMain() {
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
        finish()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        coreContext.postOnCoreThread { core -> core.removeListener(coreListener) }
        super.onDestroy()
    }

    private fun showError(message: String) {
        runOnUiThread {
            error.text = message
            error.visibility = View.VISIBLE
        }
    }
}
