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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.MaterialTheme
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
import com.example.internetapi.models.BondType
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.Status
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
    val isCreating = createLiveData != null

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

    val isLoading = isCreating ||
        listOf(bondsResource, accountsResource).any { it?.status == Status.LOADING }

    Scaffold(
        scaffoldState = scaffoldState,
        floatingActionButton = {
            if (!showForm) {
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
                // Callbacks read createLiveData, because isCreating is stale until the next recomposition.
                BackHandler { if (createLiveData == null) showForm = false }
                BondFormContent(
                    accounts = accounts,
                    enabled = !isCreating,
                    error = formError,
                    onError = { formError = it },
                    onCancel = { if (createLiveData == null) showForm = false },
                    onSubmit = { request ->
                        if (createLiveData == null) {
                            formError = null
                            createLiveData = bondViewModel.createBond(request)
                        }
                    }
                )
            } else {
                InvestmentList(items = bonds, emptyMessage = R.string.bonds_empty, key = { it.id }) {
                    BondCard(bond = it, accountName = accountName(accounts, it.accountId))
                }
            }

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun BondCard(bond: BondDetails, accountName: String) {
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
    }
}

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
