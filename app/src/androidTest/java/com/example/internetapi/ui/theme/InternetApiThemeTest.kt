package com.example.internetapi.ui.theme

import androidx.compose.material.Colors
import androidx.compose.material.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InternetApiThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun darkTheme_providesDarkColors() {
        val colors = colorsOf(darkTheme = true)

        assertFalse(colors.isLight)
        assertTrue(colors.background.luminance() < 0.5f)
        assertTrue(colors.surface.luminance() < 0.5f)
        assertTrue(colors.onSurface.luminance() > 0.5f)
    }

    @Test
    fun lightTheme_providesLightColors() {
        val colors = colorsOf(darkTheme = false)

        assertTrue(colors.isLight)
        assertTrue(colors.background.luminance() > 0.5f)
        assertTrue(colors.surface.luminance() > 0.5f)
        assertTrue(colors.onSurface.luminance() < 0.5f)
    }

    @Test
    fun lightTheme_cardsStandOutFromASlightlyGreyBackground() {
        val colors = colorsOf(darkTheme = false)

        assertEquals(Color.White, colors.surface)
        assertNotEquals(colors.surface, colors.background)
        assertTrue(colors.background.luminance() < colors.surface.luminance())
        assertTrue(colors.background.luminance() > 0.8f)
    }

    private fun colorsOf(darkTheme: Boolean): Colors {
        lateinit var colors: Colors
        composeRule.setContent {
            InternetApiTheme(darkTheme = darkTheme) { colors = MaterialTheme.colors }
        }
        composeRule.waitForIdle()
        return colors
    }
}
