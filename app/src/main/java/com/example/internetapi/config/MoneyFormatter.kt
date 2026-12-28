package com.example.internetapi.config

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyFormatter {

    val df: DecimalFormat = DecimalFormat("##0.00")
}

object AmountFormatter {

    val df: DecimalFormat = DecimalFormat("##0.000")
}

private val displaySymbols = DecimalFormatSymbols(Locale.ROOT).apply {
    groupingSeparator = '\u00A0'
    decimalSeparator = ','
}

/** Money as shown to the user. Input fields keep [MoneyFormatter.df]. */
fun formatMoney(value: BigDecimal): String = DecimalFormat("#,##0.00", displaySymbols)
    .format(value.setScale(2, RoundingMode.HALF_UP)) + "\u00A0zł"

/** Quantity as shown to the user, with up to three decimals. */
fun formatQuantity(value: BigDecimal): String = DecimalFormat("#,##0.###", displaySymbols).format(value)
