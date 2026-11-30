package org.linphone.ui.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.linphone.LinphoneApplication.Companion.coreContext
import org.linphone.R
import org.linphone.core.Core
import org.linphone.core.CoreListenerStub
import org.linphone.core.tools.Log
import org.linphone.ui.call.view.RoundCornersTextureView

class QrImportActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "[QrImport]"
        const val EXTRA_RAW = "raw"
    }

    private lateinit var preview: RoundCornersTextureView
    private var handled = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) enableScanner() else finish()
    }

    private val coreListener = object : CoreListenerStub() {
        override fun onQrcodeFound(core: Core, result: String?) {
            if (handled || result.isNullOrEmpty()) return
            handled = true
            Log.i("$TAG QR found: [$result]")
            runOnUiThread {
                setResult(RESULT_OK, Intent().putExtra(EXTRA_RAW, result))
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.qr_import_activity)
        preview = findViewById(R.id.qr_preview)
        findViewById<View>(R.id.qr_back).setOnClickListener { finish() }

        coreContext.postOnCoreThread { core -> core.addListener(coreListener) }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            enableScanner()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onResume() {
        super.onResume()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            enableScanner()
        }
    }

    override fun onPause() {
        coreContext.postOnCoreThread { core ->
            core.nativePreviewWindowId = null
            core.isVideoPreviewEnabled = false
            core.isQrcodeVideoPreviewEnabled = false
        }
        super.onPause()
    }

    override fun onDestroy() {
        coreContext.postOnCoreThread { core -> core.removeListener(coreListener) }
        super.onDestroy()
    }

    private fun enableScanner() {
        coreContext.postOnCoreThread { core ->
            core.nativePreviewWindowId = preview
            core.isVideoPreviewEnabled = true
            core.isQrcodeVideoPreviewEnabled = true
        }
    }
}
