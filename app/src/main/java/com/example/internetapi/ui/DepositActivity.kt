package com.example.internetapi.ui

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.Card
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.material.Switch
import androidx.compose.material.Tab
import androidx.compose.material.TabRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LiveData
import com.example.internetapi.R
import com.example.internetapi.api.Resource
import com.example.internetapi.config.MoneyFormatter
import com.example.internetapi.models.Account
import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.ClosedDeposit
import com.example.internetapi.models.CreateDepositRequest
import com.example.internetapi.models.DepositDetails
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.AccountViewModel
import com.example.internetapi.ui.viewModel.DepositViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

@AndroidEntryPoint
class DepositActivity : AppCompatActivity() {

    private val depositViewModel: DepositViewModel by viewModels()
    private val accountViewModel: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colors.background
                ) {
                    DepositScreen(depositViewModel, accountViewModel)
                }
            }
        }
    }
}

object DepositTestTags {
    const val Form = "depositForm"
    const val CloseConfirm = "depositCloseConfirm"
    const val AutoRenew = "depositAutoRenew"
}

private object DepositDefaults {
    val ScreenPadding = 16.dp
    val ItemSpacing = 12.dp
    val CardPadding = 16.dp
    val LineSpacing = 6.dp
    val FabSpace = 88.dp
}

