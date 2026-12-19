package com.clipforge.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.clipforge.app.ui.CF
import com.clipforge.app.ui.ClipForgeTheme
import com.clipforge.app.ui.EditorScreen
import com.clipforge.app.ui.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("clipforge", Context.MODE_PRIVATE)
        setContent {
            var lang by remember { mutableStateOf(prefs.getString("lang", "ar") ?: "ar") }
            var editing by remember { mutableStateOf<String?>(null) } // project id, "" = new
            val vm: EditorViewModel = viewModel()
            vm.lang = lang
            val toggleLang = {
                lang = if (lang == "ar") "en" else "ar"
                prefs.edit().putString("lang", lang).apply()
            }
            ClipForgeTheme {
                CompositionLocalProvider(
                    LocalLang provides lang,
                    LocalLayoutDirection provides if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    Box(Modifier.fillMaxSize().background(CF.Bg).safeDrawingPadding()) {
                        if (editing == null) {
                            HomeScreen(
                                store = vm.store,
                                onOpen = { id -> vm.openProject(id); editing = id ?: "" },
                                onToggleLang = toggleLang,
                            )
                        } else {
                            BackHandler {
                                vm.closeProject()
                                editing = null
                            }
                            EditorScreen(
                                vm = vm,
                                onBack = { vm.closeProject(); editing = null },
                                onToggleLang = toggleLang,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
    }
}
