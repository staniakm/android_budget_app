package com.example.internetapi.ui

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.internetapi.config.formatMoney
import com.example.internetapi.config.formatQuantity
import java.math.BigDecimal

/** A bought product: what, how much in total, and how it was counted. */
@Composable
internal fun ProductRow(name: String, total: BigDecimal, quantity: BigDecimal, price: BigDecimal, discount: BigDecimal) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(text = formatMoney(total), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = "${formatQuantity(quantity)} × ${formatMoney(price)}",
                style = MaterialTheme.typography.bodySmall
            )
            if (discount.signum() != 0) {
                Text(text = "Rabat: ${formatMoney(discount)}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The shop, the day and the sum above the bought products. */
@Composable
internal fun ReceiptHeader(shopName: String?, date: String?, total: BigDecimal?) {
    if (shopName.isNullOrBlank() && date == null && total == null) return
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            if (!shopName.isNullOrBlank()) {
                Text(text = shopName, style = MaterialTheme.typography.titleLarge)
            }
            if (date != null) {
                Text(text = formatDay(date), style = MaterialTheme.typography.bodySmall)
            }
            if (total != null) {
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(text = "Razem", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(text = formatMoney(total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
