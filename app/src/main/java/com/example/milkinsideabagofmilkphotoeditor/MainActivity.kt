package com.example.milkinsideabagofmilkphotoeditor

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.milkinsideabagofmilkphotoeditor.ui.navigation.AppNavHost
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always dark UI: light status/navigation icons on transparent bars.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            MilkTheme {
                AppNavHost()
            }
        }
    }
}
