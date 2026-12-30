package com.example.internetapi.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import com.example.internetapi.config.formatQuantity
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.internetapi.ui.theme.InternetApiTheme
import android.os.Bundle
import android.util.Log
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.internetapi.R
import com.example.internetapi.functions.createDialogDatePicker
import com.example.internetapi.models.MediaRegisterRequest
import com.example.internetapi.models.MediaUsage
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.MediaViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal

@AndroidEntryPoint
class MediaDetailsActivity : AppCompatActivity() {
    private val FAILED_TO_REMOVE_MEDIA_USAGE = "Nie udało się usunąć odczytu"
    private val FAILED_TO_ADD_MEDIA_USAGE = "Nie udało się dodać odczytu"
    private val FAILED_TO_LOAD_MEDIA_USAGE_DATA = "Nie udało się wczytać odczytów"
    private val MEDIA_USAGE_REMOVED = "Odczyt usunięty"

    private val viewModel: MediaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val extra = intent.extras
        val mediaTypeId = extra?.getInt("mediaId") ?: -1
        val name = extra?.getString("name")

        name?.takeIf { it.isNotBlank() }?.let { setTitle(it) }

        setContent {
            InternetApiTheme {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MediaDetailsScreen(
                        viewModel = viewModel,
                        mediaTypeId = mediaTypeId,
                        title = name,
                        failedToLoadMessage = FAILED_TO_LOAD_MEDIA_USAGE_DATA,
                        failedToAddMessage = FAILED_TO_ADD_MEDIA_USAGE,
                        failedToRemoveMessage = FAILED_TO_REMOVE_MEDIA_USAGE,
                        removedMessage = MEDIA_USAGE_REMOVED
                    )
                }
            }
        }
    }
}

private object MediaDetailsDefaults {
    const val CardPadding = 12
}

