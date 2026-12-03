package com.example.kbuilder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.kbuilder.ui.HomeScreen
import com.example.kbuilder.ui.theme.KbuilderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KbuilderTheme {
                HomeScreen()
            }
        }
    }
}
