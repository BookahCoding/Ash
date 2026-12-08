package com.bookah.ash

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bookah.ash.ui.AshScreen
import com.bookah.ash.ui.AshTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val paper = Color.parseColor("#F3F1EC")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(paper, paper),
            navigationBarStyle = SystemBarStyle.light(paper, paper),
        )
        super.onCreate(savedInstanceState)
        setContent {
            AshTheme {
                AshScreen()
            }
        }
    }
}
