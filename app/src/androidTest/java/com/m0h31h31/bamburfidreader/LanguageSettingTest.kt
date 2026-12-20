package com.m0h31h31.bamburfidreader

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m0h31h31.bamburfidreader.ui.screens.LanguageSetting
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguageSettingTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun modernPickerCanReachLastLanguageAndReturnToSystem() = exercisePicker(modern = true)

    @Test
    fun classicPickerCanReachLastLanguageAndReturnToSystem() = exercisePicker(modern = false)

    private fun exercisePicker(modern: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val title = context.getString(R.string.app_language)
        val selected = mutableStateOf(AppLanguage.SYSTEM)
        compose.setContent {
            LanguageSetting(selected.value, { selected.value = it }, modern)
        }
        for (language in listOf(AppLanguage.entries.last(), AppLanguage.SYSTEM)) {
            compose.onNodeWithText(title).performClick()
            val label = context.getString(language.label)
            compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals(language, selected.value) }
        }
    }
}
