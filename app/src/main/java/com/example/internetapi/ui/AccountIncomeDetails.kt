package com.example.internetapi.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.config.formatMoney
import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.internetapi.R
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.AccountViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AccountIncomeDetails : AppCompatActivity() {

    private val FAILED_TO_LOAD_ACCOUNT_INCOME by lazy { getString(R.string.error_failed_load_account_income) }

    private val accountViewModel: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val extra = intent.extras
        val incomeSum = extra?.getString("income", "0.0") ?: "0.0"
        val name = extra?.getString("name", "") ?: ""
        val accountId = extra?.getInt("accountId") ?: -1
        name?.takeIf { it.isNotBlank() }?.let { setTitle(it) }

        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AccountIncomeDetailsScreen(
                        viewModel = accountViewModel,
                        accountId = accountId,
                        name = name,
                        incomeSum = incomeSum,
                        failedMessage = FAILED_TO_LOAD_ACCOUNT_INCOME
                    )
                }
            }
        }
    }
}

private object AccountIncomeDetailsDefaults {
    const val CardPadding = 14
}

@Composable
internal fun AccountIncomeDetailsScreen(
    viewModel: AccountViewModel,
    accountId: Int,
    name: String,
    incomeSum: String,
    failedMessage: String,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val missingAccountIdMessage = stringResource(id = R.string.error_missing_account_id)

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    var refreshKey by rememberSaveable(accountId) { mutableStateOf(0) }
    val incomeLiveData = remember(accountId, refreshKey) {
        if (accountId <= 0) null else viewModel.getAccountIncome(accountId)
    }
    val incomeResource = observeResource(incomeLiveData)

    LaunchedEffect(incomeResource?.status, accountId) {
        if (accountId <= 0) showMessage(missingAccountIdMessage)
    }

    val isLoading = incomeResource?.status == Status.LOADING
    val items = incomeResource?.data ?: emptyList()

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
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
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        // The label is above the sum, so it does not wrap with a large system font.
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(AccountIncomeDetailsDefaults.CardPadding.dp)
                        ) {
                            Text(
                                text = stringResource(id = com.example.internetapi.R.string.income),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = incomeSum,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (incomeResource?.status == Status.ERROR) {
                    item { ErrorState(failedMessage, onRetry = { refreshKey += 1 }) }
                }
                if (incomeResource?.status == Status.SUCCESS && items.isEmpty()) {
                    item { EmptyState("Brak przychodów w tym miesiącu") }
                }

                // Dates are yyyy-MM-dd, so they sort as text. The server order is kept within a day.
                items.groupBy { it.date }.toSortedMap(reverseOrder()).forEach { (date, ofDay) ->
                    item(key = "day-$date") { DayHeader(date) }
                    items(ofDay, key = { it.id }) { income ->
                        EntryRow(name = income.description, amount = formatMoney(income.income))
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}
