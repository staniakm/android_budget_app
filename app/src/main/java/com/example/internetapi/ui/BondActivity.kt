package com.example.internetapi.ui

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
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
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondRedemption
import com.example.internetapi.models.BondType
import com.example.internetapi.models.BondValuation
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.Status
import com.example.internetapi.models.UpdateBondRatesRequest
import com.example.internetapi.ui.viewModel.AccountViewModel
import com.example.internetapi.ui.viewModel.BondViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

private const val DEFAULT_PURCHASE_PRICE = "100,00"

@AndroidEntryPoint
class BondActivity : AppCompatActivity() {

    private val bondViewModel: BondViewModel by viewModels()
    private val accountViewModel: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colors.background
                ) {
                    BondScreen(bondViewModel, accountViewModel)
                }
            }
        }
    }
}

object BondTestTags {
    const val Form = "bondForm"
    const val TypeSelector = "bondTypeSelector"
    const val AccountSelector = "bondAccountSelector"
    const val Deduct = "bondDeduct"
    const val RatesForm = "bondRatesForm"
    const val RatesConfirm = "bondRatesConfirm"

    fun rateField(period: Int) = "bondRate$period"
}

@Composable
internal fun BondScreen(bondViewModel: BondViewModel, accountViewModel: AccountViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch { scaffoldState.snackbarHostState.showSnackbar(message) }
    }

    var refreshKey by rememberSaveable { mutableStateOf(0) }
    val bondsResource = observeResource(remember(refreshKey) { bondViewModel.getBonds() })
    val accountsResource = observeResource(remember(refreshKey) { accountViewModel.getAccounts() })

    // The last loaded data stays visible while a refresh is running. Null means not loaded yet.
    var bonds by remember { mutableStateOf<List<BondDetails>?>(null) }
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }

    LaunchedEffect(bondsResource) {
        bondsResource?.data?.let { bonds = it }
        if (bondsResource?.status == Status.ERROR) {
            showMessage(context.getString(R.string.error_bond_load, bondsResource.message))
        }
    }
    LaunchedEffect(accountsResource) {
        accountsResource?.data?.let { list -> accounts = list.sortedBy { it.name } }
        if (accountsResource?.status == Status.ERROR) {
            showMessage(context.getString(R.string.error_deposit_accounts, accountsResource.message))
        }
    }

    // The server may change bonds by itself while the screen is in the background.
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

    var showForm by rememberSaveable { mutableStateOf(false) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    var createLiveData by remember { mutableStateOf<LiveData<Resource<BondDetails>>?>(null) }
    val createResource = observeResource(createLiveData)

    var ratesBondId by rememberSaveable { mutableStateOf<Long?>(null) }
    var ratesError by rememberSaveable { mutableStateOf<String?>(null) }
    var ratesLiveData by remember { mutableStateOf<LiveData<Resource<BondDetails>>?>(null) }
    val ratesResource = observeResource(ratesLiveData)

    // Callbacks must call this instead of reading isMutating, which is stale until the next recomposition.
    fun hasPendingMutation() = createLiveData != null || ratesLiveData != null
    val isMutating = hasPendingMutation()

    // Lists are also reloaded after an error: the request may have reached the server.
    LaunchedEffect(createLiveData, createResource?.status) {
        when (createResource?.status) {
            Status.SUCCESS -> {
                createLiveData = null
                showForm = false
                refreshKey += 1
                showMessage(context.getString(R.string.success_bond_created))
            }
            Status.ERROR -> {
                createLiveData = null
                refreshKey += 1
                formError = context.getString(R.string.error_bond_create, createResource.message)
            }
            else -> Unit
        }
    }

    LaunchedEffect(ratesLiveData, ratesResource?.status) {
        when (ratesResource?.status) {
            Status.SUCCESS -> {
                ratesLiveData = null
                ratesBondId = null
                ratesResource.data?.let { updated ->
                    bonds = bonds?.map { if (it.id == updated.id) updated else it }
                }
                refreshKey += 1
                showMessage(context.getString(R.string.success_bond_rates))
            }
            Status.ERROR -> {
                ratesLiveData = null
                refreshKey += 1
                ratesError = context.getString(R.string.error_bond_rates, ratesResource.message)
            }
            else -> Unit
        }
    }

    // The rates form is gone together with its bond, so its error has to be shown elsewhere.
    // A pending request is waited for, because it may still bring an error to show.
    LaunchedEffect(bonds, ratesError, ratesLiveData) {
        if (ratesLiveData == null && ratesBondId != null && bonds?.none { it.id == ratesBondId } == true) {
            ratesBondId = null
            ratesError?.let { showMessage(it) }
            ratesError = null
        }
    }

    val ratesBond = bonds?.firstOrNull { it.id == ratesBondId }
    // Kept here, because the list is not composed while a form is open.
    val listState = rememberLazyListState()
    val isLoading = isMutating ||
        listOf(bondsResource, accountsResource).any { it?.status == Status.LOADING }

    Scaffold(
        scaffoldState = scaffoldState,
        floatingActionButton = {
            if (!showForm && ratesBond == null) {
                val addLabel = stringResource(id = R.string.bond_add)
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
                BondFormContent(
                    accounts = accounts,
                    enabled = !isMutating,
                    error = formError,
                    onError = { formError = it },
                    onCancel = { if (!hasPendingMutation()) showForm = false },
                    onSubmit = { request ->
                        if (!hasPendingMutation()) {
                            formError = null
                            createLiveData = bondViewModel.createBond(request)
                        }
                    }
                )
            } else if (ratesBond != null) {
                BackHandler { if (!hasPendingMutation()) ratesBondId = null }
                RatesFormContent(
                    bond = ratesBond,
                    enabled = !isMutating,
                    error = ratesError,
                    onError = { ratesError = it },
                    onCancel = { if (!hasPendingMutation()) ratesBondId = null },
                    onSubmit = { request ->
                        if (!hasPendingMutation()) {
                            ratesError = null
                            ratesLiveData = bondViewModel.updateRates(ratesBond.id, request)
                        }
                    }
                )
            } else {
                InvestmentList(
                    items = bonds,
                    emptyMessage = R.string.bonds_empty,
                    key = { it.id },
                    state = listState
                ) {
                    BondCard(
                        bond = it,
                        accountName = accountName(accounts, it.accountId),
                        enabled = !isMutating,
                        onEditRates = {
                            ratesError = null
                            ratesBondId = it.id
                        }
                    )
                }
            }

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun BondCard(bond: BondDetails, accountName: String, enabled: Boolean, onEditRates: () -> Unit) {
    InvestmentCard {
        Text(text = bond.series, style = MaterialTheme.typography.h6, fontWeight = FontWeight.SemiBold)
        Text(text = stringResource(id = R.string.bond_summary, bond.quantity, bond.nominalValue.asMoney()))
        LabelValue(R.string.deposit_account, accountName)
        LabelValue(R.string.bond_purchase_price, bond.purchasePrice.asMoney())
        LabelValue(R.string.bond_purchase_date, bond.purchaseDate)
        LabelValue(R.string.bond_maturity_date, bond.maturityDate)
        LabelValue(R.string.bond_current_rate, currentRate(bond))
        bond.margin?.let { LabelValue(R.string.bond_margin, percent(it)) }
        bond.earlyRedemptionFee?.let { LabelValue(R.string.bond_fee, it.asMoney()) }
        ValuationRows(bond.valuation)
        bond.valuation.ifRedeemedToday?.let { RedemptionRows(it) }
        if (bond.editablePeriods(LocalDate.now()).isNotEmpty()) {
            OutlinedButton(onClick = onEditRates, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(id = R.string.bond_edit_rates))
            }
        }
    }
}

@Composable
private fun ValuationRows(valuation: BondValuation) {
    LabelValue(
        label = if (valuation.estimated) R.string.bond_current_value_estimated else R.string.bond_current_value,
        value = valuation.currentValue.asMoney(),
        bold = true
    )
    LabelValue(R.string.bond_accrued, valuation.accruedInterest.asMoney())
    if (valuation.estimated) {
        Text(text = stringResource(id = R.string.bond_estimated_hint), style = MaterialTheme.typography.caption)
    }
}

@Composable
private fun RedemptionRows(redemption: BondRedemption) {
    Text(text = stringResource(id = R.string.bond_if_redeemed_today), style = MaterialTheme.typography.subtitle2)
    if (!redemption.available) {
        Text(
            text = stringResource(id = R.string.bond_redemption_unavailable),
            style = MaterialTheme.typography.caption
        )
    }
    LabelValue(R.string.bond_deduction, redemption.deduction.asMoney())
    LabelValue(R.string.bond_gross_profit, redemption.grossProfit.asMoney())
    LabelValue(R.string.deposit_tax, redemption.tax.asMoney())
    LabelValue(R.string.deposit_net_interest, redemption.netProfit.asMoney(), bold = true)
    LabelValue(R.string.bond_payout, redemption.payout.asMoney())
}

/** Not a dialog: a Material dialog breaks when its content is taller than the screen. */
@Composable
private fun RatesFormContent(
    bond: BondDetails,
    enabled: Boolean,
    error: String?,
    onError: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: (UpdateBondRatesRequest) -> Unit
) {
    val context = LocalContext.current
    // Only fields touched by the user, by period number. A HashMap can be saved in the instance state.
    var texts by rememberSaveable(key = "bondRates${bond.id}") { mutableStateOf(HashMap<Int, String>()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(BondTestTags.RatesForm)
            .padding(InvestmentDefaults.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(InvestmentDefaults.ItemSpacing)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(InvestmentDefaults.ItemSpacing)
        ) {
            Text(
                text = stringResource(id = R.string.bond_rates_title, bond.series),
                style = MaterialTheme.typography.h5
            )
            Text(text = stringResource(id = R.string.bond_rates_hint), style = MaterialTheme.typography.caption)
            bond.editablePeriods(LocalDate.now()).forEach { period ->
                DecimalField(
                    label = stringResource(id = R.string.bond_rate_period, period.number, period.startDate),
                    value = texts[period.number] ?: savedRateText(period),
                    enabled = enabled,
                    modifier = Modifier.testTag(BondTestTags.rateField(period.number))
                ) { texts = HashMap(texts).apply { put(period.number, it) } }
            }
        }
        // Outside the scrolled part, so the error and the buttons are always visible.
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
                    when (val input = bondRatesInput(bond, LocalDate.now(), texts)) {
                        is DepositInput.Valid -> onSubmit(input.value)
                        is DepositInput.Invalid -> onError(context.getString(input.message))
                    }
                },
                enabled = enabled,
                modifier = Modifier.testTag(BondTestTags.RatesConfirm)
            ) {
                Text(text = stringResource(id = R.string.save))
            }
        }
    }
}

