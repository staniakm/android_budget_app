package com.example.internetapi.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.max
import kotlin.math.min

@RunWith(AndroidJUnit4::class)
class InternetApiThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun darkTheme_providesDarkColors() {
        val colors = colorsOf(darkTheme = true)

        assertTrue(colors.background.luminance() < 0.5f)
        assertTrue(colors.surface.luminance() < 0.5f)
        assertTrue(colors.onBackground.luminance() > 0.5f)
        assertTrue(colors.onSurface.luminance() > 0.5f)
    }

    @Test
    fun lightTheme_providesLightColors() {
        val colors = colorsOf(darkTheme = false)

        assertTrue(colors.background.luminance() > 0.5f)
        assertTrue(colors.surface.luminance() > 0.5f)
        assertTrue(colors.onBackground.luminance() < 0.5f)
        assertTrue(colors.onSurface.luminance() < 0.5f)
    }

    @Test
    fun lightTheme_keepsTheBrandColours() {
        val colors = colorsOf(darkTheme = false)

        assertEquals(Color(0xFF1F3A5F), colors.primary)
        assertEquals(Color(0xFF00796B), colors.secondary)
        assertEquals(Color.White, colors.onSecondary)
        assertEquals(Color(0xFFF2F4F7), colors.background)
    }

    @Test
    fun darkTheme_keepsTheBrandColours() {
        val colors = colorsOf(darkTheme = true)

        assertEquals(Color(0xFF90CAF9), colors.primary)
        assertEquals(Color(0xFF80CBC4), colors.secondary)
        assertEquals(Color(0xFF121212), colors.background)
    }

    @Test
    fun lightTheme_cardsStandOutFromASlightlyGreyBackground() {
        val colors = colorsOf(darkTheme = false)

        assertEquals(Color.White, colors.surface)
        assertNotEquals(colors.surface, colors.background)
        assertTrue(colors.background.luminance() < colors.surface.luminance())
        assertTrue(colors.background.luminance() > 0.8f)
    }

    @Test
    fun lightTheme_surfacesAreNeutral() {
        surfacesOf(colorsOf(darkTheme = false)).forEach { (role, color) ->
            assertTrue("$role is not light: $color", color.luminance() > 0.5f)
            assertNeutral(role, color)
        }
    }

    @Test
    fun darkTheme_surfacesAreDarkAndNeutral() {
        surfacesOf(colorsOf(darkTheme = true)).forEach { (role, color) ->
            assertTrue("$role is not dark: $color", color.luminance() < 0.2f)
            assertNeutral(role, color)
        }
    }

    @Test
    fun lightTheme_containersAreNotTheDefaultPurple() {
        assertContainersNotPurple(colorsOf(darkTheme = false), lightColorScheme())
    }

    @Test
    fun darkTheme_containersAreNotTheDefaultPurple() {
        assertContainersNotPurple(colorsOf(darkTheme = true), darkColorScheme())
    }

    private fun surfacesOf(colors: ColorScheme) = listOf(
        "surface" to colors.surface,
        "surfaceVariant" to colors.surfaceVariant,
        "surfaceBright" to colors.surfaceBright,
        "surfaceDim" to colors.surfaceDim,
        "surfaceContainerLowest" to colors.surfaceContainerLowest,
        "surfaceContainerLow" to colors.surfaceContainerLow,
        "surfaceContainer" to colors.surfaceContainer,
        "surfaceContainerHigh" to colors.surfaceContainerHigh,
        "surfaceContainerHighest" to colors.surfaceContainerHighest
    )

    /** White or grey, at most slightly bluish like the background: never violet or strongly tinted. */
    private fun assertNeutral(role: String, color: Color) {
        val spread = max(color.red, max(color.green, color.blue)) - min(color.red, min(color.green, color.blue))
        assertTrue("$role is tinted: $color", spread <= 8.5f / 255)
        assertTrue("$role is violet: $color", !color.isPurple())
    }

    private fun assertContainersNotPurple(colors: ColorScheme, defaults: ColorScheme) {
        assertNotEquals(defaults.primaryContainer, colors.primaryContainer)
        assertNotEquals(defaults.secondaryContainer, colors.secondaryContainer)
        assertTrue("primaryContainer ${colors.primaryContainer}", !colors.primaryContainer.isPurple())
        assertTrue("secondaryContainer ${colors.secondaryContainer}", !colors.secondaryContainer.isPurple())
    }

    /** Violet and pink are the hues where green is the weakest channel. */
    private fun Color.isPurple() = min(red, blue) - green > 1f / 255

    private fun colorsOf(darkTheme: Boolean): ColorScheme {
        lateinit var colors: ColorScheme
        composeRule.setContent {
            InternetApiTheme(darkTheme = darkTheme) { colors = MaterialTheme.colorScheme }
        }
        composeRule.waitForIdle()
        return colors
    }
}
