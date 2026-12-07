package com.example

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
    setContent {
      PayChimeTheme {
        PayChimeApp(viewModel = viewModel)
      }
    }
  }

  override fun onStart() {
    super.onStart()
    viewModel.onAppStarted()
  }

  override fun onStop() {
    viewModel.onAppStopped()
    super.onStop()
  }
}
