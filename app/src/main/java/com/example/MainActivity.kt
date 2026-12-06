package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.ArabicStrings
import com.example.core.i18n.EnglishStrings
import com.example.core.i18n.LocalStrings
import com.example.ui.MainViewModel
import com.example.ui.MamoRootApp
import com.example.ui.MamoUiState
import com.example.ui.theme.MamoLifeTheme

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val splashFinished by viewModel.splashFinished.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
            val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

            val ready = uiState as? MamoUiState.Ready
            val isArabic = (ready?.settings?.languageCode ?: "ar") == "ar"
            val isDark = (ready?.settings?.themeMode ?: "LIGHT") == "DARK"
            val fontScale = ready?.settings?.fontScale ?: 1.0f
            val hideSensitive = ready?.security?.hideSensitiveContent ?: true

            LaunchedEffect(hideSensitive) {
                if (hideSensitive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val strings = if (isArabic) ArabicStrings else EnglishStrings
            val layoutDir = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalStrings provides strings,
                LocalLayoutDirection provides layoutDir
            ) {
                MamoLifeTheme(
                    darkTheme = isDark,
                    fontScale = fontScale
                ) {
                    MamoRootApp(
                        viewModel = viewModel,
                        uiState = uiState,
                        splashFinished = splashFinished,
                        isUnlocked = isUnlocked,
                        statusBanner = statusBanner
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val ready = viewModel.uiState.value as? MamoUiState.Ready
        if (ready != null) {
            viewModel.onAppForegrounded(ready.security)
        }
    }

    override fun onStop() {
        viewModel.onAppBackgrounded()
        super.onStop()
    }
}
