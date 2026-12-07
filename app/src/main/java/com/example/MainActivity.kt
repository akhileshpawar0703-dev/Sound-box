package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.example.ui.PayChimeApp
import com.example.ui.PayChimeViewModel
import com.example.ui.theme.PayChimeTheme

// FragmentActivity (a ComponentActivity underneath) is what the fingerprint / PIN prompt needs.
class MainActivity : FragmentActivity() {

  private val viewModel: PayChimeViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    // A saved instance means the screen was only rotated or recreated, not opened from a shortcut.
    if (savedInstanceState == null) openRequestedScreen(intent)
    setContent {
      PayChimeTheme {
        PayChimeApp(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    openRequestedScreen(intent)
  }

  private fun openRequestedScreen(intent: Intent?) {
    intent?.getStringExtra(EXTRA_ROUTE)?.let { viewModel.requestRoute(it) }
    intent?.removeExtra(EXTRA_ROUTE)
  }

  override fun onStart() {
    super.onStart()
    viewModel.onAppStarted()
  }

  override fun onStop() {
    viewModel.onAppStopped()
    super.onStop()
  }

  companion object {
    /** Set by the home-screen widget to open PayChime on a particular screen. */
    const val EXTRA_ROUTE = "com.example.EXTRA_ROUTE"
    const val ROUTE_QR = "qr_pay"
    const val ROUTE_UDHAR = "udhar"
  }
}
