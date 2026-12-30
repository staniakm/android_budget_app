package com.example.internetapi.ui

import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.internetapi.ui.theme.InternetApiTheme
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LiveData
import com.example.internetapi.R
import com.example.internetapi.api.Resource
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
import java.util.UUID

@AndroidEntryPoint
class DepositActivity : AppCompatActivity() {

    private val depositViewModel: DepositViewModel by viewModels()
    private val accountViewModel: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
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

@Composable
internal fun DepositScreen(depositViewModel: DepositViewModel, accountViewModel: AccountViewModel) {
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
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
    }
    LaunchedEffect(closedResource) {
        closedResource?.data?.let { closedDeposits = it }
    }
    LaunchedEffect(accountsResource) {
        accountsResource?.data?.let { list -> accounts = list.sortedBy { it.name } }
        if (accountsResource?.status == Status.ERROR) {
            showMessage(resources.getString(R.string.error_deposit_accounts, accountsResource.message))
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
    var expandedCards by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var closingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    // Set when the form is opened, so the server saves repeated requests of one form only once.
    // Kept here and not in the form, so it lives as long as showForm does.
    var formKey by rememberSaveable { mutableStateOf("") }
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
                showMessage(resources.getString(R.string.success_deposit_created))
            }
            Status.ERROR -> {
                createLiveData = null
                refreshKey += 1
                formError = resources.getString(R.string.error_deposit_create, createResource.message)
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
                showMessage(resources.getString(R.string.error_deposit_update, updateResource.message))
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
                        resources.getString(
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
                closeError = resources.getString(R.string.error_deposit_close, closeResource.message)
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!showForm && selectedTab == 0) {
                val addLabel = stringResource(id = R.string.deposit_add)
                FloatingActionButton(
                    onClick = {
                        formError = null
                        formKey = UUID.randomUUID().toString()
                        showForm = true
                    },
                    modifier = Modifier.semantics { contentDescription = addLabel }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(id = R.string.add_action)
                    )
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
                            createLiveData = depositViewModel.createDeposit(request, formKey)
                        }
                    }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        listOf(R.string.deposits_active, R.string.deposits_closed).forEachIndexed { index, label ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                text = { Text(text = stringResource(id = label)) }
                            )
                        }
                    }
                    if (selectedTab == 0) {
                        InvestmentList(
                            items = deposits,
                            emptyMessage = R.string.deposits_empty_active,
                            key = { it.id },
                            error = depositsResource?.takeIf { it.status == Status.ERROR }
                                ?.let { stringResource(R.string.error_deposit_load, it.message.toString()) },
                            onRetry = { refreshKey += 1 }
                        ) {
                            val cardKey = it.id.toString()
                            ActiveDepositCard(
                                expanded = cardKey in expandedCards,
                                onToggleDetails = {
                                    expandedCards = ArrayList(if (cardKey in expandedCards) expandedCards - cardKey else expandedCards + cardKey)
                                },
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
                        InvestmentList(
                            items = closedDeposits,
                            emptyMessage = R.string.deposits_empty_closed,
                            key = { it.id },
                            error = closedResource?.takeIf { it.status == Status.ERROR }
                                ?.let { stringResource(R.string.error_deposit_load, it.message.toString()) },
                            onRetry = { refreshKey += 1 }
                        ) {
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

@Composable
private fun DepositHeader(name: String, accountName: String?, amount: BigDecimal, annualRate: BigDecimal) {
    Text(text = name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    Text(text = stringResource(id = R.string.deposit_summary, amount.asMoney(), formatPercent(annualRate)))
    accountName?.let { LabelValue(R.string.deposit_account, it) }
}

@Composable
private fun ActiveDepositCard(
    deposit: DepositDetails,
    accountName: String,
    enabled: Boolean,
    expanded: Boolean,
    onToggleDetails: () -> Unit,
    onAutoRenewChange: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    InvestmentCard {
        DepositHeader(deposit.name, accountName.takeIf { expanded }, deposit.amount, deposit.annualRate)
        if (!expanded) {
            LabelValue(R.string.deposit_end_date, formatDay(deposit.endDate))
            LabelValue(R.string.deposit_net_at_maturity, deposit.atMaturity.netInterest.asMoney(), bold = true)
        }
        DetailsToggle(expanded, onToggleDetails)
        if (!expanded) return@InvestmentCard
        LabelValue(R.string.deposit_start_date, formatDay(deposit.startDate))
        LabelValue(R.string.deposit_end_date, formatDay(deposit.endDate))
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
        Text(text = stringResource(id = title), style = MaterialTheme.typography.titleSmall)
        Text(text = stringResource(id = R.string.deposit_net_interest), style = MaterialTheme.typography.bodySmall)
        Text(text = netInterest.asMoney(), fontWeight = FontWeight.Bold)
        Text(text = stringResource(id = payoutLabel), style = MaterialTheme.typography.bodySmall)
        Text(text = payout.asMoney())
    }
}

@Composable
private fun ClosedDepositCard(deposit: ClosedDeposit, accountName: String) {
    InvestmentCard {
        DepositHeader(deposit.name, accountName, deposit.amount, deposit.annualRate)
        LabelValue(R.string.deposit_start_date, formatDay(deposit.startDate))
        LabelValue(R.string.deposit_end_date, formatDay(deposit.endDate))
        LabelValue(R.string.deposit_closed_date, formatDay(deposit.closedDate))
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
private fun DepositFormContent(
    accounts: List<Account>,
    enabled: Boolean,
    error: String?,
    onError: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: (CreateDepositRequest) -> Unit
) {
    val resources = LocalResources.current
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
            .padding(InvestmentDefaults.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(InvestmentDefaults.ItemSpacing)
    ) {
        Text(text = stringResource(id = R.string.deposit_add), style = MaterialTheme.typography.headlineSmall)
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
        Text(text = stringResource(id = R.string.deposit_deduct_hint), style = MaterialTheme.typography.bodySmall)

        error?.let { Text(text = it, color = MaterialTheme.colorScheme.error) }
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
                        is DepositInput.Invalid -> onError(resources.getString(input.message))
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
private fun CloseDepositDialog(
    deposit: DepositDetails,
    enabled: Boolean,
    error: String?,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (CloseDepositRequest) -> Unit
) {
    val resources = LocalResources.current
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
                verticalArrangement = Arrangement.spacedBy(InvestmentDefaults.LineSpacing)
            ) {
                LabelValue(R.string.deposit_gross_interest, deposit.ifClosedToday.grossInterest.asMoney())
                LabelValue(R.string.deposit_tax, deposit.ifClosedToday.tax.asMoney())
                LabelValue(R.string.deposit_net_interest, deposit.ifClosedToday.netInterest.asMoney())
                LabelValue(R.string.deposit_returned, deposit.ifClosedToday.payout.asMoney(), bold = true)
                LabelValue(R.string.deposit_lost, deposit.lostNetInterest.asMoney(), bold = true)
                Text(
                    text = stringResource(id = R.string.deposit_close_bank_hint),
                    style = MaterialTheme.typography.bodySmall
                )
                DecimalField(R.string.deposit_bank_interest, bankInterest, enabled) { bankInterest = it }
                DecimalField(R.string.deposit_bank_tax, bankTax, enabled) { bankTax = it }
                error?.let { Text(text = it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when (val input = closeDepositInput(bankInterest, bankTax)) {
                        is DepositInput.Valid -> onConfirm(input.value)
                        is DepositInput.Invalid -> onError(resources.getString(input.message))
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
