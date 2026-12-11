package com.richard.survival

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.richard.survival.ui.SurvivalApp
import com.richard.survival.ui.theme.SurvivalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#121518")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#161A1E"))
        )
        setContent {
            SurvivalTheme {
                SurvivalApp()
            }
        }
    }
}
