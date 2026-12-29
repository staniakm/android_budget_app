package com.example.internetapi.ui

import androidx.compose.ui.text.font.FontWeight
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.config.formatMoney
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Button
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.Category
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.CategoryViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CategoryActivity : AppCompatActivity() {
    private val viewModel: CategoryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colors.background
                ) {
                    CategoryScreen(
                        viewModel = viewModel,
                        onOpenDetails = { item ->
                            Intent(this, CategoryDetailsActivity::class.java)
                                .apply {
                                    putExtra("name", item.name)
                                    putExtra("categoryId", item.id)
                                }
                                .let { startActivity(it) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun CategoryScreen(
    viewModel: CategoryViewModel,
    onOpenDetails: (Category) -> Unit
) {
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()

    var refreshKey by remember { mutableStateOf(0) }
    val categoriesLiveData = remember(refreshKey) { viewModel.getCategories() }
    val categoriesResource = observeResource(categoriesLiveData)

    fun showMessage(message: String) {
        scope.launch { scaffoldState.snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(categoriesResource?.status) {
        when (categoriesResource?.status) {
            Status.ERROR -> showMessage("Nie udało się wczytać kategorii")
            else -> Unit
        }
    }

    Scaffold(scaffoldState = scaffoldState) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            UnifiedMonthSwitcher(
                labels = monthSwitcherLabels(monthOffset = MonthSelector.month),
                onPrevious = {
                    MonthSelector.previous()
                    refreshKey += 1
                },
                onCurrent = {
                    MonthSelector.current()
                    refreshKey += 1
                },
                onNext = {
                    if (MonthSelector.month < 0) {
                        MonthSelector.next()
                        refreshKey += 1
                    }
                }
            )

            val items = categoriesResource?.data ?: emptyList()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(AppSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
            ) {
                if (items.isEmpty() && categoriesResource?.status == Status.SUCCESS) {
                    item { EmptyState("Brak kategorii") }
                }

                items(items) { category ->
                    CategoryCard(category = category, onClick = { onOpenDetails(category) })
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: Category,
    onClick: () -> Unit
) {
    AppCard(onClick = onClick) {
        // The badge stands beside the name and the sums, which share one left edge.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryBadge(category.name, 36.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.subtitle1,
                    fontWeight = FontWeight.SemiBold
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    CategorySum("Miesiąc", formatMoney(category.monthSummary), Modifier.weight(1f))
                    CategorySum("Rok", formatMoney(category.yearSummary), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CategorySum(label: String, value: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.caption)
        Text(text = value, style = MaterialTheme.typography.body2, fontWeight = FontWeight.SemiBold)
    }
}
