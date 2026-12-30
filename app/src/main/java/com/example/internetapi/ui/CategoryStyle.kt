package com.example.internetapi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.example.internetapi.R
import java.util.Locale

internal data class CategoryStyle(val icon: Int?, val color: Color)

// Keys are upper case names.
private val knownCategories = mapOf(
    "ALKOHOL" to CategoryStyle(R.drawable.ic_category_local_bar, Color(0xFF6A1B9A)),
    "CZĘŚCI I NAPRAWY" to CategoryStyle(R.drawable.ic_category_build, Color(0xFF5D4037)),
    "DOBROCZYNNOŚĆ" to CategoryStyle(R.drawable.ic_category_volunteer_activism, Color(0xFFAD1457)),
    "DODATKOWE" to CategoryStyle(R.drawable.ic_category_add_circle, Color(0xFF546E7A)),
    "DOM" to CategoryStyle(R.drawable.ic_category_home, Color(0xFF1565C0)),
    "DOM - CZYSTOŚĆ" to CategoryStyle(R.drawable.ic_category_cleaning_services, Color(0xFF0277BD)),
    "DOM - REMONT" to CategoryStyle(R.drawable.ic_category_format_paint, Color(0xFF283593)),
    "ELEKTRONIKA" to CategoryStyle(R.drawable.ic_category_devices, Color(0xFF37474F)),
    "HIGIENA" to CategoryStyle(R.drawable.ic_category_soap, Color(0xFF00838F)),
    "JEDZENIE DOM" to CategoryStyle(R.drawable.ic_category_shopping_basket, Color(0xFF2E7D32)),
    "JEDZENIE MIASTO" to CategoryStyle(R.drawable.ic_category_restaurant, Color(0xFF558B2F)),
    "KOMUNIKACJA MIEJSKA" to CategoryStyle(R.drawable.ic_category_directions_bus, Color(0xFFEF6C00)),
    "KREDYT" to CategoryStyle(R.drawable.ic_category_credit_card, Color(0xFF4E342E)),
    "KSIĄŻKI" to CategoryStyle(R.drawable.ic_category_menu_book, Color(0xFF795548)),
    "KSZTAŁCENIE" to CategoryStyle(R.drawable.ic_category_school, Color(0xFF4527A0)),
    "NIEOKRESLONA" to CategoryStyle(R.drawable.ic_category_help, Color(0xFF757575)),
    "PALIWO" to CategoryStyle(R.drawable.ic_category_local_gas_station, Color(0xFFE65100)),
    "PREZENT" to CategoryStyle(R.drawable.ic_category_card_giftcard, Color(0xFFC2185B)),
    "RACHUNKI" to CategoryStyle(R.drawable.ic_category_receipt_long, Color(0xFF455A64)),
    "ROZRYWKA I ZABAWKI" to CategoryStyle(R.drawable.ic_category_sports_esports, Color(0xFF7B1FA2)),
    "SAMOCHÓD DODATKOWE" to CategoryStyle(R.drawable.ic_category_directions_car, Color(0xFFBF360C)),
    "TRANSPORT" to CategoryStyle(R.drawable.ic_category_local_shipping, Color(0xFF9E5B00)),
    "UBEZPIECZENIE" to CategoryStyle(R.drawable.ic_category_shield, Color(0xFF00695C)),
    "UBRANIA" to CategoryStyle(R.drawable.ic_category_checkroom, Color(0xFF8E24AA)),
    "ZDROWIE I LEKI" to CategoryStyle(R.drawable.ic_category_medical_services, Color(0xFFC62828)),
)

// Readable under a white letter; a new category gets one of them.
private val otherColors = listOf(
    Color(0xFF3949AB), Color(0xFF00796B), Color(0xFF6D4C41), Color(0xFF8E24AA),
    Color(0xFF1E88E5), Color(0xFF689F38), Color(0xFFD81B60), Color(0xFFF4511E)
)

private val restColor = Color(0xFF9E9E9E)

/** The same icon and colour for a category on every screen and in every month. */
internal fun categoryStyle(name: String): CategoryStyle {
    val key = name.trim().uppercase(Locale.ROOT)
    // "Reszta" is the collected slice of the chart, not a category.
    if (key == "RESZTA") return CategoryStyle(null, restColor)
    return knownCategories[key] ?: CategoryStyle(null, otherColors[Math.floorMod(key.hashCode(), otherColors.size)])
}

@Composable
internal fun CategoryBadge(name: String, size: Dp, color: Color = categoryStyle(name).color) {
    val style = categoryStyle(name)
    Box(
        modifier = Modifier
            // Decorative, the name is always next to it.
            .clearAndSetSemantics { testTag = "category-badge-$name" }
            .size(size)
            .background(color, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val icon = style.icon
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(size * 0.6f), tint = Color.White)
        } else {
            Text(
                text = name.trim().take(1).uppercase(),
                modifier = Modifier.clearAndSetSemantics { },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = with(LocalDensity.current) { (size * 0.5f).toSp() }
            )
        }
    }
}
