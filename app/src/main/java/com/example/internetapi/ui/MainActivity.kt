package com.example.internetapi.ui

import java.math.BigDecimal
import com.example.internetapi.config.formatMoney
import com.example.internetapi.global.MonthSelector
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.viewModels
import com.example.internetapi.ui.viewModel.AccountViewModel
import com.example.internetapi.ui.theme.InternetApiTheme
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.internetapi.R
import com.example.internetapi.config.applyStoredHostAddress
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.example.internetapi.api.Resource
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val accountViewModel: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colors.background
                ) {
                    MainScreen(shouldLoadMenu = ::shouldLoadMenu, accountViewModel = accountViewModel)
                }
            }
        }
    }

    private fun shouldLoadMenu(): Boolean = applyStoredHostAddress(this)
}

@Composable
fun <T> observeResource(liveData: LiveData<Resource<T>>?): Resource<T>? {
    val lifecycleOwner = LocalLifecycleOwner.current
    var resource by remember(liveData) { mutableStateOf<Resource<T>?>(null) }

    DisposableEffect(liveData, lifecycleOwner) {
        if (liveData == null) {
            resource = null
            onDispose { }
        } else {
            val observer = Observer<Resource<T>> { resource = it }
            liveData.observe(lifecycleOwner, observer)
            onDispose { liveData.removeObserver(observer) }
        }
    }

    return resource
}

@Composable
internal fun MainScreen(
    shouldLoadMenu: () -> Boolean,
    accountViewModel: AccountViewModel?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showMainMenu by remember { mutableStateOf(shouldLoadMenu()) }

    DisposableEffect(lifecycleOwner, shouldLoadMenu) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                showMainMenu = shouldLoadMenu()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        bottomBar = {
            BottomSettingsBar {
                context.startActivity(Intent(context, SettingsActivity::class.java))
            }
        }
    ) { innerPadding ->
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Menu",
                style = MaterialTheme.typography.h5
            )

            if (!showMainMenu) {
                Text(
                    text = "Ustaw adres serwera w Ustawieniach, aby odblokować menu.",
                    style = MaterialTheme.typography.body1
                )
            } else {
                accountViewModel?.let { MenuSummary(it) }

                val entries = listOf(
                    "Konta" to AccountActivity::class.java,
                    stringResource(id = R.string.start_menu_deposits) to DepositActivity::class.java,
                    stringResource(id = R.string.start_menu_bonds) to BondActivity::class.java,
                    "Budżet" to BudgetActivity::class.java,
                    "Wykresy" to ChartActivity::class.java,
                    "Media" to MediaActivity::class.java,
                    "Zarządzanie" to CategoryActivity::class.java
                )
                entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { (title, screen) ->
                            MenuCard(title = title, modifier = Modifier.weight(1f), contentPadding = 24.dp) {
                                context.startActivity(Intent(context, screen))
                            }
                        }
                        if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/** Balance and spending of the accounts, loaded on every resume. */
@Composable
private fun MenuSummary(accountViewModel: AccountViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshKey by remember { mutableStateOf(0) }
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

    val resource = observeResource(remember(refreshKey) { accountViewModel.getAccounts() })
    var balance by remember { mutableStateOf<BigDecimal?>(null) }
    // Kept with its month, so it is not shown under another one.
    var spending by remember { mutableStateOf<Pair<Int, BigDecimal>?>(null) }
    LaunchedEffect(resource) {
        resource?.data?.let { accounts ->
            balance = accounts.fold(BigDecimal.ZERO) { sum, account -> sum + account.moneyAmount }
            spending = MonthSelector.month to accounts.fold(BigDecimal.ZERO) { sum, account -> sum + account.expense }
        }
    }

    val month = MonthSelector.month
    Card(modifier = Modifier.fillMaxWidth(), elevation = 6.dp) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = "Saldo kont", style = MaterialTheme.typography.caption)
            Text(text = balance?.let(::formatMoney) ?: "—", style = MaterialTheme.typography.h5)
            Text(
                text = "Wydatki – ${monthSwitcherLabels(monthOffset = month).current}",
                style = MaterialTheme.typography.caption
            )
            Text(
                text = spending?.takeIf { it.first == month }?.let { formatMoney(it.second) } ?: "—",
                style = MaterialTheme.typography.h6
            )
        }
    }
}

@Composable
private fun BottomSettingsBar(
    onClick: () -> Unit
) {
    Surface(elevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MenuCard(title = "Ustawienia", contentPadding = 14.dp, onClick = onClick)
        }
    }
}

@Composable
private fun MenuCard(
    title: String,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 16.dp,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.h6
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DisplayPreviewMenu() {
    InternetApiTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colors.background
        ) {
            MainScreen(shouldLoadMenu = { true }, accountViewModel = null)
        }
    }
}
