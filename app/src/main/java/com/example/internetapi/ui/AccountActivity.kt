package com.example.internetapi.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.config.formatMoney
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.example.internetapi.config.AccountHolder
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.Account
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.AccountViewModel
import kotlinx.coroutines.launch
import dagger.hilt.android.AndroidEntryPoint


@AndroidEntryPoint
class AccountActivity : AppCompatActivity() {

    private val accountViewModel: AccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AccountScreen(
                        viewModel = accountViewModel,
                        onOpenDetails = { item ->
                            Intent(this, AccountDetailsActivity::class.java).apply {
                                putExtra("name", item.name)
                                putExtra("accountId", item.id)
                                putExtra("income", formatMoney(item.income))
                                putExtra("outcome", formatMoney(item.expense))
                            }.let { startActivity(it) }
                        },
                        onOpenEdit = { item, launcher ->
                            Intent(this, AccountUpdateActivity::class.java).apply {
                                putExtra("account", item)
                            }.let { launcher.launch(it) }
                        }
                    )
                }
            }
        }
    }
}

private object AccountDefaults {
    const val CardPadding = 16
    const val CardInnerSpacing = 10
}

@Composable
internal fun AccountScreen(
    viewModel: AccountViewModel,
    onOpenDetails: (Account) -> Unit,
    onOpenEdit: (Account, androidx.activity.result.ActivityResultLauncher<Intent>) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var refreshKey by rememberSaveable { mutableStateOf(0) }

    // The list always shows the current month; other months are browsed in the account details.
    val accountsLiveData = remember(refreshKey) {
        MonthSelector.current()
        viewModel.getAccounts()
    }
    val accountsResource = observeResource(accountsLiveData)

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    // Nothing to read from the result: the list is reloaded on resume.
    val editLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { }

    LaunchedEffect(accountsResource?.status) {
        when (accountsResource?.status) {
            Status.SUCCESS -> {
                val list = accountsResource.data
                if (list != null) {
                    AccountHolder.accounts = list.map { it.toSimpleAccount() }.toMutableList()
                }
            }
            else -> Unit
        }
    }

    // Mimic previous behavior: reload when screen is resumed.
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        var initialResume = true
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (!initialResume) refreshKey += 1
                initialResume = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val rawItems = accountsResource?.data ?: emptyList()
            val items = rawItems
                .sortedBy { it.name }

            BoxedBody(
                isLoading = accountsResource?.status == Status.LOADING,
                contentPadding = PaddingValues(AppSpacing.Screen)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(0.dp),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
                ) {
                    if (accountsResource?.status == Status.ERROR) {
                        item { ErrorState("Coś poszło nie tak", onRetry = { refreshKey += 1 }) }
                    }
                    if (accountsResource?.status == Status.SUCCESS && items.isEmpty()) {
                        item { EmptyState("Brak kont") }
                    }
                    items(items) { account ->
                        AccountCard(
                            account = account,
                            onOpenDetails = { onOpenDetails(account) },
                            onEdit = { onOpenEdit(account, editLauncher) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxedBody(
    isLoading: Boolean,
    contentPadding: PaddingValues,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        content()
        if (isLoading) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun AccountCard(
    account: Account,
    onOpenDetails: () -> Unit,
    onEdit: () -> Unit
) {
    AppCard(onClick = onOpenDetails) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AccountDefaults.CardPadding.dp),
            verticalArrangement = Arrangement.spacedBy(AccountDefaults.CardInnerSpacing.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = account.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(id = com.example.internetapi.R.string.edit_account_btn_text),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column {
                Text(text = "Stan konta", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = formatMoney(account.moneyAmount),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Przychód: ${formatMoney(account.income)}",
                    color = incomeColor(),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Wydatki: ${formatMoney(account.expense)}",
                    color = outcomeColor(),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
