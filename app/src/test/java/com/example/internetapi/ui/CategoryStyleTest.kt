package com.example.internetapi.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CategoryStyleTest {

    private val known = listOf(
        "ALKOHOL", "CZĘŚCI I NAPRAWY", "DOBROCZYNNOŚĆ", "DODATKOWE", "DOM", "DOM - CZYSTOŚĆ",
        "DOM - REMONT", "ELEKTRONIKA", "HIGIENA", "JEDZENIE DOM", "JEDZENIE MIASTO",
        "KOMUNIKACJA MIEJSKA", "KREDYT", "KSIĄŻKI", "KSZTAŁCENIE", "Nieokreslona", "PALIWO",
        "PREZENT", "RACHUNKI", "ROZRYWKA I ZABAWKI", "SAMOCHÓD DODATKOWE", "TRANSPORT",
        "UBEZPIECZENIE", "UBRANIA", "ZDROWIE I LEKI"
    )

    private val unknown = listOf(
        "Food", "Fuel", "Home", "Press", "Ogród", "Zwierzęta", "Sport", "Wakacje", "Podatki", "Hobby",
        "Kwiaty", "Meble"
    )

    private val polish = Locale("pl", "PL")

    @Test
    fun knownCategories_haveTheirOwnIcons() {
        val icons = known.map { name ->
            categoryStyle(name).icon.also { assertNotNull(name, it) }
        }

        assertEquals(25, icons.distinct().size)
    }

    @Test
    fun knownCategories_haveAnOpaqueColour() {
        known.forEach { assertEquals(it, 1f, categoryStyle(it).color.alpha, 0f) }
    }

    @Test
    fun knownCategories_ignoreCaseAndSurroundingSpaces() {
        known.forEach { name ->
            val style = categoryStyle(name)
            listOf(name.lowercase(polish), name.uppercase(polish), "  $name ").forEach {
                assertEquals("'$it'", style, categoryStyle(it))
            }
        }
    }

    @Test
    fun unknownCategories_haveNoIconAndAnOpaqueColour() {
        unknown.forEach {
            assertNull(it, categoryStyle(it).icon)
            assertEquals(it, 1f, categoryStyle(it).color.alpha, 0f)
        }
    }

    @Test
    fun unknownCategory_keepsItsColourWhateverTheCaseAndSpaces() {
        unknown.forEach { name ->
            val color = categoryStyle(name).color
            listOf(name, name.lowercase(polish), name.uppercase(polish), " $name  ").forEach {
                assertEquals("'$it'", color, categoryStyle(it).color)
            }
        }
    }

    @Test
    fun unknownCategories_useSeveralColours() {
        val colors = unknown.map { categoryStyle(it).color }.distinct()

        assertTrue("$colors", colors.size >= 3)
    }

    @Test
    fun collectedRest_isGreyWithoutAnIcon() {
        val style = categoryStyle("Reszta")

        assertNull(style.icon)
        assertGrey(style.color)
    }

    private fun assertGrey(color: Color) {
        val channels = listOf(color.red, color.green, color.blue)
        assertTrue("$color is not grey", channels.maxOf { it } - channels.minOf { it } <= 0.08f)
        assertEquals(1f, color.alpha, 0f)
    }
}
