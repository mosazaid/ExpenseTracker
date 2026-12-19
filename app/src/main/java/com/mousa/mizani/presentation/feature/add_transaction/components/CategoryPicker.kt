package com.mousa.mizani.presentation.feature.add_transaction.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.SubCategory
import com.mousa.mizani.presentation.common.CategoryNames
import com.mousa.mizani.presentation.common.localizedCategoryName

/** Chips shown before "More"; the rest are one tap away in a sheet. */
private const val VISIBLE_CATEGORIES = 6
private const val VISIBLE_SUBCATEGORIES = 8

/**
 * The user's usual categories as chips, in the order they usually pick them now (A2, A4).
 * A chosen category that is not among them is shown too, so the choice is always visible.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryChips(ranked: List<Category>, selected: Category?, onSelect: (Category) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val top = ranked.take(VISIBLE_CATEGORIES)
    val shown = if (selected != null && top.none { it.id == selected.id }) top + selected else top

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.category), style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            shown.forEach { category ->
                CategoryChip(category, selected?.id == category.id) { onSelect(category) }
            }
            if (ranked.size > VISIBLE_CATEGORIES) {
                AssistChip(
                    onClick = { showAll = true },
                    label = { Text(stringResource(R.string.addtx_more_categories)) },
                    leadingIcon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
    }
    if (showAll) {
        AllCategoriesSheet(ranked, selected, onDismiss = { showAll = false }) {
            onSelect(it)
            showAll = false
        }
    }
}

@Composable
private fun CategoryChip(category: Category, isSelected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text("${category.icon} ${localizedCategoryName(category.name)}") }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AllCategoriesSheet(
    categories: List<Category>,
    selected: Category?,
    onDismiss: () -> Unit,
    onSelect: (Category) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.addtx_all_categories),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                categories.forEach { category ->
                    CategoryChip(category, selected?.id == category.id) { onSelect(category) }
                }
            }
        }
    }
}

/**
 * The subcategory: the most used ones as chips, filtered while typing, and a field for a
 * new one with an offer to save it. Built-in names are stored in English and shown in the
 * app language, so a typed translation is stored as the built-in name.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SubcategoryPicker(
    ranked: List<SubCategory>,
    value: String,
    onValueChange: (String) -> Unit,
    saveAsNew: Boolean,
    onSaveAsNewChange: (Boolean) -> Unit,
    onNext: () -> Unit
) {
    val context = LocalContext.current
    val matching = remember(ranked, value) {
        ranked.filter { value.isBlank() || CategoryNames.matches(context, it.name, value) || it.name.equals(value, true) }
            .take(VISIBLE_SUBCATEGORIES)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = localizedCategoryName(value),
            onValueChange = { typed ->
                val builtIn = ranked.firstOrNull {
                    CategoryNames.localize(context, it.name).equals(typed.trim(), ignoreCase = true)
                }
                onValueChange(builtIn?.name ?: typed)
            },
            label = { Text(stringResource(R.string.add_subcategory_label)) },
            placeholder = { Text(stringResource(R.string.add_subcategory_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            trailingIcon = {
                if (value.isNotBlank()) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.add_subcategory_clear),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (matching.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                matching.forEach { sub ->
                    FilterChip(
                        selected = sub.name.equals(value.trim(), ignoreCase = true),
                        onClick = { onValueChange(sub.name) },
                        label = { Text(localizedCategoryName(sub.name)) }
                    )
                }
            }
        }
        val trimmed = value.trim()
        val isNew = trimmed.isNotBlank() && ranked.none { it.name.equals(trimmed, ignoreCase = true) }
        if (isNew) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Checkbox(checked = saveAsNew, onCheckedChange = onSaveAsNewChange)
                Text(
                    text = stringResource(R.string.add_subcategory_save_as, trimmed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
