package com.example.kbuilder

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.example.kbuilder.ui.MainScreen
import com.example.kbuilder.ui.theme.KbuilderTheme

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KbuilderTheme {
                MainScreen()
            }
        }
    }
}
