package org.linphone.ui.onboarding

import android.Manifest
import android.content.Intent
import android.os.Bundle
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
import org.linphone.core.Factory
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

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        showAccountPage()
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

        findViewById<Button>(R.id.welcome_start).setOnClickListener { showPage(1) }
        findViewById<View>(R.id.welcome_later).setOnClickListener { finish() }

        findViewById<Button>(R.id.permissions_continue).setOnClickListener { requestPermissions() }
        findViewById<View>(R.id.permissions_skip).setOnClickListener { showAccountPage() }

        findViewById<Button>(R.id.account_save).setOnClickListener { saveAccount() }
        findViewById<View>(R.id.account_skip).setOnClickListener { finish() }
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
                core.addAccount(account)
                core.defaultAccount = account
                core.refreshRegisters()

                coreContext.postOnMainThread {
                    startActivity(
                        Intent(this, MainActivity::class.java).addFlags(
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    )
                    finish()
                }
            } catch (e: Exception) {
                Log.e("$TAG Failed to create account: $e")
                coreContext.postOnMainThread { showError(e.message ?: "创建账号失败") }
            }
        }
    }

    private fun showError(message: String) {
        runOnUiThread {
            error.text = message
            error.visibility = View.VISIBLE
        }
    }
}
