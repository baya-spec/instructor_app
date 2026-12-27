package com.example.du_attendace_system

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.navigation.compose.rememberNavController
import com.example.du_attendace_system.ui.navigation.AppNavGraph
import com.example.du_attendace_system.ui.theme.Du_Attendace_systemTheme

class MainActivity : ComponentActivity() {
    private val themePreferences by lazy {
        getSharedPreferences("app_settings", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemDarkTheme = isSystemInDarkTheme()
            val darkTheme = remember {
                mutableStateOf(
                    themePreferences.getBoolean(KEY_DARK_THEME, systemDarkTheme)
                )
            }

            Du_Attendace_systemTheme(darkTheme = darkTheme.value) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    AppNavGraph(
                        navController = navController,
                        darkTheme = darkTheme.value,
                        onDarkThemeChange = { enabled ->
                            darkTheme.value = enabled
                            themePreferences.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
                        }
                    )
                }
            }
        }
    }

    private companion object {
        const val KEY_DARK_THEME = "dark_theme"
    }
}
