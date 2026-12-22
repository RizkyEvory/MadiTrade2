package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maditrade.app.MadiApp
import com.maditrade.app.ui.MadiTradeApp
import com.maditrade.app.ui.MadiViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MadiApp).container
        setContent {
            val vm: MadiViewModel = viewModel(factory = MadiViewModel.Factory(container.repository))
            MadiTradeApp(viewModel = vm)
        }
    }
}
