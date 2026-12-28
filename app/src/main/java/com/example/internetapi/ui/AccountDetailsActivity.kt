package com.example.internetapi.ui

import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import java.util.Locale
import androidx.compose.ui.graphics.Color
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.config.formatMoney
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.Card
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.internetapi.R
import com.example.internetapi.config.AccountHolder
import com.example.internetapi.functions.createDialogDatePicker
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.AccountIncomeRequest
import com.example.internetapi.models.AccountIncome
import com.example.internetapi.models.AccountOperation
import com.example.internetapi.models.IncomeType
import com.example.internetapi.models.Status
import com.example.internetapi.models.TransferMoneyRequest
import com.example.internetapi.models.UpdateAccountResponse
import com.example.internetapi.ui.viewModel.AccountViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@AndroidEntryPoint
class AccountDetailsActivity : AppCompatActivity() {

    private val tag: String = "AccountDetailsActivity"
    private val failedToGetIncomeType by lazy { getString(R.string.error_failed_load_income_type) }
    private val failedToLoadOperations by lazy { getString(R.string.error_failed_load_account_operations) }

    private val accountViewModel: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val extras = intent.extras
        val name = extras?.getString("name", "") ?: ""
        val income = extras?.getString("income", "0.0").toString()
        val outcome = extras?.getString("outcome", "0.0").toString()
        val accountId = extras?.getInt("accountId") ?: -1

        setContent {
            InternetApiTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colors.background) {
                    AccountDetailsScreen(
                        viewModel = accountViewModel,
                        accountId = accountId,
                        accountName = name,
                        incomeSum = income,
                        outcomeSum = outcome,
                        failedIncomeTypeMessage = failedToGetIncomeType,
                        failedOperationsMessage = failedToLoadOperations,
                        onOpenIncomeDetails = { incomeSum ->
                            Intent(this, AccountIncomeDetails::class.java).apply {
                                putExtra("name", name)
                                putExtra("accountId", accountId)
                                putExtra("income", incomeSum)
                            }.also { startActivity(it) }
                        },
                        onOpenOutcomeDetails = { outcomeSum ->
                            Intent(this, AccountOutcomeDetails::class.java).apply {
                                putExtra("name", name)
                                putExtra("accountId", accountId)
                                putExtra("outcome", outcomeSum)
                            }.also { startActivity(it) }
                        },
                        onOpenOutcomeRegister = {
                            Intent(this, AccountOutcomeRegisterActivity::class.java).apply {
                                putExtra("accountId", accountId)
                                putExtra("accountName", name)
                            }.also { startActivity(it) }
                        },
                        onOpenInvoiceDetails = { invoiceId ->
                            Intent(this, InvoiceDetailsActivity::class.java).apply {
                                putExtra("invoiceId", invoiceId)
                            }.also { startActivity(it) }
                        },
                        logTag = tag,
                        onTransferMoney = { value, targetAccount ->
                            transferMoney(accountId, value, targetAccount)
                        },
                        onAddIncome = { value, date, description ->
                            addIncome(accountId, value, date, description)
                        }
                    )
                }
            }
        }
    }

    private fun transferMoney(
        accountId: Int,
        value: BigDecimal,
        targetAccount: Int,
    ): androidx.lifecycle.LiveData<com.example.internetapi.api.Resource<UpdateAccountResponse>>? {
        if (value > BigDecimal.ZERO && accountId != targetAccount) {
            return accountViewModel.transferMoney(TransferMoneyRequest(accountId, value, targetAccount))
        }
        return null
    }

    private fun addIncome(
        accountId: Int,
        value: BigDecimal,
        date: LocalDate,
        description: String,
    ): androidx.lifecycle.LiveData<com.example.internetapi.api.Resource<List<AccountIncome>>>? {
        if (value > BigDecimal.ZERO) {
            return accountViewModel.addIncome(
                AccountIncomeRequest(
                    accountId,
                    value,
                    date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                    description
                )
            )
        }
        return null
    }
}

private const val NO_SUM = "—"

