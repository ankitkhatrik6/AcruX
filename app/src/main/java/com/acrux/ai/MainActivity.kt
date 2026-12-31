package com.acrux.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acrux.ai.ui.navigation.AurenApp
import com.acrux.ai.ui.theme.AurenTheme
import com.acrux.ai.ui.viewmodel.AurenViewModel

class MainActivity : ComponentActivity() {

  private val viewModel: AurenViewModel by viewModels {
    AurenViewModel.Factory((application as AurenApplication).container)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val state by viewModel.state.collectAsStateWithLifecycle()
      AurenTheme(themePreference = state.settings.resolvedTheme()) {
        AurenApp(viewModel = viewModel)
      }
    }
  }
}