private fun savedRateText(period: BondPeriod): String =
    period.annualRate?.stripTrailingZeros()?.toPlainString()?.replace('.', ',').orEmpty()

@Composable
private fun currentRate(bond: BondDetails): String {
    val period = bond.currentPeriod(LocalDate.now()) ?: return stringResource(id = R.string.bond_matured)
    return period.annualRate?.let { percent(it) } ?: stringResource(id = R.string.bond_rate_missing)
}

@Composable
private fun percent(value: BigDecimal): String = stringResource(id = R.string.bond_percent, formatPercent(value))

@Composable
private fun BondFormContent(
    accounts: List<Account>,
    enabled: Boolean,
    error: String?,
    onError: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: (CreateBondRequest) -> Unit
) {
    val context = LocalContext.current
    var accountId by rememberSaveable { mutableStateOf<Int?>(null) }
    var type by rememberSaveable { mutableStateOf<BondType?>(null) }
    var quantity by rememberSaveable { mutableStateOf("") }
    var purchasePrice by rememberSaveable { mutableStateOf(DEFAULT_PURCHASE_PRICE) }
    var firstPeriodRate by rememberSaveable { mutableStateOf("") }
    var margin by rememberSaveable { mutableStateOf("") }
    var earlyRedemptionFee by rememberSaveable { mutableStateOf("") }
    var purchaseDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var deductFromAccount by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(BondTestTags.Form)
            .verticalScroll(rememberScrollState())
            .padding(InvestmentDefaults.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(InvestmentDefaults.ItemSpacing)
    ) {
        Text(text = stringResource(id = R.string.bond_add), style = MaterialTheme.typography.h5)
        AccountSelector(
            accounts = accounts,
            selectedId = accountId,
            enabled = enabled,
            onSelect = { accountId = it },
            modifier = Modifier.testTag(BondTestTags.AccountSelector)
        )
        OptionSelector(
            label = R.string.bond_type,
            options = BondType.values().toList(),
            selected = type,
            text = { it.name },
            enabled = enabled,
            onSelect = { type = it },
            modifier = Modifier.testTag(BondTestTags.TypeSelector)
        )
        DecimalField(R.string.bond_quantity, quantity, enabled) { quantity = it }
        DecimalField(R.string.bond_purchase_price, purchasePrice, enabled) { purchasePrice = it }
        bondPurchaseAmount(quantity, purchasePrice)?.let {
            LabelValue(R.string.bond_purchase_amount, it.asMoney(), bold = true)
        }
        DecimalField(R.string.bond_first_rate, firstPeriodRate, enabled) { firstPeriodRate = it }
        if (type?.hasMargin == true) {
            DecimalField(R.string.bond_margin, margin, enabled) { margin = it }
        }
        if (type?.hasEarlyRedemptionFee == true) {
            DecimalField(R.string.bond_fee, earlyRedemptionFee, enabled) { earlyRedemptionFee = it }
        }
        DateRow(
            label = R.string.bond_purchase_date,
            date = purchaseDate,
            placeholder = R.string.deposit_today,
            enabled = enabled,
            initial = LocalDate.now(),
            max = LocalDate.now(),
            onSelect = { purchaseDate = it }
        )
        SwitchRow(
            label = R.string.deposit_deduct,
            checked = deductFromAccount,
            enabled = enabled,
            onCheckedChange = { deductFromAccount = it },
            modifier = Modifier.testTag(BondTestTags.Deduct)
        )
        Text(text = stringResource(id = R.string.bond_deduct_hint), style = MaterialTheme.typography.caption)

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
                    val form = BondForm(
                        accountId = accountId,
                        type = type,
                        quantity = quantity,
                        purchasePrice = purchasePrice,
                        firstPeriodRate = firstPeriodRate,
                        margin = margin,
                        earlyRedemptionFee = earlyRedemptionFee,
                        purchaseDate = purchaseDate,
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
