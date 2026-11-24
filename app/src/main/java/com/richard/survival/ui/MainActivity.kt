package com.richard.survival.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.richard.survival.ui.screens.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Phase 4: navigate to ChecklistsScreen / ChatScreen via a tab row.
            MaterialTheme { HomeScreen() }
        }
    }
}
