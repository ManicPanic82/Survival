package com.manicpanic.survival

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.manicpanic.survival.ui.SurvivalApp
import com.manicpanic.survival.ui.theme.SurvivalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SurvivalTheme {
                SurvivalApp()
            }
        }
    }
}