@Composable
internal fun DepositScreen(depositViewModel: DepositViewModel, accountViewModel: AccountViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch { scaffoldState.snackbarHostState.showSnackbar(message) }
    }

    var refreshKey by rememberSaveable { mutableStateOf(0) }
    val depositsResource = observeResource(remember(refreshKey) { depositViewModel.getDeposits() })
    val closedResource = observeResource(remember(refreshKey) { depositViewModel.getClosedDeposits() })
    val accountsResource = observeResource(remember(refreshKey) { accountViewModel.getAccounts() })

    // The last loaded data stays visible while a refresh is running. Null means not loaded yet.
    var deposits by remember { mutableStateOf<List<DepositDetails>?>(null) }
    var closedDeposits by remember { mutableStateOf<List<ClosedDeposit>?>(null) }
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }

    LaunchedEffect(depositsResource) {
        depositsResource?.data?.let { deposits = it }
        if (depositsResource?.status == Status.ERROR) {
            showMessage(context.getString(R.string.error_deposit_load, depositsResource.message))
        }
    }
    LaunchedEffect(closedResource) {
        closedResource?.data?.let { closedDeposits = it }
        if (closedResource?.status == Status.ERROR) {
            showMessage(context.getString(R.string.error_deposit_load, closedResource.message))
        }
    }
    LaunchedEffect(accountsResource) {
        accountsResource?.data?.let { list -> accounts = list.sortedBy { it.name } }
        if (accountsResource?.status == Status.ERROR) {
            showMessage(context.getString(R.string.error_deposit_accounts, accountsResource.message))
        }
    }

    // The server settles deposits by itself, so data may change while the screen is in the background.
    DisposableEffect(lifecycleOwner) {
        var initialResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!initialResume) refreshKey += 1
                initialResume = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var closingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    var closeError by rememberSaveable { mutableStateOf<String?>(null) }

    var createLiveData by remember { mutableStateOf<LiveData<Resource<DepositDetails>>?>(null) }
    var updateLiveData by remember { mutableStateOf<LiveData<Resource<DepositDetails>>?>(null) }
    var closeLiveData by remember { mutableStateOf<LiveData<Resource<ClosedDeposit>>?>(null) }
    val createResource = observeResource(createLiveData)
    val updateResource = observeResource(updateLiveData)
    val closeResource = observeResource(closeLiveData)

    // Callbacks must call this instead of reading isMutating, which is stale until the next recomposition.
    fun hasPendingMutation() = createLiveData != null || updateLiveData != null || closeLiveData != null
    val isMutating = hasPendingMutation()

    // Lists are also reloaded after an error: the request may have reached the server.
    LaunchedEffect(createLiveData, createResource?.status) {
        when (createResource?.status) {
            Status.SUCCESS -> {
                createLiveData = null
                showForm = false
                selectedTab = 0
                refreshKey += 1
                showMessage(context.getString(R.string.success_deposit_created))
            }
            Status.ERROR -> {
                createLiveData = null
                refreshKey += 1
                formError = context.getString(R.string.error_deposit_create, createResource.message)
            }
            else -> Unit
        }
    }
    LaunchedEffect(updateLiveData, updateResource?.status) {
        when (updateResource?.status) {
            Status.SUCCESS -> {
                updateLiveData = null
                updateResource.data?.let { updated ->
                    deposits = deposits?.map { if (it.id == updated.id) updated else it }
                }
            }
            Status.ERROR -> {
                updateLiveData = null
                refreshKey += 1
                showMessage(context.getString(R.string.error_deposit_update, updateResource.message))
            }
            else -> Unit
        }
    }
    LaunchedEffect(closeLiveData, closeResource?.status) {
        when (closeResource?.status) {
            Status.SUCCESS -> {
                closeLiveData = null
                closingId = null
                refreshKey += 1
                closeResource.data?.let {
                    showMessage(
                        context.getString(
                            R.string.success_deposit_closed,
                            it.netInterest.asMoney(),
                            it.payout.asMoney()
                        )
                    )
                }
            }
            Status.ERROR -> {
                closeLiveData = null
                refreshKey += 1
                closeError = context.getString(R.string.error_deposit_close, closeResource.message)
            }
            else -> Unit
        }
    }

    // The dialog is gone together with its deposit, so its error has to be shown elsewhere.
    LaunchedEffect(deposits, closeError) {
        if (closingId != null && deposits?.none { it.id == closingId } == true) {
            closingId = null
            closeError?.let { showMessage(it) }
            closeError = null
        }
    }

    val isLoading = isMutating ||
        listOf(depositsResource, closedResource, accountsResource).any { it?.status == Status.LOADING }

    Scaffold(
        scaffoldState = scaffoldState,
        floatingActionButton = {
            if (!showForm && selectedTab == 0) {
                val addLabel = stringResource(id = R.string.deposit_add)
                FloatingActionButton(
                    onClick = {
                        formError = null
                        showForm = true
                    },
                    modifier = Modifier.semantics { contentDescription = addLabel }
                ) {
                    Text(text = "+")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showForm) {
                BackHandler { if (!hasPendingMutation()) showForm = false }
                DepositFormContent(
                    accounts = accounts,
                    enabled = !isMutating,
                    error = formError,
                    onError = { formError = it },
                    onCancel = { showForm = false },
                    onSubmit = { request ->
                        if (!hasPendingMutation()) {
                            formError = null
                            createLiveData = depositViewModel.createDeposit(request)
                        }
                    }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(selectedTabIndex = selectedTab) {
                        listOf(R.string.deposits_active, R.string.deposits_closed).forEachIndexed { index, label ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                text = { Text(text = stringResource(id = label)) }
                            )
                        }
                    }
                    if (selectedTab == 0) {
                        DepositList(items = deposits, emptyMessage = R.string.deposits_empty_active, key = { it.id }) {
                            ActiveDepositCard(
                                deposit = it,
                                accountName = accountName(accounts, it.accountId),
                                enabled = !isMutating,
                                onAutoRenewChange = { autoRenew ->
                                    if (!hasPendingMutation()) updateLiveData = depositViewModel.updateAutoRenew(it.id, autoRenew)
                                },
                                onClose = {
                                    closeError = null
                                    closingId = it.id
                                }
                            )
                        }
                    } else {
                        DepositList(items = closedDeposits, emptyMessage = R.string.deposits_empty_closed, key = { it.id }) {
                            ClosedDepositCard(deposit = it, accountName = accountName(accounts, it.accountId))
                        }
                    }
                }
            }

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }

    deposits?.firstOrNull { it.id == closingId }?.let { deposit ->
        CloseDepositDialog(
            deposit = deposit,
            enabled = !isMutating,
            error = closeError,
            onError = { closeError = it },
            onDismiss = { if (!hasPendingMutation()) closingId = null },
            onConfirm = { request ->
                if (!hasPendingMutation()) {
                    closeError = null
                    closeLiveData = depositViewModel.closeDeposit(deposit.id, request)
                }
            }
        )
    }
}

