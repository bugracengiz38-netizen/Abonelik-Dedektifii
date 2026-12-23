package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.AbonelikNavHost
import com.example.ui.state.InvoiceScanViewModel
import com.example.ui.state.SubscriptionViewModel
import com.example.ui.theme.AbonelikDedektifiTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
    )

    val container = (application as AbonelikApplication).container

    setContent {
      AbonelikDedektifiTheme {
        val viewModel: SubscriptionViewModel = viewModel(
          factory = SubscriptionViewModel.Factory(
            repository = container.repository,
            reminderPreferences = container.reminderPreferences,
          )
        )
        val scanViewModel: InvoiceScanViewModel = viewModel(
          factory = InvoiceScanViewModel.Factory(
            repository = container.repository,
          )
        )
        AbonelikNavHost(
          viewModel = viewModel,
          scanViewModel = scanViewModel,
        )
      }
    }
  }
}
