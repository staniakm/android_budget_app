package com.example.internetapi.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.internetapi.ui.theme.InternetApiTheme
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.internetapi.R
import com.example.internetapi.models.MediaType
import com.example.internetapi.models.MediaTypeRequest
import com.example.internetapi.models.Status
import com.example.internetapi.ui.viewModel.MediaViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MediaActivity : AppCompatActivity() {
    private val viewModel: MediaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MediaScreen(
                        viewModel = viewModel,
                        onOpenDetails = { item ->
                            Intent(this, MediaDetailsActivity::class.java).apply {
                                putExtra("name", item.name)
                                putExtra("mediaId", item.id)
                            }.let {
                                startActivity(it)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun MediaScreen(
    viewModel: MediaViewModel,
    onOpenDetails: (MediaType) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val failedLoadMediaTypesMessage = stringResource(id = R.string.error_failed_load_media_types_data)
    val failedAddNewMediaMessage = stringResource(id = R.string.error_failed_add_new_media)
    val emptyStateNoDataMessage = stringResource(id = R.string.empty_state_no_data)
    val addNewMediaTypeTitle = stringResource(id = R.string.dialog_title_add_new_media_type)

    var refreshKey by remember { mutableStateOf(0) }
    val mediaTypesLiveData = remember(refreshKey) { viewModel.getMediaTypes() }
    val mediaTypesResource = observeResource(mediaTypesLiveData)

    var showAddDialog by remember { mutableStateOf(false) }
    var newMediaName by remember { mutableStateOf("") }
    var addRequestName by remember { mutableStateOf<String?>(null) }
    val addLiveData = remember(addRequestName) {
        addRequestName?.let { viewModel.addNewMediaType(MediaTypeRequest(it)) }
    }
    val addResource = observeResource(addLiveData)

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(addResource?.status) {
        when (addResource?.status) {
            Status.SUCCESS -> {
                addResource.data?.let { added ->
                    showMessage("Dodano ${added.name}")
                }
                addRequestName = null
                newMediaName = ""
                refreshKey += 1
            }
            Status.ERROR -> {
                val name = addRequestName
                if (!name.isNullOrBlank()) {
                    showMessage(resources.getString(R.string.error_failed_add_new_media_with_name, name))
                } else {
                    showMessage(failedAddNewMediaMessage)
                }
                addRequestName = null
            }
            else -> Unit
        }
    }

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
            val items = mediaTypesResource?.data ?: emptyList()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(AppSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
            ) {
                if (mediaTypesResource?.status == Status.ERROR) {
                    item { ErrorState(failedLoadMediaTypesMessage, onRetry = { refreshKey += 1 }) }
                } else if (items.isEmpty() && mediaTypesResource?.status == Status.SUCCESS) {
                    item { EmptyState(emptyStateNoDataMessage) }
                } else {
                    items(items) { mediaType ->
                        MediaTypeCard(mediaType = mediaType, onClick = { onOpenDetails(mediaType) })
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            // Title and field together: the title slot is placed by text baselines, which makes
            // a field without a text of its own overlap the title.
            text = {
                Column {
                    Text(text = addNewMediaTypeTitle, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = newMediaName,
                        onValueChange = { newMediaName = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newMediaName.trim()
                        if (trimmed.isNotEmpty()) {
                            addRequestName = trimmed
                        }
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
private fun MediaTypeCard(
    mediaType: MediaType,
    onClick: () -> Unit
) {
    AppCard(onClick = onClick) {
        Text(
            text = mediaType.name,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            style = MaterialTheme.typography.titleLarge
        )
    }
}