private fun BigDecimal.asMoney(): String = MoneyFormatter.df.format(this)

@Composable
private fun accountName(accounts: List<Account>, accountId: Int): String =
    accounts.firstOrNull { it.id == accountId }?.name
        ?: stringResource(id = R.string.deposit_account_unknown, accountId)

@Composable
private fun <T> DepositList(
    items: List<T>?,
    emptyMessage: Int,
    key: (T) -> Any,
    card: @Composable (T) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = DepositDefaults.ScreenPadding,
            top = DepositDefaults.ScreenPadding,
            end = DepositDefaults.ScreenPadding,
            bottom = DepositDefaults.FabSpace
        ),
        verticalArrangement = Arrangement.spacedBy(DepositDefaults.ItemSpacing)
    ) {
        if (items != null && items.isEmpty()) {
            item { Text(text = stringResource(id = emptyMessage)) }
        }
        items(items.orEmpty(), key = key) { card(it) }
    }
}

@Composable
private fun DepositCard(content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), elevation = 6.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(DepositDefaults.CardPadding),
            verticalArrangement = Arrangement.spacedBy(DepositDefaults.LineSpacing)
        ) {
            content()
        }
    }
}

@Composable
private fun DepositHeader(name: String, accountName: String, amount: BigDecimal, annualRate: BigDecimal) {
    Text(text = name, style = MaterialTheme.typography.h6, fontWeight = FontWeight.SemiBold)
    Text(text = stringResource(id = R.string.deposit_summary, amount.asMoney(), formatPercent(annualRate)))
    LabelValue(R.string.deposit_account, accountName)
}

@Composable
private fun LabelValue(label: Int, value: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = stringResource(id = label), modifier = Modifier.weight(1f), fontWeight = weight)
        Text(text = value, fontWeight = weight, textAlign = TextAlign.End)
    }
}

@Composable
private fun ActiveDepositCard(
    deposit: DepositDetails,
    accountName: String,
    enabled: Boolean,
    onAutoRenewChange: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    DepositCard {
        DepositHeader(deposit.name, accountName, deposit.amount, deposit.annualRate)
        LabelValue(R.string.deposit_start_date, deposit.startDate)
        LabelValue(R.string.deposit_end_date, deposit.endDate)
        LabelValue(R.string.deposit_accrued, deposit.accruedInterest.asMoney())

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfitColumn(
                title = R.string.deposit_at_maturity,
                netInterest = deposit.atMaturity.netInterest,
                payoutLabel = R.string.deposit_total,
                payout = deposit.atMaturity.payout,
                modifier = Modifier.weight(1f)
            )
            ProfitColumn(
                title = R.string.deposit_if_closed_today,
                netInterest = deposit.ifClosedToday.netInterest,
                payoutLabel = R.string.deposit_returned,
                payout = deposit.ifClosedToday.payout,
                modifier = Modifier.weight(1f)
            )
        }
        LabelValue(R.string.deposit_lost, deposit.lostNetInterest.asMoney(), bold = true)

        SwitchRow(
            label = R.string.deposit_auto_renew,
            checked = deposit.autoRenew,
            enabled = enabled,
            onCheckedChange = onAutoRenewChange,
            modifier = Modifier.testTag(DepositTestTags.AutoRenew)
        )
        OutlinedButton(onClick = onClose, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(text = stringResource(id = R.string.deposit_close))
        }
    }
}

@Composable
private fun ProfitColumn(
    title: Int,
    netInterest: BigDecimal,
    payoutLabel: Int,
    payout: BigDecimal,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(text = stringResource(id = title), style = MaterialTheme.typography.subtitle2)
        Text(text = stringResource(id = R.string.deposit_net_interest), style = MaterialTheme.typography.caption)
        Text(text = netInterest.asMoney(), fontWeight = FontWeight.Bold)
        Text(text = stringResource(id = payoutLabel), style = MaterialTheme.typography.caption)
        Text(text = payout.asMoney())
    }
}

