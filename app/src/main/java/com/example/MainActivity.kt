package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.NoteViewModel
import com.example.ui.screens.KeepNotesApp
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: NoteViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            
            val isDarkThemeState = remember {
                mutableStateOf(
                    when (themeMode) {
                        "DARK" -> true
                        "LIGHT" -> false
                        else -> systemDark
                    }
                )
            }

            LaunchedEffect(themeMode) {
                isDarkThemeState.value = when (themeMode) {
                    "DARK" -> true
                    "LIGHT" -> false
                    else -> systemDark
                }
            }

            MyApplicationTheme(darkTheme = isDarkThemeState.value, dynamicColor = false) {
                KeepNotesApp(
                    viewModel = viewModel,
                    isDarkThemeState = isDarkThemeState
                )
            }
        }
    }
}
