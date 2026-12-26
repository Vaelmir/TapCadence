package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.TapCadenceRoot
import com.example.ui.TapViewModel
import com.example.ui.theme.TapCadenceTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val app = application as TapCadenceApp
    setContent {
      TapCadenceTheme {
        val viewModel: TapViewModel = viewModel(
          factory = TapViewModel.Factory(app.repository, app.updateManager),
        )
        TapCadenceRoot(viewModel = viewModel)
      }
    }
  }
}