@Composable
private fun ClosedDepositCard(deposit: ClosedDeposit, accountName: String) {
    DepositCard {
        DepositHeader(deposit.name, accountName, deposit.amount, deposit.annualRate)
        LabelValue(R.string.deposit_start_date, deposit.startDate)
        LabelValue(R.string.deposit_end_date, deposit.endDate)
        LabelValue(R.string.deposit_closed_date, deposit.closedDate)
        LabelValue(R.string.deposit_gross_interest, deposit.grossInterest.asMoney())
        LabelValue(R.string.deposit_tax, deposit.tax.asMoney())
        LabelValue(R.string.deposit_net_interest, deposit.netInterest.asMoney(), bold = true)
        LabelValue(R.string.deposit_total, deposit.payout.asMoney())
        Text(
            text = stringResource(
                id = if (deposit.renewedDepositId != null) R.string.deposit_renewed else R.string.deposit_paid_out
            ),
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SwitchRow(
    label: Int,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = stringResource(id = label), modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled, modifier = modifier)
    }
}

@Composable
private fun DepositFormContent(
    accounts: List<Account>,
    enabled: Boolean,
    error: String?,
    onError: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: (CreateDepositRequest) -> Unit
) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var accountId by rememberSaveable { mutableStateOf<Int?>(null) }
    var amount by rememberSaveable { mutableStateOf("") }
    var annualRate by rememberSaveable { mutableStateOf("") }
    var earlyPercent by rememberSaveable { mutableStateOf("") }
    var startDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var endDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var autoRenew by rememberSaveable { mutableStateOf(false) }
    var deductFromAccount by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(DepositTestTags.Form)
            .verticalScroll(rememberScrollState())
            .padding(DepositDefaults.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(DepositDefaults.ItemSpacing)
    ) {
        Text(text = stringResource(id = R.string.deposit_add), style = MaterialTheme.typography.h5)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            label = { Text(text = stringResource(id = R.string.deposit_name)) }
        )
        AccountSelector(accounts = accounts, selectedId = accountId, enabled = enabled, onSelect = { accountId = it })
        DecimalField(R.string.deposit_amount, amount, enabled) { amount = it }
        DecimalField(R.string.deposit_rate, annualRate, enabled) { annualRate = it }
        DecimalField(R.string.deposit_early_percent, earlyPercent, enabled) { earlyPercent = it }
        DateRow(
            label = R.string.deposit_start_date,
            date = startDate,
            placeholder = R.string.deposit_today,
            enabled = enabled,
            initial = LocalDate.now(),
            max = LocalDate.now(),
            onSelect = { startDate = it }
        )
        DateRow(
            label = R.string.deposit_end_date,
            date = endDate,
            placeholder = R.string.deposit_choose,
            enabled = enabled,
            initial = LocalDate.now().plusMonths(3),
            min = LocalDate.now().plusDays(1),
            onSelect = { endDate = it }
        )
        SwitchRow(R.string.deposit_auto_renew, autoRenew, enabled, { autoRenew = it })
        SwitchRow(R.string.deposit_deduct, deductFromAccount, enabled, { deductFromAccount = it })
        Text(text = stringResource(id = R.string.deposit_deduct_hint), style = MaterialTheme.typography.caption)

        error?.let { Text(text = it, color = MaterialTheme.colors.error) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
        ) {
            TextButton(onClick = onCancel, enabled = enabled) {
                Text(text = stringResource(id = R.string.cancel))
            }
            Button(
                onClick = {
                    val form = DepositForm(
                        name = name,
                        accountId = accountId,
                        amount = amount,
                        annualRate = annualRate,
                        endDate = endDate,
                        startDate = startDate,
                        autoRenew = autoRenew,
                        earlyCloseInterestPercent = earlyPercent,
                        deductFromAccount = deductFromAccount
                    )
                    when (val input = form.toRequest(LocalDate.now())) {
                        is DepositInput.Valid -> onSubmit(input.value)
                        is DepositInput.Invalid -> onError(context.getString(input.message))
                    }
                },
                enabled = enabled
            ) {
                Text(text = stringResource(id = R.string.save))
            }
        }
    }
}