private data class PendingRemoval(
    val index: Int,
    val item: MediaUsage,
)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun MediaDetailsScreen(
    viewModel: MediaViewModel,
    mediaTypeId: Int,
    title: String?,
    failedToLoadMessage: String,
    failedToAddMessage: String,
    failedToRemoveMessage: String,
    removedMessage: String,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    var refreshKey by rememberSaveable(mediaTypeId) { mutableStateOf(0) }
    val usageLiveData = remember(mediaTypeId, refreshKey) {
        if (mediaTypeId <= 0) null else viewModel.getMediaUsageByType(mediaTypeId)
    }
    val usageResource = observeResource(usageLiveData)

    var items by remember { mutableStateOf<List<MediaUsage>>(emptyList()) }
    LaunchedEffect(usageResource?.data) {
        usageResource?.data?.let { items = it }
    }

    LaunchedEffect(usageResource?.status, mediaTypeId) {
        if (mediaTypeId <= 0) showMessage("Brak identyfikatora mediów")
    }

    var showAddDialog by rememberSaveable(mediaTypeId) { mutableStateOf(false) }
    var valueText by rememberSaveable(mediaTypeId) { mutableStateOf("") }
    var selectedYear by rememberSaveable(mediaTypeId) { mutableStateOf(java.time.LocalDate.now().year) }
    var selectedMonth by rememberSaveable(mediaTypeId) { mutableStateOf(java.time.LocalDate.now().monthValue) }
    var selectedDay by rememberSaveable(mediaTypeId) { mutableStateOf(java.time.LocalDate.now().dayOfMonth) }

    var addKey by rememberSaveable(mediaTypeId) { mutableStateOf(0) }
    var addRequest by remember { mutableStateOf<MediaRegisterRequest?>(null) }
    val addLiveData = remember(addKey) {
        val req = addRequest
        if (addKey == 0 || req == null) null else viewModel.addMediaUsageEntry(req)
    }
    val addResource = observeResource(addLiveData)

    LaunchedEffect(addResource?.status) {
        when (addResource?.status) {
            Status.SUCCESS -> {
                addResource.data?.let { items = it }
                showMessage("Dodano")
                addRequest = null
            }
            Status.ERROR -> {
                showMessage(failedToAddMessage)
                addRequest = null
            }
            else -> Unit
        }
    }

    var pendingRemoval by remember { mutableStateOf<PendingRemoval?>(null) }
    var removeKey by rememberSaveable(mediaTypeId) { mutableStateOf(0) }
    var removeId by remember { mutableStateOf<Int?>(null) }
    val removeLiveData = remember(removeKey) {
        val id = removeId
        if (removeKey == 0 || id == null) null else viewModel.removeMediaUsage(id)
    }
    val removeResource = observeResource(removeLiveData)

    LaunchedEffect(removeResource?.status) {
        when (removeResource?.status) {
            Status.SUCCESS -> {
                showMessage(removedMessage)
                pendingRemoval = null
                removeId = null
            }
            Status.ERROR -> {
                showMessage(failedToRemoveMessage)
                val pr = pendingRemoval
                if (pr != null && items.none { it.id == pr.item.id }) {
                    items = items.toMutableList().apply {
                        add(pr.index.coerceIn(0, size), pr.item)
                    }
                }
                pendingRemoval = null
                removeId = null
            }
            else -> Unit
        }
    }

    val isLoading = usageResource?.status == Status.LOADING || addResource?.status == Status.LOADING || removeResource?.status == Status.LOADING

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(id = R.string.add_action)
                )
            }
        }
    ) { innerPadding ->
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
                if (usageResource?.status == Status.ERROR) {
                    item { ErrorState(failedToLoadMessage, onRetry = { refreshKey += 1 }) }
                }
                // Not said while a removal is pending, as it may still fail.
                if (usageResource?.status == Status.SUCCESS && items.isEmpty() && removeId == null) {
                    item { EmptyState("Brak odczytów. Dodaj pierwszy przyciskiem +.") }
                }
                itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                    // Not saved: a reading restored after a failed removal would be removed again.
                    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
                    val dismissState = remember {
                        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold)
                    }

                    SwipeToDismissBox(
                        state = dismissState,
                        onDismiss = {
                            pendingRemoval = PendingRemoval(index = index, item = item)
                            items = items.toMutableList().apply { removeAt(index) }
                            removeId = item.id
                            removeKey += 1
                        },
                                                backgroundContent = {
                            // Not at rest: it would show through the rounded corners of the card.
                            if (dismissState.dismissDirection != SwipeToDismissBoxValue.Settled) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFFFFE0E0))
                                        .padding(16.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(text = "Usuń", color = Color(0xFFB00020), fontWeight = FontWeight.Bold)
                                }
                            }
                        },
                        content = {
                            val previous = items.getOrNull(index + 1)?.meterRead ?: BigDecimal.ZERO
                            MediaUsageCard(item = item, previous = previous)
                        }
                    )
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(text = "Dodaj odczyt licznika") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DateField(date = java.time.LocalDate.of(selectedYear, selectedMonth, selectedDay)) {
                        selectedYear = it.year
                        selectedMonth = it.monthValue
                        selectedDay = it.dayOfMonth
                    }

                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(text = "Odczyt") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val raw = valueText.trim()
                        val value = raw.replace(',', '.').toBigDecimalOrNull()
                        if (value == null) {
                            Log.w("MediaDetails", "Meter value is not parsable to BigDecimal")
                            showMessage("Wartość $raw nie jest liczbą")
                            return@TextButton
                        }
                        addRequest = MediaRegisterRequest(mediaTypeId, value, selectedYear, selectedMonth)
                        addKey += 1
                        showAddDialog = false
                    }
                ) {
                    Text(text = stringResource(id = R.string.add_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun MediaUsageCard(
    item: MediaUsage,
    previous: BigDecimal,
) {
    val change = item.meterRead.minus(previous)
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MediaDetailsDefaults.CardPadding.dp)
        ) {
            Text(
                text = monthSwitcherLabels(java.time.LocalDate.of(item.year, item.month, 1), 0).current,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(text = "Zużycie: ${formatQuantity(change)}", style = MaterialTheme.typography.bodyLarge)
            Text(text = "Odczyt: ${formatQuantity(item.meterRead)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
