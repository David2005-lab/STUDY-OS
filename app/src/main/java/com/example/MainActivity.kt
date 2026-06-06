package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.MainStudyOSApp
import com.example.ui.StudyViewModel

class MainActivity : ComponentActivity() {
  private val viewModel: StudyViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MainStudyOSApp(viewModel)
    }
  }
}