@Composable
private fun AccountSelector(accounts: List<Account>, selectedId: Int?, enabled: Boolean, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.id == selectedId }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = stringResource(id = R.string.deposit_account), modifier = Modifier.weight(1f))
        Box {
            OutlinedButton(onClick = { expanded = true }, enabled = enabled && accounts.isNotEmpty()) {
                Text(text = selected?.let { accountOption(it) } ?: stringResource(id = R.string.deposit_choose))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                accounts.forEach { account ->
                    DropdownMenuItem(onClick = {
                        onSelect(account.id)
                        expanded = false
                    }) {
                        Text(text = accountOption(account))
                    }
                }
            }
        }
    }
}

@Composable
private fun accountOption(account: Account): String =
    stringResource(id = R.string.deposit_account_option, account.name, account.moneyAmount.asMoney())

@Composable
private fun DecimalField(label: Int, value: String, enabled: Boolean, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        label = { Text(text = stringResource(id = label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}

@Composable
private fun DateRow(
    label: Int,
    date: LocalDate?,
    placeholder: Int,
    enabled: Boolean,
    initial: LocalDate,
    onSelect: (LocalDate) -> Unit,
    min: LocalDate? = null,
    max: LocalDate? = null
) {
    val context = LocalContext.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = stringResource(id = label), modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = {
                val shown = date ?: initial
                DatePickerDialog(
                    context,
                    { _, year, month, day -> onSelect(LocalDate.of(year, month + 1, day)) },
                    shown.year,
                    shown.monthValue - 1,
                    shown.dayOfMonth
                ).apply {
                    min?.let { datePicker.minDate = it.toEpochMillis() }
                    max?.let { datePicker.maxDate = it.toEpochMillis() }
                }.show()
            },
            enabled = enabled
        ) {
            Text(text = date?.toString() ?: stringResource(id = placeholder))
        }
    }
}

private fun LocalDate.toEpochMillis(): Long = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

@Composable
private fun CloseDepositDialog(
    deposit: DepositDetails,
    enabled: Boolean,
    error: String?,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (CloseDepositRequest) -> Unit
) {
    val context = LocalContext.current
    var bankInterest by rememberSaveable(deposit.id) { mutableStateOf("") }
    var bankTax by rememberSaveable(deposit.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(id = R.string.deposit_close_title, deposit.name)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(DepositDefaults.LineSpacing)
            ) {
                LabelValue(R.string.deposit_gross_interest, deposit.ifClosedToday.grossInterest.asMoney())
                LabelValue(R.string.deposit_tax, deposit.ifClosedToday.tax.asMoney())
                LabelValue(R.string.deposit_net_interest, deposit.ifClosedToday.netInterest.asMoney())
                LabelValue(R.string.deposit_returned, deposit.ifClosedToday.payout.asMoney(), bold = true)
                LabelValue(R.string.deposit_lost, deposit.lostNetInterest.asMoney(), bold = true)
                Text(
                    text = stringResource(id = R.string.deposit_close_bank_hint),
                    style = MaterialTheme.typography.caption
                )
                DecimalField(R.string.deposit_bank_interest, bankInterest, enabled) { bankInterest = it }
                DecimalField(R.string.deposit_bank_tax, bankTax, enabled) { bankTax = it }
                error?.let { Text(text = it, color = MaterialTheme.colors.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when (val input = closeDepositInput(bankInterest, bankTax)) {
                        is DepositInput.Valid -> onConfirm(input.value)
                        is DepositInput.Invalid -> onError(context.getString(input.message))
                    }
                },
                enabled = enabled,
                modifier = Modifier.testTag(DepositTestTags.CloseConfirm)
            ) {
                Text(text = stringResource(id = R.string.deposit_close))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = enabled) {
                Text(text = stringResource(id = R.string.cancel))
            }
        }
    )
}
