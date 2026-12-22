package com.example.hoicainay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.hoicainay.navigation.HoiCaiNayNavHost
import com.example.hoicainay.ui.theme.HoiCaiNayTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HoiCaiNayTheme {
                HoiCaiNayNavHost()
            }
        }
    }
}