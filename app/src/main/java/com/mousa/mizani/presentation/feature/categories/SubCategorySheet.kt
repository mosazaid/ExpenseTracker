package com.mousa.mizani.presentation.feature.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mousa.mizani.R
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.SubCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubCategorySheet(
    category: Category,
    onDismiss: () -> Unit,
    viewModel: SubCategoryManagerViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    var pendingDelete by remember { mutableStateOf<SubCategoryItem?>(null) }
    var pendingUnused by remember { mutableStateOf<List<SubCategory>?>(null) }

    LaunchedEffect(category.id) { viewModel.open(category.id) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.subcategories_title, category.name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            state.errorRes?.let {
                Text(text = stringResource(it), color = MaterialTheme.colorScheme.error)
            }
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                state.items.isEmpty() -> Text(stringResource(R.string.subcategories_empty))
                else -> LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(state.items, key = { it.subCategory.id }) { item ->
                        SubCategoryRow(item = item, onDelete = { pendingDelete = item })
                    }
                }
            }
            if (state.unused.isNotEmpty()) {
                OutlinedButton(
                    onClick = { pendingUnused = state.unused },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.subcategories_delete_unused, state.unused.size))
                }
            }
        }
    }

    pendingDelete?.let { item ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.subcategory_delete_title, item.subCategory.name),
            message = stringResource(
                if (item.isUsed) R.string.subcategory_delete_used_message
                else R.string.subcategory_delete_message
            ),
            onConfirm = {
                viewModel.delete(item.subCategory)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    pendingUnused?.let { previewed ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.subcategories_delete_unused, previewed.size),
            message = previewed.joinToString("\n") { "• ${it.name}" },
            onConfirm = {
                viewModel.deleteUnused(previewed)
                pendingUnused = null
            },
            onDismiss = { pendingUnused = null }
        )
    }
}

@Composable
private fun SubCategoryRow(item: SubCategoryItem, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.subCategory.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(
                    if (item.isUsed) R.string.subcategory_used else R.string.subcategory_not_used
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.subcategory_delete_title, item.subCategory.name),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                Text(message)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
