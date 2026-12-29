package com.example.internetapi.ui

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.example.internetapi.ui.theme.InternetApiTheme
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Card
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.internetapi.R
import com.example.internetapi.models.InvoiceDetails
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.InvoiceViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class InvoiceDetailsActivity : AppCompatActivity() {
    private val FAILED_TO_LOAD_INVOICE_DETAILS: String = "Nie udało się wczytać paragonu"
    private val invoiceViewModel: InvoiceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val invoiceId = intent.extras?.getLong("invoiceId") ?: return
        val shopName = intent.extras?.getString("shopName")
        val date = intent.extras?.getString("date")

        setContent {
            InternetApiTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colors.background) {
                    InvoiceDetailsScreen(
                        invoiceId = invoiceId,
                        viewModel = invoiceViewModel,
                        errorMessage = FAILED_TO_LOAD_INVOICE_DETAILS,
                        shopName = shopName,
                        date = date
                    )
                }
            }
        }
    }
}

@Composable
internal fun InvoiceDetailsScreen(
    invoiceId: Long,
    viewModel: InvoiceViewModel,
    errorMessage: String,
    shopName: String?,
    date: String?,
) {
    val scaffoldState = rememberScaffoldState()

    var refreshKey by rememberSaveable(invoiceId) { mutableStateOf(0) }
    val liveData = remember(invoiceId, refreshKey) { viewModel.invoiceDetails(invoiceId) }
    val resource = observeResource(liveData)

    val items = resource?.data.orEmpty()
    val status = resource?.status
    val isLoading = status == null || status == Status.LOADING

    Scaffold(scaffoldState = scaffoldState) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(AppSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
            ) {
                item {
                    val total = items.takeIf { it.isNotEmpty() }?.sumOf { it.totalPrice }
                    ReceiptHeader(shopName = shopName, date = date, total = total)
                }

                if (status == Status.ERROR) {
                    item { ErrorState(errorMessage, onRetry = { refreshKey += 1 }) }
                } else if (!isLoading && items.isEmpty()) {
                    item {
                        EmptyState("Brak pozycji")
                    }
                } else {
                    items(items, key = { it.invoiceItemId }) { detail ->
                        InvoiceDetailsRow(detail = detail)
                    }
                }
            }

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun InvoiceDetailsRow(detail: InvoiceDetails) {
    ProductRow(detail.productName, detail.totalPrice, detail.quantity, detail.price, detail.discount)
}