@Composable
internal fun AccountDetailsScreen(
    viewModel: AccountViewModel,
    accountId: Int,
    accountName: String,
    incomeSum: String,
    outcomeSum: String,
    failedIncomeTypeMessage: String,
    failedOperationsMessage: String,
    onOpenIncomeDetails: (String) -> Unit,
    onOpenOutcomeDetails: (String) -> Unit,
    onOpenOutcomeRegister: () -> Unit,
    onOpenInvoiceDetails: (Long) -> Unit,
    logTag: String,
    onTransferMoney: (BigDecimal, Int) -> androidx.lifecycle.LiveData<com.example.internetapi.api.Resource<UpdateAccountResponse>>?,
    onAddIncome: (BigDecimal, LocalDate, String) -> androidx.lifecycle.LiveData<com.example.internetapi.api.Resource<List<AccountIncome>>>?,
) {
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val missingAccountIdMessage = stringResource(id = R.string.error_missing_account_id)
    val transferSuccessMessage = stringResource(id = R.string.success_money_transfer_completed)
    val transferErrorMessage = stringResource(id = R.string.error_failed_transfer_money)
    val incomeSuccessMessage = stringResource(id = R.string.success_income_added)
    val incomeErrorMessage = stringResource(id = R.string.error_failed_add_income)
    val noTargetAccountMessage = stringResource(id = R.string.error_no_target_account_selected)
    val invalidPriceOrAmountMessage = stringResource(id = R.string.error_invalid_price_or_amount)

    fun showMessage(message: String) {
        scope.launch { scaffoldState.snackbarHostState.showSnackbar(message) }
    }

    var refreshKey by rememberSaveable(accountId) { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner, accountId) {
        var initialResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && accountId > 0) {
                if (!initialResume) refreshKey += 1
                initialResume = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Saved, because the global month is lost with the process.
    var month by rememberSaveable(accountId) { mutableStateOf(MonthSelector.month) }
    val operationsLiveData = remember(accountId, refreshKey) {
        MonthSelector.month = month
        if (accountId <= 0) null else viewModel.getOperations(accountId)
    }
    val operationsResource = observeResource(operationsLiveData)

    // The sums passed in are shown until the account is loaded, then the loaded ones stay.
    val accountsLiveData = remember(accountId, refreshKey) {
        MonthSelector.month = month
        if (accountId <= 0) null else viewModel.getAccounts()
    }
    val accountsResource = observeResource(accountsLiveData)
    var shownIncome by rememberSaveable(accountId) { mutableStateOf(incomeSum) }
    var shownOutcome by rememberSaveable(accountId) { mutableStateOf(outcomeSum) }
    // The balance is the current one, so a month change keeps it.
    var shownBalance by rememberSaveable(accountId) { mutableStateOf(NO_SUM) }
    // The held accounts are empty after a process restart, so the loaded ones are preferred.
    var transferTargets by remember { mutableStateOf(AccountHolder.accounts.filter { it.id != accountId }) }
    LaunchedEffect(accountsResource) {
        accountsResource?.data?.let { list ->
            transferTargets = list.filter { it.id != accountId }.map { it.toSimpleAccount() }
        }
        accountsResource?.data?.firstOrNull { it.id == accountId }?.let {
            shownBalance = formatMoney(it.moneyAmount)
            shownIncome = formatMoney(it.income)
            shownOutcome = formatMoney(it.expense)
        }
    }

    fun showMonth(offset: Int) {
        month = offset
        MonthSelector.month = offset
        // The sums of another month must not stay on screen.
        shownIncome = NO_SUM
        shownOutcome = NO_SUM
        refreshKey += 1
    }

    var showIncomeDialog by rememberSaveable(accountId) { mutableStateOf(false) }
    var incomeTypesKey by rememberSaveable(accountId) { mutableStateOf(0) }
    val incomeTypesLiveData = remember(incomeTypesKey) {
        if (incomeTypesKey == 0) null else viewModel.getIncomeTypes()
    }
    val incomeTypesResource = observeResource(incomeTypesLiveData)

    var showTransferDialog by rememberSaveable(accountId) { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }

    var transferRequestKey by rememberSaveable(accountId) { mutableStateOf(0) }
    var transferLiveData by remember {
        mutableStateOf<androidx.lifecycle.LiveData<com.example.internetapi.api.Resource<UpdateAccountResponse>>?>(null)
    }
    val transferResource = observeResource(transferLiveData)

    var addIncomeRequestKey by rememberSaveable(accountId) { mutableStateOf(0) }
    var addIncomeLiveData by remember {
        mutableStateOf<androidx.lifecycle.LiveData<com.example.internetapi.api.Resource<List<AccountIncome>>>?>(null)
    }
    val addIncomeResource = observeResource(addIncomeLiveData)

    LaunchedEffect(operationsResource?.status, accountId) {
        if (accountId <= 0) {
            showMessage(missingAccountIdMessage)
        }
        if (operationsResource?.status == Status.ERROR) {
            showMessage(failedOperationsMessage)
        }
    }

    LaunchedEffect(incomeTypesResource?.status) {
        if (incomeTypesResource?.status == Status.ERROR) {
            showMessage(failedIncomeTypeMessage)
        }
    }

    LaunchedEffect(transferResource?.status, transferRequestKey) {
        when (transferResource?.status) {
            Status.SUCCESS -> {
                showMessage(transferSuccessMessage)
                refreshKey += 1
                transferLiveData = null
            }
            Status.ERROR -> {
                showMessage(transferErrorMessage)
                transferLiveData = null
            }
            else -> Unit
        }
    }

    LaunchedEffect(addIncomeResource?.status, addIncomeRequestKey) {
        when (addIncomeResource?.status) {
            Status.SUCCESS -> {
                showMessage(incomeSuccessMessage)
                refreshKey += 1
                addIncomeLiveData = null
            }
            Status.ERROR -> {
                showMessage(incomeErrorMessage)
                addIncomeLiveData = null
            }
            else -> Unit
        }
    }

    val operations = operationsResource?.data ?: emptyList()
    // Dates are yyyy-MM-dd, so they sort as text. The server order is kept within a day.
    val operationsByDay = operations.groupBy { it.date }.toSortedMap(reverseOrder())
    val isLoading = operationsResource?.status == Status.LOADING ||
        incomeTypesResource?.status == Status.LOADING ||
        transferResource?.status == Status.LOADING ||
        addIncomeResource?.status == Status.LOADING

    Scaffold(
        scaffoldState = scaffoldState,
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { showActions = true }) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(id = R.string.add_action)
                    )
                }
                DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                    DropdownMenuItem(onClick = {
                        showActions = false
                        onOpenOutcomeRegister()
                    }) {
                        Text(text = stringResource(id = R.string.add_invoice))
                    }
                    DropdownMenuItem(onClick = {
                        showActions = false
                        showIncomeDialog = true
                        incomeTypesKey += 1
                    }) {
                        Text(text = stringResource(id = R.string.add_income))
                    }
                    DropdownMenuItem(onClick = {
                        showActions = false
                        showTransferDialog = true
                    }) {
                        Text(text = stringResource(id = R.string.transfer_money))
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                UnifiedMonthSwitcher(
                    labels = monthSwitcherLabels(monthOffset = month),
                    onPrevious = { showMonth(month - 1) },
                    onCurrent = { if (month != 0) showMonth(0) },
                    onNext = { if (month < 0) showMonth(month + 1) }
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // The bottom space keeps the last operation above the floating button.
                    contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = accountName,
                            style = MaterialTheme.typography.h5,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        Card(modifier = Modifier.fillMaxWidth(), elevation = 6.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column {
                                    Text(text = "Saldo", style = MaterialTheme.typography.caption)
                                    Text(
                                        text = shownBalance,
                                        style = MaterialTheme.typography.h5,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    SumColumn(
                                        label = stringResource(id = R.string.income),
                                        value = shownIncome,
                                        color = incomeColor(),
                                        onClick = { onOpenIncomeDetails(shownIncome) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    SumColumn(
                                        label = stringResource(id = R.string.outcome),
                                        value = shownOutcome,
                                        color = outcomeColor(),
                                        onClick = { onOpenOutcomeDetails(shownOutcome) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (operationsResource?.status == Status.SUCCESS && operations.isEmpty()) {
                        item {
                            Text(text = stringResource(id = R.string.operations_empty))
                        }
                    }

                    operationsByDay.forEach { (date, ofDay) ->
                        item(key = "day-$date") {
                            Text(text = formatDay(date), style = MaterialTheme.typography.subtitle2)
                        }
                        items(ofDay, key = { "${it.id}-${it.type}" }) { operation ->
                            AccountOperationCard(
                                operation = operation,
                                onOpenInvoiceDetails = onOpenInvoiceDetails
                            )
                        }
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

    if (showIncomeDialog) {
        val descriptions = incomeTypesResource?.data ?: emptyList()
        var valueText by rememberSaveable { mutableStateOf("0") }
        var selectedYear by rememberSaveable { mutableStateOf(LocalDate.now().year) }
        var selectedMonth by rememberSaveable { mutableStateOf(LocalDate.now().monthValue) }
        var selectedDay by rememberSaveable { mutableStateOf(LocalDate.now().dayOfMonth) }
        var selectedDescription by rememberSaveable(descriptions) {
            mutableStateOf(descriptions.firstOrNull()?.name ?: "")
        }
        var expanded by rememberSaveable { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showIncomeDialog = false },
            title = { Text(text = stringResource(id = R.string.dialog_title_add_account_income)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = accountName, style = MaterialTheme.typography.body1)
                    AndroidView(
                        modifier = Modifier.fillMaxWidth(),
                        factory = { context ->
                            createDialogDatePicker(context).apply {
                                init(selectedYear, selectedMonth - 1, selectedDay) { _, y, m, d ->
                                    selectedYear = y
                                    selectedMonth = m + 1
                                    selectedDay = d
                                }
                            }
                        },
                        update = { picker ->
                            if (picker.year != selectedYear || picker.month != selectedMonth - 1 || picker.dayOfMonth != selectedDay) {
                                picker.updateDate(selectedYear, selectedMonth - 1, selectedDay)
                            }
                        }
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box {
                            OutlinedTextField(
                                value = selectedDescription,
                                onValueChange = {},
                                modifier = Modifier
                                    .fillMaxWidth(),
                                label = { Text(stringResource(id = R.string.label_description)) },
                                readOnly = true,
                                singleLine = true
                            )
                            // The read-only field consumes taps, so they are caught above it.
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { expanded = true }
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            descriptions.forEach { incomeType ->
                                DropdownMenuItem(onClick = {
                                    selectedDescription = incomeType.name
                                    expanded = false
                                }) {
                                    Text(text = incomeType.name)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(id = R.string.label_value)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val raw = valueText.trim()
                        val parsedValue = raw.replace(',', '.').toBigDecimalOrNull()
                        if (parsedValue == null) {
                            Log.w(logTag, "Income value is not parsable to BigDecimal")
                            showMessage(invalidPriceOrAmountMessage)
                            return@TextButton
                        }

                        addIncomeLiveData = onAddIncome(
                            parsedValue,
                            LocalDate.of(selectedYear, selectedMonth, selectedDay),
                            selectedDescription
                        )
                        addIncomeRequestKey += 1
                        showIncomeDialog = false
                    }
                ) {
                    Text(text = stringResource(id = R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showIncomeDialog = false }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            }
        )
    }

    if (showTransferDialog) {
        var valueText by rememberSaveable { mutableStateOf("0") }
        // Null until the user chooses, so the preselection follows the loaded accounts.
        var chosenTargetId by rememberSaveable { mutableStateOf<Int?>(null) }
        val selectedTarget = transferTargets.firstOrNull { it.id == chosenTargetId }
            ?: transferTargets.firstOrNull()
        var expanded by rememberSaveable { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            title = { Text(text = stringResource(id = R.string.dialog_title_transfer_money)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = accountName, style = MaterialTheme.typography.body1)
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(id = R.string.label_value)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box {
                            OutlinedTextField(
                                value = selectedTarget?.name ?: "",
                                onValueChange = {},
                                modifier = Modifier
                                    .fillMaxWidth(),
                                label = { Text(stringResource(id = R.string.label_target_account)) },
                                readOnly = true,
                                singleLine = true
                            )
                            // The read-only field consumes taps, so they are caught above it.
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { expanded = true }
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            transferTargets.forEach { account ->
                                DropdownMenuItem(onClick = {
                                    chosenTargetId = account.id
                                    expanded = false
                                }) {
                                    Text(text = account.name)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val raw = valueText.trim()
                        val target = selectedTarget
                        val parsedValue = raw.replace(',', '.').toBigDecimalOrNull()
                        if (parsedValue == null) {
                            showMessage(invalidPriceOrAmountMessage)
                            return@TextButton
                        }
                        if (target == null) {
                            showMessage(noTargetAccountMessage)
                            return@TextButton
                        }
                        transferLiveData = onTransferMoney(parsedValue, target.id)
                        transferRequestKey += 1
                        showTransferDialog = false
                    }
                ) {
                    Text(text = stringResource(id = R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTransferDialog = false }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SumColumn(
    label: String,
    value: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.caption)
        Text(text = value, color = color, style = MaterialTheme.typography.subtitle1)
    }
}

private fun formatDay(date: String): String =
    runCatching { LocalDate.parse(date).format(dayFormatter) }.getOrDefault(date)

private val dayFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("pl", "PL"))

@Composable
private fun AccountOperationCard(
    operation: AccountOperation,
    onOpenInvoiceDetails: (Long) -> Unit,
) {
    val isOutcome = operation.type == "OUTCOME"
    val fallbackName = stringResource(id = if (isOutcome) R.string.operation_outcome else R.string.operation_income)
    val amountColor = if (isOutcome) outcomeColor() else incomeColor()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isOutcome) Modifier.clickable { onOpenInvoiceDetails(operation.id) } else Modifier),
        elevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Decorative, the sign of the amount says the same.
            Icon(
                imageVector = if (isOutcome) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = amountColor
            )
            Text(
                text = operation.name?.takeUnless { it.isBlank() } ?: fallbackName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.body1
            )
            Text(
                text = (if (isOutcome) "-" else "+") + formatMoney(operation.value.abs()),
                color = amountColor,
                style = MaterialTheme.typography.body1
            )
        }
    }
}
