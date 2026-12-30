package com.example.internetapi.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.OutlinedButton
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.config.formatMoney
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.example.internetapi.R
import com.example.internetapi.models.CreateInvoiceResponse
import com.example.internetapi.models.Invoice
import com.example.internetapi.models.InvoiceItem
import com.example.internetapi.models.NewInvoiceRequest
import com.example.internetapi.models.Shop
import com.example.internetapi.models.ShopItem
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.AccountOutcomeViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@AndroidEntryPoint
class AccountOutcomeRegisterActivity : AppCompatActivity() {

    private val failedToLoadShops: String = "Nie udało się wczytać sklepów"
    private val failedToCreateShop: String = "Nie udało się dodać sklepu"
    private val viewModel: AccountOutcomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        val extras = intent.extras
        val accountId = extras?.getInt("accountId") ?: -1
        val accountName = extras?.getString("accountName")

        setContent {
            InternetApiTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AccountOutcomeRegisterScreen(
                        viewModel = viewModel,
                        accountId = accountId,
                        accountName = accountName,
                        failedToLoadShops = failedToLoadShops,
                        failedToCreateShop = failedToCreateShop
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountOutcomeRegisterScreen(
    viewModel: AccountOutcomeViewModel,
    accountId: Int,
    accountName: String?,
    failedToLoadShops: String,
    failedToCreateShop: String,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    var invoice by rememberSaveable { mutableStateOf<Invoice?>(null) }
    var invoiceItems by remember { mutableStateOf<List<InvoiceItem>>(emptyList()) }
    var shopItems by remember { mutableStateOf<List<ShopItem>>(emptyList()) }

    var showCreateInvoiceDialog by rememberSaveable { mutableStateOf(false) }
    var showAddItemDialog by rememberSaveable { mutableStateOf(false) }

    var shopsKey by rememberSaveable { mutableStateOf(0) }
    val shopsLiveData = remember(shopsKey) {
        if (shopsKey == 0) null else viewModel.getShops()
    }
    val shopsResource = observeResource(shopsLiveData)

    var createShopKey by rememberSaveable { mutableStateOf(0) }
    var createShopName by remember { mutableStateOf<String?>(null) }
    val createShopLiveData = remember(createShopKey) {
        val name = createShopName
        if (createShopKey == 0 || name.isNullOrBlank()) null else viewModel.createShop(name)
    }
    val createShopResource = observeResource(createShopLiveData)

    var shopItemsKey by rememberSaveable { mutableStateOf(0) }
    var selectedShopIdForItems by remember { mutableStateOf<Int?>(null) }
    val shopItemsLiveData = remember(shopItemsKey) {
        val shopId = selectedShopIdForItems
        if (shopItemsKey == 0 || shopId == null) null else viewModel.getShopItems(shopId)
    }
    val shopItemsResource = observeResource(shopItemsLiveData)

    var createShopItemKey by rememberSaveable { mutableStateOf(0) }
    var createShopItemName by remember { mutableStateOf<String?>(null) }
    var pendingInvoiceItem by remember { mutableStateOf<InvoiceItem?>(null) }
    val createShopItemLiveData = remember(createShopItemKey) {
        val shopId = invoice?.shop?.shopId
        val name = createShopItemName
        if (createShopItemKey == 0 || shopId == null || name.isNullOrBlank()) {
            null
        } else {
            viewModel.createNewShopItem(shopId, name)
        }
    }
    val createShopItemResource = observeResource(createShopItemLiveData)

    var createInvoiceKey by rememberSaveable { mutableStateOf(0) }
    var invoiceRequest by remember { mutableStateOf<NewInvoiceRequest?>(null) }
    val createInvoiceLiveData = remember(createInvoiceKey) {
        val request = invoiceRequest
        if (createInvoiceKey == 0 || request == null) null else viewModel.createNewInvoice(request)
    }
    val createInvoiceResource = observeResource(createInvoiceLiveData)

    LaunchedEffect(Unit) {
        showCreateInvoiceDialog = true
        shopsKey += 1
    }

    LaunchedEffect(shopsResource?.status) {
        if (shopsResource?.status == Status.ERROR) {
            showMessage(failedToLoadShops)
        }
    }

    LaunchedEffect(shopItemsResource?.status, shopItemsResource?.data) {
        when (shopItemsResource?.status) {
            Status.SUCCESS -> shopItems = shopItemsResource.data ?: emptyList()
            Status.ERROR -> showMessage(failedToLoadShops)
            else -> Unit
        }
    }

    LaunchedEffect(createShopResource?.status, createShopResource?.data) {
        when (createShopResource?.status) {
            Status.SUCCESS -> {
                val shop = createShopResource.data
                if (shop != null) {
                    invoice?.shop = shop
                }
                createShopName = null
            }
            Status.ERROR -> {
                showMessage(failedToCreateShop)
                createShopName = null
            }
            else -> Unit
        }
    }

    LaunchedEffect(createShopItemResource?.status, createShopItemResource?.data) {
        when (createShopItemResource?.status) {
            Status.SUCCESS -> {
                val created = createShopItemResource.data
                val pending = pendingInvoiceItem
                if (created != null && pending != null) {
                    invoiceItems = invoiceItems + pending.copy(shopItem = created)
                    if (shopItems.none { it.itemId == created.itemId }) {
                        shopItems = shopItems + created
                    }
                }
                pendingInvoiceItem = null
                createShopItemName = null
            }
            Status.ERROR -> {
                showMessage(failedToLoadShops)
                pendingInvoiceItem = null
                createShopItemName = null
            }
            else -> Unit
        }
    }

    LaunchedEffect(createInvoiceResource?.status, createInvoiceResource?.data) {
        when (createInvoiceResource?.status) {
            Status.SUCCESS -> {
                val data = createInvoiceResource.data
                if (data != null) {
                    hideElements(
                        onUpdateInvoice = { invoice = it },
                        onUpdateInvoiceItems = { invoiceItems = it },
                        onUpdateShopItems = { shopItems = it },
                        onUpdateShowAddItemDialog = { showAddItemDialog = it }
                    )
                    showMessage("Dodano paragon na kwotę ${formatMoney(data.sum)}")
                }
            }
            Status.ERROR -> showMessage(failedToLoadShops)
            else -> Unit
        }
    }

    val isLoading = shopsResource?.status == Status.LOADING ||
        createShopResource?.status == Status.LOADING ||
        shopItemsResource?.status == Status.LOADING ||
        createShopItemResource?.status == Status.LOADING ||
        createInvoiceResource?.status == Status.LOADING

    val total = remember(invoiceItems) {
        invoiceItems.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.totalPrice()) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (invoice == null) {
                    Button(
                        onClick = {
                            showCreateInvoiceDialog = true
                            shopsKey += 1
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = stringResource(id = R.string.create_outcome))
                    }
                } else {
                    ReceiptHeader(
                        shopName = invoice?.shop?.name,
                        date = invoice?.date?.toString(),
                        total = total
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(invoiceItems, key = { _, item -> item.timestamp }) { index, item ->
                            val dismissState = rememberSwipeToDismissBoxState()

                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = false,
                                onDismiss = {
                                    invoiceItems = invoiceItems.filterIndexed { i, _ -> i != index }
                                },
                                backgroundContent = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        Text(text = "Usuń", color = Color(0xFFB00020), fontWeight = FontWeight.Bold)
                                    }
                                },
                                content = {
                                    InvoiceItemCard(item = item)
                                }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showAddItemDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = stringResource(id = R.string.add_product))
                    }

                    Button(
                        onClick = {
                            if (invoiceItems.isEmpty()) {
                                showMessage("Brak pozycji.\n Nie można zapisać paragonu")
                                return@Button
                            }

                            val currentInvoice = invoice
                            if (currentInvoice?.shop == null || currentInvoice.date == null) {
                                showMessage("Uzupełnij wymagane dane")
                                return@Button
                            }

                            invoiceRequest = NewInvoiceRequest(
                                currentInvoice.accountId,
                                currentInvoice.shop!!.shopId,
                                currentInvoice.date!!.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                                invoiceItems.map { it.toNewInvoiceItemRequest() },
                                number = currentInvoice.number,
                                description = currentInvoice.description
                            )
                            createInvoiceKey += 1
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = stringResource(id = R.string.save_outcome))
                    }

                    TextButton(
                        onClick = {
                            hideElements(
                                onUpdateInvoice = { invoice = it },
                                onUpdateInvoiceItems = { invoiceItems = it },
                                onUpdateShopItems = { shopItems = it },
                                onUpdateShowAddItemDialog = { showAddItemDialog = it }
                            )
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(text = stringResource(id = R.string.cancel_outcome))
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    if (showCreateInvoiceDialog) {
        val shops = shopsResource?.data ?: emptyList()
        var selectedYear by rememberSaveable { mutableStateOf(LocalDate.now().year) }
        var selectedMonth by rememberSaveable { mutableStateOf(LocalDate.now().monthValue) }
        var selectedDay by rememberSaveable { mutableStateOf(LocalDate.now().dayOfMonth) }
        var shopText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
        var invoiceNumber by rememberSaveable { mutableStateOf("") }
        var selectedShop by remember { mutableStateOf<Shop?>(null) }
        var shopInputFocused by remember { mutableStateOf(false) }
        val shopSuggestions = remember(shopText.text, shops) { filterShopsForAutocomplete(shopText.text, shops) }

        AlertDialog(
            onDismissRequest = {
                showCreateInvoiceDialog = false
                hideElements(
                    onUpdateInvoice = { invoice = it },
                    onUpdateInvoiceItems = { invoiceItems = it },
                    onUpdateShopItems = { shopItems = it },
                    onUpdateShowAddItemDialog = { showAddItemDialog = it }
                )
            },
            title = { Text(text = "Nowy paragon") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = accountName.orEmpty())
                    DateField(date = LocalDate.of(selectedYear, selectedMonth, selectedDay)) {
                        selectedYear = it.year
                        selectedMonth = it.monthValue
                        selectedDay = it.dayOfMonth
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = shopText,
                            onValueChange = {
                                shopText = it
                                selectedShop = shops.firstOrNull { s -> s.name.equals(it.text, ignoreCase = true) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { shopInputFocused = it.isFocused },
                            label = { Text(stringResource(id = R.string.shop)) },
                            singleLine = true
                        )
                        DropdownMenu(
                            expanded = shouldShowAutocompleteSuggestions(
                                hasFocus = shopInputFocused,
                                suggestionsCount = shopSuggestions.size
                            ),
                            onDismissRequest = { },
                            properties = PopupProperties(focusable = false),
                            modifier = Modifier.heightIn(max = 240.dp)
                        ) {
                            shopSuggestions.forEach { shop ->
                                DropdownMenuItem(
                                    onClick = {
                                        selectedShop = shop
                                        shopText = TextFieldValue(
                                            text = shop.name,
                                            selection = TextRange(shop.name.length)
                                        )
                                    },
                                    text = {
                                        Text(text = shop.name)
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = invoiceNumber,
                        onValueChange = { invoiceNumber = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(id = R.string.invoice_number)) }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val newInvoice = Invoice(accountId)
                    newInvoice.date = LocalDate.of(selectedYear, selectedMonth, selectedDay)
                    newInvoice.shop = selectedShop
                    newInvoice.setShop(shopText.text)
                    newInvoice.number = invoiceNumber

                    if (newInvoice.isBasicDataNotFilled()) {
                        showMessage("Uzupełnij wymagane dane")
                        hideElements(
                            onUpdateInvoice = { invoice = it },
                            onUpdateInvoiceItems = { invoiceItems = it },
                            onUpdateShopItems = { shopItems = it },
                            onUpdateShowAddItemDialog = { showAddItemDialog = it }
                        )
                    } else {
                        invoice = newInvoice
                        invoiceItems = emptyList()
                        shopItems = emptyList()
                        val shop = newInvoice.shop
                        if (shop != null) {
                            if (shop.shopId == -1) {
                                createShopName = shop.name
                                createShopKey += 1
                            } else {
                                selectedShopIdForItems = shop.shopId
                                shopItemsKey += 1
                            }
                        }
                    }

                    showCreateInvoiceDialog = false
                }) {
                    Text(text = stringResource(id = R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateInvoiceDialog = false
                    hideElements(
                        onUpdateInvoice = { invoice = it },
                        onUpdateInvoiceItems = { invoiceItems = it },
                        onUpdateShopItems = { shopItems = it },
                        onUpdateShowAddItemDialog = { showAddItemDialog = it }
                    )
                }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            }
        )
    }

    if (showAddItemDialog) {
        val invalidPriceOrAmountMessage = stringResource(id = R.string.error_invalid_price_or_amount)
        var productText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
        var selectedItem by remember { mutableStateOf<ShopItem?>(null) }
        val productSuggestions = remember(productText.text, shopItems) {
            filterShopItemsForAutocomplete(productText.text, shopItems)
        }
        var priceText by rememberSaveable { mutableStateOf("") }
        var amountText by rememberSaveable { mutableStateOf("") }
        var discountText by rememberSaveable { mutableStateOf("") }
        var productInputFocused by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            title = { Text(text = "Dodaj produkt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = productText,
                            onValueChange = {
                                productText = it
                                selectedItem = shopItems.firstOrNull { s -> s.name.equals(it.text, ignoreCase = true) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { productInputFocused = it.isFocused },
                            label = { Text(stringResource(id = R.string.product)) },
                            singleLine = true
                        )
                        DropdownMenu(
                            expanded = shouldShowAutocompleteSuggestions(
                                hasFocus = productInputFocused,
                                suggestionsCount = productSuggestions.size
                            ),
                            onDismissRequest = { },
                            properties = PopupProperties(focusable = false),
                            modifier = Modifier.heightIn(max = 240.dp)
                        ) {
                            productSuggestions.forEach { item ->
                                DropdownMenuItem(
                                    onClick = {
                                        selectedItem = item
                                        productText = TextFieldValue(
                                            text = item.name,
                                            selection = TextRange(item.name.length)
                                        )
                                    },
                                    text = {
                                        Text(text = item.name)
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it },
                            modifier = Modifier.weight(1f),
                            label = { Text(stringResource(id = R.string.price)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            modifier = Modifier.weight(1f),
                            label = { Text(stringResource(id = R.string.amount)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            modifier = Modifier.weight(1f),
                            label = { Text(stringResource(id = R.string.discount)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (priceText.isBlank() || amountText.isBlank()) {
                        showMessage(invalidPriceOrAmountMessage)
                        return@TextButton
                    }

                    val price = priceText.trim().replace(',', '.').toBigDecimalOrNull()
                    val amount = amountText.trim().replace(',', '.').toBigDecimalOrNull()
                    val discount = discountText.trim().ifBlank { "0.0" }.replace(',', '.').toBigDecimalOrNull()

                    if (price == null || amount == null || discount == null) {
                        showMessage(invalidPriceOrAmountMessage)
                        return@TextButton
                    }

                    val current = selectedItem ?: ShopItem(-1, productText.text)
                    val item = InvoiceItem(current, price, amount, discount)

                    if (item.shopItem.itemId == -1) {
                        val shopId = invoice?.shop?.shopId
                        if (shopId == null || shopId <= 0) {
                            showMessage(failedToLoadShops)
                            return@TextButton
                        }
                        pendingInvoiceItem = item
                        createShopItemName = item.shopItem.name
                        createShopItemKey += 1
                    } else {
                        invoiceItems = invoiceItems + item
                    }

                    showAddItemDialog = false
                }) {
                    Text(text = stringResource(id = R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddItemDialog = false }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            }
        )
    }
}

private fun hideElements(
    onUpdateInvoice: (Invoice?) -> Unit,
    onUpdateInvoiceItems: (List<InvoiceItem>) -> Unit,
    onUpdateShopItems: (List<ShopItem>) -> Unit,
    onUpdateShowAddItemDialog: (Boolean) -> Unit,
) {
    onUpdateInvoice(null)
    onUpdateInvoiceItems(emptyList())
    onUpdateShopItems(emptyList())
    onUpdateShowAddItemDialog(false)
}

@Composable
private fun InvoiceItemCard(item: InvoiceItem) {
    ProductRow(item.shopItem.name, item.totalPrice(), item.amount, item.price, item.discount)
}
