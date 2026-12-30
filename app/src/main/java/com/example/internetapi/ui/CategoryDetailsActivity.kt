package com.example.internetapi.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.lifecycle.LiveData
import com.example.internetapi.api.Resource
import com.example.internetapi.models.Assortment
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.ui.res.stringResource
import com.example.internetapi.R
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.internetapi.models.CategoryDetails
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.CategoryViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.example.internetapi.models.CategoryName

@AndroidEntryPoint
class CategoryDetailsActivity : AppCompatActivity() {
    private val FAILED_TO_LOAD_CATEGORY_DETAILS = "Nie udało się wczytać szczegółów kategorii"
    private val TAG = "CategoryDetailsActivity"

    private val viewModel: CategoryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val categoryId = intent.extras?.getInt("categoryId") ?: -1
        val categoryName = intent.extras?.getString("name")

        categoryName?.takeIf { it.isNotBlank() }?.let { setTitle(it) }

        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CategoryDetailsScreen(
                        viewModel = viewModel,
                        categoryId = categoryId,
                        title = categoryName
                    )
                }
            }
        }
    }
}

private object CategoryDetailsDefaults {
    const val CardPadding = 16
    const val CardInnerSpacing = 10
}

@Composable
internal fun CategoryDetailsScreen(
    viewModel: CategoryViewModel,
    categoryId: Int,
    title: String?
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    var refreshKey by rememberSaveable(categoryId) { mutableStateOf(0) }
    val detailsLiveData = remember(categoryId, refreshKey) { viewModel.getCategoryDetails(categoryId) }
    val detailsResource = observeResource(detailsLiveData)

    var changeCategoryFor by remember { mutableStateOf<CategoryDetails?>(null) }
    var categoriesKey by rememberSaveable { mutableStateOf(0) }
    val categoriesLiveData = remember(categoriesKey) {
        if (categoriesKey == 0) null else viewModel.getAllCategories()
    }
    val categoriesResource = observeResource(categoriesLiveData)

    var changeLiveData by remember { mutableStateOf<LiveData<Resource<Assortment>>?>(null) }
    val changeResource = observeResource(changeLiveData)

    LaunchedEffect(changeResource?.status) {
        when (changeResource?.status) {
            Status.SUCCESS -> {
                changeLiveData = null
                refreshKey += 1
                showMessage("Zmieniono kategorię")
            }
            Status.ERROR -> {
                changeLiveData = null
                showMessage("Nie udało się zmienić kategorii")
            }
            else -> Unit
        }
    }

    LaunchedEffect(categoriesResource?.status) {
        when (categoriesResource?.status) {
            Status.ERROR -> showMessage("Nie udało się wczytać kategorii")
            else -> Unit
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val items = detailsResource?.data ?: emptyList()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(AppSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
            ) {
                if (!title.isNullOrBlank()) {
                    item { CategoryHeader(title) }
                }
                if (detailsResource?.status == Status.ERROR) {
                    item {
                        ErrorState("Nie udało się wczytać szczegółów kategorii", onRetry = { refreshKey += 1 })
                    }
                }
                if (detailsResource?.status == Status.SUCCESS && items.isEmpty()) {
                    item { EmptyState("Brak zakupów w tym miesiącu") }
                }
                items(items, key = { it.assortmentId }) { detail ->
                    CategoryDetailCard(
                        detail = detail,
                        onChangeCategory = {
                            changeCategoryFor = detail
                            categoriesKey += 1
                        }
                    )
                }
            }

            if (detailsResource?.status == Status.LOADING || changeResource?.status == Status.LOADING) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    val pendingChange = changeCategoryFor
    if (pendingChange != null) {
        val categories = categoriesResource?.data
            ?.filter { it.id != categoryId }
            ?: emptyList()
        val isLoading = categoriesResource?.status == Status.LOADING
        var selected by remember(pendingChange.assortmentId) { mutableStateOf<CategoryName?>(null) }

        AlertDialog(
            onDismissRequest = { changeCategoryFor = null },
            title = { Text(text = "Zmień kategorię") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = pendingChange.name)
                    Text(
                        text = "Przeniesie też wcześniejsze zakupy tego produktu.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    if (isLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.padding(2.dp))
                            Text(text = "Wczytywanie kategorii...")
                        }
                    } else if (categories.isEmpty()) {
                        Text(text = "Brak innych kategorii")
                    } else {
                        SelectField(
                            label = "Kategoria",
                            value = selected?.name.orEmpty(),
                            options = categories,
                            onSelect = { selected = it }
                        ) { category ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryBadge(category.name, 28.dp)
                                Text(text = category.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selected?.let {
                            changeLiveData = viewModel.changeCategory(pendingChange.assortmentId, it.id)
                        }
                        changeCategoryFor = null
                    },
                    enabled = !isLoading && selected != null
                ) {
                    Text(text = "OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { changeCategoryFor = null }) {
                    Text(text = "Anuluj")
                }
            }
        )
    }
}

@Composable
private fun CategoryHeader(name: String) {
    AppCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryBadge(name, 36.dp)
            Text(text = name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CategoryDetailCard(
    detail: CategoryDetails,
    onChangeCategory: () -> Unit
) {
    EntryRow(
        name = detail.name,
        amount = formatMoney(detail.price),
        trailing = {
            CategoryDetailOverflowMenu(onChangeCategory = onChangeCategory)
        }
    )
}

@Composable
private fun CategoryDetailOverflowMenu(onChangeCategory: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(id = R.string.more_actions)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                onClick = {
                    expanded = false
                    onChangeCategory()
                },
                text = {
                    Text(text = "Zmień kategorię")
                }
            )
        }
    }
}
