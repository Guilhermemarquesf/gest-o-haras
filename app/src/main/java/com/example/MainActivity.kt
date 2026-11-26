package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.example.ai.configureAppCheck
import com.example.ui.AppContent
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.theme.EquiGestaoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required before any UI, ViewModel, or Firebase operations for Firebase AI Logic
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val prefs = getSharedPreferences("equigestao_prefs", Context.MODE_PRIVATE)
        setContent {
            var isDarkMode by remember {
                mutableStateOf(prefs.getBoolean("dark_mode_black_gold", true))
            }
            var appLanguage by remember {
                mutableStateOf(AppLanguage.fromCode(prefs.getString("app_language", AppLanguage.PT.code)))
            }
            CompositionLocalProvider(
                LocalAppLanguage provides appLanguage,
                LocalAppStrings provides stringsFor(appLanguage)
            ) {
                EquiGestaoTheme(darkTheme = isDarkMode) {
                    AppContent(
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = { enabled ->
                            isDarkMode = enabled
                            prefs.edit().putBoolean("dark_mode_black_gold", enabled).apply()
                        },
                        appLanguage = appLanguage,
                        onChangeLanguage = { lang ->
                            appLanguage = lang
                            prefs.edit().putString("app_language", lang.code).apply()
                        }
                    )
                }
            }
        }
    }
}
