package com.clipforge.app

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.clipforge.app.data.ProjectStore
import com.clipforge.app.ui.ClipForgeTheme
import com.clipforge.app.ui.EditorScreen
import com.clipforge.app.ui.HomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Opens the screens on the JVM and forces a draw, to catch crashes before shipping an APK. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmokeTest {
    @get:Rule
    val rule = createComposeRule()

    private fun editor(lang: String, setup: (EditorViewModel) -> Unit = {}) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = EditorViewModel(app)
        vm.lang = lang
        vm.openProject(null)
        setup(vm)
        rule.setContent {
            ClipForgeTheme {
                CompositionLocalProvider(
                    LocalLang provides lang,
                    LocalLayoutDirection provides if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) { EditorScreen(vm, {}, {}) }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureToImage()
    }

    @Test fun newProjectArabic() = editor("ar")

    @Test fun newProjectEnglish() = editor("en")

    @Test fun newProjectWithTextAndSticker() = editor("ar") { vm ->
        vm.addText("title", "مرحبا ClipForge")
        vm.addSticker("🔥")
    }

    @Test fun home() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        rule.setContent { ClipForgeTheme { HomeScreen(ProjectStore(app), {}, {}) } }
        rule.waitForIdle()
        rule.onRoot().captureToImage()
    }
}
