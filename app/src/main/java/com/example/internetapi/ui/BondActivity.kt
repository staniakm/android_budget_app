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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondRedemption
import com.example.internetapi.models.BondType
import com.example.internetapi.models.BondValuation
import com.example.internetapi.models.ClosedBond
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.Status
import com.example.internetapi.models.UpdateBondRatesRequest
import com.example.internetapi.ui.viewModel.AccountViewModel
import com.example.internetapi.ui.viewModel.BondViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

private const val DEFAULT_PURCHASE_PRICE = "100,00"

@AndroidEntryPoint
class BondActivity : AppCompatActivity() {

    private val bondViewModel: BondViewModel by viewModels()
    private val accountViewModel: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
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
    const val RatesWarningConfirm = "bondRatesWarningConfirm"
    const val ActiveTab = "bondActiveTab"
    const val ClosedTab = "bondClosedTab"
    const val RedeemForm = "bondRedeemForm"
    const val RedeemQuantity = "bondRedeemQuantity"
    const val RedeemPrice = "bondRedeemPrice"
    const val RedeemConfirm = "bondRedeemConfirm"
    const val DeleteConfirm = "bondDeleteConfirm"

    fun rateField(period: Int) = "bondRate$period"
}

@Composable
internal fun BondScreen(bondViewModel: BondViewModel, accountViewModel: AccountViewModel) {
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    var refreshKey by rememberSaveable { mutableStateOf(0) }
    val bondsResource = observeResource(remember(refreshKey) { bondViewModel.getBonds() })
    val closedResource = observeResource(remember(refreshKey) { bondViewModel.getClosedBonds() })
    val accountsResource = observeResource(remember(refreshKey) { accountViewModel.getAccounts() })

    // The last loaded data stays visible while a refresh is running. Null means not loaded yet.
    var bonds by remember { mutableStateOf<List<BondDetails>?>(null) }
    var closedBonds by remember { mutableStateOf<List<ClosedBond>?>(null) }
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }
    // The refreshKey of the last successful load of each list.
    var bondsLoadedKey by remember { mutableStateOf<Int?>(null) }
    var closedLoadedKey by remember { mutableStateOf<Int?>(null) }

    // After a failed redemption it may still have been saved, so it must not be repeated until
    // the closed bonds are loaded again. Holds the refreshKey of the first load which counts.
    var redeemBlockedFrom by rememberSaveable { mutableStateOf<Int?>(null) }

    // The key of the observed loads. An effect may run after refreshKey has already changed.
    val loadKey = refreshKey
    LaunchedEffect(bondsResource) {
        bondsResource?.data?.let { bonds = it }
        if (bondsResource?.status == Status.SUCCESS) bondsLoadedKey = loadKey
    }
    LaunchedEffect(closedResource) {
        closedResource?.data?.let { closedBonds = it }
        if (closedResource?.status == Status.SUCCESS) {
            closedLoadedKey = loadKey
            redeemBlockedFrom?.let { if (loadKey >= it) redeemBlockedFrom = null }
        }
    }
    LaunchedEffect(accountsResource) {
        accountsResource?.data?.let { list -> accounts = list.sortedBy { it.name } }
        if (accountsResource?.status == Status.ERROR) {
            showMessage(resources.getString(R.string.error_deposit_accounts, accountsResource.message))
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

    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var expandedCards by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    // A request key is set when a form is opened, so the server saves repeated requests of one form only once.
    // Kept here, because a form is not composed until its data is loaded.
    var formKey by rememberSaveable { mutableStateOf("") }
    var createLiveData by remember { mutableStateOf<LiveData<Resource<BondDetails>>?>(null) }
    val createResource = observeResource(createLiveData)

    var ratesBondId by rememberSaveable { mutableStateOf<Long?>(null) }
    var ratesError by rememberSaveable { mutableStateOf<String?>(null) }
    // Only fields touched by the user, by period number. A HashMap can be saved in the instance state.
    var rateTexts by rememberSaveable { mutableStateOf(HashMap<Int, String>()) }
    var ratesLiveData by remember { mutableStateOf<LiveData<Resource<BondDetails>>?>(null) }
    val ratesResource = observeResource(ratesLiveData)

    // Cards with the payouts shown.
    var expandedPayouts by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    fun togglePayouts(card: String) {
        expandedPayouts = ArrayList(expandedPayouts).apply { if (!remove(card)) add(card) }
    }

    fun openRates(bondId: Long) {
        ratesError = null
        rateTexts = HashMap()
        ratesBondId = bondId
    }

    var redeemBondId by rememberSaveable { mutableStateOf<Long?>(null) }
    var redeemError by rememberSaveable { mutableStateOf<String?>(null) }
    var redeemKey by rememberSaveable { mutableStateOf("") }
    var redeemLiveData by remember { mutableStateOf<LiveData<Resource<ClosedBond>>?>(null) }
    val redeemResource = observeResource(redeemLiveData)

    var deleteBondId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteLiveData by remember { mutableStateOf<LiveData<Resource<Unit>>?>(null) }
    val deleteResource = observeResource(deleteLiveData)

    // Callbacks must call this instead of reading isMutating, which is stale until the next recomposition.
    fun hasPendingMutation() = createLiveData != null || ratesLiveData != null || redeemLiveData != null ||
        deleteLiveData != null
    val isMutating = hasPendingMutation()

    // Lists are also reloaded after an error: the request may have reached the server.
    LaunchedEffect(createLiveData, createResource?.status) {
        when (createResource?.status) {
            Status.SUCCESS -> {
                createLiveData = null
                showForm = false
                selectedTab = 0
                refreshKey += 1
                showMessage(resources.getString(R.string.success_bond_created))
            }
            Status.ERROR -> {
                createLiveData = null
                refreshKey += 1
                formError = resources.getString(R.string.error_bond_create, createResource.message)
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
                    // A bond with no quantity left has just been redeemed.
                    bonds = bonds
                        ?.map { if (it.id == updated.id) updated else it }
                        ?.filter { it.quantity > 0 }
                }
                refreshKey += 1
                showMessage(resources.getString(R.string.success_bond_rates))
            }
            Status.ERROR -> {
                ratesLiveData = null
                refreshKey += 1
                ratesError = resources.getString(R.string.error_bond_rates, ratesResource.message)
            }
            else -> Unit
        }
    }

    LaunchedEffect(redeemLiveData, redeemResource?.status) {
        when (redeemResource?.status) {
            Status.SUCCESS -> {
                redeemLiveData = null
                redeemBondId = null
                selectedTab = 0
                refreshKey += 1
                redeemResource.data?.let {
                    showMessage(resources.getString(R.string.success_bond_redeemed, it.payout.asMoney()))
                }
            }
            Status.ERROR -> {
                redeemLiveData = null
                refreshKey += 1
                redeemBlockedFrom = refreshKey
                redeemError = resources.getString(R.string.error_bond_redeem, redeemResource.message)
            }
            else -> Unit
        }
    }

    LaunchedEffect(deleteLiveData, deleteResource?.status) {
        when (deleteResource?.status) {
            Status.SUCCESS -> {
                val deletedId = deleteBondId
                deleteLiveData = null
                deleteBondId = null
                bonds = bonds?.filterNot { it.id == deletedId }
                refreshKey += 1
                showMessage(resources.getString(R.string.success_bond_deleted))
            }
            Status.ERROR -> {
                deleteLiveData = null
                deleteBondId = null
                refreshKey += 1
                showMessage(resources.getString(R.string.error_bond_delete, deleteResource.message))
            }
            else -> Unit
        }
    }

    // The rates form is gone together with its bond, so its error has to be shown elsewhere.
    // A pending request is waited for, because it may still bring an error to show.
    // A bond may move between the lists, so both have to be loaded again before it counts as gone.
    LaunchedEffect(bonds, closedBonds, bondsLoadedKey, closedLoadedKey, ratesError, ratesLiveData) {
        val listsLoaded = bondsLoadedKey == refreshKey && closedLoadedKey == refreshKey
        if (ratesLiveData == null && ratesBondId != null && listsLoaded &&
            bonds?.none { it.id == ratesBondId } == true && closedBonds?.none { it.id == ratesBondId } == true
        ) {
            ratesBondId = null
            ratesError?.let { showMessage(it) }
            ratesError = null
        }
    }

    LaunchedEffect(bonds, redeemError, redeemLiveData) {
        if (redeemLiveData == null && redeemBondId != null && bonds?.none { it.id == redeemBondId } == true) {
            redeemBondId = null
            redeemError?.let { showMessage(it) }
            redeemError = null
        }
    }

    // Null bonds are not loaded yet, so they say nothing about the bond.
    LaunchedEffect(bonds, deleteLiveData) {
        val loaded = bonds ?: return@LaunchedEffect
        if (deleteLiveData == null && loaded.none { it.id == deleteBondId && it.deletable }) {
            deleteBondId = null
        }
    }

    val deleteBond = bonds?.firstOrNull { it.id == deleteBondId && it.deletable }
    val redeemBond = bonds?.firstOrNull { it.id == redeemBondId }
    val foundRatesTarget = ratesBondId?.let { ratesTarget(it, bonds.orEmpty(), closedBonds.orEmpty()) }
    // Keeps the form open while the bond moves from one list to the other.
    var lastRatesTarget by remember { mutableStateOf<RatesTarget?>(null) }
    SideEffect { foundRatesTarget?.let { lastRatesTarget = it } }
    val ratesTarget = foundRatesTarget ?: lastRatesTarget?.takeIf { it.id == ratesBondId }
    // Kept here, because the list is not composed while a form is open.
    val listState = rememberLazyListState()
    val closedListState = rememberLazyListState()
    val isLoading = isMutating ||
        listOf(bondsResource, closedResource, accountsResource).any { it?.status == Status.LOADING }

    deleteBond?.let { bond ->
        DeleteBondDialog(
            bond = bond,
            accountName = accountName(accounts, bond.accountId),
            enabled = !isMutating,
            onConfirm = { if (!hasPendingMutation()) deleteLiveData = bondViewModel.deleteBond(bond.id) },
            onDismiss = { if (!hasPendingMutation()) deleteBondId = null }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!showForm && ratesTarget == null && redeemBond == null && selectedTab == 0) {
                val addLabel = stringResource(id = R.string.bond_add)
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
                BondFormContent(
                    accounts = accounts,
                    enabled = !isMutating,
                    error = formError,
                    onError = { formError = it },
                    onCancel = { if (!hasPendingMutation()) showForm = false },
                    onSubmit = { request ->
                        if (!hasPendingMutation()) {
                            formError = null
                            createLiveData = bondViewModel.createBond(request, formKey)
                        }
                    }
                )
            } else if (ratesTarget != null) {
                BackHandler { if (!hasPendingMutation()) ratesBondId = null }
                RatesFormContent(
                    bond = ratesTarget,
                    texts = rateTexts,
                    onTextsChange = { rateTexts = it },
                    enabled = !isMutating,
                    error = ratesError,
                    onError = { ratesError = it },
                    onCancel = { if (!hasPendingMutation()) ratesBondId = null },
                    onSubmit = { request ->
                        if (!hasPendingMutation()) {
                            ratesError = null
                            ratesLiveData = bondViewModel.updateRates(ratesTarget.id, request)
                        }
                    }
                )
            } else if (redeemBond != null) {
                BackHandler { if (!hasPendingMutation()) redeemBondId = null }
                RedeemFormContent(
                    bond = redeemBond,
                    enabled = !isMutating,
                    blocked = redeemBlockedFrom != null,
                    closedLoadFailed = closedResource?.status == Status.ERROR,
                    error = redeemError,
                    onError = { redeemError = it },
                    onReload = { refreshKey += 1 },
                    onCancel = { if (!hasPendingMutation()) redeemBondId = null },
                    onSubmit = { request ->
                        if (!hasPendingMutation() && redeemBlockedFrom == null) {
                            redeemError = null
                            redeemLiveData = bondViewModel.redeemBond(redeemBond.id, request, redeemKey)
                        }
                    }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        listOf(
                            R.string.bonds_tab_active to BondTestTags.ActiveTab,
                            R.string.bonds_tab_closed to BondTestTags.ClosedTab
                        ).forEachIndexed { index, (label, tag) ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                modifier = Modifier.testTag(tag),
                                text = { Text(text = stringResource(id = label)) }
                            )
                        }
                    }
                    if (selectedTab == 0) {
                        InvestmentList(
                            items = bonds,
                            emptyMessage = R.string.bonds_empty,
                            error = bondsResource?.takeIf { it.status == Status.ERROR }
                                ?.let { stringResource(R.string.error_bond_load, it.message.toString()) },
                            onRetry = { refreshKey += 1 },
                            key = { it.id },
                            state = listState
                        ) {
                            val cardKey = it.id.toString()
                            BondCard(
                                bond = it,
                                expanded = cardKey in expandedCards,
                                onToggleDetails = {
                                    expandedCards = ArrayList(
                                        if (cardKey in expandedCards) expandedCards - cardKey else expandedCards + cardKey
                                    )
                                },
                                accountName = accountName(accounts, it.accountId),
                                enabled = !isMutating,
                                payoutsExpanded = "active${it.id}" in expandedPayouts,
                                onTogglePayouts = { togglePayouts("active${it.id}") },
                                onEditRates = { openRates(it.id) },
                                onRedeem = {
                                    redeemError = null
                                    redeemKey = UUID.randomUUID().toString()
                                    redeemBondId = it.id
                                },
                                onDelete = { deleteBondId = it.id }
                            )
                        }
                    } else {
                        InvestmentList(
                            items = closedBonds,
                            emptyMessage = R.string.bonds_closed_empty,
                            error = closedResource?.takeIf { it.status == Status.ERROR }
                                ?.let { stringResource(R.string.error_bond_closed_load, it.message.toString()) },
                            onRetry = { refreshKey += 1 },
                            key = { it.redemptionId },
                            state = closedListState
                        ) {
                            ClosedBondCard(
                                bond = it,
                                accountName = accountName(accounts, it.accountId),
                                enabled = !isMutating,
                                payoutsExpanded = "closed${it.redemptionId}" in expandedPayouts,
                                onTogglePayouts = { togglePayouts("closed${it.redemptionId}") },
                                onEditRates = { openRates(it.id) }
                            )
                        }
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
private fun BondCard(
    bond: BondDetails,
    accountName: String,
    enabled: Boolean,
    expanded: Boolean,
    onToggleDetails: () -> Unit,
    payoutsExpanded: Boolean,
    onTogglePayouts: () -> Unit,
    onEditRates: () -> Unit,
    onRedeem: () -> Unit,
    onDelete: () -> Unit
) {
    InvestmentCard {
        Text(text = bond.series, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(text = stringResource(id = R.string.bond_summary, bond.quantity, bond.nominalValue.asMoney()))
        if (!expanded) {
            LabelValue(R.string.bond_maturity_date, formatDay(bond.maturityDate))
            MissingRatesWarning(bond)
            if (bond.currentPeriod(LocalDate.now()) == null) Text(text = stringResource(id = R.string.bond_matured))
            CurrentValueRow(bond.valuation)
            EstimatedHint(bond.valuation)
        }
        DetailsToggle(expanded, onToggleDetails)
        if (!expanded) return@InvestmentCard
        if (bond.purchasedQuantity != bond.quantity) {
            LabelValue(R.string.bond_purchased_quantity, bond.purchasedQuantity.toString())
        }
        LabelValue(R.string.deposit_account, accountName)
        LabelValue(R.string.bond_purchase_price, bond.purchasePrice.asMoney())
        LabelValue(R.string.bond_purchase_date, formatDay(bond.purchaseDate))
        LabelValue(R.string.bond_maturity_date, formatDay(bond.maturityDate))
        bond.maturityPaymentDate?.takeIf { it != bond.maturityDate }?.let {
            LabelValue(R.string.bond_maturity_payment_date, formatDay(it))
        }
        MissingRatesWarning(bond)
        LabelValue(R.string.bond_current_rate, currentRate(bond))
        bond.currentPeriod(LocalDate.now())?.rateSource?.let { LabelValue(R.string.bond_rate_source, rateSourceText(it)) }
        bond.margin?.let { LabelValue(R.string.bond_margin, percent(it)) }
        bond.earlyRedemptionFee?.let { LabelValue(R.string.bond_fee, it.asMoney()) }
        ValuationRows(bond.valuation)
        bond.valuation.ifRedeemedToday?.let { RedemptionRows(it) }
        PayoutRows(bond.periods, payoutsExpanded, onTogglePayouts)
        if (bond.editablePeriods(LocalDate.now()).isNotEmpty()) {
            OutlinedButton(onClick = onEditRates, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(id = R.string.bond_edit_rates))
            }
        }
        OutlinedButton(onClick = onRedeem, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(text = stringResource(id = R.string.bond_redeem))
        }
        if (bond.deletable) {
            TextButton(onClick = onDelete, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(id = R.string.bond_delete))
            }
        }
    }
}

@Composable
private fun DeleteBondDialog(
    bond: BondDetails,
    accountName: String,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(id = R.string.bond_delete_title, bond.series)) },
        text = {
            Text(
                text = if (bond.deductedFromAccount) {
                    val paid = bond.purchasePrice * bond.purchasedQuantity.toBigDecimal()
                    stringResource(id = R.string.bond_delete_returns, paid.asMoney(), accountName)
                } else {
                    stringResource(id = R.string.bond_delete_no_return)
                }
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = enabled,
                modifier = Modifier.testTag(BondTestTags.DeleteConfirm)
            ) {
                Text(text = stringResource(id = R.string.bond_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = enabled) {
                Text(text = stringResource(id = R.string.cancel))
            }
        }
    )
}

@Composable
private fun ClosedBondCard(
    bond: ClosedBond,
    accountName: String,
    enabled: Boolean,
    payoutsExpanded: Boolean,
    onTogglePayouts: () -> Unit,
    onEditRates: () -> Unit
) {
    InvestmentCard {
        Text(text = bond.series, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(text = stringResource(id = R.string.bond_summary, bond.quantity, bond.nominalValue.asMoney()))
        LabelValue(R.string.deposit_account, accountName)
        LabelValue(R.string.bond_purchase_price, bond.purchasePrice.asMoney())
        LabelValue(R.string.bond_purchase_date, formatDay(bond.purchaseDate))
        LabelValue(R.string.bond_redeemed_on, formatDay(bond.redemptionDate))
        if (bond.price == null) {
            Text(text = stringResource(id = R.string.bond_redeemed_at_maturity))
        }
        bond.price?.let { LabelValue(R.string.bond_redemption_price, it.asMoney()) }
        LabelValue(R.string.bond_payout, bond.payout.asMoney())
        LabelValue(R.string.deposit_net_interest, bond.netProfit.asMoney(), bold = true)
        bond.grossInterest?.let { LabelValue(R.string.deposit_gross_interest, it.asMoney()) }
        bond.tax?.let { LabelValue(R.string.deposit_tax, it.asMoney()) }
        PayoutRows(bond.periods, payoutsExpanded, onTogglePayouts)
        if (bond.editablePeriods(LocalDate.now()).isNotEmpty()) {
            OutlinedButton(onClick = onEditRates, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(id = R.string.bond_edit_rates))
            }
        }
    }
}

/** Interest already paid. Nothing is shown when no period is settled. */
@Composable
private fun PayoutRows(periods: List<BondPeriod>, expanded: Boolean, onToggle: () -> Unit) {
    val settled = periods.mapNotNull { period -> period.settlement?.let { period.number to it } }
    if (settled.isEmpty()) return
    LabelValue(R.string.bond_paid_interest, settled.sumOf { it.second.netInterest }.asMoney())
    TextButton(onClick = onToggle) {
        Text(text = stringResource(id = if (expanded) R.string.bond_hide_payouts else R.string.bond_show_payouts))
    }
    if (!expanded) return
    settled.forEach { (number, settlement) ->
        LabelValue(
            label = stringResource(id = R.string.bond_payout_period, number, formatDay(settlement.date)),
            value = settlement.netInterest.asMoney()
        )
        Text(
            text = stringResource(
                id = R.string.bond_payout_details,
                settlement.grossInterest.asMoney(),
                settlement.tax.asMoney()
            ),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/** What the rates form needs, taken from the active bond or from its redemption. */
private class RatesTarget(
    val id: Long,
    val type: String,
    val series: String,
    val editablePeriods: List<BondPeriod>,
    /** All periods, with the settlements known from any list. */
    val periods: List<BondPeriod>,
    val maturityBooked: Boolean,
    val input: (Map<Int, String>) -> DepositInput<UpdateBondRatesRequest>
)

private fun ratesTarget(id: Long, bonds: List<BondDetails>, closedBonds: List<ClosedBond>): RatesTarget? {
    val active = bonds.firstOrNull { it.id == id }
    val redemptions = closedBonds.filter { it.id == id }
    // A redemption at maturity has no price.
    val atMaturity = redemptions.firstOrNull { it.price == null }
    val closed = atMaturity ?: redemptions.firstOrNull()
    val periods = active?.periods ?: closed?.periods ?: return null
    // Redemptions made at different times may have different periods settled.
    val settlements = (periods + redemptions.flatMap { it.periods })
        .mapNotNull { period -> period.settlement?.let { period.number to it } }
        .toMap()
    val today = LocalDate.now()
    return RatesTarget(
        id = id,
        type = active?.type ?: closed!!.type,
        series = active?.series ?: closed!!.series,
        editablePeriods = active?.editablePeriods(today) ?: closed!!.editablePeriods(today),
        periods = periods.map { it.copy(settlement = settlements[it.number]) },
        maturityBooked = atMaturity != null,
        input = { texts ->
            if (active != null) {
                bondRatesInput(active, LocalDate.now(), texts)
            } else {
                bondRatesInput(closed!!, LocalDate.now(), texts)
            }
        }
    )
}

@Composable
private fun ValuationRows(valuation: BondValuation) {
    CurrentValueRow(valuation)
    LabelValue(R.string.bond_accrued, valuation.accruedInterest.asMoney())
    EstimatedHint(valuation)
}

@Composable
private fun CurrentValueRow(valuation: BondValuation) {
    LabelValue(
        label = if (valuation.estimated) R.string.bond_current_value_estimated else R.string.bond_current_value,
        value = valuation.currentValue.asMoney(),
        bold = true
    )
}

@Composable
private fun EstimatedHint(valuation: BondValuation) {
    if (valuation.estimated) {
        Text(text = stringResource(id = R.string.bond_estimated_hint), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MissingRatesWarning(bond: BondDetails) {
    if (bond.missingRates.isNotEmpty()) {
        Text(
            text = stringResource(id = R.string.bond_missing_rates, bond.missingRates.joinToString(", ")),
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun RedemptionRows(redemption: BondRedemption) {
    Text(text = stringResource(id = R.string.bond_if_redeemed_today), style = MaterialTheme.typography.titleSmall)
    if (!redemption.available) {
        Text(
            text = stringResource(id = R.string.bond_redemption_unavailable),
            style = MaterialTheme.typography.bodySmall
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
    bond: RatesTarget,
    texts: HashMap<Int, String>,
    onTextsChange: (HashMap<Int, String>) -> Unit,
    enabled: Boolean,
    error: String?,
    onError: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: (UpdateBondRatesRequest) -> Unit
) {
    val resources = LocalResources.current
    var showWarning by rememberSaveable { mutableStateOf(false) }

    /** Sends the request, or asks first when [confirmed] is false and booked money would change. */
    fun save(confirmed: Boolean) {
        when (val input = bond.input(texts)) {
            is DepositInput.Valid ->
                if (!confirmed &&
                    changesBookedAmount(bond.type, bond.periods, input.value.rates, bond.maturityBooked)
                ) {
                    showWarning = true
                } else {
                    showWarning = false
                    onSubmit(input.value)
                }
            is DepositInput.Invalid -> {
                showWarning = false
                onError(resources.getString(input.message))
            }
        }
    }

    if (showWarning) {
        AlertDialog(
            onDismissRequest = { showWarning = false },
            title = { Text(text = stringResource(id = R.string.bond_booked_change_title)) },
            text = { Text(text = stringResource(id = R.string.bond_booked_change_text)) },
            confirmButton = {
                TextButton(
                    onClick = { save(confirmed = true) },
                    modifier = Modifier.testTag(BondTestTags.RatesWarningConfirm)
                ) {
                    Text(text = stringResource(id = R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showWarning = false }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            }
        )
    }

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
                style = MaterialTheme.typography.headlineSmall
            )
            Text(text = stringResource(id = R.string.bond_rates_hint), style = MaterialTheme.typography.bodySmall)
            bond.editablePeriods.forEach { period ->
                DecimalField(
                    label = stringResource(id = R.string.bond_rate_period, period.number, formatDay(period.startDate)),
                    value = texts[period.number] ?: savedRateText(period),
                    enabled = enabled,
                    modifier = Modifier.testTag(BondTestTags.rateField(period.number))
                ) { onTextsChange(HashMap(texts).apply { put(period.number, it) }) }
                period.rateSource?.let {
                    Text(
                        text = stringResource(id = R.string.bond_rate_source_caption, rateSourceText(it)),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        // Outside the scrolled part, so the error and the buttons are always visible.
        error?.let { Text(text = it, color = MaterialTheme.colorScheme.error) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
        ) {
            TextButton(onClick = onCancel, enabled = enabled) {
                Text(text = stringResource(id = R.string.cancel))
            }
            Button(
                onClick = { save(confirmed = false) },
                enabled = enabled,
                modifier = Modifier.testTag(BondTestTags.RatesConfirm)
            ) {
                Text(text = stringResource(id = R.string.save))
            }
        }
    }
}

/** Full screen for the same reason as [RatesFormContent]. */
@Composable
private fun RedeemFormContent(
    bond: BondDetails,
    enabled: Boolean,
    blocked: Boolean,
    closedLoadFailed: Boolean,
    error: String?,
    onError: (String) -> Unit,
    onReload: () -> Unit,
    onCancel: () -> Unit,
    onSubmit: (RedeemBondRequest) -> Unit
) {
    val resources = LocalResources.current
    var quantity by rememberSaveable(key = "bondRedeemQuantity${bond.id}") { mutableStateOf("") }
    var price by rememberSaveable(key = "bondRedeemPrice${bond.id}") { mutableStateOf("") }
    var redemptionDate by rememberSaveable(key = "bondRedeemDate${bond.id}") { mutableStateOf<LocalDate?>(null) }
    val today = LocalDate.now()
    val firstDate = LocalDate.parse(bond.recordedDate)
    val lastDate = minOf(today, LocalDate.parse(bond.maturityDate).minusDays(1))
    // The picker cannot show an empty range.
    val hasDateRange = firstDate <= lastDate

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(BondTestTags.RedeemForm)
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
                text = stringResource(id = R.string.bond_redeem_title, bond.series),
                style = MaterialTheme.typography.headlineSmall
            )
            // Scrolled, so that it never pushes the buttons off a small screen.
            if (blocked) {
                Text(
                    text = stringResource(id = R.string.bond_redeem_check_closed),
                    color = MaterialTheme.colorScheme.error
                )
                if (closedLoadFailed) {
                    OutlinedButton(onClick = onReload, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(id = R.string.bond_reload))
                    }
                }
            }
            DecimalField(
                label = stringResource(id = R.string.bond_redeem_quantity, bond.quantity),
                value = quantity,
                enabled = enabled,
                modifier = Modifier.testTag(BondTestTags.RedeemQuantity)
            ) { quantity = it }
            DecimalField(
                label = stringResource(id = R.string.bond_redeem_price),
                value = price,
                enabled = enabled,
                modifier = Modifier.testTag(BondTestTags.RedeemPrice)
            ) { price = it }
            DateRow(
                label = R.string.bond_redeem_date,
                date = redemptionDate,
                placeholder = R.string.deposit_today,
                enabled = enabled,
                initial = if (hasDateRange) lastDate else today,
                min = firstDate.takeIf { hasDateRange },
                max = lastDate.takeIf { hasDateRange },
                onSelect = { redemptionDate = it }
            )
            bondRedemptionAmount(quantity, price)
                ?.takeIf { parseDecimal(quantity, 0)!! <= bond.quantity.toBigDecimal() }
                ?.let { LabelValue(R.string.bond_redeem_amount, it.asMoney(), bold = true) }
            interestPaidSeparately(bond, redemptionDate ?: today)?.paymentDate?.let {
                Text(
                    text = stringResource(id = R.string.bond_redeem_interest_hint, formatDay(it)),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        // Outside the scrolled part, so the error and the buttons are always visible.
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
                    val form = BondRedeemForm(quantity, price, redemptionDate)
                    when (val input = form.toRequest(bond, LocalDate.now())) {
                        is DepositInput.Valid -> onSubmit(input.value)
                        is DepositInput.Invalid -> onError(resources.getString(input.message))
                    }
                },
                enabled = enabled && !blocked,
                modifier = Modifier.testTag(BondTestTags.RedeemConfirm)
            ) {
                Text(text = stringResource(id = R.string.save))
            }
        }
    }
}

private fun savedRateText(period: BondPeriod): String =
    period.annualRate?.stripTrailingZeros()?.toPlainString()?.replace('.', ',').orEmpty()

@Composable
private fun rateSourceText(source: String): String = when (source) {
    "MANUAL" -> stringResource(id = R.string.bond_rate_source_manual)
    "NBP" -> stringResource(id = R.string.bond_rate_source_nbp)
    "GUS" -> stringResource(id = R.string.bond_rate_source_gus)
    else -> source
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
    val resources = LocalResources.current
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
        Text(text = stringResource(id = R.string.bond_add), style = MaterialTheme.typography.headlineSmall)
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
        Text(text = stringResource(id = R.string.bond_deduct_hint), style = MaterialTheme.typography.bodySmall)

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
